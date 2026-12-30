package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimPoint2
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.index.strtree.STRtree
import java.util.PriorityQueue

/** Orden de pintado de caras planas que no se atraviesan, de la más lejana a la más cercana. */
object BimDepthOrder {
    /**
     * [rings] es un contorno y sus huecos en el plano del dibujo; [depth] da, en un punto de
     * ese plano, lo cerca que está la cara del observador (mayor es más cerca).
     */
    class Face(val rings: List<List<BimPoint2>>, val depth: (BimPoint2) -> Double)

    private val factory = GeometryFactory()

    private fun ring(points: List<BimPoint2>) = factory.createLinearRing(
        (points + points.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray()
    )

    private fun polygon(rings: List<List<BimPoint2>>): Polygon =
        factory.createPolygon(ring(rings.first()), rings.drop(1).map(::ring).toTypedArray())

    /**
     * Índices de [faces] en orden de pintado. Cada pareja que se solapa en el dibujo se compara
     * en un punto común; si hubiera un ciclo, sigue la más lejana.
     */
    fun backToFront(faces: List<Face>): List<Int> {
        val shapes = faces.map { polygon(it.rings) }
        val index = STRtree()
        shapes.forEachIndexed { i, shape -> index.insert(shape.envelopeInternal, i) }
        val after = Array(faces.size) { ArrayList<Int>() }
        val waiting = IntArray(faces.size)
        shapes.indices.forEach { a ->
            index.query(shapes[a].envelopeInternal).map { it as Int }.filter { it > a }.sorted().forEach next@{ b ->
                val shared = runCatching { shapes[a].intersection(shapes[b]) }.getOrNull() ?: return@next
                if (shared.area <= 1.0) return@next
                val point = shared.interiorPoint.coordinate.let { BimPoint2(it.x, it.y) }
                val da = faces[a].depth(point)
                val db = faces[b].depth(point)
                if (da < db - 0.5) { after[a] += b; waiting[b]++ }
                else if (db < da - 0.5) { after[b] += a; waiting[a]++ }
            }
        }
        val far = faces.indices.map { i -> faces[i].depth(faces[i].rings.first().first()) }
        val order = compareBy<Int> { far[it] }.thenBy { it }
        val ready = PriorityQueue(order)
        faces.indices.filter { waiting[it] == 0 }.forEach { ready.add(it) }
        val left = faces.indices.toSortedSet(order)
        val result = ArrayList<Int>(faces.size)
        while (left.isNotEmpty()) {
            val next = ready.poll() ?: left.first()
            if (!left.remove(next)) continue
            result += next
            after[next].forEach { if (--waiting[it] == 0 && it in left) ready.add(it) }
        }
        return result
    }
}
