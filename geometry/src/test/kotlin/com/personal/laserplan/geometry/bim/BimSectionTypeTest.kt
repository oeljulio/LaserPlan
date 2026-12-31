package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BimSectionTypeTest {
    private val level = BimLevelId("level-0")
    private val column = BimSectionTypeCatalog.templates.first { it.kind == BimSectionKind.COLUMN }
        .copy(id = BimSectionTypeId("c1"))
    private val beam = BimSectionTypeCatalog.templates.first { it.kind == BimSectionKind.BEAM }
        .copy(id = BimSectionTypeId("b1"))

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    private fun typed(): BimDocument {
        var document = BimDocument.empty()
        document = document.run(BimSectionTypeCommands.create(document, column))
        document = document.run(BimSectionTypeCommands.create(document, beam))
        val defaults = BimBuildingDefaults(columnTypeId = column.id.value)
        for (x in listOf(0.0, 4000.0)) {
            val piece = BimBuildingCommands.column(document, level, BimPoint2(x, 0.0), defaults)
            document = document.run(BimBuildingCommands.put(document, piece))
        }
        val span = BimBeam(
            BimBuildingId("v1"), "Viga 1", level, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0),
            beam.widthMm, beam.depthMm, beam.materialId, typeId = beam.id
        )
        return document.run(BimBuildingCommands.put(document, span))
    }

    private fun BimDocument.columns() = elements().filterIsInstance<BimColumn>()

    @Test
    fun editingATypeChangesItsPiecesAndUndoRestoresThem() {
        val document = typed()
        val wider = column.copy(widthMm = 350.0, depthMm = 400.0)
        val result = BimCommandProcessor.execute(document, BimSectionTypeCommands.update(document, wider))
        assertTrue(result.document.columns().all { it.widthMm == 350.0 && it.depthMm == 400.0 })
        val undone = BimCommandProcessor.undo(result.document, result.changeSet).document
        assertEquals(document.columns(), undone.columns())
        assertEquals(column, undone.sectionType(column.id))
    }

    @Test
    fun aTypedPieceCannotChangeItsSectionByHandNorItsTypeBeRemoved() {
        val document = typed()
        val piece = document.columns().first()
        assertThrows(BimModelException::class.java) {
            document.run(BimCommand.PutElement(piece.copy(widthMm = 500.0)))
        }
        assertThrows(BimModelException::class.java) { document.run(BimCommand.RemoveSectionType(column.id)) }
        assertThrows(BimModelException::class.java) {
            document.run(BimSectionTypeCommands.assign(document, piece.id, beam.id))
        }
        val free = document.run(BimSectionTypeCommands.assign(document, piece.id, null))
        assertNull((free.element(piece.id) as BimColumn).typeId)
        assertEquals(300.0, (free.element(piece.id) as BimColumn).widthMm, 0.0)
    }

    @Test
    fun typesAreSavedInFormat37AndPlansWithoutThemKeepTheirs() {
        val document = typed()
        val text = BimNativeCodec.encode(document)
        assertEquals(37, BimNativeCodec.schemaVersionOf(text))
        val reread = BimNativeCodec.decode(text)
        assertEquals(document.sectionTypes(), reread.sectionTypes())
        assertEquals(document.elements().toSet(), reread.elements().toSet())
        assertEquals(text, BimNativeCodec.encode(reread))

        var free = document
        for (piece in free.elements()) free = free.run(BimSectionTypeCommands.assign(free, piece.id, null))
        for (type in free.sectionTypes()) free = free.run(BimCommand.RemoveSectionType(type.id))
        val older = BimNativeCodec.encode(free)
        assertTrue(BimNativeCodec.schemaVersionOf(older) < 37)
        assertEquals(free.elements().toSet(), BimNativeCodec.decode(older).elements().toSet())
    }

    @Test
    fun theLibraryCopiesAndReplacesSectionTypes() {
        val document = typed()
        var library = BimDocument.empty()
        for (item in BimTypeLibrary.items(document)) {
            library = library.run(BimTypeLibrary.transfer(document, library, item).command!!)
        }
        assertEquals(setOf(column, beam), library.sectionTypes().toSet())

        val wider = library.run(BimCommand.PutSectionType(column.copy(widthMm = 400.0)))
        val item = BimTypeLibrary.items(wider).first { it.id == column.id.value }
        assertNull(BimTypeLibrary.transfer(wider, document, item).command)
        val replaced = document.run(
            BimTypeLibrary.transfer(wider, document, item, BimLibraryResolution.REPLACE).command!!
        )
        assertTrue(replaced.columns().all { it.widthMm == 400.0 })

        for (entry in BimTypeLibrary.items(library)) library = library.run(BimTypeLibrary.remove(library, entry))
        assertTrue(library.materials().isEmpty())
    }
}
