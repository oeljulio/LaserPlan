package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.personal.laserplan.bim.presentation.editAxes
import com.personal.laserplan.bim.presentation.setOpeningType
import com.personal.laserplan.bim.presentation.toggleLevelRingBeams
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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

/** Categorías de la barra inferior, en el orden en que se construye. */
private enum class BimToolCategory(val label: String) {
    SETOUT("Replanteo"), STRUCTURE("Estructura"), ARCHITECTURE("Arquitectura"), SLABS("Forjados"), PLANS("Planos")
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
    onSheets: () -> Unit,
    onSchedule: () -> Unit,
    onFit: () -> Unit
) {
    var category by rememberSaveable { mutableStateOf(BimToolCategory.ARCHITECTURE) }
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
    var views by rememberSaveable { mutableStateOf(false) }
    if (views) BimViewsDialog(viewModel) { views = false }
    var schedules by rememberSaveable { mutableStateOf(false) }
    if (schedules) AlertDialog(
        onDismissRequest = { schedules = false },
        title = { Text("Cuadros") },
        text = {
            Column {
                TextButton(onClick = { schedules = false; onSchedule() }) { Text("Superficies útiles") }
                TextButton(onClick = { schedules = false; columnSchedule = true }) { Text("Pilares") }
            }
        },
        confirmButton = { TextButton(onClick = { schedules = false }) { Text("Cerrar") } }
    )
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
    fun opening(label: String, type: BimOpeningType): Pair<String, () -> Unit> =
        label to { onAids(false); viewModel.setOpeningType(type); viewModel.setTool(BimEditorTool.OPENING) }
    val tools: List<Pair<String, () -> Unit>> = when (category) {
        BimToolCategory.SETOUT -> listOf(
            "Ejes" to {
                if (state.document.draftingItems().any { it is BimGridLine }) viewModel.editAxes()
                else editingGrid = true
            },
            "Niveles" to { editingLevel = true }
        )
        BimToolCategory.STRUCTURE -> listOf(
            "Cimientos" to { editingFoundation = true }, tool("Pilar", BimEditorTool.COLUMN),
            tool("Viga", BimEditorTool.BEAM), "Zuncho" to { viewModel.toggleLevelRingBeams() },
            "Cálculo" to { editingStructure = true }
        )
        BimToolCategory.ARCHITECTURE -> listOf(
            tool("Muro", BimEditorTool.WALL), opening("Puerta", BimOpeningType.DOOR),
            opening("Ventana", BimOpeningType.WINDOW), opening("Paso", BimOpeningType.PASSAGE),
            tool("Recinto", BimEditorTool.ROOM)
        )
        BimToolCategory.SLABS -> listOf(
            tool("Forjado", BimEditorTool.SLAB), tool("Cubierta", BimEditorTool.ROOF),
            tool("Escalera", BimEditorTool.STAIR), tool("Hueco", BimEditorTool.HOLE)
        )
        BimToolCategory.PLANS -> listOf(
            tool("Cota", BimEditorTool.DIMENSION), tool("Texto", BimEditorTool.TEXT),
            tool("Área", BimEditorTool.AREA), "Vistas" to { views = true }, "Plano" to onPlan,
            "Láminas" to onSheets, "Cuadros" to { schedules = true }
        // Con una vista abierta no se cambian las áreas ni se abre el plano entero.
        ).filter { state.openView == null || it.first != "Área" && it.first != "Plano" }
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
        // Una categoría cabe en una fila que se puede tocar con el dedo.
        val perRow = if (tools.size > 4) 5 else 4
        tools.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (label, action) ->
                    Button(
                        onClick = action, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        // Todas las categorías a la vista: cada una ocupa según lo largo de su nombre.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            @Composable
            fun tab(label: String, chosen: Boolean, onClick: () -> Unit) = Surface(
                modifier = Modifier.weight(label.length + 1f).heightIn(min = 48.dp)
                    .semantics { selected = chosen },
                onClick = onClick,
                shape = MaterialTheme.shapes.small,
                color = if (chosen) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall)
                }
            }
            BimToolCategory.values().forEach { item -> tab(item.label, category == item) { category = item } }
            tab("Ayudas", aidsOpen) { onAids(!aidsOpen) }
        }
    }
}
