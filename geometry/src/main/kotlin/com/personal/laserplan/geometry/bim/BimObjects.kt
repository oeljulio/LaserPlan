package com.personal.laserplan.geometry.bim

import kotlin.math.cos
import kotlin.math.sin

/** Familia a la que pertenece un objeto; ordena la biblioteca. */
enum class BimObjectCategory(val label: String) {
    BATHROOM("Baño"), KITCHEN("Cocina"), FURNITURE("Muebles"), OTHER("Otros")
}

/** Dónde se coloca: suelto en el suelo o con la trasera contra un muro. */
enum class BimObjectMount(val label: String) { FLOOR("Exento"), WALL("Contra muro") }

/** Forma de una pieza. El cilindro es vertical y su planta, la elipse que cabe en la pieza. */
enum class BimPartShape(val label: String) { BOX("Caja"), CYLINDER("Cilindro") }

/** Acabado de una pieza. Decide su color. */
enum class BimPartFinish(val label: String, val rgb: Int) {
    WHITE("Blanco", 0xEDEDE8), CERAMIC("Porcelana", 0xF7F7F4), WOOD("Madera", 0xB58A5C),
    DARK("Oscuro", 0x45484D), METAL("Metal", 0xA9AFB5), FABRIC("Tela", 0x7E93A8),
    GLASS("Vidrio", 0xA8CFE0), WATER("Seno o hueco", 0xC9D6DE)
}

/** A qué se sujeta una pieza en una dirección cuando cambian las medidas del objeto. */
enum class BimAnchor {
    /** Al principio (izquierda, trasera o suelo): distancia y tamaño. */
    START,
    /** Al centro: desplazamiento y tamaño. */
    CENTER,
    /** Al final (derecha, frente o arriba): distancia y tamaño. */
    END,
    /** A los dos extremos, y se estira: margen inicial y margen final. */
    STRETCH
}

/** Posición y tamaño de una pieza en una dirección, sin fórmulas. */
data class BimSpan(val anchor: BimAnchor, val a: Double, val b: Double) {
    /** Principio y final dentro de un objeto que mide [total] en esta dirección. */
    fun range(total: Double): Pair<Double, Double> = when (anchor) {
        BimAnchor.START -> a to a + b
        BimAnchor.CENTER -> (total - b) / 2.0 + a to (total + b) / 2.0 + a
        BimAnchor.END -> total - a - b to total - a
        BimAnchor.STRETCH -> a to total - b
    }
}

/**
 * Pieza de un objeto. [x] va de izquierda a derecha, [y] de la trasera al frente y [z] del
 * suelo del objeto hacia arriba.
 */
data class BimObjectPart(
    val name: String,
    val shape: BimPartShape,
    val x: BimSpan,
    val y: BimSpan,
    val z: BimSpan,
    val finish: BimPartFinish
)

/** Medidas guardadas con nombre, como «Mesa 160». */
data class BimObjectType(val name: String, val widthMm: Double, val depthMm: Double, val heightMm: Double)

/** Objeto paramétrico: medidas, piezas ancladas y tipos. Datos, sin código. */
data class BimObjectDefinition(
    val id: String,
    val name: String,
    val category: BimObjectCategory,
    val mount: BimObjectMount,
    val widthMm: Double,
    val depthMm: Double,
    val heightMm: Double,
    /** Altura de su base sobre el suelo al colocarlo. */
    val elevationMm: Double,
    val parts: List<BimObjectPart>,
    val types: List<BimObjectType> = emptyList()
)

/** Un objeto colocado. Lleva su definición, así el proyecto se abre sin nada más. */
data class BimObject(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    /** Centro en planta. */
    override val location: BimPoint2,
    val rotationDeg: Double,
    val definition: BimObjectDefinition,
    val widthMm: Double,
    val depthMm: Double,
    val heightMm: Double,
    val elevationMm: Double
) : BimBuildingElement

/** Volumen de una pieza ya resuelto en planta y altura, sobre el suelo de su nivel. */
data class BimObjectSolid(
    val ring: List<BimPoint2>,
    val bottomMm: Double,
    val topMm: Double,
    val finish: BimPartFinish,
    val part: String
)

/** Cálculo de las piezas de un objeto. */
object BimObjects {
    const val MIN_MM = 10.0
    const val MAX_MM = 20000.0
    const val MAX_PARTS = 60
    private const val SIDES = 32
    private const val SNAP_MM = 150.0

