package com.personal.laserplan.bim.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimScene
import com.personal.laserplan.geometry.bim.BimViewCube
import com.personal.laserplan.geometry.bim.BimViewDirection
import kotlinx.coroutines.launch

/** Media arista del cubo respecto al ancho de su recuadro. */
private const val HALF_EDGE = 0.27f

private val FACES = listOf(
    "Planta" to Triple(0, 0, 1), "Abajo" to Triple(0, 0, -1),
    "Frente" to Triple(0, -1, 0), "Atrás" to Triple(0, 1, 0),
    "Dcha." to Triple(1, 0, 0), "Izq." to Triple(-1, 0, 0)
)

/**
 * Cubo de vistas y sus dos ajustes: isométrica y perspectiva o paralela. Tocar
 * el cubo orienta la vista; arrastrarlo la gira sobre el centro del modelo.
 */
@Composable
internal fun BimViewCubeControls(
    camera: BimOrbitCamera,
    scene: BimScene,
    view: IntSize,
    onCamera: (BimOrbitCamera) -> Unit,
    modifier: Modifier,
    extra: @Composable () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(camera)
    val latestScene by rememberUpdatedState(scene)
    val latestView by rememberUpdatedState(view)

    fun orient(direction: BimViewDirection, parallel: Boolean) {
        val from = latest
        // Camino corto alrededor del eje vertical.
        val turn = ((direction.yawDegrees - from.yawDegrees) % 360.0 + 540.0) % 360.0 - 180.0
        val to = from.copy(
            yawDegrees = from.yawDegrees + turn, pitchDegrees = direction.pitchDegrees, parallel = parallel
        ).fit(latestScene, latestView.width.toDouble() / maxOf(1, latestView.height))
        fun mix(a: Double, b: Double, t: Float) = a + (b - a) * t
        scope.launch {
            animate(0f, 1f, animationSpec = tween(250)) { t, _ ->
                onCamera(
                    to.copy(
                        yawDegrees = mix(from.yawDegrees, to.yawDegrees, t),
                        pitchDegrees = mix(from.pitchDegrees, to.pitchDegrees, t),
                        distanceMm = mix(from.distanceMm, to.distanceMm, t),
                        target = BimPoint3(
                            mix(from.target.xMm, to.target.xMm, t), mix(from.target.yMm, to.target.yMm, t),
                            mix(from.target.zMm, to.target.zMm, t)
                        )
                    )
                )
            }
        }
    }

    val measurer = rememberTextMeasurer()
    val face = MaterialTheme.colorScheme.surface
    val side = MaterialTheme.colorScheme.surfaceVariant
    val line = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = ink)

    Column(modifier.width(108.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(108.dp).testTag("view-cube").pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var dragging = false
                    var current = latest
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.pressed } ?: break
                        if ((change.position - down.position).getDistance() > 8.dp.toPx()) dragging = true
                        if (dragging) {
                            val delta = change.positionChange()
                            current = current.orbitAround(
                                current.target,
                                -(delta.x / density).toDouble(), (delta.y / density).toDouble()
                            )
                            onCamera(current)
                        }
                        event.changes.forEach { it.consume() }
                    }
                    if (!dragging) {
                        val half = this@pointerInput.size.width * HALF_EDGE
                        BimViewCube.hit(
                            latest,
                            ((down.position.x - this@pointerInput.size.width / 2f) / half).toDouble(),
                            ((this@pointerInput.size.height / 2f - down.position.y) / half).toDouble()
                        )?.let { orient(it, latest.parallel) }
                    }
                }
            }
        ) {
            val (right, up, back) = camera.basis()
            val half = size.width * HALF_EDGE
            fun dot(a: BimPoint3, x: Double, y: Double, z: Double) = a.xMm * x + a.yMm * y + a.zMm * z
            fun screen(x: Double, y: Double, z: Double) = Offset(
                center.x + (dot(right, x, y, z) * half).toFloat(), center.y - (dot(up, x, y, z) * half).toFloat()
            )
            FACES.forEach { (label, normal) ->
                val (nx, ny, nz) = normal
                val facing = dot(back, nx.toDouble(), ny.toDouble(), nz.toDouble())
                if (facing <= 0.01) return@forEach
                // Los dos ejes de la cara.
                val u = if (nx != 0) Triple(0.0, 1.0, 0.0) else Triple(1.0, 0.0, 0.0)
                val w = if (nz != 0) Triple(0.0, 1.0, 0.0) else Triple(0.0, 0.0, 1.0)
                fun corner(a: Int, b: Int) = screen(
                    nx + a * u.first + b * w.first, ny + a * u.second + b * w.second,
                    nz + a * u.third + b * w.third
                )
                val path = Path().apply {
                    val points = listOf(corner(-1, -1), corner(1, -1), corner(1, 1), corner(-1, 1))
                    moveTo(points[0].x, points[0].y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                    close()
                }
                drawPath(path, if (nz != 0) face else side, alpha = 0.95f)
                drawPath(path, line, style = Stroke(1.dp.toPx()))
                if (facing > 0.45) {
                    val text = measurer.measure(label, labelStyle)
                    val at = screen(nx.toDouble(), ny.toDouble(), nz.toDouble())
                    drawText(text, ink, at - Offset(text.size.width / 2f, text.size.height / 2f))
                }
            }
        }
        FilledTonalButton(
            onClick = { orient(BimViewCube.of(1, -1, 1)!!, true) },
            contentPadding = PaddingValues(horizontal = 4.dp),
            modifier = Modifier.width(108.dp)
        ) { Text("Isométrica", maxLines = 1) }
        FilledTonalButton(
            onClick = { onCamera(latest.copy(parallel = !latest.parallel)) },
            contentPadding = PaddingValues(horizontal = 4.dp),
            modifier = Modifier.width(108.dp)
        ) { Text(if (camera.parallel) "Paralela" else "Perspectiva", maxLines = 1) }
        extra()
    }
}
