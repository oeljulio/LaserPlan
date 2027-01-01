package com.personal.laserplan.bim.ui

import android.view.Gravity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.math.BigDecimal
import kotlinx.coroutines.awaitCancellation

/** Lo que hace cada tecla del teclado numérico. */
internal object BimKeypad {
    const val ERASE = "⌫"
    const val SIGN = "±"

    /** Texto tras pulsar [key]; con [fresh], la primera cifra sustituye lo que había. */
    fun press(text: String, key: String, fresh: Boolean): String = when (key) {
        ERASE -> if (fresh) "" else text.dropLast(1)
        SIGN -> if (text.startsWith("-")) text.drop(1) else "-$text"
        "." -> when {
            fresh || text.isEmpty() -> "0."
            '.' in text || ',' in text -> text
            else -> "$text."
        }
        else -> if (fresh || text == "0") key else text + key
    }

    /** Suma [delta] a lo escrito, sin arrastrar errores de coma flotante. */
    fun step(text: String, delta: Int): String {
        val value = text.trim().replace(',', '.').toBigDecimalOrNull() ?: BigDecimal.ZERO
        val result = value.add(BigDecimal(delta))
        return if (result.signum() == 0) "0" else result.stripTrailingZeros().toPlainString()
    }
}

/** Si la etiqueta corresponde a una medida en milímetros, que es lo habitual. */
internal fun bimMillimetreSteps(label: String): Boolean =
    listOf("°", "%", "kN", "kPa", "(m", "Barras", "Contrahuellas", "Giro", "Pendiente", "Orientación")
        .none { it in label }

/**
 * Campo de un número: al tocarlo sale el teclado de la app, más bajo que el del
 * sistema y con saltos de suma y resta. [onDone] se ejecuta al aceptar. Con un
 * teclado físico se sigue pudiendo escribir en él.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun BimNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit,
    readOnly: Boolean = false,
    isError: Boolean = false,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    openAtOnce: Boolean = false,
    /** Falso si el número no está en milímetros: los saltos de 10 y 100 no tienen sentido. */
    steps: Boolean = true,
    onDone: (() -> Unit)? = null
) {
    var open by remember { mutableStateOf(openAtOnce && !readOnly) }
    val focus = LocalFocusManager.current
    val source = remember { MutableInteractionSource() }
    LaunchedEffect(source, readOnly) {
        source.interactions.collect { if (it is PressInteraction.Release && !readOnly) open = true }
    }
    // El teclado del sistema no llega a abrirse.
    InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
        OutlinedTextField(
            value = value, onValueChange = onValueChange, modifier = modifier, label = label,
            readOnly = readOnly, isError = isError, suffix = suffix, supportingText = supportingText,
            singleLine = true, interactionSource = source
        )
    }
    if (open) {
        BimKeypadDialog(
            value, label, steps,
            onAccept = {
                open = false
                focus.clearFocus(force = true)
                onValueChange(it)
                onDone?.invoke()
            },
            onDismiss = {
                open = false
                focus.clearFocus(force = true)
            }
        )
    }
}

/**
 * Teclado numérico pegado al borde inferior y sin oscurecer el plano, para que se siga
 * viendo lo que se cambia. Empieza con el valor actual, que la primera cifra sustituye.
 */
@Composable
internal fun BimKeypadDialog(
    initial: String,
    title: @Composable () -> Unit,
    steps: Boolean,
    onAccept: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    var fresh by remember { mutableStateOf(true) }
    val tight = PaddingValues(0.dp)
    val gap = Arrangement.spacedBy(4.dp)

    @Composable
    fun RowScope.key(key: String, weight: Float = 1f) {
        OutlinedButton(
            onClick = { text = BimKeypad.press(text, key, fresh); fresh = false },
            contentPadding = tight, modifier = Modifier.weight(weight).height(44.dp).testTag("keypad-$key")
        ) { Text(key, style = MaterialTheme.typography.titleLarge) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setGravity(Gravity.BOTTOM)
            window?.setDimAmount(0f)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp, shadowElevation = 8.dp
        ) {
            Column(Modifier.padding(8.dp), verticalArrangement = gap) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    Box(Modifier.weight(1f)) { title() }
                    Text(
                        text.ifEmpty { " " }, style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.testTag("keypad-value")
                    )
                }
                if (steps) Row(horizontalArrangement = gap) {
                    listOf(-100, -10, 10, 100).forEach { delta ->
                        OutlinedButton(
                            onClick = { text = BimKeypad.step(text, delta); fresh = false },
                            contentPadding = tight, modifier = Modifier.weight(1f).height(40.dp)
                        ) { Text((if (delta > 0) "+" else "−") + kotlin.math.abs(delta)) }
                    }
                }
                Row(horizontalArrangement = gap) {
                    key("7"); key("8"); key("9"); key(BimKeypad.ERASE)
                }
                Row(horizontalArrangement = gap) {
                    key("4"); key("5"); key("6"); key(BimKeypad.SIGN)
                }
                Row(horizontalArrangement = gap) {
                    key("1"); key("2"); key("3")
                    TextButton(
                        onClick = onDismiss, contentPadding = tight, modifier = Modifier.weight(1f).height(44.dp)
                    ) { Text("Cancelar") }
                }
                Row(horizontalArrangement = gap) {
                    key("."); key("0", 2f)
                    Button(
                        onClick = { onAccept(text) }, contentPadding = tight,
                        modifier = Modifier.weight(1f).height(44.dp).testTag("keypad-accept")
                    ) { Text("Aceptar") }
                }
            }
        }
    }
}
