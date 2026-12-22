package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertFailsWith

class BimDocumentTest {

    @Test
    fun createsWallAndDerivesItsPlanFootprintFromTheSameModel() {
        val source = BimDocument.empty()
        val created = source.createWall(BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0))

        assertEquals(0L, source.revision)
        assertEquals(0, source.walls().size)
        assertEquals(1L, created.document.revision)
        assertEquals(1, created.document.walls().size)
        assertEquals(4_000.0, created.document.wallLengthMm(created.wallId))
        val footprint = created.document.wallFootprint(created.wallId)
        assertEquals(4, footprint.size)
        assertEquals(150.0, footprint.first().yMm - footprint.last().yMm)
    }

    @Test
    fun updatesLengthThicknessAndHeightAtomically() {
        val created = BimDocument.empty().createWall(BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0))
        val updated = created.document.updateWall(
            created.wallId,
            BimWallProperties(lengthMm = 4_500.0, thicknessMm = 200.0, heightMm = 3_000.0)
        )

        assertEquals(1L, created.document.revision)
        assertEquals(2L, updated.revision)
        assertEquals(4_500.0, updated.wallLengthMm(created.wallId))
        assertEquals(200.0, updated.wall(created.wallId)?.thicknessMm)
        assertEquals(3_000.0, updated.wall(created.wallId)?.heightMm)
        assertEquals(4_000.0, created.document.wallLengthMm(created.wallId))
    }

    @Test
    fun rejectsInvalidUpdateWithoutChangingSourceDocument() {
        val created = BimDocument.empty().createWall(BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0))

        assertFailsWith<BimModelException> {
            created.document.updateWall(
                created.wallId,
                BimWallProperties(4_000.0, Double.NaN, 2_700.0)
            )
        }
        assertEquals(1L, created.document.revision)
        assertEquals(150.0, created.document.wall(created.wallId)?.thicknessMm)
    }

    @Test
    fun doesNotInferSharedTopologyFromNearbyCoordinates() {
        val first = BimDocument.empty().createWall(
            BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0)
        )
        val second = first.document.createWall(
            BimPoint2(1_000.5, 0.0), BimPoint2(2_000.0, 0.0)
        )
        val firstWall = second.document.wall(first.wallId)!!
        val secondWall = second.document.wall(second.wallId)!!

        assertNotEquals(firstWall.endVertexId, secondWall.startVertexId)
        assertEquals(4, second.document.vertices().size)
    }

    @Test
    fun explicitVertexReferenceCreatesSharedTopology() {
        val first = BimDocument.empty().createWall(
            BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0)
        )
        val sharedVertexId = first.document.wall(first.wallId)!!.endVertexId
        val second = first.document.createWallFromVertex(
            sharedVertexId, BimPoint2(1_000.0, 1_000.0)
        )
        val firstWall = second.document.wall(first.wallId)!!
        val secondWall = second.document.wall(second.wallId)!!

        assertEquals(firstWall.endVertexId, secondWall.startVertexId)
        assertEquals(3, second.document.vertices().size)
    }

    @Test
    fun rejectsLengthChangeWhenEndVertexIsShared() {
        val first = BimDocument.empty().createWall(
            BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0)
        )
        val sharedEnd = first.document.wall(first.wallId)!!.endVertexId
        val connected = first.document.createWallFromVertex(
            sharedEnd, BimPoint2(1_000.0, 1_000.0)
        )

        assertFailsWith<BimModelException> {
            connected.document.updateWall(
                first.wallId,
                BimWallProperties(1_500.0, 150.0, 2_700.0)
            )
        }
        assertEquals(2L, connected.document.revision)
        assertEquals(1_000.0, connected.document.wallLengthMm(first.wallId))
    }

    @Test
    fun rejectsProjectExtentBeyondApprovedHorizontalDomain() {
        assertFailsWith<BimModelException> {
            BimDocument.empty().createWall(
                BimPoint2(-1_500_000.0, 0.0),
                BimPoint2(1_500_000.0, 0.0)
            )
        }
    }

    @Test
    fun acceptsWallAtApprovedUpperZBoundaryAndRejectsBeyondIt() {
        val accepted = BimDocument.empty().createWall(
            BimPoint2(0.0, 0.0),
            BimPoint2(1_000.0, 0.0),
            heightMm = BimDocument.MAX_Z_MM
        )
        assertEquals(BimDocument.MAX_Z_MM, accepted.document.wall(accepted.wallId)?.heightMm)

        assertFailsWith<BimModelException> {
            BimDocument.empty().createWall(
                BimPoint2(0.0, 0.0),
                BimPoint2(1_000.0, 0.0),
                heightMm = BimDocument.MAX_Z_MM + 0.1
            )
        }
    }

    @Test
    fun rejectsZeroLengthWall() {
        assertFailsWith<BimModelException> {
            BimDocument.empty().createWall(BimPoint2(100.0, 100.0), BimPoint2(100.0, 100.0))
        }
    }
}
