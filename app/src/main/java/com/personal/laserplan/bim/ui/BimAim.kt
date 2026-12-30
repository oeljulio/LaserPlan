package com.personal.laserplan.bim.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BIM_SNAP_OPTIONS
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSnapKind
import com.personal.laserplan.geometry.bim.BimWallReference
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val LOUPE_ZOOM = 3f
private const val LOUPE_RADIUS_DP = 64
private const val AIM_OFFSET_DP = 64

/** Convierte un punto de pantalla en una pulsación sobre el modelo, con su tolerancia. */
internal fun tapModel(
    viewModel: BimEditorViewModel,
    state: BimEditorUiState,
    position: Offset,
    tolerancePx: Double,
    width: Double,
    height: Double,
    preview: Boolean = false
) {
    val point = state.viewport.screenToModel(position.x.toDouble(), position.y.toDouble(), width, height)
    val scale = state.viewport.scaleFor(width, height)
    val tolerance = (tolerancePx / scale).coerceIn(1.0, 1000.0)
    val gridMm = when {
        scale * 100.0 < 12.0 -> 1000.0
        scale * 100.0 < 28.0 -> 500.0
        else -> 100.0
    }
    if (preview) viewModel.updatePreviewPoint(point, tolerance, gridMm)
    else viewModel.onCanvasTap(point, tolerance, gridMm)
}

/** [tapModel] con el tamaño del lienzo que recibe el gesto. */
internal fun androidx.compose.ui.input.pointer.PointerInputScope.tapModel(
    viewModel: BimEditorViewModel,
    state: BimEditorUiState,
    position: Offset,
    tolerancePx: Double
) = tapModel(viewModel, state, position, tolerancePx, size.width.toDouble(), size.height.toDouble())

/**
 * Gesto de dibujo: un dedo apunta y fija al soltar; dos dedos desplazan y
 * acercan sin crear nada. [onFinger] informa la posición del dedo mientras apunta.
 */
internal fun Modifier.bimAim(
    viewModel: BimEditorViewModel,
    state: State<BimEditorUiState>,
    tolerancePx: Double,
    onFinger: (Offset?) -> Unit
): Modifier = pointerInput(viewModel) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val width = size.width.toDouble()
        val height = size.height.toDouble()
        val lift = AIM_OFFSET_DP.dp.toPx()
        // Cerca del borde superior la separación se reduce para poder llegar arriba.
        fun target(finger: Offset): Offset =
            if (!state.value.offsetAim) finger
            else Offset(finger.x, if (finger.y < 2 * lift) finger.y / 2 else finger.y - lift)
        fun preview(finger: Offset) {
            onFinger(finger)
            tapModel(viewModel, state.value, target(finger), tolerancePx, width, height, preview = true)
        }
        var finger = down.position
        var navigating = false
        preview(finger)
        down.consume()
        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (!navigating && event.changes.any { it.isConsumed }) {
                // Otro gesto (arrastrar un objeto) se ha quedado el dedo: no se crea nada.
                onFinger(null)
                viewModel.updatePreviewPoint(null)
                return@awaitEachGesture
            }
            if (pressed.size >= 2) {
                if (!navigating) {
                    navigating = true
                    onFinger(null)
                    viewModel.updatePreviewPoint(null)
                }
                val centroid = event.calculateCentroid()
                val pan = event.calculatePan()
                viewModel.transformViewport(
                    event.calculateZoom().toDouble(), pan.x.toDouble(), pan.y.toDouble(),
                    centroid.x - width / 2.0, centroid.y - height / 2.0
                )
            } else if (!navigating && pressed.isNotEmpty() && pressed.first().positionChanged()) {
                finger = pressed.first().position
                preview(finger)
            }
            event.changes.forEach { it.consume() }
            if (pressed.isEmpty()) break
        }
        onFinger(null)
        // El muro conserva su vista previa para seguir desde el primer punto.
        if (state.value.activeTool != BimEditorTool.WALL) viewModel.updatePreviewPoint(null)
        if (!navigating) tapModel(viewModel, state.value, target(finger), tolerancePx, width, height)
    }
}

