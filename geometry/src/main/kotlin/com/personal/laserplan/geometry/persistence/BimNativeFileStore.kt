package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.BimDocument
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.UUID

/** Procedencia de la carga del documento nativo. */
enum class BimNativeLoadSource { MAIN, BACKUP, EMPTY }

/** Resultado de carga; una recuperación desde backup nunca reescribe archivos implícitamente. */
data class BimNativeLoad(
    val document: BimDocument,
    val source: BimNativeLoadSource,
    val warning: String? = null,
    val schemaVersion: Int? = null
)

/** Error de lectura/escritura segura del almacenamiento nativo. */
class BimNativeFileStoreException(
    message: String,
    cause: Throwable? = null,
    val replacementCommitted: Boolean = false
) : IOException(message, cause)

/**
 * Almacenamiento local JVM del documento nativo BIM.
 *
 * Es independiente de Android. Usa temporal en el mismo directorio, fuerza los
 * bytes a disco y exige rename atómico; no degrada silenciosamente a una copia
 * no atómica. Los métodos se serializan dentro del proceso. La sesión BIM debe
 * mantener un único escritor lógico; AtomicFile/rename no sustituyen esa regla.
 */
object BimNativeFileStore {
    const val MAIN_FILE_NAME = "model.bim"
    const val BACKUP_FILE_NAME = "model.bim.bak"
    /** Copia permanente del último principal v2, creada al pasar a v3. */
    const val PRE_RUNS_FILE_NAME = "model.bim.v2"
    /** Comienzo del nombre con el que se conserva un principal que no se pudo leer. */
    const val UNREADABLE_PREFIX = "model.bim.ilegible-"

    /** Carga principal o backup válido; si todas las copias existentes fallan, rechaza sin mutarlas. */
    @Synchronized
    fun load(directory: Path): BimNativeLoad {
        val main = directory.resolve(MAIN_FILE_NAME)
        val backup = directory.resolve(BACKUP_FILE_NAME)
        val mainExists = existsState(main)
        val backupExists = existsState(backup)
        if (!mainExists && !backupExists) {
            return BimNativeLoad(BimDocument.empty(), BimNativeLoadSource.EMPTY)
        }

        var mainFailure: Exception? = null
        if (mainExists) {
            try {
                val text = Files.readAllBytes(main).toString(Charsets.UTF_8)
                return BimNativeLoad(
                    BimNativeCodec.decode(text), BimNativeLoadSource.MAIN,
                    schemaVersion = BimNativeCodec.schemaVersionOf(text)
                )
            } catch (error: Exception) {
                mainFailure = error
            }
        }
        if (backupExists) {
            try {
                return BimNativeLoad(
                    decode(backup),
                    BimNativeLoadSource.BACKUP,
                    "El documento principal no es válido; se ha cargado la última copia íntegra. Los archivos no se han modificado.",
                    BimNativeCodec.schemaVersionOf(Files.readAllBytes(backup).toString(Charsets.UTF_8))
                )
            } catch (backupFailure: Exception) {
                throw BimNativeFileStoreException(
                    "No existe una copia BIM válida. Principal: " +
                        (mainFailure?.message ?: "ausente") + "; backup: " +
                        (backupFailure.message ?: "inválido") + ".",
                    backupFailure
                )
            }
        }
        throw BimNativeFileStoreException(
            "El documento principal está dañado y no existe backup válido.",
            mainFailure
        )
    }

    /**
     * Guarda tras validar codificación y lectura. Conserva el último principal
     * íntegro como backup; si todas las copias existentes están dañadas, falla
     * sin sobrescribir la única evidencia restante.
     */
    @Synchronized
    fun save(directory: Path, document: BimDocument) {
        val selectedVersion = runCatching { load(directory).schemaVersion }.getOrNull()
        if (selectedVersion == 1) {
            throw BimNativeFileStoreException(
                "El documento v1 debe migrarse explícitamente antes de guardar."
            )
        }
        val existingMain = directory.resolve(MAIN_FILE_NAME)
        if (existsState(existingMain) && isValid(existingMain)) {
            val existingText = Files.readAllBytes(existingMain).toString(Charsets.UTF_8)
            if (BimNativeCodec.schemaVersionOf(existingText) == 1) {
                throw BimNativeFileStoreException(
                    "El documento está en v1; ejecute migrateToV2 explícitamente antes de guardar."
                )
            }
        }
        val encoded = BimNativeCodec.encode(document)
        BimNativeCodec.decode(encoded)
        try {
            Files.createDirectories(directory)
            val main = directory.resolve(MAIN_FILE_NAME)
            val backup = directory.resolve(BACKUP_FILE_NAME)
            val mainExists = existsState(main)
            val backupExists = existsState(backup)
            val mainValid = if (mainExists) isValid(main) else null
            val backupValid = if (backupExists) isValid(backup) else null

            if (mainExists && mainValid != true && backupValid != true) {
                throw BimNativeFileStoreException(
                    "No se puede guardar: el documento principal y su backup están dañados."
                )
            }
            if (!mainExists && backupExists && backupValid != true) {
                throw BimNativeFileStoreException(
                    "No se puede guardar: la única copia existente está dañada."
                )
            }

            // Un principal ilegible (dañado, o de una versión más nueva) se aparta antes de pisarlo.
            if (mainExists && mainValid != true) {
                writeAtomic(directory.resolve(UNREADABLE_PREFIX + UUID.randomUUID()), Files.readAllBytes(main))
            }

            if (mainValid == true) {
                val previous = Files.readAllBytes(main)
                val preRuns = directory.resolve(PRE_RUNS_FILE_NAME)
                if (!existsState(preRuns) &&
                    BimNativeCodec.schemaVersionOf(previous.toString(Charsets.UTF_8)) < BimNativeCodec.RUNS_SCHEMA_VERSION &&
                    BimNativeCodec.schemaVersionOf(encoded) >= BimNativeCodec.RUNS_SCHEMA_VERSION
                ) {
                    writeAtomic(preRuns, previous)
                }
                writeAtomic(backup, previous)
            }
            writeAtomic(main, encoded.toByteArray(Charsets.UTF_8))
        } catch (error: BimNativeFileStoreException) {
            throw error
        } catch (error: Exception) {
            throw BimNativeFileStoreException("No se pudo guardar el documento BIM de forma atómica.", error)
        }
    }

