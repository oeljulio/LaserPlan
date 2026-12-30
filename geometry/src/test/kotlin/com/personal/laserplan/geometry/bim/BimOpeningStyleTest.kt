package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimOpeningStyleTest {
    private val level = BimLevelId("level-0")

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    private fun template(name: String) = BimOpeningCatalog.templates.first { it.name == name }
        .copy(id = BimOpeningStyleId(name))

    private fun placed(style: BimOpeningStyle): BimDocument {
        var document = BimDocument.empty()
        val wall = BimWallEditorCommands.create(
            document, level, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), thicknessMm = 200.0
        )
        document = document.run(wall.command).run(BimCommand.PutOpeningStyle(style))
        val opening = BimOpeningPlacement.place(
            document, wall.wallId, BimPoint2(2000.0, 50.0), style.category,
            style.holeWidthMm, style.holeHeightMm, style.sillMm
        ).copy(styleId = style.id)
        return document.run(BimOpeningPlacement.put(document, opening)).onFloor()
    }

    @Test
    fun aDoorHoleAddsTheFrameToTheLeaf() {
        val style = template("Puerta de paso 825")
        assertEquals(885.0, style.holeWidthMm, 1e-9)
        assertEquals(2060.0, style.holeHeightMm, 1e-9)
    }

    @Test
    fun aClosedDoorLeafSitsFlushWithTheFaceItOpensTo() {
        val document = placed(template("Puerta de paso 825"))
        val opening = document.openings().single()
        val pieces = BimOpeningCarpentry.pieces(
            opening, document.openingStyles().single(), document.walls().single()
        )
        val leaf = pieces.single { it.part == BimCarpentryPart.LEAF }
        assertEquals(825.0, leaf.toMm - leaf.fromMm, 1e-9)
        assertEquals(60.0, leaf.nearMm, 1e-9)
        assertEquals(100.0, leaf.farMm, 1e-9)
    }

    @Test
    fun everyTemplateStaysInsideItsHoleAlongTheWall() {
        BimOpeningCatalog.templates.filter { it.operation != BimOpeningOperation.SLIDING || it.leaves == 2 }
            .forEach {
                val document = placed(it.copy(id = BimOpeningStyleId("x")))
                val opening = document.openings().single()
                BimOpeningCarpentry.pieces(opening, document.openingStyles().single(), document.walls().single())
                    .forEach { piece ->
                        assertTrue(it.name, piece.fromMm >= -1e-9 && piece.toMm <= opening.widthMm + 1e-9)
                        assertTrue(it.name, piece.toMm > piece.fromMm && piece.farMm > piece.nearMm)
                    }
            }
    }

    @Test
    fun editingATypeResizesItsOpeningsAroundTheirCentreAndSurvivesSaving() {
        val style = template("Puerta de paso 825")
        val document = placed(style)
        val before = document.openings().single()
        val changed = document.run(BimOpeningStyleCommands.update(document, style.copy(widthMm = 925.0)))
        val after = changed.openings().single()
        assertEquals(985.0, after.widthMm, 1e-9)
        assertEquals(before.offsetFromStartMm + before.widthMm / 2, after.offsetFromStartMm + after.widthMm / 2, 1e-9)
        val json = BimNativeCodec.encode(changed)
        assertTrue(json.contains("\"schemaVersion\":8"))
        val loaded = BimNativeCodec.decode(json)
        assertEquals(changed.openings(), loaded.openings())
        assertEquals(changed.openingStyles(), loaded.openingStyles())
    }

    @Test
    fun performanceDataAndMarksSurviveSavingAsVersion9() {
        val style = template("Puerta de paso 725").copy(acousticRaDba = 30.0, fireResistance = "EI2 30")
        var document = placed(style)
        val opening = document.openings().single()
        document = document.run(BimOpeningPlacement.put(document, opening.copy(accessible = true)))
        val json = BimNativeCodec.encode(document)
        assertTrue(json.contains("\"schemaVersion\":9"))
        val loaded = BimNativeCodec.decode(json)
        assertEquals(document.openings(), loaded.openings())
        assertEquals(document.openingStyles(), loaded.openingStyles())
        assertEquals(1, BimOpeningWarnings.of(loaded, loaded.openings().single(), "D").size)
    }
}
