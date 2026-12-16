package com.personal.laserplan.geometry

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pruebas del motor RAW_UNION: unión sólida de perfiles, propietarios únicos,
 * contornos atribuidos, determinismo, invariancia y precisión explícita.
 */
class WallJoinGeometryTest {

    private fun resolveSuccess(
        snapshot: Map<GeometryId, GeometryElement>,
        options: WallJoinOptions = WallJoinOptions()
    ): WallJoinGeometry {
        val result = WallJoinResolver.resolve(snapshot, options)
        assertTrue(
            result is WallJoinResult.Success,
            "Se esperaba Success, obtenido: $result"
        )
        return (result as WallJoinResult.Success).geometry
    }

    private fun segmentMidpointOnBoundary(
        segment: Segment,
        geometry: WallJoinGeometry
    ): Boolean {
        val midpoint = Point2D(
            (segment.start.x + segment.end.x) / 2.0,
            (segment.start.y + segment.end.y) / 2.0
        )
        for (loop in geometry.boundaryLoops) {
            for (i in loop.points.indices) {
                val a = loop.points[i]
                val b = loop.points[(i + 1) % loop.points.size]
                val distance = PlanGeometry.distancePointToSegment(
                    midpoint,
                    Segment(a, b)
                )
                if (distance <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM) return true
            }
        }
        return false
    }

    private fun assertSelectionSegmentsFollowUnionBoundary(
        snapshot: Map<GeometryId, GeometryElement>,
        geometry: WallJoinGeometry
    ) {
        val walls = snapshot.values.filterIsInstance<WallElement>().sortedBy { it.id.value }
        assertTrue(walls.isNotEmpty())
        val before = geometry.copy()
        for (wall in walls) {
            val segments = geometry.boundarySegmentsForWall(wall.id)
            assertTrue(
                segments.isNotEmpty(),
                "La pared ${wall.id.value} debe tener tramos visibles seleccionables"
            )
            for (segment in segments) {
                assertTrue(
                    segmentMidpointOnBoundary(segment, geometry),
                    "La selección de ${wall.id.value} no debe dibujar aristas internas fuera de la frontera de la unión"
                )
            }
            for (other in walls) {
                if (other.id == wall.id) continue
                val otherOutline = geometry.outlineFor(other.id)
                for (segment in segments) {
                    val midpoint = Point2D(
                        (segment.start.x + segment.end.x) / 2.0,
                        (segment.start.y + segment.end.y) / 2.0
                    )
                    if (otherOutline != null && otherOutline.polygons.isNotEmpty()) {
                        assertFalse(
                            otherOutline.distanceToBoundary(midpoint) > GeometryTolerances.JOIN_BOUNDARY_MATCH_MM &&
                                otherOutline.contains(midpoint),
                            "El resaltado de ${wall.id.value} no debe atravesar el interior de ${other.id.value}"
                        )
                    }
                }
            }
        }
        assertEquals(before, geometry, "La consulta de selección no altera la geometría derivada")
    }

    private fun cross(a: Point2D, b: Point2D): Double =
        a.x * b.y - a.y * b.x

    private fun polar(lenMm: Double, deg: Double): Point2D {
        val radians = Math.toRadians(deg)
        return Point2D(lenMm * cos(radians), lenMm * sin(radians))
    }

    /**
     * Intersección de las caras exteriores para dos direcciones salientes.
     * Ordena las direcciones para que uA->uB sea antihorario y usa la cara
     * derecha de A y la izquierda de B como caras exteriores.
     */
    private fun expectedOuterCorner(
        vertex: Point2D,
        uA: Point2D,
        halfA: Double,
        uB: Point2D,
        halfB: Double
    ): Point2D {
        var a = uA
        var b = uB
        var hA = halfA
        var hB = halfB
        var denominator = cross(a, b)
        if (denominator < 0.0) {
            val swapU = a
            a = b
            b = swapU
            val swapH = hA
            hA = hB
            hB = swapH
            denominator = -denominator
        }
        val normalA = Point2D(a.y, -a.x)
        val normalB = Point2D(-b.y, b.x)
        val offsetA = Point2D(normalA.x * hA, normalA.y * hA)
        val offsetB = Point2D(normalB.x * hB, normalB.y * hB)
        val delta = Point2D(offsetB.x - offsetA.x, offsetB.y - offsetA.y)
        val tA = cross(delta, b) / denominator
        return Point2D(
            vertex.x + offsetA.x + a.x * tA,
            vertex.y + offsetA.y + a.y * tA
        )
    }

    private fun assertBoundaryLoopsClosedAndSimple(geometry: WallJoinGeometry) {
        for (loop in geometry.boundaryLoops) {
            val points = loop.points
            assertTrue(points.size >= 3)
            for (i in points.indices) {
                val next = points[(i + 1) % points.size]
                assertTrue(
                    points[i].distanceTo(next) > GeometryTolerances.GEOMETRIC_EPSILON,
                    "El contorno debe ser continuo, sin vértices consecutivos duplicados"
                )
            }
            for (i in points.indices) {
                val a = points[i]
                val b = points[(i + 1) % points.size]
                for (j in i + 2 until points.size) {
                    if (i == 0 && j == points.size - 1) continue
                    val c = points[j]
                    val d = points[(j + 1) % points.size]
                    assertTrue(
                        PlanGeometry.segmentIntersection(Segment(a, b), Segment(c, d)) == null,
                        "El contorno no debe auto-intersectarse"
                    )
                }
            }
        }
    }

    private fun pruneCollinearCorners(points: List<Point2D>): List<Point2D> {
        var current = points
        var changed = true
        while (changed && current.size > 3) {
            changed = false
            val next = ArrayList<Point2D>(current.size)
            for (i in current.indices) {
                val a = current[(i - 1 + current.size) % current.size]
                val b = current[i]
                val c = current[(i + 1) % current.size]
                val abx = b.x - a.x
                val aby = b.y - a.y
                val bcx = c.x - b.x
                val bcy = c.y - b.y
                val crossValue = abx * bcy - aby * bcx
                val dotValue = abx * bcx + aby * bcy
                val scale = max(
                    1.0,
                    sqrt((abx * abx + aby * aby) * (bcx * bcx + bcy * bcy))
                )
                if (abs(crossValue) <= 1e-6 * scale && dotValue >= 0.0) {
                    changed = true
                } else {
                    next.add(b)
                }
            }
            if (next.size < 3) break
            current = next
        }
        return current
    }

    private fun assertCleanThreeWallVertex(
        geometry: WallJoinGeometry,
        vertex: Point2D,
        wallIds: Collection<GeometryId>
    ): List<Point2D> {
        assertBoundaryLoopsClosedAndSimple(geometry)
        assertTrue(geometry.diagnostics.isEmpty())
        assertEquals(1, geometry.boundaryLoops.size)
        val loop = geometry.boundaryLoops.single()
        assertFalse(loop.isHole)
        assertTrue(loop.wallIds.containsAll(wallIds))
        assertTrue(
            loop.points.none {
                it.distanceTo(vertex) <= GeometryTolerances.GEOMETRIC_EPSILON
            },
            "El eje del vértice no debe quedar expuesto como muesca o cuadro cortado"
        )
        val corners = pruneCollinearCorners(loop.points)
        assertEquals(9, corners.size, "Tres paredes deben dejar 9 esquinas exteriores limpias")
        assertTrue(geometry.outlines.all { it.polygons.isNotEmpty() && it.areaMm2() > 0.0 })
        return corners
    }

    private fun assertCleanMultiWallVertex(
        geometry: WallJoinGeometry,
        vertex: Point2D,
        wallIds: Collection<GeometryId>,
        wallCount: Int
    ): List<Point2D> {
        assertBoundaryLoopsClosedAndSimple(geometry)
        assertTrue(geometry.diagnostics.isEmpty())
        assertEquals(1, geometry.boundaryLoops.size)
        val loop = geometry.boundaryLoops.single()
        assertFalse(loop.isHole)
        assertTrue(loop.wallIds.containsAll(wallIds))
        assertTrue(
            loop.points.none {
                it.distanceTo(vertex) <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
            },
            "El eje del vértice no debe quedar expuesto como muesca en la cara exterior"
        )
        val corners = pruneCollinearCorners(loop.points)
        assertEquals(
            3 * wallCount,
            corners.size,
            "$wallCount paredes deben dejar ${3 * wallCount} esquinas exteriores limpias"
        )
        assertTrue(geometry.outlines.all { it.polygons.isNotEmpty() && it.areaMm2() > 0.0 })
        return corners
    }

