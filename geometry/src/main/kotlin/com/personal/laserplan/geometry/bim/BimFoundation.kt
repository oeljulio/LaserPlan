package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cimentación superficial de una planta. Las medidas son un predimensionado
 * declarado por el usuario, sin cálculo geotécnico ni estructural. La cota de la
 * planta es la cara superior de la solera.
 */
data class BimFoundation(
    val footingSideMm: Double = 1000.0,
    val footingDepthMm: Double = 500.0,
    val beamWidthMm: Double = 400.0,
    val beamHeightMm: Double = 400.0,
    val slabMm: Double = 150.0,
    val gravelMm: Double = 200.0,
    /** Zapatas distintas de la general, que es la Z1. */
    val types: List<BimFootingType> = emptyList(),
    /**
     * Cara superior de las zapatas, en mm por debajo de la cota de la planta.
     * Nulo: cuelgan justo bajo la solera.
     */
    val footingTopMm: Double? = null,
    /** Riostras deducidas bajo muros y entre pilares alineados; si no, solo las de [ties]. */
    val automaticBeams: Boolean = true,
    /** Zapatas colocadas a mano; sus pilares no reciben la zapata cuadrada automática. */
    val pads: List<BimPad> = emptyList(),
    /** Riostras y centradoras declaradas entre dos pilares. */
    val ties: List<BimTieBeam> = emptyList(),
    /** Capa de regularización bajo zapatas y riostras; 0 sin ella (CTE DB SE-C pide 10 cm). */
    val blindingMm: Double = 0.0,
    /** Zapatas corridas bajo muros. */
    val strips: List<BimStripFooting> = emptyList(),
    /** Forjado sanitario en lugar de la solera a nivel de planta; nulo sin él. */
    val sanitary: BimSanitaryFloor? = null
) {
    /** De la cota de la planta a la cara inferior de la solera. */
    val underMm: Double get() = (sanitary?.depthMm ?: 0.0) + slabMm

    /** Zapata a mano que sostiene [column]; nulo si usa la automática. */
    fun padOf(column: BimBuildingId): BimPad? = pads.firstOrNull { column in it.columns }

    /**
     * Cimentación sin referencias a [columns]. Una zapata cuyo primer pilar (el que
     * fija su posición) desaparece se quita entera: no se mueve a otro sitio.
     */
    fun without(columns: Set<BimBuildingId>): BimFoundation = copy(
        pads = pads.filter { it.columns.first() !in columns }
            .map { it.copy(columns = it.columns.filter { id -> id !in columns }) },
        ties = ties.filter { it.from !in columns && it.to !in columns }
    )

    /** Zapata del tipo [name]; si no existe, la general. */
    fun footing(name: String?): BimFootingType =
        types.firstOrNull { it.name == name } ?: BimFootingType(GENERAL_FOOTING, footingSideMm, footingDepthMm)

    init {
        require(types.map { it.name }.toSet().size == types.size && types.none { it.name == GENERAL_FOOTING }) {
            "Hay tipos de zapata con el mismo nombre."
        }
        require(listOf(footingSideMm, footingDepthMm, beamWidthMm, beamHeightMm, slabMm)
            .all { it.isFinite() && it >= 50.0 }) { "Las medidas de la cimentación deben ser de 50 mm o más." }
        require(gravelMm.isFinite() && gravelMm >= 0.0) { "El encachado no puede ser negativo." }
        require(blindingMm.isFinite() && blindingMm >= 0.0) { "El hormigón de limpieza no puede ser negativo." }
        require(strips.map { it.name }.toSet().size == strips.size && strips.map { it.wallId }.toSet().size == strips.size) {
            "Hay zapatas corridas repetidas."
        }
        require(footingTopMm == null || footingTopMm.isFinite() && footingTopMm >= underMm) {
            "La cara superior de las zapatas no puede quedar por encima de la cara inferior de la solera."
        }
        val supported = pads.flatMap { it.columns }
        require(supported.size == supported.toSet().size) { "Un pilar no puede apoyar en dos zapatas." }
        require(pads.map { it.name }.toSet().size == pads.size && ties.map { it.name }.toSet().size == ties.size) {
            "Hay zapatas o riostras con el mismo nombre."
        }
    }
}

/**
 * Zapata rectangular colocada a mano, aislada o combinada.
 *
 * @property columns pilares que apoyan; el primero fija la posición.
 * @property widthMm medida en X antes de girar; [lengthMm] en Y.
 * @property offsetXMm desplazamiento del centro respecto al primer pilar, en ejes del plano.
 */
