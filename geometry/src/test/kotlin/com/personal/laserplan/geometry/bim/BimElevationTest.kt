package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimDepthOrder
import com.personal.laserplan.geometry.persistence.BimSheetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimElevationTest {
    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Caja de 6 × 4 m a ejes, muros de 200 y 2,60 de alto. */
    private fun house(): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(6000.0, 0.0), BimPoint2(6000.0, 4000.0), BimPoint2(0.0, 4000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        val walls = nodes.indices.map {
            BimWall(BimWallId.generate(), nodes[it].id, nodes[(it + 1) % 4].id, level.id, 0.0, 200.0, 2600.0)
        }
        return empty.run(BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) }))
    }

    private fun xs(pieces: List<BimElevationPiece>) = pieces.flatMap { it.rings.first() }.map { it.xMm }
    private fun ys(pieces: List<BimElevationPiece>) = pieces.flatMap { it.rings.first() }.map { it.yMm }

    @Test
    fun anElevationShowsTheWholeFrontAndCutsNothing() {
        val drawing = BimElevationBuilder.elevation(BimSceneBuilder.build(house()), 0.0)
        assertTrue(drawing.cut.isEmpty())
        assertEquals(6200.0, xs(drawing.seen).maxOf { it } - xs(drawing.seen).minOf { it }, 1.0)
        assertEquals(2600.0, ys(drawing.seen).maxOf { it }, 1.0)
        assertEquals(0.0, ys(drawing.seen).minOf { it }, 1.0)
        // Desde un lado se ve el ancho corto.
        val side = BimElevationBuilder.elevation(BimSceneBuilder.build(house()), 90.0)
        assertEquals(4200.0, xs(side.seen).maxOf { it } - xs(side.seen).minOf { it }, 1.0)
    }

    @Test
    fun aSectionCutsTheTwoWallsItCrossesAndSeesTheOneBehind() {
        val line = BimSectionLine(BimPoint2(3000.0, -1000.0), BimPoint2(3000.0, 5000.0))
        val drawing = BimElevationBuilder.section(BimSceneBuilder.build(house()), line)
        assertEquals(2, drawing.cut.size)
        drawing.cut.forEach { piece ->
            val width = piece.rings.first().maxOf { it.xMm } - piece.rings.first().minOf { it.xMm }
            assertEquals(200.0, width, 1.0)
        }
        assertTrue(drawing.seen.isNotEmpty())
        // Mirando hacia el otro lado se cortan los mismos muros.
        assertEquals(2, BimElevationBuilder.section(BimSceneBuilder.build(house()), line.copy(flipped = true)).cut.size)
        // Con poca profundidad no se llega al muro del fondo.
        val shallow = BimElevationBuilder.section(
            BimSceneBuilder.build(house()), line.copy(depthMm = 500.0)
        )
        assertTrue(shallow.seen.size <= drawing.seen.size)
    }

    @Test
    fun nearerFacesArePaintedLast() {
        fun square(x: Double) = listOf(
            listOf(BimPoint2(x, 0.0), BimPoint2(x + 100.0, 0.0), BimPoint2(x + 100.0, 100.0), BimPoint2(x, 100.0))
        )
        val order = BimDepthOrder.backToFront(
            listOf(BimDepthOrder.Face(square(0.0)) { -10.0 }, BimDepthOrder.Face(square(50.0)) { -500.0 })
        )
        assertEquals(listOf(1, 0), order)
    }

    @Test
    fun sectionsAreSavedAndMarkedOnThePlan() {
        val document = house()
        val level = document.levels().single().id
        val line = BimSectionLine(BimPoint2(3000.0, -1000.0), BimPoint2(3000.0, 5000.0), 4000.0, true)
        val section = BimDrawingView("s", "Sección A", BimViewKind.SECTION, level.value, section = line)
        val front = BimDrawingView("e", "Alzado frontal", BimViewKind.ELEVATION, level.value)
        val set = BimSheetSet(listOf(section, front))
        val text = BimSheetCodec.encode(set)
        assertTrue(text.contains("\"version\":5"))
        assertEquals(set, BimSheetCodec.decode(text))

        val drawn = BimSheetComposer.content(document, section, null, 1200.0)
        assertTrue(drawn.warnings.isEmpty())
        assertTrue(drawn.items.filterIsInstance<BimSheetText>().any { it.text == "2,60" || it.text.startsWith("±0,00") })

        val plan = BimDrawingView("p", "Planta", BimViewKind.ARCHITECTURE, level.value)
        val projection = (BimPlanProjector.project(document, level) as BimProjectionOutcome.Success).projection
        val marked = BimSheetComposer.content(document, plan, projection, 1200.0, sections = listOf(section))
        assertTrue(marked.items.filterIsInstance<BimSheetText>().any { it.text == "A" })
    }
}
