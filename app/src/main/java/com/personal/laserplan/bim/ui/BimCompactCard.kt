package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
    warning: String? = null,
    note: String? = null,
    /** Botones de tipo, copiar y elegir varios. */
    actions: (@Composable () -> Unit)? = null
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
        // Todas las acciones en la cabecera: la ficha queda en dos filas.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            TextButton(
                onClick = onMore, modifier = Modifier.testTag("card-more"),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) { Text("Más") }
            if (onTurn != null) IconButton(
                onClick = onTurn, modifier = Modifier.semantics { contentDescription = "Girar 90°" }
            ) { Text("⟳", style = MaterialTheme.typography.titleLarge) }
            if (onHide != null) BimHideButton(onHide)
            if (onDelete != null) IconButton(
                onClick = onDelete, modifier = Modifier.semantics { contentDescription = "Borrar" }
            ) { TrashIcon(MaterialTheme.colorScheme.error) }
            IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Cerrar" }) {
                Text("✕", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (fields.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fields.forEachIndexed { index, field ->
                    BimNumberField(
                        value = texts.getOrElse(index) { field.text },
                        onValueChange = { new -> texts = texts.toMutableList().also { it[index] = new } },
                        readOnly = field.readOnly,
                        steps = bimMillimetreSteps(field.label),
                        label = { Text(field.label, maxLines = 1) },
                        modifier = Modifier.weight(1f).testTag(field.tag),
                        onDone = { commit() }
                    )
                }
            }
        }
        if (actions != null) BimCardActions(actions)
        if (note != null) {
            Text(
                note, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        if (warning != null) {
            Text(
                warning, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        // Solo aparece si hay algo escrito sin aplicar.
        if (texts != initial) {
            Button(
                onClick = { commit() }, modifier = Modifier.align(Alignment.End).testTag("card-apply")
            ) { Text("Aplicar") }
        }
    }
}

/** Papelera dibujada aquí para no añadir la librería de iconos ampliada. */
@Composable
private fun TrashIcon(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val line = 2.dp.toPx()
        fun stroke(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(size.width * x1, size.height * y1), Offset(size.width * x2, size.height * y2), line)
        stroke(0.1f, 0.22f, 0.9f, 0.22f)
        stroke(0.36f, 0.08f, 0.64f, 0.08f)
        stroke(0.22f, 0.22f, 0.28f, 0.94f)
        stroke(0.78f, 0.22f, 0.72f, 0.94f)
        stroke(0.28f, 0.94f, 0.72f, 0.94f)
        stroke(0.42f, 0.4f, 0.43f, 0.76f)
        stroke(0.58f, 0.4f, 0.57f, 0.76f)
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
