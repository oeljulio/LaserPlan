package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimObjects
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimStripFooting
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimDrainageGeometry
import com.personal.laserplan.geometry.bim.BimDrainage
import com.personal.laserplan.geometry.bim.BimDrainPart
import com.personal.laserplan.geometry.bim.BimBeams
import com.personal.laserplan.geometry.bim.BimSectionKind
import com.personal.laserplan.geometry.bim.BimSectionTypeCommands
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimFoundationPart
import com.personal.laserplan.geometry.bim.BimFoundationGeometry
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.bim.BimModelException
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimStairShape
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimFoundationIds
import com.personal.laserplan.geometry.bim.BimStoreys
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimBuildingGeometry
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimStairFit

// Pilares, vigas, cubiertas, cimientos y escaleras.
// Separado de BimEditorViewModel sin cambiar su comportamiento.

/** Selecciona un pilar, cubierta, escalera o hueco. */
fun BimEditorViewModel.selectElement(id: BimBuildingId?) {
    selectWall(null)
    val element = id?.let(state.document::element)
    state = state.copy(
        selectedElementId = element?.id, selectedSlabId = null, elementPreview = null, elementGuides = emptyList(),
        message = when (element) {
            null -> "Sin selección."
            is BimRoof -> element.name + " seleccionado."
            else -> element.name + " seleccionado. Arrástralo o tócalo otra vez para ver sus propiedades."
        },
        // La cubierta no se arrastra: se abre directamente.
        detailsId = (element as? BimRoof)?.id?.value
    )
}

/** Elemento de la planta activa bajo el dedo; la cubierta solo con su herramienta. */
/** Zapata o riostra de la planta activa bajo el dedo. */
internal fun BimEditorViewModel.foundationAt(point: BimPoint2): String? {
    val level = state.document.level(state.activeLevelId) ?: return null
    val solids = BimFoundationGeometry.solids(state.document, level).withIndex().toList()
    val hidden = state.hiddenIds
    return listOf(BimFoundationPart.FOOTING, BimFoundationPart.BEAM).firstNotNullOfOrNull { part ->
        solids.firstOrNull { (_, solid) ->
            solid.part == part && BimRoomGeometry.shellAt(listOf(solid.rings.first()), point) != null
        }?.let { (index, solid) ->
            BimFoundationIds.of(level.id, part, solid.columnId?.value ?: index.toString())
        }?.takeIf { it !in hidden }
    }
}

internal fun BimEditorViewModel.elementAt(point: BimPoint2, toleranceMm: Double, roofs: Boolean): BimBuildingElement? =
    elementsAt(point, toleranceMm, roofs).firstOrNull()

/** Todo lo que hay bajo el dedo en la planta activa, lo más prioritario primero. */
internal fun BimEditorViewModel.elementsAt(
    point: BimPoint2, toleranceMm: Double, roofs: Boolean
): List<BimBuildingElement> {
    val level = state.activeLevelId
    fun inside(ring: List<BimPoint2>) = BimRoomGeometry.shellAt(listOf(ring), point) != null
    val hidden = state.hiddenIds
    val elements = state.document.elements().filter { it.levelId == level && it.id.value !in hidden }
    val found = ArrayList<BimBuildingElement>()
    // Las piezas de pluviales son pequeñas y van encima de la cubierta: se miran primero.
    found += elements.filterIsInstance<BimDrainage>().filter { piece ->
        BimElementPlacement.rings(piece).any { inside(it) } || piece.location.distanceTo(point) <= toleranceMm
    }
    found += metalworkAllAt(point, toleranceMm)
    found += BimStoreys.columnsOn(state.document, level).filter {
        it.column.id.value !in hidden && (it.column.location.distanceTo(point) <= toleranceMm || inside(it.footprint))
    }.map { it.column }
    // Lo más alto primero: el mueble alto se ve encima del bajo.
    found += elements.filterIsInstance<BimObject>().filter { inside(BimObjects.outline(it)) }
        .sortedByDescending { it.elevationMm + it.heightMm }
    found += elements.filterIsInstance<BimStair>().filter { stair ->
        BimBuildingGeometry.steps(stair).any { inside(it.ring) }
    }
    found += elements.filterIsInstance<BimSlabHole>().filter { inside(BimBuildingGeometry.footprint(it)) }
    // Sobre un muro manda el muro, salvo con la herramienta Viga.
    found += elements.filterIsInstance<BimBeam>().filter {
        inside(BimBeams.footprint(state.document, it)) &&
            (state.activeTool == BimEditorTool.BEAM || wallAt(point, 0.0) == null)
    }
    if (roofs) {
        BimRoomGeometry.shellAt(slabShells(), point)?.let { ring ->
            found += elements.filterIsInstance<BimRoof>().filter {
                inside(ring) && BimRoomGeometry.shellAt(listOf(ring), it.location) != null
            }
        }
        found += elements.filterIsInstance<BimRoof>().filter { it.outline.isNotEmpty() && inside(it.outline) }
    }
    return found.distinctBy { it.id }
}

