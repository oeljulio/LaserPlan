package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs

/** A qué parte del modelo va sujeto un punto de cota. */
enum class BimAnchorKind {
    NODE, WALL_START, WALL_END, JAMB_START, JAMB_CENTER, JAMB_END, FREE,
    /** Pilar, escalera, hueco o contorno de cubierta. */
    OBJECT,
    /** Vértice del contorno de un forjado. */
    SLAB,
    /** Eje de replanteo (una línea) y cruce de dos (un punto). */
    AXIS, AXIS_CROSS,
    /** Cara o eje de un muro, borde de un elemento y borde de un forjado. */
    WALL_LINE, EDGE, SLAB_EDGE;

    /** Los que necesitan [BimObjectAnchors] y el formato 25. */
    val isObject: Boolean get() = this == OBJECT || this == SLAB || this == AXIS_CROSS || isLine

    /** Referencias a una línea entera; ver [BimLineAnchors]. */
    val isLine: Boolean get() = this == AXIS || this == WALL_LINE || this == EDGE || this == SLAB_EDGE
}

/**
 * Punto de cota. Sigue a [target]; [side] elige la cara (1 izquierda, -1 derecha,
 * 0 eje) y [point] es su última posición conocida. [index] elige el punto de un
 * objeto o contorno; ver [BimObjectAnchors].
 */
data class BimDimensionAnchor(
    val kind: BimAnchorKind, val target: String?, val side: Int, val point: BimPoint2, val index: Int = 0
)

enum class BimDimensionOrientation { ALIGNED, HORIZONTAL, VERTICAL }

/** Cota permanente. Su valor no se guarda: se mide en el modelo. */
data class BimDimensionLine(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val from: BimDimensionAnchor,
    val to: BimDimensionAnchor,
    /** Separación de la línea respecto a [from], perpendicular a la medida. */
    val offsetMm: Double,
    val orientation: BimDimensionOrientation = BimDimensionOrientation.ALIGNED,
    val locked: Boolean = false
) : BimDraftingItem

/**
 * Cota ya medida: puntos sujetos, extremos de su línea y valor. [broken] indica
 * que un elemento al que iba sujeta ya no existe.
 */
data class BimDimensionLayout(
    val from: BimPoint2,
    val to: BimPoint2,
    val lineFrom: BimPoint2,
    val lineTo: BimPoint2,
    val valueMm: Double,
    val broken: Boolean
)

/** Medida, puntos disponibles y edición de cotas. */
object BimDimensions {
    private const val SAME_MM = 0.5
    private const val PARALLEL = 1.0e-4

    private fun BimDocument.position(id: BimNodeId) = node(id)!!.position

    /** Posición actual de [anchor]; nulo si su elemento ya no existe. */
    fun resolve(document: BimDocument, anchor: BimDimensionAnchor): BimPoint2? {
        val target = anchor.target
        return when (anchor.kind) {
            BimAnchorKind.FREE -> anchor.point
            BimAnchorKind.NODE -> target?.let { document.node(BimNodeId(it))?.position }
            BimAnchorKind.WALL_START, BimAnchorKind.WALL_END -> {
                val id = target?.let { BimWallId(it) }?.takeIf { document.wall(it) != null } ?: return null
                val start = anchor.kind == BimAnchorKind.WALL_START
                if (anchor.side == 0) {
                    val run = BimWallRuns.of(document, id)
                    document.position(if (start) run.startNodeId else run.endNodeId)
                } else {
                    val span = BimWallDimensions.span(document, id, BimDimensionReference.INTERIOR, anchor.side)
                    if (start) span.from else span.to
                }
            }
            BimAnchorKind.JAMB_START, BimAnchorKind.JAMB_CENTER, BimAnchorKind.JAMB_END -> {
                val opening = target?.let { document.opening(BimOpeningId(it)) } ?: return null
                val wall = document.wall(opening.hostWallId) ?: return null
                val a = document.position(wall.startNodeId)
                val b = document.position(wall.endNodeId)
                val length = a.distanceTo(b)
                val ux = (b.xMm - a.xMm) / length
                val uy = (b.yMm - a.yMm) / length
                val along = opening.offsetFromStartMm + when (anchor.kind) {
                    BimAnchorKind.JAMB_START -> 0.0
                    BimAnchorKind.JAMB_CENTER -> opening.widthMm / 2.0
                    else -> opening.widthMm
                }
                val out = anchor.side * wall.thicknessMm / 2.0
                BimPoint2(a.xMm + ux * along - uy * out, a.yMm + uy * along + ux * out)
            }
            BimAnchorKind.OBJECT, BimAnchorKind.SLAB, BimAnchorKind.AXIS_CROSS ->
                BimObjectAnchors.resolve(document, anchor)
            BimAnchorKind.AXIS, BimAnchorKind.WALL_LINE, BimAnchorKind.EDGE, BimAnchorKind.SLAB_EDGE ->
                BimLineAnchors.lineOf(document, anchor)?.let { BimLineAnchors.foot(anchor.point, it) }
        }
    }

