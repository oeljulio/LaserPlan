package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Desvío lateral de vigas: contorno, remate sobre pilar y formato. */
class BimBeamOffsetTest {
    private fun document(offset: Double): BimDocument {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val material = BimMaterialId("hormigon-armado")
        fun run(command: BimCommand) {
            document = BimCommandProcessor.execute(document, command).document
        }
        run(BimCommand.PutMaterial(BimSlabCatalog.material(material)!!))
        run(BimCommand.PutElement(BimColumn(
            BimBuildingId("p"), "P", level.id, BimPoint2(0.0, 0.0), false, 250.0, 250.0, 0.0, 2500.0, material
        )))
        run(BimCommand.PutElement(BimBeam(
            BimBuildingId("v"), "V", level.id, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0),
            400.0, 300.0, material, offsetMm = offset
        )))
        return document
    }

    @Test
    fun theOffsetMovesTheVolumeAndTheEndStopsAtTheColumnFace() {
        val document = document(75.0)
        val beam = document.elements().filterIsInstance<BimBeam>().single()
        val ring = BimBeams.footprint(document, beam)
        assertEquals(-125.0, ring.minOf { it.xMm }, 1e-6)
        assertEquals(-125.0, ring.minOf { it.yMm }, 1e-6)
        assertEquals(275.0, ring.maxOf { it.yMm }, 1e-6)
    }

    @Test
    fun theOffsetIsSavedAndOlderPlansKeepTheirVersion() {
        val encoded = BimNativeCodec.encode(document(75.0))
        assertEquals(30, BimNativeCodec.schemaVersionOf(encoded))
        val read = BimNativeCodec.decode(encoded).elements().filterIsInstance<BimBeam>().single()
        assertEquals(75.0, read.offsetMm, 0.0)
        assertTrue(BimNativeCodec.schemaVersionOf(BimNativeCodec.encode(document(0.0))) < 30)
    }
}
