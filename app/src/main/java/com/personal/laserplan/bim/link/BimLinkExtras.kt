package com.personal.laserplan.bim.link

import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimCeilingFinish
import com.personal.laserplan.geometry.bim.BimDrainPart
import com.personal.laserplan.geometry.bim.BimDrainagePlacement
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimFinishGeometry
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimGridSpec
import com.personal.laserplan.geometry.bim.BimLevelCommands
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimRailingKind
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import org.json.JSONObject

// Órdenes de desagües, cerrajería, acabados, ejes y plantas. Las mismas piezas que al tocar.

/** Ejecuta la orden [op] si es de este grupo; falso si no existe. */
internal fun BimLinkOrders.extra(op: String, order: JSONObject): Boolean {
    when (op) {
        "desague" -> drain(order)
        "barandilla" -> railing(order)
        "cancela" -> gate(order)
        "falso_techo" -> ceiling(order)
        "alicatado" -> tiling(order)
        "ejes" -> axes(order)
        "mover_eje" -> apply(
            BimGridCommands.move(document, axis(order), number(order, "distanciaMm"), order.optBoolean("conElementos"))
        )
        "borrar_eje" -> apply(BimGridCommands.remove(document, axis(order)))
        "quitar_ejes" -> {
            require(BimGridCommands.lines(document).isNotEmpty()) { "No hay ejes." }
            apply(BimGridCommands.clear(document))
        }
        "borrar_nivel" -> apply(BimLevelCommands.delete(document, level(order, "nivel").id))
        else -> return false
    }
    return true
}

private fun BimLinkOrders.freeName(base: String): String {
    val used = document.elements().map { it.name }.toSet()
    return generateSequence(1) { it + 1 }.map { "$base $it" }.first { it !in used }
}

private fun BimLinkOrders.add(order: JSONObject, kind: String, element: BimBuildingElement) {
    apply(BimBuildingCommands.put(document, element))
    record(order, kind, element.id.value)
}

private fun BimLinkOrders.drain(order: JSONObject) {
    val part = when (text(order, "parte")) {
        "sumidero" -> BimDrainPart.DRAIN
        "canalon" -> BimDrainPart.GUTTER
        "canaleta" -> BimDrainPart.CHANNEL
        "bajante" -> BimDrainPart.DOWNPIPE
        "rebosadero" -> BimDrainPart.OVERFLOW
        else -> throw IllegalArgumentException("«parte» debe ser sumidero, canalon, canaleta, bajante o rebosadero.")
    }
    val end = if (BimDrainagePlacement.linear(part)) point(order, "fin") else null
    add(
        order, "desague",
        BimDrainagePlacement.piece(document, level(order, "nivel").id, part, point(order, "punto"), end)
    )
}

private fun BimLinkOrders.railing(order: JSONObject) {
    val element = if (order.has("escalera")) {
        val asked = text(order, "escalera")
        val id = references[asked] ?: asked
        val stair = document.elements().filterIsInstance<BimStair>()
            .firstOrNull { it.id.value == id || it.name.equals(asked, ignoreCase = true) }
            ?: throw IllegalArgumentException("No existe la escalera «$asked».")
        val side = text(order, "lado")
        require(side == "derecha" || side == "izquierda") { "«lado» debe ser derecha o izquierda, mirando al subir." }
        BimRailing(
            BimBuildingId.generate(), freeName(BimRailingKind.HANDRAIL.label), stair.levelId, stair.location,
            BimRailingKind.HANDRAIL,
            heightMm = optional(order, "alturaMm") ?: BimRailing.HANDRAIL_HEIGHT_MM, stairId = stair.id,
            rightSide = side == "derecha"
        )
    } else {
        val (start, end) = run(order)
        BimRailing(
            BimBuildingId.generate(), freeName("Barandilla"), level(order, "nivel").id, start,
            BimRailingKind.BARS, end, heightMm = optional(order, "alturaMm") ?: BimRailing.GUARD_HEIGHT_MM
        )
    }
    add(order, "barandilla", element)
}

