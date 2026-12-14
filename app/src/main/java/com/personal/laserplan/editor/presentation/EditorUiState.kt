package com.personal.laserplan.editor.presentation

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D

/**
 * Estado de UI del editor (inmutable).
 *
 * Es la única entrada de la que depende la interfaz Compose: contiene el
 * estado de interacción y un snapshot de solo lectura del modelo para
 * renderizar, nunca una referencia mutable al [GeometryModel].
 */
data class EditorUiState(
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
    val roomCounter: Int = 1,
    val planSnapshot: Map<GeometryId, GeometryElement> = emptyMap(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: String? = null,
    val redoLabel: String? = null
)
