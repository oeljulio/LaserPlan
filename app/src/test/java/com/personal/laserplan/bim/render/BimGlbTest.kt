package com.personal.laserplan.bim.render

import com.personal.laserplan.geometry.bim.BimMesh
import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimScene
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
