package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Borrado y desplazamiento de muros enteros. */
class BimWallArrangeTest {
    private val empty = BimDocument.empty()
    private val level = empty.levels().single().id

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    private fun BimDocument.draw(from: BimPoint2, to: BimPoint2): Pair<BimDocument, BimWallId> {
        fun end(point: BimPoint2): BimWallEnd =
            BimWallConnection.detect(this, level, point, 1.0)?.let { BimWallEnd.Connected(it) }
                ?: BimWallEnd.Free(point)
        val creation = BimWallConnection.create(this, level, end(from), end(to), 100.0, 2_800.0)
        return run(creation.command) to creation.wallId
    }

    private fun tee(): Triple<BimDocument, BimWallId, BimWallId> {
        val (base, host) = empty.draw(BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0))
        val (document, stem) = base.draw(BimPoint2(2_000.0, 0.0), BimPoint2(2_000.0, 1_000.0))
        return Triple(document, host, stem)
    }

    @Test
    fun borrarQuitaElMuroEnteroYSusNodosSueltos() {
        val (document, host, stem) = tee()
        val after = document.run(BimWallEditorCommands.delete(document, host))
        assertEquals(listOf(stem), after.walls().map { it.id })
        assertEquals(2, after.nodes().size)
    }

    @Test
    fun moverEnPerpendicularEstiraLosMurosUnidos() {
        val (document, host, stem) = tee()
        val after = document.run(BimWallEditorCommands.move(document, host, 0.0, -500.0))
        assertEquals(1_500.0, BimWallRuns.of(after, stem).lengthMm)
        assertEquals(4_000.0, BimWallRuns.of(after, host).lengthMm)
    }

    @Test
    fun elPieDeUnaTeSeDeslizaPorElMuroAnfitrion() {
        val (document, host, stem) = tee()
        val after = document.run(BimWallEditorCommands.move(document, stem, 500.0, 0.0))
        assertEquals(4_000.0, BimWallRuns.of(after, host).lengthMm)
        assertTrue(after.nodes().any { it.position == BimPoint2(2_500.0, 0.0) })
    }

    @Test
    fun seRechazaLoQueDeformariaOEliminariaUnMuroUnido() {
        val (document, host, stem) = tee()
        assertFailsWith<BimModelException> { BimWallEditorCommands.move(document, host, 100.0, 0.0) }
        assertFailsWith<BimModelException> { BimWallEditorCommands.move(document, host, 0.0, 1_000.0) }
        assertFailsWith<BimModelException> { BimWallEditorCommands.move(document, stem, 2_000.0, 0.0) }
    }
}
