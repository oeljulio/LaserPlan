package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pendientes automáticas: paños, alturas, sumideros, dibujo y formato. */
class BimRoofFallsTest {
    private val levelId = BimLevelId("p0")
    private val roofId = BimBuildingId("azotea")
    private fun p(x: Int, y: Int) = BimPoint2(x.toDouble(), y.toDouble())
    private val outline = listOf(p(0, 0), p(6000, 0), p(6000, 4000), p(0, 4000))

    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    private fun document(falls: BimRoofFalls? = BimRoofFalls(), slopeLayer: Boolean = true): BimDocument {
        var document = run(BimDocument.empty(), BimCommand.PutLevel(BimLevel(levelId, "Cubierta", 3000.0, 2500.0)))
        val layers = listOfNotNull(
            "gres" to (10.0 to BimLayerFunction.FINISH),
            "mortero" to (40.0 to BimLayerFunction.FINISH),
            if (slopeLayer) "hormigon-pendientes" to (80.0 to BimLayerFunction.FINISH) else null,
            "hormigon-armado" to (300.0 to BimLayerFunction.STRUCTURE)
        ).map { (id, layer) ->
            if (document.material(BimMaterialId(id)) == null) {
                document = run(document, BimCommand.PutMaterial(BimSlabCatalog.material(BimMaterialId(id))!!))
            }
            BimWallLayer(BimMaterialId(id), layer.first, layer.second)
        }
        val type = BimSlabType(BimSlabTypeId("tipo"), "Azotea", BimSlabUse.ROOF, layers)
        document = run(document, BimCommand.PutSlabType(type))
        return run(document, BimCommand.PutElement(BimRoof(
            roofId, "Azotea", levelId, p(3000, 2000), BimRoofForm.FLAT, 20.0, 0.0, 0.0, 0.0, type.thicknessMm,
            type.id, outline, falls = falls
        )))
    }

    private fun drain(document: BimDocument, id: String, at: BimPoint2) = run(
        document, BimCommand.PutElement(
            BimDrainage(BimBuildingId(id), id, levelId, at, BimDrainPart.DRAIN, 80.0, 200.0)
        )
    )

    private fun roof(document: BimDocument) = document.element(roofId) as BimRoof

    private fun plan(document: BimDocument) = BimRoofSlopes.plan(document, roof(document))

    private fun area(ring: List<BimPoint2>) = abs(ring.indices.sumOf {
        val a = ring[it]
        val b = ring[(it + 1) % ring.size]
        a.xMm * b.yMm - b.xMm * a.yMm
    }) / 2.0

    @Test
    fun elPanoMasLargoLlevaLaPendienteYElBordeQuedaANivel() {
        val plan = plan(drain(document(), "s1", p(2000, 2000)))
        assertNull(plan.problem)
        assertEquals(80.0, plan.riseMm, 1e-6)
        assertEquals(-50.0, plan.shiftMm, 1e-6)
        assertEquals(listOf(2.0, 4.0, 4.0, 4.0), plan.faces.map { it.slopePercent }.sorted())
        assertEquals(-50.0, plan.shiftAt(p(2000, 2000)), 1e-6)
        outline.forEach { assertEquals(30.0, plan.shiftAt(it), 1e-6) }
        assertEquals(6000.0 * 4000.0, plan.faces.sumOf { area(it.ring) }, 1.0)
        assertTrue(plan.warnings.isEmpty())
    }

    @Test
    fun unSumideroPegadoAUnLadoAvisa() {
        val plan = plan(drain(document(), "s1", p(300, 2000)))
        assertNull(plan.problem)
        assertEquals(2, plan.warnings.size)
    }

    @Test
    fun dosSumiderosRepartenSinSaltoEnLaLimatesa() {
        var document = drain(document(), "s1", p(1500, 2000))
        document = drain(document, "s2", p(4500, 2000))
        val plan = plan(document)
        assertNull(plan.problem)
        assertEquals(40.0, plan.riseMm, 1e-6)
        assertEquals(8, plan.faces.size)
        assertEquals(6000.0 * 4000.0, plan.faces.sumOf { area(it.ring) }, 1.0)
        assertEquals(10.0, plan.shiftAt(p(3000, 2000)) + 20.0, 1e-6)
    }

    @Test
    fun unCanalonCortoCubreTodaLaCubierta() {
        val gutter = BimDrainage(
            BimBuildingId("c1"), "c1", levelId, p(2000, 200), BimDrainPart.GUTTER, 80.0, 390.0, 100.0,
            p(4000, 200), 1.0
        )
        val plan = plan(run(document(), BimCommand.PutElement(gutter)))
        assertNull(plan.problem)
        assertEquals(76.0, plan.riseMm, 1e-6)
        assertEquals(6000.0 * 4000.0, plan.faces.sumOf { area(it.ring) }, 1.0)
        assertEquals(-50.0, plan.shiftAt(p(3000, 200)), 1e-6)
        assertEquals(26.0, plan.shiftAt(p(3000, 4000)), 1e-6)
    }

    @Test
    fun sinSumideroOSinCapaLaCubiertaSigueplana() {
        val dry = plan(document())
        assertNotNull(dry.problem)
        assertEquals(0.0, dry.shiftAt(p(0, 0)), 0.0)
        assertNotNull(plan(drain(document(slopeLayer = false), "s1", p(2000, 2000))).problem)
        assertNull(plan(drain(document(falls = null), "s1", p(2000, 2000))).problem)
    }

    @Test
    fun laEscenaYElSumideroSiguenLosPanos() {
        val document = drain(document(), "s1", p(2000, 2000))
        val nominal = 3000.0 + 430.0
        val surface = BimDrainageGeometry.surface(document, levelId, p(2000, 2000))!!
        assertEquals(nominal - 50.0, surface.topAt(p(2000, 2000)), 1e-6)
        val top = BimSceneBuilder.build(document).meshes
            .filter { it.elementId == roofId.value && it.kind == BimMeshKind.ROOF }
            .flatMap { it.triangles }
        assertEquals(nominal + 30.0, top.maxOf { it.zMm }, 1e-6)
    }

    @Test
    fun laBajanteSigueAlSumideroAlActivarLasPendientes() {
        var document = drain(document(falls = null), "s1", p(2000, 2000))
        document = run(document, BimCommand.PutElement(BimDrainage(
            BimBuildingId("b1"), "b1", levelId, p(2000, 2000), BimDrainPart.DOWNPIPE, 63.0,
            route = listOf(BimPoint3(2000.0, 2000.0, 3300.0), BimPoint3(2000.0, 2000.0, 0.0))
        )))
        val sloped = run(document, BimRoofSlopes.commands(document, roof(document).copy(falls = BimRoofFalls())))
        fun top(of: BimDocument) = (of.element(BimBuildingId("b1")) as BimDrainage).route.first().zMm
        assertEquals(3250.0, top(sloped), 1e-6)
        val flat = run(sloped, BimRoofSlopes.commands(sloped, roof(sloped).copy(falls = null)))
        assertEquals(3300.0, top(flat), 1e-6)
    }

    @Test
    fun lasPendientesSeGuardanYSinEllasElFormatoNoCambia() {
        val text = BimNativeCodec.encode(document(BimRoofFalls(1.5, 40.0)))
        val opened = BimNativeCodec.decode(text)
        assertEquals(BimRoofFalls(1.5, 40.0), roof(opened).falls)
        assertEquals(text, BimNativeCodec.encode(opened))
        val flat = BimNativeCodec.encode(document(falls = null))
        assertTrue(!flat.contains("\"falls\""))
        assertNull(roof(BimNativeCodec.decode(flat)).falls)
    }
}
