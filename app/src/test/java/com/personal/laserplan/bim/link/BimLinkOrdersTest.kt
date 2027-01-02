package com.personal.laserplan.bim.link

import com.personal.laserplan.bim.project.BimProjectStore
import com.personal.laserplan.bim.project.BimProjectsViewModel
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimScene
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimMesh
import com.personal.laserplan.geometry.bim.BimObjectCatalog
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimStair
import java.nio.file.Files
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/** Órdenes de Claude: entran enteras o no entran, con copia y un solo «Deshacer». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BimLinkOrdersTest {
    @After
    fun off() = BimLink.allowModify(RuntimeEnvironment.getApplication(), false)

    private fun wall(ref: String, x1: Int, y1: Int, x2: Int, y2: Int) = JSONObject()
        .put("op", "muro").put("nivel", "Planta baja").put("ref", ref).put("grosorMm", 150)
        .put("inicio", JSONArray().put(x1).put(y1)).put("fin", JSONArray().put(x2).put(y2))

    /** Una habitación de 4 × 3 m con puerta, ventana y recinto. */
    private fun room(level: String) = JSONArray()
        .put(wall("s", 0, 0, 4000, 0))
        .put(wall("e", 4000, 0, 4000, 3000))
        .put(wall("n", 4000, 3000, 0, 3000))
        .put(wall("o", 0, 3000, 0, 0))
        .put(
            JSONObject().put("op", "hueco").put("clase", "puerta").put("tipo", "Puerta de paso 825")
                .put("muro", "s").put("desdeInicioMm", 500)
        )
        .put(
            JSONObject().put("op", "hueco").put("clase", "ventana").put("nivel", level)
                .put("centro", JSONArray().put(2000).put(3000))
                .put("anchoMm", 1200).put("altoMm", 1100).put("alfeizarMm", 1000)
        )
        .put(
            JSONObject().put("op", "recinto").put("nivel", level).put("nombre", "Salón")
                .put("punto", JSONArray().put(2000).put(1500))
        )

    private fun at(x: Int, y: Int) = JSONArray().put(x).put(y)

    private fun order(op: String, level: String) = JSONObject().put("op", op).put("nivel", level)

    private fun applied(document: BimDocument, orders: JSONArray) =
        BimCommandProcessor.execute(document, BimLinkOrders.plan(document, orders).command).document

    @Test
    fun acabadosCerrajeriaDesaguesYEjesSeCreanDesdeElChat() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().name
        val orders = room(level)
        for (i in 0..3) orders.getJSONObject(i).put("nivel", level)
        val house = applied(empty, orders)
        val done = applied(
            house,
            JSONArray()
                .put(order("falso_techo", level).put("punto", at(2000, 1500)))
                .put(order("alicatado", level).put("punto", at(2000, 1500)).put("alturaMm", 2100))
                .put(order("barandilla", level).put("inicio", at(0, 5000)).put("fin", at(3000, 5000)))
                .put(order("cancela", level).put("inicio", at(0, 6000)).put("fin", at(3000, 6000)))
                .put(
                    order("cubierta", level).put("punto", at(2000, 1500)).put("forma", "plana").put("petoMm", 500)
                )
                .put(order("desague", level).put("parte", "sumidero").put("punto", at(2000, 1500)))
                .put(order("desague", level).put("parte", "bajante").put("punto", at(2000, 1500)))
                .put(
                    JSONObject().put("op", "ejes").put("separacionesNumeros", JSONArray().put(4000))
                        .put("separacionesLetras", JSONArray().put(3000))
                )
        )
        val kinds = done.elements().map { it.javaClass.simpleName }.toSet()
        listOf("BimCeiling", "BimTiling", "BimRailing", "BimGate", "BimDrainage").forEach {
            assertTrue(it, it in kinds)
        }
        assertEquals(2, done.elements().count { it is com.personal.laserplan.geometry.bim.BimDrainage })
        assertEquals(4, com.personal.laserplan.geometry.bim.BimGridCommands.lines(done).size)
        // Una estancia no se alicata dos veces.
        assertThrows(IllegalArgumentException::class.java) {
            BimLinkOrders.plan(done, JSONArray().put(order("alicatado", level).put("punto", at(1000, 1000))))
        }
        val project = BimLinkProject("Prueba", done, 1200.0)
        val review = BimLinkQueries.answer(project, "revisar", JSONObject())
        assertTrue(review.toString().contains("comprueba"))
        val listed = BimLinkQueries.answer(project, "listar", JSONObject().put("nivel", level)).toString()
        listOf("falso techo", "alicatado", "barandilla", "cancela", "sumidero", "bajante").forEach {
            assertTrue(it, listed.contains(it))
        }
    }

    @Test
    fun unLoteCreaMurosUnidosHuecosYRecinto() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().name
        val orders = room(level)
        for (i in 0..3) orders.getJSONObject(i).put("nivel", level)
        val plan = BimLinkOrders.plan(empty, orders)
        val done = BimCommandProcessor.execute(empty, plan.command).document
        assertEquals(4, done.walls().size)
        assertEquals("Las esquinas comparten nodo", 4, done.nodes().size)
        assertEquals(
            listOf(BimOpeningType.DOOR, BimOpeningType.WINDOW), done.openings().map { it.type }.sortedBy { it.name }
        )
        val window = done.openings().single { it.type == BimOpeningType.WINDOW }
        assertEquals(1400.0, window.offsetFromStartMm, 0.001)
        assertEquals("Salón", done.spaces().single().name)
        assertEquals(7, plan.created.length())
    }

    @Test
    fun siUnaOrdenFallaSeDiceCualYNoSeCreaNada() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().name
        val orders = JSONArray()
            .put(wall("a", 0, 0, 1000, 0).put("nivel", level))
            .put(
                JSONObject().put("op", "hueco").put("clase", "paso").put("muro", "a")
                    .put("desdeInicioMm", 500).put("anchoMm", 900).put("altoMm", 2100)
            )
        val failure = assertThrows(IllegalArgumentException::class.java) { BimLinkOrders.plan(empty, orders) }
        assertTrue(failure.message!!, failure.message!!.startsWith("Orden 2 (hueco)"))
        assertEquals(0, empty.walls().size)
    }

    @Test
    fun hacePermisoRevisionCopiaYUnSoloDeshacer() {
        val projects = BimProjectsViewModel(BimProjectStore(Files.createTempDirectory("laserplan-link")))
        val host = BimLinkHost(projects)
        val document = projects.editor.state.document
        val level = document.levels().single().name
        val orders = JSONArray()
            .put(wall("a", 0, 0, 3000, 0).put("nivel", level))
            .put(wall("b", 3000, 0, 3000, 2000).put("nivel", level))
        val args = JSONObject().put("revision", document.revision).put("lote", "uno").put("ordenes", orders)

        assertTrue(host.handle("modelar", args).getBoolean("isError"))
        assertEquals(0, projects.editor.state.document.walls().size)

        BimLink.allowModify(RuntimeEnvironment.getApplication(), true)
        val answer = host.handle("modelar", args)
        assertTrue(answer.toString(), !answer.has("isError"))
        assertEquals(2, projects.editor.state.document.walls().size)
        assertTrue(projects.list().any { it.name.contains("antes de Claude") })
        // Repetido por la red: misma respuesta y sin muros de más.
        assertEquals(answer.toString(), host.handle("modelar", args).toString())
        assertEquals(2, projects.editor.state.document.walls().size)
        // Con una revisión vieja se rechaza.
        assertTrue(host.handle("modelar", JSONObject(args.toString()).put("lote", "dos")).getBoolean("isError"))

        projects.editor.undo()
        assertEquals(0, projects.editor.state.document.walls().size)
        projects.editor.shutdown()
    }

    private fun order(op: String, vararg pairs: Pair<String, Any>) =
        JSONObject().put("op", op).also { json -> pairs.forEach { json.put(it.first, it.second) } }

    private fun p(x: Int, y: Int) = JSONArray().put(x).put(y)

    @Test
    fun unaCasaPequenaConEstructuraCubiertaEscaleraYObjetos() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().name
        val orders = JSONArray()
        listOf(
            wall("s", 0, 0, 6000, 0), wall("e", 6000, 0, 6000, 5000), wall("n", 6000, 5000, 0, 5000),
            wall("o", 0, 5000, 0, 0)
        ).forEach { orders.put(it.put("nivel", level)) }
        orders.put(order("pilar", "nivel" to level, "punto" to p(0, 0), "tipo" to "Pilar 30×30", "ref" to "p1"))
        orders.put(order("pilar", "nivel" to level, "punto" to p(6000, 0), "ref" to "p2"))
        orders.put(order("viga", "nivel" to level, "inicio" to p(0, 0), "fin" to p(6000, 0), "cantoMm" to 400))
        orders.put(order("cimentacion", "zapataLadoMm" to 1200))
        orders.put(order("cubierta", "nivel" to level, "punto" to p(3000, 2500), "forma" to "plana", "petoMm" to 1000, "tipo" to "Azotea transitable"))
        orders.put(order("escalera", "nivel" to level, "punto" to p(1000, 1000), "trazado" to "recta", "direccionGrados" to 0))
        orders.put(order("objeto", "nivel" to level, "objeto" to BimObjectCatalog.all.first().name, "punto" to p(3000, 2500)))
        orders.put(order("mover_elemento", "elemento" to "p2", "dxMm" to -500, "dyMm" to 0))
        val plan = BimLinkOrders.plan(empty, orders)
        val done = BimCommandProcessor.execute(empty, plan.command).document
        val elements = done.elements()
        assertEquals(2, elements.filterIsInstance<BimColumn>().size)
        assertEquals(1, elements.filterIsInstance<BimBeam>().size)
        assertEquals(1, elements.filterIsInstance<BimRoof>().size)
        assertTrue("Con peto, albardilla", elements.filterIsInstance<BimRoof>().single().parapetFinish != null)
        assertEquals(1, elements.filterIsInstance<BimStair>().size)
        assertEquals(1, elements.filterIsInstance<BimObject>().size)
        assertEquals(1200.0, done.levels().single().foundation!!.footingSideMm, 0.001)
        assertTrue(elements.filterIsInstance<BimColumn>().any { it.location.xMm == 5500.0 })
    }

    @Test
    fun unForjadoSeCreaCambiaYBorraPorContorno() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().name
        val contour = JSONArray().put(p(0, 0)).put(p(4000, 0)).put(p(4000, 3000)).put(p(0, 3000))
        val orders = JSONArray()
            .put(order("forjado", "nivel" to level, "contorno" to contour, "ref" to "f"))
            .put(order("cambiar_forjado", "forjado" to "f", "grosorMm" to 250))
        val done = BimCommandProcessor.execute(empty, BimLinkOrders.plan(empty, orders).command).document
        assertEquals(250.0, done.slabs().single().thicknessMm, 0.001)
        val removed = BimLinkOrders.plan(done, JSONArray().put(order("borrar_forjado", "forjado" to "Forjado 1")))
        assertEquals(0, BimCommandProcessor.execute(done, removed.command).document.slabs().size)
    }

    @Test
    fun seVenLosPlanosLosAlzadosLaSeccionYEl3d() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().name
        val orders = JSONArray()
        listOf(
            wall("s", 0, 0, 5000, 0), wall("e", 5000, 0, 5000, 4000), wall("n", 5000, 4000, 0, 4000),
            wall("o", 0, 4000, 0, 0)
        ).forEach { orders.put(it.put("nivel", level)) }
        orders.put(order("pilar", "nivel" to level, "punto" to p(0, 0)))
        orders.put(order("cimentacion"  , "zapataLadoMm" to 1000, "zapataCantoMm" to 600))
        orders.put(order("cubierta", "nivel" to level, "punto" to p(2500, 2000), "petoMm" to 500))
        val done = BimCommandProcessor.execute(empty, BimLinkOrders.plan(empty, orders).command).document
        val project = BimLinkProject("Casa", done, 1200.0)
        val views = listOf(
            JSONObject().put("nivel", level),
            order("", "vista" to "estructura", "nivel" to level),
            order("", "vista" to "cimentacion"),
            order("", "vista" to "cubiertas"),
            order("", "vista" to "alzado", "lado" to "frontal"),
            order("", "vista" to "seccion", "desde" to p(-1000, 2000), "hasta" to p(6000, 2000)),
            order("", "vista" to "3d"),
            order("", "vista" to "3d", "ocultar" to JSONArray().put("cubierta"), "elevacionGrados" to 90),
            order("", "vista" to "3d", "centro" to JSONArray().put(0).put(0).put(2400), "radioMm" to 600),
            order("", "vista" to "seccion", "desde" to "[-1000, 2000]", "hasta" to "[6000, 2000]"),
            order("", "vista" to "3d", "ocultar" to "[\"cubierta\"]")
        )
        views.forEach { args ->
            val answer = BimLinkQueries.answer(project, "ver", args)
            assertTrue(args.toString() + " " + answer.toString().take(300), !answer.has("isError"))
            assertEquals("image", answer.getJSONArray("content").getJSONObject(0).getString("type"))
        }
    }

    @Test
    fun enEl3dLoDeDelanteTapaLoDeDetras() {
        fun square(id: String, kind: BimMeshKind, y: Double, half: Double) = BimMesh(
            id, kind,
            listOf(-half to -half, half to -half, half to half, -half to -half, half to half, -half to half)
                .map { (x, z) -> BimPoint3(x, y, z) }
        )
        // Mirando de frente, el ojo está en -y: el cuadrado pequeño de delante es la puerta.
        val scene = BimScene(
            listOf(square("a", BimMeshKind.DOOR, 0.0, 200.0), square("b", BimMeshKind.WALL, 500.0, 1000.0)),
            emptyList(), BimPoint3(-1000.0, 0.0, -1000.0), BimPoint3(1000.0, 500.0, 1000.0)
        )
        val picture = BimLinkImage3d.draw(scene, -90.0, 0.0)
        fun at(x: Int, y: Int) = picture.pixels[y * picture.width + x]
        val centre = at(picture.width / 2, picture.height / 2)
        val side = at(picture.width / 4, picture.height / 2)
        assertTrue(centre != side && side != -0x1)
    }
}
