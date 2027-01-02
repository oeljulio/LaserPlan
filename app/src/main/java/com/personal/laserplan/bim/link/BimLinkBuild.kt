package com.personal.laserplan.bim.link

import com.personal.laserplan.geometry.bim.BimDrainage
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimBuildingDefaults
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimBuildingGeometry
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimFoundation
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimObjectCatalog
import com.personal.laserplan.geometry.bim.BimObjects
import com.personal.laserplan.geometry.bim.BimParapetFinish
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimRoofForm
import com.personal.laserplan.geometry.bim.BimRoofSlopes
import com.personal.laserplan.geometry.bim.BimSectionKind
import com.personal.laserplan.geometry.bim.BimSectionType
import com.personal.laserplan.geometry.bim.BimSectionTypeCatalog
import com.personal.laserplan.geometry.bim.BimSectionTypeCommands
import com.personal.laserplan.geometry.bim.BimSectionTypeId
import com.personal.laserplan.geometry.bim.BimSlab
import com.personal.laserplan.geometry.bim.BimSlabCatalog
import com.personal.laserplan.geometry.bim.BimSlabCommands
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimSlabId
import com.personal.laserplan.geometry.bim.BimSlabType
import com.personal.laserplan.geometry.bim.BimSlabTypeId
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimStairFit
import com.personal.laserplan.geometry.bim.BimStairShape
import com.personal.laserplan.geometry.bim.BimStoreys
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.jts.BimSectionGeometry
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

// Órdenes de estructura, cubiertas, escaleras, cimentación y objetos. Nada se ajusta solo.

/** Ejecuta la orden [op] si es de este grupo; falso si no existe. */
internal fun BimLinkOrders.build(op: String, order: JSONObject): Boolean {
    when (op) {
        "pilar" -> column(order)
        "viga" -> beam(order)
        "forjado" -> slab(order)
        "cambiar_forjado" -> changeSlab(order)
        "borrar_forjado" -> apply(BimCommand.RemoveSlab(slabOf(order).id))
        "cubierta" -> roof(order)
        "hueco_forjado" -> slabHole(order)
        "escalera" -> stair(order)
        "cimentacion" -> foundation(order)
        "quitar_cimentacion" -> {
            val level = lowest()
            require(level.foundation != null) { "No hay cimentación que quitar." }
            apply(BimCommand.PutLevel(level.copy(foundation = null)))
        }
        "objeto" -> placeObject(order)
        "mover_elemento" -> move(order)
        "girar_elemento" -> turn(order)
        "cambiar_elemento" -> change(order)
        "borrar_elemento" -> delete(order)
        else -> return extra(op, order)
    }
    return true
}

private fun BimLinkOrders.flag(order: JSONObject, name: String, otherwise: Boolean) =
    if (order.has(name)) order.optBoolean(name) else otherwise

private fun BimLinkOrders.lowest() = document.levels().minByOrNull { it.elevationMm }!!

private fun BimLinkOrders.element(order: JSONObject): BimBuildingElement {
    val asked = text(order, "elemento")
    val id = references[asked] ?: asked
    val found = document.elements().filter { it.id.value == id || it.name.equals(asked, ignoreCase = true) }
    require(found.size == 1) {
        if (found.isEmpty()) "No existe el elemento «$asked»." else "Hay varios elementos «$asked»; usa su id."
    }
    return found.single()
}

private fun BimLinkOrders.slabOf(order: JSONObject): BimSlab {
    val asked = text(order, "forjado")
    val id = references[asked] ?: asked
    return document.slabs().firstOrNull { it.id.value == id || it.name.equals(asked, ignoreCase = true) }
        ?: throw IllegalArgumentException("No existe el forjado «$asked».")
}

internal fun BimLinkOrders.contour(order: JSONObject): List<BimPoint2> {
    val array = requireNotNull(order.optJSONArray("contorno")) { "«contorno» debe ser una lista de puntos." }
    require(array.length() >= 3) { "El contorno necesita al menos 3 puntos." }
    return (0 until array.length()).map { point(JSONObject().put("p", array.get(it)), "p") }
}

