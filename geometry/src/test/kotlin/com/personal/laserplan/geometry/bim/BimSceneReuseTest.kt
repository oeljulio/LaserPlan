package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.test.Test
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
}
