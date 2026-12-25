package com.personal.laserplan.bim.project

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.personal.laserplan.bim.presentation.BimEditorViewModel

/** Mantiene abierto un único proyecto y su editor. */
class BimProjectsViewModel(
    private val store: BimProjectStore,
    private val preferences: BimDrawingPreferences? = null
) : ViewModel() {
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
    fun create(name: String) {
        if (name.isBlank()) return
        open(store.create(name).id)
    }

    /** Renombra el proyecto abierto. */
    fun rename(name: String) {
        if (name.isBlank()) return
        store.rename(current.id, name)
        current = current.copy(name = name.trim())
    }

    override fun onCleared() {
        editor.shutdown()
        super.onCleared()
    }
}
