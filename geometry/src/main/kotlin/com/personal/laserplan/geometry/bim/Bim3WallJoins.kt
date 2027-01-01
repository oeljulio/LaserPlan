package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Uniones de muros en un nodo, sin solape entre sus huellas (mm, coordenadas del
 * modelo, intersecciones exactas). Ejes, IDs y huecos no cambian.
 *
 * - Dos muros: inglete; ambos terminan en la diagonal que une el corte de sus
 *   caras exteriores con el de las interiores.
 * - Tres o más: si hay dos muros colineales del mismo espesor, continúan enteros
 *   (el par más grueso) y los demás terminan en su cara. Los muros contiguos de
 *   un mismo lado, o todos si no hay par, se separan por la línea que va del
 *   nodo al corte de sus caras. Si todos salen hacia un mismo lado, los dos
 *   extremos se prolongan en inglete por fuera para cerrar la esquina.
 *
 * El usuario puede elegir el muro que manda en una esquina de dos (que entonces
 * se une a tope) o en un cruce de dos muros continuos. Sin elección, en T y
 * cruce manda el muro que ya era entero.
 *
 * El nodo completo conserva los testeros perpendiculares si los muros no tienen
 * la misma extensión vertical, forman menos de 5 grados (o, con dos muros, más
 * de 175), el corte consume media longitud de un muro o recortaría la jamba de
 * un hueco, o, en inglete, se aleja más de [MITER_LIMIT] veces el mayor espesor.
 */
internal object Bim3WallJoins {
    private const val MITER_LIMIT = 2.0
    /** Superficie que se admite perder al unir por redondeo: 1 cm². */
    private const val LOST_MM2 = 100.0
    /** Cosenos entre brazos admitidos: entre 30 y 175 grados. */
    private const val MAX_COSINE = 0.8660254037844387
    private const val MIN_COSINE = -0.9961946980917455
    /** Cinco grados: por debajo, las caras son casi paralelas. */
    private const val ACUTE_COSINE = 0.9961946980917455
    private const val MAX_GAP = 175.0 * PI / 180.0
    /** Dos brazos opuestos se consideran el mismo muro continuo. */
    private const val STRAIGHT_COSINE = -0.999999999

    /**
     * Extremo de un muro visto desde su nodo. [footprint] está en orden inicio
     * derecha, fin derecha, fin izquierda, inicio izquierda.
     */
    class Arm(
        val wall: Bim3PlanarWall,
        val atStart: Boolean,
        val footprint: Array<Bim3ExactPoint>
    ) {
        val nodeId = if (atStart) wall.startNodeId else wall.endNodeId
        /** Este extremo pertenece al muro elegido para mandar en su nodo. */
        val chosen = (if (atStart) wall.startThroughRunId else wall.endThroughRunId) == wall.runId
        val node = if (atStart) wall.start else wall.end
        val opposite = if (atStart) wall.end else wall.start
        val length = node.distanceTo(opposite)
        val ux = (opposite.xMm - node.xMm) / length
        val uy = (opposite.yMm - node.yMm) / length
        /** Esquina y esquina opuesta de la cara izquierda, según la dirección de salida. */
        val left = if (atStart) 3 else 1
        val leftFar = if (atStart) 2 else 0
        val right = if (atStart) 0 else 2
        val rightFar = if (atStart) 1 else 3

        /** Distancia firmada desde el nodo a lo largo del muro. */
        fun along(point: BimPoint2): Double = (point.xMm - node.xMm) * ux + (point.yMm - node.yMm) * uy

        /** El punto queda dentro del margen que este extremo puede moverse. */
        fun admits(point: BimPoint2): Boolean {
            val along = along(point)
            if (kotlin.math.abs(along) >= length / 2.0) return false
            return wall.openingExtents.all { (from, to) ->
                along <= 0.0 || (if (atStart) from >= along else length - to >= along)
            }
        }
    }

