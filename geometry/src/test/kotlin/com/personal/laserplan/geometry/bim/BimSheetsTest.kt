package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeFormatException
import com.personal.laserplan.geometry.persistence.BimSheetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BimSheetsTest {
    private val view = BimDrawingView("v1", "Planta baja", BimViewKind.ARCHITECTURE, "level-0", 100)

    private fun twoSheets(): BimSheetSet = BimSheetSet().withNewSheet("a").withNewSheet("b")
        .placed("a", view, 30.0, 20.0).placed("b", view, 50.0, 40.0)

    @Test
    fun aViewSharedByTwoSheetsChangesInBothOrIsDuplicated() {
        val set = twoSheets()
        assertEquals(1, set.views.size)
        assertEquals(2, set.usage("v1"))
        val everywhere = set.edited("b", 0, view.copy(scale = 50), true, "v2")
        assertEquals(listOf(50), everywhere.views.map { it.scale })
        val copy = set.edited("b", 0, view.copy(scale = 50), false, "v2")
        assertEquals("v1", copy.sheet("a")!!.placements.single().viewId)
        assertEquals("v2", copy.sheet("b")!!.placements.single().viewId)
        assertEquals(100, copy.view("v1")!!.scale)
        assertEquals(50, copy.view("v2")!!.scale)
        assertEquals("Planta baja (2)", copy.view("v2")!!.name)
    }

    @Test
    fun removingAViewFromTheSheetsKeepsIt() {
        val set = twoSheets().removed("a", 0)
        assertEquals(1, set.views.size)
        assertEquals(1, set.withoutSheet("b").views.size)
        assertEquals("Lámina 1", set.withoutSheet("a").withNewSheet("c").sheet("c")!!.name)
    }

    @Test
    fun theFileKeepsEverythingAndRejectsAnythingElse() {
        val set = twoSheets().let {
            it.edited(
                "b", 0,
                view.copy(
                    zone = BimPrintZone(-1.0, -2.0, 3.0, 4.0), rotationDegrees = 12.5,
                    hiddenCategories = setOf(BimPrintCategory.ROOMS), hiddenIds = setOf("m1"), tags = false,
                    detail = BimViewDetail.MEDIUM, draftingIds = setOf("c1"), hiddenTypes = setOf("wall|200.0"),
                    hiddenModel = setOf(BimVisibilityCategory.ROOFS)
                ),
                false, "v2"
            )
        }
        assertEquals(set, BimSheetCodec.decode(BimSheetCodec.encode(set)))
        assertThrows(BimNativeFormatException::class.java) { BimSheetCodec.decode("{}") }
        assertThrows(BimNativeFormatException::class.java) {
            BimSheetCodec.decode(BimSheetCodec.encode(set).replace("\"version\":4", "\"version\":99"))
        }
    }

    @Test
    fun aFileFromTheFirstVersionIsStillRead() {
        val old = "{\"format\":\"laserplan-sheets\",\"version\":1,\"sheets\":[],\"views\":[" +
            "{\"id\":\"v1\",\"name\":\"Planta baja\",\"kind\":\"ARCHITECTURE\",\"levelId\":\"level-0\"," +
            "\"scale\":50,\"zone\":null,\"rotation\":0.0,\"hiddenCategories\":[],\"hiddenIds\":[\"m1\"]," +
            "\"hatched\":false,\"tags\":true}]}"
        val read = BimSheetCodec.decode(old).views.single()
        assertEquals(BimViewDetail.LOW, read.detail)
        assertEquals(setOf("m1"), read.hiddenIds)
        assertTrue(read.levelNotes)
        assertTrue(read.draftingIds.isEmpty())
        // Un archivo de la segunda versión, sin cuadros, también.
        val second = BimSheetCodec.encode(twoSheets()).replace("\"version\":4", "\"version\":2")
        assertEquals(twoSheets(), BimSheetCodec.decode(second))
    }

    @Test
    fun viewsAreDrawnToScaleAndComposedOnTheSheet() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 3000.0), BimPoint2(0.0, 3000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        document = BimCommandProcessor.execute(
            document,
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
                    BimCommand.PutWall(
                        BimWall(
                            BimWallId.generate(), nodes[it].id, nodes[(it + 1) % 4].id, level.id,
                            0.0, 200.0, 2600.0
                        )
                    )
                }
            )
        ).document
        val projection = (BimPlanProjector.project(document, level.id) as BimProjectionOutcome.Success).projection
        fun walls(content: BimViewContent) = content.items.filterIsInstance<BimSheetPath>()
            .filter { it.penMm == 0.5 }.flatMap { it.rings.flatten() }
        val plain = BimSheetComposer.content(document, view, projection, 1200.0)
        val points = walls(plain)
        assertEquals(42.0, points.maxOf { it.xMm } - points.minOf { it.xMm }, 0.01)
        assertTrue(points.minOf { it.xMm } >= 0.0 && points.maxOf { it.xMm } <= plain.widthMm)
        val doubled = BimSheetComposer.content(document, view.copy(scale = 50), projection, 1200.0)
        assertEquals(84.0, walls(doubled).maxOf { it.xMm } - walls(doubled).minOf { it.xMm }, 0.01)
        // Un recuadro da un dibujo justo de su tamaño.
        val zone = BimSheetComposer.content(
            document, view.copy(scale = 50, zone = BimPrintZone(0.0, 0.0, 2000.0, 1000.0)), projection, 1200.0
        )
        assertEquals(40.0, zone.widthMm, 0.01)
        assertEquals(20.0, zone.heightMm, 0.01)
        val set = twoSheets()
        val layers = BimSheetComposer.compose(
            set, set.sheet("a")!!, mapOf("v1" to plain), BimTitleBlock(), "Casa"
        )
        assertEquals(2, layers.size)
        assertEquals(420.0, layers[0].widthMm, 0.0)
        assertTrue(layers[0].frame.filterIsInstance<BimSheetText>().any { it.text == "Casa" })
        assertTrue(layers[1].frame.filterIsInstance<BimSheetText>().any { it.text == "Planta baja · E 1:100" })
    }

    @Test
    fun eachViewShowsItsOwnNotesAndACopyGetsItsOwn() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val text = BimDraftingText(BimDraftingId("t1"), level.id, BimPoint2(0.0, 0.0), "Patio", 250.0)
        document = BimCommandProcessor.execute(document, BimCommand.PutDrafting(text)).document
        val projection = (BimPlanProjector.project(document, level.id) as BimProjectionOutcome.Success).projection
        fun texts(shown: BimDrawingView, owned: Set<String>) =
            BimSheetComposer.content(document, shown, projection, 1200.0, owned = owned).let { it.items + it.loose }
                .filterIsInstance<BimSheetText>().count { it.text == "Patio" }
        val zoned = view.copy(zone = BimPrintZone(-1000.0, -1000.0, 3000.0, 2000.0), levelNotes = false)
        assertEquals(1, texts(view, emptySet()))
        assertEquals(0, texts(zoned, emptySet()))
        assertEquals(1, texts(zoned.copy(draftingIds = setOf("t1")), setOf("t1")))
        assertEquals(0, texts(view, setOf("t1")))
        // La copia recibe su propio texto y la original no cambia.
        val result = twoSheets().detached(document, "b", 0, "v2") { "t2" }!!
        assertEquals(listOf("t2"), result.notes.map { it.id.value })
        assertEquals(mapOf(BimDraftingId("t1") to BimDraftingId("t2")), result.ids)
        assertEquals(setOf("t2"), result.set.view("v2")!!.draftingIds)
        assertFalse(result.set.view("v2")!!.levelNotes)
        assertEquals(view, result.set.view("v1"))
    }

    @Test
    fun whatIsUnderTheFingerCanBeHidden() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val nodes = listOf(BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0))
            .map { BimNode(BimNodeId.generate(), level.id, it) }
        val wall = BimWall(BimWallId("m1"), nodes[0].id, nodes[1].id, level.id, 0.0, 200.0, 2600.0)
        document = BimCommandProcessor.execute(
            document, BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + BimCommand.PutWall(wall))
        ).document
        assertEquals("m1", BimViewPick.element(document, level.id, BimPoint2(1000.0, 150.0), 100.0, emptySet()))
        assertEquals(null, BimViewPick.element(document, level.id, BimPoint2(1000.0, 900.0), 100.0, emptySet()))
        val hidden = view.copy(hiddenTypes = setOf(BimVisibility.typeKey(document, "m1")!!)).hidden(document)
        assertEquals(setOf("m1"), hidden)
    }

    @Test
    fun newViewsGoToAFreePlaceAndSnapWhenDragged() {
        val sheet = BimSheet("a", "Lámina 1")
        val first = BimSheetComposer.freeSpot(sheet, emptyList(), 100.0, 80.0)
        val box = BimPaperBox(first.xMm, first.yMm, 100.0, 80.0)
        val second = BimSheetComposer.freeSpot(sheet, listOf(box), 100.0, 80.0)
        assertFalse(box.overlaps(BimPaperBox(second.xMm, second.yMm, 100.0, 80.0)))
        val snapped = BimSheetComposer.snapped(BimPaperBox(200.0, box.yMm + 1.5, 50.0, 40.0), listOf(box), 2.0)
        assertEquals(box.yMm, snapped.yMm, 1e-9)
        assertEquals(200.0, snapped.xMm, 1e-9)
    }

    private fun room(): BimDocument {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 3000.0), BimPoint2(0.0, 3000.0)
        ).mapIndexed { i, point -> BimNode(BimNodeId("n$i"), level.id, point) }
        document = BimCommandProcessor.execute(
            document,
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
                    BimCommand.PutWall(
                        BimWall(BimWallId("m$it"), nodes[it].id, nodes[(it + 1) % 4].id, level.id, 0.0, 200.0, 2600.0)
                    )
                }
            )
        ).document
        return document
    }

    private fun projected(document: BimDocument) =
        (BimPlanProjector.project(document, document.levels().single().id) as BimProjectionOutcome.Success).projection

    private fun corners(document: BimDocument, offsetMm: Double) = BimDimensionLine(
        BimDraftingId("c1"), document.levels().single().id,
        BimDimensionAnchor(BimAnchorKind.WALL_START, "m0", 1, BimPoint2(0.0, 100.0)),
        BimDimensionAnchor(BimAnchorKind.WALL_END, "m0", 1, BimPoint2(4000.0, 100.0)),
        offsetMm, BimDimensionOrientation.ALIGNED
    )

    @Test
    fun aDimensionOutsideTheZoneIsNotCutOff() {
        var document = room()
        document = BimCommandProcessor.execute(document, BimCommand.PutDrafting(corners(document, -1500.0))).document
        val zoned = view.copy(
            zone = BimPrintZone(0.0, 0.0, 4000.0, 3000.0), levelNotes = false, draftingIds = setOf("c1")
        )
        val content = BimSheetComposer.content(document, zoned, projected(document), 1200.0, owned = setOf("c1"))
        assertTrue(content.loose.isNotEmpty())
        assertTrue(content.heightMm > 30.0 + 14.0)
        val clip = content.clip!!
        assertEquals(40.0, clip.widthMm, 0.01)
        assertEquals(30.0, clip.heightMm, 0.01)
        assertTrue(content.loose.filterIsInstance<BimSheetText>().single().anchor.yMm in 0.0..content.heightMm)
        // La cota de un muro oculto se oculta con él.
        val without = BimSheetComposer.content(
            document, zoned.copy(hiddenIds = setOf("m0")), projected(document), 1200.0, owned = setOf("c1")
        )
        assertTrue(without.loose.isEmpty())
        assertTrue(BimViewPick.anchorHidden(document, corners(document, 0.0).from, setOf("m0")))
        assertFalse(BimViewPick.anchorHidden(document, corners(document, 0.0).from, setOf("m1")))
    }

    @Test
    fun textsKeepTheirPaperSizeWhenTheScaleChanges() {
        var document = room()
        val level = document.levels().single()
        val text = BimDraftingText(BimDraftingId("t1"), level.id, BimPoint2(0.0, 0.0), "Patio", 350.0)
        document = BimCommandProcessor.execute(document, BimCommand.PutDrafting(text)).document
        val set = BimSheetSet().withTextScales(document, 100)
        assertEquals(mapOf("t1" to 100), set.textScales)
        assertEquals(set, BimSheetCodec.decode(BimSheetCodec.encode(set)))
        listOf(50, 100, 200).forEach { scale ->
            val content = BimSheetComposer.content(
                document, view.copy(scale = scale), projected(document), 1200.0, textScales = set.textScales
            )
            val size = content.items.filterIsInstance<BimSheetText>().single { it.text == "Patio" }.sizeMm
            assertEquals(3.5, size, 1e-9)
        }
    }

    @Test
    fun overlapsAreReportedAndTheTitleBlockNeverCutsItsText() {
        val document = room()
        val other = view.copy(id = "v2", name = "Otra")
        val set = BimSheetSet().withNewSheet("a").placed("a", view, 40.0, 40.0).placed("a", other, 45.0, 45.0)
        val contents = set.views.associate {
            it.id to BimSheetComposer.content(document, it, projected(document), 1200.0)
        }
        val long = "Reforma y ampliación de vivienda unifamiliar aislada con garaje y piscina en la parcela"
        val block = BimTitleBlock(project = long, location = "Calle del Mar 1")
        val problems = BimSheetComposer.problems(set, contents, block)
        assertTrue("Lámina 1: «Otra» se superpone con «Planta baja»." in problems)
        val sheet = set.sheet("a")!!
        val written = BimSheetComposer.compose(set, sheet, contents, block, "Casa")[0].frame
            .filterIsInstance<BimSheetText>().joinToString(" ") { it.text }
        assertTrue(long in written)
        assertTrue(BimSheetComposer.blockHeight(sheet, block, "Casa") > BimSheetComposer.BLOCK_HEIGHT_MM)
        val corner = BimSheetSet().withNewSheet("a").placed("a", view, 340.0, 240.0)
        assertTrue(
            "Lámina 1: «Planta baja» tapa el cajetín." in BimSheetComposer.problems(corner, contents, block)
        )
    }

    @Test
    fun schedulesAreViewsAndWhatDoesNotFitIsReported() {
        val document = room()
        val level = document.levels().single()
        val empty = BimSheetComposer.content(
            document, view.copy(kind = BimViewKind.CARPENTRY), null, 1200.0
        )
        assertEquals(listOf("No hay puertas ni ventanas."), empty.warnings)
        val table = BimDrawingView("t", "Cuadro de pilares", BimViewKind.COLUMNS, level.id.value)
        val set = BimSheetSet().withNewSheet("a").placed("a", table, 30.0, 20.0).placed("a", view, 900.0, 20.0)
        assertEquals(set, BimSheetCodec.decode(BimSheetCodec.encode(set)))
        val contents = set.views.associate {
            it.id to BimSheetComposer.content(document, it, projected(document), 1200.0)
        }
        val layers = BimSheetComposer.compose(set, set.sheet("a")!!, contents, BimTitleBlock(northDegrees = 0.0), "Casa")
        assertTrue(layers[1].frame.filterIsInstance<BimSheetText>().any { it.text == "Cuadro de pilares" })
        assertTrue(layers[2].frame.filterIsInstance<BimSheetText>().any { it.text == "5 m" })
        assertTrue(layers[2].frame.filterIsInstance<BimSheetText>().any { it.text == "N" })
        val problems = BimSheetComposer.problems(set, contents, BimTitleBlock())
        assertTrue(problems.any { it.startsWith("Lámina 1, «Planta baja»") && it.endsWith("se sale del papel.") })
    }

    @Test
    fun aScheduleNeverCutsItsData() {
        var document = room()
        val level = document.levels().single()
        val name = "Puerta de entrada blindada con fijo lateral"
        val style = BimOpeningCatalog.templates.first { it.category == BimOpeningType.DOOR }
            .copy(id = BimOpeningStyleId("largo"), name = name)
        document = BimCommandProcessor.execute(document, BimCommand.PutOpeningStyle(style)).document
        val opening = BimOpeningPlacement.place(
            document, BimWallId("m0"), BimPoint2(2000.0, 50.0), style.category,
            style.holeWidthMm, style.holeHeightMm, style.sillMm
        ).copy(styleId = style.id)
        document = BimCommandProcessor.execute(document, BimOpeningPlacement.put(document, opening)).document
        val content = BimSheetComposer.content(
            document, view.copy(kind = BimViewKind.CARPENTRY, levelId = level.id.value), null, 1200.0
        )
        assertTrue(content.items.filterIsInstance<BimSheetText>().any { it.text == "Puerta $name" })
        assertTrue(content.widthMm > 91.0)
    }
}
