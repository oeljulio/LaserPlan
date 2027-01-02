package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Resultado de ajustar un objeto: el objeto colocado, las guías y con qué se alineó. */
data class BimElementSnap(
    val element: BimBuildingElement,
    val guides: List<Pair<BimPoint2, BimPoint2>> = emptyList(),
    val toWall: Boolean = false
)

/**
 * Mover, girar y alinear pilares, escaleras y huecos de forjado en planta.
 * Las cubiertas salen del contorno de los muros y no se mueven.
 */
object BimElementPlacement {
    private const val PARALLEL = 0.02

    /** Contornos del objeto en planta. */
    fun rings(element: BimBuildingElement): List<List<BimPoint2>> = when (element) {
        is BimColumn -> listOf(BimBuildingGeometry.footprint(element))
        is BimStair -> BimBuildingGeometry.steps(element).map { it.ring }
        is BimSlabHole -> listOf(BimBuildingGeometry.footprint(element))
        is BimRoof -> emptyList()
        // Los de una estancia toman su contorno de los muros.
        is BimCeiling, is BimTiling -> emptyList()
        // Sin documento: el rectángulo sin alargar los extremos.
        is BimBeam -> listOf(beamRing(element))
        is BimDrainage -> drainRings(element)
        // Las alojadas en escalera necesitan el documento: ver [BimMetalwork.runs].
        is BimRailing -> if (element.stairId != null) emptyList()
        else listOf(strip(element.location, element.end, maxOf(element.railMm, element.barMm)))
        is BimGate -> listOf(strip(element.location, element.end, 40.0))
        is BimObject -> listOf(BimObjects.outline(element))
    }

    private fun strip(from: BimPoint2, to: BimPoint2, widthMm: Double): List<BimPoint2> {
        val run = BimMetalwork.Run(from, to, 0.0, 0.0)
        return if (run.length < 1.0) emptyList() else run.box(0.0, run.length, 0.0, widthMm)
    }

    private fun drainRings(element: BimDrainage): List<List<BimPoint2>> {
        fun square(x: Double, y: Double, side: Double): List<BimPoint2> {
            val h = side / 2.0
            return listOf(BimPoint2(x - h, y - h), BimPoint2(x + h, y - h), BimPoint2(x + h, y + h), BimPoint2(x - h, y + h))
        }
        return when (element.part) {
            BimDrainPart.DRAIN -> listOf(square(element.location.xMm, element.location.yMm, element.widthMm))
            BimDrainPart.GUTTER, BimDrainPart.CHANNEL -> listOf(BimDrainageGeometry.gutterRing(element))
            BimDrainPart.OVERFLOW ->
                listOf(BimDrainageGeometry.gutterRing(element.copy(widthMm = element.diameterMm)))
            BimDrainPart.DOWNPIPE -> element.route.map { square(it.xMm, it.yMm, element.diameterMm) }.distinct()
        }
    }

    private fun beamRing(beam: BimBeam): List<BimPoint2> {
        val turn = Math.toRadians(angle(beam))
        val dx = -sin(turn) * beam.widthMm / 2.0
        val dy = cos(turn) * beam.widthMm / 2.0
        val shiftX = -sin(turn) * beam.offsetMm
        val shiftY = cos(turn) * beam.offsetMm
        val a = BimPoint2(beam.location.xMm + shiftX, beam.location.yMm + shiftY)
        val b = BimPoint2(beam.end.xMm + shiftX, beam.end.yMm + shiftY)
        return listOf(
            BimPoint2(a.xMm - dx, a.yMm - dy), BimPoint2(b.xMm - dx, b.yMm - dy),
            BimPoint2(b.xMm + dx, b.yMm + dy), BimPoint2(a.xMm + dx, a.yMm + dy)
        )
    }

