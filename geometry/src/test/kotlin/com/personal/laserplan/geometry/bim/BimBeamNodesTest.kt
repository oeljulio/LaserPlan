package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Test

/** Nudos de vigas con cotas propias sobre un pilar. */
class BimBeamNodesTest {
    private fun scene(withEdgeBeam: Boolean): BimScene {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val base = level.elevationMm
        fun put(element: BimBuildingElement) {
            document = BimCommandProcessor.execute(document, BimCommand.PutElement(element)).document
        }
        val material = BimMaterialId("hormigon-armado")
        document = BimCommandProcessor.execute(
            document, BimCommand.PutMaterial(BimSlabCatalog.material(material)!!)
        ).document
        val concrete = BimColumn(
            BimBuildingId("p"), "P", level.id, BimPoint2(0.0, 0.0), false, 250.0, 250.0, 0.0, 2000.0,
            material, fixedHeight = true
        )
        put(concrete)
        put(BimBeam(BimBuildingId("i"), "I", level.id, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0),
            250.0, 250.0, concrete.materialId, 2250.0, 3250.0))
        if (withEdgeBeam) put(BimBeam(BimBuildingId("z"), "Z", level.id, BimPoint2(0.0, 0.0),
            BimPoint2(0.0, 3000.0), 250.0, 300.0, concrete.materialId, 2250.0, 2250.0))
        assertEquals(0.0, base, 0.0)
        return BimSceneBuilder.build(document)
    }

    private fun points(scene: BimScene, id: String) = scene.meshes.filter { it.elementId == id }.flatMap { it.triangles }

    @Test
    fun theBeamReachesTheOuterFaceAndTheColumnFollowsItsSlope() {
        val scene = scene(false)
        assertEquals(-125.0, points(scene, "i").minOf { it.xMm }, 1e-6)
        val column = points(scene, "p")
        assertEquals(1968.75, column.filter { it.xMm < -124.0 }.maxOf { it.zMm }, 1e-6)
        assertEquals(2031.25, column.filter { it.xMm > 124.0 }.maxOf { it.zMm }, 1e-6)
    }

    @Test
    fun theDeeperEdgeBeamIsEmbeddedAndTakesTheColumnHead() {
        val scene = scene(true)
        assertEquals(1950.0, points(scene, "p").maxOf { it.zMm }, 1e-6)
    }
}
