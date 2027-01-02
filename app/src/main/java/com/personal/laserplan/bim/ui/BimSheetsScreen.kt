package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.openVertical
import com.personal.laserplan.geometry.bim.BimViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.effectiveTitleBlock
import com.personal.laserplan.bim.plan.BimSheetRenderer
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.BimSheetKey
import com.personal.laserplan.bim.presentation.BimViewHistory
import com.personal.laserplan.bim.presentation.opensOnPlan
import com.personal.laserplan.bim.presentation.addViewNotes
import com.personal.laserplan.bim.presentation.setTitleBlock
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimPaper
import com.personal.laserplan.geometry.bim.BimPaperBox
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimSheet
import com.personal.laserplan.geometry.bim.BimSheetComposer
import com.personal.laserplan.geometry.bim.BimSheetSet
import com.personal.laserplan.geometry.bim.BimViewContent
import com.personal.laserplan.geometry.bim.BimWallDrawing
import com.personal.laserplan.geometry.bim.BimViewCatalog
import com.personal.laserplan.geometry.bim.BimViewKind
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Dibujo de [view] con la revisión actual; el que no ha cambiado se reutiliza. */
internal fun BimEditorViewModel.contentOf(
    document: BimDocument, cutHeightMm: Double, view: BimDrawingView, owned: Set<String>
): BimViewContent {
    val scales = sheets.textScales
    val cut = view.cutHeightMm ?: cutHeightMm
    val marks = if (view.kind == BimViewKind.ARCHITECTURE) {
        sheets.views.filter { it.kind == BimViewKind.SECTION }
    } else emptyList()
    // El nombre de una vista vertical no sale en su dibujo, pero el de una sección marca la planta.
    val key = BimSheetKey(view.copy(id = "", name = ""), document.revision, cut, owned, scales, marks)
    return sheetContents[key] ?: runCatching {
        val projection = if (view.kind == BimViewKind.ROOF || view.kind == BimViewKind.SITE || view.kind.isTable ||
                view.kind.isVertical) null else
            (BimPlanProjector.project(document, BimLevelId(view.levelId)) as? BimProjectionOutcome.Success)
                ?.projection
        BimSheetComposer.content(
            document, view, projection, cut, owned = owned, textScales = scales, sections = marks
        )
    }.getOrElse { BimViewContent(emptyList(), 60.0, 30.0, listOf("No se pudo dibujar «${view.name}»: ${it.message}")) }
        .also { content ->
            sheetContents.keys.removeIf { it.revision != document.revision }
            sheetContents[key] = content
        }
}

/** Vistas que se pueden añadir a una lámina, con el nombre que verá el usuario. */
private fun addable(state: BimEditorUiState, set: BimSheetSet): List<Pair<String, BimDrawingView>> {
    val levels = state.document.levels().sortedBy { it.elevationMm }
    fun fresh(name: String, kind: BimViewKind, levelId: String) =
        // La vista nueva de una planta nace con la altura de corte de esa planta.
        BimDrawingView(
            BimSheetSet.newId(), name, kind, levelId,
            cutHeightMm = state.levelCuts[levelId].takeIf { kind.opensOnPlan }
        )
    // Las vistas ya creadas se vuelven a colocar (y se comparten) en vez de repetirse.
    // Las vistas 3D no se colocan en láminas.
    val saved = set.views.filter { it.kind != BimViewKind.SPATIAL }.map {
        (if (set.usage(it.id) > 0) "Compartir «${it.name}»" else "Añadir «${it.name}»") + " (1:${it.scale})" to it
    }
    val names = set.views.map { it.name }.toSet()
    // Un área no guarda en qué planta se dibujó: se ofrece en cada una para que se elija.
    val areas = state.printViews.flatMap { area ->
        levels.map { level ->
            val suffix = if (levels.size > 1) " · ${level.name}" else ""
            "Área «${area.name}»$suffix" to BimDrawingView(
                BimSheetSet.newId(), area.name + suffix, BimViewKind.ARCHITECTURE, level.id.value,
                area.settings.scale, area.zone, area.rotationDegrees, area.hiddenCategories, area.hiddenIds,
                tags = area.settings.tags, cutHeightMm = state.levelCuts[level.id.value],
                walls = if (area.settings.hatched) BimWallDrawing.HATCHED else BimWallDrawing.SOLID
            )
        }
    }
    val automatic = BimViewCatalog.automatic(state.document, state.effectiveTitleBlock.northDegrees)
        .filter { entry -> set.view(entry.view.id) == null }
        .map { entry ->
            val label = when (entry.view.kind) {
                BimViewKind.ARCHITECTURE -> "Planta: " + entry.title
                BimViewKind.ROOF -> "Planta de cubiertas"
                BimViewKind.STRUCTURE -> "Estructura: " + state.document.level(BimLevelId(entry.view.levelId))?.name
                BimViewKind.CARPENTRY -> "Cuadro de carpintería: " +
                    state.document.level(BimLevelId(entry.view.levelId))?.name
                else -> entry.title
            }
            label to entry.view.copy(
                cutHeightMm = state.levelCuts[entry.view.levelId]
                    .takeIf { entry.view.kind == BimViewKind.ARCHITECTURE }
            )
        }
    return saved + (areas + automatic).filterNot { it.second.name in names }
}

