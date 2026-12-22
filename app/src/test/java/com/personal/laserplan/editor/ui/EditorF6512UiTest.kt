package com.personal.laserplan.editor.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.testing.LegacyEditorTestActivity
import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.DoorConfig
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallOpeningElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * F6.5.1.2 en Compose/Robolectric: controles accesibles de bisagra y giro
 * exclusivamente para puertas y en el estado Completo del panel.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class EditorF6512UiTest {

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

    private fun enterEditor() {
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.RequestCreateProject("Prueba F6512"))
        }
        composeRule.waitForIdle()
        composeRule.waitForState(message = "No se abrió el editor de prueba") {
            val state = viewModel.state.value
            !state.isHomeVisible && !state.isLoadingProject
        }
    }

    private fun createWall(): WallElement {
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
        return viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallElement>()
            .single()
    }

    private fun createDoor(): WallOpeningElement {
        send(EditorIntent.ActivateModality(EditorToolId("build.openings.door")))
        val tap = viewModel.state.value.viewport.worldToScreen(Point2D(500.0, 0.0))
        send(EditorIntent.Tap(tap))
        send(EditorIntent.ExitTool)
        return viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
            .single { it.type == com.personal.laserplan.geometry.OpeningType.DOOR }
    }

    private fun createWindow(): WallOpeningElement {
        send(EditorIntent.ActivateModality(EditorToolId("build.openings.window")))
        val tap = viewModel.state.value.viewport.worldToScreen(Point2D(1500.0, 0.0))
        // Tap y confirmación en el mismo turno evita el estado transitorio del
        // diálogo con campo enfocado (animación de cursor infinito en Robolectric).
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.Tap(tap))
            viewModel.onIntent(EditorIntent.ConfirmWindowCreation(50.0))
        }
        composeRule.waitForIdle()
        send(EditorIntent.ExitTool)
        return viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
            .single { it.type == com.personal.laserplan.geometry.OpeningType.WINDOW }
    }

    @Test
    fun controlesDePuertaAparecenSoloEnCompletoYEditanBisagraYGiroAccesiblemente() {
        enterEditor()
        createWall()
        val door = createDoor()
        assertEquals(DoorConfig(DoorHinge.START, DoorSwing.LEFT), door.doorConfig)

        send(EditorIntent.SetSelection(Selection.Opening(door.id)))
        composeRule.onNodeWithContentDescription(text(R.string.property_sheet_show_complete))
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(text(R.string.field_door_hinge), useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.field_door_swing), useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()

        val hingeStart = composeRule.onNodeWithContentDescription(
            text(R.string.door_hinge_start_description)
        )
        val hingeEnd = composeRule.onNodeWithContentDescription(
            text(R.string.door_hinge_end_description)
        )
        val swingLeft = composeRule.onNodeWithContentDescription(
            text(R.string.door_swing_left_description)
        )
        val swingRight = composeRule.onNodeWithContentDescription(
            text(R.string.door_swing_right_description)
        )
        hingeStart.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        hingeStart.assertIsSelected()
        hingeEnd.assertIsNotSelected()
        swingLeft.assertIsSelected()
        swingRight.assertIsNotSelected()

        // Cambiar bisagra a Fin y giro a Derecha con los controles reales.
        hingeEnd.performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterHinge = viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
            .single { it.id == door.id }
        assertEquals(DoorHinge.END, afterHinge.doorConfig?.hinge)
        assertEquals(DoorSwing.LEFT, afterHinge.doorConfig?.swing)
        assertEquals(
            R.string.status_door_hinge_updated,
            viewModel.state.value.statusMessage?.resId
        )
        hingeEnd.assertIsSelected()
        hingeStart.assertIsNotSelected()

        swingRight.performScrollTo().performClick()
        composeRule.waitForIdle()
        val afterSwing = viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
            .single { it.id == door.id }
        assertEquals(DoorHinge.END, afterSwing.doorConfig?.hinge)
        assertEquals(DoorSwing.RIGHT, afterSwing.doorConfig?.swing)
        assertEquals(
            R.string.status_door_swing_updated,
            viewModel.state.value.statusMessage?.resId
        )
        swingRight.assertIsSelected()
        swingLeft.assertIsNotSelected()

        // En estado Principal no aparecen los controles de puerta.
        composeRule.onNodeWithContentDescription(text(R.string.property_sheet_show_principal))
            .performClick()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithText(text(R.string.field_door_hinge), useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithText(text(R.string.field_door_swing), useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )

        // Undo/Redo real desde el estado tras los clics.
        send(EditorIntent.Undo)
        val undone = viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
            .single { it.id == door.id }
        assertEquals(DoorSwing.LEFT, undone.doorConfig?.swing)

        // Una ventana seleccionada en Completo no muestra controles de puerta.
        val window = createWindow()
        send(EditorIntent.SetSelection(Selection.Opening(window.id)))
        composeRule.onNodeWithContentDescription(text(R.string.property_sheet_show_complete))
            .performClick()
        composeRule.waitForIdle()
        assertNull(
            viewModel.state.value.planSnapshot.values
                .filterIsInstance<WallOpeningElement>()
                .single { it.id == window.id }
                .doorConfig
        )
        assertTrue(
            composeRule.onAllNodesWithText(text(R.string.field_door_hinge), useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            composeRule.onAllNodesWithText(text(R.string.field_door_swing), useUnmergedTree = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }
}