    /** Sustituye en las huellas las esquinas de cada nodo de dos muros. */
    fun miter(arms: List<Arm>) {
        arms.groupBy { it.nodeId }.values.forEach { incident ->
            if (incident.size != 2) return@forEach
            val (a, b) = incident.sortedBy { it.wall.wallId.value }
            if (a.wall.bottomMm != b.wall.bottomMm || a.wall.topMm != b.wall.topMm) return@forEach
            val cosine = (a.ux * b.ux + a.uy * b.uy) / (hypot(a.ux, a.uy) * hypot(b.ux, b.uy))
            // Fuera del rango las caras son casi paralelas o el pico es desmesurado.
            if (cosine !in MIN_COSINE..ACUTE_COSINE) return@forEach
            if (a.chosen != b.chosen) {
                butt(if (a.chosen) a else b, if (a.chosen) b else a)
                return@forEach
            }
            // La cara izquierda de un brazo se encuentra con la derecha del otro.
            val first = intersection(
                a.footprint[a.left], a.footprint[a.leftFar], b.footprint[b.right], b.footprint[b.rightFar]
            )
            val second = intersection(
                a.footprint[a.right], a.footprint[a.rightFar], b.footprint[b.left], b.footprint[b.leftFar]
            )
            val limit = MITER_LIMIT * maxOf(a.wall.thicknessMm, b.wall.thicknessMm)
            val fits = listOf(first, second).all { corner ->
                val point = corner.rounded()
                point.distanceTo(a.node) <= limit && a.admits(point) && b.admits(point)
            }
            if (!fits) {
                // Esquina muy aguda: el inglete sería un pico; el muro largo manda y el otro se une a tope.
                if (cosine > MAX_COSINE) {
                    if (a.length >= b.length) butt(a, b) else butt(b, a)
                }
                return@forEach
            }
            a.footprint[a.left] = first
            b.footprint[b.right] = first
            a.footprint[a.right] = second
            b.footprint[b.left] = second
        }
    }

    /** Unión a tope: [main] llega hasta la cara exterior de [other], que termina en la de [main]. */
    private fun butt(main: Arm, other: Arm) {
        val mainIsLeft = other.ux * main.uy - other.uy * main.ux > 0
        val outer = if (mainIsLeft) other.right to other.rightFar else other.left to other.leftFar
        val otherIsLeft = main.ux * other.uy - main.uy * other.ux > 0
        val face = if (otherIsLeft) main.left to main.leftFar else main.right to main.rightFar
        fun cross(arm: Arm, near: Int, far: Int, line: Arm, ends: Pair<Int, Int>) = intersection(
            arm.footprint[near], arm.footprint[far], line.footprint[ends.first], line.footprint[ends.second]
        )
        val mainLeft = cross(main, main.left, main.leftFar, other, outer)
        val mainRight = cross(main, main.right, main.rightFar, other, outer)
        val otherLeft = cross(other, other.left, other.leftFar, main, face)
        val otherRight = cross(other, other.right, other.rightFar, main, face)
        if (!listOf(mainLeft, mainRight).all { main.admits(it.rounded()) } ||
            !listOf(otherLeft, otherRight).all { other.admits(it.rounded()) }
        ) return
        main.footprint[main.left] = mainLeft
        main.footprint[main.right] = mainRight
        other.footprint[other.left] = otherLeft
        other.footprint[other.right] = otherRight
    }

    /** Lado de una huella: vértice y anillo de la arista que empieza en él. */
    class Corner(val point: Bim3ExactPoint, val ring: Int)

    private class Cut(
        val arm: Arm, val from: Bim3ExactPoint, val to: Bim3ExactPoint, val keep: Int
    )

    /** Recorta las huellas de los nodos con tres o más muros. */
    fun trim(arms: List<Arm>, polygons: MutableMap<BimWallId, List<Corner>>) {
        arms.groupBy { it.nodeId }.values.forEach { incident ->
            if (incident.size >= 3) join(incident, polygons)
        }
    }

    /**
     * Une los muros del nodo. Si dos muros principales (los más altos y, a igualdad,
     * los más gruesos) forman esquina, la cierran ellos y los demás mueren contra sus
     * caras. En los demás casos se unen todos a la vez y, si no se puede, por jerarquía.
     */
    private fun join(incident: List<Arm>, polygons: MutableMap<BimWallId, List<Corner>>) {
        val principal = principal(incident)
        if (principal != null && principal.size == 2 &&
            cosine(principal[0], principal[1]) in -ACUTE_COSINE..ACUTE_COSINE &&
            byRank(incident, principal, polygons)
        ) return
        val cuts = cuts(incident)
        if (cuts == null) {
            if (principal != null) byRank(incident, principal, polygons)
            return
        }
        fun cut(source: Map<BimWallId, List<Corner>>): Map<BimWallId, List<Corner>> {
            val result = incident.associate { it.wall.wallId to source.getValue(it.wall.wallId) }
                .toMutableMap()
            cuts.forEach {
                val id = it.arm.wall.wallId
                result[id] = clip(result.getValue(id), it, if (it.arm.atStart) 3 else 1)
            }
            return result
        }
        // La prolongación exterior solo vale si, tras los cortes, todo sigue convexo.
        val closed = cut(outerCorner(incident, polygons))
        polygons.putAll(if (closed.values.all(::convex)) closed else cut(polygons))
    }

