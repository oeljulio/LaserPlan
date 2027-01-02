package com.personal.laserplan.bim.link

import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimConnectionCandidate
import com.personal.laserplan.geometry.bim.BimDiagnosticSeverity
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimLevelCommands
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningCatalog
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimOpeningPlacement
import com.personal.laserplan.geometry.bim.BimOpeningStyle
import com.personal.laserplan.geometry.bim.BimOpeningStyleCommands
import com.personal.laserplan.geometry.bim.BimOpeningStyleId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimRoomCommands
import com.personal.laserplan.geometry.bim.BimRoomSeparator
import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimSpace
import com.personal.laserplan.geometry.bim.BimTags
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallCatalog
import com.personal.laserplan.geometry.bim.BimWallConnection
import com.personal.laserplan.geometry.bim.BimWallEditorCommands
import com.personal.laserplan.geometry.bim.BimWallEnd
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimWallRuns
import com.personal.laserplan.geometry.bim.BimWallType
import com.personal.laserplan.geometry.bim.BimWallTypeCommands
import com.personal.laserplan.geometry.bim.BimWallTypeId
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

/** Un lote de órdenes ya validado: el comando que lo aplica entero y lo que crea. */
class BimLinkPlan(
    val command: BimCommand,
    val created: JSONArray,
    val notes: List<String>
)

/**
 * Traduce órdenes en lenguaje de obra (milímetros) a comandos BIM. Cada orden se
 * prueba sobre una copia; si una falla, no se aplica ninguna. No corrige medidas.
 */
class BimLinkOrders private constructor(document: BimDocument) {
    internal var document: BimDocument = document
        private set
    private val commands = ArrayList<BimCommand>()
    private val created = JSONArray()
    internal val notes = LinkedHashSet<String>()
    internal val references = HashMap<String, String>()

    internal fun apply(command: BimCommand) {
        val result = BimCommandProcessor.execute(document, command)
        result.diagnostics.filter { it.severity != BimDiagnosticSeverity.INFO }.forEach { notes += it.message }
        document = result.document
        commands += command
    }

    internal fun record(order: JSONObject, kind: String, id: String) {
        val ref = order.optString("ref")
        val item = JSONObject().put("clase", kind).put("id", id)
        if (ref.isNotEmpty()) {
            require(ref !in references) { "La referencia «$ref» está repetida." }
            references[ref] = id
            item.put("ref", ref)
        }
        created.put(item)
    }

    private fun run(order: JSONObject) {
        when (val op = order.optString("op")) {
            "crear_nivel" -> newLevel(order)
            "cambiar_nivel" -> changeLevel(order, level(order, "nivel"))
            "muro" -> newWall(order)
            "cambiar_muro" -> changeWall(order)
            "mover_muro" -> apply(
                BimWallEditorCommands.move(document, wall(order).id, number(order, "dxMm"), number(order, "dyMm"))
            )
            "borrar_muro" -> apply(BimWallEditorCommands.delete(document, wall(order).id))
            "hueco" -> newOpening(order)
            "cambiar_hueco" -> changeOpening(order)
            "borrar_hueco" -> apply(BimOpeningPlacement.delete(document, opening(order).id))
            "recinto" -> newRoom(order)
            "cambiar_recinto" -> apply(BimCommand.PutSpace(room(order).copy(name = text(order, "nombre"))))
            "borrar_recinto" -> apply(BimCommand.RemoveSpace(room(order).id))
            else -> require(build(op, order)) { "No existe la orden «$op»." }
        }
    }

    // --- Lectura de datos ---

    internal fun number(order: JSONObject, name: String): Double {
        val value = (order.opt(name) as? Number)?.toDouble()
        require(value != null && value.isFinite()) { "Falta el número «$name»." }
        return value
    }

    internal fun optional(order: JSONObject, name: String): Double? =
        if (order.has(name)) number(order, name) else null

    internal fun text(order: JSONObject, name: String): String {
        val value = order.optString(name).trim()
        require(value.isNotEmpty()) { "Falta «$name»." }
        return value
    }

    internal fun point(order: JSONObject, name: String): BimPoint2 {
        val pair = order.optJSONArray(name)
        val x = (pair?.opt(0) as? Number)?.toDouble()
        val y = (pair?.opt(1) as? Number)?.toDouble()
        require(pair != null && pair.length() == 2 && x != null && y != null) { "«$name» debe ser [x, y] en mm." }
        return BimPoint2(x, y)
    }

