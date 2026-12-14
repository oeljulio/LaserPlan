package com.personal.laserplan.editor.presentation

import androidx.lifecycle.ViewModel
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.InteractionTolerances
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.editor.application.AddOpeningUseCase
import com.personal.laserplan.editor.application.CreateRoomFromWallUseCase
import com.personal.laserplan.editor.application.CreateWallUseCase
import com.personal.laserplan.editor.application.DeleteElementUseCase
import com.personal.laserplan.editor.application.EditHistory
import com.personal.laserplan.editor.application.EditRecorder
import com.personal.laserplan.editor.application.FlipOpeningFaceUseCase
import com.personal.laserplan.editor.application.MoveVertexUseCase
import com.personal.laserplan.editor.application.RedoUseCase
import com.personal.laserplan.editor.application.RenameRoomUseCase
import com.personal.laserplan.editor.application.SetOpeningHeightUseCase
import com.personal.laserplan.editor.application.SetOpeningWidthUseCase
import com.personal.laserplan.editor.application.SetWallThicknessUseCase
import com.personal.laserplan.editor.application.UndoUseCase
import com.personal.laserplan.editor.toSelection
import com.personal.laserplan.geometry.BoundingBox
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.edit.HitTester
import com.personal.laserplan.geometry.edit.Snapping
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ViewModel del editor 2D.
 *
 * Expone un [EditorUiState] inmutable mediante [StateFlow] y procesa
 * [EditorIntent]. Toda mutación del plano pasa por casos de uso de la capa
 * `application`, que a su vez usan transacciones validadas del motor
 * geométrico y registran su delta en [EditHistory].
 */
