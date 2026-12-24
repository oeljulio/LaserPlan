package com.personal.laserplan.bim.session

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandHistory
import com.personal.laserplan.geometry.bim.BimCommandResult
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimModelException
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
 * Posee el historial y el escritor FIFO del documento. No contiene cámara,
 * selección, herramientas, geometría de vista ni dependencias Android.
 */
class BimDocumentSession private constructor(
    private val directory: Path,
    loadResult: Result<BimNativeLoad>
) : AutoCloseable {
    private var history: BimCommandHistory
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

    init {
        history = BimCommandHistory(initialDocument)
    }

    /** Snapshot inmutable vigente de la sesión. */
    val document: BimDocument
        @Synchronized get() = history.document

    /** Ejecuta un comando semántico como una única transacción y revisión. */
    @Synchronized
    fun dispatch(command: BimCommand): BimCommandResult {
        ensureWritable()
        return history.execute(command)
    }

    /** Deshace la última transacción como una revisión compensatoria. */
    @Synchronized
    fun undo(): BimCommandResult? {
        ensureWritable()
        return history.undo()
    }

    /** Rehace la última transacción deshecha. */
    @Synchronized
    fun redo(): BimCommandResult? {
        ensureWritable()
        return history.redo()
    }

    /**
     * Migra la copia que la carga seleccionó (principal o backup) y reemplaza
     * el historial inicial por el snapshot v2 validado. No se permite editar v1.
     */
    @Synchronized
    fun migrateToV2(): BimDocument {
        if (storageError != null) throw BimNativeFileStoreException(storageError)
        if (closed.get()) throw BimModelException("La sesión documental está cerrada.")
        if (!migrationRequired) return history.document
        BimNativeFileStore.migrateLoadedToV2(directory)
        val migrated = BimNativeFileStore.load(directory).document
        history = BimCommandHistory(migrated)
        migrationRequired = false
        return migrated
    }

    /** Indica si el historial contiene una transacción reversible. */
    @Synchronized
    fun canUndo(): Boolean = history.canUndo()

    /** Indica si el historial contiene una transacción reejecutable. */
    @Synchronized
    fun canRedo(): Boolean = history.canRedo()

    /**
     * Encola un snapshot inmutable para guardado. Un único escritor FIFO garantiza
     * que una revisión anterior no pueda terminar sobrescribiendo una posterior.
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
            val failure = runCatching { BimNativeFileStore.save(directory, snapshot) }.exceptionOrNull()
            onComplete(snapshot.revision, failure)
        }
    }

    /** Cierra la sesión sin interrumpir guardados que ya están encolados. */
    override fun close() {
        if (closed.compareAndSet(false, true)) saveExecutor.shutdown()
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
