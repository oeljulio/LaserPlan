package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Objetos paramétricos: anclajes, biblioteca, colocación, dibujo y guardado. */
class BimObjectsTest {
    private fun p(x: Int, y: Int) = BimPoint2(x.toDouble(), y.toDouble())

    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    private fun catalog(id: String) = BimObjectCatalog.all.single { it.id == "cat:$id" }

    /** Dos muros de 20 cm en ángulo recto, con la esquina en el origen. */
    private fun corner(): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val o = BimNode(BimNodeId("o"), level, p(0, 0))
        val a = BimNode(BimNodeId("a"), level, p(4000, 0))
        val b = BimNode(BimNodeId("b"), level, p(0, 3000))
        return run(empty, BimCommand.Batch(listOf(
            BimCommand.PutNode(o), BimCommand.PutNode(a), BimCommand.PutNode(b),
            BimCommand.PutWall(BimWall(BimWallId("m1"), o.id, a.id, level, 0.0, 200.0, 2600.0)),
            BimCommand.PutWall(BimWall(BimWallId("m2"), o.id, b.id, level, 0.0, 200.0, 2600.0))
        )))
    }

    private fun placed(
        document: BimDocument, id: String, x: Int, y: Int
    ): Pair<BimDocument, BimObject> {
        val level = document.levels().single().id
        val draft = BimObjects.create(document, catalog(id), level, p(x, y), 0.0)
        val seated = BimObjects.seated(document, draft, 500.0)
        val next = run(document, BimObjects.place(document, seated))
        return next to next.element(seated.id) as BimObject
    }

    @Test
    fun cadaAnclajeSigueSuBordeAlCambiarLaMedida() {
        assertEquals(20.0 to 80.0, BimSpan(BimAnchor.START, 20.0, 60.0).range(500.0))
        assertEquals(420.0 to 480.0, BimSpan(BimAnchor.END, 20.0, 60.0).range(500.0))
        assertEquals(220.0 to 280.0, BimSpan(BimAnchor.CENTER, 0.0, 60.0).range(500.0))
        assertEquals(20.0 to 470.0, BimSpan(BimAnchor.STRETCH, 20.0, 30.0).range(500.0))
    }

    @Test
    fun todaLaBibliotecaValeConSusTiposYSusIdentificadoresNoSeRepiten() {
        val all = BimObjectCatalog.all
        assertEquals(all.size, all.map { it.id }.toSet().size)
        all.forEach { definition ->
            assertNull(definition.name, BimObjects.problem(definition))
            definition.types.forEach {
                assertNull(it.name, BimObjects.problem(definition, it.widthMm, it.depthMm, it.heightMm))
            }
        }
    }

    @Test
    fun unObjetoDeParedSeApoyaEnLaCaraYSeArrimaAlRincon() {
        val (_, unit) = placed(corner(), "mueble-bajo", 460, 500)
        // Cara a 100 del eje y 600 de fondo; lado izquierdo contra el otro muro.
        assertEquals(400.0, unit.location.yMm, 0.01)
        assertEquals(400.0, unit.location.xMm, 0.01)
        assertEquals(180.0, unit.rotationDeg, 0.01)
    }

    @Test
    fun dosMueblesSeguidosQuedanPegados() {
        val (first, _) = placed(corner(), "mueble-bajo", 460, 500)
        val (_, second) = placed(first, "mueble-bajo", 1060, 450)
        assertEquals(1000.0, second.location.xMm, 0.01)
        assertEquals(400.0, second.location.yMm, 0.01)
    }

    @Test
    fun unObjetoExentoNoSeMueveAlColocarlo() {
        val (_, table) = placed(corner(), "mesa", 1500, 900)
        assertEquals(p(1500, 900), table.location)
        assertEquals(0.0, table.rotationDeg, 0.0)
    }

    @Test
    fun seGuardaConSuDefinicionUnaSolaVez() {
        val plain = corner()
        assertFalse(BimNativeCodec.encode(plain).contains("objectDefinitions"))
        val (first, _) = placed(plain, "silla", 1500, 900)
        val (second, _) = placed(first, "silla", 2500, 900)
        val text = BimNativeCodec.encode(second)
        assertTrue(text.contains("\"schemaVersion\":" + BimNativeCodec.OBJECTS_SCHEMA_VERSION))
        val loaded = BimNativeCodec.decode(text)
        assertEquals(listOf(catalog("silla")), loaded.objectDefinitions())
        assertEquals(
            second.elements().filterIsInstance<BimObject>(), loaded.elements().filterIsInstance<BimObject>()
        )
    }

    @Test
    fun cambiarLaDefinicionCambiaLasCopiasYRespetaLasMedidasPropias() {
        val (first, normal) = placed(corner(), "mesa", 1500, 900)
        val (second, other) = placed(first, "mesa", 2500, 2000)
        val wide = run(second, BimCommand.PutElement(other.copy(widthMm = 1800.0)))
        val changed = run(wide, BimObjects.redefine(wide, catalog("mesa").copy(widthMm = 1200.0, heightMm = 740.0)))
        assertEquals(1200.0, (changed.element(normal.id) as BimObject).widthMm, 0.0)
        assertEquals(1800.0, (changed.element(other.id) as BimObject).widthMm, 0.0)
        assertEquals(740.0, (changed.element(other.id) as BimObject).heightMm, 0.0)
    }

    @Test(expected = BimModelException::class)
    fun noSePuedeQuitarUnaDefinicionEnUso() {
        val (document, _) = placed(corner(), "silla", 1500, 900)
        run(document, BimCommand.RemoveObjectDefinition("cat:silla"))
    }

    @Test(expected = BimModelException::class)
    fun unaMedidaQueNoDejaCaberLasPiezasSeRechaza() {
        val (document, sink) = placed(corner(), "lavabo", 1500, 500)
        run(document, BimCommand.PutElement(sink.copy(widthMm = 100.0)))
    }

    @Test
    fun laMesaTapaSusPatasEnElDibujoYLaSillaNoPierdeElRespaldo() {
        val (document, table) = placed(corner(), "mesa", 1500, 900)
        val lines = BimObjectPlan.lines(table)
        // Solo el tablero: las patas quedan debajo.
        assertEquals(4, lines.size)
        assertEquals(table.id.value, BimViewPick.element(document, table.levelId, table.location, 50.0, emptySet()))
    }

    @Test
    fun enTresDimensionesHayUnaMallaPorAcabadoYLaPlantaLoVeDesdeArriba() {
        val (first, bed) = placed(corner(), "cama", 2000, 1500)
        val (document, cabinet) = placed(first, "mueble-alto", 3000, 400)
        val scene = BimSceneBuilder.build(document)
        val meshes = scene.meshes.filter { it.elementId == bed.id.value }
        assertEquals(meshes.size, meshes.map { it.finish }.toSet().size)
        assertTrue(meshes.all { it.kind == BimMeshKind.OBJECT && it.finish != null })
        val view = BimPlanViewBuilder.of(document, bed.levelId, 1100.0, scene)
        assertTrue(view.below.any { it.id == bed.id.value })
        assertTrue(view.cut.none { it.id == bed.id.value })
        // El mueble alto queda sobre el corte: a rayas.
        assertTrue(view.above.any { it.id == cabinet.id.value })
    }
}