    /** Une primero [principal] y lleva los demás contra sus caras; falso si no pudo hacerse. */
    private fun byRank(
        incident: List<Arm>, principal: List<Arm>, polygons: MutableMap<BimWallId, List<Corner>>
    ): Boolean {
        // Un muro solo cede sitio a otro que lo cubre de abajo arriba.
        val bottom = principal.maxOf { it.wall.bottomMm }
        val top = principal.minOf { it.wall.topMm }
        if (incident.any { it.wall.bottomMm < bottom || it.wall.topMm > top }) return false
        val result = LinkedHashMap(polygons)
        if (principal.size >= 3) join(principal, result)
        else if (principal.size == 2) corner(principal.sortedBy { it.wall.wallId.value }, result)
        if (!principal.all { keeps(it, principal, polygons, result) }) return false
        for (other in incident.filter { it !in principal }) {
            for (main in principal) {
                val previous = result.getValue(other.wall.wallId)
                butt(other, listOf(main), result)
                // Cara a cara: si un corte dejaría hueco no se hace, y los demás sí.
                if (!keeps(other, principal, polygons, result)) result[other.wall.wallId] = previous
            }
        }
        incident.forEach { polygons[it.wall.wallId] = result.getValue(it.wall.wallId) }
        return true
    }

    /** Verdadero si lo que ocupaba [arm] sigue ocupado por él o por un muro principal. */
    private fun keeps(
        arm: Arm, principal: List<Arm>, before: Map<BimWallId, List<Corner>>, after: Map<BimWallId, List<Corner>>
    ): Boolean {
        fun ring(source: Map<BimWallId, List<Corner>>, of: Arm) =
            source.getValue(of.wall.wallId).map { it.point.rounded() }
        val covering = (principal + arm).distinct().map { ring(after, it) }.filter { it.size >= 3 }
        return BimRoomGeometry.minus(ring(before, arm), covering)
            .sumOf { abs(BimRoomGeometry.signedArea(it.first())) } < LOST_MM2
    }

    /** Los muros que mandan en el nodo; nulo si todos son iguales en altura y grosor. */
    private fun principal(incident: List<Arm>): List<Arm>? {
        val top = incident.maxOf { it.wall.topMm }
        val tallest = incident.filter { it.wall.topMm == top }
        val bottom = tallest.minOf { it.wall.bottomMm }
        val high = tallest.filter { it.wall.bottomMm == bottom }
        if (high.size < incident.size) return high
        val thickness = incident.maxOf { it.wall.thicknessMm }
        val thickest = incident.filter { it.wall.thicknessMm == thickness }
        return thickest.takeIf { it.size < incident.size }
    }

    /** Inglete entre los dos muros principales de un nodo. */
    private fun corner(pair: List<Arm>, polygons: MutableMap<BimWallId, List<Corner>>) {
        val (a, b) = pair
        if (cosine(a, b) !in MIN_COSINE..ACUTE_COSINE) return
        val first = intersection(
            a.footprint[a.left], a.footprint[a.leftFar], b.footprint[b.right], b.footprint[b.rightFar]
        )
        val second = intersection(
            a.footprint[a.right], a.footprint[a.rightFar], b.footprint[b.left], b.footprint[b.leftFar]
        )
        val limit = MITER_LIMIT * maxOf(a.wall.thicknessMm, b.wall.thicknessMm)
        val fits = listOf(first, second).all { corner ->
            val point = corner.rounded()
            point.distanceTo(a.node) <= limit && a.admits(point) && b.admits(point)
        }
        if (!fits) return
        // El mismo inglete que entre dos muros solos: se mueven las dos esquinas del extremo.
        fun moved(arm: Arm, left: Bim3ExactPoint, right: Bim3ExactPoint) =
            polygons.getValue(arm.wall.wallId).map {
                when (it.point) {
                    arm.footprint[arm.left] -> Corner(left, it.ring)
                    arm.footprint[arm.right] -> Corner(right, it.ring)
                    else -> it
                }
            }
        val result = mapOf(a.wall.wallId to moved(a, first, second), b.wall.wallId to moved(b, second, first))
        if (result.values.all(::convex)) polygons.putAll(result)
    }

