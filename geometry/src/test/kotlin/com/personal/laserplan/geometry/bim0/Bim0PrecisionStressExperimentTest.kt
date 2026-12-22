package com.personal.laserplan.geometry.bim0

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.locationtech.jts.algorithm.distance.DiscreteHausdorffDistance
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.geom.PrecisionModel
import org.locationtech.jts.geom.util.AffineTransformation
import org.locationtech.jts.operation.overlayng.OverlayNGRobust
import org.locationtech.jts.operation.overlayng.UnaryUnionNG
import org.locationtech.jts.precision.GeometryPrecisionReducer

/**
 * Stress campaign for G0.1 using analytically specified axis-aligned polygon fixtures.
 *
 * Test-only: this campaign does not call or certify production geometry. Grid sizes are
 * experimental candidates, not approved tolerances or a selected precision policy.
 * The small area comparison epsilon only accounts for Double arithmetic in the test oracle;
 * it is not a product geometry tolerance.
 */
class Bim0PrecisionStressExperimentTest {

    @Test
    fun floatingRobustUnionMatchesIndependentRectangleSweepOracle() {
        LOCATIONS.forEach { location ->
            SCENARIOS.forEach { scenario ->
                val inputs = scenario.rectangles.map { it.toGeometry(location.dx, location.dy) }
                val reference = OverlayNGRobust.union(inputs)

                assertTrue(reference.isValid, "${location.id}/${scenario.id}: invalid robust reference")
                assertEquals(
                    scenario.expectedArea().toDouble(),
                    reference.area,
                    AREA_ARITHMETIC_EPSILON,
                    "${location.id}/${scenario.id}: exact sweep area"
                )
                assertEquals(
                    scenario.expectedComponents,
                    reference.numGeometries,
                    "${location.id}/${scenario.id}: component count"
                )
                assertEquals(
                    scenario.expectedHoles,
                    countHoles(reference),
                    "${location.id}/${scenario.id}: hole count"
                )

                val permutations = listOf(
                    inputs,
                    inputs.reversed(),
                    inputs.indices.reversed().map(inputs::get)
                )
                permutations.forEachIndexed { index, ordered ->
                    val permuted = OverlayNGRobust.union(ordered)
                    assertTrue(permuted.isValid, "${location.id}/${scenario.id}: permutation=$index")
                    assertEquals(reference.area, permuted.area, AREA_ARITHMETIC_EPSILON)
                    assertEquals(reference.numGeometries, permuted.numGeometries)
                    assertEquals(
                        0.0,
                        DiscreteHausdorffDistance.distance(reference, permuted),
                        DISTANCE_ARITHMETIC_EPSILON
                    )
                }
            }
        }
    }

