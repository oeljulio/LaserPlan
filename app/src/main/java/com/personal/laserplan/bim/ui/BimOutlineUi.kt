package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.addHole
import com.personal.laserplan.bim.presentation.askOutlineEdge
import com.personal.laserplan.bim.presentation.commitOutline
import com.personal.laserplan.bim.presentation.customHole
import com.personal.laserplan.bim.presentation.editedRing
import com.personal.laserplan.bim.presentation.openOutlineProperties
import com.personal.laserplan.bim.presentation.outlineHoles
import com.personal.laserplan.bim.presentation.outlineRing
import com.personal.laserplan.bim.presentation.previewOutline
import com.personal.laserplan.bim.presentation.removableHole
import com.personal.laserplan.bim.presentation.removeHole
import com.personal.laserplan.bim.presentation.resetHole
import com.personal.laserplan.bim.presentation.resetOutline
import com.personal.laserplan.bim.presentation.setOutlineMode
import com.personal.laserplan.bim.presentation.setOutlineTarget
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.BimOutlineMode
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimOutlines
import com.personal.laserplan.geometry.bim.BimSnapReference
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimRoof
import kotlin.math.abs
import kotlin.math.hypot

private const val GRAB_DP = 24
/** Bordes más cortos en pantalla no muestran cuadrado: estorbaría a las esquinas. */
private const val MIN_EDGE_DP = 40
/** El enganche es más corto que el agarre, para poder dejar un borde cerca de un muro sin pegarse. */
private const val SNAP_SHARE = 0.6

/** Gestos sobre el contorno en edición: arrastrar borde o esquina, o tocar para escribir, añadir o quitar. */
internal fun Modifier.bimOutline(
    viewModel: BimEditorViewModel,
    state: State<BimEditorUiState>,
    tolerancePx: Double
): Modifier = pointerInput(viewModel) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val current = state.value
        val edit = current.outline ?: return@awaitEachGesture
        val width = size.width.toDouble()
        val height = size.height.toDouble()
        val viewport = current.viewport
        val scale = viewport.scaleFor(width, height)
        val toleranceMm = tolerancePx / scale
        fun model(at: Offset) = viewport.screenToModel(at.x.toDouble(), at.y.toDouble(), width, height)
        fun screen(p: BimPoint2) = viewport.modelToScreen(p, width, height)
            .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
        fun gap(a: Offset) = hypot(down.position.x - a.x, down.position.y - a.y)
        val rings = listOfNotNull(viewModel.outlineRing()?.let { null to it }) + viewModel.outlineHoles()
        val minEdge = MIN_EDGE_DP.dp.toPx()
        // El tirador visible más cercano, de cualquier contorno; en empate manda la esquina.
        val grip = rings.flatMap { (id, ring) ->
            ring.indices.map { Grip(id, ring, it, null, gap(screen(ring[it]))) } +
                ring.indices.filter { length(ring, it) * scale >= minEdge }
                    .map { Grip(id, ring, null, it, gap(screen(middle(ring, it))) + 1.0f) }
        }.filter { it.gap <= GRAB_DP.dp.toPx() }.minByOrNull { it.gap }
        val vertex = grip?.vertex
        val edge = grip?.edge
        if (grip != null) viewModel.setOutlineTarget(grip.holeId)
        val levelId = current.activeLevelId
        // Las referencias se calculan una vez por gesto: el modelo no cambia mientras se arrastra.
        val references = if (grip == null) emptyList() else BimOutlines.references(current.document, levelId) +
            rings.filter { it.second !== grip.ring }
                .flatMap { BimOutlines.edges(it.second, if (it.first == null) "contorno" else "hueco") }
        val angle = BimGridCommands.spec(current.document)?.angleDeg ?: 0.0
        val snapMm = toleranceMm * SNAP_SHARE
        var dragging = false
        var latest: List<BimPoint2>? = null
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    latest = null
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val moved = change.position - down.position
                if (!dragging && moved.getDistance() > viewConfiguration.touchSlop) dragging = true
                if (dragging && edit.mode == BimOutlineMode.MOVE && grip != null) {
                    change.consume()
                    if (change.pressed) {
                        val ring = grip.ring
                        val guides: List<BimSnapReference>
                        if (vertex != null) {
                            val snap = BimOutlines.snappedVertex(
                                references, ring, vertex, model(change.position), snapMm, angle
                            )
                            latest = BimOutlines.moveVertex(ring, vertex, snap.first)
                            guides = snap.second
                        } else {
                            val normal = BimOutlines.outward(ring, edge!!)
                            val raw = moved.x / scale * normal.first - moved.y / scale * normal.second
                            val snap = BimOutlines.snappedDistance(references, ring, edge, raw, snapMm)
                            latest = BimOutlines.moveEdge(ring, edge, snap.first)
                            guides = listOfNotNull(snap.second)
                        }
                        viewModel.previewOutline(latest, guides)
                    }
                }
                if (!change.pressed) {
                    val ready = latest
                    if (ready != null) viewModel.commitOutline(ready)
                    else if (!dragging) {
                        val at = model(change.position)
                        when (edit.mode) {
                            BimOutlineMode.MOVE -> edge?.let(viewModel::askOutlineEdge)
                            BimOutlineMode.ADD -> {
                                val near = rings.map { it to BimOutlines.nearestEdge(it.second, at) }
                                    .minByOrNull { it.second.second }
                                if (near != null && near.second.second <= toleranceMm * 2) {
                                    viewModel.setOutlineTarget(near.first.first)
                                    viewModel.commitOutline(
                                        BimOutlines.insert(near.first.second, near.second.first, at)
                                    )
                                }
                            }
                            BimOutlineMode.HOLE -> viewModel.addHole(at)
                            BimOutlineMode.REMOVE -> if (vertex != null) {
                                viewModel.commitOutline(BimOutlines.remove(grip.ring, vertex))
                            }
                        }
                    }
                    break
                }
            }
        } finally {
            // Si el gesto se interrumpe no queda una silueta sin guardar.
            if (viewModel.state.outline?.preview != null) viewModel.previewOutline(null)
        }
    }
}

