package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Test

/** Vigas bajo un forjado sin tipo y muros que asoman sobre el apoyo de un faldón. */
class BimCoverFixesTest {
    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    private val ring = listOf(
        BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 4000.0), BimPoint2(0.0, 4000.0)
    )

    @Test
    fun aFlatBeamStaysInsideASlabWithoutType() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val upper = BimLevel(BimLevelId("alta"), "Alta", level.elevationMm + 3000.0)
        document = run(document, BimCommand.PutLevel(upper))
        document = run(document, BimCommand.PutSlab(BimSlab(
            BimSlabId("f"), "F", upper.id, BimPoint2(2000.0, 2000.0), 300.0, outline = ring
        )))
        document = run(document, BimCommand.PutMaterial(
            BimSlabCatalog.material(BimMaterialId("hormigon-armado"))!!
        ))
        val beam = BimBeam(
            BimBuildingId("v"), "V", level.id, BimPoint2(0.0, 2000.0), BimPoint2(4000.0, 2000.0), 300.0, 300.0,
            BimMaterialId("hormigon-armado")
        )
        document = run(document, BimCommand.PutElement(beam))
        assertEquals(upper.elevationMm, BimBeams.top(document, beam), 1e-6)
    }

    private fun highestPoint(fixed: Boolean, height: Double): Double {
        var document = BimDocument.empty()
        val level = document.levels().single()
        document = run(
            document,
            BimWallEditorCommands.create(
                document, level.id, BimPoint2(0.0, 0.0), BimPoint2(0.0, 4000.0),
                thicknessMm = 200.0, heightMm = height
            ).command
        )
        val wall = document.walls().single().copy(fixedHeight = fixed)
        document = run(document, BimCommand.PutWall(wall))
        // Faldón del 25 % que apoya a 2500 y sube a lo largo del muro.
        document = run(document, BimCommand.PutElement(BimRoof(
            BimBuildingId("c"), "C", level.id, BimPoint2(0.0, 2000.0), BimRoofForm.SHED, 25.0, 90.0, 0.0,
            2500.0, 300.0, outline = listOf(
                BimPoint2(-100.0, 0.0), BimPoint2(1000.0, 0.0), BimPoint2(1000.0, 4000.0), BimPoint2(-100.0, 4000.0)
            )
        )))
        return BimSceneBuilder.build(document).meshes
            .filter { it.elementId == wall.id.value }
            .flatMap { it.triangles }.maxOf { it.zMm } - level.elevationMm
    }

    @Test
    fun anAutomaticWallSlightlyOverTheSupportReachesTheRoof() {
        assertEquals(3500.0, highestPoint(fixed = false, height = 2530.0), 1.0)
    }

    @Test
    fun theOldTopOfARaisedWallIsNotDrawnAsAnEdge() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        document = run(
            document,
            BimWallEditorCommands.create(
                document, level.id, BimPoint2(0.0, 0.0), BimPoint2(0.0, 4000.0),
                thicknessMm = 200.0, heightMm = 2500.0
            ).command
        )
        document = run(document, BimCommand.PutWall(document.walls().single().copy(fixedHeight = false)))
        document = run(document, BimCommand.PutElement(BimRoof(
            BimBuildingId("c"), "C", level.id, BimPoint2(0.0, 2000.0), BimRoofForm.SHED, 25.0, 90.0, 0.0,
            2600.0, 300.0, outline = listOf(
                BimPoint2(-100.0, 0.0), BimPoint2(1000.0, 0.0), BimPoint2(1000.0, 4000.0), BimPoint2(-100.0, 4000.0)
            )
        )))
        val old = level.elevationMm + 2500.0
        val seams = BimSceneBuilder.build(document).edges.chunked(2).filter { (a, b) ->
            kotlin.math.abs(a.zMm - old) < 0.5 && kotlin.math.abs(b.zMm - old) < 0.5 &&
                kotlin.math.abs(a.yMm - b.yMm) > 1.0 && kotlin.math.abs(a.xMm - b.xMm) < 1.0
        }
        assertEquals(emptyList<List<BimPoint3>>(), seams)
    }

    @Test
    fun twoRaisedWallsInLineShowNoJointBetweenThem() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        document = run(
            document,
            BimWallEditorCommands.create(
                document, level.id, BimPoint2(0.0, 0.0), BimPoint2(0.0, 4000.0),
                thicknessMm = 200.0, heightMm = 2500.0
            ).command
        )
        // Dos tramos en línea que comparten nodo, como al llegar un tabique a la fachada.
        document = run(document, BimCommand.SplitWall(
            document.walls().single().id, BimPoint2(0.0, 2000.0), BimNodeId("medio"), BimWallId("segundo")
        ))
        document.walls().forEach { document = run(document, BimCommand.PutWall(it.copy(fixedHeight = false))) }
        document = run(document, BimCommand.PutElement(BimRoof(
            BimBuildingId("c"), "C", level.id, BimPoint2(0.0, 2000.0), BimRoofForm.SHED, 25.0, 90.0, 0.0,
            2600.0, 300.0, outline = listOf(
                BimPoint2(-100.0, 0.0), BimPoint2(1000.0, 0.0), BimPoint2(1000.0, 4000.0), BimPoint2(-100.0, 4000.0)
            )
        )))
        val old = level.elevationMm + 2500.0
        val joint = BimSceneBuilder.build(document).edges.chunked(2).filter { (a, b) ->
            kotlin.math.abs(a.yMm - 2000.0) < 0.5 && kotlin.math.abs(b.yMm - 2000.0) < 0.5 &&
                kotlin.math.abs(a.xMm - b.xMm) < 0.5 && minOf(a.zMm, b.zMm) > old - 0.5 &&
                kotlin.math.abs(a.zMm - b.zMm) > 1.0
        }
        assertEquals(emptyList<List<BimPoint3>>(), joint)
    }

    /** Si el faldón tiene aristas en el contorno de un pilar de [height] mm, es que tiene hueco. */
    private fun roofIsPierced(height: Double): Boolean {
        var document = BimDocument.empty()
        val level = document.levels().single()
        document = run(document, BimCommand.PutMaterial(
            BimSlabCatalog.material(BimMaterialId("hormigon-armado"))!!
        ))
        document = run(document, BimCommand.PutElement(BimColumn(
            BimBuildingId("p"), "P", level.id, BimPoint2(500.0, 3000.0), false, 250.0, 250.0, 0.0, height,
            BimMaterialId("hormigon-armado"), fixedHeight = true
        )))
        // Alero a 2500 y 25 % de subida: sobre el pilar la teja queda hacia 3560.
        document = run(document, BimCommand.PutElement(BimRoof(
            BimBuildingId("c"), "C", level.id, BimPoint2(0.0, 2000.0), BimRoofForm.SHED, 25.0, 90.0, 0.0,
            2500.0, 300.0, outline = listOf(
                BimPoint2(-100.0, 0.0), BimPoint2(1000.0, 0.0), BimPoint2(1000.0, 4000.0), BimPoint2(-100.0, 4000.0)
            )
        )))
        return BimSceneBuilder.build(document).meshes.filter { it.elementId == "c" }
            .flatMap { it.triangles }.any { kotlin.math.abs(it.xMm - 375.0) < 0.5 }
    }

    @Test
    fun aColumnEndingBelowTheTilesDoesNotPierceThePitchedRoof() {
        assertEquals(false, roofIsPierced(2900.0))
    }

    @Test
    fun aColumnRisingAboveThePitchedRoofPiercesIt() {
        assertEquals(true, roofIsPierced(4500.0))
    }

    @Test
    fun aWallWithItsOwnHeightOrWellOverTheRoofIsLeftAlone() {
        assertEquals(2530.0, highestPoint(fixed = true, height = 2530.0), 1.0)
        assertEquals(3000.0, highestPoint(fixed = false, height = 3000.0), 1.0)
    }
}
