package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BimSnapEngineTest {
    private fun document(axes: List<Pair<BimPoint2, BimPoint2>>): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single().copy(heightMm = 6_000.0)
        val levelId = level.id
        val nodes = LinkedHashMap<Pair<Double, Double>, BimNode>()
        fun node(point: BimPoint2): BimNode = nodes.getOrPut(point.xMm to point.yMm) {
            BimNode(BimNodeId("n-${nodes.size}"), levelId, point)
        }
        val walls = axes.mapIndexed { index, axis ->
            BimWall(
                BimWallId("w-$index"), node(axis.first).id, node(axis.second).id,
                levelId, index * 3_000.0, 100.0, 2_700.0
            )
        }
        return BimCommandProcessor.execute(
            empty,
            BimCommand.Batch(listOf(BimCommand.PutLevel(level)) +
                nodes.values.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document
    }

    @Test fun nodeHasPriorityAndPreservesBimIdentity() {
        val doc = document(listOf(BimPoint2(0.0, 0.0) to BimPoint2(1_000.0, 0.0)))
        val level = doc.levels().single().id
        val result = BimSnapEngine.snap(doc, level, BimPoint2(3.0, 2.0), 20.0)
        assertEquals(BimSnapKind.NODE, result.candidate?.kind)
        assertEquals("n-0", result.candidate?.sourceIds?.single())
        assertEquals(BimPoint2(0.0, 0.0), result.point)
    }

    @Test fun midpointIsCapturedWithinScreenDerivedTolerance() {
        val doc = document(listOf(BimPoint2(0.0, 0.0) to BimPoint2(1_000.0, 0.0)))
        val result = BimSnapEngine.snap(doc, doc.levels().single().id, BimPoint2(503.0, 5.0), 20.0)
        assertEquals(BimSnapKind.MIDPOINT, result.candidate?.kind)
        assertEquals(BimPoint2(500.0, 0.0), result.point)
    }

    @Test fun intersectionIsDeterministicAndUsesBothWallIds() {
        val doc = document(listOf(
            BimPoint2(-500.0, 0.0) to BimPoint2(500.0, 0.0),
            BimPoint2(0.0, -500.0) to BimPoint2(0.0, 500.0)
        ))
        val result = BimSnapEngine.snap(doc, doc.levels().single().id, BimPoint2(2.0, 2.0), 20.0)
        assertEquals(BimSnapKind.INTERSECTION, result.candidate?.kind)
        assertEquals(listOf("w-0", "w-1"), result.candidate?.sourceIds)
        assertEquals(BimPoint2(0.0, 0.0), result.point)
    }

    @Test fun infiniteLineIntersectionOutsideSegmentsIsNotCaptured() {
        val doc = document(listOf(
            BimPoint2(0.0, 0.0) to BimPoint2(100.0, 0.0),
            BimPoint2(200.0, 50.0) to BimPoint2(200.0, 150.0)
        ))
        val result = BimSnapEngine.snap(
            doc, doc.levels().single().id, BimPoint2(200.0, 2.0), 10.0,
            BimSnapContext(enabledKinds = setOf(BimSnapKind.INTERSECTION))
        )
        assertNull(result.candidate)
    }

    /** Muro horizontal de 100 mm con su contorno visible. */
    private fun faceSnap(cursor: BimPoint2, kinds: Set<BimSnapKind>): BimSnapResult {
        val doc = document(listOf(BimPoint2(0.0, 0.0) to BimPoint2(1_000.0, 0.0)))
        val loop = listOf(
            BimPoint2(0.0, -50.0), BimPoint2(1_000.0, -50.0), BimPoint2(1_000.0, 50.0), BimPoint2(0.0, 50.0)
        )
        return BimSnapEngine.snap(
            doc, doc.levels().single().id, cursor, 100.0,
            BimSnapContext(enabledKinds = kinds, faceLoops = listOf(loop))
        )
    }

    @Test fun visibleCornerOfAWallIsCaptured() {
        val result = faceSnap(BimPoint2(1_010.0, 60.0), setOf(BimSnapKind.FACE_CORNER))
        assertEquals(BimSnapKind.FACE_CORNER, result.candidate?.kind)
        assertEquals(BimPoint2(1_000.0, 50.0), result.point)
    }

    @Test fun axisWinsInsideTheWallBodyAndFaceWinsOutside() {
        val kinds = setOf(BimSnapKind.FACE, BimSnapKind.ON_AXIS)
        val inside = faceSnap(BimPoint2(300.0, 40.0), kinds)
        assertEquals(BimSnapKind.ON_AXIS, inside.candidate?.kind)
        assertEquals(BimPoint2(300.0, 0.0), inside.point)
        val outside = faceSnap(BimPoint2(300.0, 80.0), kinds)
        assertEquals(BimSnapKind.FACE, outside.candidate?.kind)
        assertEquals(BimPoint2(300.0, 50.0), outside.point)
    }

    @Test fun trackingAlignsWithNodesFarAway() {
        val result = faceSnap(
            BimPoint2(1_004.0, 3_000.0), setOf(BimSnapKind.TRACKING, BimSnapKind.NODE)
        )
        assertEquals(BimSnapKind.TRACKING, result.candidate?.kind)
        assertEquals(BimPoint2(1_000.0, 3_000.0), result.point)
    }

    @Test fun orthoAndPolarUseDeterministicDirections() {
        val origin = BimPoint2(0.0, 0.0)
        assertEquals(BimPoint2(100.0, 0.0), BimAngularConstraint.ortho(origin, BimPoint2(100.0, 12.0)))
        val polar = BimAngularConstraint.polar(origin, BimPoint2(100.0, 90.0), 45.0)
        assertEquals(95.0, polar.xMm, 1e-6)
        assertEquals(95.0, polar.yMm, 1e-6)
    }

    @Test fun explicitNodeSnapTakesPrecedenceOverOrtho() {
        val doc = document(listOf(BimPoint2(0.0, 0.0) to BimPoint2(1_000.0, 0.0)))
        val level = doc.levels().single().id
        val snap = BimSnapEngine.snap(doc, level, BimPoint2(3.0, 2.0), 20.0)
        val result = BimAngularConstraint.applyToSnap(
            BimPoint2(0.0, 500.0), snap, orthoEnabled = true,
            polarEnabled = false, polarStepDegrees = 15.0
        )
        assertEquals(snap.point, result.point)
    }

    @Test fun perpendicularCaptureUsesTheActiveWallSegment() {
        val doc = document(listOf(BimPoint2(0.0, 0.0) to BimPoint2(1_000.0, 0.0)))
        val context = BimSnapContext(
            enabledKinds = setOf(BimSnapKind.PERPENDICULAR),
            referencePoint = BimPoint2(300.0, 500.0)
        )
        val result = BimSnapEngine.snap(doc, doc.levels().single().id, BimPoint2(303.0, 2.0), 20.0, context)
        assertEquals(BimSnapKind.PERPENDICULAR, result.candidate?.kind)
        assertEquals(BimPoint2(300.0, 0.0), result.point)
    }

    @Test fun gridIsOnlyUsedWhenExplicitlyEnabled() {
        val doc = BimDocument.empty()
        val level = doc.levels().single().id
        val cursor = BimPoint2(123.0, 456.0)
        val off = BimSnapEngine.snap(doc, level, cursor, 10.0)
        assertNull(off.candidate)
        val on = BimSnapEngine.snap(
            doc, level, cursor, 10.0,
            BimSnapContext(enabledKinds = emptySet(), gridEnabled = true, gridMm = 100.0)
        )
        assertEquals(BimSnapKind.GRID, on.candidate?.kind)
        assertEquals(BimPoint2(100.0, 500.0), on.point)
    }

    @Test fun fixedLengthPreservesResolvedDirection() {
        val point = BimAngularConstraint.withLength(BimPoint2(0.0, 0.0), BimPoint2(3.0, 4.0), 1_000.0)
        assertEquals(600.0, point.xMm, 1e-9)
        assertEquals(800.0, point.yMm, 1e-9)
    }

    @Test fun perpendicularCaptureDoesNotExtendBeyondSegment() {
        val doc = document(listOf(BimPoint2(0.0, 0.0) to BimPoint2(1_000.0, 0.0)))
        val context = BimSnapContext(
            enabledKinds = setOf(BimSnapKind.PERPENDICULAR),
            referencePoint = BimPoint2(1_500.0, 500.0)
        )
        val result = BimSnapEngine.snap(doc, doc.levels().single().id, BimPoint2(1_000.0, 2.0), 20.0, context)
        assertNull(result.candidate)
    }

    @Test fun parallelCaptureUsesReferencePointAndExistingWallDirection() {
        val doc = document(listOf(BimPoint2(0.0, 0.0) to BimPoint2(1_000.0, 0.0)))
        val context = BimSnapContext(
            enabledKinds = setOf(BimSnapKind.PARALLEL),
            referencePoint = BimPoint2(100.0, 300.0)
        )
        val result = BimSnapEngine.snap(doc, doc.levels().single().id, BimPoint2(400.0, 302.0), 10.0, context)
        assertEquals(BimSnapKind.PARALLEL, result.candidate?.kind)
        assertEquals(BimPoint2(400.0, 300.0), result.point)
    }

    @Test fun draftingCircleCenterAndQuadrantsAreCaptured() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val circle = BimDraftingCircle(BimDraftingId("circle"), level, BimPoint2(500.0, 500.0), 100.0)
        val doc = BimCommandProcessor.execute(empty, BimCommand.PutDrafting(circle)).document
        val center = BimSnapEngine.snap(doc, level, BimPoint2(502.0, 503.0), 10.0)
        assertEquals(BimSnapKind.CENTER, center.candidate?.kind)
        assertEquals(BimPoint2(500.0, 500.0), center.point)
        val quadrant = BimSnapEngine.snap(doc, level, BimPoint2(603.0, 501.0), 10.0)
        assertEquals(BimSnapKind.QUADRANT, quadrant.candidate?.kind)
        assertEquals(BimPoint2(600.0, 500.0), quadrant.point)
    }

    @Test fun draftingRectangleCenterAndPolylineVerticesAreCaptured() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val rectangle = BimDraftingRectangle(BimDraftingId("rect"), level, BimPoint2(1_000.0, 1_000.0), 200.0, 100.0)
        val polyline = BimDraftingPolyline(
            BimDraftingId("poly"), level,
            listOf(BimPoint2(2_000.0, 0.0), BimPoint2(2_500.0, 500.0), BimPoint2(3_000.0, 0.0))
        )
        val doc = BimCommandProcessor.execute(
            empty, BimCommand.Batch(listOf(BimCommand.PutDrafting(rectangle), BimCommand.PutDrafting(polyline)))
        ).document
        val center = BimSnapEngine.snap(doc, level, BimPoint2(1_101.0, 1_052.0), 10.0)
        assertEquals(BimSnapKind.CENTER, center.candidate?.kind)
        assertEquals(BimPoint2(1_100.0, 1_050.0), center.point)
        val vertex = BimSnapEngine.snap(doc, level, BimPoint2(2_502.0, 501.0), 10.0)
        assertEquals(BimSnapKind.VERTEX, vertex.candidate?.kind)
        assertEquals(BimPoint2(2_500.0, 500.0), vertex.point)
    }

    @Test fun draftingEndpointsAndPointsHaveTheirOwnSnapKinds() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val line = BimDraftingLine(
            BimDraftingId("line"), level, BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0)
        )
        val point = BimDraftingPoint(BimDraftingId("point"), level, BimPoint2(2_000.0, 0.0))
        val doc = BimCommandProcessor.execute(
            empty, BimCommand.Batch(listOf(BimCommand.PutDrafting(line), BimCommand.PutDrafting(point)))
        ).document
        val endpoint = BimSnapEngine.snap(
            doc, level, BimPoint2(2.0, 1.0), 10.0,
            BimSnapContext(enabledKinds = setOf(BimSnapKind.ENDPOINT))
        )
        assertEquals(BimSnapKind.ENDPOINT, endpoint.candidate?.kind)
        assertEquals(BimPoint2(0.0, 0.0), endpoint.point)
        val draftingPoint = BimSnapEngine.snap(
            doc, level, BimPoint2(2_002.0, 1.0), 10.0,
            BimSnapContext(enabledKinds = setOf(BimSnapKind.DRAFTING_POINT))
        )
        assertEquals(BimSnapKind.DRAFTING_POINT, draftingPoint.candidate?.kind)
        assertEquals(BimPoint2(2_000.0, 0.0), draftingPoint.point)
    }

    @Test fun extensionCaptureIsLimitedToTheConfiguredDistance() {
        val doc = document(listOf(BimPoint2(0.0, 0.0) to BimPoint2(1_000.0, 0.0)))
        val level = doc.levels().single().id
        val context = BimSnapContext(
            enabledKinds = setOf(BimSnapKind.EXTENSION),
            extensionLimitMm = 100.0
        )
        val result = BimSnapEngine.snap(doc, level, BimPoint2(1_002.0, 1.0), 10.0, context)
        assertEquals(BimSnapKind.EXTENSION, result.candidate?.kind)
        assertEquals(BimPoint2(1_002.0, 0.0), result.point)
        val outside = BimSnapEngine.snap(doc, level, BimPoint2(1_200.0, 1.0), 10.0, context)
        assertNull(outside.candidate)
    }
}