// --- Pilares y vigas ---

/** Tipo del proyecto o del catálogo; nulo si la orden no pide ninguno. */
private fun BimLinkOrders.section(order: JSONObject, kind: BimSectionKind): BimSectionType? {
    val name = order.optString("tipo").trim().ifEmpty { return null }
    document.sectionTypes().firstOrNull { it.kind == kind && it.name.equals(name, ignoreCase = true) }
        ?.let { return it }
    val template = BimSectionTypeCatalog.templates.firstOrNull { it.kind == kind && it.name.equals(name, true) }
        ?: throw IllegalArgumentException("No existe ese tipo: «$name». Consulta «tipos».")
    val type = template.copy(
        id = BimSectionTypeId.generate(),
        name = BimSectionTypeCommands.freeName(document, kind, template.name)
    )
    apply(BimSectionTypeCommands.create(document, type))
    return type
}

private fun BimLinkOrders.freeName(base: String): String {
    val used = document.elements().map { it.name }.toSet() + document.slabs().map { it.name }
    return generateSequence(1) { it + 1 }.map { "$base $it" }.first { it !in used }
}

private fun BimLinkOrders.column(order: JSONObject) {
    val level = level(order, "nivel")
    val type = section(order, BimSectionKind.COLUMN)
    val base = BimBuildingCommands.column(document, level.id, point(order, "punto"), BimBuildingDefaults())
    require(type == null || listOf("anchoMm", "fondoMm", "circular").none(order::has)) {
        "Con «tipo» no se indican ancho, fondo ni forma."
    }
    val width = optional(order, "anchoMm") ?: base.widthMm
    val sized = base.copy(
        circular = flag(order, "circular", base.circular), widthMm = width,
        depthMm = optional(order, "fondoMm") ?: if (flag(order, "circular", false)) width else base.depthMm,
        rotationDeg = optional(order, "giroGrados") ?: 0.0,
        heightMm = optional(order, "alturaMm") ?: base.heightMm, fixedHeight = order.has("alturaMm")
    )
    val column = type?.let { BimSectionTypeCommands.applied(sized, it) } ?: sized
    apply(BimBuildingCommands.put(document, column))
    record(order, "pilar", column.id.value)
}

private fun BimLinkOrders.beam(order: JSONObject) {
    val level = level(order, "nivel")
    val from = point(order, "inicio")
    val to = point(order, "fin")
    require(from.distanceTo(to) >= 100.0) { "La viga debe medir 100 mm o más." }
    val type = section(order, BimSectionKind.BEAM)
    require(type == null || listOf("anchoMm", "cantoMm").none(order::has)) { "Con «tipo» no se indican ancho ni canto." }
    val draft = BimBeam(
        BimBuildingId.generate(), freeName("Viga"), level.id, from, to,
        optional(order, "anchoMm") ?: BimBeam.DEFAULT_WIDTH_MM,
        optional(order, "cantoMm") ?: BimBeam.DEFAULT_DEPTH_MM, BimMaterialId("hormigon-armado")
    )
    val beam = type?.let { BimSectionTypeCommands.applied(draft, it) } ?: draft
    apply(BimBuildingCommands.put(document, beam))
    record(order, "viga", beam.id.value)
}

// --- Forjados y cubiertas ---

private fun BimLinkOrders.slabType(order: JSONObject): BimSlabType? {
    val name = order.optString("tipo").trim().ifEmpty { return null }
    document.slabTypes().firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { return it }
    val template = BimSlabCatalog.templates.firstOrNull { it.name.equals(name, ignoreCase = true) }
        ?: throw IllegalArgumentException("No existe ese tipo: «$name». Consulta «tipos».")
    val type = BimSlabType(
        BimSlabTypeId.generate(), BimSlabCommands.freeTypeName(document, template.name), template.use,
        template.layers
    )
    apply(BimSlabCommands.createType(document, type))
    return type
}