data class BimPad(
    val name: String,
    val columns: List<BimBuildingId>,
    val widthMm: Double,
    val lengthMm: Double,
    val depthMm: Double,
    val offsetXMm: Double = 0.0,
    val offsetYMm: Double = 0.0,
    val rotationDeg: Double = 0.0
) {
    init {
        require(name.isNotBlank()) { "La zapata necesita nombre." }
        require(columns.isNotEmpty()) { "La zapata " + name + " necesita al menos un pilar." }
        require(listOf(widthMm, lengthMm, depthMm).all { it.isFinite() && it >= 50.0 }) {
            "Las medidas de la zapata deben ser de 50 mm o más."
        }
        require(listOf(offsetXMm, offsetYMm, rotationDeg).all { it.isFinite() }) { "Posición de zapata no válida." }
    }

    /** Contorno antihorario en planta, con el primer pilar en [anchor]. */
    fun ring(anchor: BimPoint2): List<BimPoint2> {
        val a = Math.toRadians(rotationDeg)
        val x = widthMm / 2.0
        val y = lengthMm / 2.0
        return listOf(-x to -y, x to -y, x to y, -x to y).map { (u, v) ->
            BimPoint2(
                anchor.xMm + offsetXMm + u * cos(a) - v * sin(a),
                anchor.yMm + offsetYMm + u * sin(a) + v * cos(a)
            )
        }
    }
}

/**
 * Zapata corrida bajo un muro: lo sigue si se mueve y llega hasta su cara exterior en
 * los extremos.
 *
 * @property topMm cara superior en mm por debajo de la planta; el muro arranca ahí si su base coincide.
 * @property offsetMm desvío respecto al eje del muro, positivo a la izquierda yendo de su inicio a su
 * final; sirve para no invadir la parcela vecina.
 */
data class BimStripFooting(
    val name: String,
    val wallId: BimWallId,
    val widthMm: Double,
    val depthMm: Double,
    val topMm: Double,
    val offsetMm: Double = 0.0
) {
    init {
        require(name.isNotBlank()) { "La zapata corrida necesita nombre." }
        require(listOf(widthMm, depthMm).all { it.isFinite() && it >= 50.0 }) {
            "Las medidas de la zapata corrida deben ser de 50 mm o más."
        }
        require(topMm.isFinite() && topMm >= 0.0 && offsetMm.isFinite()) { "Posición de zapata corrida no válida." }
    }

    /** Contorno antihorario en planta; nulo si su muro ya no existe. */
    fun ring(document: BimDocument): List<BimPoint2>? {
        val wall = document.wall(wallId) ?: return null
        val a = document.node(wall.startNodeId)?.position ?: return null
        val b = document.node(wall.endNodeId)?.position ?: return null
        val length = a.distanceTo(b)
        if (length < 1.0) return null
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        val reach = wall.thicknessMm / 2.0
        fun at(station: Double, side: Double) =
            BimPoint2(a.xMm + ux * station - uy * side, a.yMm + uy * station + ux * side)
        val low = offsetMm - widthMm / 2.0
        val high = offsetMm + widthMm / 2.0
        return listOf(at(-reach, low), at(length + reach, low), at(length + reach, high), at(-reach, high))
    }
}

/**
 * Viga de cimentación entre los ejes de dos pilares.
 *
 * @property topMm cara superior en mm por debajo de la planta; nulo la iguala a la de las zapatas.
 * @property offsetMm desvío lateral del eje respecto a la línea entre pilares, positivo hacia la
 * izquierda yendo de [from] a [to]; sirve para enrasarla con la medianera.
 */
data class BimTieBeam(
    val name: String,
    val from: BimBuildingId,
    val to: BimBuildingId,
    val widthMm: Double,
    val depthMm: Double,
    val topMm: Double? = null,
    val offsetMm: Double = 0.0
) {
    init {
        require(offsetMm.isFinite()) { "El desvío de la riostra no es válido." }
        require(name.isNotBlank()) { "La riostra necesita nombre." }
        require(from != to) { "La riostra " + name + " debe unir dos pilares distintos." }
        require(listOf(widthMm, depthMm).all { it.isFinite() && it >= 50.0 }) {
            "Las medidas de la riostra deben ser de 50 mm o más."
        }
        require(topMm == null || topMm.isFinite() && topMm >= 0.0) { "La cota de la riostra no es válida." }
    }
}

const val GENERAL_FOOTING = "Z1"

