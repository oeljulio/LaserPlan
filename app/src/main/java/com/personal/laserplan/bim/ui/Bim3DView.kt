package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.Bim3DReferences
import androidx.compose.ui.text.rememberTextMeasurer
import com.personal.laserplan.bim.presentation.showCropHandles
import com.personal.laserplan.geometry.bim.BimCreationView
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.modelHiddenIds
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.setCropBox
import com.personal.laserplan.bim.render.BimRenderLoad
import com.personal.laserplan.bim.render.SpatialRenderer
import com.personal.laserplan.geometry.bim.BimClipBox
import com.personal.laserplan.geometry.bim.BimClipFace
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimScene
import com.personal.laserplan.geometry.bim.BimSceneBuilder
import com.personal.laserplan.geometry.bim.BimWallRuns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Grados de giro por cada píxel independiente arrastrado. */
private const val DEGREES_PER_DP = 0.4f

/** Margen alrededor del dedo para elegir elementos finos. */
private const val TOUCH_TOLERANCE_DP = 18f

/** Lo que se puede mover el dedo y seguir siendo un toque. */
private const val TAP_SLOP_DP = 16f

/** Distancia a la que el dedo coge la cara de la caja de recorte. */
private const val CROP_HANDLE_REACH_DP = 28f

/** Punto de giro: el centro de lo seleccionado o, sin selección, el del modelo. */
private fun pivotFor(scene: BimScene, selected: Set<String>): BimPoint3 {
    val points = (scene.meshes + scene.openingVolumes).filter { it.elementId in selected }.flatMap { it.triangles }
    val corners = points.ifEmpty { listOf(scene.minimum, scene.maximum) }
    fun middle(value: (BimPoint3) -> Double) = (corners.minOf(value) + corners.maxOf(value)) / 2.0
    return BimPoint3(middle { it.xMm }, middle { it.yMm }, middle { it.zMm })
}

private const val SYNC_SCENE_LIMIT = 40

/**
 * Vista 3D del modelo. Un dedo gira, dos desplazan y acercan, y un toque elige
 * el elemento. La cámara se guarda fuera para conservarla al volver.
 */
