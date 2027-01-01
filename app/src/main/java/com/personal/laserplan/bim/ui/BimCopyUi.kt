package com.personal.laserplan.bim.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.alongWall
import com.personal.laserplan.bim.presentation.copySelection
import com.personal.laserplan.bim.presentation.endGroup
import com.personal.laserplan.bim.presentation.groupIds
import com.personal.laserplan.bim.presentation.moveGroup
import kotlin.math.abs

/** Fila de acciones de la ficha: si no caben, se deslizan. */
@Composable
internal fun BimCardActions(content: @Composable () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
}

@Composable
internal fun BimCardAction(label: String, tag: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp).testTag(tag)) {
        Text(label, maxLines = 1)
    }
}

/** Cambiar el tipo sin abrir la ficha completa. [options] son identificador y nombre; nulo es sin tipo. */
@Composable
internal fun BimCardType(options: List<Pair<String?, String>>, current: String?, choose: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        val name = options.firstOrNull { it.first == current }?.second ?: "Sin tipo"
        BimCardAction("Tipo: " + name.take(22) + "  ▾", "card-type") { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (id, label) ->
                DropdownMenuItem(
                    text = { Text(if (id == current) "✓ $label" else label) },
                    onClick = { open = false; if (id != current) choose(id) }
                )
            }
        }
    }
}

private enum class BimArrow(val symbol: String, val ux: Double, val uy: Double, val tag: String) {
    LEFT("←", -1.0, 0.0, "left"), RIGHT("→", 1.0, 0.0, "right"),
    UP("↑", 0.0, 1.0, "up"), DOWN("↓", 0.0, -1.0, "down")
}

/** Separación y, para copiar, cuántas veces. Pulsar una flecha lo hace hacia ese lado. */
@Composable
private fun BimDirectionDialog(
    title: String, countable: Boolean, arrows: List<BimArrow>, onPick: (Int, Double, BimArrow) -> Boolean,
    onClose: () -> Unit
) {
    var times by rememberSaveable { mutableStateOf("1") }
    var distance by rememberSaveable { mutableStateOf("1000") }
    var wrong by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BimNumberField(
                    distance, { distance = it },
                    label = { Text(if (countable) "Separación mm" else "Distancia mm") },
                    modifier = Modifier.fillMaxWidth().testTag("copy-distance")
                )
                if (countable) BimNumberField(
                    times, { times = it }, label = { Text("Número de copias") }, steps = false,
                    modifier = Modifier.fillMaxWidth().testTag("copy-times")
                )
                Text("Pulsa hacia dónde:", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    arrows.forEach { arrow ->
                        OutlinedButton(
                            onClick = {
                                val count = times.trim().toIntOrNull()
                                val value = distance.trim().replace(',', '.').toDoubleOrNull()
                                if (count == null || value == null) wrong = "Revisa los números."
                                else if (onPick(count, value, arrow)) onClose()
                                else wrong = "No se pudo: no cabe o pisaría algo."
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("arrow-" + arrow.tag)
                        ) { Text(arrow.symbol, style = MaterialTheme.typography.titleLarge) }
                    }
                }
                wrong?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}

@Composable
internal fun BimCopyDialog(viewModel: BimEditorViewModel, onClose: () -> Unit) {
    // Un hueco solo va a lo largo de su muro: se ofrecen las dos flechas que lo siguen.
    val opening = viewModel.state.selectedOpeningId != null && viewModel.state.group == null
    val arrows = when {
        !opening -> BimArrow.values().toList()
        abs(viewModel.alongWall(1.0, 0.0)) >= abs(viewModel.alongWall(0.0, 1.0)) ->
            listOf(BimArrow.LEFT, BimArrow.RIGHT)
        else -> listOf(BimArrow.DOWN, BimArrow.UP)
    }
    BimDirectionDialog(
        "Copiar", countable = true, arrows,
        onPick = { count, distance, arrow -> viewModel.copySelection(count, distance, arrow.ux, arrow.uy) },
        onClose = onClose
    )
}

/** Ficha que sustituye a la del objeto mientras se eligen varios. */
@Composable
internal fun BimGroupCard(viewModel: BimEditorViewModel) {
    var moving by remember { mutableStateOf(false) }
    var copying by remember { mutableStateOf(false) }
    val count = viewModel.groupIds().size
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "$count elegido(s) · toca objetos para añadir o quitar", style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 8.dp).testTag("group-count")
        )
        BimCardActions {
            if (count > 0) {
                BimCardAction("Mover", "group-move") { moving = true }
                BimCardAction("Copiar", "group-copy") { copying = true }
            }
            BimCardAction("Terminar", "group-end") { viewModel.endGroup() }
        }
    }
    if (moving) BimDirectionDialog(
        "Mover $count objeto(s)", countable = false, BimArrow.values().toList(),
        onPick = { _, distance, arrow ->
            distance > 0.0 && viewModel.moveGroup(arrow.ux * distance, arrow.uy * distance)
        },
        onClose = { moving = false }
    )
    if (copying) BimCopyDialog(viewModel) { copying = false }
}
