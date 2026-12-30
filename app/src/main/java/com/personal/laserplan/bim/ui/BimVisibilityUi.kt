package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
        IconButton(
            onClick = { open = true },
            modifier = Modifier.testTag("card-hide").semantics { contentDescription = "Ocultar" }
        ) { CrossedEye() }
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

/**
 * Ojo tachado que avisa de que hay elementos ocultos; no aparece si se ve todo.
 * Al tocarlo ofrece mostrarlo todo o abrir la lista de visibilidad.
 */
@Composable
internal fun BimHiddenEye(
    state: BimEditorUiState,
    viewModel: BimEditorViewModel,
    onVisibility: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.visibility.isEmpty) return
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(tonalElevation = 3.dp, shape = CircleShape) {
            IconButton(
                onClick = { open = true },
                modifier = Modifier.testTag("hidden-eye").semantics { contentDescription = "Hay elementos ocultos" }
            ) { CrossedEye() }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Mostrar todo") }, onClick = { open = false; viewModel.showAll() })
            DropdownMenuItem(text = { Text("Visibilidad…") }, onClick = { open = false; onVisibility() })
        }
    }
}

/** Icono dibujado aquí para no añadir la librería de iconos ampliada. */
@Composable
private fun CrossedEye() {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(24.dp)) {
        val width = 2.dp.toPx()
        val eye = Path().apply {
            moveTo(size.width * 0.06f, size.height * 0.5f)
            quadraticTo(size.width * 0.5f, size.height * 0.05f, size.width * 0.94f, size.height * 0.5f)
            quadraticTo(size.width * 0.5f, size.height * 0.95f, size.width * 0.06f, size.height * 0.5f)
            close()
        }
        drawPath(eye, color, style = Stroke(width))
        drawCircle(color, size.width * 0.13f)
        drawLine(
            color, Offset(size.width * 0.14f, size.height * 0.12f),
            Offset(size.width * 0.86f, size.height * 0.88f), width, StrokeCap.Round
        )
    }
}
