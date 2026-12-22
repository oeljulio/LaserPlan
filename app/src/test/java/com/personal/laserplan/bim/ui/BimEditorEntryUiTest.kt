package com.personal.laserplan.bim.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import com.personal.laserplan.MainActivity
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
class BimEditorEntryUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityOpensTheNewBimEditor() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("LaserPlan").assertIsDisplayed()
        composeRule.onNodeWithText("＋ Muro").assertIsDisplayed()
        composeRule.onNodeWithText("Ajustar").assertIsDisplayed()
        composeRule.onNodeWithText("Vista inicial").assertIsDisplayed()
        composeRule.onNodeWithText("Pellizca para ampliar o reducir · arrastra para desplazar.").assertIsDisplayed()
        composeRule.onNodeWithText("Modelo: 0 muros · Nivel 0").assertIsDisplayed()
    }
    @Test
    fun userCanCreateAWallAndOpenItsPropertiesFromThePlan() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("＋ Muro").performClick()

        composeRule.onNodeWithTag("bim-plan-canvas").performTouchInput {
            click(Offset(size.width / 2f - 60f, size.height / 2f))
            click(Offset(size.width / 2f + 60f, size.height / 2f))
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Muro seleccionado").assertIsDisplayed()
        composeRule.onNodeWithText("Longitud").assertIsDisplayed()
        composeRule.onNodeWithText("Espesor").assertIsDisplayed()
        composeRule.onNodeWithText("Altura · Z").assertIsDisplayed()
        composeRule.onNodeWithText("Aplicar propiedades").assertIsDisplayed()
    }

}
