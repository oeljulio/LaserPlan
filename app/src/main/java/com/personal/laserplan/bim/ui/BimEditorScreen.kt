package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimVertexId
import com.personal.laserplan.bim.presentation.BimInteractionTolerances
import kotlin.math.floor
import kotlin.math.min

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
 * Editor inicial de planta BIM. El Canvas solo representa la proyección derivada
 * del documento; los gestos envían comandos al ViewModel y al modelo de dominio.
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
                .pointerInput(state.activeTool, state.document.revision) {
                    detectTapGestures { tap ->
                        val scale = min(size.width / 10_000f, size.height / 8_000f)
                            .coerceAtLeast(0.0001f)
                        val point = BimPoint2(
                            xMm = ((tap.x - size.width / 2f) / scale).toDouble(),
                            yMm = ((size.height / 2f - tap.y) / scale).toDouble()
                        )
                        // La tolerancia es de interacción en pantalla (24 dp), no
                        // una tolerancia geométrica: se reutiliza el ID exacto del
                        // vértice tocado y nunca se fusionan coordenadas por proximidad.
                        val vertexHitRadiusPx = BimInteractionTolerances.VERTEX_PICK_RADIUS_DP.dp.toPx()
                        val vertexId = state.document.vertices()
                            .map { vertex ->
                                val dx = (vertex.position.xMm - point.xMm) * scale
                                val dy = (vertex.position.yMm - point.yMm) * scale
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
        ) {
            val scale = min(size.width / 10_000f, size.height / 8_000f)
                .coerceAtLeast(0.0001f)
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val halfWidthMm = size.width / (2f * scale)
            val halfHeightMm = size.height / (2f * scale)
            val firstX = (floor(-halfWidthMm / 500f) * 500f).toInt()
            val lastX = (floor(halfWidthMm / 500f) * 500f).toInt()
            for (x in firstX..lastX step 500) {
                val screenX = centerX + x * scale
                drawLine(gridColor, Offset(screenX, 0f), Offset(screenX, size.height), 1.dp.toPx())
            }
            val firstY = (floor(-halfHeightMm / 500f) * 500f).toInt()
            val lastY = (floor(halfHeightMm / 500f) * 500f).toInt()
            for (y in firstY..lastY step 500) {
                val screenY = centerY - y * scale
                drawLine(gridColor, Offset(0f, screenY), Offset(size.width, screenY), 1.dp.toPx())
            }
            drawLine(axisColor, Offset(centerX, 0f), Offset(centerX, size.height), 1.5.dp.toPx())
            drawLine(axisColor, Offset(0f, centerY), Offset(size.width, centerY), 1.5.dp.toPx())

            state.document.vertices().forEach { vertex ->
                drawCircle(
                    axisColor,
                    radius = 3.dp.toPx(),
                    center = toScreen(vertex.position, centerX, centerY, scale)
                )
            }

            state.document.walls().forEach { wall ->
                val points = state.document.wallFootprint(wall.id)
                val path = Path().apply {
                    val first = toScreen(points.first(), centerX, centerY, scale)
                    moveTo(first.x, first.y)
                    points.drop(1).forEach { point ->
                        val offset = toScreen(point, centerX, centerY, scale)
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

            state.pendingWallStart?.let { pending ->
                drawCircle(
                    selectedColor,
                    radius = 7.dp.toPx(),
                    center = toScreen(pending, centerX, centerY, scale)
                )
            }
        }

        Text(
            text = state.saveStatus,
            style = MaterialTheme.typography.labelSmall,
            color = if (state.saveStatus.startsWith("Error")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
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

private fun toScreen(
    point: BimPoint2,
    centerX: Float,
    centerY: Float,
    scale: Float
): Offset = Offset(
    centerX + point.xMm.toFloat() * scale,
    centerY - point.yMm.toFloat() * scale
)
