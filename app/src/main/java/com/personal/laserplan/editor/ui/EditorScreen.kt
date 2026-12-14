package com.personal.laserplan.editor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.edit.IntersectionKind
import com.personal.laserplan.geometry.edit.PlanIntersection
import com.personal.laserplan.geometry.edit.SnapCandidate
import com.personal.laserplan.geometry.edit.SnapKind
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun EditorRoute(viewModel: EditorViewModel) {
    val state by viewModel.state.collectAsState()
    val density = LocalDensity.current.density
    LaunchedEffect(density) {
        viewModel.onIntent(EditorIntent.SetDensity(density.toDouble()))
    }
    EditorScreen(state = state, onIntent = viewModel::onIntent)
}

/**
 * Pantalla del editor 2D.
 *
 * Consume exclusivamente [EditorUiState] y emite [EditorIntent]. No conoce
 * el modelo geométrico ni ejecuta transacciones.
 */
@Composable
fun EditorScreen(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()
    var pointerScreen by remember { mutableStateOf<Offset?>(null) }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TopBar(
            state = state,
            onIntent = onIntent
        )

        HorizontalDivider()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
                    .onSizeChanged { size ->
                        onIntent(
                            EditorIntent.SetCanvasSize(
                                size.width.toDouble(),
                                size.height.toDouble()
                            )
                        )
                    }
                    .pointerInput(state.mode) {
                        val isDrawingMode = state.mode == EditorMode.WALL ||
                            state.mode == EditorMode.RECTANGLE ||
                            state.mode == EditorMode.CIRCLE
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downPos = down.position
                            var lastSinglePos = downPos
                            var dragging = false
                            var multiTouch = false
                            var moved = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    multiTouch = true
                                    moved = true
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (zoom != 1f) {
                                        onIntent(
                                            EditorIntent.Zoom(
                                                zoom.toDouble(),
                                                ScreenPoint(
                                                    centroid.x.toDouble(),
                                                    centroid.y.toDouble()
                                                )
                                            )
                                        )
                                    }
                                    if (pan != Offset.Zero) {
                                        onIntent(
                                            EditorIntent.Pan(
                                                pan.x.toDouble(),
                                                pan.y.toDouble()
                                            )
                                        )
                                    }
                                    event.changes.forEach { it.consume() }
                                } else {
                                    val change = pressed.first()
                                    val pos = change.position
                                    if (!multiTouch) {
                                        val distanceFromDown = (pos - downPos).getDistance()
                                        if (isDrawingMode) {
                                            if (!dragging &&
                                                distanceFromDown > viewConfiguration.touchSlop
                                            ) {
                                                dragging = true
                                                pointerScreen = downPos
                                                onIntent(
                                                    EditorIntent.DragStart(
                                                        ScreenPoint(
                                                            downPos.x.toDouble(),
                                                            downPos.y.toDouble()
                                                        )
                                                    )
                                                )
                                            }
                                            if (dragging) {
                                                pointerScreen = pos
                                                onIntent(
                                                    EditorIntent.DragMove(
                                                        ScreenPoint(
                                                            pos.x.toDouble(),
                                                            pos.y.toDouble()
                                                        )
                                                    )
                                                )
                                                change.consume()
                                            }
                                        } else if (distanceFromDown > viewConfiguration.touchSlop) {
                                            moved = true
                                            val delta = pos - lastSinglePos
                                            if (delta != Offset.Zero) {
                                                onIntent(
                                                    EditorIntent.Pan(
                                                        delta.x.toDouble(),
                                                        delta.y.toDouble()
                                                    )
                                                )
                                                change.consume()
                                            }
                                        }
                                    }
                                    lastSinglePos = pos
                                }
                            }

                            if (!multiTouch) {
                                if (isDrawingMode) {
                                    if (dragging) {
                                        onIntent(EditorIntent.DragEnd)
                                    } else {
                                        onIntent(
                                            EditorIntent.Tap(
                                                ScreenPoint(
                                                    downPos.x.toDouble(),
                                                    downPos.y.toDouble()
                                                )
                                            )
                                        )
                                    }
                                } else if (!moved) {
                                    onIntent(
                                        EditorIntent.Tap(
                                            ScreenPoint(
                                                downPos.x.toDouble(),
                                                downPos.y.toDouble()
                                            )
                                        )
                                    )
                                }
                            }
                            pointerScreen = null
                        }
                    }
            ) {
                val viewport = state.viewport
                val modelSnapshot = state.planSnapshot

                drawGrid(this, viewport, state.gridMm, state.gridEnabled)
                drawRooms(this, viewport, modelSnapshot)
                drawCircles(this, viewport, modelSnapshot)
                drawOpenings(this, viewport, modelSnapshot)
                drawWalls(this, viewport, modelSnapshot)
                drawVertices(this, viewport, modelSnapshot, state.dragPreviewPosition, state.dragVertexId)
                drawReferences(this, viewport, modelSnapshot, state)
                drawDraftPreview(this, viewport, state, textMeasurer)
                drawIntersectionMarkers(this, viewport, state.previewIntersections, textMeasurer)
                drawSnapIndicators(this, viewport, modelSnapshot, state, textMeasurer)
                drawSelectionHighlight(this, viewport, modelSnapshot, state.selection)
                drawLabels(this, viewport, modelSnapshot, textMeasurer)
            }

            // Lupa táctil durante el dibujo
            val pointer = pointerScreen
            if (state.isDraftActive && pointer != null &&
                state.viewport.widthPx > 0 && state.viewport.heightPx > 0
            ) {
                val loupeSizeDp = 120.dp
                val loupeSizePx = with(LocalDensity.current) { loupeSizeDp.toPx() }
                val world = state.viewport.screenToWorld(
                    ScreenPoint(pointer.x.toDouble(), pointer.y.toDouble())
                )
                val loupeViewport = Viewport(
                    center = world,
                    scalePxPerMm = (state.viewport.scalePxPerMm * 2.5)
                        .coerceIn(Viewport.MIN_SCALE, Viewport.MAX_SCALE),
                    widthPx = loupeSizePx.toDouble(),
                    heightPx = loupeSizePx.toDouble()
                )
                val maxX = maxOf(0f, state.viewport.widthPx.toFloat() - loupeSizePx)
                val maxY = maxOf(0f, state.viewport.heightPx.toFloat() - loupeSizePx)
                val offsetX = (pointer.x - loupeSizePx / 2f).coerceIn(0f, maxX)
                val offsetY = (pointer.y - loupeSizePx * 1.5f).coerceIn(0f, maxY)
                Canvas(
                    modifier = Modifier
                        .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                        .size(loupeSizeDp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                ) {
                    drawGrid(this, loupeViewport, state.gridMm, state.gridEnabled)
                    drawRooms(this, loupeViewport, state.planSnapshot)
                    drawCircles(this, loupeViewport, state.planSnapshot)
                    drawOpenings(this, loupeViewport, state.planSnapshot)
                    drawWalls(this, loupeViewport, state.planSnapshot)
                    drawVertices(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        state.dragPreviewPosition,
                        state.dragVertexId
                    )
                    drawReferences(this, loupeViewport, state.planSnapshot, state)
                    drawDraftPreview(this, loupeViewport, state, textMeasurer)
                    drawIntersectionMarkers(
                        this,
                        loupeViewport,
                        state.previewIntersections,
                        textMeasurer
                    )
                    drawSnapIndicators(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        state,
                        textMeasurer
                    )
                }
            }

            state.errorMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .padding(16.dp)
                        .background(Color(0x80FF0000))
                        .padding(8.dp)
                ) {
                    Text(text = msg, color = Color.Red)
                }
            }

            state.statusMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .padding(16.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(8.dp)
                        .align(Alignment.TopEnd)
                ) {
                    Text(text = msg, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        HorizontalDivider()

        SelectionPanel(
            state = state,
            onIntent = onIntent
        )
    }
}

