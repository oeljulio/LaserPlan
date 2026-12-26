package com.personal.laserplan.bim.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.render.FilamentSpatialRenderer
import com.personal.laserplan.bim.render.SpatialRenderer
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimSceneBuilder
import com.personal.laserplan.geometry.bim.BimWallRuns

/** Grados de giro por cada píxel independiente arrastrado. */
private const val DEGREES_PER_DP = 0.4f

/**
 * Vista 3D del modelo. Un dedo gira, dos desplazan y acercan, y un toque elige
 * el elemento. La cámara se guarda fuera para conservarla al volver.
 */
@Composable
internal fun Bim3DView(
    state: BimEditorUiState,
    camera: BimOrbitCamera?,
    onCamera: (BimOrbitCamera?) -> Unit,
    onPick: (String?) -> Unit
) {
    val scene = remember(state.document) { runCatching { BimSceneBuilder.build(state.document) }.getOrNull() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val context = LocalContext.current
    val renderer: SpatialRenderer? = remember {
        runCatching<SpatialRenderer> { FilamentSpatialRenderer(context) }.getOrNull()
    }
    DisposableEffect(renderer) { onDispose { renderer?.destroy() } }

    val selected = remember(state.document, state.selectedWallId, state.selectedOpeningId) {
        val walls = state.selectedWallId?.takeIf { state.document.wall(it) != null }
            ?.let { id -> BimWallRuns.of(state.document, id).wallIds.map { it.value } }.orEmpty()
        (walls + listOfNotNull(state.selectedOpeningId?.value)).toSet()
    }
    // Sin cámara (primera vez o «Ajustar») se encuadra todo el modelo.
    LaunchedEffect(scene, size, camera == null) {
        if (camera == null && scene != null && !scene.isEmpty && size.width > 0 && size.height > 0) {
            onCamera(BimOrbitCamera().fit(scene, size.width.toDouble() / size.height))
        }
    }
    val latestCamera = rememberUpdatedState(camera)
    val latestScene = rememberUpdatedState(scene)
    val latestPick = rememberUpdatedState(onPick)

    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { size = it }) {
        if (renderer != null && scene != null) {
            AndroidView(
                factory = { renderer.surface },
                modifier = Modifier.fillMaxSize(),
                update = {
                    renderer.show(scene, selected)
                    camera?.let { view -> renderer.look(view, scene) }
                }
            )
        }
        // Los gestos van encima del motor, así funcionan igual con él o sin él.
        Box(
            Modifier.fillMaxSize().testTag("bim-3d-view").pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var moved = 0f
                    var fingers = 1
                    var last = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        fingers = maxOf(fingers, pressed.size)
                        var view = latestCamera.value ?: continue
                        if (pressed.size >= 2) {
                            val pan = event.calculatePan()
                            if (event.calculateCentroid().x.isFinite()) {
                                view = view.zoom(event.calculateZoom().toDouble())
                                    .pan(pan.x.toDouble(), pan.y.toDouble(), this@pointerInput.size.height.toDouble())
                                onCamera(view)
                            }
                        } else if (fingers == 1) {
                            val change = pressed.single()
                            val delta = change.positionChange()
                            moved += delta.getDistance()
                            last = change.position
                            // Por debajo del umbral sigue siendo un toque.
                            if (moved > viewConfiguration.touchSlop) {
                                val step = DEGREES_PER_DP / density
                                onCamera(view.orbit(-(delta.x * step).toDouble(), (delta.y * step).toDouble()))
                            }
                        }
                        event.changes.forEach { it.consume() }
                    }
                    val view = latestCamera.value
                    val model = latestScene.value
                    if (fingers == 1 && moved <= viewConfiguration.touchSlop && view != null && model != null) {
                        latestPick.value(
                            view.pick(
                                model, last.x.toDouble(), last.y.toDouble(),
                                this@pointerInput.size.width.toDouble(), this@pointerInput.size.height.toDouble()
                            )
                        )
                    }
                }
            }
        )
        val notice = when {
            scene == null -> "No se pudo generar la vista 3D de este modelo."
            scene.isEmpty -> "No hay muros que mostrar."
            renderer == null -> "Este dispositivo no puede dibujar en 3D."
            else -> null
        }
        if (notice != null) {
            Text(
                notice,
                modifier = Modifier.align(Alignment.Center).background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
