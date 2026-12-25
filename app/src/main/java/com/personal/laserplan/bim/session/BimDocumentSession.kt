package com.personal.laserplan.bim.session

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandResult
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimModelException
import com.personal.laserplan.geometry.bim.derivation.BimCancellation
import com.personal.laserplan.geometry.bim.derivation.BimDerivationCoordinator
import com.personal.laserplan.geometry.bim.derivation.BimDerivationDisposition
import com.personal.laserplan.geometry.bim.derivation.BimDerivationJob
import com.personal.laserplan.geometry.bim.derivation.BimDerivationRequirement
import com.personal.laserplan.geometry.bim.derivation.BimDerivationTarget
import com.personal.laserplan.geometry.bim.derivation.BimPublishedState
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import com.personal.laserplan.geometry.persistence.BimNativeFileStoreException
import com.personal.laserplan.geometry.persistence.BimNativeLoad
import com.personal.laserplan.geometry.persistence.BimNativeLoadSource
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Sesión documental única de una aplicación/proyecto BIM.
 *
 * Posee el coordinador (único propietario de historial y derivaciones) y el
 * escritor FIFO del documento. No contiene cámara, selección, herramientas ni
 * dependencias Android.
 */
class BimDocumentSession private constructor(
    private val directory: Path,
    loadResult: Result<BimNativeLoad>
) : AutoCloseable {
    private var coordinator: BimDerivationCoordinator
    private val saveExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LaserPlan-BIM-document-writer").apply { isDaemon = true }
    }
    private val closed = AtomicBoolean(false)

    /** Snapshot inicial cargado; si la carga falla, se conserva un placeholder bloqueado. */
    val initialDocument: BimDocument = loadResult.getOrNull()?.document ?: BimDocument.empty()

    /** Procedencia de la carga nativa, si el almacenamiento era válido. */
    val loadSource: BimNativeLoadSource? = loadResult.getOrNull()?.source

    /** v1 se abre en solo lectura hasta que el usuario confirme su migración. */
    @Volatile
    var migrationRequired: Boolean = loadResult.getOrNull()?.schemaVersion == 1
        private set

    /** Advertencia no destructiva, por ejemplo recuperación desde backup. */
    val loadWarning: String? = loadResult.getOrNull()?.warning

    /** Error que bloquea escrituras para proteger un archivo dañado o un documento no editable. */
    val storageError: String? = loadResult.exceptionOrNull()?.let {
        it.message ?: "No se pudo abrir el documento BIM."
    } ?: if (initialDocument.levels().isEmpty()) {
        "El documento BIM no contiene niveles; la edición queda bloqueada."
    } else null

    /** Último snapshot admitido para guardar; solo lo escribe el escritor y la migración. */
    @Volatile
    private var acceptedSnapshot: BimDocument = initialDocument

    init {
        coordinator = BimDerivationCoordinator(initialDocument)
    }

    /** Agregado publicado vigente: documento, historial y derivaciones. */
    val published: BimPublishedState
        @Synchronized get() = coordinator.state

    /** Snapshot inmutable vigente de la sesión. */
    val document: BimDocument
        get() = published.document

    /**
     * Ejecuta un comando como una única transacción y revisión. [required] son las
     * derivaciones que la intención consume y deben ser válidas para publicar.
     */
    @Synchronized
    fun dispatch(
        command: BimCommand,
        expectedRevision: Long? = null,
        required: List<BimDerivationRequirement> = emptyList()
    ): BimCommandResult {
        ensureWritable()
        return coordinator.execute(command, required, expectedRevision)
    }

    /**
     * Deshace la última transacción como una revisión compensatoria. Hereda las
     * derivaciones que exigió la operación original y añade [required].
     */
    @Synchronized
    fun undo(
        expectedRevision: Long? = null,
        required: List<BimDerivationRequirement> = emptyList()
    ): BimCommandResult? {
        ensureWritable()
        return coordinator.undo(required, expectedRevision)
    }

    /** Rehace la última transacción deshecha, con las mismas exigencias. */
    @Synchronized
    fun redo(
        expectedRevision: Long? = null,
        required: List<BimDerivationRequirement> = emptyList()
    ): BimCommandResult? {
        ensureWritable()
        return coordinator.redo(required, expectedRevision)
    }

    /** Solicita una derivación; ver [BimDerivationCoordinator.request]. */
    @Synchronized
    fun requestDerivation(target: BimDerivationTarget): BimDerivationJob? = coordinator.request(target)

    /** Calcula en el hilo llamador, sin bloquear la sesión mientras deriva. */
    fun runDerivation(job: BimDerivationJob, cancellation: BimCancellation): BimDerivationDisposition =
        synchronized(this) { coordinator }.run(job, cancellation)

    /**
     * Migra la copia que la carga seleccionó (principal o backup) y reemplaza
     * el historial inicial por el snapshot v2 validado. No se permite editar v1.
     */
    @Synchronized
    fun migrateToV2(): BimDocument {
        if (storageError != null) throw BimNativeFileStoreException(storageError)
        if (closed.get()) throw BimModelException("La sesión documental está cerrada.")
        if (!migrationRequired) return coordinator.state.document
        BimNativeFileStore.migrateLoadedToV2(directory)
        val migrated = BimNativeFileStore.load(directory).document
        coordinator = BimDerivationCoordinator(migrated)
        acceptedSnapshot = migrated
        migrationRequired = false
        return migrated
    }

    /** Indica si el historial contiene una transacción reversible. */
    fun canUndo(): Boolean = published.canUndo

    /** Indica si el historial contiene una transacción reejecutable. */
    fun canRedo(): Boolean = published.canRedo

    /**
     * Encola un snapshot inmutable para guardado. Un único escritor FIFO garantiza
     * que las escrituras no se entremezclen, y antes de escribir se rechazan otro
     * documento, una revisión anterior a la ya admitida o la misma revisión con
     * otro contenido. Reintentar el mismo contenido está permitido.
     * El callback se ejecuta en el hilo del escritor y debe despachar a UI si procede.
     */
    fun saveAsync(
        snapshot: BimDocument,
        onComplete: (revision: Long, failure: Throwable?) -> Unit
    ) {
        if (migrationRequired) {
            onComplete(snapshot.revision, BimNativeFileStoreException(
                "El documento v1 debe migrarse explícitamente antes de guardar."
            ))
            return
        }
        if (storageError != null) {
            onComplete(snapshot.revision, BimNativeFileStoreException(storageError))
            return
        }
        if (closed.get()) {
            onComplete(snapshot.revision, IllegalStateException("La sesión documental está cerrada."))
            return
        }
        saveExecutor.execute {
            val failure = runCatching {
                admit(snapshot)
                BimNativeFileStore.save(directory, snapshot)
            }.exceptionOrNull()
            onComplete(snapshot.revision, failure)
        }
    }

    /** Cierra la sesión sin interrumpir guardados que ya están encolados. */
    override fun close() {
        if (closed.compareAndSet(false, true)) saveExecutor.shutdown()
    }

    /** Cierra y espera (como máximo 5 s) a que terminen los guardados encolados. */
    fun closeAndWait() {
        close()
        saveExecutor.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)
    }

    /** Guardia de monotonía por revisión y contenido (contratos BIM-3 §2.4). */
    private fun admit(snapshot: BimDocument) {
        val accepted = acceptedSnapshot
        if (snapshot.id != accepted.id) {
            throw BimNativeFileStoreException("El snapshot pertenece a otro documento.")
        }
        if (snapshot.revision < accepted.revision) {
            throw BimNativeFileStoreException(
                "Revisión obsoleta " + snapshot.revision + "; ya se admitió " + accepted.revision + "."
            )
        }
        if (snapshot.revision == accepted.revision && snapshot !== accepted &&
            BimNativeCodec.encode(snapshot) != BimNativeCodec.encode(accepted)
        ) {
            throw BimNativeFileStoreException(
                "Conflicto: otro contenido con la revisión " + snapshot.revision + "."
            )
        }
        acceptedSnapshot = snapshot
    }

    private fun ensureWritable() {
        if (storageError != null) throw BimModelException(storageError)
        if (migrationRequired) throw BimModelException(
            "El documento v1 está en solo lectura; migre explícitamente a v2 antes de editar."
        )
        if (closed.get()) throw BimModelException("La sesión documental está cerrada.")
    }

    companion object {
        /** Abre el documento nativo local; nunca migra ni sobrescribe formatos legacy. */
        fun open(directory: Path): BimDocumentSession =
            BimDocumentSession(directory, runCatching { BimNativeFileStore.load(directory) })
    }
}
