package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CadModifyPlanTest {

    @Test
    fun recortarSegmentoPorExtraccionDeExtremoIndicado() {
        val model = GeometryModel()
        val targetId = FloorPlan.createSegment(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        val cutterId = FloorPlan.createSegment(model, Point2D(500.0, -100.0), Point2D(500.0, 100.0))

        CadModifyPlan.trim(model, targetId, cutterId, Point2D(900.0, 0.0))
        val trimmed = model.get(targetId) as SegmentElement
        assertEquals(0.0, trimmed.segment.start.x, 1e-9)
        assertEquals(500.0, trimmed.segment.end.x, 1e-9)

        val before = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            CadModifyPlan.trim(model, targetId, cutterId, Point2D(100.0, 0.0))
        }
        assertEquals(before, model.snapshot())
    }

    @Test
    fun recortarParedDesplazaHuecoYAnclaConservandoPuntoFisico() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 700.0, 200.0, 1200.0, WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val dimId = DimensionPlan.create(
            model, WallPointRef(wallId, 800.0), VertexRef((model.get(wallId) as WallElement).endVertexId),
            DimensionOrientation.ALIGNED, offsetMm = 300.0
        )
        val cutterId = FloorPlan.createSegment(model, Point2D(400.0, -200.0), Point2D(400.0, 200.0))

        CadModifyPlan.trim(model, wallId, cutterId, Point2D(50.0, 0.0))

        val wall = model.get(wallId) as WallElement
        assertEquals(400.0, wall.axis.start.x, 1e-9)
        assertEquals(1000.0, wall.axis.end.x, 1e-9)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(300.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(700.0, opening.placement.start.x, 1e-9)
        val anchor = (model.get(dimId) as DimensionElement).anchorA as WallPointRef
        assertEquals(400.0, anchor.offsetFromStartMm, 1e-9)
        assertEquals(
            DimensionResolutionStatus.OK,
            DimensionResolver.resolveDimension(model.get(dimId) as DimensionElement, model).status
        )
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun recortarParedRechazaSiAtraviesaHuecoODejaAnclaFuera() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 600.0, 200.0, 2100.0, WallFace.LEFT
        )
        val cutterId = FloorPlan.createSegment(model, Point2D(400.0, -100.0), Point2D(400.0, 100.0))
        val before = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            CadModifyPlan.trim(model, wallId, cutterId, Point2D(900.0, 0.0))
        }
        assertEquals(before, model.snapshot())

        val model2 = GeometryModel()
        val wall2 = FloorPlan.createWallAt(model2, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        DimensionPlan.create(
            model2, WallPointRef(wall2, 100.0), VertexRef((model2.get(wall2) as WallElement).endVertexId),
            DimensionOrientation.ALIGNED, offsetMm = 200.0
        )
        val cutter2 = FloorPlan.createSegment(model2, Point2D(400.0, -100.0), Point2D(400.0, 100.0))
        val before2 = model2.snapshot()
        assertFailsWith<InvalidGeometryException> {
            CadModifyPlan.trim(model2, wall2, cutter2, Point2D(50.0, 0.0))
        }
        assertEquals(before2, model2.snapshot())
    }

    @Test
    fun alargarParedPorInicioDesplazaHuecosYAnclas() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(500.0, 0.0), 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 100.0, 200.0, 1200.0, WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val endVertex = (model.get(wallId) as WallElement).endVertexId
        val dimId = DimensionPlan.create(
            model, WallPointRef(wallId, 150.0), VertexRef(endVertex),
            DimensionOrientation.ALIGNED, offsetMm = 300.0
        )
        val cutterId = FloorPlan.createSegment(model, Point2D(-300.0, -100.0), Point2D(-300.0, 100.0))

        CadModifyPlan.extend(model, wallId, cutterId, LinearEndpoint.START)

        val wall = model.get(wallId) as WallElement
        assertEquals(-300.0, wall.axis.start.x, 1e-9)
        assertEquals(500.0, wall.axis.end.x, 1e-9)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(400.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(100.0, opening.placement.start.x, 1e-9)
        val anchor = (model.get(dimId) as DimensionElement).anchorA as WallPointRef
        assertEquals(450.0, anchor.offsetFromStartMm, 1e-9)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun alargarSegmentoYRechazarSinInterseccion() {
        val model = GeometryModel()
        val targetId = FloorPlan.createSegment(model, Point2D(0.0, 0.0), Point2D(500.0, 0.0))
        val cutterId = FloorPlan.createSegment(model, Point2D(800.0, -100.0), Point2D(800.0, 100.0))
        CadModifyPlan.extend(model, targetId, cutterId, LinearEndpoint.END)
        val segment = model.get(targetId) as SegmentElement
        assertEquals(800.0, segment.segment.end.x, 1e-9)

        val before = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            CadModifyPlan.extend(model, targetId, cutterId, LinearEndpoint.END)
        }
        assertEquals(before, model.snapshot())

        val noCross = FloorPlan.createSegment(model, Point2D(1000.0, -100.0), Point2D(1000.0, 100.0))
        val beforeNoCross = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            // El corte está más allá del extremo final: no prolonga por el inicio.
            CadModifyPlan.extend(model, targetId, noCross, LinearEndpoint.START)
        }
        assertEquals(beforeNoCross, model.snapshot())
    }

    @Test
    fun recortarParedDeHabitacionActualizaContornoYRechazaCapaBloqueada() {
        val model = GeometryModel()
        val bottom = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val right = FloorPlan.createWallAt(model, Point2D(1000.0, 0.0), Point2D(1000.0, 800.0), 200.0)
        val top = FloorPlan.createWallAt(model, Point2D(1000.0, 800.0), Point2D(0.0, 800.0), 200.0)
        val left = FloorPlan.createWallAt(model, Point2D(0.0, 800.0), Point2D(0.0, 0.0), 200.0)
        val roomId = FloorPlan.createRoom(model, listOf(bottom, right, top, left), "Sala")
        val cutter = FloorPlan.createSegment(model, Point2D(400.0, -100.0), Point2D(400.0, 100.0))
        CadModifyPlan.trim(model, bottom, cutter, Point2D(900.0, 0.0))
        val room = model.get(roomId) as RoomElement
        assertEquals(4, room.outline.size)
        assertTrue(room.outline.any { kotlin.math.abs(it.x - 400.0) <= 1e-6 && kotlin.math.abs(it.y) <= 1e-6 })
        FloorPlan.validatePlan(model.snapshot())

        val layer = LayerPlan.createLayer(model, "Bloqueada")
        ElementStylePlan.setLayer(model, bottom, layer)
        LayerPlan.updateLayer(
            model, layer, "Bloqueada", LayerElement.DEFAULT_COLOR_ARGB, 0.25, true,
            visible = true, locked = true
        )
        val before = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            CadModifyPlan.offset(model, bottom, 100.0)
        }
        assertFailsWith<InvalidGeometryException> {
            CadModifyPlan.trim(model, bottom, cutter, Point2D(50.0, 0.0))
        }
        assertEquals(before, model.snapshot())
    }

    @Test
    fun recortarParedContraParedInteriorDivideCortedeFormaTopologica() {
        val model = GeometryModel()
        val v1 = VertexElement(GeometryId.generate(), Point2D(0.0, 0.0))
        val v2 = VertexElement(GeometryId.generate(), Point2D(1000.0, 0.0))
        val c1 = VertexElement(GeometryId.generate(), Point2D(500.0, -200.0))
        val c2 = VertexElement(GeometryId.generate(), Point2D(500.0, 200.0))
        model.add(v1); model.add(v2); model.add(c1); model.add(c2)
        val targetWall = GeometryId.generate()
        val cutterWall = GeometryId.generate()
        model.add(
            WallElement(
                id = targetWall,
                startVertexId = v1.id,
                endVertexId = v2.id,
                thicknessMm = 200.0,
                axis = Segment(v1.position, v2.position)
            )
        )
        model.add(
            WallElement(
                id = cutterWall,
                startVertexId = c1.id,
                endVertexId = c2.id,
                thicknessMm = 200.0,
                axis = Segment(c1.position, c2.position)
            )
        )
        CadModifyPlan.trim(model, targetWall, cutterWall, Point2D(900.0, 0.0))
        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        assertEquals(3, walls.size)
        val trimmedTarget = model.get(targetWall) as WallElement
        assertEquals(500.0, trimmedTarget.axis.end.x, 1e-9)
        val cutterParts = walls.filter { it.id != targetWall }
        assertEquals(2, cutterParts.size)
        assertTrue(cutterParts.all {
            it.startVertexId == trimmedTarget.endVertexId ||
                it.endVertexId == trimmedTarget.endVertexId
        })
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun desfaseCreaCopiaParalelaYRechazaCruceSinTopologia() {
        val model = GeometryModel()
        val segmentId = FloorPlan.createSegment(model, Point2D(0.0, 0.0), Point2D(500.0, 0.0))
        val segmentCopyId = CadModifyPlan.offset(model, segmentId, 100.0)
        val original = model.get(segmentId) as SegmentElement
        val copy = model.get(segmentCopyId) as SegmentElement
        assertEquals(0.0, original.segment.start.y, 1e-9)
        assertEquals(100.0, copy.segment.start.y, 1e-9)
        assertEquals(100.0, copy.segment.end.y, 1e-9)

        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 3000.0), Point2D(500.0, 3000.0), 200.0)
        val newWallId = CadModifyPlan.offset(model, wallId, 100.0)
        assertNotEquals(wallId, newWallId)
        val wallCopy = model.get(newWallId) as WallElement
        assertEquals(3100.0, wallCopy.axis.start.y, 1e-9)
        assertEquals(200.0, wallCopy.thicknessMm, 1e-9)
        FloorPlan.validatePlan(model.snapshot())

        val crossingCutter = FloorPlan.createWallAt(
            model, Point2D(200.0, 3050.0), Point2D(200.0, 3500.0), 200.0
        )
        val before = model.snapshot()
        assertFailsWith<TransactionException> {
            CadModifyPlan.offset(model, wallId, 150.0)
        }
        assertEquals(before, model.snapshot())
        assertTrue(model.contains(crossingCutter))
        assertFailsWith<InvalidGeometryException> {
            CadModifyPlan.offset(model, wallId, 0.0)
        }
    }
}
