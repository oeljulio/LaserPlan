package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.saveSpatialView
import com.personal.laserplan.bim.presentation.setCropBox
import com.personal.laserplan.bim.presentation.setTerrainInParcel
import com.personal.laserplan.bim.presentation.showCropHandles
import com.personal.laserplan.bim.presentation.updateSpatialView
import com.personal.laserplan.geometry.bim.BimClipBox
import com.personal.laserplan.geometry.bim.BimClipFace
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimScene
import kotlin.math.roundToLong

/** Las caras se mueven de cinco en cinco centímetros. */
private const val SNAP_MM = 50.0

/** Menos de estos píxeles por metro, la cara mira al observador y no se puede arrastrar. */
private const val MINIMUM_AXIS_PX = 6.0

/** Cara cuyo tirador está a menos de [reachPx] de [at], o nula. */
internal fun cropFaceAt(
    box: BimClipBox, camera: BimOrbitCamera, at: Offset, width: Double, height: Double, reachPx: Float
): BimClipFace? = BimClipFace.values().mapNotNull { face ->
    val spot = camera.project(box.centre(face), width, height) ?: return@mapNotNull null
    val distance = (Offset(spot.first.toFloat(), spot.second.toFloat()) - at).getDistance()
    if (distance <= reachPx) face to distance else null
}.minByOrNull { it.second }?.first

/** [box] con [face] llevada lo que el dedo se ha movido ([drag], en píxeles) sobre su eje. */
internal fun draggedCrop(
    box: BimClipBox, face: BimClipFace, camera: BimOrbitCamera, drag: Offset, width: Double, height: Double
): BimClipBox {
    val from = box.centre(face)
    val to = when (face.axis) {
        0 -> from.copy(xMm = from.xMm + 1000.0)
        1 -> from.copy(yMm = from.yMm + 1000.0)
        else -> from.copy(zMm = from.zMm + 1000.0)
    }
    val a = camera.project(from, width, height) ?: return box
    val b = camera.project(to, width, height) ?: return box
    val x = b.first - a.first
    val y = b.second - a.second
    val length = x * x + y * y
    if (length < MINIMUM_AXIS_PX * MINIMUM_AXIS_PX) return box
    val delta = (drag.x * x + drag.y * y) / length * 1000.0
    return box.moved(face, (delta / SNAP_MM).roundToLong() * SNAP_MM)
}

/** Aristas de la caja y un tirador en el centro de cada cara. */
internal fun DrawScope.drawCrop(box: BimClipBox, camera: BimOrbitCamera, ink: Color, chosen: BimClipFace?) {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val edges = box.edges()
    for (i in edges.indices step 2) {
        val a = camera.project(edges[i], width, height) ?: continue
        val b = camera.project(edges[i + 1], width, height) ?: continue
        drawLine(
            ink, Offset(a.first.toFloat(), a.second.toFloat()), Offset(b.first.toFloat(), b.second.toFloat()),
            1.5.dp.toPx()
        )
    }
    BimClipFace.values().forEach { face ->
        val spot = camera.project(box.centre(face), width, height) ?: return@forEach
        val at = Offset(spot.first.toFloat(), spot.second.toFloat())
        drawCircle(if (face == chosen) ink else Color.White, 9.dp.toPx(), at)
        drawCircle(ink, 9.dp.toPx(), at, style = Stroke(2.dp.toPx()))
    }
}

/**
 * Opciones de la vista 3D: caja de recorte, terreno dentro de la parcela y vistas guardadas.
 * [scene] es la escena sin recortar.
 */
@Composable
internal fun BimCropDialog(
    state: BimEditorUiState, viewModel: BimEditorViewModel, scene: BimScene, camera: BimOrbitCamera,
    selected: Set<String>, onClose: () -> Unit
) {
    val box = state.crop3d.box
    fun apply(next: BimClipBox?) {
        if (next != null) {
            viewModel.setCropBox(next)
            viewModel.showCropHandles(true)
            onClose()
        }
    }
    val open = state.open3d?.let { viewModel.sheets.view(it.viewId) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Recorte 3D") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Recortar a", style = MaterialTheme.typography.titleSmall)
                TextButton(
                    onClick = { apply(BimClipBox.around(scene.meshes.flatMap { it.triangles })) },
                    modifier = Modifier.testTag("crop-all")
                ) { Text("Todo el edificio") }
                if (selected.isNotEmpty()) TextButton(
                    onClick = {
                        apply(BimClipBox.around(scene.meshes.filter { it.elementId in selected }.flatMap { it.triangles }))
                    },
                    modifier = Modifier.testTag("crop-selection")
                ) { Text("Lo seleccionado") }
                state.document.levels().sortedByDescending { it.elevationMm }.forEach { level ->
                    TextButton(onClick = { apply(BimClipBox.level(state.document, level.id, scene)) }) {
                        Text(level.name)
                    }
                }
                if (box != null) {
                    CropSwitch("Mover las caras", state.cropHandles, "crop-handles") { viewModel.showCropHandles(it) }
                    TextButton(
                        onClick = { viewModel.setCropBox(null); onClose() }, modifier = Modifier.testTag("crop-off")
                    ) { Text("Quitar recorte") }
                }
                if (state.document.site.parcel.size >= 3 && state.document.site.terrain.isNotEmpty()) {
                    CropSwitch("Terreno solo en la parcela", state.crop3d.terrainInParcel, "crop-terrain") {
                        viewModel.setTerrainInParcel(it)
                    }
                }
                TextButton(
                    onClick = { viewModel.saveSpatialView(camera); onClose() }, modifier = Modifier.testTag("crop-save")
                ) { Text("Guardar como vista 3D") }
                if (open != null) TextButton(
                    onClick = { viewModel.updateSpatialView(camera); onClose() }
                ) { Text("Actualizar «${open.name}»") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}

@Composable
private fun CropSwitch(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}
