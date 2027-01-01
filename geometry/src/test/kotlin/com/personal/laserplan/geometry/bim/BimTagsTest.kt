package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Etiquetas de puertas y pilares: código, sitio y guardado. */
class BimTagsTest {
    private fun p(x: Int, y: Int) = BimPoint2(x.toDouble(), y.toDouble())

    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    /** Un muro de 4 m con una puerta de 900 a 1000 del principio. */
    private fun wall(): BimDocument {
        val empty = BimDocument.empty()
        val id = empty.levels().single().id
        val a = BimNode(BimNodeId("a"), id, p(0, 0))
        val b = BimNode(BimNodeId("b"), id, p(4000, 0))
        val document = run(
            empty,
            BimCommand.Batch(
                listOf(
                    BimCommand.PutNode(a), BimCommand.PutNode(b),
                    BimCommand.PutWall(BimWall(BimWallId("m"), a.id, b.id, id, 0.0, 200.0, 2600.0))
                )
            )
        )
        return run(
            document,
            BimCommand.PutOpening(BimOpening(
                BimOpeningId("p"), BimWallId("m"), BimOpeningType.DOOR, 1000.0, 900.0,
                BimSillHeight.Defined(0.0), 2100.0
            ))
        )
    }

    private fun draft(document: BimDocument, leader: Boolean = false) = BimTags.draft(
        document, document.levels().single().id, BimTagTarget.OPENING, "p", emptyList(), leader
    )!!

    @Test
    fun laEtiquetaDeUnaPuertaLlevaElCodigoDelCuadroYSigueAlHueco() {
        val document = wall()
        val tag = draft(document)
        assertEquals(listOf("PT1"), BimTags.lines(document, tag, emptyList()))
        assertEquals(listOf("PT9"), BimTags.lines(document, tag.copy(code = "PT9"), emptyList()))
        assertEquals(BimTagShape.CIRCLE, BimTags.shape(document, tag))
        val before = BimTags.position(document, tag)!!
        val opening = document.opening(BimOpeningId("p"))!!
        val moved = run(document, BimCommand.PutOpening(opening.copy(offsetFromStartMm = 1500.0)))
        assertEquals(before.xMm + 500.0, BimTags.position(moved, tag)!!.xMm, 0.01)
        assertEquals(before.yMm, BimTags.position(moved, tag)!!.yMm, 0.01)
    }

    @Test
    fun sinElementoNoHayEtiqueta() {
        val document = wall()
        val tag = draft(document)
        val without = run(document, BimCommand.RemoveOpening(BimOpeningId("p")))
        assertNull(BimTags.position(without, tag))
    }

    @Test
    fun laEtiquetaSeGuardaConSuCodigoYSuLinea() {
        val document = wall()
        val tag = draft(document, leader = true).copy(code = "PT7")
        val tagged = run(document, BimCommand.PutDrafting(tag))
        val text = BimNativeCodec.encode(tagged)
        assertTrue(text.contains("\"schemaVersion\":" + BimNativeCodec.TAGS_SCHEMA_VERSION))
        assertEquals(listOf(tag), BimNativeCodec.decode(text).draftingItems().filterIsInstance<BimTag>())
        // Sin etiquetas el archivo no cambia de versión.
        assertTrue(!BimNativeCodec.encode(document).contains("\"schemaVersion\":" + BimNativeCodec.TAGS_SCHEMA_VERSION))
    }

    @Test
    fun laLaminaSoloLlevaLasEtiquetasPuestas() {
        val document = wall()
        val level = document.levels().single().id
        fun circles(model: BimDocument, tags: Boolean): Int {
            val projection = (BimPlanProjector.project(model, level) as BimProjectionOutcome.Success).projection
            return BimPlanSheetBuilder.build(model, projection, BimPlanSettings(tags = tags), 1200.0, "Obra")
                .items.filterIsInstance<BimSheetArc>().count { it.sweepDegrees == 360.0 }
        }
        val tagged = run(document, BimCommand.PutDrafting(draft(document)))
        assertEquals(0, circles(document, true))
        assertEquals(1, circles(tagged, true))
        assertEquals(0, circles(tagged, false))
    }
}
