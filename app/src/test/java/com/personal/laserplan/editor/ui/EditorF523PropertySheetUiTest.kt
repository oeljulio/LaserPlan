package com.personal.laserplan.editor.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.testing.LegacyEditorTestActivity
import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class EditorF523PropertySheetUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<LegacyEditorTestActivity>()

    private val viewModel: EditorViewModel
        get() = ViewModelProvider(composeRule.activity)[EditorViewModel::class.java]

    private fun text(resId: Int): String = composeRule.activity.getString(resId)

    private fun send(vararg intents: EditorIntent) {
        composeRule.runOnIdle {
            intents.forEach { viewModel.onIntent(it) }
        }
        composeRule.waitForIdle()
    }

    private fun textVisible(value: String): Boolean =
        composeRule.onAllNodesWithText(value, useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()

    private fun createWallAndSelect(): WallElement {
        composeRule.waitForIdle()
        send(
            EditorIntent.SetCanvasSize(1000.0, 1000.0),
            EditorIntent.SetGrid(false, 100.0)
        )
        val start = viewModel.state.value.viewport.worldToScreen(Point2D(0.0, 0.0))
        val end = viewModel.state.value.viewport.worldToScreen(Point2D(2000.0, 0.0))
        send(
            EditorIntent.SetMode(EditorMode.WALL),
            EditorIntent.Tap(start),
            EditorIntent.Tap(end),
            EditorIntent.ExitTool
        )
        val wall = viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallElement>()
            .single()
        send(EditorIntent.SetSelection(Selection.Wall(wall.id)))
        return wall
    }

    private fun enterEditor() {
        val viewModel = ViewModelProvider(composeRule.activity)[EditorViewModel::class.java]
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.RequestCreateProject("Prueba UI"))
        }
        composeRule.waitForState(message = "No se abrió el editor de prueba") {
            val state = viewModel.state.value
            !state.isHomeVisible && !state.isLoadingProject
        }
    }

    @Test
    fun botonSnapEstaJuntoAOrtoConEstadoVisualYSemanticoIndependiente() {
        enterEditor()
        composeRule.waitForIdle()

        val gridOn = composeRule.onNodeWithContentDescription(text(R.string.editor_hide_grid))
        gridOn.assertIsDisplayed()
        gridOn.assertIsSelected()

        val orthoOff = composeRule.onNodeWithContentDescription(text(R.string.editor_enable_ortho))
        orthoOff.assertIsDisplayed()
        val snapOn = composeRule.onNodeWithContentDescription(text(R.string.editor_disable_snap))
        snapOn.assertIsDisplayed()
        snapOn.assertIsSelected()
        snapOn.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        snapOn.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                text(R.string.editor_snap_state_on)
            )
        )

        val gridBounds = gridOn.getUnclippedBoundsInRoot()
        val orthoBounds = orthoOff.getUnclippedBoundsInRoot()
        val snapBounds = snapOn.getUnclippedBoundsInRoot()
        assertTrue(
            "ORTO debe estar inmediatamente a la derecha de GRID",
            abs(orthoBounds.left.value - gridBounds.right.value) < 2f
        )
        assertTrue(
            "SNAP debe estar inmediatamente a la derecha de ORTO",
            snapBounds.left.value >= orthoBounds.right.value - 2f &&
                abs(snapBounds.left.value - orthoBounds.right.value) < 2f
        )
        assertTrue(
            "GRID, ORTO y SNAP comparten banda vertical",
            abs(snapBounds.top.value - orthoBounds.top.value) < 2f
        )
        composeRule.onNodeWithText("▦", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("∠", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("🧲", useUnmergedTree = true).assertExists()

        // SNAP se desactiva sin alterar GRID ni ORTO.
        snapOn.performClick()
        composeRule.waitForIdle()
        val snapOff = composeRule.onNodeWithContentDescription(text(R.string.editor_enable_snap))
        snapOff.assertIsDisplayed()
        snapOff.assert(
            SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected)
        )
        snapOff.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                text(R.string.editor_snap_state_off)
            )
        )
        gridOn.assertIsSelected()
        orthoOff.assert(
            SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected)
        )

        // ORTO y GRID siguen siendo independientes entre sí y respecto a SNAP.
        orthoOff.performClick()
        composeRule.waitForIdle()
        val orthoOn = composeRule.onNodeWithContentDescription(text(R.string.editor_disable_ortho))
        orthoOn.assertIsSelected()
        snapOff.assert(
            SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected)
        )
        gridOn.assertIsSelected()

        gridOn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(R.string.editor_show_grid))
            .assertIsDisplayed()
        orthoOn.assertIsSelected()
        snapOff.assert(
            SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected)
        )

        // SNAP vuelve a activarse conservando los otros estados.
        snapOff.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(R.string.editor_disable_snap))
            .assertIsSelected()
        orthoOn.assertIsSelected()
        composeRule.onNodeWithContentDescription(text(R.string.editor_show_grid))
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun controlesDePrecisionVisiblesYAccesiblesEnPantallaEstrecha() {
        enterEditor()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(R.string.editor_hide_grid))
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.editor_enable_ortho))
            .assertIsDisplayed()
        val snapOn = composeRule.onNodeWithContentDescription(
            text(R.string.editor_disable_snap)
        )
        snapOn.assertIsDisplayed()
        snapOn.assertIsSelected()
        snapOn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(R.string.editor_enable_snap))
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    text(R.string.editor_snap_state_off)
                )
            )
    }

    @Test
    fun panelDePropiedadesTieneDosEstadosPorControlYGestoYSeAdaptaAlObjeto() {
        enterEditor()
        val wall = createWallAndSelect()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()

        val principalControl = composeRule.onNodeWithContentDescription(
            text(R.string.property_sheet_show_principal)
        )
        val completeControl = composeRule.onNodeWithContentDescription(
            text(R.string.property_sheet_show_complete)
        )
        val handle = composeRule.onNodeWithContentDescription(
            text(R.string.property_sheet_handle_description)
        )

        handle.assertIsDisplayed()
        principalControl.assertIsSelected()
        completeControl.assertIsNotSelected()
        assertTrue(textVisible(text(R.string.wall_title)))
        assertTrue(textVisible(text(R.string.field_length_mm)))
        assertTrue(textVisible(text(R.string.field_thickness_mm)))
        assertFalse(textVisible(text(R.string.field_height_mm)))
        assertFalse(textVisible(text(R.string.wall_reverse_axis)))

        completeControl.performClick()
        composeRule.waitForIdle()
        completeControl.assertIsSelected()
        principalControl.assertIsNotSelected()
        assertTrue(textVisible(text(R.string.field_length_mm)))
        assertTrue(textVisible(text(R.string.field_thickness_mm)))
        assertTrue(textVisible(text(R.string.field_height_mm)))
        assertTrue(textVisible(text(R.string.field_angle_deg)))
        assertTrue(textVisible(text(R.string.field_start_x_mm)))
        assertTrue(textVisible(text(R.string.field_split_at_mm)))
        assertTrue(textVisible(text(R.string.wall_reverse_axis)))

        // El gesto vertical alterna entre los dos únicos estados.
        handle.performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        principalControl.assertIsSelected()
        assertFalse(textVisible(text(R.string.field_height_mm)))

        handle.performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        completeControl.assertIsSelected()
        assertTrue(textVisible(text(R.string.field_height_mm)))

        // El sheet queda entre el lienzo y la barra inferior, sin taparlos.
        val canvasBounds = composeRule.onNode(
            hasContentDescription("Lienzo del plano", substring = true)
        ).getUnclippedBoundsInRoot()
        val handleBounds = handle.getUnclippedBoundsInRoot()
        val deleteButton = composeRule.onNodeWithText(text(R.string.action_delete))
        deleteButton.assertIsDisplayed()
        val deleteBounds = deleteButton.getUnclippedBoundsInRoot()
        assertTrue(
            "El canvas debe conservar altura útil con el sheet abierto",
            (canvasBounds.bottom - canvasBounds.top).value > (root.bottom - root.top).value * 0.25f
        )
        assertTrue(
            "El sheet no debe solaparse con el canvas",
            canvasBounds.bottom.value <= handleBounds.top.value + 2f
        )
        assertTrue(
            "El sheet no debe solaparse con la barra inferior",
            deleteBounds.bottom.value <= root.bottom.value
        )

        // Al cambiar de selección el panel se adapta al nuevo tipo de objeto.
        val vp = viewModel.state.value.viewport
        val center = vp.worldToScreen(Point2D(2000.0, 1000.0))
        val edge = vp.worldToScreen(Point2D(2300.0, 1000.0))
        send(
            EditorIntent.SetMode(EditorMode.CIRCLE),
            EditorIntent.Tap(center),
            EditorIntent.Tap(edge),
            EditorIntent.ExitTool
        )
        val circle = viewModel.state.value.planSnapshot.values
            .filterIsInstance<CircleElement>()
            .single()
        send(EditorIntent.SetSelection(Selection.Circle(circle.id)))

        assertTrue(textVisible(text(R.string.circle_title)))
        assertTrue(textVisible(text(R.string.field_radius_mm)))
        assertFalse(textVisible(text(R.string.fill_title)))
        composeRule.onNodeWithContentDescription(text(R.string.property_sheet_show_complete))
            .performClick()
        composeRule.waitForIdle()
        assertTrue(textVisible(text(R.string.fill_title)))
        // El objeto pared sigue existiendo y seleccionable sin cambios.
        assertEquals(wall.id, (viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallElement>()
            .single()).id)
    }

    @Test
    fun editarDesdePanelYUsarUndoRedoConservaSeleccionYEstado() {
        enterEditor()
        val wall = createWallAndSelect()
        composeRule.onNodeWithContentDescription(text(R.string.property_sheet_show_complete))
            .performClick()
        composeRule.waitForIdle()

        val reverseButton = composeRule.onNodeWithText(text(R.string.wall_reverse_axis))
        reverseButton.performScrollTo()
        reverseButton.assertIsDisplayed()
        reverseButton.performClick()
        composeRule.waitForIdle()

        val reversed = viewModel.state.value.planSnapshot[wall.id] as WallElement
        assertEquals(2000.0, reversed.axis.start.x, 1e-3)
        assertEquals(0.0, reversed.axis.end.x, 1e-3)
        assertEquals(Selection.Wall(wall.id), viewModel.state.value.selection)

        composeRule.onNode(
            hasContentDescription(text(R.string.action_undo), substring = true)
        ).performClick()
        composeRule.waitForIdle()
        val restored = viewModel.state.value.planSnapshot[wall.id] as WallElement
        assertEquals(0.0, restored.axis.start.x, 1e-3)
        assertEquals(2000.0, restored.axis.end.x, 1e-3)
        assertEquals(Selection.Wall(wall.id), viewModel.state.value.selection)
        assertTrue(textVisible(text(R.string.field_height_mm)))

        composeRule.onNode(
            hasContentDescription(text(R.string.action_redo), substring = true)
        ).performClick()
        composeRule.waitForIdle()
        val redone = viewModel.state.value.planSnapshot[wall.id] as WallElement
        assertEquals(2000.0, redone.axis.start.x, 1e-3)
        assertEquals(0.0, redone.axis.end.x, 1e-3)
        assertEquals(Selection.Wall(wall.id), viewModel.state.value.selection)
    }
}
