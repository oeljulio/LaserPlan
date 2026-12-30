package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimRoofForm
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimBuildingGeometry
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimOutlines
import com.personal.laserplan.geometry.bim.BimRingBeam
import com.personal.laserplan.geometry.bim.BimRingBeams
import com.personal.laserplan.geometry.bim.BimSnapReference
import com.personal.laserplan.geometry.bim.BimRoofHole
import com.personal.laserplan.geometry.bim.BimWallRuns
import com.personal.laserplan.geometry.bim.BimWallId

// Contornos editables de forjados y cubiertas, huecos y vigas de atado.
// Separado de BimEditorViewModel sin cambiar su comportamiento.

internal fun BimEditorViewModel.editOutline(edit: BimOutlineEdit, name: String) {
    state = state.copy(
        outline = edit,
        message = "Editando «" + name + "»: arrastra un borde (cuadrado) o una esquina (círculo)."
    )
    if (outlineRing() == null) {
        state = state.copy(outline = null, message = "No hay contorno: faltan muros que lo cierren.")
    }
}

/** Contorno que se edita: el propio, o el que sale de los muros. */
fun BimEditorViewModel.outlineRing(): List<BimPoint2>? {
    val edit = state.outline ?: return null
    if (edit.holeId == null) edit.preview?.let { return it }
    val slab = edit.slabId?.let(state.document::slab)
    val roof = edit.roofId?.let(state.document::element) as? BimRoof
    val own = slab?.outline ?: roof?.outline ?: return null
    if (own.isNotEmpty()) return own
    val shell = BimRoomGeometry.shellAt(slabShells(), slab?.location ?: roof!!.location) ?: return null
    // La cubierta se edita por su borde visible, con el alero incluido.
    val edge = if (roof == null) shell else BimRoomGeometry.expanded(shell, roof.overhangMm)
    return BimOutlines.clean(edge)
}

/** Huecos que atraviesan el forjado en edición, con la silueta que se arrastra. */
fun BimEditorViewModel.outlineHoles(): List<Pair<BimBuildingId, List<BimPoint2>>> {
    val edit = state.outline ?: return emptyList()
    val slab = edit.slabId?.let(state.document::slab)
    val roof = edit.roofId?.let(state.document::element) as? BimRoof
    val holes = if (slab != null) {
        val level = state.document.level(slab.levelId) ?: return emptyList()
        BimBuildingGeometry.editableHoles(state.document, level)
    } else if (roof != null) {
        val level = state.document.level(roof.levelId) ?: return emptyList()
        BimBuildingGeometry.roofHoles(state.document, roof, level.elevationMm + roof.baseOffsetMm)
    } else emptyList()
    return holes.map { (id, ring) -> id to if (id == edit.holeId) edit.preview ?: ring else ring }
}

internal fun BimEditorViewModel.editedRoof(): BimRoof? = state.outline?.roofId?.let(state.document::element) as? BimRoof

/** Hueco nuevo de 1 × 1 m centrado en [at], girado como los ejes. */
fun BimEditorViewModel.addHole(at: BimPoint2) {
    val edit = state.outline ?: return
    val angle = BimGridCommands.spec(state.document)?.angleDeg ?: 0.0
    fun tens(value: Double) = Math.round(value / 10.0) * 10.0
    val centre = BimPoint2(tens(at.xMm), tens(at.yMm))
    val ring = listOf(-500.0 to -500.0, 500.0 to -500.0, 500.0 to 500.0, -500.0 to 500.0)
        .map { (u, v) -> BimOutlines.toModel(centre, angle, BimPoint2(u, v)) }
    val id = BimBuildingId.generate()
    val roof = editedRoof()
    state = state.copy(outline = edit.copy(mode = BimOutlineMode.MOVE, holeId = id, preview = null))
    if (roof != null) {
        runWallCommand(
            BimCommand.PutElement(roof.copy(holes = roof.holes + BimRoofHole(id, ring))),
            "Hueco añadido a la cubierta."
        )
        return
    }
    val slab = edit.slabId?.let(state.document::slab) ?: return
    val used = state.document.elements().map { it.name }.toSet()
    val name = generateSequence(1) { it + 1 }.map { "Hueco $it" }.first { it !in used }
    runWallCommand(
        BimCommand.PutElement(BimSlabHole(id, name, slab.levelId, centre, 1000.0, 1000.0, angle)),
        "Hueco añadido al forjado."
    )
}

