package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** Lo que no cambia no se vuelve a calcular. */
class BimSceneReuseTest {
    private val square = listOf(
        TestWall(0.0, 0.0, 4000.0, 0.0, 200.0), TestWall(4000.0, 0.0, 4000.0, 4000.0, 200.0),
        TestWall(4000.0, 4000.0, 0.0, 4000.0, 200.0), TestWall(0.0, 4000.0, 0.0, 0.0, 200.0)
    )

    @Test
    fun theSceneIsReadyOnlyForTheDocumentItWasBuiltFrom() {
        val document = testDocument(square)
        val scene = BimSceneBuilder.build(document)

        assertSame(scene, BimSceneBuilder.ready(document))
        // Sin cubiertas no hay nada que quitar.
        assertSame(scene, BimSceneBuilder.build(document, roofs = false))
        assertNull(BimSceneBuilder.ready(testDocument(square)))
    }

    @Test
    fun thePlanAndTheSceneShareTheJoinedWallsAndRooms() {
        val document = testDocument(square)
        val level = document.levels().single().id
        val first = (BimPlanProjector.project(document, level) as BimProjectionOutcome.Success).projection

        assertSame(BimLevelGeometry.of(document, level).regions, BimLevelGeometry.of(document, level).regions)
        assertSame(BimRoomGeometry.faces(first.wallRegions), BimRoomGeometry.faces(first.wallRegions))
    }

    /** Las uniones y los muros se calculan en varios hilos: el resultado y su orden no pueden variar. */
    @Test
    fun theSceneComputedInParallelIsAlwaysTheSame() {
        var document = testDocument(square, listOf(TestOpening(0, 800.0, 1_000.0, 900.0, 1_000.0)))
        val command = BimBuildingCommands.addLevel(document, document.levels().single().id, 250.0).second
        document = BimCommandProcessor.execute(document, command).document
        fun fromScratch(): BimScene {
            BimRoomGeometry.clearCache()
            BimLevelGeometry.clearCache()
            // Otra revisión del mismo edificio, para que no devuelva la escena guardada.
            val copy = BimCommandProcessor.execute(
                document, BimCommand.PutLevel(document.levels().first().copy(name = "Baja"))
            ).document
            return BimSceneBuilder.build(copy)
        }
        val first = fromScratch()
        repeat(5) {
            val again = fromScratch()
            assertEquals(first.meshes, again.meshes)
            assertEquals(first.edges, again.edges)
            assertEquals(first.openingVolumes, again.openingVolumes)
        }
    }
}
