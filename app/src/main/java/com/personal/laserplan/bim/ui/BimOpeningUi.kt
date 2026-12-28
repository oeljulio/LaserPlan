package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.deleteSelectedOpening
import com.personal.laserplan.bim.presentation.editOpeningStyle
import com.personal.laserplan.bim.presentation.newOpeningStyle
import com.personal.laserplan.bim.presentation.placeOpening
import com.personal.laserplan.bim.presentation.previewOpening
import com.personal.laserplan.bim.presentation.selectOpening
import com.personal.laserplan.bim.presentation.setOpeningSize
import com.personal.laserplan.bim.presentation.setOpeningType
import com.personal.laserplan.bim.presentation.updateOpening
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimCarpentryPart
import com.personal.laserplan.geometry.bim.BimCutPlane
import com.personal.laserplan.geometry.bim.BimCutRelation
import com.personal.laserplan.geometry.bim.BimOpeningWarnings
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimOpeningCarpentry
import com.personal.laserplan.geometry.bim.BimOpeningOperation
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningPlacement
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSillHeight
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2

private fun BimOpeningType.label() = when (this) {
    BimOpeningType.DOOR -> "Puerta"
    BimOpeningType.WINDOW -> "Ventana"
    BimOpeningType.PASSAGE -> "Paso"
}

private fun number(value: Double) = String.format(Locale.US, "%.1f", value).removeSuffix(".0")

private fun String.millimeters() = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

/** Nombres de las esquinas inicial y final del muro tal como se ven en pantalla. */
private fun sides(document: BimDocument, opening: BimOpening): Pair<String, String> {
    val wall = document.wall(opening.hostWallId)!!
    val start = document.node(wall.startNodeId)!!.position
    val end = document.node(wall.endNodeId)!!.position
    val dx = end.xMm - start.xMm
    val dy = end.yMm - start.yMm
    return if (abs(dx) >= abs(dy)) {
        if (dx > 0) "izquierda" to "derecha" else "derecha" to "izquierda"
    } else {
        if (dy > 0) "abajo" to "arriba" else "arriba" to "abajo"
    }
}

/** Un dedo coloca el hueco y lo fija al soltar; dos dedos desplazan y acercan. */
internal fun Modifier.bimPlaceOpening(
    viewModel: BimEditorViewModel,
    state: State<BimEditorUiState>,
    tolerancePx: Double
): Modifier = pointerInput(viewModel) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val width = size.width.toDouble()
        val height = size.height.toDouble()
        fun preview(position: Offset) {
            val camera = state.value.viewport
            val point = camera.screenToModel(position.x.toDouble(), position.y.toDouble(), width, height)
            viewModel.previewOpening(point, tolerancePx / camera.scaleFor(width, height))
        }
        preview(down.position)
        down.consume()
        var navigating = false
        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                navigating = true
                viewModel.previewOpening(null, 0.0)
                val centroid = event.calculateCentroid()
                val pan = event.calculatePan()
                viewModel.transformViewport(
                    event.calculateZoom().toDouble(), pan.x.toDouble(), pan.y.toDouble(),
                    centroid.x - width / 2.0, centroid.y - height / 2.0
                )
            } else if (!navigating) {
                pressed.firstOrNull()?.let { preview(it.position) }
            }
            event.changes.forEach { if (it.positionChanged()) it.consume() }
            if (pressed.isEmpty()) break
        }
        if (!navigating) viewModel.placeOpening()
    }
}