/** Principio y final de una pieza que se traza con dos puntos. */
private fun BimLinkOrders.run(order: JSONObject): Pair<BimPoint2, BimPoint2> {
    val start = point(order, "inicio")
    val end = point(order, "fin")
    require(start.distanceTo(end) >= MIN_RUN_MM) { "El tramo debe medir $MIN_RUN_MM mm o más." }
    return start to end
}

private fun BimLinkOrders.gate(order: JSONObject) {
    val (start, end) = run(order)
    val leaves = optional(order, "hojas")?.toInt() ?: if (start.distanceTo(end) >= 1500.0) 2 else 1
    require(leaves == 1 || leaves == 2) { "«hojas» debe ser 1 o 2." }
    add(
        order, "cancela",
        BimGate(
            BimBuildingId.generate(), freeName("Puerta exterior"), level(order, "nivel").id, start, end,
            heightMm = optional(order, "alturaMm") ?: BimGate.HEIGHT_MM, leaves = leaves
        )
    )
}

private fun BimLinkOrders.ceiling(order: JSONObject) {
    val level = level(order, "nivel").id
    val height = optional(order, "alturaMm")
    val element = if (order.has("contorno")) {
        val ring = contour(order)
        val centre = BimPoint2(ring.sumOf { it.xMm } / ring.size, ring.sumOf { it.yMm } / ring.size)
        BimCeiling(
            BimBuildingId.generate(), freeName("Techo exterior"), level, centre, height ?: SOFFIT_MM,
            BimCeilingFinish.WOOD, outline = ring, fascia = true
        )
    } else {
        val at = point(order, "punto")
        taken(level, at) { it is BimCeiling && it.outline.isEmpty() }
        val sloped = BimFinishGeometry.underSlope(document, level, at)
        BimCeiling(
            BimBuildingId.generate(), freeName("Falso techo"), level, at,
            height ?: if (sloped) null else CEILING_MM
        )
    }
    add(order, "falso_techo", element)
}

private fun BimLinkOrders.tiling(order: JSONObject) {
    val level = level(order, "nivel").id
    val at = point(order, "punto")
    taken(level, at) { it is BimTiling }
    add(
        order, "alicatado",
        BimTiling(
            BimBuildingId.generate(), freeName("Alicatado"), level, at,
            optional(order, "alturaMm") ?: BimTiling.HEIGHT_MM
        )
    )
}

/** La estancia de [at] debe estar cerrada y no tener ya ese acabado. */
private fun BimLinkOrders.taken(
    level: com.personal.laserplan.geometry.bim.BimLevelId, at: BimPoint2, same: (BimBuildingElement) -> Boolean
) {
    val room = requireNotNull(BimFinishGeometry.room(document, level, at)) { "«punto» no está en una estancia cerrada." }
    val found = document.elements().firstOrNull {
        it.levelId == level && same(it) && BimRoomGeometry.shellAt(listOf(room.first), it.location) != null
    }
    require(found == null) { "Esa estancia ya tiene «${found?.name}»." }
}

private fun BimLinkOrders.spacings(order: JSONObject, name: String): List<Double> {
    val array = order.optJSONArray(name) ?: return emptyList()
    return (0 until array.length()).map {
        requireNotNull((array.opt(it) as? Number)?.toDouble()) { "«$name» debe ser una lista de separaciones en mm." }
    }
}

private fun BimLinkOrders.axes(order: JSONObject) {
    val spec = BimGridSpec(
        spacings(order, "separacionesNumeros"), spacings(order, "separacionesLetras"),
        if (order.has("origen")) point(order, "origen") else BimPoint2(0.0, 0.0),
        optional(order, "giroGrados") ?: 0.0
    )
    apply(BimGridCommands.replace(document, spec))
}

private fun BimLinkOrders.axis(order: JSONObject): BimDraftingId {
    val asked = text(order, "eje")
    return BimGridCommands.lines(document).firstOrNull { it.label.equals(asked, ignoreCase = true) }?.id
        ?: throw IllegalArgumentException("No existe el eje «$asked».")
}

private const val MIN_RUN_MM = 100.0
private const val CEILING_MM = 2500.0
private const val SOFFIT_MM = 2100.0