    private fun assertCornersMatch(
        expected: List<Point2D>,
        actual: List<Point2D>,
        toleranceMm: Double = 0.25
    ) {
        for (point in expected) {
            assertTrue(
                actual.any { it.distanceTo(point) <= toleranceMm },
                "Falta la esquina $point en el contorno limpio"
            )
        }
    }

    private fun assertObliqueMiterCorner(
        vertex: Point2D,
        farA: Point2D,
        thicknessA: Double,
        farB: Point2D,
        thicknessB: Double,
        expectedArea: Double
    ) {
        val model = GeometryModel()
        val wallAId = FloorPlan.createWallAt(model, vertex, farA, thicknessA)
        val wallBId = FloorPlan.createWallAt(model, vertex, farB, thicknessB)
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertBoundaryLoopsClosedAndSimple(geometry)
        assertTrue(geometry.diagnostics.isEmpty())
        assertEquals(1, geometry.boundaryLoops.size)
        assertFalse(geometry.boundaryLoops.single().isHole)
        assertEquals(expectedArea, geometry.unionAreaMm2!!, 0.5)
        assertEquals(expectedArea, geometry.totalAreaMm2, 0.5)

        val lengthA = vertex.distanceTo(farA)
        val lengthB = vertex.distanceTo(farB)
        assertEquals(lengthA * thicknessA, geometry.outlineFor(wallAId)!!.areaMm2(), 0.5)
        assertEquals(lengthB * thicknessB, geometry.outlineFor(wallBId)!!.areaMm2(), 0.5)

        val uA = Point2D(
            (farA.x - vertex.x) / lengthA,
            (farA.y - vertex.y) / lengthA
        )
        val uB = Point2D(
            (farB.x - vertex.x) / lengthB,
            (farB.y - vertex.y) / lengthB
        )
        val outerCorner = expectedOuterCorner(
            vertex,
            uA,
            thicknessA / 2.0,
            uB,
            thicknessB / 2.0
        )
        assertTrue(
            geometry.outlines.any { it.contains(outerCorner) },
            "La intersección de caras exteriores debe pertenecer a la unión"
        )
        assertTrue(
            geometry.boundaryLoops.single().points.any {
                it.distanceTo(outerCorner) <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
            },
            "El contorno debe pasar por la intersección de las caras exteriores"
        )
        assertTrue(
            geometry.boundaryLoops.single().points.none {
                it.distanceTo(vertex) <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
            },
            "El vértice del eje no debe quedar como muesca en el contorno"
        )
        assertTrue(
            geometry.boundaryLoops.single().wallIds.containsAll(setOf(wallAId, wallBId))
        )
    }

    private fun signedDoubleArea(points: List<Point2D>): Double {
        var sum = 0.0
        for (i in points.indices) {
            val j = (i + 1) % points.size
            sum += points[i].x * points[j].y - points[j].x * points[i].y
        }
        return sum
    }

    private fun assertInvariants(
        snapshot: Map<GeometryId, GeometryElement>,
        geometry: WallJoinGeometry
    ) {
        val visibleWalls = snapshot.values.filterIsInstance<WallElement>().filter { it.visible }
        assertEquals(visibleWalls.size, geometry.outlines.size, "Debe haber un outline por pared visible")
        assertEquals(
            visibleWalls.map { it.id }.toSet(),
            geometry.outlines.map { it.wallId }.toSet(),
            "Deben conservarse todos los wallId"
        )
        val unionArea = assertNotNull(geometry.unionAreaMm2, "Success debe exponer unionAreaMm2")
        assertEquals(unionArea, geometry.totalAreaMm2, 1e-2, "Suma de propietarios = área de unión")
        assertFalse(geometry.isFallback, "Success no debe ser fallback")
        for (outline in geometry.outlines) {
            assertTrue(
                outline.areaMm2() <= unionArea + 1e-3,
                "El propietario ${outline.wallId} excede la unión: ${outline.areaMm2()} > $unionArea"
            )
            for (polygon in outline.polygons) {
                assertTrue(polygon.areaMm2() >= 0.0)
                assertTrue(
                    signedDoubleArea(polygon.exterior) > 0.0,
                    "El exterior de ${outline.wallId} debe ser CCW"
                )
                for (hole in polygon.holes) {
                    assertTrue(
                        signedDoubleArea(hole) < 0.0,
                        "Los agujeros de ${outline.wallId} deben ser CW"
                    )
                }
            }
        }
        assertTrue(geometry.boundaryLoops.isNotEmpty(), "Debe haber contornos de unión")
        for (loop in geometry.boundaryLoops) {
            assertTrue(loop.points.size >= 3)
            assertTrue(loop.wallIds.isNotEmpty(), "Cada bucle debe tener al menos una pared propietaria")
        }
        // Todos los bucles referencian paredes existentes.
        val wallIds = visibleWalls.map { it.id }.toSet()
        for (loop in geometry.boundaryLoops) {
            assertTrue(loop.wallIds.all { it in wallIds })
        }
    }

