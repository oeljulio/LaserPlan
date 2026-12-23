package com.personal.laserplan.geometry.bim0

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Point
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.geom.util.AffineTransformation
import org.locationtech.jts.operation.overlayng.OverlayNGRobust

/**
 * Test-only executable reference for the G0.2 band/profile contract.
 *
 * It exercises JTS primitives and independent analytic expectations; it is not
 * production BIM geometry and does not certify the future constructive kernel.
 */
class Bim0BandJoinExperimentTest {
    private val factory = GeometryFactory()

    @Test
    fun orthogonalLTCrossJoinsHaveOnePhysicalUnionAndAnalyticArea() {
        val horizontal = rectangle(0.0, 0.0, 1000.0, 100.0)
        val verticalLong = rectangle(0.0, 0.0, 100.0, 1000.0)
        val verticalShort = rectangle(450.0, 0.0, 550.0, 500.0)

        assertUnionArea(listOf(horizontal, verticalLong), 190_000.0, "L")
        assertUnionArea(listOf(horizontal, verticalShort), 140_000.0, "T")
        assertUnionArea(
            listOf(horizontal, rectangle(450.0, -450.0, 550.0, 550.0)),
            190_000.0,
            "cross"
        )
    }

    @Test
    fun obliqueJoinIsValidAndInvariantUnderInputPermutation() {
        val base = rectangle(-500.0, -50.0, 500.0, 50.0)
        val oblique = AffineTransformation.rotationInstance(Math.toRadians(31.0))
            .transform(rectangle(-500.0, -50.0, 500.0, 50.0))
        val expected = OverlayNGRobust.union(listOf(base, oblique))
        val permuted = OverlayNGRobust.union(listOf(oblique, base))

        assertTrue(expected.isValid)
        assertTrue(permuted.isValid)
        assertEquals(expected.area, permuted.area, 1.0e-8)
        assertEquals(0.0, expected.symDifference(permuted).area, 1.0e-8)
    }

    @Test
    fun zBandsActivateOnlyWallsCoveringTheWholeHalfOpenInterval() {
        val walls = listOf(
            WallProfile("W-A", rectangle(0.0, 0.0, 1000.0, 100.0), 0.0, 3000.0),
            WallProfile("W-B", rectangle(450.0, -450.0, 550.0, 550.0), 1000.0, 2500.0)
        )

        val bands = deriveBands(walls)
        assertEquals(listOf(0.0 to 1000.0, 1000.0 to 2500.0, 2500.0 to 3000.0),
            bands.map { it.zBottom to it.zTop })
        assertEquals(listOf(setOf("W-A"), setOf("W-A", "W-B"), setOf("W-A")),
            bands.map { it.activeWallIds })
        assertEquals(listOf(100_000.0, 190_000.0, 100_000.0), bands.map { it.profile.area })
        assertEquals(435_000_000.0, bands.sumOf { it.profile.area * (it.zTop - it.zBottom) })
        assertTrue(bands.all { it.profile.isValid && it.zTop > it.zBottom })
    }

    @Test
    fun openingCutsOnlyItsHostContributionAndDoesNotEraseIntersectingWall() {
        val host = WallProfile(
            "W-H",
            rectangle(0.0, 0.0, 1000.0, 100.0),
            0.0,
            3000.0,
            openings = listOf(rectangle(450.0, 0.0, 550.0, 100.0))
        )
        val crossing = WallProfile(
            "W-X",
            rectangle(450.0, -450.0, 550.0, 550.0),
            0.0,
            3000.0
        )

        val result = deriveBands(listOf(host, crossing)).single().profile
        assertTrue(result.isValid)
        assertTrue(result.covers(point(500.0, 50.0)), "the non-host wall still contributes material")
        assertTrue(result.covers(point(200.0, 50.0)), "host material outside the opening remains")
        assertTrue(result.covers(point(500.0, 200.0)), "crossing wall remains intact")
        assertEquals(190_000.0, result.area)
    }

    @Test
    fun openingOutsideOtherContributionsCreatesARealVoidWithoutMovingIt() {
        val host = WallProfile(
            "W-H",
            rectangle(0.0, 0.0, 1000.0, 100.0),
            0.0,
            3000.0,
            openings = listOf(rectangle(100.0, 0.0, 200.0, 100.0))
        )
        val crossing = WallProfile(
            "W-X",
            rectangle(450.0, -450.0, 550.0, 550.0),
            0.0,
            3000.0
        )

        val result = deriveBands(listOf(host, crossing)).single().profile
        assertFalse(result.covers(point(150.0, 50.0)), "opening must remain at its declared position")
        assertTrue(result.covers(point(500.0, 50.0)), "unrelated wall contribution must remain")
        assertEquals(180_000.0, result.area)
    }

    @Test
    fun narrowGapRemainsDisconnectedAndIsNotPromotedToTopologicalConnectivity() {
        val left = rectangle(0.0, 0.0, 1000.0, 100.0)
        val right = rectangle(1000.1, 0.0, 2000.1, 100.0)
        val union = OverlayNGRobust.union(listOf(left, right))

        assertTrue(union.isValid)
        assertEquals(2, union.numGeometries)
    }

    private fun assertUnionArea(inputs: List<Geometry>, expectedArea: Double, label: String) {
        val union = OverlayNGRobust.union(inputs)
        assertTrue(union.isValid, label)
        assertEquals(expectedArea, union.area, 1.0e-8, label)
        assertEquals(union.area, OverlayNGRobust.union(inputs.reversed()).area, 1.0e-8, label)
    }

    private fun deriveBands(walls: List<WallProfile>): List<DerivedBand> {
        val cuts = walls.flatMap { listOf(it.zBase, it.zTop) }.distinct().sorted()
        return cuts.zipWithNext().mapNotNull { (bottom, top) ->
            if (top <= bottom) return@mapNotNull null
            val active = walls.filter { it.zBase <= bottom && it.zTop >= top }
            if (active.isEmpty()) return@mapNotNull null
            val survivingProfiles = active.map { wall ->
                wall.openings.fold(wall.profile as Geometry) { profile, opening ->
                    profile.difference(opening)
                }
            }
            val union = OverlayNGRobust.union(survivingProfiles)
            DerivedBand(bottom, top, active.map { it.id }.toSet(), union)
        }
    }

    private fun rectangle(x1: Double, y1: Double, x2: Double, y2: Double): Polygon =
        factory.createPolygon(
            arrayOf(
                Coordinate(x1, y1),
                Coordinate(x2, y1),
                Coordinate(x2, y2),
                Coordinate(x1, y2),
                Coordinate(x1, y1)
            )
        )

    private fun point(x: Double, y: Double): Point = factory.createPoint(Coordinate(x, y))

    private data class WallProfile(
        val id: String,
        val profile: Polygon,
        val zBase: Double,
        val zTop: Double,
        val openings: List<Polygon> = emptyList()
    )

    private data class DerivedBand(
        val zBottom: Double,
        val zTop: Double,
        val activeWallIds: Set<String>,
        val profile: Geometry
    )
}
