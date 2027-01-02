package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimTag
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimPrintView
import com.personal.laserplan.geometry.bim.BimPrintZone
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimViewPick
import com.personal.laserplan.geometry.bim.BimVisibility

/** Vista de impresión abierta sobre la planta del modelo. */
data class BimOpenView(
    val viewId: String,
    /** Vista a la que se vuelve si se deshace la copia que se está editando. */
    val originalId: String,
    /** Lámina y posición desde las que se abrió; sin lámina, se abrió desde la lista. */
    val sheetId: String? = null,
    val index: Int = 0,
    /** Ya se decidió cambiarla en todos los sitios donde está. */
    val everywhere: Boolean = false,
    /** Hay un cambio esperando esa decisión. */
    val asking: Boolean = false,
    /** Ya se ha encuadrado en la pantalla. */
    val framed: Boolean = false,
    /** Se ven los tiradores del recuadro. */
    val handles: Boolean = false,
    /** Recuadro mientras se arrastra un tirador, aún sin guardar. */
    val zonePreview: BimPrintZone? = null
)

/** Lo que se veía en el modelo, para recuperarlo al cerrar la vista. */
internal class BimModelSnapshot(
    val levelId: BimLevelId,
    val visibility: BimVisibility,
    val viewport: BimViewportTransform
)

/** Las plantas, cubiertas incluidas, se editan sobre el modelo; ni cuadros, ni alzados, ni emplazamiento. */
val BimViewKind.opensOnPlan: Boolean get() = !isTable && !isVertical && this != BimViewKind.SITE && this != BimViewKind.SPATIAL

/** La vista abierta, tal como está guardada. */
fun BimEditorViewModel.openDrawingView(): BimDrawingView? = state.openView?.let { sheets.view(it.viewId) }

/** Recuadro de la vista abierta en la obra, con el que se está arrastrando si lo hay. */
fun BimEditorViewModel.viewArea(current: BimEditorUiState = state): BimPrintView? {
    val open = current.openView ?: return null
    val view = sheets.view(open.viewId) ?: return null
    val zone = open.zonePreview ?: view.zone ?: return null
    return BimPrintView(view.name, zone = zone, rotationDegrees = view.rotationDegrees)
}

/** Abre una vista sobre la planta; [sheetId] e [index] dicen desde qué lámina. */
fun BimEditorViewModel.openView(viewId: String, sheetId: String? = null, index: Int = 0) {
    val view = sheets.view(viewId) ?: return
    val level = state.document.level(BimLevelId(view.levelId))
    if (!view.kind.opensOnPlan || level == null) {
        state = state.copy(message = "«${view.name}» no se puede abrir sobre la planta.")
        return
    }
    closeVertical()
    closeView()
    closeSpatialView()
    val snapshot = BimModelSnapshot(state.activeLevelId, state.visibility, state.viewport)
    setTool(BimEditorTool.SELECT)
    selectWall(null)
    goToLevel(level.id)
    beforeView = snapshot
    viewHistory = BimViewHistory(this)
    state = state.copy(openView = BimOpenView(view.id, view.id, sheetId, index), message = view.name)
    syncOpenView()
}

/** Vuelve al modelo tal como se veía. */
fun BimEditorViewModel.closeView() {
    if (state.openView == null) return
    val snapshot = beforeView
    beforeView = null
    viewHistory = null
    pendingViewChange = null
    setTool(BimEditorTool.SELECT)
    selectWall(null)
    state = state.copy(
        openView = null, ownedDrafting = sheets.ownedIds, viewCutHeightMm = null,
        visibility = snapshot?.visibility ?: BimVisibility(), message = "Sin selección."
    )
    if (snapshot != null) {
        goToLevel(snapshot.levelId)
        state = state.copy(viewport = snapshot.viewport)
    }
}

/** La pantalla enseña lo que dice la vista: lo oculto, sus cotas y sus textos. */
internal fun BimEditorViewModel.syncOpenView() {
    val open = state.openView ?: return
    val viewId = open.sheetId?.let { sheets.sheet(it)?.placements?.getOrNull(open.index)?.viewId }
        ?: open.viewId.takeIf { sheets.view(it) != null } ?: open.originalId
    val view = sheets.view(viewId)
    // Deshacer puede quitar la vista o su planta.
    if (view == null || view.levelId != state.activeLevelId.value) {
        closeView()
        return
    }
    val document = state.document
    val hidden = view.hidden(document)
    val owned = sheets.ownedIds
    val unseen = document.draftingItems().filter { item ->
        when (item) {
            is BimDimensionLine -> !view.showsNote(item.id.value, owned) ||
                BimPrintCategory.DIMENSIONS in view.hiddenCategories ||
                listOf(item.from, item.to).any { BimViewPick.anchorHidden(document, it, hidden) }
            is BimDraftingText -> !view.showsNote(item.id.value, owned) ||
                BimPrintCategory.TEXTS in view.hiddenCategories
            is BimTag -> !view.showsNote(item.id.value, owned) ||
                BimPrintCategory.TEXTS in view.hiddenCategories || !view.tags || item.targetId in hidden
            else -> false
        }
    }.map { it.id.value }.toSet()
    state = state.copy(
        openView = open.copy(viewId = view.id), ownedDrafting = unseen,
        visibility = view.visibility(), viewCutHeightMm = view.cutHeightMm ?: state.generalCutHeightMm
    )
}

