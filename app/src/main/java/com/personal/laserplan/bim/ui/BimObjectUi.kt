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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
            it.widthMm == element.widthMm && it.depthMm == element.depthMm && it.heightMm == element.heightMm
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
                                changePart(part.copy(shape = it))
                            }
                        }
                    }
                    ChipRow {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Millimetres(first, span.a, "object-a-$axis", Modifier.weight(1f)) {
                                put(span.copy(a = it))
                            }
                            Millimetres(second, span.b, "object-b-$axis", Modifier.weight(1f)) {
                                put(span.copy(b = it))
                            }
                        }
                    }
                    Text("Tipos (medidas guardadas)", style = MaterialTheme.typography.titleSmall)
                    ChipRow {
                        draft.types.forEach { type ->
                            Chip(type.name, type.widthMm == draft.widthMm && type.depthMm == draft.depthMm &&
                                type.heightMm == draft.heightMm, "object-type-" + type.name) {
                                change(draft.copy(
                                    widthMm = type.widthMm, depthMm = type.depthMm, heightMm = type.heightMm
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
                                else draft.types + BimObjectType(name, draft.widthMm, draft.depthMm, draft.heightMm)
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
 * Vista en volumen para editar: se gira arrastrando. Es un dibujo sencillo, de atrás hacia
 * delante; la vista 3D del proyecto es la exacta.
 */
@Composable
private fun BimObjectPreview(draft: BimObjectDefinition, selected: Int, modifier: Modifier) {
    var turn by remember { mutableStateOf(0.6f) }
    var tilt by remember { mutableStateOf(0.55f) }
    val accent = MaterialTheme.colorScheme.primary
    Canvas(
        modifier.testTag("object-preview").pointerInput(Unit) {
            detectDragGestures { change, drag ->
                change.consume()
                turn += drag.x / 150f
                tilt = (tilt + drag.y / 200f).coerceIn(0.1f, 1.5f)
            }
        }
    ) {
        if (BimObjects.problem(draft) != null) return@Canvas
        val w = draft.widthMm
        val d = draft.depthMm
        val h = draft.heightMm
        /** Punto del objeto visto en pantalla: x, y y lo lejos que queda. */
        fun view(x: Double, y: Double, z: Double): Triple<Double, Double, Double> {
            // El frente (y = fondo) mira al observador cuando no se ha girado.
            val px = x - w / 2.0
            val py = d / 2.0 - y
            val rx = px * cos(turn.toDouble()) - py * sin(turn.toDouble())
            val ry = px * sin(turn.toDouble()) + py * cos(turn.toDouble())
            val pz = z - h / 2.0
            return Triple(
                rx, -(pz * cos(tilt.toDouble()) + ry * sin(tilt.toDouble())),
                ry * cos(tilt.toDouble()) - pz * sin(tilt.toDouble())
            )
        }
        val reach = maxOf(w, d, h).coerceAtLeast(1.0)
        val scale = minOf(size.width, size.height) / (reach * 1.35)
        class Face(val points: List<Offset>, val depth: Double, val color: Color, val part: Int)
        val faces = ArrayList<Face>()
        draft.parts.forEachIndexed { number, part ->
            val ring = BimObjects.footprint(part, w, d)
            val (z0, z1) = part.z.range(h)
            fun face(corners: List<Triple<Double, Double, Double>>, light: Float) {
                val seen = corners.map { view(it.first, it.second, it.third) }
                val rgb = part.finish.rgb
                faces += Face(
                    seen.map {
                        Offset(
                            (size.width / 2 + it.first * scale).toFloat(),
                            (size.height / 2 + it.second * scale).toFloat()
                        )
                    },
                    seen.sumOf { it.third } / seen.size,
                    Color(
                        (rgb shr 16 and 255) / 255f * light, (rgb shr 8 and 255) / 255f * light,
                        (rgb and 255) / 255f * light
                    ),
                    number
                )
            }
            face(ring.map { Triple(it.xMm, it.yMm, z1) }, 1f)
            ring.indices.forEach { i ->
                val a = ring[i]
                val b = ring[(i + 1) % ring.size]
                face(
                    listOf(
                        Triple(a.xMm, a.yMm, z0), Triple(b.xMm, b.yMm, z0),
                        Triple(b.xMm, b.yMm, z1), Triple(a.xMm, a.yMm, z1)
                    ),
                    if (i % 2 == 0) 0.82f else 0.68f
                )
            }
        }
        faces.sortedByDescending { it.depth }.forEach { face ->
            val path = Path().apply {
                moveTo(face.points[0].x, face.points[0].y)
                face.points.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            drawPath(path, face.color)
            drawPath(
                path, if (face.part == selected) accent else Color(0x66000000),
                style = Stroke(if (face.part == selected) 2.5f else 1f)
            )
        }
    }
}
