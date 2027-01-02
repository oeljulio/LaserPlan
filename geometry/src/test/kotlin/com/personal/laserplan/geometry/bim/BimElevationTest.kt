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

    private fun elevationView(degrees: Double = 0.0) = BimDrawingView(
        "a", "Alzado", BimViewKind.ELEVATION, house().levels().single().id.value, 100, rotationDegrees = degrees
    )

    /** La casa con una ventana en el muro de delante, y la identidad de sus muros y su ventana. */
    private fun withWindow(): Triple<BimDocument, List<String>, String> {
        val plain = house()
        val front = plain.walls().first { wall ->
            plain.node(wall.startNodeId)!!.position.yMm == 0.0 && plain.node(wall.endNodeId)!!.position.yMm == 0.0
        }
        val window = BimOpening(
            BimOpeningId("ventana"), front.id, BimOpeningType.WINDOW, 2000.0, 1200.0,
            BimSillHeight.Defined(900.0), 1200.0
        )
        return Triple(plain.run(BimCommand.PutOpening(window)), listOf(front.id.value), window.id.value)
    }

    @Test
    fun aTouchOnAnElevationChoosesTheWallOrTheOpening() {
        val (document, front, window) = withWindow()
        val scene = BimSceneBuilder.build(document)
        val view = elevationView()
        // El dibujo empieza en la cara exterior izquierda: x = −100.
        assertEquals(window, BimElevationBuilder.pick(scene, view, 2600.0, 1500.0))
        assertEquals(front.single(), BimElevationBuilder.pick(scene, view, 5500.0, 1500.0))
        assertEquals(front.single(), BimElevationBuilder.pick(scene, view, 2600.0, 400.0))
        assertEquals(null, BimElevationBuilder.pick(scene, view, 2600.0, 3000.0))
        // Oculto el muro de delante se toca el del fondo.
        val behind = BimElevationBuilder.pick(scene, view, 5500.0, 1500.0, setOf(front.single(), window))
        assertTrue(behind != null && behind != front.single())
    }

    @Test
    fun aTouchOnASectionPrefersWhatIsCut() {
        val (document, front, _) = withWindow()
        val scene = BimSceneBuilder.build(document)
        val view = elevationView().copy(
            kind = BimViewKind.SECTION,
            section = BimSectionLine(BimPoint2(5000.0, -1000.0), BimPoint2(5000.0, 5000.0))
        )
        // A 1 m del inicio de la línea está el muro de delante, cortado.
        assertEquals(front.single(), BimElevationBuilder.pick(scene, view, 1000.0, 1500.0))
        assertEquals(null, BimElevationBuilder.pick(scene, view, -500.0, 1500.0))
    }

    @Test
    fun theChosenElementIsOutlinedWhereItIsDrawn() {
        val (document, _, window) = withWindow()
        val scene = BimSceneBuilder.build(document)
        val rings = BimElevationBuilder.outline(scene, elevationView(), setOf(window))
        val points = rings.flatten()
        assertEquals(1200.0, points.maxOf { it.xMm } - points.minOf { it.xMm }, 1.0)
        assertEquals(900.0, points.minOf { it.yMm }, 1.0)
        assertEquals(2100.0, points.maxOf { it.yMm }, 1.0)
        assertTrue(BimElevationBuilder.outline(scene, elevationView(), emptySet()).isEmpty())
    }

    @Test
    fun aWindowIsDraggedAlongItsWallAndUpAndDown() {
        val (document, front, window) = withWindow()
        val scene = BimSceneBuilder.build(document)
        val wall = document.walls().first { it.id.value == front.single() }
        val old = document.openings().single()
        val moved = BimElevationBuilder.dragged(
            document, scene, elevationView(), BimOpeningId(window), 503.0, 196.0
        )!!
        // El muro de delante puede ir en un sentido u otro: a la derecha en el dibujo es lo mismo.
        val forward = document.node(wall.endNodeId)!!.position.xMm > document.node(wall.startNodeId)!!.position.xMm
        assertEquals(old.offsetFromStartMm + if (forward) 500.0 else -500.0, moved.offsetFromStartMm, 0.001)
        assertEquals(BimSillHeight.Defined(1100.0), moved.sillHeightMm)
        // No baja por debajo del suelo.
        val floor = BimElevationBuilder.dragged(
            document, scene, elevationView(), BimOpeningId(window), 0.0, -5000.0
        )!!
        assertEquals(BimSillHeight.Defined(0.0), floor.sillHeightMm)
        // Lo que se toca en el dibujo vuelve al eje del muro.
        val point = BimElevationBuilder.onWall(document, scene, elevationView(), wall.id, 1100.0)!!
        assertEquals(1000.0, point.xMm, 1.0)
        // De canto no se puede situar.
        assertEquals(null, BimElevationBuilder.onWall(document, scene, elevationView(90.0), wall.id, 100.0))
    }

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
    fun whatIsBelowZeroIsDrawnApartInAnElevation() {
        val flat = house()
        // Muros que bajan 1 m: de −1,00 a 2,60.
        val deep = flat.run(
            BimCommand.Batch(flat.walls().map { BimCommand.PutWall(it.copy(baseOffsetMm = -1000.0, heightMm = 3600.0)) })
        )
        val drawing = BimElevationBuilder.elevation(BimSceneBuilder.build(deep), 0.0)
        assertEquals(0.0, ys(drawing.seen).minOf { it }, 1.0)
        assertEquals(2600.0, ys(drawing.seen).maxOf { it }, 1.0)
        assertEquals(-1000.0, ys(drawing.buried).minOf { it }, 1.0)
        assertEquals(0.0, ys(drawing.buried).maxOf { it }, 1.0)
        assertTrue(BimElevationBuilder.elevation(BimSceneBuilder.build(flat), 0.0).buried.isEmpty())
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

    private fun group(kind: BimMeshKind) =
        if (kind == BimMeshKind.RING_BEAM || kind == BimMeshKind.LINTEL) BimMeshKind.WALL else kind

    private fun inside(rings: List<List<BimPoint2>>, p: BimPoint2): Boolean = rings.sumOf { ring ->
        ring.indices.count { i ->
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            (a.yMm > p.yMm) != (b.yMm > p.yMm) &&
                p.xMm < a.xMm + (b.xMm - a.xMm) * (p.yMm - a.yMm) / (b.yMm - a.yMm)
        }
    } % 2 == 1

    /** En cada punto de una rejilla, lo pintado encima debe ser lo más cercano del modelo. */
    @Test
    fun aPitchedRoofHidesWhatIsBehindIt() {
        for (form in listOf(BimRoofForm.GABLE, BimRoofForm.HIP, BimRoofForm.SHED)) {
            val walls = house()
            val level = walls.levels().single().id
            val document = walls.run(
                BimCommand.PutElement(
                    BimRoof(
                        BimBuildingId("c"), "Cubierta", level, BimPoint2(3000.0, 2000.0),
                        form, 40.0, 90.0, 400.0, 2600.0, 200.0
                    )
                )
            )
            val scene = BimSceneBuilder.build(document)
            for ((_, facing) in BimElevationBuilder.SIDES) {
                val drawing = BimElevationBuilder.elevation(scene, facing)
                val a = Math.toRadians(facing)
                val lx = -kotlin.math.sin(a)
                val ly = kotlin.math.cos(a)
                val meshes = scene.meshes.filter { BimFoundationIds.parse(it.elementId) == null }
                val left = meshes.flatMap { it.triangles }.minOf { it.xMm * ly - it.yMm * lx }
                val triangles = meshes.flatMap { mesh ->
                    mesh.triangles.chunked(3).map { t ->
                        mesh.kind to t.map { p ->
                            BimPoint3(p.xMm * ly - p.yMm * lx - left, p.zMm, p.xMm * lx + p.yMm * ly)
                        }
                    }
                }
                var checked = 0
                val wrong = ArrayList<String>()
                for (i in 0 until 60) for (j in 0 until 50) {
                    val p = BimPoint2(37.3 + i * 113.7, 41.9 + j * 83.3)
                    // Profundidad de cada tipo de elemento en ese punto, lejos de sus bordes.
                    val depths = triangles.mapNotNull { (kind, t) ->
                        val (p0, p1, p2) = t
                        val total = (p1.xMm - p0.xMm) * (p2.yMm - p0.yMm) - (p1.yMm - p0.yMm) * (p2.xMm - p0.xMm)
                        if (total <= 1.0) return@mapNotNull null
                        fun weight(q: BimPoint3, r: BimPoint3) =
                            ((q.xMm - p.xMm) * (r.yMm - p.yMm) - (q.yMm - p.yMm) * (r.xMm - p.xMm)) / total
                        val w0 = weight(p1, p2)
                        val w1 = weight(p2, p0)
                        val w2 = weight(p0, p1)
                        if (minOf(w0, w1, w2) < -1e-9) null
                        else group(kind) to w0 * p0.zMm + w1 * p1.zMm + w2 * p2.zMm
                    }
                    val nearest = depths.minByOrNull { it.second } ?: continue
                    // Dos elementos a la misma distancia no tienen un orden que comprobar.
                    if (depths.any { it.first != nearest.first && it.second - nearest.second < 2.0 }) continue
                    val painted = drawing.seen.lastOrNull { inside(it.rings, p) }
                    checked++
                    if (painted == null || group(painted.kind) != nearest.first) {
                        wrong += "$p ${nearest.first} ${painted?.kind}"
                    }
                }
                assertTrue("$form $facing: solo $checked puntos", checked > 500)
                assertTrue("$form $facing: ${wrong.size} de $checked, ${wrong.take(5)}", wrong.isEmpty())
            }
        }
    }
}