class EditorViewModel(
    private val model: GeometryModel = GeometryModel()
) : ViewModel() {

    private val history = EditHistory()
    private val recorder = EditRecorder(model, history)

    private val createWallUseCase = CreateWallUseCase(model, recorder)
    private val createRoomUseCase = CreateRoomFromWallUseCase(model, recorder)
    private val addOpeningUseCase = AddOpeningUseCase(model, recorder)
    private val moveVertexUseCase = MoveVertexUseCase(model, recorder)
    private val setWallThicknessUseCase = SetWallThicknessUseCase(model, recorder)
    private val setOpeningWidthUseCase = SetOpeningWidthUseCase(model, recorder)
    private val setOpeningHeightUseCase = SetOpeningHeightUseCase(model, recorder)
    private val flipOpeningFaceUseCase = FlipOpeningFaceUseCase(model, recorder)
    private val renameRoomUseCase = RenameRoomUseCase(model, recorder)
    private val deleteElementUseCase = DeleteElementUseCase(model, recorder)
    private val undoUseCase = UndoUseCase(history)
    private val redoUseCase = RedoUseCase(history)

    private val _uiState = MutableStateFlow(
        EditorUiState(
            planSnapshot = model.snapshot(),
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            undoLabel = history.undoLabel,
            redoLabel = history.redoLabel
        )
    )
    val state: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        history.bind(model.currentRevision())
    }

    fun onIntent(intent: EditorIntent) {
        try {
            when (intent) {
                is EditorIntent.SetCanvasSize -> setCanvasSize(intent.widthPx, intent.heightPx)
                is EditorIntent.SetMode -> setMode(intent.mode)
                is EditorIntent.SetSelection -> update { it.copy(selection = intent.selection) }
                is EditorIntent.Tap -> tap(intent.screen)
                is EditorIntent.Pan -> pan(intent.dxPx, intent.dyPx)
                is EditorIntent.Zoom -> zoom(intent.factor, intent.focus)
                is EditorIntent.SetGrid -> setGrid(intent.enabled, intent.gridMm)
                EditorIntent.ClearMessages -> clearMessages()
                EditorIntent.FinishWallChain -> finishWallChain()
                is EditorIntent.BeginVertexDrag -> beginVertexDrag(intent.id)
                is EditorIntent.UpdateVertexDrag -> updateVertexDrag(intent.world)
                EditorIntent.EndVertexDrag -> endVertexDrag()
                EditorIntent.CancelVertexDrag -> cancelVertexDrag()
                is EditorIntent.ApplyThickness -> applyThickness(intent.mm)
                is EditorIntent.ApplyOpeningWidth -> applyOpeningWidth(intent.mm)
                is EditorIntent.ApplyOpeningHeight -> applyOpeningHeight(intent.mm)
                EditorIntent.FlipOpeningFace -> flipOpeningFace()
                is EditorIntent.RenameRoom -> renameRoom(intent.name)
                EditorIntent.DeleteSelected -> deleteSelected()
                is EditorIntent.MoveSelectedVertex ->
                    moveSelectedVertex(intent.xMm, intent.yMm)
                EditorIntent.FitToContent -> fitToContent()
                EditorIntent.Undo -> undo()
                EditorIntent.Redo -> redo()
            }
        } catch (e: Exception) {
            update { it.copy(errorMessage = e.message ?: "Error de edición") }
        }
    }

    private fun update(transform: (EditorUiState) -> EditorUiState) {
        _uiState.value = transform(_uiState.value)
    }

    /**
     * Refresca el snapshot del modelo, la selección normalizada y el estado
     * del historial tras una mutación.
     */
    private fun refresh(transform: (EditorUiState) -> EditorUiState = { it }) {
        val snapshot = model.snapshot()
        val base = transform(_uiState.value)
        val normalizedSelection = normalizeSelection(base.selection, snapshot)
        _uiState.value = base.copy(
            selection = normalizedSelection,
            planSnapshot = snapshot,
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            undoLabel = history.undoLabel,
            redoLabel = history.redoLabel
        )
    }

    private fun normalizeSelection(
        selection: Selection,
        snapshot: Map<GeometryId, GeometryElement>
    ): Selection = when (selection) {
        is Selection.Vertex ->
            if (snapshot[selection.id] is VertexElement) selection else Selection.None
        is Selection.Wall ->
            if (snapshot[selection.id] is WallElement) selection else Selection.None
        is Selection.Opening ->
            if (snapshot[selection.id] is WallOpeningElement) selection else Selection.None
        is Selection.Room ->
            if (snapshot[selection.id] is RoomElement) selection else Selection.None
        Selection.None -> Selection.None
    }

    private fun setCanvasSize(widthPx: Double, heightPx: Double) {
        val viewport = _uiState.value.viewport
        if (viewport.widthPx == widthPx && viewport.heightPx == heightPx) return
        update { it.copy(viewport = viewport.withSize(widthPx, heightPx)) }
    }

    private fun setMode(mode: EditorMode) {
        if (_uiState.value.mode == mode) return
        update {
            it.copy(
                mode = mode,
                selection = Selection.None,
                wallChainStart = null,
                dragVertexId = null,
                dragPreviewPosition = null
            )
        }
    }

    private fun pan(dxPx: Double, dyPx: Double) {
        if (dxPx == 0.0 && dyPx == 0.0) return
        update { it.copy(viewport = it.viewport.panBy(dxPx, dyPx)) }
    }

    private fun zoom(factor: Double, focus: ScreenPoint) {
        if (factor == 1.0) return
        update { it.copy(viewport = it.viewport.zoomAt(factor, focus)) }
    }

    private fun setGrid(enabled: Boolean, gridMm: Double) {
        val current = _uiState.value
        if (current.gridEnabled == enabled && current.gridMm == gridMm) return
        update { it.copy(gridEnabled = enabled, gridMm = gridMm) }
    }

    private fun clearMessages() {
        val current = _uiState.value
        if (current.statusMessage == null && current.errorMessage == null) return
        update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun tap(screen: ScreenPoint) {
        val current = _uiState.value
        val world = current.viewport.screenToWorld(screen)
        when (current.mode) {
            EditorMode.SELECT -> {
                val hit = HitTester.hit(
                    model,
                    world,
                    InteractionTolerances.HIT_TOLERANCE_MM
                ).toSelection()
                update { it.copy(selection = hit) }
            }
            EditorMode.WALL -> handleWallTap(world)
            EditorMode.ROOM -> handleRoomTap(world)
            EditorMode.DOOR -> handleOpeningTap(world, OpeningType.DOOR)
            EditorMode.WINDOW -> handleOpeningTap(world, OpeningType.WINDOW)
        }
    }

    private fun finishWallChain() {
        if (_uiState.value.wallChainStart == null) return
        update { it.copy(wallChainStart = null, statusMessage = null) }
    }

    private fun handleWallTap(world: Point2D) {
        val current = _uiState.value
        val vertexToleranceMm = InteractionTolerances.snapToleranceMm(
            current.viewport.scalePxPerMm
        )
        val snapped = Snapping.snap(
            model,
            world,
            current.gridMm,
            current.gridEnabled,
            vertexToleranceMm
        )

        val start = current.wallChainStart
        if (start == null) {
            update {
                it.copy(
                    wallChainStart = snapped,
                    statusMessage = "Haga clic para terminar la pared"
                )
            }
            return
        }

        val wallId = createWallUseCase(
            start,
            snapped,
            current.thicknessMm,
            vertexToleranceMm
        )
        val wall = model.get(wallId) as WallElement
        val endVertex = model.get(wall.endVertexId) as VertexElement
        refresh {
            it.copy(
                wallChainStart = endVertex.position,
                selection = Selection.Wall(wallId),
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    private fun handleRoomTap(world: Point2D) {
        val selection = HitTester.hit(
            model,
            world,
            InteractionTolerances.HIT_TOLERANCE_MM
        ).toSelection()

        if (selection !is Selection.Wall) {
            update { it.copy(errorMessage = "Toque una pared para crear una habitación") }
            return
        }

        val current = _uiState.value
        val roomId = createRoomUseCase(
            selection.id,
            "Habitación ${current.roomCounter}"
        )
        refresh {
            it.copy(
                selection = Selection.Room(roomId),
                roomCounter = current.roomCounter + 1,
                wallChainStart = null,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    private fun handleOpeningTap(world: Point2D, type: OpeningType) {
        val selection = HitTester.hit(
            model,
            world,
            InteractionTolerances.HIT_TOLERANCE_MM
        ).toSelection()

        if (selection !is Selection.Wall) {
            update { it.copy(errorMessage = "Toque una pared para colocar un hueco") }
            return
        }

        val current = _uiState.value
        val wall = model.getOrNull(selection.id) as? WallElement ?: return
        if (current.openingWidthMm > wall.lengthMm) {
            update {
                it.copy(errorMessage = "El ancho del hueco excede la longitud de la pared")
            }
            return
        }

        val proj = PlanGeometry.projectOnSegment(wall.axis, world)
        val offset = (proj - current.openingWidthMm / 2.0)
            .coerceIn(0.0, wall.lengthMm - current.openingWidthMm)

        val openingId = addOpeningUseCase(
            selection.id,
            type,
            offset,
            current.openingWidthMm,
            current.openingHeightMm,
            WallFace.LEFT
        )
        refresh {
            it.copy(
                selection = Selection.Opening(openingId),
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    // ============================================
    // Arrastre de vértice
    // ============================================

    private fun beginVertexDrag(id: GeometryId) {
        val element = model.getOrNull(id) as? VertexElement ?: return
        update {
            it.copy(
                dragVertexId = id,
                dragPreviewPosition = element.position,
                selection = Selection.Vertex(id)
            )
        }
    }

    private fun updateVertexDrag(world: Point2D) {
        update { it.copy(dragPreviewPosition = world) }
    }

    private fun endVertexDrag() {
        val current = _uiState.value
        val vertexId = current.dragVertexId ?: return
        val preview = current.dragPreviewPosition ?: return

        try {
            moveVertexUseCase(vertexId, preview)
            refresh {
                it.copy(
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    statusMessage = null,
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            update {
                it.copy(
                    errorMessage = e.message,
                    dragVertexId = null,
                    dragPreviewPosition = null
                )
            }
        }
    }

    private fun cancelVertexDrag() {
        update { it.copy(dragVertexId = null, dragPreviewPosition = null) }
    }

    // ============================================
    // Propiedades de elementos seleccionados
    // ============================================

    private fun applyThickness(mm: Double) {
        val wallId = (_uiState.value.selection as? Selection.Wall)?.id ?: return
        setWallThicknessUseCase(wallId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = "Espesor actualizado") }
    }

    private fun applyOpeningWidth(mm: Double) {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        setOpeningWidthUseCase(openingId, mm)
        refresh { it.copy(errorMessage = null) }
    }

    private fun applyOpeningHeight(mm: Double) {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        setOpeningHeightUseCase(openingId, mm)
        refresh { it.copy(errorMessage = null) }
    }

    private fun flipOpeningFace() {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        flipOpeningFaceUseCase(openingId)
        refresh { it.copy(errorMessage = null) }
    }

    private fun renameRoom(name: String) {
        val roomId = (_uiState.value.selection as? Selection.Room)?.id ?: return
        renameRoomUseCase(roomId, name)
        refresh { it.copy(errorMessage = null) }
    }

    private fun deleteSelected() {
        when (val selection = _uiState.value.selection) {
            is Selection.Opening -> deleteAndRefresh(selection.id)
            is Selection.Room -> deleteAndRefresh(selection.id)
            else -> update {
                it.copy(errorMessage = "Solo se pueden eliminar huecos y habitaciones")
            }
        }
    }

    private fun deleteAndRefresh(elementId: GeometryId) {
        deleteElementUseCase(elementId)
        refresh { it.copy(selection = Selection.None, errorMessage = null) }
    }

    private fun moveSelectedVertex(xMm: Double, yMm: Double) {
        val vertexId = (_uiState.value.selection as? Selection.Vertex)?.id ?: return
        moveVertexUseCase(vertexId, Point2D(xMm, yMm))
        refresh { it.copy(errorMessage = null) }
    }

    private fun undo() {
        try {
            val label = undoUseCase(model)
            refresh {
                it.copy(
                    wallChainStart = null,
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    statusMessage = "Deshecho: $label",
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            refresh { it.copy(errorMessage = e.message ?: "No se pudo deshacer") }
        }
    }

    private fun redo() {
        try {
            val label = redoUseCase(model)
            refresh {
                it.copy(
                    wallChainStart = null,
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    statusMessage = "Rehecho: $label",
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            refresh { it.copy(errorMessage = e.message ?: "No se pudo rehacer") }
        }
    }

    private fun fitToContent() {
        val elements = model.snapshot()
        val currentViewport = _uiState.value.viewport
        if (elements.isEmpty()) {
            update {
                it.copy(
                    viewport = Viewport(
                        center = Point2D(0.0, 0.0),
                        scalePxPerMm = 0.1,
                        widthPx = currentViewport.widthPx,
                        heightPx = currentViewport.heightPx
                    )
                )
            }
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

        val marginFactor = 1.1
        val targetWidthPx = maxOf(currentViewport.widthPx * 0.9, 1.0)
        val targetHeightPx = maxOf(currentViewport.heightPx * 0.9, 1.0)
        val scaleX = targetWidthPx / (width * marginFactor)
        val scaleY = targetHeightPx / (height * marginFactor)
        val scale = minOf(scaleX, scaleY)
            .coerceIn(Viewport.MIN_SCALE, Viewport.MAX_SCALE)

        update {
            it.copy(
                viewport = Viewport(
                    center = center,
                    scalePxPerMm = scale,
                    widthPx = currentViewport.widthPx,
                    heightPx = currentViewport.heightPx
                )
            )
        }
    }
}
