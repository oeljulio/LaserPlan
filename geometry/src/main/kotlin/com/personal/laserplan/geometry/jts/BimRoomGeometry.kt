package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimRoomSeparator
import com.personal.laserplan.geometry.bim.BimPlanRegion
import com.personal.laserplan.geometry.bim.BimPoint2
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.operation.buffer.BufferOp
import org.locationtech.jts.operation.buffer.BufferParameters
import org.locationtech.jts.operation.union.UnaryUnionOp
import org.locationtech.jts.triangulate.polygon.PolygonTriangulator

/** Zona cerrada por caras de muro. Es derivada: no se guarda. */
data class BimRoomFace(
    val outerRing: List<BimPoint2>,
    val holes: List<List<BimPoint2>>,
    val areaMm2: Double,
    val perimeterMm: Double,
    /** Punto seguro dentro de la zona, para anclar el recinto y su etiqueta. */
    val interiorPoint: BimPoint2
)

/** Zonas interiores que dejan los muros unidos de una planta. */
object BimRoomGeometry {
    private val factory = GeometryFactory()

    /** Huecos menores que esto son restos de encuentros, no recintos. */
    private const val MINIMUM_AREA_MM2 = 1.0e5

    /** Sella las grietas de redondeo entre regiones contiguas; no cambia el modelo. */
    private const val SEAM_MM = 0.01

    /** Un resto de resta más fino que esto no es material: es redondeo. */
    private const val SLIVER_MM = 0.05

    /** Media anchura de una línea divisoria y lo que se prolonga para tocar el muro. */
    private const val SEPARATOR_HALF_MM = 0.5
    private const val SEPARATOR_REACH_MM = 2.0

    /** Holgura al descartar por cajas lo que no puede cortar. */
    private const val REACH_MM = 1.0

    /**
     * Restas, triangulaciones y partes comunes ya hechas. Caben de sobra las de un
     * cálculo entero: si no, con muros de capas se descartarían antes de reutilizarse.
     */
    private val differences =
        GeometryMemo<Pair<List<BimPoint2>, List<List<BimPoint2>>>, List<List<List<BimPoint2>>>>(32768)
    private val commons = GeometryMemo<Pair<List<BimPoint2>, List<BimPoint2>>, List<List<BimPoint2>>>(16384)
    /** Recintos ya detectados: la pantalla los pide desde varios sitios. */
    private val detected = GeometryMemo<Pair<List<BimPlanRegion>, List<BimRoomSeparator>>, List<BimRoomFace>>(8)
    private val triangulations =
        GeometryMemo<Pair<List<BimPoint2>, List<List<BimPoint2>>>, List<List<BimPoint2>>>(32768)

    fun faces(regions: List<BimPlanRegion>, separators: List<BimRoomSeparator> = emptyList()): List<BimRoomFace> {
        if (regions.isEmpty()) return emptyList()
        return detected.get(regions.toList() to separators.toList()) { detect(regions, separators) }
    }

    private fun detect(regions: List<BimPlanRegion>, separators: List<BimRoomSeparator>): List<BimRoomFace> {
        val parameters = BufferParameters().apply { joinStyle = BufferParameters.JOIN_MITRE }
        val walls = BufferOp.bufferOp(
            UnaryUnionOp.union(regions.map { polygon(it.outerRing, it.holes) }), SEAM_MM, parameters
        )
        val bounds = walls.envelopeInternal.apply { expandBy(1000.0) }
        var free = factory.toGeometry(bounds).difference(walls)
        if (separators.isNotEmpty()) {
            free = free.difference(UnaryUnionOp.union(separators.map(::strip)))
        }
        return (0 until free.numGeometries)
            .mapNotNull { free.getGeometryN(it) as? Polygon }
            // La zona que toca el marco es el exterior.
            .filter { it.envelopeInternal.minX > bounds.minX && it.area >= MINIMUM_AREA_MM2 }
            .map { face ->
                val inside = face.interiorPoint.coordinate
                BimRoomFace(
                    ring(face.exteriorRing.coordinates),
                    (0 until face.numInteriorRing).map { ring(face.getInteriorRingN(it).coordinates) },
                    face.area,
                    face.length,
                    BimPoint2(inside.x, inside.y)
                )
            }
    }

