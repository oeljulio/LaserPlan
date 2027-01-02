package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import android.graphics.Bitmap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.personal.laserplan.geometry.bim.BimFormula
import com.personal.laserplan.geometry.bim.BimParameter
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimProfilePoint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.applyObjectType
import com.personal.laserplan.bim.presentation.changeObjectDraft
import com.personal.laserplan.bim.presentation.chooseObject
import com.personal.laserplan.bim.presentation.chosenObject
import com.personal.laserplan.bim.presentation.closeObjectEditor
import com.personal.laserplan.bim.presentation.editObject
import com.personal.laserplan.bim.presentation.newObject
import com.personal.laserplan.bim.presentation.objectLibrary
import com.personal.laserplan.bim.presentation.objectUses
import com.personal.laserplan.bim.presentation.removeObjectDefinition
import com.personal.laserplan.bim.presentation.saveObjectDraft
import com.personal.laserplan.geometry.bim.BimAnchor
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimObjectCategory
import com.personal.laserplan.geometry.bim.BimObjectDefinition
import com.personal.laserplan.geometry.bim.BimObjectMount
import com.personal.laserplan.geometry.bim.BimObjectPart
import com.personal.laserplan.geometry.bim.BimObjectType
import com.personal.laserplan.geometry.bim.BimObjects
import com.personal.laserplan.geometry.bim.BimPartFinish
import com.personal.laserplan.geometry.bim.BimPartShape
import com.personal.laserplan.geometry.bim.BimSpan
import kotlin.math.cos
import kotlin.math.sin

private val SQUARE = listOf(
    BimProfilePoint(0.0, 0.0), BimProfilePoint(1.0, 0.0), BimProfilePoint(1.0, 1.0), BimProfilePoint(0.0, 1.0)
)

/** Biblioteca de la herramienta Objeto: familia, objeto y acceso al editor. */
@Composable
internal fun BimObjectPicker(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    val library = viewModel.objectLibrary()
    val chosen = viewModel.chosenObject()
    var category by remember { mutableStateOf(chosen.category) }
    Column {
        ChipRow {
            BimObjectCategory.values().forEach { item ->
                Chip(item.label, item == category, "object-category-" + item.name) { category = item }
            }
        }
        ChipRow {
            library.filter { it.category == category }.forEach { item ->
                Chip(item.name, item.id == state.objectId, "object-" + item.id) { viewModel.chooseObject(item.id) }
            }
        }
        ChipRow {
            BimCardAction("Editar «" + chosen.name.take(18) + "»", "object-edit") { viewModel.editObject(chosen) }
            BimCardAction("Nuevo", "object-new") { viewModel.newObject() }
        }
    }
}

/** Tipo y editor de un objeto ya colocado, desde su ficha. */
@Composable
internal fun BimObjectActions(element: BimObject, viewModel: BimEditorViewModel) {
    val types = element.definition.types
    if (types.isNotEmpty()) {
        val current = types.firstOrNull {
            it.widthMm == element.widthMm && it.depthMm == element.depthMm && it.heightMm == element.heightMm &&
                it.values == element.values
        }
        BimCardType(types.map<BimObjectType, Pair<String?, String>> { it.name to it.name }, current?.name) { name ->
            types.firstOrNull { it.name == name }?.let { viewModel.applyObjectType(element, it) }
        }
    }
    BimCardAction("Editar objeto", "card-edit-object") { viewModel.editObject(element.definition) }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
}

@Composable
private fun Chip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) },
        modifier = Modifier.heightIn(min = 40.dp).testTag(tag)
    )
}

/** Medida en milímetros que se aplica al aceptar el teclado. */
@Composable
private fun Millimetres(label: String, value: Double, tag: String, modifier: Modifier, change: (Double) -> Unit) {
    var text by remember(value) { mutableStateOf(formatMillimeters(value)) }
    BimNumberField(
        value = text, onValueChange = { text = it }, label = { Text(label) }, modifier = modifier.testTag(tag),
        onDone = { text.trim().replace(',', '.').toDoubleOrNull()?.let(change) }
    )
}

