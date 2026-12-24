package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class Bim3WallSolidKernelTest {
    private fun wallDocument(opening: BimOpening? = null): BimDocument {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val start = BimNode(BimNodeId("solid-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("solid-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(BimWallId("solid-wall"), start.id, end.id, levelId, 0.0, 150.0, 2_800.0)
        val commands = mutableListOf<BimCommand>(
            BimCommand.PutNode(start), BimCommand.PutNode(end), BimCommand.PutWall(wall)
        )
        if (opening != null) commands += BimCommand.PutOpening(opening)
        return BimCommandProcessor.execute(source, BimCommand.Batch(commands)).document
    }

    @Test
    fun isolatedWallProducesClosedSixFaceBoundary() {
        val document = wallDocument()
        val planar = Bim3WallKernel.derive(document)
        val solids = Bim3WallSolidKernel.derive(planar)

        assertTrue(
            solids.quality == Bim3DerivationQuality.DEGRADED,
            solids.diagnostics.joinToString { "${it.code}: ${it.message}" }
        )
        assertEquals(1, solids.bodies.size)
        val body = solids.bodies.single()
        assertTrue(body.hasClosedOrientedEdgeIncidence)
        assertTrue(body.hasSingleCycleVertexLinks)
        assertEquals(Bim3VolumeOrientation.OUTWARD, body.volumeOrientation)
        assertFalse(body.isClosedManifold)
        assertEquals(Bim3DerivationQuality.DEGRADED, body.quality)
        assertEquals(6, body.faces.size)
        assertEquals(12, body.undirectedEdgeCount)
    }

    @Test
    fun windowOpeningProducesClosedBoundaryWithTwoExposedHorizontalReturns() {
        val documentId = BimOpeningId("solid-window")
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val start = BimNode(BimNodeId("window-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("window-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(BimWallId("window-wall"), start.id, end.id, levelId, 0.0, 150.0, 2_800.0)
        val opening = BimOpening(
            documentId, wall.id, BimOpeningType.WINDOW,
            1_000.0, 1_200.0, BimSillHeight.Defined(900.0), 1_200.0
        )
        val document = BimCommandProcessor.execute(
            source, BimCommand.Batch(listOf(
                BimCommand.PutNode(start), BimCommand.PutNode(end),
                BimCommand.PutWall(wall), BimCommand.PutOpening(opening)
            ))
        ).document

        val solids = Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document))

        assertEquals(
            Bim3DerivationQuality.DEGRADED, solids.quality,
            solids.diagnostics.joinToString { "${it.code}: ${it.message}" }
        )
        assertEquals(1, solids.bodies.size)
        val body = solids.bodies.single()
        assertTrue(body.hasClosedOrientedEdgeIncidence)
        assertTrue(body.hasSingleCycleVertexLinks)
        assertFalse(body.isClosedManifold)
        assertTrue(body.faces.any { it.kind == Bim3SolidFaceKind.HORIZONTAL_POSITIVE_Z })
        assertTrue(body.faces.any { it.kind == Bim3SolidFaceKind.HORIZONTAL_NEGATIVE_Z })
    }

    @Test
    fun legacyUnsetOpeningDoesNotPublishAValidSolidBody() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val start = BimNode(BimNodeId("legacy-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("legacy-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(BimWallId("legacy-wall"), start.id, end.id, levelId, 0.0, 150.0, 2_800.0)
        val opening = BimOpening(
            BimOpeningId("legacy-opening"), wall.id, BimOpeningType.WINDOW,
            1_000.0, 1_200.0, BimSillHeight.Unset, 1_200.0
        )
        val document = BimCommandProcessor.execute(
            source, BimCommand.Batch(listOf(
                BimCommand.PutNode(start), BimCommand.PutNode(end), BimCommand.PutWall(wall)
            ))
        ).document.let { current ->
            BimDocument(
                current.id, current.name, current.revision,
                current.levels().associateBy { it.id },
                current.nodes().associateBy { it.id },
                current.walls().associateBy { it.id },
                mapOf(opening.id to opening),
                current.spaces().associateBy { it.id },
                current.documentation().associateBy { it.id },
                current.draftingItems().associateBy { it.id }
            )
        }

        val solids = Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document))
        assertEquals(Bim3DerivationQuality.DEGRADED, solids.quality)
        assertFalse(solids.bodies.single().isClosedManifold)
    }

    @Test
    fun vertexLinkRejectsTwoClosedShellsPinchedAtOneVertex() {
        val origin = Bim3Point3(0.0, 0.0, 0.0)
        val a = Bim3Point3(1.0, 0.0, 0.0)
        val b = Bim3Point3(0.0, 1.0, 0.0)
        val c = Bim3Point3(0.0, 0.0, 1.0)
        val d = Bim3Point3(-1.0, 0.0, 0.0)
        val e = Bim3Point3(0.0, -1.0, 0.0)
        val f = Bim3Point3(0.0, 0.0, -1.0)

        fun tetrahedronFaces(points: List<Bim3Point3>): List<Bim3SolidFace> {
            val (shared, first, second, third) = points
            return listOf(
                listOf(shared, first, second),
                listOf(shared, third, first),
                listOf(shared, second, third),
                listOf(first, third, second)
            ).map { loop ->
                Bim3SolidFace(Bim3SolidFaceKind.VERTICAL_OUTER, loop, emptyList())
            }
        }

        val firstShell = tetrahedronFaces(listOf(origin, a, b, c))
        val secondShell = tetrahedronFaces(listOf(origin, d, e, f))

        assertTrue(Bim3WallSolidKernel.validateVertexLinks(firstShell))
        // Cada tetraedro es localmente válido, pero compartir solo el vértice
        // produce dos ciclos desconectados en el enlace de ese vértice.
        assertFalse(Bim3WallSolidKernel.validateVertexLinks(firstShell + secondShell))
    }


    @Test
    fun signedVolumeDetectsOutwardInwardAndDegenerateClosedShellOrientation() {
        val o = Bim3Point3(0.0, 0.0, 0.0)
        val a = Bim3Point3(1.0, 0.0, 0.0)
        val b = Bim3Point3(0.0, 1.0, 0.0)
        val c = Bim3Point3(0.0, 0.0, 1.0)
        val inward = listOf(
            listOf(o, a, b), listOf(o, c, a),
            listOf(o, b, c), listOf(a, c, b)
        )
        fun faces(loops: List<List<Bim3Point3>>) = loops.map {
            Bim3SolidFace(Bim3SolidFaceKind.VERTICAL_OUTER, it, emptyList())
        }
        assertEquals(Bim3VolumeOrientation.INWARD,
            Bim3WallSolidKernel.validateVolumeOrientation(faces(inward)))
        assertEquals(Bim3VolumeOrientation.OUTWARD,
            Bim3WallSolidKernel.validateVolumeOrientation(faces(inward.map { it.reversed() })))

        val p = Bim3Point3(1.0, 1.0, 0.0)
        val flat = listOf(listOf(o, a, b), listOf(o, p, a), listOf(o, b, p), listOf(a, p, b))
        assertEquals(Bim3VolumeOrientation.DEGENERATE,
            Bim3WallSolidKernel.validateVolumeOrientation(faces(flat)))
    }


    private fun face(vararg points: Bim3Point3) = Bim3SolidFace(
        Bim3SolidFaceKind.VERTICAL_OUTER, points.toList(), emptyList()
    )

    @Test
    fun selfIntersectionRejectsCrossingNonAdjacentTriangles() {
        val horizontal = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(4.0, 0.0, 0.0),
            Bim3Point3(0.0, 4.0, 0.0)
        )
        val vertical = face(
            Bim3Point3(1.0, -1.0, -1.0),
            Bim3Point3(1.0, 4.0, -1.0),
            Bim3Point3(1.0, 1.0, 1.0)
        )
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(horizontal, vertical)))
    }

    @Test
    fun selfIntersectionAllowsNonCoplanarFacesSharingOnlyTheirVertex() {
        val first = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(0.0, 2.0, 0.0)
        )
        val second = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(-2.0, 0.0, 0.0),
            Bim3Point3(0.0, 0.0, 2.0)
        )
        assertFalse(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(first, second)))
    }

    @Test
    fun selfIntersectionAllowsNonCoplanarFacesSharingAnEdge() {
        val first = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(0.0, 2.0, 0.0)
        )
        val second = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(0.0, 0.0, 2.0)
        )
        assertFalse(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(first, second)))
    }

    @Test
    fun selfIntersectionRejectsNonCoplanarOverlapBeyondSharedVertex() {
        val first = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(0.0, 2.0, 0.0)
        )
        val second = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 1.0),
            Bim3Point3(2.0, 0.0, -1.0)
        )
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(first, second)))
    }

    @Test
    fun selfIntersectionRejectsCoplanarTrianglesOverlappingBeyondSharedEdge() {
        val first = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(0.0, 2.0, 0.0)
        )
        val second = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(1.0, 1.0, 0.0)
        )
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(first, second)))
    }

    @Test
    fun selfIntersectionAllowsCoplanarTrianglesTouchingOnlyAlongSharedEdge() {
        val first = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(0.0, 2.0, 0.0)
        )
        val second = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(1.0, -1.0, 0.0)
        )
        assertFalse(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(first, second)))
    }

    @Test
    fun constrainedTriangulationPreservesPolygonWithHole() {
        val faceWithHole = Bim3SolidFace(
            Bim3SolidFaceKind.TOP_CAP,
            listOf(
                Bim3Point3(0.0, 0.0, 0.0), Bim3Point3(10.0, 0.0, 0.0),
                Bim3Point3(10.0, 10.0, 0.0), Bim3Point3(0.0, 10.0, 0.0)
            ),
            listOf(listOf(
                Bim3Point3(3.0, 3.0, 0.0), Bim3Point3(3.0, 7.0, 0.0),
                Bim3Point3(7.0, 7.0, 0.0), Bim3Point3(7.0, 3.0, 0.0)
            ))
        )
        val triangles = Bim3SelfIntersectionValidator.triangulateFaceForTest(faceWithHole)
        val area = triangles.sumOf { triangle ->
            val a = triangle.a
            val b = triangle.b
            val c = triangle.c
            kotlin.math.abs(
                (b.xMm - a.xMm) * (c.yMm - a.yMm) -
                    (b.yMm - a.yMm) * (c.xMm - a.xMm)
            ) / 2.0
        }
        assertEquals(84.0, area, 1e-9)
        assertTrue(triangles.isNotEmpty())
    }


    @Test
    fun selfIntersectionAllowsCoplanarFacesTouchingOnlyAtSharedVertex() {
        val first = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(0.0, 2.0, 0.0)
        )
        val second = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(-2.0, 0.0, 0.0),
            Bim3Point3(0.0, -2.0, 0.0)
        )
        assertFalse(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(first, second)))
    }

    @Test
    fun coplanarPredicatesDistinguishSubMillimeterGapAtLargeCoordinateOffset() {
        val origin = 1_000_000_000_000_000.0
        fun pair(delta: Double): List<Bim3SolidFace> {
            val first = face(
                Bim3Point3(origin, origin, 0.0),
                Bim3Point3(origin + 4.0, origin, 0.0),
                Bim3Point3(origin, origin + 4.0, 0.0)
            )
            val second = face(
                Bim3Point3(origin + 4.0 + delta, origin, 0.0),
                Bim3Point3(origin + 4.0 + delta, origin + 4.0, 0.0),
                Bim3Point3(origin, origin + 4.0 + delta, 0.0)
            )
            return listOf(first, second)
        }
        assertFalse(Bim3SelfIntersectionValidator.hasSelfIntersections(pair(0.125)))
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(pair(-0.125)))
    }

    @Test
    fun coplanarPredicatesDetectTinyOverlapWithoutApplyingAnEpsilon() {
        val first = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(4.0, 0.0, 0.0),
            Bim3Point3(0.0, 4.0, 0.0)
        )
        val second = face(
            Bim3Point3(3.9999999999, 0.0, 0.0),
            Bim3Point3(3.9999999999, 4.0, 0.0),
            Bim3Point3(0.0, 4.0000000001, 0.0)
        )
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(first, second)))
    }


    @Test
    fun selfIntersectionDetectsNearCoplanarCrossingWithoutEpsilon() {
        val epsilon = 1e-10
        val horizontal = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(4.0, 0.0, 0.0),
            Bim3Point3(0.0, 4.0, 0.0)
        )
        val nearVertical = face(
            Bim3Point3(1.0, -1.0, -epsilon),
            Bim3Point3(1.0, 4.0, epsilon),
            Bim3Point3(1.0, 1.0, -epsilon)
        )
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(horizontal, nearVertical)))
    }

    @Test
    fun selfIntersectionRejectsDegenerateFaceInsteadOfGuessing() {
        val degenerate = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(1.0, 1.0, 1.0),
            Bim3Point3(2.0, 2.0, 2.0)
        )
        assertFailsWith<IllegalArgumentException> {
            Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(degenerate))
        }
    }

    @Test
    fun selfIntersectionDetectsUnsharedCoplanarVertexContact() {
        val first = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(2.0, 0.0, 0.0),
            Bim3Point3(0.0, 2.0, 0.0)
        )
        val second = face(
            Bim3Point3(2.0, -2.0, 0.0),
            Bim3Point3(2.0, 2.0, 0.0),
            Bim3Point3(4.0, 0.0, 0.0)
        )
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(listOf(first, second)))
    }

}