    private fun strip(line: BimRoomSeparator): Geometry {
        val length = line.start.distanceTo(line.end)
        val ux = (line.end.xMm - line.start.xMm) / length
        val uy = (line.end.yMm - line.start.yMm) / length
        fun at(point: BimPoint2, along: Double, side: Double) = BimPoint2(
            point.xMm + ux * along - uy * side, point.yMm + uy * along + ux * side
        )
        return polygon(
            listOf(
                at(line.start, -SEPARATOR_REACH_MM, SEPARATOR_HALF_MM),
                at(line.start, -SEPARATOR_REACH_MM, -SEPARATOR_HALF_MM),
                at(line.end, SEPARATOR_REACH_MM, -SEPARATOR_HALF_MM),
                at(line.end, SEPARATOR_REACH_MM, SEPARATOR_HALF_MM)
            ),
            emptyList()
        )
    }

    /**
     * Contorno exterior de cada conjunto de muros que cierra alguna zona, en
     * sentido antihorario. Es el borde de un forjado.
     */
    fun shells(regions: List<BimPlanRegion>): List<List<BimPoint2>> {
        if (regions.isEmpty()) return emptyList()
        val parameters = BufferParameters().apply { joinStyle = BufferParameters.JOIN_MITRE }
        // El mismo sellado de grietas que al detectar recintos, y se deshace después:
        // el borde del forjado es la cara exterior del muro, no una centésima más.
        val sealed = BufferOp.bufferOp(
            UnaryUnionOp.union(regions.map { polygon(it.outerRing, it.holes) }), SEAM_MM, parameters
        )
        val union = BufferOp.bufferOp(sealed, -SEAM_MM, parameters)
        val shells = (0 until union.numGeometries).mapNotNull { union.getGeometryN(it) as? Polygon }
            .filter { it.numInteriorRing > 0 }
            .map { factory.createPolygon(it.exteriorRing.coordinates) }
        return shells.filter { shell -> shells.none { it !== shell && it.contains(shell) } }
            .map { shell ->
                val points = ring(shell.exteriorRing.coordinates)
                if (signedArea(points) < 0.0) points.reversed() else points
            }
    }

    /** Contorno de [shells] que contiene [point], o nulo. */
    fun shellAt(shells: List<List<BimPoint2>>, point: BimPoint2): List<BimPoint2>? {
        val target = factory.createPoint(Coordinate(point.xMm, point.yMm))
        return shells.firstOrNull { polygon(it, emptyList()).contains(target) }
    }

    /** Triángulos en sentido antihorario de un contorno simple, aunque sea cóncavo. */
    fun triangles(ring: List<BimPoint2>): List<List<BimPoint2>> {
        val result = PolygonTriangulator.triangulate(polygon(ring, emptyList()))
        return (0 until result.numGeometries).map { index ->
            val points = ring((result.getGeometryN(index) as Polygon).exteriorRing.coordinates)
            if (signedArea(points) < 0.0) points.reversed() else points
        }
    }

    /** Contorno separado [distanceMm] hacia fuera, con esquinas vivas. */
    fun expanded(ring: List<BimPoint2>, distanceMm: Double): List<BimPoint2> {
        if (distanceMm <= 0.0) return ring
        val parameters = BufferParameters().apply { joinStyle = BufferParameters.JOIN_MITRE }
        val grown = BufferOp.bufferOp(polygon(ring, emptyList()), distanceMm, parameters) as Polygon
        val points = ring(grown.exteriorRing.coordinates)
        return if (signedArea(points) < 0.0) points.reversed() else points
    }

    /**
     * [ring] menos [cuts]: cada pieza es su contorno antihorario seguido de sus
     * huecos en sentido horario.
     */
    fun minus(ring: List<BimPoint2>, cuts: List<List<BimPoint2>>): List<List<List<BimPoint2>>> {
        if (cuts.isEmpty()) return listOf(listOf(ring))
        // Lo que no llega a la caja del contorno no le quita nada.
        val minX = ring.minOf { it.xMm } - REACH_MM
        val maxX = ring.maxOf { it.xMm } + REACH_MM
        val minY = ring.minOf { it.yMm } - REACH_MM
        val maxY = ring.maxOf { it.yMm } + REACH_MM
        val near = cuts.filter { cut ->
            cut.any { it.xMm >= minX } && cut.any { it.xMm <= maxX } &&
                cut.any { it.yMm >= minY } && cut.any { it.yMm <= maxY }
        }
        if (near.isEmpty()) return listOf(listOf(if (signedArea(ring) < 0.0) ring.reversed() else ring))
        return differences.get(ring.toList() to near) { subtract(ring, near) }
    }

