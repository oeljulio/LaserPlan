package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.chooseStairShape
import com.personal.laserplan.bim.presentation.repeatStairAbove
import com.personal.laserplan.bim.presentation.setStairUse
import com.personal.laserplan.bim.presentation.turnFittedStair
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimStairShape
import com.personal.laserplan.geometry.bim.BimStoreys

/** Plantas para el menú de la barra superior: la lista de todas y subir o bajar una. */
@Composable
internal fun BimLevelMenu(
    state: BimEditorUiState, viewModel: BimEditorViewModel, close: () -> Unit, onViews: () -> Unit,
    cut: BimPlanCut, onCut: (BimPlanCut) -> Unit
) {
    val levels = state.document.levels().sortedBy { it.elevationMm }
    val index = levels.indexOfFirst { it.id == state.activeLevelId }
    DropdownMenuItem(
        text = { Text((if (cut == BimPlanCut.ROOFS) "● " else "○ ") + BimPlanCut.ROOFS.title) },
        onClick = { close(); onCut(BimPlanCut.ROOFS) }
    )
    levels.asReversed().forEach { level ->
        DropdownMenuItem(
            text = {
                Text(
                    (if (level.id == state.activeLevelId && cut == BimPlanCut.LEVEL) "● " else "○ ") +
                        level.name + " · cota " + level.elevationMm.toInt()
                )
            },
            onClick = { close(); onCut(BimPlanCut.LEVEL); viewModel.goToLevel(level.id) }
        )
    }
    DropdownMenuItem(
        text = { Text((if (cut == BimPlanCut.FOUNDATION) "● " else "○ ") + BimPlanCut.FOUNDATION.title) },
        onClick = { close(); onCut(BimPlanCut.FOUNDATION) }
    )
    if (index < levels.lastIndex && index >= 0) DropdownMenuItem(
        text = { Text("▲ Subir una planta") }, modifier = Modifier.testTag("level-up"),
        onClick = { close(); onCut(BimPlanCut.LEVEL); viewModel.goToLevel(levels[index + 1].id) }
    )
    if (index > 0) DropdownMenuItem(
        text = { Text("▼ Bajar una planta") }, modifier = Modifier.testTag("level-down"),
        onClick = { close(); onCut(BimPlanCut.LEVEL); viewModel.goToLevel(levels[index - 1].id) }
    )
    DropdownMenuItem(text = { Text("Vistas y planos…") }, onClick = onViews)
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