    /** Giro del objeto en planta, en grados. */
    fun angle(element: BimBuildingElement): Double = when (element) {
        is BimColumn -> element.rotationDeg
        is BimObject -> element.rotationDeg
        is BimStair -> element.directionDeg
        is BimSlabHole -> element.rotationDeg
        is BimRoof -> element.directionDeg
        is BimCeiling, is BimTiling -> 0.0
        is BimBeam -> Math.toDegrees(
            atan2(element.end.yMm - element.location.yMm, element.end.xMm - element.location.xMm)
        )
        is BimDrainage -> Math.toDegrees(
            atan2(element.end.yMm - element.location.yMm, element.end.xMm - element.location.xMm)
        )
        is BimRailing -> Math.toDegrees(
            atan2(element.end.yMm - element.location.yMm, element.end.xMm - element.location.xMm)
        )
        is BimGate -> Math.toDegrees(
            atan2(element.end.yMm - element.location.yMm, element.end.xMm - element.location.xMm)
        )
    }

    /** Centro del rectángulo que envuelve el objeto, orientado como él. */
    fun centre(element: BimBuildingElement): BimPoint2 {
        val points = rings(element).flatten()
        if (points.isEmpty()) return element.location
        val (u, v) = axes(angle(element))
        val (u0, u1) = span(points, u)
        val (v0, v1) = span(points, v)
        val cu = (u0 + u1) / 2.0
        val cv = (v0 + v1) / 2.0
        return BimPoint2(u.first * cu + v.first * cv, u.second * cu + v.second * cv)
    }

    /** Desplaza el objeto. */
    fun moved(element: BimBuildingElement, dxMm: Double, dyMm: Double): BimBuildingElement {
        val to = BimPoint2(element.location.xMm + dxMm, element.location.yMm + dyMm)
        return when (element) {
            is BimColumn -> element.copy(location = to)
            is BimStair -> element.copy(location = to)
            is BimSlabHole -> element.copy(location = to)
            is BimRoof, is BimCeiling, is BimTiling -> element
            is BimBeam -> element.copy(
                location = to, end = BimPoint2(element.end.xMm + dxMm, element.end.yMm + dyMm)
            )
            is BimDrainage -> element.copy(
                location = to, end = BimPoint2(element.end.xMm + dxMm, element.end.yMm + dyMm),
                route = element.route.map { BimPoint3(it.xMm + dxMm, it.yMm + dyMm, it.zMm) }
            )
            // La alojada sigue a su escalera.
            is BimRailing -> if (element.stairId != null) element else element.copy(
                location = to, end = BimPoint2(element.end.xMm + dxMm, element.end.yMm + dyMm)
            )
            is BimObject -> element.copy(location = to)
            is BimGate -> element.copy(location = to, end = BimPoint2(element.end.xMm + dxMm, element.end.yMm + dyMm))
        }
    }

    /** Gira el objeto sobre su centro hasta [degrees]. */
    fun turned(element: BimBuildingElement, degrees: Double): BimBuildingElement {
        if (element is BimRoof || element is BimDrainage || element is BimCeiling || element is BimTiling ||
            element is BimRailing && element.stairId != null
        ) return element
        val pivot = centre(element)
        val turn = Math.toRadians(degrees - angle(element))
        val dx = element.location.xMm - pivot.xMm
        val dy = element.location.yMm - pivot.yMm
        val at = BimPoint2(
            pivot.xMm + dx * cos(turn) - dy * sin(turn),
            pivot.yMm + dx * sin(turn) + dy * cos(turn)
        )
        val value = ((degrees % 360.0) + 360.0) % 360.0
        return when (element) {
            is BimColumn -> element.copy(location = at, rotationDeg = value)
            is BimStair -> element.copy(location = at, directionDeg = value)
            is BimSlabHole -> element.copy(location = at, rotationDeg = value)
            is BimRoof, is BimDrainage, is BimCeiling, is BimTiling -> element
            is BimRailing -> element.copy(location = at, end = spun(element.end, pivot, turn))
            is BimObject -> element.copy(location = at, rotationDeg = value)
            is BimGate -> element.copy(location = at, end = spun(element.end, pivot, turn))
            is BimBeam -> {
                val ex = element.end.xMm - pivot.xMm
                val ey = element.end.yMm - pivot.yMm
                element.copy(location = at, end = BimPoint2(
                    pivot.xMm + ex * cos(turn) - ey * sin(turn), pivot.yMm + ex * sin(turn) + ey * cos(turn)
                ))
            }
        }
    }