/** Forma propia de cada captura, para reconocerla antes de soltar. */
internal fun DrawScope.drawSnapMarker(kind: BimSnapKind, c: Offset, color: Color) {
    val r = 8.dp.toPx()
    val w = 2.dp.toPx()
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(color, Offset(c.x + x1 * r, c.y + y1 * r), Offset(c.x + x2 * r, c.y + y2 * r), w)
    fun square() = drawRect(color, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(w))
    when (kind) {
        BimSnapKind.NODE, BimSnapKind.VERTEX, BimSnapKind.ENDPOINT, BimSnapKind.DRAFTING_POINT -> square()
        BimSnapKind.MIDPOINT -> {
            line(-1f, 0.8f, 1f, 0.8f); line(1f, 0.8f, 0f, -1f); line(0f, -1f, -1f, 0.8f)
        }
        BimSnapKind.AXIS_CROSS -> { square(); line(-1f, 0f, 1f, 0f); line(0f, -1f, 0f, 1f) }
        BimSnapKind.AXIS_LINE -> { line(-1.4f, 0f, 1.4f, 0f); drawCircle(color, r / 2, c, style = Stroke(w)) }
        BimSnapKind.INTERSECTION -> { line(-1f, -1f, 1f, 1f); line(-1f, 1f, 1f, -1f) }
        BimSnapKind.PERPENDICULAR -> {
            line(-1f, -1f, -1f, 1f); line(-1f, 1f, 1f, 1f); line(-1f, 0f, 0f, 0f); line(0f, 0f, 0f, 1f)
        }
        BimSnapKind.ON_AXIS -> {
            line(-1f, -1f, 1f, -1f); line(1f, -1f, -1f, 1f); line(-1f, 1f, 1f, 1f); line(1f, 1f, -1f, -1f)
        }
        BimSnapKind.FACE_CORNER -> {
            line(0f, -1f, 1f, 0f); line(1f, 0f, 0f, 1f); line(0f, 1f, -1f, 0f); line(-1f, 0f, 0f, -1f)
        }
        BimSnapKind.FACE -> { square(); line(-1f, 1f, 1f, -1f) }
        BimSnapKind.TRACKING, BimSnapKind.ALIGNMENT, BimSnapKind.EXTENSION -> {
            line(-1.6f, 0f, -0.6f, 0f); line(0.6f, 0f, 1.6f, 0f)
            line(0f, -1.6f, 0f, -0.6f); line(0f, 0.6f, 0f, 1.6f)
        }
        BimSnapKind.PARALLEL -> { line(-1f, 0.4f, 0.4f, -1f); line(-0.4f, 1f, 1f, -0.4f) }
        BimSnapKind.CENTER, BimSnapKind.QUADRANT, BimSnapKind.GRID -> drawCircle(color, r, c, style = Stroke(w))
    }
}

/** Mira en [target] y lupa ampliada en la esquina superior contraria al dedo. */
internal fun DrawScope.drawAimAndLoupe(
    finger: Offset,
    target: Offset,
    color: Color,
    scene: DrawScope.() -> Unit
) {
    val arm = 14.dp.toPx()
    drawLine(color, finger, target, 1.dp.toPx())
    drawLine(color, Offset(target.x - arm, target.y), Offset(target.x + arm, target.y), 1.dp.toPx())
    drawLine(color, Offset(target.x, target.y - arm), Offset(target.x, target.y + arm), 1.dp.toPx())

    val radius = LOUPE_RADIUS_DP.dp.toPx()
    val margin = 8.dp.toPx()
    val x = if (finger.x < size.width / 2) size.width - radius - margin else radius + margin
    val center = Offset(x, radius + margin)
    val circle = Path().apply { addOval(Rect(center, radius)) }
    clipPath(circle) {
        withTransform({
            translate(center.x - target.x, center.y - target.y)
            scale(LOUPE_ZOOM, LOUPE_ZOOM, target)
        }) { scene() }
        drawLine(color, Offset(center.x - radius, center.y), Offset(center.x - arm / 2, center.y), 1.dp.toPx())
        drawLine(color, Offset(center.x + arm / 2, center.y), Offset(center.x + radius, center.y), 1.dp.toPx())
        drawLine(color, Offset(center.x, center.y - radius), Offset(center.x, center.y - arm / 2), 1.dp.toPx())
        drawLine(color, Offset(center.x, center.y + arm / 2), Offset(center.x, center.y + radius), 1.dp.toPx())
    }
    drawCircle(color, radius, center, style = Stroke(2.dp.toPx()))
}

