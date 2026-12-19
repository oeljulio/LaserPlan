package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SnapEngineTest {

    private val noGrid = SnapContext(gridEnabled = false)

    @Test
    fun snapAVertice_tienePrioridadSobreRejillaYProyeccion() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 100.0)

        val result = SnapEngine.snap(
            model,
            Point2D(3.0, 2.0),
            20.0,
            SnapContext(gridMm = 100.0, gridEnabled = true)
        )

        assertEquals(SnapKind.VERTEX, result.candidate?.kind)
        assertEquals(Point2D(0.0, 0.0), result.point)
    }

    @Test
    fun snapAExtremoDePared_sinVerticesEnElMapa() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 100.0)
        val elementsWithoutVertices = model.snapshot().filterValues { it !is VertexElement }

        val result = SnapEngine.snap(
            elementsWithoutVertices,
            Point2D(3.0, 2.0),
            20.0,
            noGrid
        )

        assertEquals(SnapKind.WALL_ENDPOINT, result.candidate?.kind)
        assertEquals(Point2D(0.0, 0.0), result.point)
    }

    @Test
    fun snapAPuntoMedioDeParedAntesQueProyeccion() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 100.0)

        val result = SnapEngine.snap(model, Point2D(505.0, 5.0), 20.0, noGrid)

        assertEquals(SnapKind.MIDPOINT, result.candidate?.kind)
        assertEquals(Point2D(500.0, 0.0), result.point)
    }

    @Test
    fun snapAInterseccionValidaDeEjes() {
        val horizontalId = GeometryId("horizontal")
        val verticalId = GeometryId("vertical")
        val horizontal = WallElement(
            id = horizontalId,
            startVertexId = GeometryId("h0"),
            endVertexId = GeometryId("h1"),
            thicknessMm = 100.0,
            axis = Segment(Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        )
        val vertical = WallElement(
            id = verticalId,
            startVertexId = GeometryId("v0"),
            endVertexId = GeometryId("v1"),
            thicknessMm = 100.0,
            axis = Segment(Point2D(300.0, -400.0), Point2D(300.0, 600.0))
        )
        val elements = mapOf(horizontal.id to horizontal, vertical.id to vertical)

        val result = SnapEngine.snap(elements, Point2D(302.0, 2.0), 20.0, noGrid)

        val candidate = assertNotNull(result.candidate)
        assertEquals(SnapKind.INTERSECTION, candidate.kind)
        assertEquals(Point2D(300.0, 0.0), result.point)
        assertEquals(listOf(horizontalId, verticalId).sortedBy { it.value }, candidate.sourceIds)
    }

    @Test
    fun snapNoUsaInterseccionDeRectasInfinitasFueraDeSegmentos() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(100.0, 0.0), 20.0)
        FloorPlan.createWallAt(model, Point2D(200.0, 50.0), Point2D(200.0, 150.0), 20.0)

        val result = SnapEngine.snap(
            model,
            Point2D(200.0, 2.0),
            10.0,
            SnapContext(gridEnabled = false, extensionLimitMm = 10.0)
        )

        assertNull(result.candidate)
        assertEquals(Point2D(200.0, 2.0), result.point)
    }

    @Test
    fun snapACaraDePared() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )

        val result = SnapEngine.snap(model, Point2D(300.0, 96.0), 20.0, noGrid)

        val candidate = assertNotNull(result.candidate)
        assertEquals(SnapKind.WALL_FACE, candidate.kind)
        assertEquals(listOf(wallId), candidate.sourceIds)
        assertEquals(300.0, result.point.x, 1e-9)
        assertEquals(100.0, result.point.y, 1e-9)
    }

    @Test
    fun snapAEjeDePared() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            100.0
        )

        val result = SnapEngine.snap(model, Point2D(300.0, 10.0), 20.0, noGrid)

        val candidate = assertNotNull(result.candidate)
        assertEquals(SnapKind.WALL_AXIS, candidate.kind)
        assertEquals(listOf(wallId), candidate.sourceIds)
        assertEquals(Point2D(300.0, 0.0), result.point)
    }

    @Test
    fun snapAExtremosYCentroDeHueco() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            100.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )

        val edgeResult = SnapEngine.snap(model, Point2D(503.0, 2.0), 20.0, noGrid)
        assertEquals(SnapKind.OPENING_EDGE, edgeResult.candidate?.kind)
        assertEquals(Point2D(500.0, 0.0), edgeResult.point)
        assertEquals(listOf(openingId), edgeResult.candidate?.sourceIds)

        val centerResult = SnapEngine.snap(model, Point2D(903.0, 3.0), 20.0, noGrid)
        assertEquals(SnapKind.OPENING_CENTER, centerResult.candidate?.kind)
        assertEquals(Point2D(900.0, 0.0), centerResult.point)
        assertEquals(listOf(openingId), centerResult.candidate?.sourceIds)
    }

    @Test
    fun snapAPerpendicularDesdePuntoDeReferencia() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            100.0
        )

        val result = SnapEngine.snap(
            model = model,
            cursor = Point2D(303.0, 2.0),
            toleranceMm = 20.0,
            context = SnapContext(
                gridEnabled = false,
                referencePoint = Point2D(300.0, 500.0)
            )
        )

        val candidate = assertNotNull(result.candidate)
        assertEquals(SnapKind.PERPENDICULAR, candidate.kind)
        assertEquals(listOf(wallId), candidate.sourceIds)
        assertEquals(Point2D(300.0, 0.0), result.point)
    }

    @Test
    fun snapAExtensionLimitadaYRechazadaFueraDeLimite() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(100.0, 0.0),
            20.0
        )
        val context = SnapContext(gridEnabled = false, extensionLimitMm = 100.0)

        val result = SnapEngine.snap(model, Point2D(150.0, 2.0), 10.0, context)
        val candidate = assertNotNull(result.candidate)
        assertEquals(SnapKind.EXTENSION, candidate.kind)
        assertEquals(listOf(wallId), candidate.sourceIds)
        assertEquals(150.0, result.point.x, 1e-9)
        assertEquals(0.0, result.point.y, 1e-9)

        val tooFar = SnapEngine.snap(model, Point2D(300.0, 1.0), 10.0, context)
        assertNull(tooFar.candidate)
        assertEquals(Point2D(300.0, 1.0), tooFar.point)
    }

    @Test
    fun snapARejillaComoFallback() {
        val result = SnapEngine.snap(
            elements = emptyMap(),
            cursor = Point2D(123.0, 456.0),
            toleranceMm = 10.0,
            context = SnapContext(gridMm = 100.0, gridEnabled = true)
        )

        assertEquals(SnapKind.GRID, result.candidate?.kind)
        assertEquals(Point2D(100.0, 500.0), result.point)
    }

    @Test
    fun snapAlineacion0_45_90() {
        val context = SnapContext(
            gridEnabled = false,
            referencePoint = Point2D(0.0, 0.0),
            alignmentAnglesDeg = SnapContext.ORTHO_45_ANGLES
        )

        val zero = SnapEngine.snap(emptyMap(), Point2D(100.0, 10.0), 24.0, context)
        assertEquals(SnapKind.ALIGNMENT, zero.candidate?.kind)
        assertEquals(100.0, zero.point.x, 1e-6)
        assertEquals(0.0, zero.point.y, 1e-6)

        val fortyFive = SnapEngine.snap(emptyMap(), Point2D(100.0, 90.0), 24.0, context)
        assertEquals(SnapKind.ALIGNMENT, fortyFive.candidate?.kind)
        // Proyección sobre (1,1)/√2: (100+90)/2 = 95 en cada eje.
        assertEquals(95.0, fortyFive.point.x, 1e-6)
        assertEquals(95.0, fortyFive.point.y, 1e-6)

        val ninety = SnapEngine.snap(emptyMap(), Point2D(10.0, 100.0), 24.0, context)
        assertEquals(SnapKind.ALIGNMENT, ninety.candidate?.kind)
        assertEquals(0.0, ninety.point.x, 1e-6)
        assertEquals(100.0, ninety.point.y, 1e-6)
    }

    @Test
    fun empateDeVerticesSeResuelvePorIdMenor() {
        val model = GeometryModel()
        model.add(VertexElement(GeometryId("b"), Point2D(10.0, 0.0)))
        model.add(VertexElement(GeometryId("a"), Point2D(-10.0, 0.0)))

        val result = SnapEngine.snap(model, Point2D(0.0, 0.0), 20.0, noGrid)

        val candidate = assertNotNull(result.candidate)
        assertEquals(SnapKind.VERTEX, candidate.kind)
        assertEquals(GeometryId("a"), candidate.sourceIds.first())
        assertEquals(Point2D(-10.0, 0.0), result.point)
    }

    @Test
    fun toleranciaExcluyeVerticeLejano() {
        val model = GeometryModel()
        model.add(VertexElement(GeometryId("v"), Point2D(0.0, 0.0)))

        val outside = SnapEngine.snap(model, Point2D(10.0, 0.0), 9.0, noGrid)
        assertNull(outside.candidate)
        assertEquals(Point2D(10.0, 0.0), outside.point)

        val inside = SnapEngine.snap(model, Point2D(10.0, 0.0), 11.0, noGrid)
        assertEquals(SnapKind.VERTEX, inside.candidate?.kind)
        assertEquals(Point2D(0.0, 0.0), inside.point)
    }

    @Test
    fun paredesColinealesNoGeneranInterseccionYElVerticeCompartidoGana() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 100.0)
        FloorPlan.createWallAt(model, Point2D(1000.0, 0.0), Point2D(2000.0, 0.0), 100.0)

        val result = SnapEngine.snap(model, Point2D(1000.0, 10.0), 20.0, noGrid)

        val candidate = assertNotNull(result.candidate)
        assertEquals(SnapKind.VERTEX, candidate.kind)
        assertEquals(Point2D(1000.0, 0.0), result.point)
    }

    @Test
    fun snapSinCandidatosDevuelvePuntoOriginal() {
        val result = SnapEngine.snap(
            elements = emptyMap(),
            cursor = Point2D(12.5, 34.5),
            toleranceMm = 10.0,
            context = noGrid
        )
        assertNull(result.candidate)
        assertEquals(Point2D(12.5, 34.5), result.point)
    }

    @Test
    fun snapEsDeterministaAnteLlamadasRepetidas() {
        val horizontal = WallElement(
            id = GeometryId("horizontal"),
            startVertexId = GeometryId("h0"),
            endVertexId = GeometryId("h1"),
            thicknessMm = 100.0,
            axis = Segment(Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        )
        val vertical = WallElement(
            id = GeometryId("vertical"),
            startVertexId = GeometryId("v0"),
            endVertexId = GeometryId("v1"),
            thicknessMm = 100.0,
            axis = Segment(Point2D(300.0, -400.0), Point2D(300.0, 600.0))
        )
        val elements = mapOf(horizontal.id to horizontal, vertical.id to vertical)

        val first = SnapEngine.snap(elements, Point2D(302.0, 2.0), 20.0, noGrid)
        val second = SnapEngine.snap(elements, Point2D(302.0, 2.0), 20.0, noGrid)
        assertEquals(first, second)
        assertTrue(first.candidate?.kind == SnapKind.INTERSECTION)
    }

    @Test
    fun exclusionIgnoraVerticeParedYHuecosIndicados() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val snapshot = model.snapshot()
        val wall = snapshot[wallId] as WallElement
        val vertexId = wall.startVertexId

        // Sin exclusiones: punto medio de pared y borde de hueco.
        val midResult = SnapEngine.snap(snapshot, Point2D(2000.0, 5.0), 20.0, noGrid)
        assertEquals(SnapKind.MIDPOINT, midResult.candidate?.kind)
        val openingResult = SnapEngine.snap(snapshot, Point2D(503.0, 2.0), 20.0, noGrid)
        assertEquals(SnapKind.OPENING_EDGE, openingResult.candidate?.kind)

        // Excluir pared y hueco elimina sus candidatos, pero no los vértices.
        val withoutWallOrOpening = SnapEngine.snap(
            elements = snapshot,
            cursor = Point2D(2000.0, 5.0),
            toleranceMm = 20.0,
            context = noGrid,
            excludedIds = setOf(wallId, openingId)
        )
        assertNull(withoutWallOrOpening.candidate)
        val withoutOpening = SnapEngine.snap(
            elements = snapshot,
            cursor = Point2D(503.0, 2.0),
            toleranceMm = 20.0,
            context = noGrid,
            excludedIds = setOf(openingId)
        )
        assertEquals(SnapKind.WALL_AXIS, withoutOpening.candidate?.kind)

        // Excluir el vértice arrastrado deja el extremo de pared como candidato.
        val withoutVertex = SnapEngine.snap(
            elements = snapshot,
            cursor = Point2D(2.0, 2.0),
            toleranceMm = 20.0,
            context = noGrid,
            excludedIds = setOf(vertexId)
        )
        assertEquals(SnapKind.WALL_ENDPOINT, withoutVertex.candidate?.kind)
        assertEquals(wallId, withoutVertex.candidate?.sourceIds?.single())
    }
}