/** Grupo con el que la vista sale en «+ Vista», en el mismo orden que el selector de vistas. */
private fun sheetGroup(view: BimDrawingView): BimViewGroup = when {
    view.kind.isTable -> BimViewGroup.TABLES
    view.kind == BimViewKind.ARCHITECTURE -> BimViewGroup.PLANS
    view.kind == BimViewKind.ROOF || view.kind == BimViewKind.FOUNDATION ||
        view.kind == BimViewKind.STRUCTURE -> BimViewGroup.STRUCTURE
    view.kind == BimViewKind.ELEVATION -> BimViewGroup.ELEVATIONS
    view.kind == BimViewKind.SECTION -> BimViewGroup.SECTIONS
    view.kind == BimViewKind.SITE -> BimViewGroup.SITE
    else -> BimViewGroup.OWN
}

/** Los cuatro alzados que se pueden crear desde la lista. */
internal fun elevationViews(state: BimEditorUiState): List<Pair<String, BimDrawingView>> =
    addable(state, BimSheetSet()).filter { it.second.kind == BimViewKind.ELEVATION }
        .map { (label, view) -> label to view.copy(id = BimSheetSet.newId()) }

/** Vistas nuevas que se pueden crear desde la lista: las que se editan sobre la planta. */
internal fun newViews(state: BimEditorUiState, set: BimSheetSet): List<Pair<String, BimDrawingView>> {
    // Sin las ya guardadas ni el filtro de nombres: aquí se crea siempre una nueva.
    val none = BimSheetSet()
    return addable(state, none).filter { it.second.kind.opensOnPlan }
        .map { (label, view) -> label to view.copy(id = BimSheetSet.newId()) }
}

