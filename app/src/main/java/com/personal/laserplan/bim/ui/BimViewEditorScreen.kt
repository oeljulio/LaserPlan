package com.personal.laserplan.bim.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import com.personal.laserplan.bim.plan.BimSheetRenderer
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.BimViewHistory
import com.personal.laserplan.bim.presentation.addViewNotes
import com.personal.laserplan.geometry.bim.BimAnchorKind
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDimensionAnchor
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDimensionReference
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimDraftingItem
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPlanShapes
import com.personal.laserplan.geometry.bim.BimPlanSheet
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimPrintView
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimViewContent
import com.personal.laserplan.geometry.bim.BimViewDetail
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimViewPick
import com.personal.laserplan.geometry.bim.BimVisibility
import com.personal.laserplan.geometry.bim.BimVisibilityCategory
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimWallRuns
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Qué hace un toque en la vista abierta. */
private enum class BimViewMode(val label: String) { SELECT("Elegir"), DIMENSION("Cota"), TEXT("Nota") }

/** Toque vigente en la vista. */
private class BimViewTap {
    var tap: (BimPoint2, Double) -> Unit = { _, _ -> }
}

/** Encuadre: punto de la vista en el centro de la pantalla y píxeles por mm de modelo. */
private data class BimViewCamera(val centre: BimPoint2, val pixelsPerMm: Double)

/**
 * Vista abierta desde su lámina: el mismo dibujo que saldrá en papel, donde se ocultan
 * elementos y se ponen cotas y notas propias. No mueve el edificio.
 */
