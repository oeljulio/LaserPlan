package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Meseta de arranque: geometría y formato. */
class BimStairLandingTest {
    private fun document(landing: Double): BimDocument {
        val empty = BimDocument.empty()
        val stair = BimStair(
            BimBuildingId("e"), "E", empty.levels().single().id, BimPoint2(0.0, 0.0), BimStairShape.STRAIGHT,
            0.0, 830.0, 2980.0, 16, 280.0, startLandingMm = landing
        )
        return BimCommandProcessor.execute(empty, BimCommand.PutElement(stair)).document
    }

    @Test
    fun theStartLandingLengthensOnlyTheFirstStep() {
        val stair = document(830.0).elements().filterIsInstance<BimStair>().single()
        val steps = BimBuildingGeometry.steps(stair)
        assertEquals(15, steps.size)
        assertEquals(830.0, steps.first().ring.maxOf { it.xMm }, 1e-6)
        assertEquals(830.0 + 14 * 280.0, steps.last().ring.maxOf { it.xMm }, 1e-6)
    }

    @Test
    fun theLandingIsSavedAndOlderPlansKeepTheirVersion() {
        val encoded = BimNativeCodec.encode(document(830.0))
        assertEquals(29, BimNativeCodec.schemaVersionOf(encoded))
        val read = BimNativeCodec.decode(encoded).elements().filterIsInstance<BimStair>().single()
        assertEquals(830.0, read.startLandingMm, 0.0)
        val plain = BimNativeCodec.encode(document(0.0))
        assertTrue(BimNativeCodec.schemaVersionOf(plain) < 29)
        assertEquals(0.0, BimNativeCodec.decode(plain).elements().filterIsInstance<BimStair>().single().startLandingMm, 0.0)
    }
}
