package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimRingBeam
import com.personal.laserplan.geometry.bim.BimWall

/** Cerramiento del muro seleccionado: un botón que abre sus medidas y armado. */
@Composable
internal fun BimRingBeamRow(wall: BimWall, viewModel: BimEditorViewModel) {
    var editing by remember(wall.id) { mutableStateOf(false) }
    val beam = wall.ringBeam
    OutlinedButton(
        onClick = { editing = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ring-beam")
    ) {
        Text(
            if (beam == null) "Añadir cerramiento"
            else "Cerramiento " + short(beam.heightMm) + " mm · " + beam.barCount + "Ø" + short(beam.barMm)
        )
    }
    if (!editing) return
    val start = beam ?: BimRingBeam()
    val labels = listOf("Alto mm", "Barras", "Ø barras mm", "Ø estribos mm", "Estribos cada mm")
    var texts by remember(wall.id, beam) {
        mutableStateOf(listOf(
            short(start.heightMm), start.barCount.toString(), short(start.barMm),
            short(start.stirrupMm), short(start.stirrupSpacingMm)
        ))
    }
    val values = texts.map { it.trim().replace(',', '.').toDoubleOrNull() }
    val result = runCatching {
        val v = values.map { it!! }
        BimRingBeam(v[0], v[1].toInt(), v[2], v[3], v[4])
    }
    AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text("Cerramiento") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Ancho: el del muro. Armado declarado, sin cálculo estructural.",
                    style = MaterialTheme.typography.bodySmall
                )
                labels.forEachIndexed { index, label ->
                    OutlinedTextField(
                        value = texts[index],
                        onValueChange = { new -> texts = texts.toMutableList().also { it[index] = new } },
                        label = { Text(label) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
                if (beam != null) {
                    TextButton(onClick = { editing = false; viewModel.setRingBeam(wall.id, null) }) {
                        Text("Quitar cerramiento", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = result.isSuccess,
                onClick = { editing = false; viewModel.setRingBeam(wall.id, result.getOrThrow()) }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancelar") } }
    )
}

private fun short(value: Double): String =
    if (value == Math.rint(value)) value.toLong().toString() else value.toString()
