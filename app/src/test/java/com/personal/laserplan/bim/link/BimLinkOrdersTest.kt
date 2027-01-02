package com.personal.laserplan.bim.link

import com.personal.laserplan.bim.project.BimProjectStore
import com.personal.laserplan.bim.project.BimProjectsViewModel
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimOpeningType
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

/** Órdenes de Claude: entran enteras o no entran, con copia y un solo «Deshacer». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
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

    @Test
    fun unLoteCreaMurosUnidosHuecosYRecinto() {
        val empty = BimDocument.empty()
        val level = empty.levels().single().name
        val orders = room(level)
        for (i in 0..3) orders.getJSONObject(i).put("nivel", level)
        val plan = BimLinkOrders.plan(empty, orders)
        val done = com.personal.laserplan.geometry.bim.BimCommandProcessor.execute(empty, plan.command).document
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
}