private fun BimLinkOrders.slab(order: JSONObject) {
    val level = level(order, "nivel")
    val type = slabType(order)
    val asked = optional(order, "grosorMm")
    require(type == null || asked == null) { "Con «tipo» no se indica «grosorMm»." }
    val thickness = type?.thicknessMm ?: asked ?: BimSlabCommands.DEFAULT_THICKNESS_MM
    val slab = if (order.has("contorno")) {
        val ring = contour(order)
        BimSlab(
            BimSlabId.generate(), freeName("Forjado"), level.id, BimSectionGeometry.interiorPoint(ring),
            thickness, typeId = type?.id, outline = ring
        )
    } else {
        BimSlabCommands.create(
            document, level.id, BimStoreys.shells(document, level.id), point(order, "punto"), thickness, type
        )
    }
    val placed = slab.copy(topOffsetMm = optional(order, "caraSuperiorMm") ?: slab.topOffsetMm)
    apply(BimCommand.PutSlab(placed))
    record(order, "forjado", placed.id.value)
}

private fun BimLinkOrders.changeSlab(order: JSONObject) {
    val old = slabOf(order)
    val type = slabType(order)
    val thickness = optional(order, "grosorMm")
    require(type == null || thickness == null) { "Con «tipo» no se indica «grosorMm»." }
    val changed = old.copy(
        typeId = if (thickness != null) null else type?.id ?: old.typeId,
        thicknessMm = thickness ?: type?.thicknessMm ?: old.thicknessMm,
        topOffsetMm = optional(order, "caraSuperiorMm") ?: old.topOffsetMm
    )
    require(changed != old) { "No hay nada que cambiar en el forjado." }
    apply(BimCommand.PutSlab(changed))
}

private fun roofForm(name: String) = when (name) {
    "plana" -> BimRoofForm.FLAT
    "un_agua" -> BimRoofForm.SHED
    "dos_aguas" -> BimRoofForm.GABLE
    "cuatro_aguas" -> BimRoofForm.HIP
    else -> throw IllegalArgumentException("«forma» debe ser plana, un_agua, dos_aguas o cuatro_aguas.")
}

/** Las mismas comprobaciones que al poner una cubierta con el dedo. */
private fun BimLinkOrders.check(roof: BimRoof) {
    val shells = BimStoreys.shells(document, roof.levelId)
    val shell = roof.outline.ifEmpty { BimRoomGeometry.shellAt(shells, roof.location).orEmpty() }
    require(shell.isNotEmpty()) { "La cubierta necesita un espacio cerrado por muros, o un «contorno»." }
    BimBuildingGeometry.faces(roof, shell)
    val level = document.level(roof.levelId)!!
    val open = BimRoomGeometry.minus(shell, BimStoreys.shellsAbove(document, level))
    require(open.sumOf { abs(BimRoomGeometry.signedArea(it.first())) } > 10_000.0) {
        "Toda la planta tiene otra encima: ahí va un forjado, no una cubierta."
    }
}

private fun BimLinkOrders.roof(order: JSONObject) {
    val level = level(order, "nivel")
    val type = slabType(order)
    val ring = if (order.has("contorno")) contour(order) else emptyList()
    val at = if (ring.isEmpty()) point(order, "punto") else BimSectionGeometry.interiorPoint(ring)
    val base = BimBuildingCommands.roof(document, level.id, at, BimBuildingDefaults(), type)
    val form = order.optString("forma").ifEmpty { null }?.let(::roofForm) ?: base.form
    val roof = base.copy(
        form = form, outline = ring,
        slopePercent = optional(order, "pendientePorCiento") ?: base.slopePercent,
        directionDeg = optional(order, "direccionGrados") ?: base.directionDeg,
        overhangMm = optional(order, "aleroMm") ?: 0.0,
        parapetMm = optional(order, "petoMm") ?: 0.0
    ).let {
        // Como al poner el peto con el dedo: lleva albardilla salvo que se pida sin ella.
        if (it.parapetMm > 0.0 && flag(order, "albardilla", true)) it.copy(parapetFinish = BimParapetFinish()) else it
    }
    check(roof)
    apply(BimBuildingCommands.put(document, roof))
    record(order, "cubierta", roof.id.value)
}

