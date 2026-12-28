package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.jts.BimSectionGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimPlanViewTest {
    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    private fun area(pieces: List<BimPlanPiece>) = pieces.sumOf { piece ->
        piece.rings.sumOf { BimRoomGeometry.signedArea(it) }
    }

    private fun square(x: Double, size: Double): List<Pair<BimPoint2, BimPoint2>> {
        val ring = listOf(BimPoint2(x, 0.0), BimPoint2(x + size, 0.0), BimPoint2(x + size, size), BimPoint2(x, size))
        return ring.indices.map { ring[it] to ring[(it + 1) % 4] }
    }

    @Test
    fun sharedFacesVanishFromASection() {
        val regions = BimSectionGeometry.section(square(0.0, 1000.0) + square(1000.0, 1000.0))
        assertEquals(1, regions.size)
        assertEquals(2_000_000.0, BimRoomGeometry.signedArea(regions.single().single()), 1.0)
    }

    @Test
    fun aWindowOpensTheWallSectionOnlyAtItsHeight() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        document = run(document, BimWallEditorCommands.create(
            document, level, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), thicknessMm = 200.0, heightMm = 2600.0
        ).command)
        document = run(document, BimCommand.PutOpening(
            BimOpening(
                BimOpeningId("v"), document.walls().single().id, BimOpeningType.WINDOW, 1500.0, 1000.0,
                BimSillHeight.Defined(900.0), 1000.0
            )
        ))
        val through = BimPlanViewBuilder.of(document, level, 1200.0)
        assertEquals(2, through.walls.size)
        assertEquals(3000.0 * 200.0, area(through.walls), 100.0)
        assertTrue(through.cut.any { it.id == "v" && it.kind == BimMeshKind.WINDOW })
        val under = BimPlanViewBuilder.of(document, level, 500.0)
        assertEquals(4000.0 * 200.0, area(under.walls), 100.0)
    }

    @Test
    fun aBalconyIsSeenBelowAndABeamAboveAndBothAreCopiedProperly() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        val outline = BimFreeContour.rectangle(BimPoint2(0.0, 0.0), BimPoint2(3000.0, 1500.0), 0.0)!!
        document = run(document, BimCommand.PutSlab(
            BimSlab(BimSlabId("b"), "Balcón", level, BimPoint2(1500.0, 750.0), 250.0, outline = outline)
        ))
        document = run(document, BimCommand.PutMaterial(
            BimSlabCatalog.material(BimMaterialId("hormigon-armado"))!!
        ))
        document = run(document, BimCommand.PutElement(
            BimBeam(
                BimBuildingId("viga"), "Viga 1", level, BimPoint2(0.0, 0.0), BimPoint2(3000.0, 0.0),
                300.0, 300.0, BimMaterialId("hormigon-armado")
            )
        ))
        val view = BimPlanViewBuilder.of(document, level, 1200.0)
        assertEquals(3000.0 * 1500.0, area(view.below.filter { it.id == "b" }), 100.0)
        assertTrue(view.above.any { it.id == "viga" })
        val (upper, command) = BimBuildingCommands.addLevel(document, level, 250.0)
        val doubled = run(document, command)
        assertEquals(1, doubled.elements().filterIsInstance<BimBeam>().count { it.levelId == upper.id })
    }
}