/**
 * Sumidero: un toque. Canalón: principio y desagüe. Bajante: un toque, mejor sobre su
 * sumidero; con [BimEditorUiState.divertPipe], el punto al que se desvía.
 */
internal fun BimEditorViewModel.placeDrainage(point: BimPoint2, toleranceMm: Double) {
    val tool = state.activeTool
    val level = state.document.level(state.activeLevelId) ?: return
    val pieces = state.document.elements().filterIsInstance<BimDrainage>()
    val diverting = state.divertPipe?.let { state.document.element(it) as? BimDrainage }
    if (diverting != null) {
        state = state.copy(divertPipe = null)
        // El quiebro va por el falso techo, medio metro bajo el arranque.
        val height = diverting.route.first().zMm - 500.0
        runCatching { diverting.diverted(point, height) }
            .onSuccess(::updateElement)
            .onFailure { showMessage(it.message ?: "No se pudo desviar la bajante.") }
        setTool(BimEditorTool.SELECT)
        selectElement(diverting.id)
        return
    }
    val part = when (tool) {
        BimEditorTool.DRAIN -> BimDrainPart.DRAIN
        BimEditorTool.GUTTER -> BimDrainPart.GUTTER
        BimEditorTool.OVERFLOW -> BimDrainPart.OVERFLOW
        BimEditorTool.CHANNEL -> BimDrainPart.CHANNEL
        else -> BimDrainPart.DOWNPIPE
    }
    val existing = elementAt(point, toleranceMm, false) as? BimDrainage
    if (state.beamStart == null && existing != null && existing.part == part) {
        setTool(BimEditorTool.SELECT)
        selectElement(existing.id)
        return
    }
    fun name(): String {
        val used = pieces.map { it.name }.toSet()
        return generateSequence(1) { it + 1 }.map { part.label + " " + it }.first { it !in used }
    }
    fun roofAt(at: BimPoint2) = BimDrainageGeometry.surface(state.document, state.activeLevelId, at)
    val piece = when (part) {
        BimDrainPart.DRAIN -> {
            if (roofAt(point) == null) return showMessage("Aquí no hay cubierta.")
            BimDrainage(
                BimBuildingId.generate(), name(), state.activeLevelId, point, part,
                BimDrainage.DRAIN_OUTLET_MM, BimDrainage.DRAIN_GRATE_MM
            )
        }
        BimDrainPart.GUTTER -> {
            val start = state.beamStart
            if (start == null) {
                if (roofAt(point) == null) return showMessage("Aquí no hay cubierta.")
                state = state.copy(beamStart = point, message = "Toca el final del canalón, donde desagua.")
                return
            }
            state = state.copy(beamStart = null)
            if (start.distanceTo(point) < 100.0) return showMessage("Canalón cancelado.")
            BimDrainage(
                BimBuildingId.generate(), name(), state.activeLevelId, start, part, BimDrainage.DRAIN_OUTLET_MM,
                BimDrainage.GUTTER_WIDTH_MM, BimDrainage.GUTTER_DEPTH_MM, point,
                BimDrainage.GUTTER_SLOPE_PERCENT
            )
        }
        BimDrainPart.CHANNEL -> {
            fun floor(at: BimPoint2) = BimDrainageGeometry.floorTop(state.document, state.activeLevelId, at)
            val start = state.beamStart
            if (start == null) {
                if (floor(point) == null) return showMessage("Aquí no hay forjado ni solera dibujada.")
                state = state.copy(beamStart = point, message = "Toca el final de la canaleta, donde desagua.")
                return
            }
            state = state.copy(beamStart = null)
            if (start.distanceTo(point) < 100.0) return showMessage("Canaleta cancelada.")
            BimDrainage(
                BimBuildingId.generate(), name(), state.activeLevelId, start, part, BimDrainage.CHANNEL_OUTLET_MM,
                BimDrainage.CHANNEL_WIDTH_MM, BimDrainage.CHANNEL_DEPTH_MM, point
            )
        }
        BimDrainPart.OVERFLOW -> {
            val surface = roofAt(point) ?: return showMessage("Aquí no hay cubierta.")
            if (surface.roof.parapetMm <= 0.0) return showMessage("Esa cubierta no tiene peto.")
            val (from, to) = BimDrainageGeometry.overflowAt(surface.ring, point)
                ?: return showMessage("Toca junto al peto.")
            BimDrainage(
                BimBuildingId.generate(), name(), state.activeLevelId, from, part, BimDrainage.OVERFLOW_MM,
                depthMm = BimDrainage.OVERFLOW_HEIGHT_MM, end = to, slopePercent = 1.0
            )
        }
        BimDrainPart.DOWNPIPE -> {
            val drain = pieces.filter { it.part == BimDrainPart.DRAIN }
                .filter { it.location.distanceTo(point) <= maxOf(toleranceMm, 400.0) }
                .minByOrNull { it.location.distanceTo(point) }
            val at = drain?.location ?: point
            val top = roofAt(at)?.let { BimDrainageGeometry.outletAt(it, pieces, at) }
                ?: (level.elevationMm + (level.heightMm ?: 2600.0))
            // Baja hasta la planta más baja que tenga muros.
            val ground = state.document.levels().filter { floor -> state.document.walls().any { it.levelId == floor.id } }
                .minOfOrNull { it.elevationMm } ?: level.elevationMm
            if (top - ground < 500.0) return showMessage("No hay altura para una bajante aquí.")
            BimDrainage(
                BimBuildingId.generate(), name(), state.activeLevelId, at, part, BimDrainage.PIPE_MM,
                route = listOf(
                    BimPoint3(at.xMm, at.yMm, top - 150.0 - level.elevationMm),
                    BimPoint3(at.xMm, at.yMm, ground - level.elevationMm)
                )
            )
        }
    }
    runWallCommand(BimBuildingCommands.put(state.document, piece), "«" + piece.name + "» creado.")
}

