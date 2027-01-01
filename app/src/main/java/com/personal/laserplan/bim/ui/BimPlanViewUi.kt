package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.hiddenIds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import com.personal.laserplan.geometry.bim.BimFoundationIds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimPlanPiece
import com.personal.laserplan.geometry.bim.BimPlanView
import com.personal.laserplan.geometry.bim.BimPlanViewBuilder
import com.personal.laserplan.geometry.bim.BimPoint2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Planta en pantalla: [updating] mientras se calcula otra; [error] si no se pudo. */
internal data class BimPlanViewState(val view: BimPlanView?, val updating: Boolean, val error: String?)

/** Planta ya montada y con qué se montó. */
internal class BimPlanEntry(
    val document: Any, val cutHeightMm: Double, val hidden: Set<String>, val result: Result<BimPlanView>
) {
    fun matches(state: BimEditorUiState) =
        document === state.document && cutHeightMm == state.cutHeightMm && hidden == state.hiddenIds
}

/** Última planta de cada nivel: volver del 3D o cambiar de nivel no la rehace. */
internal typealias BimPlanCache = HashMap<Any, BimPlanEntry>

/** Planta calculada fuera del hilo de la interfaz; mientras, se conserva la anterior de la misma planta. */
@Composable
internal fun rememberPlanView(state: BimEditorUiState, cache: BimPlanCache): BimPlanViewState {
    var built by remember(state.activeLevelId) { mutableStateOf(cache[state.activeLevelId]) }
    val hidden = state.hiddenIds
    LaunchedEffect(state.document, state.activeLevelId, state.cutHeightMm, hidden) {
        val known = cache[state.activeLevelId]?.takeIf { it.matches(state) }
        val entry = known ?: BimPlanEntry(
            state.document, state.cutHeightMm, hidden,
            withContext(Dispatchers.Default) {
                runCatching { BimPlanViewBuilder.of(state.document, state.activeLevelId, state.cutHeightMm, hidden = hidden) }
            }
        )
        cache[state.activeLevelId] = entry
        built = entry
    }
    val last = cache[state.activeLevelId]?.takeIf { it.matches(state) } ?: built
    val current = last?.matches(state) == true
    return BimPlanViewState(
        last?.result?.getOrNull(), !current,
        last?.takeIf { current }?.result?.exceptionOrNull()?.let {
            "No se pudo dibujar la planta: " + (it.message ?: "error desconocido")
        }
    )
}

/** Lo que tardó en montarse la planta visible: corte del modelo por fases y datos de recintos. */
@Composable
internal fun BimPlanTimings(view: BimPlanView?, dataMillis: Long?, modifier: Modifier = Modifier) {
    val parts = view?.millis.orEmpty()
    val text = listOfNotNull(
        // Las fases «(suma)» reparten el corte entre núcleos: no se suman otra vez.
        view?.let { "Planta " + parts.filterNot { part -> part.first.endsWith("(suma)") }.sumOf { part -> part.second } + " ms" },
        parts.takeIf { it.isNotEmpty() }?.joinToString(" · ") { (phase, millis) -> "$phase $millis" },
        dataMillis?.let { "Recintos y datos $it ms" }
    ).joinToString("\n")
    if (text.isEmpty()) return
    Text(
        text,
        modifier = modifier.widthIn(max = 220.dp).background(MaterialTheme.colorScheme.surface)
            .padding(6.dp).testTag("bim-plan-timings"),
        style = MaterialTheme.typography.labelSmall
    )
}

private val INK = Color(0xFF344054)
private val SOFT = Color(0xFF667085)

private fun DrawScope.modelPath(state: BimEditorUiState, pieces: List<BimPlanPiece>): Path {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val path = Path()
    path.fillType = PathFillType.EvenOdd
    pieces.forEach { piece -> piece.rings.forEach { path.ringTo(state, it, width, height) } }
    return path
}

private fun Path.ringTo(state: BimEditorUiState, ring: List<BimPoint2>, width: Double, height: Double) {
    ring.forEachIndexed { index, point ->
        val at = state.viewport.modelToScreen(point, width, height)
        if (index == 0) moveTo(at.xPx.toFloat(), at.yPx.toFloat()) else lineTo(at.xPx.toFloat(), at.yPx.toFloat())
    }
    close()
}

