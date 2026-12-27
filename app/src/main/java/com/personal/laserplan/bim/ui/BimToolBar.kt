package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimOpeningType

/** Categorías de la barra inferior; solo existen las que tienen herramientas. */
private enum class BimToolCategory(val label: String) { BUILD("Construir"), INSERT("Insertar"), NOTE("Anotar"), VIEW("Vista") }

/**
 * Barra inferior en tres niveles: categoría, herramienta y, con la herramienta
 * activa, sus variantes (que dibuja cada herramienta encima de esta barra).
 */
@Composable
internal fun BimToolBar(
    state: BimEditorUiState,
    viewModel: BimEditorViewModel,
    aidsOpen: Boolean,
    onAids: (Boolean) -> Unit,
    onPlan: () -> Unit,
    onSchedule: () -> Unit,
    onCut: () -> Unit,
    onFit: () -> Unit
) {
    var category by rememberSaveable { mutableStateOf(BimToolCategory.BUILD) }
    var editingLevel by rememberSaveable { mutableStateOf(false) }
    if (editingLevel) BimLevelDialog(state, viewModel) { editingLevel = false }
    @Composable
    fun aids(modifier: Modifier) = OutlinedButton(
        onClick = { onAids(!aidsOpen) }, modifier = modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) { Text(if (aidsOpen) "Cerrar ayudas" else "Ayudas") }

    if (state.activeTool != BimEditorTool.SELECT) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.setTool(BimEditorTool.SELECT) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text(if (state.activeTool == BimEditorTool.WALL) "Cancelar" else "Terminar") }
            aids(Modifier.weight(1f))
        }
        return
    }

    val tools: List<Pair<String, () -> Unit>> = when (category) {
        BimToolCategory.BUILD -> listOf(
            "Muro" to { onAids(false); viewModel.setTool(BimEditorTool.WALL) },
            "Recinto" to { onAids(false); viewModel.setTool(BimEditorTool.ROOM) },
            "Forjado" to { onAids(false); viewModel.setTool(BimEditorTool.SLAB) },
            "Cubierta" to { onAids(false); viewModel.setTool(BimEditorTool.ROOF) },
            "Pilar" to { onAids(false); viewModel.setTool(BimEditorTool.COLUMN) },
            "Escalera" to { onAids(false); viewModel.setTool(BimEditorTool.STAIR) },
            "Hueco" to { onAids(false); viewModel.setTool(BimEditorTool.HOLE) }
        )
        BimToolCategory.INSERT -> listOf(
            "Puerta" to BimOpeningType.DOOR, "Ventana" to BimOpeningType.WINDOW, "Paso" to BimOpeningType.PASSAGE
        ).map { (label, type) ->
            label to { onAids(false); viewModel.setOpeningType(type); viewModel.setTool(BimEditorTool.OPENING) }
        }
        BimToolCategory.NOTE -> listOf(
            "Cota" to { onAids(false); viewModel.setTool(BimEditorTool.DIMENSION) },
            "Texto" to { onAids(false); viewModel.setTool(BimEditorTool.TEXT) }
        )
        BimToolCategory.VIEW -> listOf(
            "Área" to { onAids(false); viewModel.setTool(BimEditorTool.AREA) },
            "Plano" to onPlan, "Corte" to onCut, "Cuadro" to onSchedule, "Ajustar" to onFit,
            "Subir" to { viewModel.changeLevel(1) }, "Bajar" to { viewModel.changeLevel(-1) },
            "+ Planta" to { viewModel.addLevel(false) }, "Copiar planta" to { viewModel.addLevel(true) },
            "Editar planta" to { editingLevel = true }
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Cuatro por fila para que se puedan tocar con el dedo.
        tools.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (label, action) ->
                    Button(
                        onClick = action, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) { Text(label, maxLines = 1) }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BimToolCategory.values().forEach { item ->
                FilterChip(
                    selected = category == item,
                    onClick = { category = item },
                    label = { Text(item.label, maxLines = 1) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }
            aids(Modifier.weight(1f))
        }
    }
}