    /** Lleva el extremo de [stem] hasta las caras de los muros principales que no siguen su recta. */
    private fun butt(stem: Arm, principal: List<Arm>, polygons: MutableMap<BimWallId, List<Corner>>) {
        var polygon = polygons.getValue(stem.wall.wallId)
        for (main in principal) {
            if (cosine(main, stem) !in -ACUTE_COSINE..ACUTE_COSINE) continue
            val onLeft = main.ux * stem.uy - main.uy * stem.ux > 0
            val from = main.footprint[if (onLeft) main.left else main.right]
            val to = main.footprint[if (onLeft) main.leftFar else main.rightFar]
            val fits = listOf(
                intersection(from, to, stem.footprint[stem.left], stem.footprint[stem.leftFar]),
                intersection(from, to, stem.footprint[stem.right], stem.footprint[stem.rightFar])
            ).all { stem.admits(it.rounded()) }
            if (!fits) continue
            val cut = Cut(stem, from, to, side(from, to, stem.opposite))
            polygon = clip(polygon, cut, if (stem.atStart) 3 else 1)
        }
        polygons[stem.wall.wallId] = polygon
    }

    /**
     * Cierra la esquina exterior cuando entre dos muros contiguos quedan más de
     * 185 grados: ambos se prolongan hasta el corte de sus caras exteriores,
     * salvo que este se aleje demasiado. Devuelve las huellas del nodo.
     */
    private fun outerCorner(
        incident: List<Arm>, source: Map<BimWallId, List<Corner>>
    ): Map<BimWallId, List<Corner>> {
        val polygons = incident.associate { it.wall.wallId to source.getValue(it.wall.wallId) }.toMutableMap()
        val ring = incident.sortedBy { atan2(it.uy, it.ux) }
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            var gap = atan2(b.uy, b.ux) - atan2(a.uy, a.ux)
            if (gap <= 0) gap += 2 * PI
            if (gap < 2 * PI - MAX_GAP) continue
            val corner = intersection(
                a.footprint[a.left], a.footprint[a.leftFar], b.footprint[b.right], b.footprint[b.rightFar]
            )
            val point = corner.rounded()
            val limit = MITER_LIMIT * maxOf(a.wall.thicknessMm, b.wall.thicknessMm)
            if (point.distanceTo(a.node) > limit || !a.admits(point) || !b.admits(point)) continue
            polygons[a.wall.wallId] =
                extend(polygons.getValue(a.wall.wallId), a, a.left, corner, after = true)
            polygons[b.wall.wallId] =
                extend(polygons.getValue(b.wall.wallId), b, b.right, corner, after = false)
        }
        return polygons
    }

    /** Lleva la esquina [index] hasta [corner] y declara el nodo en el testero. */
    private fun extend(
        polygon: List<Corner>, arm: Arm, index: Int, corner: Bim3ExactPoint, after: Boolean
    ): List<Corner> {
        val cap = if (arm.atStart) 3 else 1
        val node = Corner(exact(arm.node), cap)
        return polygon.flatMap {
            if (it.point != arm.footprint[index]) listOf(it)
            else if (after) listOf(Corner(corner, it.ring), node)
            else listOf(node, Corner(corner, it.ring))
        }
    }

    private fun convex(polygon: List<Corner>): Boolean = polygon.indices.all { i ->
        Bim3ExactPoint.orientation(
            polygon[i].point, polygon[(i + 1) % polygon.size].point, polygon[(i + 2) % polygon.size].point
        ) >= 0
    }

    private fun exact(point: BimPoint2): Bim3ExactPoint =
        Bim3ExactPoint.of(BigDecimal.valueOf(point.xMm), BigDecimal.valueOf(point.yMm))

    /** Cortes del nodo, o nulo si debe conservar los testeros perpendiculares. */
    private fun cuts(incident: List<Arm>): List<Cut>? {
        val sorted = incident.sortedBy { it.wall.wallId.value }
        val first = sorted.first().wall
        // Alturas distintas: lo resuelve [join] por jerarquía.
        if (sorted.any { it.wall.bottomMm != first.bottomMm || it.wall.topMm != first.topMm }) return null

        val through = sorted.flatMapIndexed { i, a ->
            sorted.drop(i + 1).filter { b ->
                a.wall.thicknessMm == b.wall.thicknessMm && cosine(a, b) <= STRAIGHT_COSINE
            }.map { a to it }
        }.maxWithOrNull(
            // Manda el elegido; si no, el que ya era un muro entero; si no, el más grueso.
            compareBy<Pair<Arm, Arm>>(
                { it.first.chosen && it.second.chosen },
                { it.first.wall.runId == it.second.wall.runId },
                { it.first.wall.thicknessMm }
            )
        )
        val result = ArrayList<Cut>()
        val others = sorted.filter { it !== through?.first && it !== through?.second }

        if (through != null) {
            val main = through.first
            for (stem in others) {
                if (cosine(main, stem) !in -ACUTE_COSINE..ACUTE_COSINE) return null
                val onLeft = main.ux * stem.uy - main.uy * stem.ux > 0
                val from = main.footprint[if (onLeft) main.left else main.right]
                val to = main.footprint[if (onLeft) main.leftFar else main.rightFar]
                val fits = listOf(
                    intersection(from, to, stem.footprint[stem.left], stem.footprint[stem.leftFar]),
                    intersection(from, to, stem.footprint[stem.right], stem.footprint[stem.rightFar])
                ).all { stem.admits(it.rounded()) }
                if (!fits) return null
                result += Cut(stem, from, to, side(from, to, stem.opposite))
            }
        }

        // Muros contiguos en orden angular antihorario.
        val ring = sorted.sortedBy { atan2(it.uy, it.ux) }
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            if (through != null && (a !in others || b !in others)) continue
            var gap = atan2(b.uy, b.ux) - atan2(a.uy, a.ux)
            if (gap <= 0) gap += 2 * PI
            // A partir de 175 grados los testeros no se solapan de forma apreciable.
            if (gap >= MAX_GAP) continue
            if (cos(gap) > ACUTE_COSINE) return null
            val corner = intersection(
                a.footprint[a.left], a.footprint[a.leftFar], b.footprint[b.right], b.footprint[b.rightFar]
            )
            val point = corner.rounded()
            if (!a.admits(point) || !b.admits(point) || a.along(point) < 0 || b.along(point) < 0) return null
            val node = Bim3ExactPoint.of(
                BigDecimal.valueOf(a.node.xMm), BigDecimal.valueOf(a.node.yMm)
            )
            val forA = Cut(a, node, corner, side(node, corner, a.opposite))
            val forB = Cut(b, node, corner, side(node, corner, b.opposite))
            // Solo se quita a un muro lo que su vecino ya cubre.
            if (!covered(forA, b) || !covered(forB, a)) return null
            result += forA
            result += forB
        }
        return result
    }

    private fun covered(cut: Cut, by: Arm): Boolean {
        val quad = by.footprint
        return clip(cut.arm.footprint.map { Corner(it, 0) }, Cut(cut.arm, cut.from, cut.to, -cut.keep), 0)
            .all { removed ->
                quad.indices.all { i ->
                    Bim3ExactPoint.orientation(quad[i], quad[(i + 1) % quad.size], removed.point) >= 0
                }
            }
    }

    private fun cosine(a: Arm, b: Arm): Double =
        (a.ux * b.ux + a.uy * b.uy) / (hypot(a.ux, a.uy) * hypot(b.ux, b.uy))

    private fun side(from: Bim3ExactPoint, to: Bim3ExactPoint, point: BimPoint2): Int =
        Bim3ExactPoint.orientation(
            from, to, Bim3ExactPoint.of(BigDecimal.valueOf(point.xMm), BigDecimal.valueOf(point.yMm))
        )

    /** Parte del polígono convexo en el lado [Cut.keep] de la recta; sigue siendo convexa. */
    private fun clip(polygon: List<Corner>, cut: Cut, cutRing: Int): List<Corner> {
        val sides = polygon.map { Bim3ExactPoint.orientation(cut.from, cut.to, it.point) * cut.keep }
        val result = ArrayList<Corner>()
        for (i in polygon.indices) {
            val j = (i + 1) % polygon.size
            val here = polygon[i]
            if (sides[i] >= 0) {
                result += Corner(here.point, if (sides[i] == 0 && sides[j] < 0) cutRing else here.ring)
            }
            if (sides[i] * sides[j] < 0) {
                val crossing = intersection(cut.from, cut.to, here.point, polygon[j].point)
                result += Corner(crossing, if (sides[i] > 0) cutRing else here.ring)
            }
        }
        return result
    }

    private fun intersection(
        a: Bim3ExactPoint, b: Bim3ExactPoint, c: Bim3ExactPoint, d: Bim3ExactPoint
    ): Bim3ExactPoint {
        val first = Bim3ExactPoint.line(a, b)
        val second = Bim3ExactPoint.line(c, d)
        return Bim3ExactPoint.reduced(
            first.second * second.third - first.third * second.second,
            first.third * second.first - first.first * second.third,
            first.first * second.second - first.second * second.first
        )
    }
}
