package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.effectiveTitleBlock
import com.personal.laserplan.geometry.bim.BimPlanKind
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.plan.BimSheetRenderer
import com.personal.laserplan.bim.plan.printSheet
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.geometry.bim.BimPaper
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPlanSheet
import com.personal.laserplan.geometry.bim.BimPlanSheetBuilder
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimPrintView
import com.personal.laserplan.geometry.bim.BimPrintZone
import com.personal.laserplan.geometry.bim.BimTitleBlock
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun degrees(value: Double): String =
    java.math.BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString()

/** Qué hace el dedo sobre la lámina. */
private enum class BimPlanMode { MOVE, ZONE, HIDE, ALIGN }

/** Vista de plano: la lámina tal como saldrá en papel, derivada del modelo. */
@Composable
internal fun BimPlanScreen(
    state: BimEditorUiState,
    projectName: String,
    onSettings: (BimPlanSettings) -> Unit,
    onViews: (List<BimPrintView>, Int) -> Unit,
    onTitleBlock: (BimTitleBlock) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val views = state.printViews
    val index = state.printViewIndex.takeIf { it in views.indices } ?: -1
    val view = views.getOrNull(index)
    val settings = view?.settings ?: state.planSettings
    fun change(next: BimPrintView) = onViews(views.mapIndexed { i, item -> if (i == index) next else item }, index)
    fun changeSettings(next: BimPlanSettings) =
        if (view == null) onSettings(next) else change(view.copy(settings = next))
    var mode by remember(index) { mutableStateOf(BimPlanMode.MOVE) }
    var editingBlock by remember { mutableStateOf(false) }
    var kind by rememberSaveable { mutableStateOf(BimPlanKind.ARCHITECTURE) }
    var zoneStart by remember { mutableStateOf<Offset?>(null) }
    var zoneEnd by remember { mutableStateOf<Offset?>(null) }
    val title = projectName.ifBlank { "Plano" }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    // Las cotas y textos propios de una vista de lámina no salen en este plano.
    val projection = state.projection?.takeIf { state.projectionRevision == state.document.revision }?.let { plan ->
        plan.copy(drafting = plan.drafting.filter { it.id.value !in state.ownedDrafting })
    }
    // La hoja se calcula fuera del hilo de la interfaz para que la pantalla no se congele.
    val built by produceState<Result<BimPlanSheet>?>(
        null,
        projection, settings, view, mode == BimPlanMode.ZONE || mode == BimPlanMode.ALIGN, state.cutHeightMm, title,
        state.effectiveTitleBlock, kind
    ) {
        value = withContext(Dispatchers.Default) { projection?.let {
            runCatching {
                BimPlanSheetBuilder.build(
                    state.document, it, settings, state.cutHeightMm,
                    if (view == null) title else "$title · ${view.name}",
                    // Mientras se elige la zona se ve la planta entera.
                    if (mode == BimPlanMode.ZONE || mode == BimPlanMode.ALIGN) view?.copy(zone = null) else view,
                    state.effectiveTitleBlock, kind
                )
            }
        } }
    }
    val sheet = built?.getOrNull()
    val failure = built?.exceptionOrNull()?.let { "No se pudo generar el plano: " + (it.message ?: "error desconocido") }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val current = sheet
        if (uri != null && current != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!
                        .use { BimSheetRenderer.writePdf(current, it) }
                }.isSuccess
            }
            message = if (saved) "PDF guardado." else "No se pudo guardar el PDF."
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("← Modelo") }
            Text("Plano", style = MaterialTheme.typography.titleMedium)
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BimPaper.values().forEach { paper ->
                FilterChip(
                    selected = settings.paper == paper,
                    onClick = { changeSettings(settings.copy(paper = paper)) },
                    label = { Text(paper.name) }
                )
            }
            BimPlanSettings.SCALES.forEach { scale ->
                FilterChip(
                    selected = settings.scale == scale,
                    onClick = { changeSettings(settings.copy(scale = scale)) },
                    label = { Text("1:$scale") }
                )
            }
            FilterChip(
                selected = settings.hatched,
                onClick = { changeSettings(settings.copy(hatched = !settings.hatched)) },
                label = { Text("Trama") }
            )
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BimPlanKind.values().forEach { item ->
                FilterChip(selected = kind == item, onClick = { kind = item }, label = { Text(item.label) })
            }
        }
        // En fila propia para que no queden fuera de la pantalla.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = settings.tags,
                onClick = { changeSettings(settings.copy(tags = !settings.tags)) },
                label = { Text("Etiquetas") }
            )
            FilterChip(
                selected = settings.schedule,
                onClick = { changeSettings(settings.copy(schedule = !settings.schedule)) },
                label = { Text("Cuadro") }
            )
            FilterChip(selected = editingBlock, onClick = { editingBlock = !editingBlock }, label = { Text("Cajetín") })
        }
        if (editingBlock) {
            BimTitleBlockEditor(
                state.titleBlock, onTitleBlock, Modifier.weight(1f), state.document.site.northDegrees
            ) { editingBlock = false }
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = index == -1, onClick = { onViews(views, -1) }, label = { Text("Todo") })
            views.forEachIndexed { i, item ->
                FilterChip(selected = i == index, onClick = { onViews(views, i) }, label = { Text(item.name) })
            }
            TextButton(onClick = {
                var number = views.size + 1
                while (views.any { it.name == "Vista $number" }) number++
                onViews(views + BimPrintView("Vista $number", settings), views.size)
            }) { Text("+ Vista") }
        }
        if (view != null) {
            var name by remember(index) { mutableStateOf(view.name) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) change(view.copy(name = it.trim()))
                    },
                    singleLine = true,
                    label = { Text("Nombre") },
                    modifier = Modifier.weight(1f).testTag("print-view-name")
                )
                TextButton(onClick = { onViews(views.filterIndexed { i, _ -> i != index }, -1) }) {
                    Text("Borrar", color = MaterialTheme.colorScheme.error)
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Muros" to BimPrintCategory.WALLS, "Huecos" to BimPrintCategory.OPENINGS,
                    "Recintos" to BimPrintCategory.ROOMS, "Cotas" to BimPrintCategory.DIMENSIONS,
                    "Textos" to BimPrintCategory.TEXTS
                ).forEach { (label, category) ->
                    val shown = category !in view.hiddenCategories
                    FilterChip(
                        selected = shown,
                        onClick = {
                            change(view.copy(hiddenCategories = if (shown) view.hiddenCategories + category
                                else view.hiddenCategories - category))
                        },
                        label = { Text(label) }
                    )
                }
                FilterChip(
                    selected = mode == BimPlanMode.ZONE || mode == BimPlanMode.ALIGN,
                    onClick = {
                        mode = if (mode == BimPlanMode.ZONE || mode == BimPlanMode.ALIGN) BimPlanMode.MOVE
                        else BimPlanMode.ZONE
                    },
                    label = { Text("Zona") }
                )
                FilterChip(
                    selected = mode == BimPlanMode.HIDE,
                    onClick = { mode = if (mode == BimPlanMode.HIDE) BimPlanMode.MOVE else BimPlanMode.HIDE },
                    label = { Text("Ocultar") }
                )
                if (view.zone != null) TextButton(onClick = { change(view.copy(zone = null)) }) { Text("Quitar zona") }
                if (view.hiddenIds.isNotEmpty()) {
                    TextButton(onClick = { change(view.copy(hiddenIds = emptySet())) }) {
                        Text("Mostrar ocultos (${view.hiddenIds.size})")
                    }
                }
            }
            if (mode == BimPlanMode.ZONE || mode == BimPlanMode.ALIGN) {
                var angle by remember(index, view.rotationDegrees) { mutableStateOf(degrees(view.rotationDegrees)) }
                fun applyAngle() {
                    angle.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
                        ?.let { change(view.rotatedTo(it)) }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = mode == BimPlanMode.ALIGN,
                        onClick = { mode = if (mode == BimPlanMode.ALIGN) BimPlanMode.ZONE else BimPlanMode.ALIGN },
                        label = { Text("Alinear a muro") }
                    )
                    OutlinedTextField(
                        value = angle,
                        onValueChange = { angle = it },
                        singleLine = true,
                        label = { Text("Giro °") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text, imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { applyAngle() }),
                        modifier = Modifier.width(96.dp).testTag("print-view-angle")
                    )
                    TextButton(onClick = { applyAngle() }) { Text("Girar") }
                    TextButton(onClick = { change(view.rotatedTo(view.rotationDegrees + 5.0)) }) { Text("+5°") }
                    TextButton(onClick = { change(view.rotatedTo(view.rotationDegrees - 5.0)) }) { Text("−5°") }
                    TextButton(onClick = { change(view.rotatedTo(0.0)) }) { Text("Sin giro") }
                }
            }
            when (mode) {
                BimPlanMode.ALIGN -> Text("Toca el muro que debe quedar horizontal.")
                BimPlanMode.ZONE -> Text("Arrastra un rectángulo sobre la lámina.")
                BimPlanMode.HIDE -> Text("Toca lo que no quieras imprimir.")
                BimPlanMode.MOVE -> Unit
            }
        }
        var zoom by remember(settings.paper) { mutableStateOf(1f) }
        var pan by remember(settings.paper) { mutableStateOf(Offset.Zero) }
        Canvas(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color(0xFFD0D5DD))
                .testTag("bim-sheet-canvas")
                .pointerInput(mode, sheet, view, zoom, pan) {
                    val current = sheet ?: return@pointerInput
                    if (mode == BimPlanMode.MOVE || view == null || size.width <= 0 || size.height <= 0) {
                        return@pointerInput
                    }
                    fun paper(screen: Offset): BimPoint2 {
                        val unit = (min(size.width / current.widthMm, size.height / current.heightMm) * 0.95 * zoom)
                        val left = (size.width - current.widthMm * unit) / 2.0 + pan.x
                        val top = (size.height - current.heightMm * unit) / 2.0 + pan.y
                        return BimPoint2((screen.x - left) / unit, (screen.y - top) / unit)
                    }
                    fun model(screen: Offset) = current.toModel(paper(screen))
                    if (mode == BimPlanMode.ALIGN) {
                        detectTapGestures { tap ->
                            val at = model(tap)
                            val reach = at.distanceTo(model(tap + Offset(24.dp.toPx(), 0f)))
                            val level = projection?.levelId ?: return@detectTapGestures
                            BimPrintView.wallRotation(state.document, level, at, reach)?.let {
                                mode = BimPlanMode.ZONE
                                change(view.rotatedTo(it))
                            }
                        }
                    } else if (mode == BimPlanMode.HIDE) {
                        detectTapGestures { tap ->
                            val at = model(tap)
                            val reach = at.distanceTo(model(tap + Offset(24.dp.toPx(), 0f)))
                            projection?.let {
                                BimPrintView.elementAt(state.document, it.levelId, at, reach, it)
                            }?.let { change(view.copy(hiddenIds = view.hiddenIds + it)) }
                        }
                    } else {
                        detectDragGestures(
                            onDragStart = { zoneStart = it; zoneEnd = it },
                            onDrag = { event, _ -> zoneEnd = event.position },
                            onDragCancel = { zoneStart = null; zoneEnd = null },
                            onDragEnd = {
                                val a = zoneStart?.let { current.toView(paper(it)) }
                                val b = zoneEnd?.let { current.toView(paper(it)) }
                                zoneStart = null
                                zoneEnd = null
                                if (a != null && b != null && abs(a.xMm - b.xMm) > 100.0 &&
                                    abs(a.yMm - b.yMm) > 100.0
                                ) {
                                    mode = BimPlanMode.MOVE
                                    change(view.copy(zone = BimPrintZone(
                                        minOf(a.xMm, b.xMm), minOf(a.yMm, b.yMm),
                                        maxOf(a.xMm, b.xMm), maxOf(a.yMm, b.yMm)
                                    )))
                                }
                            }
                        )
                    }
                }
                .pointerInput(settings.paper, mode) {
                    if (mode != BimPlanMode.MOVE) return@pointerInput
                    detectTransformGestures { centroid, drag, factor, _ ->
                        val next = (zoom * factor).coerceIn(0.5f, 20f)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        // El punto entre los dedos se queda en su sitio.
                        pan = centroid - center - (centroid - center - pan) * (next / zoom) + drag
                        zoom = next
                    }
                }
        ) {
            val current = sheet ?: return@Canvas
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val unit = (min(size.width / current.widthMm, size.height / current.heightMm) * 0.95 * zoom).toFloat()
            val left = (size.width - current.widthMm * unit).toFloat() / 2f + pan.x
            val top = (size.height - current.heightMm * unit).toFloat() / 2f + pan.y
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                canvas.save()
                canvas.translate(left, top)
                canvas.drawRect(
                    0f, 0f, (current.widthMm * unit).toFloat(), (current.heightMm * unit).toFloat(),
                    android.graphics.Paint().apply { color = android.graphics.Color.WHITE }
                )
                BimSheetRenderer.draw(canvas, current, unit, 1f)
                canvas.restore()
            }
            val a = zoneStart
            val b = zoneEnd
            if (a != null && b != null) {
                drawRect(
                    Color(0xFF1570EF), Offset(minOf(a.x, b.x), minOf(a.y, b.y)),
                    Size(abs(a.x - b.x), abs(a.y - b.y)), style = Stroke(3f)
                )
            }
        }
        val notes = sheet?.warnings ?: listOf(failure ?: state.projectionError ?: "Preparando el plano…")
        (notes.take(3) + listOfNotNull(message)).forEach {
            Text(it, style = MaterialTheme.typography.labelMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val ready = sheet?.fits == true
            Button(
                onClick = {
                    message = null
                    runCatching { save.launch("$title${view?.let { " " + it.name }.orEmpty()} 1-${settings.scale} ${settings.paper.name}.pdf") }
                        .onFailure { message = "No hay dónde guardar archivos en este dispositivo." }
                },
                enabled = ready,
                modifier = Modifier.weight(1f)
            ) { Text("Guardar PDF") }
            OutlinedButton(
                onClick = {
                    message = "Imprime a tamaño real (100 %) para conservar la escala."
                    runCatching { sheet?.let { printSheet(context, it, settings.paper, title) } }
                        .onFailure { message = "No se pudo abrir la impresión." }
                },
                enabled = ready,
                modifier = Modifier.weight(1f)
            ) { Text("Imprimir") }
        }
    }
}
