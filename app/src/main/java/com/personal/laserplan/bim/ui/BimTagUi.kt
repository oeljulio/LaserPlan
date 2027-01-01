package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.deleteTag
import com.personal.laserplan.bim.presentation.finishTag
import com.personal.laserplan.bim.presentation.setTagCode
import com.personal.laserplan.bim.presentation.setTagLeader
import com.personal.laserplan.bim.presentation.shownTags
import com.personal.laserplan.bim.presentation.tagAll
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimTag
import com.personal.laserplan.geometry.bim.BimTagShape
import com.personal.laserplan.geometry.bim.BimTagTarget
import com.personal.laserplan.geometry.bim.BimTags
import kotlin.math.hypot

/** Etiquetas de la planta y la que se está colocando, que sigue al dedo. */
@Composable
internal fun BimTagLayer(state: BimEditorUiState, size: IntSize) {
    val pending = state.tagPending?.takeIf { state.activeTool == BimEditorTool.TAG }
    val tags = state.shownTags().filter { it.id != pending?.id }
    if (size.width <= 0 || size.height <= 0 || (tags.isEmpty() && pending == null)) return
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val ink = Color(0xFF344054)
    val selected = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize().clipToBounds()) {
        tags.forEach { drawTag(state, it, ink, measurer, style) }
        pending?.let {
            val finger = state.previewPoint
            val shown = if (finger == null) it else BimTags.moved(state.document, it, finger)
            drawTag(state, shown, selected, measurer, style)
        }
    }
}

private fun DrawScope.drawTag(
    state: BimEditorUiState, tag: BimTag, color: Color,
    measurer: TextMeasurer, style: TextStyle
) {
    fun screen(point: BimPoint2) =
        state.viewport.modelToScreen(point, size.width.toDouble(), size.height.toDouble())
            .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    val anchor = BimTags.anchor(state.document, tag.target, tag.targetId)?.let(::screen) ?: return
    val at = BimTags.position(state.document, tag)?.let(::screen) ?: return
    val text = measurer.measure(
        BimTags.text(state.document, tag),
        style.copy(color = color, textAlign = TextAlign.Center)
    )
    val halfHeight = text.size.height / 2f + 2.dp.toPx()
    val halfWidth = maxOf(text.size.width / 2f + 5.dp.toPx(), halfHeight)
    if (tag.leader) {
        val length = hypot(at.x - anchor.x, at.y - anchor.y)
        if (length > halfWidth) {
            drawLine(color, anchor, anchor + (at - anchor) * (1f - halfHeight / length), 1.5f)
            drawCircle(color, 3.dp.toPx(), anchor)
        }
    }
    val path = Path()
    when (BimTags.shape(state.document, tag)) {
        BimTagShape.CIRCLE -> path.addOval(
            androidx.compose.ui.geometry.Rect(at - Offset(halfWidth, halfWidth), Size(halfWidth * 2, halfWidth * 2))
        )
        BimTagShape.HEXAGON -> {
            path.moveTo(at.x - halfWidth, at.y - halfHeight)
            path.lineTo(at.x + halfWidth, at.y - halfHeight)
            path.lineTo(at.x + halfWidth + halfHeight / 2, at.y)
            path.lineTo(at.x + halfWidth, at.y + halfHeight)
            path.lineTo(at.x - halfWidth, at.y + halfHeight)
            path.lineTo(at.x - halfWidth - halfHeight / 2, at.y)
            path.close()
        }
        BimTagShape.BOX -> path.addRect(
            androidx.compose.ui.geometry.Rect(at - Offset(halfWidth, halfHeight), Size(halfWidth * 2, halfHeight * 2))
        )
        BimTagShape.DIAMOND -> {
            val wide = maxOf(halfWidth * 1.6f, halfHeight * 2.2f)
            path.moveTo(at.x - wide, at.y)
            path.lineTo(at.x, at.y - halfHeight * 1.3f)
            path.lineTo(at.x + wide, at.y)
            path.lineTo(at.x, at.y + halfHeight * 1.3f)
            path.close()
        }
    }
    drawPath(path, Color.White.copy(alpha = 0.9f))
    drawPath(path, color, style = Stroke(1.5.dp.toPx()))
    val corner = at - Offset(text.size.width / 2f, text.size.height / 2f)
    // Fuera de pantalla no se puede pintar texto.
    if (corner.x >= 0f && corner.y >= 0f && corner.x + text.size.width <= size.width &&
        corner.y + text.size.height <= size.height
    ) drawText(text, topLeft = corner)
}

/** «Una» a «una» con el dedo o «Todas» a la vez, con o sin línea, y lo de la etiqueta cogida. */
@Composable
internal fun BimTagOptions(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    val pending = state.tagPending
    Row(
        Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // De una en una es lo normal: se toca el elemento y se arrastra su etiqueta.
        FilterChip(selected = true, onClick = {}, label = { Text("Una") }, modifier = Modifier.testTag("tag-one"))
        FilledTonalButton(onClick = viewModel::tagAll, modifier = Modifier.testTag("tag-all")) { Text("Todas") }
        FilterChip(
            selected = state.tagLeader, onClick = { viewModel.setTagLeader(!state.tagLeader) },
            label = { Text("Línea") }, modifier = Modifier.testTag("tag-leader")
        )
        if (pending != null) {
            FilledTonalButton(onClick = viewModel::finishTag, modifier = Modifier.testTag("tag-done")) {
                Text("Listo")
            }
            TextButton(onClick = viewModel::deleteTag) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (pending != null) {
        OutlinedTextField(
            pending.code, viewModel::setTagCode, singleLine = true, modifier = Modifier.width(220.dp).testTag("tag-code"),
            label = {
                Text(
                    if (pending.target == BimTagTarget.ROOM) "Número del recinto"
                    else "Código (automático: " + BimTags.automaticCode(state.document, pending) + ")"
                )
            }
        )
    }
}
