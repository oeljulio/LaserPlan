package com.personal.laserplan.bim.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.editableMove
import com.personal.laserplan.bim.presentation.setMoveDistance
import com.personal.laserplan.bim.presentation.twoFingerTap

private const val TAP_MILLIS = 350L

/** Observa sin consumir: dos dedos que tocan y se levantan enseguida, sin desplazarse. */
internal fun Modifier.bimTwoFingerTap(viewModel: BimEditorViewModel): Modifier = pointerInput(viewModel) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val origins = HashMap<PointerId, Offset>()
        origins[down.id] = down.position
        var most = 1
        var moved = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { change ->
                val origin = origins.getOrPut(change.id) { change.position }
                if ((change.position - origin).getDistance() > viewConfiguration.touchSlop) moved = true
            }
            most = maxOf(most, event.changes.count { it.pressed })
            if (event.changes.none { it.pressed }) {
                val elapsed = (event.changes.firstOrNull()?.uptimeMillis ?: down.uptimeMillis) - down.uptimeMillis
                if (most == 2 && !moved && elapsed <= TAP_MILLIS) {
                    // Que el último dedo en levantarse no cuente además como toque de la herramienta.
                    event.changes.forEach { it.consume() }
                    viewModel.twoFingerTap()
                }
                break
            }
        }
    }
}

/** Distancia del último arrastre; al tocarla se escribe la exacta. */
@Composable
internal fun BimMoveChip(viewModel: BimEditorViewModel, modifier: Modifier = Modifier) {
    val move = viewModel.editableMove() ?: return
    var typing by remember(move.id) { mutableStateOf(false) }
    FilledTonalButton(
        onClick = { typing = true }, modifier = modifier.heightIn(min = 48.dp).testTag("move-chip")
    ) { Text("Movido " + millimetres(move.distanceMm) + " mm  ✎") }
    if (typing) {
        BimKeypadDialog(
            millimetres(move.distanceMm), { Text("Distancia desde donde estaba (mm)") }, steps = true,
            onAccept = { text ->
                typing = false
                // La cifra se muestra redondeada: aceptarla sin tocarla no debe mover nada.
                if (text == millimetres(move.distanceMm)) return@BimKeypadDialog
                val value = text.trim().replace(',', '.').toDoubleOrNull()
                if (value == null) viewModel.showMessage("Revisa los números.") else viewModel.setMoveDistance(value)
            },
            onDismiss = { typing = false }
        )
    }
}

/** Distancia recorrida mientras el dedo arrastra. */
@Composable
internal fun BimDragReadout(distanceMm: Double, modifier: Modifier = Modifier) {
    Surface(tonalElevation = 6.dp, shape = MaterialTheme.shapes.small, modifier = modifier) {
        Text(
            "Desplazado " + millimetres(distanceMm) + " mm", Modifier.padding(8.dp).testTag("drag-distance"),
            style = MaterialTheme.typography.labelLarge
        )
    }
}
