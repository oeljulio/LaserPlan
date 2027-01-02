package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.aimColumnAt
import com.personal.laserplan.bim.presentation.aimOpeningAt
import com.personal.laserplan.bim.presentation.aimWallAt
import com.personal.laserplan.bim.presentation.placeColumnAt
import com.personal.laserplan.bim.presentation.placeOpening
import com.personal.laserplan.bim.presentation.placeWallPointAt
import com.personal.laserplan.bim.presentation.previewOpening
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningPlacement
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimScene
import com.personal.laserplan.geometry.bim.BimSnapKind
import com.personal.laserplan.geometry.bim.BimStoreys
import com.personal.laserplan.geometry.bim.BimWallReferenceBuilder
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Capa de apuntado en 3D: un dedo señala (la mira va por encima) y al soltar se coloca;
 * dos dedos desplazan y acercan. Para girar queda el cubo de vistas.
 */
@Composable
internal fun Bim3DAim(
    state: BimEditorUiState,
    viewModel: BimEditorViewModel,
    camera: BimOrbitCamera?,
    onCamera: (BimOrbitCamera?) -> Unit,
    scene: BimScene?,
    onAiming: (Boolean) -> Unit
) {
    val latestState = rememberUpdatedState(state)
    val latestCamera = rememberUpdatedState(camera)
    val latestScene = rememberUpdatedState(scene)
    val latestAiming = rememberUpdatedState(onAiming)
    var aim by remember { mutableStateOf<Offset?>(null) }
    // El dedo está donde no se puede situar un punto en el suelo.
    var lost by remember { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    Canvas(
        Modifier.fillMaxSize().testTag("bim-3d-aim").pointerInput(viewModel) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val lift = 64.dp.toPx()
                val width = size.width.toDouble()
                val height = size.height.toDouble()
                var current = latestCamera.value
                var navigating = false
                var finger = down.position
                var floor: FloorAim? = null
                fun point() {
                    val target = if (!latestState.value.offsetAim) finger
                    else Offset(finger.x, if (finger.y < 2 * lift) finger.y / 2 else finger.y - lift)
                    aim = target
                    val view = current ?: return
                    latestAiming.value(true)
                    val tool = latestState.value.activeTool
                    if (tool == BimEditorTool.COLUMN || tool == BimEditorTool.WALL || tool == BimEditorTool.OBJECT) {
                        val found = floorAim(latestState.value, view, target, width, height, 24.dp.toPx())
                        floor = found
                        lost = found == null
                        viewModel.aimColumnAt(found?.point, found?.toleranceMm ?: 1.0)
                        viewModel.aimWallAt(found?.point, found?.toleranceMm ?: 1.0, found?.gridMm ?: 100.0)
                        return
                    }
                    val model = latestScene.value ?: return
                    viewModel.aimOpeningAt(
                        view.hit(model, target.x.toDouble(), target.y.toDouble(), width, height)
                    )
                }
                fun stop() {
                    aim = null
                    lost = false
                    viewModel.previewOpening(null, 0.0)
                    viewModel.aimColumnAt(null, 1.0)
                    viewModel.aimWallAt(null, 1.0, 100.0)
                    latestAiming.value(false)
                }
                point()
                down.consume()
                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.size >= 2) {
                        if (!navigating) {
                            navigating = true
                            stop()
                        }
                        val centre = event.calculateCentroid()
                        val start = current
                        if (start != null && centre.x.isFinite()) {
                            val pan = event.calculatePan()
                            val next = start.pan(pan.x.toDouble(), pan.y.toDouble(), height).zoomAt(
                                event.calculateZoom().toDouble(), centre.x.toDouble(), centre.y.toDouble(),
                                width, height
                            )
                            current = next
                            onCamera(next)
                        }
                    } else if (!navigating && pressed.isNotEmpty() && pressed.first().position != finger) {
                        finger = pressed.first().position
                        point()
                    }
                    event.changes.forEach { it.consume() }
                    if (pressed.isEmpty()) break
                }
                if (!navigating) {
                    val tool = latestState.value.activeTool
                    val found = floor
                    // En el suelo, la muestra se retira antes de poner: el muro encadenado deja la suya.
                    if (tool != BimEditorTool.OPENING) stop()
                    when (tool) {
                        BimEditorTool.COLUMN, BimEditorTool.OBJECT ->
                            found?.let { viewModel.placeColumnAt(it.point, it.toleranceMm) }
                        BimEditorTool.WALL -> found?.let {
                            viewModel.placeWallPointAt(it.point, it.toleranceMm, it.gridMm)
                        }
                        else -> {
                            viewModel.placeOpening()
                            stop()
                        }
                    }
                }
            }
        }
    ) {
        val view = camera ?: return@Canvas
        state.openingPreview?.let { drawOpeningAim(state, it, view, measurer) }
        val ghost = state.previewGhost as? BimColumn
        if (aim != null && ghost != null) drawColumnAim(state, ghost, view)
        val piece = state.previewGhost as? BimObject
        if (aim != null && piece != null) drawObjectAim(state, piece, view)
        if (state.activeTool == BimEditorTool.WALL) drawWallAim(state, view)
        aim?.let { at ->
            val found = if (state.activeTool == BimEditorTool.OPENING) state.openingPreview != null else !lost
            val colour = if (!found) Color(0xFFD92D20) else Color(0xFF12B76A)
            drawCircle(colour, 5.dp.toPx(), at)
            drawLine(colour, Offset(at.x - 16.dp.toPx(), at.y), Offset(at.x + 16.dp.toPx(), at.y), 2.dp.toPx())
            drawLine(colour, Offset(at.x, at.y - 16.dp.toPx()), Offset(at.x, at.y + 16.dp.toPx()), 2.dp.toPx())
            if (lost) {
                val text = measurer.measure(
                    "Gira la vista para ver el suelo",
                    TextStyle(color = Color.White, background = Color(0xDD10213A), fontSize = 14.sp)
                )
                val left = (at.x - text.size.width / 2f).coerceIn(0f, maxOf(0f, size.width - text.size.width))
                drawText(text, topLeft = Offset(left, at.y + 20.dp.toPx()))
            }
        }
    }
}

