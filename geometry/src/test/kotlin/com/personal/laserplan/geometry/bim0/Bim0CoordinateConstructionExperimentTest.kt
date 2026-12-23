package com.personal.laserplan.geometry.bim0

import java.math.BigDecimal
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.locationtech.jts.algorithm.distance.DiscreteHausdorffDistance
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.geom.util.AffineTransformation
import org.locationtech.jts.operation.overlayng.OverlayNG
import org.locationtech.jts.operation.overlayng.OverlayNGRobust

/**
 * Separates coordinate construction/translation effects from chained overlay behavior.
 *
 * Test-only G0.1 experiment. It does not call production geometry, define tolerances,
 * or approve a precision grid. Decimal fixtures are converted to Double only at the
 * JTS boundary; document coordinates are formed by exact BigDecimal addition first.
 */
class Bim0CoordinateConstructionExperimentTest {

    @Test
    fun reportsChainedOverlayDifferencesForLocalAndDocumentCoordinateConstruction() {
        val observations = mutableListOf<String>()

        LOCATIONS.forEach { location ->
            SCENARIOS.forEach { scenario ->
                val localReference = evaluate(
                    scenario.toGeometries(BigDecimal.ZERO, BigDecimal.ZERO)
                )
                val expectedDocument = translate(localReference, location.dx.toDouble(), location.dy.toDouble())
                val oracle = scenario.exactResult()

                val localConstructed = scenario.toGeometries(BigDecimal.ZERO, BigDecimal.ZERO)
                val localResult = translate(
                    evaluate(localConstructed),
                    location.dx.toDouble(),
                    location.dy.toDouble()
                )
                record(
                    observations, location, scenario, Path.LOCAL_CONSTRUCTION,
                    localResult, expectedDocument, oracle
                )

                val documentConstructed = scenario.toGeometries(location.dx, location.dy)
                val documentResult = evaluate(documentConstructed)
                record(
                    observations, location, scenario, Path.DOCUMENT_CONSTRUCTION,
                    documentResult, expectedDocument, oracle
                )

                val roundTripConstructed = scenario.toGeometries(BigDecimal.ZERO, BigDecimal.ZERO)
                    .map { geometry ->
                        val inDocument = translate(geometry, location.dx.toDouble(), location.dy.toDouble())
                        translate(inDocument, -location.dx.toDouble(), -location.dy.toDouble())
                    }
                val roundTripResult = translate(
                    evaluate(roundTripConstructed),
                    location.dx.toDouble(),
                    location.dy.toDouble()
                )
                record(
                    observations, location, scenario, Path.DOCUMENT_ROUND_TRIP,
                    roundTripResult, expectedDocument, oracle
                )
            }
        }

        observations.forEach(::println)
        // 10 operation chains × 2 document offsets × 3 construction paths.
        assertEquals(60, observations.size)
        val failures = observations.filter { "error=null" !in it }
        assertTrue(failures.isEmpty(), failures.take(10).joinToString("\n"))
    }

    @Test
    fun preservesExactOracleAcrossEveryUnionInputPermutation() {
        val observations = mutableListOf<String>()

        LOCATIONS.forEach { location ->
            SCENARIOS.forEach { scenario ->
                val oracle = scenario.exactResult()
                val permutations = permutations(scenario.inputs)

                permutations.forEachIndexed { permutationIndex, orderedInputs ->
                    val geometries = (orderedInputs + scenario.cutter + scenario.clip)
                        .map { it.polygon(location.dx, location.dy) }
                    val result = evaluate(geometries)
                    val valid = result.isValid
                    val holes = countHoles(result)
                    observations += "g0.1-union-permutation location=${location.id} " +
                        "scenario=${scenario.id} permutation=${permutationIndex + 1}/${permutations.size} " +
                        "valid=$valid areaMm2=${result.area} " +
                        "areaErrorMm2=${abs(result.area - oracle.area.toDouble())} " +
                        "components=${result.numGeometries} holes=$holes"

                    assertTrue(valid, observations.last())
                    assertEquals(
                        oracle.area.toDouble(), result.area, AREA_ARITHMETIC_EPSILON,
                        "${location.id}/${scenario.id}/permutation ${permutationIndex + 1}: exact area oracle"
                    )
                    assertEquals(
                        oracle.components, result.numGeometries,
                        "${location.id}/${scenario.id}/permutation ${permutationIndex + 1}: component oracle"
                    )
                    assertEquals(
                        oracle.holes, holes,
                        "${location.id}/${scenario.id}/permutation ${permutationIndex + 1}: hole oracle"
                    )
                }
            }
        }

        observations.forEach(::println)
        // 44 input permutations across ten fixtures, repeated at two document offsets.
        assertEquals(88, observations.size)
    }

