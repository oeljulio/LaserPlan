package com.personal.laserplan.bim.session

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWallEditorCommands
import com.personal.laserplan.geometry.bim.derivation.BimDerivationKind
import com.personal.laserplan.geometry.bim.derivation.BimDerivationRequirement
import com.personal.laserplan.geometry.bim.derivation.BimDerivationScope
import com.personal.laserplan.geometry.bim.derivation.BimPublicationException
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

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
    fun savingRejectsObsoleteConflictingOrForeignSnapshots() {
        val directory = Files.createTempDirectory("laserplan-session-guard")
        val session = BimDocumentSession.open(directory)
        val initial = session.document
        val level = initial.levels().single()
        fun node(id: String) = BimCommand.PutNode(BimNode(BimNodeId(id), level.id, BimPoint2(0.0, 0.0)))
        fun save(snapshot: BimDocument): Throwable? {
            val latch = CountDownLatch(1)
            val result = AtomicReference<Throwable>()
            session.saveAsync(snapshot) { _, failure ->
                result.set(failure)
                latch.countDown()
            }
            assertEquals(true, latch.await(10, TimeUnit.SECONDS))
            return result.get()
        }
        val first = session.dispatch(node("a")).document
        val second = session.dispatch(node("b")).document
        assertNull(save(second))
        val main = directory.resolve("model.bim")
        val saved = Files.readAllBytes(main)

        assertNotNull(save(first))
        // Misma revisión con otro contenido: otra rama desde el mismo origen.
        val branch = BimCommandProcessor.execute(first, node("c")).document
        assertEquals(second.revision, branch.revision)
        assertNotNull(save(branch))
        assertNotNull(save(BimCommandProcessor.execute(BimDocument.empty(), node("a")).document))
        assertTrue(saved.contentEquals(Files.readAllBytes(main)))

        // Reintentar el mismo contenido es idempotente.
        assertNull(save(second))
        session.close()
    }

    @Test
    fun requiredDerivationRejectionKeepsSessionUnchanged() {
        val session = BimDocumentSession.open(Files.createTempDirectory("laserplan-session-required"))
        val level = session.document.levels().single().id
        fun wall(y: Double) = BimWallEditorCommands.create(
            session.document, level, BimPoint2(0.0, y), BimPoint2(2500.0, y)
        ).command
        session.dispatch(wall(0.0))
        val before = session.published
        val valid = listOf(
            BimDerivationRequirement(BimDerivationKind.WALL_BANDS, BimDerivationScope.Document)
        )
        assertThrows(BimPublicationException.Rejected::class.java) {
            session.dispatch(wall(50.0), required = valid)
        }
        assertSame(before, session.published)
        assertThrows(BimPublicationException.Conflict::class.java) {
            session.dispatch(wall(900.0), expectedRevision = 0L)
        }
        session.dispatch(wall(900.0), required = valid)
        assertEquals(2, session.document.walls().size)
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
