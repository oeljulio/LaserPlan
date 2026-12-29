package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/** Medida principal de la ficha compacta. */
internal class BimCompactField(
    val label: String,
    val text: String,
    val tag: String,
    /** La fija el tipo: se ve, pero se cambia en el tipo. */
    val readOnly: Boolean = false
)

/**
 * Ficha compacta de un objeto tocado: nombre, hasta tres medidas y las acciones.
 * Ocupa poco para que el modelo se siga viendo; el resto está en «Más».
 * [apply] recibe los textos en el orden de [fields].
 */
@Composable
internal fun BimCompactCard(
    /** Identidad del objeto: lo escrito sin aplicar no pasa a otro igual. */
    id: String,
    title: String,
    fields: List<BimCompactField>,
    apply: (List<String>) -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    onTurn: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onHide: ((alike: Boolean) -> Unit)? = null,
    warning: String? = null
) {
    val initial = fields.map { it.text }
    var texts by remember(id, initial) { mutableStateOf(initial) }
    val focus = LocalFocusManager.current
    fun commit() {
        focus.clearFocus(force = true)
        // Aceptar sin cambios no crea una revisión ni un paso de deshacer.
        if (texts != initial) apply(texts)
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            TextButton(onClick = onClose) { Text("Cerrar") }
        }
        if (fields.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fields.forEachIndexed { index, field ->
                    OutlinedTextField(
                        value = texts.getOrElse(index) { field.text },
                        onValueChange = { new -> texts = texts.toMutableList().also { it[index] = new } },
                        readOnly = field.readOnly,
                        label = { Text(field.label, maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commit() }),
                        modifier = Modifier.weight(1f).testTag(field.tag)
                    )
                }
            }
        }
        if (warning != null) {
            Text(
                warning, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onMore, modifier = Modifier.testTag("card-more")) { Text("Más") }
            if (onTurn != null) TextButton(onClick = onTurn) { Text("Girar 90°") }
            // Con cambios sin aplicar, su sitio lo ocupa «Aplicar».
            if (onHide != null && texts == initial) BimHideButton(onHide)
            if (onDelete != null) TextButton(onClick = onDelete) {
                Text("Borrar", color = MaterialTheme.colorScheme.error)
            }
            if (texts != initial) {
                Button(onClick = { commit() }, modifier = Modifier.testTag("card-apply")) { Text("Aplicar") }
            }
        }
    }
}

/** Apartado plegado de una ficha completa. */
@Composable
internal fun BimSection(title: String, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    TextButton(onClick = { open = !open }, modifier = Modifier.fillMaxWidth()) {
        Text((if (open) "▾ " else "▸ ") + title, modifier = Modifier.fillMaxWidth())
    }
    if (open) content()
}
