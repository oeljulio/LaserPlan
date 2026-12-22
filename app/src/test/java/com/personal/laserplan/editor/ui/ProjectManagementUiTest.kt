package com.personal.laserplan.editor.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.testing.LegacyEditorTestActivity
import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.Point2D
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
class ProjectManagementUiTest {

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

    private fun createProjectInEditor(name: String) {
        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.RequestCreateProject(name))
        }
        waitForEditor()
    }

    @Test
    fun inicioMuestraLaserPlanConNuevoYCargarProyectoSinAbrirProyecto() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.app_name)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_new_project)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_load_project)).assertIsDisplayed()
        composeRule.onAllNodes(
            hasContentDescription("Lienzo del plano", substring = true)
        ).assertCountEquals(0)
        assertTrue(viewModel.state.value.isHomeVisible)
        assertTrue(viewModel.state.value.planSnapshot.isEmpty())
    }

    @Test
    fun crearProyectoDesdeInicioMuestraUnicoIconoDeCarpetaYMenuDeProyecto() {
        createProjectInEditor("Proyecto")

        val folderLabel = composeRule.activity.getString(
            R.string.editor_project_menu_with_name,
            "Proyecto"
        )
        composeRule.onNodeWithContentDescription(folderLabel).assertIsDisplayed()
        // Ya no hay un icono de guardado independiente: solo la carpeta.
        composeRule.onAllNodesWithText("💾", useUnmergedTree = true).assertCountEquals(0)

        composeRule.onNodeWithContentDescription(folderLabel).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.action_save_project)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_load_project)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_new_project)).assertIsDisplayed()

        // Guardar desde el menú de carpeta persiste y actualiza el estado.
        composeRule.onNodeWithText(text(R.string.action_save_project)).performClick()
        composeRule.waitForState(message = "No se completó el guardado desde el menú") {
            viewModel.state.value.statusMessage?.resId == R.string.status_project_saved &&
                !viewModel.state.value.isSavingProject &&
                !viewModel.state.value.hasUncommittedChanges
        }

        composeRule.onNodeWithContentDescription(folderLabel).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.action_load_project)).performClick()
        composeRule.waitForState(message = "No se cargó la lista de proyectos") {
            val state = viewModel.state.value
            !state.isLoadingProjects && state.availableProjects.isNotEmpty()
        }
        composeRule.onNodeWithText(text(R.string.project_picker_title)).assertIsDisplayed()
        val currentLabel = "Proyecto " +
            text(R.string.project_picker_current_suffix)
        composeRule.onNodeWithText(currentLabel).assertIsDisplayed()
    }

    @Test
    fun cambiosPendientesAntesDeCrearMuestraDialogoDeProteccion() {
        createProjectInEditor("A")
        composeRule.runOnIdle {
            val vm = viewModel
            vm.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
            vm.onIntent(EditorIntent.SetMode(EditorMode.CIRCLE))
            val start = vm.state.value.viewport.worldToScreen(Point2D(500.0, 500.0))
            val end = vm.state.value.viewport.worldToScreen(Point2D(600.0, 500.0))
            vm.onIntent(EditorIntent.Tap(start))
            vm.onIntent(EditorIntent.Tap(end))
            vm.onIntent(EditorIntent.ExitTool)
        }
        composeRule.waitForIdle()
        assertTrue(viewModel.state.value.hasUncommittedChanges)

        composeRule.runOnIdle {
            viewModel.onIntent(EditorIntent.RequestCreateProject("B"))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.save_before_switch_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_save_and_continue)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_continue_without_saving)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_cancel)).assertIsDisplayed()

        composeRule.onNodeWithText(text(R.string.action_cancel)).performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(text(R.string.save_before_switch_title))
            .assertCountEquals(0)
        assertNull(viewModel.state.value.pendingProjectAction)
        assertFalse(viewModel.state.value.isHomeVisible)
        assertFalse(viewModel.state.value.planSnapshot.isEmpty())
    }

    @Test
    fun guardarYContinuarEnDialogoDeProteccionGuardaYCambiaDeProyecto() {
        createProjectInEditor("A")
        composeRule.runOnIdle {
            val vm = viewModel
            vm.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
            vm.onIntent(EditorIntent.SetMode(EditorMode.CIRCLE))
            val start = vm.state.value.viewport.worldToScreen(Point2D(500.0, 500.0))
            val end = vm.state.value.viewport.worldToScreen(Point2D(600.0, 500.0))
            vm.onIntent(EditorIntent.Tap(start))
            vm.onIntent(EditorIntent.Tap(end))
            vm.onIntent(EditorIntent.ExitTool)
            vm.onIntent(EditorIntent.RequestCreateProject("B"))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(R.string.save_before_switch_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.action_save_and_continue)).performClick()
        composeRule.waitForState(message = "No se completó Guardar y continuar") {
            val state = viewModel.state.value
            !state.isHomeVisible && !state.isLoadingProject &&
                state.pendingProjectAction == null && state.projectName == "B"
        }
        assertTrue(viewModel.state.value.planSnapshot.isEmpty())
        assertNull(viewModel.state.value.errorMessage)
        assertFalse(viewModel.state.value.hasUncommittedChanges)
    }

}
