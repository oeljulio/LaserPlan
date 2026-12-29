package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.showAll
import com.personal.laserplan.bim.presentation.toggleCategory
import com.personal.laserplan.geometry.bim.BimVisibilityCategory

/** Botón «Ocultar» de una ficha: solo este o todos los iguales. */
@Composable
internal fun BimHideButton(onHide: (alike: Boolean) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.testTag("card-hide")) { Text("Ocultar") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Este elemento") }, onClick = { open = false; onHide(false) })
            DropdownMenuItem(text = { Text("Todos los de su tipo") }, onClick = { open = false; onHide(true) })
        }
    }
}

/** Categorías que se ven y recuperación de lo ocultado uno a uno o por tipo. */
@Composable
internal fun BimVisibilityDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Visibilidad") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BimVisibilityCategory.values().forEach { category ->
                    val visible = category !in state.visibility.categories
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(value = visible, onValueChange = { viewModel.toggleCategory(category) }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = visible, onCheckedChange = null)
                        Text(category.label, Modifier.padding(start = 12.dp))
                    }
                }
                Text(
                    "Ocultar no borra nada y no se guarda al cerrar la app.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        dismissButton = {
            TextButton(onClick = viewModel::showAll, enabled = !state.visibility.isEmpty) { Text("Mostrar todo") }
        }
    )
}

/** Recuerda que falta algo a la vista, para no confundirlo con un borrado. */
@Composable
internal fun BimHiddenNotice(state: BimEditorUiState, viewModel: BimEditorViewModel, modifier: Modifier = Modifier) {
    if (state.visibility.isEmpty) return
    Surface(modifier = modifier.padding(6.dp), tonalElevation = 3.dp, shape = MaterialTheme.shapes.medium) {
        TextButton(onClick = viewModel::showAll) { Text("Hay elementos ocultos · Mostrar todo") }
    }
}
