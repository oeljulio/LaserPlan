package com.personal.laserplan.editor.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.testing.LegacyEditorTestActivity
import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class LevelUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<LegacyEditorTestActivity>()

    private val viewModel: EditorViewModel
        get() = ViewModelProvider(composeRule.activity)[EditorViewModel::class.java]

    private fun text(resId: Int): String = composeRule.activity.getString(resId)

    private fun waitForEditor() {
        composeRule.waitForState(message = "No se abrió el editor") {
            val state = viewModel.state.value
            !state.isHomeVisible && !state.isLoadingProject
        }
    }

    @Test
    fun menuDeNivelCambiaNivelActivoYAbriGestorDeNiveles() {
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.RequestCreateProject("Obra niveles"))
        }
        waitForEditor()

        composeRule.runOnIdle {
            viewModel.onIntent(
                EditorIntent.CreateLevel("Planta 2", 3000.0, 2800.0)
            )
        }
        composeRule.waitForIdle()
        composeRule.waitForState(message = "No se creó el nivel") {
            viewModel.state.value.levels.size == 2 &&
                viewModel.state.value.activeLevel.name == "Planta 2"
        }

        val upperLabel = composeRule.activity.getString(
            R.string.editor_level_menu_with_name,
            "Planta 2"
        )
        composeRule.onNodeWithContentDescription(upperLabel).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(upperLabel).performClick()
        composeRule.waitForIdle()
        // El menú muestra los niveles y la acción de gestión.
        composeRule.onNodeWithText("Nivel 1").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.level_manager_title)).assertIsDisplayed()
        composeRule.onNodeWithText("Nivel 1").performClick()
        composeRule.waitForState(message = "No se cambió al nivel inferior") {
            viewModel.state.value.activeLevel.name == "Nivel 1"
        }

        val lowerLabel = composeRule.activity.getString(
            R.string.editor_level_menu_with_name,
            "Nivel 1"
        )
        composeRule.onNodeWithContentDescription(lowerLabel).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.level_manager_title)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.level_manager_hint)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.level_manager_add)).assertIsDisplayed()
        composeRule.onNodeWithText("Planta 2").assertIsDisplayed()
        assertEquals("Nivel 1", viewModel.state.value.activeLevel.name)
    }
}
