package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimSceneTest {
    private fun model(): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val nodes = listOf(0.0 to 0.0, 4000.0 to 0.0, 4000.0 to 3000.0).map { (x, y) ->
            BimNode(BimNodeId.generate(), level, BimPoint2(x, y))
        }
        val walls = listOf(0 to 1, 1 to 2).map { (a, b) ->
            BimWall(BimWallId.generate(), nodes[a].id, nodes[b].id, level, 0.0, 200.0, 2600.0)
        }
        val window = BimOpening(
            BimOpeningId.generate(), walls[0].id, BimOpeningType.WINDOW, 1000.0, 1200.0,
            BimSillHeight.Defined(900.0), 1200.0
        )
        val commands = nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) } +
            BimCommand.PutOpening(window)
        return BimCommandProcessor.execute(empty, BimCommand.Batch(commands)).document
    }

    /** Volumen de una malla cerrada con caras hacia fuera. */
    private fun volume(mesh: BimMesh): Double = mesh.triangles.chunked(3).sumOf { (a, b, c) ->
        (a.xMm * (b.yMm * c.zMm - b.zMm * c.yMm) - a.yMm * (b.xMm * c.zMm - b.zMm * c.xMm) +
            a.zMm * (b.xMm * c.yMm - b.yMm * c.xMm)) / 6.0
    }

    @Test
    fun wallsAreMitredAndTheWindowIsCutOutOfTheSolid() {
        val document = model()
        val scene = BimSceneBuilder.build(document)
        val walls = scene.meshes.filter { it.kind == BimMeshKind.WALL }
        val expected = (4000.0 + 3000.0) * 200.0 * 2600.0 - 1200.0 * 1200.0 * 200.0
        assertEquals(expected, walls.sumOf(::volume), 1.0)
        val glass = scene.meshes.single { it.kind == BimMeshKind.WINDOW }
        assertEquals(1200.0 * 1200.0 * BimSceneBuilder.GLASS_MM, volume(glass), 1.0)
        assertTrue(scene.edges.size % 2 == 0 && scene.edges.isNotEmpty())
        assertEquals(2600.0, scene.maximum.zMm, 1e-6)
    }

    @Test
    fun theCameraPicksTheElementUnderTheFingerAndKeepsItsLimits() {
        val document = model()
        val scene = BimSceneBuilder.build(document)
        val wall = document.walls().first { document.node(it.startNodeId)!!.position.xMm == 0.0 }
        // De frente al primer muro, por debajo de la ventana.
        val camera = BimOrbitCamera(BimPoint3(2000.0, 0.0, 500.0), -90.0, 0.0, 6000.0)
        assertEquals(wall.id.value, camera.pick(scene, 500.0, 1000.0, 1000.0, 2000.0))
        val window = scene.meshes.single { it.kind == BimMeshKind.WINDOW }.elementId
        assertEquals(window, camera.copy(target = BimPoint3(1600.0, 0.0, 1500.0)).pick(scene, 500.0, 1000.0, 1000.0, 2000.0))
        assertEquals(null, camera.pick(scene, 500.0, 0.0, 1000.0, 2000.0))
        assertEquals(BimOrbitCamera.MAX_PITCH, camera.orbit(0.0, 500.0).pitchDegrees, 0.0)
        assertEquals(BimOrbitCamera.MIN_DISTANCE_MM, camera.zoom(1000.0).distanceMm, 0.0)
        assertEquals(2000.0, camera.fit(scene, 0.5).target.xMm, 200.0)
    }
}
