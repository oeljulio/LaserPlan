package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pluviales: geometría sobre la cubierta, medidas, planta y formato. */
class BimDrainageTest {
    private val levelId = BimLevelId("p0")
    private fun p(x: Int, y: Int) = BimPoint2(x.toDouble(), y.toDouble())
    private val square = listOf(p(0, 0), p(4000, 0), p(4000, 5000), p(0, 5000))

    private fun document(): BimDocument {
        var document = BimDocument.empty()
        fun run(command: BimCommand) {
            document = BimCommandProcessor.execute(document, command).document
        }
        run(BimCommand.PutLevel(BimLevel(levelId, "Cubierta", 3000.0, 2500.0)))
        run(BimCommand.PutElement(BimRoof(
            BimBuildingId("tejado"), "Tejado", levelId, p(2000, 2500), BimRoofForm.SHED,
            20.0, 0.0, 0.0, 0.0, 300.0, outline = square
        )))
        run(BimCommand.PutElement(BimDrainage(
            BimBuildingId("canalon"), "Canalón 1", levelId, p(250, 200), BimDrainPart.GUTTER, 80.0,
            390.0, 100.0, p(250, 4800), 1.0
        )))
        run(BimCommand.PutElement(BimDrainage(
            BimBuildingId("sumidero"), "Sumidero 1", levelId, p(250, 4700), BimDrainPart.DRAIN, 80.0, 200.0
        )))
        run(BimCommand.PutElement(BimDrainage(
            BimBuildingId("bajante"), "Bajante 1", levelId, p(250, 4700), BimDrainPart.DOWNPIPE, 63.0,
            route = listOf(BimPoint3(250.0, 4700.0, 0.0), BimPoint3(250.0, 4700.0, -3000.0))
        ).diverted(p(1250, 4700), -500.0)))
        return document
    }

    @Test
    fun laBajanteMideSusTresTramos() {
        val pipe = document().element(BimBuildingId("bajante")) as BimDrainage
        assertEquals(500.0 + 1000.0 + 2500.0, pipe.lengthMm, 1e-6)
    }

    @Test
    fun elCanalonSeAbreEnLaCubiertaSinAtravesarla() {
        val document = document()
        val surface = BimDrainageGeometry.surface(document, levelId, p(250, 200))!!
        val gutter = document.element(BimBuildingId("canalon")) as BimDrainage
        val bottom = BimDrainageGeometry.gutterBottom(gutter, surface)
        // Desagua 100 mm bajo el borde bajo y sube un 1 % hacia el otro extremo (4,6 m).
        val low = surface.topAt(p(55, 4800))
        assertEquals(low - 100.0, bottom(p(250, 4800)), 1e-6)
        assertEquals(low - 54.0, bottom(p(250, 200)), 1e-6)
        val scene = BimSceneBuilder.build(document)
        val roof = scene.meshes.filter { it.elementId == "tejado" }.flatMap { it.triangles }
        // Dentro del canalón la cubierta no pasa de su fondo.
        val inside = roof.filter { it.xMm > 61.0 && it.xMm < 439.0 && it.yMm > 201.0 && it.yMm < 4799.0 }
        assertTrue(inside.all { it.zMm <= bottom(BimPoint2(it.xMm, it.yMm)) + 1.0 })
        listOf("canalon", "sumidero", "bajante").forEach { id ->
            assertTrue(id, scene.meshes.any { it.elementId == id && it.kind == BimMeshKind.DRAINAGE && it.triangles.isNotEmpty() })
        }
    }

    @Test
    fun elSumideroApoyaEnLaCubierta() {
        val document = document()
        val top = BimDrainageGeometry.surface(document, levelId, p(250, 4700))!!.topAt(p(250, 4700))
        val mesh = BimSceneBuilder.build(document).meshes.single { it.elementId == "sumidero" }
        assertTrue(abs(mesh.triangles.maxOf { it.zMm } - (top + 40.0)) < 1e-6)
    }

    @Test
    fun laPlantaDeCubiertasDibujaCubiertaYPluviales() {
        val document = document()
        val plan = BimRoofPlan.of(document, document.level(levelId)!!, 50.0)
        assertEquals(setOf("tejado", "canalon", "sumidero", "bajante"), plan.drawn.map { it.value }.toSet())
        val texts = plan.labels.map { it.text }
        assertTrue(texts.toString(), "20 %" in texts && "Bajante Ø63" in texts && "4,00" in texts && "5,00" in texts)
    }

    @Test
    fun seGuardaYSeAbreIgual() {
        val document = document()
        val text = BimNativeCodec.encode(document)
        assertEquals(BimNativeCodec.DRAINAGE_SCHEMA_VERSION, BimNativeCodec.schemaVersionOf(text))
        val opened = BimNativeCodec.decode(text)
        assertEquals(document.elements().sortedBy { it.id.value }, opened.elements().sortedBy { it.id.value })
        assertEquals(text, BimNativeCodec.encode(opened))
    }
}
