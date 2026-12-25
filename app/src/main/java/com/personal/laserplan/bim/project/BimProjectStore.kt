package com.personal.laserplan.bim.project

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

/** Proyecto BIM local: identidad, nombre visible y carpeta de su documento. */
data class BimProject(val id: String, val name: String, val directory: Path)

/**
 * Proyectos BIM dentro del almacenamiento privado [root]. El proyecto
 * [MAIN_ID] es la carpeta `bim` que ya existía: no se mueve ni se copia.
 * Los demás viven en `bim-projects/<uuid>`. No borra ningún proyecto.
 */
class BimProjectStore(private val root: Path) {
    private val projects: Path get() = root.resolve("bim-projects")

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
    }
}