    @Test
    fun preservesExactOracleAcrossReflectionsAndQuarterTurnsAtDocumentOffsets() {
        val observations = mutableListOf<String>()

        LOCATIONS.forEach { location ->
            SCENARIOS.forEach { scenario ->
                ISOMETRIES.forEach { (transformId, transform) ->
                    val transformed = scenario.toGeometries(BigDecimal.ZERO, BigDecimal.ZERO)
                        .map { geometry -> transform.transform(geometry) }
                    val documentGeometries = transformed.map { geometry ->
                        translate(geometry, location.dx.toDouble(), location.dy.toDouble())
                    }
                    val result = evaluate(documentGeometries)
                    val oracle = scenario.exactResult()
                    val holes = countHoles(result)
                    val areaError = abs(result.area - oracle.area.toDouble())
                    val observation = "g0.1-isometry location=${location.id} scenario=${scenario.id} " +
                        "transform=$transformId valid=${result.isValid} areaMm2=${result.area} " +
                        "areaErrorMm2=$areaError components=${result.numGeometries} holes=$holes"
                    observations += observation

                    assertTrue(result.isValid, observation)
                    assertEquals(
                        oracle.area.toDouble(), result.area, AREA_ARITHMETIC_EPSILON,
                        "${location.id}/${scenario.id}/$transformId: exact decimal area oracle"
                    )
                    assertEquals(
                        oracle.components, result.numGeometries,
                        "${location.id}/${scenario.id}/$transformId: component oracle"
                    )
                    assertEquals(
                        oracle.holes, holes,
                        "${location.id}/${scenario.id}/$transformId: hole oracle"
                    )
                }
            }
        }

        observations.forEach(::println)
        // 10 exact fixtures × 2 fractional document offsets × 3 isometries.
        assertEquals(60, observations.size)
    }

    @Test
    fun preservesLineAndPointResultsForTangentPolygonIntersections() {
        val base = Rectangle(d("0"), d("0"), d("2"), d("1")).polygon(BigDecimal.ZERO, BigDecimal.ZERO)
        val edgeTangent = Rectangle(d("1"), d("1"), d("3"), d("2")).polygon(BigDecimal.ZERO, BigDecimal.ZERO)
        val pointTangent = Rectangle(d("2"), d("1"), d("3"), d("2")).polygon(BigDecimal.ZERO, BigDecimal.ZERO)

        val lineResult = OverlayNGRobust.overlay(base, edgeTangent, OverlayNG.INTERSECTION)
        assertTrue(lineResult.isValid, "edge-tangent intersection must be valid")
        assertEquals(1, lineResult.dimension, "edge tangency must preserve a line result")
        assertEquals(0.0, lineResult.area, AREA_ARITHMETIC_EPSILON)
        assertEquals(1.0, lineResult.length, AREA_ARITHMETIC_EPSILON)
        assertEquals(1.0, lineResult.envelopeInternal.minX, AREA_ARITHMETIC_EPSILON)
        assertEquals(2.0, lineResult.envelopeInternal.maxX, AREA_ARITHMETIC_EPSILON)
        assertEquals(1.0, lineResult.envelopeInternal.minY, AREA_ARITHMETIC_EPSILON)
        assertEquals(1.0, lineResult.envelopeInternal.maxY, AREA_ARITHMETIC_EPSILON)

        val pointResult = OverlayNGRobust.overlay(base, pointTangent, OverlayNG.INTERSECTION)
        assertTrue(pointResult.isValid, "point-tangent intersection must be valid")
        assertEquals(0, pointResult.dimension, "corner tangency must preserve a point result")
        assertEquals(0.0, pointResult.area, AREA_ARITHMETIC_EPSILON)
        assertEquals(0.0, pointResult.length, AREA_ARITHMETIC_EPSILON)
        assertEquals(2.0, pointResult.getCoordinate().x, AREA_ARITHMETIC_EPSILON)
        assertEquals(1.0, pointResult.getCoordinate().y, AREA_ARITHMETIC_EPSILON)
    }

