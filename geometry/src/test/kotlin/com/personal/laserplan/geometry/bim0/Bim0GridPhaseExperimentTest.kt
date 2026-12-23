package com.personal.laserplan.geometry.bim0

import kotlin.math.abs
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
 * Test-only G0.1 experiment isolating precision-grid origin/phase from coordinate frame.
 *
 * Phase is applied by translating coordinates before fixed-precision operations and reversing
 * that translation afterwards. This is an experimental simulation, not a production strategy
 * or an approved precision/tolerance policy.
 */
class Bim0GridPhaseExperimentTest {

    @Test
    fun reportsGridPhaseSensitivityAcrossDocumentAndLocalFrames() {
        val observations = mutableListOf<String>()

        LOCATIONS.forEach { location ->
            SCENARIOS.forEach { scenario ->
                val documentInputs = scenario.rectangles.map {
                    rectangle(it.x1 + location.dx, it.y1 + location.dy, it.x2 + location.dx, it.y2 + location.dy)
                }
                val reference = OverlayNGRobust.union(documentInputs)

                Frame.entries.forEach { frame ->
                    val toFrame = if (frame == Frame.LOCAL) {
                        AffineTransformation.translationInstance(-location.dx, -location.dy)
                    } else {
                        AffineTransformation()
                    }
                    val toDocument = if (frame == Frame.LOCAL) {
                        AffineTransformation.translationInstance(location.dx, location.dy)
                    } else {
                        AffineTransformation()
                    }
                    val frameInputs = documentInputs.map(toFrame::transform)

                    GRIDS.forEach { grid ->
                        val precision = PrecisionModel(1.0 / grid)
                        PHASES.forEach { phase ->
                            val unphase = AffineTransformation.translationInstance(-phase.x * grid, -phase.y * grid)
                            val rephase = AffineTransformation.translationInstance(phase.x * grid, phase.y * grid)
                            STRATEGIES.forEach { strategy ->
                                val started = System.nanoTime()
                                val shifted = frameInputs.map(unphase::transform)
                                val prepared = if (strategy == Strategy.REDUCE_INPUTS) {
                                    shifted.map { GeometryPrecisionReducer.reduce(it, precision) }
                                } else {
                                    shifted
                                }
                                val fixed = UnaryUnionNG.union(prepared, precision)
                                val result = toDocument.transform(rephase.transform(fixed))
                                val elapsedMicros = (System.nanoTime() - started) / 1_000
                                val valid = result.isValid
                                val areaError = abs(result.area - reference.area)
                                val hausdorff = DiscreteHausdorffDistance.distance(result, reference)
                                val components = result.numGeometries
                                val holes = countHoles(result)
                                observations += "g0.1-phase location=${location.id} scenario=${scenario.id} " +
                                    "frame=$frame gridMm=$grid phaseX=${phase.x} phaseY=${phase.y} " +
                                    "strategy=$strategy valid=$valid areaErrorMm2=$areaError " +
                                    "hausdorffMm=$hausdorff components=$components holes=$holes " +
                                    "elapsedMicros=$elapsedMicros"
                                assertTrue(valid, "Invalid result: ${observations.last()}")
                            }
                        }
                    }
                }
            }
        }

        observations.forEach(::println)
        // 5 scenarios × 2 fractional locations × 2 frames × 2 grids × 4 phases × 2 strategies.
        assertEquals(320, observations.size)
    }

    private fun rectangle(x1: Double, y1: Double, x2: Double, y2: Double): Polygon {
        val ring = FACTORY.createLinearRing(
            arrayOf(
                Coordinate(x1, y1), Coordinate(x2, y1), Coordinate(x2, y2),
                Coordinate(x1, y2), Coordinate(x1, y1)
            )
        )
        return FACTORY.createPolygon(ring)
    }

    private fun countHoles(geometry: Geometry): Int = (0 until geometry.numGeometries).sumOf {
        val part = geometry.getGeometryN(it)
        if (part is Polygon) part.numInteriorRing else 0
    }

    private data class Rectangle(val x1: Double, val y1: Double, val x2: Double, val y2: Double)
    private data class Location(val id: String, val dx: Double, val dy: Double)
    private data class Phase(val x: Double, val y: Double)
    private enum class Frame { DOCUMENT, LOCAL }
    private enum class Strategy { OVERLAY_ONLY, REDUCE_INPUTS }

    private companion object {
        val FACTORY = GeometryFactory()
        val LOCATIONS = listOf(
            Location("FRACTIONAL_POSITIVE", 1_999_990.37, -999_990.29),
            Location("FRACTIONAL_NEGATIVE", -1_999_990.37, 999_990.29)
        )
        val GRIDS = listOf(0.1, 0.01)
        val PHASES = listOf(
            Phase(0.0, 0.0),
            Phase(0.25, 0.75),
            Phase(0.5, 0.5),
            Phase(0.75, 0.25)
        )
        val STRATEGIES = Strategy.entries.toList()
        val SCENARIOS = listOf(
            Scenario("PARTIAL_OVERLAP", listOf(
                Rectangle(0.23, 0.17, 2.26, 1.31),
                Rectangle(1.19, 0.61, 3.17, 1.79)
            )),
            Scenario("NARROW_GAP", listOf(
                Rectangle(0.23, 0.17, 1.23, 2.17),
                Rectangle(1.27, 0.17, 2.27, 2.17)
            )),
            Scenario("NARROW_OVERLAP", listOf(
                Rectangle(0.23, 0.17, 1.23, 2.17),
                Rectangle(1.19, 0.17, 2.19, 2.17)
            )),
            Scenario("ONE_MM_AND_SUB_MM_FEATURES", listOf(
                Rectangle(0.23, 0.17, 1.23, 2.17),
                Rectangle(3.27, 0.17, 3.37, 2.17)
            )),
            Scenario("ENCLOSED_HOLE", listOf(
                Rectangle(0.23, 0.17, 2.43, 0.40),
                Rectangle(0.23, 1.77, 2.43, 2.00),
                Rectangle(0.23, 0.40, 0.46, 1.77),
                Rectangle(2.20, 0.40, 2.43, 1.77)
            ))
        )
    }

    private data class Scenario(val id: String, val rectangles: List<Rectangle>)
}