@Composable
internal fun BimViewEditorScreen(
    viewModel: BimEditorViewModel,
    sheetId: String,
    index: Int,
    onClose: () -> Unit,
    onEditBuilding: (BimLevelId) -> Unit
) {
    BackHandler(onBack = onClose)
    val state = viewModel.state
    val set = viewModel.sheets
    val document = state.document
    val view = set.sheet(sheetId)?.placements?.getOrNull(index)?.let { set.view(it.viewId) }
    if (view == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val levelId = BimLevelId(view.levelId)
    val roof = view.kind == BimViewKind.ROOF
    var mode by remember { mutableStateOf(BimViewMode.SELECT) }
    var reference by remember { mutableStateOf<BimDimensionReference?>(state.cotaReference) }
    var everywhere by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<((BimDrawingView, (BimDraftingId) -> BimDraftingId) -> Unit)?>(null) }
    var element by remember { mutableStateOf<String?>(null) }
    var noteId by remember { mutableStateOf<BimDraftingId?>(null) }
    var moving by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf<BimDimensionAnchor?>(null) }
    var second by remember { mutableStateOf<BimDimensionAnchor?>(null) }
    var newTextAt by remember { mutableStateOf<BimPoint2?>(null) }
    var editingText by remember { mutableStateOf<BimDraftingText?>(null) }
    var visibility by remember { mutableStateOf(false) }
    val history = remember(viewModel) { BimViewHistory(viewModel) }
    var hint by remember { mutableStateOf<String?>(null) }

    fun clear() {
        element = null
        noteId = null
        moving = false
        first = null
        second = null
    }

    /**
     * Todo cambio de la vista pasa por aquí: si está en más sitios, primero se decide.
     * [action] recibe la vista que se va a cambiar y el identificador que tiene en ella
     * cada cota o texto, que en una copia es otro.
     */
    fun act(action: (BimDrawingView, (BimDraftingId) -> BimDraftingId) -> Unit) {
        if (!everywhere && viewModel.sheets.usage(view.id) > 1) pending = action
        else history.record { action(view) { it } }
    }
    fun change(next: (BimDrawingView) -> BimDrawingView) = act { target, _ ->
        viewModel.updateSheets(viewModel.sheets.withView(next(target)))
    }

    var content by remember { mutableStateOf<BimViewContent?>(null) }
    LaunchedEffect(view, document.revision, state.cutHeightMm, set.ownedIds) {
        content = withContext(Dispatchers.Default) {
            viewModel.contentOf(document, state.cutHeightMm, view, set.ownedIds)
        }
    }
    val projection = remember(document.revision, levelId) {
        runCatching { (BimPlanProjector.project(document, levelId) as? BimProjectionOutcome.Success)?.projection }
            .getOrNull()
    }
    val hidden = view.hidden(document)
    val candidates = remember(projection, reference, mode, hidden) {
        if (mode != BimViewMode.DIMENSION || projection == null) emptyList() else runCatching {
            BimDimensions.candidates(document, levelId, reference, BimDimensions.roomTest(projection))
                // No se puede acotar a lo que no se ve.
                .filterNot { BimViewPick.anchorHidden(document, it, hidden) }
        }.getOrDefault(emptyList())
    }
    val notes = document.draftingItems().filter {
        it.levelId == levelId && (it is BimDimensionLine || it is BimDraftingText) &&
            view.showsNote(it.id.value, set.ownedIds) && (it !is BimDimensionLine ||
            listOf(it.from, it.to).none { anchor -> BimViewPick.anchorHidden(document, anchor, hidden) })
    }
    val note = notes.firstOrNull { it.id == noteId }
    // Cotas cuyo elemento se borró: no se imprimen, pero aquí se ven para poder quitarlas.
    val broken = notes.filterIsInstance<BimDimensionLine>().filter { BimDimensions.layout(document, it).broken }

    var size by remember { mutableStateOf(IntSize.Zero) }
    var camera by remember { mutableStateOf<BimViewCamera?>(null) }
    LaunchedEffect(content, size, view.scale) {
        val drawn = content ?: return@LaunchedEffect
        if (camera != null || size.width <= 0 || size.height <= 0) return@LaunchedEffect
        val wide = drawn.widthMm * view.scale
        val high = drawn.heightMm * view.scale
        camera = BimViewCamera(
            BimPoint2(drawn.origin.xMm + wide / 2, drawn.origin.yMm - high / 2),
            min(size.width / wide, size.height / high) * 0.92
        )
    }
    fun toScreen(point: BimPoint2, at: BimViewCamera): Offset {
        val v = BimPrintView.turned(point, -view.rotationDegrees)
        return Offset(
            (size.width / 2.0 + (v.xMm - at.centre.xMm) * at.pixelsPerMm).toFloat(),
            (size.height / 2.0 - (v.yMm - at.centre.yMm) * at.pixelsPerMm).toFloat()
        )
    }
    fun toModel(offset: Offset, at: BimViewCamera) = BimPrintView.turned(
        BimPoint2(
            at.centre.xMm + (offset.x - size.width / 2.0) / at.pixelsPerMm,
            at.centre.yMm - (offset.y - size.height / 2.0) / at.pixelsPerMm
        ), view.rotationDegrees
    )

    fun noteAt(point: BimPoint2, tolerance: Double): BimDraftingItem? {
        notes.filterIsInstance<BimDraftingText>().firstOrNull {
            val written = set.textScales[it.id.value] ?: view.scale
            val height = maxOf(2.5, it.heightMm / written) * view.scale
            point.xMm >= it.anchor.xMm - tolerance && point.yMm >= it.anchor.yMm - tolerance &&
                point.xMm <= it.anchor.xMm + height * 0.55 * it.text.length + tolerance &&
                point.yMm <= it.anchor.yMm + height + tolerance
        }?.let { return it }
        return notes.filterIsInstance<BimDimensionLine>()
            .map { it to BimDimensions.layout(document, it) }
            .map { (line, layout) -> line to BimViewPick.distance(point, layout.lineFrom, layout.lineTo) }
            .filter { it.second <= tolerance }.minByOrNull { it.second }?.first
    }

    /** Añade una cota o nota propia de la vista. */
    fun add(item: BimDraftingItem) = act { target, _ ->
        viewModel.updateSheets(
            viewModel.sheets.withView(target.copy(draftingIds = target.draftingIds + item.id.value))
        )
        viewModel.addViewNotes(listOf(item))
    }

    /** Cambia o borra la cota o nota [id]. */
    fun edit(id: BimDraftingId, command: (BimDraftingItem) -> BimCommand) = act { _, mapped ->
        val own = mapped(id)
        viewModel.state.document.draftingItems().firstOrNull { it.id == own }
            ?.let { viewModel.runWallCommand(command(it), "Vista cambiada.") }
    }

    fun tap(point: BimPoint2, tolerance: Double) {
        hint = null
        val selected = note
        if (moving && selected != null) {
            moving = false
            edit(selected.id) { item ->
                BimCommand.PutDrafting(
                    when (item) {
                        is BimDraftingText -> item.copy(anchor = point)
                        is BimDimensionLine -> {
                            val layout = BimDimensions.layout(viewModel.state.document, item)
                            item.copy(offsetMm = BimDimensions.offsetThrough(item, layout.from, layout.to, point))
                        }
                        else -> item
                    }
                )
            }
            return
        }
        when (mode) {
            BimViewMode.SELECT -> {
                val found = noteAt(point, tolerance)
                noteId = found?.id
                element = if (found != null || roof) null
                else BimViewPick.element(document, levelId, point, tolerance, hidden)
            }
            BimViewMode.TEXT -> newTextAt = point
            BimViewMode.DIMENSION -> {
                val from = first
                val to = second
                if (from != null && to != null) {
                    val line = BimDimensionLine(
                        BimDraftingId.generate(), levelId, from, to, 0.0, state.cotaOrientation
                    )
                    add(line.copy(offsetMm = BimDimensions.offsetThrough(line, from.point, to.point, point)))
                    first = null
                    second = null
                    return
                }
                val anchor = candidates.filter { it.point.distanceTo(point) <= tolerance }
                    .minByOrNull { it.point.distanceTo(point) }
                    ?: if (reference == null) BimDimensionAnchor(BimAnchorKind.FREE, null, 0, point) else null
                if (anchor == null) hint = "Acerca el toque a una esquina o a una jamba."
                else if (from == null) first = anchor
                else if (from.point.distanceTo(anchor.point) >= 1.0) second = anchor
            }
        }
    }
    // Los gestos se registran una vez: aquí encuentran siempre el toque con el estado actual.
    val handler = remember { BimViewTap() }
    handler.tap = { point, tolerance -> tap(point, tolerance) }
    val latest by rememberUpdatedState(camera to view.rotationDegrees)
    val currentSize by rememberUpdatedState(size)

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("← Lámina") }
            Text(
                "Vista: ${view.name} · 1:${view.scale}",
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f)
            )
            // Deshacen lo hecho en esta vista, no cambios anteriores del edificio.
            TextButton(
                onClick = { clear(); everywhere = false; history.undo() }, enabled = history.canUndo
            ) { Text("↶") }
            TextButton(
                onClick = { clear(); everywhere = false; history.redo() }, enabled = history.canRedo
            ) { Text("↷") }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BimViewMode.values().filter { !roof || it == BimViewMode.SELECT }.forEach { item ->
                FilterChip(selected = mode == item, onClick = { mode = item; clear() }, label = { Text(item.label) })
            }
            FilterChip(selected = false, onClick = { visibility = true }, label = { Text("Visibilidad") })
            FilterChip(
                selected = view.tags,
                onClick = { change { it.copy(tags = !it.tags) } },
                label = { Text("Etiquetas") }
            )
        }
        if (mode == BimViewMode.DIMENSION) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "Cara int." to BimDimensionReference.INTERIOR, "Cara ext." to BimDimensionReference.EXTERIOR,
                "Eje" to BimDimensionReference.AXIS, "Puntos" to null
            ).forEach { (label, item) ->
                FilterChip(
                    selected = reference == item,
                    onClick = { reference = item; first = null; second = null },
                    label = { Text(label) }
                )
            }
        }
        Canvas(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color.White)
                .onSizeChanged { size = it }
                .testTag("view-canvas")
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val (at, rotation) = latest
                        if (at != null) handler.tap(
                            BimPrintView.turned(
                                BimPoint2(
                                    at.centre.xMm + (offset.x - currentSize.width / 2.0) / at.pixelsPerMm,
                                    at.centre.yMm - (offset.y - currentSize.height / 2.0) / at.pixelsPerMm
                                ), rotation
                            ),
                            20.dp.toPx() / at.pixelsPerMm
                        )
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val at = camera ?: return@detectTransformGestures
                        val next = (at.pixelsPerMm * zoom).coerceIn(0.005, 5.0)
                        val dx = centroid.x - this.size.width / 2.0
                        val dy = centroid.y - this.size.height / 2.0
                        // El punto entre los dedos se queda en su sitio.
                        camera = BimViewCamera(
                            BimPoint2(
                                at.centre.xMm + dx / at.pixelsPerMm - (dx + pan.x) / next,
                                at.centre.yMm - dy / at.pixelsPerMm + (dy + pan.y) / next
                            ), next
                        )
                    }
                }
        ) {
            val drawn = content ?: return@Canvas
            val at = camera ?: return@Canvas
            val unit = (at.pixelsPerMm * view.scale).toFloat()
            val start = Offset(
                (this.size.width / 2.0 + (drawn.origin.xMm - at.centre.xMm) * at.pixelsPerMm).toFloat(),
                (this.size.height / 2.0 - (drawn.origin.yMm - at.centre.yMm) * at.pixelsPerMm).toFloat()
            )
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                canvas.save()
                canvas.translate(start.x, start.y)
                BimSheetRenderer.draw(
                    canvas,
                    BimPlanSheet(
                        drawn.widthMm, drawn.heightMm,
                        drawn.clip?.let { clip ->
                            BimPoint2(clip.xMm, clip.yMm) to BimPoint2(clip.rightMm, clip.bottomMm)
                        } ?: (BimPoint2(0.0, 0.0) to BimPoint2(drawn.widthMm, drawn.heightMm)),
                        drawn.items, drawn.loose, true, emptyList()
                    ),
                    unit, 1f
                )
                canvas.restore()
            }
            // Ayudas de pantalla: no forman parte del dibujo ni se imprimen.
            val blue = Color(0xFF1570EF)
            drawRect(
                Color(0xFF98A2B3), start,
                Size((drawn.widthMm * unit).toFloat(), (drawn.heightMm * unit).toFloat()), style = Stroke(1.5f)
            )
            fun line(a: BimPoint2, b: BimPoint2) = drawLine(blue, toScreen(a, at), toScreen(b, at), 6f)
            element?.let { id ->
                val wall = document.wall(BimWallId(id))
                val opening = document.openings().firstOrNull { it.id.value == id }
                val host = opening?.let { document.wall(it.hostWallId) } ?: wall
                if (host != null) {
                    val a = document.node(host.startNodeId)!!.position
                    val b = document.node(host.endNodeId)!!.position
                    if (opening == null) line(a, b) else {
                        val length = a.distanceTo(b)
                        fun along(mm: Double) = BimPoint2(
                            a.xMm + (b.xMm - a.xMm) * mm / length, a.yMm + (b.yMm - a.yMm) * mm / length
                        )
                        line(along(opening.offsetFromStartMm), along(opening.offsetFromStartMm + opening.widthMm))
                    }
                } else {
                    val rings = BimPlanShapes.of(document, levelId).filter { it.id.value == id }
                        .flatMap { it.outlines } + document.slabs().filter { it.id.value == id }.map { it.outline }
                    rings.forEach { ring -> ring.indices.forEach { line(ring[it], ring[(it + 1) % ring.size]) } }
                }
            }
            broken.forEach {
                val layout = BimDimensions.layout(document, it)
                drawLine(Color(0xFFD92D20), toScreen(layout.lineFrom, at), toScreen(layout.lineTo, at), 4f)
            }
            when (val item = note) {
                is BimDimensionLine -> BimDimensions.layout(document, item).let { line(it.lineFrom, it.lineTo) }
                is BimDraftingText -> drawCircle(blue, 9f, toScreen(item.anchor, at))
                else -> Unit
            }
            listOfNotNull(first, second).forEach { drawCircle(blue, 10f, toScreen(it.point, at)) }
            candidates.forEach { drawCircle(Color(0x801570EF), 4f, toScreen(it.point, at)) }
        }
        // La nota se escribe bajo el dibujo, que sigue a la vista.
        val anchor = newTextAt
        val current = editingText
        if (anchor != null || current != null) {
            var text by remember(anchor, current) { mutableStateOf(current?.text.orEmpty()) }
            fun close() {
                newTextAt = null
                editingText = null
            }
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true, label = { Text("Nota") },
                modifier = Modifier.fillMaxWidth().testTag("view-note")
            )
            Row {
                TextButton(
                    onClick = {
                        val value = text.trim()
                        if (current != null) edit(current.id) {
                            BimCommand.PutDrafting((it as BimDraftingText).copy(text = value))
                        } else if (anchor != null) {
                            val id = BimDraftingId.generate()
                            act { target, _ ->
                                viewModel.updateSheets(
                                    viewModel.sheets.withTextScale(id.value, target.scale)
                                        .withView(target.copy(draftingIds = target.draftingIds + id.value))
                                )
                                viewModel.addViewNotes(listOf(
                                    BimDraftingText(id, levelId, anchor, value, state.textSizeMm * target.scale)
                                ))
                            }
                        }
                        close()
                    },
                    enabled = text.isNotBlank()
                ) { Text("Guardar") }
                TextButton(onClick = ::close) { Text("Cancelar") }
            }
        }
        val guide = hint ?: when {
            moving -> "Toca su nuevo sitio."
            mode == BimViewMode.TEXT -> "Toca dónde quieres la nota."
            mode == BimViewMode.DIMENSION && first == null -> "Toca el primer punto."
            mode == BimViewMode.DIMENSION && second == null -> "Toca el segundo punto."
            mode == BimViewMode.DIMENSION -> "Toca dónde va la línea de cota."
            element == null && note == null -> "Toca un elemento, una cota o una nota."
            else -> null
        }
        guide?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
        content?.warnings?.firstOrNull()?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            element?.let { id ->
                TextButton(onClick = {
                    val ids = if (document.wall(BimWallId(id)) == null) listOf(id)
                    else BimWallRuns.of(document, BimWallId(id)).wallIds.map { it.value }
                    change { it.copy(hiddenIds = it.hiddenIds + ids) }
                    element = null
                }) { Text("Ocultar") }
                TextButton(onClick = {
                    BimVisibility.typeKey(document, id)?.let { key ->
                        change { it.copy(hiddenTypes = it.hiddenTypes + key) }
                    }
                    element = null
                }) { Text("Ocultar iguales") }
            }
            note?.let { item ->
                TextButton(onClick = { moving = true }) { Text("Mover") }
                if (item is BimDraftingText) TextButton(onClick = { editingText = item }) { Text("Cambiar texto") }
                TextButton(onClick = {
                    edit(item.id) { BimCommand.RemoveDrafting(it.id) }
                    noteId = null
                }) { Text("Borrar") }
            }
            if (broken.isNotEmpty()) TextButton(onClick = {
                act { _, mapped ->
                    viewModel.runWallCommand(
                        BimCommand.Batch(broken.map { BimCommand.RemoveDrafting(mapped(it.id)) }),
                        "Cotas rotas borradas."
                    )
                }
                noteId = null
            }) { Text("Borrar cotas rotas (${broken.size})") }
            if (view.hidesSomething) TextButton(onClick = { change { it.showingAll() } }) { Text("Mostrar todo") }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (view.kind == BimViewKind.ARCHITECTURE) {
                Text("Detalle", style = MaterialTheme.typography.labelMedium)
                BimViewDetail.values().forEach { detail ->
                    FilterChip(
                        selected = view.detail == detail,
                        onClick = { if (view.detail != detail) change { it.copy(detail = detail) } },
                        label = { Text(detail.label) }
                    )
                }
            }
            BimPlanSettings.SCALES.forEach { scale ->
                FilterChip(
                    selected = view.scale == scale,
                    onClick = {
                        if (view.scale != scale) change { it.copy(scale = scale) }
                    },
                    label = { Text("1:$scale") }
                )
            }
        }
        TextButton(onClick = { onEditBuilding(levelId) }) { Text("Editar edificio (muros, puertas…)") }
    }

    pending?.let { action ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Esta vista está en más sitios") },
            text = { Text("¿Cambiarla solo aquí, en una copia, o en todos los sitios donde está?") },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    viewModel.sheets.detached(viewModel.state.document, sheetId, index)?.let { copy ->
                        val ids = copy.ids
                        history.record {
                            viewModel.addViewNotes(copy.notes, "Vista duplicada.")
                            viewModel.updateSheets(copy.set)
                            noteId = noteId?.let { ids[it] }
                            action(copy.set.view(copy.viewId)!!) { ids[it] ?: it }
                        }
                    }
                }) { Text("Duplicar para esta lámina") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pending = null
                    everywhere = true
                    history.record { action(view) { it } }
                }) { Text("Cambiar en todas") }
            }
        )
    }
    if (visibility) AlertDialog(
        onDismissRequest = { visibility = false },
        title = { Text("Visible en esta vista") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                BimVisibilityCategory.values().forEach { category ->
                    FilterChip(
                        selected = category !in view.hiddenModel,
                        onClick = {
                            change {
                                it.copy(hiddenModel = if (category in it.hiddenModel) it.hiddenModel - category
                                    else it.hiddenModel + category)
                            }
                        },
                        label = { Text(category.label) }
                    )
                }
                listOf(
                    "Recintos" to BimPrintCategory.ROOMS, "Cotas" to BimPrintCategory.DIMENSIONS,
                    "Textos" to BimPrintCategory.TEXTS
                ).forEach { (label, category) ->
                    FilterChip(
                        selected = category !in view.hiddenCategories,
                        onClick = {
                            change {
                                it.copy(hiddenCategories = if (category in it.hiddenCategories)
                                    it.hiddenCategories - category else it.hiddenCategories + category)
                            }
                        },
                        label = { Text(label) }
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { visibility = false }) { Text("Cerrar") } }
    )
}
