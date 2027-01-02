package com.personal.laserplan.bim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
    SETOUT("Replanteo"), STRUCTURE("Estructura"), ARCHITECTURE("Arquitectura"), SLABS("Forjados"),
    DRAINS("Pluviales"), METAL("Cerrajería"), PLANS("Planos")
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
    onFit: () -> Unit,
    onGeneral3D: () -> Unit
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
    if (views) BimViewsDialog(viewModel, onGeneral3D) { views = false }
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
    var editingSite by rememberSaveable { mutableStateOf(false) }
    if (editingSite) BimLocationDialog(state, viewModel) { editingSite = false }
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // La herramienta en uso, a la vista.
            Text(
                toolName(state), style = MaterialTheme.typography.titleSmall, maxLines = 1,
                modifier = Modifier.padding(start = 8.dp).testTag("bim-active-tool")
            )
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
            "Niveles" to { editingLevel = true },
            "Parcela" to { editingSite = true }
        )
        BimToolCategory.STRUCTURE -> listOf(
            "Cimientos" to { editingFoundation = true }, tool("Rejilla", BimEditorTool.VENT),
            tool("Pilar", BimEditorTool.COLUMN),
            tool("Viga", BimEditorTool.BEAM), "Zuncho" to { viewModel.toggleLevelRingBeams() },
            "Cálculo" to { editingStructure = true }
        )
        BimToolCategory.ARCHITECTURE -> listOf(
            tool("Muro", BimEditorTool.WALL), opening("Puerta", BimOpeningType.DOOR),
            opening("Ventana", BimOpeningType.WINDOW), opening("Paso", BimOpeningType.PASSAGE),
            tool("Recinto", BimEditorTool.ROOM), tool("Objeto", BimEditorTool.OBJECT),
            tool("Falso techo", BimEditorTool.CEILING), tool("Alicatado", BimEditorTool.TILING)
        )
        BimToolCategory.SLABS -> listOf(
            tool("Forjado", BimEditorTool.SLAB), tool("Cubierta", BimEditorTool.ROOF),
            tool("Escalera", BimEditorTool.STAIR), tool("Hueco", BimEditorTool.HOLE)
        )
        BimToolCategory.DRAINS -> listOf(
            tool("Sumidero", BimEditorTool.DRAIN), tool("Canalón", BimEditorTool.GUTTER),
            tool("Bajante", BimEditorTool.DOWNPIPE), tool("Rebosadero", BimEditorTool.OVERFLOW),
            tool("Canaleta", BimEditorTool.CHANNEL)
        )
        BimToolCategory.METAL -> listOf(
            tool("Barandilla", BimEditorTool.RAILING), tool("Verja", BimEditorTool.GATE)
        )
        BimToolCategory.PLANS -> listOf(
            tool("Cota", BimEditorTool.DIMENSION), tool("Etiqueta", BimEditorTool.TAG),
            tool("Texto", BimEditorTool.TEXT),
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
        // Una sola fila: si no caben, se desliza y la siguiente asoma.
        if (tools.size <= 5) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                tools.forEach { (label, action) -> ToolButton(label, action, Modifier.weight(1f)) }
                repeat(4 - tools.size) { Spacer(Modifier.weight(1f)) }
            }
        } else {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).testTag("bim-tool-row"),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tools.forEach { (label, action) -> ToolButton(label, action, Modifier.width(76.dp)) }
            }
        }
        // Las categorías se deslizan y «Ayudas», que no es una, queda fija al final.
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            @Composable
            fun tab(label: String, chosen: Boolean, onClick: () -> Unit) = Surface(
                modifier = Modifier.heightIn(min = 48.dp).semantics { selected = chosen },
                onClick = onClick,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(Modifier.padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(
                        label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                        color = if (chosen) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        Modifier.padding(top = 4.dp).width(24.dp).height(3.dp).background(
                            if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                    )
                }
            }
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()).testTag("bim-category-row"),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                BimToolCategory.values().forEach { item -> tab(item.label, category == item) { category = item } }
            }
            // Las ayudas no son una categoría: van aparte.
            VerticalDivider(Modifier.fillMaxHeight().padding(vertical = 8.dp))
            tab("Ayudas", aidsOpen) { onAids(!aidsOpen) }
        }
    }
}

/** Botón de una herramienta sin usar: contorno. El relleno queda para lo que está activo. */
@Composable
private fun ToolButton(label: String, action: () -> Unit, modifier: Modifier) = OutlinedButton(
    onClick = action, modifier = modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 2.dp)
) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }

private fun toolName(state: BimEditorUiState): String = when (state.activeTool) {
    BimEditorTool.WALL -> "Muro"
    BimEditorTool.OPENING -> when (state.openingType) {
        BimOpeningType.DOOR -> "Puerta"
        BimOpeningType.WINDOW -> "Ventana"
        BimOpeningType.PASSAGE -> "Paso"
    }
    BimEditorTool.ROOM -> "Recinto"
    BimEditorTool.COLUMN -> "Pilar"
    BimEditorTool.OBJECT -> "Objeto"
    BimEditorTool.BEAM -> "Viga"
    BimEditorTool.DRAIN -> "Sumidero"
    BimEditorTool.GUTTER -> "Canalón"
    BimEditorTool.DOWNPIPE -> "Bajante"
    BimEditorTool.OVERFLOW -> "Rebosadero"
    BimEditorTool.CEILING -> "Falso techo"
    BimEditorTool.TILING -> "Alicatado"
    BimEditorTool.CHANNEL -> "Canaleta"
    BimEditorTool.SLAB -> "Forjado"
    BimEditorTool.RAILING -> "Barandilla"
    BimEditorTool.GATE -> "Verja"
    BimEditorTool.VENT -> "Rejilla"
    BimEditorTool.ROOF -> "Cubierta"
    BimEditorTool.STAIR -> "Escalera"
    BimEditorTool.HOLE -> "Hueco"
    BimEditorTool.DIMENSION -> "Cota"
    BimEditorTool.TAG -> "Etiqueta"
    BimEditorTool.TEXT -> "Texto"
    BimEditorTool.AREA -> "Área"
    else -> ""
}
