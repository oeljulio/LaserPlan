package com.personal.laserplan.editor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.R
import com.personal.laserplan.editor.DecimalInput
import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.graphics.GraphicState
import com.personal.laserplan.editor.graphics.GraphicStyle
import com.personal.laserplan.editor.graphics.GraphicStyleResolver
import com.personal.laserplan.editor.graphics.GraphicsPalette
import com.personal.laserplan.editor.graphics.GraphicsRole
import com.personal.laserplan.editor.graphics.ScreenMetrics
import com.personal.laserplan.editor.graphics.WallFillPolicy
import com.personal.laserplan.editor.graphics.WallFillRule
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.isDimensionMode
import com.personal.laserplan.editor.isModifyMode
import com.personal.laserplan.editor.isSelectionMode
import com.personal.laserplan.editor.isTransformMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.editor.selectedIds
import com.personal.laserplan.editor.navigation.ContextActionId
import com.personal.laserplan.editor.navigation.EditorContextMenuModel
import com.personal.laserplan.editor.navigation.EditorModalitySpec
import com.personal.laserplan.editor.navigation.EditorToolSpec
import com.personal.laserplan.editor.navigation.NavigationViewState
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.PendingWindowCreation
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.editor.presentation.wallJoinBannerText
import com.personal.laserplan.editor.presentation.wallJoinDisplayInfo
import com.personal.laserplan.geometry.BoundingBox
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionAnchorResolution
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionResolution
import com.personal.laserplan.geometry.DimensionResolutionStatus
import com.personal.laserplan.geometry.DimensionResolver
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.ElementStylePolicy
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.OpeningSymbolResolver
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.DoorSymbolGeometry
import com.personal.laserplan.geometry.WindowSymbolGeometry
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.RoomFaceCandidate
import com.personal.laserplan.geometry.RoomListing
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallCutGeometry
import com.personal.laserplan.geometry.WallCutOutline
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallJoinGeometry
import com.personal.laserplan.geometry.WallJoinResult
import com.personal.laserplan.geometry.WallOutline
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.WallPolygon
import com.personal.laserplan.geometry.edit.IntersectionKind
import com.personal.laserplan.geometry.edit.PlanIntersection
import com.personal.laserplan.geometry.edit.SnapCandidate
import com.personal.laserplan.geometry.edit.SnapKind
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EditorRoute(viewModel: EditorViewModel) {
    val state by viewModel.state.collectAsState()
    val localDensity = LocalDensity.current
    val density = localDensity.density
    val fontScale = localDensity.fontScale
    val onIntent = remember(viewModel) { viewModel::onIntent }
    LaunchedEffect(density) {
        onIntent(EditorIntent.SetDensity(density.toDouble()))
    }
    LaunchedEffect(fontScale) {
        onIntent(EditorIntent.SetFontScale(fontScale.toDouble()))
    }
    if (state.isHomeVisible) {
        ProjectHomeScreen(state = state, onIntent = onIntent)
    } else {
        EditorScreen(state = state, onIntent = onIntent)
    }
    if (state.pendingProjectAction != null) {
        PendingProjectActionDialog(state = state, onIntent = onIntent)
    }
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
    // El editor dibuja etiquetas de todas las paredes y cotas visibles en cada
    // pasada; una caché de layouts mayor que la predeterminada (8) evita
    // volver a medir los mismos textos estables en cada frame.
    val textMeasurer = rememberTextMeasurer(cacheSize = 256)
    val resolveText = rememberEditorMessageResolver()
    val locale = LocalConfiguration.current.locales[0]
    val view = LocalView.current
    val dimensionOrphanLabel = stringResource(R.string.dimension_orphan)
    val dimensionDegenerateLabel = stringResource(R.string.dimension_degenerate)
    val wallJoinFallbackBanner = stringResource(R.string.wall_join_fallback_banner)
    val wallCutFallbackBanner = stringResource(R.string.wall_cut_fallback_banner)
    var pointerScreen by remember { mutableStateOf<Offset?>(null) }
    var deleteCandidate by remember { mutableStateOf<Selection?>(null) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showLevelManager by remember { mutableStateOf(false) }
    var showLayerMaterialManager by remember { mutableStateOf(false) }
    var canvasBounds by remember { mutableStateOf<Rect?>(null) }
    var contextMenuBounds by remember { mutableStateOf<Rect?>(null) }
    var listingOverlayBounds by remember { mutableStateOf<Rect?>(null) }
    val latestState = rememberUpdatedState(state)
    val latestOnIntent = rememberUpdatedState(onIntent)
    val localDensity = LocalDensity.current
    val screenMetrics = remember(localDensity.density, localDensity.fontScale) {
        ScreenMetrics(localDensity.density.toDouble(), localDensity.fontScale.toDouble())
    }
    val gripRadiusPx = with(localDensity) { 24.dp.toPx() }
    val planSnapshot = state.planSnapshot
    val layerMap = remember(state.layers) { state.layers.associateBy { it.id } }
    val materialMap = remember(state.materials) { state.materials.associateBy { it.id } }
    val renderDimensions = remember(planSnapshot) {
        EditorDimensionRenderPolicy.dimensionsInDrawOrder(planSnapshot)
    }
    val dimensionResolutions = remember(planSnapshot, renderDimensions) {
        EditorDimensionRenderPolicy.resolveDimensions(planSnapshot, renderDimensions)
    }
    val exteriorPreviewResolutions = remember(state.dimensionExteriorPreview, planSnapshot) {
        EditorDimensionRenderPolicy.resolveDimensions(
            planSnapshot,
            state.dimensionExteriorPreview
        )
    }
    val roomListingsById = remember(state.roomListings) {
        state.roomListings.associateBy { it.roomId }
    }
    val joinGeometry = state.wallJoinResult.geometryOrFallback()
    val cutGeometry = state.wallCutGeometry ?: WallCutGeometry(
        isFallback = joinGeometry.isFallback,
        outlines = joinGeometry.outlines.map { WallCutOutline(it.wallId, it.polygons) },
        openings = emptyList(),
        diagnostics = joinGeometry.diagnostics,
        boundaryLoops = joinGeometry.boundaryLoops
    )
    val joinDisplay = remember(state.wallJoinResult, state.wallCutGeometry) {
        wallJoinDisplayInfo(state.wallJoinResult, state.wallCutGeometry)
    }
    val joinFailure = joinDisplay.isFallback
    val joinGeometryIsFallback = state.wallJoinResult.let { result ->
        result is WallJoinResult.Failure ||
            (result as? WallJoinResult.Success)?.geometry?.isFallback == true
    }
    val cutFallbackOnly = !joinGeometryIsFallback &&
        state.wallCutGeometry?.isFallback == true
    val joinBanner = remember(
        joinDisplay,
        wallJoinFallbackBanner,
        wallCutFallbackBanner,
        cutFallbackOnly
    ) {
        wallJoinBannerText(
            joinDisplay,
            if (cutFallbackOnly) wallCutFallbackBanner else wallJoinFallbackBanner
        )
    }
    val activeToolTitleMessage: EditorMessage? = remember(state.mode) {
        state.activeCanvasTool?.let { tool ->
            state.activeCanvasModality?.let { modality ->
                EditorMessage(R.string.active_tool_title, listOf(tool.label, modality.label))
            } ?: tool.label
        }
    }
    val canvasDescription = remember(
        activeToolTitleMessage,
        state.selection,
        resolveText
    ) {
        resolveText(
            EditorAccessibility.canvasDescription(activeToolTitleMessage, state.selection)
        )
    }
    var previousSelection by remember { mutableStateOf(state.selection) }
    LaunchedEffect(state.selection) {
        if (state.selection != previousSelection) {
            previousSelection = state.selection
            announceAccessibility(
                view.context,
                resolveEditorMessage(
                    view.context,
                    EditorAccessibility.selectionMessage(state.selection)
                )
            )
        }
    }
    val requestDelete: () -> Unit = {
        when {
            state.selection is Selection.Multiple -> onIntent(
                EditorIntent.ReportError(
                    EditorMessage(R.string.error_delete_multiple_unavailable)
                )
            )
            state.selection != Selection.None -> {
                deleteCandidate = state.selection
            }
            else -> onIntent(
                EditorIntent.ReportError(EditorMessage(R.string.error_no_selection))
            )
        }
    }
    val contextMenuModel = remember(
        state.contextMenuCategory,
        state.mode,
        state.expandedToolId,
        state.selection,
        state.canUndo,
        state.canRedo,
        state.undoLabel,
        state.redoLabel
    ) {
        state.contextMenuCategory?.let { category ->
            EditorContextMenuModel.build(
                NavigationViewState(
                    category = category,
                    mode = state.mode,
                    expandedToolId = state.expandedToolId,
                    selection = state.selection,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    undoLabel = state.undoLabel,
                    redoLabel = state.redoLabel
                )
            )
        }
    }

    val escapeHandled: () -> Boolean = {
        when {
            state.dimensionExteriorPreview.isNotEmpty() -> {
                onIntent(EditorIntent.CancelExteriorDimensionsPreview)
                true
            }
            state.dragDimensionId != null -> {
                onIntent(EditorIntent.CancelDimensionDrag)
                true
            }
            state.isDraftActive -> {
                onIntent(EditorIntent.CancelDraft)
                true
            }
            state.roomCreationPreview != null -> {
                onIntent(EditorIntent.CancelRoomCreation)
                true
            }
            state.mode != EditorMode.SELECT && !state.mode.isSelectionMode() -> {
                onIntent(EditorIntent.ExitTool)
                true
            }
            state.selectedListingToolId != null -> {
                onIntent(EditorIntent.CloseListing)
                true
            }
            state.isContextMenuOpen -> {
                onIntent(EditorIntent.CloseMenu)
                true
            }
            state.selection != Selection.None -> {
                onIntent(EditorIntent.SetSelection(Selection.None))
                true
            }
            else -> false
        }
    }
    BackHandler(
        enabled = state.isDraftActive ||
            state.roomCreationPreview != null ||
            state.dimensionExteriorPreview.isNotEmpty() ||
            state.dragDimensionId != null ||
            !state.mode.isSelectionMode() ||
            state.selectedListingToolId != null ||
            state.isContextMenuOpen
    ) {
        if (escapeHandled()) return@BackHandler
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
    // El bottom sheet de propiedades nunca ocupa más del 42 % del alto útil
    // (máximo 340 dp) para que el lienzo siga siendo utilizable y para
    // adaptarse al espacio reducido cuando aparece el teclado.
    val propertySheetMaxHeight = (maxHeight * 0.42f).coerceAtMost(340.dp)
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TopBar(
            canUndo = state.canUndo,
            canRedo = state.canRedo,
            undoLabel = state.undoLabel,
            redoLabel = state.redoLabel,
            projectName = state.projectName,
            levels = state.levels,
            activeLevelId = state.activeLevelId,
            hasUncommittedChanges = state.hasUncommittedChanges,
            isLoadingProject = state.isLoadingProject,
            isSavingProject = state.isSavingProject,
            gridEnabled = state.gridEnabled,
            gridMm = state.gridMm,
            orthoEnabled = state.orthoEnabled,
            snapEnabled = state.snapEnabled,
            viewportWidthPx = state.viewport.widthPx,
            viewportHeightPx = state.viewport.heightPx,
            onRequestLoadProjects = {
                showProjectPicker = true
                onIntent(EditorIntent.RefreshProjects)
            },
            onRequestNewProject = { showNewProjectDialog = true },
            onRequestManageLevels = { showLevelManager = true },
            onRequestManageLayers = { showLayerMaterialManager = true },
            onIntent = onIntent
        )

        HorizontalDivider()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(GraphicsPalette.PAPER))
                    .onSizeChanged { size ->
                        onIntent(
                            EditorIntent.SetCanvasSize(
                                size.width.toDouble(),
                                size.height.toDouble()
                            )
                        )
                    }
                    .onGloballyPositioned { canvasBounds = it.boundsInRoot() }
                    .semantics { contentDescription = canvasDescription }
                    .onKeyEvent { keyEvent ->
                        if (keyEvent.type != KeyEventType.KeyDown) {
                            return@onKeyEvent false
                        }
                        when (val action = EditorKeyboardShortcuts.actionForKey(keyEvent.key)) {
                            null -> false
                            is EditorKeyboardAction.Pan -> {
                                onIntent(EditorIntent.Pan(action.dxPx, action.dyPx))
                                true
                            }
                            is EditorKeyboardAction.Zoom -> {
                                onIntent(
                                    EditorIntent.Zoom(
                                        action.factor,
                                        ScreenPoint(
                                            state.viewport.widthPx / 2,
                                            state.viewport.heightPx / 2
                                        )
                                    )
                                )
                                true
                            }
                            EditorKeyboardAction.CancelOrExit -> escapeHandled()
                            EditorKeyboardAction.DeleteSelection -> {
                                if (state.selection != Selection.None) {
                                    requestDelete()
                                    true
                                } else {
                                    false
                                }
                            }
                        }
                    }
                    .focusable()
                    // Cambiar de modo (p. ej. Salir de una herramienta) cancela
                    // el gesto activo para que no pueda confirmar geometría.
                    .pointerInput(state.mode) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downPos = down.position
                            val currentState = latestState.value

                            // Bloqueo selectivo del puntero por overlays visibles:
                            // solo se ignora el gesto si el toque cae dentro del
                            // rectángulo del menú contextual o del listado.
                            val canvasOrigin = canvasBounds?.topLeft ?: Offset.Zero
                            val downInRoot = Offset(
                                downPos.x + canvasOrigin.x,
                                downPos.y + canvasOrigin.y
                            )
                            val inContextMenu =
                                contextMenuBounds?.contains(downInRoot) == true
                            val inListingOverlay =
                                listingOverlayBounds?.contains(downInRoot) == true

                            if (currentState.isCanvasPointerBlockedByOverlay(
                                    inContextMenu,
                                    inListingOverlay
                                )
                            ) {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.none { it.pressed }) break
                                }
                                return@awaitEachGesture
                            }

                            val dragDimensionId = findDraggableDimensionGrip(
                                currentState,
                                downPos,
                                gripRadiusPx
                            )
                            if (dragDimensionId != null) {
                                var multiTouch = false
                                latestOnIntent.value(EditorIntent.BeginDimensionDrag(dragDimensionId))
                                pointerScreen = downPos
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    if (pressed.size >= 2) {
                                        multiTouch = true
                                        event.changes.forEach { it.consume() }
                                    } else if (!multiTouch) {
                                        val change = pressed.first()
                                        val pos = change.position
                                        pointerScreen = pos
                                        val st = latestState.value
                                        val world = st.viewport.screenToWorld(
                                            ScreenPoint(
                                                pos.x.toDouble(),
                                                pos.y.toDouble()
                                            )
                                        )
                                        latestOnIntent.value(
                                            EditorIntent.UpdateDimensionDrag(world)
                                        )
                                        change.consume()
                                    }
                                }
                                if (multiTouch) {
                                    latestOnIntent.value(EditorIntent.CancelDimensionDrag)
                                } else {
                                    latestOnIntent.value(EditorIntent.EndDimensionDrag)
                                }
                                pointerScreen = null
                                return@awaitEachGesture
                            }

                            val gripId = findDraggableVertexGrip(
                                currentState,
                                downPos,
                                gripRadiusPx
                            )
                            if (gripId != null) {
                                var multiTouch = false
                                latestOnIntent.value(EditorIntent.BeginVertexDrag(gripId))
                                pointerScreen = downPos
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break
                                    if (pressed.size >= 2) {
                                        multiTouch = true
                                        event.changes.forEach { it.consume() }
                                    } else if (!multiTouch) {
                                        val change = pressed.first()
                                        val pos = change.position
                                        pointerScreen = pos
                                        val st = latestState.value
                                        val world = st.viewport.screenToWorld(
                                            ScreenPoint(
                                                pos.x.toDouble(),
                                                pos.y.toDouble()
                                            )
                                        )
                                        latestOnIntent.value(
                                            EditorIntent.UpdateVertexDrag(world)
                                        )
                                        change.consume()
                                    }
                                }
                                if (multiTouch) {
                                    latestOnIntent.value(EditorIntent.CancelVertexDrag)
                                } else {
                                    latestOnIntent.value(EditorIntent.EndVertexDrag)
                                }
                                pointerScreen = null
                                return@awaitEachGesture
                            }

                            val isDrawingMode = when (currentState.mode) {
                                EditorMode.WALL,
                                EditorMode.RECTANGLE,
                                EditorMode.GEOMETRY_RECTANGLE,
                                EditorMode.LINE,
                                EditorMode.CIRCLE -> true
                                else -> false
                            }
                            var lastSinglePos = downPos
                            var dragging = false
                            var multiTouch = false
                            var moved = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    if (!multiTouch) {
                                        multiTouch = true
                                        // El multitouch interrumpe el gesto de
                                        // construcción: descarta el tramo en curso
                                        // sin crear geometría ni dejar borrador.
                                        if (shouldCancelGestureOnMultiTouch(
                                                latestState.value.mode
                                            )
                                        ) {
                                            latestOnIntent.value(EditorIntent.CancelDraft)
                                        }
                                    }
                                    moved = true
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (zoom != 1f) {
                                        latestOnIntent.value(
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
                                        latestOnIntent.value(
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
                                                latestOnIntent.value(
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
                                                latestOnIntent.value(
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
                                                latestOnIntent.value(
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
                                        latestOnIntent.value(EditorIntent.DragEnd)
                                    } else {
                                        latestOnIntent.value(
                                            EditorIntent.Tap(
                                                ScreenPoint(
                                                    downPos.x.toDouble(),
                                                    downPos.y.toDouble()
                                                )
                                            )
                                        )
                                    }
                                } else if (!moved) {
                                    latestOnIntent.value(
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

                // Orden visual contractual (ArchitecturalDrawOrder): fondo de
                // papel (GraphicsPalette.PAPER en Surface), rellenos de
                // habitaciones, máscara de vacío de huecos, rejilla, pared
                // rellena/recortada, símbolos, primitivas, cotas/textos y
                // overlays de interacción.
                drawRooms(this, viewport, modelSnapshot, layerMap, screenMetrics)
                drawOpeningVoidMasks(this, viewport, modelSnapshot, cutGeometry)
                drawGrid(this, viewport, state.gridMm, state.gridEnabled, screenMetrics)
                drawWalls(
                    this,
                    viewport,
                    cutGeometry,
                    joinGeometry,
                    modelSnapshot,
                    layerMap,
                    materialMap,
                    screenMetrics
                )
                drawOpeningSymbols(
                    this,
                    viewport,
                    modelSnapshot,
                    layerMap,
                    materialMap,
                    screenMetrics
                )
                drawCircles(this, viewport, modelSnapshot, layerMap)
                drawGeometricPrimitives(this, viewport, modelSnapshot, layerMap)
                drawDimensions(
                    this,
                    viewport,
                    modelSnapshot,
                    renderDimensions,
                    dimensionResolutions,
                    exteriorPreviewResolutions,
                    state,
                    textMeasurer,
                    dimensionOrphanLabel,
                    dimensionDegenerateLabel,
                    locale
                )
                drawLabels(
                    this,
                    viewport,
                    modelSnapshot,
                    textMeasurer,
                    resolveText,
                    roomListingsById,
                    screenMetrics
                )
                drawVertices(
                    this,
                    viewport,
                    modelSnapshot,
                    state.dragPreviewPosition,
                    state.dragVertexId,
                    layerMap
                )
                drawRoomCreationPreview(this, viewport, state.roomCreationPreview)
                drawReferences(this, viewport, modelSnapshot, state, cutGeometry, screenMetrics)
                drawDraftPreview(this, viewport, state, textMeasurer, resolveText, screenMetrics)
                drawMeasurePreview(this, viewport, state, textMeasurer, resolveText)
                drawIntersectionMarkers(
                    this,
                    viewport,
                    state.previewIntersections,
                    textMeasurer,
                    resolveText
                )
                drawSnapIndicators(
                    this,
                    viewport,
                    modelSnapshot,
                    state,
                    textMeasurer,
                    resolveText
                )
                drawSelectionHighlight(
                    this,
                    viewport,
                    modelSnapshot,
                    state.selection,
                    cutGeometry,
                    layerMap,
                    materialMap,
                    screenMetrics,
                    dimensionResolutions
                )
                drawGrips(this, viewport, modelSnapshot, state, screenMetrics)
            }

            // Lupa táctil durante dibujo o arrastre de vértice.
            val pointer = pointerScreen
            if ((state.isDraftActive || state.dragVertexId != null) && pointer != null &&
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
                    drawRect(color = Color(GraphicsPalette.PAPER))
                    drawRooms(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        layerMap,
                        screenMetrics
                    )
                    drawOpeningVoidMasks(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        cutGeometry
                    )
                    drawGrid(
                        this,
                        loupeViewport,
                        state.gridMm,
                        state.gridEnabled,
                        screenMetrics
                    )
                    drawRoomCreationPreview(
                        this,
                        loupeViewport,
                        state.roomCreationPreview
                    )
                    drawWalls(
                        this,
                        loupeViewport,
                        cutGeometry,
                        joinGeometry,
                        state.planSnapshot,
                        layerMap,
                        materialMap,
                        screenMetrics
                    )
                    drawOpeningSymbols(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        layerMap,
                        materialMap,
                        screenMetrics
                    )
                    drawCircles(this, loupeViewport, state.planSnapshot, layerMap)
                    drawGeometricPrimitives(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        layerMap
                    )
                    drawDimensions(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        renderDimensions,
                        dimensionResolutions,
                        exteriorPreviewResolutions,
                        state,
                        textMeasurer,
                        dimensionOrphanLabel,
                        dimensionDegenerateLabel,
                        locale
                    )
                    drawVertices(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        state.dragPreviewPosition,
                        state.dragVertexId,
                        layerMap
                    )
                    drawReferences(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        state,
                        cutGeometry,
                        screenMetrics
                    )
                    drawDraftPreview(
                        this,
                        loupeViewport,
                        state,
                        textMeasurer,
                        resolveText,
                        screenMetrics
                    )
                    drawIntersectionMarkers(
                        this,
                        loupeViewport,
                        state.previewIntersections,
                        textMeasurer,
                        resolveText
                    )
                    drawSnapIndicators(
                        this,
                        loupeViewport,
                        state.planSnapshot,
                        state,
                        textMeasurer,
                        resolveText
                    )
                }
            }

            if (state.isRoomsListingOpen) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .fillMaxWidth(0.82f)
                        .onGloballyPositioned { listingOverlayBounds = it.boundsInRoot() }
                ) {
                    ListingOverlay(
                        listings = state.roomListings,
                        onIntent = onIntent,
                        onClose = { onIntent(EditorIntent.CloseListing) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (state.isContextMenuOpen && contextMenuModel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(4.dp)
                        .onGloballyPositioned { contextMenuBounds = it.boundsInRoot() }
                ) {
                    EditorContextMenu(
                        model = contextMenuModel,
                        onIntent = onIntent,
                        onAction = { action ->
                            when (action) {
                                ContextActionId.DELETE_SELECTION -> requestDelete()
                                ContextActionId.REVERSE_WALL ->
                                    onIntent(EditorIntent.ReverseWall)
                                ContextActionId.FLIP_OPENING_FACE ->
                                    onIntent(EditorIntent.FlipOpeningFace)
                                ContextActionId.UNDO -> onIntent(EditorIntent.Undo)
                                ContextActionId.REDO -> onIntent(EditorIntent.Redo)
                            }
                        },
                        modifier = Modifier
                    )
                }
            }

            state.errorMessage?.let { msg ->
                EditorErrorBanner(
                    message = resolveText(msg),
                    detail = state.errorDetail,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                )
            }

            state.statusMessage?.let { msg ->
                val statusText = resolveText(msg)
                Box(
                    modifier = Modifier
                        .padding(16.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(8.dp)
                        .align(Alignment.TopCenter)
                ) {
                    Text(
                        text = statusText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                        }
                    )
                }
            }

            if (state.unresolvedDimensionIds.isNotEmpty()) {
                val count = state.unresolvedDimensionIds.size
                val warningText = pluralStringResource(
                    R.plurals.unresolved_dimensions_warning,
                    count,
                    count
                )
                Box(
                    modifier = Modifier
                        .padding(16.dp)
                        .background(
                            MaterialTheme.colorScheme.tertiaryContainer,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(8.dp)
                        .align(Alignment.TopEnd)
                        .clearAndSetSemantics {
                            contentDescription = warningText
                        }
                ) {
                    Text(
                        text = warningText,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        fontSize = 12.sp
                    )
                }
            }

            joinBanner?.let { message ->
                val bannerBackground = if (joinFailure) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
                val bannerContent = if (joinFailure) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                }
                Box(
                    modifier = Modifier
                        .padding(16.dp)
                        .background(bannerBackground, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                        .align(Alignment.BottomStart)
                ) {
                    Text(
                        text = message,
                        color = bannerContent,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                        }
                    )
                }
            }
        }

        // La política pura decide un único panel visible o ninguno; durante
        // operaciones activas nunca se muestran propiedades superpuestas.
        val panelKind = EditorPanelPolicy.panelFor(state)
        if (panelKind != EditorPanelKind.NONE) {
            HorizontalDivider()
            EditorPanel(
                panelKind = panelKind,
                state = state,
                onIntent = onIntent,
                onRequestDelete = requestDelete,
                propertiesMaxHeight = propertySheetMaxHeight
            )
        }

        HorizontalDivider()
        // Ranura de mínimo 52 dp: barra inferior cuando el chrome está visible
        // o HUD de herramienta activa cuando el chrome se oculta. El mínimo
        // mantiene estable el Canvas con tamaño de fuente normal y permite
        // crecer con escalado de fuente sin recortar etiquetas.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            contentAlignment = Alignment.Center
        ) {
            if (state.isNavigationChromeVisible) {
                EditorBottomBar(
                    selectedCategory = state.selectedCategory,
                    onSelectCategory = { category ->
                        onIntent(EditorIntent.SetToolCategory(category))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                state.activeCanvasTool?.let { tool ->
                    ActiveToolHud(
                        tool = tool,
                        modality = state.activeCanvasModality,
                        onExit = { onIntent(EditorIntent.ExitTool) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
    }

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(stringResource(R.string.delete_dialog_title)) },
            text = {
                Text(stringResource(R.string.delete_dialog_message))
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteCandidate = null
                    onIntent(EditorIntent.DeleteSelected)
                }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
    state.pendingWindowCreation?.let { pending ->
        WindowFrameCreationDialog(
            pending = pending,
            onIntent = onIntent
        )
    }
    if (showNewProjectDialog) {
        NewProjectDialog(
            isBusy = state.isLoadingProject || state.isSavingProject,
            onDismiss = { showNewProjectDialog = false },
            onConfirm = { name ->
                showNewProjectDialog = false
                onIntent(EditorIntent.RequestCreateProject(name))
            }
        )
    }
    if (showProjectPicker) {
        ProjectPickerDialog(
            state = state,
            onDismiss = { showProjectPicker = false },
            onSelect = { key ->
                showProjectPicker = false
                onIntent(EditorIntent.RequestOpenProject(key))
            }
        )
    }
    if (showLevelManager) {
        val errorText = state.errorMessage?.let { resolveText(it) }
        LevelManagerDialog(
            levels = state.levels,
            activeLevelId = state.activeLevelId,
            busy = state.isLoadingProject || state.isSavingProject,
            errorText = errorText,
            onIntent = onIntent,
            onDismiss = { showLevelManager = false }
        )
    }
    if (showLayerMaterialManager) {
        val errorText = state.errorMessage?.let { resolveText(it) }
        LayerMaterialManagerDialog(
            layers = state.layers,
            materials = state.materials,
            errorText = errorText,
            onIntent = onIntent,
            onDismiss = { showLayerMaterialManager = false }
        )
    }
}

@Suppress("DEPRECATION")
private fun announceAccessibility(
    context: android.content.Context,
    text: String
) {
    val manager = context.getSystemService(
        android.view.accessibility.AccessibilityManager::class.java
    ) ?: return
    if (!manager.isEnabled) return
    val event = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        android.view.accessibility.AccessibilityEvent(
            android.view.accessibility.AccessibilityEvent.TYPE_ANNOUNCEMENT
        )
    } else {
        android.view.accessibility.AccessibilityEvent.obtain(
            android.view.accessibility.AccessibilityEvent.TYPE_ANNOUNCEMENT
        )
    }
    event.className = "android.view.View"
    event.packageName = context.packageName
    event.text.add(text)
    manager.sendAccessibilityEvent(event)
}

private fun findDraggableDimensionGrip(
    state: EditorUiState,
    screenPoint: Offset,
    radiusPx: Float
): GeometryId? {
    if (state.mode != EditorMode.SELECT) return null
    val selection = state.selection as? Selection.Dimension ?: return null
    val dimension = state.planSnapshot[selection.id] as? DimensionElement ?: return null
    val resolution = DimensionResolver.resolveDimension(dimension, state.planSnapshot)
    if (resolution.status != DimensionResolutionStatus.OK) return null
    val lineStart = resolution.lineStart ?: return null
    val lineEnd = resolution.lineEnd ?: return null
    val world = state.viewport.screenToWorld(
        ScreenPoint(screenPoint.x.toDouble(), screenPoint.y.toDouble())
    )
    val toleranceMm = radiusPx / state.viewport.scalePxPerMm
    val distance = PlanGeometry.distancePointToSegment(world, Segment(lineStart, lineEnd))
    return if (distance <= toleranceMm) selection.id else null
}

private fun findDraggableVertexGrip(
    state: EditorUiState,
    screenPoint: Offset,
    radiusPx: Float
): GeometryId? {
    if (state.mode != EditorMode.SELECT) return null
    val vertexIds = when (val selection = state.selection) {
        is Selection.Vertex -> listOf(selection.id)
        is Selection.Wall -> {
            val wall = state.planSnapshot[selection.id] as? WallElement
            if (wall != null) listOf(wall.startVertexId, wall.endVertexId) else emptyList()
        }
        is Selection.Multiple -> emptyList()
        else -> emptyList()
    }
    if (vertexIds.isEmpty()) return null
    var bestId: GeometryId? = null
    var bestDistance = radiusPx
    for (vertexId in vertexIds) {
        val vertex = state.planSnapshot[vertexId] as? VertexElement ?: continue
        val screen = state.viewport.worldToScreen(vertex.position)
        val distance = kotlin.math.hypot(
            (screen.x - screenPoint.x).toDouble(),
            (screen.y - screenPoint.y).toDouble()
        ).toFloat()
        if (distance <= bestDistance) {
            bestDistance = distance
            bestId = vertexId
        }
    }
    return bestId
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolIconButton(
    symbol: String,
    label: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    stateDescription: String? = null,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .size(EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent,
                RoundedCornerShape(8.dp)
            )
            .semantics(mergeDescendants = true) {
                contentDescription = label
                if (selected) this.selected = true
                if (!enabled) disabled()
                if (stateDescription != null) this.stateDescription = stateDescription
            }
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel = label,
                onClick = { if (enabled) onClick() },
                onLongClick = { if (enabled) onLongPress() }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 19.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            }
        )
    }
}

private const val TOP_BAR_CONTROL_COUNT = 11

@Composable
private fun TopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    undoLabel: EditorMessage?,
    redoLabel: EditorMessage?,
    projectName: String,
    levels: List<LevelElement>,
    activeLevelId: LevelId,
    hasUncommittedChanges: Boolean,
    isLoadingProject: Boolean,
    isSavingProject: Boolean,
    gridEnabled: Boolean,
    gridMm: Double,
    orthoEnabled: Boolean,
    snapEnabled: Boolean,
    viewportWidthPx: Double,
    viewportHeightPx: Double,
    onRequestLoadProjects: () -> Unit,
    onRequestNewProject: () -> Unit,
    onRequestManageLevels: () -> Unit,
    onRequestManageLayers: () -> Unit,
    onIntent: (EditorIntent) -> Unit
) {
    var tooltip by remember { mutableStateOf<String?>(null) }
    var levelMenuExpanded by remember { mutableStateOf(false) }
    val activeLevel = levels.firstOrNull { it.id == activeLevelId } ?: levels.firstOrNull()
    val levelLabel = stringResource(
        R.string.editor_level_menu_with_name,
        activeLevel?.name ?: ""
    )
    val manageLevelsLabel = stringResource(R.string.level_manager_title)
    val manageLayersLabel = stringResource(R.string.editor_layers_materials_menu)
    val undoLabelText = if (undoLabel != null) {
        stringResource(R.string.action_undo_with_label, editorMessageText(undoLabel))
    } else {
        stringResource(R.string.action_undo)
    }
    val redoLabelText = if (redoLabel != null) {
        stringResource(R.string.action_redo_with_label, editorMessageText(redoLabel))
    } else {
        stringResource(R.string.action_redo)
    }
    var projectMenuExpanded by remember { mutableStateOf(false) }
    val projectMenuLabel = when {
        isSavingProject -> stringResource(R.string.action_saving_project)
        isLoadingProject -> stringResource(R.string.action_loading_project)
        hasUncommittedChanges -> stringResource(
            R.string.editor_project_menu_with_name_unsaved,
            projectName
        )
        else -> stringResource(
            R.string.editor_project_menu_with_name,
            projectName
        )
    }
    val zoomOutLabel = stringResource(R.string.editor_zoom_out)
    val zoomInLabel = stringResource(R.string.editor_zoom_in)
    val fitToContentLabel = stringResource(R.string.editor_fit_to_content)
    val gridLabel = stringResource(
        if (gridEnabled) R.string.editor_hide_grid else R.string.editor_show_grid
    )
    val gridStateDescription = stringResource(
        if (gridEnabled) R.string.editor_grid_state_on else R.string.editor_grid_state_off
    )
    val orthoLabel = stringResource(
        if (orthoEnabled) R.string.editor_disable_ortho else R.string.editor_enable_ortho
    )
    val orthoStateDescription = stringResource(
        if (orthoEnabled) R.string.editor_ortho_state_on else R.string.editor_ortho_state_off
    )
    val snapLabel = stringResource(
        if (snapEnabled) R.string.editor_disable_snap else R.string.editor_enable_snap
    )
    val snapStateDescription = stringResource(
        if (snapEnabled) R.string.editor_snap_state_on else R.string.editor_snap_state_off
    )
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // En anchos estrechos la barra se desplaza horizontalmente en lugar de
        // recortar los controles; en anchos normales el hueco central conserva
        // el agrupado histórico (historial a la izquierda, precisión a la derecha).
        val controlsWidth = (
            EditorAccessibility.MIN_TOUCH_TARGET_DP * TOP_BAR_CONTROL_COUNT
        ).dp
        val horizontalPadding = 8.dp
        val centralGap = (maxWidth - controlsWidth - horizontalPadding)
            .coerceAtLeast(0.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolIconButton(
                symbol = "↶",
                label = undoLabelText,
                enabled = canUndo,
                onClick = { onIntent(EditorIntent.Undo) },
                onLongPress = { tooltip = undoLabelText }
            )
            ToolIconButton(
                symbol = "↷",
                label = redoLabelText,
                enabled = canRedo,
                onClick = { onIntent(EditorIntent.Redo) },
                onLongPress = { tooltip = redoLabelText }
            )
            Box {
                ToolIconButton(
                    symbol = "▤",
                    label = levelLabel,
                    enabled = !isLoadingProject,
                    onClick = { levelMenuExpanded = true },
                    onLongPress = { tooltip = levelLabel }
                )
                DropdownMenu(
                    expanded = levelMenuExpanded,
                    onDismissRequest = { levelMenuExpanded = false }
                ) {
                    levels.forEach { level ->
                        val activeSuffix = if (level.id == activeLevelId) {
                            " " + stringResource(R.string.level_manager_active)
                        } else {
                            ""
                        }
                        DropdownMenuItem(
                            text = { Text(level.name + activeSuffix) },
                            onClick = {
                                levelMenuExpanded = false
                                onIntent(EditorIntent.SetActiveLevel(level.id))
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(manageLevelsLabel) },
                        onClick = {
                            levelMenuExpanded = false
                            onRequestManageLevels()
                        }
                    )
                }
            }
            Box {
                ToolIconButton(
                    symbol = "📁",
                    label = projectMenuLabel,
                    enabled = !isSavingProject && !isLoadingProject,
                    onClick = { projectMenuExpanded = true },
                    onLongPress = { tooltip = projectMenuLabel }
                )
                DropdownMenu(
                    expanded = projectMenuExpanded,
                    onDismissRequest = { projectMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_save_project)) },
                        enabled = !isSavingProject && !isLoadingProject,
                        onClick = {
                            projectMenuExpanded = false
                            onIntent(EditorIntent.SaveProject)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_load_project)) },
                        enabled = !isSavingProject && !isLoadingProject,
                        onClick = {
                            projectMenuExpanded = false
                            onRequestLoadProjects()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_new_project)) },
                        enabled = !isSavingProject && !isLoadingProject,
                        onClick = {
                            projectMenuExpanded = false
                            onRequestNewProject()
                        }
                    )
                }
            }
            ToolIconButton(
                symbol = "◈",
                label = manageLayersLabel,
                enabled = !isLoadingProject,
                onClick = onRequestManageLayers,
                onLongPress = { tooltip = manageLayersLabel }
            )
            Spacer(modifier = Modifier.width(centralGap))
            ToolIconButton(
                symbol = if (gridEnabled) "▦" else "▢",
                label = gridLabel,
                selected = gridEnabled,
                stateDescription = gridStateDescription,
                onClick = {
                    onIntent(EditorIntent.SetGrid(!gridEnabled, gridMm))
                },
                onLongPress = { tooltip = gridLabel }
            )
            ToolIconButton(
                symbol = "∠",
                label = orthoLabel,
                selected = orthoEnabled,
                stateDescription = orthoStateDescription,
                onClick = { onIntent(EditorIntent.ToggleOrtho) },
                onLongPress = { tooltip = orthoLabel }
            )
            ToolIconButton(
                symbol = "🧲",
                label = snapLabel,
                selected = snapEnabled,
                stateDescription = snapStateDescription,
                onClick = { onIntent(EditorIntent.ToggleSnap) },
                onLongPress = { tooltip = snapLabel }
            )
            ToolIconButton(
                symbol = "−",
                label = zoomOutLabel,
                onClick = {
                    val focus = ScreenPoint(
                        viewportWidthPx / 2,
                        viewportHeightPx / 2
                    )
                    onIntent(EditorIntent.Zoom(0.8, focus))
                },
                onLongPress = { tooltip = zoomOutLabel }
            )
            ToolIconButton(
                symbol = "+",
                label = zoomInLabel,
                onClick = {
                    val focus = ScreenPoint(
                        viewportWidthPx / 2,
                        viewportHeightPx / 2
                    )
                    onIntent(EditorIntent.Zoom(1.2, focus))
                },
                onLongPress = { tooltip = zoomInLabel }
            )
            ToolIconButton(
                symbol = "⤢",
                label = fitToContentLabel,
                onClick = { onIntent(EditorIntent.FitToContent) },
                onLongPress = { tooltip = fitToContentLabel }
            )
        }
        tooltip?.let { label ->
            Box(
                modifier = Modifier
                    .padding(start = 8.dp, top = 2.dp)
                    .background(
                        MaterialTheme.colorScheme.inverseSurface,
                        RoundedCornerShape(4.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = label,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun ActiveToolHud(
    tool: EditorToolSpec,
    modality: EditorModalitySpec?,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val titleMessage = if (modality != null) {
        EditorMessage(R.string.active_tool_title, listOf(tool.label, modality.label))
    } else {
        tool.label
    }
    val descriptionMessage = modality?.description ?: tool.description
    val title = editorMessageText(titleMessage)
    val description = editorMessageText(descriptionMessage)
    val accessibilityDescription = editorMessageText(
        EditorAccessibility.activeToolDescription(titleMessage, descriptionMessage)
    )
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .semantics {
                contentDescription = accessibilityDescription
                liveRegion = LiveRegionMode.Polite
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tool.symbol,
            fontSize = 16.sp,
            modifier = Modifier.width(24.dp)
        )
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(
            onClick = onExit,
            modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 10.dp,
                vertical = 4.dp
            )
        ) {
            Text(stringResource(R.string.action_exit), fontSize = 11.sp)
        }
    }
}

@Composable
private fun EditorErrorBanner(
    message: String,
    detail: String?,
    modifier: Modifier = Modifier
) {
    var detailsExpanded by remember(message, detail) { mutableStateOf(false) }
    val hasDetails = !detail.isNullOrBlank() && detail != message
    val bannerDescription = stringResource(R.string.error_banner_content_description, message)
    val showDetailsLabel = stringResource(R.string.error_show_details)
    val hideDetailsLabel = stringResource(R.string.error_hide_details)
    Column(
        modifier = modifier
            .widthIn(max = 360.dp)
            .background(
                MaterialTheme.colorScheme.errorContainer,
                RoundedCornerShape(12.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.error,
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
            .semantics {
                contentDescription = bannerDescription
                liveRegion = LiveRegionMode.Assertive
            }
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = "⚠",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        if (hasDetails) {
            TextButton(
                onClick = { detailsExpanded = !detailsExpanded },
                modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text(
                    text = if (detailsExpanded) hideDetailsLabel else showDetailsLabel,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 11.sp
                )
            }
            if (detailsExpanded) {
                Text(
                    text = detail.orEmpty(),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun EditorPanel(
    panelKind: EditorPanelKind,
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit,
    onRequestDelete: () -> Unit,
    propertiesMaxHeight: Dp
) {
    if (panelKind == EditorPanelKind.PROPERTIES) {
        PropertiesSheetPanel(
            state = state,
            maxHeight = propertiesMaxHeight,
            onIntent = onIntent,
            onRequestDelete = onRequestDelete
        )
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(6.dp)
    ) {
        when (panelKind) {
            EditorPanelKind.EXTERIOR_DIMENSION_PREVIEW ->
                ExteriorDimensionPreviewPanel(state = state, onIntent = onIntent)
            EditorPanelKind.DRAFT -> DraftPanel(state = state, onIntent = onIntent)
            EditorPanelKind.ROOM_CREATION -> RoomCreationPanel(state = state, onIntent = onIntent)
            EditorPanelKind.DIMENSION_TOOL -> DimensionToolPanel(state = state, onIntent = onIntent)
            EditorPanelKind.EDIT_TRANSFORM -> TransformToolPanel(state = state, onIntent = onIntent)
            EditorPanelKind.EDIT_MODIFY -> ModifyToolPanel(state = state, onIntent = onIntent)
            EditorPanelKind.PROPERTIES, EditorPanelKind.NONE -> Unit
        }
    }
}

/**
 * Diálogo modal de creación de ventana nueva: exige introducir una
 * profundidad de marco válida (`0 < frameDepthMm < espesor/2`) antes de
 * confirmar. No propone ningún valor por defecto.
 */
@Composable
internal fun WindowFrameCreationDialog(
    pending: PendingWindowCreation,
    onIntent: (EditorIntent) -> Unit
) {
    var text by remember(pending) { mutableStateOf("") }
    val halfThickness = pending.wallThicknessMm / 2.0
    val parsed = DecimalInput.parse(text)
    val valid = parsed != null && parsed.isFinite() &&
        parsed > 0.0 && parsed < halfThickness
    AlertDialog(
        onDismissRequest = { onIntent(EditorIntent.CancelWindowCreation) },
        title = { Text(stringResource(R.string.window_frame_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        R.string.window_frame_dialog_hint,
                        formatNumberInput(halfThickness)
                    )
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.field_frame_depth_mm)) },
                    singleLine = true,
                    isError = text.isNotEmpty() && !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (text.isNotEmpty() && !valid) {
                    Text(
                        text = stringResource(R.string.error_invalid_frame_depth),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Assertive
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (parsed != null) {
                        onIntent(EditorIntent.ConfirmWindowCreation(parsed))
                    }
                },
                enabled = valid
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onIntent(EditorIntent.CancelWindowCreation) }
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun propertySheetTitle(
    selection: Selection,
    modelSnapshot: Map<GeometryId, GeometryElement>
): String = when (selection) {
    Selection.None -> stringResource(R.string.property_sheet_title_default)
    is Selection.Vertex -> stringResource(R.string.vertex_title)
    is Selection.Wall -> stringResource(R.string.wall_title)
    is Selection.Opening -> when (
        (modelSnapshot[selection.id] as? WallOpeningElement)?.type
    ) {
        OpeningType.DOOR -> stringResource(R.string.opening_door)
        OpeningType.WINDOW -> stringResource(R.string.opening_window)
        OpeningType.PASSAGE -> stringResource(R.string.opening_passage)
        null -> stringResource(R.string.property_sheet_title_default)
    }
    is Selection.Room -> stringResource(R.string.room_title)
    is Selection.Circle -> stringResource(R.string.circle_title)
    is Selection.Segment -> stringResource(R.string.segment_title)
    is Selection.Rectangle -> stringResource(R.string.rectangle_title)
    is Selection.Dimension -> stringResource(R.string.dimension_title)
    is Selection.Multiple -> pluralStringResource(
        R.plurals.selection_multiple,
        selection.ids.size,
        selection.ids.size
    )
}

/**
 * Bottom sheet no modal del panel de propiedades.
 *
 * Solo tiene dos estados (Principal y Completo), se cambia con el control
 * segmentado o deslizando el asa, y vive en la columna del layout para no
 * solaparse con HUD, borradores, mensajes ni el teclado. El contenido se
 * desplaza verticalmente cuando no cabe y el alto total queda acotado por
 * [maxHeight] para conservar un lienzo utilizable.
 */
@Composable
private fun PropertiesSheetPanel(
    state: EditorUiState,
    maxHeight: Dp,
    onIntent: (EditorIntent) -> Unit,
    onRequestDelete: () -> Unit
) {
    val selection = state.selection
    var sheetState by remember(selection) {
        mutableStateOf(PropertySheetState.PRINCIPAL)
    }
    val title = propertySheetTitle(selection, state.planSnapshot)
    val handleDescription = stringResource(R.string.property_sheet_handle_description)
    val dragThresholdPx = with(LocalDensity.current) {
        EditorPropertySheetPolicy.DRAG_SWITCH_THRESHOLD_DP.dp.toPx()
    }
    val contentScrollState = rememberScrollState()
    LaunchedEffect(sheetState) {
        contentScrollState.scrollTo(0)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .background(
                MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                    .pointerInput(sheetState) {
                        var totalDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                totalDrag += dragAmount
                                change.consume()
                            },
                            onDragEnd = {
                                val next = EditorPropertySheetPolicy.stateAfterVerticalDrag(
                                    current = sheetState,
                                    totalDragPx = totalDrag,
                                    thresholdPx = dragThresholdPx
                                )
                                if (next != sheetState) {
                                    sheetState = next
                                }
                            },
                            onDragCancel = { totalDrag = 0f }
                        )
                    }
                    .semantics(mergeDescendants = true) {
                        contentDescription = handleDescription
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .width(32.dp)
                        .height(4.dp)
                        .background(
                            MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(2.dp)
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PropertySheetStateControl(
                sheetState = sheetState,
                onStateChange = { next -> sheetState = next }
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(contentScrollState)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (selection) {
                is Selection.Vertex -> VertexPanel(
                    vertexId = selection.id,
                    modelSnapshot = state.planSnapshot,
                    onIntent = onIntent
                )
                is Selection.Wall -> WallPanel(
                    wallId = selection.id,
                    modelSnapshot = state.planSnapshot,
                    sheetState = sheetState,
                    onIntent = onIntent
                )
                is Selection.Opening -> OpeningPanel(
                    openingId = selection.id,
                    modelSnapshot = state.planSnapshot,
                    sheetState = sheetState,
                    onIntent = onIntent
                )
                is Selection.Room -> RoomPanel(
                    roomId = selection.id,
                    modelSnapshot = state.planSnapshot,
                    sheetState = sheetState,
                    onIntent = onIntent
                )
                is Selection.Circle -> CirclePanel(
                    circleId = selection.id,
                    modelSnapshot = state.planSnapshot,
                    sheetState = sheetState,
                    onIntent = onIntent
                )
                is Selection.Segment -> SegmentPanel(
                    segmentId = selection.id,
                    modelSnapshot = state.planSnapshot
                )
                is Selection.Rectangle -> RectanglePanel(
                    rectangleId = selection.id,
                    modelSnapshot = state.planSnapshot,
                    sheetState = sheetState,
                    onIntent = onIntent
                )
                is Selection.Dimension -> DimensionPanel(
                    dimensionId = selection.id,
                    modelSnapshot = state.planSnapshot,
                    sheetState = sheetState,
                    onIntent = onIntent
                )
                is Selection.Multiple -> Text(
                    text = stringResource(R.string.selection_multiple_hint),
                    fontSize = 12.sp
                )
                Selection.None -> Unit
            }
            if (sheetState == PropertySheetState.COMPLETO &&
                selection != Selection.None &&
                selection !is Selection.Multiple
            ) {
                ElementStylePropertiesSection(
                    selection = selection,
                    state = state,
                    onIntent = onIntent
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRequestDelete,
                enabled = selection !is Selection.Multiple,
                modifier = Modifier.heightIn(
                    min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp
                )
            ) {
                Text(stringResource(R.string.action_delete))
            }
        }
    }
}

private fun selectionElementId(selection: Selection): GeometryId? = when (selection) {
    Selection.None -> null
    is Selection.Vertex -> selection.id
    is Selection.Wall -> selection.id
    is Selection.Opening -> selection.id
    is Selection.Room -> selection.id
    is Selection.Circle -> selection.id
    is Selection.Segment -> selection.id
    is Selection.Rectangle -> selection.id
    is Selection.Dimension -> selection.id
    is Selection.Multiple -> null
}

@Composable
private fun ElementStylePropertiesSection(
    selection: Selection,
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    val elementId = selectionElementId(selection) ?: return
    val element = state.planSnapshot[elementId] ?: return
    val fields = EditorPropertySheetPolicy.fieldsFor(
        selection,
        PropertySheetState.COMPLETO
    )
    if (PropertyField.LAYER !in fields &&
        PropertyField.ELEMENT_VISIBILITY !in fields &&
        PropertyField.MATERIAL !in fields
    ) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.property_layer_section),
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
        if (PropertyField.LAYER in fields) {
            var expanded by remember(elementId) { mutableStateOf(false) }
            val currentLayer = state.layers.firstOrNull { it.id == element.layerId }
            val currentLabel = currentLayer?.name
                ?: stringResource(R.string.field_no_layer)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.field_layer),
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    OutlinedButton(
                        onClick = { expanded = true },
                        modifier = Modifier.heightIn(
                            min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp
                        )
                    ) {
                        Text(currentLabel, fontSize = 10.sp, maxLines = 1)
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.field_no_layer)) },
                            onClick = {
                                expanded = false
                                onIntent(EditorIntent.SetElementLayer(elementId, null))
                            }
                        )
                        state.layers.forEach { layer ->
                            DropdownMenuItem(
                                text = { Text(layer.name) },
                                onClick = {
                                    expanded = false
                                    onIntent(
                                        EditorIntent.SetElementLayer(elementId, layer.id)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
        if (PropertyField.ELEMENT_VISIBILITY in fields) {
            val visibleLabel = stringResource(R.string.field_element_visible)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                    .clickable(role = Role.Checkbox) {
                        onIntent(
                            EditorIntent.SetElementVisibility(elementId, !element.visible)
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = visibleLabel,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.Checkbox(
                    checked = element.visible,
                    onCheckedChange = null
                )
            }
        }
        if (PropertyField.MATERIAL in fields) {
            var expanded by remember(elementId) { mutableStateOf(false) }
            val currentMaterialId = when (element) {
                is WallElement -> element.materialId
                is WallOpeningElement -> element.materialId
                else -> null
            }
            val currentLabel = state.materials
                .firstOrNull { it.id == currentMaterialId }?.name
                ?: stringResource(R.string.field_no_material)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.field_material),
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    OutlinedButton(
                        onClick = { expanded = true },
                        modifier = Modifier.heightIn(
                            min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp
                        )
                    ) {
                        Text(currentLabel, fontSize = 10.sp, maxLines = 1)
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.field_no_material)) },
                            onClick = {
                                expanded = false
                                onIntent(
                                    EditorIntent.SetElementMaterial(elementId, null)
                                )
                            }
                        )
                        state.materials.forEach { material ->
                            DropdownMenuItem(
                                text = {
                                    Text("${material.name} (${material.category})")
                                },
                                onClick = {
                                    expanded = false
                                    onIntent(
                                        EditorIntent.SetElementMaterial(
                                            elementId,
                                            material.id
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PropertySheetStateControl(
    sheetState: PropertySheetState,
    onStateChange: (PropertySheetState) -> Unit
) {
    Row(
        modifier = Modifier.padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PropertySheetStateOption(
            label = stringResource(R.string.property_sheet_principal),
            description = stringResource(R.string.property_sheet_show_principal),
            selected = sheetState == PropertySheetState.PRINCIPAL,
            onClick = { onStateChange(PropertySheetState.PRINCIPAL) }
        )
        PropertySheetStateOption(
            label = stringResource(R.string.property_sheet_complete),
            description = stringResource(R.string.property_sheet_show_complete),
            selected = sheetState == PropertySheetState.COMPLETO,
            onClick = { onStateChange(PropertySheetState.COMPLETO) }
        )
    }
}

@Composable
private fun PropertySheetStateOption(
    label: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
            .widthIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    Color.Transparent
                },
                RoundedCornerShape(8.dp)
            )
            .semantics(mergeDescendants = true) {
                contentDescription = description
                this.selected = selected
            }
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun DimensionToolPanel(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    val hasGenerated = state.planSnapshot.values
        .filterIsInstance<DimensionElement>()
        .any { it.generated }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.dimension_tool_title), fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.width(6.dp))
        Button(
            onClick = { onIntent(EditorIntent.PreviewExteriorDimensions(false)) }
        ) {
            Text(stringResource(R.string.dimension_exterior_button))
        }
        if (hasGenerated) {
            Spacer(modifier = Modifier.width(4.dp))
            OutlinedButton(
                onClick = { onIntent(EditorIntent.PreviewExteriorDimensions(true)) }
            ) {
                Text(stringResource(R.string.action_regenerate))
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (state.dimensionAnchorA == null) {
                stringResource(R.string.dimension_exterior_hint)
            } else {
                stringResource(R.string.dimension_second_anchor_hint)
            },
            fontSize = 11.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TransformToolPanel(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    val ids = remember(state.selection) { state.selection.selectedIds().toSet() }
    val center = remember(ids, state.planRevision) {
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        var found = false
        for (element in state.planSnapshot.values) {
            if (element.id !in ids) continue
            val box = if (element is DimensionElement) {
                DimensionResolver.bounds(element, state.planSnapshot) ?: continue
            } else {
                element.bounds()
            }
            minX = minOf(minX, box.min.x)
            minY = minOf(minY, box.min.y)
            maxX = maxOf(maxX, box.max.x)
            maxY = maxOf(maxY, box.max.y)
            found = true
        }
        if (found) Point2D((minX + maxX) / 2.0, (minY + maxY) / 2.0) else Point2D(0.0, 0.0)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when (state.mode) {
            EditorMode.TRANSFORM_MOVE,
            EditorMode.TRANSFORM_COPY -> {
                var dx by remember(state.mode, state.selection) { mutableStateOf("0") }
                var dy by remember(state.mode, state.selection) { mutableStateOf("0") }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = dx,
                        onValueChange = { dx = it },
                        label = { Text(stringResource(R.string.field_delta_x_mm), fontSize = 10.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    OutlinedTextField(
                        value = dy,
                        onValueChange = { dy = it },
                        label = { Text(stringResource(R.string.field_delta_y_mm), fontSize = 10.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = {
                            val x = DecimalInput.parse(dx)
                            val y = DecimalInput.parse(dy)
                            if (x == null || y == null) {
                                onIntent(
                                    EditorIntent.ReportError(
                                        EditorMessage(R.string.error_invalid_position_value)
                                    )
                                )
                            } else if (state.mode == EditorMode.TRANSFORM_MOVE) {
                                onIntent(EditorIntent.MoveSelection(x, y))
                            } else {
                                onIntent(EditorIntent.CopySelection(x, y))
                            }
                        },
                        modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
            EditorMode.TRANSFORM_ROTATE -> {
                var pivotX by remember(state.mode, state.selection) {
                    mutableStateOf(formatNumberInput(center.x))
                }
                var pivotY by remember(state.mode, state.selection) {
                    mutableStateOf(formatNumberInput(center.y))
                }
                var angle by remember(state.mode, state.selection) { mutableStateOf("90") }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = pivotX,
                        onValueChange = { pivotX = it },
                        label = { Text(stringResource(R.string.field_pivot_x_mm), fontSize = 10.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    OutlinedTextField(
                        value = pivotY,
                        onValueChange = { pivotY = it },
                        label = { Text(stringResource(R.string.field_pivot_y_mm), fontSize = 10.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    OutlinedTextField(
                        value = angle,
                        onValueChange = { angle = it },
                        label = { Text(stringResource(R.string.field_angle_deg), fontSize = 10.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = {
                            val px = DecimalInput.parse(pivotX)
                            val py = DecimalInput.parse(pivotY)
                            val a = DecimalInput.parse(angle)
                            when {
                                px == null || py == null -> onIntent(
                                    EditorIntent.ReportError(
                                        EditorMessage(R.string.error_invalid_position_value)
                                    )
                                )
                                a == null -> onIntent(
                                    EditorIntent.ReportError(
                                        EditorMessage(R.string.error_invalid_angle_value)
                                    )
                                )
                                else -> onIntent(EditorIntent.RotateSelection(px, py, a))
                            }
                        },
                        modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
            EditorMode.TRANSFORM_MIRROR -> {
                var startX by remember(state.mode, state.selection) {
                    mutableStateOf(formatNumberInput(center.x))
                }
                var startY by remember(state.mode, state.selection) {
                    mutableStateOf(formatNumberInput(center.y - 1000.0))
                }
                var endX by remember(state.mode, state.selection) {
                    mutableStateOf(formatNumberInput(center.x))
                }
                var endY by remember(state.mode, state.selection) {
                    mutableStateOf(formatNumberInput(center.y + 1000.0))
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = startX,
                            onValueChange = { startX = it },
                            label = { Text(stringResource(R.string.field_axis_start_x_mm), fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        OutlinedTextField(
                            value = startY,
                            onValueChange = { startY = it },
                            label = { Text(stringResource(R.string.field_axis_start_y_mm), fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = endX,
                            onValueChange = { endX = it },
                            label = { Text(stringResource(R.string.field_axis_end_x_mm), fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        OutlinedTextField(
                            value = endY,
                            onValueChange = { endY = it },
                            label = { Text(stringResource(R.string.field_axis_end_y_mm), fontSize = 10.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Button(
                            onClick = {
                                val sx = DecimalInput.parse(startX)
                                val sy = DecimalInput.parse(startY)
                                val ex = DecimalInput.parse(endX)
                                val ey = DecimalInput.parse(endY)
                                if (sx == null || sy == null || ex == null || ey == null) {
                                    onIntent(
                                        EditorIntent.ReportError(
                                            EditorMessage(R.string.error_invalid_position_value)
                                        )
                                    )
                                } else {
                                    onIntent(EditorIntent.MirrorSelection(sx, sy, ex, ey))
                                }
                            },
                            modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                        ) {
                            Text(stringResource(R.string.action_apply))
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun ModifyToolPanel(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when (state.mode) {
            EditorMode.MODIFY_TRIM -> {
                Text(
                    text = stringResource(
                        if (state.modifyTargetId == null) {
                            R.string.modify_trim_hint_target
                        } else {
                            R.string.modify_trim_hint_cutter
                        }
                    ),
                    fontSize = 12.sp
                )
            }
            EditorMode.MODIFY_EXTEND -> {
                Text(
                    text = stringResource(
                        if (state.modifyTargetId == null) {
                            R.string.modify_extend_hint_target
                        } else {
                            R.string.modify_extend_hint_cutter
                        }
                    ),
                    fontSize = 12.sp
                )
            }
            EditorMode.MODIFY_OFFSET -> {
                val targetId = state.modifyTargetId
                if (targetId == null) {
                    Text(
                        text = stringResource(R.string.modify_offset_hint_target),
                        fontSize = 12.sp
                    )
                } else {
                    var distance by remember(targetId) { mutableStateOf("100") }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.modify_offset_hint_distance),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = distance,
                            onValueChange = { distance = it },
                            label = {
                                Text(
                                    stringResource(R.string.field_offset_distance_mm),
                                    fontSize = 10.sp
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.width(150.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Button(
                            onClick = {
                                val parsed = DecimalInput.parse(distance)
                                if (parsed == null) {
                                    onIntent(
                                        EditorIntent.ReportError(
                                            EditorMessage(R.string.error_invalid_length_value)
                                        )
                                    )
                                } else {
                                    onIntent(EditorIntent.OffsetElement(targetId, parsed))
                                }
                            },
                            modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                        ) {
                            Text(stringResource(R.string.action_apply))
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun ExteriorDimensionPreviewPanel(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (state.dimensionExteriorPreviewReplaceGenerated) {
                stringResource(
                    R.string.dimension_exterior_preview_replace,
                    state.dimensionExteriorPreview.size
                )
            } else {
                stringResource(
                    R.string.dimension_exterior_preview,
                    state.dimensionExteriorPreview.size
                )
            },
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(6.dp))
        Button(onClick = { onIntent(EditorIntent.ConfirmExteriorDimensions) }) {
            Text(stringResource(R.string.action_confirm))
        }
        Spacer(modifier = Modifier.width(4.dp))
        OutlinedButton(
            onClick = { onIntent(EditorIntent.CancelExteriorDimensionsPreview) }
        ) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}

@Composable
private fun DimensionPanel(
    dimensionId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    sheetState: PropertySheetState,
    onIntent: (EditorIntent) -> Unit
) {
    val dimension = modelSnapshot[dimensionId] as? DimensionElement ?: return
    val resolution = DimensionResolver.resolveDimension(dimension, modelSnapshot)
    var offsetText by remember(dimensionId, dimension.offsetMm) {
        mutableStateOf(formatNumberInput(dimension.offsetMm))
    }
    var tierText by remember(dimensionId, dimension.tier) {
        mutableStateOf(dimension.tier.toString())
    }
    val fields = EditorPropertySheetPolicy.fieldsFor(
        Selection.Dimension(dimensionId),
        sheetState
    )
    val ok = resolution.status == DimensionResolutionStatus.OK
    val valueLabel = if (ok) {
        stringResource(R.string.label_mm_decimal, resolution.valueMm ?: 0.0)
    } else {
        resolution.reason?.let {
            stringResource(R.string.dimension_orphan_with_reason, it)
        } ?: stringResource(R.string.dimension_orphan)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        if (PropertyField.DIMENSION_VALUE in fields) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = valueLabel,
                    color = if (ok) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
                if (dimension.generated) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.dimension_automatic), fontSize = 11.sp)
                }
            }
        }
        if (!ok) {
            Text(
                text = stringResource(R.string.dimension_invalid_help),
                color = MaterialTheme.colorScheme.error,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        if (PropertyField.DIMENSION_OFFSET in fields) {
            NumericPropertyField(
                stringResource(R.string.field_offset_mm),
                offsetText,
                { offsetText = it }
            ) {
                val value = DecimalInput.parse(offsetText)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_offset)))
                } else {
                    onIntent(EditorIntent.SetDimensionOffset(value))
                }
            }
        }
        if (PropertyField.DIMENSION_TIER in fields) {
            NumericPropertyField(
                stringResource(R.string.field_tier),
                tierText,
                { tierText = it },
                keyboardType = KeyboardType.Number
            ) {
                val tier = tierText.trim().toIntOrNull()
                if (tier == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_tier)))
                } else {
                    onIntent(EditorIntent.SetDimensionTier(tier))
                }
            }
        }
        if (PropertyField.DIMENSION_FLIP_SIDE in fields) {
            OutlinedButton(
                onClick = { onIntent(EditorIntent.FlipDimensionSide) },
                modifier = Modifier.heightIn(
                    min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp
                )
            ) {
                Text(stringResource(R.string.dimension_flip_side))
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
                EditorMode.RECTANGLE -> stringResource(R.string.draft_title_wall_rectangle)
                EditorMode.GEOMETRY_RECTANGLE -> stringResource(R.string.draft_title_geometry_rectangle)
                EditorMode.LINE -> stringResource(R.string.draft_title_line)
                EditorMode.CIRCLE -> stringResource(R.string.draft_title_circle)
                else -> stringResource(R.string.draft_title_default)
            }
            Text(title, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.weight(1f))

            if (state.mode == EditorMode.LINE) {
                OutlinedTextField(
                    value = state.draftLengthText,
                    onValueChange = { onIntent(EditorIntent.SetDraftLengthText(it)) },
                    label = { Text(stringResource(R.string.field_length_mm)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(120.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedTextField(
                    value = state.draftAngleText,
                    onValueChange = { onIntent(EditorIntent.SetDraftAngleText(it)) },
                    label = { Text(stringResource(R.string.field_angle_deg)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.width(96.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = { onIntent(EditorIntent.ConfirmDraft) }) {
                Text(stringResource(R.string.action_create))
            }
            Spacer(modifier = Modifier.width(6.dp))
            OutlinedButton(onClick = { onIntent(EditorIntent.CancelDraft) }) {
                Text(stringResource(R.string.action_cancel))
            }
            Spacer(modifier = Modifier.width(10.dp))
            val draftCurrent = state.draftCurrent
            val draftStart = state.wallChainStart
            val draftLabel = if (draftCurrent != null && draftStart != null) {
                val length = draftStart.distanceTo(draftCurrent)
                val angle = Math.toDegrees(
                    kotlin.math.atan2(
                        draftCurrent.y - draftStart.y,
                        draftCurrent.x - draftStart.x
                    )
                )
                stringResource(R.string.draft_readout, length, angle)
            } else {
                null
            }
            if (draftLabel != null) {
                Text(
                    text = draftLabel,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatNumberInput(value: Double): String {
    if (!value.isFinite()) return ""
    val locale = Locale.getDefault()
    val decimalSeparator = java.text.DecimalFormatSymbols.getInstance(locale)
        .decimalSeparator
    val text = String.format(locale, "%.4f", value)
        .trimEnd('0')
        .trimEnd(decimalSeparator)
    return if (text == "-0") "0" else text
}

@Composable
private fun NumericPropertyField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    onApply: () -> Unit
) {
    val applyDescription = stringResource(R.string.property_apply_description, label)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label, fontSize = 10.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        TextButton(
            onClick = onApply,
            modifier = Modifier
                .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                .semantics { contentDescription = applyDescription }
        ) {
            Text(stringResource(R.string.action_apply), fontSize = 10.sp)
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
    var x by remember(vertexId, vertex.position.x) {
        mutableStateOf(formatNumberInput(vertex.position.x))
    }
    var y by remember(vertexId, vertex.position.y) {
        mutableStateOf(formatNumberInput(vertex.position.y))
    }
    val apply = {
        val px = DecimalInput.parse(x)
        val py = DecimalInput.parse(y)
        if (px == null || py == null) {
            onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_coordinates)))
        } else {
            onIntent(EditorIntent.MoveSelectedVertex(px, py))
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        NumericPropertyField(stringResource(R.string.field_x_mm), x, { x = it }, onApply = apply)
        NumericPropertyField(stringResource(R.string.field_y_mm), y, { y = it }, onApply = apply)
    }
}

@Composable
private fun WallPanel(
    wallId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    sheetState: PropertySheetState,
    onIntent: (EditorIntent) -> Unit
) {
    val wall = modelSnapshot[wallId] as? WallElement ?: return
    var length by remember(wallId, wall.lengthMm) {
        mutableStateOf(formatNumberInput(wall.lengthMm))
    }
    var thickness by remember(wallId, wall.thicknessMm) {
        mutableStateOf(formatNumberInput(wall.thicknessMm))
    }
    var height by remember(wallId, wall.heightMm) {
        mutableStateOf(formatNumberInput(wall.heightMm))
    }
    val currentAngle = remember(wallId, wall.axis) {
        Math.toDegrees(
            atan2(
                wall.axis.end.y - wall.axis.start.y,
                wall.axis.end.x - wall.axis.start.x
            )
        )
    }
    var angle by remember(wallId, currentAngle) {
        mutableStateOf(formatNumberInput(currentAngle))
    }
    var startX by remember(wallId, wall.axis.start.x) {
        mutableStateOf(formatNumberInput(wall.axis.start.x))
    }
    var startY by remember(wallId, wall.axis.start.y) {
        mutableStateOf(formatNumberInput(wall.axis.start.y))
    }
    var splitOffset by remember(wallId, wall.lengthMm) {
        mutableStateOf(formatNumberInput(wall.lengthMm / 2.0))
    }
    val fields = EditorPropertySheetPolicy.fieldsFor(
        Selection.Wall(wallId),
        sheetState
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        if (PropertyField.WALL_LENGTH in fields) {
            NumericPropertyField(
                stringResource(R.string.field_length_mm),
                length,
                { length = it }
            ) {
                val value = DecimalInput.parse(length)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_length)))
                } else {
                    onIntent(EditorIntent.SetWallLength(value))
                }
            }
        }
        if (PropertyField.WALL_THICKNESS in fields) {
            NumericPropertyField(
                stringResource(R.string.field_thickness_mm),
                thickness,
                { thickness = it }
            ) {
                val value = DecimalInput.parse(thickness)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_thickness)))
                } else {
                    onIntent(EditorIntent.ApplyThickness(value))
                }
            }
        }
        if (PropertyField.WALL_HEIGHT in fields) {
            NumericPropertyField(
                stringResource(R.string.field_height_mm),
                height,
                { height = it }
            ) {
                val value = DecimalInput.parse(height)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_height)))
                } else {
                    onIntent(EditorIntent.SetWallHeight(value))
                }
            }
        }
        if (PropertyField.WALL_ANGLE in fields) {
            NumericPropertyField(
                stringResource(R.string.field_angle_deg),
                angle,
                { angle = it }
            ) {
                val value = DecimalInput.parse(angle)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_angle)))
                } else {
                    onIntent(EditorIntent.SetWallAngle(value))
                }
            }
        }
        if (PropertyField.WALL_START_POSITION in fields) {
            NumericPropertyField(
                stringResource(R.string.field_start_x_mm),
                startX,
                { startX = it }
            ) {
                val px = DecimalInput.parse(startX)
                val py = DecimalInput.parse(startY)
                if (px == null || py == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_position)))
                } else {
                    onIntent(EditorIntent.SetWallPosition(px, py))
                }
            }
            NumericPropertyField(
                stringResource(R.string.field_start_y_mm),
                startY,
                { startY = it }
            ) {
                val px = DecimalInput.parse(startX)
                val py = DecimalInput.parse(startY)
                if (px == null || py == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_position)))
                } else {
                    onIntent(EditorIntent.SetWallPosition(px, py))
                }
            }
        }
        if (PropertyField.WALL_SPLIT in fields) {
            NumericPropertyField(
                stringResource(R.string.field_split_at_mm),
                splitOffset,
                { splitOffset = it }
            ) {
                val value = DecimalInput.parse(splitOffset)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_position)))
                } else {
                    onIntent(EditorIntent.SplitWall(value))
                }
            }
        }
        if (PropertyField.WALL_REVERSE in fields) {
            OutlinedButton(
                onClick = { onIntent(EditorIntent.ReverseWall) },
                modifier = Modifier.heightIn(
                    min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp
                )
            ) {
                Text(stringResource(R.string.wall_reverse_axis))
            }
        }
    }
}

@Composable
private fun OpeningPanel(
    openingId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    sheetState: PropertySheetState,
    onIntent: (EditorIntent) -> Unit
) {
    val opening = modelSnapshot[openingId] as? WallOpeningElement ?: return
    var width by remember(openingId, opening.widthMm) {
        mutableStateOf(formatNumberInput(opening.widthMm))
    }
    var height by remember(openingId, opening.heightMm) {
        mutableStateOf(formatNumberInput(opening.heightMm))
    }
    var offset by remember(openingId, opening.offsetFromStartMm) {
        mutableStateOf(formatNumberInput(opening.offsetFromStartMm))
    }
    var frameDepth by remember(openingId, opening.frameDepthMm) {
        mutableStateOf(opening.frameDepthMm?.let { formatNumberInput(it) } ?: "")
    }
    val fields = EditorPropertySheetPolicy.fieldsFor(
        Selection.Opening(openingId),
        sheetState
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        if (PropertyField.OPENING_WIDTH in fields) {
            NumericPropertyField(
                stringResource(R.string.field_width_mm),
                width,
                { width = it }
            ) {
                val value = DecimalInput.parse(width)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_width)))
                } else {
                    onIntent(EditorIntent.ApplyOpeningWidth(value))
                }
            }
        }
        if (PropertyField.OPENING_HEIGHT in fields) {
            NumericPropertyField(
                stringResource(R.string.field_height_mm),
                height,
                { height = it }
            ) {
                val value = DecimalInput.parse(height)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_height)))
                } else {
                    onIntent(EditorIntent.ApplyOpeningHeight(value))
                }
            }
        }
        if (PropertyField.OPENING_OFFSET in fields) {
            NumericPropertyField(
                stringResource(R.string.field_position_mm),
                offset,
                { offset = it }
            ) {
                val value = DecimalInput.parse(offset)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_position)))
                } else {
                    onIntent(EditorIntent.SetOpeningOffset(value))
                }
            }
        }
        val doorConfig = opening.doorConfig
        if (opening.type == OpeningType.DOOR && doorConfig != null) {
            if (PropertyField.OPENING_DOOR_HINGE in fields) {
                OpeningChoiceGroup(
                    label = stringResource(R.string.field_door_hinge),
                    options = listOf(
                        OpeningChoiceOption(
                            label = stringResource(R.string.door_hinge_start),
                            description = stringResource(R.string.door_hinge_start_description),
                            selected = doorConfig.hinge == DoorHinge.START,
                            onClick = {
                                onIntent(EditorIntent.SetOpeningDoorHinge(DoorHinge.START))
                            }
                        ),
                        OpeningChoiceOption(
                            label = stringResource(R.string.door_hinge_end),
                            description = stringResource(R.string.door_hinge_end_description),
                            selected = doorConfig.hinge == DoorHinge.END,
                            onClick = {
                                onIntent(EditorIntent.SetOpeningDoorHinge(DoorHinge.END))
                            }
                        )
                    )
                )
            }
            if (PropertyField.OPENING_DOOR_SWING in fields) {
                OpeningChoiceGroup(
                    label = stringResource(R.string.field_door_swing),
                    options = listOf(
                        OpeningChoiceOption(
                            label = stringResource(R.string.door_swing_left),
                            description = stringResource(R.string.door_swing_left_description),
                            selected = doorConfig.swing == DoorSwing.LEFT,
                            onClick = {
                                onIntent(EditorIntent.SetOpeningDoorSwing(DoorSwing.LEFT))
                            }
                        ),
                        OpeningChoiceOption(
                            label = stringResource(R.string.door_swing_right),
                            description = stringResource(R.string.door_swing_right_description),
                            selected = doorConfig.swing == DoorSwing.RIGHT,
                            onClick = {
                                onIntent(EditorIntent.SetOpeningDoorSwing(DoorSwing.RIGHT))
                            }
                        )
                    )
                )
            }
        }
        if (PropertyField.OPENING_FRAME_DEPTH in fields &&
            opening.type == OpeningType.WINDOW
        ) {
            NumericPropertyField(
                stringResource(R.string.field_frame_depth_mm),
                frameDepth,
                { frameDepth = it }
            ) {
                val value = DecimalInput.parse(frameDepth)
                if (value == null || value <= 0.0) {
                    onIntent(
                        EditorIntent.ReportError(
                            EditorMessage(R.string.error_invalid_frame_depth)
                        )
                    )
                } else {
                    onIntent(EditorIntent.SetOpeningFrameDepth(value))
                }
            }
        }
        if (PropertyField.OPENING_FLIP_FACE in fields) {
            OutlinedButton(
                onClick = { onIntent(EditorIntent.FlipOpeningFace) },
                modifier = Modifier.heightIn(
                    min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp
                )
            ) {
                Text(stringResource(R.string.opening_flip_face))
            }
        }
    }
}

private data class OpeningChoiceOption(
    val label: String,
    val description: String,
    val selected: Boolean,
    val onClick: () -> Unit
)

/**
 * F6.5.1.2: grupo exclusivo accesible de opciones para parámetros de puerta
 * (bisagra/giro). Cada opción es un objetivo táctil de 48 dp con rol
 * RadioButton y estado seleccionado.
 */
@Composable
private fun OpeningChoiceGroup(
    label: String,
    options: List<OpeningChoiceOption>
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (option in options) {
                Box(
                    modifier = Modifier
                        .heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                        .widthIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (option.selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            },
                            RoundedCornerShape(8.dp)
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription = option.description
                            selected = option.selected
                        }
                        .selectable(
                            selected = option.selected,
                            role = Role.RadioButton,
                            onClick = option.onClick
                        )
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        fontSize = 11.sp,
                        fontWeight = if (option.selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (option.selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomPanel(
    roomId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    sheetState: PropertySheetState,
    onIntent: (EditorIntent) -> Unit
) {
    val room = modelSnapshot[roomId] as? RoomElement ?: return
    var number by remember(roomId, room.number) { mutableStateOf(room.number) }
    var name by remember(roomId, room.name) { mutableStateOf(room.name) }
    val fields = EditorPropertySheetPolicy.fieldsFor(
        Selection.Room(roomId),
        sheetState
    )
    val save = {
        onIntent(EditorIntent.UpdateRoom(room.id, number, name))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (PropertyField.ROOM_NUMBER in fields) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text(stringResource(R.string.field_number)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (PropertyField.ROOM_NAME in fields) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_name)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = save,
                    modifier = Modifier.heightIn(
                        min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp
                    )
                ) {
                    Text(stringResource(R.string.action_save), fontSize = 10.sp)
                }
            }
        }
        if (PropertyField.ROOM_METRICS in fields) {
            Text(
                text = stringResource(
                    R.string.room_metrics,
                    room.areaM2(),
                    room.perimeterM()
                ),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RoomCreationPanel(
    state: EditorUiState,
    onIntent: (EditorIntent) -> Unit
) {
    val preview = state.roomCreationPreview ?: return
    var number by remember(preview) { mutableStateOf("") }
    var name by remember(preview) { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(
                R.string.room_creation_metrics,
                preview.areaM2(),
                preview.perimeterM()
            ),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = number,
                onValueChange = { number = it },
                label = { Text(stringResource(R.string.field_optional_number)) },
                singleLine = true,
                modifier = Modifier.width(130.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.field_optional_name)) },
                singleLine = true,
                modifier = Modifier.width(160.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Button(onClick = {
                onIntent(EditorIntent.ConfirmRoomCreation(number, name))
            }) {
                Text(stringResource(R.string.action_confirm))
            }
            Spacer(modifier = Modifier.width(4.dp))
            OutlinedButton(onClick = { onIntent(EditorIntent.CancelRoomCreation) }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    }
}

@Composable
private fun ListingOverlay(
    listings: List<RoomListing>,
    onIntent: (EditorIntent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                RoundedCornerShape(12.dp)
            )
            .padding(8.dp)
    ) {
        RoomsListPanel(
            listings = listings,
            onIntent = onIntent,
            onClose = onClose
        )
    }
}

@Composable
private fun RoomsListPanel(
    listings: List<RoomListing>,
    onIntent: (EditorIntent) -> Unit,
    onClose: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.rooms_list_title),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (onClose != null) {
                TextButton(
                    onClick = onClose,
                    modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                ) {
                    Text(stringResource(R.string.action_close))
                }
            }
        }
        if (listings.isEmpty()) {
            Text(
                text = stringResource(R.string.rooms_list_empty),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        for (listing in listings) {
            key(listing.roomId.value) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var number by remember(listing.roomId, listing.number) {
                        mutableStateOf(listing.number)
                    }
                    var name by remember(listing.roomId, listing.name) {
                        mutableStateOf(listing.name)
                    }
                    OutlinedTextField(
                        value = number,
                        onValueChange = { number = it },
                        label = { Text(stringResource(R.string.field_number)) },
                        singleLine = true,
                        modifier = Modifier.width(90.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.field_name)) },
                        singleLine = true,
                        modifier = Modifier.width(150.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(onClick = {
                        onIntent(EditorIntent.UpdateRoom(listing.roomId, number, name))
                    }) {
                        Text(stringResource(R.string.action_save))
                    }
                    Text(
                        text = stringResource(R.string.area_m2, listing.areaM2),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CirclePanel(
    circleId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    sheetState: PropertySheetState,
    onIntent: (EditorIntent) -> Unit
) {
    val circle = modelSnapshot[circleId] as? CircleElement ?: return
    var radius by remember(circleId, circle.radiusMm) {
        mutableStateOf(formatNumberInput(circle.radiusMm))
    }
    var centerX by remember(circleId, circle.center.x) {
        mutableStateOf(formatNumberInput(circle.center.x))
    }
    var centerY by remember(circleId, circle.center.y) {
        mutableStateOf(formatNumberInput(circle.center.y))
    }
    val applyCenter = {
        val px = DecimalInput.parse(centerX)
        val py = DecimalInput.parse(centerY)
        if (px == null || py == null) {
            onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_position)))
        } else {
            onIntent(EditorIntent.SetCircleCenter(px, py))
        }
    }
    val fields = EditorPropertySheetPolicy.fieldsFor(
        Selection.Circle(circleId),
        sheetState
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        if (PropertyField.CIRCLE_RADIUS in fields) {
            NumericPropertyField(
                stringResource(R.string.field_radius_mm),
                radius,
                { radius = it }
            ) {
                val value = DecimalInput.parse(radius)
                if (value == null) {
                    onIntent(EditorIntent.ReportError(EditorMessage(R.string.error_invalid_radius)))
                } else {
                    onIntent(EditorIntent.SetCircleRadius(value))
                }
            }
        }
        if (PropertyField.CIRCLE_CENTER in fields) {
            NumericPropertyField(
                stringResource(R.string.field_center_x_mm),
                centerX,
                { centerX = it },
                onApply = applyCenter
            )
            NumericPropertyField(
                stringResource(R.string.field_center_y_mm),
                centerY,
                { centerY = it },
                onApply = applyCenter
            )
        }
        if (PropertyField.CIRCLE_FILL in fields) {
            FillPropertyControl(
                current = circle.fill,
                onFillChange = { onIntent(EditorIntent.SetCircleFill(it)) }
            )
        }
    }
}

@Composable
private fun SegmentPanel(
    segmentId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>
) {
    val segment = modelSnapshot[segmentId] as? SegmentElement ?: return
    Text(
        text = stringResource(R.string.segment_length, segment.segment.length),
        fontSize = 12.sp
    )
}

@Composable
private fun RectanglePanel(
    rectangleId: GeometryId,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    sheetState: PropertySheetState,
    onIntent: (EditorIntent) -> Unit
) {
    val rectangle = modelSnapshot[rectangleId] as? RectangleElement ?: return
    val fields = EditorPropertySheetPolicy.fieldsFor(
        Selection.Rectangle(rectangleId),
        sheetState
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        if (PropertyField.RECTANGLE_METRICS in fields) {
            Text(
                text = stringResource(
                    R.string.rectangle_metrics,
                    rectangle.widthMm,
                    rectangle.heightMm,
                    rectangle.areaMm2() / 1_000_000.0
                ),
                fontSize = 12.sp
            )
        }
        if (PropertyField.RECTANGLE_FILL in fields) {
            FillPropertyControl(
                current = rectangle.fill,
                onFillChange = { onIntent(EditorIntent.SetRectangleFill(it)) }
            )
        }
    }
}

private data class FillPreset(
    val label: EditorMessage,
    val colorArgb: Long
)

private val fillPresets = listOf(
    FillPreset(EditorMessage(R.string.fill_preset_brown), 0x66795548L),
    FillPreset(EditorMessage(R.string.fill_preset_blue_gray), 0x6678909CL),
    FillPreset(EditorMessage(R.string.fill_preset_green), 0x664CAF50L),
    FillPreset(EditorMessage(R.string.fill_preset_amber), 0x66FF9800L)
)

@Composable
private fun FillPropertyControl(
    current: FillStyle?,
    onFillChange: (FillStyle?) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.fill_title),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(4.dp))
        if (current == null) {
            OutlinedButton(
                onClick = {
                    onFillChange(FillStyle(fillPresets.first().colorArgb))
                },
                modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
            ) {
                Text(stringResource(R.string.action_activate), fontSize = 11.sp)
            }
        } else {
            val customPreset = current.takeIf { fill ->
                fillPresets.none { it.colorArgb == fill.colorArgb }
            }?.let { fill ->
                FillPreset(EditorMessage(R.string.fill_preset_custom), fill.colorArgb)
            }
            val visiblePresets = if (customPreset != null) {
                listOf(customPreset) + fillPresets
            } else {
                fillPresets
            }
            for (preset in visiblePresets) {
                val selected = current.colorArgb == preset.colorArgb
                val presetLabel = editorMessageText(preset.label)
                val presetDescription = stringResource(
                    R.string.fill_content_description,
                    presetLabel
                )
                Box(
                    modifier = Modifier
                        .size(EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            },
                            CircleShape
                        )
                        .semantics {
                            contentDescription = presetDescription
                        }
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onFillChange(FillStyle(preset.colorArgb)) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(preset.colorArgb), CircleShape)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape
                            )
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            OutlinedButton(
                onClick = { onFillChange(null) },
                modifier = Modifier.heightIn(min = EditorAccessibility.MIN_TOUCH_TARGET_DP.dp)
            ) {
                Text(stringResource(R.string.action_remove), fontSize = 11.sp)
            }
        }
    }
}

// ============================================
// Funciones de dibujo
// ============================================

private fun layerStrokeWidthFactor(style: com.personal.laserplan.geometry.ElementStyle): Float {
    val width = style.lineWidthMm ?: return 1f
    return (width / LayerElement.DEFAULT_LINE_WIDTH_MM).toFloat().coerceIn(0.25f, 8f)
}

private fun drawGeometricPrimitives(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    layers: Map<LayerId, LayerElement>
) {
    for (element in modelSnapshot.values) {
        val style = ElementStylePolicy.resolve(element, layers, emptyMap())
        when (element) {
            is SegmentElement -> {
                val start = viewport.worldToScreen(element.segment.start)
                val end = viewport.worldToScreen(element.segment.end)
                canvas.drawLine(
                    start = Offset(start.x.toFloat(), start.y.toFloat()),
                    end = Offset(end.x.toFloat(), end.y.toFloat()),
                    color = Color(style.colorArgb ?: 0xFF5D4037),
                    strokeWidth = 2.5f * layerStrokeWidthFactor(style)
                )
            }
            is RectangleElement -> {
                val corners = element.corners().map { viewport.worldToScreen(it) }
                val path = Path().apply {
                    moveTo(corners[0].x.toFloat(), corners[0].y.toFloat())
                    lineTo(corners[1].x.toFloat(), corners[1].y.toFloat())
                    lineTo(corners[2].x.toFloat(), corners[2].y.toFloat())
                    lineTo(corners[3].x.toFloat(), corners[3].y.toFloat())
                    close()
                }
                val rectangleStyle = rectangleRenderStyle(element)
                rectangleStyle.fillColorArgb?.let { fillArgb ->
                    canvas.drawPath(
                        path = path,
                        color = Color(fillArgb)
                    )
                }
                canvas.drawPath(
                    path = path,
                    color = Color(style.colorArgb ?: rectangleStyle.strokeColorArgb),
                    style = Stroke(
                        width = rectangleStyle.strokeWidthPx * layerStrokeWidthFactor(style)
                    )
                )
            }
            else -> Unit
        }
    }
}

private fun drawLabels(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    measurer: TextMeasurer,
    resolveText: (EditorMessage) -> String,
    roomListingsById: Map<GeometryId, RoomListing> = emptyMap(),
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT
) {
    val labelStyle = GraphicStyleResolver.resolve(
        GraphicsRole.TEXT_LABEL,
        null,
        null,
        GraphicState.NORMAL,
        screenMetrics
    )
    val roomLabelStyle = GraphicStyleResolver.resolve(
        GraphicsRole.TEXT_ROOM_LABEL,
        null,
        null,
        GraphicState.NORMAL,
        screenMetrics
    )
    val style = TextStyle(
        fontSize = (labelStyle.textSp ?: 11.0).sp,
        color = Color(labelStyle.colorArgb)
    )
    val roomStyle = TextStyle(
        fontSize = (roomLabelStyle.textSp ?: 14.0).sp,
        color = Color(roomLabelStyle.colorArgb),
        fontWeight = if (roomLabelStyle.textBold) FontWeight.Bold else FontWeight.Normal
    )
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
                    text = resolveText(
                        EditorMessage(
                            R.string.label_mm_rounded,
                            listOf(element.lengthMm.roundToInt())
                        )
                    ),
                    topLeft = Offset(screen.x.toFloat() + 4f, screen.y.toFloat() - 18f),
                    style = style
                )
            }

            is RoomElement -> {
                if (element.outline.isEmpty() || element.number.isBlank()) continue
                val center = roomListingsById[element.id]?.labelPointMm
                    ?: runCatching { element.labelPointMm() }.getOrNull()
                    ?: continue
                if (!isPointInBounds(center, bounds)) continue
                val text = element.number
                val screen = viewport.worldToScreen(center)
                val layout = measurer.measure(text, roomStyle)
                canvas.drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        screen.x.toFloat() - layout.size.width / 2f,
                        screen.y.toFloat() - layout.size.height / 2f
                    )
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
    gridEnabled: Boolean,
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT
) {
    val lines = EditorGridRenderPolicy.lines(viewport, gridMm, gridEnabled)
    if (lines.verticalX.isEmpty() && lines.horizontalY.isEmpty()) return

    val bounds = viewport.visibleWorldBounds()
    val gridStyle = GraphicStyleResolver.resolve(
        GraphicsRole.GRID,
        null,
        null,
        GraphicState.NORMAL,
        screenMetrics
    )
    val color = Color(gridStyle.colorArgb)
    val strokeWidth = gridStyle.strokePx.toFloat()

    for (px in lines.verticalX) {
        val p1 = viewport.worldToScreen(Point2D(px, bounds.min.y))
        val p2 = viewport.worldToScreen(Point2D(px, bounds.max.y))
        canvas.drawLine(
            start = Offset(p1.x.toFloat(), p1.y.toFloat()),
            end = Offset(p2.x.toFloat(), p2.y.toFloat()),
            color = color,
            strokeWidth = strokeWidth
        )
    }

    for (py in lines.horizontalY) {
        val p1 = viewport.worldToScreen(Point2D(bounds.min.x, py))
        val p2 = viewport.worldToScreen(Point2D(bounds.max.x, py))
        canvas.drawLine(
            start = Offset(p1.x.toFloat(), p1.y.toFloat()),
            end = Offset(p2.x.toFloat(), p2.y.toFloat()),
            color = color,
            strokeWidth = strokeWidth
        )
    }
}

private fun drawRoomCreationPreview(
    canvas: DrawScope,
    viewport: Viewport,
    preview: RoomFaceCandidate?
) {
    if (preview == null || preview.outline.size < 3) return
    val path = Path().apply {
        addPolygonToPath(this, preview.outline, viewport)
    }
    canvas.drawPath(
        path = path,
        color = Color(0x5581C784)
    )
    canvas.drawPath(
        path = path,
        color = Color(0xFF2E7D32),
        style = Stroke(width = 3f)
    )
}

private fun drawRooms(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    layers: Map<LayerId, LayerElement>,
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT
) {
    val roomStyle = GraphicStyleResolver.resolve(
        GraphicsRole.ROOM_FILL,
        null,
        null,
        GraphicState.NORMAL,
        screenMetrics
    )
    val fillArgb = roomStyle.fillArgb ?: GraphicsPalette.ROOM_FILL
    for (element in modelSnapshot.values) {
        val room = element as? RoomElement ?: continue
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
            color = Color(fillArgb)
        )
    }
}

private fun drawCircles(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    layers: Map<LayerId, LayerElement>
) {
    for (element in modelSnapshot.values) {
        val circle = element as? CircleElement ?: continue
        val center = viewport.worldToScreen(circle.center)
        val radiusPx = (circle.radiusMm * viewport.scalePxPerMm).toFloat()
        val style = circleRenderStyle(circle)
        val elementStyle = ElementStylePolicy.resolve(circle, layers, emptyMap())
        style.fillColorArgb?.let { fillArgb ->
            canvas.drawCircle(
                center = Offset(center.x.toFloat(), center.y.toFloat()),
                radius = radiusPx,
                color = Color(fillArgb)
            )
        }
        canvas.drawCircle(
            center = Offset(center.x.toFloat(), center.y.toFloat()),
            radius = radiusPx,
            color = Color(elementStyle.colorArgb ?: style.strokeColorArgb),
            style = Stroke(width = style.strokeWidthPx * layerStrokeWidthFactor(elementStyle))
        )
    }
}

/**
 * Máscara de vacío de huecos recortados con color de papel: tapa rellenos
 * inferiores de habitaciones/suelos. Se dibuja antes de la rejilla para que
 * esta siga siendo visible dentro del vacío.
 */
private fun drawOpeningVoidMasks(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    cutGeometry: WallCutGeometry
) {
    for (element in modelSnapshot.values) {
        val opening = element as? WallOpeningElement ?: continue
        val wall = modelSnapshot[opening.wallId] as? WallElement ?: continue
        val cut = cutGeometry.openingCutFor(opening.id) ?: continue
        if (!cut.applied) continue
        val footprint = PlanGeometry.openingFootprint(wall, opening)
        if (footprint.size < 3) continue
        val path = Path().apply {
            addPolygonToPath(this, footprint, viewport)
        }
        canvas.drawPath(path = path, color = Color(GraphicsPalette.PAPER))
    }
}

private fun drawOpeningSymbols(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    layers: Map<LayerId, LayerElement>,
    materials: Map<MaterialId, MaterialElement>,
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT
) {
    val bounds = viewport.visibleWorldBounds()
    for (element in modelSnapshot.values) {
        val opening = element as? WallOpeningElement ?: continue
        val wall = modelSnapshot[opening.wallId] as? WallElement ?: continue
        if (!isPointInBounds(opening.placement.start, bounds) &&
            !isPointInBounds(opening.placement.end, bounds)
        ) {
            continue
        }
        drawOpeningSymbolGeometry(
            canvas = canvas,
            viewport = viewport,
            opening = opening,
            wall = wall,
            layers = layers,
            materials = materials,
            screenMetrics = screenMetrics
        )
    }
}

private fun drawOpeningSymbolGeometry(
    canvas: DrawScope,
    viewport: Viewport,
    opening: WallOpeningElement,
    wall: WallElement,
    layers: Map<LayerId, LayerElement>,
    materials: Map<MaterialId, MaterialElement>,
    screenMetrics: ScreenMetrics,
    overrideStyle: GraphicStyle? = null
) {
    val symbol = OpeningSymbolResolver.resolve(wall, opening)
    val layer = opening.layerId?.let { layers[it] }
    val material = opening.materialId?.let { materials[it] }
    when (symbol) {
        is DoorSymbolGeometry -> {
            val leafStyle = overrideStyle ?: GraphicStyleResolver.resolve(
                GraphicsRole.OBJECT_MEDIUM,
                layer,
                material,
                GraphicState.NORMAL,
                screenMetrics
            )
            val arcStyle = overrideStyle ?: GraphicStyleResolver.resolve(
                GraphicsRole.ANNOTATION_FINE,
                null,
                null,
                GraphicState.NORMAL,
                screenMetrics
            )
            drawWorldSegment(
                canvas,
                viewport,
                symbol.openLeaf,
                Color(leafStyle.colorArgb),
                leafStyle.strokePx.toFloat()
            )
            val arcPoints = symbol.arc.samplePoints(32)
            if (arcPoints.size >= 2) {
                val arcPath = Path().apply {
                    val first = viewport.worldToScreen(arcPoints.first())
                    moveTo(first.x.toFloat(), first.y.toFloat())
                    for (i in 1 until arcPoints.size) {
                        val point = viewport.worldToScreen(arcPoints[i])
                        lineTo(point.x.toFloat(), point.y.toFloat())
                    }
                }
                canvas.drawPath(
                    path = arcPath,
                    color = Color(arcStyle.colorArgb),
                    style = Stroke(width = arcStyle.strokePx.toFloat())
                )
            }
        }

        is WindowSymbolGeometry -> {
            val glassStyle = overrideStyle ?: GraphicStyleResolver.resolve(
                GraphicsRole.ANNOTATION_FINE,
                null,
                null,
                GraphicState.NORMAL,
                screenMetrics
            )
            drawWorldSegment(
                canvas,
                viewport,
                symbol.glassLine,
                Color(glassStyle.colorArgb),
                glassStyle.strokePx.toFloat()
            )
            if (symbol.hasFrame) {
                val frameStyle = overrideStyle ?: GraphicStyleResolver.resolve(
                    GraphicsRole.OBJECT_MEDIUM,
                    layer,
                    material,
                    GraphicState.NORMAL,
                    screenMetrics
                )
                for (line in symbol.frameLines) {
                    drawWorldSegment(
                        canvas,
                        viewport,
                        line,
                        Color(frameStyle.colorArgb),
                        frameStyle.strokePx.toFloat()
                    )
                }
            }
        }

        else -> Unit
    }
}

private fun drawWorldSegment(
    canvas: DrawScope,
    viewport: Viewport,
    segment: Segment,
    color: Color,
    strokePx: Float,
    pathEffect: PathEffect? = null
) {
    val start = viewport.worldToScreen(segment.start)
    val end = viewport.worldToScreen(segment.end)
    canvas.drawLine(
        start = Offset(start.x.toFloat(), start.y.toFloat()),
        end = Offset(end.x.toFloat(), end.y.toFloat()),
        color = color,
        strokeWidth = strokePx,
        pathEffect = pathEffect
    )
}

private fun isPointInBounds(
    point: Point2D,
    bounds: BoundingBox
): Boolean {
    return point.x >= bounds.min.x && point.x <= bounds.max.x &&
        point.y >= bounds.min.y && point.y <= bounds.max.y
}

private fun addPolygonToPath(
    path: Path,
    polygon: List<Point2D>,
    viewport: Viewport
) {
    if (polygon.size < 3) return
    val first = viewport.worldToScreen(polygon[0])
    path.moveTo(first.x.toFloat(), first.y.toFloat())
    for (i in 1 until polygon.size) {
        val point = viewport.worldToScreen(polygon[i])
        path.lineTo(point.x.toFloat(), point.y.toFloat())
    }
    path.close()
}

private fun WallJoinResult?.geometryOrFallback(): WallJoinGeometry = when (this) {
    is WallJoinResult.Success -> geometry
    is WallJoinResult.Failure -> fallback
    null -> WallJoinGeometry(emptyList(), emptyList(), emptyList())
}

private fun addWallPolygonToPath(
    path: Path,
    polygon: WallPolygon,
    viewport: Viewport
) {
    addPolygonToPath(path, polygon.exterior, viewport)
    for (hole in polygon.holes) {
        addPolygonToPath(path, hole, viewport)
    }
}

private fun drawWalls(
    canvas: DrawScope,
    viewport: Viewport,
    cutGeometry: WallCutGeometry,
    joinGeometry: WallJoinGeometry,
    modelSnapshot: Map<GeometryId, GeometryElement> = emptyMap(),
    layers: Map<LayerId, LayerElement> = emptyMap(),
    materials: Map<MaterialId, MaterialElement> = emptyMap(),
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT
) {
    if (cutGeometry.outlines.isEmpty()) return
    val fallback = cutGeometry.isFallback || joinGeometry.isFallback

    if (fallback) {
        // Perfiles crudos en fallback: relleno de diagnóstico (NON_ZERO para
        // que los solapes L/T no generen huecos) y contorno rojo discontinuo
        // explícito; nunca se presenta como unión/recorte correcto.
        val fillPath = Path().apply {
            fillType = wallFillType(cutGeometry, fallback)
            for (outline in cutGeometry.outlines) {
                for (polygon in outline.polygons) {
                    addWallPolygonToPath(this, polygon, viewport)
                }
            }
        }
        canvas.drawPath(path = fillPath, color = Color(0x66FF5252))
        val fallbackStyle = GraphicStyleResolver.resolve(
            GraphicsRole.FALLBACK_DIAG,
            null,
            null,
            GraphicState.NORMAL,
            screenMetrics
        )
        val dash = fallbackStyle.dashPx
            .takeIf { it.isNotEmpty() }
            ?.let { values ->
                PathEffect.dashPathEffect(values.map { it.toFloat() }.toFloatArray(), 0f)
            }
        val color = Color(fallbackStyle.colorArgb)
        val strokePx = fallbackStyle.strokePx.toFloat()
        for (outline in cutGeometry.outlines) {
            for (segment in cutGeometry.cutBoundarySegmentsForWall(outline.wallId)) {
                drawWorldSegment(canvas, viewport, segment, color, strokePx, dash)
            }
        }
        return
    }

    for (outline in cutGeometry.outlines) {
        if (outline.polygons.isEmpty()) continue
        val wall = modelSnapshot[outline.wallId] as? WallElement
        val layer = wall?.layerId?.let { layers[it] }
        val material = wall?.materialId?.let { materials[it] }
        val wallStyle = GraphicStyleResolver.resolve(
            GraphicsRole.WALL_POCHE,
            layer,
            material,
            GraphicState.NORMAL,
            screenMetrics
        )
        val path = Path().apply {
            fillType = wallFillType(cutGeometry, fallback)
            for (polygon in outline.polygons) {
                addWallPolygonToPath(this, polygon, viewport)
            }
        }
        val fillArgb = wallStyle.fillArgb ?: GraphicsPalette.CUT_FILL_NEUTRAL
        canvas.drawPath(path = path, color = Color(fillArgb))
        wallStyle.fillTintArgb?.let { tint ->
            canvas.drawPath(path = path, color = Color(tint))
        }
        drawWallMaterialPattern(
            canvas = canvas,
            viewport = viewport,
            path = path,
            outline = outline,
            style = wallStyle,
            screenMetrics = screenMetrics
        )

        // Contorno de la pared recortada y jambas atribuidas: CUT_HEAVY.
        val contourStyle = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY,
            layer,
            null,
            GraphicState.NORMAL,
            screenMetrics
        )
        val contourColor = Color(contourStyle.colorArgb)
        val contourStrokePx = contourStyle.strokePx.toFloat()
        for (segment in cutGeometry.cutBoundarySegmentsForWall(outline.wallId)) {
            drawWorldSegment(
                canvas,
                viewport,
                segment,
                contourColor,
                contourStrokePx
            )
        }
    }
}

private fun wallFillType(cutGeometry: WallCutGeometry, fallback: Boolean): PathFillType {
    val rule = if (fallback) {
        WallFillPolicy.ruleFor(true)
    } else {
        WallFillPolicy.ruleFor(cutGeometry)
    }
    return when (rule) {
        WallFillRule.EVEN_ODD -> PathFillType.EvenOdd
        WallFillRule.NON_ZERO -> PathFillType.NonZero
    }
}

private fun drawWallMaterialPattern(
    canvas: DrawScope,
    viewport: Viewport,
    path: Path,
    outline: WallCutOutline,
    style: GraphicStyle,
    screenMetrics: ScreenMetrics
) {
    val pattern = style.materialPattern ?: return
    if (pattern == MaterialPattern.NONE || pattern == MaterialPattern.SOLID) return
    val materialColor = style.materialColorArgb ?: return
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (polygon in outline.polygons) {
        for (point in polygon.exterior) {
            val screen = viewport.worldToScreen(point)
            minX = minOf(minX, screen.x.toFloat())
            minY = minOf(minY, screen.y.toFloat())
            maxX = maxOf(maxX, screen.x.toFloat())
            maxY = maxOf(maxY, screen.y.toFloat())
        }
    }
    if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) return
    // Limitar la generación de trama al viewport visible para evitar bucles
    // enormes con geometrías lejanas; el clip al polígono sigue aplicándose.
    minX = maxOf(minX, 0f)
    minY = maxOf(minY, 0f)
    maxX = minOf(maxX, viewport.widthPx.toFloat())
    maxY = minOf(maxY, viewport.heightPx.toFloat())
    if (minX >= maxX || minY >= maxY) return
    val stepPx = (style.hatchStepPx ?: screenMetrics.dpToPx(8.0))
        .toFloat()
        .coerceAtLeast(1f)
    val strokePx = (style.hatchStrokePx ?: screenMetrics.dpToPx(0.75))
        .toFloat()
        .coerceAtLeast(0.1f)
    val color = Color(materialColor)
    canvas.clipPath(path = path) {
        when (pattern) {
            MaterialPattern.DIAGONAL_HATCH -> drawDiagonalHatch(
                minX, minY, maxX, maxY, stepPx, strokePx, color,
                slopeForward = true
            )
            MaterialPattern.CROSS_HATCH -> {
                drawDiagonalHatch(
                    minX, minY, maxX, maxY, stepPx, strokePx, color,
                    slopeForward = true
                )
                drawDiagonalHatch(
                    minX, minY, maxX, maxY, stepPx, strokePx, color,
                    slopeForward = false
                )
            }
            MaterialPattern.DOTS -> {
                val radius = strokePx.coerceAtLeast(0.6f)
                var x = minX
                while (x <= maxX) {
                    var y = minY
                    while (y <= maxY) {
                        drawCircle(
                            color = color,
                            radius = radius,
                            center = Offset(x, y)
                        )
                        y += stepPx
                    }
                    x += stepPx
                }
            }
            MaterialPattern.NONE, MaterialPattern.SOLID -> Unit
        }
    }
}

private fun DrawScope.drawDiagonalHatch(
    minX: Float,
    minY: Float,
    maxX: Float,
    maxY: Float,
    stepPx: Float,
    strokePx: Float,
    color: Color,
    slopeForward: Boolean
) {
    val offsetStep = stepPx * kotlin.math.sqrt(2.0).toFloat()
    if (slopeForward) {
        // Rectas y = x + c (45° en pantalla).
        var c = (minY - maxX) - offsetStep
        while (c <= maxY - minX + offsetStep) {
            drawLine(
                color = color,
                start = Offset(minX, minX + c),
                end = Offset(maxX, maxX + c),
                strokeWidth = strokePx
            )
            c += offsetStep
        }
    } else {
        // Rectas y = -x + c (-45° en pantalla).
        var c = (minX + minY) - offsetStep
        while (c <= maxX + maxY + offsetStep) {
            drawLine(
                color = color,
                start = Offset(minX, -minX + c),
                end = Offset(maxX, -maxX + c),
                strokeWidth = strokePx
            )
            c += offsetStep
        }
    }
}

private fun drawVertices(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    dragPreviewPosition: Point2D?,
    dragVertexId: GeometryId?,
    layers: Map<LayerId, LayerElement> = emptyMap()
) {
    val radiusPx = 4f

    for (element in modelSnapshot.values) {
        val vertex = element as? VertexElement ?: continue
        val style = ElementStylePolicy.resolve(vertex, layers, emptyMap())
        val color = Color(style.colorArgb ?: 0xFF2196F3)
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
    state: EditorUiState,
    cutGeometry: WallCutGeometry,
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT
) {
    val ids = LinkedHashSet<GeometryId>()
    state.snapCandidate?.sourceIds?.let { ids.addAll(it) }
    state.previewIntersections.forEach { ids.addAll(it.sourceIds) }
    if (ids.isEmpty()) return

    val referenceStyle = GraphicStyleResolver.resolve(
        GraphicsRole.SELECTION,
        null,
        null,
        GraphicState.NORMAL,
        screenMetrics
    )
    val highlight = Color(referenceStyle.colorArgb).copy(alpha = 0.8f)
    val highlightStroke = referenceStyle.strokePx.toFloat()
    for (id in ids) {
        when (val element = modelSnapshot[id]) {
            is WallElement -> {
                for (segment in cutGeometry.cutBoundarySegmentsForWall(id)) {
                    drawWorldSegment(
                        canvas,
                        viewport,
                        segment,
                        highlight,
                        highlightStroke
                    )
                }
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
    measurer: TextMeasurer,
    resolveText: (EditorMessage) -> String,
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT
) {
    val start = state.wallChainStart ?: return
    val current = state.draftCurrent
    val previewStyle = GraphicStyleResolver.resolve(
        GraphicsRole.PREVIEW,
        null,
        null,
        GraphicState.NORMAL,
        screenMetrics
    )
    val draftStrokeColor = Color(previewStyle.colorArgb)
    val draftStrokePx = previewStyle.strokePx.toFloat()
    val dashed = previewStyle.dashPx
        .takeIf { it.isNotEmpty() }
        ?.let { values ->
            PathEffect.dashPathEffect(values.map { it.toFloat() }.toFloatArray(), 0f)
        }
    val startScreen = viewport.worldToScreen(start)

    canvas.drawCircle(
        center = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
        radius = 6f,
        color = draftStrokeColor,
        style = Stroke(width = draftStrokePx)
    )
    if (current == null) return

    val endScreen = viewport.worldToScreen(current)
    val style = TextStyle(fontSize = 11.sp, color = draftStrokeColor)

    when (state.mode) {
        EditorMode.WALL, EditorMode.LINE -> {
            canvas.drawLine(
                start = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
                end = Offset(endScreen.x.toFloat(), endScreen.y.toFloat()),
                color = draftStrokeColor,
                strokeWidth = draftStrokePx,
                pathEffect = dashed
            )
            canvas.drawCircle(
                center = Offset(endScreen.x.toFloat(), endScreen.y.toFloat()),
                radius = 5f,
                color = draftStrokeColor
            )
            val length = start.distanceTo(current)
            val angle = Math.toDegrees(kotlin.math.atan2(current.y - start.y, current.x - start.x))
            val labelText = resolveText(
                EditorMessage(R.string.label_mm_angle, listOf(length, angle))
            )
            val labelLayout = measurer.measure(
                text = labelText,
                style = style,
                maxLines = 1,
                softWrap = false
            )
            val marginPx = canvas.run { 6.dp.toPx() }
            val gapPx = canvas.run { 8.dp.toPx() }
            val box = DraftInfoLabelPlacement.placeForWallDraft(
                wallStartWorld = start,
                viewport = viewport,
                labelWidthPx = labelLayout.size.width.toFloat(),
                labelHeightPx = labelLayout.size.height.toFloat(),
                marginPx = marginPx,
                gapXPx = gapPx,
                gapYPx = gapPx
            )
            if (box != null) {
                canvas.drawText(
                    textLayoutResult = labelLayout,
                    topLeft = Offset(box.leftPx, box.topPx)
                )
            }
        }
        EditorMode.RECTANGLE, EditorMode.GEOMETRY_RECTANGLE -> {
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
            // Borrador sin relleno: solo contorno discontinuo.
            canvas.drawPath(
                path = path,
                color = draftStrokeColor,
                style = Stroke(draftStrokePx, pathEffect = dashed)
            )
        }
        EditorMode.CIRCLE -> {
            val radiusPx = (start.distanceTo(current) * viewport.scalePxPerMm).toFloat()
            canvas.drawCircle(
                center = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
                radius = radiusPx,
                color = draftStrokeColor,
                style = Stroke(draftStrokePx, pathEffect = dashed)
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
    measurer: TextMeasurer,
    resolveText: (EditorMessage) -> String
) {
    if (intersections.isEmpty()) return
    val style = TextStyle(fontSize = 10.sp, color = Color(0xFF263238))
    for (intersection in intersections) {
        val screen = viewport.worldToScreen(intersection.point)
        val (color, label) = when (intersection.kind) {
            IntersectionKind.L -> Color(0xFF43A047) to "L"
            IntersectionKind.T -> Color(0xFFFB8C00) to "T"
            IntersectionKind.CROSS -> Color(0xFFD81B60) to "+"
            IntersectionKind.OBLIQUE -> Color(0xFF3949AB) to resolveText(
                EditorMessage(R.string.intersection_oblique)
            )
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
    measurer: TextMeasurer,
    resolveText: (EditorMessage) -> String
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

    val label = resolveText(EditorAccessibility.snapKindMessage(candidate.kind))
    canvas.drawText(
        textMeasurer = measurer,
        text = label,
        topLeft = Offset(cx + 12f, cy + 10f),
        style = TextStyle(fontSize = 10.sp, color = color)
    )
}

private fun drawDimensions(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    dimensions: List<DimensionElement>,
    dimensionResolutions: Map<GeometryId, DimensionResolution>,
    exteriorPreviewResolutions: Map<GeometryId, DimensionResolution>,
    state: EditorUiState,
    measurer: TextMeasurer,
    orphanLabel: String,
    degenerateLabel: String,
    locale: Locale
) {
    val selectedId = (state.selection as? Selection.Dimension)?.id
    for (dimension in dimensions) {
        val previewOffset = if (state.dragDimensionId == dimension.id) {
            state.dragDimensionOffsetMm
        } else {
            null
        }
        val resolution = if (previewOffset != null) {
            DimensionResolver.resolveDimension(
                dimension.copy(offsetMm = previewOffset),
                modelSnapshot
            )
        } else {
            dimensionResolutions[dimension.id]
                ?: DimensionResolver.resolveDimension(dimension, modelSnapshot)
        }
        val style = EditorDimensionRenderPolicy.style(
            selected = dimension.id == selectedId,
            unresolved = resolution.status != DimensionResolutionStatus.OK
        )
        drawDimensionResolution(
            canvas,
            viewport,
            resolution,
            style,
            measurer,
            orphanLabel,
            degenerateLabel,
            locale
        )
    }

    for (preview in state.dimensionExteriorPreview) {
        val resolution = exteriorPreviewResolutions[preview.id]
            ?: DimensionResolver.resolveDimension(preview, modelSnapshot)
        val style = EditorDimensionRenderPolicy.style(
            selected = false,
            unresolved = resolution.status != DimensionResolutionStatus.OK,
            preview = true
        )
        drawDimensionResolution(
            canvas,
            viewport,
            resolution,
            style,
            measurer,
            orphanLabel,
            degenerateLabel,
            locale
        )
    }

    val anchorA = state.dimensionAnchorA
    if (anchorA != null && state.mode.isDimensionMode()) {
        val resolved = DimensionResolver.resolveAnchor(anchorA, modelSnapshot)
        if (resolved is DimensionAnchorResolution.Resolved) {
            val screen = viewport.worldToScreen(resolved.point)
            val center = Offset(screen.x.toFloat(), screen.y.toFloat())
            canvas.drawCircle(
                center = center,
                radius = 6f,
                color = Color(0xFF1565C0)
            )
            canvas.drawCircle(
                center = center,
                radius = 8f,
                color = Color(0xFF1565C0),
                style = Stroke(width = 2f)
            )
        }
    }
}

private fun drawDimensionResolution(
    canvas: DrawScope,
    viewport: Viewport,
    resolution: DimensionResolution,
    style: DimensionRenderStyle,
    measurer: TextMeasurer,
    orphanLabel: String,
    degenerateLabel: String,
    locale: Locale
) {
    val lineColor = Color(style.lineColorArgb)
    val extensionColor = Color(style.extensionColorArgb)
    val textColor = Color(style.textColorArgb)
    val dash = if (style.dashed) {
        PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
    } else {
        null
    }

    if (resolution.status == DimensionResolutionStatus.OK) {
        val lineStart = resolution.lineStart ?: return
        val lineEnd = resolution.lineEnd ?: return

        resolution.extensionA?.let { ext ->
            val a = viewport.worldToScreen(ext.start)
            val b = viewport.worldToScreen(ext.end)
            canvas.drawLine(
                start = Offset(a.x.toFloat(), a.y.toFloat()),
                end = Offset(b.x.toFloat(), b.y.toFloat()),
                color = extensionColor,
                strokeWidth = style.extensionWidthPx
            )
        }
        resolution.extensionB?.let { ext ->
            val a = viewport.worldToScreen(ext.start)
            val b = viewport.worldToScreen(ext.end)
            canvas.drawLine(
                start = Offset(a.x.toFloat(), a.y.toFloat()),
                end = Offset(b.x.toFloat(), b.y.toFloat()),
                color = extensionColor,
                strokeWidth = style.extensionWidthPx
            )
        }

        val start = viewport.worldToScreen(lineStart)
        val end = viewport.worldToScreen(lineEnd)
        val p1 = Offset(start.x.toFloat(), start.y.toFloat())
        val p2 = Offset(end.x.toFloat(), end.y.toFloat())
        canvas.drawLine(
            start = p1,
            end = p2,
            color = lineColor,
            strokeWidth = style.lineWidthPx,
            pathEffect = dash
        )

        // Terminaciones oblicuas finas (ISO 129-1 permite trazo oblicuo).
        val tick = style.tickLengthPx / 2f
        val slashDx = tick * 0.7071f
        val slashDy = tick * 0.7071f
        for (at in listOf(p1, p2)) {
            canvas.drawLine(
                start = Offset(at.x - slashDx, at.y + slashDy),
                end = Offset(at.x + slashDx, at.y - slashDy),
                color = lineColor,
                strokeWidth = style.lineWidthPx
            )
        }

        val label = EditorDimensionRenderPolicy.label(
            resolution,
            orphanLabel,
            degenerateLabel,
            locale
        )
        val textLayout = measurer.measure(
            text = label,
            style = TextStyle(fontSize = 11.sp, color = textColor),
            maxLines = 1,
            softWrap = false
        )
        val dx = (end.x - start.x).toDouble()
        val dy = (end.y - start.y).toDouble()
        val angle = EditorDimensionRenderPolicy.readableTextAngleDegrees(dx, dy)
        val rad = Math.toRadians(angle.toDouble())
        val normalX = kotlin.math.sin(rad).toFloat()
        val normalY = -kotlin.math.cos(rad).toFloat()
        val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
        val gap = 4f
        val center = Offset(
            mid.x + normalX * (textLayout.size.height / 2f + gap),
            mid.y + normalY * (textLayout.size.height / 2f + gap)
        )
        canvas.rotate(degrees = angle, pivot = center) {
            drawText(
                textLayoutResult = textLayout,
                topLeft = Offset(
                    center.x - textLayout.size.width / 2f,
                    center.y - textLayout.size.height / 2f
                )
            )
        }
    } else {
        // Cota huérfana o inválida: nunca se dibuja un valor inventado.
        val anchor = resolution.pointA ?: resolution.pointB ?: return
        val screen = viewport.worldToScreen(anchor)
        val cx = screen.x.toFloat()
        val cy = screen.y.toFloat()
        canvas.drawCircle(
            center = Offset(cx, cy),
            radius = 6f,
            color = lineColor,
            style = Stroke(width = 2f)
        )
        canvas.drawLine(
            start = Offset(cx - 5f, cy - 5f),
            end = Offset(cx + 5f, cy + 5f),
            color = lineColor,
            strokeWidth = style.lineWidthPx
        )
        canvas.drawLine(
            start = Offset(cx - 5f, cy + 5f),
            end = Offset(cx + 5f, cy - 5f),
            color = lineColor,
            strokeWidth = style.lineWidthPx
        )
        val label = EditorDimensionRenderPolicy.label(
            resolution,
            orphanLabel,
            degenerateLabel,
            locale
        )
        val textLayout = measurer.measure(
            text = label,
            style = TextStyle(fontSize = 11.sp, color = textColor),
            maxLines = 1,
            softWrap = false
        )
        canvas.drawText(
            textLayoutResult = textLayout,
            topLeft = Offset(cx + 10f, cy - 22f)
        )
    }
}

private fun drawSelectionHighlight(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    selection: Selection,
    cutGeometry: WallCutGeometry,
    layers: Map<LayerId, LayerElement>,
    materials: Map<MaterialId, MaterialElement>,
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT,
    dimensionResolutions: Map<GeometryId, DimensionResolution> = emptyMap()
) {
    val selectionStyle = GraphicStyleResolver.resolve(
        GraphicsRole.SELECTION,
        null,
        null,
        GraphicState.NORMAL,
        screenMetrics
    )
    val highlightColor = Color(selectionStyle.colorArgb)
    val highlightStroke = selectionStyle.strokePx.toFloat()
    for (elementId in selection.selectedIds()) {
        val element = modelSnapshot[elementId] ?: continue
        when (element) {
            is WallElement -> {
                // Frontera derivada atribuida (caras recortadas y jambas); una
                // pared sin región visible no dibuja perfil crudo.
                val segments = cutGeometry.cutBoundarySegmentsForWall(element.id)
                for (segment in segments) {
                    drawWorldSegment(
                        canvas,
                        viewport,
                        segment,
                        highlightColor,
                        highlightStroke
                    )
                }
            }
            is WallOpeningElement -> {
                val cut = cutGeometry.openingCutFor(element.id)
                if (cut != null && cut.applied) {
                    for (jamb in cut.jambSegments) {
                        drawWorldSegment(
                            canvas,
                            viewport,
                            jamb,
                            highlightColor,
                            highlightStroke
                        )
                    }
                }
                val wall = modelSnapshot[element.wallId] as? WallElement
                if (wall != null) {
                    drawOpeningSymbolGeometry(
                        canvas = canvas,
                        viewport = viewport,
                        opening = element,
                        wall = wall,
                        layers = layers,
                        materials = materials,
                        screenMetrics = screenMetrics,
                        overrideStyle = selectionStyle
                    )
                }
                val hasAppliedJamb = cut != null && cut.applied
                if (element.type == OpeningType.PASSAGE && !hasAppliedJamb) {
                    val p1 = viewport.worldToScreen(element.placement.start)
                    val p2 = viewport.worldToScreen(element.placement.end)
                    canvas.drawLine(
                        start = Offset(p1.x.toFloat(), p1.y.toFloat()),
                        end = Offset(p2.x.toFloat(), p2.y.toFloat()),
                        color = highlightColor,
                        strokeWidth = highlightStroke
                    )
                }
            }
            is VertexElement -> {
                val pos = viewport.worldToScreen(element.position)
                canvas.drawCircle(
                    center = Offset(pos.x.toFloat(), pos.y.toFloat()),
                    radius = 6f,
                    color = highlightColor,
                    style = Stroke(width = highlightStroke)
                )
            }
            is RoomElement -> {
                if (element.outline.isEmpty()) continue
                val path = Path().apply {
                    addPolygonToPath(this, element.outline, viewport)
                }
                canvas.drawPath(
                    path = path,
                    color = highlightColor,
                    style = Stroke(width = highlightStroke)
                )
            }
            is CircleElement -> {
                val center = viewport.worldToScreen(element.center)
                val radiusPx = (element.radiusMm * viewport.scalePxPerMm).toFloat()
                canvas.drawCircle(
                    center = Offset(center.x.toFloat(), center.y.toFloat()),
                    radius = radiusPx,
                    color = highlightColor,
                    style = Stroke(width = highlightStroke)
                )
            }
            is SegmentElement -> {
                drawWorldSegment(
                    canvas,
                    viewport,
                    element.segment,
                    highlightColor,
                    highlightStroke
                )
            }
            is RectangleElement -> {
                val corners = element.corners().map { viewport.worldToScreen(it) }
                val path = Path().apply {
                    moveTo(corners[0].x.toFloat(), corners[0].y.toFloat())
                    lineTo(corners[1].x.toFloat(), corners[1].y.toFloat())
                    lineTo(corners[2].x.toFloat(), corners[2].y.toFloat())
                    lineTo(corners[3].x.toFloat(), corners[3].y.toFloat())
                    close()
                }
                canvas.drawPath(
                    path = path,
                    color = highlightColor,
                    style = Stroke(width = highlightStroke)
                )
            }
            is DimensionElement -> {
                val resolution = dimensionResolutions[element.id]
                    ?: DimensionResolver.resolveDimension(element, modelSnapshot)
                if (resolution.status != DimensionResolutionStatus.OK) continue
                val lineStart = resolution.lineStart ?: continue
                val lineEnd = resolution.lineEnd ?: continue
                val start = viewport.worldToScreen(lineStart)
                val end = viewport.worldToScreen(lineEnd)
                canvas.drawLine(
                    start = Offset(start.x.toFloat(), start.y.toFloat()),
                    end = Offset(end.x.toFloat(), end.y.toFloat()),
                    color = highlightColor,
                    strokeWidth = highlightStroke
                )
            }
            else -> Unit
        }
    }
}

private fun drawGrips(
    canvas: DrawScope,
    viewport: Viewport,
    modelSnapshot: Map<GeometryId, GeometryElement>,
    state: EditorUiState,
    screenMetrics: ScreenMetrics = ScreenMetrics.DEFAULT
) {
    if (state.mode != EditorMode.SELECT) return
    val selection = state.selection
    val gripStyle = GraphicStyleResolver.resolve(
        GraphicsRole.GRIP,
        null,
        null,
        GraphicState.NORMAL,
        screenMetrics
    )
    val gripFill = Color(GraphicsPalette.PAPER)
    val gripStroke = Color(gripStyle.colorArgb)
    val fillRadius = (gripStyle.gripRadiusPx ?: screenMetrics.dpToPx(6.0)).toFloat()
    val gripStrokePx = gripStyle.strokePx.toFloat()

    fun drawGrip(position: Point2D) {
        val screen = viewport.worldToScreen(position)
        val cx = screen.x.toFloat()
        val cy = screen.y.toFloat()
        canvas.drawCircle(
            center = Offset(cx, cy),
            radius = fillRadius,
            color = gripFill
        )
        canvas.drawCircle(
            center = Offset(cx, cy),
            radius = fillRadius,
            color = gripStroke,
            style = Stroke(width = gripStrokePx)
        )
    }

    val dragPreview = state.dragPreviewPosition
    when (selection) {
        is Selection.Vertex -> {
            val vertex = modelSnapshot[selection.id] as? VertexElement ?: return
            val position = if (state.dragVertexId == selection.id && dragPreview != null) {
                dragPreview
            } else {
                vertex.position
            }
            drawGrip(position)
        }
        is Selection.Wall -> {
            val wall = modelSnapshot[selection.id] as? WallElement ?: return
            val start = modelSnapshot[wall.startVertexId] as? VertexElement
            val end = modelSnapshot[wall.endVertexId] as? VertexElement
            if (start != null) {
                val position = if (state.dragVertexId == start.id && dragPreview != null) {
                    dragPreview
                } else {
                    start.position
                }
                drawGrip(position)
            }
            if (end != null) {
                val position = if (state.dragVertexId == end.id && dragPreview != null) {
                    dragPreview
                } else {
                    end.position
                }
                drawGrip(position)
            }
        }
        is Selection.Opening -> {
            val opening = modelSnapshot[selection.id] as? WallOpeningElement ?: return
            drawGrip(opening.placement.start)
            drawGrip(opening.placement.end)
        }
        is Selection.Room -> {
            val room = modelSnapshot[selection.id] as? RoomElement ?: return
            for (point in room.outline) drawGrip(point)
        }
        is Selection.Circle -> {
            val circle = modelSnapshot[selection.id] as? CircleElement ?: return
            drawGrip(circle.center)
            drawGrip(Point2D(circle.center.x + circle.radiusMm, circle.center.y))
        }
        is Selection.Segment -> {
            val segment = modelSnapshot[selection.id] as? SegmentElement ?: return
            drawGrip(segment.segment.start)
            drawGrip(segment.segment.end)
        }
        is Selection.Rectangle -> {
            val rectangle = modelSnapshot[selection.id] as? RectangleElement ?: return
            for (corner in rectangle.corners()) drawGrip(corner)
        }
        is Selection.Dimension -> Unit
        is Selection.Multiple -> Unit
        Selection.None -> Unit
    }
}

private fun drawMeasurePreview(
    canvas: DrawScope,
    viewport: Viewport,
    state: EditorUiState,
    measurer: TextMeasurer,
    resolveText: (EditorMessage) -> String
) {
    val start = state.measureStart ?: return
    val startScreen = viewport.worldToScreen(start)
    val dashed = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
    canvas.drawCircle(
        center = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
        radius = 6f,
        color = Color(0xFF2E7D32),
        style = Stroke(width = 2f)
    )
    val end = state.measureEnd ?: return
    val endScreen = viewport.worldToScreen(end)
    canvas.drawLine(
        start = Offset(startScreen.x.toFloat(), startScreen.y.toFloat()),
        end = Offset(endScreen.x.toFloat(), endScreen.y.toFloat()),
        color = Color(0xFF2E7D32),
        strokeWidth = 2f,
        pathEffect = dashed
    )
    canvas.drawCircle(
        center = Offset(endScreen.x.toFloat(), endScreen.y.toFloat()),
        radius = 6f,
        color = Color(0xFF2E7D32)
    )
    val midX = ((startScreen.x + endScreen.x) / 2.0).toFloat()
    val midY = ((startScreen.y + endScreen.y) / 2.0).toFloat()
    canvas.drawText(
        textMeasurer = measurer,
        text = resolveText(
            EditorMessage(
                R.string.label_mm_decimal,
                listOf(start.distanceTo(end))
            )
        ),
        topLeft = Offset(midX + 8f, midY - 18f),
        style = TextStyle(fontSize = 11.sp, color = Color(0xFF2E7D32))
    )
}