/** Deja la herramienta Bajante esperando el punto del quiebro. */
internal fun BimEditorViewModel.divertDownpipe(id: BimBuildingId) {
    setTool(BimEditorTool.DOWNPIPE)
    state = state.copy(divertPipe = id, message = "Toca por dónde debe bajar después del quiebro.")
}

/** Dos toques: inicio y final. Se engancha a pilares y esquinas y encadena la siguiente. */
internal fun BimEditorViewModel.placeBeam(point: BimPoint2, toleranceMm: Double) {
    val column = BimStoreys.columnsOn(state.document, state.activeLevelId)
        .map { it.column.location }.filter { it.distanceTo(point) <= maxOf(toleranceMm, 300.0) }
        .minByOrNull { it.distanceTo(point) }
    val start = state.beamStart
    if (start == null) {
        val existing = if (column != null) null
            else elementAt(point, toleranceMm, false) as? BimBeam
        if (existing != null) {
            setTool(BimEditorTool.SELECT)
            selectElement(existing.id)
            return
        }
        state = state.copy(beamStart = column ?: nearestNode(point, toleranceMm), message = "Toca el final de la viga.")
        return
    }
    val end = column ?: nearestNode(point, toleranceMm)
    if (start.distanceTo(end) < 100.0) {
        state = state.copy(beamStart = null, message = "Viga cancelada.")
        return
    }
    val beams = state.document.elements().filterIsInstance<BimBeam>()
    val last = beams.lastOrNull()
    val used = beams.map { it.name }.toSet()
    val draft = BimBeam(
        BimBuildingId.generate(), generateSequence(1) { it + 1 }.map { "Viga $it" }.first { it !in used },
        state.activeLevelId, start, end, last?.widthMm ?: BimBeam.DEFAULT_WIDTH_MM,
        last?.depthMm ?: BimBeam.DEFAULT_DEPTH_MM, BimMaterialId("hormigon-armado")
    )
    // Sale con el último tipo elegido o, si no, con el de la última viga.
    val type = BimSectionTypeCommands.find(state.document, state.building.beamTypeId, BimSectionKind.BEAM)
        ?: last?.typeId?.let(state.document::sectionType)
    val beam = type?.let { BimSectionTypeCommands.applied(draft, it) } ?: draft
    runWallCommand(BimBuildingCommands.put(state.document, beam), "«" + beam.name + "» creada.")
    if (state.document.element(beam.id) != null) state = state.copy(beamStart = end)
}