    /** Motivo por el que [definition] no vale; nulo si vale con las medidas dadas. */
    fun problem(
        definition: BimObjectDefinition, widthMm: Double = definition.widthMm,
        depthMm: Double = definition.depthMm, heightMm: Double = definition.heightMm
    ): String? {
        if (definition.id.isBlank() || definition.name.isBlank()) return "El objeto necesita nombre."
        if (definition.parts.isEmpty()) return "El objeto necesita al menos una pieza."
        if (definition.parts.size > MAX_PARTS) return "El objeto admite hasta $MAX_PARTS piezas."
        if (listOf(widthMm, depthMm, heightMm).any { !it.isFinite() || it !in MIN_MM..MAX_MM }) {
            return "Las medidas van de 10 a 20000 mm."
        }
        if (!definition.elevationMm.isFinite() || definition.elevationMm !in -MAX_MM..MAX_MM) {
            return "La altura sobre el suelo no vale."
        }
        if (definition.types.map { it.name }.toSet().size != definition.types.size ||
            definition.types.any { it.name.isBlank() }
        ) return "Cada tipo necesita un nombre distinto."
        for (part in definition.parts) {
            val sizes = listOf(part.x to widthMm, part.y to depthMm, part.z to heightMm)
            for ((span, total) in sizes) {
                val (from, to) = span.range(total)
                if (!from.isFinite() || !to.isFinite() || to - from < 1.0) {
                    return "La pieza «" + part.name + "» no cabe con esas medidas."
                }
            }
        }
        return null
    }

    /** Contorno de [part] en las coordenadas del objeto: origen en su esquina trasera izquierda. */
    fun footprint(part: BimObjectPart, widthMm: Double, depthMm: Double): List<BimPoint2> {
        val (x0, x1) = part.x.range(widthMm)
        val (y0, y1) = part.y.range(depthMm)
        if (part.shape == BimPartShape.BOX) {
            return listOf(BimPoint2(x0, y0), BimPoint2(x1, y0), BimPoint2(x1, y1), BimPoint2(x0, y1))
        }
        val cx = (x0 + x1) / 2.0
        val cy = (y0 + y1) / 2.0
        return (0 until SIDES).map {
            val angle = it * 2.0 * Math.PI / SIDES
            BimPoint2(cx + cos(angle) * (x1 - x0) / 2.0, cy + sin(angle) * (y1 - y0) / 2.0)
        }
    }

    /**
     * Lleva un punto del objeto a la planta. Antes de girar, la trasera queda hacia +y y el
     * frente hacia -y.
     */
    fun world(element: BimObject, local: BimPoint2): BimPoint2 {
        val turn = Math.toRadians(element.rotationDeg)
        val dx = local.xMm - element.widthMm / 2.0
        // En la planta del modelo el frente mira a -y, para que la izquierda sea la de quien lo mira.
        val dy = element.depthMm / 2.0 - local.yMm
        return BimPoint2(
            element.location.xMm + dx * cos(turn) - dy * sin(turn),
            element.location.yMm + dx * sin(turn) + dy * cos(turn)
        )
    }

    fun solids(element: BimObject): List<BimObjectSolid> = element.definition.parts.map { part ->
        val (z0, z1) = part.z.range(element.heightMm)
        BimObjectSolid(
            // Al pasar al modelo el contorno se refleja: se invierte para seguir en antihorario.
            footprint(part, element.widthMm, element.depthMm).map { world(element, it) }.asReversed(),
            element.elevationMm + z0, element.elevationMm + z1, part.finish, part.name
        )
    }

    /** Rectángulo que ocupa en planta. */
    fun outline(element: BimObject): List<BimPoint2> = listOf(
        BimPoint2(0.0, 0.0), BimPoint2(element.widthMm, 0.0),
        BimPoint2(element.widthMm, element.depthMm), BimPoint2(0.0, element.depthMm)
    ).map { world(element, it) }.asReversed()

