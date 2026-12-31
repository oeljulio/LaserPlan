package com.personal.laserplan.bim.project

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLibraryResolution
import com.personal.laserplan.geometry.bim.BimTypeLibrary
import com.personal.laserplan.geometry.bim.BimWallFunction
import com.personal.laserplan.geometry.bim.BimWallType
import com.personal.laserplan.geometry.bim.BimWallTypeId
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BimLibraryTest {
    @get:Rule val folder = TemporaryFolder()

    private val type = BimWallType(BimWallTypeId("t1"), "Tabique", BimWallFunction.PARTITION, 100.0)

    private fun document(value: BimWallType) =
        BimCommandProcessor.execute(BimDocument.empty(), BimCommand.PutWallType(value)).document

    @Test
    fun keepsItsContentAndTravelsAsAFile() {
        val directory = folder.newFolder("a").toPath()
        val library = BimLibrary(directory)
        val source = document(type)
        library.add(source, BimTypeLibrary.items(source).single())
        assertEquals(type, BimLibrary(directory).document.wallType(type.id))

        val copy = ByteArrayOutputStream()
        library.export(copy)
        val other = BimLibrary(folder.newFolder("b").toPath())
        other.merge(other.read(ByteArrayInputStream(copy.toByteArray())))
        assertEquals(type, other.document.wallType(type.id))
    }

    @Test
    fun aConflictChangesNothingUntilItIsResolved() {
        val library = BimLibrary(folder.newFolder("c").toPath())
        library.merge(document(type))
        val thicker = document(type.copy(thicknessMm = 120.0))

        assertTrue(library.merge(thicker) is BimLibraryOutcome.Conflict)
        assertEquals(100.0, library.document.wallType(type.id)!!.thicknessMm, 0.0)

        library.merge(thicker, BimLibraryResolution.REPLACE)
        assertEquals(120.0, library.document.wallType(type.id)!!.thicknessMm, 0.0)
    }
}
