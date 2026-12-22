package com.personal.laserplan.editor.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.testing.LegacyEditorTestActivity
import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import org.junit.Assert.assertEquals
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
class EditorF521OrthoUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<LegacyEditorTestActivity>()

    private fun text(resId: Int): String = composeRule.activity.getString(resId)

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
    fun botonOrtoEstaJuntoAGridConEstadoVisualYSemanticoIndependiente() {
        enterEditor()
        composeRule.waitForIdle()

        val gridOn = composeRule.onNodeWithContentDescription(text(R.string.editor_hide_grid))
        gridOn.assertIsDisplayed()
        gridOn.assertIsSelected()
        gridOn.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        gridOn.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                text(R.string.editor_grid_state_on)
            )
        )

        val orthoOff = composeRule.onNodeWithContentDescription(text(R.string.editor_enable_ortho))
        orthoOff.assertIsDisplayed()
        orthoOff.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        orthoOff.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                text(R.string.editor_ortho_state_off)
            )
        )
        orthoOff.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))

        val gridBounds = gridOn.getUnclippedBoundsInRoot()
        val orthoBounds = orthoOff.getUnclippedBoundsInRoot()
        assertTrue(
            "ORTO debe estar a la derecha de GRID",
            orthoBounds.left.value >= gridBounds.right.value - 2f
        )
        assertTrue(
            "ORTO debe estar inmediatamente al lado de GRID",
            abs(orthoBounds.left.value - gridBounds.right.value) < 2f
        )
        assertTrue(
            "Ambos controles deben compartir la misma banda vertical",
            abs(orthoBounds.top.value - gridBounds.top.value) < 2f
        )
        composeRule.onNodeWithText("▦", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("∠", useUnmergedTree = true).assertExists()

        orthoOff.performClick()
        composeRule.waitForIdle()

        val orthoOn = composeRule.onNodeWithContentDescription(text(R.string.editor_disable_ortho))
        orthoOn.assertIsDisplayed()
        orthoOn.assertIsSelected()
        orthoOn.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                text(R.string.editor_ortho_state_on)
            )
        )

        // GRID conserva su estado al activar ORTO.
        gridOn.assertIsSelected()
        gridOn.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                text(R.string.editor_grid_state_on)
            )
        )

        // Desactivar GRID no modifica ORTO.
        gridOn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(R.string.editor_show_grid))
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    text(R.string.editor_grid_state_off)
                )
            )
        orthoOn.assertIsSelected()
        orthoOn.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                text(R.string.editor_ortho_state_on)
            )
        )

        // Y desactivar ORTO no modifica GRID.
        orthoOn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(R.string.editor_enable_ortho))
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.editor_show_grid))
            .assertIsDisplayed()

        assertEquals(
            1,
            composeRule.onAllNodes(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    text(R.string.editor_grid_state_off)
                )
            ).fetchSemanticsNodes().size
        )
    }
}
