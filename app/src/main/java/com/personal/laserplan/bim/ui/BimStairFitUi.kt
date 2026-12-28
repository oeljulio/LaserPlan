package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.chooseStairShape
import com.personal.laserplan.bim.presentation.repeatStairAbove
import com.personal.laserplan.bim.presentation.setStairUse
import com.personal.laserplan.bim.presentation.turnFittedStair
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimStairShape
import com.personal.laserplan.geometry.bim.BimStoreys

/** Planta en la que se trabaja, con flechas para subir y bajar y la lista de todas. */
@Composable
internal fun BimLevelSwitcher(state: BimEditorUiState, viewModel: BimEditorViewModel, modifier: Modifier) {
    val levels = state.document.levels().sortedBy { it.elevationMm }
    val index = levels.indexOfFirst { it.id == state.activeLevelId }
    val active = levels.getOrNull(index) ?: return
    var open by remember { mutableStateOf(false) }
    Surface(tonalElevation = 3.dp, shape = MaterialTheme.shapes.large, modifier = modifier.padding(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { viewModel.goToLevel(levels[index - 1].id) }, enabled = index > 0,
                modifier = Modifier.testTag("level-down")
            ) { Text("▼") }
            androidx.compose.foundation.layout.Box {
                TextButton(onClick = { open = true }, modifier = Modifier.testTag("level-current")) {
                    Text(active.name, maxLines = 1)
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    levels.asReversed().forEach { level ->
                        DropdownMenuItem(
                            text = { Text(level.name + " · cota " + level.elevationMm.toInt()) },
                            onClick = { open = false; viewModel.goToLevel(level.id) }
                        )
                    }
                }
            }
            TextButton(
                onClick = { viewModel.goToLevel(levels[index + 1].id) }, enabled = index < levels.lastIndex,
                modifier = Modifier.testTag("level-up")
            ) { Text("▲") }
        }
    }
}

/** Cambios de un toque sobre la escalera recién encajada. */
@Composable
internal fun BimStairChoiceBar(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    val choice = state.stairFit ?: return
    if (state.document.element(choice.stairId) == null) return
    val current = choice.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(BimStairShape.STRAIGHT to "Recta", BimStairShape.L to "En L", BimStairShape.U to "En U")
                .forEach { (shape, label) ->
                    FilterChip(
                        selected = current.shape == shape,
                        enabled = choice.options.any { it.shape == shape },
                        onClick = { viewModel.chooseStairShape(shape) },
                        label = { Text(label) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = viewModel::turnFittedStair, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text("Girar")
            }
            FilterChip(
                selected = current.restrictedUse, onClick = { viewModel.setStairUse(!current.restrictedUse) },
                label = { Text("Vivienda") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            )
            val level = state.document.level(current.levelId)
            if (level != null && BimStoreys.next(state.document, level) != null) {
                OutlinedButton(
                    onClick = viewModel::repeatStairAbove, modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Repetir ▲", maxLines = 1) }
            }
        }
    }
}
