package com.personal.laserplan.editor.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.testing.LegacyEditorTestActivity
import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.LayerId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
class LayerMaterialUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<LegacyEditorTestActivity>()

    private val viewModel: EditorViewModel
        get() = ViewModelProvider(composeRule.activity)[EditorViewModel::class.java]

    private fun text(resId: Int, vararg args: Any): String =
        composeRule.activity.getString(resId, *args)

    private fun enterEditor() {
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.RequestCreateProject("Prueba capas UI"))
        }
        composeRule.waitForState(message = "No se abrió el editor") {
            val state = viewModel.state.value
            !state.isHomeVisible && !state.isLoadingProject
        }
    }

    @Test
    fun gestorDeCapasMuestraIconosYAlternaVisibilidadYBloqueo() {
        enterEditor()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(
            text(R.string.editor_layers_materials_menu)
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.layer_material_manager_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText("Capa 0").assertIsDisplayed()

        val hideDesc = text(R.string.layer_hide_description, "Capa 0")
        val showDesc = text(R.string.layer_show_description, "Capa 0")
        composeRule.onNodeWithContentDescription(hideDesc).assertIsDisplayed().performClick()
        composeRule.waitForState(message = "No se ocultó la capa") {
            viewModel.state.value.layers.first { it.id == LayerId.DEFAULT }.visible.not()
        }
        composeRule.onNodeWithContentDescription(showDesc).assertIsDisplayed().performClick()
        composeRule.waitForState(message = "No se mostró la capa") {
            viewModel.state.value.layers.first { it.id == LayerId.DEFAULT }.visible
        }

        val lockDesc = text(R.string.layer_lock_description, "Capa 0")
        val unlockDesc = text(R.string.layer_unlock_description, "Capa 0")
        composeRule.onNodeWithContentDescription(lockDesc).assertIsDisplayed().performClick()
        composeRule.waitForState(message = "No se bloqueó la capa") {
            viewModel.state.value.layers.first { it.id == LayerId.DEFAULT }.locked
        }
        composeRule.onNodeWithContentDescription(unlockDesc).assertIsDisplayed().performClick()
        composeRule.waitForState(message = "No se desbloqueó la capa") {
            viewModel.state.value.layers.first { it.id == LayerId.DEFAULT }.locked.not()
        }

        composeRule.onNodeWithContentDescription(
            text(R.string.layer_material_manager_materials)
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.material_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.material_manager_add)).assertIsDisplayed()
        assertFalse(viewModel.state.value.layers.first { it.id == LayerId.DEFAULT }.locked)
        assertTrue(viewModel.state.value.layers.first { it.id == LayerId.DEFAULT }.visible)
    }
}