    private fun spun(p: BimPoint2, pivot: BimPoint2, turn: Double): BimPoint2 {
        val x = p.xMm - pivot.xMm
        val y = p.yMm - pivot.yMm
        return BimPoint2(pivot.xMm + x * cos(turn) - y * sin(turn), pivot.yMm + x * sin(turn) + y * cos(turn))
    }

    /**
     * Ángulo al que se queda un giro hecho con el dedo: se pega a los muros de la
     * planta y a los múltiplos de 45° y, si no, va de grado en grado.
     */
    fun magnetAngle(document: BimDocument, levelId: BimLevelId, degrees: Double, reachDeg: Double = 6.0): Double {
        val walls = document.walls().filter { it.levelId == levelId }.mapNotNull { wall ->
            val a = document.node(wall.startNodeId)?.position ?: return@mapNotNull null
            val b = document.node(wall.endNodeId)?.position ?: return@mapNotNull null
            Math.toDegrees(atan2(b.yMm - a.yMm, b.xMm - a.xMm))
        }
        val near = (walls.map { degrees + quarter(it - degrees) } + (degrees / 45.0).roundToInt() * 45.0)
            .minByOrNull { abs(it - degrees) }!!
        return if (abs(near - degrees) <= reachDeg) near else degrees.roundToInt().toDouble()
    }

    /**
     * Ajusta un objeto ya desplazado. Cerca de un muro se orienta con él y se apoya
     * en su cara, también en el rincón; si no, se alinea con los bordes y centros de
     * los demás objetos de la planta. [ignored] son los que se mueven con él.
     */
    fun snap(
        document: BimDocument,
        element: BimBuildingElement,
        toleranceMm: Double,
        ignored: Set<BimBuildingId> = emptySet()
    ): BimElementSnap {
        if (element is BimRoof || element is BimDrainage || element is BimCeiling || element is BimTiling ||
            element is BimRailing && element.stairId != null
        ) {
            return BimElementSnap(element)
        }
        val guides = ArrayList<Pair<BimPoint2, BimPoint2>>()
        val used = ArrayList<Pair<Double, Double>>()
        var current: BimBuildingElement = element

        val first = faces(document, current, toleranceMm).firstOrNull()
        if (first != null) {
            val wallAngle = Math.toDegrees(atan2(first.normal.second, first.normal.first))
            current = turned(current, angle(current) + quarter(wallAngle - angle(current)))
            val gap = span(rings(current).flatten(), first.normal).first - first.offset
            current = moved(current, -first.normal.first * gap, -first.normal.second * gap)
            used += first.normal
            guides += first.face
            faces(document, current, toleranceMm)
                .firstOrNull { abs(dot(it.normal, first.normal)) < PARALLEL }
                ?.let { side ->
                    current = moved(current, -side.normal.first * side.gap, -side.normal.second * side.gap)
                    used += side.normal
                    guides += side.face
                }
        }

        val others = document.elements().filter {
            it.levelId == element.levelId && it.id != element.id && it.id !in ignored && it !is BimRoof &&
                abs(quarter(angle(it) - angle(current))) < 1.0
        }.sortedBy { it.id.value }
        val grid = BimGridCommands.lines(document)
        val (u, v) = axes(angle(current))
        listOf(u to v, v to u).forEach { (axis, across) ->
            if (used.any { abs(dot(it, axis)) > 1.0 - PARALLEL }) return@forEach
            val mine = span(rings(current).flatten(), axis)
            val middle = (mine.first + mine.second) / 2.0
            var best: Triple<Double, Double, BimBuildingElement>? = null
            // Un eje de replanteo perpendicular a este sentido atrae bordes y centro.
            var axisShift = Double.MAX_VALUE
            var axisLine: BimGridLine? = null
            grid.forEach { line ->
                if (abs(dot(line.end, axis) - dot(line.start, axis)) > 1.0) return@forEach
                val target = dot(line.start, axis)
                listOf(mine.first, middle, mine.second).forEach { own ->
                    val shift = target - own
                    if (abs(shift) <= toleranceMm && abs(shift) < abs(axisShift)) {
                        axisShift = shift
                        axisLine = line
                    }
                }
            }
            val found = axisLine
            if (found != null) {
                current = moved(current, axis.first * axisShift, axis.second * axisShift)
                guides += found.start to found.end
                return@forEach
            }
            others.forEach { other ->
                val theirs = span(rings(other).flatten(), axis)
                val centre = (theirs.first + theirs.second) / 2.0
                listOf(
                    theirs.first to mine.first, theirs.second to mine.second,
                    theirs.second to mine.first, theirs.first to mine.second, centre to middle
                ).forEach { (target, own) ->
                    val shift = target - own
                    if (abs(shift) <= toleranceMm && abs(shift) < abs(best?.first ?: Double.MAX_VALUE)) {
                        best = Triple(shift, target, other)
                    }
                }
            }
            best?.let { (shift, target, other) ->
                current = moved(current, axis.first * shift, axis.second * shift)
                val a = dot(centre(current), across)
                val b = dot(centre(other), across)
                fun at(s: Double) = BimPoint2(
                    axis.first * target + across.first * s, axis.second * target + across.second * s
                )
                guides += at(a) to at(b)
            }
        }
        return BimElementSnap(current, guides, first != null)
    }

