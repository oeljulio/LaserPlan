package com.personal.laserplan.bim.ui

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import com.personal.laserplan.MainActivity
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/** Verifica la entrada principal y el flujo de herramientas del editor BIM nativo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class BimEditorScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityOpensNativeBimEditorAndSelectionNeedsNoToolbarAction() {
        composeRule.onNodeWithText("Muro").assertIsDisplayed()
        composeRule.onNodeWithText("Guardar").assertIsDisplayed()
        composeRule.onNodeWithText("Seleccionar").assertDoesNotExist()

        composeRule.onNodeWithText("Muro").performClick()
        composeRule.onNodeWithText("Cancelar").assertIsDisplayed()
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimEditorViewModel::class.java]
            assertEquals(BimEditorTool.WALL, viewModel.state.activeTool)
        }
    }
}