    /**
     * Apoya un objeto de pared en la cara del muro más cercano: lo gira de espaldas a él y,
     * si queda cerca, lo arrima al lado de otro objeto o al rincón. El resto no cambia.
     */
    fun seated(document: BimDocument, element: BimObject, reachMm: Double): BimObject {
        if (element.definition.mount != BimObjectMount.WALL) return element
        val nodes = document.nodes().associateBy { it.id }
        class Side(val wall: BimWall, val a: BimPoint2, val ux: Double, val uy: Double, val length: Double)
        val sides = document.walls().filter { it.levelId == element.levelId }.mapNotNull { wall ->
            val a = nodes[wall.startNodeId]?.position ?: return@mapNotNull null
            val b = nodes[wall.endNodeId]?.position ?: return@mapNotNull null
            val length = a.distanceTo(b)
            if (length < 1.0) null else Side(wall, a, (b.xMm - a.xMm) / length, (b.yMm - a.yMm) / length, length)
        }
        val at = element.location
        fun station(s: Side, p: BimPoint2) = (p.xMm - s.a.xMm) * s.ux + (p.yMm - s.a.yMm) * s.uy
        fun offset(s: Side, p: BimPoint2) = (p.yMm - s.a.yMm) * s.ux - (p.xMm - s.a.xMm) * s.uy
        // Distancia de la trasera del objeto a la cara, medida desde su centro.
        fun gap(s: Side) = kotlin.math.abs(offset(s, at)) - s.wall.thicknessMm / 2.0 - element.depthMm / 2.0
        val side = sides.filter { s ->
            station(s, at) in -element.widthMm / 2.0..s.length + element.widthMm / 2.0 && gap(s) <= reachMm &&
                kotlin.math.abs(offset(s, at)) > 1.0
        }.minByOrNull { kotlin.math.abs(gap(it)) } ?: return element
        val sign = if (offset(side, at) > 0) 1.0 else -1.0
        // Normal que sale de la cara del muro hacia el lado donde está el objeto.
        val nx = -side.uy * sign
        val ny = side.ux * sign
        val rotation = (Math.toDegrees(kotlin.math.atan2(nx, -ny)) + 360.0) % 360.0
        val half = element.widthMm / 2.0
        var along = station(side, at)
        // Lados a los que arrimarse: rincones y objetos apoyados en la misma cara.
        val stops = ArrayList<Double>()
        sides.filter { it !== side }.forEach { other ->
            val cross = kotlin.math.abs(side.ux * other.uy - side.uy * other.ux)
            if (cross < 0.5) return@forEach
            val ends = listOf(station(other, side.a), station(other, BimPoint2(
                side.a.xMm + side.ux * side.length, side.a.yMm + side.uy * side.length
            )))
            if (ends.none { it in -other.wall.thicknessMm..other.length + other.wall.thicknessMm }) return@forEach
            // Punto del eje propio donde lo cruza el eje del otro muro.
            val denominator = side.ux * other.uy - side.uy * other.ux
            val meet = ((other.a.xMm - side.a.xMm) * other.uy - (other.a.yMm - side.a.yMm) * other.ux) / denominator
            val reach = other.wall.thicknessMm / 2.0 / cross
            stops += meet - reach - half
            stops += meet + reach + half
        }
        document.elements().filterIsInstance<BimObject>()
            .filter { it.id != element.id && it.levelId == element.levelId && it.definition.mount == BimObjectMount.WALL }
            .forEach { other ->
                val turn = kotlin.math.abs(((other.rotationDeg - rotation) % 360.0 + 540.0) % 360.0 - 180.0)
                val back = offset(side, other.location) * sign - other.depthMm / 2.0 - side.wall.thicknessMm / 2.0
                val overlapsHeight = other.elevationMm < element.elevationMm + element.heightMm &&
                    element.elevationMm < other.elevationMm + other.heightMm
                if (turn < 1.0 && kotlin.math.abs(back) < 5.0 && overlapsHeight) {
                    val centre = station(side, other.location)
                    stops += centre - other.widthMm / 2.0 - half
                    stops += centre + other.widthMm / 2.0 + half
                }
            }
        stops.filter { kotlin.math.abs(it - along) <= SNAP_MM }.minByOrNull { kotlin.math.abs(it - along) }
            ?.let { along = it }
        val out = side.wall.thicknessMm / 2.0 + element.depthMm / 2.0
        return element.copy(
            location = BimPoint2(
                side.a.xMm + side.ux * along + nx * out, side.a.yMm + side.uy * along + ny * out
            ),
            rotationDeg = rotation
        )
    }

    /** Un objeto nuevo de [definition] con sus medidas de partida. */
    fun create(
        document: BimDocument, definition: BimObjectDefinition, levelId: BimLevelId, at: BimPoint2,
        rotationDeg: Double
    ): BimObject {
        val used = document.elements().mapTo(HashSet()) { it.name }
        val name = generateSequence(1) { it + 1 }.map { definition.name + " " + it }.first { it !in used }
        return BimObject(
            BimBuildingId.generate(), name, levelId, at, rotationDeg, definition,
            definition.widthMm, definition.depthMm, definition.heightMm, definition.elevationMm
        )
    }

    /**
     * Coloca [element], guardando su definición en el proyecto si aún no está. Si el proyecto
     * ya tiene una con ese identificador, manda la del proyecto.
     */
    fun place(document: BimDocument, element: BimObject): BimCommand {
        val stored = document.objectDefinition(element.definition.id)
        return if (stored == null) BimCommand.Batch(listOf(
            BimCommand.PutObjectDefinition(element.definition), BimCommand.PutElement(element)
        )) else BimCommand.PutElement(element.copy(definition = stored))
    }

    /**
     * Guarda [definition] y cambia todas sus copias colocadas. Cada copia conserva sus medidas
     * si las había cambiado y toma las nuevas si seguía con las de partida.
     */
    fun redefine(document: BimDocument, definition: BimObjectDefinition): BimCommand {
        val old = document.objectDefinition(definition.id)
        fun kept(current: Double, was: Double?, now: Double) = if (current == was) now else current
        val placed = document.elements().filterIsInstance<BimObject>()
            .filter { it.definition.id == definition.id }
            .map {
                BimCommand.PutElement(it.copy(
                    definition = definition,
                    widthMm = kept(it.widthMm, old?.widthMm, definition.widthMm),
                    depthMm = kept(it.depthMm, old?.depthMm, definition.depthMm),
                    heightMm = kept(it.heightMm, old?.heightMm, definition.heightMm),
                    elevationMm = kept(it.elevationMm, old?.elevationMm, definition.elevationMm)
                ))
            }
        return BimCommand.Batch(listOf(BimCommand.PutObjectDefinition(definition)) + placed)
    }

    /** Identificador para una definición nueva del usuario. */
    fun newId(): String = "obj:" + java.util.UUID.randomUUID()
}