/** Punto del suelo señalado, con el alcance de los imanes y el paso de rejilla que le tocan. */
private data class FloorAim(val point: BimPoint2, val toleranceMm: Double, val gridMm: Double)

/**
 * Punto del suelo de la planta activa bajo [target] y alcance de los imanes allí, equivalente
 * a [reachPx] píxeles. Nulo si la vista mira el suelo de canto.
 */
private fun floorAim(
    state: BimEditorUiState, camera: BimOrbitCamera, target: Offset, width: Double, height: Double, reachPx: Float
): FloorAim? {
    val z = state.document.level(state.activeLevelId)?.elevationMm ?: return null
    val point = camera.ground(target.x.toDouble(), target.y.toDouble(), width, height, z) ?: return null
    val right = camera.basis().first
    val here = camera.project(BimPoint3(point.xMm, point.yMm, z), width, height) ?: return null
    val there = camera.project(
        BimPoint3(point.xMm + right.xMm * 100.0, point.yMm + right.yMm * 100.0, z), width, height
    ) ?: return null
    val pixels = hypot(there.first - here.first, there.second - here.second) / 100.0
    if (pixels <= 0.0) return null
    // Los mismos pasos que en planta según lo cerca que se esté.
    val gridMm = when {
        pixels * 100.0 < 12.0 -> 1000.0
        pixels * 100.0 < 28.0 -> 500.0
        else -> 100.0
    }
    return FloorAim(point, (reachPx / pixels).coerceIn(1.0, 1000.0), gridMm)
}