@Composable
internal fun Bim3DView(
    state: BimEditorUiState,
    camera: BimOrbitCamera?,
    onCamera: (BimOrbitCamera?) -> Unit,
    onPick: (String?) -> Unit,
    viewModel: BimEditorViewModel,
    showTimings: Boolean = false,
    host: Bim3DHost = rememberBim3DHost(),
    /** Avisa mientras el dedo está moviendo algo, para enseñar sus medidas. */
    onMoving: (Boolean) -> Unit = {},
    /** En la vista 3D completa se puede crear; en la pantalla dividida, solo mirar. */
    creating: Boolean = false
) {
    // Lo ya calculado se usa al momento; los modelos pequeños se generan en el acto
    // y los grandes, fuera del hilo de la interfaz, mostrando mientras la escena anterior.
    val small = state.document.walls().size + state.document.elements().size <= SYNC_SCENE_LIMIT
    val placing = creating &&
        state.activeTool in
        setOf(BimEditorTool.OPENING, BimEditorTool.COLUMN, BimEditorTool.WALL, BimEditorTool.OBJECT)
    // Al crear se aparta un momento lo que tapa la planta en la que se trabaja.
    val hidden = remember(state.modelHiddenIds, state.document, state.activeLevelId, placing) {
        if (placing) state.modelHiddenIds + BimCreationView.covering(state.document, state.activeLevelId)
        else state.modelHiddenIds
    }
    val immediate = remember(state.document, hidden, small) {
        BimSceneBuilder.ready(state.document, hidden)
            ?: if (small) runCatching { BimSceneBuilder.build(state.document, hidden) }.getOrNull() else null
    }
    var failed by remember { mutableStateOf<Any?>(null) }
    var deferred by remember { mutableStateOf<Triple<Any, Set<String>, BimScene>?>(null) }
    LaunchedEffect(state.document, hidden, small) {
        if (immediate == null && !small) {
            val result = withContext(Dispatchers.Default) {
                runCatching { BimSceneBuilder.build(state.document, hidden) }.getOrNull()
            }
            if (result == null) failed = state.document else deferred = Triple(state.document, hidden, result)
        }
    }
    val current = immediate ?: deferred?.takeIf { it.first === state.document && it.second == hidden }?.third
    val broken = current == null && (small || failed === state.document)
    val whole = current ?: if (broken) null else host.scene
    SideEffect { if (current != null) host.scene = current }
    // Lo que se dibuja y se puede tocar: la escena ya recortada.
    val scene = remember(whole, state.crop3d, state.document) {
        whole?.let { state.crop3d.apply(state.document, it) }
    }
    DisposableEffect(host) {
        host.shown()
        onDispose { host.hidden() }
    }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val renderer: SpatialRenderer? = remember(host) { host.renderer() }
    var load by remember(host) { mutableStateOf<BimRenderLoad?>(null) }
    // Desde que se pide la vista hasta que se dibuja su primer fotograma.
    val opened = remember { System.nanoTime() }
    var opening by remember { mutableStateOf<Long?>(null) }
    val drawable = renderer != null && current != null
    LaunchedEffect(drawable) {
        if (drawable && opening == null) {
            renderer?.whenDrawn { opening = (System.nanoTime() - opened) / 1_000_000 }
        }
    }

    val selected = remember(state.document, state.selectedWallId, state.selectedOpeningId,
        state.selectedSlabId, state.selectedElementId, state.selectedFoundation
    ) {
        val walls = state.selectedWallId?.takeIf { state.document.wall(it) != null }
            ?.let { id -> BimWallRuns.of(state.document, id).wallIds.map { it.value } }.orEmpty()
        (walls + listOfNotNull(state.selectedOpeningId?.value, state.selectedSlabId?.value,
            state.selectedElementId?.value, state.selectedFoundation)).toSet()
    }
    // Sin cámara (primera vez o «Ajustar») se encuadra todo el modelo.
    LaunchedEffect(scene, size, camera == null) {
        if (camera == null && scene != null && !scene.isEmpty && size.width > 0 && size.height > 0) {
            onCamera(BimOrbitCamera().fit(scene, size.width.toDouble() / size.height))
        }
    }
    // Sin nada dibujado no hay qué encuadrar: se mira el suelo de la planta para poder empezar.
    LaunchedEffect(scene?.isEmpty, size, camera == null, placing) {
        if (placing && camera == null && scene?.isEmpty == true && size.width > 0 && size.height > 0) {
            val floor = state.document.level(state.activeLevelId)?.elevationMm ?: 0.0
            onCamera(BimOrbitCamera(target = BimPoint3(0.0, 0.0, floor), distanceMm = 15_000.0))
        }
    }
    val latestCamera = rememberUpdatedState(camera)
    val latestState = rememberUpdatedState(state)
    val latestScene = rememberUpdatedState(scene)
    val latestPick = rememberUpdatedState(onPick)
    val latestMoving = rememberUpdatedState(onMoving)
    val latestSelected = rememberUpdatedState(selected)
    // Punto alrededor del que se está girando; se marca mientras dura el gesto.
    var pivot by remember { mutableStateOf<BimPoint3?>(null) }

    // Caja mientras se arrastra una cara: el corte se calcula al soltar.
    var cropDraft by remember { mutableStateOf<Pair<BimClipFace, BimClipBox>?>(null) }
    var cropDialog by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { size = it }) {
        if (renderer != null && scene != null) {
            key(renderer) {
                AndroidView(
                    factory = { host.detached(renderer.surface) },
                    modifier = Modifier.fillMaxSize(),
                    update = {
                        renderer.show(scene, selected)?.let { load = it }
                        camera?.let { view -> renderer.look(view, scene) }
                    }
                )
            }
        }
        // Los gestos van encima del motor, así funcionan igual con él o sin él.
        Box(
            Modifier.fillMaxSize().testTag("bim-3d-view").pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var dragging = false
                    var fingers = 1
                    var turningAround: BimPoint3? = null
                    // La cámara se acumula aquí: varios movimientos pueden llegar antes de redibujar.
                    var current = latestCamera.value
                    // Sobre lo ya seleccionado el dedo lo arrastra; en cualquier otro sitio gira.
                    var move: Bim3DMove? = null
                    var probed = false
                    var face: BimClipFace? = null
                    var cropped: BimClipBox? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        fingers = maxOf(fingers, pressed.size)
                        val start = current ?: continue
                        val width = this@pointerInput.size.width
                        val height = this@pointerInput.size.height
                        if (pressed.size >= 2) {
                            move?.cancel(viewModel)
                            move = null
                            latestMoving.value(false)
                            pivot = null
                            val centre = event.calculateCentroid()
                            if (centre.x.isFinite()) {
                                val pan = event.calculatePan()
                                val next = start.pan(pan.x.toDouble(), pan.y.toDouble(), height.toDouble()).zoomAt(
                                    event.calculateZoom().toDouble(), centre.x.toDouble(), centre.y.toDouble(),
                                    width.toDouble(), height.toDouble()
                                )
                                current = next
                                onCamera(next)
                            }
                        } else if (fingers == 1) {
                            val change = pressed.single()
                            // Un temblor del dedo no es un giro: cuenta la distancia al punto inicial.
                            if (!dragging && (change.position - down.position).getDistance() > TAP_SLOP_DP * density) {
                                dragging = true
                                val model = latestScene.value
                                val box = latestState.value.crop3d.box
                                if (!probed && box != null && latestState.value.cropHandles) {
                                    face = cropFaceAt(
                                        box, start, down.position, width.toDouble(), height.toDouble(),
                                        CROP_HANDLE_REACH_DP * density
                                    )
                                    probed = face != null
                                }
                                // Buscar en todo el modelo frena el giro: solo si el dedo está sobre lo seleccionado.
                                if (!probed && model != null && latestState.value.activeTool == BimEditorTool.SELECT &&
                                    start.touches(
                                        model, latestSelected.value, down.position.x.toDouble(),
                                        down.position.y.toDouble(), width.toDouble(), height.toDouble(),
                                        (TOUCH_TOLERANCE_DP * density).toDouble()
                                    )
                                ) {
                                    probed = true
                                    val hit = start.pickNear(
                                        model, down.position.x.toDouble(), down.position.y.toDouble(),
                                        width.toDouble(), height.toDouble(),
                                        (TOUCH_TOLERANCE_DP * density).toDouble()
                                    )
                                    move = Bim3DMove.start(latestState.value, viewModel, hit)
                                }
                                turningAround = latestScene.value?.takeIf { !it.isEmpty }?.let {
                                    pivotFor(it, latestSelected.value)
                                }
                                if (move != null || face != null) turningAround = null
                                pivot = turningAround
                            }
                            val around = turningAround
                            val pulled = face
                            val box = latestState.value.crop3d.box
                            if (pulled != null && box != null) {
                                val next = draggedCrop(
                                    box, pulled, start, change.position - down.position,
                                    width.toDouble(), height.toDouble()
                                )
                                cropped = next
                                cropDraft = pulled to next
                            }
                            move?.let {
                                it.drag(
                                    viewModel, start, change.position - down.position,
                                    width.toDouble(), height.toDouble()
                                )
                                latestMoving.value(true)
                            }
                            if (dragging && around != null) {
                                val delta = change.positionChange()
                                val step = DEGREES_PER_DP / density
                                val next = start.orbitAround(
                                    around, -(delta.x * step).toDouble(), (delta.y * step).toDouble()
                                )
                                current = next
                                onCamera(next)
                            }
                        }
                        event.changes.forEach { it.consume() }
                    }
                    move?.drop(viewModel)
                    latestMoving.value(false)
                    cropped?.let(viewModel::setCropBox)
                    cropDraft = null
                    pivot = null
                    val view = current
                    val model = latestScene.value
                    if (fingers == 1 && !dragging && view != null && model != null) {
                        latestPick.value(
                            view.pickNear(
                                model, down.position.x.toDouble(), down.position.y.toDouble(),
                                this@pointerInput.size.width.toDouble(), this@pointerInput.size.height.toDouble(),
                                (TOUCH_TOLERANCE_DP * density).toDouble()
                            )
                        )
                    }
                }
            }
        )
        // Encima de los gestos de mirar y debajo del cubo de vistas, que sigue girando.
        if (placing) Bim3DAim(state, viewModel, camera, onCamera, scene) { latestMoving.value(it) }
        val references = state.visibility
        if (camera != null && scene != null && !scene.isEmpty &&
            (references.axes3d || references.levelLines3d)
        ) {
            val measurer = rememberTextMeasurer()
            val axes = remember(state.document, state.activeLevelId, references) {
                if (references.axes3d) Bim3DReferences.axes(state.document, state.activeLevelId, references.levels)
                else emptyList()
            }
            val levels = remember(state.document, scene, references) {
                if (references.levelLines3d) {
                    Bim3DReferences.levels(state.document, scene.minimum, scene.maximum, references.levels)
                } else emptyList()
            }
            val axisInk = MaterialTheme.colorScheme.error
            val levelInk = MaterialTheme.colorScheme.secondary
            Canvas(Modifier.fillMaxSize().testTag("bim-3d-references")) {
                draw3DReferences(axes, camera, axisInk, measurer)
                draw3DReferences(levels, camera, levelInk, measurer)
            }
        }
        val cropBox = cropDraft?.second ?: state.crop3d.box.takeIf { state.cropHandles }
        if (camera != null && cropBox != null) {
            val cropInk = MaterialTheme.colorScheme.tertiary
            Canvas(Modifier.fillMaxSize().testTag("bim-3d-crop-box")) {
                drawCrop(cropBox, camera, cropInk, cropDraft?.first)
            }
        }
        if (camera != null) {
            val dragInk = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxSize()) { draw3DMove(state, camera, dragInk) }
        }
        val marker = pivot?.let { camera?.project(it, size.width.toDouble(), size.height.toDouble()) }
        if (marker != null) {
            val dot = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxSize()) {
                val at = Offset(marker.first.toFloat(), marker.second.toFloat())
                drawCircle(dot, 6.dp.toPx(), at)
                drawCircle(dot, 14.dp.toPx(), at, style = Stroke(2.dp.toPx()))
            }
        }
        val notice = when {
            broken -> "No se pudo generar la vista 3D de este modelo."
            scene == null -> "Preparando la vista 3D…"
            scene.isEmpty -> when {
                state.crop3d.box != null && whole?.isEmpty == false -> "No queda nada dentro del recorte."
                hidden.isEmpty() -> "No hay muros que mostrar."
                else -> "Todo está oculto."
            }
            renderer == null -> "Este dispositivo no puede dibujar en 3D."
            else -> null
        }
        if (camera != null && scene != null && whole != null && !whole.isEmpty) {
            BimViewCubeControls(camera, scene, size, onCamera, Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                FilledTonalButton(onClick = { cropDialog = true }, modifier = Modifier.testTag("bim-3d-crop")) {
                    Text(if (state.crop3d.box == null) "Recorte" else "Recorte ✓")
                }
                if (state.crop3d.box != null) FilledTonalButton(
                    onClick = { viewModel.showCropHandles(!state.cropHandles) },
                    modifier = Modifier.testTag("bim-3d-crop-show")
                ) { Text(if (state.cropHandles) "Caja ✓" else "Caja") }
            }
            if (cropDialog) {
                BimCropDialog(state, viewModel, whole, camera, selected) { cropDialog = false }
            }
        }
        val timed = load
        if (showTimings && (timed != null || opening != null)) {
            val computed = whole?.let(BimSceneBuilder::millisOf)
            // Las cuatro partes que más pesan, para saber dónde seguir.
            val parts = whole?.let(BimSceneBuilder::partsOf).orEmpty().take(4)
                .joinToString(" · ") { (part, millis) -> "$part $millis" }
            val summary = listOfNotNull(
                opening?.let { "Apertura $it ms" },
                computed?.let { "Último cálculo $it ms" },
                timed?.let { "Carga ${it.millis} ms" },
                timed?.let { "${it.loaded} de ${it.total} piezas" } ?: "Sin piezas que cargar"
            ).joinToString(" · ")
            Text(
                if (parts.isEmpty()) summary else "$summary\n$parts",
                modifier = Modifier.align(Alignment.TopStart)
                    // Debajo del ojo de elementos ocultos.
                    .padding(start = 6.dp, top = if (hidden.isEmpty()) 6.dp else 60.dp).widthIn(max = 200.dp)
                    .background(MaterialTheme.colorScheme.surface).padding(6.dp).testTag("bim-3d-timings"),
                style = MaterialTheme.typography.labelSmall
            )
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