    private class Face(
        val normal: Pair<Double, Double>,
        val offset: Double,
        val gap: Double,
        val face: Pair<BimPoint2, BimPoint2>
    )

    /** Caras de muro, del lado del objeto, a menos de [toleranceMm]; la más cercana primero. */
    private fun faces(document: BimDocument, element: BimBuildingElement, toleranceMm: Double): List<Face> {
        val points = rings(element).flatten()
        val centre = centre(element)
        return document.walls().filter { it.levelId == element.levelId }.sortedBy { it.id.value }.mapNotNull { wall ->
            val a = document.node(wall.startNodeId)?.position ?: return@mapNotNull null
            val b = document.node(wall.endNodeId)?.position ?: return@mapNotNull null
            val length = a.distanceTo(b)
            if (length < 1.0) return@mapNotNull null
            val along = (b.xMm - a.xMm) / length to (b.yMm - a.yMm) / length
            var normal = -along.second to along.first
            if (dot(centre, normal) < dot(a, normal)) normal = -normal.first to -normal.second
            val half = wall.thicknessMm / 2.0
            val offset = dot(a, normal) + half
            val (from, to) = span(points, along)
            if (to < dot(a, along) - toleranceMm || from > dot(b, along) + toleranceMm) return@mapNotNull null
            val gap = span(points, normal).first - offset
            if (abs(gap) > toleranceMm) return@mapNotNull null
            fun edge(p: BimPoint2) = BimPoint2(p.xMm + normal.first * half, p.yMm + normal.second * half)
            Face(normal, offset, gap, edge(a) to edge(b))
        }.sortedBy { abs(it.gap) }
    }

    /** Diferencia de ángulo llevada a (-45°, 45°]: la orientación equivalente más cercana. */
    private fun quarter(degrees: Double): Double {
        var value = degrees % 90.0
        if (value > 45.0) value -= 90.0
        if (value <= -45.0) value += 90.0
        return value
    }

    private fun axes(degrees: Double): Pair<Pair<Double, Double>, Pair<Double, Double>> {
        val a = Math.toRadians(degrees)
        return (cos(a) to sin(a)) to (-sin(a) to cos(a))
    }

    private fun dot(point: BimPoint2, axis: Pair<Double, Double>) = point.xMm * axis.first + point.yMm * axis.second

    private fun dot(a: Pair<Double, Double>, b: Pair<Double, Double>) = a.first * b.first + a.second * b.second

    private fun span(points: List<BimPoint2>, axis: Pair<Double, Double>): Pair<Double, Double> =
        points.minOf { dot(it, axis) } to points.maxOf { dot(it, axis) }
}
