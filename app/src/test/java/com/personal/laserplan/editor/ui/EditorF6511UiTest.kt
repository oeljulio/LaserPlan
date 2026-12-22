package com.personal.laserplan.editor.ui

import android.os.Looper
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.testing.LegacyEditorTestActivity
import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallOpeningElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * F6.5.1.1 T4/T5/T6 en Compose/Robolectric: creación de ventana con marco
 * válido (sin dibujar estado transitorio de diálogo con campo enfocado, que
 * impide el idle de Robolectric), render del recorte/símbolos y campo de
 * marco en propiedades.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class EditorF6511UiTest {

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
            viewModel.onIntent(EditorIntent.RequestCreateProject("Prueba F6511"))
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

    @Test
    fun ventanaNuevaValidaMarcoSeRenderizaConRecorteYExponeCampoEnPropiedades() {
        enterEditor()
        val wall = createWall()
        send(EditorIntent.ActivateModality(EditorToolId("build.openings.window")))
        val tap = viewModel.state.value.viewport.worldToScreen(Point2D(1000.0, 0.0))

        // Marco inválido (>= 100 = espesor/2): rechazo atómico sin ventana.
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.Tap(tap))
            viewModel.onIntent(EditorIntent.ConfirmWindowCreation(150.0))
        }
        composeRule.waitForIdle()
        assertEquals(
            R.string.error_invalid_frame_depth,
            viewModel.state.value.errorMessage?.resId
        )
        assertEquals(
            0,
            viewModel.state.value.planSnapshot.values.count { it is WallOpeningElement }
        )

        // Marco válido: la ventana se crea y el Canvas compone el recorte y
        // el símbolo sin diálogo transitorio pendiente.
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.Tap(tap))
            viewModel.onIntent(EditorIntent.ConfirmWindowCreation(50.0))
        }
        composeRule.waitForIdle()
        assertNull(viewModel.state.value.pendingWindowCreation)
        val opening = viewModel.state.value.planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
            .single()
        assertEquals(OpeningType.WINDOW, opening.type)
        assertEquals(wall.id, opening.wallId)
        assertEquals(50.0, opening.frameDepthMm ?: -1.0, 1e-9)
        assertNotNull(viewModel.state.value.wallCutGeometry)
        assertTrue(viewModel.state.value.wallCutGeometry!!.openingCutFor(opening.id)!!.applied)
        composeRule.onNodeWithContentDescription(
            text(R.string.canvas_content_description).substringBefore("."),
            substring = true
        ).assertExists()

        // El panel de propiedades Completo expone la profundidad de marco.
        send(EditorIntent.ExitTool)
        send(EditorIntent.SetSelection(com.personal.laserplan.editor.Selection.Opening(opening.id)))
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(R.string.property_sheet_show_complete))
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.field_frame_depth_mm), useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun dialogoRealDeVentanaCubreCampoVacioInvalidoValidoCancelacionYAccesibilidad() {
        enterEditor()
        createWall()
        send(EditorIntent.ActivateModality(EditorToolId("build.openings.window")))
        val tap = viewModel.state.value.viewport.worldToScreen(Point2D(1000.0, 0.0))
        // El cursor parpadeante de OutlinedTextField mantiene animadores
        // infinitos en Robolectric; se desactiva el avance automático del reloj,
        // se suprimen las esperas implícitas de idle y se bombean frames y el
        // looper principal de forma explícita.
        composeRule.mainClock.autoAdvance = false
        val mainLooper = Shadows.shadowOf(Looper.getMainLooper())
        composeRule.runWithoutImplicitWait {
            fun pumpFrames() {
                repeat(3) {
                    composeRule.mainClock.advanceTimeByFrame()
                    mainLooper.idle()
                }
            }
            composeRule.runOnUiThread { viewModel.onIntent(EditorIntent.Tap(tap)) }
            pumpFrames()

            // Diálogo modal real con campo vacío y sin valor por defecto.
            composeRule.onNodeWithText(text(R.string.window_frame_dialog_title))
                .assertIsDisplayed()
            composeRule.onNodeWithText(
                composeRule.activity.getString(R.string.window_frame_dialog_hint, "100")
            ).assertIsDisplayed()
            val field = composeRule.onNode(hasSetTextAction())
            field.assertExists()
            field.assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.EditableText,
                    AnnotatedString("")
                )
            )
            val confirm = composeRule.onNodeWithText(text(R.string.action_confirm))
            val cancel = composeRule.onNodeWithText(text(R.string.action_cancel))
            confirm.assertIsNotEnabled()
            cancel.assertIsEnabled()

            // Valor inválido (>= mitad del espesor = 100 mm): error accesible y
            // confirmación deshabilitada sin crear geometría.
            field.performTextReplacement("150")
            pumpFrames()
            val error = composeRule.onNodeWithText(text(R.string.error_invalid_frame_depth))
            error.assertIsDisplayed()
            error.assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Assertive
                )
            )
            confirm.assertIsNotEnabled()
            assertEquals(
                0,
                viewModel.state.value.planSnapshot.values.count { it is WallOpeningElement }
            )

            // Valor válido (0 < 50 < 100): error desaparece y confirmación habilitada.
            field.performTextReplacement("50")
            pumpFrames()
            composeRule.onNodeWithText(text(R.string.error_invalid_frame_depth))
                .assertDoesNotExist()
            confirm.assertIsEnabled()

            // Cancelación real: cierra el diálogo sin crear ventana.
            cancel.performClick()
            pumpFrames()
            assertNull(viewModel.state.value.pendingWindowCreation)
            assertEquals(
                0,
                viewModel.state.value.planSnapshot.values.count { it is WallOpeningElement }
            )

            // Reapertura, valor válido y confirmación real mediante el botón.
            composeRule.runOnUiThread { viewModel.onIntent(EditorIntent.Tap(tap)) }
            pumpFrames()
            composeRule.onNodeWithText(text(R.string.window_frame_dialog_title))
                .assertIsDisplayed()
            composeRule.onNodeWithText(text(R.string.action_confirm)).assertIsNotEnabled()
            composeRule.onNode(hasSetTextAction()).performTextReplacement("50")
            pumpFrames()
            composeRule.onNodeWithText(text(R.string.action_confirm)).performClick()
            pumpFrames()
            assertNull(viewModel.state.value.pendingWindowCreation)
            val opening = viewModel.state.value.planSnapshot.values
                .filterIsInstance<WallOpeningElement>()
                .single()
            assertEquals(OpeningType.WINDOW, opening.type)
            assertEquals(50.0, opening.frameDepthMm ?: -1.0, 1e-9)
        }
    }
}