    private fun permutations(rectangles: List<Rectangle>): List<List<Rectangle>> =
        if (rectangles.isEmpty()) {
            listOf(emptyList())
        } else {
            rectangles.flatMapIndexed { index, rectangle ->
                val remaining = rectangles.filterIndexed { candidate, _ -> candidate != index }
                permutations(remaining).map { permutation -> listOf(rectangle) + permutation }
            }
        }

    private fun evaluate(geometries: List<Geometry>): Geometry {
        val union = OverlayNGRobust.union(geometries.take(geometries.size - 2))
        val difference = OverlayNGRobust.overlay(union, geometries[geometries.size - 2], OverlayNG.DIFFERENCE)
        return OverlayNGRobust.overlay(difference, geometries.last(), OverlayNG.INTERSECTION)
    }

    private fun record(
        observations: MutableList<String>,
        location: Location,
        scenario: Scenario,
        path: Path,
        result: Geometry,
        reference: Geometry,
        oracle: ExactOracle
    ) {
        val difference = OverlayNGRobust.overlay(result, reference, OverlayNG.SYMDIFFERENCE)
        val valid = result.isValid
        val areaError = abs(result.area - oracle.area.toDouble())
        val holes = countHoles(result)
        observations += "g0.1-coordinate-construction location=${location.id} scenario=${scenario.id} " +
            "path=$path valid=$valid areaMm2=${result.area} areaErrorMm2=$areaError " +
            "symDiffAreaMm2=${difference.area} hausdorffMm=${DiscreteHausdorffDistance.distance(result, reference)} " +
            "components=${result.numGeometries} holes=$holes " +
            "oracleComponents=${oracle.components} oracleHoles=${oracle.holes} error=null"
        assertTrue(valid, observations.last())
        assertEquals(
            oracle.area.toDouble(), result.area, AREA_ARITHMETIC_EPSILON,
            "${location.id}/${scenario.id}/$path: exact decimal area oracle"
        )
        assertEquals(
            oracle.components, result.numGeometries,
            "${location.id}/${scenario.id}/$path: exact cell component oracle"
        )
        assertEquals(
            oracle.holes, holes,
            "${location.id}/${scenario.id}/$path: exact cell hole oracle"
        )
    }

    private fun translate(geometry: Geometry, dx: Double, dy: Double): Geometry =
        AffineTransformation.translationInstance(dx, dy).transform(geometry)

    private fun countHoles(geometry: Geometry): Int = (0 until geometry.numGeometries).sumOf {
        val part = geometry.getGeometryN(it)
        if (part is Polygon) part.numInteriorRing else 0
    }

    private data class Rectangle(
        val x1: BigDecimal,
        val y1: BigDecimal,
        val x2: BigDecimal,
        val y2: BigDecimal
    ) {
        fun contains(x: BigDecimal, y: BigDecimal): Boolean =
            x > x1 && x < x2 && y > y1 && y < y2

        fun polygon(dx: BigDecimal, dy: BigDecimal): Polygon {
            val x1d = x1.add(dx).toDouble()
            val y1d = y1.add(dy).toDouble()
            val x2d = x2.add(dx).toDouble()
            val y2d = y2.add(dy).toDouble()
            return FACTORY.createPolygon(
                FACTORY.createLinearRing(
                    arrayOf(
                        Coordinate(x1d, y1d), Coordinate(x2d, y1d),
                        Coordinate(x2d, y2d), Coordinate(x1d, y2d),
                        Coordinate(x1d, y1d)
                    )
                )
            )
        }
    }

