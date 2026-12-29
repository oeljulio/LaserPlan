package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimVisibility
import com.personal.laserplan.geometry.bim.BimVisibilityCategory
import com.personal.laserplan.geometry.bim.BimWallRuns

/** Último cálculo de lo oculto: la interfaz lo pide en cada fotograma. */
private object HiddenMemo {
    private var document: BimDocument? = null
    private var visibility: BimVisibility? = null
    private var ids: Set<String> = emptySet()

    @Synchronized
    fun of(next: BimDocument, shown: BimVisibility): Set<String> {
        if (next !== document || shown != visibility) {
            ids = shown.hiddenIds(next)
            document = next
            visibility = shown
        }
        return ids
    }
}

/** Identificadores que las vistas no deben dibujar ni dejar tocar. */
internal val BimEditorUiState.hiddenIds: Set<String>
    get() = if (visibility.isEmpty) emptySet() else HiddenMemo.of(document, visibility)

/** Lo que está tocado y se puede ocultar; en un muro, todos sus tramos. */
private fun BimEditorViewModel.selectedIds(): List<String> {
    val wall = state.selectedWallId?.takeIf { state.document.wall(it) != null }
    if (wall != null) return BimWallRuns.of(state.document, wall).wallIds.map { it.value }
    return listOfNotNull(
        state.selectedOpeningId?.value ?: state.selectedElementId?.value
            ?: state.selectedSlabId?.value ?: state.selectedFoundation
    )
}

/** Oculta lo tocado, o con [alike] todos los elementos iguales a él. No cambia el modelo. */
fun BimEditorViewModel.hideSelection(alike: Boolean) {
    val ids = selectedIds()
    if (ids.isEmpty()) return
    val shown = state.visibility
    val types = if (alike) ids.mapNotNull { BimVisibility.typeKey(state.document, it) } else emptyList()
    val next = if (types.isEmpty()) shown.copy(elements = shown.elements + ids)
    else shown.copy(types = shown.types + types)
    selectWall(null)
    if (state.openView != null) {
        changeView { it.copy(hiddenModel = next.categories, hiddenTypes = next.types, hiddenIds = next.elements) }
        return
    }
    state = state.copy(visibility = next, message = "Oculto. Recupéralo en «Mostrar todo».")
}

/** Muestra u oculta una categoría entera en todas las plantas. */
fun BimEditorViewModel.toggleCategory(category: BimVisibilityCategory) {
    val shown = state.visibility
    val categories = if (category in shown.categories) shown.categories - category else shown.categories + category
    selectWall(null)
    if (state.openView != null) {
        changeView { it.copy(hiddenModel = categories) }
        return
    }
    state = state.copy(visibility = shown.copy(categories = categories))
}

/** Vuelve a mostrar todo lo oculto. */
fun BimEditorViewModel.showAll() {
    if (state.openView != null) {
        changeView { it.showingAll() }
        return
    }
    state = state.copy(visibility = BimVisibility(), message = "Todo visible.")
}
