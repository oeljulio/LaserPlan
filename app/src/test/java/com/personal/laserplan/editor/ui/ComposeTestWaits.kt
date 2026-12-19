package com.personal.laserplan.editor.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import android.os.Looper
import org.robolectric.Shadows

/**
 * Espera determinista para pruebas Robolectric + Compose que dependen de E/S
 * en un hilo de fondo del planificador Android y de publicación en el Handler
 * principal. Alterna el vaciado de Compose con el del looper principal de
 * Robolectric para no depender del intercalado.
 */
internal fun <A : ComponentActivity> AndroidComposeTestRule<ActivityScenarioRule<A>, A>.waitForState(
    timeoutMs: Long = 5_000L,
    message: String = "Timeout esperando estado de UI",
    condition: () -> Boolean
) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
        waitForIdle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        if (condition()) {
            waitForIdle()
            return
        }
        Thread.sleep(10)
    }
    waitForIdle()
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    check(condition()) { message }
}
