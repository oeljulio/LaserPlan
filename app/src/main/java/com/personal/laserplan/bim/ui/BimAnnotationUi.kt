package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.deleteText
import com.personal.laserplan.bim.presentation.saveText
import com.personal.laserplan.bim.presentation.setTextSize
import com.personal.laserplan.bim.presentation.startMovingText
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimTitleBlock

/** Textos de la planta, a un tamaño proporcionado al zoom y siempre legible. */
@Composable
internal fun BimTextLayer(state: BimEditorUiState, size: IntSize) {
    val texts = state.document.draftingItems().filterIsInstance<BimDraftingText>()
        .filter { it.levelId == state.activeLevelId && it.id.value !in state.ownedDrafting }
    if (size.width <= 0 || size.height <= 0 || (texts.isEmpty() && state.textPoint == null)) return
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val ink = Color(0xFF344054)
    val selected = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize().clipToBounds()) {
        val scale = state.viewport.scaleFor(width, height)
        texts.forEach { item ->
            val at = state.viewport.modelToScreen(item.anchor, width, height)
            val pixels = (item.heightMm * scale).toFloat().coerceIn(10.dp.toPx(), 40.dp.toPx())
            val measured = measurer.measure(item.text, style.copy(fontSize = pixels.toSp(), lineHeight = pixels.toSp()))
            drawText(
                measured, if (item.id == state.selectedTextId) selected else ink,
                Offset(at.xPx.toFloat(), at.yPx.toFloat() - measured.size.height)
            )
        }
        state.textPoint?.let {
            val at = state.viewport.modelToScreen(it, width, height)
            drawCircle(selected, 8f, Offset(at.xPx.toFloat(), at.yPx.toFloat()))
        }
    }
}

/** Escribir o cambiar un texto del plano. */
@Composable
internal fun BimTextPanel(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    val current = state.document.draftingItems()
        .firstOrNull { it.id == state.selectedTextId } as? BimDraftingText
    var content by remember(state.selectedTextId, state.textPoint) { mutableStateOf(current?.text.orEmpty()) }
    OutlinedTextField(
        value = content,
        onValueChange = { content = it },
        singleLine = true,
        label = { Text("Texto") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { viewModel.saveText(content) }),
        modifier = Modifier.fillMaxWidth().testTag("text-field")
    )
    val scale = state.planSettings.scale.toDouble()
    val size = current?.let { it.heightMm / scale } ?: state.textSizeMm
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Pequeño" to 2.5, "Normal" to 3.5, "Grande" to 5.0).forEach { (label, value) ->
            FilterChip(selected = size == value, onClick = { viewModel.setTextSize(value) }, label = { Text(label) })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(onClick = { viewModel.saveText(content) }) { Text("Guardar texto") }
        if (current != null) {
            FilterChip(selected = state.movingText, onClick = viewModel::startMovingText, label = { Text("Mover") })
        }
        TextButton(onClick = viewModel::deleteText) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
    }
}

/** Datos del cajetín y norte; se guardan según se escriben. */
@Composable
internal fun BimTitleBlockEditor(
    block: BimTitleBlock,
    onChange: (BimTitleBlock) -> Unit,
    modifier: Modifier,
    /** Norte del emplazamiento; si existe, manda y aquí no se edita. */
    declaredNorth: Double? = null,
    onDone: () -> Unit
) {
    var north by remember { mutableStateOf(block.northDegrees?.let(::millimetres).orEmpty()) }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        @Composable
        fun field(label: String, value: String, tag: String, update: (String) -> BimTitleBlock) {
            OutlinedTextField(
                value = value, onValueChange = { onChange(update(it)) }, singleLine = true,
                label = { Text(label) }, modifier = Modifier.fillMaxWidth().testTag(tag)
            )
        }
        field("Proyecto", block.project, "title-project") { block.copy(project = it) }
        field("Situación", block.location, "title-location") { block.copy(location = it) }
        field("Promotor", block.client, "title-client") { block.copy(client = it) }
        field("Autor", block.author, "title-author") { block.copy(author = it) }
        field("Número de plano", block.number, "title-number") { block.copy(number = it) }
        field("Fecha", block.date, "title-date") { block.copy(date = it) }
        if (declaredNorth != null) {
            Text("Norte: ${millimetres(declaredNorth)}° (se cambia en Replanteo · Parcela)")
        } else OutlinedTextField(
            value = north,
            onValueChange = {
                north = it
                onChange(block.copy(northDegrees = it.trim().replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite)))
            },
            singleLine = true,
            label = { Text("Norte: grados a la derecha de arriba (vacío: sin norte)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth().testTag("title-north")
        )
        Button(onClick = onDone) { Text("Ver plano") }
    }
}