    internal fun level(order: JSONObject, name: String): BimLevel {
        val asked = text(order, name)
        val id = references[asked] ?: asked
        return document.levels().firstOrNull { it.id.value == id }
            ?: document.levels().firstOrNull { it.name.equals(asked, ignoreCase = true) }
            ?: throw IllegalArgumentException(
                "No existe el nivel «$asked». Niveles: " + document.levels().joinToString { it.name }
            )
    }

    private fun wall(order: JSONObject): BimWall {
        val asked = text(order, "muro")
        return document.wall(BimWallId(references[asked] ?: asked))
            ?: throw IllegalArgumentException("No existe el muro «$asked».")
    }

    private fun opening(order: JSONObject): BimOpening {
        val asked = text(order, "hueco")
        val id = references[asked] ?: asked
        return document.openings().firstOrNull { it.id.value == id }
            ?: throw IllegalArgumentException("No existe el hueco «$asked».")
    }

    private fun room(order: JSONObject): BimSpace {
        val asked = text(order, "recinto")
        val id = references[asked] ?: asked
        val found = document.spaces().filter { it.id.value == id || it.number == asked }
        require(found.size == 1) {
            if (found.isEmpty()) "No existe el recinto «$asked»." else "Hay varios recintos «$asked»; usa su id."
        }
        return found.single()
    }

    // --- Niveles ---

    private fun newLevel(order: JSONObject) {
        val copy = if (order.has("copiarMurosDe")) level(order, "copiarMurosDe").id else null
        val (level, command) = BimBuildingCommands.addLevel(document, copy)
        apply(command)
        changeLevel(order, document.level(level.id)!!)
        record(order, "nivel", level.id.value)
    }

    private fun changeLevel(order: JSONObject, level: BimLevel) {
        val name = order.optString("nombre").trim().ifEmpty { level.name }
        val elevation = optional(order, "cotaMm") ?: level.elevationMm
        if (name == level.name && elevation == level.elevationMm) return
        apply(BimLevelCommands.update(document, level.id, name, elevation))
    }

    // --- Muros ---

    private fun wallType(name: String): BimWallType {
        document.wallTypes().firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { return it }
        val template = BimWallCatalog.templates.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: throw IllegalArgumentException("No existe el tipo de muro «$name». Consulta «tipos».")
        val type = BimWallType(
            BimWallTypeId.generate(), BimWallTypeCommands.freeName(document, template.name), template.function,
            template.layers.sumOf { it.thicknessMm }, template.layers
        )
        apply(BimWallTypeCommands.create(document, type))
        return type
    }

    /** Extremo libre, o unido a lo que haya exactamente en ese punto. */
    private fun end(level: BimLevel, at: BimPoint2): BimWallEnd {
        val found = BimWallConnection.detect(document, level.id, at, JOIN_MM) ?: return BimWallEnd.Free(at)
        val hosts = (found as? BimConnectionCandidate.WallAxisIntersection)?.hostWallIds
        return BimWallEnd.Connected(found, hostWallIds = hosts)
    }

    private fun newWall(order: JSONObject) {
        val level = level(order, "nivel")
        val from = point(order, "inicio")
        val to = point(order, "fin")
        val type = order.optString("tipo").trim().takeIf { it.isNotEmpty() }?.let(::wallType)
        val asked = optional(order, "grosorMm")
        require(type == null || asked == null || asked == type.thicknessMm) {
            "El tipo «${type?.name}» mide ${type?.thicknessMm} mm; quita «grosorMm»."
        }
        val thickness = type?.thicknessMm ?: asked ?: 150.0
        val before = document.walls().map { it.id }.toSet()
        // Cada extremo se mira sobre el mismo documento con el que se crea el muro.
        val creation = BimWallConnection.create(
            document, level.id, end(level, from), end(level, to), thickness,
            optional(order, "alturaMm") ?: 2500.0, type?.id
        )
        apply(creation.command)
        record(order, "muro", creation.wallId.value)
        val others = document.walls().map { it.id }.filter { it !in before && it != creation.wallId }
        if (others.isNotEmpty()) {
            notes += "El muro ${creation.wallId.value} dividió o quedó dividido; vuelve a listar los muros."
        }
    }

