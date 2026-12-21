package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CadTransformPlanTest {

    private fun openRectangleRoom(
        model: GeometryModel,
        minX: Double,
        minY: Double,
        maxX: Double,
        maxY: Double,
        name: String
    ): List<GeometryId> {
        val bottom = FloorPlan.createWallAt(model, Point2D(minX, minY), Point2D(maxX, minY), 200.0)
        val right = FloorPlan.createWallAt(model, Point2D(maxX, minY), Point2D(maxX, maxY), 200.0)
        val top = FloorPlan.createWallAt(model, Point2D(maxX, maxY), Point2D(minX, maxY), 200.0)
        val left = FloorPlan.createWallAt(model, Point2D(minX, maxY), Point2D(minX, minY), 200.0)
        val roomId = FloorPlan.createRoom(model, listOf(bottom, right, top, left), name)
        return listOf(bottom, right, top, left, roomId)
    }

    @Test
    fun moverHabitacionConHuecoYDslActualizaTodoYConservaMedida() {
        val model = GeometryModel()
        val ids = openRectangleRoom(model, 0.0, 0.0, 1000.0, 800.0, "Sala")
        val bottomId = ids[0]
        val roomId = ids[4]
        val openingId = FloorPlan.addOpening(
            model, bottomId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val bottomStart = (model.get(bottomId) as WallElement).startVertexId
        val bottomEnd = (model.get(bottomId) as WallElement).endVertexId
        val dimId = DimensionPlan.create(
            model,
            VertexRef(bottomStart),
            VertexRef(bottomEnd),
            DimensionOrientation.ALIGNED,
            offsetMm = 500.0
        )
        val beforeArea = (model.get(roomId) as RoomElement).areaMm2()

        CadTransformPlan.move(model, setOf(roomId), 500.0, 250.0)

        val room = model.get(roomId) as RoomElement
        assertEquals(1000.0, room.outline.maxOf { it.x } - room.outline.minOf { it.x }, 1e-6)
        assertEquals(800.0, room.outline.maxOf { it.y } - room.outline.minOf { it.y }, 1e-6)
        assertEquals(500.0, room.outline.minOf { it.x }, 1e-6)
        assertEquals(250.0, room.outline.minOf { it.y }, 1e-6)
        assertEquals(beforeArea, room.areaMm2(), 1e-6)

        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(200.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(700.0, opening.placement.start.x, 1e-9)
        assertEquals(250.0, opening.placement.start.y, 1e-9)
        val dim = DimensionResolver.resolveDimension(model.get(dimId) as DimensionElement, model)
        assertEquals(DimensionResolutionStatus.OK, dim.status)
        assertEquals(1000.0, dim.valueMm!!, 1e-6)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun simetriaInvierteCaraDeHuecoYDeAnclaDeCota() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val wall = model.get(wallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 100.0, 300.0, 1200.0, WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val dimId = DimensionPlan.create(
            model,
            WallFaceRef(wallId, WallFace.LEFT, 100.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 400.0
        )

        CadTransformPlan.mirror(model, setOf(wallId), Point2D(0.0, -100.0), Point2D(0.0, 100.0))

        val mirrored = model.get(wallId) as WallElement
        assertEquals(0.0, mirrored.axis.start.x, 1e-9)
        assertEquals(-1000.0, mirrored.axis.end.x, 1e-9)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(WallFace.RIGHT, opening.referenceFace)
        assertEquals(100.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(-100.0, opening.placement.start.x, 1e-9)
        assertEquals(-400.0, opening.placement.end.x, 1e-9)
        val dim = model.get(dimId) as DimensionElement
        val anchor = dim.anchorA as WallFaceRef
        assertEquals(WallFace.RIGHT, anchor.face)
        assertEquals(DimensionResolutionStatus.OK, DimensionResolver.resolveDimension(dim, model).status)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun girarParedYHuecoConservaLongitudYRechazaCotaInvalida() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        CadTransformPlan.rotate(model, setOf(wallId), Point2D(0.0, 0.0), 90.0)
        val wall = model.get(wallId) as WallElement
        assertEquals(0.0, wall.axis.end.x, 1e-6)
        assertEquals(1000.0, wall.axis.end.y, 1e-6)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(0.0, opening.placement.start.x, 1e-6)
        assertEquals(200.0, opening.placement.start.y, 1e-6)
        assertEquals(WallFace.LEFT, opening.referenceFace)
        FloorPlan.validatePlan(model.snapshot())

        // Una cota horizontal anclada a los vértices quedaría degenerada al girar 90°.
        val model2 = GeometryModel()
        val wall2 = FloorPlan.createWallAt(model2, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val wallElement = model2.get(wall2) as WallElement
        DimensionPlan.create(
            model2,
            VertexRef(wallElement.startVertexId),
            VertexRef(wallElement.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )
        val before = model2.snapshot()
        assertFailsWith<InvalidGeometryException> {
            CadTransformPlan.rotate(model2, setOf(wall2), Point2D(0.0, 0.0), 90.0)
        }
        assertEquals(before, model2.snapshot())
    }

    @Test
    fun rectanguloAdmiteGirolDe90YRechazaAnguloNoRepresentable() {
        val model = GeometryModel()
        val rectId = FloorPlan.createGeometricRectangle(
            model, Point2D(0.0, 0.0), Point2D(400.0, 200.0)
        )
        CadTransformPlan.rotate(model, setOf(rectId), Point2D(0.0, 0.0), 90.0)
        val rotated = model.get(rectId) as RectangleElement
        assertEquals(400.0, rotated.heightMm, 1e-6)
        assertEquals(200.0, rotated.widthMm, 1e-6)

        val before = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            CadTransformPlan.rotate(model, setOf(rectId), Point2D(0.0, 0.0), 45.0)
        }
        assertEquals(before, model.snapshot())
    }

    @Test
    fun copiarHabitacionConHuecoYCotaCreaIdsNuevosYConservaOriginales() {
        val model = GeometryModel()
        val ids = openRectangleRoom(model, 0.0, 0.0, 1000.0, 800.0, "Sala")
        val roomId = ids[4]
        val bottomId = ids[0]
        val openingId = FloorPlan.addOpening(
            model, bottomId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val bottomStart = (model.get(bottomId) as WallElement).startVertexId
        val bottomEnd = (model.get(bottomId) as WallElement).endVertexId
        val dimId = DimensionPlan.create(
            model,
            VertexRef(bottomStart),
            VertexRef(bottomEnd),
            DimensionOrientation.ALIGNED,
            offsetMm = 500.0
        )
        val before = model.snapshot()
        val originalRoom = before[roomId] as RoomElement

        val result = CadTransformPlan.copy(model, setOf(roomId, dimId), 3000.0, 0.0)

        val after = model.snapshot()
        for ((id, element) in before) {
            assertEquals(element, after[id], "El original $id no debe cambiar")
        }
        assertEquals(2, result.selectedIds.size)
        val copiedRooms = after.values.filterIsInstance<RoomElement>().filter { it.id != roomId }
        assertEquals(1, copiedRooms.size)
        val copiedRoom = copiedRooms.single()
        assertNotEquals(originalRoom.number, copiedRoom.number)
        assertEquals(3000.0, copiedRoom.outline.minOf { it.x }, 1e-6)
        val copiedOpenings = after.values.filterIsInstance<WallOpeningElement>()
            .filter { it.id != openingId }
        assertEquals(1, copiedOpenings.size)
        assertEquals(3200.0, copiedOpenings.single().placement.start.x, 1e-6)
        val copiedDims = after.values.filterIsInstance<DimensionElement>()
            .filter { it.id != dimId }
        assertEquals(1, copiedDims.size)
        val resolution = DimensionResolver.resolveDimension(copiedDims.single(), after)
        assertEquals(DimensionResolutionStatus.OK, resolution.status)
        assertEquals(1000.0, resolution.valueMm!!, 1e-6)
        FloorPlan.validatePlan(after)
    }

    @Test
    fun transformacionSobreCapaBloqueadaSeRechazaSinCambios() {
        val model = GeometryModel()
        val layerId = LayerPlan.createLayer(model, "Bloqueada")
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(500.0, 0.0), 200.0, layerId = layerId
        )
        LayerPlan.updateLayer(
            model, layerId, "Bloqueada", LayerElement.DEFAULT_COLOR_ARGB, 0.25, true,
            visible = true, locked = true
        )
        val before = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            CadTransformPlan.move(model, setOf(wallId), 100.0, 0.0)
        }
        assertEquals(before, model.snapshot())
    }

    @Test
    fun copiarParedSinHabitacionNoCreaHabitacionYCopiaHuecos() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 100.0, 200.0, 1200.0, WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val result = CadTransformPlan.copy(model, setOf(wallId), 0.0, 2000.0)
        assertEquals(1, result.selectedIds.size)
        assertTrue(model.snapshot().values.none { it is RoomElement })
        val copiedWalls = model.snapshot().values.filterIsInstance<WallElement>()
        assertEquals(2, copiedWalls.size)
        val copiedOpenings = model.snapshot().values.filterIsInstance<WallOpeningElement>()
        assertEquals(2, copiedOpenings.size)
        assertNotNull(copiedOpenings.firstOrNull { it.wallId != wallId })
        FloorPlan.validatePlan(model.snapshot())
    }
}