    @Test
    fun fixedPrecisionCampaignReportsTopologyAndErrorAcrossFramesAndDomainLocations() {
        val observations = mutableListOf<String>()

        LOCATIONS.forEach { location ->
            SCENARIOS.forEach { scenario ->
                val documentInputs = scenario.rectangles.map { it.toGeometry(location.dx, location.dy) }
                val documentReference = OverlayNGRobust.union(documentInputs)

                FRAMES.forEach frameLoop@{ frame ->
                    if (location.id == "ORIGIN" && frame == Frame.LOCAL_TEMPORARY) {
                        return@frameLoop
                    }

                    val toLocal = if (frame == Frame.LOCAL_TEMPORARY) {
                        AffineTransformation.translationInstance(-location.dx.toDouble(), -location.dy.toDouble())
                    } else {
                        AffineTransformation()
                    }
                    val toDocument = if (frame == Frame.LOCAL_TEMPORARY) {
                        AffineTransformation.translationInstance(location.dx.toDouble(), location.dy.toDouble())
                    } else {
                        AffineTransformation()
                    }
                    val localInputs = documentInputs.map(toLocal::transform)

                    Strategy.entries.forEach strategyLoop@{ strategy ->
                        if (strategy == Strategy.FLOATING_ROBUST) {
                            val result = toDocument.transform(OverlayNGRobust.union(localInputs))
                            observations += report(
                                location, scenario, frame, null, strategy, result, documentReference, 0L, null
                            )
                            return@strategyLoop
                        }

                        GRID_MM.forEach { grid ->
                            val started = System.nanoTime()
                            val precision = PrecisionModel(1.0 / grid)
                            try {
                                val prepared = if (
                                    strategy == Strategy.FIXED_INPUT_AND_OVERLAY ||
                                    strategy == Strategy.FIXED_INPUT_OVERLAY_OUTPUT
                                ) {
                                    localInputs.map { GeometryPrecisionReducer.reduce(it, precision) }
                                } else {
                                    localInputs
                                }
                                var result = UnaryUnionNG.union(prepared, precision)
                                if (strategy == Strategy.FIXED_INPUT_OVERLAY_OUTPUT) {
                                    result = GeometryPrecisionReducer.reduce(result, precision)
                                }
                                result = toDocument.transform(result)
                                observations += report(
                                    location, scenario, frame, grid, strategy, result, documentReference,
                                    (System.nanoTime() - started) / 1_000, null
                                )
                            } catch (failure: RuntimeException) {
                                observations += report(
                                    location, scenario, frame, grid, strategy, null, documentReference,
                                    (System.nanoTime() - started) / 1_000,
                                    "${failure::class.simpleName}: ${failure.message}"
                                )
                            }
                        }
                    }
                }
            }
        }

        observations.forEach(::println)
        // 5 scenarios × 9 location/frame combinations × 13 configurations.
        assertEquals(585, observations.size)
    }

    private fun report(
        location: Location,
        scenario: Scenario,
        frame: Frame,
        grid: Double?,
        strategy: Strategy,
        result: Geometry?,
        reference: Geometry,
        elapsedMicros: Long,
        error: String?
    ): String {
        val valid = result?.isValid
        val area = result?.area
        val areaError = area?.let { kotlin.math.abs(it - reference.area) }
        val hausdorff = result?.let { DiscreteHausdorffDistance.distance(it, reference) }
        return "g0.1-stress location=${location.id} scenario=${scenario.id} frame=$frame " +
            "gridMm=$grid strategy=$strategy valid=$valid areaMm2=$area " +
            "areaErrorMm2=$areaError hausdorffMm=$hausdorff components=${result?.numGeometries} " +
            "holes=${result?.let(::countHoles)} vertices=${result?.numPoints} " +
            "elapsedMicros=$elapsedMicros error=$error"
    }

    private fun countHoles(geometry: Geometry): Int = (0 until geometry.numGeometries).sumOf {
        val part = geometry.getGeometryN(it)
        if (part is Polygon) part.numInteriorRing else 0
    }

    private data class Rectangle(
        val minX: BigDecimal,
        val minY: BigDecimal,
        val maxX: BigDecimal,
        val maxY: BigDecimal
    ) {
        fun toGeometry(dx: BigDecimal, dy: BigDecimal): Polygon {
            val x1 = minX.add(dx).toDouble()
            val y1 = minY.add(dy).toDouble()
            val x2 = maxX.add(dx).toDouble()
            val y2 = maxY.add(dy).toDouble()
            val ring = FACTORY.createLinearRing(
                arrayOf(
                    Coordinate(x1, y1), Coordinate(x2, y1), Coordinate(x2, y2),
                    Coordinate(x1, y2), Coordinate(x1, y1)
                )
            )
            return FACTORY.createPolygon(ring)
        }
    }

