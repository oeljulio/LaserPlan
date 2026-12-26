package com.personal.laserplan.bim.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.plan.BimSheetRenderer
import com.personal.laserplan.bim.plan.printSheet
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.geometry.bim.BimPaper
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPlanSheetBuilder
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Vista de plano: la lámina tal como saldrá en papel, derivada del modelo. */
@Composable
internal fun BimPlanScreen(
    state: BimEditorUiState,
    projectName: String,
    onSettings: (BimPlanSettings) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val settings = state.planSettings
    val title = projectName.ifBlank { "Plano" }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val projection = state.projection?.takeIf { state.projectionRevision == state.document.revision }
    val sheet = remember(projection, settings, state.cutHeightMm, title) {
        projection?.let {
            runCatching {
                BimPlanSheetBuilder.build(state.document, it, settings, state.cutHeightMm, title)
            }.getOrNull()
        }
    }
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
                    onClick = { onSettings(settings.copy(paper = paper)) },
                    label = { Text(paper.name) }
                )
            }
            BimPlanSettings.SCALES.forEach { scale ->
                FilterChip(
                    selected = settings.scale == scale,
                    onClick = { onSettings(settings.copy(scale = scale)) },
                    label = { Text("1:$scale") }
                )
            }
            FilterChip(
                selected = settings.hatched,
                onClick = { onSettings(settings.copy(hatched = !settings.hatched)) },
                label = { Text("Trama") }
            )
        }
        var zoom by remember(settings.paper) { mutableStateOf(1f) }
        var pan by remember(settings.paper) { mutableStateOf(Offset.Zero) }
        Canvas(
            Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color(0xFFD0D5DD))
                .testTag("bim-sheet-canvas")
                .pointerInput(settings.paper) {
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
        }
        val notes = sheet?.warnings ?: listOf(state.projectionError ?: "Preparando el plano…")
        (notes.take(3) + listOfNotNull(message)).forEach {
            Text(it, style = MaterialTheme.typography.labelMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val ready = sheet?.fits == true
            Button(
                onClick = {
                    message = null
                    runCatching { save.launch("$title 1-${settings.scale} ${settings.paper.name}.pdf") }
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
