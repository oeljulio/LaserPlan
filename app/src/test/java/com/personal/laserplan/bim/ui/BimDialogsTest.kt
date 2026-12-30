package com.personal.laserplan.bim.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.personal.laserplan.MainActivity
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * Cuadros de diálogo con campos de texto. Con gráficos `LEGACY` de Robolectric la
 * composición nunca queda en reposo, por eso estas pruebas usan `NATIVE`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BimDialogsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun enterEditor() {
        composeRule.onNodeWithTag("home-continue").performClick()
    }

    @Test
    fun theProjectOptionsOpenFromTheTopBar() {
        composeRule.onNodeWithTag("level-current").performClick()
        composeRule.onNodeWithText("Opciones del proyecto").performClick()
        composeRule.onNodeWithTag("project-name-field").assertIsDisplayed()
    }

    @Test
    fun theCutPlaneDialogOpensFromTheMenu() {
        composeRule.onNodeWithContentDescription("Más opciones").performClick()
        composeRule.onNodeWithText("Plano de corte").performClick()
        composeRule.onNodeWithTag("cut-height").assertIsDisplayed()
    }
}
