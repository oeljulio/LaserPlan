package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tipos de escalera, cerrajería, falso techo y alicatado. */
class BimPartTypeTest {
    private val level = BimLevel(BimLevelId("l1"), "Planta baja", 0.0, 3000.0)
    private val origin = BimPoint2(0.0, 0.0)
    private val stair = BimStair(
        BimBuildingId("s1"), "Escalera 1", level.id, origin, BimStairShape.STRAIGHT, 0.0,
        900.0, 2800.0, 16, 270.0, autoSteps = true
    ).adapted()
    private val railing = BimRailing(
        BimBuildingId("r1"), "Barandilla 1", level.id, origin, BimRailingKind.BARS, BimPoint2(3000.0, 0.0),
        bottomGapMm = 80.0
    )
    private val gate = BimGate(BimBuildingId("g1"), "Puerta 1", level.id, origin, BimPoint2(2000.0, 0.0))

    private fun template(index: Int, id: String) =
        BimPartTypeCommands.renamed(BimPartTypeCatalog.templates[index], BimPartTypeId(id))

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    private fun project(): BimDocument {
        var document = BimDocument.empty().run(BimCommand.PutLevel(level))
        for (element in listOf<BimBuildingElement>(stair, railing, gate)) {
            document = document.run(BimCommand.PutElement(element))
        }
        return document
    }

    private fun typed(): BimDocument {
        var document = project()
        for ((element, index, id) in listOf(Triple(stair.id, 0, "ts"), Triple(railing.id, 3, "tr"), Triple(gate.id, 5, "tg"))) {
            val type = template(index, id)
            document = document.run(BimPartTypeCommands.assign(document, element, type.id, type))
        }
        return document
    }

    @Test
    fun typeSetsTheMeasuresAndKeepsTheLayout() {
        val document = typed()
        assertEquals(1100.0, (document.element(railing.id) as BimRailing).heightMm, 0.0)
        assertEquals(80.0, (document.element(railing.id) as BimRailing).bottomGapMm, 0.0)
        assertEquals(gate.end, (document.element(gate.id) as BimGate).end)
        val placed = document.element(stair.id) as BimStair
        assertEquals(280.0, placed.treadMm, 0.0)
        // Las contrahuellas siguen siendo de la pieza: 2800 entre 200 como máximo.
        assertEquals(14, placed.riserCount)
    }

    @Test
    fun editingATypeChangesItsPiecesAndOwnMeasuresAreRefused() {
        val document = typed()
        val type = document.partType(BimPartTypeId("ts")) as BimStairType
        val changed = document.run(BimPartTypeCommands.update(document, type.copy(widthMm = 1100.0)))
        assertEquals(1100.0, (changed.element(stair.id) as BimStair).widthMm, 0.0)

        val own = (changed.element(stair.id) as BimStair).copy(widthMm = 800.0)
        assertThrows(Exception::class.java) { changed.run(BimCommand.PutElement(own)) }
        assertThrows(Exception::class.java) { changed.run(BimCommand.RemovePartType(type.id)) }

        val free = changed.run(BimPartTypeCommands.assign(changed, stair.id, null))
        assertNull((free.element(stair.id) as BimStair).typeId)
        assertEquals(1100.0, (free.element(stair.id) as BimStair).widthMm, 0.0)
        assertTrue(free.run(BimCommand.RemovePartType(type.id)).partType(type.id) == null)
    }

    @Test
    fun fileKeepsTheTypesAndProjectsWithoutThemKeepTheirFormat() {
        val document = typed()
        val text = BimNativeCodec.encode(document)
        assertEquals(38, BimNativeCodec.schemaVersionOf(text))
        val read = BimNativeCodec.decode(text)
        assertEquals(document.partTypes(), read.partTypes())
        assertEquals(document.elements(), read.elements())
        assertTrue(!BimNativeCodec.encode(project()).contains("partTypes"))
    }

    @Test
    fun newStairsAndTheStairAssistantUseTheDefaultType() {
        val document = typed()
        val made = BimBuildingCommands.stair(document, level.id, origin, BimBuildingDefaults(stairTypeId = "ts"))
        assertEquals(BimPartTypeId("ts"), made.typeId)
        val cell = BimStairCell(0.0, 0.0, 5000.0, 0.0, 5000.0, true, true, true, true)
        val options = BimStairFit.options(made, cell)
        assertTrue(options.isNotEmpty())
        assertTrue(options.all { it.widthMm == 900.0 && it.treadMm == 280.0 })
    }

    @Test
    fun finishTypesFixTheirMeasuresAndUseFormat39() {
        val ceiling = BimCeiling(BimBuildingId("c1"), "Falso techo 1", level.id, origin, 2500.0)
        val tiling = BimTiling(BimBuildingId("a1"), "Alicatado 1", level.id, origin, 2100.0)
        var document = BimDocument.empty().run(BimCommand.PutLevel(level))
        for ((element, index, id) in listOf(Triple(ceiling, 8, "tc"), Triple(tiling, 11, "ta"))) {
            document = document.run(BimCommand.PutElement(element))
            val type = template(index, id)
            document = document.run(BimPartTypeCommands.assign(document, element.id, type.id, type))
        }
        val placed = document.element(ceiling.id) as BimCeiling
        assertEquals(BimCeilingFinish.MOISTURE, placed.finish)
        assertEquals(2500.0, placed.heightMm!!, 0.0)
        assertEquals(15.0, (document.element(tiling.id) as BimTiling).thicknessMm, 0.0)
        assertThrows(Exception::class.java) { document.run(BimCommand.PutElement(placed.copy(boardMm = 15.0))) }

        val text = BimNativeCodec.encode(document)
        assertEquals(39, BimNativeCodec.schemaVersionOf(text))
        val read = BimNativeCodec.decode(text)
        assertEquals(document.partTypes(), read.partTypes())
        assertEquals(document.elements().toSet(), read.elements().toSet())
    }

    @Test
    fun libraryCopiesPartTypes() {
        val source = typed()
        val item = BimTypeLibrary.items(source).first { it.id == "tg" }
        val copy = BimTypeLibrary.transfer(source, BimDocument.empty(), item)
        val library = BimDocument.empty().run(copy.command!!)
        assertEquals(source.partType(BimPartTypeId("tg")), library.partType(BimPartTypeId("tg")))
    }
}
