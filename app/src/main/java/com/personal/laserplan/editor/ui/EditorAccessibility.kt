package com.personal.laserplan.editor.ui

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.pluralEditorMessage
import com.personal.laserplan.geometry.edit.SnapKind

/**
 * Política pura de accesibilidad del editor.
 *
 * Centraliza las descripciones localizadas de selección/lienzo y el criterio
 * de objetivo táctil mínimo para que pueda probarse en JVM sin Android.
 */
object EditorAccessibility {
    const val MIN_TOUCH_TARGET_DP = 48

    fun selectionMessage(selection: Selection): EditorMessage = when (selection) {
        Selection.None -> EditorMessage(R.string.selection_none)
        is Selection.Vertex -> EditorMessage(R.string.selection_vertex)
        is Selection.Wall -> EditorMessage(R.string.selection_wall)
        is Selection.Opening -> EditorMessage(R.string.selection_opening)
        is Selection.Room -> EditorMessage(R.string.selection_room)
        is Selection.Circle -> EditorMessage(R.string.selection_circle)
        is Selection.Segment -> EditorMessage(R.string.selection_segment)
        is Selection.Rectangle -> EditorMessage(R.string.selection_rectangle)
        is Selection.Dimension -> EditorMessage(R.string.selection_dimension)
        is Selection.Multiple -> pluralEditorMessage(
            R.plurals.selection_multiple,
            selection.ids.size,
            selection.ids.size
        )
    }

    fun canvasDescription(
        toolTitle: EditorMessage?,
        selection: Selection
    ): EditorMessage = EditorMessage(
        R.string.canvas_content_description,
        listOf(
            toolTitle ?: EditorMessage(R.string.tool_none),
            selectionMessage(selection)
        )
    )

    fun activeToolDescription(
        title: EditorMessage,
        description: EditorMessage
    ): EditorMessage = EditorMessage(
        R.string.active_tool_content_description,
        listOf(title, description)
    )

    fun snapKindMessage(kind: SnapKind): EditorMessage = when (kind) {
        SnapKind.VERTEX -> EditorMessage(R.string.snap_vertex)
        SnapKind.WALL_ENDPOINT -> EditorMessage(R.string.snap_wall_endpoint)
        SnapKind.MIDPOINT -> EditorMessage(R.string.snap_midpoint)
        SnapKind.INTERSECTION -> EditorMessage(R.string.snap_intersection)
        SnapKind.WALL_AXIS -> EditorMessage(R.string.snap_wall_axis)
        SnapKind.WALL_FACE -> EditorMessage(R.string.snap_wall_face)
        SnapKind.OPENING_EDGE -> EditorMessage(R.string.snap_opening_edge)
        SnapKind.OPENING_CENTER -> EditorMessage(R.string.snap_opening_center)
        SnapKind.PERPENDICULAR -> EditorMessage(R.string.snap_perpendicular)
        SnapKind.EXTENSION -> EditorMessage(R.string.snap_extension)
        SnapKind.GRID -> EditorMessage(R.string.snap_grid)
        SnapKind.ALIGNMENT -> EditorMessage(R.string.snap_alignment)
    }
}
