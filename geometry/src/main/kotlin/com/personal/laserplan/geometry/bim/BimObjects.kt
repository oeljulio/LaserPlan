package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Familia a la que pertenece un objeto; ordena la biblioteca. */
enum class BimObjectCategory(val label: String) {
    BATHROOM("Baño"), KITCHEN("Cocina"), FURNITURE("Muebles"), OTHER("Otros")
}

/** Dónde se coloca: suelto en el suelo o con la trasera contra un muro. */
enum class BimObjectMount(val label: String) { FLOOR("Exento"), WALL("Contra muro") }

/**
 * Forma de una pieza. [axis] es la dirección en la que se extruye su contorno: 0 a lo
 * ancho, 1 a lo fondo y 2 en altura.
 */
enum class BimPartShape(val label: String, val axis: Int, val round: Boolean = false, val free: Boolean = false) {
    BOX("Caja", 2),
    CYLINDER("Cilindro de pie", 2, round = true),
    CYLINDER_X("Cilindro a lo ancho", 0, round = true),
    CYLINDER_Y("Cilindro a lo fondo", 1, round = true),
    PROFILE("Contorno en planta", 2, free = true),
    PROFILE_FRONT("Contorno de frente", 1, free = true),
    PROFILE_SIDE("Contorno de lado", 0, free = true)
}

/** Punto de un contorno libre, de 0 a 1 dentro de la pieza; en los curvos la línea no quiebra. */
data class BimProfilePoint(val u: Double, val v: Double, val smooth: Boolean = false)

/** Medida propia del objeto, para usarla en las fórmulas. */
data class BimParameter(val name: String, val valueMm: Double)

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

/**
 * Posición y tamaño de una pieza en una dirección. Cada número puede venir de una fórmula
 * con las medidas del objeto; entonces la fórmula manda sobre el número.
 */
data class BimSpan(
    val anchor: BimAnchor, val a: Double, val b: Double,
    val aFormula: String? = null, val bFormula: String? = null
) {
    /** Principio y final dentro de un objeto que mide [total] en esta dirección. */
    fun range(total: Double): Pair<Double, Double> = when (anchor) {
        BimAnchor.START -> a to a + b
        BimAnchor.CENTER -> (total - b) / 2.0 + a to (total + b) / 2.0 + a
        BimAnchor.END -> total - a - b to total - a
        BimAnchor.STRETCH -> a to total - b
    }

    /** El mismo tramo con las fórmulas ya calculadas. */
    fun resolved(names: Map<String, Double>): BimSpan = if (aFormula == null && bFormula == null) this else BimSpan(
        anchor, aFormula?.let { BimFormula.evaluate(it, names) } ?: a, bFormula?.let { BimFormula.evaluate(it, names) } ?: b
    )
}

/**
 * Pieza de un objeto. [x] va de izquierda a derecha, [y] de la trasera al frente y [z] del
 * suelo del objeto hacia arriba. Un hueco ([void]) vacía las piezas que van antes que él.
 */
data class BimObjectPart(
    val name: String,
    val shape: BimPartShape,
    val x: BimSpan,
    val y: BimSpan,
    val z: BimSpan,
    val finish: BimPartFinish,
    val void: Boolean = false,
    /** Puntos del contorno libre; vacío en cajas y cilindros. */
    val profile: List<BimProfilePoint> = emptyList()
)

/** Medidas guardadas con nombre, como «Mesa 160». */
data class BimObjectType(
    val name: String, val widthMm: Double, val depthMm: Double, val heightMm: Double,
    val values: Map<String, Double> = emptyMap()
)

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
    val types: List<BimObjectType> = emptyList(),
    val parameters: List<BimParameter> = emptyList()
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
    val elevationMm: Double,
    /** Medidas propias que en este objeto se apartan de las de su definición. */
    val values: Map<String, Double> = emptyMap()
) : BimBuildingElement

/** Cálculo de las piezas de un objeto. */
object BimObjects {
    const val MIN_MM = 10.0
    const val MAX_MM = 20000.0
    const val MAX_PARTS = 60
    const val MAX_POINTS = 40
    const val MAX_PARAMETERS = 12
    private val RESERVED = setOf("ancho", "fondo", "alto", "min", "max")
    private const val SNAP_MM = 150.0

    /** Motivo por el que [definition] no vale; nulo si vale con las medidas dadas. */
    fun problem(
        definition: BimObjectDefinition, widthMm: Double = definition.widthMm,
        depthMm: Double = definition.depthMm, heightMm: Double = definition.heightMm,
        values: Map<String, Double> = emptyMap()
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
        val names = definition.parameters.map { it.name.lowercase() }
        if (definition.parameters.size > MAX_PARAMETERS || names.toSet().size != names.size ||
            definition.parameters.any { parameter ->
                !parameter.valueMm.isFinite() || parameter.name.lowercase() in RESERVED ||
                    parameter.name.firstOrNull()?.isLetter() != true ||
                    !parameter.name.all { it.isLetterOrDigit() || it == '_' }
            }
        ) return "Cada medida propia necesita un nombre distinto, sin espacios."
        if (definition.parts.all { it.void }) return "Con solo huecos no queda nada."
        for (part in definition.parts) {
            if (part.shape.free && (part.profile.size !in 3..MAX_POINTS ||
                    part.profile.any { it.u !in 0.0..1.0 || it.v !in 0.0..1.0 } ||
                    !simple(BimPartVolumes.curve(part.profile)))
            ) return "El contorno de «" + part.name + "» se cruza consigo mismo o no vale."
        }
        val parts = try {
            resolved(definition, widthMm, depthMm, heightMm, values)
        } catch (error: BimModelException) {
            return error.message
        }
        for (part in parts) {
            val sizes = listOf(part.x to widthMm, part.y to depthMm, part.z to heightMm)
            for ((span, total) in sizes) {
                val (from, to) = span.range(total)
                if (!from.isFinite() || !to.isFinite() || to - from < 1.0 || abs(from) > MAX_MM || abs(to) > MAX_MM) {
                    return "La pieza «" + part.name + "» no cabe con esas medidas."
                }
            }
        }
        return null
    }

