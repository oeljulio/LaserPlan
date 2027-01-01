package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimPlanPiece
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimRoofSlopes
import com.personal.laserplan.geometry.bim.BimViewDetail
import com.personal.laserplan.geometry.bim.BimViewKind
import java.util.Locale

/** Por dónde se corta la proyección del modelo en la pantalla de planta. */
internal enum class BimPlanCut(val title: String) {
    LEVEL("Planta"), ROOFS("Planta de cubiertas"), FOUNDATION("Planta de cimentación")
}

/** Altura de corte sobre la planta más baja con la que aparece lo que hay bajo el suelo. */
internal const val FOUNDATION_CUT_MM = -50.0

private const val WORK_ID = "work-screen"

/**
 * Lo que la pantalla de planta calcula como una vista sin guardarla: las cubiertas y, en
 * detalle bajo, los símbolos de plano. Nulo si basta con la proyección de la planta.
 */
internal fun workView(cut: BimPlanCut, detail: BimViewDetail, levelId: String): BimDrawingView? {
    val kind = when {
        cut == BimPlanCut.ROOFS -> BimViewKind.ROOF
        detail != BimViewDetail.LOW -> return null
        cut == BimPlanCut.FOUNDATION -> BimViewKind.FOUNDATION
        else -> BimViewKind.ARCHITECTURE
    }
    return BimDrawingView(WORK_ID, cut.title, kind, levelId, detail = detail)
}

/** En detalle bajo las cubiertas se dibujan solo con sus líneas, sin el modelo. */
internal val BimDrawingView.isRoofSymbols: Boolean
    get() = id == WORK_ID && kind == BimViewKind.ROOF && detail == BimViewDetail.LOW

/** Identificador de la pieza que se ve encima en [point]. */
internal fun topPiece(pieces: List<BimPlanPiece>, point: BimPoint2): String? = pieces.lastOrNull { piece ->
    piece.id != null && piece.rings.firstOrNull()?.let { BimRoofSlopes.contains(it, point) } == true
}?.id

@Composable
private fun Chooser(label: String, tag: String, items: List<Pair<String, () -> Unit>>) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp).testTag(tag)) {
            Text("$label ▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items.forEach { (text, action) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { open = false; action() })
            }
        }
    }
}

/** Botón del corte de la planta. */
@Composable
internal fun BimCutChooser(cut: BimPlanCut, heightMm: Double, onCut: (BimPlanCut) -> Unit, onHeight: () -> Unit) {
    val height = String.format(Locale("es"), "%.2f m", heightMm / 1000.0)
    Chooser(
        when (cut) {
            BimPlanCut.LEVEL -> "Corte $height"
            BimPlanCut.ROOFS -> "Cubiertas"
            BimPlanCut.FOUNDATION -> "Cimentación"
        },
        "plan-cut",
        listOf(
            "Planta (corte a $height)" to { onCut(BimPlanCut.LEVEL) },
            "Cubiertas (desde arriba)" to { onCut(BimPlanCut.ROOFS) },
            "Cimentación (bajo el suelo)" to { onCut(BimPlanCut.FOUNDATION) },
            "Otra altura de corte…" to onHeight
        )
    )
}

/** Botón del nivel de detalle. */
@Composable
internal fun BimDetailChooser(detail: BimViewDetail, onDetail: (BimViewDetail) -> Unit) {
    Chooser(
        "Detalle: " + detail.label, "plan-detail",
        BimViewDetail.values().map { level -> level.label to { onDetail(level) } }
    )
}