    private data class Scenario(
        val id: String,
        val inputs: List<Rectangle>,
        val cutter: Rectangle,
        val clip: Rectangle
    ) {
        fun toGeometries(dx: BigDecimal, dy: BigDecimal): List<Geometry> =
            (inputs + cutter + clip).map { it.polygon(dx, dy) }

        /**
         * Independent exact oracle for the orthogonal rectangle chain:
         * (union(inputs) - cutter) intersect clip.
         *
         * Coordinate-compressed cells are classified with BigDecimal midpoints.
         * Foreground uses edge connectivity; background uses 8-connectivity so
         * diagonal contact with the exterior cannot be mistaken for a hole.
         */
        fun exactResult(): ExactOracle {
            val rectangles = inputs + cutter + clip
            val xCuts = uniqueSorted(rectangles.flatMap { listOf(it.x1, it.x2) })
            val yCuts = uniqueSorted(rectangles.flatMap { listOf(it.y1, it.y2) })
            val occupied = Array(xCuts.size - 1) { BooleanArray(yCuts.size - 1) }
            var area = BigDecimal.ZERO

            for (x in occupied.indices) {
                for (y in occupied[x].indices) {
                    val midpointX = xCuts[x].add(xCuts[x + 1]).divide(TWO)
                    val midpointY = yCuts[y].add(yCuts[y + 1]).divide(TWO)
                    val included = inputs.any { it.contains(midpointX, midpointY) } &&
                        !cutter.contains(midpointX, midpointY) &&
                        clip.contains(midpointX, midpointY)
                    occupied[x][y] = included
                    if (included) {
                        area = area.add(
                            xCuts[x + 1].subtract(xCuts[x])
                                .multiply(yCuts[y + 1].subtract(yCuts[y]))
                        )
                    }
                }
            }

            return ExactOracle(
                area = area,
                components = countRegions(occupied, target = true, diagonal = false, enclosedOnly = false),
                holes = countRegions(occupied, target = false, diagonal = true, enclosedOnly = true)
            )
        }

        private fun uniqueSorted(values: List<BigDecimal>): List<BigDecimal> =
            values.sorted().fold(mutableListOf()) { unique, value ->
                if (unique.isEmpty() || unique.last().compareTo(value) != 0) unique += value
                unique
            }

        private fun countRegions(
            occupied: Array<BooleanArray>,
            target: Boolean,
            diagonal: Boolean,
            enclosedOnly: Boolean
        ): Int {
            val width = occupied.size
            val height = occupied.first().size
            val visited = Array(width) { BooleanArray(height) }
            val neighbors = if (diagonal) {
                listOf(
                    -1 to -1, -1 to 0, -1 to 1, 0 to -1,
                    0 to 1, 1 to -1, 1 to 0, 1 to 1
                )
            } else {
                listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
            }
            var regions = 0

            for (startX in 0 until width) {
                for (startY in 0 until height) {
                    if (occupied[startX][startY] != target || visited[startX][startY]) continue
                    val queue = java.util.ArrayDeque<Pair<Int, Int>>()
                    queue.addLast(startX to startY)
                    visited[startX][startY] = true
                    var touchesExterior = false

                    while (queue.isNotEmpty()) {
                        val (x, y) = queue.removeFirst()
                        touchesExterior = touchesExterior ||
                            x == 0 || y == 0 || x == width - 1 || y == height - 1

                        neighbors.forEach { (dx, dy) ->
                            val nextX = x + dx
                            val nextY = y + dy
                            if (
                                nextX in 0 until width && nextY in 0 until height &&
                                occupied[nextX][nextY] == target && !visited[nextX][nextY]
                            ) {
                                visited[nextX][nextY] = true
                                queue.addLast(nextX to nextY)
                            }
                        }
                    }

                    if (!enclosedOnly || !touchesExterior) regions++
                }
            }
            return regions
        }
    }

    private data class ExactOracle(
        val area: BigDecimal,
        val components: Int,
        val holes: Int
    )

    private data class Location(val id: String, val dx: BigDecimal, val dy: BigDecimal)
    private enum class Path { LOCAL_CONSTRUCTION, DOCUMENT_CONSTRUCTION, DOCUMENT_ROUND_TRIP }

