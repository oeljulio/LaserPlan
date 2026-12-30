package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cotas sujetas a huecos, contornos y ejes: enganche, movimiento y guardado. */
class BimObjectDimensionsTest {
    private val empty = BimDocument.empty()
    private val level = empty.levels().single().id

    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    private fun hole(x: Double) = BimSlabHole(
        BimBuildingId.generate(), "Hueco " + x, level, BimPoint2(x, 0.0), 1000.0, 2000.0, 0.0
    )

    private fun anchor(document: BimDocument, kind: BimAnchorKind, target: String, index: Int = 0, at: BimPoint2 = BimPoint2(0.0, 0.0)) =
        BimDimensionAnchor(kind, target, 0, at, index).let { it.copy(point = BimDimensions.resolve(document, it)!!) }

    private fun line(from: BimDimensionAnchor, to: BimDimensionAnchor) = BimDimensionLine(
        BimDraftingId.generate(), level, from, to, 500.0, BimDimensionOrientation.HORIZONTAL
    )

    private fun x(document: BimDocument, id: BimBuildingId) = document.element(id)!!.location.xMm

    @Test
    fun changingTheValueMovesTheSecondObjectOrTheChosenOne() {
        val a = hole(0.0)
        val b = hole(3000.0)
        val document = run(empty, BimCommand.Batch(listOf(BimCommand.PutElement(a), BimCommand.PutElement(b))))
        val dimension = line(
            anchor(document, BimAnchorKind.OBJECT, a.id.value), anchor(document, BimAnchorKind.OBJECT, b.id.value)
        )
        assertEquals(3000.0, BimDimensions.layout(document, dimension).valueMm, 1e-3)

        val second = run(document, BimDimensions.change(document, dimension, 3500.0))
        assertEquals(0.0, x(second, a.id), 1e-3)
        assertEquals(3500.0, x(second, b.id), 1e-3)

        val first = run(document, BimDimensions.change(document, dimension, 3500.0, flip = true))
        assertEquals(-500.0, x(first, a.id), 1e-3)
        assertEquals(3000.0, x(first, b.id), 1e-3)
    }

    @Test
    fun axesStayAndTheObjectMoves() {
        val item = hole(3000.0)
        val axis = BimGridLine(BimDraftingId.generate(), level, BimPoint2(0.0, -5000.0), BimPoint2(0.0, 5000.0), "1")
        val document = run(empty, BimCommand.Batch(listOf(BimCommand.PutElement(item), BimCommand.PutDrafting(axis))))
        val onAxis = BimDimensions.snap(
            document, level, BimDimensionReference.AXIS, BimPoint2(40.0, 0.0), 100.0
        ) { false }
        assertNotNull(onAxis)
        assertEquals(BimAnchorKind.AXIS, onAxis!!.kind)
        // Del objeto al eje: aunque el objeto sea el primer punto, es el que se mueve.
        val dimension = line(anchor(document, BimAnchorKind.OBJECT, item.id.value), onAxis)
        assertEquals(true, BimDimensions.movesFrom(document, dimension, false))
        assertTrue(!BimDimensions.canFlip(document, dimension))

        val moved = run(document, BimDimensions.change(document, dimension, 2500.0))

        assertEquals(2500.0, x(moved, item.id), 1e-3)
    }

    @Test
    fun theSizeOfAHoleChangesAboutItsCentre() {
        val item = hole(0.0)
        val document = run(empty, BimCommand.PutElement(item))
        val width = line(
            anchor(document, BimAnchorKind.OBJECT, item.id.value, 1),
            anchor(document, BimAnchorKind.OBJECT, item.id.value, 2)
        )

        val changed = run(document, BimDimensions.change(document, width, 1400.0))

        assertEquals(1400.0, (changed.element(item.id) as BimSlabHole).widthMm, 1e-3)
        assertEquals(0.0, x(changed, item.id), 1e-3)
    }

    @Test
    fun anOutlineEdgeMovesAndAChangedOutlineBreaksTheDimension() {
        val ring = listOf(BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 3000.0), BimPoint2(0.0, 3000.0))
        val slab = BimSlab(BimSlabId.generate(), "Forjado", level, BimPoint2(2000.0, 1500.0), 300.0, outline = ring)
        val document = run(empty, BimCommand.PutSlab(slab))
        val dimension = line(
            anchor(document, BimAnchorKind.SLAB, slab.id.value, 4000),
            anchor(document, BimAnchorKind.SLAB, slab.id.value, 4001)
        )

        val wider = run(document, BimDimensions.change(document, dimension, 5000.0))

        assertEquals(
            listOf(0.0, 5000.0, 5000.0, 0.0), wider.slabs().single().outline.map { it.xMm }
        )
        assertNull(
            BimDimensions.resolve(
                run(document, BimCommand.PutSlab(slab.copy(outline = ring + BimPoint2(-500.0, 1500.0)))), dimension.to
            )
        )
    }

    @Test
    fun savesTheNewAnchorsInVersion25AndLeavesOtherFilesAsTheyWere() {
        val item = hole(0.0)
        var document = run(empty, BimCommand.PutElement(item))
        val before = BimNativeCodec.schemaVersionOf(BimNativeCodec.encode(document))
        assertTrue(before < 25)
        val dimension = line(
            anchor(document, BimAnchorKind.OBJECT, item.id.value, 1),
            anchor(document, BimAnchorKind.OBJECT, item.id.value, 2)
        )
        document = run(document, BimCommand.PutDrafting(dimension))

        val text = BimNativeCodec.encode(document)

        assertEquals(25, BimNativeCodec.schemaVersionOf(text))
        assertEquals(dimension, BimNativeCodec.decode(text).draftingItems().single())
    }
}
