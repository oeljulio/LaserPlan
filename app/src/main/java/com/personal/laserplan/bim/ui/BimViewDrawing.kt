package com.personal.laserplan.bim.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.personal.laserplan.bim.plan.BimSheetRenderer
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.hiddenIds
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimPlanKind
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPlanSheetBuilder
import com.personal.laserplan.geometry.bim.BimPlanView
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimPrintView
import com.personal.laserplan.geometry.bim.BimProjectedDrawing
import com.personal.laserplan.geometry.bim.BimRoofView
import com.personal.laserplan.geometry.bim.BimSheetItem
import com.personal.laserplan.geometry.bim.BimViewDetail
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimWallDrawing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** La vista abierta se dibuja con símbolos de plano, no con el modelo proyectado. */
internal val BimDrawingView.isSymbolic: Boolean
    get() = kind == BimViewKind.FOUNDATION || kind == BimViewKind.STRUCTURE ||
        (kind == BimViewKind.ARCHITECTURE && detail == BimViewDetail.LOW)

/**
 * Lo que la vista abierta añade o sustituye en pantalla. [items] van en mm de papel a la escala
 * de la vista; [roofs] es la proyección desde arriba, solo en la vista de cubiertas.
 */
internal data class BimViewScreen(
    val view: BimDrawingView,
    val items: List<BimSheetItem>,
    val roofs: BimPlanView? = null
)

/** Calcula fuera de la pantalla el dibujo de la vista abierta, con el mismo código que la lámina. */
@Composable
internal fun rememberViewScreen(state: BimEditorUiState, view: BimDrawingView?, cutHeightMm: Double): BimViewScreen? {
    val built by produceState<BimViewScreen?>(
        null, state.document.revision, view, state.hiddenIds, cutHeightMm, state.projection
    ) {
        value = view?.takeIf { it.isSymbolic || it.kind == BimViewKind.ROOF }?.let { shown ->
            withContext(Dispatchers.Default) { runCatching { screenOf(state, shown, cutHeightMm) }.getOrNull() }
        }
    }
    return built?.takeIf { it.view.id == view?.id && it.view.kind == view.kind && it.view.detail == view.detail }
}

private fun screenOf(state: BimEditorUiState, view: BimDrawingView, cutHeightMm: Double): BimViewScreen? {
    val document = state.document
    val hidden = state.hiddenIds
    if (view.kind == BimViewKind.ROOF) {
        return BimViewScreen(
            view,
            BimProjectedDrawing.onPaper(
                BimRoofView.notes(document, view.scale.toDouble(), hidden, view.isRoofSymbols),
                view.scale.toDouble()
            ),
            BimRoofView.plan(document, hidden)
        )
    }
    val projection = state.projection ?: return null
    // Cotas y textos los pinta la pantalla, que es donde se tocan.
    val categories = view.hiddenCategories + BimPrintCategory.DIMENSIONS + BimPrintCategory.TEXTS
    val settings = BimPlanSettings(
        scale = view.scale, hatched = view.walls == BimWallDrawing.HATCHED, tags = view.tags, schedule = false,
        detail = when (view.walls) {
            BimWallDrawing.SOLID -> BimViewDetail.LOW
            BimWallDrawing.LAYERS -> BimViewDetail.MEDIUM
            BimWallDrawing.HATCHED -> BimViewDetail.HIGH
        },
        structuralNotes = false
    )
    val kind = when (view.kind) {
        BimViewKind.FOUNDATION -> BimPlanKind.FOUNDATION
        BimViewKind.STRUCTURE -> BimPlanKind.STRUCTURE
        else -> BimPlanKind.ARCHITECTURE
    }
    val sheet = BimPlanSheetBuilder.build(
        document, projection, settings, cutHeightMm, view.name,
        BimPrintView(view.name, settings, categories, null, hidden), kind = kind
    )
    return BimViewScreen(view, BimProjectedDrawing.fromOrigin(sheet))
}

/** Pinta trazos de lámina sobre la planta, a la escala que tenga la pantalla. */
internal fun DrawScope.drawSheetItems(state: BimEditorUiState, items: List<BimSheetItem>, scale: Double) {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val origin = state.viewport.modelToScreen(BimPoint2(0.0, 0.0), width, height)
    val unit = (state.viewport.scaleFor(width, height) * scale).toFloat()
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        native.save()
        native.translate(origin.xPx.toFloat(), origin.yPx.toFloat())
        BimSheetRenderer.drawItems(native, items, unit, 1.5f)
        native.restore()
    }
}
