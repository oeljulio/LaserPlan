package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimPrintViewTest {
    private fun room(): Pair<BimDocument, List<BimWall>> {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(3800.0, 0.0), BimPoint2(3800.0, 2800.0), BimPoint2(0.0, 2800.0)
        ).map { BimNode(BimNodeId.generate(), level, it) }
        val walls = nodes.indices.map {
            BimWall(BimWallId.generate(), nodes[it].id, nodes[(it + 1) % 4].id, level, 0.0, 200.0, 2600.0)
        }
        val commands = nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) }
        return BimCommandProcessor.execute(empty, BimCommand.Batch(commands)).document to walls
    }

    @Test
    fun viewsSurviveBeingSaved() {
        val views = listOf(
            BimPrintView(
                "Cocina; planta|1", BimPlanSettings(BimPaper.A3, 50, false),
                setOf(BimPrintCategory.DIMENSIONS), BimPrintZone(0.0, -10.0, 500.0, 900.0), setOf("abc"), 33.5
            )
        )
        assertEquals(views, BimPrintView.decode(BimPrintView.encode(views)))
    }

    @Test
    fun theZoneClipsAndHidingAWallLeavesTheModelUntouched() {
        val (document, walls) = room()
        val level = document.levels().single().id
        val projection = (BimPlanProjector.project(document, level) as BimProjectionOutcome.Success).projection
        val all = BimPlanSheetBuilder.build(document, projection, BimPlanSettings(), 1200.0, "Casa")
        val some = BimPlanSheetBuilder.build(
            document, projection, BimPlanSettings(), 1200.0, "Casa",
            BimPrintView("v", zone = BimPrintZone(0.0, 0.0, 1000.0, 1000.0), hiddenIds = setOf(walls[0].id.value))
        )
        assertEquals(4, document.walls().size)
        assertTrue(some.drawing != all.drawing)
        assertTrue(some.items != all.items)
        // El centro de la zona cae en el centro de la zona de dibujo.
        val clip = some.drawing
        val middle = some.toModel(
            BimPoint2((clip.first.xMm + clip.second.xMm) / 2, (clip.first.yMm + clip.second.yMm) / 2)
        )
        assertEquals(500.0, middle.xMm, 1e-6)
        assertEquals(500.0, middle.yMm, 1e-6)
    }

    @Test
    fun aRotatedViewKeepsTheZoneOnTheSamePlaceAndReadsBackTheModel() {
        val (document, walls) = room()
        val level = document.levels().single().id
        val projection = (BimPlanProjector.project(document, level) as BimProjectionOutcome.Success).projection
        val view = BimPrintView("v", zone = BimPrintZone(900.0, -100.0, 1100.0, 100.0)).rotatedTo(90.0)
        val zone = view.zone!!
        val centre = BimPoint2((zone.minXmm + zone.maxXmm) / 2, (zone.minYmm + zone.maxYmm) / 2)
        assertEquals(1000.0, BimPrintView.turned(centre, 90.0).xMm, 1e-6)
        assertEquals(0.0, BimPrintView.turned(centre, 90.0).yMm, 1e-6)

        val sheet = BimPlanSheetBuilder.build(
            document, projection, BimPlanSettings(), 1200.0, "Casa", view
        )
        val middle = sheet.toModel(
            BimPoint2(
                (sheet.drawing.first.xMm + sheet.drawing.second.xMm) / 2,
                (sheet.drawing.first.yMm + sheet.drawing.second.yMm) / 2
            )
        )
        assertEquals(1000.0, middle.xMm, 1e-6)
        assertEquals(0.0, middle.yMm, 1e-6)
        assertEquals(90.0, BimPrintView.wallRotation(document, level, BimPoint2(3800.0, 1400.0), 50.0)!!, 1e-6)
        assertEquals(4, walls.size)
    }

    @Test
    fun aRotatedAreaMovesAndResizesKeepingItsAngle() {
        val view = BimPrintView("a", zone = BimPrintZone(0.0, 0.0, 1000.0, 500.0), rotationDegrees = 90.0)
        assertTrue(view.contains(BimPoint2(-250.0, 500.0)))
        val moved = view.moved(100.0, 0.0)
        assertEquals(view.corners()[0].xMm + 100.0, moved.corners()[0].xMm, 1e-6)
        val resized = view.resized(2, BimPoint2(-800.0, 2000.0))
        assertEquals(view.corners()[0].xMm, resized.corners()[0].xMm, 1e-6)
        assertEquals(-800.0, resized.corners()[2].xMm, 1e-6)
        assertEquals(2000.0, resized.corners()[2].yMm, 1e-6)
        assertEquals(90.0, resized.rotationDegrees, 0.0)
        val (document, _) = room()
        val level = document.levels().single().id
        assertEquals(90.0, BimPrintView.snappedRotation(document, level, 88.0), 1e-6)
        assertEquals(30.0, BimPrintView.snappedRotation(document, level, 30.0), 1e-6)
    }

    @Test
    fun aWholeWallChainHasCornersAndJambs() {
        var (document, walls) = room()
        val opening = BimOpening(
            BimOpeningId.generate(), walls[0].id, BimOpeningType.PASSAGE, 1000.0, 900.0,
            BimSillHeight.Defined(0.0), 2100.0
        )
        document = BimCommandProcessor.execute(document, BimCommand.PutOpening(opening)).document
        val chain = BimDimensions.wholeWall(document, walls[0].id, 1, false)
        assertEquals(listOf(100.0, 1000.0, 1900.0, 3700.0), chain.map { Math.round(it.point.xMm).toDouble() })
    }
}