    /** Dirección unitaria en la que mide [line] entre [from] y [to]. */
    fun direction(line: BimDimensionLine, from: BimPoint2, to: BimPoint2): Pair<Double, Double> =
        // A una línea se mide siempre a escuadra.
        when (if (line.from.kind.isLine || line.to.kind.isLine) BimDimensionOrientation.ALIGNED else line.orientation) {
            BimDimensionOrientation.HORIZONTAL -> 1.0 to 0.0
            BimDimensionOrientation.VERTICAL -> 0.0 to 1.0
            BimDimensionOrientation.ALIGNED -> {
                val length = from.distanceTo(to)
                if (length <= 0.0) 1.0 to 0.0
                else (to.xMm - from.xMm) / length to (to.yMm - from.yMm) / length
            }
        }

    fun layout(document: BimDocument, line: BimDimensionLine): BimDimensionLayout {
        val a = resolve(document, line.from)
        val b = resolve(document, line.to)
        var from = a ?: line.from.point
        var to = b ?: line.to.point
        var skew = false
        val first0 = BimLineAnchors.lineOf(document, line.from)
        val second = BimLineAnchors.lineOf(document, line.to)
        if (second != null && a != null) {
            to = BimLineAnchors.foot(from, second)
            skew = first0 != null && !BimLineAnchors.parallel(first0, second)
        } else if (first0 != null && b != null) from = BimLineAnchors.foot(to, first0)
        val (ux, uy) = direction(line, from, to)
        val along = (to.xMm - from.xMm) * ux + (to.yMm - from.yMm) * uy
        val first = BimPoint2(from.xMm - uy * line.offsetMm, from.yMm + ux * line.offsetMm)
        return BimDimensionLayout(
            from, to, first, BimPoint2(first.xMm + ux * along, first.yMm + uy * along), abs(along),
            a == null || b == null || skew
        )
    }

    /** Separación para que la línea de una cota de [from] a [to] pase por [through]. */
    fun offsetThrough(line: BimDimensionLine, from: BimPoint2, to: BimPoint2, through: BimPoint2): Double {
        val (ux, uy) = direction(line, from, to)
        return (through.xMm - from.xMm) * -uy + (through.yMm - from.yMm) * ux
    }

    private fun jambs(centers: Boolean) =
        if (centers) listOf(BimAnchorKind.JAMB_CENTER)
        else listOf(BimAnchorKind.JAMB_START, BimAnchorKind.JAMB_END)

    private fun anchor(document: BimDocument, kind: BimAnchorKind, target: String, side: Int): BimDimensionAnchor? {
        val draft = BimDimensionAnchor(kind, target, side, BimPoint2(0.0, 0.0))
        return resolve(document, draft)?.let { draft.copy(point = it) }
    }

