package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BimTypeLibraryTest {
    private val level = BimLevelId("level-0")
    private val template = BimWallCatalog.templates.first()
    private val wallType = BimWallType(
        BimWallTypeId("t1"), "Fachada", template.function, layersThicknessMm(template.layers), template.layers
    )
    private val door = BimOpeningCatalog.templates.first().copy(id = BimOpeningStyleId("d1"), name = "Puerta")

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    private fun project() = BimDocument.empty().run(BimWallTypeCommands.create(BimDocument.empty(), wallType))

    private fun item(document: BimDocument, kind: BimLibraryKind) =
        BimTypeLibrary.items(document).single { it.kind == kind }

    private fun BimDocument.receive(
        source: BimDocument, kind: BimLibraryKind, resolution: BimLibraryResolution? = null
    ): BimDocument {
        val transfer = BimTypeLibrary.transfer(source, this, item(source, kind), resolution)
        return transfer.command?.let { run(it) } ?: this
    }

    @Test
    fun copiesATypeWithItsMaterialsAndSurvivesSaving() {
        val library = BimDocument.empty("Biblioteca").receive(project(), BimLibraryKind.WALL)
        assertEquals(wallType, library.wallType(wallType.id))
        assertEquals(template.layers.map { it.materialId }.toSet(), library.materials().map { it.id }.toSet())

        val reread = BimNativeCodec.decode(BimNativeCodec.encode(library))
        assertEquals(wallType, reread.wallType(wallType.id))
        assertEquals(library.materials(), reread.materials())
    }

    @Test
    fun anIdenticalTypeIsNotCopiedTwice() {
        val source = project()
        val transfer = BimTypeLibrary.transfer(source, source, item(source, BimLibraryKind.WALL))
        assertNull(transfer.command)
        assertTrue(transfer.conflicts.isEmpty())
    }

    @Test
    fun aDifferentTypeAsksAndEachAnswerIsRespected() {
        val library = BimDocument.empty().receive(project(), BimLibraryKind.WALL)
        val thinner = wallType.copy(layers = emptyList(), thicknessMm = 100.0)
        val creation = BimWallEditorCommands.create(
            BimDocument.empty(), level, BimPoint2(0.0, 0.0), BimPoint2(3000.0, 0.0), thicknessMm = 100.0
        )
        var target = BimDocument.empty().run(creation.command).onFloor()
        target = target.run(BimWallTypeCommands.assign(target, creation.wallId, thinner.id, thinner))

        val asked = BimTypeLibrary.transfer(library, target, item(library, BimLibraryKind.WALL))
        assertNull(asked.command)
        assertTrue(asked.conflicts.isNotEmpty())

        val kept = target.receive(library, BimLibraryKind.WALL, BimLibraryResolution.KEEP_EXISTING)
        assertEquals(thinner, kept.wallType(thinner.id))
        assertEquals(target.materials(), kept.materials())

        val replaced = target.receive(library, BimLibraryKind.WALL, BimLibraryResolution.REPLACE)
        assertEquals(wallType, replaced.wallType(thinner.id))
        assertEquals(wallType.thicknessMm, replaced.wall(creation.wallId)!!.thicknessMm, 0.0)

        val both = target.receive(library, BimLibraryKind.WALL, BimLibraryResolution.KEEP_BOTH)
        assertEquals(2, both.wallTypes().size)
        assertEquals(setOf("Fachada", "Fachada 2"), both.wallTypes().map { it.name }.toSet())
        assertEquals(100.0, both.wall(creation.wallId)!!.thicknessMm, 0.0)
    }

    @Test
    fun aModifiedMaterialIsNeverOverwrittenWithoutAsking() {
        val source = project()
        val id = template.layers.first().materialId
        val own = source.material(id)!!.copy(color = "#123456")
        val changed = source.run(BimCommand.PutMaterial(own))
        val library = BimDocument.empty().receive(source, BimLibraryKind.WALL)

        val asked = BimTypeLibrary.transfer(changed, library, item(changed, BimLibraryKind.WALL))
        assertNull(asked.command)

        val replaced = library.receive(changed, BimLibraryKind.WALL, BimLibraryResolution.REPLACE)
        assertEquals("#123456", replaced.material(id)!!.color)

        val both = library.receive(changed, BimLibraryKind.WALL, BimLibraryResolution.KEEP_BOTH)
        assertEquals(source.material(id), both.material(id))
        val copy = both.wallTypes().single { it.id != wallType.id }
        assertNotEquals(id, copy.layers.first().materialId)
        assertEquals("#123456", both.material(copy.layers.first().materialId)!!.color)
    }

    @Test
    fun addingAgainAfterKeepingBothDoesNotPileUpCopies() {
        val source = project()
        val id = template.layers.first().materialId
        val changed = source.run(BimCommand.PutMaterial(source.material(id)!!.copy(color = "#123456")))
        val library = BimDocument.empty().receive(source, BimLibraryKind.WALL)
            .receive(changed, BimLibraryKind.WALL, BimLibraryResolution.KEEP_BOTH)
        val again = BimTypeLibrary.transfer(changed, library, item(changed, BimLibraryKind.WALL))
        assertNull(again.command)
        assertTrue(again.conflicts.isEmpty())
        assertNotEquals(wallType.id.value, again.targetId)
    }

    @Test
    fun replacingWithACustomMaterialMissingInTheTargetKeepsItsData() {
        val source = project()
        val id = template.layers.last().materialId
        val own = source.material(id)!!.copy(color = "#ABCDEF")
        val changed = source.run(BimCommand.PutMaterial(own))
        val plain = BimDocument.empty().run(
            BimCommand.PutWallType(wallType.copy(layers = emptyList(), thicknessMm = 90.0))
        )
        val replaced = plain.receive(changed, BimLibraryKind.WALL, BimLibraryResolution.REPLACE)
        assertEquals("#ABCDEF", replaced.material(id)!!.color)
    }

    @Test
    fun copiesOpeningAndSlabTypesAndRemovesUnusedMaterials() {
        val slabTemplate = BimSlabCatalog.templates.first()
        val slabType = BimSlabType(BimSlabTypeId("s1"), slabTemplate.name, slabTemplate.use, slabTemplate.layers)
        var source = project().run(BimCommand.PutOpeningStyle(door))
        source = source.run(BimSlabCommands.createType(source, slabType))
        val section = BimSectionTypeCatalog.templates.first().copy(id = BimSectionTypeId("c1"))
        source = source.run(BimSectionTypeCommands.create(source, section))

        val part = BimPartTypeCatalog.templates.first()
        source = source.run(BimCommand.PutPartType(part))

        var library = BimDocument.empty()
        for (kind in BimLibraryKind.values()) library = library.receive(source, kind)
        assertEquals(5, BimTypeLibrary.items(library).size)
        assertEquals(part, library.partType(part.id))
        assertEquals(section, library.sectionType(section.id))
        assertEquals(door, library.openingStyle(door.id))
        assertEquals(slabType, library.slabType(slabType.id))

        for (entry in BimTypeLibrary.items(library)) library = library.run(BimTypeLibrary.remove(library, entry))
        assertTrue(BimTypeLibrary.items(library).isEmpty())
        assertTrue(library.materials().isEmpty())
    }

    @Test
    fun replacingAnOpeningTypeThatNoLongerFitsIsRejected() {
        val creation = BimWallEditorCommands.create(
            BimDocument.empty(), level, BimPoint2(0.0, 0.0), BimPoint2(1200.0, 0.0), thicknessMm = 100.0
        )
        var target = BimDocument.empty().run(creation.command).onFloor().run(BimCommand.PutOpeningStyle(door))
        val opening = BimOpening(
            BimOpeningId("o1"), creation.wallId, BimOpeningType.DOOR, 100.0, door.holeWidthMm,
            BimSillHeight.Defined(0.0), door.holeHeightMm, styleId = door.id
        )
        target = target.run(BimCommand.PutOpening(opening))
        val wide = BimDocument.empty().run(BimCommand.PutOpeningStyle(door.copy(widthMm = 2000.0)))
        assertThrows(BimModelException::class.java) {
            target.receive(wide, BimLibraryKind.OPENING, BimLibraryResolution.REPLACE)
        }
    }
}
