package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.addLevel
import com.personal.laserplan.bim.presentation.changeLevel
import com.personal.laserplan.bim.presentation.editAxes
import com.personal.laserplan.bim.presentation.setOpeningType
import com.personal.laserplan.bim.presentation.toggleLevelRingBeams
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personal.laserplan.geometry.bim.BimGridLine
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimOpeningType

/** Fases de obra de la barra inferior, en su orden; solo existen las que tienen herramientas. */
private enum class BimToolCategory(val label: String) {
    SETOUT("Replanteo"), STRUCTURE("Estructura"), MASONRY("Albañilería"), CARPENTRY("Carpintería"),
    NOTE("Anotar"), VIEW("Vista")
}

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
    var category by rememberSaveable { mutableStateOf(BimToolCategory.MASONRY) }
    var editingGrid by rememberSaveable { mutableStateOf(false) }
    if (editingGrid) BimGridDialog(state, viewModel, onSaved = onFit) { editingGrid = false }
    // Un proyecto vacío dice por dónde empezar.
    var hintClosed by rememberSaveable(state.document.id.toString()) { mutableStateOf(false) }
    val untouched = !hintClosed && state.activeTool == BimEditorTool.SELECT && state.document.nodes().isEmpty() &&
        state.document.draftingItems().isEmpty() && state.document.elements().isEmpty()
    var editingFoundation by rememberSaveable { mutableStateOf(false) }
    if (editingFoundation) BimFoundationDialog(state, viewModel) { editingFoundation = false }
    var columnSchedule by rememberSaveable { mutableStateOf(false) }
    if (columnSchedule) BimColumnScheduleDialog(state, viewModel) { columnSchedule = false }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    if (reviewing) BimReviewDialog(state, viewModel) { reviewing = false }
    var editingStructure by rememberSaveable { mutableStateOf(false) }
    if (editingStructure) BimStructureDialog(state, viewModel) { editingStructure = false }
    var editingLevel by rememberSaveable { mutableStateOf(false) }
    if (editingLevel) BimLevelDialog(state, viewModel) { editingLevel = false }
    @Composable
    fun aids(modifier: Modifier) = OutlinedButton(
        onClick = { onAids(!aidsOpen) }, modifier = modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) { Text(if (aidsOpen) "Cerrar ayudas" else "Ayudas") }

    if (state.axis != null) {
        BimAxisBar(state, viewModel) { editingGrid = true }
        return
    }

    if (state.activeTool != BimEditorTool.SELECT) {
        if (state.activeTool == BimEditorTool.STAIR) BimStairChoiceBar(state, viewModel)
        BimOutlineBar(state, viewModel)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.setTool(BimEditorTool.SELECT) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text(if (state.activeTool == BimEditorTool.WALL) "Cancelar" else "Terminar") }
            aids(Modifier.weight(1f))
        }
        return
    }

    fun tool(label: String, tool: BimEditorTool): Pair<String, () -> Unit> =
        label to { onAids(false); viewModel.setTool(tool) }
    val tools: List<Pair<String, () -> Unit>> = when (category) {
        BimToolCategory.SETOUT -> listOf(
            "Ejes" to {
                if (state.document.draftingItems().any { it is BimGridLine }) viewModel.editAxes()
                else editingGrid = true
            },
            "+ Arriba" to { viewModel.addLevel(false) }, "+ Abajo" to { viewModel.addLevelBelow() },
            "Duplicar" to { viewModel.addLevel(true) }, "Niveles" to { editingLevel = true }
        )
        BimToolCategory.STRUCTURE -> listOf(
            "Cimientos" to { editingFoundation = true }, tool("Pilar", BimEditorTool.COLUMN), tool("Viga", BimEditorTool.BEAM), tool("Forjado", BimEditorTool.SLAB),
            tool("Escalera", BimEditorTool.STAIR), tool("Hueco", BimEditorTool.HOLE),
            tool("Cubierta", BimEditorTool.ROOF), "Pilares" to { columnSchedule = true },
            "Cálculo" to { editingStructure = true }
        )
        BimToolCategory.MASONRY -> listOf(
            tool("Muro", BimEditorTool.WALL), tool("Recinto", BimEditorTool.ROOM),
            "Cerramiento" to { viewModel.toggleLevelRingBeams() }
        )
        BimToolCategory.CARPENTRY -> listOf(
            "Puerta" to BimOpeningType.DOOR, "Ventana" to BimOpeningType.WINDOW, "Paso" to BimOpeningType.PASSAGE
        ).map { (label, type) ->
            label to { onAids(false); viewModel.setOpeningType(type); viewModel.setTool(BimEditorTool.OPENING) }
        }
        BimToolCategory.NOTE -> listOf(tool("Cota", BimEditorTool.DIMENSION), tool("Texto", BimEditorTool.TEXT))
        BimToolCategory.VIEW -> listOf(
            tool("Área", BimEditorTool.AREA),
            "Revisar" to { reviewing = true }, "Plano" to onPlan, "Corte" to onCut, "Cuadro" to onSchedule, "Ajustar" to onFit,
            "Subir" to { viewModel.changeLevel(1) }, "Bajar" to { viewModel.changeLevel(-1) }
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (untouched) {
            Surface(tonalElevation = 3.dp, shape = MaterialTheme.shapes.medium) {
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Empieza como en obra", style = MaterialTheme.typography.titleSmall)
                        Text("1. Crea los ejes. 2. Dibuja sobre ellos.", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { category = BimToolCategory.SETOUT; editingGrid = true }) {
                        Text("Crear ejes")
                    }
                    TextButton(onClick = { hintClosed = true }) { Text("✕") }
                }
            }
        }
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
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BimToolCategory.values().forEach { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item.label, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            aids(Modifier)
        }
    }
}