    /**
     * Puntos a los que puede sujetarse una cota por [reference]; sin referencia,
     * de punto a punto, se ofrecen todos.
     */
    fun candidates(
        document: BimDocument,
        levelId: BimLevelId,
        reference: BimDimensionReference?,
        inRoom: (BimPoint2) -> Boolean
    ): List<BimDimensionAnchor> {
        val result = ArrayList<BimDimensionAnchor>()
        val done = HashSet<BimWallId>()
        document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }.forEach { wall ->
            val run = BimWallRuns.of(document, wall.id)
            if (wall.id in done) return@forEach
            done += run.wallIds
            val interior = BimWallDimensions.interiorSide(document, wall.id, inRoom)
            val sides = when (reference) {
                null -> listOf(1, -1, 0)
                BimDimensionReference.AXIS -> listOf(0)
                else -> facingSides(document, wall.id, reference, interior, inRoom)
            }
            sides.forEach { side ->
                if (side == 0) {
                    listOf(run.startNodeId, run.endNodeId).forEach { node ->
                        anchor(document, BimAnchorKind.NODE, node.value, 0)?.let(result::add)
                    }
                } else {
                    anchor(document, BimAnchorKind.WALL_START, wall.id.value, side)?.let(result::add)
                    anchor(document, BimAnchorKind.WALL_END, wall.id.value, side)?.let(result::add)
                }
                document.openings().filter { it.hostWallId in run.wallIds }.forEach { opening ->
                    jambs(false).forEach { kind ->
                        // El lado se expresa respecto al muro que aloja el hueco.
                        anchor(document, kind, opening.id.value, side)?.let(result::add)
                    }
                }
            }
        }
        result += BimObjectAnchors.candidates(document, levelId, reference)
        return result
    }

    /**
     * Punto al que se engancha una cota cerca de [point]: el más cercano de
     * [candidates] y, si no hay ninguno, la línea más cercana.
     */
    fun snap(
        document: BimDocument,
        levelId: BimLevelId,
        reference: BimDimensionReference?,
        point: BimPoint2,
        reach: Double,
        inRoom: (BimPoint2) -> Boolean
    ): BimDimensionAnchor? = candidates(document, levelId, reference, inRoom)
        .filter { it.point.distanceTo(point) <= reach }
        .minByOrNull { it.point.distanceTo(point) }
        ?: BimLineAnchors.nearest(document, levelId, reference, point, reach, inRoom)

    /** Lados de un muro que valen para [reference]: en un tabique, ambos son interiores. */
    fun facingSides(
        document: BimDocument,
        wallId: BimWallId,
        reference: BimDimensionReference,
        interior: Int,
        inRoom: (BimPoint2) -> Boolean
    ): List<Int> {
        if (reference == BimDimensionReference.AXIS) return listOf(0)
        val wall = document.wall(wallId)!!
        val run = BimWallRuns.of(document, wallId)
        val a = document.position(run.startNodeId)
        val b = document.position(run.endNodeId)
        val length = a.distanceTo(b)
        val reach = wall.thicknessMm / 2.0 + 5.0
        fun touches(side: Int) = listOf(0.25, 0.5, 0.75).any { t ->
            inRoom(
                BimPoint2(
                    a.xMm + (b.xMm - a.xMm) * t - (b.yMm - a.yMm) / length * reach * side,
                    a.yMm + (b.yMm - a.yMm) * t + (b.xMm - a.xMm) / length * reach * side
                )
            )
        }
        return if (reference == BimDimensionReference.INTERIOR) {
            listOf(1, -1).filter(::touches).ifEmpty { listOf(interior) }
        } else {
            listOf(1, -1).filterNot(::touches).ifEmpty { listOf(-interior) }
        }
    }

    /**
     * Cadena de puntos de un muro entero por el lado [side]: esquinas, muros que
     * acometen y huecos (por jambas o por su centro).
     */
    fun wholeWall(document: BimDocument, wallId: BimWallId, side: Int, centers: Boolean): List<BimDimensionAnchor> {
        val run = BimWallRuns.of(document, wallId)
        val a = document.position(run.startNodeId)
        val b = document.position(run.endNodeId)
        val length = a.distanceTo(b)
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        fun along(point: BimPoint2) = (point.xMm - a.xMm) * ux + (point.yMm - a.yMm) * uy
        val points = ArrayList<BimDimensionAnchor>()
        if (side == 0) {
            listOf(run.startNodeId, run.endNodeId).forEach { node ->
                anchor(document, BimAnchorKind.NODE, node.value, 0)?.let(points::add)
            }
        } else {
            anchor(document, BimAnchorKind.WALL_START, wallId.value, side)?.let(points::add)
            anchor(document, BimAnchorKind.WALL_END, wallId.value, side)?.let(points::add)
        }
        val inner = run.wallIds.flatMap { id ->
            document.wall(id)!!.let { listOf(it.startNodeId, it.endNodeId) }
        }.distinct().filter { it != run.startNodeId && it != run.endNodeId }
        inner.forEach { node ->
            document.walls().filter { it.id !in run.wallIds && (it.startNodeId == node || it.endNodeId == node) }
                .forEach { other ->
                    if (side == 0) {
                        anchor(document, BimAnchorKind.NODE, node.value, 0)?.let(points::add)
                    } else {
                        val there = document.position(
                            if (other.startNodeId == node) other.endNodeId else other.startNodeId
                        )
                        val here = document.position(node)
                        val towards = ((there.xMm - here.xMm) * -uy + (there.yMm - here.yMm) * ux) * side
                        val otherRun = BimWallRuns.of(document, other.id)
                        val kind = when (node) {
                            otherRun.startNodeId -> BimAnchorKind.WALL_START
                            otherRun.endNodeId -> BimAnchorKind.WALL_END
                            else -> null
                        }
                        if (towards > SAME_MM && kind != null) {
                            listOf(1, -1).forEach { face ->
                                anchor(document, kind, other.id.value, face)?.let(points::add)
                            }
                        }
                    }
                }
        }
        document.openings().filter { it.hostWallId in run.wallIds }.forEach { opening ->
            val host = document.wall(opening.hostWallId)!!
            val start = document.position(host.startNodeId)
            val end = document.position(host.endNodeId)
            val same = if ((end.xMm - start.xMm) * ux + (end.yMm - start.yMm) * uy >= 0) side else -side
            jambs(centers).forEach { kind -> anchor(document, kind, opening.id.value, same)?.let(points::add) }
        }
        val sorted = points.sortedBy { along(it.point) }
        return sorted.filterIndexed { index, item ->
            index == 0 || along(item.point) - along(sorted[index - 1].point) > SAME_MM
        }
    }

    private val JAMBS = setOf(BimAnchorKind.JAMB_START, BimAnchorKind.JAMB_CENTER, BimAnchorKind.JAMB_END)

    /**
     * Cuánto le toca moverse a un extremo: 0 nunca (ejes, puntos sueltos o
     * esquinas sin muro que arrastrar), 1 pilares, 2 muros y 3 puertas,
     * ventanas, escaleras, huecos y contornos.
     */
    private fun mobility(document: BimDocument, anchor: BimDimensionAnchor, ux: Double, uy: Double): Int =
        when (anchor.kind) {
            BimAnchorKind.FREE, BimAnchorKind.AXIS, BimAnchorKind.AXIS_CROSS -> 0
            BimAnchorKind.NODE, BimAnchorKind.WALL_START, BimAnchorKind.WALL_END ->
                if (wallsAcross(document, anchor, ux, uy).isEmpty()) 0 else 2
            BimAnchorKind.JAMB_START, BimAnchorKind.JAMB_CENTER, BimAnchorKind.JAMB_END, BimAnchorKind.SLAB,
            BimAnchorKind.SLAB_EDGE -> 3
            BimAnchorKind.WALL_LINE -> 2
            BimAnchorKind.OBJECT, BimAnchorKind.EDGE ->
                if (document.element(BimBuildingId(anchor.target!!)) is BimColumn) 1 else 3
        }

    /**
     * Si al cambiar la medida de [line] se mueve su primer punto. Se mueve el de
     * menor rango y, entre iguales, el segundo; [flip] elige el otro. Nulo si la
     * cota está rota o no hay nada que mover.
     */
    fun movesFrom(document: BimDocument, line: BimDimensionLine, flip: Boolean): Boolean? {
        val now = layout(document, line)
        if (now.broken) return null
        val (ux, uy) = direction(line, now.from, now.to)
        // Los dos extremos de un mismo muro cambian su longitud.
        if (sameWall(line)) return (line.to.kind == BimAnchorKind.WALL_START) != flip
        val from = mobility(document, line.from, ux, uy)
        val to = mobility(document, line.to, ux, uy)
        if (from == 0 && to == 0) return null
        val chosen = from > to
        return if (from > 0 && to > 0) chosen != flip else chosen
    }

    /** Si hay dos extremos que se pueden mover y, por tanto, se puede elegir. */
    fun canFlip(document: BimDocument, line: BimDimensionLine): Boolean {
        val now = layout(document, line)
        if (now.broken) return false
        if (sameWall(line)) return true
        val (ux, uy) = direction(line, now.from, now.to)
        val twoEdges = line.from.kind == line.to.kind && (line.from.kind == BimAnchorKind.SLAB_EDGE ||
            (line.from.kind == BimAnchorKind.EDGE && document.element(BimBuildingId(line.from.target!!)) is BimRoof))
        return (line.from.target != line.to.target || twoEdges) &&
            mobility(document, line.from, ux, uy) > 0 && mobility(document, line.to, ux, uy) > 0
    }

    private fun sameWall(line: BimDimensionLine) =
        line.from.target == line.to.target && line.from.kind != line.to.kind &&
            line.from.kind in setOf(BimAnchorKind.WALL_START, BimAnchorKind.WALL_END) &&
            line.to.kind in setOf(BimAnchorKind.WALL_START, BimAnchorKind.WALL_END)

    /**
     * Comando que cambia el modelo para que [line] mida [valueMm], moviendo el
     * extremo que indica [movesFrom]. Si el cambio no deja esa medida, se rechaza.
     */
    fun change(document: BimDocument, line: BimDimensionLine, valueMm: Double, flip: Boolean = false): BimCommand {
        if (!valueMm.isFinite() || valueMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("La medida debe ser de al menos 1 mm.")
        }
        val now = layout(document, line)
        if (now.broken) throw BimModelException("La cota ha perdido uno de sus elementos.")
        val (ux, uy) = direction(line, now.from, now.to)
        val signed = (now.to.xMm - now.from.xMm) * ux + (now.to.yMm - now.from.yMm) * uy
        val forward = if (signed >= 0) 1.0 else -1.0
        val delta = valueMm - now.valueMm
        val command = command(document, line, ux, uy, forward, delta, flip)
        val after = BimCommandProcessor.execute(document, command).document
        val result = layout(after, line)
        if (result.broken || abs(result.valueMm - valueMm) > SAME_MM) {
            throw BimModelException("No se puede dejar esta medida moviendo ese lado.")
        }
        return command
    }

    private fun command(
        document: BimDocument, line: BimDimensionLine, ux: Double, uy: Double,
        forward: Double, delta: Double, flip: Boolean
    ): BimCommand {
        val sameTarget = line.from.target != null && line.from.target == line.to.target
        // Las dos jambas de un hueco: cambia su anchura.
        if (sameTarget && line.from.kind in JAMBS && line.to.kind in JAMBS) {
            val opening = document.opening(BimOpeningId(line.to.target!!))!!
            val moving = if (flip) line.from else line.to
            val centred = BimAnchorKind.JAMB_CENTER in setOf(line.from.kind, line.to.kind)
            val grow = if (centred) 2 * delta else delta
            val start = if (!centred && moving.kind == BimAnchorKind.JAMB_START) delta else 0.0
            return BimOpeningPlacement.put(
                document,
                opening.copy(
                    widthMm = opening.widthMm + grow,
                    offsetFromStartMm = opening.offsetFromStartMm - if (centred) delta else start
                )
            )
        }
        if (sameTarget && line.from.kind == BimAnchorKind.WALL_LINE && line.to.kind == BimAnchorKind.WALL_LINE) {
            throw BimModelException("El grosor de un muro se cambia en su ficha.")
        }
        val box = setOf(BimAnchorKind.OBJECT, BimAnchorKind.EDGE)
        if (sameTarget && line.from.kind in box && line.to.kind == line.from.kind) {
            val element = document.element(BimBuildingId(line.to.target!!))!!
            if (BimObjectAnchors.outline(element).isEmpty()) {
                val fromCentre = line.from.kind == BimAnchorKind.OBJECT &&
                    (line.from.index == 0 || line.to.index == 0)
                return BimObjectAnchors.resize(element, ux, uy, delta, fromCentre)
            }
        }
        val movesFrom = movesFrom(document, line, flip)
            ?: throw BimModelException("Esta cota no se puede cambiar: ninguno de sus extremos se puede mover.")
        val moving = if (movesFrom) line.from else line.to
        if (sameWall(line)) {
            val id = BimWallId(line.from.target!!)
            val wall = document.wall(id)!!
            val run = BimWallRuns.of(document, id)
            return BimWallEditorCommands.updateProperties(
                document, id, run.lengthMm + delta, wall.thicknessMm, wall.heightMm,
                moveStart = moving.kind == BimAnchorKind.WALL_START
            )
        }
        val shift = delta * forward * if (movesFrom) -1.0 else 1.0
        return when (moving.kind) {
            BimAnchorKind.JAMB_START, BimAnchorKind.JAMB_CENTER, BimAnchorKind.JAMB_END -> {
                val opening = document.opening(BimOpeningId(moving.target!!))!!
                val wall = document.wall(opening.hostWallId)!!
                val a = document.position(wall.startNodeId)
                val b = document.position(wall.endNodeId)
                val along = ((b.xMm - a.xMm) * ux + (b.yMm - a.yMm) * uy) / a.distanceTo(b)
                if (abs(abs(along) - 1.0) > PARALLEL) {
                    throw BimModelException("La cota no sigue el muro del hueco: no se puede mover.")
                }
                BimOpeningPlacement.put(
                    document,
                    opening.copy(offsetFromStartMm = opening.offsetFromStartMm + shift * if (along >= 0) 1.0 else -1.0)
                )
            }
            BimAnchorKind.NODE, BimAnchorKind.WALL_START, BimAnchorKind.WALL_END -> {
                var failure: BimModelException? = null
                for (wallId in wallsAcross(document, moving, ux, uy)) {
                    try {
                        return BimWallEditorCommands.move(document, wallId, ux * shift, uy * shift)
                    } catch (error: BimModelException) {
                        failure = error
                    }
                }
                throw failure ?: BimModelException("Esta cota no se puede cambiar: no hay un muro que mover.")
            }
            BimAnchorKind.WALL_LINE ->
                BimWallEditorCommands.move(document, BimWallId(moving.target!!), ux * shift, uy * shift)
            BimAnchorKind.OBJECT, BimAnchorKind.EDGE -> {
                val element = document.element(BimBuildingId(moving.target!!))!!
                val ring = BimObjectAnchors.outline(element)
                when {
                    element is BimRoof -> BimCommand.PutElement(
                        element.copy(outline = BimObjectAnchors.movedEdge(ring, moving.index, ux, uy, shift))
                    )
                    else -> BimCommand.PutElement(BimElementPlacement.moved(element, ux * shift, uy * shift))
                }
            }
            BimAnchorKind.SLAB, BimAnchorKind.SLAB_EDGE -> {
                val slab = document.slabs().first { it.id.value == moving.target }
                BimCommand.PutSlab(
                    slab.copy(outline = BimObjectAnchors.movedEdge(slab.outline, moving.index, ux, uy, shift))
                )
            }
            BimAnchorKind.FREE, BimAnchorKind.AXIS, BimAnchorKind.AXIS_CROSS ->
                throw BimModelException("Los ejes y los puntos sueltos no se mueven con una cota.")
        }
    }

    /** Muros perpendiculares a la medida en el punto sujeto: su propio muro primero. */
    private fun wallsAcross(
        document: BimDocument,
        anchor: BimDimensionAnchor,
        ux: Double,
        uy: Double
    ): List<BimWallId> {
        fun across(wall: BimWall): Boolean {
            val a = document.position(wall.startNodeId)
            val b = document.position(wall.endNodeId)
            return abs((b.xMm - a.xMm) * ux + (b.yMm - a.yMm) * uy) / a.distanceTo(b) <= PARALLEL
        }
        val node = when (anchor.kind) {
            BimAnchorKind.NODE -> BimNodeId(anchor.target!!)
            BimAnchorKind.WALL_START, BimAnchorKind.WALL_END -> {
                val id = BimWallId(anchor.target!!)
                if (across(document.wall(id)!!)) return listOf(id)
                val run = BimWallRuns.of(document, id)
                if (anchor.kind == BimAnchorKind.WALL_START) run.startNodeId else run.endNodeId
            }
            else -> return emptyList()
        }
        return document.walls().filter { (it.startNodeId == node || it.endNodeId == node) && across(it) }
            .map { it.id }.sortedBy { it.value }
    }

    /** Comprueba que un cambio no altere ninguna cota con candado. */
    internal fun requireLocks(before: BimDocument, after: BimDocument) {
        before.draftingItems().filterIsInstance<BimDimensionLine>().filter { it.locked }.forEach { line ->
            val kept = after.draftingItems().firstOrNull { it.id == line.id } as? BimDimensionLine
            if (kept == null || !kept.locked) return@forEach
            val old = layout(before, line)
            val new = layout(after, kept)
            if (!old.broken && !new.broken && abs(old.valueMm - new.valueMm) > SAME_MM) {
                throw BimModelException(
                    "Una cota con candado (" + Math.round(old.valueMm) + " mm) impide este cambio."
                )
            }
        }
    }

    /** Zonas cerradas de la planta, para saber qué caras son interiores. */
    fun roomTest(projection: BimPlanProjection): (BimPoint2) -> Boolean {
        val faces = BimRoomGeometry.faces(projection.wallRegions)
        return { BimRoomGeometry.faceAt(faces, it) != null }
    }
}