    /** Si el contorno encierra área y sus lados no se cruzan. */
    private fun simple(ring: List<Pair<Double, Double>>): Boolean {
        val n = ring.size
        fun side(a: Pair<Double, Double>, b: Pair<Double, Double>, c: Pair<Double, Double>) =
            (b.first - a.first) * (c.second - a.second) - (b.second - a.second) * (c.first - a.first)
        for (i in 0 until n) for (j in i + 2 until n) {
            if (i == 0 && j == n - 1) continue
            val a = ring[i]
            val b = ring[i + 1]
            val c = ring[j]
            val d = ring[(j + 1) % n]
            if (side(a, b, c) * side(a, b, d) < -1e-12 && side(c, d, a) * side(c, d, b) < -1e-12) return false
        }
        val area = ring.indices.sumOf {
            ring[it].first * ring[(it + 1) % n].second - ring[(it + 1) % n].first * ring[it].second
        }
        return abs(area) > 1e-4
    }

    /** El contorno libre con sus curvas, para dibujarlo mientras se edita. */
    fun outlinePreview(points: List<BimProfilePoint>): List<BimPoint2> =
        BimPartVolumes.curve(points).map { BimPoint2(it.first, it.second) }

    /** Las medidas que pueden nombrarse en las fórmulas. */
    fun names(
        definition: BimObjectDefinition, widthMm: Double, depthMm: Double, heightMm: Double,
        values: Map<String, Double>
    ): Map<String, Double> =
        definition.parameters.associate { it.name.lowercase() to (values[it.name] ?: it.valueMm) } +
            mapOf("ancho" to widthMm, "fondo" to depthMm, "alto" to heightMm)

    /** Las piezas con sus fórmulas calculadas. */
    fun resolved(
        definition: BimObjectDefinition, widthMm: Double, depthMm: Double, heightMm: Double,
        values: Map<String, Double> = emptyMap()
    ): List<BimObjectPart> {
        val names = names(definition, widthMm, depthMm, heightMm, values)
        return definition.parts.map {
            it.copy(x = it.x.resolved(names), y = it.y.resolved(names), z = it.z.resolved(names))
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

    /**
     * Las piezas de un objeto en sus propias coordenadas, con los huecos quitados. Los huecos
     * no salen: solo vacían lo que va antes que ellos.
     */
    fun localSolids(
        definition: BimObjectDefinition, widthMm: Double, depthMm: Double, heightMm: Double,
        values: Map<String, Double> = emptyMap()
    ): List<BimObjectSolid> {
        val parts = resolved(definition, widthMm, depthMm, heightMm, values)
        val volumes = parts.map { BimPartVolumes.volume(it, widthMm, depthMm, heightMm) }
        fun point(v: BimPartVolumes.Vec) = BimPoint3(v.x, v.y, v.z)
        return parts.indices.filter { !parts[it].void }.map { index ->
            val holes = volumes.filterIndexed { other, _ -> other > index && parts[other].void }
            val (faces, edges) = BimPartVolumes.cut(volumes[index], holes)
            val triangles = ArrayList<BimPoint3>()
            faces.forEach { face ->
                for (i in 1 until face.points.size - 1) {
                    triangles += point(face.points[0])
                    triangles += point(face.points[i])
                    triangles += point(face.points[i + 1])
                }
            }
            BimObjectSolid(
                triangles, edges.flatMap { listOf(point(it.first), point(it.second)) }, parts[index].finish,
                parts[index].name, index
            )
        }
    }

    /** Las piezas en planta y altura sobre el suelo de su nivel. */
    fun solids(element: BimObject): List<BimObjectSolid> {
        fun placed(p: BimPoint3): BimPoint3 {
            val at = world(element, BimPoint2(p.xMm, p.yMm))
            return BimPoint3(at.xMm, at.yMm, p.zMm + element.elevationMm)
        }
        return localSolids(
            element.definition, element.widthMm, element.depthMm, element.heightMm, element.values
        ).map { solid ->
            // Al pasar al modelo se refleja: se invierte cada triángulo para que mire afuera.
            solid.copy(
                triangles = solid.triangles.chunked(3).flatMap { (a, b, c) -> listOf(placed(a), placed(c), placed(b)) },
                edges = solid.edges.map(::placed)
            )
        }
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
                    elevationMm = kept(it.elevationMm, old?.elevationMm, definition.elevationMm),
                    values = it.values.filterKeys { name -> definition.parameters.any { p -> p.name == name } }
                ))
            }
        return BimCommand.Batch(listOf(BimCommand.PutObjectDefinition(definition)) + placed)
    }

    /** Identificador para una definición nueva del usuario. */
    fun newId(): String = "obj:" + java.util.UUID.randomUUID()
}