/** Nombre que recibe cada anclaje según la dirección: ancho, fondo o alto. */
private fun anchorLabel(axis: Int, anchor: BimAnchor): String = when (anchor) {
    BimAnchor.START -> listOf("Izquierda", "Trasera", "Abajo")[axis]
    BimAnchor.CENTER -> "Centro"
    BimAnchor.END -> listOf("Derecha", "Frente", "Arriba")[axis]
    BimAnchor.STRETCH -> "Estirar"
}

/** El mismo tramo sujeto a otra cosa: la pieza no se mueve al cambiar el anclaje. */
private fun BimSpan.anchored(to: BimAnchor, total: Double): BimSpan {
    val (from, end) = range(total)
    return when (to) {
        BimAnchor.START -> BimSpan(to, from, end - from)
        BimAnchor.CENTER -> BimSpan(to, (from + end) / 2.0 - total / 2.0, end - from)
        BimAnchor.END -> BimSpan(to, total - end, end - from)
        BimAnchor.STRETCH -> BimSpan(to, from, total - end)
    }
}

/** Editor de un objeto: medidas, piezas ancladas, acabados y tipos. */
@Composable
internal fun BimObjectEditor(
    state: BimEditorUiState, draft: BimObjectDefinition, viewModel: BimEditorViewModel
) {
    var selected by remember(draft.id) { mutableIntStateOf(0) }
    var asking by remember { mutableStateOf(false) }
    val index = selected.coerceIn(0, draft.parts.lastIndex)
    val part = draft.parts[index]
    val problem = BimObjects.problem(draft)
    val names = BimObjects.names(draft, draft.widthMm, draft.depthMm, draft.heightMm, emptyMap())
    fun change(definition: BimObjectDefinition) = viewModel.changeObjectDraft(definition)
    fun changePart(new: BimObjectPart) =
        change(draft.copy(parts = draft.parts.mapIndexed { i, it -> if (i == index) new else it }))
    fun add(new: BimObjectPart) {
        change(draft.copy(parts = draft.parts + new))
        selected = draft.parts.size
    }
    fun newName(): String {
        val used = draft.parts.mapTo(HashSet()) { it.name }
        return generateSequence(1) { it + 1 }.map { "Pieza $it" }.first { it !in used }
    }
    /** Una pieza nueva queda centrada y apoyada en la base. */
    fun fresh(shape: BimPartShape) = BimObjectPart(
        newName(), shape, BimSpan(BimAnchor.CENTER, 0.0, draft.widthMm / 2.0),
        BimSpan(BimAnchor.CENTER, 0.0, draft.depthMm / 2.0), BimSpan(BimAnchor.START, 0.0, draft.heightMm / 2.0),
        part.finish
    )

    Dialog(
        onDismissRequest = viewModel::closeObjectEditor,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize().testTag("object-editor")) {
            Column(Modifier.safeDrawingPadding().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Editor de objetos", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = viewModel::closeObjectEditor) { Text("Cancelar") }
                    Button(
                        onClick = {
                            if (viewModel.objectUses(draft.id) > 0) asking = true
                            else viewModel.saveObjectDraft(false)
                        },
                        enabled = problem == null, modifier = Modifier.testTag("object-save")
                    ) { Text("Guardar") }
                }
                // La vista previa queda fija mientras se desplaza lo demás.
                BimObjectPreview(draft, index, Modifier.fillMaxWidth().height(220.dp))
                if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
                if (state.message.isNotEmpty()) Text(state.message, style = MaterialTheme.typography.bodySmall)
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        draft.name, { change(draft.copy(name = it)) }, label = { Text("Nombre") },
                        singleLine = true, modifier = Modifier.fillMaxWidth().testTag("object-name")
                    )
                    ChipRow {
                        BimObjectCategory.values().forEach {
                            Chip(it.label, it == draft.category, "object-kind-" + it.name) {
                                change(draft.copy(category = it))
                            }
                        }
                    }
                    ChipRow {
                        BimObjectMount.values().forEach {
                            Chip(it.label, it == draft.mount, "object-mount-" + it.name) {
                                change(draft.copy(mount = it))
                            }
                        }
                    }
                    Text("Medidas (mm)", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Millimetres("Ancho", draft.widthMm, "object-width", Modifier.weight(1f)) {
                            change(draft.copy(widthMm = it))
                        }
                        Millimetres("Fondo", draft.depthMm, "object-depth", Modifier.weight(1f)) {
                            change(draft.copy(depthMm = it))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Millimetres("Alto", draft.heightMm, "object-height", Modifier.weight(1f)) {
                            change(draft.copy(heightMm = it))
                        }
                        Millimetres("Sobre suelo", draft.elevationMm, "object-elevation", Modifier.weight(1f)) {
                            change(draft.copy(elevationMm = it))
                        }
                    }
                    Text("Piezas", style = MaterialTheme.typography.titleSmall)
                    ChipRow {
                        draft.parts.forEachIndexed { i, item ->
                            Chip(item.name, i == index, "object-part-$i") { selected = i }
                        }
                    }
                    ChipRow {
                        BimCardAction("+ Caja", "object-add-box") { add(fresh(BimPartShape.BOX)) }
                        BimCardAction("+ Cilindro", "object-add-cylinder") { add(fresh(BimPartShape.CYLINDER)) }
                        BimCardAction("Duplicar", "object-duplicate") { add(part.copy(name = newName())) }
                        if (draft.parts.size > 1) BimCardAction("Quitar", "object-remove-part") {
                            change(draft.copy(parts = draft.parts.filterIndexed { i, _ -> i != index }))
                            selected = (index - 1).coerceAtLeast(0)
                        }
                    }
                    OutlinedTextField(
                        part.name, { changePart(part.copy(name = it)) }, label = { Text("Nombre de la pieza") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    ChipRow {
                        BimPartShape.values().forEach {
                            Chip(it.label, it == part.shape, "object-shape-" + it.name) {
                                // Un contorno nuevo empieza como un rectángulo, para retocarlo.
                                changePart(part.copy(
                                    shape = it,
                                    profile = if (!it.free) emptyList() else part.profile.ifEmpty { SQUARE }
                                ))
                            }
                        }
                    }
                    ChipRow {
                        Chip("Sólido", !part.void, "object-solid") { changePart(part.copy(void = false)) }
                        Chip("Hueco", part.void, "object-void") { changePart(part.copy(void = true)) }
                    }
                    if (part.void) Text(
                        "Un hueco vacía las piezas que están antes que él en la lista.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (part.shape.free) ProfilePad(part.profile) { changePart(part.copy(profile = it)) }
                    if (!part.void) ChipRow {
                        BimPartFinish.values().forEach {
                            Chip(it.label, it == part.finish, "object-finish-" + it.name) {
                                changePart(part.copy(finish = it))
                            }
                        }
                    }
                    val spans = listOf(
                        Triple("A lo ancho", part.x, draft.widthMm), Triple("A lo fondo", part.y, draft.depthMm),
                        Triple("En altura", part.z, draft.heightMm)
                    )
                    spans.forEachIndexed { axis, (title, span, total) ->
                        fun put(value: BimSpan) = changePart(
                            when (axis) {
                                0 -> part.copy(x = value)
                                1 -> part.copy(y = value)
                                else -> part.copy(z = value)
                            }
                        )
                        Text("$title: sujeta a", style = MaterialTheme.typography.titleSmall)
                        ChipRow {
                            BimAnchor.values().forEach {
                                Chip(anchorLabel(axis, it), it == span.anchor, "object-anchor-$axis-" + it.name) {
                                    put(span.anchored(it, total))
                                }
                            }
                        }
                        val stretch = span.anchor == BimAnchor.STRETCH
                        val first = when (span.anchor) {
                            BimAnchor.STRETCH -> "Margen " + anchorLabel(axis, BimAnchor.START).lowercase()
                            BimAnchor.CENTER -> "Desplazamiento"
                            else -> "Separación"
                        }
                        val second = if (stretch) "Margen " + anchorLabel(axis, BimAnchor.END).lowercase()
                        else listOf("Ancho", "Fondo", "Alto")[axis]
                        val solved = runCatching { span.resolved(names) }.getOrDefault(span)
                        SpanField(
                            first, span.a, span.aFormula, solved.a, "object-a-$axis", names, Modifier.fillMaxWidth()
                        ) { number, formula -> put(span.copy(a = number, aFormula = formula)) }
                        SpanField(
                            second, span.b, span.bFormula, solved.b, "object-b-$axis", names, Modifier.fillMaxWidth()
                        ) { number, formula -> put(span.copy(b = number, bFormula = formula)) }
                    }
                    Text("Medidas propias (para las fórmulas)", style = MaterialTheme.typography.titleSmall)
                    draft.parameters.forEachIndexed { number, parameter ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Millimetres(parameter.name, parameter.valueMm, "object-parameter-$number", Modifier.weight(1f)) {
                                change(draft.copy(parameters = draft.parameters.mapIndexed { i, old ->
                                    if (i == number) old.copy(valueMm = it) else old
                                }))
                            }
                            TextButton(onClick = {
                                change(draft.copy(parameters = draft.parameters.filterIndexed { i, _ -> i != number }))
                            }) { Text("Quitar") }
                        }
                    }
                    var parameterName by remember { mutableStateOf("") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            parameterName, { parameterName = it.filter { c -> c.isLetterOrDigit() || c == '_' } },
                            label = { Text("Nombre, p. ej. espesor") }, singleLine = true,
                            modifier = Modifier.weight(1f).testTag("object-parameter-name")
                        )
                        TextButton(
                            onClick = {
                                change(draft.copy(parameters = draft.parameters + BimParameter(parameterName, 20.0)))
                                parameterName = ""
                            },
                            enabled = parameterName.isNotEmpty(), modifier = Modifier.testTag("object-parameter-add")
                        ) { Text("Añadir") }
                    }
                    Text("Tipos (medidas guardadas)", style = MaterialTheme.typography.titleSmall)
                    ChipRow {
                        draft.types.forEach { type ->
                            Chip(type.name, type.widthMm == draft.widthMm && type.depthMm == draft.depthMm &&
                                type.heightMm == draft.heightMm, "object-type-" + type.name) {
                                change(draft.copy(
                                    widthMm = type.widthMm, depthMm = type.depthMm, heightMm = type.heightMm,
                                    parameters = draft.parameters.map {
                                        it.copy(valueMm = type.values[it.name] ?: it.valueMm)
                                    }
                                ))
                            }
                        }
                    }
                    ChipRow {
                        val name = listOf(draft.widthMm, draft.depthMm, draft.heightMm)
                            .joinToString("×") { formatMillimeters(it / 10.0) }
                        val saved = draft.types.any { it.name == name }
                        BimCardAction(if (saved) "Quitar tipo $name" else "Guardar tipo $name", "object-add-type") {
                            change(draft.copy(
                                types = if (saved) draft.types.filter { it.name != name }
                                else draft.types + BimObjectType(
                                    name, draft.widthMm, draft.depthMm, draft.heightMm,
                                    draft.parameters.associate { it.name to it.valueMm }
                                )
                            ))
                        }
                    }
                    if (viewModel.objectLibrary().any { it.id == draft.id } &&
                        state.document.objectDefinition(draft.id) != null && viewModel.objectUses(draft.id) == 0
                    ) {
                        TextButton(onClick = { viewModel.removeObjectDefinition(draft.id) }) {
                            Text("Quitar de la biblioteca", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Guardar cambios") },
        text = { Text("Hay " + viewModel.objectUses(draft.id) + " colocados con este objeto.") },
        confirmButton = {
            TextButton(onClick = { asking = false; viewModel.saveObjectDraft(false) }) { Text("Cambiar todos") }
        },
        dismissButton = {
            TextButton(onClick = { asking = false; viewModel.saveObjectDraft(true) }) { Text("Guardar como copia") }
        }
    )
}

/**
 * Vista en volumen para editar: se gira arrastrando. Usa las mismas piezas que el proyecto,
 * con sus huecos, y decide punto a punto qué queda delante.
 */
@Composable
private fun BimObjectPreview(draft: BimObjectDefinition, selected: Int, modifier: Modifier) {
    var turn by remember { mutableStateOf(0.6f) }
    var tilt by remember { mutableStateOf(0.55f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val image = remember(draft, selected, turn, tilt, size) {
        if (size.width < 4 || size.height < 4 || BimObjects.problem(draft) != null) null
        else picture(draft, selected, turn.toDouble(), tilt.toDouble(), size.width / 2, size.height / 2, accent)
    }
    Canvas(
        modifier.testTag("object-preview").onSizeChanged { size = it }.pointerInput(Unit) {
            detectDragGestures { change, drag ->
                change.consume()
                turn += drag.x / 150f
                tilt = (tilt + drag.y / 200f).coerceIn(0.1f, 1.5f)
            }
        }
    ) {
        image?.let {
            drawImage(it, dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
        }
    }
}

/** Dibuja el objeto en una imagen de [wide] × [high] puntos con profundidad por punto. */
private fun picture(
    draft: BimObjectDefinition, selected: Int, turn: Double, tilt: Double, wide: Int, high: Int, accent: Int
): ImageBitmap {
    val w = draft.widthMm
    val d = draft.depthMm
    val h = draft.heightMm
    val scale = minOf(wide, high) / (maxOf(w, d, h).coerceAtLeast(1.0) * 1.35)
    /** Posición en la imagen y lo lejos que queda. */
    fun view(p: BimPoint3): DoubleArray {
        // El frente (y = fondo) mira al observador cuando no se ha girado.
        val px = p.xMm - w / 2.0
        val py = d / 2.0 - p.yMm
        val rx = px * cos(turn) - py * sin(turn)
        val ry = px * sin(turn) + py * cos(turn)
        val pz = p.zMm - h / 2.0
        return doubleArrayOf(
            wide / 2.0 + rx * scale, high / 2.0 - (pz * cos(tilt) + ry * sin(tilt)) * scale,
            ry * cos(tilt) - pz * sin(tilt)
        )
    }
    val pixels = IntArray(wide * high)
    val depth = DoubleArray(wide * high) { Double.MAX_VALUE }
    val solids = BimObjects.localSolids(draft, w, d, h)
    solids.forEach { solid ->
        solid.triangles.chunked(3).forEach triangle@{ (a, b, c) ->
            val p = view(a)
            val q = view(b)
            val r = view(c)
            // Más claro arriba; los lados cambian según su orientación.
            val nx = (b.yMm - a.yMm) * (c.zMm - a.zMm) - (b.zMm - a.zMm) * (c.yMm - a.yMm)
            val ny = (b.zMm - a.zMm) * (c.xMm - a.xMm) - (b.xMm - a.xMm) * (c.zMm - a.zMm)
            val nz = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
            val length = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-9)
            val light = if (nz / length > 0.7) 1.0 else 0.62 + 0.24 * abs(nx * 0.8 + ny * 0.6) / length
            val rgb = solid.finish.rgb
            val colour = (0xFF shl 24) or (((rgb shr 16 and 255) * light).toInt() shl 16) or
                (((rgb shr 8 and 255) * light).toInt() shl 8) or ((rgb and 255) * light).toInt()
            val area = (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0])
            if (abs(area) < 1e-9) return@triangle
            val left = floor(minOf(p[0], q[0], r[0])).toInt().coerceAtLeast(0)
            val right = ceil(maxOf(p[0], q[0], r[0])).toInt().coerceAtMost(wide - 1)
            val top = floor(minOf(p[1], q[1], r[1])).toInt().coerceAtLeast(0)
            val bottom = ceil(maxOf(p[1], q[1], r[1])).toInt().coerceAtMost(high - 1)
            for (y in top..bottom) for (x in left..right) {
                val u = ((q[0] - x) * (r[1] - y) - (q[1] - y) * (r[0] - x)) / area
                val v = ((r[0] - x) * (p[1] - y) - (r[1] - y) * (p[0] - x)) / area
                val t = 1.0 - u - v
                if (u < -1e-6 || v < -1e-6 || t < -1e-6) continue
                val z = u * p[2] + v * q[2] + t * r[2]
                val at = y * wide + x
                if (z < depth[at]) {
                    depth[at] = z
                    pixels[at] = colour
                }
            }
        }
    }
    // Las aristas, las de la pieza elegida al final y en color, solo donde no las tapa nada.
    val near = maxOf(w, d, h) * 0.012
    solids.sortedBy { it.index == selected }.forEach { solid ->
        val colour = if (solid.index == selected) accent else 0xFF555555.toInt()
        solid.edges.chunked(2).forEach { (a, b) ->
            val p = view(a)
            val q = view(b)
            val steps = ceil(maxOf(abs(q[0] - p[0]), abs(q[1] - p[1]))).toInt().coerceAtLeast(1)
            for (step in 0..steps) {
                val k = step.toDouble() / steps
                val x = (p[0] + (q[0] - p[0]) * k).roundToInt()
                val y = (p[1] + (q[1] - p[1]) * k).roundToInt()
                if (x !in 0 until wide || y !in 0 until high) continue
                val at = y * wide + x
                if (p[2] + (q[2] - p[2]) * k <= depth[at] + near) pixels[at] = colour
            }
        }
    }
    return Bitmap.createBitmap(pixels, wide, high, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Una medida de una pieza: número fijo o fórmula. */
@Composable
private fun SpanField(
    label: String, value: Double, formula: String?, result: Double, tag: String, names: Map<String, Double>,
    modifier: Modifier, change: (Double, String?) -> Unit
) {
    var writing by remember { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (formula == null) Millimetres(label, value, tag, Modifier.weight(1f)) { change(it, null) }
        else OutlinedButton(onClick = { writing = true }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
            Text("$label = $formula (" + formatMillimeters(result) + ")", maxLines = 2)
        }
        TextButton(onClick = { writing = true }, modifier = Modifier.testTag("$tag-fx")) { Text("fx") }
    }
    if (writing) FormulaDialog(label, formula ?: formatMillimeters(value), names, formula != null,
        onAccept = { text, number -> writing = false; change(number, text) },
        onFixed = { writing = false; change(result, null) },
        onDismiss = { writing = false }
    )
}

@Composable
private fun FormulaDialog(
    label: String, initial: String, names: Map<String, Double>, isFormula: Boolean,
    onAccept: (String, Double) -> Unit, onFixed: () -> Unit, onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    val result = runCatching { BimFormula.evaluate(text, names) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fórmula de " + label.lowercase()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    text, { text = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("object-formula")
                )
                ChipRow {
                    (names.keys.toList() + listOf("+", "-", "*", "/", "(", ")")).forEach { word ->
                        TextButton(onClick = { text += if (word.length == 1 && word in "+-*/()") " $word " else word }) {
                            Text(word)
                        }
                    }
                }
                Text(
                    result.fold({ "Da " + formatMillimeters(it) + " mm" }, { it.message.orEmpty() }),
                    color = if (result.isSuccess) Color.Unspecified else MaterialTheme.colorScheme.error
                )
                if (isFormula) TextButton(onClick = onFixed) { Text("Volver a un número fijo") }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { result.getOrNull()?.let { onAccept(text.trim(), it) } }, enabled = result.isSuccess,
                modifier = Modifier.testTag("object-formula-accept")
            ) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

/**
 * Contorno libre: se arrastran los puntos; tocando el signo + entre dos se añade otro. El
 * punto elegido puede ser recto o curvo.
 */
@Composable
private fun ProfilePad(points: List<BimProfilePoint>, change: (List<BimProfilePoint>) -> Unit) {
    var chosen by remember { mutableIntStateOf(0) }
    val index = chosen.coerceIn(0, points.lastIndex)
    val latest by rememberUpdatedState(points)
    val apply by rememberUpdatedState(change)
    // Mientras se arrastra se dibuja esto; se guarda al soltar.
    var moving by remember { mutableStateOf<List<BimProfilePoint>?>(null) }
    val shown = moving ?: points
    val line = MaterialTheme.colorScheme.primary
    val soft = MaterialTheme.colorScheme.outline
    val margin = 0.08f
    Canvas(
        Modifier.fillMaxWidth().height(260.dp).testTag("object-profile").pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val current = latest
                val pad = size.width * margin
                val high = size.height * margin
                fun screen(u: Double, v: Double) =
                    Offset(pad + u.toFloat() * (size.width - 2 * pad), size.height - high - v.toFloat() * (size.height - 2 * high))
                val reach = 28.dp.toPx()
                var grabbed = current.indices.minByOrNull { (screen(current[it].u, current[it].v) - down.position).getDistance() }
                    ?.takeIf { (screen(current[it].u, current[it].v) - down.position).getDistance() <= reach }
                var base = current
                if (grabbed == null && current.size < BimObjects.MAX_POINTS) {
                    // Un + a medio lado parte ese lado en dos.
                    val side = current.indices.firstOrNull {
                        val a = current[it]
                        val b = current[(it + 1) % current.size]
                        (screen((a.u + b.u) / 2, (a.v + b.v) / 2) - down.position).getDistance() <= reach
                    }
                    if (side != null) {
                        val a = current[side]
                        val b = current[(side + 1) % current.size]
                        base = current.toMutableList().also {
                            it.add(side + 1, BimProfilePoint((a.u + b.u) / 2, (a.v + b.v) / 2))
                        }
                        grabbed = side + 1
                    }
                }
                val point = grabbed ?: return@awaitEachGesture
                chosen = point
                down.consume()
                var result = base
                while (true) {
                    val event = awaitPointerEvent()
                    val finger = event.changes.first()
                    if (!finger.pressed) break
                    // A pasos de un cuadro de la rejilla pequeña, para que las líneas queden rectas.
                    fun snap(value: Float) = (value.coerceIn(0f, 1f) * 40).roundToInt() / 40.0
                    val u = snap((finger.position.x - pad) / (size.width - 2 * pad))
                    val v = snap((size.height - high - finger.position.y) / (size.height - 2 * high))
                    if ((finger.position - down.position).getDistance() > 6.dp.toPx()) {
                        result = base.mapIndexed { i, it -> if (i == point) it.copy(u = u, v = v) else it }
                        moving = result
                    }
                    finger.consume()
                }
                moving = null
                if (result != latest) apply(result)
            }
        }
    ) {
        val pad = size.width * margin
        val high = size.height * margin
        fun screen(u: Double, v: Double) =
            Offset(pad + u.toFloat() * (size.width - 2 * pad), size.height - high - v.toFloat() * (size.height - 2 * high))
        for (i in 0..4) {
            drawLine(soft.copy(alpha = 0.3f), screen(i / 4.0, 0.0), screen(i / 4.0, 1.0), 1f)
            drawLine(soft.copy(alpha = 0.3f), screen(0.0, i / 4.0), screen(1.0, i / 4.0), 1f)
        }
        val curve = BimObjects.outlinePreview(shown)
        curve.indices.forEach {
            val a = curve[it]
            val b = curve[(it + 1) % curve.size]
            drawLine(line, screen(a.xMm, a.yMm), screen(b.xMm, b.yMm), 3f)
        }
        shown.indices.forEach {
            val a = shown[it]
            val b = shown[(it + 1) % shown.size]
            val mid = screen((a.u + b.u) / 2, (a.v + b.v) / 2)
            drawLine(soft, mid - Offset(8f, 0f), mid + Offset(8f, 0f), 2f)
            drawLine(soft, mid - Offset(0f, 8f), mid + Offset(0f, 8f), 2f)
            val at = screen(a.u, a.v)
            if (a.smooth) drawCircle(line, 14f, at) else drawRect(line, at - Offset(12f, 12f), Size(24f, 24f))
            if (it == index) drawCircle(line, 26f, at, style = Stroke(3f))
        }
    }
    ChipRow {
        val point = shown[index.coerceAtMost(shown.lastIndex)]
        fun set(new: BimProfilePoint) = change(points.mapIndexed { i, it -> if (i == index) new else it })
        Chip("Punto recto", !point.smooth, "object-point-corner") { set(point.copy(smooth = false)) }
        Chip("Punto curvo", point.smooth, "object-point-smooth") { set(point.copy(smooth = true)) }
        if (points.size > 3) BimCardAction("Quitar punto", "object-point-remove") {
            change(points.filterIndexed { i, _ -> i != index })
            chosen = (index - 1).coerceAtLeast(0)
        }
    }
}
