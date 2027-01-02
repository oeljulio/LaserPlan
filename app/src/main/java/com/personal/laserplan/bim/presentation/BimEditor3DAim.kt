package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPickHit
import com.personal.laserplan.geometry.bim.BimPoint2

// Crear apuntando en 3D: el dedo señala la cara de un muro o el suelo de la planta activa.

/**
 * Muestra el hueco en el punto [hit] de la vista 3D. Solo vale un muro (o una puerta o
 * ventana suya) de la planta activa; en otro sitio no se muestra nada.
 */
fun BimEditorViewModel.aimOpeningAt(hit: BimPickHit?) {
    if (state.activeTool != BimEditorTool.OPENING) return
    val document = state.document
    val wall = hit?.let { found ->
        document.walls().firstOrNull { it.id.value == found.elementId }
            ?: document.openings().firstOrNull { it.id.value == found.elementId }
                ?.let { document.wall(it.hostWallId) }
    }
    // El muro es el que se señala: buscarlo por cercanía fallaría junto a las esquinas.
    if (hit == null || wall == null || wall.levelId != state.activeLevelId) previewOpening(null, 0.0)
    else previewOpeningOn(wall.id, BimPoint2(hit.point.xMm, hit.point.yMm))
}

/**
 * Muestra el pilar donde [point], un punto del suelo, lo dejaría: con los mismos imanes
 * de ejes, esquinas y alineaciones que en planta. Nulo borra la muestra.
 */
fun BimEditorViewModel.aimColumnAt(point: BimPoint2?, toleranceMm: Double) {
    if (state.activeTool == BimEditorTool.COLUMN || state.activeTool == BimEditorTool.OBJECT) {
        previewTool(point, toleranceMm)
    }
}

/** Pone el pilar en [point], o selecciona el que ya hay ahí, como un toque en planta. */
fun BimEditorViewModel.placeColumnAt(point: BimPoint2, toleranceMm: Double) {
    if (state.activeTool != BimEditorTool.COLUMN && state.activeTool != BimEditorTool.OBJECT) return
    previewTool(null, toleranceMm)
    onCanvasTap(point, toleranceMm)
}

/**
 * Muestra el inicio o el final del muro donde [point], un punto del suelo, lo dejaría,
 * con los mismos imanes que en planta. Nulo borra la muestra; el inicio ya fijado sigue.
 */
fun BimEditorViewModel.aimWallAt(point: BimPoint2?, toleranceMm: Double, gridMm: Double) {
    if (state.activeTool == BimEditorTool.WALL) updatePreviewPoint(point, toleranceMm, gridMm)
}

/** Fija el punto del muro en [point], como un toque en planta. */
fun BimEditorViewModel.placeWallPointAt(point: BimPoint2, toleranceMm: Double, gridMm: Double) {
    if (state.activeTool != BimEditorTool.WALL || state.pendingConnection != null) return
    onCanvasTap(point, toleranceMm, gridMm)
}