    /** Olvida las restas guardadas; las pruebas comparan con el cálculo desde cero. */
    internal fun clearCache() {
        differences.clear()
        detected.clear()
        triangulations.clear()
        commons.clear()
        BimPlanUnion.clearCache()
    }

    private fun subtract(ring: List<BimPoint2>, cuts: List<List<BimPoint2>>): List<List<List<BimPoint2>>> {
        val removed = UnaryUnionOp.union(cuts.map { polygon(it, emptyList()) })
        val rest = polygon(ring, emptyList()).difference(removed)
        fun oriented(coordinates: Array<Coordinate>, counter: Boolean): List<BimPoint2> {
            val points = ring(coordinates)
            return if ((signedArea(points) > 0.0) == counter) points else points.reversed()
        }
        return (0 until rest.numGeometries).mapNotNull { rest.getGeometryN(it) as? Polygon }
            .filter { !it.isEmpty && 2.0 * it.area / it.length >= SLIVER_MM }
            .map { piece ->
                listOf(oriented(piece.exteriorRing.coordinates, true)) +
                    (0 until piece.numInteriorRing).map { oriented(piece.getInteriorRingN(it).coordinates, false) }
            }
    }

    /** Triángulos antihorarios de un contorno con huecos. */
    fun triangles(ring: List<BimPoint2>, holes: List<List<BimPoint2>>): List<List<BimPoint2>> =
        triangulations.get(ring.toList() to holes.map { it.toList() }) { triangulate(ring, holes) }

    private fun triangulate(ring: List<BimPoint2>, holes: List<List<BimPoint2>>): List<List<BimPoint2>> {
        val result = PolygonTriangulator.triangulate(polygon(ring, holes))
        return (0 until result.numGeometries).map { index ->
            val points = ring((result.getGeometryN(index) as Polygon).exteriorRing.coordinates)
            if (signedArea(points) < 0.0) points.reversed() else points
        }
    }

    /** Partes comunes de dos contornos simples, en sentido antihorario. */
    fun inset(ring: List<BimPoint2>, distanceMm: Double): List<List<BimPoint2>> {
        val parameters = BufferParameters().apply { joinStyle = BufferParameters.JOIN_MITRE }
        val inner = BufferOp.bufferOp(polygon(ring, emptyList()), -distanceMm, parameters)
        return (0 until inner.numGeometries).mapNotNull { inner.getGeometryN(it) as? Polygon }
            .filter { !it.isEmpty }
            .map { part -> part.exteriorRing.coordinates.dropLast(1).map { BimPoint2(it.x, it.y) } }
    }

    fun common(first: List<BimPoint2>, second: List<BimPoint2>): List<List<BimPoint2>> {
        // Contornos cuyas cajas no llegan a tocarse no comparten nada.
        if (first.maxOf { it.xMm } < second.minOf { it.xMm } - REACH_MM ||
            second.maxOf { it.xMm } < first.minOf { it.xMm } - REACH_MM ||
            first.maxOf { it.yMm } < second.minOf { it.yMm } - REACH_MM ||
            second.maxOf { it.yMm } < first.minOf { it.yMm } - REACH_MM
        ) return emptyList()
        return commons.get(first.toList() to second.toList()) { intersect(first, second) }
    }

    private fun intersect(first: List<BimPoint2>, second: List<BimPoint2>): List<List<BimPoint2>> {
        val shared = polygon(first, emptyList()).intersection(polygon(second, emptyList()))
        return (0 until shared.numGeometries).mapNotNull { shared.getGeometryN(it) as? Polygon }
            .filter { !it.isEmpty && it.area >= 1.0 }
            .map {
                val points = ring(it.exteriorRing.coordinates)
                if (signedArea(points) < 0.0) points.reversed() else points
            }
    }

