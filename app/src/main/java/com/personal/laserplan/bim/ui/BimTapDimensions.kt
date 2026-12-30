package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.bim.presentation.moveSelectedElement
import com.personal.laserplan.bim.presentation.cycleDimensionReference
import com.personal.laserplan.bim.presentation.setDimensionValue
import com.personal.laserplan.bim.presentation.updateOpening
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDimensionReference
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimOpeningPlacement
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWallDimensions
import com.personal.laserplan.geometry.bim.BimWallStretch
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Una cota sobre el plano: sus dos puntos en pantalla, su valor y cómo cambiarla. */
private class BimTapDimension(
    val tag: String,
    val title: String,
    val from: Offset,
    val to: Offset,
    val valueMm: Double,
    val apply: (Double) -> Unit
)

private fun BimDimensionReference.shortLabel() = when (this) {
    BimDimensionReference.INTERIOR -> "Int."
    BimDimensionReference.EXTERIOR -> "Ext."
    BimDimensionReference.AXIS -> "Eje"
}

internal fun millimetres(value: Double): String =
    BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/**
 * Cotas del muro o hueco tocado. Tocar el número permite escribir la medida; en
 * un muro se elige la línea medida y qué extremo se mueve.
 */
@Composable
internal fun BoxScope.BimTapDimensions(state: BimEditorUiState, viewModel: BimEditorViewModel, size: IntSize) {
    if (size.width <= 0 || size.height <= 0) return
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    val gap = with(LocalDensity.current) { 40.dp.toPx() }

    /** Separa la cota del muro, hacia el lado [side] de la línea de [from] a [to]. */
    fun aside(from: BimPoint2, to: BimPoint2, side: Int): Pair<Offset, Offset> {
        val a = screen(from)
        val b = screen(to)
        val length = hypot(b.x - a.x, b.y - a.y).coerceAtLeast(1f)
        // La pantalla invierte el eje Y, y con él la izquierda del modelo.
        val shift = Offset((b.y - a.y) / length, -(b.x - a.x) / length) * (gap * side)
        return a + shift to b + shift
    }

    val wall = state.selectedWallId?.let { state.document.wall(it) }
    val opening = state.selectedOpeningId?.let { state.document.opening(it) }
    val faces = remember(state.projection) {
        state.projection?.let { BimRoomGeometry.faces(it.wallRegions) }.orEmpty()
    }
    var moveStart by remember(wall?.id) { mutableStateOf<Boolean?>(null) }
    val dimensions = ArrayList<BimTapDimension>()
    var arrow: Pair<Offset, String>? = null
    var onArrow: () -> Unit = {}
    var flip by remember(state.selectedDimensionId) { mutableStateOf(false) }

    /** Flecha en el extremo que se mueve, apuntando hacia fuera de la medida. */
    fun arrowAt(end: Offset, other: Offset): Pair<Offset, String> {
        val dx = end.x - other.x
        val dy = end.y - other.y
        return end to if (abs(dx) >= abs(dy)) (if (dx > 0) "→" else "←") else (if (dy > 0) "↓" else "↑")
    }
    var reference: Offset? = null

    val line = state.selectedDimensionId?.let { id ->
        state.document.draftingItems().firstOrNull { it.id == id } as? BimDimensionLine
    }
    if (line != null) {
        val layout = BimDimensions.layout(state.document, line)
        if (!layout.broken) {
            val from = screen(layout.lineFrom)
            val to = screen(layout.lineTo)
            dimensions += BimTapDimension("dimension-value", "Medida", from, to, layout.valueMm) {
                viewModel.setDimensionValue(it, flip)
            }
            BimDimensions.movesFrom(state.document, line, flip)?.let { movesFrom ->
                arrow = if (movesFrom) arrowAt(from, to) else arrowAt(to, from)
                if (BimDimensions.canFlip(state.document, line)) onArrow = { flip = !flip }
            }
        }
    } else if (wall != null) {
        val interior = BimWallDimensions.interiorSide(state.document, wall.id) {
            BimRoomGeometry.faceAt(faces, it) != null
        }
        val span = BimWallDimensions.span(state.document, wall.id, state.dimensionReference, interior)
        val (from, to) = aside(span.from, span.to, span.side)
        val movesStart = moveStart ?: BimWallStretch.movesStartByDefault(state.document, wall.id)
        dimensions += BimTapDimension("dimension-length", "Longitud " + state.dimensionReference.shortLabel(),
            from, to, span.lengthMm) { viewModel.setWallFaceLength(it, span.lengthMm, movesStart) }
        arrow = if (movesStart) arrowAt(from, to) else arrowAt(to, from)
        onArrow = { moveStart = !(moveStart ?: BimWallStretch.movesStartByDefault(state.document, wall.id)) }
        reference = (from + to) / 2f
    } else if (opening != null) {
        val host = state.document.wall(opening.hostWallId)
        val a = host?.let { state.document.node(it.startNodeId)?.position }
        val b = host?.let { state.document.node(it.endNodeId)?.position }
        if (host != null && a != null && b != null) {
            val length = a.distanceTo(b)
            fun at(distance: Double) = BimPoint2(
                a.xMm + (b.xMm - a.xMm) * distance / length, a.yMm + (b.yMm - a.yMm) * distance / length
            )
            val (before, after) = BimOpeningPlacement.distances(state.document, opening)
            val left = opening.offsetFromStartMm
            val right = left + opening.widthMm
            fun dimension(tag: String, title: String, from: Double, to: Double, value: Double, apply: (Double) -> Unit) {
                val (p, q) = aside(at(from), at(to), if (host.flipped) -1 else 1)
                dimensions += BimTapDimension(tag, title, p, q, value, apply)
            }
            dimension("dimension-before", "Distancia a la esquina", left - before, left, before) {
                viewModel.updateOpening(opening.copy(offsetFromStartMm = left - before + it))
            }
            dimension("dimension-width", "Anchura del hueco", left, right, opening.widthMm) {
                viewModel.updateOpening(opening.copy(widthMm = it))
            }
            dimension("dimension-after", "Distancia a la otra esquina", right, right + after, after) {
                viewModel.updateOpening(opening.copy(offsetFromStartMm = right + after - it - opening.widthMm))
            }
        }
    } else {
        // Pilar, escalera o hueco: del centro a la cara de muro más cercana en horizontal y vertical.
        val element = state.selectedElementId?.let(state.document::element)?.takeIf { it !is BimRoof }
        if (element != null) {
            val centre = BimElementPlacement.centre(element)
            val rings = state.projection?.wallRegions.orEmpty().flatMap { listOf(it.outerRing) + it.holes }
            nearestFace(rings, centre, horizontal = true)?.let { face ->
                val value = abs(centre.xMm - face.xMm)
                val side = if (centre.xMm > face.xMm) 1.0 else -1.0
                dimensions += BimTapDimension("dimension-x", "Del centro a la cara, en horizontal",
                    screen(face), screen(centre), value) {
                    viewModel.moveSelectedElement((it - value) * side, 0.0)
                }
            }
            nearestFace(rings, centre, horizontal = false)?.let { face ->
                val value = abs(centre.yMm - face.yMm)
                val side = if (centre.yMm > face.yMm) 1.0 else -1.0
                dimensions += BimTapDimension("dimension-y", "Del centro a la cara, en vertical",
                    screen(face), screen(centre), value) {
                    viewModel.moveSelectedElement(0.0, (it - value) * side)
                }
            }
        }
    }
    if (dimensions.isEmpty()) return

    val ink = MaterialTheme.colorScheme.primary
    Canvas(Modifier.matchParentSize()) {
        dimensions.forEach {
            drawLine(ink, it.from, it.to, 2f)
            val length = hypot(it.to.x - it.from.x, it.to.y - it.from.y).coerceAtLeast(1f)
            val tick = Offset(-(it.to.y - it.from.y) / length, (it.to.x - it.from.x) / length) * 10f
            drawLine(ink, it.from - tick, it.from + tick, 2f)
            drawLine(ink, it.to - tick, it.to + tick, 2f)
        }
    }

    var editing by remember(wall?.id, opening?.id, state.selectedDimensionId) { mutableStateOf<String?>(null) }
    dimensions.forEach { dimension ->
        BimDimensionTag(millimetres(dimension.valueMm), (dimension.from + dimension.to) / 2f, dimension.tag) {
            editing = dimension.tag
        }
    }
    val below = with(LocalDensity.current) { Offset(0f, 44.dp.toPx()) }
    reference?.let {
        BimDimensionTag(state.dimensionReference.shortLabel(), it + below, "dimension-reference") {
            viewModel.cycleDimensionReference()
        }
    }
    arrow?.let { (point, symbol) ->
        BimDimensionTag(symbol, point, "dimension-moving-end", onArrow)
    }

    dimensions.firstOrNull { it.tag == editing }?.let { dimension ->
        var text by remember(dimension.tag) { mutableStateOf("") }
        val focus = remember { FocusRequester() }
        fun apply() {
            text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
                ?.let(dimension.apply)
            editing = null
        }
        // Una tarjeta sobre el plano, no un diálogo: deja ver el muro que se cambia.
        Surface(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 148.dp, start = 24.dp, end = 24.dp),
            tonalElevation = 8.dp,
            shadowElevation = 4.dp,
            shape = MaterialTheme.shapes.medium
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(dimension.title, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("mm (ahora " + millimetres(dimension.valueMm) + ")") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { apply() }),
                    modifier = Modifier.focusRequester(focus).testTag("dimension-field")
                )
                Row {
                    TextButton(onClick = { editing = null }) { Text("Cerrar") }
                    TextButton(onClick = { apply() }) { Text("Aplicar") }
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
        }
    }
}