/** Las cotas y textos creados con una vista abierta son de esa vista. */
internal fun BimEditorViewModel.adoptIntoOpenView(before: BimDocument, after: BimDocument) {
    val view = openDrawingView() ?: return
    val known = before.draftingItems().map { it.id }.toSet()
    val made = after.draftingItems().filter {
        it.id !in known && (it is BimDimensionLine || it is BimDraftingText || it is BimTag)
    }
    val previous = sheets
    if (made.isNotEmpty()) {
        var next = previous.withView(view.copy(draftingIds = view.draftingIds + made.map { it.id.value }))
        made.filterIsInstance<BimDraftingText>().filter { it.id.value !in next.textScales }
            .forEach { next = next.withTextScale(it.id.value, view.scale) }
        val recording = recordingStep
        recordingStep = true
        updateSheets(next)
        recordingStep = recording
    }
    if (!recordingStep) viewHistory?.push(previous, sheets, 1)
}

/** Escala con la que se escribe un texto ahora. */
internal fun BimEditorViewModel.noteScale(): Int = openDrawingView()?.scale ?: state.planSettings.scale

/** Deshace en la vista abierta lo hecho en ella; en el modelo, lo último. */
fun BimEditorViewModel.undoHere() {
    viewHistory?.let { selectWall(null); it.undo() } ?: undo()
}

fun BimEditorViewModel.redoHere() {
    viewHistory?.let { selectWall(null); it.redo() } ?: redo()
}

private fun BimEditorViewModel.mustAsk(): Boolean {
    val open = state.openView ?: return false
    return !open.everywhere && sheets.usage(open.viewId) > 1
}

/** Cambia cómo se dibuja la vista abierta; si está en más sitios, antes se pregunta dónde. */
fun BimEditorViewModel.changeView(next: (BimDrawingView) -> BimDrawingView) {
    val view = openDrawingView() ?: return
    val action: (BimDrawingView, (BimDraftingId) -> BimDraftingId) -> Unit = { target, _ ->
        updateSheets(sheets.withView(next(target)))
    }
    if (mustAsk()) {
        pendingViewChange = action
        state = state.copy(openView = state.openView?.copy(asking = true, zonePreview = null))
    } else {
        viewHistory?.record { action(view) { it } }
        state = state.copy(openView = state.openView?.copy(zonePreview = null))
    }
}

private fun BimEditorViewModel.changesNotes(command: BimCommand): Boolean = when (command) {
    is BimCommand.PutDrafting ->
        command.value is BimDimensionLine || command.value is BimDraftingText || command.value is BimTag
    is BimCommand.RemoveDrafting -> state.document.draftingItems()
        .any { it.id == command.id && (it is BimDimensionLine || it is BimDraftingText || it is BimTag) }
    is BimCommand.Batch -> command.commands.any { changesNotes(it) }
    else -> false
}

/** En una copia de la vista las cotas y textos tienen otro identificador. */
private fun moved(command: BimCommand, id: (BimDraftingId) -> BimDraftingId): BimCommand = when (command) {
    is BimCommand.PutDrafting -> when (val item = command.value) {
        is BimDimensionLine -> BimCommand.PutDrafting(item.copy(id = id(item.id)))
        is BimDraftingText -> BimCommand.PutDrafting(item.copy(id = id(item.id)))
        is BimTag -> BimCommand.PutDrafting(item.copy(id = id(item.id)))
        else -> command
    }
    is BimCommand.RemoveDrafting -> BimCommand.RemoveDrafting(id(command.id))
    is BimCommand.Batch -> BimCommand.Batch(command.commands.map { moved(it, id) })
    else -> command
}

/** Deja en espera un cambio de cotas o textos de una vista que está en más sitios. */
internal fun BimEditorViewModel.holdSharedViewChange(command: BimCommand, message: String): Boolean {
    if (recordingStep || !mustAsk() || !changesNotes(command)) return false
    pendingViewChange = { _, id -> runWallCommand(moved(command, id), message) }
    state = state.copy(openView = state.openView?.copy(asking = true))
    return true
}

