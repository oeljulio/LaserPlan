package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimHiddenEntry
import com.personal.laserplan.geometry.bim.BimLevelId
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

/** Identificadores que las plantas no deben dibujar ni dejar tocar: lo oculto y lo fuera de rango. */
internal val BimEditorUiState.hiddenIds: Set<String>
    get() = if (rangeHidden.isEmpty()) modelHiddenIds else modelHiddenIds + rangeHidden

/** Solo lo oculto a mano; el 3D no tiene rango de planta. */
internal val BimEditorUiState.modelHiddenIds: Set<String>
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
    keepInVertical(next)
    state = state.copy(visibility = next, message = "Oculto. Recupéralo en «Visibilidad».")
}

/** Lo que enseña una vista guardada. */
internal fun BimDrawingView.visibility() =
    BimVisibility(hiddenModel, hiddenTypes, hiddenIds, hiddenLevels, axes3d, levels3d)

/** Aplica un cambio de visibilidad a lo que se ve: la vista abierta o el modelo. */
private fun BimEditorViewModel.applyVisibility(next: BimVisibility) {
    selectWall(null)
    if (state.openView != null) {
        changeView {
            it.copy(
                hiddenModel = next.categories, hiddenTypes = next.types, hiddenIds = next.elements,
                hiddenLevels = next.levels, axes3d = next.axes3d, levels3d = next.levelLines3d
            )
        }
        return
    }
    keepInVertical(next)
    state = state.copy(visibility = next)
}

/** El alzado o la sección abiertos guardan lo que se oculta en ellos. */
private fun BimEditorViewModel.keepInVertical(next: BimVisibility) {
    val view = vertical?.let { sheets.view(it.viewId) } ?: return
    updateSheets(
        sheets.withView(
            view.copy(
                hiddenModel = next.categories, hiddenTypes = next.types, hiddenIds = next.elements,
                hiddenLevels = next.levels
            )
        )
    )
}

/** Muestra u oculta una planta entera. */
fun BimEditorViewModel.toggleLevelVisibility(id: BimLevelId) {
    val shown = state.visibility
    applyVisibility(
        shown.copy(levels = if (id.value in shown.levels) shown.levels - id.value else shown.levels + id.value)
    )
}

/** Dibuja o quita los ejes de la vista 3D. */
fun BimEditorViewModel.toggle3dAxes() = applyVisibility(state.visibility.copy(axes3d = !state.visibility.axes3d))

/** Dibuja o quita los niveles de la vista 3D. */
fun BimEditorViewModel.toggle3dLevelLines() =
    applyVisibility(state.visibility.copy(levelLines3d = !state.visibility.levelLines3d))

/** Recupera solo lo de una fila de la lista de ocultos. */
fun BimEditorViewModel.showHidden(entry: BimHiddenEntry) {
    val shown = state.visibility
    applyVisibility(shown.copy(types = shown.types - entry.types, elements = shown.elements - entry.elements))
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
    keepInVertical(shown.copy(categories = categories))
    state = state.copy(visibility = shown.copy(categories = categories))
}

/** Vuelve a mostrar todo lo oculto. */
fun BimEditorViewModel.showAll() {
    if (state.openView != null) {
        changeView { it.showingAll() }
        return
    }
    val shown = state.visibility
    keepInVertical(BimVisibility())
    state = state.copy(
        visibility = BimVisibility(axes3d = shown.axes3d, levelLines3d = shown.levelLines3d),
        message = "Todo visible."
    )
}
