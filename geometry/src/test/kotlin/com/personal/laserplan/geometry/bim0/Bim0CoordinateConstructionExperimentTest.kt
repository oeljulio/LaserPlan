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

                val localConstructed = scenario.toGeometries(BigDecimal.ZERO, BigDecimal.ZERO)
                val localResult = translate(
                    evaluate(localConstructed),
                    location.dx.toDouble(),
                    location.dy.toDouble()
                )
                record(
                    observations, location, scenario, Path.LOCAL_CONSTRUCTION,
                    localResult, expectedDocument
                )

                val documentConstructed = scenario.toGeometries(location.dx, location.dy)
                val documentResult = evaluate(documentConstructed)
                record(
                    observations, location, scenario, Path.DOCUMENT_CONSTRUCTION,
                    documentResult, expectedDocument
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
                    roundTripResult, expectedDocument
                )
            }
        }

        observations.forEach(::println)
        // 5 operation chains × 2 document offsets × 3 construction paths.
        assertEquals(30, observations.size)
        val failures = observations.filter { "error=null" !in it }
        assertTrue(failures.isEmpty(), failures.take(10).joinToString("\n"))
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
        reference: Geometry
    ) {
        val difference = OverlayNGRobust.overlay(result, reference, OverlayNG.SYMDIFFERENCE)
        val valid = result.isValid
        observations += "g0.1-coordinate-construction location=${location.id} scenario=${scenario.id} " +
            "path=$path valid=$valid areaMm2=${result.area} areaErrorMm2=${abs(result.area - reference.area)} " +
            "symDiffAreaMm2=${difference.area} hausdorffMm=${DiscreteHausdorffDistance.distance(result, reference)} " +
            "components=${result.numGeometries} holes=${countHoles(result)} " +
            "referenceComponents=${reference.numGeometries} referenceHoles=${countHoles(reference)} error=null"
        assertTrue(valid, observations.last())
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
    }

    private data class Location(val id: String, val dx: BigDecimal, val dy: BigDecimal)
    private enum class Path { LOCAL_CONSTRUCTION, DOCUMENT_CONSTRUCTION, DOCUMENT_ROUND_TRIP }

    private companion object {
        val FACTORY = GeometryFactory()
        fun d(value: String) = BigDecimal(value)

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