/** Lo que se ve bajo el corte, de abajo arriba, tapando lo que queda debajo. */
internal fun DrawScope.drawPlanBelow(
    state: BimEditorUiState, view: BimPlanView, surface: Color, primary: Color,
    /** Cota desde la que lo visto tapa lo de debajo; nula es la de la planta activa. */
    floorMm: Double? = null
) {
    val floor = floorMm ?: state.document.level(state.activeLevelId)?.elevationMm ?: 0.0
    view.below.forEach { piece ->
        val path = modelPath(state, listOf(piece))
        val selected = piece.id != null &&
            (piece.id == state.selectedSlabId?.value || piece.id == state.selectedElementId?.value)
        // El suelo no tapa la rejilla; lo que sobresale de él sí oculta lo de abajo.
        if (piece.heightMm > floor + 1.0) drawPath(path, surface)
        if (selected) drawPath(path, primary.copy(alpha = 0.15f))
        drawPath(path, if (selected) primary else SOFT, style = Stroke(if (selected) 3f else 1.2f))
    }
}

/** El color de cada clase de pieza en el 3D, para que la planta de cubiertas se vea igual. */
private fun surfaceInk(kind: BimMeshKind): Color = when (kind) {
    BimMeshKind.SLAB -> Color(0.76f, 0.73f, 0.68f)
    BimMeshKind.ROOF, BimMeshKind.UPSTAND -> Color(0.73f, 0.42f, 0.30f)
    BimMeshKind.COLUMN, BimMeshKind.STAIR, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL, BimMeshKind.FOOTING,
    BimMeshKind.RAILING, BimMeshKind.BEAM -> Color(0.62f, 0.64f, 0.68f)
    BimMeshKind.DRAINAGE, BimMeshKind.DOOR, BimMeshKind.SHUTTER -> Color(0.66f, 0.49f, 0.33f)
    BimMeshKind.TILING, BimMeshKind.WINDOW -> Color(0.45f, 0.70f, 0.90f)
    BimMeshKind.OBJECT -> Color(0.90f, 0.88f, 0.84f)
    else -> Color(0.86f, 0.87f, 0.89f)
}

/** El edificio visto desde arriba con superficies opacas: cada faldón con su tono. */
internal fun DrawScope.drawPlanSurfaces(state: BimEditorUiState, view: BimPlanView, primary: Color) {
    view.below.forEach { piece ->
        val path = modelPath(state, listOf(piece))
        val selected = piece.id != null &&
            (piece.id == state.selectedSlabId?.value || piece.id == state.selectedElementId?.value)
        val base = surfaceInk(piece.kind)
        drawPath(path, Color(base.red * piece.tone, base.green * piece.tone, base.blue * piece.tone))
        if (selected) drawPath(path, primary.copy(alpha = 0.30f))
        drawPath(path, if (selected) primary else INK.copy(alpha = 0.55f), style = Stroke(if (selected) 3f else 1f))
    }
}

/** Zapatas y riostras, a rayas bajo el suelo. */
internal fun DrawScope.drawPlanFoundation(state: BimEditorUiState, view: BimPlanView) {
    val dashes = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
    view.foundation.forEach { piece ->
        val column = piece.id?.let(BimFoundationIds::column)?.value
        val selected = column != null && state.selectedFoundation?.endsWith("|$column") == true
        drawPath(
            modelPath(state, listOf(piece)), if (selected) Color(0xFF1F5FBF) else Color(0xFF8A6D3B),
            style = Stroke((if (selected) 3 else 1).dp.toPx(), pathEffect = dashes)
        )
    }
}

private val MASONRY_CUT = setOf(BimMeshKind.WALL, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL)
private val MASONRY_FILL = Color(0xFFB8C6D9)
private val LAYER_LINE = Color(0xFF475467)

/**
 * Muros cortados sin fundir sus piezas: primero los contornos y encima los rellenos, que tapan
 * las rayas de los encuentros. Cada material repite el orden para conservar la raya entre capas.
 * El segundo trazo, del color del relleno, sella la junta entre piezas contiguas.
 */
private fun DrawScope.drawMasonry(state: BimEditorUiState, pieces: List<BimPlanPiece>) {
    if (pieces.isEmpty()) return
    val paths = pieces.map { it to modelPath(state, listOf(it)) }
    // Uniones redondeadas: en los ingletes, un trazo en punta asoma fuera de la esquina.
    fun line(path: Path, color: Color, width: Float) =
        drawPath(path, color, style = Stroke(width, join = StrokeJoin.Round))
    fun fill(path: Path, color: Color) {
        drawPath(path, color)
        line(path, color, 1f)
    }
    paths.forEach { (_, path) -> line(path, INK, 5f) }
    paths.forEach { (_, path) -> fill(path, MASONRY_FILL) }
    paths.filter { it.first.materialId != null }.groupBy { it.first.materialId }.forEach { (id, group) ->
        val color = id?.let(state.document::material)?.let { materialColor(it.color) } ?: MASONRY_FILL
        group.forEach { (_, path) -> line(path, LAYER_LINE, 3f) }
        group.forEach { (_, path) -> fill(path, color) }
    }
}

