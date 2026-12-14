package com.personal.laserplan.editor

import com.personal.laserplan.geometry.BoundingBox
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.InvalidGeometryException
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.TransactionException
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement

/**
 * Sesión del editor 2D.
 *
 * Gestiona el estado y operaciones del editor sin dependencias de Android.
 */
class EditorSession(val model: GeometryModel) {

    private var _state: EditorState = EditorState()
    val state: EditorState
        get() = _state

    var onChange: (() -> Unit)? = null

    /**
     * Establece una selección manualmente (para testing).
     */
    fun setSelection(selection: Selection) {
        _state = _state.copy(selection = selection)
        onChange?.invoke()
    }

    /**
     * Establece el tamaño del canvas.
     */
    fun setCanvasSize(w: Double, h: Double) {
        if (_state.viewport.widthPx == w && _state.viewport.heightPx == h) return
        _state = _state.copy(viewport = _state.viewport.withSize(w, h))
        onChange?.invoke()
    }

    /**
     * Cambia el modo de edición.
     */
    fun setMode(mode: EditorMode) {
        if (_state.mode == mode) return
        _state = _state.copy(
            mode = mode,
            selection = Selection.None,
            wallChainStart = null,
            dragVertexId = null,
            dragPreviewPosition = null
        )
        onChange?.invoke()
    }

    /**
     * Panorea el viewport.
     */
    fun pan(dxPx: Double, dyPx: Double) {
        if (dxPx == 0.0 && dyPx == 0.0) return
        _state = _state.copy(viewport = _state.viewport.panBy(dxPx, dyPx))
        onChange?.invoke()
    }

    /**
     * Amplía o reduce el zoom en un punto de foco.
     */
    fun zoom(factor: Double, focus: ScreenPoint) {
        if (factor == 1.0) return
        _state = _state.copy(viewport = _state.viewport.zoomAt(factor, focus))
        onChange?.invoke()
    }

    /**
     * Activa/desactiva la cuadrícula.
     */
    fun setGrid(enabled: Boolean, gridMm: Double) {
        if (_state.gridEnabled == enabled && _state.gridMm == gridMm) return
        _state = _state.copy(gridEnabled = enabled, gridMm = gridMm)
        onChange?.invoke()
    }

    /**
     * Limpia mensajes de estado y error.
     */
    fun clearMessages() {
        if (_state.statusMessage == null && _state.errorMessage == null) return
        _state = _state.copy(statusMessage = null, errorMessage = null)
        onChange?.invoke()
    }

