package com.personal.laserplan.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallOpeningElement
import java.util.Locale
import kotlin.math.max

@Composable
fun EditorScreen(session: EditorSession) {
    var state by remember(session) { mutableStateOf(session.state) }
    val textMeasurer = rememberTextMeasurer()

    DisposableEffect(session) {
        session.onChange = { state = session.state }
        onDispose { session.onChange = null }
    }
    
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Barra superior
        TopBar(
            mode = state.mode,
            onModeChange = { session.setMode(it) },
            onZoomPlus = { 
                val focus = ScreenPoint(state.viewport.widthPx / 2, state.viewport.heightPx / 2)
                session.zoom(1.2, focus)
            },
            onZoomMinus = {
                val focus = ScreenPoint(state.viewport.widthPx / 2, state.viewport.heightPx / 2)
                session.zoom(0.8, focus)
            },
            onFitToContent = { session.fitToContent() },
            gridEnabled = state.gridEnabled,
            onGridToggle = { session.setGrid(!state.gridEnabled, state.gridMm) }
        )
        
        HorizontalDivider()
        
        // Canvas principal
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
                    .onSizeChanged { width, height ->
                        session.setCanvasSize(width.toDouble(), height.toDouble())
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val focus = ScreenPoint(centroid.x.toDouble(), centroid.y.toDouble())
                            session.zoom(zoom.toDouble(), focus)
                            session.pan(pan.x.toDouble(), pan.y.toDouble())
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            session.tap(ScreenPoint(offset.x.toDouble(), offset.y.toDouble()))
                        }
                    }
            ) {
                val viewport = state.viewport
                val modelSnapshot = session.model.snapshot()
                
                drawGrid(this, viewport, state.gridMm, state.gridEnabled)
                drawRooms(this, viewport, modelSnapshot)
                drawOpenings(this, viewport, modelSnapshot)
                drawWalls(this, viewport, modelSnapshot)
                drawVertices(this, viewport, modelSnapshot, state.dragPreviewPosition, state.dragVertexId)
                drawSelectionHighlight(this, viewport, modelSnapshot, state.selection)
                drawLabels(this, viewport, modelSnapshot, textMeasurer)
            }
            
            // Mensaje de error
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
            
            // Mensaje de estado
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
        
        // Panel inferior
        SelectionPanel(
            state = state,
            session = session,
            modelSnapshot = session.model.snapshot()
        )
    }
}

@Composable
private fun TopBar(
    mode: EditorMode,
    onModeChange: (EditorMode) -> Unit,
    onZoomPlus: () -> Unit,
    onZoomMinus: () -> Unit,
    onFitToContent: () -> Unit,
    gridEnabled: Boolean,
    onGridToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .horizontalScroll(rememberScrollState())
    ) {
        // Botones de modo
        EditorMode.values().forEach { m ->
            val label = when (m) {
                EditorMode.SELECT -> "Seleccionar"
                EditorMode.WALL -> "Pared"
                EditorMode.ROOM -> "Habitación"
                EditorMode.DOOR -> "Puerta"
                EditorMode.WINDOW -> "Ventana"
            }
            OutlinedButton(
                onClick = { onModeChange(m) }
            ) {
                Text(label)
            }
            Spacer(modifier = Modifier.width(4.dp))
        }
        
        Spacer(modifier = Modifier.width(16.dp))

        // Zoom
        IconButton(onClick = { onZoomMinus() }) {
            Text("-", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(onClick = { onZoomPlus() }) {
            Text("+", fontWeight = FontWeight.Bold)
        }
        
        // Ajustar
        IconButton(onClick = { onFitToContent() }) {
            Text("Ajustar", fontSize = 12.sp)
        }
        
        // Rejilla
        IconButton(onClick = { onGridToggle() }) {
            Text(if (gridEnabled) "▣" else "▢", fontSize = 18.sp)
        }
    }
}

@Composable
private fun SelectionPanel(
    state: EditorState,
    session: EditorSession,
    modelSnapshot: Map<GeometryId, GeometryElement>
) {
    val selection = state.selection
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(8.dp)
    ) {
        when (selection) {
            is Selection.Vertex -> {
                VertexPanel(
                    vertexId = selection.id,
                    modelSnapshot = modelSnapshot,
                    session = session
                )
            }
            is Selection.Wall -> {
                WallPanel(
                    wallId = selection.id,
                    modelSnapshot = modelSnapshot,
                    session = session
                )
            }
            is Selection.Opening -> {
                OpeningPanel(
                    openingId = selection.id,
                    modelSnapshot = modelSnapshot,
                    session = session
                )
            }
            is Selection.Room -> {
                RoomPanel(
                    roomId = selection.id,
                    modelSnapshot = modelSnapshot,
                    session = session
                )
            }
            Selection.None -> {
                if (state.mode == EditorMode.WALL && state.wallChainStart != null) {
                    Button(
                        onClick = { session.finishWallChain() },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Terminar cadena")
                    }
                }
            }
        }
    }
}