/** Corte del muro en el hueco, con sus jambas y la carpintería. */
internal fun DrawScope.drawOpening(
    state: BimEditorUiState,
    opening: BimOpening,
    background: Color,
    ink: Color
) {
    val wall = state.document.wall(opening.hostWallId) ?: return
    val start = state.document.node(wall.startNodeId)?.position ?: return
    val end = state.document.node(wall.endNodeId)?.position ?: return
    val length = start.distanceTo(end)
    if (length <= 0.0) return
    val ux = (end.xMm - start.xMm) / length
    val uy = (end.yMm - start.yMm) / length
    val camera = state.viewport
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val from = opening.offsetFromStartMm
    val to = from + opening.widthMm
    val half = wall.thicknessMm / 2.0

    /** Punto a [station] mm del inicio y [side] mm a la izquierda del eje. */
    fun at(station: Double, side: Double): Offset {
        val p = camera.modelToScreen(
            BimPoint2(start.xMm + ux * station - uy * side, start.yMm + uy * station + ux * side), width, height
        )
        return Offset(p.xPx.toFloat(), p.yPx.toFloat())
    }
    fun rectangle(a: Double, b: Double, near: Double, far: Double) = Path().apply {
        val corners = listOf(at(a, far), at(b, far), at(b, near), at(a, near))
        moveTo(corners[0].x, corners[0].y)
        corners.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    val relation = BimCutPlane.of(opening, wall, state.cutHeightMm)
    if (relation != BimCutRelation.CUT) {
        // Muro sin cortar en esa zona: por encima se indica en discontinuo; por
        // debajo solo se ve al colocarlo o seleccionarlo.
        val marked = opening.id == state.selectedOpeningId || opening.id == state.openingPreview?.id
        val lowWall = BimCutPlane.of(wall, state.cutHeightMm) == BimCutRelation.BELOW
        if (relation == BimCutRelation.ABOVE || marked) {
            drawPath(
                rectangle(from, to, -half, half), ink,
                style = Stroke(1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)))
            )
        } else if (lowWall) {
            listOf(from, to).forEach { drawLine(ink, at(it, half), at(it, -half), 1f) }
        }
        return
    }
    // El corte sobrepasa las caras para borrar también su contorno.
    val over = 1.5 / camera.scaleFor(width, height)
    drawPath(rectangle(from, to, -half - over, half + over), background)
    // Por debajo del plano de corte se ven los bordes del alféizar.
    val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0
    if (sill > 0.0) listOf(half, -half).forEach { drawLine(ink, at(from, it), at(to, it), 1f) }
    listOf(from, to).forEach { drawLine(ink, at(it, half), at(it, -half), 2f) }

    val style = opening.styleId?.let(state.document::openingStyle)
        ?: state.drawingStyle?.takeIf { it.id == opening.styleId } ?: return
    BimOpeningCarpentry.pieces(opening, style, wall).forEach { piece ->
        val path = rectangle(from + piece.fromMm, from + piece.toMm, piece.nearMm, piece.farMm)
        drawPath(
            path,
            when (piece.part) {
                BimCarpentryPart.FRAME -> Color(0xFF8C7B6B)
                BimCarpentryPart.SASH -> Color(0xFFB09C86)
                BimCarpentryPart.LEAF -> Color(0xFFC9A77C)
                BimCarpentryPart.GLASS -> Color(0xFF9CCDF0)
            }
        )
        drawPath(path, ink, style = Stroke(1f))
    }

    // Guía de apertura, solo al colocar o seleccionar: no es parte del modelo.
    val guided = opening.id == state.selectedOpeningId || opening.id == state.openingPreview?.id
    if (!guided || style.category != BimOpeningType.DOOR || style.operation != BimOpeningOperation.SWING) return
    val (outer, inner) = BimOpeningCarpentry.frameSides(style, wall)
    val side = if (opening.opensRight) minOf(outer, inner) else maxOf(outer, inner)
    val leaves = (0 until style.leaves).map { index ->
        val atEnd = if (style.leaves == 2) index == 1 else opening.hingeAtEnd
        val hinge = if (atEnd) to - style.frameWidthMm else from + style.frameWidthMm
        Triple(hinge, atEnd, style.widthMm)
    }
    leaves.forEach { (hinge, atEnd, radiusMm) ->
        val pivot = at(hinge, side)
        val leafEnd = at(hinge, side + if (opening.opensRight) -radiusMm else radiusMm)
        val closed = at(hinge + if (atEnd) -radiusMm else radiusMm, side)
        val dashes = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
        drawLine(ink, pivot, leafEnd, 1f, pathEffect = dashes)
        val radius = (closed - pivot).getDistance()
        fun angle(point: Offset) = Math.toDegrees(atan2(point.y - pivot.y, point.x - pivot.x).toDouble())
        var sweep = angle(leafEnd) - angle(closed)
        if (sweep > 180.0) sweep -= 360.0
        if (sweep < -180.0) sweep += 360.0
        drawArc(
            ink, angle(closed).toFloat(), sweep.toFloat(), useCenter = false,
            topLeft = pivot - Offset(radius, radius), size = Size(radius * 2, radius * 2),
            style = Stroke(1f, pathEffect = dashes)
        )
    }
}

