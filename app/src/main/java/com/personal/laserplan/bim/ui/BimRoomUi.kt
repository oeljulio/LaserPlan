package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.deleteSelectedSpace
import com.personal.laserplan.bim.presentation.selectSpace
import com.personal.laserplan.bim.presentation.setRoomName
import com.personal.laserplan.bim.presentation.startDividing
import com.personal.laserplan.bim.presentation.updateSelectedSpace
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimRoomReport
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimRoomCommands
import com.personal.laserplan.geometry.bim.BimSpace
import com.personal.laserplan.geometry.jts.BimRoomFace
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import java.util.Locale

/**
 * Sitio de un rótulo de tamaño [size] centrado en [anchor] que no pise los ya
 * [placed]: el propio [anchor] o, si está ocupado, algo más abajo o más arriba.
 */
internal fun labelRect(anchor: Offset, size: Size, placed: List<Rect>): Rect {
    val start = Rect(anchor - Offset(size.width / 2f, size.height / 2f), size)
    val step = size.height
    return listOf(0f, 1f, -1f, 2f, -2f).map { start.translate(0f, it * step) }
        .firstOrNull { candidate -> placed.none { it.overlaps(candidate) } } ?: start
}

private fun squareMeters(areaMm2: Double) = String.format(Locale.US, "%.2f m²", areaMm2 / 1e6)

/** Nombre y superficie útil de cada recinto; el seleccionado se resalta. */
internal fun DrawScope.drawRooms(
    state: BimEditorUiState,
    faces: List<BimRoomFace>,
    measurer: TextMeasurer,
    ink: Color,
    highlight: Color,
    warning: Color
) {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    val labelled = HashSet<BimRoomFace>()
    val placed = ArrayList<Rect>()
    state.document.spaces().filter { it.levelId == state.activeLevelId }.forEach { room ->
        val location = room.location ?: return@forEach
        val face = BimRoomGeometry.faceAt(faces, location)
        if (face != null && room.id == state.selectedSpaceId) {
            val path = Path().apply {
                fillType = PathFillType.EvenOdd
                (listOf(face.outerRing) + face.holes).forEach { ring ->
                    ring.forEachIndexed { index, point ->
                        val p = screen(point)
                        if (index == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                    close()
                }
            }
            drawPath(path, highlight.copy(alpha = 0.2f))
        }
        // Dos recintos en la misma zona (al quitar un muro) no se rotulan encima.
        val shared = face != null && !labelled.add(face)
        val detail = when {
            face == null -> "sin cerrar"
            shared -> "zona compartida"
            else -> squareMeters(face.areaMm2)
        }
        // Sin etiquetas propias la planta va limpia: solo con Recinto se ven los nombres, para
        // saber cuáles hay; un recinto roto se avisa siempre.
        if (face != null && !shared && state.activeTool != BimEditorTool.ROOM) return@forEach
        val layout = measurer.measure(
            numbered(room) + "\n" + detail,
            TextStyle(color = if (face == null || shared) warning else ink, fontSize = 12.sp, textAlign = TextAlign.Center)
        )
        val anchor = screen(if (face == null || shared) location else face.interiorPoint)
        val rect = labelRect(anchor, Size(layout.size.width.toFloat(), layout.size.height.toFloat()), placed)
        placed += rect
        val topLeft = rect.topLeft
        // Fuera de pantalla no se puede pintar texto.
        if (topLeft.x >= 0f && topLeft.y >= 0f && topLeft.x + layout.size.width <= size.width &&
            topLeft.y + layout.size.height <= size.height
        ) drawText(layout, topLeft = topLeft)
    }
}

/** Nombre que recibirán los recintos que se toquen. */
@Composable
internal fun BimRoomOptions(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = state.dividingRooms, onClick = viewModel::startDividing,
            label = { Text("Línea divisoria") }
        )
        BimRoomCommands.names.forEach { name ->
            FilterChip(
                selected = !state.dividingRooms && state.roomName == name,
                onClick = { viewModel.setRoomName(name) },
                label = { Text(name) }
            )
        }
    }
}