    fun signedArea(ring: List<BimPoint2>): Double = ring.indices.sumOf {
        val a = ring[it]
        val b = ring[(it + 1) % ring.size]
        a.xMm * b.yMm - b.xMm * a.yMm
    } / 2.0

    /**
     * Superficie construida: la encerrada por la cara exterior de cada conjunto
     * de muros que cierra alguna zona, muros incluidos.
     */
    fun builtAreaMm2(regions: List<BimPlanRegion>): Double {
        if (regions.isEmpty()) return 0.0
        val union = UnaryUnionOp.union(regions.map { polygon(it.outerRing, it.holes) })
        val shells = (0 until union.numGeometries).mapNotNull { union.getGeometryN(it) as? Polygon }
            .filter { it.numInteriorRing > 0 }
            .map { factory.createPolygon(it.exteriorRing.coordinates) }
        // Un edificio dentro del patio de otro ya está contado.
        return shells.filter { shell -> shells.none { it !== shell && it.contains(shell) } }.sumOf { it.area }
    }

    /**
     * Punto del contorno de las zonas más cercano a [point]: una esquina si está
     * a menos de [toleranceMm] y, si no, la cara. Nulo si no hay nada cerca.
     */
    fun snapToBoundary(faces: List<BimRoomFace>, point: BimPoint2, toleranceMm: Double): BimPoint2? {
        val rings = faces.flatMap { listOf(it.outerRing) + it.holes }
        rings.flatten().filter { it.distanceTo(point) <= toleranceMm }
            .minByOrNull { it.distanceTo(point) }?.let { return it }
        return rings.flatMap { ring -> ring.indices.map { ring[it] to ring[(it + 1) % ring.size] } }
            .map { (a, b) ->
                val dx = b.xMm - a.xMm
                val dy = b.yMm - a.yMm
                val t = (((point.xMm - a.xMm) * dx + (point.yMm - a.yMm) * dy) / (dx * dx + dy * dy))
                    .coerceIn(0.0, 1.0)
                BimPoint2(a.xMm + dx * t, a.yMm + dy * t)
            }
            .filter { it.distanceTo(point) <= toleranceMm }
            .minByOrNull { it.distanceTo(point) }
    }

    /** Zona que contiene [point]; nulo si está fuera o sobre un muro. */
    fun faceAt(faces: List<BimRoomFace>, point: BimPoint2): BimRoomFace? {
        val target = factory.createPoint(Coordinate(point.xMm, point.yMm))
        return faces.firstOrNull { polygon(it.outerRing, it.holes).contains(target) }
    }

    private fun ring(coordinates: Array<Coordinate>) = coordinates.dropLast(1).map { BimPoint2(it.x, it.y) }

    private fun polygon(outer: List<BimPoint2>, holes: List<List<BimPoint2>>): Geometry {
        fun closed(points: List<BimPoint2>) = factory.createLinearRing(
            (points + points.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray()
        )
        return factory.createPolygon(closed(outer), holes.map(::closed).toTypedArray())
    }

    /** Contorno exterior de la unión de [rings]; si quedan trozos sueltos, el mayor. */
    fun merged(rings: List<List<BimPoint2>>): List<BimPoint2> {
        // Medio milímetro de holgura cose las costuras entre peldaños girados.
        val parameters = BufferParameters().apply { joinStyle = BufferParameters.JOIN_MITRE }
        val union = BufferOp.bufferOp(
            BufferOp.bufferOp(UnaryUnionOp.union(rings.map { polygon(it, emptyList()) }), 0.5, parameters),
            -0.5, parameters
        )
        val largest = (0 until union.numGeometries).map { union.getGeometryN(it) }
            .filterIsInstance<Polygon>().maxByOrNull { it.area } ?: return rings.first()
        return largest.exteriorRing.coordinates.dropLast(1)
            .map { BimPoint2(Math.round(it.x * 10.0) / 10.0, Math.round(it.y * 10.0) / 10.0) }
    }

    /** Parte de [required] que [hole] no abre, en mm². */
    fun uncoveredArea(required: List<List<BimPoint2>>, hole: List<BimPoint2>): Double =
        UnaryUnionOp.union(required.map { polygon(it, emptyList()) })
            .difference(polygon(hole, emptyList())).area
}