/** Distancias a las esquinas del hueco que se está colocando. */
@Composable
internal fun BimOpeningReadout(document: BimDocument, preview: BimOpening, modifier: Modifier) {
    val distances = BimOpeningPlacement.distances(document, preview)
    val names = sides(document, preview)
    Surface(modifier = modifier, tonalElevation = 4.dp, shape = MaterialTheme.shapes.small) {
        Text(
            "A la " + names.first + ": " + number(distances.first) + " mm  ·  a la " + names.second + ": " +
                number(distances.second) + " mm",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/** Clase y medidas de los huecos que se van a colocar. */
@Composable
internal fun BimOpeningOptions(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    val current = state.openingSizes.getValue(state.openingType)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BimOpeningType.values().forEach { type ->
                FilterChip(
                    selected = state.openingType == type,
                    onClick = { viewModel.setOpeningType(type) },
                    label = { Text(type.label()) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (state.openingType != BimOpeningType.PASSAGE) {
            val style = state.drawingStyle
            BimOpeningStyleSelector(state.document, state.openingType, style?.id, viewModel)
            if (style != null) {
                Row {
                    Text(
                        "Hueco " + number(style.holeWidthMm) + " × " + number(style.holeHeightMm) + " mm",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f).padding(top = 12.dp)
                    )
                    TextButton(onClick = {
                        if (state.document.openingStyle(style.id) != null) viewModel.editOpeningStyle(style.id)
                        else viewModel.newOpeningStyle(style)
                    }) { Text("Editar tipo") }
                }
                return@Column
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Measure("Ancho", current.widthMm, state.openingType, Modifier.weight(1f), "opening-width") {
                viewModel.setOpeningSize(current.copy(widthMm = it))
            }
            Measure("Alto", current.heightMm, state.openingType, Modifier.weight(1f), "opening-height") {
                viewModel.setOpeningSize(current.copy(heightMm = it))
            }
            if (state.openingType == BimOpeningType.WINDOW) {
                Measure("Alféizar", current.sillMm, state.openingType, Modifier.weight(1f), "opening-sill") {
                    viewModel.setOpeningSize(current.copy(sillMm = it))
                }
            }
        }
    }
}

@Composable
private fun Measure(
    label: String,
    value: Double,
    type: BimOpeningType,
    modifier: Modifier,
    tag: String,
    onValue: (Double) -> Unit
) {
    var text by remember(type, label) { mutableStateOf(number(value)) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; it.millimeters()?.let(onValue) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.testTag(tag)
    )
}

/** Propiedades del hueco tocado. */
@Composable
internal fun BimOpeningProperties(state: BimEditorUiState, opening: BimOpening, viewModel: BimEditorViewModel) {
    val focus = LocalFocusManager.current
    val distances = BimOpeningPlacement.distances(state.document, opening)
    val names = sides(state.document, opening)
    val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm
    val initial = listOf(
        number(opening.widthMm), number(opening.heightMm), sill?.let(::number) ?: "",
        number(distances.first), number(distances.second)
    )
    var texts by remember(opening, distances) { mutableStateOf(initial) }

    @Composable
    fun field(index: Int, label: String, modifier: Modifier) = OutlinedTextField(
        value = texts[index],
        onValueChange = { value -> texts = texts.toMutableList().also { it[index] = value } },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.testTag("opening-field-$index")
    )

    Column(modifier = Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                opening.type.label() + " (mm)", style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f).padding(top = 12.dp)
            )
            TextButton(onClick = viewModel::deleteSelectedOpening) {
                Text("Borrar", color = MaterialTheme.colorScheme.error)
            }
            TextButton(onClick = { viewModel.selectOpening(null) }) { Text("Cerrar") }
        }
        val style = opening.styleId?.let(state.document::openingStyle)
        if (opening.type != BimOpeningType.PASSAGE) {
            BimOpeningStyleSelector(state.document, opening.type, opening.styleId, viewModel)
        }
        if (style != null) {
            val wall = state.document.wall(opening.hostWallId)!!
            if ((style.frameDepthMm ?: 0.0) + style.setbackMm > wall.thicknessMm) {
                Text(
                    "El marco sobresale del muro con estas medidas.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall
                )
            }
            TextButton(onClick = { viewModel.editOpeningStyle(style.id) }) { Text("Editar tipo") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Con tipo, el ancho y el alto salen de él.
            if (style == null) {
                field(0, "Ancho", Modifier.weight(1f))
                field(1, "Alto", Modifier.weight(1f))
            }
            if (opening.type == BimOpeningType.WINDOW) field(2, "Alféizar", Modifier.weight(1f))
            if (opening.type == BimOpeningType.DOOR) field(2, "Umbral", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            field(3, "A la " + names.first, Modifier.weight(1f))
            field(4, "A la " + names.second, Modifier.weight(1f))
        }
        Button(
            onClick = {
                val values = texts.map { it.millimeters() }
                val wide = values[0]
                val high = values[1]
                val bottom = if (opening.type == BimOpeningType.PASSAGE) 0.0 else values[2]
                val first = values[3]
                val second = values[4]
                if (wide == null || high == null || bottom == null || first == null || second == null) {
                    viewModel.showMessage("Introduce medidas válidas en milímetros.")
                } else {
                    // Manda la distancia que se haya escrito; sin cambios, se queda donde está.
                    val offset = when {
                        texts[3] != initial[3] -> opening.offsetFromStartMm - distances.first + first
                        texts[4] != initial[4] ->
                            opening.offsetFromStartMm + opening.widthMm + distances.second - second - wide
                        else -> opening.offsetFromStartMm
                    }
                    focus.clearFocus(force = true)
                    viewModel.updateOpening(
                        opening.copy(
                            widthMm = if (texts[0] != initial[0]) wide else opening.widthMm,
                            heightMm = if (texts[1] != initial[1]) high else opening.heightMm,
                            sillHeightMm = if (texts[2] != initial[2]) BimSillHeight.Defined(bottom)
                                else opening.sillHeightMm,
                            offsetFromStartMm = offset
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Aplicar") }
        if (opening.type != BimOpeningType.WINDOW) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = opening.accessible,
                    onClick = { viewModel.updateOpening(opening.copy(accessible = !opening.accessible)) },
                    label = { Text("Accesible") }
                )
                if (opening.type == BimOpeningType.DOOR) {
                    FilterChip(
                        selected = opening.evacuation,
                        onClick = { viewModel.updateOpening(opening.copy(evacuation = !opening.evacuation)) },
                        label = { Text("Evacuación") }
                    )
                }
            }
        }
        BimOpeningSummary(state.document, style, state.climateZone, viewModel::setClimateZone)
        BimOpeningWarnings.of(state.document, opening, state.climateZone).forEach {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
        }
        if (opening.type == BimOpeningType.DOOR) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { viewModel.updateOpening(opening.copy(hingeAtEnd = !opening.hingeAtEnd)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Voltear mano") }
                OutlinedButton(
                    onClick = { viewModel.updateOpening(opening.copy(opensRight = !opening.opensRight)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Voltear lado") }
            }
        }
    }
}
