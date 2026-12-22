package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.BimInteractionTolerances
import com.personal.laserplan.bim.presentation.BimViewportTransform
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimVertexId
import kotlin.math.ceil
import kotlin.math.floor

@Composable
fun BimEditorRoute(viewModel: BimEditorViewModel) {
    val state = viewModel.state
    BimEditorScreen(
        state = state,
        onActivateTool = viewModel::activateTool,
        onCanvasTap = viewModel::onCanvasTap,
        onUpdateWall = viewModel::updateSelectedWall
    )
}

/**
 * Editor inicial de planta BIM. El Canvas representa una proyección derivada
 * del documento; los gestos modifican únicamente el estado de cámara o envían
 * comandos al ViewModel y al modelo de dominio.
 */
@Composable
private fun BimEditorScreen(
    state: BimEditorUiState,
    onActivateTool: (BimEditorTool) -> Unit,
    onCanvasTap: (BimPoint2, BimVertexId?) -> Unit,
    onUpdateWall: (Double, Double, Double) -> Unit
) {
    val selectedWall = state.selectedWallId?.let(state.document::wall)
    val selectedLength = state.selectedWallId?.let(state.document::wallLengthMm)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val axisColor = MaterialTheme.colorScheme.outline
    val wallColor = MaterialTheme.colorScheme.primary
    val selectedColor = MaterialTheme.colorScheme.tertiary
    var viewport by remember { mutableStateOf(BimViewportTransform()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val fitPaddingPx = with(LocalDensity.current) { 48.dp.toPx().toDouble() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("LaserPlan", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Editor BIM · revisión " + state.document.revision,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = {
                    val footprint = state.document.walls().flatMap { wall ->
                        state.document.wallFootprint(wall.id)
                    }
                    viewport = if (footprint.isEmpty() || canvasSize.width <= 0 || canvasSize.height <= 0) {
                        BimViewportTransform()
                    } else {
                        BimViewportTransform.fitToBounds(
                            minXmm = footprint.minOf { it.xMm },
                            minYmm = footprint.minOf { it.yMm },
                            maxXmm = footprint.maxOf { it.xMm },
                            maxYmm = footprint.maxOf { it.yMm },
                            widthPx = canvasSize.width.toDouble(),
                            heightPx = canvasSize.height.toDouble(),
                            paddingPx = fitPaddingPx
                        )
                    }
                }
            ) {
                Text("Ajustar")
            }
            TextButton(onClick = { viewport = BimViewportTransform() }) {
                Text("Vista inicial")
            }
            Button(onClick = { onActivateTool(BimEditorTool.WALL) }) {
                Text("＋ Muro")
            }
        }

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .onSizeChanged { canvasSize = it }
                .testTag("bim-plan-canvas")
                .pointerInput(state.activeTool, state.document.revision) {
                    detectTapGestures { tap ->
                        val point = viewport.screenToModel(
                            tap.x.toDouble(),
                            tap.y.toDouble(),
                            size.width.toDouble(),
                            size.height.toDouble()
                        )
                        // La tolerancia es de interacción en pantalla (24 dp), no
                        // una tolerancia geométrica: solo reutiliza el ID exacto
                        // del vértice cuyo marcador ha tocado el usuario.
                        val vertexHitRadiusPx =
                            BimInteractionTolerances.VERTEX_PICK_RADIUS_DP.dp.toPx()
                        val vertexId = state.document.vertices()
                            .map { vertex ->
                                val screen = viewport.modelToScreen(
                                    vertex.position,
                                    size.width.toDouble(),
                                    size.height.toDouble()
                                )
                                val dx = screen.xPx - tap.x
                                val dy = screen.yPx - tap.y
                                vertex to (dx * dx + dy * dy)
                            }
                            .filter { (_, distanceSquared) ->
                                distanceSquared <= vertexHitRadiusPx * vertexHitRadiusPx
                            }
                            .minByOrNull { it.second }
                            ?.first?.id
                        onCanvasTap(point, vertexId)
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        viewport = viewport.transformed(
                            zoomChange = zoom.toDouble(),
                            panXpx = pan.x.toDouble(),
                            panYpx = pan.y.toDouble(),
                            centroidXpx = centroid.x.toDouble() - size.width / 2.0,
                            centroidYpx = centroid.y.toDouble() - size.height / 2.0
                        )
                    }
                }
        ) {
            val width = size.width.toDouble()
            val height = size.height.toDouble()
            val scale = viewport.scaleFor(width, height).toFloat()
            val centerX = size.width / 2f + viewport.panXpx.toFloat()
            val centerY = size.height / 2f + viewport.panYpx.toFloat()

            // Mantiene una separación visual legible de la rejilla al alejarse.
            val gridStepMm = when {
                500.0 * scale >= 48.0 -> 500
                1_000.0 * scale >= 48.0 -> 1_000
                2_000.0 * scale >= 48.0 -> 2_000
                else -> 5_000
            }
            val leftMm = -centerX / scale
            val rightMm = (size.width - centerX) / scale
            val bottomMm = (centerY - size.height) / scale
            val topMm = centerY / scale
            val firstX = (ceil(leftMm / gridStepMm) * gridStepMm).toInt()
            val lastX = (floor(rightMm / gridStepMm) * gridStepMm).toInt()
            val firstY = (ceil(bottomMm / gridStepMm) * gridStepMm).toInt()
            val lastY = (floor(topMm / gridStepMm) * gridStepMm).toInt()

            if (firstX <= lastX) {
                for (x in firstX..lastX step gridStepMm) {
                    val screenX = centerX + x * scale
                    drawLine(
                        gridColor,
                        Offset(screenX, 0f),
                        Offset(screenX, size.height),
                        1.dp.toPx()
                    )
                }
            }
            if (firstY <= lastY) {
                for (y in firstY..lastY step gridStepMm) {
                    val screenY = centerY - y * scale
                    drawLine(
                        gridColor,
                        Offset(0f, screenY),
                        Offset(size.width, screenY),
                        1.dp.toPx()
                    )
                }
            }
            drawLine(axisColor, Offset(centerX, 0f), Offset(centerX, size.height), 1.5.dp.toPx())
            drawLine(axisColor, Offset(0f, centerY), Offset(size.width, centerY), 1.5.dp.toPx())

            state.document.walls().forEach { wall ->
                val points = state.document.wallFootprint(wall.id)
                val path = Path().apply {
                    val first = viewport.modelToScreen(
                        points.first(), width, height
                    ).toOffset()
                    moveTo(first.x, first.y)
                    points.drop(1).forEach { point ->
                        val offset = viewport.modelToScreen(point, width, height).toOffset()
                        lineTo(offset.x, offset.y)
                    }
                    close()
                }
                val isSelected = wall.id == state.selectedWallId
                drawPath(path, if (isSelected) selectedColor else wallColor)
                if (isSelected) {
                    drawPath(path, selectedColor, style = Stroke(width = 3.dp.toPx()))
                }
            }

            // Los nodos se dibujan encima de los perfiles para facilitar su selección.
            state.document.vertices().forEach { vertex ->
                drawCircle(
                    axisColor,
                    radius = 3.dp.toPx(),
                    center = viewport.modelToScreen(
                        vertex.position, width, height
                    ).toOffset()
                )
            }

            state.pendingWallStart?.let { pending ->
                drawCircle(
                    selectedColor,
                    radius = 7.dp.toPx(),
                    center = viewport.modelToScreen(pending, width, height).toOffset()
                )
            }
        }

        Text(
            text = "Pellizca para ampliar o reducir · arrastra para desplazar.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = state.saveStatus,
            style = MaterialTheme.typography.labelSmall,
            color = if (state.saveStatus.startsWith("Error")) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            }
        )

        Text(
            text = state.message.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (selectedWall != null && selectedLength != null) {
            WallPropertiesPanel(selectedWall, selectedLength, onUpdateWall)
        } else {
            Text(
                text = "Modelo: " + state.document.walls().size + " muros · Nivel 0",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WallPropertiesPanel(
    wall: BimWall,
    lengthMm: Double,
    onApply: (Double, Double, Double) -> Unit
) {
    var lengthText by remember(wall.id, lengthMm) { mutableStateOf(lengthMm.toString()) }
    var thicknessText by remember(wall.id, wall.thicknessMm) {
        mutableStateOf(wall.thicknessMm.toString())
    }
    var heightText by remember(wall.id, wall.heightMm) {
        mutableStateOf(wall.heightMm.toString())
    }
    var validationMessage by remember(wall.id) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Muro seleccionado", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = lengthText,
                onValueChange = { lengthText = it; validationMessage = null },
                modifier = Modifier.weight(1f),
                label = { Text("Longitud") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            OutlinedTextField(
                value = thicknessText,
                onValueChange = { thicknessText = it; validationMessage = null },
                modifier = Modifier.weight(1f),
                label = { Text("Espesor") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
        OutlinedTextField(
            value = heightText,
            onValueChange = { heightText = it; validationMessage = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Altura · Z") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        Text(
            "La altura se aprecia en sección o vista 3D, no en planta. Todas las medidas están en mm.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        validationMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                val length = lengthText.toDoubleOrNullFlexible()
                val thickness = thicknessText.toDoubleOrNullFlexible()
                val height = heightText.toDoubleOrNullFlexible()
                if (length == null || thickness == null || height == null) {
                    validationMessage = "Introduce valores numéricos válidos en milímetros."
                } else {
                    validationMessage = null
                    onApply(length, thickness, height)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Aplicar propiedades")
        }
    }
}

private fun String.toDoubleOrNullFlexible(): Double? =
    trim().replace(',', '.').toDoubleOrNull()

private fun com.personal.laserplan.bim.presentation.BimScreenPoint.toOffset(): Offset =
    Offset(xPx.toFloat(), yPx.toFloat())