/** Aplica el cambio en espera: en una copia propia o en todos los sitios. */
fun BimEditorViewModel.resolveViewChange(copy: Boolean) {
    val open = state.openView ?: return
    val action = pendingViewChange
    pendingViewChange = null
    val view = openDrawingView() ?: return
    state = state.copy(openView = open.copy(asking = false, everywhere = !copy))
    if (!copy) {
        viewHistory?.record { action?.invoke(view) { it } }
        return
    }
    val made = if (open.sheetId != null) sheets.detached(state.document, open.sheetId, open.index)
    else sheets.duplicated(state.document, view.id)
    if (made == null) return
    selectWall(null)
    state = state.copy(selectedDimensionId = null, selectedTextId = null)
    viewHistory?.record {
        state = state.copy(openView = state.openView?.copy(viewId = made.viewId))
        updateSheets(made.set)
        addViewNotes(made.notes, "Vista duplicada.")
        made.set.view(made.viewId)?.let { target -> action?.invoke(target) { made.ids[it] ?: it } }
    }
}

/** Descarta el cambio que estaba esperando. */
fun BimEditorViewModel.cancelViewChange() {
    pendingViewChange = null
    state = state.copy(openView = state.openView?.copy(asking = false, zonePreview = null))
}

/** Si [point] queda fuera del recuadro, donde no se trabaja. */
internal fun BimEditorViewModel.outsideOpenView(point: BimPoint2): Boolean =
    viewArea()?.let { !it.contains(point) } == true

/** Tocar el borde del recuadro enseña sus tiradores; tocar en otra parte los quita. */
internal fun BimEditorViewModel.tapOnViewBorder(point: BimPoint2, toleranceMm: Double): Boolean {
    val open = state.openView ?: return false
    val area = viewArea() ?: return false
    val corners = area.corners()
    val near = state.activeTool == BimEditorTool.SELECT && corners.indices.any {
        BimViewPick.distance(point, corners[it], corners[(it + 1) % corners.size]) <= toleranceMm * 0.6
    }
    if (near) selectWall(null)
    if (near != open.handles) state = state.copy(openView = open.copy(handles = near))
    return near
}

/**
 * Lleva el tirador [handle] a [point]: de 0 a 3 son las esquinas y de 4 a 7 los lados,
 * abajo, derecha, arriba e izquierda.
 */
fun BimEditorViewModel.dragViewHandle(handle: Int, point: BimPoint2) {
    val open = state.openView ?: return
    val view = openDrawingView() ?: return
    val zone = view.zone ?: return
    val at = BimPrintView.turned(point, -view.rotationDegrees)
    val side = BimPrintView.MINIMUM_SIDE_MM
    val left = handle == 0 || handle == 3 || handle == 7
    val right = handle == 1 || handle == 2 || handle == 5
    val bottom = handle == 0 || handle == 1 || handle == 4
    val top = handle == 2 || handle == 3 || handle == 6
    val next = BimPrintZone(
        if (left) minOf(at.xMm, zone.maxXmm - side) else zone.minXmm,
        if (bottom) minOf(at.yMm, zone.maxYmm - side) else zone.minYmm,
        if (right) maxOf(at.xMm, zone.minXmm + side) else zone.maxXmm,
        if (top) maxOf(at.yMm, zone.minYmm + side) else zone.maxYmm
    )
    state = state.copy(openView = open.copy(zonePreview = next))
}

/** Guarda el recuadro arrastrado. */
fun BimEditorViewModel.dropViewHandle() {
    val zone = state.openView?.zonePreview ?: return
    changeView { it.copy(zone = zone) }
}

fun BimEditorViewModel.cancelViewHandle() {
    if (state.openView?.zonePreview != null) state = state.copy(openView = state.openView?.copy(zonePreview = null))
}

/** Encuadra la vista al abrirla: su recuadro o la planta entera. */
fun BimEditorViewModel.frameView(widthPx: Double, heightPx: Double, paddingPx: Double) {
    val open = state.openView ?: return
    val corners = viewArea()?.corners().orEmpty()
    if (corners.isEmpty()) fitViewport(widthPx, heightPx, paddingPx)
    else state = state.copy(
        viewport = BimViewportTransform.fitToBounds(
            corners.minOf { it.xMm }, corners.minOf { it.yMm },
            corners.maxOf { it.xMm }, corners.maxOf { it.yMm },
            widthPx, heightPx, paddingPx
        )
    )
    state = state.copy(openView = open.copy(framed = true))
}
