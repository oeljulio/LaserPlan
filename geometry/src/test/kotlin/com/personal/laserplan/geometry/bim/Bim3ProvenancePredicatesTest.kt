package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Bim3ProvenancePredicatesTest {
    @Test
    fun acceptsOverlayCoordinateWithinItsSingleUlpRepresentationBound() {
        val y = 1_000.0
        val rounded = Math.nextUp(y)

        assertTrue(
            Bim3ProvenancePredicates.pointOnSourceSegment(
                500.0, rounded, 0.0, y, 1_000.0, y
            )
        )
    }

    @Test
    fun rejectsPointBeyondItsUlpRepresentationBound() {
        val y = 1_000.0
        val twiceRounded = Math.nextUp(Math.nextUp(y))

        assertFalse(
            Bim3ProvenancePredicates.pointOnSourceSegment(
                500.0, twiceRounded, 0.0, y, 1_000.0, y
            )
        )
    }

    @Test
    fun acceptsRoundedIntersectionOnObliqueSourceEdge() {
        assertTrue(
            Bim3ProvenancePredicates.pointOnSourceSegment(
                20.71067811865474, -50.0,
                35.35533905932737, -35.35533905932737,
                -964.6446609406726, -1_035.3553390593274
            )
        )
    }

    @Test
    fun doesNotAcceptCoincidentPointOutsideSourceSegmentExtent() {
        assertFalse(
            Bim3ProvenancePredicates.pointOnSourceSegment(
                1_001.0, 1_000.0, 0.0, 1_000.0, 1_000.0, 1_000.0
            )
        )
    }
}