    /**
     * Migra explícitamente la copia válida que load() seleccionaría. Si la carga
     * procede del backup, el principal dañado se sustituye por v2 y el backup v1
     * se conserva íntegro. Abrir/leer nunca ejecuta esta operación.
     */
    @Synchronized
    fun migrateLoadedToV2(directory: Path): Boolean {
        val loaded = load(directory)
        val version = loaded.schemaVersion
            ?: throw BimNativeFileStoreException("No existe un documento nativo que migrar.")
        if (version >= BimNativeCodec.SCHEMA_VERSION) return false
        if (version != 1) {
            throw BimNativeFileStoreException("Versión nativa no migrable: " + version + ".")
        }
        try {
            val source = when (loaded.source) {
                BimNativeLoadSource.MAIN -> directory.resolve(MAIN_FILE_NAME)
                BimNativeLoadSource.BACKUP -> directory.resolve(BACKUP_FILE_NAME)
                BimNativeLoadSource.EMPTY -> throw BimNativeFileStoreException(
                    "No existe un documento nativo que migrar."
                )
            }
            val original = Files.readAllBytes(source)
            val migrated = BimNativeCodec.migrateV1ToV2(original.toString(Charsets.UTF_8))
            BimNativeCodec.decode(migrated)
            writeAtomic(directory.resolve(BACKUP_FILE_NAME), original)
            writeAtomic(directory.resolve(MAIN_FILE_NAME), migrated.toByteArray(Charsets.UTF_8))
            return true
        } catch (error: BimNativeFileStoreException) {
            throw error
        } catch (error: Exception) {
            throw BimNativeFileStoreException(
                "No se pudo completar la migración nativa v1 a v2.",
                error
            )
        }
    }

    /** Compatibilidad de API: migra la copia válida elegida por load(). */
    @Synchronized
    fun migrateToV2(directory: Path): Boolean = migrateLoadedToV2(directory)

    /**
     * Sustituye el destino mediante un único rename atómico. Si falla la
     * sincronización del directorio después del rename, informa expresamente
     * de que el contenido ya es visible y de que su durabilidad es incierta.
     */
    internal fun replaceAtomically(
        temporary: Path,
        target: Path,
        mover: (Path, Path) -> Path = { source, destination ->
            Files.move(
                source,
                destination,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING
            )
        },
        syncDirectory: (Path) -> Unit = ::forceDirectory
    ) {
        var replacementCommitted = false
        try {
            mover(temporary, target)
            replacementCommitted = true
            target.parent?.let(syncDirectory)
        } catch (error: Exception) {
            val message = when {
                replacementCommitted ->
                    "El archivo fue sustituido atómicamente, pero falló la sincronización del directorio; el cambio es visible y su durabilidad ante un corte de energía es incierta."
                error is AtomicMoveNotSupportedException ->
                    "El sistema de archivos no garantiza el movimiento atómico requerido."
                else ->
                    "No se pudo sustituir el archivo de forma atómica; el destino anterior permanece."
            }
            throw BimNativeFileStoreException(message, error, replacementCommitted)
        }
    }

    private fun existsState(path: Path): Boolean = when {
        Files.exists(path) -> true
        Files.notExists(path) -> false
        else -> throw BimNativeFileStoreException("No se pudo determinar de forma segura si existe " + path.fileName + ".")
    }

    /** Sincroniza metadatos del directorio después del rename atómico. */
    private fun forceDirectory(directory: Path) {
        FileChannel.open(directory, StandardOpenOption.READ).use { channel -> channel.force(true) }
    }

    private fun decode(path: Path): BimDocument =
        BimNativeCodec.decode(Files.readAllBytes(path).toString(Charsets.UTF_8))

    private fun isValid(path: Path): Boolean = try {
        decode(path)
        true
    } catch (_: Exception) {
        false
    }

    private fun writeAtomic(target: Path, bytes: ByteArray) {
        val temporary = target.resolveSibling(target.fileName.toString() + ".tmp-" + UUID.randomUUID())
        try {
            FileChannel.open(
                temporary,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE
            ).use { channel ->
                val buffer = ByteBuffer.wrap(bytes)
                while (buffer.hasRemaining()) channel.write(buffer)
                channel.force(true)
            }
            replaceAtomically(temporary, target)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
}