/** Láminas del proyecto: varias vistas por hoja, cada una a su escala y colocada con el dedo. */
@Composable
internal fun BimSheetsScreen(
    viewModel: BimEditorViewModel,
    projectName: String,
    sheetId: String,
    onSheet: (String) -> Unit,
    /** Abre la vista colocada en esa posición de la lámina. */
    onOpen: (String, Int) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val state = viewModel.state
    val set = viewModel.sheets
    val document = state.document
    val cut = state.generalCutHeightMm
    val title = projectName.ifBlank { "Plano" }
    val sheet = set.sheet(sheetId) ?: set.sheets.firstOrNull()
    var selected by remember(sheet?.id) { mutableStateOf<Int?>(null) }
    var pending by remember(sheet?.id) { mutableStateOf<Pair<Int, BimDrawingView>?>(null) }
    var confirmDelete by remember(sheet?.id) { mutableStateOf(false) }
    var editingBlock by remember { mutableStateOf(false) }
    /** Sale de la lámina y deja el alzado o la sección en la pantalla principal. */
    fun stand(id: String) {
        viewModel.openVertical(id, sheet?.id)
        onClose()
    }
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val used = sheet?.placements?.mapNotNull { set.view(it.viewId) }.orEmpty().distinct()
    var contents by remember { mutableStateOf(mapOf<String, BimViewContent>()) }
    LaunchedEffect(used, document.revision, cut, set.views) {
        used.forEach { view ->
            val content = withContext(Dispatchers.Default) { viewModel.contentOf(document, cut, view, set.ownedIds) }
            contents = contents + (view.id to content)
        }
    }
    val drawn = used.associate { view ->
        view.id to (contents[view.id] ?: BimViewContent(emptyList(), 60.0, 30.0, listOf("Dibujando «${view.name}»…")))
    }
    val layers = remember(set, sheet, drawn, state.effectiveTitleBlock, title) {
        sheet?.let { BimSheetComposer.compose(set, it, drawn, state.effectiveTitleBlock, title) }.orEmpty()
    }
    val boxes = sheet?.placements?.mapNotNull { placement ->
        drawn[placement.viewId]?.let { BimPaperBox(placement.xMm, placement.yMm, it.widthMm, it.heightMm) }
    }.orEmpty()

    var problems by remember { mutableStateOf<List<String>?>(null) }
    // Deshace lo hecho en las láminas desde que se entró en ellas.
    val history = remember(viewModel) { BimViewHistory(viewModel) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val saved = withContext(Dispatchers.Default) {
                runCatching {
                    val pages = set.sheets.map { page ->
                        val needed = page.placements.mapNotNull { set.view(it.viewId) }.distinct()
                        BimSheetComposer.compose(
                            set, page, needed.associate { it.id to viewModel.contentOf(document, cut, it, set.ownedIds) },
                            state.effectiveTitleBlock, title
                        )
                    }
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { BimSheetRenderer.writePages(pages, it) }
                }.isSuccess
            }
            busy = false
            message = if (saved) "PDF guardado. Imprímelo al 100 % para conservar la escala."
            else "No se pudo guardar el PDF."
        }
    }

    fun launchSave() {
        runCatching { save.launch("$title láminas.pdf") }
            .onFailure { message = "No hay dónde guardar archivos en este dispositivo." }
    }

    /** Antes de guardar, avisa de lo que saldría mal en cualquiera de las láminas. */
    fun exportPdf() {
        message = null
        scope.launch {
            busy = true
            val found = withContext(Dispatchers.Default) {
                val needed = set.sheets.flatMap { it.placements }.mapNotNull { set.view(it.viewId) }.distinct()
                BimSheetComposer.problems(
                    set, needed.associate { it.id to viewModel.contentOf(document, cut, it, set.ownedIds) },
                    state.effectiveTitleBlock
                )
            }
            busy = false
            if (found.isEmpty()) launchSave() else problems = found
        }
    }

    fun apply(next: BimSheetSet) = history.record { viewModel.updateSheets(next) }

    /** Aplica [next] en todos los sitios donde está la vista. */
    fun applyEverywhere(index: Int, next: BimDrawingView) {
        val current = sheet ?: return
        apply(viewModel.sheets.edited(current.id, index, next, true))
    }

    /** Si la vista está en más sitios, el usuario decide antes de cambiarla. */
    fun change(index: Int, next: BimDrawingView) {
        val current = sheet ?: return
        val view = current.placements.getOrNull(index)?.let { set.view(it.viewId) } ?: return
        if (set.usage(view.id) > 1) pending = index to next
        else applyEverywhere(index, next)
    }

    fun add(view: BimDrawingView) {
        val current = sheet ?: return
        adding = false
        scope.launch {
            busy = true
            val content = withContext(Dispatchers.Default) { viewModel.contentOf(document, cut, view, set.ownedIds) }
            val spot = BimSheetComposer.freeSpot(
                current, boxes, content.widthMm, content.heightMm,
                BimSheetComposer.blockHeight(current, state.effectiveTitleBlock, title)
            )
            contents = contents + (view.id to content)
            apply(viewModel.sheets.placed(current.id, view, spot.xMm, spot.yMm))
            selected = current.placements.size
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("← Modelo") }
            Text("Láminas", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { selected = null; history.undo() }, enabled = history.canUndo) { Text("↶") }
            TextButton(onClick = { selected = null; history.redo() }, enabled = history.canRedo) { Text("↷") }
            Button(
                onClick = ::exportPdf,
                enabled = !busy && set.sheets.any { it.placements.isNotEmpty() }
            ) { Text("PDF") }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            set.sheets.forEach { item ->
                FilterChip(
                    selected = item.id == sheet?.id,
                    onClick = { onSheet(item.id) },
                    label = { Text(item.name) }
                )
            }
            TextButton(onClick = {
                val next = set.withNewSheet()
                apply(next)
                onSheet(next.sheets.last().id)
            }) { Text("+ Lámina") }
        }
        if (sheet == null) {
            Text(
                viewModel.sheetsError ?: "Crea una lámina y añade las vistas que quieras imprimir.",
                Modifier.padding(16.dp)
            )
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                TextButton(onClick = { adding = true }, enabled = !busy) { Text("+ Vista") }
                DropdownMenu(expanded = adding, onDismissRequest = { adding = false }) {
                    addable(state, set).groupBy { sheetGroup(it.second) }.toSortedMap().forEach { (group, views) ->
                        Text(
                            group.label, Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge
                        )
                        views.forEach { (label, view) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { add(view) })
                        }
                    }
                }
            }
            BimPaper.values().forEach { paper ->
                FilterChip(
                    selected = sheet.paper == paper,
                    onClick = { apply(set.changed(sheet.copy(paper = paper))) },
                    label = { Text(paper.name) }
                )
            }
            FilterChip(
                selected = sheet.landscape,
                onClick = { apply(set.changed(sheet.copy(landscape = !sheet.landscape))) },
                label = { Text("Apaisado") }
            )
            FilterChip(selected = editingBlock, onClick = { editingBlock = !editingBlock }, label = { Text("Cajetín") })
            TextButton(onClick = { confirmDelete = true }) {
                Text("Borrar lámina", color = MaterialTheme.colorScheme.error)
            }
        }
        if (editingBlock) {
            BimTitleBlockEditor(
                state.titleBlock, viewModel::setTitleBlock, Modifier.weight(1f), state.document.site.northDegrees
            ) { editingBlock = false }
            return@Column
        }
        SheetCanvas(
            sheet, layers, boxes, selected,
            onSelect = { selected = it },
            onMove = { index, x, y -> apply(set.moved(sheet.id, index, x, y)) },
            onOpen = { index ->
                val opened = sheet.placements.getOrNull(index)?.let { set.view(it.viewId) }
                if (opened?.kind?.isVertical == true) stand(opened.id)
                else if (opened?.kind?.opensOnPlan == true) onOpen(sheet.id, index)
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        val notes = listOfNotNull(viewModel.sheetsError, message, if (busy) "Preparando…" else null) +
            layers.drop(1).flatMapIndexed { index, layer ->
                val name = sheet.placements.getOrNull(index)?.let { set.view(it.viewId)?.name }
                layer.warnings + listOfNotNull(
                    if (layer.fits) null else "«$name» se sale del papel: reduce la escala o usa un papel mayor."
                )
            }
        notes.distinct().take(3).forEach { Text(it, style = MaterialTheme.typography.labelMedium) }
        val index = selected
        val view = index?.let { sheet.placements.getOrNull(it) }?.let { set.view(it.viewId) }
        if (index == null || view == null) {
            Text(
                "Un toque elige la vista y dos la abren. Arrástrala para colocarla.",
                style = MaterialTheme.typography.labelMedium
            )
        } else {
            Column(Modifier.heightIn(max = 170.dp).verticalScroll(rememberScrollState())) {
                val count = set.usage(view.id)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        view.name + if (count > 1) " · en $count sitios" else "",
                        style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f)
                    )
                    if (view.kind.opensOnPlan) TextButton(onClick = { onOpen(sheet.id, index) }) { Text("Abrir") }
                    if (view.kind.isVertical) TextButton(onClick = { stand(view.id) }) { Text("Ver") }
                    TextButton(onClick = { renaming = view.name }) { Text("Nombre") }
                    TextButton(onClick = {
                        selected = null
                        apply(set.removed(sheet.id, index))
                    }) { Text("Quitar") }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Una parcela necesita escalas más pequeñas que una planta.
                    val scales = if (view.kind == BimViewKind.SITE) listOf(100, 200, 500, 1000)
                    else BimPlanSettings.SCALES
                    if (!view.kind.isTable) scales.forEach { scale ->
                        FilterChip(
                            selected = view.scale == scale,
                            onClick = { if (view.scale != scale) change(index, view.copy(scale = scale)) },
                            label = { Text("1:$scale") }
                        )
                    }
                }
            }
        }
    }

    pending?.let { (index, next) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Esta vista está en más sitios") },
            text = { Text("¿Cambiarla solo aquí, en una copia, o en todos los sitios donde está?") },
            confirmButton = {
                TextButton(onClick = {
                    sheet?.let { current ->
                        // La copia recibe también sus propias cotas y textos.
                        set.detached(document, current.id, index)?.let { copy -> history.record {
                            viewModel.addViewNotes(copy.notes, "Vista duplicada.")
                            val own = copy.set.view(copy.viewId)!!
                            val before = current.placements.getOrNull(index)?.let { set.view(it.viewId) }
                            viewModel.updateSheets(
                                copy.set.withView(
                                    next.copy(
                                        id = own.id,
                                        // Un nombre escrito ahora es el de la copia.
                                        name = if (next.name != before?.name) next.name else own.name,
                                        draftingIds = own.draftingIds, levelNotes = own.levelNotes
                                    )
                                )
                            )
                        } }
                    }
                    pending = null
                }) { Text("Duplicar para esta lámina") }
            },
            dismissButton = {
                TextButton(onClick = {
                    applyEverywhere(index, next)
                    pending = null
                }) { Text("Cambiar en todas") }
            }
        )
    }
    problems?.let { found ->
        AlertDialog(
            onDismissRequest = { problems = null },
            title = { Text("Revisa antes de imprimir") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) { found.forEach { Text("• $it") } }
            },
            confirmButton = {
                TextButton(onClick = { problems = null; launchSave() }) { Text("Guardar igual") }
            },
            dismissButton = { TextButton(onClick = { problems = null }) { Text("Cancelar") } }
        )
    }
    renaming?.let { text ->
        val index = selected
        val view = index?.let { sheet?.placements?.getOrNull(it) }?.let { set.view(it.viewId) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Nombre de la vista") },
            text = {
                OutlinedTextField(
                    value = text, onValueChange = { renaming = it }, singleLine = true,
                    modifier = Modifier.testTag("sheet-view-name")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (index != null && view != null) change(index, view.copy(name = text.trim()))
                        renaming = null
                    },
                    enabled = text.isNotBlank()
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancelar") } }
        )
    }
    if (confirmDelete && sheet != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar «${sheet.name}»?") },
            text = { Text("El edificio no cambia.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    apply(set.withoutSheet(sheet.id))
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
    }
}

/** La hoja en pantalla: tocar elige, arrastrar una vista la mueve y el resto desplaza o amplía. */
@Composable
private fun SheetCanvas(
    sheet: BimSheet,
    layers: List<com.personal.laserplan.geometry.bim.BimPlanSheet>,
    boxes: List<BimPaperBox>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    onMove: (Int, Double, Double) -> Unit,
    onOpen: (Int) -> Unit,
    modifier: Modifier
) {
    var zoom by remember(sheet.id) { mutableStateOf(1f) }
    var pan by remember(sheet.id) { mutableStateOf(Offset.Zero) }
    var dragged by remember(sheet.id) { mutableStateOf<Pair<Int, BimPoint2>?>(null) }
    fun unit(width: Float, height: Float) =
        (min(width / sheet.widthMm, height / sheet.heightMm) * 0.95 * zoom).toFloat()
    fun origin(width: Float, height: Float): Offset {
        val unit = unit(width, height)
        return Offset(
            (width - sheet.widthMm * unit).toFloat() / 2f + pan.x,
            (height - sheet.heightMm * unit).toFloat() / 2f + pan.y
        )
    }
    val currentBoxes by rememberUpdatedState(boxes)
    val currentSelect by rememberUpdatedState(onSelect)
    val currentMove by rememberUpdatedState(onMove)
    val currentOpen by rememberUpdatedState(onOpen)
    var lastTap by remember(sheet.id) { mutableStateOf<Pair<Int, Long>?>(null) }

    Canvas(
        modifier.clipToBounds().background(Color(0xFF9AA0A6)).testTag("sheet-canvas")
            .pointerInput(sheet) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val width = size.width.toFloat()
                    val height = size.height.toFloat()
                    val paper = (down.position - origin(width, height)) / unit(width, height)
                    val hit = currentBoxes.indexOfLast { it.contains(BimPoint2(paper.x.toDouble(), paper.y.toDouble())) }
                        .takeIf { it >= 0 }
                    var total = Offset.Zero
                    var moved = false
                    var pinched = false
                    var spot: BimPoint2? = null
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        val drag = event.calculatePan()
                        if (fingers >= 2) {
                            pinched = true
                            dragged = null
                            val next = (zoom * event.calculateZoom()).coerceIn(0.5f, 12f)
                            val centre = Offset(width / 2f, height / 2f)
                            val centroid = event.calculateCentroid(useCurrent = false)
                            // El punto entre los dedos se queda en su sitio.
                            pan = centroid - centre - (centroid - centre - pan) * (next / zoom) + drag
                            zoom = next
                        } else if (fingers == 1 && !pinched) {
                            total += drag
                            if (!moved && total.getDistance() > viewConfiguration.touchSlop) moved = true
                            if (moved) {
                                val box = hit?.let(currentBoxes::getOrNull)
                                if (hit == null || box == null) {
                                    pan += drag
                                } else {
                                    val unit = unit(width, height)
                                    val free = box.copy(
                                        xMm = (box.xMm + total.x / unit).coerceIn(0.0, sheet.widthMm - 10.0),
                                        yMm = (box.yMm + total.y / unit).coerceIn(0.0, sheet.heightMm - 10.0)
                                    )
                                    val others = currentBoxes.filterIndexed { i, _ -> i != hit }
                                    val snapped = BimSheetComposer.snapped(free, others, 2.0)
                                    spot = snapped
                                    dragged = hit to BimPoint2(snapped.xMm - box.xMm, snapped.yMm - box.yMm)
                                }
                            }
                        }
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    val target = spot
                    if (!moved && !pinched) {
                        currentSelect(hit)
                        val now = System.currentTimeMillis()
                        val previous = lastTap
                        lastTap = hit?.let { it to now }
                        if (hit != null && previous != null && previous.first == hit &&
                            now - previous.second <= viewConfiguration.doubleTapTimeoutMillis
                        ) {
                            lastTap = null
                            currentOpen(hit)
                        }
                    }
                    else if (hit != null && !pinched && target != null) {
                        currentSelect(hit)
                        currentMove(hit, target.xMm, target.yMm)
                    }
                    dragged = null
                }
            }
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val unit = unit(size.width, size.height)
        val start = origin(size.width, size.height)
        val moving = dragged
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.translate(start.x, start.y)
            canvas.drawRect(
                0f, 0f, (sheet.widthMm * unit).toFloat(), (sheet.heightMm * unit).toFloat(),
                android.graphics.Paint().apply { color = android.graphics.Color.WHITE }
            )
            layers.forEachIndexed { index, layer ->
                canvas.save()
                if (moving != null && index == moving.first + 1) {
                    canvas.translate((moving.second.xMm * unit).toFloat(), (moving.second.yMm * unit).toFloat())
                }
                BimSheetRenderer.draw(canvas, layer, unit, 1f)
                canvas.restore()
            }
            canvas.restore()
        }
        selected?.let { index ->
            boxes.getOrNull(index)?.let { box ->
                val shift = moving?.takeIf { it.first == index }?.second ?: BimPoint2(0.0, 0.0)
                drawRect(
                    Color(0xFF1570EF),
                    Offset(
                        start.x + ((box.xMm + shift.xMm) * unit).toFloat(),
                        start.y + ((box.yMm + shift.yMm) * unit).toFloat()
                    ),
                    Size((box.widthMm * unit).toFloat(), (box.heightMm * unit).toFloat()),
                    style = Stroke(3f)
                )
            }
        }
    }
}
