package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import com.personal.laserplan.bim.presentation.setStripFooting
import com.personal.laserplan.geometry.bim.BimStripFooting
import com.personal.laserplan.geometry.bim.BimWall

/** Zapata corrida del muro seleccionado. El muro pasa a arrancar de su cara superior. */
@Composable
internal fun BimStripFootingButton(wall: BimWall, current: BimStripFooting?, viewModel: BimEditorViewModel) {
    var editing by remember(wall.id) { mutableStateOf(false) }
    TextButton(
        onClick = { editing = true },
        contentPadding = PaddingValues(horizontal = 6.dp),
        modifier = Modifier.testTag("strip-footing")
    ) { Text(if (current == null) "Añadir zapata corrida" else "Editar zapata corrida", maxLines = 1) }
    if (!editing) return
    val labels = listOf(
        "Ancho mm", "Canto mm", "Cara superior bajo la planta mm", "Desvío del eje mm (+ a la izquierda)"
    )
    var texts by remember(wall.id, current) {
        mutableStateOf(listOf(
            current?.widthMm ?: 500.0, current?.depthMm ?: 500.0, current?.topMm ?: 600.0, current?.offsetMm ?: 0.0
        ).map { millimeters(it) })
    }
    val result = runCatching {
        val v = texts.map { it.trim().replace(',', '.').toDouble() }
        BimStripFooting(current?.name ?: ("ZC " + wall.id.value.take(4)), wall.id, v[0], v[1], v[2], v[3])
    }
    AlertDialog(
        onDismissRequest = { editing = false },
        title = { Text("Zapata corrida") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "El remate del muro no cambia: solo baja su arranque. Medidas declaradas, sin cálculo.",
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
                if (current != null) {
                    TextButton(onClick = { editing = false; viewModel.setStripFooting(wall.id, null) }) {
                        Text("Quitar zapata corrida", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = result.isSuccess,
                onClick = { editing = false; viewModel.setStripFooting(wall.id, result.getOrThrow()) }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancelar") } }
    )
}
