package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPickHit
import com.personal.laserplan.geometry.bim.BimPoint2

// Crear huecos apuntando en 3D: el dedo señala la cara de un muro.

/** Lo que se permite fallar al señalar la cara de un muro. */
private const val FACE_TOLERANCE_MM = 20.0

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
    val point = hit?.point?.takeIf { wall != null && wall.levelId == state.activeLevelId }
    previewOpening(point?.let { BimPoint2(it.xMm, it.yMm) }, FACE_TOLERANCE_MM)
}
