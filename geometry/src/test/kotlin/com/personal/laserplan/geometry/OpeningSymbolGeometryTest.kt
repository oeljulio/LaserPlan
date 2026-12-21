package com.personal.laserplan.geometry

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * F6.5.1.1 D-B1/D-V1: símbolos geométricos puros de puerta, ventana y paso.
 */
class OpeningSymbolGeometryTest {

    private fun horizontalWallModel(
        thicknessMm: Double = 200.0
    ): Triple<GeometryModel, WallElement, GeometryId> {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), thicknessMm
        )
        return Triple(model, model.get(wallId) as WallElement, wallId)
    }

    @Test
    fun puertaHorizontalTienePivoteHojaYArcoExactos() {
        val (model, wall, wallId) = horizontalWallModel(thicknessMm = 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val opening = model.get(openingId) as WallOpeningElement
        val symbol = OpeningSymbolResolver.resolve(wall, opening)
        assertIs<DoorSymbolGeometry>(symbol)
        assertEquals(Point2D(200.0, 100.0), symbol.pivot)
        assertEquals(Point2D(200.0, 100.0), symbol.closedLeaf.start)
        assertEquals(Point2D(500.0, 100.0), symbol.closedLeaf.end)
        assertEquals(Point2D(200.0, 100.0), symbol.openLeaf.start)
        assertEquals(Point2D(200.0, 400.0), symbol.openLeaf.end)
        assertEquals(Point2D(200.0, 100.0), symbol.arc.center)
        assertEquals(300.0, symbol.arc.radiusMm, 1e-9)
        assertEquals(Point2D(500.0, 100.0), symbol.arc.startPoint)
        assertEquals(Point2D(200.0, 400.0), symbol.arc.endPoint)
        assertTrue(symbol.arc.counterClockwise)
        val points = symbol.arc.samplePoints(32)
        assertEquals(33, points.size)
        assertEquals(symbol.arc.startPoint, points.first())
        assertEquals(symbol.arc.endPoint, points.last())
        val middle = points[16]
        assertEquals(
            200.0 + 300.0 * cos(Math.PI / 4.0),
            middle.x,
            1e-6
        )
        assertEquals(
            100.0 + 300.0 * sin(Math.PI / 4.0),
            middle.y,
            1e-6
        )
    }

    @Test
    fun puertaVerticalYGiradaMantienenMarcoLocalCorrecto() {
        val model = GeometryModel()
        val vertId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(0.0, 1000.0), 200.0
        )
        val vertOpeningId = FloorPlan.addOpening(
            model, vertId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val vertWall = model.get(vertId) as WallElement
        val vertOpening = model.get(vertOpeningId) as WallOpeningElement
        val vertSymbol = OpeningSymbolResolver.resolve(vertWall, vertOpening)
        assertIs<DoorSymbolGeometry>(vertSymbol)
        // u=(0,1), n=(-1,0), S=(0,200), P=S+n*100=(-100,200)
        assertEquals(Point2D(-100.0, 200.0), vertSymbol.pivot)
        assertEquals(Point2D(-100.0, 500.0), vertSymbol.closedLeaf.end)
        assertEquals(Point2D(-400.0, 200.0), vertSymbol.openLeaf.end)

        val diagModel = GeometryModel()
        val length = 1000.0
        val diagWallId = FloorPlan.createWallAt(
            diagModel, Point2D(0.0, 0.0), Point2D(600.0, 800.0), 200.0
        )
        val diagOpeningId = FloorPlan.addOpening(
            diagModel, diagWallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        val diagWall = diagModel.get(diagWallId) as WallElement
        val diagOpening = diagModel.get(diagOpeningId) as WallOpeningElement
        val diagSymbol = OpeningSymbolResolver.resolve(diagWall, diagOpening)
        assertIs<DoorSymbolGeometry>(diagSymbol)
        val u = PlanGeometry.direction(diagWall)
        val n = PlanGeometry.leftNormal(diagWall)
        val s = diagOpening.placement.start
        val expectedPivot = Point2D(s.x + n.x * 100.0, s.y + n.y * 100.0)
        assertEquals(expectedPivot.x, diagSymbol.pivot.x, 1e-9)
        assertEquals(expectedPivot.y, diagSymbol.pivot.y, 1e-9)
        assertEquals(300.0, diagSymbol.openLeaf.length, 1e-6)
        assertEquals(
            u.x * 300.0,
            diagSymbol.closedLeaf.end.x - diagSymbol.pivot.x,
            1e-9
        )
        assertEquals(
            n.y * 300.0,
            diagSymbol.openLeaf.end.y - diagSymbol.pivot.y,
            1e-9
        )
        assertEquals(length, diagWall.lengthMm, 1e-9)
    }

    @Test
    fun referenceFaceYFlipNoAlteranElSimbolo() {
        val (model, wall, wallId) = horizontalWallModel()
        val leftId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val rightId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 600.0, 300.0, 2100.0, WallFace.RIGHT
        )
        val left = model.get(leftId) as WallOpeningElement
        val right = model.get(rightId) as WallOpeningElement
        assertEquals(WallFace.LEFT, left.referenceFace)
        assertEquals(WallFace.RIGHT, right.referenceFace)
        assertEquals(DoorConfig.DEFAULT, left.doorConfig)
        assertEquals(DoorConfig.DEFAULT, right.doorConfig)
        // Mismo símbolo con referenceFace LEFT o RIGHT sobre el mismo hueco.
        val leftSymbol = OpeningSymbolResolver.resolve(wall, left)
        val rightFaceCopy = left.copy(referenceFace = WallFace.RIGHT)
        assertEquals(leftSymbol, OpeningSymbolResolver.resolve(wall, rightFaceCopy))
        val flipped = right.copy(referenceFace = right.referenceFace.opposite())
        assertEquals(
            OpeningSymbolResolver.resolve(wall, right),
            OpeningSymbolResolver.resolve(wall, flipped)
        )
    }

    @Test
    fun passageNoTieneHojaArcoNiMarco() {
        val (model, wall, wallId) = horizontalWallModel()
        val passageId = FloorPlan.addOpening(
            model, wallId, OpeningType.PASSAGE, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val passage = model.get(passageId) as WallOpeningElement
        assertIs<PassageSymbolGeometry>(OpeningSymbolResolver.resolve(wall, passage))
    }

    @Test
    fun ventanaLegacySinMarcoSoloTieneVidrioCentral() {
        val (model, wall, wallId) = horizontalWallModel(thicknessMm = 200.0)
        val window = WallOpeningElement(
            id = GeometryId("legacy-window"),
            wallId = wallId,
            type = OpeningType.WINDOW,
            offsetFromStartMm = 200.0,
            widthMm = 300.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 200.0, 300.0),
            frameDepthMm = null
        )
        model.add(window)
        val symbol = OpeningSymbolResolver.resolve(wall, window)
        assertIs<WindowSymbolGeometry>(symbol)
        assertFalse(symbol.hasFrame)
        assertTrue(symbol.frameLines.isEmpty())
        assertEquals(window.placement, symbol.glassLine)
        assertEquals(Point2D(200.0, 0.0), symbol.glassLine.start)
        assertEquals(Point2D(500.0, 0.0), symbol.glassLine.end)
    }

    @Test
    fun ventanaConMarcovalidoDibujaLimitesParalelosAlEjeYVidrioCentral() {
        val (model, wall, wallId) = horizontalWallModel(thicknessMm = 200.0)
        val windowId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 200.0, 300.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        val window = model.get(windowId) as WallOpeningElement
        val symbol = OpeningSymbolResolver.resolve(wall, window)
        assertIs<WindowSymbolGeometry>(symbol)
        assertTrue(symbol.hasFrame)
        assertEquals(2, symbol.frameLines.size)
        val distanceFromAxis = 100.0 - 50.0
        for (line in symbol.frameLines) {
            assertEquals(200.0, line.start.x, 1e-9)
            assertEquals(500.0, line.end.x, 1e-9)
            assertEquals(distanceFromAxis, kotlin.math.abs(line.start.y), 1e-9)
            assertEquals(distanceFromAxis, kotlin.math.abs(line.end.y), 1e-9)
        }
        assertEquals(Point2D(200.0, 0.0), symbol.glassLine.start)
        assertEquals(Point2D(500.0, 0.0), symbol.glassLine.end)

        // Transformaciones conservan el marco (ver también OpeningValidationTest).
        FloorPlan.reverseWall(model, wallId)
        val reversedWindow = model.get(windowId) as WallOpeningElement
        val reversedWall = model.get(wallId) as WallElement
        val reversedSymbol = OpeningSymbolResolver.resolve(reversedWall, reversedWindow)
        assertIs<WindowSymbolGeometry>(reversedSymbol)
        assertTrue(reversedSymbol.hasFrame)
        assertEquals(2, reversedSymbol.frameLines.size)
        assertEquals(50.0, reversedWindow.frameDepthMm)
    }

    @Test
    fun reverseWallConservaSimboloFisicoEInvierteBisagraYGiro() {
        val (model, wallBefore, wallId) = horizontalWallModel(thicknessMm = 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val beforeOpening = model.get(openingId) as WallOpeningElement
        val beforeSymbol = OpeningSymbolResolver.resolve(wallBefore, beforeOpening)
            as DoorSymbolGeometry
        FloorPlan.reverseWall(model, wallId)
        val wallAfter = model.get(wallId) as WallElement
        val openingAfter = model.get(openingId) as WallOpeningElement
        // Posición física conservada: mismo tramo sobre la pared invertida.
        assertEquals(
            beforeOpening.placement.start.x,
            openingAfter.placement.end.x,
            1e-6
        )
        val afterSymbol = OpeningSymbolResolver.resolve(wallAfter, openingAfter)
            as DoorSymbolGeometry
        assertEquals(
            DoorConfig(DoorHinge.END, DoorSwing.RIGHT),
            openingAfter.doorConfig
        )
        assertEquals(beforeSymbol.pivot.x, afterSymbol.pivot.x, 1e-6)
        assertEquals(beforeSymbol.pivot.y, afterSymbol.pivot.y, 1e-6)
        assertEquals(beforeSymbol.openLeaf.end.x, afterSymbol.openLeaf.end.x, 1e-6)
        assertEquals(beforeSymbol.openLeaf.end.y, afterSymbol.openLeaf.end.y, 1e-6)
        val expectedPivot = PlanGeometry.facePoint(
            wallAfter, openingAfter.placement.end, WallFace.RIGHT
        )
        assertEquals(expectedPivot.x, afterSymbol.pivot.x, 1e-9)
        assertEquals(expectedPivot.y, afterSymbol.pivot.y, 1e-9)
    }
}