/** El hueco elegido se puede quitar; los de escalera salen de la escalera. */
fun BimEditorViewModel.removableHole(): Boolean {
    val id = state.outline?.holeId ?: return false
    return editedRoof()?.holes?.any { it.id == id } == true || state.document.element(id) is BimSlabHole
}

fun BimEditorViewModel.removeHole() {
    val edit = state.outline ?: return
    val id = edit.holeId ?: return
    val roof = editedRoof()
    val command = if (roof != null && roof.holes.any { it.id == id }) {
        BimCommand.PutElement(roof.copy(holes = roof.holes.filter { it.id != id }))
    } else if (state.document.element(id) is BimSlabHole) BimCommand.RemoveElement(id) else return
    state = state.copy(outline = edit.copy(holeId = null, preview = null))
    runWallCommand(command, "Hueco quitado.")
}

/** Anillo sobre el que actúa la edición: un hueco o, si [holeId] es nulo, el exterior. */
fun BimEditorViewModel.editedRing(holeId: BimBuildingId? = state.outline?.holeId): List<BimPoint2>? =
    if (holeId == null) outlineRing() else outlineHoles().firstOrNull { it.first == holeId }?.second

fun BimEditorViewModel.setOutlineTarget(holeId: BimBuildingId?) {
    val edit = state.outline ?: return
    if (edit.holeId != holeId) state = state.copy(outline = edit.copy(holeId = holeId, preview = null))
}

/** El hueco elegido tiene forma o medidas puestas a mano. */
fun BimEditorViewModel.customHole(): Boolean = when (val element = state.outline?.holeId?.let(state.document::element)) {
    is BimStair -> element.holeOutline.isNotEmpty() || element.holeLengthMm != null
    is BimSlabHole -> element.outline.isNotEmpty()
    else -> false
}

fun BimEditorViewModel.resetHole() {
    val element = state.outline?.holeId?.let(state.document::element) ?: return
    val automatic = when (element) {
        is BimStair -> element.copy(holeOutline = emptyList(), holeLengthMm = null, holeWidthMm = null)
        is BimSlabHole -> element.copy(outline = emptyList())
        else -> return
    }
    runWallCommand(BimCommand.PutElement(automatic), "Hueco automático.")
}

internal fun BimEditorViewModel.commitHole(id: BimBuildingId, ring: List<BimPoint2>) {
    val roof = editedRoof()
    if (roof != null && roof.holes.any { it.id == id }) {
        val holes = roof.holes.map { if (it.id == id) it.copy(ring = ring) else it }
        runWallCommand(BimCommand.PutElement(roof.copy(holes = holes)), "Hueco cambiado.")
        return
    }
    when (val element = state.document.element(id)) {
        is BimStair -> {
            val changed = element.copy(
                holeOutline = ring.map { BimOutlines.toLocal(element.location, element.directionDeg, it) },
                holeLengthMm = null, holeWidthMm = null
            )
            val short = BimBuildingGeometry.holeShortfall(state.document, changed) > 10_000.0
            runWallCommand(
                BimCommand.PutElement(changed),
                "Hueco de la escalera cambiado." +
                    if (short) " Ojo: es menor de lo que pide la norma (altura libre)." else ""
            )
        }
        is BimSlabHole -> runWallCommand(
            BimCommand.PutElement(element.copy(
                outline = ring.map { BimOutlines.toLocal(element.location, element.rotationDeg, it) }
            )), "Hueco cambiado."
        )
        else -> Unit
    }
}

/** Si cambia la forma de lo que abre el hueco, el dibujado a mano deja de servir. */
internal fun BimEditorViewModel.keepHole(element: BimBuildingElement): Pair<BimBuildingElement, String> {
    val old = state.document.element(element.id)
    val note = " El hueco vuelve a ser automático porque ha cambiado su forma."
    return when {
        element is BimStair && old is BimStair && element.holeOutline.isNotEmpty() &&
            (element.shape != old.shape || element.widthMm != old.widthMm ||
                element.turnsLeft != old.turnsLeft || element.treadMm != old.treadMm ||
                element.riserCount != old.riserCount || element.startLandingMm != old.startLandingMm) -> element.copy(holeOutline = emptyList()) to note
        element is BimSlabHole && old is BimSlabHole && element.outline.isNotEmpty() &&
            (element.widthMm != old.widthMm || element.depthMm != old.depthMm) ->
            element.copy(outline = emptyList()) to note
        else -> element to ""
    }
}

