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
        // El dintel ocupa parte del muro sobre la ventana.
        val lintels = scene.meshes.filter { it.kind == BimMeshKind.LINTEL }
        assertEquals(1600.0 * 200.0 * 200.0, lintels.sumOf(::volume), 1.0)
        assertEquals(expected, (walls + lintels).sumOf(::volume), 1.0)
        val glass = scene.meshes.single { it.kind == BimMeshKind.WINDOW }
        assertEquals(1200.0 * 1200.0 * BimSceneBuilder.GLASS_MM, volume(glass), 1.0)
        assertTrue(scene.edges.size % 2 == 0 && scene.edges.isNotEmpty())
        assertEquals(2600.0, scene.maximum.zMm, 1e-6)
    }

    @Test
    fun turningAndZoomingKeepTheTouchedPointStillAndPickingForgivesTheFinger() {
        val scene = BimSceneBuilder.build(model())
        val camera = BimOrbitCamera(BimPoint3(2000.0, 0.0, 500.0), -90.0, 10.0, 6000.0)
        val hit = camera.hit(scene, 400.0, 1100.0, 1000.0, 2000.0)!!
        val turned = camera.orbitAround(hit.point, 35.0, 20.0)
        val after = turned.project(hit.point, 1000.0, 2000.0)!!
        assertEquals(400.0, after.first, 1e-6)
        assertEquals(1100.0, after.second, 1e-6)
        val zoomed = camera.zoomAt(1.5, 400.0, 1100.0, 1000.0, 2000.0)
        assertEquals(4000.0, zoomed.distanceMm, 1e-6)
        // Punto del plano del objetivo que está bajo el dedo.
        val perPixel = 2.0 * 6000.0 * kotlin.math.tan(Math.toRadians(22.5)) / 2000.0
        val pitch = Math.toRadians(10.0)
        val under = BimPoint3(
            2000.0 - 100.0 * perPixel, 100.0 * perPixel * kotlin.math.sin(-pitch),
            500.0 - 100.0 * perPixel * kotlin.math.cos(pitch)
        )
        val still = zoomed.project(under, 1000.0, 2000.0)!!
        assertEquals(400.0, still.first, 1e-6)
        assertEquals(1100.0, still.second, 1e-6)
        // Justo por encima del muro, pero dentro del margen del dedo.
        val top = camera.project(BimPoint3(500.0, -100.0, 2600.0), 1000.0, 2000.0)!!
        assertEquals(null, camera.pick(scene, top.first, top.second - 30.0, 1000.0, 2000.0))
        assertTrue(camera.pickNear(scene, top.first, top.second - 30.0, 1000.0, 2000.0, 60.0) != null)
    }

    @Test
    fun onlyAFingerOnTheSelectionCountsAsTouchingIt() {
        val document = model()
        val scene = BimSceneBuilder.build(document)
        val wall = document.walls().first { wall ->
            document.openings().any { it.hostWallId == wall.id }
        }.id.value
        val camera = BimOrbitCamera(BimPoint3(2000.0, 0.0, 1300.0), -90.0, 10.0, 9000.0)
        val on = camera.project(BimPoint3(500.0, -100.0, 1300.0), 1000.0, 2000.0)!!
        assertTrue(camera.touches(scene, setOf(wall), on.first, on.second, 1000.0, 2000.0, 40.0))
        assertTrue(!camera.touches(scene, emptySet(), on.first, on.second, 1000.0, 2000.0, 40.0))
        assertTrue(!camera.touches(scene, setOf(wall), 5.0, 5.0, 1000.0, 2000.0, 40.0))
    }

    @Test
    fun theViewCubeGivesPlanElevationsAndIsometrics() {
        val top = BimViewCube.of(0, 0, 1)!!
        assertEquals(-90.0, top.yawDegrees, 1e-9)
        assertEquals(90.0, top.pitchDegrees, 1e-9)
        assertEquals(35.264, BimViewCube.of(1, -1, 1)!!.pitchDegrees, 1e-3)
        val front = BimOrbitCamera(yawDegrees = -90.0, pitchDegrees = 0.0)
        assertEquals(BimViewCube.of(0, -1, 0), BimViewCube.hit(front, 0.0, 0.0))
        assertEquals(BimViewCube.of(1, -1, 1), BimViewCube.hit(front, 0.9, 0.9))
        assertEquals(null, BimViewCube.hit(front, 1.5, 0.0))
    }

    @Test
    fun parallelViewPicksWhatItShowsEvenFromAbove() {
        val document = model()
        val scene = BimSceneBuilder.build(document)
        val camera = BimOrbitCamera(yawDegrees = -90.0, pitchDegrees = 90.0, parallel = true)
            .fit(scene, 0.5)
        document.walls().forEach { wall ->
            val a = document.node(wall.startNodeId)!!.position
            val b = document.node(wall.endNodeId)!!.position
            val middle = BimPoint3((a.xMm + b.xMm) / 2 + 1.0, (a.yMm + b.yMm) / 2 + 1.0, 2600.0)
            val at = camera.project(middle, 1000.0, 2000.0)!!
            assertEquals(wall.id.value, camera.pick(scene, at.first, at.second, 1000.0, 2000.0))
        }
    }

    @Test
    fun aPassageIsChosenByTouchingItsHole() {
        val base = model()
        val window = base.openings().single()
        val passage = window.copy(type = BimOpeningType.PASSAGE, sillHeightMm = BimSillHeight.Defined(0.0))
        val document = BimCommandProcessor.execute(base, BimCommand.PutOpening(passage)).document
        val scene = BimSceneBuilder.build(document)
        val camera = BimOrbitCamera(BimPoint3(1600.0, 0.0, 600.0), -90.0, 0.0, 6000.0)
        assertEquals(passage.id.value, camera.pick(scene, 500.0, 1000.0, 1000.0, 2000.0))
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