/**
 * Resalta los muros elegidos. En los muros por capas la junta de la esquina es la de sus capas,
 * no el inglete del contorno: se toma su reparto y se limita al material realmente cortado.
 */
private fun DrawScope.drawWallSelection(
    state: BimEditorUiState, view: BimPlanView, primary: Color, selectedWalls: Set<String>
) {
    if (selectedWalls.isEmpty()) return
    val walls = view.cut.filter { it.kind == BimMeshKind.WALL || it.kind == BimMeshKind.RING_BEAM }
    fun filled(pieces: List<BimPlanPiece>) = modelPath(state, pieces).apply { fillType = PathFillType.NonZero }
    val (layered, plain) = selectedWalls.partition { it in view.wallShapes }
    val color = primary.copy(alpha = 0.4f)
    drawPath(filled((walls + view.marks).filter { it.id in plain }.distinct()), color)
    if (layered.isEmpty()) return
    val shape = Path().apply { fillType = PathFillType.EvenOdd }
    layered.flatMap { view.wallShapes.getValue(it) }.forEach { rings ->
        rings.forEach { shape.ringTo(state, it, size.width.toDouble(), size.height.toDouble()) }
    }
    // Cada trozo por separado: una unión de todos podría anular solapes.
    (walls + view.marks).distinct().forEach { piece ->
        val part = Path.combine(PathOperation.Intersect, shape, modelPath(state, listOf(piece)))
        if (!part.isEmpty) drawPath(part, color)
    }
}

/** Solo lo elegido, para resaltarlo sobre un dibujo de símbolos. */
internal fun DrawScope.drawPlanSelection(
    state: BimEditorUiState, view: BimPlanView, primary: Color, selectedWalls: Set<String>
) {
    drawWallSelection(state, view, primary, selectedWalls)
    val chosen = listOfNotNull(
        state.selectedElementId?.value, state.selectedOpeningId?.value, state.selectedSlabId?.value
    ).toSet()
    if (chosen.isEmpty()) return
    (view.below + view.cut + view.above + view.marks + view.voids).filter { it.id in chosen }.forEach { piece ->
        val path = modelPath(state, listOf(piece))
        drawPath(path, primary.copy(alpha = 0.2f))
        drawPath(path, primary, style = Stroke(3f))
    }
}

/** Secciones, huecos y, a rayas, lo que queda por encima. */
internal fun DrawScope.drawPlanCut(
    state: BimEditorUiState, view: BimPlanView, surface: Color, primary: Color, selectedWalls: Set<String>
) {
    drawMasonry(state, view.cut.filter { it.kind in MASONRY_CUT })
    view.cut.forEach { piece ->
        val path = modelPath(state, listOf(piece))
        val selected = piece.id == state.selectedElementId?.value || piece.id == state.selectedOpeningId?.value
        when (piece.kind) {
            BimMeshKind.WALL, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL -> Unit
            BimMeshKind.COLUMN -> drawPath(path, if (selected) primary else INK)
            BimMeshKind.DOOR, BimMeshKind.WINDOW, BimMeshKind.SHUTTER -> {
                drawPath(path, surface)
                drawPath(path, if (selected) primary else INK, style = Stroke(2f))
            }
            else -> {
                drawPath(path, Color(0xFFB8C6D9))
                drawPath(path, if (selected) primary else INK, style = Stroke(2f))
            }
        }
    }
    drawWallSelection(state, view, primary, selectedWalls)
    view.marks.filter { it.id == state.selectedOpeningId?.value }.forEach { piece ->
        val path = modelPath(state, listOf(piece))
        drawPath(path, primary.copy(alpha = 0.2f))
        drawPath(path, primary, style = Stroke(3f))
    }
    view.voids.forEach { piece ->
        val ink = if (piece.id == state.selectedElementId?.value) primary else INK
        drawPath(modelPath(state, listOf(piece)), ink, style = Stroke(2f))
        // El aspa indica que es un vacío.
        val ring = piece.rings.first()
        listOf(ring[0] to ring[2], ring[1] to ring[3]).forEach { (a, b) ->
            val from = state.viewport.modelToScreen(a, size.width.toDouble(), size.height.toDouble())
            val to = state.viewport.modelToScreen(b, size.width.toDouble(), size.height.toDouble())
            drawLine(
                ink, Offset(from.xPx.toFloat(), from.yPx.toFloat()), Offset(to.xPx.toFloat(), to.yPx.toFloat()), 1.5f
            )
        }
    }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(14f, 9f))
    view.above.forEach { piece ->
        val selected = piece.id == state.selectedElementId?.value
        drawPath(modelPath(state, listOf(piece)), if (selected) primary else SOFT, style = Stroke(2f, pathEffect = dashes))
    }
}
