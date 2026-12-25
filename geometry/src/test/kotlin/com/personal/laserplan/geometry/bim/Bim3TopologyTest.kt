package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class Bim3TopologyTest {
    private fun registry(): Bim3TopologyRegistry {
        val document = BimDocument.empty()
        return Bim3TopologyRegistry(Bim3TopologyScope(document.id, document.revision, 1))
    }

    @Test
    fun planarJunctionIdentityIsCanonicalForMultiwayFeatureIntersections() {
        val registry = registry()
        val provenance = Bim3VertexProvenance.PlanarJunction(
            listOf("edge-A", "edge-B", "edge-C"), "z:1250"
        )
        val first = registry.registerVertex(provenance, Bim3Point3(10.0, 20.0, 1250.0))
        val second = registry.registerVertex(
            Bim3VertexProvenance.PlanarJunction(
                listOf("edge-A", "edge-B", "edge-C"), "z:1250"
            ),
            Bim3Point3(10.0, 20.0, 1250.0)
        )

        assertEquals(first.id, second.id)
        assertFailsWith<IllegalArgumentException> {
            Bim3VertexProvenance.PlanarJunction(
                listOf("edge-C", "edge-A", "edge-B"), "z:1250"
            )
        }
        assertFailsWith<IllegalArgumentException> {
            Bim3VertexProvenance.PlanarJunction(
                listOf("edge-A", "edge-A"), "z:1250"
            )
        }
    }

    @Test
    fun planarJunctionDefensivelyCopiesAndExposesImmutableFeatureKeys() {
        val sourceKeys = mutableListOf("edge-A", "edge-B", "edge-C")
        val provenance = Bim3VertexProvenance.PlanarJunction(sourceKeys, "z:1250")
        val originalStableKey = provenance.stableKey

        sourceKeys += "edge-D"

        assertEquals(listOf("edge-A", "edge-B", "edge-C"), provenance.featureKeys)
        assertEquals(originalStableKey, provenance.stableKey)
        assertFailsWith<UnsupportedOperationException> {
            (provenance.featureKeys as MutableList<String>).add("edge-E")
        }
        assertEquals(
            provenance,
            Bim3VertexProvenance.PlanarJunction(
                listOf("edge-A", "edge-B", "edge-C"), "z:1250"
            )
        )
    }

    @Test
    fun reusingVertexProvenanceAtSamePositionReusesIdentity() {
        val registry = registry()
        val provenance = Bim3VertexProvenance.SourceNode("node-1", "z0", "left")
        val first = registry.registerVertex(provenance, Bim3Point3(0.0, 0.0, 0.0))
        val second = registry.registerVertex(provenance, Bim3Point3(0.0, 0.0, 0.0))

        assertEquals(first.id, second.id)
        assertEquals(1, registry.vertices().size)
    }

    @Test
    fun reusingVertexIdentityAtDifferentPositionIsRejected() {
        val registry = registry()
        val provenance = Bim3VertexProvenance.SourceNode("node-1", "z0", "left")
        registry.registerVertex(provenance, Bim3Point3(0.0, 0.0, 0.0))

        assertFailsWith<IllegalArgumentException> {
            registry.registerVertex(provenance, Bim3Point3(1.0, 0.0, 0.0))
        }
    }

    @Test
    fun distinctVertexIdentitiesAtSamePositionAreNotWelded() {
        val registry = registry()
        val point = Bim3Point3(10.0, 20.0, 30.0)
        val first = registry.registerVertex(
            Bim3VertexProvenance.SourceNode("node-A", "z0", "left"), point
        )
        val second = registry.registerVertex(
            Bim3VertexProvenance.SourceNode("node-B", "z0", "left"), point
        )

        assertEquals(first.point, second.point)
        assertNotEquals(first.id, second.id)
        assertEquals(2, registry.vertices().size)
    }

    @Test
    fun edgeIdentityIsIndependentOfCoincidentEndpoints() {
        val registry = registry()
        val a = registry.registerVertex(
            Bim3VertexProvenance.Operation("fixture", 0), Bim3Point3(0.0, 0.0, 0.0)
        )
        val b = registry.registerVertex(
            Bim3VertexProvenance.Operation("fixture", 1), Bim3Point3(1.0, 0.0, 0.0)
        )
        val first = registry.registerEdge(
            Bim3EdgeProvenance.SourceBoundary("wall-A", "outer", 0), a.id, b.id
        )
        val second = registry.registerEdge(
            Bim3EdgeProvenance.SourceBoundary("wall-B", "outer", 0), a.id, b.id
        )

        assertNotEquals(first.id, second.id)
        assertEquals(2, registry.edges().size)
    }

    @Test
    fun sharedEdgeWithOppositeOrientedUsesHasClosedIncidence() {
        val registry = registry()
        val a = vertex(registry, 0, 0.0, 0.0)
        val b = vertex(registry, 1, 1.0, 0.0)
        val c = vertex(registry, 2, 0.0, 1.0)
        val d = vertex(registry, 3, 0.0, -1.0)

        val ab = edge(registry, "shared-ab", a, b)
        val bc = edge(registry, "bc", b, c)
        val ca = edge(registry, "ca", c, a)
        val ad = edge(registry, "ad", a, d)
        val db = edge(registry, "db", d, b)
        val cd = edge(registry, "cd", c, d)

        registry.registerFace(face("upper", listOf(
            use(ab, true), use(bc, true), use(ca, true)
        )))
        registry.registerFace(face("lower", listOf(
            use(ab, false), use(ad, true), use(db, true)
        )))
        registry.registerFace(face("side-a", listOf(
            use(ca, false), use(cd, true), use(ad, false)
        )))
        registry.registerFace(face("side-b", listOf(
            use(db, false), use(cd, false), use(bc, false)
        )))

        assertTrue(registry.hasClosedOrientedEdgeIncidence())
    }

    @Test
    fun subdivisionPropagatesToEveryIncidentFaceAndPreservesOrientation() {
        val registry = registry()
        val a = vertex(registry, 0, 0.0, 0.0)
        val b = vertex(registry, 1, 2.0, 0.0)
        val c = vertex(registry, 2, 0.0, 1.0)
        val d = vertex(registry, 3, 0.0, -1.0)
        val middle = registry.registerVertex(
            Bim3VertexProvenance.Operation("split-ab", 0), Bim3Point3(1.0, 0.0, 0.0)
        )

        val ab = edge(registry, "shared-ab", a, b)
        val bc = edge(registry, "bc", b, c)
        val ca = edge(registry, "ca", c, a)
        val ad = edge(registry, "ad", a, d)
        val db = edge(registry, "db", d, b)
        val cd = edge(registry, "cd", c, d)
        registry.registerFace(face("upper", listOf(use(ab, true), use(bc, true), use(ca, true))))
        registry.registerFace(face("lower", listOf(use(ab, false), use(ad, true), use(db, true))))
        registry.registerFace(face("side-a", listOf(use(ca, false), use(cd, true), use(ad, false))))
        registry.registerFace(face("side-b", listOf(use(db, false), use(cd, false), use(bc, false))))

        val children = registry.subdivideEdge(ab, listOf(middle.id))

        assertEquals(2, children.size)
        assertTrue(registry.edges().none { it.id == ab })
        assertEquals(7, registry.edges().size)
        assertEquals(4, registry.faces().single { it.id.value == "upper" }.loops.single().uses.size)
        assertEquals(4, registry.faces().single { it.id.value == "lower" }.loops.single().uses.size)
        assertTrue(registry.faces().filter { it.id.value.startsWith("side-") }
            .all { it.loops.single().uses.size == 3 })
        assertTrue(registry.hasClosedOrientedEdgeIncidence())
        val upper = registry.faces().single { it.id.value == "upper" }.loops.single().uses
        val lower = registry.faces().single { it.id.value == "lower" }.loops.single().uses
        assertTrue(upper.any { it.edgeId == children.first().id && it.forward })
        assertTrue(lower.any { it.edgeId == children.first().id && !it.forward })
        assertNotNull(registry.edge(children.first().id))
    }

    @Test
    fun subdivisionRejectsOffEdgeOrUnorderedInteriorVertices() {
        val registry = registry()
        val a = vertex(registry, 100, 0.0, 0.0)
        val b = vertex(registry, 101, 2.0, 0.0)
        val edge = edge(registry, "validated-parent", a, b)
        val offEdge = vertex(registry, 102, 1.0, 0.5)
        val first = vertex(registry, 103, 1.5, 0.0)
        val second = vertex(registry, 104, 0.5, 0.0)

        assertFailsWith<IllegalArgumentException> {
            registry.subdivideEdge(edge, listOf(offEdge))
        }
        assertFailsWith<IllegalArgumentException> {
            registry.subdivideEdge(edge, listOf(first, second))
        }
        assertTrue(registry.edges().single().id == edge)
    }

    @Test
    fun failedSubdivisionDoesNotPartiallyMutateRegistry() {
        val registry = registry()
        val a = vertex(registry, 200, 0.0, 0.0)
        val b = vertex(registry, 201, 2.0, 0.0)
        val middle = vertex(registry, 202, 1.0, 0.0)
        val parent = edge(registry, "atomic-parent", a, b)
        registry.registerEdge(
            Bim3EdgeProvenance.Subdivision(parent, 0), b, middle
        )
        val before = registry.edges().toSet()

        assertFailsWith<IllegalArgumentException> {
            registry.subdivideEdge(parent, listOf(middle))
        }

        assertEquals(before, registry.edges().toSet())
        assertNotNull(registry.edge(parent))
    }

    @Test
    fun orphanRegisteredEdgePreventsClosedIncidence() {
        val registry = registry()
        val a = vertex(registry, 210, 0.0, 0.0)
        val b = vertex(registry, 211, 1.0, 0.0)
        edge(registry, "orphan", a, b)

        assertFalse(registry.hasClosedOrientedEdgeIncidence())
    }

    @Test
    fun twoShellsSharingOnlyOneVertexIdentityFailVertexLinkCycle() {
        val registry = registry()
        val origin = registry.registerVertex(
            Bim3VertexProvenance.Operation("pinch-origin", 0), Bim3Point3(0.0, 0.0, 0.0)
        ).id
        val first = listOf(
            vertex(registry, 10, 1.0, 0.0),
            vertex(registry, 11, 0.0, 1.0),
            vertex(registry, 12, 0.0, 0.0, 1.0)
        )
        val second = listOf(
            vertex(registry, 20, -1.0, 0.0),
            vertex(registry, 21, 0.0, -1.0),
            registry.registerVertex(
                Bim3VertexProvenance.Operation("pinch-second", 2), Bim3Point3(0.0, 0.0, -1.0)
            ).id
        )
        registerTetrahedron(registry, "first", origin, first)
        registerTetrahedron(registry, "second", origin, second)

        assertTrue(registry.hasClosedOrientedEdgeIncidence())
        assertFalse(registry.hasSingleCycleVertexLinks())
    }

    @Test
    fun coincidentButDistinctVertexIdentitiesKeepShellsDisconnected() {
        val registry = registry()
        val firstOrigin = registry.registerVertex(
            Bim3VertexProvenance.Operation("separate-origin-a", 0), Bim3Point3(0.0, 0.0, 0.0)
        ).id
        val secondOrigin = registry.registerVertex(
            Bim3VertexProvenance.Operation("separate-origin-b", 0), Bim3Point3(0.0, 0.0, 0.0)
        ).id
        val first = listOf(
            vertex(registry, 30, 1.0, 0.0),
            vertex(registry, 31, 0.0, 1.0),
            registry.registerVertex(
                Bim3VertexProvenance.Operation("separate-a", 2), Bim3Point3(0.0, 0.0, 1.0)
            ).id
        )
        val second = listOf(
            vertex(registry, 40, -1.0, 0.0),
            vertex(registry, 41, 0.0, -1.0),
            registry.registerVertex(
                Bim3VertexProvenance.Operation("separate-b", 2), Bim3Point3(0.0, 0.0, -1.0)
            ).id
        )
        registerTetrahedron(registry, "separate-first", firstOrigin, first)
        registerTetrahedron(registry, "separate-second", secondOrigin, second)

        assertTrue(registry.hasClosedOrientedEdgeIncidence())
        assertTrue(registry.hasSingleCycleVertexLinks())
    }

    private fun registerTetrahedron(
        registry: Bim3TopologyRegistry,
        prefix: String,
        origin: Bim3VertexId,
        other: List<Bim3VertexId>
    ) {
        val (a, b, c) = other
        val oa = edge(registry, "${prefix}-oa", origin, a)
        val ab = edge(registry, "${prefix}-ab", a, b)
        val bo = edge(registry, "${prefix}-bo", b, origin)
        val oc = edge(registry, "${prefix}-oc", origin, c)
        val ca = edge(registry, "${prefix}-ca", c, a)
        val bc = edge(registry, "${prefix}-bc", b, c)

        registry.registerFace(face("${prefix}-1", listOf(
            use(oa, true), use(ab, true), use(bo, true)
        )))
        registry.registerFace(face("${prefix}-2", listOf(
            use(oc, true), use(ca, true), use(oa, false)
        )))
        registry.registerFace(face("${prefix}-3", listOf(
            use(bo, false), use(bc, true), use(oc, false)
        )))
        registry.registerFace(face("${prefix}-4", listOf(
            use(ca, false), use(bc, false), use(ab, false)
        )))
    }

    /** SOL-005: una arista frente a sus dos mitades no cierra ni se parchea. */
    @Test
    fun tJunctionBetweenPatchesIsNotClosedIncidence() {
        val registry = registry()
        val a = vertex(registry, 0, 0.0, 0.0)
        val b = vertex(registry, 1, 2.0, 0.0)
        val middle = vertex(registry, 2, 1.0, 0.0)
        val c = vertex(registry, 3, 1.0, 1.0)
        val ab = edge(registry, "ab", a, b)
        val bc = edge(registry, "bc", b, c)
        val ca = edge(registry, "ca", c, a)
        val bm = edge(registry, "bm", b, middle)
        val ma = edge(registry, "ma", middle, a)

        registry.registerFace(face("whole", listOf(use(ab, true), use(bc, true), use(ca, true))))
        registry.registerFace(face("split", listOf(
            use(bm, true), use(ma, true), use(ca, false), use(bc, false)
        )))

        assertFalse(registry.hasClosedOrientedEdgeIncidence())
    }

    /** SOL-006: repetir o invertir una cara de una cáscara cerrada la invalida. */
    @Test
    fun duplicatedOrInvertedFaceBreaksClosedIncidence() {
        fun shell(extra: Boolean, inverted: Boolean): Boolean {
            val registry = registry()
            val a = vertex(registry, 0, 0.0, 0.0)
            val b = vertex(registry, 1, 1.0, 0.0)
            val c = vertex(registry, 2, 0.0, 1.0)
            val ab = edge(registry, "ab", a, b)
            val bc = edge(registry, "bc", b, c)
            val ca = edge(registry, "ca", c, a)
            val front = listOf(use(ab, true), use(bc, true), use(ca, true))
            val back = listOf(use(ca, false), use(bc, false), use(ab, false))
            registry.registerFace(face("front", front))
            registry.registerFace(face("back", if (inverted) front else back))
            if (extra) registry.registerFace(face("copy", front))
            return registry.hasClosedOrientedEdgeIncidence()
        }

        assertTrue(shell(extra = false, inverted = false))
        assertFalse(shell(extra = true, inverted = false))
        assertFalse(shell(extra = false, inverted = true))
    }

    private fun vertex(
        registry: Bim3TopologyRegistry,
        ordinal: Int,
        x: Double,
        y: Double,
        z: Double = 0.0
    ) = registry.registerVertex(
        Bim3VertexProvenance.Operation("fixture-vertices", ordinal),
        Bim3Point3(x, y, z)
    ).id

    private fun edge(
        registry: Bim3TopologyRegistry,
        key: String,
        start: Bim3VertexId,
        end: Bim3VertexId
    ) = registry.registerEdge(
        Bim3EdgeProvenance.SourceBoundary(key, "fixture", 0),
        start,
        end
    ).id

    private fun use(edge: Bim3EdgeId, forward: Boolean) =
        Bim3OrientedEdgeUse(edge, forward)

    private fun face(id: String, uses: List<Bim3OrientedEdgeUse>) =
        Bim3TopologicalFace(Bim3FaceId(id), Bim3SolidFaceKind.VERTICAL_OUTER,
            listOf(Bim3TopologicalLoop(uses)))
}