private fun BimLinkOrders.slabHole(order: JSONObject) {
    val level = level(order, "nivel")
    val hole = BimSlabHole(
        BimBuildingId.generate(), freeName("Hueco"), level.id, point(order, "centro"),
        number(order, "anchoMm"), number(order, "fondoMm"), optional(order, "giroGrados") ?: 0.0
    )
    apply(BimBuildingCommands.put(document, hole))
    record(order, "hueco_forjado", hole.id.value)
}

// --- Escaleras y cimentación ---

private fun stairShape(name: String) = when (name) {
    "recta" -> BimStairShape.STRAIGHT
    "L" -> BimStairShape.L
    "U" -> BimStairShape.U
    else -> throw IllegalArgumentException("«trazado» debe ser recta, L o U.")
}

private fun BimLinkOrders.stair(order: JSONObject) {
    val level = level(order, "nivel")
    val at = point(order, "punto")
    val shape = order.optString("trazado").ifEmpty { null }?.let(::stairShape)
    val base = BimBuildingCommands.stair(document, level.id, at, BimBuildingDefaults()).copy(
        restrictedUse = flag(order, "usoRestringido", false)
    )
    val sized = base.copy(
        widthMm = optional(order, "anchoMm") ?: base.widthMm,
        treadMm = optional(order, "huellaMm") ?: base.treadMm
    )
    val stair: BimStair = if (order.optBoolean("encajar")) {
        val cell = requireNotNull(BimStairFit.cell(document, level.id, at)) {
            "En «punto» no hay un recuadro de muros o ejes donde encajar la escalera."
        }
        val options = BimStairFit.options(sized.adapted(), cell)
        requireNotNull(options.firstOrNull { shape == null || it.shape == shape }) {
            val need = BimStairFit.smallest(sized)
            "No cabe: el recuadro mide ${cell.widthMm.toInt()} × ${cell.depthMm.toInt()} mm y la más " +
                "compacta necesita ${need.first.toInt()} × ${need.second.toInt()} mm."
        }.copy(id = sized.id)
    } else {
        sized.copy(
            shape = shape ?: base.shape,
            directionDeg = optional(order, "direccionGrados") ?: base.directionDeg,
            turnsLeft = flag(order, "giraIzquierda", true), autoSteps = !order.has("huellaMm")
        ).let { if (it.autoSteps) it.adapted() else it }
    }
    apply(BimBuildingCommands.put(document, stair))
    record(order, "escalera", stair.id.value)
    notes += "${stair.name}: ${stair.shape.label}, arranca en [${stair.location.xMm.toInt()}, " +
        "${stair.location.yMm.toInt()}], ${stair.riserCount} contrahuellas, huella ${stair.treadMm.toInt()} mm."
}

private fun BimLinkOrders.foundation(order: JSONObject) {
    val level = lowest()
    val old = level.foundation ?: BimFoundation()
    val changed = old.copy(
        footingSideMm = optional(order, "zapataLadoMm") ?: old.footingSideMm,
        footingDepthMm = optional(order, "zapataCantoMm") ?: old.footingDepthMm,
        beamWidthMm = optional(order, "riostraAnchoMm") ?: old.beamWidthMm,
        beamHeightMm = optional(order, "riostraAltoMm") ?: old.beamHeightMm,
        slabMm = optional(order, "soleraMm") ?: old.slabMm,
        gravelMm = optional(order, "encachadoMm") ?: old.gravelMm,
        blindingMm = optional(order, "limpiezaMm") ?: old.blindingMm,
        footingTopMm = optional(order, "caraSuperiorZapataMm") ?: old.footingTopMm
    )
    require(level.foundation != changed) { "La cimentación ya es así." }
    apply(BimCommand.PutLevel(level.copy(foundation = changed)))
    record(order, "cimentacion", level.id.value)
}

