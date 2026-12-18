package com.personal.laserplan.editor.ui

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.edit.SnapKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorAccessibilityTest {

    private val id = GeometryId.generate()

    @Test
    fun selectionMessageCoversEverySelectionType() {
        assertEquals(
            R.string.selection_none,
            EditorAccessibility.selectionMessage(Selection.None).resId
        )
        assertEquals(
            R.string.selection_vertex,
            EditorAccessibility.selectionMessage(Selection.Vertex(id)).resId
        )
        assertEquals(
            R.string.selection_wall,
            EditorAccessibility.selectionMessage(Selection.Wall(id)).resId
        )
        assertEquals(
            R.string.selection_opening,
            EditorAccessibility.selectionMessage(Selection.Opening(id)).resId
        )
        assertEquals(
            R.string.selection_room,
            EditorAccessibility.selectionMessage(Selection.Room(id)).resId
        )
        assertEquals(
            R.string.selection_circle,
            EditorAccessibility.selectionMessage(Selection.Circle(id)).resId
        )
        assertEquals(
            R.string.selection_segment,
            EditorAccessibility.selectionMessage(Selection.Segment(id)).resId
        )
        assertEquals(
            R.string.selection_rectangle,
            EditorAccessibility.selectionMessage(Selection.Rectangle(id)).resId
        )
        assertEquals(
            R.string.selection_dimension,
            EditorAccessibility.selectionMessage(Selection.Dimension(id)).resId
        )
    }

    @Test
    fun canvasDescriptionCombinesActiveToolAndSelection() {
        val toolTitle = EditorMessage(R.string.nav_tool_build_wall_label)
        val description = EditorAccessibility.canvasDescription(
            toolTitle = toolTitle,
            selection = Selection.Wall(id)
        )
        assertEquals(R.string.canvas_content_description, description.resId)
        assertEquals(
            listOf(toolTitle, EditorMessage(R.string.selection_wall)),
            description.args
        )

        val noTool = EditorAccessibility.canvasDescription(
            toolTitle = null,
            selection = Selection.None
        )
        assertEquals(
            listOf(EditorMessage(R.string.tool_none), EditorMessage(R.string.selection_none)),
            noTool.args
        )
    }

    @Test
    fun activeToolDescriptionCombinesTitleAndDescription() {
        val title = EditorMessage(R.string.nav_tool_build_wall_label)
        val description = EditorMessage(R.string.nav_tool_build_wall_description)
        val message = EditorAccessibility.activeToolDescription(title, description)
        assertEquals(R.string.active_tool_content_description, message.resId)
        assertEquals(listOf(title, description), message.args)
    }

    @Test
    fun snapKindMessageCoversEverySnapKind() {
        SnapKind.values().forEach { kind ->
            assertTrue(
                "SnapKind $kind sin mensaje",
                EditorAccessibility.snapKindMessage(kind).resId != 0
            )
        }
        assertEquals(
            R.string.snap_vertex,
            EditorAccessibility.snapKindMessage(SnapKind.VERTEX).resId
        )
        assertEquals(
            R.string.snap_opening_center,
            EditorAccessibility.snapKindMessage(SnapKind.OPENING_CENTER).resId
        )
        assertEquals(
            R.string.snap_alignment,
            EditorAccessibility.snapKindMessage(SnapKind.ALIGNMENT).resId
        )
    }

    @Test
    fun minimumTouchTargetIs48Dp() {
        assertEquals(48, EditorAccessibility.MIN_TOUCH_TARGET_DP)
    }
}
