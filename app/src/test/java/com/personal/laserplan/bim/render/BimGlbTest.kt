package com.personal.laserplan.bim.render

import com.personal.laserplan.geometry.bim.BimMesh
import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimScene
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BimGlbTest {
    private val low = BimPoint3(0.0, 0.0, 0.0)
    private val high = BimPoint3(2000.0, 2000.0, 2000.0)
    private val scene = BimScene(
        listOf(BimMesh("w", BimMeshKind.WALL, listOf(low, BimPoint3(2000.0, 0.0, 0.0), high))),
        listOf(low, high), low, high
    )

    /** La cámara del dibujo debe poner cada punto donde lo calcula la del toque. */
    @Test
    fun theDrawingCameraShowsWhatTouchingComputes() {
        val from = BimPoint3(5000.0, -3000.0, 0.0)
        val to = BimPoint3(11000.0, 1000.0, 2500.0)
        val house = BimScene(emptyList(), emptyList(), from, to)
        val centre = BimGlb.centre(house)
        fun minus(a: DoubleArray, b: DoubleArray) = DoubleArray(3) { a[it] - b[it] }
        fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
            a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]
        )
        fun unit(a: DoubleArray) = sqrt(dot(a, a)).let { length -> DoubleArray(3) { a[it] / length } }
        val t = tan(Math.toRadians(45.0) / 2.0)
        for (yaw in listOf(-90.0, -60.0, 0.0, 45.0, 160.0)) for (pitch in listOf(-30.0, 0.0, 35.0, 90.0)) {
            for (parallel in listOf(false, true)) {
                val camera = BimOrbitCamera(yawDegrees = yaw, pitchDegrees = pitch, parallel = parallel)
                    .fit(house, 0.5).pan(80.0, -40.0, 2000.0)
                val pose = BimGlb.pose(camera, house)
                val forward = unit(minus(pose.target, pose.eye))
                val right = unit(cross(forward, pose.up))
                val up = cross(right, forward)
                for (corner in listOf(from, to, BimPoint3(5000.0, 1000.0, 2500.0))) {
                    val relative = minus(BimGlb.point(centre, corner), pose.eye)
                    val depth = if (parallel) camera.distanceMm / 1000.0 else dot(relative, forward)
                    val x = (dot(relative, right) / depth / (t * 0.5) + 1.0) * 500.0
                    val y = (1.0 - dot(relative, up) / depth / t) * 1000.0
                    val expected = camera.project(corner, 1000.0, 2000.0)!!
                    assertEquals(expected.first, x, 1e-6)
                    assertEquals(expected.second, y, 1e-6)
                }
            }
        }
    }

    @Test
    fun writesAWellFormedBinaryGltfAndNothingForAnEmptyScene() {
        val bytes = BimGlb.write(scene, emptySet())!!
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x46546C67, data.getInt(0))
        assertEquals(bytes.size, data.getInt(8))
        val length = data.getInt(12)
        assertEquals(0, length % 4)
        val json = String(bytes, 20, length, Charsets.UTF_8)
        assertTrue(json.contains("KHR_materials_unlit"))
        // Tres vértices de muro y dos de arista: 32 bytes cada uno.
        assertEquals(5 * 32, data.getInt(20 + length))
        assertNull(BimGlb.write(BimScene(emptyList(), emptyList(), low, low), emptySet()))
    }
}