/** Propiedades del recinto tocado. */
@Composable
internal fun BimRoomProperties(
    state: BimEditorUiState,
    room: BimSpace,
    faces: List<BimRoomFace>,
    viewModel: BimEditorViewModel
) {
    val focus = LocalFocusManager.current
    var name by remember(room) { mutableStateOf(room.name) }
    var number by remember(room) { mutableStateOf(room.number) }
    val row = BimRoomReport.rows(state.document, room.levelId, faces).firstOrNull { it.room.id == room.id }
    var height by remember(room) { mutableStateOf(row?.heightMm?.let { it.toInt().toString() } ?: "") }
    Column(modifier = Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Recinto", style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f).padding(top = 12.dp))
            TextButton(onClick = viewModel::deleteSelectedSpace) {
                Text("Borrar", color = MaterialTheme.colorScheme.error)
            }
            TextButton(onClick = { viewModel.selectSpace(null) }) { Text("Cerrar") }
        }
        OutlinedTextField(
            value = number, onValueChange = { number = it }, label = { Text("Número") },
            singleLine = true, modifier = Modifier.fillMaxWidth().testTag("room-number")
        )
        OutlinedTextField(
            value = name, onValueChange = { name = it }, label = { Text("Nombre") },
            singleLine = true, modifier = Modifier.fillMaxWidth().testTag("room-name")
        )
        BimNumberField(
            value = height, onValueChange = { height = it }, label = { Text("Altura libre (mm)") },
            modifier = Modifier.fillMaxWidth().testTag("room-height")
        )
        val area = row?.areaMm2
        if (row == null || area == null) {
            Text("Sin cerrar: los muros ya no lo delimitan.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(
                "Útil " + squareMeters(area) + "  ·  perímetro " + meters(row.perimeterMm!!) +
                    (row.volumeMm3?.let { "  ·  volumen " + cubicMeters(it) } ?: ""),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Ventanas " + squareMeters(row.openingAreaMm2(BimOpeningType.WINDOW)) +
                    "  ·  puertas " + squareMeters(row.openingAreaMm2(BimOpeningType.DOOR)) +
                    "  ·  pasos " + squareMeters(row.openingAreaMm2(BimOpeningType.PASSAGE)),
                style = MaterialTheme.typography.bodySmall
            )
        }
        Button(
            onClick = {
                focus.clearFocus(force = true)
                viewModel.updateSelectedSpace(name, height.trim().replace(',', '.').toDoubleOrNull(), number)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Guardar") }
    }
}

private fun numbered(room: BimSpace) =
    if (room.number.isEmpty()) room.name else room.number + " · " + room.name

private fun meters(millimeters: Double) = String.format(Locale.US, "%.2f m", millimeters / 1000.0)

private fun cubicMeters(volumeMm3: Double) = String.format(Locale.US, "%.2f m³", volumeMm3 / 1e9)

/** Cuadro de superficies útiles del nivel. */
@Composable
internal fun BimRoomSchedule(state: BimEditorUiState, faces: List<BimRoomFace>, onClose: () -> Unit) {
    val rows = BimRoomReport.rows(state.document, state.activeLevelId, faces)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Cuadro de superficies") },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (rows.isEmpty()) Text("Todavía no hay recintos.")
                rows.forEach { row ->
                    Row {
                        Text(numbered(row.room), modifier = Modifier.weight(1f))
                        Text(
                            when {
                                row.areaMm2 == null -> "sin cerrar"
                                row.shared -> "compartida"
                                else -> squareMeters(row.areaMm2!!)
                            }
                        )
                    }
                }
                if (rows.isNotEmpty()) {
                    HorizontalDivider()
                    Row {
                        Text("Total útil", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(squareMeters(BimRoomReport.totalAreaMm2(rows)), style = MaterialTheme.typography.titleSmall)
                    }
                }
                state.projection?.let { plan ->
                    Row {
                        Text("Construida", modifier = Modifier.weight(1f))
                        Text(squareMeters(BimRoomGeometry.builtAreaMm2(plan.wallRegions)))
                    }
                    Text(
                        "Construida: por la cara exterior de los muros, patios cerrados incluidos.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    )
}
