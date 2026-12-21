package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pruebas de cierre de F3: inversión de eje, división con migración de cotas,
 * habitaciones adyacentes, huecos y operaciones consecutivas.
 */
class F3WallOperationsTest {

    private fun resolution(model: GeometryModel, dimensionId: GeometryId): DimensionResolution {
        return DimensionResolver.resolveDimension(
            model.get(dimensionId) as DimensionElement,
            model
        )
    }

    private fun assertPointEquals(expected: Point2D, actual: Point2D, tolerance: Double = 1e-6) {
        assertEquals(expected.x, actual.x, tolerance)
        assertEquals(expected.y, actual.y, tolerance)
    }

    private data class SharedRoomsPlan(
        val leftRoomId: GeometryId,
        val rightRoomId: GeometryId,
        val sharedWallId: GeometryId
    )

    private fun buildSharedRoomsPlan(model: GeometryModel): SharedRoomsPlan {
        val wBottomLeft = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(200.0, 0.0), 100.0)
        val wBottomRight = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(400.0, 0.0), 100.0)
        val wRight = FloorPlan.createWallAt(model, Point2D(400.0, 0.0), Point2D(400.0, 200.0), 100.0)
        val wTopRight = FloorPlan.createWallAt(model, Point2D(400.0, 200.0), Point2D(200.0, 200.0), 100.0)
        val wTopLeft = FloorPlan.createWallAt(model, Point2D(200.0, 200.0), Point2D(0.0, 200.0), 100.0)
        val wLeft = FloorPlan.createWallAt(model, Point2D(0.0, 200.0), Point2D(0.0, 0.0), 100.0)
        val sharedWall = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(200.0, 200.0), 100.0)

        val leftRoomId = FloorPlan.createRoom(
            model,
            listOf(wBottomLeft, sharedWall, wTopLeft, wLeft),
            "Izquierda"
        )
        val rightRoomId = FloorPlan.createRoom(
            model,
            listOf(wBottomRight, wRight, wTopRight, sharedWall),
            "Derecha"
        )
        return SharedRoomsPlan(leftRoomId, rightRoomId, sharedWall)
    }

    @Test
    fun reverseWallConservaPosicionFisicaDeHuecosCarasYEsReversible() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            100.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val before = model.snapshot()
        val beforeWall = before[wallId] as WallElement
        val beforeOpening = before[openingId] as WallOpeningElement

        val reversed = FloorPlan.reverseWall(model, wallId)

        assertEquals(wallId, reversed.id)
        assertEquals(beforeWall.endVertexId, reversed.startVertexId)
        assertEquals(beforeWall.startVertexId, reversed.endVertexId)
        assertEquals(Point2D(1000.0, 0.0), reversed.axis.start)
        assertEquals(Point2D(0.0, 0.0), reversed.axis.end)
        assertEquals(beforeWall.thicknessMm, reversed.thicknessMm, 1e-9)
        assertEquals(beforeWall.heightMm, reversed.heightMm, 1e-9)
        assertEquals(reversed, model.get(wallId))

        val afterOpening = model.get(openingId) as WallOpeningElement
        assertEquals(openingId, afterOpening.id)
        assertEquals(wallId, afterOpening.wallId)
        assertEquals(600.0, afterOpening.offsetFromStartMm, 1e-9)
        assertEquals(WallFace.RIGHT, afterOpening.referenceFace)
        assertEquals(beforeOpening.placement.end, afterOpening.placement.start)
        assertEquals(beforeOpening.placement.start, afterOpening.placement.end)
        assertEquals(beforeOpening.widthMm, afterOpening.placement.length, 1e-9)
        assertEquals(beforeOpening.heightMm, afterOpening.heightMm, 1e-9)
        FloorPlan.validatePlan(model.snapshot())

        FloorPlan.reverseWall(model, wallId)
        assertEquals(before, model.snapshot())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun reverseWallDiagonalConservaHuecoYAnclasDeCota() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(300.0, 400.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            100.0,
            50.0,
            1200.0,
            WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val pointDimId = DimensionPlan.create(
            model,
            WallPointRef(wallId, 200.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 300.0
        )
        val faceDimId = DimensionPlan.create(
            model,
            WallFaceRef(wallId, WallFace.LEFT, 200.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 300.0
        )
        val openingDimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.ALIGNED,
            offsetMm = 300.0
        )
        val dimensionIds = listOf(pointDimId, faceDimId, openingDimId)
        val beforeResolutions = dimensionIds.associateWith { resolution(model, it) }
        val openingBefore = model.get(openingId) as WallOpeningElement

        FloorPlan.reverseWall(model, wallId)

        val openingAfter = model.get(openingId) as WallOpeningElement
        assertEquals(350.0, openingAfter.offsetFromStartMm, 1e-9)
        assertEquals(WallFace.RIGHT, openingAfter.referenceFace)
        assertEquals(
            setOf(openingBefore.placement.start, openingBefore.placement.end),
            setOf(openingAfter.placement.start, openingAfter.placement.end)
        )
        for (dimensionId in dimensionIds) {
            val beforeResolution = beforeResolutions.getValue(dimensionId)
            val afterResolution = resolution(model, dimensionId)
            assertEquals(DimensionResolutionStatus.OK, afterResolution.status)
            assertEquals(beforeResolution.valueMm!!, afterResolution.valueMm!!, 1e-6)
            assertPointEquals(beforeResolution.pointA!!, afterResolution.pointA!!)
            assertPointEquals(beforeResolution.pointB!!, afterResolution.pointB!!)
        }
        assertTrue(DimensionValidation.unresolvedIds(model.snapshot()).isEmpty())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun reverseWallHuecosEnExtremosRecalculanOffsetSinDeriva() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val startOpeningId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            0.0,
            100.0,
            2100.0,
            WallFace.LEFT
        )
        val endOpeningId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            900.0,
            100.0,
            1200.0,
            WallFace.RIGHT,
            frameDepthMm = 1.0
        )
        val startBefore = (model.get(startOpeningId) as WallOpeningElement).placement
        val endBefore = (model.get(endOpeningId) as WallOpeningElement).placement

        FloorPlan.reverseWall(model, wallId)

        val startAfter = model.get(startOpeningId) as WallOpeningElement
        val endAfter = model.get(endOpeningId) as WallOpeningElement
        assertEquals(900.0, startAfter.offsetFromStartMm, 1e-9)
        assertEquals(0.0, endAfter.offsetFromStartMm, 1e-9)
        assertEquals(startBefore.end, startAfter.placement.start)
        assertEquals(startBefore.start, startAfter.placement.end)
        assertEquals(endBefore.end, endAfter.placement.start)
        assertEquals(endBefore.start, endAfter.placement.end)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun reverseWallActualizaHabitacionesAdyacentesConParedCompartida() {
        val model = GeometryModel()
        val plan = buildSharedRoomsPlan(model)
        val before = model.snapshot()
        val leftBefore = before[plan.leftRoomId] as RoomElement
        val rightBefore = before[plan.rightRoomId] as RoomElement

        FloorPlan.reverseWall(model, plan.sharedWallId)

        val after = model.snapshot()
        val leftAfter = after[plan.leftRoomId] as RoomElement
        val rightAfter = after[plan.rightRoomId] as RoomElement
        assertEquals(leftBefore.wallIds, leftAfter.wallIds)
        assertEquals(rightBefore.wallIds, rightAfter.wallIds)
        assertEquals(leftBefore.name, leftAfter.name)
        assertEquals(rightBefore.name, rightAfter.name)
        assertEquals(leftBefore.areaMm2(), leftAfter.areaMm2(), 1e-6)
        assertEquals(rightBefore.areaMm2(), rightAfter.areaMm2(), 1e-6)
        assertEquals(40_000.0, leftAfter.areaMm2(), 1e-6)
        assertTrue(PlanGeometry.isSimplePolygon(leftAfter.outline))
        assertTrue(PlanGeometry.isSimplePolygon(rightAfter.outline))
        FloorPlan.validatePlan(after)

        FloorPlan.reverseWall(model, plan.sharedWallId)
        assertEquals(before, model.snapshot())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun reverseWallMigraAnclasDeCotasYConservaPuntoFisico() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            100.0,
            300.0,
            1200.0,
            WallFace.LEFT,
            frameDepthMm = 1.0
        )

        val pointDimId = DimensionPlan.create(
            model,
            WallPointRef(wallId, 250.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 400.0
        )
        val faceDimId = DimensionPlan.create(
            model,
            WallFaceRef(wallId, WallFace.LEFT, 250.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 400.0
        )
        val edgeWidthDimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )
        val edgeGapDimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0
        )
        val dimensionIds = listOf(pointDimId, faceDimId, edgeWidthDimId, edgeGapDimId)
        val beforeResolutions = dimensionIds.associateWith { resolution(model, it) }
        for (resolution in beforeResolutions.values) {
            assertEquals(DimensionResolutionStatus.OK, resolution.status)
        }

        FloorPlan.reverseWall(model, wallId)

        val pointAnchor = (model.get(pointDimId) as DimensionElement).anchorA as WallPointRef
        assertEquals(wallId, pointAnchor.elementId)
        assertEquals(750.0, pointAnchor.offsetFromStartMm, 1e-9)

        val faceAnchor = (model.get(faceDimId) as DimensionElement).anchorA as WallFaceRef
        assertEquals(wallId, faceAnchor.elementId)
        assertEquals(750.0, faceAnchor.offsetFromStartMm, 1e-9)
        assertEquals(WallFace.RIGHT, faceAnchor.face)

        val edgeWidth = model.get(edgeWidthDimId) as DimensionElement
        assertEquals(
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            edgeWidth.anchorA
        )
        assertEquals(
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            edgeWidth.anchorB
        )
        val edgeGap = model.get(edgeGapDimId) as DimensionElement
        assertEquals(
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            edgeGap.anchorA
        )

        for (dimensionId in dimensionIds) {
            val beforeResolution = beforeResolutions.getValue(dimensionId)
            val afterResolution = resolution(model, dimensionId)
            assertEquals(DimensionResolutionStatus.OK, afterResolution.status)
            assertEquals(beforeResolution.valueMm!!, afterResolution.valueMm!!, 1e-6)
            assertPointEquals(beforeResolution.pointA!!, afterResolution.pointA!!)
            assertPointEquals(beforeResolution.pointB!!, afterResolution.pointB!!)
        }
        assertTrue(DimensionValidation.unresolvedIds(model.snapshot()).isEmpty())
        FloorPlan.validatePlan(model.snapshot())

        FloorPlan.reverseWall(model, wallId)
        for (dimensionId in dimensionIds) {
            val beforeResolution = beforeResolutions.getValue(dimensionId)
            val afterResolution = resolution(model, dimensionId)
            assertEquals(DimensionResolutionStatus.OK, afterResolution.status)
            assertEquals(beforeResolution.valueMm!!, afterResolution.valueMm!!, 1e-6)
            assertPointEquals(beforeResolution.pointA!!, afterResolution.pointA!!)
            assertPointEquals(beforeResolution.pointB!!, afterResolution.pointB!!)
        }
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun reverseWallInexistenteEsAtomico() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            100.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        assertFailsWith<ElementNotFoundException> {
            FloorPlan.reverseWall(model, GeometryId.generate())
        }

        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
    }

    @Test
    fun splitWallMigraAnclasDeParedConservandoPuntoFisicoYValor() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            600.0,
            200.0,
            2100.0,
            WallFace.LEFT
        )

        val leftPointDimId = DimensionPlan.create(
            model,
            WallPointRef(wallId, 250.0),
            VertexRef(wall.startVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 200.0
        )
        val rightPointDimId = DimensionPlan.create(
            model,
            WallPointRef(wallId, 750.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 200.0
        )
        val rightFaceDimId = DimensionPlan.create(
            model,
            WallFaceRef(wallId, WallFace.LEFT, 750.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 200.0
        )
        val openingDimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )
        val dimensionIds = listOf(leftPointDimId, rightPointDimId, rightFaceDimId, openingDimId)
        val beforeResolutions = dimensionIds.associateWith { resolution(model, it) }
        for (resolution in beforeResolutions.values) {
            assertEquals(DimensionResolutionStatus.OK, resolution.status)
        }

        val split = FloorPlan.splitWall(model, wallId, Point2D(500.0, 0.0))

        val leftAnchor = (model.get(leftPointDimId) as DimensionElement).anchorA as WallPointRef
        assertEquals(split.firstWallId, leftAnchor.elementId)
        assertEquals(250.0, leftAnchor.offsetFromStartMm, 1e-9)

        val rightAnchor = (model.get(rightPointDimId) as DimensionElement).anchorA as WallPointRef
        assertEquals(split.secondWallId, rightAnchor.elementId)
        assertEquals(250.0, rightAnchor.offsetFromStartMm, 1e-9)

        val faceAnchor = (model.get(rightFaceDimId) as DimensionElement).anchorA as WallFaceRef
        assertEquals(split.secondWallId, faceAnchor.elementId)
        assertEquals(WallFace.LEFT, faceAnchor.face)
        assertEquals(250.0, faceAnchor.offsetFromStartMm, 1e-9)

        val openingDim = model.get(openingDimId) as DimensionElement
        assertEquals(OpeningEdgeRef(openingId, DimensionOpeningEdge.START), openingDim.anchorA)
        assertEquals(OpeningEdgeRef(openingId, DimensionOpeningEdge.END), openingDim.anchorB)

        for (dimensionId in dimensionIds) {
            val beforeResolution = beforeResolutions.getValue(dimensionId)
            val afterResolution = resolution(model, dimensionId)
            assertEquals(DimensionResolutionStatus.OK, afterResolution.status)
            assertEquals(beforeResolution.valueMm!!, afterResolution.valueMm!!, 1e-6)
            assertPointEquals(beforeResolution.pointA!!, afterResolution.pointA!!)
            assertPointEquals(beforeResolution.pointB!!, afterResolution.pointB!!)
        }
        assertTrue(DimensionValidation.unresolvedIds(model.snapshot()).isEmpty())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun splitWallConAnclaEnElCorteDejaOrphanedSinReasignar() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement

        val cutPointDimId = DimensionPlan.create(
            model,
            WallPointRef(wallId, 500.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 200.0
        )
        val cutFaceDimId = DimensionPlan.create(
            model,
            WallFaceRef(wallId, WallFace.LEFT, 500.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 200.0
        )
        val vertexDimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )

        FloorPlan.splitWall(model, wallId, Point2D(500.0, 0.0))

        val cutPointAnchor = (model.get(cutPointDimId) as DimensionElement).anchorA
        val cutFaceAnchor = (model.get(cutFaceDimId) as DimensionElement).anchorA
        assertEquals(WallPointRef(wallId, 500.0), cutPointAnchor)
        assertEquals(WallFaceRef(wallId, WallFace.LEFT, 500.0), cutFaceAnchor)

        val cutPointResolution = resolution(model, cutPointDimId)
        assertEquals(DimensionResolutionStatus.ORPHANED, cutPointResolution.status)
        assertNull(cutPointResolution.valueMm)
        val cutFaceResolution = resolution(model, cutFaceDimId)
        assertEquals(DimensionResolutionStatus.ORPHANED, cutFaceResolution.status)
        assertNull(cutFaceResolution.valueMm)

        val vertexResolution = resolution(model, vertexDimId)
        assertEquals(DimensionResolutionStatus.OK, vertexResolution.status)
        assertEquals(1000.0, vertexResolution.valueMm!!, 1e-6)

        FloorPlan.validatePlan(model.snapshot())
        val unresolved = DimensionValidation.unresolvedIds(model.snapshot())
        assertEquals(
            listOf(cutPointDimId, cutFaceDimId).map { it.value }.sorted(),
            unresolved.map { it.value }.sorted()
        )
        assertEquals(
            listOf(cutPointDimId, cutFaceDimId).map { it.value }.sorted(),
            DimensionValidation.orphanedIds(model.snapshot()).map { it.value }.sorted()
        )
    }

    @Test
    fun splitWallHuecoACaballoRechazaAtomicamenteConservandoCotas() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            400.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val dimensionId = DimensionPlan.create(
            model,
            WallPointRef(wallId, 250.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 200.0
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()
        val dimensionBefore = model.get(dimensionId) as DimensionElement
        val openingBefore = model.get(openingId) as WallOpeningElement

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.splitWall(model, wallId, Point2D(500.0, 0.0))
        }

        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertEquals(dimensionBefore, model.get(dimensionId) as DimensionElement)
        assertEquals(openingBefore, model.get(openingId) as WallOpeningElement)
        assertEquals(DimensionResolutionStatus.OK, resolution(model, dimensionId).status)
    }

    @Test
    fun operacionesConsecutivasSplitReverseConservanTopologiaHabitacionesYCotas() {
        val model = GeometryModel()
        val plan = buildSharedRoomsPlan(model)
        val sharedWall = model.get(plan.sharedWallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            plan.sharedWallId,
            OpeningType.DOOR,
            20.0,
            40.0,
            2100.0,
            WallFace.LEFT
        )
        val dimLowId = DimensionPlan.create(
            model,
            WallPointRef(plan.sharedWallId, 30.0),
            VertexRef(sharedWall.startVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 100.0
        )
        val dimHighId = DimensionPlan.create(
            model,
            WallPointRef(plan.sharedWallId, 150.0),
            VertexRef(sharedWall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 100.0
        )
        val openingDimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.VERTICAL,
            offsetMm = 100.0
        )
        val expectedResolutions = mapOf(
            dimLowId to resolution(model, dimLowId),
            dimHighId to resolution(model, dimHighId),
            openingDimId to resolution(model, openingDimId)
        )
        val openingPlacementBefore = (model.get(openingId) as WallOpeningElement).placement

        val split = FloorPlan.splitWall(model, plan.sharedWallId, Point2D(200.0, 100.0))
        FloorPlan.validatePlan(model.snapshot())

        val openingAfterSplit = model.get(openingId) as WallOpeningElement
        assertEquals(split.firstWallId, openingAfterSplit.wallId)
        assertEquals(20.0, openingAfterSplit.offsetFromStartMm, 1e-9)
        assertEquals(openingPlacementBefore, openingAfterSplit.placement)
        assertEquals(
            split.firstWallId,
            ((model.get(dimLowId) as DimensionElement).anchorA as WallPointRef).elementId
        )
        assertEquals(
            split.secondWallId,
            ((model.get(dimHighId) as DimensionElement).anchorA as WallPointRef).elementId
        )
        assertEquals(
            50.0,
            ((model.get(dimHighId) as DimensionElement).anchorA as WallPointRef)
                .offsetFromStartMm,
            1e-9
        )
        assertTrue(DimensionValidation.unresolvedIds(model.snapshot()).isEmpty())

        FloorPlan.reverseWall(model, split.firstWallId)
        FloorPlan.validatePlan(model.snapshot())

        val openingAfterReverse = model.get(openingId) as WallOpeningElement
        assertEquals(40.0, openingAfterReverse.offsetFromStartMm, 1e-9)
        assertEquals(WallFace.RIGHT, openingAfterReverse.referenceFace)
        assertEquals(
            setOf(openingPlacementBefore.start, openingPlacementBefore.end),
            setOf(openingAfterReverse.placement.start, openingAfterReverse.placement.end)
        )
        val lowAnchor = (model.get(dimLowId) as DimensionElement).anchorA as WallPointRef
        assertEquals(split.firstWallId, lowAnchor.elementId)
        assertEquals(70.0, lowAnchor.offsetFromStartMm, 1e-9)
        val openingDimAfterReverse = model.get(openingDimId) as DimensionElement
        assertEquals(
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            openingDimAfterReverse.anchorA
        )
        assertTrue(DimensionValidation.unresolvedIds(model.snapshot()).isEmpty())

        // Nueva división del tramo ya invertido (offset 10 desde su inicio).
        val secondSplit = FloorPlan.splitWall(
            model,
            split.firstWallId,
            Point2D(200.0, 90.0)
        )
        FloorPlan.validatePlan(model.snapshot())

        val openingFinal = model.get(openingId) as WallOpeningElement
        assertEquals(secondSplit.secondWallId, openingFinal.wallId)
        assertEquals(30.0, openingFinal.offsetFromStartMm, 1e-9)
        val finalAnchor = (model.get(dimLowId) as DimensionElement).anchorA as WallPointRef
        assertEquals(secondSplit.secondWallId, finalAnchor.elementId)
        assertEquals(60.0, finalAnchor.offsetFromStartMm, 1e-9)

        for ((dimensionId, beforeResolution) in expectedResolutions) {
            val afterResolution = resolution(model, dimensionId)
            assertEquals(DimensionResolutionStatus.OK, afterResolution.status)
            assertEquals(beforeResolution.valueMm!!, afterResolution.valueMm!!, 1e-6)
            assertPointEquals(beforeResolution.pointA!!, afterResolution.pointA!!)
            assertPointEquals(beforeResolution.pointB!!, afterResolution.pointB!!)
        }
        assertTrue(DimensionValidation.unresolvedIds(model.snapshot()).isEmpty())

        val leftRoom = model.get(plan.leftRoomId) as RoomElement
        val rightRoom = model.get(plan.rightRoomId) as RoomElement
        assertNotNull(leftRoom)
        assertNotNull(rightRoom)
        assertEquals(40_000.0, leftRoom.areaMm2(), 1e-6)
        assertEquals(40_000.0, rightRoom.areaMm2(), 1e-6)
        assertTrue(leftRoom.wallIds.contains(secondSplit.firstWallId))
        assertTrue(leftRoom.wallIds.contains(secondSplit.secondWallId))
        assertTrue(rightRoom.wallIds.contains(secondSplit.firstWallId))
        assertTrue(rightRoom.wallIds.contains(secondSplit.secondWallId))
    }
}