/** Nombre de la captura, longitud y ángulo, bajo la lupa. */
@Composable
internal fun BimAimReadout(state: BimEditorUiState, finger: Offset, canvasWidth: Int) {
    val point: BimPoint2 = state.previewPoint ?: return
    val name = if (state.activeTool != BimEditorTool.WALL) state.previewNote else state.snapCandidate?.kind?.let { kind ->
        BIM_SNAP_OPTIONS.firstOrNull { kind in it.second }?.first
            ?: when (kind) {
                BimSnapKind.GRID -> "Rejilla"
                BimSnapKind.AXIS_CROSS -> "Cruce de ejes"
                BimSnapKind.AXIS_LINE -> "Sobre eje de replanteo"
                BimSnapKind.ALIGNMENT -> "Polar"
                else -> null
            }
    } ?: "Libre"
    val from = state.pendingWallStart ?: state.beamStart ?: state.cotaStart?.point ?: state.separatorStart
    val perpendicular = state.previewCota?.let { BimDimensions.layout(state.document, it).valueMm }
    val measure = perpendicular?.let { "${it.roundToInt()} mm" } ?: from?.let { start ->
        val dx = point.xMm - start.xMm
        val dy = point.yMm - start.yMm
        val angle = (Math.toDegrees(atan2(dy, dx)) + 360.0) % 360.0
        "${hypot(dx, dy).roundToInt()} mm · ${angle.roundToInt()}°"
    }
    val onRight = finger.x < canvasWidth / 2
    Box(Modifier.fillMaxWidth()) {
        Surface(
            tonalElevation = 3.dp,
            modifier = Modifier
                .align(if (onRight) androidx.compose.ui.Alignment.TopEnd else androidx.compose.ui.Alignment.TopStart)
                .padding(top = (2 * LOUPE_RADIUS_DP + 12).dp, start = 8.dp, end = 8.dp)
                .testTag("bim-aim-readout")
        ) {
            Text(
                listOfNotNull(name, measure).joinToString("\n").ifEmpty { "Suelta para colocar" },
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(6.dp)
            )
        }
    }
}

/** Vibración corta cada vez que se engancha una captura distinta. */
@Composable
internal fun BimSnapHaptics(state: BimEditorUiState, aiming: Boolean) {
    val haptics = LocalHapticFeedback.current
    val key = state.snapCandidate?.takeIf { aiming }?.let { it.kind to it.sourceIds }
    LaunchedEffect(key) {
        if (key != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}

/** Menú para elegir qué capturas se usan y cómo se apunta. */
@Composable
internal fun BimSnapMenu(state: BimEditorUiState, viewModel: BimEditorViewModel, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text("Capturas") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Mira por encima del dedo") },
                leadingIcon = { Checkbox(checked = state.offsetAim, onCheckedChange = null) },
                onClick = viewModel::toggleOffsetAim
            )
            BIM_SNAP_OPTIONS.forEach { (label, kinds) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = {
                        Checkbox(checked = state.snapKinds.containsAll(kinds), onCheckedChange = null)
                    },
                    onClick = { viewModel.toggleSnapKinds(kinds) }
                )
            }
        }
    }
}

/** Línea de trazado y grosor de los muros nuevos; ambos quedan guardados. */
@Composable
internal fun BimWallOptions(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    var thickness by remember { mutableStateOf(state.wallThicknessMm.toString().removeSuffix(".0")) }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                BimWallReference.AXIS to "Eje",
                BimWallReference.LEFT_FACE to "Cara izq.",
                BimWallReference.RIGHT_FACE to "Cara der."
            ).forEach { (reference, label) ->
                FilterChip(
                    selected = state.wallReference == reference,
                    onClick = { viewModel.setWallReference(reference) },
                    label = { Text(label) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        BimWallTypeSelector(state.document, state.drawingType?.id, viewModel)
        FilterChip(
            selected = state.chainWalls,
            onClick = viewModel::toggleChainWalls,
            label = { Text("Encadenar") }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (state.drawingType == null) OutlinedTextField(
                value = thickness,
                onValueChange = { text ->
                    thickness = text
                    text.replace(',', '.').toDoubleOrNull()?.let(viewModel::setWallThickness)
                },
                label = { Text("Grosor mm") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            if (state.pendingWallStart != null) {
                OutlinedTextField(
                    value = state.distanceInputMm,
                    onValueChange = viewModel::setDistanceInput,
                    label = { Text("Longitud fija mm") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
