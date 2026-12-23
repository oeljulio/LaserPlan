package com.personal.laserplan.bim.session

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWallEditorCommands
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Verifica escritor serializado, historial y persistencia de la sesión. */
class BimDocumentSessionTest {
    @Test
    fun dispatchUndoRedoAndFifoSavePreserveLatestRevision() {
        val directory = Files.createTempDirectory("laserplan-session")
        val session = BimDocumentSession.open(directory)
        val level = session.document.levels().single()
        val creation = BimWallEditorCommands.create(
            session.document, level.id, BimPoint2(0.0, 0.0), BimPoint2(2500.0, 0.0)
        )
        val created = session.dispatch(creation.command).document
        assertEquals(1, created.walls().size)

        val undone = session.undo()!!.document
        assertEquals(0, undone.walls().size)
        val redone = session.redo()!!.document
        assertEquals(1, redone.walls().size)

        val latch = CountDownLatch(2)
        session.saveAsync(created) { _, _ -> latch.countDown() }
        session.saveAsync(redone) { _, _ -> latch.countDown() }
        assertEquals(true, latch.await(10, TimeUnit.SECONDS))
        val loaded = BimNativeFileStore.load(directory).document
        assertEquals(redone.revision, loaded.revision)
        assertEquals(1, loaded.walls().size)
        session.close()
    }

    @Test
    fun damagedStoreBlocksCommandsAndPreservesFiles() {
        val directory = Files.createTempDirectory("laserplan-session-damaged")
        Files.writeString(directory.resolve("model.bim"), "broken-main")
        Files.writeString(directory.resolve("model.bim.bak"), "broken-backup")
        val session = BimDocumentSession.open(directory)
        assertNotNull(session.storageError)
        val before = Files.readString(directory.resolve("model.bim"))
        val level = session.document.levels().single()
        val node = BimNode(BimNodeId.generate(), level.id, BimPoint2(0.0, 0.0))
        try {
            session.dispatch(BimCommand.PutNode(node))
            throw AssertionError("La sesión dañada no debe aceptar comandos.")
        } catch (_: IllegalArgumentException) {
            // Rechazo esperado: la única evidencia dañada permanece intacta.
        }
        assertEquals(before, Files.readString(directory.resolve("model.bim")))
        session.close()
    }
}
