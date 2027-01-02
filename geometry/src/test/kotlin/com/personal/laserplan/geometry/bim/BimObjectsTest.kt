package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertNotNull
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
        val (_, unit) = placed(corner(), "mueble-bajo", 460, 420)
        // Cara a 100 del eje y 600 de fondo; lado izquierdo contra el otro muro.
        assertEquals(400.0, unit.location.yMm, 0.01)
        assertEquals(400.0, unit.location.xMm, 0.01)
        assertEquals(180.0, unit.rotationDeg, 0.01)
    }

    @Test
    fun dosMueblesSeguidosQuedanPegados() {
        val (first, _) = placed(corner(), "mueble-bajo", 460, 420)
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

    private fun part(
        shape: BimPartShape, x: BimSpan, y: BimSpan, z: BimSpan, void: Boolean = false,
        profile: List<BimProfilePoint> = emptyList()
    ) = BimObjectPart("p", shape, x, y, z, BimPartFinish.WOOD, void, profile)

    private fun all() = BimSpan(BimAnchor.STRETCH, 0.0, 0.0)

    private fun block(vararg parts: BimObjectPart, parameters: List<BimParameter> = emptyList()) = BimObjectDefinition(
        "obj:prueba", "Prueba", BimObjectCategory.OTHER, BimObjectMount.FLOOR, 1000.0, 800.0, 500.0, 0.0,
        parts.toList(), parameters = parameters
    )

    private fun solids(definition: BimObjectDefinition) =
        BimObjects.localSolids(definition, definition.widthMm, definition.depthMm, definition.heightMm)

    /** Volumen encerrado por los triángulos: solo cuadra si la piel está cerrada y mira afuera. */
    private fun volume(solid: BimObjectSolid) = solid.triangles.chunked(3).sumOf { (a, b, c) ->
        (a.xMm * (b.yMm * c.zMm - b.zMm * c.yMm) - a.yMm * (b.xMm * c.zMm - b.zMm * c.xMm) +
            a.zMm * (b.xMm * c.yMm - b.yMm * c.xMm)) / 6.0
    }

    @Test
    fun unHuecoVaciaDeVerdadLoQueVaAntes() {
        val hole = part(
            BimPartShape.BOX, BimSpan(BimAnchor.CENTER, 0.0, 400.0), BimSpan(BimAnchor.CENTER, 0.0, 300.0),
            BimSpan(BimAnchor.END, 0.0, 200.0), void = true
        )
        val cut = solids(block(part(BimPartShape.BOX, all(), all(), all()), hole)).single()
        assertEquals(1000.0 * 800 * 500 - 400.0 * 300 * 200, volume(cut), 1000.0)
        // Un hueco puesto antes que la pieza no la toca.
        val whole = solids(block(hole, part(BimPartShape.BOX, all(), all(), all()))).single()
        assertEquals(1000.0 * 800 * 500, volume(whole), 1.0)
    }

    @Test
    fun unHuecoQueAtraviesaYOtroTumbadoDejanElVolumenJusto() {
        val through = part(
            BimPartShape.BOX, BimSpan(BimAnchor.START, 100.0, 200.0), BimSpan(BimAnchor.START, -50.0, 900.0),
            BimSpan(BimAnchor.START, 100.0, 200.0), void = true
        )
        val cut = solids(block(part(BimPartShape.BOX, all(), all(), all()), through)).single()
        assertEquals(1000.0 * 800 * 500 - 200.0 * 800 * 200, volume(cut), 1000.0)
        val lying = solids(block(part(BimPartShape.CYLINDER_X, all(), all(), all()))).single()
        assertEquals(1000.0, lying.triangles.maxOf { it.xMm } - lying.triangles.minOf { it.xMm }, 0.01)
        assertEquals(Math.PI * 400 * 250 * 1000, volume(lying), 0.01 * Math.PI * 400 * 250 * 1000)
    }

    @Test
    fun unContornoEnEleSeRellenaBienYUnoCruzadoSeRechaza() {
        fun at(u: Double, v: Double) = BimProfilePoint(u, v)
        val corner = listOf(at(0.0, 0.0), at(1.0, 0.0), at(1.0, 0.5), at(0.5, 0.5), at(0.5, 1.0), at(0.0, 1.0))
        val shape = block(part(BimPartShape.PROFILE, all(), all(), all(), profile = corner))
        assertNull(BimObjects.problem(shape))
        assertEquals(1000.0 * 800 * 500 * 0.75, volume(solids(shape).single()), 1000.0)
        val crossed = listOf(at(0.0, 0.0), at(1.0, 1.0), at(1.0, 0.0), at(0.0, 1.0))
        assertNotNull(BimObjects.problem(block(part(BimPartShape.PROFILE, all(), all(), all(), profile = crossed))))
        val round = corner.map { it.copy(smooth = true) }
        assertTrue(BimObjects.outlinePreview(round).size > corner.size)
    }

    @Test
    fun lasFormulasSiguenALasMedidas() {
        assertEquals(470.0, BimFormula.evaluate("Ancho/2 - grueso * 2", mapOf("ancho" to 1000.0, "grueso" to 15.0)), 0.001)
        assertEquals(30.0, BimFormula.evaluate("max(10; min(30; 80))", emptyMap()), 0.001)
        assertTrue(runCatching { BimFormula.evaluate("largo + 1", emptyMap()) }.isFailure)
        assertTrue(runCatching { BimFormula.evaluate("1 / 0", emptyMap()) }.isFailure)
        val board = part(
            BimPartShape.BOX, all(), all(), BimSpan(BimAnchor.START, 0.0, 1.0, bFormula = "grueso * 2")
        )
        val definition = block(board, parameters = listOf(BimParameter("grueso", 20.0)))
        assertEquals(40.0, solids(definition).single().triangles.maxOf { it.zMm }, 0.01)
        assertEquals(
            60.0, BimObjects.localSolids(definition, 1000.0, 800.0, 500.0, mapOf("grueso" to 30.0))
                .single().triangles.maxOf { it.zMm }, 0.01
        )
        val wrong = block(board.copy(z = BimSpan(BimAnchor.START, 0.0, 1.0, bFormula = "nada")))
        assertNotNull(BimObjects.problem(wrong))
    }

    @Test
    fun loNuevoSeGuardaYSeVuelveALeer() {
        val definition = block(
            part(BimPartShape.PROFILE_FRONT, all(), all(), all(), profile = listOf(
                BimProfilePoint(0.0, 0.0), BimProfilePoint(1.0, 0.0), BimProfilePoint(0.5, 1.0, true)
            )),
            part(BimPartShape.CYLINDER_Y, all(), all(), BimSpan(BimAnchor.START, 0.0, 100.0, "grueso"), void = true),
            parameters = listOf(BimParameter("grueso", 20.0))
        ).copy(types = listOf(BimObjectType("a", 1000.0, 800.0, 500.0, mapOf("grueso" to 25.0))))
        val empty = corner()
        val level = empty.levels().single().id
        val piece = BimObjects.create(empty, definition, level, p(2000, 2000), 0.0).copy(values = mapOf("grueso" to 30.0))
        val document = run(empty, BimObjects.place(empty, piece))
        val loaded = BimNativeCodec.decode(BimNativeCodec.encode(document))
        assertEquals(listOf(definition), loaded.objectDefinitions())
        assertEquals(piece, loaded.element(piece.id))
    }

    @Test
    fun alMoverLosMurosElObjetoApoyadoVaConEllos() {
        val (first, unit) = placed(corner(), "mueble-bajo", 460, 420)
        val level = first.levels().single().id
        fun node(id: String, x: Int, y: Int) = BimCommand.PutNode(BimNode(BimNodeId(id), level, p(x, y)))
        // El muro trasero baja medio metro: el mueble baja con él.
        val down = run(first, BimCommand.Batch(listOf(
            node("o", 0, -500), node("a", 4000, -500)
        )))
        assertEquals(-100.0, (down.element(unit.id) as BimObject).location.yMm, 0.01)
        // El muro del costado se separa 30 cm: el mueble sigue en el rincón.
        val side = run(first, BimCommand.Batch(listOf(node("o", -300, 0), node("b", -300, 3000))))
        assertEquals(100.0, (side.element(unit.id) as BimObject).location.xMm, 0.01)
        assertEquals(400.0, (side.element(unit.id) as BimObject).location.yMm, 0.01)
        // Alargar el muro no lo mueve.
        val longer = run(first, node("a", 5000, 0))
        assertEquals(unit.location, (longer.element(unit.id) as BimObject).location)
    }
}
