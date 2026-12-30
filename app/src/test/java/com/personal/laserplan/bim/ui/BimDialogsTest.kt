package com.personal.laserplan.bim.ui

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
 * Cuadros de diálogo con campos de texto. En el entorno de pruebas su composición nunca
 * queda en reposo, así que estas pruebas paran el reloj y lo adelantan a mano. Con el reloj
 * parado el cuadro no llega a maquetarse: se comprueba que se crea con su campo, no que
 * se vea en pantalla.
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

    /** El reloj se adelanta a mano: con él suelto, el cuadro nunca queda en reposo. */
    private fun stopTheClock() {
        // El menú ya abierto se termina de componer antes de parar el reloj.
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun theProjectOptionsOpenFromTheTopBar() {
        composeRule.onNodeWithTag("level-current").performClick()
        stopTheClock()
        composeRule.onNodeWithText("Opciones del proyecto").performClick()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithTag("project-name-field").assertExists()
    }

    @Test
    fun theCutPlaneDialogOpensFromTheMenu() {
        composeRule.onNodeWithContentDescription("Más opciones").performClick()
        stopTheClock()
        composeRule.onNodeWithText("Plano de corte").performClick()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithTag("cut-height").assertExists()
    }
}
