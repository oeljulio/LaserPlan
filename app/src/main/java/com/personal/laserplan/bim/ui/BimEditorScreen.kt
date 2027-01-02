package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimLevelId
import androidx.compose.foundation.clickable
import androidx.compose.material3.FilledTonalButton
import com.personal.laserplan.geometry.bim.BimViewRanges
import com.personal.laserplan.geometry.bim.BimRangeKind
import com.personal.laserplan.bim.presentation.setViewRange
import com.personal.laserplan.bim.presentation.rangeTarget
import com.personal.laserplan.bim.presentation.setOpeningType
import com.personal.laserplan.geometry.bim.BimViewDetail
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimRoofView
import com.personal.laserplan.geometry.bim.BimProjectedDrawing
import com.personal.laserplan.geometry.bim.BimPlanSheetBuilder
import com.personal.laserplan.geometry.bim.BimOpeningPlacement
import com.personal.laserplan.bim.presentation.endGroup
import com.personal.laserplan.bim.presentation.draggedDistanceMm
import com.personal.laserplan.bim.presentation.toggleTwoFingerUndo
import androidx.compose.material3.Checkbox
import com.personal.laserplan.bim.presentation.redoHere
import com.personal.laserplan.bim.presentation.undoHere
import com.personal.laserplan.bim.presentation.frameView
import com.personal.laserplan.bim.presentation.openDrawingView
import com.personal.laserplan.bim.presentation.openView
import com.personal.laserplan.bim.presentation.changeView
import com.personal.laserplan.bim.presentation.closeView
import com.personal.laserplan.bim.presentation.closeVertical
import com.personal.laserplan.bim.presentation.hiddenIds
import kotlin.math.abs
import com.personal.laserplan.bim.presentation.BimWallHandle
import com.personal.laserplan.bim.presentation.openSelectionDetails
import com.personal.laserplan.bim.presentation.chooseSlabType
import com.personal.laserplan.bim.presentation.closeAxes
import com.personal.laserplan.bim.presentation.deleteSelectedSeparator
import com.personal.laserplan.bim.presentation.editAxes
import com.personal.laserplan.bim.presentation.editWallType
import com.personal.laserplan.bim.presentation.flipSelectedWall
import com.personal.laserplan.bim.presentation.keepSelectionForViewChange
import com.personal.laserplan.bim.presentation.selectElement
import com.personal.laserplan.bim.presentation.selectOpening
import com.personal.laserplan.bim.presentation.selectSeparator
import com.personal.laserplan.bim.presentation.setTitleBlock
import com.personal.laserplan.bim.presentation.toggleFreeContour
import androidx.compose.ui.zIndex
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimRoomSeparator
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import androidx.compose.ui.text.rememberTextMeasurer
import com.personal.laserplan.geometry.bim.BimWallStretch
import androidx.compose.material3.AlertDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimViewportTransform
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.closeSpatialView
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.geometry.bim.BimWallRuns
import com.personal.laserplan.geometry.bim.BimDraftingCircle
import com.personal.laserplan.geometry.bim.BimDraftingLine
import com.personal.laserplan.geometry.bim.BimDraftingPoint
import com.personal.laserplan.geometry.bim.BimDraftingPolyline
import com.personal.laserplan.geometry.bim.BimDraftingRectangle
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimWallReferenceBuilder
import com.personal.laserplan.geometry.bim.BimSnapKind
import com.personal.laserplan.geometry.bim.BimNumericParameterIds
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimWallEnd
import com.personal.laserplan.geometry.bim.BimConnectionCandidate
import com.personal.laserplan.bim.presentation.BimPendingConnection
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import com.personal.laserplan.geometry.bim.BimStoreys
import com.personal.laserplan.geometry.bim.BimFoundationIds


internal const val TRIMMED_WALL_WARNING =
    "El muro llega al forjado o la cubierta. Para una planta más alta, cambia la cota de la planta."
private const val LAYERS_FAILED = "No se han podido dibujar las capas: los muros se ven macizos."

/**
 * Barra del proyecto: recibe el nombre de lo que se ve y el selector de vistas, que se muestra
 * al tocarlo. El selector recibe cómo cerrarse y cómo abrir las opciones del proyecto.
 */
typealias BimProjectBarSlot = @Composable (
    levelName: String?, views: @Composable (close: () -> Unit, options: () -> Unit) -> Unit
) -> Unit

/** Entrada Compose del editor BIM-2 con herramientas de precisión BIM-2.1. */

@Composable
fun BimEditorRoute(
    viewModel: BimEditorViewModel,
    projectName: String = "",
    projectBar: BimProjectBarSlot = { _, _ -> }
) {
    var planOpen by rememberSaveable { mutableStateOf(false) }
    var sheetsOpen by rememberSaveable { mutableStateOf(false) }
    var sheetId by rememberSaveable { mutableStateOf("") }
    if (sheetsOpen) {
        BimSheetsScreen(
            viewModel, projectName, sheetId, { sheetId = it },
            onOpen = { sheet, index ->
                sheetId = sheet
                viewModel.sheets.sheet(sheet)?.placements?.getOrNull(index)?.let {
                    sheetsOpen = false
                    viewModel.openView(it.viewId, sheet, index)
                }
            },
            onClose = { sheetsOpen = false }
        )
    } else if (planOpen) {
        BimPlanScreen(
            viewModel.state, projectName, viewModel::setPlanSettings, viewModel::setPrintViews,
            viewModel::setTitleBlock
        ) { planOpen = false }
    } else {
        BimEditorScreen(
            viewModel, projectBar,
            onSheets = { viewModel.closeVertical(); viewModel.closeView(); sheetsOpen = true },
            onSheet = { sheetId = it; sheetsOpen = true }
        ) { planOpen = true }
    }
}

/**
 * Editor de planta que dibuja exclusivamente la proyección de la revisión BIM.
 * Los gestos se convierten en comandos del ViewModel; el Canvas nunca se edita.
 */