    private companion object {
        val FACTORY = GeometryFactory()
        val TWO = BigDecimal("2")
        const val AREA_ARITHMETIC_EPSILON = 1.0e-8
        fun d(value: String) = BigDecimal(value)

        val ISOMETRIES = listOf(
            "REFLECT_X" to AffineTransformation(-1.0, 0.0, 0.0, 0.0, 1.0, 0.0),
            "REFLECT_Y" to AffineTransformation(1.0, 0.0, 0.0, 0.0, -1.0, 0.0),
            "ROTATE_90" to AffineTransformation(0.0, -1.0, 0.0, 1.0, 0.0, 0.0)
        )

        val LOCATIONS = listOf(
            Location("FRACTIONAL_POSITIVE", d("1999990.37"), d("-999990.29")),
            Location("FRACTIONAL_NEGATIVE", d("-1999990.37"), d("999990.29"))
        )

        val SCENARIOS = listOf(
            Scenario(
                "PARTIAL_OVERLAP_CHAIN",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("2.26"), d("1.31")),
                    Rectangle(d("1.19"), d("0.61"), d("3.17"), d("1.79"))
                ),
                Rectangle(d("1.41"), d("0.32"), d("2.02"), d("1.55")),
                Rectangle(d("0.10"), d("0.10"), d("3.30"), d("1.90"))
            ),
            Scenario(
                "NARROW_GAP_CHAIN",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("1.27"), d("0.17"), d("2.27"), d("2.17"))
                ),
                Rectangle(d("0.70"), d("0.80"), d("1.80"), d("1.40")),
                Rectangle(d("0.10"), d("0.10"), d("2.40"), d("2.30"))
            ),
            Scenario(
                "NARROW_OVERLAP_CHAIN",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("1.19"), d("0.17"), d("2.19"), d("2.17"))
                ),
                Rectangle(d("0.80"), d("0.75"), d("1.50"), d("1.55")),
                Rectangle(d("0.10"), d("0.10"), d("2.30"), d("2.30"))
            ),
            Scenario(
                "ENCLOSED_HOLE_CHAIN",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("2.43"), d("0.40")),
                    Rectangle(d("0.23"), d("1.77"), d("2.43"), d("2.00")),
                    Rectangle(d("0.23"), d("0.40"), d("0.46"), d("1.77")),
                    Rectangle(d("2.20"), d("0.40"), d("2.43"), d("1.77"))
                ),
                Rectangle(d("1.00"), d("0.75"), d("1.60"), d("1.35")),
                Rectangle(d("0.10"), d("0.10"), d("2.60"), d("2.10"))
            ),
            Scenario(
                "EDGE_TOUCHING_INPUTS",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("1.23"), d("0.17"), d("2.23"), d("2.17"))
                ),
                Rectangle(d("0.80"), d("0.75"), d("1.60"), d("1.55")),
                Rectangle(d("0.10"), d("0.10"), d("2.40"), d("2.30"))
            ),
            Scenario(
                "NEAR_GAP_001",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("1.231"), d("0.17"), d("2.231"), d("2.17"))
                ),
                Rectangle(d("0.80"), d("0.75"), d("1.60"), d("1.55")),
                Rectangle(d("0.10"), d("0.10"), d("2.40"), d("2.30"))
            ),
            Scenario(
                "NEAR_OVERLAP_001",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("1.229"), d("0.17"), d("2.229"), d("2.17"))
                ),
                Rectangle(d("0.80"), d("0.75"), d("1.60"), d("1.55")),
                Rectangle(d("0.10"), d("0.10"), d("2.40"), d("2.30"))
            ),
            Scenario(
                "CUTTER_TANGENT_BOUNDARY",
                listOf(Rectangle(d("0.23"), d("0.17"), d("2.23"), d("2.17"))),
                Rectangle(d("0.10"), d("0.50"), d("0.23"), d("1.50")),
                Rectangle(d("0.10"), d("0.10"), d("2.40"), d("2.30"))
            ),
            Scenario(
                "CUTTER_NEAR_BOUNDARY_001",
                listOf(Rectangle(d("0.23"), d("0.17"), d("2.23"), d("2.17"))),
                Rectangle(d("0.10"), d("0.50"), d("0.231"), d("1.50")),
                Rectangle(d("0.10"), d("0.10"), d("2.40"), d("2.30"))
            ),
            Scenario(
                "SUB_MM_SLOT_CHAIN",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("1.27"), d("0.17"), d("2.27"), d("2.17")),
                    Rectangle(d("3.27"), d("0.17"), d("3.37"), d("2.17"))
                ),
                Rectangle(d("0.80"), d("0.75"), d("1.60"), d("1.55")),
                Rectangle(d("0.10"), d("0.10"), d("3.50"), d("2.30"))
            )
        )
    }
}