fun BimEditorViewModel.setOutlineMode(mode: BimOutlineMode) {
    val edit = state.outline ?: return
    val next = if (edit.mode == mode) BimOutlineMode.MOVE else mode
    state = state.copy(
        outline = edit.copy(mode = next, preview = null),
        message = when (next) {
            BimOutlineMode.ADD -> "Toca un borde donde quieras la esquina nueva."
            BimOutlineMode.REMOVE -> "Toca la esquina que sobra."
            BimOutlineMode.MOVE -> "Arrastra un borde o una esquina."
            BimOutlineMode.HOLE -> "Toca donde quieras el hueco nuevo."
        }
    )
}

/** Silueta durante el arrastre; no guarda nada. */
fun BimEditorViewModel.previewOutline(ring: List<BimPoint2>?, guides: List<BimSnapReference> = emptyList()) {
    val edit = state.outline ?: return
    state = state.copy(outline = edit.copy(preview = ring, guides = guides))
}

/** Pone zuncho en los muros de bloque de la planta; si ya lo tienen todos, lo quita. */
fun BimEditorViewModel.toggleLevelRingBeams() {
    val walls = BimRingBeams.eligible(state.document, state.activeLevelId)
    if (walls.isEmpty()) {
        state = state.copy(message = "No hay muros de bloque en esta planta.")
        return
    }
    val add = walls.any { it.ringBeam == null }
    val changed = if (add) walls.filter { it.ringBeam == null }.map { it.copy(ringBeam = BimRingBeam()) }
    else state.document.walls().filter { it.levelId == state.activeLevelId && it.ringBeam != null }
        .map { it.copy(ringBeam = null) }
    runWallCommand(
        BimCommand.Batch(changed.map { BimCommand.PutWall(it) }),
        if (add) "Zunchos puestos en " + changed.size + " muro(s). Míralos en 3D."
        else "Zunchos quitados de la planta."
    )
}

/** Cerramiento del muro entero; nulo lo quita. */
fun BimEditorViewModel.setRingBeam(id: BimWallId, beam: BimRingBeam?) {
    val walls = BimWallRuns.of(state.document, id).wallIds.mapNotNull(state.document::wall)
    runWallCommand(
        BimCommand.Batch(walls.map { BimCommand.PutWall(it.copy(ringBeam = beam)) }),
        if (beam == null) "Zuncho quitado." else "Zuncho guardado."
    )
}

fun BimEditorViewModel.askOutlineEdge(edge: Int?) {
    val edit = state.outline ?: return
    state = state.copy(outline = edit.copy(askEdge = edge, preview = null))
}

/** Guarda [ring] como contorno propio. */
fun BimEditorViewModel.commitOutline(ring: List<BimPoint2>) {
    val edit = state.outline ?: return
    state = state.copy(outline = edit.copy(preview = null, askEdge = null))
    BimOutlines.problem(ring)?.let { state = state.copy(message = it); return }
    edit.holeId?.let { commitHole(it, ring); return }
    val slab = edit.slabId?.let(state.document::slab)
    if (slab != null) {
        runWallCommand(BimCommand.PutSlab(slab.copy(outline = ring)), "Contorno del forjado cambiado.")
        return
    }
    val roof = edit.roofId?.let(state.document::element) as? BimRoof ?: return
    // El alero pasa a estar dibujado; el apoyo baja lo justo para que los faldones no se muevan.
    val drop = if (roof.outline.isEmpty() && roof.form != BimRoofForm.FLAT) {
        roof.overhangMm * roof.slopePercent / 100.0
    } else 0.0
    val changed = roof.copy(outline = ring, overhangMm = 0.0, baseOffsetMm = roof.baseOffsetMm - drop)
    try {
        checkRoof(changed)
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "Forma no válida.")
        return
    }
    runWallCommand(BimCommand.PutElement(changed), "Contorno de la cubierta cambiado.")
}

/** Recupera el contorno automático de los muros. */
fun BimEditorViewModel.resetOutline() {
    val edit = state.outline ?: return
    val slab = edit.slabId?.let(state.document::slab)
    if (slab != null) {
        runWallCommand(BimCommand.PutSlab(slab.copy(outline = emptyList())), "El forjado vuelve a los muros.")
        return
    }
    val roof = edit.roofId?.let(state.document::element) as? BimRoof ?: return
    runWallCommand(BimCommand.PutElement(roof.copy(outline = emptyList())), "La cubierta vuelve a los muros.")
}

/** Sale de los tiradores y abre las propiedades. */
fun BimEditorViewModel.openOutlineProperties() {
    val edit = state.outline ?: return
    setTool(BimEditorTool.SELECT)
    edit.slabId?.let(::selectSlab)
    edit.roofId?.let(::selectElement)
}
