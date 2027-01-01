package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cotas que salen al tocar un hueco o un pilar. */
class BimCotaChainsTest {
    private val level = BimDocument.empty().levels().single().id

    private fun p(x: Int, y: Int) = BimPoint2(x.toDouble(), y.toDouble())

    /** Un muro de 4 m con una puerta de 900 a 1000 del principio. */
    private fun wall(): BimDocument {
        val empty = BimDocument.empty()
        val id = empty.levels().single().id
        val a = BimNode(BimNodeId("a"), id, p(0, 0))
        val b = BimNode(BimNodeId("b"), id, p(4000, 0))
        val document = BimCommandProcessor.execute(
            empty,
            BimCommand.Batch(
                listOf(
                    BimCommand.PutNode(a), BimCommand.PutNode(b),
                    BimCommand.PutWall(BimWall(BimWallId("m"), a.id, b.id, id, 0.0, 200.0, 2600.0))
                )
            )
        ).document
        return BimCommandProcessor.execute(
            document,
            BimCommand.PutOpening(BimOpening(
                BimOpeningId("p"), BimWallId("m"), BimOpeningType.DOOR, 1000.0, 900.0,
                BimSillHeight.Defined(0.0), 2100.0
            ))
        ).document
    }

    private fun lengths(document: BimDocument, pairs: List<Pair<BimDimensionAnchor, BimDimensionAnchor>>) =
        pairs.map { Math.round(it.first.point.distanceTo(it.second.point)) }

    @Test
    fun unHuecoSeAcotaConSuAnchuraYLoQueHayACadaLado() {
        val document = wall()
        val chain = BimCotaChains.opening(document, BimOpeningId("p"), 0, false)
        assertEquals(listOf(1000L, 900L, 2100L), lengths(document, chain))
    }

    @Test
    fun unPilarSeAcotaEnSusDosDireccionesHastaLosMurosOLosEjes() {
        val concrete = BimMaterialId("hormigon-armado")
        val document = BimCommandProcessor.execute(
            BimCommandProcessor.execute(
                wall(), BimCommand.PutMaterial(BimSlabCatalog.material(concrete)!!)
            ).document,
            BimCommand.PutElement(
                BimColumn(
                    BimBuildingId("c"), "P1", level, p(2000, 1500), false, 300.0, 300.0, 0.0, 2600.0,
                    concrete
                )
            )
        ).document
        val pairs = BimCotaChains.column(document, level, BimBuildingId("c"), BimDimensionReference.INTERIOR)
        // Solo hay un muro, paralelo a una de las dos direcciones: de su cara al centro del pilar.
        assertEquals(listOf(1400L), lengths(document, pairs))
        assertTrue(pairs.single().first.kind == BimAnchorKind.WALL_LINE)
    }

    @Test
    fun unaCotaPuestaNoSeRepite() {
        var document = wall()
        val (from, to) = BimCotaChains.opening(document, BimOpeningId("p"), 0, false).first()
        assertTrue(!BimCotaChains.exists(document, level, from, to))
        document = BimCommandProcessor.execute(
            document,
            BimCommand.PutDrafting(BimDimensionLine(BimDraftingId("d"), level, from, to, 500.0))
        ).document
        assertTrue(BimCotaChains.exists(document, level, to, from))
    }
}