// --- Objetos ---

private fun BimLinkOrders.placeObject(order: JSONObject) {
    val level = level(order, "nivel")
    val name = text(order, "objeto")
    val definition = (document.objectDefinitions() + BimObjectCatalog.all)
        .firstOrNull { it.id == name || it.name.equals(name, ignoreCase = true) }
        ?: throw IllegalArgumentException("No existe el objeto «$name». Consulta «tipos».")
    val at = point(order, "punto")
    val draft = BimObjects.create(document, definition, level.id, at, optional(order, "giroGrados") ?: 0.0).let {
        it.copy(
            widthMm = optional(order, "anchoMm") ?: it.widthMm, depthMm = optional(order, "fondoMm") ?: it.depthMm,
            heightMm = optional(order, "altoMm") ?: it.heightMm,
            elevationMm = optional(order, "elevacionMm") ?: it.elevationMm
        )
    }
    // Sin giro indicado, lo que va contra la pared se apoya en la más cercana, como al tocar.
    val placed = if (order.has("giroGrados")) draft else BimObjects.seated(document, draft, SEAT_MM)
    apply(BimObjects.place(document, placed))
    record(order, "objeto", placed.id.value)
    if (placed.location != at) {
        notes += "«${placed.name}» se apoyó en el muro: centro [${placed.location.xMm.toInt()}, " +
            "${placed.location.yMm.toInt()}]."
    }
}

// --- Cambiar lo que ya existe ---

/** Un pilar apilado en varias plantas es uno solo, igual que al arrastrarlo. */
private fun BimLinkOrders.replace(old: BimBuildingElement, new: BimBuildingElement) {
    apply(BimCommand.PutElement(new))
    if (old !is BimColumn || new !is BimColumn) return
    val stacked = document.elements().filterIsInstance<BimColumn>()
        .filter { it.id != old.id && it.location.distanceTo(old.location) < 1.0 }
    stacked.forEach { apply(BimCommand.PutElement(it.copy(location = new.location, rotationDeg = new.rotationDeg))) }
    if (stacked.isNotEmpty()) notes += "También se movieron ${stacked.size} pilar(es) alineados en otras plantas."
}

private fun BimLinkOrders.move(order: JSONObject) {
    val element = element(order)
    val moved = BimElementPlacement.moved(element, number(order, "dxMm"), number(order, "dyMm"))
    require(moved != element) { "«${element.name}» no se puede mover así." }
    replace(element, moved)
}

private fun BimLinkOrders.turn(order: JSONObject) {
    val element = element(order)
    val turned = BimElementPlacement.turned(element, number(order, "giroGrados"))
    require(turned != element) { "«${element.name}» no se puede girar así." }
    replace(element, turned)
}