@Composable
fun BimEditorScreen(
    viewModel: BimEditorViewModel,
    projectBar: BimProjectBarSlot = { _, _ -> },
    onSheets: () -> Unit = {},
    /** Vuelve a la lámina de la vista que se estaba editando. */
    onSheet: (String) -> Unit = {},
    onPlan: () -> Unit = {}
) {
    val state = viewModel.state
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val snapTolerancePx = with(androidx.compose.ui.platform.LocalDensity.current) { 20.dp.toPx().toDouble() }
    val latestState = rememberUpdatedState(state)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary
    val hostColor = MaterialTheme.colorScheme.tertiary
    // Representación derivada; si fallara, el muro se sigue viendo macizo.
    /** Una región se dibuja cortada si alguno de sus muros cruza el plano. */
    var rangeOpen by remember { mutableStateOf(false) }
    var view3d by rememberSaveable { mutableStateOf(false) }
    // Corte y detalle de la pantalla de planta: la proyección es siempre la del mismo modelo.
    var planCut by rememberSaveable { mutableStateOf(BimPlanCut.LEVEL) }
    var planDetail by rememberSaveable { mutableStateOf(BimViewDetail.MEDIUM) }
    val lowestLevel = state.document.levels().minByOrNull { it.elevationMm }
    val chooseCut: (BimPlanCut) -> Unit = { chosen ->
        planCut = chosen
        rangeOpen = false
        when (chosen) {
            BimPlanCut.LEVEL -> Unit
            BimPlanCut.FOUNDATION -> lowestLevel?.let { viewModel.goToLevel(it.id) }
            BimPlanCut.ROOFS -> {
                // Se trabaja en la planta de la cubierta más alta; al tocar otra se cambia.
                val roofed = state.document.elements().filterIsInstance<BimRoof>().map { it.levelId }.toSet()
                state.document.levels().filter { it.id in roofed }.maxByOrNull { it.elevationMm }
                    ?.let { viewModel.goToLevel(it.id) }
            }
        }
    }
    LaunchedEffect(state.activeLevelId) {
        if (planCut == BimPlanCut.FOUNDATION && state.activeLevelId != lowestLevel?.id) planCut = BimPlanCut.LEVEL
    }
    val general3d = {
        viewModel.closeVertical()
        viewModel.closeView()
        viewModel.closeSpatialView()
        view3d = true
    }
    /** Pasa a una planta de trabajo desde cualquier vista. */
    val choosePlant: (BimPlanCut, BimLevelId?) -> Unit = { which, level ->
        viewModel.closeVertical()
        viewModel.closeView()
        viewModel.closeSpatialView()
        view3d = false
        chooseCut(which)
        level?.let(viewModel::goToLevel)
    }
    var pickingView by remember { mutableStateOf(false) }
    if (pickingView) BimViewsDialog(viewModel, planCut, choosePlant, general3d, null) { pickingView = false }
    var split by rememberSaveable { mutableStateOf(false) }
    // Alzado o sección en pantalla; si su vista se borra, se vuelve a la planta.
    val vertical = viewModel.vertical?.let { viewModel.sheets.view(it.viewId) }
    var verticalFit by remember { mutableStateOf(0) }
    // Rango «Desde, Corte, Hasta» de la planta que se ve.
    val rangeTarget = state.rangeTarget(
        when (planCut) {
            BimPlanCut.LEVEL -> BimRangeKind.PLAN
            BimPlanCut.ROOFS -> BimRangeKind.ROOFS
            BimPlanCut.FOUNDATION -> BimRangeKind.FOUNDATION
        },
        viewModel.openDrawingView()
    )
    val rangeNeeded = rangeOpen || rangeTarget.kind == BimRangeKind.FOUNDATION ||
        rangeTarget.range.topMm != null || rangeTarget.range.bottomMm != null
    val rangeInfo = rememberRangeInfo(state.document, rangeNeeded)
    val rangeHidden = remember(state.document, rangeTarget, rangeInfo, rangeNeeded, view3d, split) {
        if (!rangeNeeded || rangeInfo == null || (view3d && !split)) emptySet()
        else BimViewRanges.hidden(
            state.document, rangeTarget.kind, rangeTarget.levelId, rangeTarget.range, rangeInfo.extents
        )
    }
    LaunchedEffect(rangeHidden) { viewModel.setRangeHidden(rangeHidden) }
    var timings3d by rememberSaveable { mutableStateOf(false) }
    // Se conservan al pasar de 2D a 3D y al revés.
    val host3d = rememberBim3DHost(viewModel)
    val plans = remember(viewModel) { BimPlanCache() }
    var camera3d by remember { mutableStateOf<BimOrbitCamera?>(null) }
    // En 3D las propiedades se abren a petición, para no tapar el modelo.
    var details3d by remember(state.selectedWallId, state.selectedOpeningId, state.selectedSlabId,
        state.selectedElementId
    ) { mutableStateOf(false) }
    var scheduleOpen by remember { mutableStateOf(false) }
    val roomFaces = remember(state.projection) {
        state.projection?.let { plan ->
            runCatching {
                BimRoomGeometry.faces(plan.wallRegions, plan.drafting.filterIsInstance<BimRoomSeparator>())
            }.getOrNull()
        }.orEmpty()
    }
    val textMeasurer = rememberTextMeasurer()
    val errorColor = MaterialTheme.colorScheme.error
    val inkColor = MaterialTheme.colorScheme.onSurface


    // Declarado antes que los demás: Atrás deja primero la herramienta y después la vista.
    BackHandler(enabled = state.openView != null) { viewModel.closeView() }
    LaunchedEffect(state.openView != null) { if (state.openView != null) { view3d = false; split = false } }
    LaunchedEffect(vertical?.id) { if (vertical != null) { view3d = false; split = false } }
    BackHandler(enabled = vertical != null && state.activeTool == BimEditorTool.SELECT) { viewModel.closeVertical() }
    BackHandler(enabled = state.activeTool != BimEditorTool.SELECT) {
        if (state.pendingConnection != null) viewModel.cancelConnection()
        else viewModel.setTool(BimEditorTool.SELECT)
    }

    BackHandler(enabled = view3d && state.activeTool == BimEditorTool.SELECT) {
        viewModel.closeSpatialView()
        view3d = false
    }
    // Al abrir una vista 3D guardada se pasa al 3D con su cámara.
    LaunchedEffect(state.open3d?.request) {
        val open = state.open3d ?: return@LaunchedEffect
        val setup = viewModel.sheets.view(open.viewId)?.spatial ?: return@LaunchedEffect
        view3d = true
        split = false
        camera3d = setup.camera
    }
    // Elegir varios es cosa de una planta concreta: al cambiar de planta o pasar a 3D se termina.
    LaunchedEffect(view3d, state.activeLevelId) { viewModel.endGroup() }
    // En 3D solo se puede seleccionar o colocar muros, huecos y pilares.
    LaunchedEffect(view3d) {
        if (view3d && state.activeTool !in setOf(
                BimEditorTool.SELECT, BimEditorTool.OPENING, BimEditorTool.COLUMN, BimEditorTool.WALL,
                BimEditorTool.OBJECT
            )
        ) {
            viewModel.setTool(BimEditorTool.SELECT)
        }
    }
    val placing3d = view3d &&
        state.activeTool in
        setOf(BimEditorTool.OPENING, BimEditorTool.COLUMN, BimEditorTool.WALL, BimEditorTool.OBJECT)
    BackHandler(enabled = placing3d) {
        if (state.pendingConnection != null) viewModel.cancelConnection()
        else viewModel.setTool(BimEditorTool.SELECT)
    }
    BackHandler(enabled = state.axis != null) { viewModel.closeAxes() }
    state.objectDraft?.let { BimObjectEditor(state, it, viewModel) }
    var editingLevels by remember { mutableStateOf(false) }
    if (editingLevels) BimLevelDialog(state, viewModel) { editingLevels = false }
    var editingFoundation by remember { mutableStateOf(false) }
    if (editingFoundation) BimFoundationDialog(state, viewModel) { editingFoundation = false }

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        var visibilityOpen by remember { mutableStateOf(false) }
        if (visibilityOpen) BimVisibilityDialog(state, viewModel) { visibilityOpen = false }
        BimSharedViewDialog(viewModel)
        var menuOpen by remember { mutableStateOf(false) }
        var aidsOpen by remember { mutableStateOf(false) }
        var overlayHeight by remember { mutableStateOf(0) }
        var reviewing by rememberSaveable { mutableStateOf(false) }
        if (reviewing) BimReviewDialog(state, viewModel) { reviewing = false }
        fun fit() {
            if (canvasSize.width > 0 && canvasSize.height > 0) {
                // El margen deja el plano por encima de los paneles flotantes.
                val margin = max(48.0, min(overlayHeight.toDouble(), canvasSize.height / 4.0))
                viewModel.fitViewport(canvasSize.width.toDouble(), canvasSize.height.toDouble(), margin)
            }
        }
        var aimFinger by remember(state.activeTool) { mutableStateOf<Offset?>(null) }
        BimSnapHaptics(state, aimFinger != null)
        var dragFinger by remember { mutableStateOf<Offset?>(null) }
        var moving3d by remember { mutableStateOf(false) }
        val live = if (aimFinger == null && dragFinger == null && !moving3d) emptyList() else listOfNotNull(
            state.wallDrag?.let {
                (if (it.handle == BimWallHandle.MIDDLE) "Desplazado " else "Longitud por el eje ") +
                    millimetres(abs(it.valueMm)) + " mm"
            },
            // En 3D el dedo lo sigue la capa de apuntado; el nombre del imán se dice igual.
            if (aimFinger != null || moving3d && placing3d && state.activeTool != BimEditorTool.OPENING) {
                bimAimText(state)
            } else viewModel.draggedDistanceMm()?.let { "Desplazado " + millimetres(it) + " mm" },
            state.openingPreview?.let {
                // En 3D «izquierda» y «arriba» dependen del giro: las distancias van dibujadas en el muro.
                if (view3d && state.activeTool == BimEditorTool.OPENING) "Ancho " + millimetres(it.widthMm) +
                    " × alto " + millimetres(it.heightMm) + " · a los lados " +
                    BimOpeningPlacement.distances(state.document, it).let { gaps ->
                        millimetres(gaps.first) + " y " + millimetres(gaps.second)
                    }
                else bimOpeningText(state.document, it)
            },
            "Apunta a un muro de esta planta".takeIf {
                view3d && moving3d && state.activeTool == BimEditorTool.OPENING && state.openingPreview == null
            },
            state.cornerHint?.takeIf { state.pendingWallStart != null },
            // En 3D no hay imanes dibujados sobre el objeto: se dice a qué se ha ajustado.
            state.message.takeIf { moving3d && state.elementPreview != null }
        )
        Box {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val openView = viewModel.openDrawingView()
            val titled = openView ?: vertical
            Box(Modifier.weight(1f)) {
                if (titled == null) projectBar(
                    if (planCut == BimPlanCut.LEVEL) state.document.level(state.activeLevelId)?.name else planCut.title
                ) { close, options ->
                    BimViewsDialog(viewModel, planCut, choosePlant, general3d, options, close)
                }
                else Text(
                    "Vista: ${titled.name} ▾",
                    Modifier.testTag("view-current").clickable { pickingView = true }.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.titleSmall, maxLines = 1
                )
            }
            if (titled == null) IconButton(
                onClick = {
                    viewModel.keepSelectionForViewChange()
                    if (view3d) viewModel.closeSpatialView()
                    view3d = !view3d
                },
                modifier = Modifier.testTag("toggle-3d")
            ) { Text(if (view3d) "2D" else "3D", style = MaterialTheme.typography.titleMedium) }
            IconButton(
                onClick = viewModel::undoHere,
                enabled = viewModel.viewHistory?.canUndo ?: state.canUndo,
                modifier = Modifier.semantics { contentDescription = "Deshacer" }
            ) { Text("↶", style = MaterialTheme.typography.titleLarge) }
            IconButton(
                onClick = viewModel::redoHere,
                enabled = viewModel.viewHistory?.canRedo ?: state.canRedo,
                modifier = Modifier.semantics { contentDescription = "Rehacer" }
            ) { Text("↷", style = MaterialTheme.typography.titleLarge) }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.semantics { contentDescription = "Más opciones" }
                ) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Ajustar a la pantalla") },
                        onClick = {
                            menuOpen = false
                            if (vertical != null) verticalFit++ else if (view3d) camera3d = null else fit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Visibilidad") },
                        onClick = { menuOpen = false; visibilityOpen = true }
                    )
                    if (titled == null) DropdownMenuItem(
                        text = { Text(if (split) "Ver solo la planta" else "Ver planta y 3D a la vez") },
                        onClick = { menuOpen = false; viewModel.closeSpatialView(); split = !split; view3d = false }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Deshacer con dos dedos") },
                        leadingIcon = { Checkbox(checked = state.twoFingerUndo, onCheckedChange = null) },
                        onClick = { menuOpen = false; viewModel.toggleTwoFingerUndo() }
                    )
                    DropdownMenuItem(
                        text = { Text("Revisar obra") },
                        onClick = { menuOpen = false; reviewing = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Guardar") },
                        enabled = state.storageError == null && !state.migrationRequired,
                        onClick = { menuOpen = false; viewModel.saveNow() }
                    )
                    Text(
                        state.saveStatus, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    DropdownMenuItem(
                        text = { Text(if (timings3d) "Ocultar tiempos" else "Ver tiempos") },
                        onClick = { menuOpen = false; timings3d = !timings3d }
                    )
                }
            }
        }
        if (live.isNotEmpty()) BimLiveBar(live, Modifier.matchParentSize())
        }
            if (state.migrationRequired) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "Este documento usa el formato v1. Está protegido en solo lectura hasta migrarlo.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = viewModel::migrateToV2,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Migrar documento a v2")
                    }
                }
            }

        if (scheduleOpen) BimRoomSchedule(state, roomFaces) { scheduleOpen = false }
        // Si la ficha tapa lo tocado, la planta se desplaza para que se siga viendo.
        val clearance = with(LocalDensity.current) { 80.dp.toPx() }
        val selectionKey = state.selectedWallId?.value ?: state.selectedOpeningId?.value
            ?: state.selectedElementId?.value
        LaunchedEffect(selectionKey, state.propertiesOpen, state.detailsId, view3d) {
            // Espera a que la ficha se mida: dos fotogramas.
            repeat(2) { withFrameNanos {} }
            val current = latestState.value
            if (view3d || viewModel.vertical != null || current.activeTool != BimEditorTool.SELECT || current.wallDrag != null) return@LaunchedEffect
            val point = selectionPoint(current) ?: return@LaunchedEffect
            val width = canvasSize.width.toDouble()
            val height = canvasSize.height.toDouble()
            if (!BimViewportTransform.hasRenderableArea(width, height)) return@LaunchedEffect
            val y = current.viewport.modelToScreen(point, width, height).yPx
            val visible = height - overlayHeight - clearance
            if (visible > 0.0 && y > visible + 1.0) viewModel.transformViewport(1.0, 0.0, visible - y, 0.0, 0.0)
        }

        // Al abrir una vista la pantalla se encuadra en ella.
        LaunchedEffect(state.openView?.viewId, state.openView?.framed, canvasSize) {
            if (state.openView?.framed == false && canvasSize.width > 0 && canvasSize.height > 0) {
                val margin = max(48.0, min(overlayHeight.toDouble(), canvasSize.height / 4.0))
                viewModel.frameView(canvasSize.width.toDouble(), canvasSize.height.toDouble(), margin)
            }
        }
        var areaDraft by remember(state.activeTool) { mutableStateOf<BimAreaDraft?>(null) }
        var aligningArea by remember(state.activeTool, state.printViewIndex) { mutableStateOf(false) }
        val latestAligning = rememberUpdatedState(aligningArea)
        // Elegir en 3D: si el objeto es de otra planta, primero se cambia a ella.
        val pick3d: (String?) -> Unit = pick@{ id ->
            if (state.activeTool != BimEditorTool.SELECT) return@pick
            val opening = state.document.openings().firstOrNull { it.id.value == id }
            val slab = state.document.slabs().firstOrNull { it.id.value == id }
            val element = state.document.elements().firstOrNull { it.id.value == id }
            if (id != null && BimFoundationIds.parse(id) != null) viewModel.selectFoundation(id)
            else if (element != null) viewModel.selectElement(element.id)
            else if (opening != null) viewModel.selectOpening(opening.id)
            else if (slab != null) viewModel.selectSlab(slab.id)
            else viewModel.selectWall(state.document.walls().firstOrNull { it.id.value == id }?.id)
            val levelId = state.document.elements().firstOrNull { it.id.value == id }?.levelId
                ?: state.document.walls().firstOrNull { it.id.value == id }?.levelId
                ?: state.document.openings().firstOrNull { it.id.value == id }
                    ?.let { state.document.wall(it.hostWallId)?.levelId }
            if (levelId != null && levelId != state.activeLevelId) {
                viewModel.goToLevel(levelId)
                when {
                    state.document.elements().any { it.id.value == id } ->
                        viewModel.selectElement(state.document.elements().first { it.id.value == id }.id)
                    state.document.openings().any { it.id.value == id } ->
                        viewModel.selectOpening(state.document.openings().first { it.id.value == id }.id)
                    else -> viewModel.selectWall(state.document.walls().first { it.id.value == id }.id)
                }
            }
            viewModel.collapseSelection()
        }
        if (split && !view3d && vertical == null) {
            Box(Modifier.weight(0.8f).fillMaxWidth().clipToBounds().testTag("bim-split-3d")) {
                Bim3DView(state, camera3d, { camera3d = it }, pick3d, viewModel, timings3d, host3d, { moving3d = it })
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            if (vertical != null) {
                BimVerticalPane(viewModel, vertical.id, verticalFit, overlayHeight, pick3d, onSheet)
            } else if (view3d) {
                Bim3DView(state, camera3d, { camera3d = it }, pick3d, viewModel, timings3d, host3d, { moving3d = it }, creating = true)
                if (!moving3d && placing3d) BimNotice(
                    state, Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = with(LocalDensity.current) { overlayHeight.toDp() } + 4.dp).zIndex(1f)
                )
                if (!moving3d) BimMoveChip(
                    viewModel,
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = with(LocalDensity.current) { overlayHeight.toDp() } + 4.dp).zIndex(1f)
                )
                BimHiddenEye(
                    state, viewModel, { visibilityOpen = true },
                    Modifier.align(Alignment.TopStart).padding(6.dp)
                )
            } else {
            val cut = if (state.openView == null) planCut else BimPlanCut.LEVEL
            val planState = rememberPlanView(
                if (cut != BimPlanCut.FOUNDATION) state else state.copy(
                    viewCutHeightMm = rangeTarget.range.cutMm
                        ?: BimViewRanges.foundationCutMm(state.document, rangeTarget.levelId)
                ),
                plans
            )
            val planView = planState.view
            val openDrawing = viewModel.openDrawingView()
            val shownView = openDrawing ?: workView(cut, planDetail, state.activeLevelId.value)
            val viewScreen = rememberViewScreen(state, shownView, state.cutHeightMm)
            val showRooms = cut == BimPlanCut.LEVEL && viewScreen == null
            val roofScreen = viewScreen?.takeIf { it.view.kind == BimViewKind.ROOF }
            val symbols = viewScreen?.takeIf { it.view.isSymbolic }
            // En Medio y Alto las cubiertas son superficies, sin anotaciones ni contornos a rayas.
            val solidRoofs = roofScreen != null && roofScreen.view.detail != BimViewDetail.LOW
            (planState.error
                ?: LAYERS_FAILED.takeIf { planView?.layersFailed == true }
                ?: if (planState.updating) "Actualizando planta…" else null)?.let { note ->
                Text(
                    note, Modifier.align(Alignment.TopCenter).zIndex(1f).padding(4.dp),
                    color = if (planState.error != null || planView?.layersFailed == true) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            if (timings3d) {
                BimPlanTimings(
                    planView, state.projectionMillis,
                    Modifier.align(Alignment.TopStart).padding(top = 28.dp, start = 6.dp).zIndex(1f)
                )
            }
            val latestRoofs = rememberUpdatedState(roofScreen?.roofs?.takeIf { state.openView == null })
            // La escena que amplía la lupa; la publica el lienzo al pintarse.
            val loupeScene = remember { arrayOfNulls<DrawScope.() -> Unit>(1) }
            Canvas(
                modifier = Modifier.fillMaxSize()
                    // El plano nunca se pinta sobre los controles.
                    .clipToBounds()
                    .onSizeChanged { canvasSize = it }
                    .testTag("bim-plan-canvas")
                    .bimViewHandles(viewModel, latestState)
                    .then(
                        // Las herramientas que tratan sus propios toques no llevan este atajo.
                        if (state.activeTool == BimEditorTool.AREA || state.axis != null || state.outline != null) {
                            Modifier
                        } else Modifier.bimTwoFingerTap(viewModel)
                    )
                    .then(
                        if (state.activeTool == BimEditorTool.WALL) {
                            Modifier.bimAim(viewModel, latestState, snapTolerancePx) { aimFinger = it }
                        } else if (state.activeTool == BimEditorTool.AREA) {
                            Modifier.bimArea(
                                viewModel, latestState, snapTolerancePx, latestAligning,
                                onAligned = { aligningArea = false }
                            ) { areaDraft = it }
                        } else if (state.axis != null) {
                            Modifier
                                .bimAxis(viewModel, latestState)
                                .pointerInput(Unit) {
                                    detectTransformGestures { centroid, pan, zoom, _ ->
                                        viewModel.transformViewport(
                                            zoom.toDouble(), pan.x.toDouble(), pan.y.toDouble(),
                                            centroid.x - size.width / 2.0, centroid.y - size.height / 2.0
                                        )
                                    }
                                }
                        } else if (state.outline != null) {
                            Modifier
                                .bimOutline(viewModel, latestState, snapTolerancePx)
                                .pointerInput(Unit) {
                                    detectTransformGestures { centroid, pan, zoom, _ ->
                                        viewModel.transformViewport(
                                            zoom.toDouble(), pan.x.toDouble(), pan.y.toDouble(),
                                            centroid.x - size.width / 2.0, centroid.y - size.height / 2.0
                                        )
                                    }
                                }
                        } else if (state.activeTool != BimEditorTool.SELECT) {
                            // Mismo gesto en todas las herramientas; lo ya colocado se sigue arrastrando.
                            Modifier
                                .bimDrag(viewModel, latestState, snapTolerancePx) { dragFinger = it }
                                .bimAim(viewModel, latestState, snapTolerancePx) { aimFinger = it }
                        } else {
                            Modifier
                                .bimDrag(viewModel, latestState, snapTolerancePx) { dragFinger = it }
                                .pointerInput(state.document.revision, state.activeLevelId) {
                                    detectTapGestures { offset ->
                                        // Tocar el plano cierra las ayudas.
                                        aidsOpen = false
                                        // Tocar el globo de un eje abre la edición de ejes.
                                        val current = latestState.value
                                        val bubble = if (current.openView != null) null else axisBubbleAt(
                                            current, offset, size.width.toDouble(),
                                            size.height.toDouble(), 16.dp.toPx())
                                        if (bubble != null) viewModel.editAxes(bubble.id)
                                        else {
                                            // En cubiertas, tocar una de otra planta lleva a su planta.
                                            latestRoofs.value?.let { roofs ->
                                                val at = current.viewport.screenToModel(
                                                    offset.x.toDouble(), offset.y.toDouble(),
                                                    size.width.toDouble(), size.height.toDouble()
                                                )
                                                val id = topPiece(roofs.below, at)
                                                val level = current.document.elements()
                                                    .firstOrNull { it.id.value == id }?.levelId
                                                    ?: current.document.slabs()
                                                        .firstOrNull { it.id.value == id }?.levelId
                                                level?.let(viewModel::goToLevel)
                                            }
                                            tapModel(viewModel, viewModel.state, offset, snapTolerancePx)
                                        }
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTransformGestures { centroid, pan, zoom, _ ->
                                        viewModel.transformViewport(
                                            zoom.toDouble(), pan.x.toDouble(), pan.y.toDouble(),
                                            centroid.x - size.width / 2.0, centroid.y - size.height / 2.0
                                        )
                                    }
                                }
                        }
                    )
            ) {
                // The IME can temporarily collapse the weighted canvas to zero height.
                // Do not call scaleFor/modelToScreen until the viewport is measurable.
                if (!BimViewportTransform.hasRenderableArea(size.width.toDouble(), size.height.toDouble())) return@Canvas
                val scene: DrawScope.() -> Unit = scene@{
                drawRect(surfaceColor)
                val width = size.width.toDouble()
                val height = size.height.toDouble()
                val camera = state.viewport
                val scale = camera.scaleFor(width, height)
                val first = camera.screenToModel(0.0, height, width, height)
                val last = camera.screenToModel(width, 0.0, width, height)
                val gridMm = when {
                    scale * 100.0 < 12.0 -> 1000.0
                    scale * 100.0 < 28.0 -> 500.0
                    else -> 100.0
                }
                val gridColor = Color(0xFFE7E9ED)
                var gx = floor(min(first.xMm, last.xMm) / gridMm) * gridMm
                while (gx <= max(first.xMm, last.xMm)) {
                    val x = camera.modelToScreen(BimPoint2(gx, 0.0), width, height).xPx.toFloat()
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
                    gx += gridMm
                }
                var gy = floor(min(first.yMm, last.yMm) / gridMm) * gridMm
                while (gy <= max(first.yMm, last.yMm)) {
                    val y = camera.modelToScreen(BimPoint2(0.0, gy), width, height).yPx.toFloat()
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
                    gy += gridMm
                }

                if (roofScreen != null) {
                    roofScreen.roofs?.takeIf { !roofScreen.view.isRoofSymbols }?.let {
                        if (solidRoofs) drawPlanSurfaces(state, it, primaryColor)
                        else drawPlanBelow(state, it, surfaceColor, primaryColor, BimRoofView.floorMm(state.document))
                    }
                } else if (symbols == null) planView?.let {
                    drawPlanBelow(state, it, surfaceColor, primaryColor)
                    drawPlanFoundation(state, it)
                }
                drawParcel(state, textMeasurer)
                // Los símbolos de plano ya llevan sus ejes.
                if (viewScreen == null) drawGrid(state, textMeasurer)
                drawSectionMarks(state, viewModel.sheets.views, textMeasurer)
                state.beamStart?.let {
                    val at = camera.modelToScreen(it, width, height)
                    drawCircle(inkColor, 7.dp.toPx(), Offset(at.xPx.toFloat(), at.yPx.toFloat()), style = Stroke(3f))
                }

                val projection = state.projection
                projection?.drafting?.forEach { item ->
                    when (item) {
                        is BimRoomSeparator -> {
                            val a = camera.modelToScreen(item.start, width, height)
                            val b = camera.modelToScreen(item.end, width, height)
                            val selected = item.id == state.selectedSeparatorId
                            drawLine(
                                if (selected) primaryColor else Color(0xFF667085),
                                Offset(a.xPx.toFloat(), a.yPx.toFloat()), Offset(b.xPx.toFloat(), b.yPx.toFloat()),
                                if (selected) 4f else 1.5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
                            )
                        }
                        is BimDraftingLine -> drawModelLine(camera, item.start, item.end, width, height, Color(0xFF667085), 1.5f)
                        is BimDraftingPolyline -> item.points.zipWithNext().forEach { pair ->
                            drawModelLine(camera, pair.first, pair.second, width, height, Color(0xFF667085), 1.5f)
                        }
                        is BimDraftingCircle -> {
                            val center = camera.modelToScreen(item.center, width, height)
                            drawCircle(Color(0xFF667085), (item.radiusMm * scale).toFloat(), Offset(center.xPx.toFloat(), center.yPx.toFloat()), style = Stroke(1.5f))
                        }
                        is BimDraftingPoint -> {
                            val p = camera.modelToScreen(item.position, width, height)
                            drawCircle(Color(0xFF667085), 3f, Offset(p.xPx.toFloat(), p.yPx.toFloat()))
                        }
                        is BimDraftingRectangle -> {
                            val a = camera.modelToScreen(item.origin, width, height)
                            val b = camera.modelToScreen(BimPoint2(item.origin.xMm + item.widthMm, item.origin.yMm + item.heightMm), width, height)
                            drawRect(Color(0xFF667085), topLeft = Offset(min(a.xPx, b.xPx).toFloat(), min(a.yPx, b.yPx).toFloat()), size = Size(kotlin.math.abs(b.xPx - a.xPx).toFloat(), kotlin.math.abs(b.yPx - a.yPx).toFloat()), style = Stroke(1.5f))
                        }
                        is BimDimensionLine -> Unit
                        // Las etiquetas tienen su propia capa.
                        is com.personal.laserplan.geometry.bim.BimTag -> Unit
                        // Los ejes se dibujan aparte, en todas las plantas.
                        is com.personal.laserplan.geometry.bim.BimGridLine -> Unit
                        // Los textos se dibujan en su propia capa.
                        is BimDraftingText -> Unit
                    }
                }

                val selectedSegments = state.selectedWallId?.takeIf { state.document.wall(it) != null }
                    ?.let { BimWallRuns.of(state.document, it).wallIds.map { id -> id.value }.toSet() }.orEmpty()
                if (viewScreen == null) {
                    planView?.let { drawPlanCut(state, it, surfaceColor, primaryColor, selectedSegments) }
                    // En el modelo, la puerta enseña hacia dónde abre al elegirla.
                    state.selectedOpeningId?.let(state.document::opening)?.let { chosen ->
                        drawSheetItems(
                            state, BimProjectedDrawing.onPaper(BimPlanSheetBuilder.swing(state.document, chosen), 1.0), 1.0
                        )
                    }
                } else {
                    if (!solidRoofs) drawSheetItems(state, viewScreen.items, viewScreen.view.scale.toDouble())
                    (if (symbols != null) planView else roofScreen?.roofs)?.let {
                        drawPlanSelection(state, it, primaryColor, selectedSegments)
                    }
                }

                if (showRooms) projection?.spaces?.forEach { space ->
                    val path = Path().apply { addModelRing(this, camera, space.boundary, width, height) }
                    drawPath(path, Color(0xFF4F8A72), style = Stroke(width = 1.5f))
                }

                state.openingPreview?.let {
                    drawOpening(state, it, surfaceColor, primaryColor)
                    drawSheetItems(
                        state, BimProjectedDrawing.onPaper(BimPlanSheetBuilder.swing(state.document, it), 1.0), 1.0
                    )
                }
                drawElementDrag(state, primaryColor)
                drawOutlines(state, viewModel, textMeasurer, primaryColor, own = !solidRoofs)
                state.separatorStart?.let {
                    val p = camera.modelToScreen(it, width, height)
                    drawCircle(primaryColor, 7f, Offset(p.xPx.toFloat(), p.yPx.toFloat()))
                }
                if (showRooms &&
                    viewModel.openDrawingView()?.hiddenCategories?.contains(BimPrintCategory.ROOMS) != true
                ) {
                    drawRooms(state, roomFaces, textMeasurer, inkColor, primaryColor, errorColor)
                }

                val hidden = state.hiddenIds
                val shownNodes = if (hidden.isEmpty()) null else state.document.walls()
                    .filter { it.id.value !in hidden }.flatMap { listOf(it.startNodeId, it.endNodeId) }.toSet()
                if (viewScreen == null) state.document.nodes().filter {
                    it.levelId == state.activeLevelId && (shownNodes == null || it.id in shownNodes)
                }.forEach { node ->
                    val p = camera.modelToScreen(node.position, width, height)
                    drawCircle(Color(0xFF344054), 3.5f, Offset(p.xPx.toFloat(), p.yPx.toFloat()))
                }

                highlightedWalls(state).forEach { wallId ->
                    val wall = state.document.wall(wallId) ?: return@forEach
                    val from = state.document.node(wall.startNodeId)?.position ?: return@forEach
                    val to = state.document.node(wall.endNodeId)?.position ?: return@forEach
                    drawModelLine(camera, from, to, width, height, hostColor, 6f)
                }
                (state.previewCandidate as? BimConnectionCandidate.WallAxisPoint)?.let { candidate ->
                    val marker = camera.modelToScreen(candidate.point, width, height)
                    drawCircle(hostColor, 10f, Offset(marker.xPx.toFloat(), marker.yPx.toFloat()))
                }

                state.snapCandidate?.takeIf { it.kind == BimSnapKind.TRACKING }?.let { candidate ->
                    // Guía hasta el punto con el que se está alineando.
                    val anchors = state.document.nodes().filter { it.levelId == state.activeLevelId }
                        .map { it.position } + listOfNotNull(state.pendingWallStart)
                    val to = candidate.point
                    listOfNotNull(
                        anchors.firstOrNull { it != to && it.xMm == to.xMm },
                        anchors.firstOrNull { it != to && it.yMm == to.yMm }
                    ).forEach { anchor ->
                        val a = camera.modelToScreen(anchor, width, height)
                        val b = camera.modelToScreen(to, width, height)
                        drawLine(
                            primaryColor, Offset(a.xPx.toFloat(), a.yPx.toFloat()),
                            Offset(b.xPx.toFloat(), b.yPx.toFloat()), 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f))
                        )
                    }
                }

                state.snapCandidate?.let { candidate ->
                    val marker = camera.modelToScreen(candidate.point, width, height)
                    drawSnapMarker(candidate.kind, Offset(marker.xPx.toFloat(), marker.yPx.toFloat()), primaryColor)
                }

                state.pendingWallStart?.let { pending ->
                    val p = camera.modelToScreen(pending, width, height)
                    drawCircle(primaryColor, 7f, Offset(p.xPx.toFloat(), p.yPx.toFloat()))
                    state.previewPoint?.let { preview ->
                        // Contorno del muro que se creará, a un lado de la línea marcada.
                        val (a, b) = BimWallReferenceBuilder.axis(
                            pending, preview, state.wallReference, state.drawingThicknessMm
                        )
                        val length = a.distanceTo(b)
                        if (length > 0.0) {
                            val half = state.drawingThicknessMm / 2.0
                            val nx = -(b.yMm - a.yMm) / length * half
                            val ny = (b.xMm - a.xMm) / length * half
                            val ring = listOf(
                                BimPoint2(a.xMm + nx, a.yMm + ny), BimPoint2(b.xMm + nx, b.yMm + ny),
                                BimPoint2(b.xMm - nx, b.yMm - ny), BimPoint2(a.xMm - nx, a.yMm - ny)
                            )
                            ring.indices.forEach {
                                drawModelLine(camera, ring[it], ring[(it + 1) % 4], width, height, primaryColor, 1.5f)
                            }
                        }
                        val end = camera.modelToScreen(preview, width, height)
                        drawLine(
                            primaryColor,
                            Offset(p.xPx.toFloat(), p.yPx.toFloat()),
                            Offset(end.xPx.toFloat(), end.yPx.toFloat()),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                        )
                    }
                }
                }
                loupeScene[0] = scene
                scene()
                drawToolPreview(state, primaryColor)
                drawWallHandles(state, primaryColor)
            }
            BimDimensionLayer(state, canvasSize)
            BimTagLayer(state, canvasSize)
            BimTextLayer(state, canvasSize)
            if (state.activeTool == BimEditorTool.AREA) BimPrintAreaLayer(state, areaDraft, canvasSize)
            BimViewFrame(viewModel, state, canvasSize, surfaceColor, primaryColor)
            // Mientras se arrastra, las cifras se retiran para dejar ver lo que se mueve.
            if (state.activeTool == BimEditorTool.SELECT && state.wallDrag == null && dragFinger == null) BimTapDimensions(state, viewModel, canvasSize)
            // Mira y lupa van por encima de cotas, textos y del velo de la vista.
            aimFinger?.let { finger ->
                val measurer = rememberTextMeasurer()
                val labelStyle = MaterialTheme.typography.labelLarge
                Canvas(Modifier.matchParentSize().clipToBounds()) {
                    val shown = state.previewPoint ?: return@Canvas
                    val scene = loupeScene[0] ?: return@Canvas
                    if (!BimViewportTransform.hasRenderableArea(size.width.toDouble(), size.height.toDouble())) return@Canvas
                    val target = state.viewport.modelToScreen(shown, size.width.toDouble(), size.height.toDouble())
                    drawAimAndLoupe(finger, Offset(target.xPx.toFloat(), target.yPx.toFloat()), primaryColor) {
                        scene()
                        state.dimensionPreviews().forEach {
                            drawDimensionLine(state, it, primaryColor, measurer, labelStyle)
                        }
                    }
                }
            }
            dragFinger?.let { finger ->
                Canvas(Modifier.matchParentSize().clipToBounds()) {
                    val scene = loupeScene[0] ?: return@Canvas
                    drawAimAndLoupe(finger, finger, primaryColor) { scene() }
                }
            }
            if (aimFinger != null || dragFinger != null) Unit
            else if (state.openView != null) Column(
                Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BimViewBar(viewModel, onSheet)
                    BimHiddenEye(state, viewModel, { visibilityOpen = true })
                }
                openDrawing?.takeIf { it.kind == BimViewKind.ARCHITECTURE || it.kind == BimViewKind.ROOF }
                    ?.let { view ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BimRangeButton(
                                if (view.kind == BimViewKind.ROOF) BimPlanCut.ROOFS else BimPlanCut.LEVEL,
                                state.cutHeightMm
                            ) { viewModel.selectWall(null); rangeOpen = true }
                            BimDetailChooser(view.detail) { chosen ->
                                viewModel.changeView { it.copy(detail = chosen) }
                            }
                        }
                    }
            }
            else Row(
                Modifier.align(Alignment.TopStart).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                BimRangeButton(planCut, state.cutHeightMm) { viewModel.selectWall(null); rangeOpen = true }
                BimDetailChooser(planDetail) { planDetail = it }
                BimHiddenEye(state, viewModel, { visibilityOpen = true })
            }
            if (rangeInfo != null && aimFinger == null && dragFinger == null) {
                val missing = BimViewRanges.missing(
                    state.document, rangeTarget.kind, rangeTarget.levelId, rangeTarget.range, rangeInfo.extents
                )
                if (rangeOpen) {
                    val level = state.document.level(rangeTarget.levelId)
                    BimRangePanel(
                        "Rango · " + (openDrawing?.name
                            ?: if (planCut == BimPlanCut.LEVEL) level?.name.orEmpty() else planCut.title),
                        rangeTarget,
                        BimViewRanges.automatic(
                            state.document, rangeTarget.kind, rangeTarget.levelId, state.generalCutHeightMm,
                            rangeInfo.extents
                        ),
                        level?.elevationMm ?: 0.0,
                        state.document.levels().map { it.name to it.elevationMm },
                        rangeInfo.boxes,
                        onChange = { viewModel.setViewRange(rangeTarget, it) },
                        onClose = { rangeOpen = false },
                        modifier = Modifier.align(Alignment.BottomCenter).zIndex(2f).padding(
                            start = 6.dp, end = 6.dp,
                            bottom = with(LocalDensity.current) { overlayHeight.toDp() } + 4.dp
                        )
                    )
                }
                if (missing.isNotEmpty()) FilledTonalButton(
                    onClick = {
                        viewModel.setViewRange(
                            rangeTarget,
                            BimViewRanges.including(
                                state.document, rangeTarget.levelId, rangeTarget.range, missing, rangeInfo.extents
                            )
                        )
                    },
                    modifier = Modifier.align(Alignment.TopStart).zIndex(1f)
                        .padding(start = 6.dp, top = if (state.openView != null) 112.dp else 60.dp)
                        .heightIn(min = 48.dp).testTag("range-missing")
                ) { Text(missingLabel(state.document, missing)) }
            }
            BimPickChip(
                state, viewModel,
                Modifier.align(Alignment.TopEnd).zIndex(1f).padding(
                    top = if (state.openView != null) 112.dp else 60.dp, end = 6.dp
                )
            )
            if (aimFinger == null && dragFinger == null && state.axis == null && state.outline == null) toolGuide(state)?.let {
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).padding(
                        top = if (state.openView != null) 112.dp else 60.dp,
                        start = 12.dp, end = 12.dp
                    )
                        .testTag("bim-tool-guide"),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(it, Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge)
                }
            }
            if (aimFinger == null && dragFinger == null) state.openingPreview?.let {
                BimOpeningReadout(state.document, it, Modifier.align(Alignment.TopCenter).padding(8.dp))
            }
            }
            if (state.projection == null && state.projectionError == null) {
                Text(
                    "Preparando vista…",
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            // Lo que se puede tocar después de soltar va junto a la ficha, al alcance del pulgar.
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = with(LocalDensity.current) { overlayHeight.toDp() } + 4.dp)
                    .zIndex(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (aimFinger == null && dragFinger == null && vertical == null) BimMoveChip(viewModel)
                BimNotice(state, Modifier)
            }
            // Los paneles flotan sobre el lienzo: su tamaño no cambia y el plano no se mueve.
            // Se hace invisible sin salir de la composición: no pierde su estado ni mueve el plano.
            val drawing = aimFinger != null || dragFinger != null || state.wallDrag != null ||
                state.elementPreview != null || moving3d && placing3d
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .onSizeChanged { overlayHeight = it.height }
                    .alpha(if (drawing) 0f else 1f)
                    .testTag(if (drawing) "bim-bottom-bar-hidden" else "bim-bottom-bar"),
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 1.dp
            ) {
                Column(
                    // Nunca más de la mitad larga de la pantalla: el modelo se sigue viendo.
                    modifier = Modifier.heightIn(max = max(320f, LocalConfiguration.current.screenHeightDp * 0.55f).dp)
                        .verticalScroll(rememberScrollState()).padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.storageError?.let {
                        Text("Edición bloqueada: " + it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    state.loadWarning?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    state.projectionError?.let {
                        Text("No se pudo derivar la planta: " + it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    state.editingTypeId?.let(state.document::wallType)?.let { type ->
                        BimWallTypeEditor(state.document, type, viewModel)
                        return@Column
                    }
                    state.editingStyleId?.let(state.document::openingStyle)?.let { style ->
                        BimOpeningStyleEditor(style, viewModel)
                        return@Column
                    }
                    state.editingSlabTypeId?.let(state.document::slabType)?.let { type ->
                        BimSlabTypeEditor(state.document, type, viewModel)
                        return@Column
                    }
                    // Al primer toque, nombre y acciones; las propiedades se abren aparte.
                    // Sin planta debajo, la ficha se abre como en 3D.
                    val upright = view3d || vertical != null
                    val selecting = upright && !details3d || !upright && state.activeTool == BimEditorTool.SELECT
                    val unopened = selecting && when {
                        upright -> true
                        state.selectedOpeningId != null -> state.selectedOpeningId.value != state.detailsId
                        state.selectedElementId != null -> state.selectedElementId.value != state.detailsId
                        state.selectedSlabId != null -> state.selectedSlabId.value != state.detailsId
                        else -> state.selectedWallId != null && !state.propertiesOpen
                    }
                    val foundation = state.selectedFoundation?.takeIf { !upright || unopened }
                    val hasCard = unopened && (state.selectedOpeningId != null || state.selectedWallId != null ||
                        state.selectedSlabId != null || state.selectedElementId != null) || foundation != null ||
                        // Eligiendo varios no queda nada seleccionado, pero su ficha sigue.
                        selecting && state.group != null
                    if (hasCard) {
                        BimSelectionCard(state, viewModel, canGroup = !upright) {
                            when {
                                state.selectedFoundation != null -> editingFoundation = true
                                upright -> {
                                    details3d = true
                                    viewModel.openSelectionDetails()
                                }
                                else -> viewModel.openSelectionDetails()
                            }
                        }
                        return@Column
                    }
                    val edited = state.selectedWallId?.takeIf {
                        state.propertiesOpen && state.activeTool == BimEditorTool.SELECT
                    }?.let { state.document.wall(it) }
                    if (edited != null) {
                        // Con un objeto tocado solo se ven sus propiedades.
                        WallPropertiesPanel(state, edited, viewModel)
                        return@Column
                    }
                    val opening = state.selectedOpeningId
                        ?.takeIf { state.activeTool == BimEditorTool.SELECT && (upright || it.value == state.detailsId) }
                        ?.let(state.document::opening)
                    if (opening != null) {
                        BimOpeningProperties(state, opening, viewModel)
                        return@Column
                    }
                    val room = state.selectedSpaceId?.takeIf { state.activeTool == BimEditorTool.SELECT }
                        ?.let(state.document::space)
                    if (room != null) {
                        BimRoomProperties(state, room, roomFaces, viewModel)
                        return@Column
                    }
                    val element = state.selectedElementId
                        ?.takeIf { state.activeTool == BimEditorTool.SELECT && (upright || it.value == state.detailsId) }
                        ?.let(state.document::element)
                    if (element != null) {
                        BimElementProperties(state.document, element, viewModel)
                        return@Column
                    }
                    val slab = state.selectedSlabId
                        ?.takeIf { state.activeTool == BimEditorTool.SELECT && (upright || it.value == state.detailsId) }
                        ?.let(state.document::slab)
                    if (slab != null) {
                        BimSlabProperties(state.document, slab, viewModel)
                        return@Column
                    }
                    if (vertical != null) {
                        if (state.activeTool == BimEditorTool.OPENING) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Toca un muro donde va el hueco.",
                                    modifier = Modifier.weight(1f).padding(8.dp),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Button(
                                    onClick = { viewModel.setTool(BimEditorTool.SELECT) },
                                    modifier = Modifier.testTag("vertical-done")
                                ) { Text("Listo") }
                            }
                            BimOpeningOptions(state, viewModel)
                            return@Column
                        }
                        Text(
                            "Toca un elemento para cambiarlo; arrastra una puerta o ventana ya elegida.",
                            modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.labelMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple("Puerta", BimOpeningType.DOOR, "vertical-door"),
                                Triple("Ventana", BimOpeningType.WINDOW, "vertical-window"),
                                Triple("Paso", BimOpeningType.PASSAGE, "vertical-passage")
                            ).forEach { (label, type, tag) ->
                                OutlinedButton(
                                    onClick = {
                                        viewModel.setOpeningType(type)
                                        viewModel.setTool(BimEditorTool.OPENING)
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(tag),
                                    contentPadding = PaddingValues(horizontal = 2.dp)
                                ) { Text(label, maxLines = 1) }
                            }
                            OutlinedButton(
                                onClick = { editingLevels = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vertical-levels"),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) { Text("Niveles", maxLines = 1) }
                        }
                        return@Column
                    }
                    if (view3d && state.activeTool == BimEditorTool.OPENING) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Apunta a un muro y suelta. Dos dedos mueven; gira con el cubo.",
                                modifier = Modifier.weight(1f).padding(8.dp),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Button(
                                onClick = { viewModel.setTool(BimEditorTool.SELECT) },
                                modifier = Modifier.testTag("bim-3d-done")
                            ) { Text("Listo") }
                        }
                        BimOpeningOptions(state, viewModel)
                        return@Column
                    }
                    if (view3d && state.activeTool == BimEditorTool.WALL) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Apunta al suelo y suelta en cada punto. Dos dedos mueven; gira con el cubo.",
                                modifier = Modifier.weight(1f).padding(8.dp),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Button(
                                onClick = { viewModel.setTool(BimEditorTool.SELECT) },
                                modifier = Modifier.testTag("bim-3d-done")
                            ) { Text(if (state.pendingWallStart != null) "Cancelar" else "Listo") }
                        }
                        state.pendingConnection?.let { ConnectionPanel(state, it, viewModel) }
                        if (state.pendingConnection == null) BimWallOptions(state, viewModel)
                        return@Column
                    }
                    if (view3d && state.activeTool == BimEditorTool.COLUMN) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Apunta al suelo y suelta. Dos dedos mueven; gira con el cubo.",
                                modifier = Modifier.weight(1f).padding(8.dp),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Button(
                                onClick = { viewModel.setTool(BimEditorTool.SELECT) },
                                modifier = Modifier.testTag("bim-3d-done")
                            ) { Text("Listo") }
                        }
                        return@Column
                    }
                    if (view3d && state.activeTool == BimEditorTool.OBJECT) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Apunta al suelo y suelta. Dos dedos mueven; gira con el cubo.",
                                modifier = Modifier.weight(1f).padding(8.dp),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Button(
                                onClick = { viewModel.setTool(BimEditorTool.SELECT) },
                                modifier = Modifier.testTag("bim-3d-done")
                            ) { Text("Listo") }
                        }
                        BimObjectPicker(state, viewModel)
                        return@Column
                    }
                    if (view3d) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Un dedo gira; dos mueven y acercan.",
                                modifier = Modifier.weight(1f).padding(8.dp),
                                style = MaterialTheme.typography.labelMedium
                            )
                            TextButton(
                                onClick = { viewModel.setTool(BimEditorTool.OBJECT) },
                                modifier = Modifier.testTag("bim-3d-object")
                            ) { Text("Objeto") }
                            Button(onClick = { camera3d = null }) { Text("Ajustar") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.setTool(BimEditorTool.WALL) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bim-3d-wall"),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) { Text("Muro", maxLines = 1) }
                            OutlinedButton(
                                onClick = { viewModel.setTool(BimEditorTool.COLUMN) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bim-3d-column"),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) { Text("Pilar", maxLines = 1) }
                            listOf(
                                Triple("Puerta", BimOpeningType.DOOR, "bim-3d-door"),
                                Triple("Ventana", BimOpeningType.WINDOW, "bim-3d-window"),
                                Triple("Paso", BimOpeningType.PASSAGE, "bim-3d-passage")
                            ).forEach { (label, type, tag) ->
                                OutlinedButton(
                                    onClick = {
                                        viewModel.setOpeningType(type)
                                        viewModel.setTool(BimEditorTool.OPENING)
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(tag),
                                    contentPadding = PaddingValues(horizontal = 2.dp)
                                ) { Text(label, maxLines = 1) }
                            }
                        }
                        return@Column
                    }
                    if (state.activeTool == BimEditorTool.SELECT && state.selectedSeparatorId != null &&
                        state.document.draftingItems().any { it.id == state.selectedSeparatorId }
                    ) {
                        Row {
                            Text("Línea divisoria", modifier = Modifier.weight(1f).padding(12.dp))
                            TextButton(onClick = viewModel::deleteSelectedSeparator) {
                                Text("Borrar", color = MaterialTheme.colorScheme.error)
                            }
                            TextButton(onClick = { viewModel.selectSeparator(null) }) { Text("Cerrar") }
                        }
                        return@Column
                    }
                    if (state.activeTool == BimEditorTool.SELECT && state.selectedDimensionId != null) {
                        val selected = state.document.draftingItems()
                            .firstOrNull { it.id == state.selectedDimensionId } as? BimDimensionLine
                        if (selected != null) {
                            BimDimensionProperties(state, selected, viewModel)
                            return@Column
                        }
                    }
                    if (state.selectedTextId != null || state.textPoint != null) {
                        BimTextPanel(state, viewModel)
                        if (state.activeTool == BimEditorTool.SELECT) return@Column
                    }
                    state.pendingConnection?.let { ConnectionPanel(state, it, viewModel) }
                    if (state.activeTool == BimEditorTool.DIMENSION) BimDimensionOptions(state, viewModel)
                    if (state.activeTool == BimEditorTool.TAG) BimTagOptions(state, viewModel)
                    if (state.activeTool == BimEditorTool.AREA) {
                        BimPrintAreaOptions(state, viewModel, aligningArea, { aligningArea = it }, onPlan)
                    }
                    if (state.activeTool == BimEditorTool.ROOM) BimRoomOptions(state, viewModel)
                    if (state.activeTool == BimEditorTool.SLAB || state.activeTool == BimEditorTool.ROOF ||
                        state.activeTool == BimEditorTool.CEILING
                    ) {
                        FilterChip(
                            selected = state.freeContour, onClick = viewModel::toggleFreeContour,
                            label = { Text("Sin muros (2 esquinas)") }
                        )
                    }
                    if (state.activeTool == BimEditorTool.ROOF) {
                        BimSlabTypeSelector(
                            state.document, state.roofTypeId, viewModel, viewModel::chooseRoofType, roof = true
                        )
                    }
                    if (state.activeTool == BimEditorTool.SLAB) {
                        BimSlabTypeSelector(state.document, state.slabTypeId, viewModel, viewModel::chooseSlabType)
                    }
                    if (state.activeTool == BimEditorTool.OPENING) BimOpeningOptions(state, viewModel)
                    if (state.activeTool == BimEditorTool.OBJECT) BimObjectPicker(state, viewModel)

                    if (state.activeTool == BimEditorTool.WALL && state.pendingConnection == null) {
                        BimWallOptions(state, viewModel)
                    }

                    if (aidsOpen) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            tonalElevation = 1.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = state.snapEnabled,
                                        onClick = viewModel::toggleSnap,
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Snap") }
                                    )
                                    FilterChip(
                                        selected = state.orthoEnabled,
                                        onClick = viewModel::toggleOrtho,
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Orto") }
                                    )
                                    FilterChip(
                                        selected = state.cornerSnapEnabled,
                                        onClick = viewModel::toggleCornerSnap,
                                        modifier = Modifier.weight(1f),
                                        label = { Text("L 90°") }
                                    )
                                    FilterChip(
                                        selected = state.gridSnapEnabled,
                                        onClick = viewModel::toggleGridSnap,
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Rejilla") }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = state.polarEnabled,
                                        onClick = viewModel::togglePolar,
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Polar") }
                                    )
                                    OutlinedButton(
                                        onClick = viewModel::cyclePolarStep,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text("Paso ${state.polarStepDegrees.toInt()}°") }
                                    BimSnapMenu(state, viewModel, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    BimToolBar(
                        state, viewModel, aidsOpen, { aidsOpen = it }, onPlan, onSheets,
                        onSchedule = { scheduleOpen = true },
                        onFit = { fit() }
                    )
                }
            }
        }
    }
}