/** Zapata cuadrada con medidas declaradas por el usuario. */
data class BimFootingType(val name: String, val sideMm: Double, val depthMm: Double) {
    init {
        require(name.isNotBlank()) { "El tipo de zapata necesita nombre." }
        require(listOf(sideMm, depthMm).all { it.isFinite() && it >= 50.0 }) {
            "Las medidas de la zapata deben ser de 50 mm o más."
        }
    }
}

/** Qué es cada volumen de la cimentación. */
enum class BimFoundationPart(val label: String) {
    FOOTING("Zapata"), BEAM("Riostra"), SLAB("Solera"), GRAVEL("Encachado"), BLINDING("Hormigón de limpieza"),
    CHAMBER_WALL("Muro de la cámara"), PALOMERO("Tabique palomero"), STRAP("Correa"), BOARD("Rasillón"),
    DECK("Losa sanitaria"), FINISH("Suelo sobre la losa"), VENT("Rejilla de ventilación"),
    STAIR_SUPPORT("Apoyo de escalera")
}

/** Identidad de las mallas derivadas de la cimentación, para poder tocarlas. */
object BimFoundationIds {
    private const val PREFIX = "foundation|"

    /** Marca la clave de una riostra declarada. */
    const val TIE_KEY = "tie:"

    /** Marca la clave de una zapata corrida. */
    const val STRIP_KEY = "strip:"

    fun of(level: BimLevelId, part: BimFoundationPart, key: String): String = "$PREFIX${level.value}|$part|$key"

    /** Pilar de la zapata [id]; nulo si no es una zapata. */
    fun column(id: String): BimBuildingId? =
        if (parse(id)?.second != BimFoundationPart.FOOTING || id.substringAfterLast('|').startsWith(STRIP_KEY)) null
        else BimBuildingId(id.substringAfterLast('|'))

    /** Planta y pieza de [id]; nulo si no es de una cimentación. */
    fun parse(id: String): Pair<BimLevelId, BimFoundationPart>? {
        if (!id.startsWith(PREFIX)) return null
        val fields = id.removePrefix(PREFIX).split('|')
        if (fields.size != 3) return null
        val part = BimFoundationPart.values().firstOrNull { it.name == fields[1] } ?: return null
        return BimLevelId(fields[0]) to part
    }

    /** Nombre y medidas de la pieza tocada; nulo si ya no hay cimentación. */
    fun describe(document: BimDocument, id: String): String? {
        val (levelId, part) = parse(id) ?: return null
        val data = document.level(levelId)?.foundation ?: return null
        fun mm(value: Double) = value.toString().removeSuffix(".0")
        val key = id.substringAfterLast('|')
        val pad = if (part == BimFoundationPart.FOOTING) column(id)?.let(data::padOf) else null
        if (part == BimFoundationPart.FOOTING && key.startsWith(STRIP_KEY)) {
            val strip = data.strips.firstOrNull { it.name == key.removePrefix(STRIP_KEY) } ?: return null
            return "Zapata corrida · " + strip.name + " · " + mm(strip.widthMm) + " × " + mm(strip.depthMm)
        }
        if (pad != null) {
            return part.label + " · " + pad.name + " · " + mm(pad.widthMm) + " × " + mm(pad.lengthMm) +
                " × " + mm(pad.depthMm)
        }
        if (part == BimFoundationPart.BEAM && key.startsWith(TIE_KEY)) {
            val tie = data.ties.firstOrNull { it.name == key.removePrefix(TIE_KEY) } ?: return null
            return part.label + " · " + tie.name + " · " + mm(tie.widthMm) + " × " + mm(tie.depthMm)
        }
        return part.label + " · " + when (part) {
            BimFoundationPart.FOOTING -> {
                val footing = data.footing((column(id)?.let(document::element) as? BimColumn)?.footing)
                "${footing.name} · ${mm(footing.sideMm)} × ${mm(footing.sideMm)} × ${mm(footing.depthMm)}"
            }
            BimFoundationPart.BEAM -> "${mm(data.beamWidthMm)} × ${mm(data.beamHeightMm)}"
            BimFoundationPart.SLAB -> "${mm(data.slabMm)} de espesor"
            BimFoundationPart.GRAVEL -> "${mm(data.gravelMm)} de grava"
            BimFoundationPart.BLINDING -> "${mm(data.blindingMm)} de espesor"
            BimFoundationPart.CHAMBER_WALL -> "${mm(data.sanitary?.perimeterMm ?: 0.0)} de grueso"
            BimFoundationPart.PALOMERO -> "${mm(data.sanitary?.wallMm ?: 0.0)} × ${mm(data.sanitary?.chamberMm ?: 0.0)}"
            BimFoundationPart.STRAP -> "${mm(data.sanitary?.strapMm ?: 0.0)} de alto"
            BimFoundationPart.BOARD -> "${mm(data.sanitary?.boardMm ?: 0.0)} de espesor"
            BimFoundationPart.DECK -> "${mm(data.sanitary?.slabMm ?: 0.0)} de espesor"
            BimFoundationPart.FINISH -> "${mm(data.sanitary?.finishMm ?: 0.0)} de espesor"
            BimFoundationPart.VENT -> "cámara ventilada"
            BimFoundationPart.STAIR_SUPPORT -> "la losa baja hasta la cimentación"
        }
    }
}