private fun BimLinkOrders.change(order: JSONObject) {
    val element = element(order)
    val allowed = when (element) {
        is BimColumn -> setOf("anchoMm", "fondoMm", "alturaMm")
        is BimBeam -> setOf("anchoMm", "cantoMm")
        is BimStair -> setOf("anchoMm", "huellaMm")
        is BimRoof -> setOf("forma", "pendientePorCiento", "direccionGrados", "aleroMm", "petoMm", "albardilla")
        is BimSlabHole -> setOf("anchoMm", "fondoMm")
        is BimObject -> setOf("anchoMm", "fondoMm", "altoMm", "elevacionMm")
        is BimRailing -> setOf("alturaMm")
        is BimGate -> setOf("alturaMm", "hojas")
        is BimCeiling, is BimTiling -> setOf("alturaMm")
        is BimDrainage -> setOf("diametroMm", "anchoMm", "profundidadMm")
        else -> emptySet()
    }
    val asked = order.keys().asSequence().filter { it !in setOf("op", "elemento", "ref") }.toList()
    require(asked.isNotEmpty() && allowed.containsAll(asked)) {
        "En «${element.name}» se puede cambiar: " + allowed.joinToString().ifEmpty { "nada" } + "."
    }
    fun value(name: String, current: Double) = optional(order, name) ?: current
    val changed: BimBuildingElement = when (element) {
        is BimColumn -> element.copy(
            typeId = if (order.has("anchoMm") || order.has("fondoMm")) null else element.typeId,
            widthMm = value("anchoMm", element.widthMm), depthMm = value("fondoMm", element.depthMm),
            heightMm = value("alturaMm", element.heightMm),
            fixedHeight = element.fixedHeight || order.has("alturaMm"),
            topLink = if (order.has("alturaMm")) null else element.topLink
        )
        is BimBeam -> element.copy(
            typeId = null, widthMm = value("anchoMm", element.widthMm), depthMm = value("cantoMm", element.depthMm)
        )
        is BimStair -> element.copy(
            typeId = null, widthMm = value("anchoMm", element.widthMm), treadMm = value("huellaMm", element.treadMm),
            autoSteps = element.autoSteps && !order.has("huellaMm"), holeOutline = emptyList()
        )
        is BimRoof -> element.copy(
            form = order.optString("forma").ifEmpty { null }?.let(::roofForm) ?: element.form,
            slopePercent = value("pendientePorCiento", element.slopePercent),
            directionDeg = value("direccionGrados", element.directionDeg),
            overhangMm = value("aleroMm", element.overhangMm), parapetMm = value("petoMm", element.parapetMm),
            parapetFinish = when {
                order.has("albardilla") -> if (order.optBoolean("albardilla")) {
                    element.parapetFinish ?: BimParapetFinish()
                } else null
                element.parapetMm <= 0.0 && value("petoMm", 0.0) > 0.0 -> element.parapetFinish ?: BimParapetFinish()
                else -> element.parapetFinish
            }
        )
        is BimSlabHole -> element.copy(
            widthMm = value("anchoMm", element.widthMm), depthMm = value("fondoMm", element.depthMm),
            outline = emptyList()
        )
        is BimObject -> element.copy(
            widthMm = value("anchoMm", element.widthMm), depthMm = value("fondoMm", element.depthMm),
            heightMm = value("altoMm", element.heightMm), elevationMm = value("elevacionMm", element.elevationMm)
        )
        is BimRailing -> element.copy(typeId = null, heightMm = value("alturaMm", element.heightMm))
        is BimGate -> element.copy(
            typeId = null, heightMm = value("alturaMm", element.heightMm),
            leaves = optional(order, "hojas")?.toInt() ?: element.leaves,
            firstLeafMm = if (order.has("hojas")) null else element.firstLeafMm
        )
        is BimCeiling -> element.copy(heightMm = optional(order, "alturaMm") ?: element.heightMm)
        is BimTiling -> element.copy(heightMm = value("alturaMm", element.heightMm))
        is BimDrainage -> element.copy(
            diameterMm = value("diametroMm", element.diameterMm), widthMm = value("anchoMm", element.widthMm),
            depthMm = value("profundidadMm", element.depthMm)
        )
        else -> element
    }
    require(changed != element) { "«${element.name}» ya es así." }
    if (changed is BimRoof) {
        check(changed)
        apply(BimRoofSlopes.commands(document, changed))
    } else apply(BimCommand.PutElement(changed))
}

private fun BimLinkOrders.delete(order: JSONObject) {
    val element = element(order)
    // Las zapatas y riostras que usaban el pilar se ajustan en la misma acción.
    document.levels().forEach { level ->
        val foundation = level.foundation ?: return@forEach
        val pruned = foundation.without(setOf(element.id))
        if (pruned != foundation) apply(BimCommand.PutLevel(level.copy(foundation = pruned)))
    }
    apply(BimCommand.RemoveElement(element.id))
}

private const val SEAT_MM = 300.0
