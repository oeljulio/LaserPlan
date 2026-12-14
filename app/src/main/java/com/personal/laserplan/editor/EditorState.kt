package com.personal.laserplan.editor

import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D

/**
 * Estado del editor (inmutable).
 *
 * Contiene toda la información necesaria para renderizar y manejar el editor.
 */
data class EditorState(
    val mode: EditorMode = EditorMode.SELECT,
    val viewport: Viewport = Viewport(),
    val selection: Selection = Selection.None,
    val thicknessMm: Double = 200.0,
    val openingWidthMm: Double = 900.0,
    val openingHeightMm: Double = 2100.0,
    val gridMm: Double = 100.0,
    val gridEnabled: Boolean = true,
    val snapToVertices: Boolean = true,
    val wallChainStart: Point2D? = null,
    val dragVertexId: GeometryId? = null,
    val dragPreviewPosition: Point2D? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val roomCounter: Int = 1
)