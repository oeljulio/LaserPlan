package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.choosePick
import com.personal.laserplan.bim.presentation.selectedPickId

/** «Hay N aquí»: elige entre lo solapado en el último toque, mientras siga seleccionado algo de ello. */
@Composable
internal fun BimPickChip(state: BimEditorUiState, viewModel: BimEditorViewModel, modifier: Modifier = Modifier) {
    val selected = viewModel.selectedPickId()
    if (state.activeTool != BimEditorTool.SELECT || state.picks.none { it.id == selected }) return
    var open by remember(state.picks) { mutableStateOf(false) }
    Box(modifier) {
        FilledTonalButton(
            onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("pick-chip")
        ) { Text("Hay " + state.picks.size + " aquí  ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.picks.forEach { pick ->
                DropdownMenuItem(
                    text = { Text((if (pick.id == selected) "● " else "") + pick.label) },
                    onClick = { open = false; viewModel.choosePick(pick) }
                )
            }
        }
    }
}
