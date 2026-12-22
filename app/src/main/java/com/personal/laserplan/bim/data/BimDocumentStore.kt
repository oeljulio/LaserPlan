package com.personal.laserplan.bim.data

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.persistence.BimDocumentPersistence
import com.personal.laserplan.geometry.persistence.PlanPersistenceException
import com.personal.laserplan.project.ProjectStorage

enum class BimDocumentSource { MAIN, BACKUP, EMPTY }
data class BimDocumentLoad(val document: BimDocument, val source: BimDocumentSource, val warning: String? = null)

/**
 * Repositorio nativo BIM: valida antes de escribir, reemplaza atómicamente y
 * conserva el último principal íntegro. La carga no modifica archivos.
 */
class BimDocumentStore(private val storage: ProjectStorage) {
    @Synchronized fun load(): BimDocumentLoad {
        val main = storage.read(MAIN_FILE)
        val backup = storage.read(BACKUP_FILE)
        if (main == null && backup == null) return BimDocumentLoad(BimDocument.empty(), BimDocumentSource.EMPTY)
        var mainFailure: Exception? = null
        if (main != null) {
            try {
                return BimDocumentLoad(BimDocumentPersistence.decode(main.toString(Charsets.UTF_8)), BimDocumentSource.MAIN)
            } catch (error: Exception) { mainFailure = error }
        }
        if (backup != null) {
            try {
                return BimDocumentLoad(
                    BimDocumentPersistence.decode(backup.toString(Charsets.UTF_8)),
                    BimDocumentSource.BACKUP,
                    "El documento principal no es válido; se recuperó la última copia íntegra."
                )
            } catch (backupFailure: Exception) {
                throw BimDocumentStoreException(
                    "No se pudo recuperar el documento BIM. Principal: ${mainFailure?.message ?: "ausente"}. Copia: ${backupFailure.message ?: "inválida"}.",
                    backupFailure
                )
            }
        }
        throw BimDocumentStoreException("El documento BIM principal está dañado y no existe una copia válida.", mainFailure)
    }

    @Synchronized fun save(document: BimDocument) {
        val encoded = BimDocumentPersistence.encode(document)
        BimDocumentPersistence.decode(encoded)

        val previous = storage.read(MAIN_FILE)
        val backup = storage.read(BACKUP_FILE)
        val previousValid = previous?.let(::isValid)
        val backupValid = backup?.let(::isValid)

        // Nunca sustituir la única evidencia restante si todas las copias
        // existentes están dañadas. La recuperación debe ser explícita.
        if (previous != null && previousValid != true && backupValid != true) {
            throw BimDocumentStoreException(
                "No se puede guardar: el documento principal y su copia están dañados."
            )
        }
        if (previous == null && backup != null && backupValid != true) {
            throw BimDocumentStoreException(
                "No se puede guardar: la única copia existente está dañada."
            )
        }

        if (previous != null && previousValid == true) {
            storage.writeAtomic(BACKUP_FILE, previous)
        }
        storage.writeAtomic(MAIN_FILE, encoded.toByteArray(Charsets.UTF_8))
    }

    private fun isValid(bytes: ByteArray): Boolean = try {
        BimDocumentPersistence.decode(bytes.toString(Charsets.UTF_8))
        true
    } catch (_: Exception) {
        false
    }

    companion object {
        const val MAIN_FILE = "model.bim"
        const val BACKUP_FILE = "model.bim.bak"
    }
}
class BimDocumentStoreException(message: String, cause: Throwable? = null) : Exception(message, cause)