/**
 * Punto de la cara de muro más cercana a [from] siguiendo la horizontal o la vertical, o `null`.
 */
internal fun nearestFace(rings: List<List<BimPoint2>>, from: BimPoint2, horizontal: Boolean): BimPoint2? {
    fun along(p: BimPoint2) = if (horizontal) p.xMm else p.yMm
    fun across(p: BimPoint2) = if (horizontal) p.yMm else p.xMm
    val level = across(from)
    val hit = rings.flatMap { ring ->
        ring.indices.mapNotNull { index ->
            val a = ring[index]
            val b = ring[(index + 1) % ring.size]
            val low = across(a) - level
            val high = across(b) - level
            if (low * high > 0 || abs(across(b) - across(a)) < 1e-6) null
            else along(a) + (along(b) - along(a)) * (level - across(a)) / (across(b) - across(a))
        }
    }.filter { abs(it - along(from)) > 1.0 }.minByOrNull { abs(it - along(from)) } ?: return null
    return if (horizontal) BimPoint2(hit, from.yMm) else BimPoint2(from.xMm, hit)
}

/** Etiqueta tocable centrada en [center], de tamaño suficiente para el dedo. */
@Composable
private fun BoxScope.BimDimensionTag(text: String, center: Offset, tag: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .align(Alignment.TopStart)
            .layout { measurable, constraints ->
                val item = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    item.place(
                        center.x.roundToInt() - item.width / 2, center.y.roundToInt() - item.height / 2
                    )
                }
            }
            .testTag(tag)
            .clickable(onClick = onClick),
        tonalElevation = 6.dp,
        shadowElevation = 2.dp,
        shape = MaterialTheme.shapes.small
    ) {
        Box(Modifier.heightIn(min = 36.dp).widthIn(min = 44.dp), contentAlignment = Alignment.Center) {
            Text(text, Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.labelLarge)
        }
    }
}