internal fun BimEditorViewModel.placeElement(point: BimPoint2, toleranceMm: Double) {
    val tool = state.activeTool
    val existing = elementAt(point, toleranceMm, tool == BimEditorTool.ROOF)
    val same = when (tool) {
        BimEditorTool.COLUMN -> existing is BimColumn
        BimEditorTool.STAIR -> existing is BimStair
        BimEditorTool.HOLE -> existing is BimSlabHole
        else -> existing is BimRoof
    }
    if (existing is BimRoof && same) {
        editOutline(BimOutlineEdit(roofId = existing.id), existing.name)
        return
    }
    if (existing != null && same) {
        setTool(BimEditorTool.SELECT)
        selectElement(existing.id)
        return
    }
    state = state.copy(stairFit = null)
    if (tool == BimEditorTool.STAIR && fitStair(point)) return
    try {
        // Cerca de una esquina o extremo de muro se coloca justo en él.
        val at = nearestNode(point, toleranceMm)
        val element: BimBuildingElement = when (tool) {
            BimEditorTool.COLUMN -> onAxes(
                BimBuildingCommands.column(state.document, state.activeLevelId, point, state.building), toleranceMm
            ) ?: aligned(
                BimBuildingCommands.column(state.document, state.activeLevelId, point, state.building), toleranceMm
            )
            BimEditorTool.STAIR -> BimBuildingCommands.stair(state.document, state.activeLevelId, at, state.building)
            BimEditorTool.HOLE -> BimBuildingCommands.hole(state.document, state.activeLevelId, at, state.building)
            else -> {
                if (BimRoomGeometry.shellAt(slabShells(), at) == null) {
                    throw BimModelException("Toca dentro de un espacio cerrado por muros.")
                }
                BimBuildingCommands.roof(
                    state.document, state.activeLevelId, at, state.building,
                    state.roofTypeId?.let(state.document::slabType)
                ).also { checkRoof(it) }
            }
        }
        val note = if (element is BimStair) stairNote(element) else ""
        runWallCommand(BimBuildingCommands.put(state.document, element), "«" + element.name + "» creado." + note)
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo crear el elemento.")
    }
}

/**
 * Encaja una escalera en el recuadro de muros o ejes que rodea [point]. Devuelve `false` si ahí
 * no hay recuadro, para colocarla libre.
 */
internal fun BimEditorViewModel.fitStair(point: BimPoint2): Boolean = try {
    val cell = BimStairFit.cell(state.document, state.activeLevelId, point)
    if (cell == null) false else {
        val base = BimBuildingCommands.stair(state.document, state.activeLevelId, point, state.building)
        val options = BimStairFit.options(base, cell)
        if (options.isEmpty()) {
            val need = BimStairFit.smallest(base)
            state = state.copy(
                message = "No cabe: el recuadro mide " + cell.widthMm.toInt() + " × " + cell.depthMm.toInt() +
                    " mm y la más compacta necesita " + need.first.toInt() + " × " + need.second.toInt() + " mm."
            )
        } else {
            putStair(BimStairChoice(base.id, options), "«" + base.name + "» creada.")
        }
        true
    }
} catch (error: Exception) {
    state = state.copy(message = error.message ?: "No se pudo crear la escalera.")
    true
}

internal fun BimEditorViewModel.putStair(choice: BimStairChoice, message: String) {
    val previous = state.document.element(choice.stairId) as? BimStair
    // El asistente propone desde cero: conserva el hueco dibujado solo si la forma no cambia.
    val (element, holeNote) = keepHole(
        choice.current.copy(
            id = choice.stairId, holeOutline = previous?.holeOutline.orEmpty(),
            waistMm = previous?.waistMm ?: choice.current.waistMm
        )
    )
    val stair = element as BimStair
    runWallCommand(BimBuildingCommands.put(state.document, stair), message + stairNote(stair) + holeNote)
    if (state.document.element(stair.id) != null) state = state.copy(stairFit = choice)
}

