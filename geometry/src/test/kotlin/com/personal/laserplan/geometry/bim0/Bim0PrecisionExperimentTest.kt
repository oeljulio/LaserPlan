package com.personal.laserplan.geometry.bim0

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
 * Reproducible G0.1 experiments against the JTS version already declared by the project.
 * Test-only: these measurements neither call nor certify production geometry behaviour.
 * Grid sizes are experimental candidates, not approved tolerances or a selected policy.
 */
class Bim0PrecisionExperimentTest {
    private val factory = GeometryFactory()

    @Test
    fun compareFloatingFixedPrecisionAndTemporaryLocalFrames() {
        val scenarios = listOf(originScenario(), translatedScenario())
        val configurations = listOf<Double?>(null) + GRID_MM
        val observations = mutableListOf<Observation>()

        scenarios.forEach { scenario ->
            configurations.forEach { grid ->
                Strategy.entries.forEach { strategy ->
                    if ((grid == null) != (strategy == Strategy.FLOATING_ROBUST)) return@forEach
                    Frame.entries.forEach { frame ->
                        if (scenario.id == "ORIGIN" && frame == Frame.LOCAL_TEMPORARY) {
                            return@forEach
                        }
                        observations += observe(scenario, grid, strategy, frame)
                    }
                }
            }
        }

        val originBaseline = observations.single {
            it.scenario == "ORIGIN" && it.gridMm == null &&
                it.strategy == Strategy.FLOATING_ROBUST && it.frame == Frame.DOCUMENT
        }
        val translatedBaseline = observations.single {
            it.scenario == "TRANSLATED" && it.gridMm == null &&
                it.strategy == Strategy.FLOATING_ROBUST && it.frame == Frame.DOCUMENT
        }

        assertEquals(null, originBaseline.error)
        assertTrue(originBaseline.valid)
        assertEquals(2.2, originBaseline.areaMm2, AREA_TOLERANCE)
        assertEquals(2, originBaseline.components)
        assertEquals(0.0, originBaseline.hausdorffMm, DISTANCE_TOLERANCE)
        assertEquals(null, translatedBaseline.error)
        assertTrue(translatedBaseline.valid)
        assertEquals(originBaseline.areaMm2, translatedBaseline.areaMm2, AREA_TOLERANCE)
        assertEquals(originBaseline.components, translatedBaseline.components)

        // Full matrix is retained in CI logs: area, Hausdorff, topology, validity and cost.
        observations.forEach { println(it.logLine()) }
        assertEquals(39, observations.size)
    }

    @Test
    fun floatingRobustUnionIsInvariantUnderInputPermutation() {
        val expected = reference()
        val inputs = features()
        listOf(inputs, inputs.reversed(), listOf(inputs[1], inputs[0])).forEachIndexed { index, ordered ->
            val result = OverlayNGRobust.union(ordered)
            assertTrue(result.isValid, "permutation=$index")
            assertEquals(expected.area, result.area, AREA_TOLERANCE, "permutation=$index")
            assertEquals(0.0, DiscreteHausdorffDistance.distance(result, expected), DISTANCE_TOLERANCE, "permutation=$index")
        }
    }

    @Test
    fun oneMillimetreGuaranteeAndSubMillimetreExplorationAreReportedSeparately() {
        val inputs = features()
        val oneMm = rectangle(0.2, 0.2, 1.2, 2.2)
        val subMm = rectangle(3.2, 0.2, 3.3, 2.2)
        assertEquals(1.0, oneMm.envelopeInternal.width, DISTANCE_TOLERANCE)
        assertEquals(0.1, subMm.envelopeInternal.width, DISTANCE_TOLERANCE)
        assertEquals(2.2, OverlayNGRobust.union(inputs).area, AREA_TOLERANCE)

        GRID_MM.forEach { grid ->
            val precision = PrecisionModel(1.0 / grid)
            val reduced = inputs.map { GeometryPrecisionReducer.reduce(it, precision) }
            val result = UnaryUnionNG.union(reduced, precision)
            val distanceToOneMmFeature = result.distance(oneMm)
            println(
                "g0.1-feature gridMm=$grid areaMm2=${result.area} " +
                    "components=${result.numGeometries} valid=${result.isValid} " +
                    "oneMmDistanceMm=$distanceToOneMmFeature subMmWidthMm=${subMm.envelopeInternal.width}"
            )
            if (grid <= 0.1) {
                assertTrue(distanceToOneMmFeature <= DISTANCE_TOLERANCE,
                    "1 mm feature lost with grid=$grid mm")
            }
        }
    }