    private data class Scenario(
        val id: String,
        val rectangles: List<Rectangle>,
        val expectedComponents: Int,
        val expectedHoles: Int
    ) {
        /** Exact union area for axis-aligned rectangles using decimal coordinate compression. */
        fun expectedArea(): BigDecimal {
            val xCuts = rectangles.flatMap { listOf(it.minX, it.maxX) }.distinct().sorted()
            var area = BigDecimal.ZERO
            for (index in 0 until xCuts.lastIndex) {
                val left = xCuts[index]
                val right = xCuts[index + 1]
                val active = rectangles.filter { it.minX < right && it.maxX > left }
                    .map { it.minY to it.maxY }
                    .sortedBy { it.first }
                if (active.isEmpty()) continue

                var intervalStart = active.first().first
                var intervalEnd = active.first().second
                var coveredY = BigDecimal.ZERO
                active.drop(1).forEach { interval ->
                    if (interval.first <= intervalEnd) {
                        if (interval.second > intervalEnd) intervalEnd = interval.second
                    } else {
                        coveredY = coveredY.add(intervalEnd.subtract(intervalStart))
                        intervalStart = interval.first
                        intervalEnd = interval.second
                    }
                }
                coveredY = coveredY.add(intervalEnd.subtract(intervalStart))
                area = area.add(right.subtract(left).multiply(coveredY))
            }
            return area
        }
    }

    private data class Location(val id: String, val dx: BigDecimal, val dy: BigDecimal)
    private enum class Frame { DOCUMENT, LOCAL_TEMPORARY }
    private enum class Strategy {
        FLOATING_ROBUST,
        FIXED_OVERLAY,
        FIXED_INPUT_AND_OVERLAY,
        FIXED_INPUT_OVERLAY_OUTPUT
    }

    private companion object {
        val ZERO = BigDecimal.ZERO
        val FACTORY = GeometryFactory()
        fun d(value: String) = BigDecimal(value)

        val SCENARIOS = listOf(
            Scenario(
                "PARTIAL_OVERLAP",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("2.26"), d("1.31")),
                    Rectangle(d("1.19"), d("0.61"), d("3.17"), d("1.79"))
                ),
                expectedComponents = 1,
                expectedHoles = 0
            ),
            Scenario(
                "NARROW_GAP",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("1.27"), d("0.17"), d("2.27"), d("2.17"))
                ),
                expectedComponents = 2,
                expectedHoles = 0
            ),
            Scenario(
                "NARROW_OVERLAP",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("1.19"), d("0.17"), d("2.19"), d("2.17"))
                ),
                expectedComponents = 1,
                expectedHoles = 0
            ),
            Scenario(
                "ONE_MM_AND_SUB_MM_FEATURES",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("1.23"), d("2.17")),
                    Rectangle(d("3.27"), d("0.17"), d("3.37"), d("2.17"))
                ),
                expectedComponents = 2,
                expectedHoles = 0
            ),
            Scenario(
                "ENCLOSED_HOLE",
                listOf(
                    Rectangle(d("0.23"), d("0.17"), d("2.43"), d("0.40")),
                    Rectangle(d("0.23"), d("1.77"), d("2.43"), d("2.00")),
                    Rectangle(d("0.23"), d("0.40"), d("0.46"), d("1.77")),
                    Rectangle(d("2.20"), d("0.40"), d("2.43"), d("1.77"))
                ),
                expectedComponents = 1,
                expectedHoles = 1
            )
        )

        val LOCATIONS = listOf(
            Location("ORIGIN", ZERO, ZERO),
            Location("NEAR_POSITIVE_LIMIT", d("1999990"), d("-999990")),
            Location("NEAR_NEGATIVE_LIMIT", d("-1999990"), d("999990")),\n            Location("FRACTIONAL_POSITIVE_OFFSET", d("1999990.37"), d("-999990.29")),\n            Location("FRACTIONAL_NEGATIVE_OFFSET", d("-1999990.37"), d("999990.29"))
        )
        val FRAMES = Frame.entries.toList()
        val GRID_MM = listOf(1.0, 0.1, 0.01, 0.001)
        const val AREA_ARITHMETIC_EPSILON = 1.0e-8
        const val DISTANCE_ARITHMETIC_EPSILON = 1.0e-8
    }
}