/** El pilar que se va a poner, con su altura, y con qué pilares queda alineado. */
private fun DrawScope.drawColumnAim(state: BimEditorUiState, column: BimColumn, camera: BimOrbitCamera) {
    val base = state.document.level(column.levelId)?.elevationMm ?: return
    fun screen(point: BimPoint2, z: Double): Offset? = camera
        .project(BimPoint3(point.xMm, point.yMm, z), size.width.toDouble(), size.height.toDouble())
        ?.let { Offset(it.first.toFloat(), it.second.toFloat()) }
    val ink = Color(0xFF12B76A)
    fun line(from: Offset?, to: Offset?, width: Float, effect: PathEffect? = null) {
        if (from != null && to != null) drawLine(ink, from, to, width.dp.toPx(), pathEffect = effect)
    }
    val top = base + column.heightMm
    BimElementPlacement.rings(column).forEach { ring ->
        ring.indices.forEach {
            val a = ring[it]
            val b = ring[(it + 1) % ring.size]
            line(screen(a, base), screen(b, base), 3f)
            line(screen(a, top), screen(b, top), 2f)
            line(screen(a, base), screen(a, top), 2f)
        }
    }
    val at = column.location
    val dashes = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
    state.document.elements().filterIsInstance<BimColumn>()
        .filter { it.levelId == column.levelId && it.id != column.id }
        .filter { abs(it.location.xMm - at.xMm) < 1.0 || abs(it.location.yMm - at.yMm) < 1.0 }
        .forEach { line(screen(at, base), screen(it.location, base), 1.5f, dashes) }
}

/** La caja que ocupará el objeto, a su altura sobre el suelo. */
private fun DrawScope.drawObjectAim(state: BimEditorUiState, piece: BimObject, camera: BimOrbitCamera) {
    val floor = state.document.level(piece.levelId)?.elevationMm ?: return
    fun screen(point: BimPoint2, z: Double): Offset? = camera
        .project(BimPoint3(point.xMm, point.yMm, z), size.width.toDouble(), size.height.toDouble())
        ?.let { Offset(it.first.toFloat(), it.second.toFloat()) }
    val ink = Color(0xFF12B76A)
    fun line(from: Offset?, to: Offset?, width: Float) {
        if (from != null && to != null) drawLine(ink, from, to, width.dp.toPx())
    }
    val base = floor + piece.elevationMm
    val top = base + piece.heightMm
    BimElementPlacement.rings(piece).forEach { ring ->
        ring.indices.forEach {
            val a = ring[it]
            val b = ring[(it + 1) % ring.size]
            line(screen(a, base), screen(b, base), 3f)
            line(screen(a, top), screen(b, top), 2f)
            line(screen(a, base), screen(a, top), 2f)
        }
    }
}

/** Altura con la que nacen los muros, la misma en planta. */
private const val NEW_WALL_HEIGHT_MM = 2500.0

/** El inicio ya fijado y el muro que saldría hasta el punto señalado, con su grosor y altura. */
private fun DrawScope.drawWallAim(state: BimEditorUiState, camera: BimOrbitCamera) {
    val base = state.document.level(state.activeLevelId)?.elevationMm ?: return
    fun screen(point: BimPoint2, z: Double): Offset? = camera
        .project(BimPoint3(point.xMm, point.yMm, z), size.width.toDouble(), size.height.toDouble())
        ?.let { Offset(it.first.toFloat(), it.second.toFloat()) }
    val ink = Color(0xFF12B76A)
    fun line(from: Offset?, to: Offset?, width: Float, effect: PathEffect? = null) {
        if (from != null && to != null) drawLine(ink, from, to, width.dp.toPx(), pathEffect = effect)
    }
    val start = state.pendingWallStart
    val end = state.previewPoint
    start?.let { point -> screen(point, base)?.let { drawCircle(ink, 7.dp.toPx(), it) } }
    end?.let { point -> screen(point, base)?.let { drawCircle(ink, 4.dp.toPx(), it) } }
    state.snapCandidate?.takeIf { it.kind == BimSnapKind.TRACKING }?.let { candidate ->
        // Guía hasta el punto con el que se está alineando.
        val anchors = state.document.nodes().filter { it.levelId == state.activeLevelId }
            .map { it.position } + listOfNotNull(start)
        val to = candidate.point
        val dashes = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        listOfNotNull(
            anchors.firstOrNull { it != to && it.xMm == to.xMm },
            anchors.firstOrNull { it != to && it.yMm == to.yMm }
        ).forEach { line(screen(it, base), screen(to, base), 1.5f, dashes) }
    }
    if (start == null || end == null || start.distanceTo(end) < 1.0) return
    val (a, b) = BimWallReferenceBuilder.axis(start, end, state.wallReference, state.drawingThicknessMm)
    val length = a.distanceTo(b)
    if (length <= 0.0) return
    val half = state.drawingThicknessMm / 2.0
    val nx = -(b.yMm - a.yMm) / length * half
    val ny = (b.xMm - a.xMm) / length * half
    val ring = listOf(
        BimPoint2(a.xMm + nx, a.yMm + ny), BimPoint2(b.xMm + nx, b.yMm + ny),
        BimPoint2(b.xMm - nx, b.yMm - ny), BimPoint2(a.xMm - nx, a.yMm - ny)
    )
    val top = base + NEW_WALL_HEIGHT_MM
    ring.indices.forEach {
        val one = ring[it]
        val two = ring[(it + 1) % ring.size]
        line(screen(one, base), screen(two, base), 3f)
        line(screen(one, top), screen(two, top), 2f)
        line(screen(one, base), screen(one, top), 2f)
    }
    // La línea que se está marcando, que puede ser el eje o una cara.
    line(screen(start, base), screen(end, base), 1f)
}