/** Volumen derivado: contorno con sus huecos, entre dos cotas absolutas. */
data class BimFoundationSolid(
    val part: BimFoundationPart,
    val rings: List<List<BimPoint2>>,
    val bottomMm: Double,
    val topMm: Double,
    /** Pilar al que pertenece una zapata; el primero si es combinada. */
    val columnId: BimBuildingId? = null,
    /** Nombre de la riostra declarada; nulo en las deducidas. */
    val tie: String? = null,
    /** Nombre de la zapata corrida; nulo en las demás piezas. */
    val strip: String? = null
)

/** Zapatas bajo los pilares, riostras bajo muros y entre pilares, encachado y solera. */
object BimFoundationGeometry {
    private const val ALIGN_MM = 150.0

    /** Grueso del apoyo de una escalera: el de su losa. */
    const val STAIR_SUPPORT_MM = 150.0

    /** Planta del arranque de [stair], por donde su losa baja a la cimentación. */
    private fun stairFoot(stair: BimStair): List<BimPoint2> {
        val angle = Math.toRadians(stair.directionDeg)
        val ux = cos(angle)
        val uy = sin(angle)
        val half = stair.widthMm / 2.0
        fun at(u: Double, v: Double) =
            BimPoint2(stair.location.xMm + ux * u - uy * v, stair.location.yMm + uy * u + ux * v)
        return listOf(at(0.0, -half), at(STAIR_SUPPORT_MM, -half), at(STAIR_SUPPORT_MM, half), at(0.0, half))
    }

