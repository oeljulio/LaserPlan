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

/** Plantas para el menú de la barra superior: cubiertas, cada planta y la cimentación. */
@Composable
internal fun BimLevelMenu(
    state: BimEditorUiState, viewModel: BimEditorViewModel, close: () -> Unit,
    cut: BimPlanCut, onCut: (BimPlanCut) -> Unit
) {
    fun mark(chosen: Boolean) = if (chosen) "● " else "○ "
    DropdownMenuItem(
        text = { Text(mark(cut == BimPlanCut.ROOFS) + BimPlanCut.ROOFS.title) },
        modifier = Modifier.testTag("menu-roofs"),
        onClick = { close(); onCut(BimPlanCut.ROOFS) }
    )
    state.document.levels().sortedByDescending { it.elevationMm }.forEach { level ->
        DropdownMenuItem(
            text = {
                Text(
                    mark(level.id == state.activeLevelId && cut == BimPlanCut.LEVEL) +
                        level.name + " · " + elevationLabel(level.elevationMm)
                )
            },
            onClick = { close(); onCut(BimPlanCut.LEVEL); viewModel.goToLevel(level.id) }
        )
    }
    DropdownMenuItem(
        text = { Text(mark(cut == BimPlanCut.FOUNDATION) + BimPlanCut.FOUNDATION.title) },
        modifier = Modifier.testTag("menu-foundation"),
        onClick = { close(); onCut(BimPlanCut.FOUNDATION) }
    )
}

/** Cota de una planta como se rotula en los planos: «±0,00 m», «+3,00 m». */
internal fun elevationLabel(elevationMm: Double): String {
    val metres = String.format(java.util.Locale("es"), "%.2f m", kotlin.math.abs(elevationMm) / 1000.0)
    return when {
        kotlin.math.abs(elevationMm) < 5.0 -> "±" + metres
        elevationMm > 0.0 -> "+" + metres
        else -> "−" + metres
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
