package com.personal.laserplan.project

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class ProjectWriteGuardTest {

    @Test
    fun puertaValidaEjecutaCommitYDejaDeSerActualTrasInvalidar() {
        val guard = ProjectWriteGuard()
        val initial = guard.current()
        val gate = guard.gate(initial)
        assertTrue(gate.isCurrent())
        val executed = AtomicBoolean(false)
        assertTrue(gate.commit { executed.set(true) })
        assertTrue(executed.get())
        assertEquals(initial + 1L, guard.invalidate())
        assertFalse(gate.isCurrent())
        val afterInvalidate = AtomicBoolean(false)
        assertFalse(gate.commit { afterInvalidate.set(true) })
        assertFalse(afterInvalidate.get())
    }

    @Test
    fun invalidacionNoSeCuelaEntreComprobacionYAccionDeCommit() {
        val guard = ProjectWriteGuard()
        val gate = guard.gate(guard.current())
        val commitStarted = CountDownLatch(1)
        val releaseCommit = CountDownLatch(1)
        val actionRan = AtomicBoolean(false)
        val commitResult = AtomicBoolean(false)
        val committer = Thread {
            commitResult.set(
                gate.commit {
                    commitStarted.countDown()
                    check(releaseCommit.await(5, TimeUnit.SECONDS))
                    actionRan.set(true)
                }
            )
        }
        committer.start()
        assertTrue(commitStarted.await(5, TimeUnit.SECONDS))

        val invalidated = CountDownLatch(1)
        val invalidator = Thread {
            guard.invalidate()
            invalidated.countDown()
        }
        invalidator.start()
        // Mientras el commit está en curso, invalidate espera a que termine.
        assertFalse(invalidated.await(100, TimeUnit.MILLISECONDS))
        releaseCommit.countDown()
        committer.join(2_000)
        invalidator.join(2_000)
        assertTrue(commitResult.get())
        assertTrue(actionRan.get())
        assertTrue(invalidated.await(1, TimeUnit.SECONDS))
        // La siguiente puerta captura la nueva generación y vuelve a ser válida.
        val nextGate = guard.gate(guard.current())
        assertTrue(nextGate.isCurrent())
        assertFalse(gate.isCurrent())
    }
}
