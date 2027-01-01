package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimSheetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vistas automáticas, nivel de detalle, planta proyectada y de cubiertas. */
class BimViewsUnificationTest {
    private val levelId get() = BimDocument.empty().levels().single().id

    private fun p(x: Int, y: Int) = BimPoint2(x.toDouble(), y.toDouble())

    private fun room(): BimDocument {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        val nodes = listOf(p(0, 0), p(4000, 0), p(4000, 3000), p(0, 3000))
            .mapIndexed { i, point -> BimNode(BimNodeId("n$i"), level, point) }
        document = BimCommandProcessor.execute(
            document,
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
                    BimCommand.PutWall(
                        BimWall(BimWallId("m$it"), nodes[it].id, nodes[(it + 1) % 4].id, level, 0.0, 200.0, 2600.0)
                    )
                } + BimCommand.PutElement(BimRoof(
                    BimBuildingId("tejado"), "Tejado", level, p(2000, 1500), BimRoofForm.SHED,
                    20.0, 0.0, 0.0, 0.0, 300.0, outline = listOf(p(0, 0), p(4000, 0), p(4000, 3000), p(0, 3000))
                ))
            )
        ).document
        return document
    }

    private fun content(document: BimDocument, view: BimDrawingView): BimViewContent {
        val projection = (BimPlanProjector.project(document, levelId) as BimProjectionOutcome.Success).projection
        return BimSheetComposer.content(document, view, projection, 1200.0)
    }

    private val plan get() = BimDrawingView("v1", "Planta", BimViewKind.ARCHITECTURE, levelId.value, 100)

    @Test
    fun laPlantaEnDetalleMedioEsLaProyeccionDelModelo() {
        val document = room()
        val symbols = content(document, plan)
        val model = content(document, plan.copy(detail = BimViewDetail.MEDIUM))
        assertTrue(model.items.filterIsInstance<BimSheetPath>().any { it.fill != null })
        assertTrue(symbols.items != model.items)
        // Medio y alto dibujan lo mismo hasta la siguiente entrega.
        assertEquals(model.items, content(document, plan.copy(detail = BimViewDetail.HIGH)).items)
    }

    @Test
    fun laPlantaDeCubiertasProyectaElModeloYAnotaPendientes() {
        val document = room()
        assertTrue(BimRoofView.plan(document).below.any { it.id == "tejado" })
        assertTrue(BimRoofView.notes(document, 100.0).filterIsInstance<BimSheetText>().isNotEmpty())
        val content = content(document, plan.copy(kind = BimViewKind.ROOF))
        assertTrue(content.items.filterIsInstance<BimSheetText>().isNotEmpty())
        assertTrue(content.widthMm >= 40.0)
    }

    @Test
    fun lasVistasAutomaticasTienenIdentificadorFijoYNombreSegunElNorte() {
        val document = room()
        val views = BimViewCatalog.automatic(document, null)
        assertEquals(views.size, views.map { it.view.id }.toSet().size)
        assertTrue(views.all { BimViewCatalog.isAutomatic(it.view) })
        assertEquals(views.map { it.view.id }, BimViewCatalog.automatic(document, 0.0).map { it.view.id })
        assertEquals(
            listOf(BimViewKind.ARCHITECTURE, BimViewKind.ROOF, BimViewKind.FOUNDATION, BimViewKind.STRUCTURE),
            views.map { it.view.kind }.filter { it != BimViewKind.ELEVATION && !it.isTable }
        )
        assertEquals(4, views.count { it.view.kind == BimViewKind.ELEVATION })
        // Sin girar el norte, el alzado frontal mira al sur y el derecho al este.
        assertEquals("sur", BimViewCatalog.compass(0.0, 0.0))
        assertEquals("este", BimViewCatalog.compass(90.0, 0.0))
        assertEquals("norte", BimViewCatalog.compass(180.0, 0.0))
        assertEquals("oeste", BimViewCatalog.compass(270.0, 0.0))
        // Con el norte hacia la derecha del plano, la fachada de abajo mira al este.
        assertEquals("este", BimViewCatalog.compass(0.0, 90.0))
    }

    @Test
    fun laPuertaEnseñaElArcoDeApertura() {
        var document = room()
        val style = BimOpeningCatalog.templates
            .first { it.category == BimOpeningType.DOOR && it.operation == BimOpeningOperation.SWING }
            .copy(id = BimOpeningStyleId("batiente"), name = "Batiente")
        document = BimCommandProcessor.execute(document, BimCommand.PutOpeningStyle(style)).document
        val door = BimOpening(
            BimOpeningId("p1"), BimWallId("m0"), BimOpeningType.DOOR, 1000.0, style.holeWidthMm,
            BimSillHeight.Defined(0.0), style.holeHeightMm, styleId = style.id
        )
        document = BimCommandProcessor.execute(document, BimCommand.PutOpening(door)).document
        val arcs = BimPlanSheetBuilder.swing(document, door).filterIsInstance<BimSheetArc>()
        assertTrue(arcs.isNotEmpty())
        assertTrue(arcs.all { it.radiusMm == style.widthMm })
    }

    @Test
    fun elDetalleSeGuardaYLosArchivosAnterioresAbrenEnBajo() {
        val set = BimSheetSet().withNewSheet("a")
            .placed("a", plan.copy(detail = BimViewDetail.MEDIUM, walls = BimWallDrawing.LAYERS), 20.0, 20.0)
        val text = BimSheetCodec.encode(set)
        assertTrue(text.contains("\"version\":9"))
        assertEquals(set, BimSheetCodec.decode(text))
        // Antes «detail» solo decía cómo se dibujaban los muros.
        val old = BimSheetCodec.encode(BimSheetSet().withNewSheet("a").placed("a", plan, 20.0, 20.0))
        val read = BimSheetCodec.decode(old.replace("\"detail\":\"HIGH\"", "\"detail\":\"MEDIUM\"")).views.single()
        assertEquals(BimViewDetail.LOW, read.detail)
        assertEquals(BimWallDrawing.LAYERS, read.walls)
    }
}