    fun solids(document: BimDocument, level: BimLevel): List<BimFoundationSolid> {
        val data = level.foundation ?: return emptyList()
        val stripRings = data.strips.mapNotNull { strip -> strip.ring(document)?.let { strip to it } }
        val onStrip = data.strips.map { it.wallId }.toSet()
        // Los pilaretes de un muro con zapata corrida apoyan en ella: ni zapata propia ni solera.
        val columns = document.elements().filterIsInstance<BimColumn>().filter { column ->
            column.levelId == level.id &&
                stripRings.none { BimRoomGeometry.shellAt(listOf(it.second), column.location) != null }
        }
        val walls = document.walls().filter { it.levelId == level.id && it.id !in onStrip }.mapNotNull { wall ->
            val a = document.node(wall.startNodeId)?.position ?: return@mapNotNull null
            val b = document.node(wall.endNodeId)?.position ?: return@mapNotNull null
            Triple(a, b, wall.thicknessMm)
        }
        val top = level.elevationMm
        val under = top - data.underMm
        val footingTop = data.footingTopMm?.let { top - it } ?: under
        val result = ArrayList<BimFoundationSolid>()
        val taken = ArrayList<List<BimPoint2>>()

        fun add(
            part: BimFoundationPart, ring: List<BimPoint2>, surface: Double, depth: Double,
            column: BimBuildingId? = null, tie: String? = null
        ) {
            BimRoomGeometry.minus(ring, taken).forEach { rings ->
                result += BimFoundationSolid(part, rings, surface - depth, surface, column, tie)
            }
            taken += ring
        }
        // Van a su propia cota: no se descuentan contra las zapatas del edificio.
        val stripped = ArrayList<List<BimPoint2>>()
        for ((strip, ring) in stripRings) {
            BimRoomGeometry.minus(ring, stripped).forEach { rings ->
                result += BimFoundationSolid(
                    BimFoundationPart.FOOTING, rings, top - strip.topMm - strip.depthMm, top - strip.topMm,
                    strip = strip.name
                )
            }
            stripped += ring
        }
        fun blinded(): List<BimFoundationSolid> = if (data.blindingMm <= 0.0) result else result + result
            .filter { it.part == BimFoundationPart.FOOTING || it.part == BimFoundationPart.BEAM }
            .map {
                BimFoundationSolid(BimFoundationPart.BLINDING, it.rings, it.bottomMm - data.blindingMm, it.bottomMm)
            }
        val byId = columns.associateBy { it.id }
        data.pads.forEach { pad ->
            val anchor = byId[pad.columns.first()] ?: return@forEach
            add(BimFoundationPart.FOOTING, pad.ring(anchor.location), footingTop, pad.depthMm, anchor.id)
        }
        columns.filter { data.padOf(it.id) == null }.forEach { column ->
            val footing = data.footing(column.footing)
            add(
                BimFoundationPart.FOOTING,
                square(column.location, footing.sideMm, column.rotationDeg), footingTop, footing.depthMm, column.id
            )
        }
        data.ties.forEach { tie ->
            val a = byId[tie.from]?.location ?: return@forEach
            val b = byId[tie.to]?.location ?: return@forEach
            val length = a.distanceTo(b)
            val dx = if (length < 1.0) 0.0 else -(b.yMm - a.yMm) / length * tie.offsetMm
            val dy = if (length < 1.0) 0.0 else (b.xMm - a.xMm) / length * tie.offsetMm
            // Sobre su zapata la riostra acaba en el eje: lo que se alargase saldría por fuera.
            val footings = result.filter { it.part == BimFoundationPart.FOOTING }.map { it.rings.first() }
            fun held(p: BimPoint2) = footings.any { BimRoomGeometry.shellAt(listOf(it), p) != null }
            val from = BimPoint2(a.xMm + dx, a.yMm + dy)
            val to = BimPoint2(b.xMm + dx, b.yMm + dy)
            strip(from, to, tie.widthMm, held(from), held(to))?.let {
                add(BimFoundationPart.BEAM, it, tie.topMm?.let { d -> top - d } ?: footingTop, tie.depthMm, tie = tie.name)
            }
        }
        val links = if (data.automaticBeams) links(columns) else emptyList()
        if (data.automaticBeams) {
            (walls.map { it.first to it.second } + links).forEach { (a, b) ->
                strip(a, b, data.beamWidthMm)?.let { add(BimFoundationPart.BEAM, it, footingTop, data.beamHeightMm) }
            }
        }

        // La solera llega hasta la cara exterior de muros y pilares.
        val shells = shells(document, level)
        if (shells.isEmpty()) return blinded()
        val footprints = columns.map { BimBuildingGeometry.footprint(it) }
        val sanitary = data.sanitary
        val masonry = if (sanitary == null) emptyList()
            else walls.mapNotNull { (a, b, thickness) -> strip(a, b, thickness) }
        // Con cámara, la losa de una escalera de esta planta baja por ella hasta la cimentación.
        val stairs = if (sanitary == null) emptyList()
            else document.elements().filterIsInstance<BimStair>().filter { it.levelId == level.id }
        val bases = result.filter { it.part == BimFoundationPart.FOOTING || it.part == BimFoundationPart.BEAM }
        for (shell in shells) {
            if (sanitary != null) {
                val covered = BimSlabCommands.slabIn(document, level.id, shell) != null
                val deckBottom = top - sanitary.finishMm - sanitary.slabMm
                val soleraTop = top - sanitary.depthMm
                val supports = ArrayList<List<BimPoint2>>()
                // Las partes que arrancan de una zapata o riostra atraviesan además solera y encachado.
                val founded = ArrayList<List<BimPoint2>>()
                for (stair in stairs) {
                    val foot = stairFoot(stair)
                    for (inside in BimSanitaryGeometry.interior(sanitary, shell)) {
                        for (ring in BimRoomGeometry.common(inside, foot)) {
                            var rest = listOf(listOf(ring))
                            for (base in bases.filter { it.topMm <= soleraTop }) {
                                for (over in BimRoomGeometry.common(ring, base.rings.first())) {
                                    BimRoomGeometry.minus(over, founded + columns.map { BimBuildingGeometry.footprint(it) })
                                        .forEach {
                                            result += BimFoundationSolid(
                                                BimFoundationPart.STAIR_SUPPORT, it, base.topMm, deckBottom
                                            )
                                        }
                                    founded += over
                                }
                            }
                            rest = rest.flatMap { BimRoomGeometry.minus(it.first(), founded) }
                            rest.forEach {
                                result += BimFoundationSolid(
                                    BimFoundationPart.STAIR_SUPPORT, it, soleraTop, deckBottom
                                )
                            }
                            supports += ring
                        }
                    }
                }
                result += BimSanitaryGeometry.solids(
                    data, sanitary, top, shell, footprints, masonry, covered, supports, founded
                )
                continue
            }
            // Un forjado dibujado en la planta manda sobre la solera derivada.
            if (BimSlabCommands.slabIn(document, level.id, shell) == null) {
                BimRoomGeometry.minus(shell, footprints).forEach { rings ->
                    result += BimFoundationSolid(BimFoundationPart.SLAB, rings, under, top)
                }
            }
            if (data.gravelMm > 0.0) {
                // Con las zapatas enterradas más abajo, el encachado pasa por encima de ellas.
                val below = if (data.footingTopMm == null) taken else footprints
                BimRoomGeometry.minus(shell, below).forEach { rings ->
                    result += BimFoundationSolid(BimFoundationPart.GRAVEL, rings, under - data.gravelMm, under)
                }
            }
        }
        return blinded()
    }

