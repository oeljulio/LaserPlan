package com.personal.laserplan.bim.project

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties

/** Mantiene abierto un único proyecto y su editor. */
class BimProjectsViewModel(
    private val store: BimProjectStore,
    private val preferences: BimDrawingPreferences? = null
) : ViewModel() {
    /** Biblioteca de tipos, común a todos los proyectos. */
    val library = BimLibrary(store.libraryDirectory)

    /** Proyecto abierto. */
    var current by mutableStateOf(store.current())
        private set

    /** Editor del proyecto abierto. */
    var editor by mutableStateOf(BimEditorViewModel(current.directory, preferences))
        private set

    /** Lista actualizada de proyectos. */
    fun list(): List<BimProject> = store.list()

    /** Guarda lo pendiente del proyecto actual y abre [id]. */
    fun open(id: String) {
        if (id == current.id) return
        val next = store.list().firstOrNull { it.id == id } ?: return
        editor.shutdown()
        store.select(id)
        editor = BimEditorViewModel(next.directory, preferences)
        current = next
    }

    /** Crea un proyecto y lo abre. */
    /** Crea y abre un proyecto; sin nombre recibe uno correlativo. */
    fun create(name: String) {
        val used = (store.list() + store.deleted()).map { it.name }.toSet()
        val chosen = name.trim().ifEmpty {
            generateSequence(1) { it + 1 }.map { "Proyecto $it" }.first { it !in used }
        }
        runCatching { store.create(chosen) }
            .onSuccess { open(it.id) }
            .onFailure { notice = "No se pudo crear el proyecto: " + it.message }
    }

    /** Renombra el proyecto abierto. */
    fun rename(name: String) {
        if (name.isBlank()) return
        runCatching { store.rename(current.id, name) }
            .onSuccess { current = current.copy(name = name.trim()) }
            .onFailure { notice = "No se pudo renombrar: " + it.message }
    }

    /** Resultado de la última copia, importación o borrado. */
    var notice by mutableStateOf<String?>(null)
        private set

    /** Guarda en [output] una copia del proyecto abierto. */
    fun export(output: OutputStream?) {
        notice = runCatching {
            // El archivo se cierra también cuando la copia no llega a escribirse.
            output.use {
            val document = editor.state.document
            check(editor.state.storageError == null) { "El proyecto no se pudo abrir; no se copia." }
            store.export(
                current.name, document,
                preferences?.exportProject(document.id.value) ?: Properties(),
                requireNotNull(output) { "No se pudo crear el archivo." },
                current.directory
            )
            }
            "Copia guardada."
        }.getOrElse { "No se pudo exportar: " + it.message }
    }

    /**
     * Guarda el proyecto abierto como otro proyecto, sin abrirlo, antes de que Claude
     * lo modifique. Devuelve el nombre de la copia; falla si no se pudo guardar.
     */
    fun backupForClaude(): String {
        val document = editor.state.document
        val bytes = ByteArrayOutputStream()
        store.export(
            current.name, document, preferences?.exportProject(document.id.value) ?: Properties(),
            bytes, current.directory
        )
        val (copy, copied, settings) = store.import(bytes.toByteArray().inputStream())
        val name = current.name + " (antes de Claude " +
            SimpleDateFormat("dd-MM HH:mm", Locale.ROOT).format(Date()) + ")"
        store.rename(copy.id, name)
        preferences?.importProject(copied.id.value, settings)
        listRevision++
        return name
    }

    /** Crea un proyecto desde una copia y lo abre. */
    fun import(input: InputStream?): Boolean {
        var imported = false
        notice = runCatching {
            val (project, document, settings) =
                store.import(requireNotNull(input) { "No se pudo leer el archivo." })
            preferences?.importProject(document.id.value, settings)
            open(project.id)
            imported = true
            "Importado «" + project.name + "»."
        }.getOrElse { "No se pudo importar: " + it.message }
        return imported
    }

    /** Cambia cada vez que entra o sale un proyecto de la papelera, para rehacer las listas. */
    var listRevision by mutableStateOf(0)
        private set

    /** Lleva a la papelera el proyecto abierto y abre el principal. */
    fun deleteCurrent() {
        val doomed = current
        if (doomed.id == BimProjectStore.MAIN_ID) return
        open(BimProjectStore.MAIN_ID)
        notice = runCatching {
            store.delete(doomed.id)
            listRevision++
            "«" + doomed.name + "» está en la papelera."
        }.getOrElse { "No se pudo borrar: " + it.message }
    }

    /** Proyectos en la papelera. */
    fun deleted(): List<BimProject> = store.deleted()

    /** Recupera un proyecto de la papelera. No lo abre: queda entre los recientes. */
    fun restore(id: String) {
        notice = runCatching {
            store.restore(id)
            listRevision++
            "Proyecto recuperado."
        }.getOrElse { "No se pudo recuperar: " + it.message }
    }

    override fun onCleared() {
        editor.shutdown()
        super.onCleared()
    }
}