/** Cambia a la opción más cómoda de la forma [shape]. */
fun BimEditorViewModel.chooseStairShape(shape: BimStairShape) {
    val choice = state.stairFit ?: return
    val index = choice.options.indexOfFirst { it.shape == shape }
    if (index >= 0) putStair(choice.copy(index = index), "Escalera cambiada.")
}

/** Siguiente arranque y sentido posible de la misma forma. */
fun BimEditorViewModel.turnFittedStair() {
    val choice = state.stairFit ?: return
    val same = choice.options.indices.filter { choice.options[it].shape == choice.current.shape }
    val next = same[(same.indexOf(choice.index) + 1) % same.size]
    putStair(choice.copy(index = next), "Escalera girada.")
}

/** Uso restringido (interior de vivienda) o general: cambia peldaños y vuelve a encajar. */
fun BimEditorViewModel.setStairUse(restricted: Boolean) {
    val choice = state.stairFit ?: return
    val stair = choice.current
    val points = BimBuildingGeometry.steps(stair).flatMap { it.ring }
    val centre = BimPoint2(
        (points.minOf { it.xMm } + points.maxOf { it.xMm }) / 2.0,
        (points.minOf { it.yMm } + points.maxOf { it.yMm }) / 2.0
    )
    val cell = BimStairFit.cell(state.document, stair.levelId, centre) ?: return
    val options = BimStairFit.options(
        // El uso lo fija el tipo: cambiarlo aquí deja la escalera sin tipo.
        stair.copy(id = choice.stairId, restrictedUse = restricted, typeId = null).adapted(), cell
    )
    if (options.isEmpty()) {
        state = state.copy(message = "Con ese uso no cabe en el recuadro.")
        return
    }
    val index = options.indexOfFirst { it.shape == stair.shape }.coerceAtLeast(0)
    putStair(BimStairChoice(choice.stairId, options, index), "Peldaños recalculados.")
}

/** La misma escalera en la planta de encima, hasta la siguiente. */
fun BimEditorViewModel.repeatStairAbove() {
    val choice = state.stairFit ?: return
    val stair = state.document.element(choice.stairId) as? BimStair ?: return
    val above = state.document.level(stair.levelId)?.let { BimStoreys.next(state.document, it) } ?: return
    val copy = BimBuildingCommands.stair(state.document, above.id, stair.location, state.building).copy(
        shape = stair.shape, directionDeg = stair.directionDeg, widthMm = stair.widthMm,
        turnsLeft = stair.turnsLeft, restrictedUse = stair.restrictedUse, typeId = stair.typeId
    ).let { base ->
        // Con tipo se copian también las medidas que fija.
        if (stair.typeId == null) base else base.copy(
            treadMm = stair.treadMm, waistMm = stair.waistMm, headroomMm = stair.headroomMm
        )
    }.adapted()
    runWallCommand(
        BimBuildingCommands.put(state.document, copy), "Repetida en " + above.name + "." + stairNote(copy)
    )
}

/** Pone, cambia o quita la zapata corrida de un muro de la planta más baja y baja su arranque. */
internal fun BimEditorViewModel.setStripFooting(wallId: BimWallId, strip: BimStripFooting?) {
    val wall = state.document.wall(wallId) ?: return
    val level = state.document.levels().minByOrNull { it.elevationMm } ?: return
    if (wall.levelId != level.id) return showMessage("La zapata corrida va en la planta más baja.")
    val foundation = level.foundation ?: return showMessage("Primero crea la cimentación en «Cimientos».")
    // El remate se queda donde estaba.
    val base = if (strip == null) 0.0 else -strip.topMm
    val height = wall.heightMm + wall.baseOffsetMm - base
    val others = foundation.strips.filter { it.wallId != wallId }
    runCatching {
        BimCommand.Batch(listOf(
            BimCommand.PutWall(wall.copy(baseOffsetMm = base, heightMm = height, fixedHeight = true, topLink = null)),
            BimCommand.PutLevel(level.copy(foundation = foundation.copy(strips = others + listOfNotNull(strip))))
        ))
    }.onSuccess { runWallCommand(it, if (strip == null) "Zapata corrida quitada." else "Zapata corrida guardada.") }
        .onFailure { showMessage(it.message ?: "No se pudo guardar la zapata corrida.") }
}