/** Punto del modelo de lo que está tocado, para que la ficha no lo tape. */
private fun selectionPoint(state: BimEditorUiState): BimPoint2? {
    val document = state.document
    state.selectedElementId?.let(document::element)?.let { return it.location }
    val opening = state.selectedOpeningId?.let(document::opening)
    val wall = opening?.let { document.wall(it.hostWallId) }
        ?: state.selectedWallId?.let(document::wall) ?: return null
    val start = document.node(wall.startNodeId)?.position ?: return null
    val end = document.node(wall.endNodeId)?.position ?: return null
    val length = start.distanceTo(end)
    val share = if (opening == null || length <= 0.0) 0.5
    else (opening.offsetFromStartMm + opening.widthMm / 2.0) / length
    return BimPoint2(start.xMm + (end.xMm - start.xMm) * share, start.yMm + (end.yMm - start.yMm) * share)
}

/** Aviso temporal de lo último que ha pasado; los errores de guardado no se ocultan. */
@Composable
private fun BimNotice(state: BimEditorUiState, modifier: Modifier) {
    val failed = state.saveStatus.startsWith("Error")
    var shown by remember { mutableStateOf<String?>(null) }
    // El primer mensaje es el de apertura: no interrumpe.
    val first = remember { state.message to state.messageSerial }
    LaunchedEffect(state.message, state.messageSerial) {
        val message = state.message
        // Tocar algo ya se ve en su ficha: no hace falta decirlo.
        val routine = message == "Sin selección." || message.endsWith(" seleccionado.") ||
            message.endsWith(" seleccionada.")
        shown = message.takeIf { it.isNotBlank() && !routine && (it to state.messageSerial) != first }
        delay(5000)
        shown = null
    }
    val text = if (failed) state.saveStatus else shown ?: return
    Surface(modifier.testTag("bim-notice"), tonalElevation = 6.dp, shadowElevation = 2.dp,
        shape = MaterialTheme.shapes.small) {
        Text(
            text, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), maxLines = 3,
            color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

private fun highlightedWalls(state: BimEditorUiState): Set<BimWallId> {
    val pending = state.pendingConnection
    val ends = if (pending != null) listOf(pending.start, pending.end) else listOfNotNull(state.pendingStart)
    val candidates = ends.filterIsInstance<BimWallEnd.Connected>().map { it.candidate to it.hostWallIds } +
        listOfNotNull(state.previewCandidate.takeIf { pending == null }).map { it to null }
    return candidates.flatMapTo(LinkedHashSet()) { (candidate, hosts) ->
        when (candidate) {
            is BimConnectionCandidate.WallAxisPoint -> listOf(candidate.wallId)
            is BimConnectionCandidate.WallAxisIntersection -> hosts?.takeIf { it.isNotEmpty() } ?: candidate.hostWallIds
            is BimConnectionCandidate.CollinearOverlap -> candidate.wallIds
            is BimConnectionCandidate.NotRepresentable -> candidate.wallIds
            is BimConnectionCandidate.ExistingNode -> emptyList()
            is BimConnectionCandidate.AmbiguousCoincidentNodes -> emptyList()
        }
    }
}

/** Describe la conexión pendiente y recoge las elecciones que no se infieren. */
@Composable
private fun ConnectionPanel(
    state: BimEditorUiState,
    pending: BimPendingConnection,
    viewModel: BimEditorViewModel
) {
    val ends = listOf(true to pending.start, false to pending.end)
    // Las elecciones que no se infieren deben estar hechas antes de confirmar.
    val ready = ends.all { (_, end) ->
        val connected = end as? BimWallEnd.Connected
        val candidate = connected?.candidate
        when (candidate) {
            is BimConnectionCandidate.WallAxisIntersection ->
                connected?.hostWallIds.orEmpty().toSet() == candidate.hostWallIds.toSet()
            is BimConnectionCandidate.AmbiguousCoincidentNodes -> connected?.survivorId != null
            else -> true
        }
    }
    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().testTag("connection-panel")) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ends.forEach { (atStart, end) ->
                val connected = end as? BimWallEnd.Connected ?: return@forEach
                val label = if (atStart) "Inicio" else "Final"
                when (val candidate = connected.candidate) {
                    is BimConnectionCandidate.WallAxisPoint -> Text(
                        "$label: dividir el muro resaltado a " + formatMillimeters(candidate.stationMm) +
                            " mm de su inicio.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    is BimConnectionCandidate.WallAxisIntersection -> {
                        val hosts = connected.hostWallIds.orEmpty()
                        Text("$label: cruce. Selecciona todos los anfitriones para dividirlos en el mismo nodo.", style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            candidate.hostWallIds.forEachIndexed { index, wallId ->
                                FilterChip(
                                    selected = wallId in hosts,
                                    onClick = { viewModel.toggleHostWall(atStart, wallId) },
                                    label = {
                                        Text("Muro " + (index + 1) + " · " +
                                            formatMillimeters(candidate.stationsMm[index]) + " mm")
                                    }
                                )
                            }
                        }
                    }
                    is BimConnectionCandidate.AmbiguousCoincidentNodes -> {
                        Text(
                            "$label: hay varios nodos en este punto. Elige cuál se conserva; los demás se unen a él.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            candidate.nodeIds.forEachIndexed { index, nodeId ->
                                val walls = state.document.walls().count {
                                    it.startNodeId == nodeId || it.endNodeId == nodeId
                                }
                                FilterChip(
                                    selected = connected.survivorId == nodeId,
                                    onClick = { viewModel.chooseSurvivorNode(atStart, nodeId) },
                                    label = { Text("Nodo " + (index + 1) + " · $walls muros") }
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = viewModel::confirmConnection,
                    enabled = ready,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Confirmar conexión") }
                OutlinedButton(
                    onClick = viewModel::cancelConnection,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Descartar") }
            }
        }
    }
}

@Composable
private fun WallPropertiesPanel(
    state: BimEditorUiState,
    wall: BimWall,
    viewModel: BimEditorViewModel
) {
    // Longitud del muro entero, no del tramo tocado.
    val length = runCatching { BimWallRuns.of(state.document, wall.id).lengthMm }.getOrDefault(0.0)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var lengthText by remember(wall.id, length) { mutableStateOf(formatMillimeters(length)) }
    val thicknessSource = state.document.parameterProvenance().firstOrNull {
        it.elementId == wall.id.value && it.parameterId == BimNumericParameterIds.WALL_THICKNESS
    }?.sourceDecimal
    val heightSource = state.document.parameterProvenance().firstOrNull {
        it.elementId == wall.id.value && it.parameterId == BimNumericParameterIds.WALL_HEIGHT
    }?.sourceDecimal
    val initialThicknessText = thicknessSource ?: formatMillimeters(wall.thicknessMm)
    val initialHeightText = heightSource ?: formatMillimeters(wall.heightMm)
    var thicknessText by remember(wall.id, wall.thicknessMm, thicknessSource) {
        mutableStateOf(initialThicknessText)
    }
    var heightText by remember(wall.id, wall.heightMm, heightSource) {
        mutableStateOf(initialHeightText)
    }

    var moveText by remember { mutableStateOf("100") }

    val canMerge = remember(state.document, state.activeLevelId) {
        BimWallRuns.mergeAlignedCommand(state.document, state.activeLevelId) != null
    }
    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Muro (mm)",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { viewModel.selectWall(null) }) { Text("Cerrar") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BimNumberField(
                    value = lengthText,
                    onValueChange = { lengthText = it },
                    modifier = Modifier.weight(1f).testTag("wall-length-field"),
                    label = { Text("Longitud") }
                )
                BimNumberField(
                    value = thicknessText,
                    onValueChange = { thicknessText = it },
                    readOnly = wall.typeId != null,
                    modifier = Modifier.weight(1f).testTag("wall-thickness-field"),
                    label = { Text("Ancho") }
                )
                BimNumberField(
                    value = heightText,
                    onValueChange = { heightText = it },
                    modifier = Modifier.weight(1f).testTag("wall-height-field"),
                    label = { Text("Altura") }
                )
            }
            // Extremo que se desplaza al cambiar la longitud, nombrado como se ve en pantalla.
            var moveStart by remember(wall.id) { mutableStateOf<Boolean?>(null) }
            runCatching {
                val run = BimWallRuns.of(state.document, wall.id)
                val from = state.document.node(run.startNodeId)!!.position
                val to = state.document.node(run.endNodeId)!!.position
                val names = if (kotlin.math.abs(to.xMm - from.xMm) >= kotlin.math.abs(to.yMm - from.yMm)) {
                    if (to.xMm > from.xMm) "Izquierdo" to "Derecho" else "Derecho" to "Izquierdo"
                } else {
                    if (to.yMm > from.yMm) "Inferior" to "Superior" else "Superior" to "Inferior"
                }
                names to (moveStart ?: BimWallStretch.movesStartByDefault(state.document, wall.id))
            }.getOrNull()?.let { (names, start) ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Se mueve:", style = MaterialTheme.typography.labelMedium)
                    FilterChip(selected = start, onClick = { moveStart = true }, label = { Text(names.first) })
                    FilterChip(selected = !start, onClick = { moveStart = false }, label = { Text(names.second) })
                }
            }
            Button(
                onClick = {
                    // Sin editar el texto se conserva la longitud exacta, sin moverla por redondeo.
                    val lengthValue = if (lengthText == formatMillimeters(length)) length
                        else lengthText.toDoubleFlexible()
                    val thicknessValue = thicknessText.toDoubleFlexible()
                    val heightValue = heightText.toDoubleFlexible()
                    if (lengthValue != null && thicknessValue != null && heightValue != null) {
                        // Evita que el IME conserve una sesión de edición mientras el modelo
                        // actualiza externamente los valores controlados de los TextField.
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        viewModel.updateSelectedWall(
                            lengthValue, thicknessValue, heightValue,
                            thicknessText.takeIf { it != initialThicknessText },
                            heightText.takeIf { it != initialHeightText },
                            moveStart
                        )
                    } else {
                        viewModel.showMessage("Introduce valores numéricos válidos en milímetros.")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Aplicar propiedades") }
            if (remember(state.document, wall.id) { BimStoreys.trimmedHeight(state.document, wall) != null }) {
                Text(TRIMMED_WALL_WARNING, color = MaterialTheme.colorScheme.error)
            }
            BimSection("Tipo") {
            BimWallTypeSelector(state.document, wall.typeId, viewModel)
            wall.typeId?.let { typeId ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { viewModel.editWallType(typeId) }) { Text("Editar tipo") }
                    if (state.document.wallType(typeId)?.layers?.isNotEmpty() == true) {
                        TextButton(onClick = viewModel::flipSelectedWall) { Text("Voltear cara exterior") }
                    }
                }
            }
            }
            if (state.document.levels().size > 1) BimSection("Alturas") {
                val built = remember(state.document, wall.id) {
                    state.document.level(wall.levelId)?.let { level ->
                        BimStoreys.wallTop(state.document, wall, BimStoreys.shellsAbove(state.document, level)) -
                            level.elevationMm - wall.baseOffsetMm
                    } ?: wall.heightMm
                }
                if (built != wall.heightMm) {
                    Text("Altura en obra: " + formatMillimeters(built) + " mm")
                }
                BimTopChoice(state.document, wall.levelId, wall.topLink, wall.fixedHeight) { link, fixed ->
                    viewModel.setWallTop(wall.id, link, fixed)
                }
            }
            BimSection("Encuentros") {
                if (remember(state.document, wall.id) {
                        BimWallRuns.dominanceNodes(state.document, wall.id).isNotEmpty()
                    }
                ) {
                    OutlinedButton(
                        onClick = viewModel::toggleSelectedWallDominance,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (BimWallRuns.dominates(state.document, wall.id)) "Quitar prioridad en encuentros"
                            else "Este muro manda en sus encuentros"
                        )
                    }
                }
                if (canMerge && !state.migrationRequired && state.storageError == null) {
                    OutlinedButton(onClick = viewModel::mergeAlignedWalls, modifier = Modifier.fillMaxWidth()) {
                        Text("Unir tramos alineados de la planta")
                    }
                } else {
                    Text("No hay tramos alineados que unir.", style = MaterialTheme.typography.bodySmall)
                }
            }
            BimSection("Arranque") { BimWallBaseChoice(state.document, wall, viewModel) }
            BimSection("Zuncho") { BimRingBeamButton(wall, viewModel) }
            BimSection("Zapata corrida") {
                BimStripFootingButton(
                    wall, state.document.levels().firstNotNullOfOrNull { level ->
                        level.foundation?.strips?.firstOrNull { it.wallId == wall.id }
                    }, viewModel
                )
            }
            BimSection("Mover o borrar") {
                BimNumberField(
                    value = moveText,
                    onValueChange = { moveText = it },
                    modifier = Modifier.fillMaxWidth().testTag("wall-move-field"),
                    label = { Text("Distancia a mover") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("←", -1.0, 0.0), Triple("→", 1.0, 0.0),
                        Triple("↑", 0.0, 1.0), Triple("↓", 0.0, -1.0)
                    ).forEach { (arrow, x, y) ->
                        OutlinedButton(
                            onClick = {
                                val value = moveText.toDoubleFlexible()
                                if (value != null && value > 0.0) {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    viewModel.moveSelectedWall(x * value, y * value)
                                } else {
                                    viewModel.showMessage("Introduce una distancia positiva en milímetros.")
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wall-move-$arrow")
                        ) { Text(arrow) }
                    }
                }
                OutlinedButton(
                    onClick = viewModel::deleteSelectedWall,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Borrar muro", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

internal fun formatMillimeters(value: Double): String =
    DecimalFormat("0.###", DecimalFormatSymbols(Locale.US)).format(value)

private fun String.toDoubleFlexible(): Double? = trim().replace(',', '.').toDoubleOrNull()

private fun DrawScope.drawModelLine(
    camera: com.personal.laserplan.bim.presentation.BimViewportTransform,
    start: BimPoint2,
    end: BimPoint2,
    width: Double,
    height: Double,
    color: Color,
    strokeWidth: Float
) {
    val a = camera.modelToScreen(start, width, height)
    val b = camera.modelToScreen(end, width, height)
    drawLine(color, Offset(a.xPx.toFloat(), a.yPx.toFloat()), Offset(b.xPx.toFloat(), b.yPx.toFloat()), strokeWidth)
}

private fun addModelRing(
    path: Path,
    camera: com.personal.laserplan.bim.presentation.BimViewportTransform,
    points: List<BimPoint2>,
    width: Double,
    height: Double
) {
    if (points.isEmpty()) return
    points.forEachIndexed { index, point ->
        val p = camera.modelToScreen(point, width, height)
        if (index == 0) path.moveTo(p.xPx.toFloat(), p.yPx.toFloat())
        else path.lineTo(p.xPx.toFloat(), p.yPx.toFloat())
    }
    path.close()
}