@Composable
private fun TopBar(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .horizontalScroll(rememberScrollState())
    ) {
        EditorMode.values().forEach { m ->
            val label = when (m) {
                EditorMode.SELECT -> "Seleccionar"
                EditorMode.WALL -> "Pared"
                EditorMode.RECTANGLE -> "Rectángulo"
                EditorMode.CIRCLE -> "Círculo"
                EditorMode.ROOM -> "Habitación"
                EditorMode.DOOR -> "Puerta"
                EditorMode.WINDOW -> "Ventana"
            }
            OutlinedButton(
                onClick = { onIntent(EditorIntent.SetMode(m)) }
            ) {
                Text(label)
            }
            Spacer(modifier = Modifier.width(4.dp))
        }

        Spacer(modifier = Modifier.width(16.dp))

        IconButton(onClick = {
            val focus = ScreenPoint(state.viewport.widthPx / 2, state.viewport.heightPx / 2)
            onIntent(EditorIntent.Zoom(0.8, focus))
        }) {
            Text("-", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(onClick = {
            val focus = ScreenPoint(state.viewport.widthPx / 2, state.viewport.heightPx / 2)
            onIntent(EditorIntent.Zoom(1.2, focus))
        }) {
            Text("+", fontWeight = FontWeight.Bold)
        }

        IconButton(onClick = { onIntent(EditorIntent.FitToContent) }) {
            Text("Ajustar", fontSize = 12.sp)
        }

        IconButton(onClick = {
            onIntent(EditorIntent.SetGrid(!state.gridEnabled, state.gridMm))
        }) {
            Text(if (state.gridEnabled) "▣" else "▢", fontSize = 18.sp)
        }

        Spacer(modifier = Modifier.width(8.dp))

        OutlinedButton(
            onClick = { onIntent(EditorIntent.Undo) },
            enabled = state.canUndo
        ) {
            Text("Deshacer", fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(4.dp))
        OutlinedButton(
            onClick = { onIntent(EditorIntent.Redo) },
            enabled = state.canRedo
        ) {
            Text("Rehacer", fontSize = 12.sp)
        }
    }
}

@Composable
private fun SelectionPanel(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    val selection = state.selection

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(8.dp)
    ) {
        if (state.isDraftActive) {
            DraftPanel(state = state, onIntent = onIntent)
        } else {
            when (selection) {
                is Selection.Vertex -> {
                    VertexPanel(
                        vertexId = selection.id,
                        modelSnapshot = state.planSnapshot,
                        onIntent = onIntent
                    )
                }
                is Selection.Wall -> {
                    WallPanel(
                        wallId = selection.id,
                        modelSnapshot = state.planSnapshot,
                        onIntent = onIntent
                    )
                }
                is Selection.Opening -> {
                    OpeningPanel(
                        openingId = selection.id,
                        modelSnapshot = state.planSnapshot,
                        onIntent = onIntent
                    )
                }
                is Selection.Room -> {
                    RoomPanel(
                        roomId = selection.id,
                        modelSnapshot = state.planSnapshot,
                        onIntent = onIntent
                    )
                }
                Selection.None -> Unit
            }
        }
    }
}

@Composable
private fun DraftPanel(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val title = when (state.mode) {
                EditorMode.WALL -> "Pared"
                EditorMode.RECTANGLE -> "Rectángulo"
                EditorMode.CIRCLE -> "Círculo"
                else -> "Borrador"
            }
            Text(title, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.weight(1f))

            if (state.mode == EditorMode.WALL) {
                OutlinedTextField(
                    value = state.draftLengthText,
                    onValueChange = { onIntent(EditorIntent.SetDraftLengthText(it)) },
                    label = { Text("Longitud (mm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(120.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedTextField(
                    value = state.draftAngleText,
                    onValueChange = { onIntent(EditorIntent.SetDraftAngleText(it)) },
                    label = { Text("Ángulo (°)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(96.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(onClick = { onIntent(EditorIntent.ToggleOrtho) }) {
                    Text(
                        if (state.orthoEnabled) "Orto 45°" else "Orto",
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = { onIntent(EditorIntent.ConfirmDraft) }) {
                Text("Crear")
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (state.mode == EditorMode.WALL) {
                OutlinedButton(onClick = { onIntent(EditorIntent.FinishWallChain) }) {
                    Text("Terminar")
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            OutlinedButton(onClick = { onIntent(EditorIntent.CancelDraft) }) {
                Text("Cancelar")
            }
            Spacer(modifier = Modifier.width(10.dp))
            val draftLabel = state.draftCurrent?.let { current ->
                val start = state.wallChainStart
                if (start != null) {
                    val length = start.distanceTo(current)
                    val angle = Math.toDegrees(
                        kotlin.math.atan2(current.y - start.y, current.x - start.x)
                    )
                    String.format(
                        Locale.ROOT,
                        "%.1f mm · %.1f°",
                        length,
                        angle
                    )
                } else {
                    null
                }
            }
            if (draftLabel != null) {
                Text(draftLabel, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun VertexPanel(
    vertexId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    onIntent: (EditorIntent) -> Unit
) {
    val vertex = modelSnapshot[vertexId] as? VertexElement ?: return
    var x by remember(vertexId, vertex.position.x) { mutableStateOf(vertex.position.x.toString()) }
    var y by remember(vertexId, vertex.position.y) { mutableStateOf(vertex.position.y.toString()) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Vértice (${vertexId.value.take(8)}...)", fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.weight(1f))
        OutlinedTextField(
            value = x,
            onValueChange = { x = it },
            label = { Text("X (mm)") },
            modifier = Modifier.width(100.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedTextField(
            value = y,
            onValueChange = { y = it },
            label = { Text("Y (mm)") },
            modifier = Modifier.width(100.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = {
            val newX = x.toDoubleOrNull() ?: return@Button
            val newY = y.toDoubleOrNull() ?: return@Button
            onIntent(EditorIntent.MoveSelectedVertex(newX, newY))
        }) {
            Text("Aplicar")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { onIntent(EditorIntent.DeleteSelected) }) {
            Text("Eliminar")
        }
    }
}

@Composable
private fun WallPanel(
    wallId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    onIntent: (EditorIntent) -> Unit
) {
    val wall = modelSnapshot[wallId] as? WallElement ?: return
    var thickness by remember(wallId, wall.thicknessMm) {
        mutableStateOf(wall.thicknessMm.toString())
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Pared (${wallId.value.take(8)}...)", fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.weight(1f))
        OutlinedTextField(
            value = thickness,
            onValueChange = { thickness = it },
            label = { Text("Espesor (mm)") },
            modifier = Modifier.width(120.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = {
            val mm = thickness.toDoubleOrNull() ?: return@Button
            onIntent(EditorIntent.ApplyThickness(mm))
        }) {
            Text("Aplicar")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { onIntent(EditorIntent.DeleteSelected) }) {
            Text("Eliminar")
        }
    }
}

@Composable
private fun OpeningPanel(
    openingId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    onIntent: (EditorIntent) -> Unit
) {
    val opening = modelSnapshot[openingId] as? WallOpeningElement ?: return
    var width by remember(openingId, opening.widthMm) {
        mutableStateOf(opening.widthMm.toString())
    }
    var height by remember(openingId, opening.heightMm) {
        mutableStateOf(opening.heightMm.toString())
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Hueco (${openingId.value.take(8)}...)", fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.weight(1f))
        OutlinedTextField(
            value = width,
            onValueChange = { width = it },
            label = { Text("Ancho (mm)") },
            modifier = Modifier.width(100.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedTextField(
            value = height,
            onValueChange = { height = it },
            label = { Text("Alto (mm)") },
            modifier = Modifier.width(100.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = {
            val w = width.toDoubleOrNull() ?: return@Button
            onIntent(EditorIntent.ApplyOpeningWidth(w))
        }) {
            Text("Ancho")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = {
            val h = height.toDoubleOrNull() ?: return@Button
            onIntent(EditorIntent.ApplyOpeningHeight(h))
        }) {
            Text("Alto")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { onIntent(EditorIntent.FlipOpeningFace) }) {
            Text("Invertir cara")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { onIntent(EditorIntent.DeleteSelected) }) {
            Text("Eliminar")
        }
    }
}

@Composable
private fun RoomPanel(
    roomId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    onIntent: (EditorIntent) -> Unit
) {
    val room = modelSnapshot[roomId] as? RoomElement ?: return
    var name by remember(roomId, room.name) { mutableStateOf(room.name) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Habitación (${roomId.value.take(8)}...)", fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.weight(1f))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nombre") },
            modifier = Modifier.width(150.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = { onIntent(EditorIntent.RenameRoom(name)) }) {
            Text("Renombrar")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { onIntent(EditorIntent.DeleteSelected) }) {
            Text("Eliminar")
        }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Text("Área: ${String.format("%.2f m²", room.areaM2())}", fontWeight = FontWeight.Bold)
}

// ============================================
// Funciones de dibujo
// ============================================

private fun drawLabels(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    measurer: TextMeasurer
) {
    val style = TextStyle(fontSize = 11.sp, color = Color(0xFF37474F))
    val bounds = viewport.visibleWorldBounds()

    for (element in modelSnapshot.values) {
        when (element) {
            is WallElement -> {
                val mid = Point2D(
                    (element.axis.start.x + element.axis.end.x) / 2.0,
                    (element.axis.start.y + element.axis.end.y) / 2.0
                )
                if (!isPointInBounds(mid, bounds)) continue
                val screen = viewport.worldToScreen(mid)
                canvas.drawText(
                    textMeasurer = measurer,
                    text = "${element.lengthMm.roundToInt()} mm",
                    topLeft = Offset(screen.x.toFloat() + 4f, screen.y.toFloat() - 18f),
                    style = style
                )
            }

            is RoomElement -> {
                if (element.outline.isEmpty()) continue
                val cx = element.outline.sumOf { it.x } / element.outline.size
                val cy = element.outline.sumOf { it.y } / element.outline.size
                val center = Point2D(cx, cy)
                if (!isPointInBounds(center, bounds)) continue
                val text = "${element.name}  " +
                    String.format(Locale.ROOT, "%.1f", element.areaM2()) + " m²"
                val screen = viewport.worldToScreen(center)
                val layout = measurer.measure(text, style)
                canvas.drawText(
                    textMeasurer = measurer,
                    text = text,
                    topLeft = Offset(
                        screen.x.toFloat() - layout.size.width / 2f,
                        screen.y.toFloat() - layout.size.height / 2f
                    ),
                    style = style
                )
            }

            else -> Unit
        }
    }
}

private fun drawGrid(
    canvas: DrawScope,
    viewport: Viewport,
    gridMm: Double,
    gridEnabled: Boolean
) {
    if (!gridEnabled) return

    var stepMm = gridMm
    var stepPx = viewport.scalePxPerMm * stepMm
    while (stepPx < 24.0 && stepMm < 1000.0) {
        stepMm *= 2.0
        stepPx = viewport.scalePxPerMm * stepMm
    }

    val bounds = viewport.visibleWorldBounds()

    val startX = (bounds.min.x / stepMm).roundToLong() * stepMm
    val startY = (bounds.min.y / stepMm).roundToLong() * stepMm

    val endX = max(startX, (bounds.max.x / stepMm).roundToLong() * stepMm)
    val endY = max(startY, (bounds.max.y / stepMm).roundToLong() * stepMm)

    val color = Color(0xFFE0E0E0)
    val stepLong = stepMm.toLong()

    if (stepLong <= 0) return

    for (x in startX.toLong()..endX.toLong() step stepLong) {
        val px = x.toDouble()
        val p1 = viewport.worldToScreen(Point2D(px, bounds.min.y))
        val p2 = viewport.worldToScreen(Point2D(px, bounds.max.y))
        canvas.drawLine(
            start = Offset(p1.x.toFloat(), p1.y.toFloat()),
            end = Offset(p2.x.toFloat(), p2.y.toFloat()),
            color = color,
            strokeWidth = 1f
        )
    }

    for (y in startY.toLong()..endY.toLong() step stepLong) {
        val py = y.toDouble()
        val p1 = viewport.worldToScreen(Point2D(bounds.min.x, py))
        val p2 = viewport.worldToScreen(Point2D(bounds.max.x, py))
        canvas.drawLine(
            start = Offset(p1.x.toFloat(), p1.y.toFloat()),
            end = Offset(p2.x.toFloat(), p2.y.toFloat()),
            color = color,
            strokeWidth = 1f
        )
    }
}

private fun drawRooms(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>
) {
    for ((_, element) in modelSnapshot.filter { it.value is RoomElement }) {
        val room = element as RoomElement
        val outline = room.outline
        if (outline.isEmpty()) continue

        val path = Path().apply {
            val first = viewport.worldToScreen(outline.first())
            moveTo(first.x.toFloat(), first.y.toFloat())

            for (i in 1 until outline.size) {
                val p = viewport.worldToScreen(outline[i])
                lineTo(p.x.toFloat(), p.y.toFloat())
            }
            close()
        }

        canvas.drawPath(
            path = path,
            color = Color(0x408AB4F5),
        )
    }
}

private fun drawCircles(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>
) {
    for (element in modelSnapshot.values) {
        val circle = element as? CircleElement ?: continue
        val center = viewport.worldToScreen(circle.center)
        val radiusPx = (circle.radiusMm * viewport.scalePxPerMm).toFloat()
        canvas.drawCircle(
            center = Offset(center.x.toFloat(), center.y.toFloat()),
            radius = radiusPx,
            color = Color(0x3378909C)
        )
        canvas.drawCircle(
            center = Offset(center.x.toFloat(), center.y.toFloat()),
            radius = radiusPx,
            color = Color(0xFF607D8B),
            style = Stroke(width = 2f)
        )
    }
}

private fun drawOpenings(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>
) {
    for ((_, element) in modelSnapshot.filter { it.value is WallOpeningElement }) {
        val opening = element as WallOpeningElement
        val wall = modelSnapshot[opening.wallId] as? WallElement ?: continue

        val bounds = viewport.visibleWorldBounds()
        if (!isPointInBounds(opening.placement.start, bounds) &&
            !isPointInBounds(opening.placement.end, bounds)
        ) {
            continue
        }

        val p1 = viewport.worldToScreen(opening.placement.start)
        val p2 = viewport.worldToScreen(opening.placement.end)
        val thicknessPx = (wall.thicknessMm * viewport.scalePxPerMm).toFloat()

        canvas.drawLine(
            start = Offset(p1.x.toFloat(), p1.y.toFloat()),
            end = Offset(p2.x.toFloat(), p2.y.toFloat()),
            color = Color(0xFFFF9800),
            strokeWidth = thicknessPx * 0.8f
        )
    }
}

private fun isPointInBounds(
    point: Point2D,
    bounds: com.personal.laserplan.geometry.BoundingBox
): Boolean {
    return point.x >= bounds.min.x && point.x <= bounds.max.x &&
        point.y >= bounds.min.y && point.y <= bounds.max.y
}

private fun drawWalls(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>
) {
    for ((_, element) in modelSnapshot.filter { it.value is WallElement }) {
        val wall = element as WallElement
        val corners = PlanGeometry.corners(wall)
        val screenCorners = corners.map { viewport.worldToScreen(it) }

        val path = Path().apply {
            moveTo(screenCorners[0].x.toFloat(), screenCorners[0].y.toFloat())
            lineTo(screenCorners[1].x.toFloat(), screenCorners[1].y.toFloat())
            lineTo(screenCorners[2].x.toFloat(), screenCorners[2].y.toFloat())
            lineTo(screenCorners[3].x.toFloat(), screenCorners[3].y.toFloat())
            close()
        }

        canvas.drawPath(path = path, color = Color(0xFFBDBDBD))
        canvas.drawPath(path = path, color = Color(0xFF757575), style = Stroke(width = 1f))
    }
}

private fun drawVertices(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    dragPreviewPosition: Point2D?,
    dragVertexId: GeometryId?
) {
    val radiusPx = 4f
    val color = Color(0xFF2196F3)

    for ((_, element) in modelSnapshot.filter { it.value is VertexElement }) {
        val vertex = element as VertexElement
        val position = when {
            dragVertexId == vertex.id && dragPreviewPosition != null -> dragPreviewPosition
            else -> vertex.position
        }
        val pos = viewport.worldToScreen(position)
        canvas.drawCircle(
            center = Offset(pos.x.toFloat(), pos.y.toFloat()),
            radius = radiusPx,
            color = color
        )
    }
}

private fun drawReferences(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    state: EditorUiState
) {
    val ids = LinkedHashSet<GeometryId>()
    state.snapCandidate?.sourceIds?.let { ids.addAll(it) }
    state.previewIntersections.forEach { ids.addAll(it.sourceIds) }
    if (ids.isEmpty()) return

    val highlight = Color(0xCC00ACC1)
    for (id in ids) {
        when (val element = modelSnapshot[id]) {
            is WallElement -> {
                val corners = PlanGeometry.corners(element)
                val screenCorners = corners.map { viewport.worldToScreen(it) }
                val path = Path().apply {
                    moveTo(screenCorners[0].x.toFloat(), screenCorners[0].y.toFloat())
                    lineTo(screenCorners[1].x.toFloat(), screenCorners[1].y.toFloat())
                    lineTo(screenCorners[2].x.toFloat(), screenCorners[2].y.toFloat())
                    lineTo(screenCorners[3].x.toFloat(), screenCorners[3].y.toFloat())
                    close()
                }
                canvas.drawPath(path = path, color = highlight, style = Stroke(width = 2.5f))
            }
            is VertexElement -> {
                val pos = viewport.worldToScreen(element.position)
                canvas.drawCircle(
                    center = Offset(pos.x.toFloat(), pos.y.toFloat()),
                    radius = 8f,
                    color = highlight,
                    style = Stroke(width = 2f)
                )
            }
            is WallOpeningElement -> {
                val p1 = viewport.worldToScreen(element.placement.start)
                val p2 = viewport.worldToScreen(element.placement.end)
                canvas.drawLine(
                    start = Offset(p1.x.toFloat(), p1.y.toFloat()),
                    end = Offset(p2.x.toFloat(), p2.y.toFloat()),
                    color = highlight,
                    strokeWidth = 3f
                )
            }
            else -> Unit
        }
    }
}

private fun drawDraftPreview(
    canvas: DrawScope,
    viewport: Viewport,
    state: EditorUiState,
    measurer: TextMeasurer
) {
    val start = state.wallChainStart ?: return
    val current = state.draftCurrent
    val dashed = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
    val startScreen = viewport.worldToScreen(start)

    canvas.drawCircle(
        center = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
        radius = 6f,
        color = Color(0xFFFF6F00),
        style = Stroke(width = 2f)
    )
    if (current == null) return

    val endScreen = viewport.worldToScreen(current)
    val style = TextStyle(fontSize = 11.sp, color = Color(0xFF00838F))

    when (state.mode) {
        EditorMode.WALL -> {
            canvas.drawLine(
                start = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
                end = Offset(endScreen.x.toFloat(), endScreen.y.toFloat()),
                color = Color(0xFF00838F),
                strokeWidth = 2f,
                pathEffect = dashed
            )
            canvas.drawCircle(
                center = Offset(endScreen.x.toFloat(), endScreen.y.toFloat()),
                radius = 5f,
                color = Color(0xFF00838F)
            )
            val midX = ((startScreen.x + endScreen.x) / 2.0).toFloat()
            val midY = ((startScreen.y + endScreen.y) / 2.0).toFloat()
            val length = start.distanceTo(current)
            val angle = Math.toDegrees(kotlin.math.atan2(current.y - start.y, current.x - start.x))
            canvas.drawText(
                textMeasurer = measurer,
                text = String.format(Locale.ROOT, "%.1f mm %.1f°", length, angle),
                topLeft = Offset(midX + 8f, midY - 18f),
                style = style
            )
        }
        EditorMode.RECTANGLE -> {
            val minX = minOf(start.x, current.x)
            val maxX = maxOf(start.x, current.x)
            val minY = minOf(start.y, current.y)
            val maxY = maxOf(start.y, current.y)
            val corners = listOf(
                Point2D(minX, minY),
                Point2D(maxX, minY),
                Point2D(maxX, maxY),
                Point2D(minX, maxY)
            ).map { viewport.worldToScreen(it) }
            val path = Path().apply {
                moveTo(corners[0].x.toFloat(), corners[0].y.toFloat())
                lineTo(corners[1].x.toFloat(), corners[1].y.toFloat())
                lineTo(corners[2].x.toFloat(), corners[2].y.toFloat())
                lineTo(corners[3].x.toFloat(), corners[3].y.toFloat())
                close()
            }
            canvas.drawPath(path = path, color = Color(0xFF00838F), style = Stroke(2f, pathEffect = dashed))
        }
        EditorMode.CIRCLE -> {
            val radiusPx = (start.distanceTo(current) * viewport.scalePxPerMm).toFloat()
            canvas.drawCircle(
                center = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
                radius = radiusPx,
                color = Color(0xFF00838F),
                style = Stroke(2f, pathEffect = dashed)
            )
            canvas.drawLine(
                start = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
                end = Offset(endScreen.x.toFloat(), endScreen.y.toFloat()),
                color = Color(0x8000838F),
                strokeWidth = 1.5f,
                pathEffect = dashed
            )
        }
        else -> Unit
    }
}

private fun drawIntersectionMarkers(
    canvas: DrawScope,
    viewport: Viewport,
    intersections: List<PlanIntersection>,
    measurer: TextMeasurer
) {
    if (intersections.isEmpty()) return
    val style = TextStyle(fontSize = 10.sp, color = Color(0xFF263238))
    for (intersection in intersections) {
        val screen = viewport.worldToScreen(intersection.point)
        val (color, label) = when (intersection.kind) {
            IntersectionKind.L -> Color(0xFF43A047) to "L"
            IntersectionKind.T -> Color(0xFFFB8C00) to "T"
            IntersectionKind.CROSS -> Color(0xFFD81B60) to "+"
            IntersectionKind.OBLIQUE -> Color(0xFF3949AB) to "oblicua"
        }
        val cx = screen.x.toFloat()
        val cy = screen.y.toFloat()
        val r = 7f
        val diamond = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r, cy)
            close()
        }
        canvas.drawPath(path = diamond, color = color, style = Stroke(width = 2f))
        canvas.drawText(
            textMeasurer = measurer,
            text = label,
            topLeft = Offset(cx + 9f, cy - 12f),
            style = style
        )
    }
}

private fun drawSnapIndicators(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    state: EditorUiState,
    measurer: TextMeasurer
) {
    val candidate: SnapCandidate = state.snapCandidate ?: return
    val point = candidate.point
    val screen = viewport.worldToScreen(point)
    val cx = screen.x.toFloat()
    val cy = screen.y.toFloat()
    val color = Color(0xFF8E24AA)
    val dashed = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

    if (candidate.kind == SnapKind.ALIGNMENT) {
        val start = state.wallChainStart
        if (start != null) {
            val startScreen = viewport.worldToScreen(start)
            canvas.drawLine(
                start = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
                end = Offset(cx, cy),
                color = Color(0x808E24AA),
                strokeWidth = 1.5f,
                pathEffect = dashed
            )
        }
    }

    if (candidate.kind == SnapKind.EXTENSION || candidate.kind == SnapKind.PERPENDICULAR) {
        val wall = candidate.sourceIds.firstOrNull()
            ?.let { modelSnapshot[it] as? WallElement }
        if (wall != null) {
            val nearestEndpoint = if (point.distanceTo(wall.axis.start) <=
                point.distanceTo(wall.axis.end)
            ) {
                wall.axis.start
            } else {
                wall.axis.end
            }
            val endScreen = viewport.worldToScreen(nearestEndpoint)
            canvas.drawLine(
                start = Offset(endScreen.x.toFloat(), endScreen.y.toFloat()),
                end = Offset(cx, cy),
                color = Color(0x80AB47BC),
                strokeWidth = 1.5f,
                pathEffect = dashed
            )
        }
    }

    canvas.drawCircle(
        center = Offset(cx, cy),
        radius = 8f,
        color = color,
        style = Stroke(width = 2f)
    )
    canvas.drawLine(
        start = Offset(cx - 11f, cy),
        end = Offset(cx + 11f, cy),
        color = color,
        strokeWidth = 1.5f
    )
    canvas.drawLine(
        start = Offset(cx, cy - 11f),
        end = Offset(cx, cy + 11f),
        color = color,
        strokeWidth = 1.5f
    )

    val label = when (candidate.kind) {
        SnapKind.VERTEX -> "Vértice"
        SnapKind.WALL_ENDPOINT -> "Extremo"
        SnapKind.MIDPOINT -> "Medio"
        SnapKind.INTERSECTION -> "Intersección"
        SnapKind.WALL_AXIS -> "Eje"
        SnapKind.WALL_FACE -> "Cara"
        SnapKind.OPENING_EDGE -> "Hueco"
        SnapKind.OPENING_CENTER -> "Centro hueco"
        SnapKind.PERPENDICULAR -> "Perpendicular"
        SnapKind.EXTENSION -> "Extensión"
        SnapKind.GRID -> "Rejilla"
        SnapKind.ALIGNMENT -> "Alineación"
    }
    canvas.drawText(
        textMeasurer = measurer,
        text = label,
        topLeft = Offset(cx + 12f, cy + 10f),
        style = TextStyle(fontSize = 10.sp, color = color)
    )
}

private fun drawSelectionHighlight(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    selection: Selection
) {
    when (selection) {
        is Selection.Wall -> {
            val wall = modelSnapshot[selection.id] as? WallElement ?: return
            val corners = PlanGeometry.corners(wall)
            val screenCorners = corners.map { viewport.worldToScreen(it) }

            val path = Path().apply {
                moveTo(screenCorners[0].x.toFloat(), screenCorners[0].y.toFloat())
                lineTo(screenCorners[1].x.toFloat(), screenCorners[1].y.toFloat())
                lineTo(screenCorners[2].x.toFloat(), screenCorners[2].y.toFloat())
                lineTo(screenCorners[3].x.toFloat(), screenCorners[3].y.toFloat())
                close()
            }

            canvas.drawPath(
                path = path,
                color = Color(0xFFFFEB3B),
                style = Stroke(width = 3f)
            )
        }
        is Selection.Opening -> {
            val opening = modelSnapshot[selection.id] as? WallOpeningElement ?: return
            val p1 = viewport.worldToScreen(opening.placement.start)
            val p2 = viewport.worldToScreen(opening.placement.end)

            canvas.drawLine(
                start = Offset(p1.x.toFloat(), p1.y.toFloat()),
                end = Offset(p2.x.toFloat(), p2.y.toFloat()),
                color = Color(0xFFFFEB3B),
                strokeWidth = 3f
            )
        }
        is Selection.Vertex -> {
            val vertex = modelSnapshot[selection.id] as? VertexElement ?: return
            val pos = viewport.worldToScreen(vertex.position)

            canvas.drawCircle(
                center = Offset(pos.x.toFloat(), pos.y.toFloat()),
                radius = 6f,
                color = Color(0xFFFFEB3B),
                style = Stroke(width = 2f)
            )
        }
        is Selection.Room -> {
            val room = modelSnapshot[selection.id] as? RoomElement ?: return
            val outline = room.outline
            if (outline.isEmpty()) return

            val path = Path().apply {
                val first = viewport.worldToScreen(outline.first())
                moveTo(first.x.toFloat(), first.y.toFloat())

                for (i in 1 until outline.size) {
                    val p = viewport.worldToScreen(outline[i])
                    lineTo(p.x.toFloat(), p.y.toFloat())
                }
                close()
            }

            canvas.drawPath(
                path = path,
                color = Color(0xFFFFEB3B),
                style = Stroke(width = 3f)
            )
        }
        Selection.None -> {}
    }
}
