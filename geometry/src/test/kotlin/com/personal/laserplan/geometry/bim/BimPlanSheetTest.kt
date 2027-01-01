package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BimPlanSheetTest {
    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Rectángulo de 4000 × 3000 a ejes con muros de 200 y un recinto. */
    private fun room(): BimDocument {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 3000.0), BimPoint2(0.0, 3000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        document = document.run(
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
                    BimCommand.PutWall(
                        BimWall(
                            BimWallId.generate(), nodes[it].id, nodes[(it + 1) % 4].id, level.id,
                            0.0, 200.0, 2600.0
                        )
                    )
                }
            )
        )
        val projection = project(document)
        val face = com.personal.laserplan.geometry.jts.BimRoomGeometry.faces(projection.wallRegions).single()
        return document.run(BimCommand.PutSpace(BimRoomCommands.create(document, level.id, face, "Salón")))
    }

    private fun project(document: BimDocument) =
        (BimPlanProjector.project(document, document.levels().single().id) as BimProjectionOutcome.Success)
            .projection

    private fun sheet(document: BimDocument, settings: BimPlanSettings) =
        BimPlanSheetBuilder.build(document, project(document), settings, 1200.0, "Casa")

    @Test
    fun drawsAtTheExactScaleAndNumbersOnlyATaggedRoom() {
        val result = sheet(room(), BimPlanSettings(BimPaper.A4, 100))
        assertTrue(result.fits)
        // Más ancha que alta: papel apaisado.
        assertEquals(297.0, result.widthMm, 0.0)
        val outline = result.items.filterIsInstance<BimSheetPath>().filter { it.penMm == 0.5 }
            .flatMap { it.rings.flatten() }
        assertEquals(42.0, outline.maxOf { it.xMm } - outline.minOf { it.xMm }, 0.01)
        assertEquals(32.0, outline.maxOf { it.yMm } - outline.minOf { it.yMm }, 0.01)
        val texts = result.items.filterIsInstance<BimSheetText>().map { it.text }
        // La planta no rotula sola: el recinto sale cuando se le pone su etiqueta.
        assertFalse("Salón" in texts)
        val document = room()
        val level = document.levels().single().id
        val faces = com.personal.laserplan.geometry.jts.BimRoomGeometry.faces(project(document).wallRegions)
        val tag = BimTags.draft(
            document, level, BimTagTarget.ROOM, document.spaces().single().id.value, faces, false
        )!!
        val changed = document.run(BimCommand.Batch(BimTags.commands(document, listOf(tag))))
        assertEquals("1", changed.spaces().single().number)
        val tagged = sheet(changed, BimPlanSettings(BimPaper.A4, 100))
            .items.filterIsInstance<BimSheetText>().map { it.text }
        // En la etiqueta solo va el número.
        assertTrue("1" in tagged)
        assertFalse("Salón" in tagged)
        val saved = com.personal.laserplan.geometry.persistence.BimNativeCodec.encode(changed)
        assertEquals(changed.spaces(), com.personal.laserplan.geometry.persistence.BimNativeCodec.decode(saved).spaces())
    }

    @Test
    fun warnsWhenThePlanDoesNotFit() {
        val result = sheet(room(), BimPlanSettings(BimPaper.A4, 10))
        assertFalse(result.fits)
        assertTrue(result.warnings.any { it.startsWith("La planta no cabe") })
    }

    @Test
    fun aSwingDoorShowsItsLeafAndQuarterArc() {
        val document = room()
        val wall = document.walls().first { wall ->
            document.node(wall.startNodeId)!!.position.yMm == 0.0 && document.node(wall.endNodeId)!!.position.yMm == 0.0
        }
        val style = BimOpeningCatalog.templates.first {
            it.category == BimOpeningType.DOOR && it.operation == BimOpeningOperation.SWING && it.leaves == 1
        }
        val door = BimOpening(
            BimOpeningId.generate(), wall.id, BimOpeningType.DOOR, 500.0, style.holeWidthMm,
            BimSillHeight.Defined(0.0), style.holeHeightMm, styleId = style.id
        )
        val withDoor = document.run(
            BimCommand.Batch(listOf(BimCommand.PutOpeningStyle(style), BimCommand.PutOpening(door)))
        )
        val arc = sheet(withDoor, BimPlanSettings(BimPaper.A4, 100)).items.filterIsInstance<BimSheetArc>()
            .single { kotlin.math.abs(it.sweepDegrees) < 360.0 }
        assertEquals(style.widthMm / 100.0, arc.radiusMm, 1e-6)
        assertEquals(90.0, kotlin.math.abs(arc.sweepDegrees), 1e-6)
    }
}