/** Tirador tocado: esquina o borde de un contorno. */
private class Grip(
    val holeId: BimBuildingId?, val ring: List<BimPoint2>, val vertex: Int?, val edge: Int?, val gap: Float
)

private fun length(ring: List<BimPoint2>, edge: Int): Double = ring[edge].distanceTo(ring[(edge + 1) % ring.size])

private fun middle(ring: List<BimPoint2>, edge: Int): BimPoint2 {
    val a = ring[edge]
    val b = ring[(edge + 1) % ring.size]
    return BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0)
}

/** Contornos propios de la planta, a trazos, y los tiradores del que se edita. */
internal fun DrawScope.drawOutlines(
    state: BimEditorUiState, viewModel: BimEditorViewModel, measurer: TextMeasurer, ink: Color,
    /** Dibuja a rayas los contornos de forjados y cubiertas de la planta. */
    own: Boolean = true
) {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(p: BimPoint2) = state.viewport.modelToScreen(p, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    fun path(ring: List<BimPoint2>) = Path().apply {
        ring.forEachIndexed { i, p ->
            val at = screen(p)
            if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
        }
        close()
    }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(18f, 10f))
    val contours = state.document.slabs().filter { it.levelId == state.activeLevelId }.map { it.outline } +
        state.document.elements().filterIsInstance<BimRoof>().filter { it.levelId == state.activeLevelId }
            .map { it.outline }
    if (own) contours.filter { it.isNotEmpty() }.forEach {
        drawPath(path(it), Color(0xFF667085), style = Stroke(1.5.dp.toPx(), pathEffect = dashes))
    }
    val edit = state.outline ?: return
    val outer = viewModel.outlineRing() ?: return
    val holes = viewModel.outlineHoles().map { it.second }
    drawPath(path(outer), ink.copy(alpha = 0.10f))
    val holeInk = Color(0xFFB54708)
    holes.forEach { drawPath(path(it), Color.White.copy(alpha = 0.55f)) }
    val scale = state.viewport.scaleFor(width, height)
    val half = 7.dp.toPx()
    (listOf(outer to ink) + holes.map { it to holeInk }).forEach { (ring, color) ->
        drawPath(path(ring), color, style = Stroke(2.dp.toPx()))
        ring.indices.forEach { i ->
            val pixels = length(ring, i) * scale
            if (pixels < MIN_EDGE_DP.dp.toPx()) return@forEach
            val at = screen(middle(ring, i))
            if (edit.mode == BimOutlineMode.MOVE) {
                drawRect(Color.White, Offset(at.x - half, at.y - half), Size(2 * half, 2 * half))
                drawRect(color, Offset(at.x - half, at.y - half), Size(2 * half, 2 * half), style = Stroke(2.dp.toPx()))
            }
            val layout = measurer.measure(
                Math.round(length(ring, i)).toString(),
                TextStyle(color = color, fontSize = 11.sp, background = Color.White)
            )
            // La longitud queda por dentro del borde, sin pisar el tirador.
            val normal = BimOutlines.outward(ring, i)
            val inset = half + 4.dp.toPx() +
                abs(normal.first.toFloat()) * layout.size.width / 2f +
                abs(normal.second.toFloat()) * layout.size.height / 2f
            val place = Offset(
                at.x - normal.first.toFloat() * inset - layout.size.width / 2f,
                at.y + normal.second.toFloat() * inset - layout.size.height / 2f
            )
            if (place.x >= 0f && place.y >= 0f && place.x < size.width && place.y < size.height) {
                drawText(layout, topLeft = place)
            }
        }
        ring.forEach {
            val at = screen(it)
            val rim = if (edit.mode == BimOutlineMode.REMOVE) Color(0xFFD92D20) else color
            drawCircle(Color.White, 8.dp.toPx(), at)
            drawCircle(rim, 8.dp.toPx(), at, style = Stroke(2.dp.toPx()))
        }
    }
    if (edit.preview != null) drawSnapGuides(edit.guides, ::screen, measurer)
}

