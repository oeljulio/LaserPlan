package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Zapatas a mano, cota de cimentación, riostras declaradas y vigas inclinadas. */
class BimFoundationDetailTest {
    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    private val material = BimMaterialId("hormigon-armado")

    private fun column(id: String, level: BimLevelId, x: Double, y: Double) = BimColumn(
        BimBuildingId(id), id.uppercase(), level, BimPoint2(x, y), false, 250.0, 250.0, 0.0, 2900.0, material
    )

    private fun house(foundation: BimFoundation): BimDocument {
        var document = run(BimDocument.empty(), BimCommand.PutMaterial(BimSlabCatalog.material(material)!!))
        val level = document.levels().single()
        document = run(document, BimCommand.PutElement(column("a", level.id, 0.0, 0.0)))
        document = run(document, BimCommand.PutElement(column("b", level.id, 1500.0, 0.0)))
        document = run(document, BimCommand.PutElement(column("c", level.id, 6000.0, 0.0)))
        return run(document, BimCommand.PutLevel(level.copy(foundation = foundation)))
    }

    private val detailed = BimFoundation(
        footingTopMm = 1200.0,
        automaticBeams = false,
        pads = listOf(
            BimPad("Z1-2", listOf(BimBuildingId("a"), BimBuildingId("b")), 2000.0, 1200.0, 500.0, offsetXMm = 750.0)
        ),
        ties = listOf(BimTieBeam("VC1", BimBuildingId("b"), BimBuildingId("c"), 400.0, 500.0))
    )

    private fun volumeM3(solid: BimFoundationSolid): Double = solid.rings.mapIndexed { index, ring ->
        val area = kotlin.math.abs(ring.indices.sumOf {
            val p = ring[it]
            val q = ring[(it + 1) % ring.size]
            p.xMm * q.yMm - q.xMm * p.yMm
        }) / 2.0
        if (index == 0) area else -area
    }.sum() * (solid.topMm - solid.bottomMm) / 1e9

    @Test
    fun aCombinedPadHoldsTwoColumnsAtItsLevelAndOnlyDeclaredTiesExist() {
        val document = house(detailed)
        val level = document.levels().single()
        val solids = BimFoundationGeometry.solids(document, level)
        val footings = solids.filter { it.part == BimFoundationPart.FOOTING }
        // La combinada de a y b, y la automática de c.
        assertEquals(2, footings.size)
        val pad = footings.single { it.columnId == BimBuildingId("a") }
        assertEquals(2000.0 * 1200.0 * 500.0 / 1e9, volumeM3(pad), 1e-6)
        assertEquals(level.elevationMm - 1200.0, pad.topMm, 1e-6)
        assertEquals(level.elevationMm - 1700.0, pad.bottomMm, 1e-6)
        assertEquals(-250.0, pad.rings.first().minOf { it.xMm }, 1e-6)
        assertEquals(1750.0, pad.rings.first().maxOf { it.xMm }, 1e-6)
        val beams = solids.filter { it.part == BimFoundationPart.BEAM }
        assertEquals(listOf("VC1"), beams.map { it.tie }.distinct())
        assertTrue(beams.all { it.topMm == level.elevationMm - 1200.0 })
        BimStoreys.columns(document).forEach { assertEquals(level.elevationMm - 1200.0, it.base, 1e-6) }
    }

    @Test
    fun theDetailIsSavedAndPlainFoundationsKeepTheirOldVersion() {
        val encoded = BimNativeCodec.encode(house(detailed))
        assertEquals(28, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(detailed, BimNativeCodec.decode(encoded).levels().single().foundation)
        assertTrue(BimNativeCodec.schemaVersionOf(BimNativeCodec.encode(house(BimFoundation()))) < 28)
    }

    @Test
    fun deletingColumnsNeverMovesAPad() {
        assertEquals(
            listOf(BimBuildingId("a")),
            detailed.without(setOf(BimBuildingId("b"))).pads.single().columns
        )
        assertTrue(detailed.without(setOf(BimBuildingId("b"))).ties.isEmpty())
        assertTrue(detailed.without(setOf(BimBuildingId("a"))).pads.isEmpty())
    }

    @Test
    fun aColumnCannotRestOnTwoPads() {
        val pad = detailed.pads.single()
        assertThrows(IllegalArgumentException::class.java) {
            detailed.copy(pads = listOf(pad, pad.copy(name = "otra")))
        }
    }

    @Test
    fun anInclinedBeamGoesFromOneHeightToTheOtherAndIsSaved() {
        var document = house(BimFoundation())
        val level = document.levels().single()
        val beam = BimBeam(
            BimBuildingId("v"), "V1", level.id, BimPoint2(0.0, 0.0), BimPoint2(6000.0, 0.0), 300.0, 250.0,
            material, startTopMm = 2750.0, endTopMm = 4000.0
        )
        document = run(document, BimCommand.PutElement(beam))
        val mesh = BimSceneBuilder.build(document).meshes.single { it.elementId == "v" }
        // Las cotas son las de los ejes de los pilares; la viga sigue su pendiente
        // medio ancho más, hasta las caras con las que cierra cada esquina.
        val past = 150.0 * (4000.0 - 2750.0) / 6000.0
        assertEquals(level.elevationMm + 4000.0 + past, mesh.triangles.maxOf { it.zMm }, 1e-6)
        assertEquals(level.elevationMm + 2750.0 - past - 250.0, mesh.triangles.minOf { it.zMm }, 1e-6)
        val decoded = BimNativeCodec.decode(BimNativeCodec.encode(document))
        val saved = decoded.element(BimBuildingId("v")) as BimBeam
        assertEquals(2750.0, saved.startTopMm!!, 0.0)
        assertEquals(4000.0, saved.endTopMm!!, 0.0)
        assertNull(beam.copy(startTopMm = null, endTopMm = null).startTopMm)
    }
}
