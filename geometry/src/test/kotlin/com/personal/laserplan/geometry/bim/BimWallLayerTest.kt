package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimLayerBand
import com.personal.laserplan.geometry.jts.BimLayerGeometry
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimWallLayerTest {
    private val level = BimLevelId("level-0")
    private val template = BimWallCatalog.templates.first { it.name == "Tabique cerámico" }
    private val type = BimWallType(
        BimWallTypeId("t1"), template.name, template.function,
        layersThicknessMm(template.layers), template.layers
    )

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    private fun BimDocument.wallTo(from: BimPoint2, to: BimPoint2): Pair<BimDocument, BimWallId> {
        val creation = BimWallConnection.create(
            this, level,
            BimWallConnection.detect(this, level, from, 1.0)?.let { BimWallEnd.Connected(it) }
                ?: BimWallEnd.Free(from),
            BimWallEnd.Free(to), type.thicknessMm, typeId = type.id
        )
        return run(creation.command).onFloor() to creation.wallId
    }

    private fun typed() = BimDocument.empty().run(BimWallTypeCommands.create(BimDocument.empty(), type))

    private fun bands(document: BimDocument): List<BimLayerBand> =
        (BimPlanProjector.project(document, level) as BimProjectionOutcome.Success)
            .let { BimLayerGeometry.bands(document, it.projection.wallRegions) }

    private fun area(band: BimLayerBand): Double = band.outerRing.indices.sumOf {
        val a = band.outerRing[it]
        val b = band.outerRing[(it + 1) % band.outerRing.size]
        a.xMm * b.yMm - b.xMm * a.yMm
    }.let { kotlin.math.abs(it) / 2.0 }

    private fun areaOf(bands: List<BimLayerBand>, material: String) =
        bands.filter { it.materialId.value == material }.sumOf(::area)

    @Test
    fun aStraightWallSplitsIntoItsLayers() {
        val (document, _) = typed().wallTo(BimPoint2(0.0, 0.0), BimPoint2(3000.0, 0.0))
        val result = bands(document)
        assertEquals(3000.0 * 30.0, areaOf(result, "yeso"), 1.0)
        assertEquals(3000.0 * 70.0, areaOf(result, "ladrillo-hueco"), 1.0)
    }

    @Test
    fun theStructureOfATeeGoesThroughTheFinishOfTheContinuousWall() {
        val (host, _) = typed().wallTo(BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0))
        val (document, branch) = host.wallTo(BimPoint2(2000.0, 0.0), BimPoint2(2000.0, 2000.0))
        val core = bands(document).filter { it.wallId == branch && it.materialId.value == "ladrillo-hueco" }
        // El eje del muro continuo está en 0 y su ladrillo llega hasta 35 mm.
        assertEquals(35.0, core.flatMap { it.outerRing }.minOf { it.yMm }, 0.01)
    }

    /** La pantalla pinta cada capa por piezas; deben cubrir lo mismo que la sección fundida. */
    @Test
    fun theUnjoinedLayerPiecesOfATeeCoverTheSameAsTheJoinedSection() {
        val (host, _) = typed().wallTo(BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0))
        val (document, _) = host.wallTo(BimPoint2(2000.0, 0.0), BimPoint2(2000.0, 2000.0))
        val view = BimPlanViewBuilder.of(document, level, 1_200.0)
        fun size(pieces: List<BimPlanPiece>) =
            pieces.sumOf { piece -> piece.rings.sumOf { BimRoomGeometry.signedArea(it) } }
        val cut = view.cut.filter { it.kind == BimMeshKind.WALL }
        assertTrue(view.layers.isNotEmpty())
        assertEquals(size(view.walls), size(cut), 100.0)
        view.layers.groupBy { it.materialId }.forEach { (material, joined) ->
            assertEquals(size(joined), size(cut.filter { it.materialId == material }), 100.0)
        }
    }

    /** Como en obra: una fábrica pasa, la otra llega a tope y los enlucidos doblan la esquina. */
    @Test
    fun atACornerOneCoreRunsThroughAndTheFinishesWrapAround() {
        val (first, long) = typed().wallTo(BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0))
        val (document, short) = first.wallTo(BimPoint2(0.0, 0.0), BimPoint2(0.0, 2000.0))
        fun ys(result: List<BimLayerBand>, wall: BimWallId, material: String) =
            result.filter { it.wallId == wall && it.materialId.value == material }.flatMap { it.outerRing }
        val result = bands(document)
        // Pasa el más largo: su ladrillo llega a la cara de fuera del otro ladrillo (x = -35).
        assertEquals(-35.0, ys(result, long, "ladrillo-hueco").minOf { it.xMm }, 0.01)
        // El otro termina en la cara de dentro del que pasa (y = 35).
        assertEquals(35.0, ys(result, short, "ladrillo-hueco").minOf { it.yMm }, 0.01)
        // El enlucido exterior dobla la esquina en los dos muros hasta el mismo punto.
        assertEquals(-50.0, ys(result, long, "yeso").minOf { it.xMm }, 0.01)
        assertEquals(-50.0, ys(result, short, "yeso").minOf { it.yMm }, 0.01)

        // Elegir el muro corto cambia cuál pasa, sin cambiar la superficie de cada material.
        val chosen = bands(document.run(BimWallRuns.toggleDominanceCommand(document, short)))
        assertEquals(-35.0, ys(chosen, short, "ladrillo-hueco").minOf { it.yMm }, 0.01)
        assertEquals(35.0, ys(chosen, long, "ladrillo-hueco").minOf { it.xMm }, 0.01)
        assertEquals(-50.0, ys(chosen, short, "yeso").minOf { it.yMm }, 0.01)
        listOf("yeso", "ladrillo-hueco").forEach {
            assertEquals(areaOf(result, it), areaOf(chosen, it), 1.0)
        }
    }

    /** Una planta como la de una vivienda: esquinas, fachada de bloque y tabiques en T. */
    @Test
    fun aHousePlanKeepsItsLayersInBothDrawingDirections() {
        fun typeOf(id: String, name: String) = BimWallCatalog.templates.first { it.name == name }.let {
            BimWallType(BimWallTypeId(id), it.name, it.function, layersThicknessMm(it.layers), it.layers)
        }
        val facade = typeOf("f", "Fachada de bloque de hormigón")
        val partition = typeOf("p", "Tabique cerámico")
        fun BimDocument.add(from: BimPoint2, to: BimPoint2, type: BimWallType): BimDocument {
            fun end(point: BimPoint2) = BimWallConnection.detect(this, level, point, 1.0)
                ?.let { BimWallEnd.Connected(it) } ?: BimWallEnd.Free(point)
            return run(
                BimWallConnection.create(this, level, end(from), end(to), type.thicknessMm, typeId = type.id).command
            )
        }
        val corners = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(8000.0, 0.0), BimPoint2(8000.0, 10000.0), BimPoint2(0.0, 10000.0)
        )
        listOf(corners, corners.reversed()).forEach { ring ->
            var document = BimDocument.empty().run(BimWallTypeCommands.create(BimDocument.empty(), facade))
            document = document.run(BimWallTypeCommands.create(document, partition))
            ring.indices.forEach { document = document.add(ring[it], ring[(it + 1) % ring.size], facade) }
            document = document.add(BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 10000.0), partition)
            document = document.add(BimPoint2(0.0, 6500.0), BimPoint2(4000.0, 6500.0), partition)
            document = document.add(BimPoint2(4000.0, 3500.0), BimPoint2(8000.0, 3500.0), partition)
            val result = bands(document)
            assertEquals(document.walls().map { it.id }.toSet(), result.map { it.wallId }.toSet())
            // La fábrica de la fachada ocupa un anillo continuo de 200 mm, sin huecos en las esquinas.
            val block = areaOf(result, "bloque-hormigon")
            // La cara exterior queda a la izquierda del muro: dentro o fuera según el sentido de dibujo.
            val outer = if (ring.first() == corners.first()) 135.0 - 55.0 else 135.0 - 15.0
            val inner = outer - 200.0
            val expected = (8000.0 + 2 * outer) * (10000.0 + 2 * outer) - (8000.0 + 2 * inner) * (10000.0 + 2 * inner)
            assertEquals(expected, block, 5_000.0)
            // La planta entrega el mismo reparto para resaltar y no avisa de fallo.
            val view = BimPlanViewBuilder.of(document, level, 1200.0)
            assertEquals(document.walls().map { it.id.value }.toSet(), view.wallShapes.keys)
            assertEquals(false, view.layersFailed)
            // Ocultar un muro quita sus piezas de la planta y del 3D sin tocar el modelo.
            val one = document.walls().first().id.value
            val hidden = BimVisibility(elements = setOf(one)).hiddenIds(document)
            val scene = BimSceneBuilder.build(document, hidden)
            assertTrue(scene.meshes.none { it.elementId == one })
            assertTrue(scene.edges.size % 2 == 0 && scene.edges.isNotEmpty())
            assertTrue(BimPlanViewBuilder.of(document, level, 1200.0, hidden = hidden).cut.none { it.id == one })
            val walls = BimVisibility(categories = setOf(BimVisibilityCategory.WALLS)).hiddenIds(document)
            assertTrue(BimSceneBuilder.build(document, walls).edges.isEmpty())
            val alike = BimVisibility(types = setOf(BimVisibility.typeKey(document, one)!!)).hiddenIds(document)
            val type = document.walls().first { it.id.value == one }.typeId
            assertEquals(document.walls().filter { it.typeId == type }.map { it.id.value }.toSet(), alike)
        }
    }

    @Test
    fun layersFlippedWallsAndMaterialDataSurviveSaving() {
        val (straight, wallId) = typed().wallTo(BimPoint2(0.0, 0.0), BimPoint2(3000.0, 0.0))
        val document = straight.run(BimWallTypeCommands.flip(straight, wallId))
        val encoded = BimNativeCodec.encode(document)
        assertEquals(6, BimNativeCodec.schemaVersionOf(encoded))
        val decoded = BimNativeCodec.decode(encoded)
        assertEquals(document.walls(), decoded.walls())
        assertEquals(document.wallTypes(), decoded.wallTypes())
        assertEquals(document.materials(), decoded.materials())
        assertTrue(decoded.walls().single().flipped)
    }
}
