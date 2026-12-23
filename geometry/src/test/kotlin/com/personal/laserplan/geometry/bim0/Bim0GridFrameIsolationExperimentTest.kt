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
import org.locationtech.jts.operation.overlayng.OverlayNG
import org.locationtech.jts.operation.overlayng.OverlayNGRobust
import org.locationtech.jts.operation.overlayng.UnaryUnionNG
import org.locationtech.jts.precision.GeometryPrecisionReducer
import java.math.BigDecimal

/**
 * Isolates fixed-grid phase from coordinate-frame translation for G0.1.
 *
 * Test-only experiment. It does not call or certify production geometry and does not
 * select a precision policy. The two phase modes distinguish a physically identical
 * document grid from a grid re-anchored to each computational frame.
 */
class Bim0GridFrameIsolationExperimentTest {

    @Test
    fun reportsDocumentAlignedAndFrameAlignedGridComparisons() {
        val observations = mutableListOf<String>()

        LOCATIONS.forEach { location ->
            SCENARIOS.forEach { scenario ->
                val documentInputs = scenario.rectangles.map {
                    rectangle(
                        it.x1 + location.dx,
                        it.y1 + location.dy,
                        it.x2 + location.dx,
                        it.y2 + location.dy
                    )
                }
                val reference = OverlayNGRobust.union(documentInputs)

                GRIDS.forEach { grid ->
                    val gridDecimal = BigDecimal(grid.toString())
                    PHASES.forEach { phase ->
                        val documentPhaseX = phase.x.multiply(gridDecimal)
                        val documentPhaseY = phase.y.multiply(gridDecimal)
                        val localInputs = documentInputs.map {
                            AffineTransformation.translationInstance(-location.dx, -location.dy).transform(it)
                        }

                        PRECISION_MODELS.forEach { precisionMode ->
                            val precision = when (precisionMode) {
                                PrecisionMode.RECIPROCAL_SCALE -> PrecisionModel(1.0 / grid)
                                PrecisionMode.DIRECT_GRID_SIZE -> PrecisionModel(-grid)
                            }

                            STRATEGIES.forEach { strategy ->
                                val started = System.nanoTime()
                                try {
                                    val documentResult = unionAtPhase(
                                        documentInputs, documentPhaseX.toDouble(), documentPhaseY.toDouble(),
                                        precision, strategy
                                    )
                                    PhaseMode.entries.forEach { phaseMode ->
                                        val localPhaseX = when (phaseMode) {
                                            PhaseMode.DOCUMENT_ALIGNED -> normalizeModulo(
                                                documentPhaseX.subtract(location.dxDecimal), gridDecimal
                                            )
                                            PhaseMode.FRAME_ALIGNED -> documentPhaseX
                                        }
                                        val localPhaseY = when (phaseMode) {
                                            PhaseMode.DOCUMENT_ALIGNED -> normalizeModulo(
                                                documentPhaseY.subtract(location.dyDecimal), gridDecimal
                                            )
                                            PhaseMode.FRAME_ALIGNED -> documentPhaseY
                                        }
                                        val localResult = unionAtPhase(
                                            localInputs, localPhaseX.toDouble(), localPhaseY.toDouble(),
                                            precision, strategy
                                        )
                                        val localInDocument = AffineTransformation
                                            .translationInstance(location.dx, location.dy)
                                            .transform(localResult)
                                        val symmetricDifference = OverlayNGRobust.overlay(
                                            documentResult, localInDocument, OverlayNG.SYMDIFFERENCE
                                        )
                                        val documentValid = documentResult.isValid
                                        val localValid = localInDocument.isValid
                                        val documentAreaError = abs(documentResult.area - reference.area)
                                        val localAreaError = abs(localInDocument.area - reference.area)
                                        val crossFrameHausdorff = DiscreteHausdorffDistance.distance(
                                            documentResult, localInDocument
                                        )
                                        val topologyEqual = documentResult.numGeometries == localInDocument.numGeometries &&
                                            countHoles(documentResult) == countHoles(localInDocument)
                                        observations +=
                                            "g0.1-frame-isolation location=${location.id} scenario=${scenario.id} " +
                                            "gridMm=$grid phaseX=${phase.x} phaseY=${phase.y} " +
                                            "precisionModel=$precisionMode strategy=$strategy phaseMode=$phaseMode " +
                                            "documentValid=$documentValid localValid=$localValid " +
                                            "documentAreaErrorMm2=$documentAreaError localAreaErrorMm2=$localAreaError " +
                                            "crossFrameSymDiffAreaMm2=${symmetricDifference.area} " +
                                            "crossFrameHausdorffMm=$crossFrameHausdorff topologyEqual=$topologyEqual " +
                                            "documentComponents=${documentResult.numGeometries} " +
                                            "localComponents=${localInDocument.numGeometries} " +
                                            "documentHoles=${countHoles(documentResult)} " +
                                            "localHoles=${countHoles(localInDocument)} " +
                                            "elapsedMicros=${(System.nanoTime() - started) / 1_000} error=null"
                                        assertTrue(documentValid, "Invalid document result: ${observations.last()}")
                                        assertTrue(localValid, "Invalid local result: ${observations.last()}")
                                    }
                                } catch (failure: RuntimeException) {
                                    observations +=
                                        "g0.1-frame-isolation location=${location.id} scenario=${scenario.id} " +
                                        "gridMm=$grid phaseX=${phase.x} phaseY=${phase.y} " +
                                        "precisionModel=$precisionMode strategy=$strategy error=" +
                                        "${failure::class.simpleName}: ${failure.message}"
                                }
                            }
                        }
                    }
                }
            }
        }

        observations.forEach(::println)
        // 5 scenarios × 2 locations × 3 grids × 4 phases × 2 precision models ×
        // 2 strategies × 2 frame/phase interpretations.
        assertEquals(960, observations.size)
        val failures = observations.filter { "error=null" !in it }
        assertTrue(failures.isEmpty(), failures.take(10).joinToString("\n"))
    }