    private fun changeWall(order: JSONObject) {
        val wall = wall(order)
        if (order.optBoolean("voltear")) apply(BimWallTypeCommands.flip(document, wall.id))
        val length = optional(order, "longitudMm")
        val thickness = optional(order, "grosorMm")
        val height = optional(order, "alturaMm")
        if (length == null && thickness == null && height == null) {
            require(order.optBoolean("voltear")) { "No hay nada que cambiar en el muro." }
            return
        }
        val current = document.wall(wall.id)!!
        apply(
            BimWallEditorCommands.updateProperties(
                document, wall.id, length ?: BimWallRuns.of(document, wall.id).lengthMm,
                thickness ?: current.thicknessMm, height ?: current.heightMm
            )
        )
    }

    // --- Puertas, ventanas y pasos ---

    private fun category(order: JSONObject) = when (text(order, "clase")) {
        "puerta" -> BimOpeningType.DOOR
        "ventana" -> BimOpeningType.WINDOW
        "paso" -> BimOpeningType.PASSAGE
        else -> throw IllegalArgumentException("«clase» debe ser puerta, ventana o paso.")
    }

    /** Tipo del proyecto o del catálogo; el del catálogo entra al usarlo por primera vez. */
    private fun style(name: String, category: BimOpeningType): BimOpeningStyle {
        document.openingStyles().firstOrNull { it.category == category && it.name.equals(name, ignoreCase = true) }
            ?.let { return it }
        val template = BimOpeningCatalog.templates
            .firstOrNull { it.category == category && it.name.equals(name, ignoreCase = true) }
            ?: throw IllegalArgumentException("No existe ese tipo: «$name». Consulta «tipos».")
        val added = template.copy(
            id = BimOpeningStyleId.generate(), name = BimOpeningStyleCommands.freeName(document, template.name)
        )
        apply(BimCommand.PutOpeningStyle(added))
        return added
    }

    /** Muro del nivel cuyo cuerpo contiene [at] y distancia de [at] sobre su eje. */
    private fun host(level: BimLevel, at: BimPoint2): Pair<BimWall, Double> {
        val found = document.walls().filter { it.levelId == level.id }.mapNotNull { wall ->
            val a = document.node(wall.startNodeId)!!.position
            val b = document.node(wall.endNodeId)!!.position
            val length = a.distanceTo(b)
            val station = ((at.xMm - a.xMm) * (b.xMm - a.xMm) + (at.yMm - a.yMm) * (b.yMm - a.yMm)) / length
            val away = abs((b.xMm - a.xMm) * (at.yMm - a.yMm) - (b.yMm - a.yMm) * (at.xMm - a.xMm)) / length
            if (station < 0.0 || station > length || away > wall.thicknessMm / 2.0 + JOIN_MM) null
            else Triple(wall, station, away)
        }.sortedBy { it.third }
        require(found.isNotEmpty()) { "No hay ningún muro en ese «centro»." }
        require(found.size == 1 || found[1].third - found[0].third > JOIN_MM) {
            "Hay varios muros en ese «centro»; indica «muro» y «desdeInicioMm»."
        }
        return found[0].first to found[0].second
    }

    /** Verdadero si [toward] queda a la derecha del sentido inicio-fin del muro. */
    private fun rightSide(wall: BimWall, toward: BimPoint2): Boolean {
        val a = document.node(wall.startNodeId)!!.position
        val b = document.node(wall.endNodeId)!!.position
        return (b.xMm - a.xMm) * (toward.yMm - a.yMm) - (b.yMm - a.yMm) * (toward.xMm - a.xMm) < 0.0
    }

