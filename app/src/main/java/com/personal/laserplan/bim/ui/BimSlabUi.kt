package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimSlab
import java.math.BigDecimal

private fun plain(value: Double) = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

/** Espesor y cota del forjado seleccionado. */
@Composable
internal fun BimSlabProperties(slab: BimSlab, viewModel: BimEditorViewModel) {
    var thickness by remember(slab) { mutableStateOf(plain(slab.thicknessMm)) }
    var top by remember(slab) { mutableStateOf(plain(slab.topOffsetMm)) }
    val focus = LocalFocusManager.current
    val numbers = KeyboardOptions(keyboardType = KeyboardType.Text)
    Column {
        Text(slab.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = thickness, onValueChange = { thickness = it }, label = { Text("Espesor mm") },
                singleLine = true, keyboardOptions = numbers,
                modifier = Modifier.weight(1f).testTag("slab-thickness-field")
            )
            OutlinedTextField(
                value = top, onValueChange = { top = it }, label = { Text("Cota superior mm") },
                singleLine = true, keyboardOptions = numbers, modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                focus.clearFocus()
                viewModel.updateSelectedSlab(
                    thickness.replace(',', '.').toDoubleOrNull(), top.replace(',', '.').toDoubleOrNull()
                )
            }) { Text("Guardar") }
            TextButton(onClick = viewModel::deleteSelectedSlab) {
                Text("Borrar", color = MaterialTheme.colorScheme.error)
            }
            TextButton(onClick = { viewModel.selectSlab(null) }) { Text("Cerrar") }
        }
    }
}
