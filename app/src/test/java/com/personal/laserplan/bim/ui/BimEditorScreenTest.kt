package com.personal.laserplan.bim.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class BimEditorScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityShowsAllPrecisionControlsOnCompactPhoneWidth() {
        composeRule.onNodeWithText("Muro").assertIsDisplayed()
        composeRule.onNodeWithText("Deshacer").assertIsDisplayed()
        composeRule.onNodeWithText("Rehacer").assertIsDisplayed()
        composeRule.onNodeWithText("Guardar").assertIsDisplayed()
        composeRule.onNodeWithText("Ajustar").assertIsDisplayed()
        composeRule.onNodeWithText("Snap").assertIsDisplayed()
        composeRule.onNodeWithText("Orto").assertIsDisplayed()
        composeRule.onNodeWithText("Rejilla").assertIsDisplayed()
        composeRule.onNodeWithText("Polar").assertIsDisplayed()
        composeRule.onNodeWithText("Paso 15°").assertIsDisplayed()
    }

    @Test
    fun precisionControlsExposeSelectionAndKeepOrthoAndPolarExclusive() {
        composeRule.onNodeWithText("Snap").assertIsNotSelected().performClick().assertIsSelected()
        composeRule.onNodeWithText("Orto").performClick().assertIsSelected()
        composeRule.onNodeWithText("Polar").performClick().assertIsSelected()
        composeRule.onNodeWithText("Orto").assertIsNotSelected()

        composeRule.onNodeWithText("Paso 15°").performClick()
        composeRule.onNodeWithText("Paso 30°").assertIsDisplayed()
    }

    @Test
    fun mainActivityOpensNativeBimEditorAndSelectionNeedsNoToolbarAction() {
        composeRule.onNodeWithText("Muro").assertIsDisplayed()
        composeRule.onNodeWithText("Guardar").assertIsDisplayed()

        composeRule.onNodeWithText("Muro").performClick()
        composeRule.onNodeWithText("Cancelar").assertIsDisplayed()
        composeRule.runOnIdle {
            val viewModel = ViewModelProvider(composeRule.activity)[BimEditorViewModel::class.java]
            assertEquals(BimEditorTool.WALL, viewModel.state.activeTool)
        }
    }
}
