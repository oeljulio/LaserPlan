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
    val warning: String? = null
)

/** Error de lectura/escritura segura del almacenamiento nativo. */
class BimNativeFileStoreException(message: String, cause: Throwable? = null) : IOException(message, cause)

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
                return BimNativeLoad(decode(main), BimNativeLoadSource.MAIN)
            } catch (error: Exception) {
                mainFailure = error
            }
        }
        if (backupExists) {
            try {
                return BimNativeLoad(
                    decode(backup),
                    BimNativeLoadSource.BACKUP,
                    "El documento principal no es válido; se ha cargado la última copia íntegra. Los archivos no se han modificado."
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
        val existingMain = directory.resolve(MAIN_FILE_NAME)
        if (existsState(existingMain)) {
            val existingText = Files.readAllBytes(existingMain).toString(Charsets.UTF_8)
            BimNativeCodec.decode(existingText)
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

            if (mainValid == true) {
                val previous = Files.readAllBytes(main)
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
     * Migra explícitamente model.bim de v1 a v2. La copia v1 íntegra se conserva
     * como backup antes del reemplazo; cualquier fallo previo al rename deja
     * intacto el principal original. Devuelve false si ya estaba en v2.
     */
    @Synchronized
    fun migrateToV2(directory: Path): Boolean {
        val main = directory.resolve(MAIN_FILE_NAME)
        if (!existsState(main)) {
            throw BimNativeFileStoreException("No existe un documento principal que migrar.")
        }
        try {
            val original = Files.readAllBytes(main)
            val text = original.toString(Charsets.UTF_8)
            BimNativeCodec.decode(text)
            val version = BimNativeCodec.schemaVersionOf(text)
            if (version == BimNativeCodec.SCHEMA_VERSION) return false
            if (version != 1) {
                throw BimNativeFileStoreException("Versión nativa no migrable: " + version + ".")
            }
            val migrated = BimNativeCodec.migrateV1ToV2(text)
            BimNativeCodec.decode(migrated)
            val backup = directory.resolve(BACKUP_FILE_NAME)
            writeAtomic(backup, original)
            writeAtomic(main, migrated.toByteArray(Charsets.UTF_8))
            return true
        } catch (error: BimNativeFileStoreException) {
            throw error
        } catch (error: Exception) {
            throw BimNativeFileStoreException("No se pudo completar la migración nativa v1 a v2.", error)
        }
    }

    /**
     * Sustituye el destino mediante un único rename atómico. El parámetro mover
     * permite verificar que un fallo del proveedor nunca elimina el destino previo.
     *
     * @throws BimNativeFileStoreException si el proveedor no soporta el movimiento
     * atómico requerido o si el rename falla; el destino anterior no se borra aquí.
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
        }
    ) {
        try {
            mover(temporary, target)
            target.parent?.let(::forceDirectory)
        } catch (error: AtomicMoveNotSupportedException) {
            throw BimNativeFileStoreException(
                "El sistema de archivos no garantiza el movimiento atómico requerido.",
                error
            )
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