    private fun newOpening(order: JSONObject) {
        val category = category(order)
        val name = order.optString("tipo").trim()
        require(name.isEmpty() || category != BimOpeningType.PASSAGE) { "Un paso no lleva «tipo»." }
        val style = if (name.isEmpty()) null else style(name, category)
        val width = optional(order, "anchoMm") ?: style?.holeWidthMm
        val height = optional(order, "altoMm") ?: style?.holeHeightMm
        require(width != null && height != null) { "Indica «tipo», o bien «anchoMm» y «altoMm»." }
        val sill = optional(order, "alfeizarMm")
            ?: if (category != BimOpeningType.WINDOW) 0.0 else style?.sillMm
        require(sill != null) { "Indica «alfeizarMm» o un «tipo» de ventana." }
        val (wall, offset) = if (order.has("centro")) {
            host(level(order, "nivel"), point(order, "centro")).let { it.first to it.second - width / 2.0 }
        } else wall(order) to number(order, "desdeInicioMm")
        val opening = BimOpening(
            BimOpeningId.generate(), wall.id, category, offset, width, BimSillHeight.Defined(sill), height,
            hingeAtEnd = order.optBoolean("bisagraAlFinal"),
            opensRight = if (order.has("abreHacia")) rightSide(wall, point(order, "abreHacia"))
            else order.optBoolean("abreDerecha"),
            styleId = style?.id
        )
        apply(BimOpeningPlacement.put(document, opening))
        record(order, "hueco", opening.id.value)
    }

    private fun changeOpening(order: JSONObject) {
        val old = opening(order)
        val sill = optional(order, "alfeizarMm")
        val changed = old.copy(
            offsetFromStartMm = optional(order, "desdeInicioMm") ?: old.offsetFromStartMm,
            widthMm = optional(order, "anchoMm") ?: old.widthMm,
            heightMm = optional(order, "altoMm") ?: old.heightMm,
            sillHeightMm = sill?.let { BimSillHeight.Defined(it) } ?: old.sillHeightMm,
            hingeAtEnd = if (order.has("bisagraAlFinal")) order.optBoolean("bisagraAlFinal") else old.hingeAtEnd,
            opensRight = if (order.has("abreHacia")) {
                rightSide(document.wall(old.hostWallId)!!, point(order, "abreHacia"))
            } else if (order.has("abreDerecha")) order.optBoolean("abreDerecha") else old.opensRight
        )
        require(changed != old) { "No hay nada que cambiar en el hueco." }
        apply(BimOpeningPlacement.put(document, changed))
    }

    // --- Recintos ---

    private fun newRoom(order: JSONObject) {
        val level = level(order, "nivel")
        val at = point(order, "punto")
        val projected = (BimPlanProjector.project(document, level.id) as? BimProjectionOutcome.Success)?.projection
        requireNotNull(projected) { "La planta no se puede proyectar." }
        val faces = BimRoomGeometry.faces(
            projected.wallRegions,
            document.draftingItems().filterIsInstance<BimRoomSeparator>().filter { it.levelId == level.id }
        )
        val face = requireNotNull(BimRoomGeometry.faceAt(faces, at)) { "En ese punto no hay una zona cerrada por muros." }
        val room = BimRoomCommands.create(document, level.id, face, order.optString("nombre").trim().ifEmpty { "Recinto" })
            .copy(number = BimTags.nextRoomNumber(document))
        apply(BimCommand.PutSpace(room))
        record(order, "recinto", room.id.value)
    }

    companion object {
        /** Dos puntos a menos de esto son el mismo: es lo que la app ya considera tocarse. */
        private const val JOIN_MM = 0.5
        private const val MAX_ORDERS = 200

        /** Prueba [orders] sobre [document] y devuelve el lote completo, o lanza el primer motivo. */
        fun plan(document: BimDocument, orders: JSONArray): BimLinkPlan {
            require(orders.length() in 1..MAX_ORDERS) { "Envía entre 1 y $MAX_ORDERS órdenes." }
            val draft = BimLinkOrders(document)
            for (index in 0 until orders.length()) {
                val order = orders.optJSONObject(index)
                try {
                    requireNotNull(order) { "No es un objeto." }
                    draft.run(order)
                } catch (failure: Exception) {
                    throw IllegalArgumentException(
                        "Orden ${index + 1} (${order?.optString("op").orEmpty()}): ${failure.message} No se ha cambiado nada."
                    )
                }
            }
            require(draft.commands.isNotEmpty()) { "Las órdenes no cambian nada." }
            val batch = BimCommand.Batch(draft.commands)
            // El lote entero debe valer de una vez, que es como se aplica y se deshace.
            BimCommandProcessor.execute(document, batch)
            return BimLinkPlan(batch, draft.created, draft.notes.toList())
        }
    }
}
