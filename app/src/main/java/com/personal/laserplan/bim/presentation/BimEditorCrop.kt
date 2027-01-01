package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimClipBox
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimSheetSet
import com.personal.laserplan.geometry.bim.BimSpatialSetup
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimVisibility

// Recorte de la vista 3D y vistas 3D guardadas. Nada de esto cambia el edificio.

/** Vista 3D abierta y lo que se veía antes, para recuperarlo al salir. */
data class BimOpen3D(
    val viewId: String,
    /** Distinto en cada apertura: la pantalla coloca la cámara al verlo cambiar. */
    val request: Long,
    val visibilityBefore: BimVisibility,
    val cropBefore: com.personal.laserplan.geometry.bim.BimCrop
)

/** Pone o quita la caja de recorte; al ponerla se muestran sus caras. */
fun BimEditorViewModel.setCropBox(box: BimClipBox?) {
    state = state.copy(
        crop3d = state.crop3d.copy(box = box),
        cropHandles = box != null && (state.cropHandles || state.crop3d.box == null)
    )
}

/** Muestra u oculta las caras arrastrables de la caja. */
fun BimEditorViewModel.showCropHandles(show: Boolean) {
    state = state.copy(cropHandles = show && state.crop3d.box != null)
}

/** Dibuja el terreno solo dentro de la parcela, o entero. */
fun BimEditorViewModel.setTerrainInParcel(inside: Boolean) {
    state = state.copy(crop3d = state.crop3d.copy(terrainInParcel = inside))
}

/** Guarda como vista nueva lo que se ve en 3D: cámara, recorte y ocultos. */
fun BimEditorViewModel.saveSpatialView(camera: BimOrbitCamera) {
    val used = sheets.views.map { it.name }.toSet()
    val name = generateSequence(1) { it + 1 }.map { "Vista 3D $it" }.first { it !in used }
    val view = spatialView(BimSheetSet.newId(), name, camera)
    updateSheets(sheets.copy(views = sheets.views + view))
    state = state.copy(
        open3d = BimOpen3D(
            view.id, state.open3d?.request ?: 0L,
            state.open3d?.visibilityBefore ?: state.visibility,
            state.open3d?.cropBefore ?: state.crop3d
        ),
        message = "«$name» guardada en Vistas."
    )
}

/** Sustituye la vista 3D abierta por lo que se ve ahora. */
fun BimEditorViewModel.updateSpatialView(camera: BimOrbitCamera) {
    val open = state.open3d ?: return
    val saved = sheets.view(open.viewId) ?: return
    updateSheets(sheets.withView(spatialView(saved.id, saved.name, camera)))
    state = state.copy(message = "«${saved.name}» actualizada.")
}

private fun BimEditorViewModel.spatialView(id: String, name: String, camera: BimOrbitCamera) = BimDrawingView(
    id, name, BimViewKind.SPATIAL, state.activeLevelId.value,
    hiddenIds = state.visibility.elements, hiddenTypes = state.visibility.types,
    hiddenModel = state.visibility.categories, spatial = BimSpatialSetup(camera, state.crop3d),
    hiddenLevels = state.visibility.levels, axes3d = state.visibility.axes3d,
    levels3d = state.visibility.levelLines3d
)

/** Abre una vista 3D guardada: su recorte y sus ocultos; la cámara la coloca la pantalla. */
fun BimEditorViewModel.openSpatialView(viewId: String) {
    val view = sheets.view(viewId) ?: return
    val setup = view.spatial ?: return
    closeView()
    val previous = state.open3d
    val before = previous?.visibilityBefore ?: state.visibility
    val cropBefore = previous?.cropBefore ?: state.crop3d
    setTool(BimEditorTool.SELECT)
    selectWall(null)
    state = state.copy(
        visibility = view.visibility(),
        crop3d = setup.crop, cropHandles = false,
        open3d = BimOpen3D(view.id, (previous?.request ?: 0L) + 1L, before, cropBefore),
        message = view.name
    )
}

/** Deja la vista 3D abierta y vuelve a lo que se veía antes de abrirla. */
fun BimEditorViewModel.closeSpatialView() {
    val open = state.open3d ?: return
    state = state.copy(
        open3d = null, visibility = open.visibilityBefore, crop3d = open.cropBefore, cropHandles = false
    )
}
