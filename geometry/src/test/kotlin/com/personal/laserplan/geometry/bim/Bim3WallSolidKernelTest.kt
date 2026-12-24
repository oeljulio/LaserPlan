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

        assertTrue(registryOf(firstShell).hasSingleCycleVertexLinks())
        // Cada tetraedro es localmente válido, pero compartir solo el vértice
        // produce dos ciclos desconectados en el enlace de ese vértice.
        assertFalse(registryOf(firstShell + secondShell).hasSingleCycleVertexLinks())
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
        assertTrue(intersects(listOf(horizontal, vertical)))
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
        assertFalse(intersects(listOf(first, second)))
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
        assertFalse(intersects(listOf(first, second)))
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
        assertTrue(intersects(listOf(first, second)))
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
        assertTrue(intersects(listOf(first, second)))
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
        assertFalse(intersects(listOf(first, second)))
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
        val registry = registryOf(listOf(faceWithHole))
        val triangles = Bim3SelfIntersectionValidator.triangulateFaceForTest(registry, registry.faces().single())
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
        assertFalse(intersects(listOf(first, second)))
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
        assertFalse(intersects(pair(0.125)))
        assertTrue(intersects(pair(-0.125)))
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
        assertTrue(intersects(listOf(first, second)))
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
        assertTrue(intersects(listOf(horizontal, nearVertical)))
    }

    @Test
    fun selfIntersectionRejectsDegenerateFaceInsteadOfGuessing() {
        val degenerate = face(
            Bim3Point3(0.0, 0.0, 0.0),
            Bim3Point3(1.0, 1.0, 1.0),
            Bim3Point3(2.0, 2.0, 2.0)
        )
        assertFailsWith<IllegalArgumentException> {
            intersects(listOf(degenerate))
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
        assertTrue(intersects(listOf(first, second)))
    }

    /**
     * Registra un fixture declarando qué comparte: por defecto, mismo punto
     * significa mismo vértice; [identity] permite separar IDs coincidentes.
     */
    private fun registryOf(
        faces: List<Bim3SolidFace>,
        identity: (Int, Bim3Point3) -> String = { _, p -> "${p.xMm}|${p.yMm}|${p.zMm}" }
    ): Bim3TopologyRegistry {
        val document = BimDocument.empty()
        val registry = Bim3TopologyRegistry(Bim3TopologyScope(document.id, document.revision, 1))
        faces.forEachIndexed { faceIndex, face ->
            val loops = (listOf(face.outerLoop) + face.innerLoops).map { loop ->
                val ids = loop.map { point ->
                    registry.registerVertex(
                        Bim3VertexProvenance.Operation(identity(faceIndex, point), 0), point
                    ).id
                }
                Bim3TopologicalLoop(ids.indices.map { index ->
                    val start = ids[index]
                    val end = ids[(index + 1) % ids.size]
                    val forward = start.value < end.value
                    val low = if (forward) start else end
                    val high = if (forward) end else start
                    val edge = registry.registerEdge(
                        Bim3EdgeProvenance.Operation("${low.value.length}:${low.value}${high.value}", 0),
                        low, high
                    )
                    Bim3OrientedEdgeUse(edge.id, forward)
                })
            }
            registry.registerFace(Bim3TopologicalFace(Bim3FaceId("face-$faceIndex"), face.kind, loops))
        }
        return registry
    }

    private fun intersects(faces: List<Bim3SolidFace>): Boolean =
        Bim3SelfIntersectionValidator.hasSelfIntersections(registryOf(faces))

    private fun tetrahedron(origin: Bim3Point3, direction: Double): List<Bim3SolidFace> {
        val a = Bim3Point3(origin.xMm + direction, origin.yMm, origin.zMm)
        val b = Bim3Point3(origin.xMm, origin.yMm + direction, origin.zMm)
        val c = Bim3Point3(origin.xMm, origin.yMm, origin.zMm + direction)
        return listOf(face(origin, a, b), face(origin, c, a), face(origin, b, c), face(a, c, b))
    }

    @Test
    fun coincidentEdgeWithDistinctIdentitiesIsAContactNotASharedEdge() {
        val faces = listOf(
            face(Bim3Point3(0.0, 0.0, 0.0), Bim3Point3(2.0, 0.0, 0.0), Bim3Point3(0.0, 2.0, 0.0)),
            face(Bim3Point3(2.0, 0.0, 0.0), Bim3Point3(0.0, 0.0, 0.0), Bim3Point3(0.0, 0.0, 2.0))
        )
        val separate = registryOf(faces) { index, p -> "$index|${p.xMm}|${p.yMm}|${p.zMm}" }

        assertFalse(intersects(faces))
        assertEquals(6, separate.edges().size)
        assertTrue(separate.hasUnsharedCoincidentVertices())
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(separate))
    }

    @Test
    fun independentCoincidentEdgesDoNotCloseASurface() {
        val faces = tetrahedron(Bim3Point3(0.0, 0.0, 0.0), 1.0)
        val separateLastFace = registryOf(faces) { index, p ->
            "${index == 3}|${p.xMm}|${p.yMm}|${p.zMm}"
        }

        assertTrue(registryOf(faces).hasClosedOrientedEdgeIncidence())
        assertFalse(separateLastFace.hasClosedOrientedEdgeIncidence())
    }

    @Test
    fun closedShellsTouchingAtCoincidentDistinctVerticesAreRejected() {
        val origin = Bim3Point3(0.0, 0.0, 0.0)
        val faces = tetrahedron(origin, 1.0) + tetrahedron(origin, -1.0).map {
            it.copy(outerLoop = it.outerLoop.reversed())
        }
        val registry = registryOf(faces) { index, p -> "${index / 4}|${p.xMm}|${p.yMm}|${p.zMm}" }

        assertTrue(registry.hasClosedOrientedEdgeIncidence())
        assertTrue(registry.hasSingleCycleVertexLinks())
        assertTrue(registry.hasUnsharedCoincidentVertices())
        assertTrue(Bim3SelfIntersectionValidator.hasSelfIntersections(registry))
    }

    @Test
    fun holeVertexRestingOnItsOuterEdgeIsAContactWithoutIdentity() {
        val pinched = Bim3SolidFace(
            Bim3SolidFaceKind.TOP_CAP,
            listOf(
                Bim3Point3(0.0, 0.0, 0.0), Bim3Point3(10.0, 0.0, 0.0),
                Bim3Point3(10.0, 10.0, 0.0), Bim3Point3(0.0, 10.0, 0.0)
            ),
            listOf(listOf(
                Bim3Point3(5.0, 0.0, 0.0), Bim3Point3(3.0, 4.0, 0.0), Bim3Point3(7.0, 4.0, 0.0)
            ))
        )

        assertTrue(intersects(listOf(pinched)))
    }

    private data class Span(val id: String, val offset: Double, val width: Double, val sill: Double, val height: Double)

    private fun openingsDocument(base: BimDocument, spans: List<Span>): BimDocument {
        val levelId = base.levels().single().id
        val start = BimNode(BimNodeId("multi-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("multi-end"), levelId, BimPoint2(6_000.0, 0.0))
        val wall = BimWall(BimWallId("multi-wall"), start.id, end.id, levelId, 0.0, 150.0, 2_800.0)
        val commands = listOf(BimCommand.PutNode(start), BimCommand.PutNode(end), BimCommand.PutWall(wall)) +
            spans.map {
                BimCommand.PutOpening(BimOpening(
                    BimOpeningId(it.id), wall.id, BimOpeningType.WINDOW,
                    it.offset, it.width, BimSillHeight.Defined(it.sill), it.height
                ))
            }
        return BimCommandProcessor.execute(base, BimCommand.Batch(commands)).document
    }

    private fun assertClosedByIdentity(result: Bim3WallSolidKernelResult) {
        val report = result.diagnostics.joinToString { "${it.code}: ${it.message}" }
        assertEquals(Bim3DerivationQuality.DEGRADED, result.quality, report)
        val body = result.bodies.single()
        assertTrue(body.hasClosedOrientedEdgeIncidence, report)
        assertTrue(body.hasSingleCycleVertexLinks, report)
        assertEquals(Bim3VolumeOrientation.OUTWARD, body.volumeOrientation)
        assertFalse(body.isClosedManifold)
        assertTrue(body.topologyIds.vertexIds.isNotEmpty())
    }

    @Test
    fun openingsInDifferentBandsKeepTheirOwnIdentity() {
        val document = openingsDocument(BimDocument.empty(), listOf(
            Span("low", 500.0, 1_000.0, 200.0, 800.0),
            Span("high", 3_000.0, 1_000.0, 1_500.0, 800.0)
        ))

        assertClosedByIdentity(Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document)))
    }

    @Test
    fun explicitSubdivisionPropagatesAcrossStaggeredOpeningBands() {
        val document = openingsDocument(BimDocument.empty(), listOf(
            Span("a", 400.0, 900.0, 200.0, 1_000.0),
            Span("b", 2_000.0, 900.0, 700.0, 1_000.0),
            Span("c", 3_600.0, 900.0, 1_100.0, 1_000.0)
        ))

        assertClosedByIdentity(Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document)))
    }

    @Test
    fun topologyIdentitiesAreDeterministicAndBoundToTheRevision() {
        val base = BimDocument.empty()
        val spans = listOf(
            Span("low", 500.0, 1_000.0, 200.0, 800.0),
            Span("high", 3_000.0, 1_000.0, 1_500.0, 800.0)
        )
        fun ids(document: BimDocument) =
            Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document)).bodies.single().topologyIds
        val document = openingsDocument(base, spans)
        val first = ids(document)

        assertTrue(first.faceIds.isNotEmpty())
        assertEquals(first, ids(document))
        assertEquals(first, ids(openingsDocument(base, spans.reversed())))
        val edited = BimCommandProcessor.execute(
            document, BimCommand.RemoveOpening(BimOpeningId("high"))
        ).document
        assertTrue(ids(edited).vertexIds.none { it in first.vertexIds })
    }

    /** Cadena en U cuyo último muro llega hasta la cara del primero sin compartir nodo. */
    private fun chainEndingAt(endY: Double): BimDocument {
        val base = BimDocument.empty()
        val levelId = base.levels().single().id
        fun node(id: String, x: Double, y: Double) = BimNode(BimNodeId(id), levelId, BimPoint2(x, y))
        val nodes = listOf(
            node("n0", 0.0, 0.0), node("n1", 4_000.0, 0.0), node("n2", 4_000.0, 2_000.0),
            node("n3", 1_000.0, 2_000.0), node("n4", 1_000.0, endY)
        )
        val walls = nodes.zipWithNext().mapIndexed { index, (from, to) ->
            BimWall(BimWallId("chain-$index"), from.id, to.id, levelId, 0.0, 200.0, 2_800.0)
        }
        return BimCommandProcessor.execute(
            base, BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) }
            )
        ).document
    }

    @Test
    fun wallPenetratingAnotherWithoutSharedNodeIsNotWeldedInsideOneGroup() {
        // El extremo queda dentro del espesor del primer muro y sus ejes no se cruzan.
        val result = Bim3WallSolidKernel.derive(Bim3WallKernel.derive(chainEndingAt(50.0)))

        val report = result.diagnostics.joinToString { "${it.code}: ${it.message}" }
        assertEquals(Bim3DerivationQuality.INVALID, result.quality, report)
        assertTrue(result.diagnostics.any { it.code == "SOLID_CONTACT_WITHOUT_SHARED_IDENTITY" }, report)
        assertTrue(result.bodies.single().faces.isEmpty())
    }

    @Test
    fun coincidentFacesWithoutSharedNodeAreRejectedBeforeBuildingSolids() {
        val planar = Bim3WallKernel.derive(chainEndingAt(100.0))

        assertTrue(planar.diagnostics.any { it.code == "OVERLAY_PARTITION_FAILED" })
        assertEquals(Bim3DerivationQuality.INVALID, Bim3WallSolidKernel.derive(planar).quality)
    }

    private fun junction(vararg ends: Pair<Double, Double>): Bim3WallSolidKernelResult {
        val base = BimDocument.empty()
        val levelId = base.levels().single().id
        val origin = BimNode(BimNodeId("hub"), levelId, BimPoint2(0.0, 0.0))
        val commands = mutableListOf<BimCommand>(BimCommand.PutNode(origin))
        ends.forEachIndexed { index, (x, y) ->
            val end = BimNode(BimNodeId("end-$index"), levelId, BimPoint2(x, y))
            commands += BimCommand.PutNode(end)
            commands += BimCommand.PutWall(
                BimWall(BimWallId("arm-$index"), origin.id, end.id, levelId, 0.0, 200.0, 2_800.0)
            )
        }
        val document = BimCommandProcessor.execute(base, BimCommand.Batch(commands)).document
        return Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document))
    }

    @Test
    fun explicitJunctionsCloseByIdentity() {
        val east = 4_000.0 to 0.0
        val west = -4_000.0 to 0.0
        val north = 0.0 to 3_000.0
        val south = 0.0 to -3_000.0

        assertClosedByIdentity(junction(east, north))
        assertClosedByIdentity(junction(west, east))
        assertClosedByIdentity(junction(west, east, north))
        assertClosedByIdentity(junction(west, east, north, south))
        assertClosedByIdentity(junction(east, 3_000.0 to 2_000.0))
    }

    private fun wallsDocument(vararg segments: Pair<BimPoint2, BimPoint2>): BimDocument {
        val base = BimDocument.empty()
        val levelId = base.levels().single().id
        val positions = segments.flatMap { listOf(it.first, it.second) }.distinct()
        val nodes = positions.mapIndexed { index, point -> BimNode(BimNodeId("p$index"), levelId, point) }
        val commands = nodes.map<BimNode, BimCommand> { BimCommand.PutNode(it) } +
            segments.mapIndexed { index, (from, to) ->
                BimCommand.PutWall(
                    BimWall(
                        BimWallId("s$index"), nodes[positions.indexOf(from)].id,
                        nodes[positions.indexOf(to)].id, levelId, 0.0, 200.0, 2_800.0
                    )
                )
            }
        return BimCommandProcessor.execute(base, BimCommand.Batch(commands)).document
    }

    private fun solids(document: BimDocument) =
        Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document))

    @Test
    fun obliqueTripleJunctionsCloseWithEachIntersectionComputedOnce() {
        // El primer caso difería en las últimas cifras entre dos celdas de JTS.
        assertClosedByIdentity(junction(4_000.0 to 0.0, 3_000.0 to 2_000.0, -1_000.0 to 2_500.0))

        val hub = BimPoint2(1_234.5, -987.25)
        fun from(dx: Double, dy: Double) = hub to BimPoint2(hub.xMm + dx, hub.yMm + dy)
        assertClosedByIdentity(
            solids(wallsDocument(from(3_917.0, 411.0), from(-1_303.0, 2_771.0), from(-907.0, -3_119.0)))
        )
    }

    @Test
    fun exactlyCollinearObliqueWallsOfDifferentLengthShareTheirFaceLines() {
        for ((dx, dy) in listOf(3.0 to 7.0, 11.0 to 13.0, 17.0 to 5.0, 29.0 to 31.0)) {
            val hub = BimPoint2(1_234.0, 987.0)
            val before = BimPoint2(hub.xMm - dx * 41, hub.yMm - dy * 41)
            val after = BimPoint2(hub.xMm + dx * 73, hub.yMm + dy * 73)

            assertClosedByIdentity(solids(wallsDocument(before to hub, hub to after)))
        }
    }

    private fun nearlyCollinear(vararg extra: Pair<BimPoint2, BimPoint2>): BimDocument {
        // El extremo se desvía 1e-12 mm de la prolongación: las esquinas del nudo
        // son puntos distintos que redondean al mismo Double.
        val hub = BimPoint2(1_234.0, 987.0)
        return wallsDocument(
            BimPoint2(1_111.0, 700.0) to hub,
            hub to BimPoint2(1_453.000000000001, 1_498.0),
            *extra
        )
    }

    @Test
    fun nearlyCollinearWallsCloseWithoutWeldingDistinctVertices() {
        val planar = Bim3WallKernel.derive(nearlyCollinear())
        val result = Bim3WallSolidKernel.derive(planar)

        assertClosedByIdentity(result)
        assertTrue(result.diagnostics.any { it.code == "SOLID_DOUBLE_PROJECTION_DEGENERATE" })
        val corners = result.bodies.single().faces.flatMap { it.outerLoop }.distinct()
        val collapsed = corners.groupBy { Triple(it.xMm, it.yMm, it.zMm) }.values.filter { it.size > 1 }
        assertTrue(collapsed.isNotEmpty())
        assertTrue(collapsed.all { group -> group.map { it.exactXY }.distinct().size == group.size })
    }

    @Test
    fun nearlyCollinearSliverCellsStillDetectOverlapWithDisconnectedGroups() {
        fun codes(y: Double) = Bim3WallKernel.derive(
            nearlyCollinear(BimPoint2(0.0, y) to BimPoint2(3_000.0, y))
        ).diagnostics.map { it.code }

        assertEquals(listOf("DISCONNECTED_GROUP_OVERLAP"), codes(650.0))
        assertEquals(emptyList<String>(), codes(-5_000.0))
    }

    @Test
    fun exactTriangulationCoversOnlyTheMaterialAroundAwkwardHoles() {
        // Hueco triangular, hueco con vértice colineal y hueco cóncavo.
        val rings = listOf(
            listOf(0 to 0, 40 to 0, 40 to 20, 0 to 20),
            listOf(2 to 2, 4 to 8, 8 to 2),
            listOf(12 to 2, 12 to 8, 18 to 8, 18 to 2, 15 to 2),
            listOf(22 to 2, 22 to 16, 36 to 16, 36 to 2, 32 to 2, 32 to 12, 26 to 12, 26 to 2)
        )
        val points = rings.flatten().map {
            Bim3ExactGeometry.V2(it.first.toBigInteger(), it.second.toBigInteger())
        }
        var next = 0
        val loops = rings.map { ring -> ring.map { next++ } }
        fun doubleArea(loop: List<Int>) = loop.indices.sumOf {
            points[loop[it]].cross(points[loop[(it + 1) % loop.size]]).toLong()
        }.let { kotlin.math.abs(it) }

        val triangles = Bim3ExactGeometry.triangulate(points, loops)

        assertEquals(
            doubleArea(loops.first()) - loops.drop(1).sumOf { doubleArea(it) },
            triangles.sumOf { doubleArea(it) }
        )
        assertTrue(triangles.all { doubleArea(it) > 0 })
    }

    @Test
    fun longNearlyCollinearChainClosesBeyondTheDoubleRangeOfItsCommonScale() {
        // Las tapas reúnen decenas de denominadores distintos: su escala entera
        // común no cabe en un Double y la triangulación no debe necesitarlo.
        val points = (0..24).map {
            BimPoint2(1_234.5 + it * 1_873.205080756888, 987.25 + it * 700.0000000001 + (it * it % 7) * 1.3e-7)
        }

        assertClosedByIdentity(solids(wallsDocument(*points.zipWithNext().toTypedArray())))
    }

    @Test
    fun exactTriangulationResolvesVerticesThatRoundTogether() {
        // Dos esquinas separadas 1e-30 mm: el área positiva solo existe en exacto.
        val tiny = java.math.BigDecimal("1E-30")
        val arrangement = Bim3PlanarArrangement(cevians(tiny))
        val sliver = arrangement.faces.indices.single { face ->
            arrangement.faces[face].all { vertex ->
                arrangement.vertexFeatures[vertex].all { it.startsWith("median") }
            }
        }

        assertTrue(arrangement.areaMm2(listOf(arrangement.faces[sliver])) > 0.0)
        val corners = arrangement.faces[sliver].map { arrangement.exactPoint(it) }
        val points = corners.map { Bim3Point3(it.rounded().xMm, it.rounded().yMm, 0.0, it) }
        val plane = Bim3ExactGeometry.scaled(points).map { Bim3ExactGeometry.V2(it.x, it.y) }
        assertEquals(1, Bim3ExactGeometry.triangulate(plane, listOf(listOf(0, 1, 2))).size)
    }

    @Test
    fun allBandsAndSolidFacesReuseOneArrangement() {
        val document = openingsDocument(BimDocument.empty(), listOf(
            Span("low", 500.0, 1_000.0, 200.0, 800.0),
            Span("high", 3_000.0, 1_000.0, 1_500.0, 800.0)
        ))
        val planar = Bim3WallKernel.derive(document)
        val cells = planar.bands.flatMap { it.cells }
        val group = cells.first().planarFaces!!.group

        assertTrue(cells.size > 1)
        assertTrue(cells.all { it.planarFaces!!.group === group })
        val published = group.arrangement.points.toSet()
        assertTrue(cells.all { cell -> (cell.outerRing + cell.innerRings.flatten()).all { it in published } })
        val faces = Bim3WallSolidKernel.derive(planar).bodies.single().faces
        assertTrue(faces.all { face ->
            (face.outerLoop + face.innerLoops.flatten()).all { BimPoint2(it.xMm, it.yMm) in published }
        })
    }

    private fun exact(x: Double, y: Double) =
        Bim3ExactPoint.of(java.math.BigDecimal.valueOf(x), java.math.BigDecimal.valueOf(y))

    /** Triángulo cerrado más dos cevianas que se cruzan dentro. */
    private fun cevians(shift: java.math.BigDecimal): List<Bim3SourceSegment> {
        val a = exact(0.0, 0.0)
        val b = exact(6.0, 0.0)
        val c = exact(0.0, 6.0)
        return listOf(
            Bim3SourceSegment(a, b, "ab"), Bim3SourceSegment(b, c, "bc"), Bim3SourceSegment(c, a, "ca"),
            Bim3SourceSegment(a, exact(3.0, 3.0), "median-a"),
            Bim3SourceSegment(b, exact(0.0, 3.0), "median-b"),
            Bim3SourceSegment(
                c, Bim3ExactPoint.of(java.math.BigDecimal(3) + shift, java.math.BigDecimal.ZERO), "median-c"
            )
        )
    }

    @Test
    fun exactlyConcurrentSegmentsProduceOneCanonicalVertexInAnyOrder() {
        val arrangement = Bim3PlanarArrangement(cevians(java.math.BigDecimal.ZERO))
        val centre = arrangement.points.indexOf(BimPoint2(2.0, 2.0))
        val shuffled = Bim3PlanarArrangement(cevians(java.math.BigDecimal.ZERO).reversed())

        assertEquals(7, arrangement.points.size)
        assertEquals(listOf("median-a", "median-b", "median-c"), arrangement.vertexFeatures[centre])
        assertEquals(6, arrangement.faces.size)
        assertEquals(arrangement.points, shuffled.points)
        assertEquals(arrangement.vertexFeatures, shuffled.vertexFeatures)
        assertEquals(arrangement.faces, shuffled.faces)
    }

    @Test
    fun nearlyConcurrentIntersectionsStayDistinctEvenWhenTheyRoundTogether() {
        val arrangement = Bim3PlanarArrangement(cevians(java.math.BigDecimal("1E-30")))
        val inner = arrangement.vertexFeatures.filter { features -> features.all { it.startsWith("median") } }

        // Tres cruces por pares, no un único vértice elegido por proximidad.
        assertEquals(listOf(2, 2, 2), inner.map { it.size })
        assertEquals(9, arrangement.points.size)
        assertTrue(arrangement.points.distinct().size < arrangement.points.size)
    }
}
