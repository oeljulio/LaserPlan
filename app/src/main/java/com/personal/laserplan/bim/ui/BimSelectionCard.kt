package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.chooseWallType
import com.personal.laserplan.bim.presentation.chooseOpeningStyle
import com.personal.laserplan.bim.presentation.assignSlabType
import com.personal.laserplan.bim.presentation.assignSectionType
import com.personal.laserplan.bim.presentation.assignPartType
import com.personal.laserplan.bim.presentation.startGroup
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimCopies
import com.personal.laserplan.geometry.bim.BimSectionKind
import com.personal.laserplan.geometry.bim.BimPartKind
import com.personal.laserplan.geometry.bim.BimWallTypeId
import com.personal.laserplan.geometry.bim.BimOpeningStyleId
import com.personal.laserplan.geometry.bim.BimSlabTypeId
import com.personal.laserplan.geometry.bim.BimSectionTypeId
import com.personal.laserplan.geometry.bim.BimPartTypeId
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.personal.laserplan.geometry.bim.partTypeId
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.bim.BimFinishGeometry
import com.personal.laserplan.geometry.bim.BimDocument
import java.util.Locale
import com.personal.laserplan.bim.presentation.hideSelection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.deleteSelection
import com.personal.laserplan.bim.presentation.turnSelectedElement
import com.personal.laserplan.bim.presentation.updateOpening
import com.personal.laserplan.geometry.bim.BimDrainage
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimMetalwork
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimRailingKind
import com.personal.laserplan.geometry.bim.BimDrainPart
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimFoundationIds
import com.personal.laserplan.geometry.bim.BimNumericParameterIds
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimParapetFinish
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimRoofForm
import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimSlab
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimStoreys
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallRuns

private fun String.number(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/**
 * Ficha compacta de lo que esté tocado. Devuelve sin dibujar nada si no hay
 * ningún objeto con ficha.
 */
@Composable
internal fun BimSelectionCard(
    state: BimEditorUiState, viewModel: BimEditorViewModel, canGroup: Boolean = true, onMore: () -> Unit
) {
    val opening = state.selectedOpeningId?.let(state.document::opening)
    val wall = state.selectedWallId?.let(state.document::wall)
    val slab = state.selectedSlabId?.let(state.document::slab)
    val element = state.selectedElementId?.let(state.document::element)
    val foundation = state.selectedFoundation
    val close = { viewModel.selectWall(null) }
    when {
        state.group != null -> BimGroupCard(viewModel)
        opening != null -> OpeningCard(state, opening, viewModel, onMore, close)
        wall != null -> WallCard(state, wall, viewModel, onMore, close)
        slab != null -> SlabCard(state, slab, viewModel, onMore, close)
        element != null -> ElementCard(state, element, viewModel, canGroup, onMore, close)
        foundation != null -> BimCompactCard(
            foundation, BimFoundationIds.describe(state.document, foundation) ?: "Cimentación", emptyList(), {}, onMore, close,
            onHide = viewModel::hideSelection
        )
    }
}

@Composable
private fun WallCard(
    state: BimEditorUiState, wall: BimWall, viewModel: BimEditorViewModel, onMore: () -> Unit, onClose: () -> Unit
) {
    val length = runCatching { BimWallRuns.of(state.document, wall.id).lengthMm }.getOrDefault(0.0)
    fun source(parameter: String) = state.document.parameterProvenance()
        .firstOrNull { it.elementId == wall.id.value && it.parameterId == parameter }?.sourceDecimal
    val initial = listOf(
        formatMillimeters(length),
        source(BimNumericParameterIds.WALL_THICKNESS) ?: formatMillimeters(wall.thicknessMm),
        source(BimNumericParameterIds.WALL_HEIGHT) ?: formatMillimeters(wall.heightMm)
    )
    val trimmed = remember(state.document, wall.id) { BimStoreys.trimmedHeight(state.document, wall) }
    val type = wall.typeId?.let(state.document::wallType)?.name
    BimCompactCard(
        onHide = viewModel::hideSelection,
        id = wall.id.value,
        title = "Muro" + (type?.let { " · $it" } ?: "") + " (mm)",
        fields = listOf(
            BimCompactField("Longitud", initial[0], "wall-length-field"),
            BimCompactField("Ancho", initial[1], "wall-thickness-field", readOnly = wall.typeId != null),
            BimCompactField("Altura", initial[2], "wall-height-field")
        ),
        apply = { texts ->
            // Sin editar el texto se conserva la longitud exacta, sin moverla por redondeo.
            val newLength = if (texts[0] == initial[0]) length else texts[0].number()
            val thickness = texts[1].number()
            val height = texts[2].number()
            if (newLength == null || thickness == null || height == null) {
                viewModel.showMessage("Introduce valores numéricos válidos en milímetros.")
            } else {
                viewModel.updateSelectedWall(
                    newLength, thickness, height,
                    texts[1].takeIf { it != initial[1] }, texts[2].takeIf { it != initial[2] }, null
                )
            }
        },
        onMore = onMore, onClose = onClose, onDelete = viewModel::deleteSelection,
        actions = {
            val types = state.document.wallTypes()
            if (types.isNotEmpty()) BimCardType(
                listOf<Pair<String?, String>>(null to "Genérico") +
                    types.sortedBy { it.name.lowercase() }.map { it.id.value to it.name },
                wall.typeId?.value
            ) { id -> viewModel.chooseWallType(id?.let(::BimWallTypeId)) }
        },
        warning = trimmed?.let { "Se corta a ${Math.round(it)} mm. " + TRIMMED_WALL_WARNING }
    )
}

@Composable
private fun OpeningCard(
    state: BimEditorUiState, opening: BimOpening, viewModel: BimEditorViewModel,
    onMore: () -> Unit, onClose: () -> Unit
) {
    val typed = opening.styleId?.let(state.document::openingStyle) != null
    val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm
    val name = when (opening.type) {
        BimOpeningType.DOOR -> "Puerta"
        BimOpeningType.WINDOW -> "Ventana"
        BimOpeningType.PASSAGE -> "Paso"
    }
    val initial = listOf(formatMillimeters(opening.widthMm), formatMillimeters(opening.heightMm), sill?.let(::formatMillimeters) ?: "")
    val fields = listOf(
        BimCompactField("Ancho", initial[0], "opening-field-0", readOnly = typed),
        BimCompactField("Alto", initial[1], "opening-field-1", readOnly = typed)
    ) + if (opening.type == BimOpeningType.PASSAGE) emptyList() else listOf(
        BimCompactField(
            if (opening.type == BimOpeningType.DOOR) "Umbral" else "Alféizar", initial[2], "opening-field-2"
        )
    )
    BimCompactCard(
        onHide = viewModel::hideSelection,
        id = opening.id.value, title = "$name (mm)", fields = fields,
        apply = { texts ->
            // Solo se cambia lo que se haya escrito.
            val values = texts.indices.map { if (texts[it] == initial[it]) null else texts[it].number() ?: Double.NaN }
            if (values.any { it != null && !(it >= 0.0) }) {
                viewModel.showMessage("Introduce medidas válidas en milímetros.")
            } else {
                viewModel.updateOpening(
                    opening.copy(
                        widthMm = values[0] ?: opening.widthMm,
                        heightMm = values[1] ?: opening.heightMm,
                        sillHeightMm = values.getOrNull(2)?.let { BimSillHeight.Defined(it) } ?: opening.sillHeightMm
                    )
                )
            }
        },
        onMore = onMore, onClose = onClose, onDelete = viewModel::deleteSelection,
        actions = {
            val styles = state.document.openingStyles().filter { it.category == opening.type }
            if (styles.isNotEmpty()) BimCardType(
                listOf<Pair<String?, String>>(null to "Sin tipo") +
                    styles.sortedBy { it.name.lowercase() }.map { it.id.value to it.name },
                opening.styleId?.value
            ) { id -> viewModel.chooseOpeningStyle(opening.type, id?.let(::BimOpeningStyleId)) }
            var copying by remember { mutableStateOf(false) }
            BimCardAction("Copiar", "card-copy") { copying = true }
            if (copying) BimCopyDialog(viewModel) { copying = false }
        }
    )
}

@Composable
private fun SlabCard(state: BimEditorUiState, slab: BimSlab, viewModel: BimEditorViewModel, onMore: () -> Unit, onClose: () -> Unit) {
    val initial = listOf(formatMillimeters(slab.thicknessMm), formatMillimeters(slab.topOffsetMm))
    BimCompactCard(
        onHide = viewModel::hideSelection,
        id = slab.id.value, title = slab.name + " (mm)",
        fields = listOf(
            BimCompactField("Espesor", initial[0], "slab-thickness-field", readOnly = slab.typeId != null),
            BimCompactField("Cota superior", initial[1], "slab-top-field")
        ),
        apply = { texts -> viewModel.updateSelectedSlab(texts[0].number(), texts[1].number()) },
        onMore = onMore, onClose = onClose,
        actions = {
            val types = state.document.slabTypes()
            if (types.isNotEmpty()) BimCardType(
                listOf<Pair<String?, String>>(null to "Genérico") +
                    types.sortedBy { it.name.lowercase() }.map { it.id.value to it.name },
                slab.typeId?.value
            ) { id -> viewModel.assignSlabType(id?.let(::BimSlabTypeId)) }
        }
    )
}

/** Una medida de un elemento y cómo se escribe en él. */
private class Measure(val label: String, val value: Double, val set: (BimBuildingElement, Double) -> BimBuildingElement)

private fun measures(element: BimBuildingElement): List<Measure> = when (element) {
    is BimColumn -> {
        val width = Measure(if (element.circular) "Diámetro" else "Ancho", element.widthMm) { e, v ->
            (e as BimColumn).copy(widthMm = v)
        }
        val depth = Measure("Fondo", element.depthMm) { e, v -> (e as BimColumn).copy(depthMm = v) }
        // Escribir la altura deja el pilar a altura fija, como en la ficha completa.
        val height = Measure("Altura", element.heightMm) { e, v ->
            (e as BimColumn).copy(heightMm = v, fixedHeight = true, topLink = null)
        }
        // Con tipo, la sección se cambia en el tipo y aquí solo queda la altura.
        if (element.typeId != null) listOf(height)
        else if (element.circular) listOf(width, height) else listOf(width, depth, height)
    }
    is BimBeam -> if (element.typeId != null) emptyList() else listOf(
        Measure("Ancho", element.widthMm) { e, v -> (e as BimBeam).copy(widthMm = v) },
        Measure("Canto", element.depthMm) { e, v -> (e as BimBeam).copy(depthMm = v) }
    )
    is BimCeiling -> listOfNotNull(
        element.heightMm?.let { height ->
            Measure("Altura libre", height) { e, v -> (e as BimCeiling).copy(heightMm = v) }
        },
        if (element.typeId == null) Measure("Placa", element.boardMm) { e, v ->
            (e as BimCeiling).copy(boardMm = v)
        } else null
    )
    is BimTiling -> listOfNotNull(
        Measure("Altura", element.heightMm) { e, v -> (e as BimTiling).copy(heightMm = v) },
        if (element.typeId == null) Measure("Espesor", element.thicknessMm) { e, v ->
            (e as BimTiling).copy(thicknessMm = v)
        } else null
    )
    is BimDrainage -> when (element.part) {
        BimDrainPart.CHANNEL -> listOf(
            Measure("Ancho", element.widthMm) { e, v -> (e as BimDrainage).copy(widthMm = v) },
            Measure("Fondo", element.depthMm) { e, v -> (e as BimDrainage).copy(depthMm = v) },
            Measure("Salida Ø", element.diameterMm) { e, v -> (e as BimDrainage).copy(diameterMm = v) }
        )
        BimDrainPart.DRAIN -> listOf(
            Measure("Salida Ø", element.diameterMm) { e, v -> (e as BimDrainage).copy(diameterMm = v) },
            Measure("Rejilla Ø", element.widthMm) { e, v -> (e as BimDrainage).copy(widthMm = v) }
        )
        BimDrainPart.GUTTER -> listOf(
            Measure("Ancho", element.widthMm) { e, v -> (e as BimDrainage).copy(widthMm = v) },
            Measure("Fondo", element.depthMm) { e, v -> (e as BimDrainage).copy(depthMm = v) },
            Measure("Pendiente %", element.slopePercent) { e, v -> (e as BimDrainage).copy(slopePercent = v) }
        )
        BimDrainPart.OVERFLOW -> listOf(
            Measure("Diámetro", element.diameterMm) { e, v -> (e as BimDrainage).copy(diameterMm = v) },
            Measure("Altura", element.depthMm) { e, v -> (e as BimDrainage).copy(depthMm = v) }
        )
        BimDrainPart.DOWNPIPE -> listOf(
            Measure("Diámetro", element.diameterMm) { e, v -> (e as BimDrainage).copy(diameterMm = v) },
            Measure("Arranque", element.route.first().zMm) { e, v ->
                val pipe = e as BimDrainage
                pipe.copy(route = listOf(pipe.route.first().copy(zMm = v)) + pipe.route.drop(1))
            },
            Measure("Final", element.route.last().zMm) { e, v ->
                val pipe = e as BimDrainage
                pipe.copy(route = pipe.route.dropLast(1) + pipe.route.last().copy(zMm = v))
            }
        )
    }
    is BimRailing -> listOfNotNull(
        if (element.typeId == null) Measure("Altura", element.heightMm) { e, v ->
            (e as BimRailing).copy(heightMm = v)
        } else null,
        if (element.typeId == null && element.kind == BimRailingKind.BARS) Measure("Hueco máx.", element.clearMm) { e, v ->
            (e as BimRailing).copy(clearMm = v)
        } else null,
        if (element.stairId == null) Measure("Sobre planta", element.baseOffsetMm) { e, v ->
            (e as BimRailing).copy(baseOffsetMm = v)
        } else null
    )
    is BimGate -> listOfNotNull(
        if (element.typeId == null) Measure("Alto hoja", element.heightMm) { e, v ->
            (e as BimGate).copy(heightMm = v)
        } else null,
        Measure("Hueco abajo", element.bottomGapMm) { e, v -> (e as BimGate).copy(bottomGapMm = v) },
        Measure("Sobre planta", element.baseOffsetMm) { e, v -> (e as BimGate).copy(baseOffsetMm = v) }
    )
    is BimObject -> element.definition.parameters.map { parameter ->
        Measure(parameter.name, element.values[parameter.name] ?: parameter.valueMm) { e, v ->
            val piece = e as BimObject
            piece.copy(values = piece.values + (parameter.name to v))
        }
    } + listOf(
        Measure("Ancho", element.widthMm) { e, v -> (e as BimObject).copy(widthMm = v) },
        Measure("Fondo", element.depthMm) { e, v -> (e as BimObject).copy(depthMm = v) },
        Measure("Alto", element.heightMm) { e, v -> (e as BimObject).copy(heightMm = v) },
        Measure("Sobre suelo", element.elevationMm) { e, v -> (e as BimObject).copy(elevationMm = v) }
    )
    is BimSlabHole -> listOf(
        Measure("Ancho", element.widthMm) { e, v -> (e as BimSlabHole).copy(widthMm = v) },
        Measure("Fondo", element.depthMm) { e, v -> (e as BimSlabHole).copy(depthMm = v) }
    )
    is BimStair -> listOfNotNull(
        if (element.typeId == null) Measure("Ancho", element.widthMm) { e, v ->
            (e as BimStair).copy(widthMm = v).adapted()
        } else null,
        if (element.typeId == null) Measure("Huella", element.treadMm) { e, v ->
            (e as BimStair).copy(treadMm = v, autoSteps = false).adapted()
        } else null,
        Measure("Desnivel", element.riseMm) { e, v -> (e as BimStair).copy(riseMm = v, topLink = null).adapted() }
    )
    is BimRoof -> if (element.form == BimRoofForm.FLAT) listOf(
        Measure("Peto", element.parapetMm) { e, v ->
            val roof = e as BimRoof
            // Un peto nuevo nace con albardilla.
            val added = roof.parapetMm <= 0.0 && v > 0.0
            roof.copy(
                parapetMm = v.coerceAtLeast(0.0),
                parapetFinish = roof.parapetFinish ?: if (added) BimParapetFinish() else null
            )
        },
        Measure("Alero", element.overhangMm) { e, v -> (e as BimRoof).copy(overhangMm = v) }
    ) else listOf(
        Measure("Pendiente %", element.slopePercent) { e, v -> (e as BimRoof).copy(slopePercent = v) },
        Measure("Alero", element.overhangMm) { e, v -> (e as BimRoof).copy(overhangMm = v) }
    )
}

@Composable
private fun ElementCard(
    state: BimEditorUiState, element: BimBuildingElement, viewModel: BimEditorViewModel, canGroup: Boolean, onMore: () -> Unit, onClose: () -> Unit
) {
    val measures = measures(element)
    val initial = measures.map { formatMillimeters(it.value) }
    val turnable = element is BimObject || element is BimStair || element is BimSlabHole || element is BimColumn && !element.circular ||
        element is BimGate || element is BimRailing && element.stairId == null
    // La altura escrita no es la que se construye en un pilar automático o con zapata.
    val built = remember(state.document, element.id) {
        if (element !is BimColumn) null
        else BimStoreys.columns(state.document).firstOrNull { it.column.id == element.id }?.let { it.top - it.base }
    }
    BimCompactCard(
        onHide = viewModel::hideSelection,
        id = element.id.value, title = element.name + " (mm)",
        fields = measures.mapIndexed { index, it -> BimCompactField(it.label, initial[index], "element-field-$index") },
        apply = { texts ->
            val changed = texts.indices.filter { texts[it] != initial[it] }
            val values = changed.map { texts[it].number() }
            if (values.any { it == null }) viewModel.showMessage("Revisa los números.")
            else runCatching {
                changed.indices.fold(element) { current, i -> measures[changed[i]].set(current, values[i]!!) }
            }.onSuccess(viewModel::updateElement)
                .onFailure { viewModel.showMessage(it.message ?: "No se pudo aplicar el cambio.") }
        },
        onMore = onMore, onClose = onClose,
        onTurn = if (turnable) viewModel::turnSelectedElement else null,
        actions = {
            ElementType(state, element, viewModel)
            if (element is BimObject) BimObjectActions(element, viewModel)
            if (BimCopies.copyable(element)) {
                var copying by remember { mutableStateOf(false) }
                BimCardAction("Copiar", "card-copy") { copying = true }
                if (copying) BimCopyDialog(viewModel) { copying = false }
                if (canGroup) BimCardAction("Varios", "card-group") { viewModel.startGroup() }
            }
        },
        onDelete = viewModel::deleteSelection,
        note = built?.let { "Altura en obra: " + formatMillimeters(it) + " mm" }
            ?: finishNote(state.document, element)
            ?: (element as? BimDrainage)?.takeIf { it.part != BimDrainPart.DRAIN }
                ?.let { "Longitud: " + formatMillimeters(it.lengthMm) + " mm" }
            ?: (element as? BimRailing)?.let { BimMetalwork.notes(it).ifEmpty { null } }
            ?: (element as? BimGate)?.let { "Ancho: " + formatMillimeters(it.widthMm) + " mm" }
    )
}

/** Botón de tipo del objeto, si su clase tiene tipos guardados en el proyecto. */
@Composable
private fun ElementType(state: BimEditorUiState, element: BimBuildingElement, viewModel: BimEditorViewModel) {
    val section = when (element) {
        is BimColumn -> BimSectionKind.COLUMN
        is BimBeam -> BimSectionKind.BEAM
        else -> null
    }
    val part = when (element) {
        is BimStair -> BimPartKind.STAIR
        is BimRailing -> BimPartKind.RAILING
        is BimGate -> BimPartKind.GATE
        is BimCeiling -> BimPartKind.CEILING
        is BimTiling -> BimPartKind.TILING
        else -> null
    }
    val types = when {
        section != null -> state.document.sectionTypes().filter { it.kind == section }.map { it.id.value to it.name }
        part != null -> state.document.partTypes().filter { it.kind == part }.map { it.id.value to it.name }
        else -> emptyList()
    }
    if (types.isEmpty()) return
    val current = when (element) {
        is BimColumn -> element.typeId?.value
        is BimBeam -> element.typeId?.value
        else -> element.partTypeId?.value
    }
    BimCardType(
        listOf<Pair<String?, String>>(null to "Sin tipo") + types.sortedBy { it.second.lowercase() }, current
    ) { id ->
        if (section != null) viewModel.assignSectionType(id?.let(::BimSectionTypeId))
        else viewModel.assignPartType(id?.let(::BimPartTypeId))
    }
}

/** Medición de un acabado: superficie vista. */
private fun finishNote(document: BimDocument, element: BimBuildingElement): String? = when (element) {
    is BimCeiling -> String.format(
        Locale("es"), "Superficie: %.2f m²", BimFinishGeometry.ceilingAreaMm2(document, element) / 1e6
    ) + (if (element.heightMm == null) " · inclinado" else "")
    is BimTiling -> String.format(
        Locale("es"), "Alicatado: %.2f m², huecos descontados", BimFinishGeometry.tilingAreaMm2(document, element) / 1e6
    )
    else -> null
}