@Composable
private fun VertexPanel(
    vertexId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    session: EditorSession
) {
    val vertex = modelSnapshot[vertexId] as? VertexElement ?: return
    var x by remember(vertexId) { mutableStateOf(vertex.position.x.toString()) }
    var y by remember(vertexId) { mutableStateOf(vertex.position.y.toString()) }
    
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
            session.moveSelectedVertex(newX, newY)
        }) {
            Text("Aplicar")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { session.deleteSelected() }) {
            Text("Eliminar")
        }
    }
}

@Composable
private fun WallPanel(
    wallId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    session: EditorSession
) {
    val wall = modelSnapshot[wallId] as? WallElement ?: return
    var thickness by remember(wallId) { mutableStateOf(wall.thicknessMm.toString()) }
    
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
            session.applyThickness(mm)
        }) {
            Text("Aplicar")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { session.deleteSelected() }) {
            Text("Eliminar")
        }
    }
}

@Composable
private fun OpeningPanel(
    openingId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    session: EditorSession
) {
    val opening = modelSnapshot[openingId] as? WallOpeningElement ?: return
    var width by remember(openingId) { mutableStateOf(opening.widthMm.toString()) }
    var height by remember(openingId) { mutableStateOf(opening.heightMm.toString()) }
    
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
            session.applyOpeningWidth(w)
        }) {
            Text("Ancho")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = {
            val h = height.toDoubleOrNull() ?: return@Button
            session.applyOpeningHeight(h)
        }) {
            Text("Alto")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { session.flipOpeningFace() }) {
            Text("Invertir cara")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { session.deleteSelected() }) {
            Text("Eliminar")
        }
    }
}

@Composable
private fun RoomPanel(
    roomId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    session: EditorSession
) {
    val room = modelSnapshot[roomId] as? RoomElement ?: return
    var name by remember(roomId) { mutableStateOf(room.name) }
    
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
        Button(onClick = { session.renameRoom(name) }) {
            Text("Renombrar")
        }
        Spacer(modifier = Modifier.width(4.dp))
        Button(onClick = { session.deleteSelected() }) {
            Text("Eliminar")
        }
    }
    
    Spacer(modifier = Modifier.height(4.dp))
    Text("Área: ${String.format("%.2f m²", room.areaM2())}", fontWeight = FontWeight.Bold)
}

// ============================================
// Funciones de dibujo
// ============================================

/**
 * Dibuja cotas de longitud de paredes y etiquetas de superficie de habitaciones.
 */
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
    // Adaptar paso si es muy fina (< 24px)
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
    
    // Líneas verticales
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
    
    // Líneas horizontales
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
    for ((id, element) in modelSnapshot.filter { it.value is RoomElement }) {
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
        
        // Relleno semitransparente
        canvas.drawPath(
            path = path,
            color = Color(0x408AB4F5),
        )
    }
}

private fun drawOpenings(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>
) {
    for ((id, element) in modelSnapshot.filter { it.value is WallOpeningElement }) {
        val opening = element as WallOpeningElement
        
        val wall = modelSnapshot[opening.wallId] as? WallElement ?: continue
        
        // Solo dibujar si está visible en el viewport
        val bounds = viewport.visibleWorldBounds()
        if (!isPointInBounds(opening.placement.start, bounds) && 
            !isPointInBounds(opening.placement.end, bounds)) {
            continue
        }
        
        val p1 = viewport.worldToScreen(opening.placement.start)
        val p2 = viewport.worldToScreen(opening.placement.end)
        
        // Calcular grosor de la pared en píxeles
        val thicknessPx = (wall.thicknessMm * viewport.scalePxPerMm).toFloat()
        
        // Dibujar hueco como línea naranja sobre la pared
        canvas.drawLine(
            start = Offset(p1.x.toFloat(), p1.y.toFloat()),
            end = Offset(p2.x.toFloat(), p2.y.toFloat()),
            color = Color(0xFFFF9800),
            strokeWidth = thicknessPx * 0.8f,
            cap = androidx.compose.ui.graphics.drawscope.StrokeCap.Round
        )
    }
}

private fun isPointInBounds(point: Point2D, bounds: com.personal.laserplan.geometry.BoundingBox): Boolean {
    return point.x >= bounds.min.x && point.x <= bounds.max.x &&
           point.y >= bounds.min.y && point.y <= bounds.max.y
}

private fun drawWalls(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>
) {
    for ((id, element) in modelSnapshot.filter { it.value is WallElement }) {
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
        
        // Relleno (simula contorno sólido)
        canvas.drawPath(
            path = path,
            color = Color(0xFFBDBDBD),
        )
        
        // Contorno
        canvas.drawPath(
            path = path,
            color = Color(0xFF757575),
            style = Stroke(width = 1f)
        )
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
    
    for ((id, element) in modelSnapshot.filter { it.value is VertexElement }) {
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