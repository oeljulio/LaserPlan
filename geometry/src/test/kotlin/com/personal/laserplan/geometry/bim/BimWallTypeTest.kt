package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class BimWallTypeTest {
    private val level = BimLevelId("level-0")
    private val type = BimWallType(BimWallTypeId("t1"), "Tabique", BimWallFunction.PARTITION, 100.0)

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    private fun withWall(): Pair<BimDocument, BimWallId> {
        val creation = BimWallEditorCommands.create(
            BimDocument.empty(), level, BimPoint2(0.0, 0.0), BimPoint2(3000.0, 0.0), thicknessMm = 150.0
        )
        return BimDocument.empty().run(creation.command).onFloor() to creation.wallId
    }

    @Test
    fun assigningAndEditingATypeChangesItsWalls() {
        val (document, wallId) = withWall()
        val assigned = document.run(BimWallTypeCommands.assign(document, wallId, type.id, type))
        assertEquals(100.0, assigned.wall(wallId)!!.thicknessMm, 0.0)

        val edited = assigned.run(BimWallTypeCommands.update(assigned, type.copy(thicknessMm = 120.0)))
        assertEquals(120.0, edited.wall(wallId)!!.thicknessMm, 0.0)

        val generic = edited.run(BimWallTypeCommands.assign(edited, wallId, null))
        assertNull(generic.wall(wallId)!!.typeId)
        assertEquals(120.0, generic.wall(wallId)!!.thicknessMm, 0.0)
    }

    @Test
    fun undoRestoresTypeAndThickness() {
        val (document, wallId) = withWall()
        val result = BimCommandProcessor.execute(document, BimWallTypeCommands.assign(document, wallId, type.id, type))
        val undone = BimCommandProcessor.undo(result.document, result.changeSet).document
        assertEquals(0, undone.wallTypes().size)
        assertEquals(document.wall(wallId), undone.wall(wallId))
    }

    @Test
    fun rejectsUsedTypeRemovalFreeThicknessAndRepeatedNames() {
        val (document, wallId) = withWall()
        val assigned = document.run(BimWallTypeCommands.assign(document, wallId, type.id, type))
        assertThrows(BimModelException::class.java) { assigned.run(BimCommand.RemoveWallType(type.id)) }
        assertThrows(BimModelException::class.java) {
            assigned.run(BimCommand.PutWall(assigned.wall(wallId)!!.copy(thicknessMm = 200.0)))
        }
        assertThrows(BimModelException::class.java) {
            assigned.run(BimCommand.PutWallType(type.copy(id = BimWallTypeId("t2"), name = " tabique ")))
        }
        assertEquals("Tabique 2", BimWallTypeCommands.freeName(assigned, "Tabique"))
    }

    @Test
    fun typesAreStoredInVersionFourAndPlansWithoutTypesKeepTheirVersion() {
        val (document, wallId) = withWall()
        assertEquals(2, BimNativeCodec.schemaVersionOf(BimNativeCodec.encode(document)))

        val assigned = document.run(BimWallTypeCommands.assign(document, wallId, type.id, type))
        val encoded = BimNativeCodec.encode(assigned)
        assertEquals(4, BimNativeCodec.schemaVersionOf(encoded))
        val decoded = BimNativeCodec.decode(encoded)
        assertEquals(assigned.wallTypes(), decoded.wallTypes())
        assertEquals(assigned.walls(), decoded.walls())
    }
}