    private fun unionAtPhase(
        inputs: List<Geometry>,
        phaseX: Double,
        phaseY: Double,
        precision: PrecisionModel,
        strategy: Strategy
    ): Geometry {
        val unphase = AffineTransformation.translationInstance(-phaseX, -phaseY)
        val rephase = AffineTransformation.translationInstance(phaseX, phaseY)
        val shifted = inputs.map(unphase::transform)
        val prepared = if (strategy == Strategy.REDUCE_INPUTS) {
            shifted.map { GeometryPrecisionReducer.reduce(it, precision) }
        } else {
            shifted
        }
        return rephase.transform(UnaryUnionNG.union(prepared, precision))
    }

    private fun normalizeModulo(value: BigDecimal, modulus: BigDecimal): BigDecimal {
        val remainder = value.remainder(modulus)
        return if (remainder.signum() < 0) remainder.add(modulus) else remainder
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
    private data class Scenario(val id: String, val rectangles: List<Rectangle>)
    private data class Location(val id: String, val dx: Double, val dy: Double) {
        val dxDecimal = BigDecimal(dx.toString())
        val dyDecimal = BigDecimal(dy.toString())
    }
    private data class Phase(val x: BigDecimal, val y: BigDecimal)

    private enum class PhaseMode { DOCUMENT_ALIGNED, FRAME_ALIGNED }
    private enum class PrecisionMode { RECIPROCAL_SCALE, DIRECT_GRID_SIZE }
    private enum class Strategy { OVERLAY_ONLY, REDUCE_INPUTS }

    private companion object {
        val FACTORY = GeometryFactory()
        val LOCATIONS = listOf(
            Location("FRACTIONAL_POSITIVE", 1_999_990.37, -999_990.29),
            Location("FRACTIONAL_NEGATIVE", -1_999_990.37, 999_990.29)
        )
        val GRIDS = listOf(0.1, 0.01, 0.001)
        val PHASES = listOf(
            Phase(BigDecimal("0.0"), BigDecimal("0.0")),
            Phase(BigDecimal("0.25"), BigDecimal("0.75")),
            Phase(BigDecimal("0.5"), BigDecimal("0.5")),
            Phase(BigDecimal("0.75"), BigDecimal("0.25"))
        )
        val PRECISION_MODELS = PrecisionMode.entries.toList()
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
}
