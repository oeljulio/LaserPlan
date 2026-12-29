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
            BimSheetCodec.decode(BimSheetCodec.encode(set).replace("\"version\":2", "\"version\":3"))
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
            BimSheetComposer.content(document, shown, projection, 1200.0, owned = owned).items
                .filterIsInstance<BimSheetText>().count { it.text == "Patio" }
        val zoned = view.copy(zone = BimPrintZone(-1000.0, -1000.0, 3000.0, 2000.0), levelNotes = false)
        assertEquals(1, texts(view, emptySet()))
        assertEquals(0, texts(zoned, emptySet()))
        assertEquals(1, texts(zoned.copy(draftingIds = setOf("t1")), setOf("t1")))
        assertEquals(0, texts(view, setOf("t1")))
        // La copia recibe su propio texto y la original no cambia.
        val result = twoSheets().detached(document, "b", 0, "v2") { "t2" }!!
        assertEquals(listOf("t2"), result.notes.map { it.id.value })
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
}