    @Test
    fun tExacta200_100_200RecortaRamaYConservaPropietarios() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branchId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertEquals(1, geometry.boundaryLoops.size)
        assertEquals(1, geometry.boundaryLoops.count { !it.isHole })
        assertEquals(710_000.0, geometry.unionAreaMm2!!, 0.1)
        assertEquals(710_000.0, geometry.totalAreaMm2, 0.1)
        assertEquals(3, geometry.outlines.size)
        val branch = geometry.outlineFor(branchId)!!
        assertTrue(branch.polygons.isNotEmpty())
        assertTrue(branch.polygons.flatMap { it.exterior }.all { it.y >= 100.0 - 1e-6 })
        assertEquals(1100.0 * 100.0, branch.areaMm2(), 0.1)
        assertTrue(geometry.diagnostics.isEmpty())
    }

    @Test
    fun cruzDeEspesoresDistintosEsValidaYSinSolapes() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, -1000.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertEquals(1, geometry.boundaryLoops.size)
        assertEquals(800_000.0, geometry.unionAreaMm2!!, 0.1)
        assertEquals(4, geometry.outlines.size)
    }

    @Test
    fun yDeTresRamasRellenaElCentroSinHueco() {
        val model = GeometryModel()
        fun polar(len: Double, deg: Double): Point2D {
            val r = Math.toRadians(deg)
            return Point2D(len * cos(r), len * sin(r))
        }
        val c = Point2D(0.0, 0.0)
        FloorPlan.createWallAt(model, c, polar(1200.0, 0.0), 200.0)
        FloorPlan.createWallAt(model, c, polar(1200.0, 120.0), 200.0)
        FloorPlan.createWallAt(model, c, polar(1200.0, 240.0), 200.0)
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertEquals(702_679.507, geometry.unionAreaMm2!!, 0.5)
        assertEquals(3, geometry.outlines.size)
        assertEquals(1, geometry.boundaryLoops.size)
        assertTrue(geometry.boundaryLoops.single().wallIds.size >= 2)
        // El centro debe estar cubierto por algún propietario (no queda hueco).
        assertTrue(geometry.outlines.any { it.contains(Point2D(0.0, 0.0)) })
    }

    @Test
    fun yConAngulosDesigualesEsValida() {
        val model = GeometryModel()
        fun polar(len: Double, deg: Double): Point2D {
            val r = Math.toRadians(deg)
            return Point2D(len * cos(r), len * sin(r))
        }
        val c = Point2D(0.0, 0.0)
        FloorPlan.createWallAt(model, c, polar(1400.0, 0.0), 200.0)
        FloorPlan.createWallAt(model, c, polar(1100.0, 100.0), 200.0)
        FloorPlan.createWallAt(model, c, polar(900.0, 240.0), 200.0)
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertEquals(662_195.8, geometry.unionAreaMm2!!, 0.5)
        assertEquals(1, geometry.boundaryLoops.size)
    }

    @Test
    fun yInvertidaConEspesoresDesigualesCierraVerticeSinCuadroCortado() {
        val cases = listOf(
            listOf(200.0, 100.0, 100.0, 475_857.9),
            listOf(100.0, 200.0, 200.0, 588_357.9),
            listOf(200.0, 150.0, 150.0, 588_786.8)
        )
        for (case in cases) {
            val stemT = case[0]
            val leftT = case[1]
            val rightT = case[2]
            val expectedArea = case[3]
            val model = GeometryModel()
            val center = Point2D(0.0, 0.0)
            val stemId = FloorPlan.createWallAt(model, center, polar(1200.0, 90.0), stemT)
            val leftId = FloorPlan.createWallAt(model, center, polar(1200.0, 225.0), leftT)
            val rightId = FloorPlan.createWallAt(model, center, polar(1200.0, 315.0), rightT)
            val snapshot = model.snapshot()
            val original = LinkedHashMap(snapshot)
            val geometry = resolveSuccess(snapshot)
            assertInvariants(snapshot, geometry)
            val corners = assertCleanThreeWallVertex(
                geometry,
                center,
                listOf(stemId, leftId, rightId)
            )
            assertEquals(expectedArea, geometry.unionAreaMm2!!, 0.5)
            assertEquals(expectedArea, geometry.totalAreaMm2, 0.5)
            if (stemT == 200.0 && leftT == 100.0 && rightT == 100.0) {
                assertCornersMatch(
                    listOf(
                        Point2D(100.0, -29.289),
                        Point2D(-100.0, -29.289),
                        Point2D(0.0, -70.711)
                    ),
                    corners
                )
            }
            val gridGeometry = resolveSuccess(
                snapshot,
                WallJoinOptions(precisionGridMm = 0.1)
            )
            assertInvariants(snapshot, gridGeometry)
            assertCleanThreeWallVertex(
                gridGeometry,
                center,
                listOf(stemId, leftId, rightId)
            )
            assertEquals(original, snapshot)
        }
    }

    @Test
    fun yInvertidaAngulosEspesoresOrientacionesYReflejoConservanContorno() {
        val rays = listOf(
            Triple(1300.0, 95.0, 250.0),
            Triple(1100.0, 220.0, 100.0),
            Triple(900.0, 325.0, 175.0)
        )
        fun build(
            vertex: Point2D,
            transform: (Point2D) -> Point2D,
            reverse: (Int) -> Boolean,
            order: List<Int>
        ): Pair<GeometryModel, Map<Int, GeometryId>> {
            val model = GeometryModel()
            val transformedVertex = transform(vertex)
            val ids = LinkedHashMap<Int, GeometryId>()
            for (index in order) {
                val ray = rays[index]
                val far = transform(polar(ray.first, ray.second))
                val start = if (reverse(index)) far else transformedVertex
                val end = if (reverse(index)) transformedVertex else far
                ids[index] = FloorPlan.createWallAt(model, start, end, ray.third)
            }
            return model to ids
        }

        val center = Point2D(0.0, 0.0)
        val (baselineModel, baselineIds) = build(center, { it }, { false }, listOf(0, 1, 2))
        val baselineSnapshot = baselineModel.snapshot()
        val baseline = resolveSuccess(baselineSnapshot)
        assertInvariants(baselineSnapshot, baseline)
        val baselineCorners = assertCleanThreeWallVertex(
            baseline,
            center,
            baselineIds.values
        )

        val (reversedModel, reversedIds) = build(center, { it }, { true }, listOf(2, 0, 1))
        val reversedSnapshot = reversedModel.snapshot()
        val reversed = resolveSuccess(reversedSnapshot)
        assertInvariants(reversedSnapshot, reversed)
        val reversedCorners = assertCleanThreeWallVertex(
            reversed,
            center,
            reversedIds.values
        )
        assertEquals(baseline.unionAreaMm2!!, reversed.unionAreaMm2!!, 0.5)
        assertCornersMatch(baselineCorners, reversedCorners)

        val transform: (Point2D) -> Point2D = { p ->
            Point2D(-p.x + 400.0, p.y - 250.0)
        }
        val transformedCenter = transform(center)
        val (reflectedModel, reflectedIds) = build(
            center,
            transform,
            { it == 0 || it == 2 },
            listOf(1, 2, 0)
        )
        val reflectedSnapshot = reflectedModel.snapshot()
        val reflected = resolveSuccess(reflectedSnapshot)
        assertInvariants(reflectedSnapshot, reflected)
        val reflectedCorners = assertCleanThreeWallVertex(
            reflected,
            transformedCenter,
            reflectedIds.values
        )
        assertEquals(baseline.unionAreaMm2!!, reflected.unionAreaMm2!!, 0.5)
        assertCornersMatch(
            baselineCorners.map(transform),
            reflectedCorners
        )
    }

    @Test
    fun unionesDeTresParedesConAngulosRecto45YOblicuosNoDejanMordiscos() {
        fun build(
            angles: List<Double>,
            thicknesses: List<Double>,
            lengths: List<Double>
        ): Pair<Map<GeometryId, GeometryElement>, List<GeometryId>> {
            val model = GeometryModel()
            val center = Point2D(0.0, 0.0)
            val ids = angles.indices.map { index ->
                FloorPlan.createWallAt(
                    model,
                    center,
                    polar(lengths[index], angles[index]),
                    thicknesses[index]
                )
            }
            return model.snapshot() to ids
        }
        val cases = listOf(
            Triple(listOf(0.0, 45.0, 90.0), listOf(200.0, 200.0, 200.0), listOf(1500.0, 1400.0, 1300.0)),
            Triple(listOf(0.0, 45.0, 90.0), listOf(100.0, 200.0, 300.0), listOf(1500.0, 1400.0, 1300.0)),
            Triple(listOf(0.0, 45.0, 90.0), listOf(300.0, 200.0, 100.0), listOf(1300.0, 1400.0, 1500.0)),
            Triple(listOf(0.0, 90.0, 135.0), listOf(200.0, 200.0, 200.0), listOf(1500.0, 1400.0, 1300.0)),
            Triple(listOf(0.0, 30.0, 150.0), listOf(200.0, 200.0, 200.0), listOf(1400.0, 1100.0, 1200.0)),
            Triple(listOf(0.0, 100.0, 240.0), listOf(250.0, 100.0, 175.0), listOf(1100.0, 1500.0, 900.0))
        )
        for ((angles, thicknesses, lengths) in cases) {
            val (snapshot, ids) = build(angles, thicknesses, lengths)
            val original = LinkedHashMap(snapshot)
            for (options in listOf(WallJoinOptions(), WallJoinOptions(precisionGridMm = 0.1))) {
                val geometry = resolveSuccess(snapshot, options)
                assertInvariants(snapshot, geometry)
                assertCleanMultiWallVertex(geometry, Point2D(0.0, 0.0), ids, 3)
            }
            assertEquals(original, snapshot)
        }
    }

    @Test
    fun unionesDeMasDeTresParedesNoDejanMordiscos() {
        fun build(
            angles: List<Double>,
            thicknesses: List<Double>,
            lengths: List<Double>
        ): Pair<Map<GeometryId, GeometryElement>, List<GeometryId>> {
            val model = GeometryModel()
            val center = Point2D(0.0, 0.0)
            val ids = angles.indices.map { index ->
                FloorPlan.createWallAt(
                    model,
                    center,
                    polar(lengths[index], angles[index]),
                    thicknesses[index % thicknesses.size]
                )
            }
            return model.snapshot() to ids
        }
        val cases = listOf(
            Triple(listOf(0.0, 45.0, 90.0, 135.0), listOf(200.0), listOf(1200.0, 1150.0, 1100.0, 1050.0)),
            Triple(listOf(0.0, 60.0, 180.0, 240.0), listOf(200.0, 100.0, 300.0), listOf(1300.0, 1000.0, 1200.0, 900.0)),
            Triple(listOf(0.0, 90.0, 180.0, 270.0), listOf(200.0), listOf(1200.0, 1100.0, 1300.0, 1000.0)),
            Triple(listOf(0.0, 30.0, 120.0, 250.0), listOf(150.0, 250.0, 200.0), listOf(1100.0, 1250.0, 900.0, 1400.0))
        )
        for ((angles, thicknesses, lengths) in cases) {
            val (snapshot, ids) = build(angles, thicknesses, lengths)
            val original = LinkedHashMap(snapshot)
            for (options in listOf(WallJoinOptions(), WallJoinOptions(precisionGridMm = 0.1))) {
                val geometry = resolveSuccess(snapshot, options)
                assertInvariants(snapshot, geometry)
                assertCleanMultiWallVertex(geometry, Point2D(0.0, 0.0), ids, 4)
            }
            assertEquals(original, snapshot)
        }
    }

    @Test
    fun verticeOblicuoTresParedesConRejillaGrusaMantieneUnionValida() {
        val model = GeometryModel()
        val center = Point2D(0.0, 0.0)
        val ids = listOf(
            FloorPlan.createWallAt(model, center, polar(1200.0, 0.0), 200.0),
            FloorPlan.createWallAt(model, center, polar(1000.0, 100.0), 200.0),
            FloorPlan.createWallAt(model, center, polar(1400.0, 240.0), 200.0)
        )
        val snapshot = model.snapshot()
        val original = LinkedHashMap(snapshot)
        val floating = resolveSuccess(snapshot)
        assertInvariants(snapshot, floating)
        assertCleanMultiWallVertex(floating, center, ids, 3)
        val gridGeometry = resolveSuccess(
            snapshot,
            WallJoinOptions(precisionGridMm = 0.1)
        )
        assertInvariants(snapshot, gridGeometry)
        assertCleanMultiWallVertex(gridGeometry, center, ids, 3)
        assertEquals(original, snapshot)
    }

    @Test
    fun verticeCuatroParedesOblicuoConRejillaGrusaDevuelveFallbackExplicito() {
        val model = GeometryModel()
        val center = Point2D(0.0, 0.0)
        val angles = listOf(0.0, 20.0, 160.0, 280.0)
        val thicknesses = listOf(50.0, 150.0, 250.0, 50.0)
        val lengths = listOf(800.0, 950.0, 1100.0, 1250.0)
        val ids = angles.indices.map { index ->
            FloorPlan.createWallAt(
                model,
                center,
                polar(lengths[index], angles[index]),
                thicknesses[index]
            )
        }
        val snapshot = model.snapshot()
        val original = LinkedHashMap(snapshot)
        val floating = resolveSuccess(snapshot)
        assertInvariants(snapshot, floating)
        assertBoundaryLoopsClosedAndSimple(floating)
        assertTrue(floating.diagnostics.isEmpty())
        assertTrue(
            floating.boundaryLoops.flatMap { it.points }.none {
                it.distanceTo(center) <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
            },
            "El overlay flotante no debe exponer el eje del vértice"
        )
        assertTrue(ids.all { id -> floating.outlineFor(id)?.areaMm2() ?: 0.0 > 0.0 })
        val result = WallJoinResolver.resolve(
            snapshot,
            WallJoinOptions(precisionGridMm = 0.1)
        )
        assertTrue(result is WallJoinResult.Failure)
        val failure = result as WallJoinResult.Failure
        assertTrue(
            failure.diagnostics.any {
                it.code == WallJoinDiagnosticCode.INVALID_OUTPUT_GEOMETRY
            }
        )
        assertTrue(failure.fallback.isFallback)
        assertTrue(failure.fallback.unionAreaMm2 == null)
        assertEquals(original, snapshot)
    }

    @Test
    fun yInvertidaConservaHuecosYAtribucionTrasInvertirEjes() {
        val model = GeometryModel()
        val center = Point2D(0.0, 0.0)
        val stemId = FloorPlan.createWallAt(model, center, polar(1200.0, 90.0), 200.0)
        val leftId = FloorPlan.createWallAt(model, center, polar(1200.0, 225.0), 100.0)
        val rightId = FloorPlan.createWallAt(model, center, polar(1200.0, 315.0), 100.0)
        val openingId = FloorPlan.addOpening(
            model,
            stemId,
            OpeningType.DOOR,
            500.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val snapshot = model.snapshot()
        val original = LinkedHashMap(snapshot)
        val baseline = resolveSuccess(snapshot)
        assertInvariants(snapshot, baseline)
        assertCleanThreeWallVertex(baseline, center, listOf(stemId, leftId, rightId))
        assertTrue(baseline.diagnostics.isEmpty())

        val wallElements = snapshot.values.filterIsInstance<WallElement>().associateBy { it.id }
        val reversed = LinkedHashMap<GeometryId, GeometryElement>()
        for ((id, element) in snapshot.entries.reversed()) {
            reversed[id] = when (element) {
                is WallElement -> element.copy(
                    startVertexId = element.endVertexId,
                    endVertexId = element.startVertexId,
                    axis = Segment(element.axis.end, element.axis.start)
                )
                is WallOpeningElement -> {
                    val wall = wallElements.getValue(element.wallId)
                    val reversedWall = wall.copy(
                        startVertexId = wall.endVertexId,
                        endVertexId = wall.startVertexId,
                        axis = Segment(wall.axis.end, wall.axis.start)
                    )
                    val newOffset = reversedWall.lengthMm -
                        element.offsetFromStartMm - element.widthMm
                    element.copy(
                        offsetFromStartMm = newOffset,
                        placement = PlanGeometry.openingSpan(
                            reversedWall,
                            newOffset,
                            element.widthMm
                        ),
                        referenceFace = if (element.referenceFace == WallFace.LEFT) {
                            WallFace.RIGHT
                        } else {
                            WallFace.LEFT
                        }
                    )
                }
                else -> element
            }
        }
        val reversedGeometry = resolveSuccess(reversed)
        assertInvariants(reversed, reversedGeometry)
        assertCleanThreeWallVertex(
            reversedGeometry,
            center,
            listOf(stemId, leftId, rightId)
        )
        assertTrue(reversedGeometry.diagnostics.isEmpty())
        assertEquals(baseline.unionAreaMm2!!, reversedGeometry.unionAreaMm2!!, 0.5)
        assertEquals(baseline.totalAreaMm2, reversedGeometry.totalAreaMm2, 0.5)
        val reversedOpening = reversed.getValue(openingId) as WallOpeningElement
        assertEquals(OpeningType.DOOR, reversedOpening.type)
        assertEquals(WallFace.RIGHT, reversedOpening.referenceFace)
        assertEquals(original, snapshot)
    }

    @Test
    fun lConEspesoresDistintosRellenaEsquinaYSinHuecos() {
        val model = GeometryModel()
        val hId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0)
        val vId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(0.0, 1200.0), 100.0)
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        // Perfil L con cap cuadrado hasta la cara exterior de la pared concurrente:
        // 1500*200 + 1200*100 = 420000, sin hueco en la esquina convexa.
        assertEquals(420_000.0, geometry.unionAreaMm2!!, 0.1)
        assertEquals(420_000.0, geometry.totalAreaMm2, 0.1)
        assertEquals(1, geometry.boundaryLoops.size)
        assertEquals(setOf(hId, vId), geometry.boundaryLoops.single().wallIds)
        val hOutline = geometry.outlineFor(hId)
        val vOutline = geometry.outlineFor(vId)
        assertNotNull(hOutline)
        assertNotNull(vOutline)
        assertTrue(
            geometry.outlines.any { it.contains(Point2D(-25.0, -50.0)) },
            "La esquina convexa exterior debe estar cubierta por la unión L"
        )
        assertEquals(1, hOutline.polygons.size)
        assertEquals(1, vOutline.polygons.size)
        assertTrue(geometry.diagnostics.isEmpty())
    }

    @Test
    fun angulosAgudosYCasiParalelosSonValidosSinSolapes() {
        fun twoWallModel(angleDeg: Double, name: String): GeometryModel {
            val model = GeometryModel()
            fun polar(len: Double, deg: Double): Point2D {
                val r = Math.toRadians(deg)
                return Point2D(len * cos(r), len * sin(r))
            }
            FloorPlan.createWallAt(model, Point2D(0.0, 0.0), polar(1500.0, 0.0), 200.0)
            FloorPlan.createWallAt(model, Point2D(0.0, 0.0), polar(1200.0, angleDeg), 200.0)
            return model
        }
        // A 15° el inglete cabe dentro de ambas longitudes (extensión ≈760 mm)
        // y la unión limpia preserva el área de cada perfil (1500*200 + 1200*200).
        // A 5°, 1° y 0.1° el punto de inglete queda más allá del extremo real
        // de alguna pared, por lo que se conserva la unión directa de perfiles.
        val expected = mapOf(
            15.0 to 540_000.0,
            5.0 to 362_970.9,
            1.0 to 312_636.6,
            0.1 to 301_265.2
        )
        for ((angle, area) in expected) {
            val model = twoWallModel(angle, "angle=$angle")
            val snapshot = model.snapshot()
            val geometry = resolveSuccess(snapshot)
            assertInvariants(snapshot, geometry)
            assertBoundaryLoopsClosedAndSimple(geometry)
            assertEquals(area, geometry.unionAreaMm2!!, 0.5, "ángulo $angle")
        }
    }

    @Test
    fun oblicuoConvexoAgudoCierraInterseccionDeCarasExteriores() {
        assertObliqueMiterCorner(
            vertex = Point2D(0.0, 0.0),
            farA = polar(1500.0, 0.0),
            thicknessA = 200.0,
            farB = polar(1200.0, 60.0),
            thicknessB = 200.0,
            expectedArea = 540_000.0
        )
    }

    @Test
    fun oblicuoConcavoOblicuoConEspesoresDesigualesCierraEsquinas() {
        // Ángulo obtuso 120° con 200/200 (giro convexo/cóncavo según el lado).
        assertObliqueMiterCorner(
            vertex = Point2D(0.0, 0.0),
            farA = polar(1500.0, 0.0),
            thicknessA = 200.0,
            farB = polar(1200.0, 120.0),
            thicknessB = 200.0,
            expectedArea = 540_000.0
        )
        // Ángulo agudo 45° con 300/100: la fórmula usa ángulo y espesores.
        assertObliqueMiterCorner(
            vertex = Point2D(0.0, 0.0),
            farA = polar(1500.0, 0.0),
            thicknessA = 300.0,
            farB = polar(1200.0, 45.0),
            thicknessB = 100.0,
            expectedArea = 570_000.0
        )
        // Ángulo obtuso 120° con 400/100: una proyección de miter es negativa
        // (la cara exterior de la pared gruesa la contiene en su interior) y la
        // construcción P-Q sigue cerrando el contorno sin recortar de más.
        assertObliqueMiterCorner(
            vertex = Point2D(0.0, 0.0),
            farA = polar(1500.0, 0.0),
            thicknessA = 400.0,
            farB = polar(1200.0, 120.0),
            thicknessB = 100.0,
            expectedArea = 720_000.0
        )
    }

    @Test
    fun oblicuoConGiroOpuestoReflejaLaMismaGeometriaLimpia() {
        // Giro horario (ángulo negativo): el orden de caras exteriores se
        // invierte y el resultado debe ser el espejo del giro antihorario.
        assertObliqueMiterCorner(
            vertex = Point2D(0.0, 0.0),
            farA = polar(1500.0, 0.0),
            thicknessA = 200.0,
            farB = polar(1200.0, -60.0),
            thicknessB = 200.0,
            expectedArea = 540_000.0
        )
    }

    @Test
    fun anilloTriangularOblicuoMantieneContornosCerradosSinHuecos() {
        val model = GeometryModel()
        val a = Point2D(0.0, 0.0)
        val b = Point2D(2000.0, 0.0)
        val c = polar(2000.0, 60.0)
        val wallIds = listOf(
            FloorPlan.createWallAt(model, a, b, 200.0),
            FloorPlan.createWallAt(model, b, c, 200.0),
            FloorPlan.createWallAt(model, c, a, 200.0)
        )
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertBoundaryLoopsClosedAndSimple(geometry)
        assertEquals(3, geometry.outlines.size)
        assertEquals(2, geometry.boundaryLoops.size)
        assertEquals(1, geometry.boundaryLoops.count { !it.isHole })
        assertEquals(1, geometry.boundaryLoops.count { it.isHole })
        assertEquals(1_200_000.0, geometry.unionAreaMm2!!, 0.5)
        for (wallId in wallIds) {
            assertTrue(
                geometry.outlineFor(wallId)!!.areaMm2() > 0.0
            )
        }
        assertTrue(geometry.diagnostics.isEmpty())
    }

    @Test
    fun oblicuoConEjeInvertidoYOtroSentidoConservaUnionYContorno() {
        // La pared A termina en V (extremo) y la B empieza en V (inicio).
        val model = GeometryModel()
        val wallAId = FloorPlan.createWallAt(
            model,
            polar(1500.0, 180.0),
            Point2D(0.0, 0.0),
            200.0
        )
        val wallBId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            polar(1200.0, 60.0),
            200.0
        )
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertBoundaryLoopsClosedAndSimple(geometry)
        assertEquals(540_000.0, geometry.unionAreaMm2!!, 0.5)
        assertEquals(1, geometry.boundaryLoops.size)
        assertTrue(geometry.boundaryLoops.single().wallIds.containsAll(setOf(wallAId, wallBId)))
        assertTrue(
            geometry.outlines.any { it.contains(Point2D(57.735, -100.0)) },
            "La esquina exterior debe cubrirse con el vértice compartido al final de una pared"
        )
        assertTrue(
            geometry.boundaryLoops.single().points.any {
                it.distanceTo(Point2D(57.735, -100.0)) <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
            }
        )

        // Ambas paredes terminan en V: la orientación de los ejes no altera
        // el área ni la esquina exterior.
        val bothEnds = GeometryModel()
        FloorPlan.createWallAt(
            bothEnds,
            polar(1500.0, 0.0),
            Point2D(0.0, 0.0),
            200.0
        )
        FloorPlan.createWallAt(
            bothEnds,
            polar(1200.0, 120.0),
            Point2D(0.0, 0.0),
            200.0
        )
        val bothSnapshot = bothEnds.snapshot()
        val bothGeometry = resolveSuccess(bothSnapshot)
        assertInvariants(bothSnapshot, bothGeometry)
        assertBoundaryLoopsClosedAndSimple(bothGeometry)
        assertEquals(540_000.0, bothGeometry.unionAreaMm2!!, 0.5)
        assertTrue(
            bothGeometry.boundaryLoops.single().points.any {
                it.distanceTo(Point2D(-57.735, -100.0)) <=
                    GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
            }
        )
    }

    @Test
    fun paredCortaConIngletesSolapadosConservaPerfilValidoYContornoCerrado() {
        fun rectangleGeometry(widthMm: Double): Pair<GeometryModel, WallJoinGeometry> {
            val model = GeometryModel()
            FloorPlan.createRectangle(
                model,
                Point2D(0.0, 0.0),
                Point2D(1000.0, widthMm),
                200.0
            )
            val snapshot = model.snapshot()
            return model to resolveSuccess(snapshot)
        }

        // Ancho 150 < espesor 200: |t_start| + |t_end| = 100 + 100 > 150;
        // se descartan los ingletes solapados y la unión directa sigue siendo
        // válida, cerrada y sin fallback.
        val (shortModel, shortGeometry) = rectangleGeometry(150.0)
        assertInvariants(shortModel.snapshot(), shortGeometry)
        assertBoundaryLoopsClosedAndSimple(shortGeometry)
        assertTrue(shortGeometry.diagnostics.isEmpty())
        assertEquals(380_000.0, shortGeometry.unionAreaMm2!!, 0.5)
        assertEquals(1, shortGeometry.boundaryLoops.size)

        // Límite exacto ancho 200: los cortes se tocan en un punto y el
        // inglete sigue siendo válido (dos triángulos de pared corta).
        val (limitModel, limitGeometry) = rectangleGeometry(200.0)
        assertInvariants(limitModel.snapshot(), limitGeometry)
        assertBoundaryLoopsClosedAndSimple(limitGeometry)
        assertTrue(limitGeometry.diagnostics.isEmpty())
        assertEquals(480_000.0, limitGeometry.unionAreaMm2!!, 0.5)

        // Ancho 250: los ingletes caben sin solaparse y forman anillo con hueco.
        val (ringModel, ringGeometry) = rectangleGeometry(250.0)
        assertInvariants(ringModel.snapshot(), ringGeometry)
        assertBoundaryLoopsClosedAndSimple(ringGeometry)
        assertTrue(ringGeometry.diagnostics.isEmpty())
        assertEquals(500_000.0, ringGeometry.unionAreaMm2!!, 0.5)
        assertEquals(2, ringGeometry.boundaryLoops.size)
    }

    @Test
    fun continuacionColinealOpuestaYOblicuoCasiRectoLimpianContorno() {
        // Continuación colineal opuesta (180°): no hay inglete; unión directa.
        val collinear = GeometryModel()
        FloorPlan.createWallAt(collinear, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0)
        FloorPlan.createWallAt(collinear, Point2D(0.0, 0.0), Point2D(-1200.0, 0.0), 200.0)
        val collinearSnapshot = collinear.snapshot()
        val collinearGeometry = resolveSuccess(collinearSnapshot)
        assertInvariants(collinearSnapshot, collinearGeometry)
        assertBoundaryLoopsClosedAndSimple(collinearGeometry)
        assertEquals(540_000.0, collinearGeometry.unionAreaMm2!!, 0.5)
        assertEquals(1, collinearGeometry.boundaryLoops.size)

        // Ángulo casi recto 179°: el miter es pequeño y cabe en ambas longitudes.
        assertObliqueMiterCorner(
            vertex = Point2D(0.0, 0.0),
            farA = polar(1500.0, 0.0),
            thicknessA = 200.0,
            farB = polar(1200.0, 179.0),
            thicknessB = 200.0,
            expectedArea = 540_000.0
        )
    }

    @Test
    fun longitudesAsimetricasYRegionesDesconectadas() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(-300.0, 50.0), Point2D(-700.0, 50.0), 200.0)
        FloorPlan.createWallAt(model, Point2D(-300.0, 50.0), Point2D(2100.0, 50.0), 200.0)
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(-300.0, 50.0)),
            WallAnchor.NewPoint(Point2D(-300.0, 950.0)),
            thicknessMm = 100.0
        )
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertEquals(640_000.0, geometry.unionAreaMm2!!, 0.1)
        assertEquals(1, geometry.boundaryLoops.size)

        val disconnected = GeometryModel()
        FloorPlan.createWallAt(disconnected, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        FloorPlan.createWallAt(disconnected, Point2D(0.0, 600.0), Point2D(1000.0, 600.0), 100.0)
        val discSnapshot = disconnected.snapshot()
        val discGeometry = resolveSuccess(discSnapshot)
        assertInvariants(discSnapshot, discGeometry)
        assertEquals(300_000.0, discGeometry.unionAreaMm2!!, 0.1)
        assertEquals(2, discGeometry.boundaryLoops.size)
        assertTrue(discGeometry.boundaryLoops.all { !it.isHole })
    }

    @Test
    fun anilloConservaHuecoInteriorYContornosAtribuidos() {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 1000.0),
            thicknessMm = 200.0,
            createRoom = false
        )
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        assertEquals(800_000.0, geometry.unionAreaMm2!!, 0.1)
        assertEquals(4, geometry.outlines.size)
        assertEquals(2, geometry.boundaryLoops.size)
        assertEquals(1, geometry.boundaryLoops.count { it.isHole })
        assertEquals(1, geometry.boundaryLoops.count { !it.isHole })
        assertTrue(geometry.boundaryLoops.all { it.wallIds.isNotEmpty() })
        assertTrue(
            geometry.outlines.any { it.contains(Point2D(-50.0, -50.0)) },
            "Las cuatro esquinas exteriores del anillo deben quedar cubiertas"
        )
    }

    @Test
    fun resolucionEsDeterminista() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1200.0)),
            thicknessMm = 100.0
        )
        val snapshot = model.snapshot()
        val first = resolveSuccess(snapshot)
        val second = resolveSuccess(snapshot)
        assertEquals(first, second)
    }

    @Test
    fun ejesInvertidosYOrdenDeMapaNoAlteranResultado() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1200.0)),
            thicknessMm = 100.0
        )
        val original = model.snapshot()
        val baseline = resolveSuccess(original)

        val reversed = LinkedHashMap<GeometryId, GeometryElement>()
        for ((id, element) in original.entries.reversed()) {
            reversed[id] = when (element) {
                is WallElement -> element.copy(
                    startVertexId = element.endVertexId,
                    endVertexId = element.startVertexId,
                    axis = Segment(element.axis.end, element.axis.start)
                )
                else -> element
            }
        }
        val variant = resolveSuccess(reversed)
        assertEquals(baseline.unionAreaMm2!!, variant.unionAreaMm2!!, 0.1)
        assertEquals(baseline.totalAreaMm2, variant.totalAreaMm2, 0.1)
        for (outline in baseline.outlines) {
            assertEquals(
                outline.areaMm2(),
                variant.outlineFor(outline.wallId)!!.areaMm2(),
                0.1,
                "Área de propietario debe conservarse con ejes invertidos: ${outline.wallId}"
            )
        }
        assertEquals(
            baseline.boundaryLoops.map { it.wallIds },
            variant.boundaryLoops.map { it.wallIds }
        )
    }

    @Test
    fun idsReasignadosConservanRegionYReferencias() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1200.0)),
            thicknessMm = 100.0
        )
        val original = model.snapshot()
        val baseline = resolveSuccess(original)
        val wallIds = original.values.filterIsInstance<WallElement>().map { it.id }
        val remap = wallIds.mapIndexed { index, id -> id to GeometryId("remapped_${wallIds.size - index}") }.toMap()
        val renamed = LinkedHashMap<GeometryId, GeometryElement>()
        for ((id, element) in original) {
            when (element) {
                is WallElement -> {
                    val newId = remap.getValue(id)
                    renamed[newId] = element.copy(id = newId)
                }
                else -> renamed[id] = element
            }
        }
        val variant = resolveSuccess(renamed)
        assertEquals(baseline.unionAreaMm2!!, variant.unionAreaMm2!!, 0.1)
        assertEquals(baseline.totalAreaMm2, variant.totalAreaMm2, 0.1)
        assertEquals(remap.values.toSet(), variant.outlines.map { it.wallId }.toSet())
    }

    @Test
    fun rotacionYTraslacionConservanAreasYPropietarios() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0)
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(0.0, 1200.0), 100.0)
        val original = model.snapshot()
        val baseline = resolveSuccess(original)

        val angle = Math.toRadians(37.0)
        val cosA = cos(angle)
        val sinA = sin(angle)
        fun transform(p: Point2D): Point2D = Point2D(
            p.x * cosA - p.y * sinA + 1000.0,
            p.x * sinA + p.y * cosA - 500.0
        )
        val rotated = LinkedHashMap<GeometryId, GeometryElement>()
        for ((id, element) in original) {
            rotated[id] = when (element) {
                is VertexElement -> element.copy(position = transform(element.position))
                is WallElement -> {
                    val start = transform(element.axis.start)
                    val end = transform(element.axis.end)
                    element.copy(axis = Segment(start, end))
                }
                else -> element
            }
        }
        val variant = resolveSuccess(rotated)
        assertEquals(baseline.unionAreaMm2!!, variant.unionAreaMm2!!, 0.5)
        assertEquals(baseline.totalAreaMm2, variant.totalAreaMm2, 0.5)
        for (outline in baseline.outlines) {
            assertEquals(
                outline.areaMm2(),
                variant.outlineFor(outline.wallId)!!.areaMm2(),
                0.5
            )
        }
    }

    @Test
    fun atribucionIndependienteDeEjesOrdenEIdsConservaGeometriaYHuecos() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branchId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            branchId,
            OpeningType.DOOR,
            400.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val original = model.snapshot()
        val baseline = resolveSuccess(original)
        assertInvariants(original, baseline)
        val baselineOpening = original.getValue(openingId) as WallOpeningElement
        val baselineAreas = baseline.outlines.associate { it.wallId to it.areaMm2() }
        val baselineRawProfiles = original.values
            .filterIsInstance<WallElement>()
            .associate { it.id to it.lengthMm * it.thicknessMm }

        // 1. Sentido de ejes invertido + orden de mapa invertido (mismos IDs).
        val wallElements = original.values.filterIsInstance<WallElement>().associateBy { it.id }
        val reversed = LinkedHashMap<GeometryId, GeometryElement>()
        for ((id, element) in original.entries.reversed()) {
            reversed[id] = when (element) {
                is WallElement -> element.copy(
                    startVertexId = element.endVertexId,
                    endVertexId = element.startVertexId,
                    axis = Segment(element.axis.end, element.axis.start)
                )
                is WallOpeningElement -> {
                    val wall = wallElements.getValue(element.wallId)
                    val reversedWall = wall.copy(
                        startVertexId = wall.endVertexId,
                        endVertexId = wall.startVertexId,
                        axis = Segment(wall.axis.end, wall.axis.start)
                    )
                    val newOffset = reversedWall.lengthMm -
                        element.offsetFromStartMm - element.widthMm
                    element.copy(
                        offsetFromStartMm = newOffset,
                        placement = PlanGeometry.openingSpan(reversedWall, newOffset, element.widthMm),
                        referenceFace = if (element.referenceFace == WallFace.LEFT) {
                            WallFace.RIGHT
                        } else {
                            WallFace.LEFT
                        }
                    )
                }
                else -> element
            }
        }
        val reversedGeometry = resolveSuccess(reversed)
        val reversedOpening = reversed.getValue(openingId) as WallOpeningElement
        assertEquals(baseline.unionAreaMm2!!, reversedGeometry.unionAreaMm2!!, 0.1)
        assertEquals(baseline.totalAreaMm2, reversedGeometry.totalAreaMm2, 0.1)
        assertEquals(baseline.boundaryLoops.size, reversedGeometry.boundaryLoops.size)
        for ((wallId, area) in baselineAreas) {
            assertEquals(area, reversedGeometry.outlineFor(wallId)!!.areaMm2(), 0.1)
        }
        assertEquals(
            setOf(baselineOpening.placement.start, baselineOpening.placement.end),
            setOf(reversedOpening.placement.start, reversedOpening.placement.end)
        )
        assertEquals(baselineOpening.widthMm, reversedOpening.widthMm)
        assertEquals(baselineOpening.heightMm, reversedOpening.heightMm)
        assertEquals(original, model.snapshot())

        // 2. Orden del mapa invertido sin cambiar ejes: resultado determinista.
        val reordered = LinkedHashMap<GeometryId, GeometryElement>()
        for ((id, element) in original.entries.reversed()) reordered[id] = element
        val reorderedGeometry = resolveSuccess(reordered)
        assertEquals(baseline.unionAreaMm2!!, reorderedGeometry.unionAreaMm2!!, 0.1)
        for ((wallId, area) in baselineAreas) {
            assertEquals(area, reorderedGeometry.outlineFor(wallId)!!.areaMm2(), 0.1)
        }

        // 3. IDs reasignados (simula orden de creación distinto): misma superficie
        // física, propietarios y huella del hueco.
        val oldIds = original.values.filterIsInstance<WallElement>().map { it.id }.sortedBy { it.value }
        val remap = oldIds.mapIndexed { index, id ->
            id to GeometryId("created_${oldIds.size - index}")
        }.toMap()
        val renamed = LinkedHashMap<GeometryId, GeometryElement>()
        for ((id, element) in original.entries.reversed()) {
            when (element) {
                is WallElement -> {
                    val newId = remap.getValue(id)
                    renamed[newId] = element.copy(id = newId)
                }
                is WallOpeningElement -> renamed[id] = element.copy(
                    wallId = remap.getValue(element.wallId)
                )
                else -> renamed[id] = element
            }
        }
        val renamedGeometry = resolveSuccess(renamed)
        assertEquals(baseline.unionAreaMm2!!, renamedGeometry.unionAreaMm2!!, 0.1)
        assertEquals(baseline.totalAreaMm2, renamedGeometry.totalAreaMm2, 0.1)
        assertEquals(baseline.boundaryLoops.size, renamedGeometry.boundaryLoops.size)
        for ((oldId, newId) in remap) {
            assertEquals(baselineAreas.getValue(oldId), renamedGeometry.outlineFor(newId)!!.areaMm2(), 0.1)
            val wall = original.getValue(oldId) as WallElement
            assertEquals(baselineRawProfiles.getValue(oldId), wall.lengthMm * wall.thicknessMm, 1e-9)
        }
        val renamedOpening = renamed.getValue(openingId) as WallOpeningElement
        assertEquals(remap.getValue(baselineOpening.wallId), renamedOpening.wallId)
        assertEquals(baselineOpening.placement.start, renamedOpening.placement.start)
        assertEquals(baselineOpening.placement.end, renamedOpening.placement.end)
        assertEquals(baselineOpening.offsetFromStartMm, renamedOpening.offsetFromStartMm)
        assertEquals(baselineOpening.widthMm, renamedOpening.widthMm)
        assertEquals(baselineOpening.heightMm, renamedOpening.heightMm)
        assertEquals(baselineOpening.referenceFace, renamedOpening.referenceFace)
        assertEquals(original, model.snapshot())
    }

    @Test
    fun empateSimetricoCambiaAtribucionPeroNoUnionFisicaNiHuecos() {
        fun polar(len: Double, deg: Double): Point2D {
            val r = Math.toRadians(deg)
            return Point2D(len * cos(r), len * sin(r))
        }
        val c = GeometryId("c")
        val e0 = GeometryId("e0")
        val e1 = GeometryId("e1")
        val e2 = GeometryId("e2")
        val cPos = Point2D(0.0, 0.0)
        val vertices = mapOf(
            c to VertexElement(c, cPos),
            e0 to VertexElement(e0, polar(1200.0, 0.0)),
            e1 to VertexElement(e1, polar(1200.0, 120.0)),
            e2 to VertexElement(e2, polar(1200.0, 240.0))
        )
        fun wall(id: String, end: GeometryId, endPos: Point2D): WallElement =
            WallElement(
                id = GeometryId(id),
                startVertexId = c,
                endVertexId = end,
                thicknessMm = 200.0,
                axis = Segment(cPos, endPos)
            )
        val w0 = wall("w0", e0, vertices.getValue(e0).position)
        val w1 = wall("w1", e1, vertices.getValue(e1).position)
        val w2 = wall("w2", e2, vertices.getValue(e2).position)
        val openingId = GeometryId("op")
        val opening = WallOpeningElement(
            id = openingId,
            wallId = w0.id,
            type = OpeningType.WINDOW,
            offsetFromStartMm = 500.0,
            widthMm = 300.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(w0, 500.0, 300.0)
        )
        val original = LinkedHashMap<GeometryId, GeometryElement>()
        original.putAll(vertices)
        original[w0.id] = w0
        original[w1.id] = w1
        original[w2.id] = w2
        original[openingId] = opening
        val originalCopy = LinkedHashMap(original)
        val baseline = resolveSuccess(original)
        assertInvariants(original, baseline)
        val baselineRawArea = w0.lengthMm * w0.thicknessMm

        // Reasignación cíclica de IDs: cambia el orden provisional de propietarios.
        val cycle = mapOf(w0.id to w1.id, w1.id to w2.id, w2.id to w0.id)
        val renamed = LinkedHashMap<GeometryId, GeometryElement>()
        renamed[c] = vertices.getValue(c)
        renamed[e0] = vertices.getValue(e0)
        renamed[e1] = vertices.getValue(e1)
        renamed[e2] = vertices.getValue(e2)
        for (old in listOf(w0, w1, w2)) {
            val newId = cycle.getValue(old.id)
            renamed[newId] = old.copy(id = newId)
        }
        renamed[openingId] = opening.copy(wallId = cycle.getValue(opening.wallId))
        val variant = resolveSuccess(renamed)
        assertInvariants(renamed, variant)
        assertEquals(baseline.unionAreaMm2!!, variant.unionAreaMm2!!, 0.5)
        assertEquals(baseline.totalAreaMm2, variant.totalAreaMm2, 0.5)
        assertEquals(baseline.boundaryLoops.size, variant.boundaryLoops.size)
        val variantOpening = renamed.getValue(openingId) as WallOpeningElement
        assertEquals(opening.placement.start, variantOpening.placement.start)
        assertEquals(opening.placement.end, variantOpening.placement.end)
        assertEquals(opening.offsetFromStartMm, variantOpening.offsetFromStartMm)
        assertEquals(opening.widthMm, variantOpening.widthMm)
        assertEquals(opening.heightMm, variantOpening.heightMm)
        assertEquals(opening.referenceFace, variantOpening.referenceFace)
        assertEquals(cycle.getValue(opening.wallId), variantOpening.wallId)
        for (wallId in listOf(w0.id, w1.id, w2.id)) {
            val wallInOriginal = original.getValue(wallId) as WallElement
            assertEquals(baselineRawArea, wallInOriginal.lengthMm * wallInOriginal.thicknessMm, 1e-9)
        }
        // El área física de unión no cambia, pero la atribución entre paredes
        // simétricas puede cambiar porque solo depende del orden provisional.
        val attributionChanged = listOf(w0.id, w1.id, w2.id).any { oldId ->
            val newId = cycle.getValue(oldId)
            abs(baseline.outlineFor(oldId)!!.areaMm2() - variant.outlineFor(newId)!!.areaMm2()) > 1e-3
        }
        assertTrue(attributionChanged, "El cambio de orden debe poder afectar solo a la atribución")
        assertEquals(originalCopy, original)
        assertTrue(variant.diagnostics.isEmpty())
    }

    @Test
    fun opcionesDePrecisionInvalidaDevuelvenFailureConFallback() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val snapshot = model.snapshot()
        for (grid in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            val result = WallJoinResolver.resolve(snapshot, WallJoinOptions(precisionGridMm = grid))
            assertTrue(result is WallJoinResult.Failure)
            val failure = result as WallJoinResult.Failure
            assertTrue(failure.diagnostics.any { it.code == WallJoinDiagnosticCode.INVALID_PRECISION })
            assertTrue(failure.fallback.isFallback)
            assertTrue(failure.fallback.unionAreaMm2 == null)
            assertEquals(1, failure.fallback.outlines.size)
        }
        val badClearance = WallJoinResolver.resolve(
            snapshot,
            WallJoinOptions(minimumOpeningClearanceMm = -5.0)
        )
        assertTrue(badClearance is WallJoinResult.Failure)
        assertTrue(
            (badClearance as WallJoinResult.Failure).diagnostics.any {
                it.code == WallJoinDiagnosticCode.INVALID_OPTIONS
            }
        )
    }

    @Test
    fun precisionFijaProduceResultadoValidoYEquivalente() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1200.0)),
            thicknessMm = 100.0
        )
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot, WallJoinOptions(precisionGridMm = 1e-6))
        assertInvariants(snapshot, geometry)
        assertEquals(510_000.0, geometry.unionAreaMm2!!, 1.0)
        assertTrue(abs(geometry.unionAreaMm2!! - geometry.totalAreaMm2) <= 1e-2)

        val lModel = GeometryModel()
        FloorPlan.createWallAt(lModel, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0)
        FloorPlan.createWallAt(lModel, Point2D(0.0, 0.0), Point2D(0.0, 1200.0), 100.0)
        val lSnapshot = lModel.snapshot()
        val lGeometry = resolveSuccess(lSnapshot, WallJoinOptions(precisionGridMm = 1e-6))
        assertInvariants(lSnapshot, lGeometry)
        assertEquals(420_000.0, lGeometry.unionAreaMm2!!, 1.0)

        val ringModel = GeometryModel()
        FloorPlan.createRectangle(
            ringModel, Point2D(0.0, 0.0), Point2D(1000.0, 1000.0),
            thicknessMm = 200.0, createRoom = false
        )
        val ringSnapshot = ringModel.snapshot()
        val ringGeometry = resolveSuccess(ringSnapshot, WallJoinOptions(precisionGridMm = 1e-6))
        assertInvariants(ringSnapshot, ringGeometry)
        assertEquals(800_000.0, ringGeometry.unionAreaMm2!!, 1.0)
        assertEquals(2, ringGeometry.boundaryLoops.size)
    }

    @Test
    fun seleccionL_T_cruzYOblicuaResaltanSoloFronteraVisible() {
        val l = GeometryModel()
        FloorPlan.createWallAt(l, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0)
        FloorPlan.createWallAt(l, Point2D(0.0, 0.0), Point2D(0.0, 1200.0), 100.0)
        val lSnapshot = l.snapshot()
        val lGeometry = resolveSuccess(lSnapshot)
        assertInvariants(lSnapshot, lGeometry)
        assertSelectionSegmentsFollowUnionBoundary(lSnapshot, lGeometry)

        val t = GeometryModel()
        FloorPlan.createWallAt(t, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branchId = FloorPlan.createWallBetween(
            t,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            100.0
        )
        val tSnapshot = t.snapshot()
        val tGeometry = resolveSuccess(tSnapshot)
        assertInvariants(tSnapshot, tGeometry)
        assertSelectionSegmentsFollowUnionBoundary(tSnapshot, tGeometry)
        val branchCut = tGeometry.boundarySegmentsForWall(branchId)
        assertTrue(
            branchCut.none { segment ->
                abs(segment.start.x - 1500.0) < 1e-6 &&
                    abs(segment.end.x - 1500.0) < 1e-6
            },
            "La rama T no debe resaltar el corte interno sobre la pared pasante"
        )

        val cross = GeometryModel()
        FloorPlan.createWallAt(cross, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            cross,
            WallAnchor.NewPoint(Point2D(1500.0, -1000.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            100.0
        )
        val crossSnapshot = cross.snapshot()
        val crossGeometry = resolveSuccess(crossSnapshot)
        assertInvariants(crossSnapshot, crossGeometry)
        assertSelectionSegmentsFollowUnionBoundary(crossSnapshot, crossGeometry)

        val oblique = GeometryModel()
        FloorPlan.createWallAt(oblique, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            oblique,
            WallAnchor.NewPoint(Point2D(1000.0, -1000.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 1000.0)),
            100.0
        )
        val obliqueSnapshot = oblique.snapshot()
        val obliqueGeometry = resolveSuccess(obliqueSnapshot)
        assertInvariants(obliqueSnapshot, obliqueGeometry)
        assertSelectionSegmentsFollowUnionBoundary(obliqueSnapshot, obliqueGeometry)
    }

    @Test
    fun paredAbsorbidaNoGeneraPerfilCrudoParaSeleccion() {
        val model = GeometryModel()
        FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(3000.0, 0.0),
            200.0
        )
        val absorbedId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 60.0)),
            100.0
        )
        val snapshot = model.snapshot()
        val geometry = resolveSuccess(snapshot)
        assertInvariants(snapshot, geometry)
        val absorbed = geometry.outlineFor(absorbedId)
        assertNotNull(absorbed)
        assertTrue(absorbed.polygons.isEmpty())
        assertTrue(
            geometry.diagnostics.any {
                it.code == WallJoinDiagnosticCode.EMPTY_WALL_REGION &&
                    it.wallId == absorbedId
            }
        )
        assertTrue(
            geometry.boundarySegmentsForWall(absorbedId).isEmpty(),
            "Una pared sin región visible no debe dibujar su perfil crudo al seleccionarse"
        )
    }
}