/** El hueco sobre la cara del muro que se está mirando y la distancia libre a cada lado. */
private fun DrawScope.drawOpeningAim(
    state: BimEditorUiState, opening: BimOpening, camera: BimOrbitCamera, measurer: TextMeasurer
) {
    val document = state.document
    val wall = document.wall(opening.hostWallId) ?: return
    val a = document.node(wall.startNodeId)?.position ?: return
    val b = document.node(wall.endNodeId)?.position ?: return
    val length = a.distanceTo(b)
    val ux = (b.xMm - a.xMm) / length
    val uy = (b.yMm - a.yMm) / length
    val eye = camera.eye()
    // La cara del lado desde el que se mira.
    val side = if (ux * (eye.yMm - a.yMm) - uy * (eye.xMm - a.xMm) >= 0.0) 1.0 else -1.0
    val offset = side * wall.thicknessMm / 2.0
    val base = BimStoreys.wallBase(document, wall)
    val sill = (opening.sillHeightMm as? com.personal.laserplan.geometry.bim.BimSillHeight.Defined)?.valueMm ?: 0.0
    val bottom = base + sill
    val top = bottom + opening.heightMm
    fun screen(station: Double, z: Double): Offset? = camera.project(
        BimPoint3(a.xMm + ux * station - uy * offset, a.yMm + uy * station + ux * offset, z),
        size.width.toDouble(), size.height.toDouble()
    )?.let { Offset(it.first.toFloat(), it.second.toFloat()) }
    val ink = Color(0xFF12B76A)
    fun line(from: Offset?, to: Offset?, width: Float = 3f) {
        if (from != null && to != null) drawLine(ink, from, to, width.dp.toPx())
    }
    val start = opening.offsetFromStartMm
    val end = start + opening.widthMm
    val corners = listOf(screen(start, bottom), screen(end, bottom), screen(end, top), screen(start, top))
    corners.indices.forEach { line(corners[it], corners[(it + 1) % corners.size]) }
    val gaps = BimOpeningPlacement.distances(document, opening)
    val middle = (bottom + top) / 2.0
    listOf(Triple(start - gaps.first, start, gaps.first), Triple(end, end + gaps.second, gaps.second))
        .forEach { (from, to, value) ->
            if (value < 1.0) return@forEach
            val one = screen(from, middle)
            val two = screen(to, middle)
            line(one, two, 2f)
            val at = screen((from + to) / 2.0, middle) ?: return@forEach
            val text = measurer.measure(
                value.roundToInt().toString(),
                TextStyle(color = Color.White, background = Color(0xDD10213A), fontSize = 14.sp)
            )
            drawText(text, topLeft = Offset(at.x - text.size.width / 2f, at.y - text.size.height - 4.dp.toPx()))
        }
}
