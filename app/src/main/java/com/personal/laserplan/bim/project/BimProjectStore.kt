package com.personal.laserplan.bim.project

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import com.personal.laserplan.geometry.persistence.BimSheetCodec
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Proyecto BIM local: identidad, nombre visible y carpeta de su documento. */
data class BimProject(val id: String, val name: String, val directory: Path)

/**
 * Proyectos BIM dentro del almacenamiento privado [root]. El proyecto
 * [MAIN_ID] es la carpeta `bim` que ya existía: no se mueve ni se copia.
 * Los demás viven en `bim-projects/<uuid>`. No borra ningún proyecto.
 */
class BimProjectStore(private val root: Path) {
    private val projects: Path get() = root.resolve("bim-projects")

    /** Carpeta de la biblioteca de tipos, común a todos los proyectos. */
    val libraryDirectory: Path get() = root.resolve("bim-library")

    /** El principal primero y el resto ordenados por nombre. */
    fun list(): List<BimProject> {
        val others = if (Files.isDirectory(projects)) {
            Files.newDirectoryStream(projects).use { stream ->
                stream.filter { Files.isDirectory(it) }.map { project(it.fileName.toString()) }
            }
        } else emptyList()
        return listOf(project(MAIN_ID)) + others.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
    }

    /** Proyecto abierto la última vez; el principal si no hay o ya no existe. */
    fun current(): BimProject {
        val id = read(projects.resolve(CURRENT_FILE))
        return list().firstOrNull { it.id == id } ?: project(MAIN_ID)
    }

    /** Recuerda [id] como proyecto abierto. */
    fun select(id: String) = write(projects.resolve(CURRENT_FILE), id)

    /** Crea un proyecto vacío con [name]. */
    fun create(name: String): BimProject {
        val id = UUID.randomUUID().toString()
        Files.createDirectories(directory(id))
        rename(id, name)
        return project(id)
    }

    /** Cambia solo el nombre visible; el documento no se toca. */
    fun rename(id: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) throw IOException("El nombre del proyecto no puede estar vacío.")
        write(directory(id).resolve(NAME_FILE), clean)
    }

    private val trash: Path get() = root.resolve("bim-trash")

    /** Lleva el proyecto a la papelera sin destruir sus archivos. El principal no se borra. */
    fun delete(id: String) {
        if (id == MAIN_ID) throw IOException("El proyecto principal no se puede borrar.")
        Files.createDirectories(trash)
        Files.move(projects.resolve(id), trash.resolve(id), StandardCopyOption.ATOMIC_MOVE)
    }

    /** Proyectos en la papelera. */
    fun deleted(): List<BimProject> = if (Files.isDirectory(trash)) {
        Files.newDirectoryStream(trash).use { stream ->
            stream.filter { Files.isDirectory(it) }.map {
                BimProject(it.fileName.toString(), read(it.resolve(NAME_FILE)) ?: "Proyecto sin nombre", it)
            }
        }.sortedBy { it.name.lowercase() }
    } else emptyList()

    /** Saca un proyecto de la papelera. */
    fun restore(id: String) {
        Files.createDirectories(projects)
        Files.move(trash.resolve(id), projects.resolve(id), StandardCopyOption.ATOMIC_MOVE)
    }

    /** Escribe en [output] una copia completa: nombre, plano y ajustes. */
    fun export(
        name: String, document: BimDocument, settings: Properties, output: OutputStream, directory: Path? = null
    ) {
        ZipOutputStream(output).use { zip ->
            fun entry(file: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(file))
                zip.write(bytes)
                zip.closeEntry()
            }
            entry(NAME_FILE, name.toByteArray(Charsets.UTF_8))
            entry(BimNativeFileStore.MAIN_FILE_NAME, BimNativeCodec.encode(document).toByteArray(Charsets.UTF_8))
            val values = ByteArrayOutputStream().also { settings.store(it, null) }
            entry(SETTINGS_FILE, values.toByteArray())
            directory?.resolve(BimSheetCodec.FILE_NAME)?.takeIf { Files.isRegularFile(it) }
                ?.let { entry(BimSheetCodec.FILE_NAME, Files.readAllBytes(it)) }
        }
    }

    /**
     * Crea un proyecto nuevo a partir de una copia. El plano se valida antes de
     * crear nada y nunca se sobrescribe otro proyecto.
     */
    fun import(input: InputStream): Triple<BimProject, BimDocument, Properties> {
        val entries = HashMap<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val next = zip.nextEntry ?: break
                if (next.name !in COPY_FILES) continue
                val bytes = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    bytes.write(buffer, 0, count)
                    if (bytes.size() > MAX_ENTRY_BYTES) throw IOException("La copia es demasiado grande.")
                }
                entries[next.name] = bytes.toByteArray()
            }
        }
        val text = entries[BimNativeFileStore.MAIN_FILE_NAME]?.toString(Charsets.UTF_8)
            ?: throw IOException("El archivo no es una copia de LaserPlan.")
        val original = BimNativeCodec.decode(text)
        val document = original.withNewIdentity()
        val settings = Properties()
        entries[SETTINGS_FILE]?.let { bytes ->
            // Las preferencias de la copia pasan a la identidad nueva.
            val saved = Properties().apply { load(bytes.inputStream()) }
            val suffix = "." + original.id.value
            saved.stringPropertyNames().filter { it.endsWith(suffix) }.forEach {
                settings.setProperty(it.removeSuffix(suffix) + "." + document.id.value, saved.getProperty(it))
            }
        }
        // Unas láminas ilegibles no impiden recuperar el edificio: su archivo se conserva tal
        // cual y la pantalla de láminas avisa de que no se pueden leer.
        val sheets = entries[BimSheetCodec.FILE_NAME]
        val name = entries[NAME_FILE]?.toString(Charsets.UTF_8)?.trim().orEmpty()
        val project = create(name.ifEmpty { "Proyecto importado" })
        BimNativeFileStore.save(project.directory, document)
        sheets?.let { Files.write(project.directory.resolve(BimSheetCodec.FILE_NAME), it) }
        return Triple(project, document, settings)
    }

    private fun directory(id: String): Path = if (id == MAIN_ID) root.resolve("bim") else projects.resolve(id)

    private fun project(id: String): BimProject {
        val fallback = if (id == MAIN_ID) "Mi proyecto" else "Proyecto sin nombre"
        return BimProject(id, read(directory(id).resolve(NAME_FILE)) ?: fallback, directory(id))
    }

    private fun read(file: Path): String? =
        if (Files.isRegularFile(file)) {
            Files.readAllBytes(file).toString(Charsets.UTF_8).trim().ifEmpty { null }
        } else null

    private fun write(file: Path, text: String) {
        Files.createDirectories(file.parent)
        val temporary = file.resolveSibling(file.fileName.toString() + ".tmp")
        Files.write(temporary, text.toByteArray(Charsets.UTF_8))
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    companion object {
        /** Identidad del proyecto que ya existía antes de haber varios. */
        const val MAIN_ID = "principal"
        private const val NAME_FILE = "name.txt"
        private const val CURRENT_FILE = "current.txt"
        private const val SETTINGS_FILE = "settings.properties"
        private const val MAX_ENTRY_BYTES = 64 * 1024 * 1024
        private val COPY_FILES =
            setOf(NAME_FILE, BimNativeFileStore.MAIN_FILE_NAME, SETTINGS_FILE, BimSheetCodec.FILE_NAME)
    }
}