    /**
     * Manejo de toque/pulsar.
     */
    fun tap(screen: ScreenPoint) {
        val world = _state.viewport.screenToWorld(screen)

        try {
            when (_state.mode) {
                EditorMode.SELECT -> {
                    val selection = HitTester.hit(model, world)
                    _state = _state.copy(selection = selection)
                    onChange?.invoke()
                }

                EditorMode.WALL -> {
                    handleWallTap(world)
                }

                EditorMode.ROOM -> {
                    handleRoomTap(world)
                }

                EditorMode.DOOR -> {
                    handleOpeningTap(world, OpeningType.DOOR)
                }

                EditorMode.WINDOW -> {
                    handleOpeningTap(world, OpeningType.WINDOW)
                }
            }
        } catch (e: Exception) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        }
    }

    /**
     * Finaliza la cadena de paredes en curso sin crear más tramos.
     */
    fun finishWallChain() {
        if (_state.wallChainStart == null) return
        _state = _state.copy(wallChainStart = null, statusMessage = null)
        onChange?.invoke()
    }

    private fun handleWallTap(world: Point2D) {
        // Tolerancia de vértice equivalente a ~10 px, para que el enganche sea usable
        // a cualquier nivel de zoom sin fusionar puntos lejanos.
        val vertexToleranceMm = maxOf(
            1.0,
            10.0 / _state.viewport.scalePxPerMm.coerceAtLeast(Viewport.MIN_SCALE)
        )
        val snapped = Snapping.snap(
            model,
            world,
            _state.gridMm,
            _state.gridEnabled,
            vertexToleranceMm
        )

        if (_state.wallChainStart == null) {
            _state = _state.copy(wallChainStart = snapped, statusMessage = "Haga clic para terminar la pared")
            onChange?.invoke()
            return
        }

        val start = _state.wallChainStart ?: return
        try {
            val wallId = FloorPlan.createWallAt(
                model,
                start,
                snapped,
                _state.thicknessMm,
                snapToleranceMm = vertexToleranceMm
            )
            
            // Buscar el vértice final creado o reutilizado
            val wall = model.get(wallId) as WallElement
            val endVertex = model.get(wall.endVertexId) as VertexElement
            
            _state = _state.copy(
                wallChainStart = endVertex.position,
                selection = Selection.Wall(wallId),
                statusMessage = null
            )
            onChange?.invoke()
        } catch (e: InvalidGeometryException) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        } catch (e: TransactionException) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        }
    }

    private fun handleRoomTap(world: Point2D) {
        val selection = HitTester.hit(model, world)
        
        if (selection is Selection.Wall) {
            val wallId = selection.id
            val loop = LoopFinder.findLoop(model, wallId)
            
            if (loop == null || loop.size < 3) {
                _state = _state.copy(errorMessage = "No se pudo cerrar la habitación")
                onChange?.invoke()
                return
            }
            
            try {
                val roomId = FloorPlan.createRoom(model, loop, "Habitación ${_state.roomCounter}")
                _state = _state.copy(
                    selection = Selection.Room(roomId),
                    roomCounter = _state.roomCounter + 1,
                    wallChainStart = null,
                    statusMessage = null
                )
                onChange?.invoke()
            } catch (e: Exception) {
                _state = _state.copy(errorMessage = e.message)
                onChange?.invoke()
            }
        } else {
            _state = _state.copy(errorMessage = "Toque una pared para crear una habitación")
            onChange?.invoke()
        }
    }

    private fun handleOpeningTap(world: Point2D, type: OpeningType) {
        val selection = HitTester.hit(model, world)
        
        if (selection is Selection.Wall) {
            val wallId = selection.id
            val wall = model.get(wallId) as WallElement
            
            if (_state.openingWidthMm > wall.lengthMm) {
                _state = _state.copy(errorMessage = "El ancho del hueco excede la longitud de la pared")
                onChange?.invoke()
                return
            }
            
            val proj = PlanGeometry.projectOnSegment(wall.axis, world)
            val offset = (proj - _state.openingWidthMm / 2.0)
                .coerceIn(0.0, wall.lengthMm - _state.openingWidthMm)
            
            try {
                val openingId = FloorPlan.addOpening(
                    model,
                    wallId,
                    type,
                    offset,
                    _state.openingWidthMm,
                    _state.openingHeightMm,
                    WallFace.LEFT
                )
                
                _state = _state.copy(
                    selection = Selection.Opening(openingId),
                    statusMessage = null
                )
                onChange?.invoke()
            } catch (e: Exception) {
                _state = _state.copy(errorMessage = e.message)
                onChange?.invoke()
            }
        } else {
            _state = _state.copy(errorMessage = "Toque una pared para colocar un hueco")
            onChange?.invoke()
        }
    }

    // ============================================
    // Drag vertex
    // ============================================

    /**
     * Inicia el arrastre de un vértice.
     */
    fun beginVertexDrag(id: GeometryId) {
        val snapshot = model.snapshot()
        val element = snapshot[id] as? VertexElement ?: return
        
        _state = _state.copy(
            dragVertexId = id,
            dragPreviewPosition = element.position,
            selection = Selection.Vertex(id)
        )
        onChange?.invoke()
    }

    /**
     * Actualiza la posición preview del vértice arrastrado.
     */
    fun updateVertexDrag(world: Point2D) {
        _state = _state.copy(dragPreviewPosition = world)
        onChange?.invoke()
    }

    /**
     * Finaliza el arrastre del vértice.
     */
    fun endVertexDrag() {
        val vertexId = _state.dragVertexId ?: return
        val preview = _state.dragPreviewPosition ?: return
        
        try {
            FloorPlan.moveVertex(model, vertexId, preview)
            _state = _state.copy(
                dragVertexId = null,
                dragPreviewPosition = null,
                statusMessage = null
            )
            onChange?.invoke()
        } catch (e: Exception) {
            _state = _state.copy(
                errorMessage = e.message,
                dragVertexId = null,
                dragPreviewPosition = null
            )
            onChange?.invoke()
        }
    }

    /**
     * Cancela el arrastre del vértice.
     */
    fun cancelVertexDrag() {
        _state = _state.copy(
            dragVertexId = null,
            dragPreviewPosition = null
        )
        onChange?.invoke()
    }

    // ============================================
    // Propiedades de elementos seleccionados
    // ============================================

    /**
     * Aplica un nuevo espesor a la pared seleccionada.
     */
    fun applyThickness(mm: Double) {
        val wallId = (_state.selection as? Selection.Wall)?.id ?: return
        val snapshot = model.snapshot()
        val wall = snapshot[wallId] as? WallElement ?: return

        if (mm <= 0 || !mm.isFinite()) {
            _state = _state.copy(errorMessage = "El espesor debe ser positivo y finito")
            onChange?.invoke()
            return
        }

        try {
            val tx = model.beginTransaction()
            tx.applyChange(wall.copy(thicknessMm = mm))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
            _state = _state.copy(errorMessage = null, statusMessage = "Espesor actualizado")
            onChange?.invoke()
        } catch (e: Exception) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        }
    }

    /**
     * Aplica un nuevo ancho al hueco seleccionado.
     */
    fun applyOpeningWidth(mm: Double) {
        val openingId = (_state.selection as? Selection.Opening)?.id ?: return
        val snapshot = model.snapshot()
        val opening = snapshot[openingId] as? WallOpeningElement ?: return
        
        val wall = snapshot[opening.wallId] as? WallElement ?: return
        val newWidth = mm

        if (newWidth <= 0 || !newWidth.isFinite()) {
            _state = _state.copy(errorMessage = "El ancho debe ser positivo y finito")
            onChange?.invoke()
            return
        }
        val epsilon = 1e-6
        if (opening.offsetFromStartMm + newWidth > wall.lengthMm + epsilon) {
            _state = _state.copy(errorMessage = "El hueco no cabe en la pared")
            onChange?.invoke()
            return
        }

        val newPlacement = PlanGeometry.openingSpan(wall, opening.offsetFromStartMm, newWidth)

        try {
            val tx = model.beginTransaction()
            tx.applyChange(opening.copy(widthMm = newWidth, placement = newPlacement))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
            _state = _state.copy(errorMessage = null)
            onChange?.invoke()
        } catch (e: Exception) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        }
    }

    /**
     * Aplica una nueva altura al hueco seleccionado.
     */
    fun applyOpeningHeight(mm: Double) {
        val openingId = (_state.selection as? Selection.Opening)?.id ?: return
        val snapshot = model.snapshot()
        val opening = snapshot[openingId] as? WallOpeningElement ?: return

        if (mm <= 0 || !mm.isFinite()) {
            _state = _state.copy(errorMessage = "La altura debe ser positiva y finita")
            onChange?.invoke()
            return
        }

        try {
            val tx = model.beginTransaction()
            tx.applyChange(opening.copy(heightMm = mm))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
            _state = _state.copy(errorMessage = null)
            onChange?.invoke()
        } catch (e: Exception) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        }
    }

    /**
     * Invierte la cara de referencia del hueco.
     */
    fun flipOpeningFace() {
        val openingId = (_state.selection as? Selection.Opening)?.id ?: return
        val snapshot = model.snapshot()
        val opening = snapshot[openingId] as? WallOpeningElement ?: return
        
        try {
            val tx = model.beginTransaction()
            tx.applyChange(opening.copy(referenceFace = opening.referenceFace.opposite()))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
            _state = _state.copy(errorMessage = null)
            onChange?.invoke()
        } catch (e: Exception) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        }
    }

    /**
     * Renombra una habitación.
     */
    fun renameRoom(name: String) {
        val roomId = (_state.selection as? Selection.Room)?.id ?: return
        if (name.isBlank()) {
            _state = _state.copy(errorMessage = "El nombre no puede estar vacío")
            onChange?.invoke()
            return
        }
        
        val snapshot = model.snapshot()
        val room = snapshot[roomId] as? RoomElement ?: return
        
        try {
            val tx = model.beginTransaction()
            tx.applyChange(room.copy(name = name))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
            _state = _state.copy(errorMessage = null)
            onChange?.invoke()
        } catch (e: Exception) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        }
    }

    /**
     * Elimina el elemento seleccionado (hueco o habitación).
     */
    fun deleteSelected() {
        when (val selection = _state.selection) {
            is Selection.Opening -> {
                val tx = model.beginTransaction()
                try {
                    tx.applyRemoval(selection.id)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                    _state = _state.copy(selection = Selection.None, errorMessage = null)
                    onChange?.invoke()
                } catch (e: TransactionException) {
                    _state = _state.copy(errorMessage = e.message)
                    onChange?.invoke()
                }
            }
            is Selection.Room -> {
                val tx = model.beginTransaction()
                try {
                    tx.applyRemoval(selection.id)
                    tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
                    tx.commit(model)
                    _state = _state.copy(selection = Selection.None, errorMessage = null)
                    onChange?.invoke()
                } catch (e: TransactionException) {
                    _state = _state.copy(errorMessage = e.message)
                    onChange?.invoke()
                }
            }
            else -> {
                _state = _state.copy(errorMessage = "Solo se pueden eliminar huecos y habitaciones")
                onChange?.invoke()
            }
        }
    }

    /**
     * Mueve el vértice seleccionado a una nueva posición.
     */
    fun moveSelectedVertex(xMm: Double, yMm: Double) {
        val vertexId = (_state.selection as? Selection.Vertex)?.id ?: return
        val newPosition = Point2D(xMm, yMm)
        
        try {
            FloorPlan.moveVertex(model, vertexId, newPosition)
            _state = _state.copy(errorMessage = null)
            onChange?.invoke()
        } catch (e: Exception) {
            _state = _state.copy(errorMessage = e.message)
            onChange?.invoke()
        }
    }

    /**
     * Ajusta el viewport para mostrar todo el contenido con margen del 10%.
     */
    fun fitToContent() {
        val elements = model.snapshot()
        if (elements.isEmpty()) {
            _state = _state.copy(viewport = Viewport(
                center = Point2D(0.0, 0.0),
                scalePxPerMm = 0.1,
                widthPx = _state.viewport.widthPx,
                heightPx = _state.viewport.heightPx
            ))
            onChange?.invoke()
            return
        }
        
        val bounds = elements.values.fold(null as BoundingBox?) { acc, element ->
            val b = element.bounds()
            if (acc == null) b else BoundingBox(
                Point2D(minOf(acc.min.x, b.min.x), minOf(acc.min.y, b.min.y)),
                Point2D(maxOf(acc.max.x, b.max.x), maxOf(acc.max.y, b.max.y))
            )
        }!!
        
        val width = maxOf(bounds.width(), 1.0)
        val height = maxOf(bounds.height(), 1.0)
        val center = Point2D(
            (bounds.min.x + bounds.max.x) / 2.0,
            (bounds.min.y + bounds.max.y) / 2.0
        )

        // Calcular escala con margen del 10 %, evitando divisiones por cero
        val marginFactor = 1.1
        val targetWidthPx = maxOf(_state.viewport.widthPx * 0.9, 1.0)
        val targetHeightPx = maxOf(_state.viewport.heightPx * 0.9, 1.0)

        val scaleX = targetWidthPx / (width * marginFactor)
        val scaleY = targetHeightPx / (height * marginFactor)
        val scale = minOf(scaleX, scaleY)
            .coerceIn(Viewport.MIN_SCALE, Viewport.MAX_SCALE)
        
        _state = _state.copy(viewport = Viewport(
            center = center,
            scalePxPerMm = scale,
            widthPx = _state.viewport.widthPx,
            heightPx = _state.viewport.heightPx
        ))
        onChange?.invoke()
    }
}