/** La referencia enganchada, prolongada por toda la vista y con su nombre. */
private fun DrawScope.drawSnapGuides(
    guides: List<BimSnapReference>, screen: (BimPoint2) -> Offset, measurer: TextMeasurer
) {
    val color = Color(0xFFD6249F)
    val dashes = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
    guides.forEachIndexed { index, guide ->
        val a = screen(guide.start)
        val b = screen(guide.end)
        val length = hypot(b.x - a.x, b.y - a.y)
        if (length > 1f) {
            val reach = (size.width + size.height) / length
            val along = b - a
            drawLine(color, a - along * reach, b + along * reach, 1.dp.toPx(), pathEffect = dashes)
            drawLine(color, a, b, 3.dp.toPx())
        } else {
            drawCircle(color, 12.dp.toPx(), a, style = Stroke(2.dp.toPx()))
        }
        val layout = measurer.measure(
            guide.label, TextStyle(color = color, fontSize = 13.sp, background = Color.White)
        )
        // Arriba, donde el dedo no la tapa; una por línea.
        drawText(
            layout, topLeft = Offset(
                (size.width - layout.size.width) / 2f, 72.dp.toPx() + index * (layout.size.height + 4.dp.toPx())
            )
        )
    }
}

/** Acciones de la edición de contorno y el cuadro para mover un borde una distancia exacta. */
@Composable
internal fun BimOutlineBar(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    val edit = state.outline ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (viewModel.customHole()) {
            OutlinedButton(
                onClick = viewModel::resetHole, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Hueco automático") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = edit.mode == BimOutlineMode.ADD,
                onClick = { viewModel.setOutlineMode(BimOutlineMode.ADD) },
                label = { Text("+ Esquina") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            )
            FilterChip(
                selected = edit.mode == BimOutlineMode.REMOVE,
                onClick = { viewModel.setOutlineMode(BimOutlineMode.REMOVE) },
                label = { Text("− Esquina") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = edit.mode == BimOutlineMode.HOLE,
                onClick = { viewModel.setOutlineMode(BimOutlineMode.HOLE) },
                label = { Text("+ Hueco") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            )
            OutlinedButton(
                onClick = viewModel::removeHole, enabled = viewModel.removableHole(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Quitar hueco", maxLines = 1) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = viewModel::resetOutline, contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Seguir muros", maxLines = 1) }
            OutlinedButton(
                onClick = viewModel::openOutlineProperties, contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("Propiedades", maxLines = 1) }
        }
    }
    val edge = edit.askEdge ?: return
    val ring = viewModel.editedRing() ?: return
    if (edge !in ring.indices) return
    var text by remember(edge) { mutableStateOf("") }
    val value = text.trim().replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = { viewModel.askOutlineEdge(null) },
        title = { Text("Mover este borde") },
        text = {
            Column {
                Text("Hacia fuera en mm. Con signo menos, hacia dentro.")
                BimNumberField(
                    text, { text = it }, label = { Text("Distancia mm") },
                    modifier = Modifier.testTag("outline-distance")
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = value != null && value != 0.0,
                onClick = { viewModel.commitOutline(BimOutlines.moveEdge(ring, edge, value!!)) }
            ) { Text("Mover") }
        },
        dismissButton = { TextButton(onClick = { viewModel.askOutlineEdge(null) }) { Text("Cancelar") } }
    )
}
