package com.personal.laserplan.project

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/**
 * Error de almacenamiento del ciclo de proyecto (E/S, permisos, ruta inválida).
 *
 * Se usa para distinguir fallos de almacenamiento de fallos de formato o
 * validación del documento persistido.
 */
class ProjectStorageException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Almacenamiento de ficheros de proyecto por nombre lógico.
 *
 * Los nombres son identificadores simples sin separadores de ruta. Las
 * implementaciones deben escribir de forma atómica para que una interrupción
 * nunca deje un fichero de destino parcialmente sobrescrito.
 */
interface ProjectStorage {
    /**
     * Devuelve el contenido del fichero o null si no existe.
     */
    fun read(name: String): ByteArray?

    /**
     * Escribe [data] en [name] de forma atómica (temporal + sincronización +
     * reemplazo atómico). Si la escritura falla, el contenido previo de [name]
     * debe permanecer intacto.
     */
    fun writeAtomic(name: String, data: ByteArray)

    /**
     * Escribe [data] en [name] solo si [gate] autoriza la confirmación atómica
     * en el momento del reemplazo. Devuelve false si la escritura fue cancelada
     * antes de confirmar; en ese caso el fichero previo permanece intacto.
     *
     * Las implementaciones reales deben comprobar la puerta justo antes del
     * rename atómico (no solo al principio), para que una cancelación durante
     * la escritura del temporal impida la publicación en disco.
     */
    fun writeAtomicGuarded(
        name: String,
        data: ByteArray,
        gate: AtomicCommitGate
    ): Boolean {
        var written = false
        val committed = gate.commit {
            writeAtomic(name, data)
            written = true
        }
        return committed && written
    }

    /**
     * Elimina el fichero si existe. No falla si no existía.
     */
    fun delete(name: String)

    /**
     * Indica si el fichero existe.
     */
    fun exists(name: String): Boolean
}

/**
 * Almacenamiento privado basado en ficheros dentro de un directorio.
 *
 * No usa permisos de almacenamiento externo ni servicios: el directorio lo
 * proporciona la capa Android (`filesDir`) o un directorio temporal en tests.
 * Los ficheros temporales (`<name>.tmp`) nunca se consideran documentos
 * válidos y se ignoran al cargar.
 */
class AtomicFileStorage(
    private val directory: File
) : ProjectStorage {

    @Synchronized
    override fun read(name: String): ByteArray? {
        val file = resolve(name)
        if (!file.exists()) return null
        if (!file.isFile) {
            throw ProjectStorageException("La ruta '$name' no es un fichero")
        }
        return try {
            Files.readAllBytes(file.toPath())
        } catch (e: IOException) {
            throw ProjectStorageException("No se pudo leer '$name': ${e.message}", e)
        } catch (e: SecurityException) {
            throw ProjectStorageException("No se pudo leer '$name': ${e.message}", e)
        }
    }

    @Synchronized
    override fun writeAtomic(name: String, data: ByteArray) {
        writeInternal(name, data, gate = null)
    }

    @Synchronized
    override fun writeAtomicGuarded(
        name: String,
        data: ByteArray,
        gate: AtomicCommitGate
    ): Boolean = writeInternal(name, data, gate)

    private fun writeInternal(
        name: String,
        data: ByteArray,
        gate: AtomicCommitGate?
    ): Boolean {
        val target = resolve(name)
        val directoryPath = directory
        val temp = File(directoryPath, "$name.tmp")
        try {
            if (!directoryPath.exists() && !directoryPath.mkdirs()) {
                throw ProjectStorageException(
                    "No se pudo crear el directorio de proyectos: ${directoryPath.path}"
                )
            }
            if (!directoryPath.isDirectory) {
                throw ProjectStorageException(
                    "La ruta de proyectos no es un directorio: ${directoryPath.path}"
                )
            }
            FileOutputStream(temp, false).use { output ->
                output.write(data)
                output.flush()
                output.fd.sync()
            }
            val moveAction: () -> Unit = {
                try {
                    Files.move(
                        temp.toPath(),
                        target.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                    )
                    Unit
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(
                        temp.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                    Unit
                }
            }
            val committed = if (gate != null) {
                gate.commit(moveAction)
            } else {
                moveAction()
                true
            }
            if (!committed) {
                temp.delete()
                return false
            }
            syncDirectoryBestEffort(directoryPath)
            return true
        } catch (e: ProjectStorageException) {
            temp.delete()
            throw e
        } catch (e: IOException) {
            temp.delete()
            throw ProjectStorageException("No se pudo escribir '$name': ${e.message}", e)
        } catch (e: SecurityException) {
            temp.delete()
            throw ProjectStorageException("No se pudo escribir '$name': ${e.message}", e)
        }
    }

    @Synchronized
    override fun delete(name: String) {
        val file = resolve(name)
        if (!file.exists()) return
        try {
            if (!file.delete()) {
                throw ProjectStorageException("No se pudo eliminar '$name'")
            }
        } catch (e: SecurityException) {
            throw ProjectStorageException("No se pudo eliminar '$name': ${e.message}", e)
        }
    }

    @Synchronized
    override fun exists(name: String): Boolean = resolve(name).exists()

    /**
     * Intenta sincronizar la entrada de directorio tras el rename para
     * aumentar la durabilidad ante corte de energía. Es best-effort porque no
     * todos los proveedores de ficheros permiten abrir directorios.
     */
    private fun syncDirectoryBestEffort(directoryPath: File) {
        try {
            FileChannel.open(directoryPath.toPath(), StandardOpenOption.READ).use { channel ->
                channel.force(true)
            }
        } catch (_: IOException) {
            // El rename ya se completó; la sincronización de directorio es opcional.
        } catch (_: UnsupportedOperationException) {
            // Proveedor sin soporte para fsync de directorio.
        } catch (_: SecurityException) {
            // Entorno restringido sin permiso para abrir el directorio.
        }
    }

    private fun resolve(name: String): File {
        if (!isValidName(name)) {
            throw ProjectStorageException("Nombre de fichero de proyecto inválido: '$name'")
        }
        return File(directory, name)
    }

    private fun isValidName(name: String): Boolean =
        name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            name.indexOf('/') < 0 &&
            name.indexOf('\\') < 0 &&
            !name.contains("..") &&
            name.none { it.code < 0x20 || it.code == 0x7F }
}