    private fun observe(s: Scenario, grid: Double?, strategy: Strategy, frame: Frame): Observation {
        val start = System.nanoTime()
        return try {
            val toLocal = if (frame == Frame.LOCAL_TEMPORARY) {
                AffineTransformation.translationInstance(-s.originX, -s.originY)
            } else AffineTransformation()
            val toDocument = if (frame == Frame.LOCAL_TEMPORARY) {
                AffineTransformation.translationInstance(s.originX, s.originY)
            } else AffineTransformation()
            val local = s.inputs.map(toLocal::transform)
            val precision = grid?.let { PrecisionModel(1.0 / it) }
            val prepared = if (
                strategy == Strategy.FIXED_INPUT_AND_OVERLAY ||
                strategy == Strategy.FIXED_INPUT_OVERLAY_OUTPUT
            ) {
                local.map { GeometryPrecisionReducer.reduce(it, requireNotNull(precision)) }
            } else local

            var result = if (precision == null) OverlayNGRobust.union(prepared)
                else UnaryUnionNG.union(prepared, precision)
            if (strategy == Strategy.FIXED_INPUT_OVERLAY_OUTPUT) {
                result = GeometryPrecisionReducer.reduce(result, requireNotNull(precision))
            }
            result = toDocument.transform(result)
            Observation(
                s.id, grid, strategy, frame, result.isValid, result.area,
                kotlin.math.abs(result.area - s.reference.area),
                DiscreteHausdorffDistance.distance(result, s.reference), result.numGeometries,
                holes(result), result.numPoints, (System.nanoTime() - start) / 1_000, null
            )
        } catch (failure: RuntimeException) {
            Observation(
                s.id, grid, strategy, frame, false, Double.NaN, Double.NaN, Double.NaN,
                -1, -1, -1, (System.nanoTime() - start) / 1_000,
                "${failure::class.simpleName}: ${failure.message}"
            )
        }
    }

    private fun originScenario() = Scenario("ORIGIN", features(), reference(), 0.0, 0.0)

    private fun translatedScenario(): Scenario {
        val x = 1_999_000.0
        val y = -1_000_000.0
        val move = AffineTransformation.translationInstance(x, y)
        return Scenario("TRANSLATED", features().map(move::transform), move.transform(reference()), x, y)
    }

    private fun features(): List<Geometry> = listOf(
        rectangle(0.2, 0.2, 1.2, 2.2), // 1 mm wide
        rectangle(3.2, 0.2, 3.3, 2.2)  // 0.1 mm exploratory feature
    )

    private fun reference(): Geometry =
        factory.createMultiPolygon(features().map { it as Polygon }.toTypedArray())

    private fun rectangle(x1: Double, y1: Double, x2: Double, y2: Double): Polygon {
        val ring = factory.createLinearRing(arrayOf(
            Coordinate(x1, y1), Coordinate(x2, y1), Coordinate(x2, y2),
            Coordinate(x1, y2), Coordinate(x1, y1)
        ))
        return factory.createPolygon(ring)
    }

    private fun holes(g: Geometry): Int = (0 until g.numGeometries).sumOf {
        val part = g.getGeometryN(it)
        if (part is Polygon) part.numInteriorRing else 0
    }

    private data class Scenario(
        val id: String, val inputs: List<Geometry>, val reference: Geometry,
        val originX: Double, val originY: Double
    )

    private data class Observation(
        val scenario: String, val gridMm: Double?, val strategy: Strategy, val frame: Frame,
        val valid: Boolean, val areaMm2: Double, val areaErrorMm2: Double,
        val hausdorffMm: Double, val components: Int, val holes: Int, val vertices: Int,
        val elapsedMicros: Long, val error: String?
    ) {
        fun logLine() =
            "g0.1 scenario=$scenario gridMm=$gridMm strategy=$strategy frame=$frame " +
                "valid=$valid areaMm2=$areaMm2 areaErrorMm2=$areaErrorMm2 " +
                "hausdorffMm=$hausdorffMm components=$components holes=$holes " +
                "vertices=$vertices elapsedMicros=$elapsedMicros error=$error"
    }

    private enum class Strategy {
        FLOATING_ROBUST, FIXED_OVERLAY, FIXED_INPUT_AND_OVERLAY, FIXED_INPUT_OVERLAY_OUTPUT
    }
    private enum class Frame { DOCUMENT, LOCAL_TEMPORARY }

    private companion object {
        val GRID_MM = listOf(1.0, 0.1, 0.01, 0.001)
        const val AREA_TOLERANCE = 1.0e-9
        const val DISTANCE_TOLERANCE = 1.0e-9
    }
}
