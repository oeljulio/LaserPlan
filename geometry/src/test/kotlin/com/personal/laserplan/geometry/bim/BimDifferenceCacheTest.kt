package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.test.Test
import kotlin.test.assertEquals

class BimDifferenceCacheTest {
    private fun square(x: Double, y: Double, side: Double) = listOf(
        BimPoint2(x, y), BimPoint2(x + side, y), BimPoint2(x + side, y + side), BimPoint2(x, y + side)
    )

    private fun area(pieces: List<List<List<BimPoint2>>>) =
        pieces.sumOf { rings -> rings.sumOf { BimRoomGeometry.signedArea(it) } }

    @Test
    fun cutsThatAreFarAwayChangeNothingAndNearOnesStillCut() {
        val ring = square(0.0, 0.0, 1000.0)
        val far = square(5000.0, 5000.0, 300.0)
        val corner = square(900.0, 900.0, 300.0)
        assertEquals(1_000_000.0, area(BimRoomGeometry.minus(ring, listOf(far))), 0.01)
        assertEquals(990_000.0, area(BimRoomGeometry.minus(ring, listOf(far, corner))), 0.01)
        // Girado al revés sale antihorario, como cuando sí hay corte.
        assertEquals(1_000_000.0, area(BimRoomGeometry.minus(ring.reversed(), listOf(far))), 0.01)
    }

    @Test
    fun anEditedSceneMatchesOneBuiltFromScratch() {
        val walls = listOf(
            TestWall(0.0, 0.0, 4000.0, 0.0, 200.0), TestWall(4000.0, 0.0, 4000.0, 3000.0, 200.0),
            TestWall(4000.0, 3000.0, 0.0, 3000.0, 200.0), TestWall(0.0, 3000.0, 0.0, 0.0, 200.0)
        )
        var document = testDocument(walls, listOf(TestOpening(0, 1200.0, 1000.0, 900.0, 1000.0)))
        val level = document.levels().single().id
        fun run(command: BimCommand) { document = BimCommandProcessor.execute(document, command).document }
        run(BimCommand.PutLevel(document.level(level)!!.copy(foundation = BimFoundation())))
        run(BimCommand.PutMaterial(BimSlabCatalog.material(BimMaterialId("hormigon-armado"))!!))
        run(BimCommand.PutElement(BimColumn(
            BimBuildingId("p"), "Pilar 1", level, BimPoint2(0.0, 0.0), false, 300.0, 300.0, 0.0, 2600.0,
            BimMaterialId("hormigon-armado")
        )))
        BimSceneBuilder.build(document)
        val wall = document.walls().first()
        run(BimCommand.PutWall(wall.copy(heightMm = wall.heightMm - 100.0)))
        val reused = BimSceneBuilder.build(document)
        BimRoomGeometry.clearCache()
        // Otra revisión con lo mismo obliga a calcular la escena de nuevo.
        run(BimCommand.PutLevel(document.level(level)!!.copy(name = "Baja")))
        val fresh = BimSceneBuilder.build(document)
        assertEquals(fresh.meshes, reused.meshes)
        assertEquals(fresh.edges, reused.edges)
    }
}
