package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Muro entero formado por tramos: identidad, edición, formato y prioridad. */
class BimWallRunsTest {
    private val empty = BimDocument.empty()
    private val level = empty.levels().single().id

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    private fun BimDocument.draw(from: BimPoint2, to: BimPoint2): Pair<BimDocument, BimWallId> {
        fun end(point: BimPoint2): BimWallEnd =
            BimWallConnection.detect(this, level, point, 1.0)?.let { BimWallEnd.Connected(it) }
                ?: BimWallEnd.Free(point)
        val creation = BimWallConnection.create(this, level, end(from), end(to), 100.0, 2_800.0)
        return run(creation.command).onFloor() to creation.wallId
    }

    /** Muro de 4000 con un muro perpendicular en su centro. */
    private fun tee(): Triple<BimDocument, BimWallId, BimWallId> {
        val (base, host) = empty.draw(BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0))
        val (document, stem) = base.draw(BimPoint2(2_000.0, 0.0), BimPoint2(2_000.0, 1_000.0))
        return Triple(document, host, stem)
    }

    private fun BimDocument.areaOf(id: BimWallId): Double {
        val outcome = BimPlanProjector.project(this, level) as BimProjectionOutcome.Success
        return outcome.projection.wallRegions.filter { id in it.contributingWallIds }.sumOf { it.areaMm2 }
    }

    @Test
    fun unMuroDivididoSigueSiendoUnoYSeEditaEntero() {
        val (document, host, stem) = tee()
        val run = BimWallRuns.of(document, host)
        assertEquals(2, run.wallIds.size)
        assertEquals(4_000.0, run.lengthMm)
        assertEquals(listOf(stem), BimWallRuns.of(document, stem).wallIds)

        val edited = document.run(
            BimWallEditorCommands.updateProperties(document, run.wallIds.last(), 5_000.0, 200.0, 2_500.0)
        )
        val after = BimWallRuns.of(edited, host)
        assertEquals(5_000.0, after.lengthMm)
        assertTrue(after.wallIds.all { edited.wall(it)!!.thicknessMm == 200.0 })
    }

    @Test
    fun elFormatoSoloSubeAV3CuandoHayMurosDeVariosTramos() {
        val (single, _) = empty.draw(BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0))
        assertEquals(2, BimNativeCodec.schemaVersionOf(BimNativeCodec.encode(single)))

        val (document, host, _) = tee()
        val encoded = BimNativeCodec.encode(document)
        assertEquals(3, BimNativeCodec.schemaVersionOf(encoded))
        val decoded = BimNativeCodec.decode(encoded)
        assertEquals(document.walls().toSet(), decoded.walls().toSet())
        assertEquals(2, BimWallRuns.of(decoded, host).wallIds.size)
    }

    @Test
    fun alPasarAV3SeConservaElArchivoV2() {
        val directory = createTempDirectory("runs")
        try {
            val (single, _) = empty.draw(BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0))
            BimNativeFileStore.save(directory, single)
            val original = directory.resolve(BimNativeFileStore.MAIN_FILE_NAME).readText()
            val (document, _, _) = tee()
            BimNativeFileStore.save(directory, document)
            BimNativeFileStore.save(directory, document)
            assertEquals(original, directory.resolve(BimNativeFileStore.PRE_RUNS_FILE_NAME).readText())
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun unirTramosAlineadosSoloCambiaLaIdentidad() {
        val (document, host, stem) = tee()
        // Simula un plano anterior: cada tramo era un muro independiente.
        val old = document.run(BimCommand.Batch(document.walls().map { BimCommand.PutWall(it.copy(runId = it.id.value)) }))
        assertEquals(1, BimWallRuns.of(old, host).wallIds.size)

        val command = assertNotNull(BimWallRuns.mergeAlignedCommand(old, level))
        val merged = old.run(command)
        assertEquals(2, BimWallRuns.of(merged, host).wallIds.size)
        assertEquals(1, BimWallRuns.of(merged, stem).wallIds.size)
        assertEquals(old.nodes().toSet(), merged.nodes().toSet())
        assertNull(BimWallRuns.mergeAlignedCommand(merged, level))
    }

    @Test
    fun enUnaEsquinaElMuroElegidoLlegaHastaLaCaraExterior() {
        val (first, a) = empty.draw(BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0))
        val (document, b) = first.draw(BimPoint2(1_000.0, 0.0), BimPoint2(1_000.0, 1_000.0))
        assertEquals(100_000.0, document.areaOf(a), 1e-4)

        val chosen = document.run(BimWallRuns.toggleDominanceCommand(document, a))
        assertTrue(BimWallRuns.dominates(chosen, a))
        assertEquals(105_000.0, chosen.areaOf(a), 1e-4)
        assertEquals(95_000.0, chosen.areaOf(b), 1e-4)

        val cleared = chosen.run(BimWallRuns.toggleDominanceCommand(chosen, a))
        assertEquals(100_000.0, cleared.areaOf(a), 1e-4)
    }

    @Test
    fun enUnCruceMandaElMuroEnteroYPuedeCambiarse() {
        val (base, host) = empty.draw(BimPoint2(-1_000.0, 0.0), BimPoint2(1_000.0, 0.0))
        val (up, v1) = base.draw(BimPoint2(0.0, 0.0), BimPoint2(0.0, 1_000.0))
        val (cross, v2) = up.draw(BimPoint2(0.0, 0.0), BimPoint2(0.0, -1_000.0))
        // El muro horizontal ya era entero: sus dos tramos llegan al nodo.
        assertEquals(100_000.0, cross.areaOf(host), 1e-4)

        // Unir tramos no puede cruzar el muro horizontal, que ya pasa entero.
        assertNull(BimWallRuns.mergeAlignedCommand(cross, level))
        // Al elegir el vertical pasa a ser entero y el horizontal queda partido.
        val chosen = cross.run(BimWallRuns.toggleDominanceCommand(cross, v1))
        assertEquals(2, BimWallRuns.of(chosen, v1).wallIds.size)
        assertEquals(1, BimWallRuns.of(chosen, host).wallIds.size)
        assertEquals(100_000.0, chosen.areaOf(v1), 1e-4)
        assertEquals(100_000.0, chosen.areaOf(v2), 1e-4)
        assertEquals(95_000.0, chosen.areaOf(host), 1e-4)
    }

    @Test
    fun unMuroDibujadoATravesDeOtroQuedaEnDosMurosIndependientes() {
        val (base, host) = empty.draw(BimPoint2(-1_000.0, 0.0), BimPoint2(1_000.0, 0.0))
        val (document, first) = base.draw(BimPoint2(-200.0, -1_000.0), BimPoint2(300.0, 1_000.0))

        assertEquals(4, document.walls().size)
        assertEquals(2, BimWallRuns.of(document, host).wallIds.size)
        assertEquals(1, BimWallRuns.of(document, first).wallIds.size)
        assertEquals(3, document.walls().map { it.runId }.distinct().size)
    }
}
