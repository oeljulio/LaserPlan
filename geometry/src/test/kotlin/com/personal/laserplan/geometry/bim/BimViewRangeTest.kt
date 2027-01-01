package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimSheetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** «Desde», «Corte» y «Hasta» de las plantas. */
class BimViewRangeTest {
    private val levelId = BimDocument.empty().levels().single().id

    private fun p(x: Int, y: Int) = BimPoint2(x.toDouble(), y.toDouble())

    /** Cuatro muros de 2,60 m con un tejado encima. */
    private fun room(): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val corners = listOf(p(0, 0), p(4000, 0), p(4000, 3000), p(0, 3000))
        val nodes = corners.mapIndexed { i, point -> BimNode(BimNodeId("n$i"), level, point) }
        return BimCommandProcessor.execute(
            empty,
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
                    BimCommand.PutWall(
                        BimWall(BimWallId("m$it"), nodes[it].id, nodes[(it + 1) % 4].id, level, 0.0, 200.0, 2600.0)
                    )
                } + BimCommand.PutElement(
                    BimRoof(
                        BimBuildingId("tejado"), "Tejado", level, p(2000, 1500), BimRoofForm.FLAT,
                        2.0, 0.0, 0.0, 2600.0, 300.0, outline = corners
                    )
                )
            )
        ).document
    }

    private val walls = setOf("m0", "m1", "m2", "m3")

    private fun extents(document: BimDocument) = BimViewRanges.extents(BimSceneBuilder.build(document))

    private fun hidden(document: BimDocument, kind: BimRangeKind, range: BimViewRange) =
        BimViewRanges.hidden(document, kind, levelId, range, extents(document))

    @Test
    fun laPlantaSinCambiosNoOcultaNada() {
        val document = room()
        assertEquals(emptySet<String>(), hidden(document, BimRangeKind.PLAN, BimViewRange()))
        assertEquals(emptySet<String>(), hidden(document, BimRangeKind.PLAN, BimViewRange(cutMm = 500.0)))
        assertEquals(emptySet<String>(), hidden(document, BimRangeKind.ROOFS, BimViewRange()))
    }

    @Test
    fun laCimentacionNoEnseñaLoQueArrancaSobreElSuelo() {
        val document = room()
        assertEquals(-50.0, BimViewRanges.foundationCutMm(document, levelId), 0.001)
        assertTrue(hidden(document, BimRangeKind.FOUNDATION, BimViewRange()).containsAll(walls + "tejado"))
    }

    @Test
    fun desdeYHastaDejanFueraLoQueNoTocanYSePuedeRecuperar() {
        val document = room()
        val range = BimViewRange(bottomMm = 2700.0)
        val missing = BimViewRanges.missing(document, BimRangeKind.PLAN, levelId, range, extents(document))
        assertEquals(walls, missing.intersect(walls))
        assertTrue("tejado" !in missing)
        val wider = BimViewRanges.including(document, levelId, range, missing, extents(document))
        assertEquals(
            emptySet<String>(),
            BimViewRanges.missing(document, BimRangeKind.PLAN, levelId, wider, extents(document))
        )
    }

    @Test
    fun lasTresAlturasNoSeCruzan() {
        val automatic = BimRangeHeights(3000.0, 1200.0, 0.0)
        assertEquals(
            BimRangeHeights(1200.0, 1200.0, 0.0), BimViewRanges.resolved(automatic, BimViewRange(topMm = 100.0))
        )
        assertEquals(
            BimRangeHeights(3000.0, 1200.0, 1200.0), BimViewRanges.resolved(automatic, BimViewRange(bottomMm = 2000.0))
        )
    }

    @Test
    fun unaVistaGuardaSusAlturasYLasDeSiempreSeEscribenComoAntes() {
        val plain = BimSheetSet(
            listOf(BimDrawingView("v", "Planta", BimViewKind.ARCHITECTURE, levelId.value, 100)), emptyList()
        )
        assertTrue(BimSheetCodec.encode(plain).contains("\"version\":4"))
        val ranged = plain.copy(views = plain.views.map { it.copy(topMm = 2200.0, bottomMm = -300.0) })
        val text = BimSheetCodec.encode(ranged)
        assertTrue(text.contains("\"version\":10"))
        assertEquals(ranged, BimSheetCodec.decode(text))
        val document = room()
        val view = ranged.views.single().copy(bottomMm = 2700.0)
        assertTrue(view.unseen(document) { BimSceneBuilder.build(document) }.containsAll(walls))
    }
}