    /** Contornos de la planta [level] que cierran muros y pilares, hasta su cara exterior. */
    fun shells(document: BimDocument, level: BimLevel): List<List<BimPoint2>> {
        val data = level.foundation ?: return emptyList()
        val stripRings = data.strips.mapNotNull { it.ring(document) }
        val onStrip = data.strips.map { it.wallId }.toSet()
        val columns = document.elements().filterIsInstance<BimColumn>().filter { column ->
            column.levelId == level.id &&
                stripRings.none { BimRoomGeometry.shellAt(listOf(it), column.location) != null }
        }
        val walls = document.walls().filter { it.levelId == level.id && it.id !in onStrip }.mapNotNull { wall ->
            val a = document.node(wall.startNodeId)?.position ?: return@mapNotNull null
            val b = document.node(wall.endNodeId)?.position ?: return@mapNotNull null
            strip(a, b, wall.thicknessMm)
        }
        val links = if (data.automaticBeams) links(columns) else emptyList()
        val outlines = columns.map { BimBuildingGeometry.footprint(it) } + walls +
            links.mapNotNull { (a, b) -> strip(a, b, columns.minOf { it.widthMm }) }
        if (outlines.isEmpty()) return emptyList()
        return BimRoomGeometry.shells(outlines.map { BimPlanRegion(it, emptyList(), emptyList(), 0.0) })
    }

    /** Cada pilar se ata con el vecino alineado más próximo en sus dos direcciones. */
    private fun links(columns: List<BimColumn>): List<Pair<BimPoint2, BimPoint2>> = columns.flatMap { column ->
        val a = Math.toRadians(column.rotationDeg)
        listOf(cos(a) to sin(a), -sin(a) to cos(a)).flatMap { (ux, uy) ->
            listOf(1.0, -1.0).mapNotNull { sign ->
                columns.filter { other ->
                    val dx = other.location.xMm - column.location.xMm
                    val dy = other.location.yMm - column.location.yMm
                    (dx * ux + dy * uy) * sign > ALIGN_MM && abs(dy * ux - dx * uy) <= ALIGN_MM
                }.minByOrNull { it.location.distanceTo(column.location) }?.let { other ->
                    // Siempre en el mismo orden, para no repetir el tramo.
                    if (column.id.value < other.id.value) column.location to other.location
                    else other.location to column.location
                }
            }
        }
    }.distinct()

    private fun square(at: BimPoint2, side: Double, rotationDeg: Double): List<BimPoint2> {
        val a = Math.toRadians(rotationDeg)
        val half = side / 2.0
        return listOf(-half to -half, half to -half, half to half, -half to half).map { (u, v) ->
            BimPoint2(at.xMm + u * cos(a) - v * sin(a), at.yMm + u * sin(a) + v * cos(a))
        }
    }

    /** Banda de [width] sobre el eje, prolongada media anchura en los extremos. */
    private fun strip(
        a: BimPoint2, b: BimPoint2, width: Double, startHeld: Boolean = false, endHeld: Boolean = false
    ): List<BimPoint2>? {
        val length = a.distanceTo(b)
        if (length < 1.0) return null
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        val half = width / 2.0
        fun at(station: Double, side: Double) =
            BimPoint2(a.xMm + ux * station - uy * side, a.yMm + uy * station + ux * side)
        val first = if (startHeld) 0.0 else -half
        val last = if (endHeld) length else length + half
        return listOf(at(first, -half), at(last, -half), at(last, half), at(first, half))
    }
}
