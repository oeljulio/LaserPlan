package com.personal.laserplan.bim.link

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWallEditorCommands
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import android.graphics.BitmapFactory
import android.util.Base64
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/** Consultas de Claude: dicen lo que hay en el modelo y no lo cambian. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BimLinkTest {
    private fun project(): BimLinkProject {
        val empty = BimDocument.empty()
        val level = empty.levels().single()
        val creation = BimWallEditorCommands.create(empty, level.id, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0))
        val document = BimCommandProcessor.execute(empty, creation.command).document
        return BimLinkProject("Prueba", document, 1200.0)
    }

    private fun BimLinkProject.ask(tool: String, args: JSONObject = JSONObject()) =
        BimLinkQueries.answer(this, tool, args)

    private fun JSONObject.item() = getJSONArray("content").getJSONObject(0)

    private fun JSONObject.data() = JSONObject(item().getString("text"))

    @Test
    fun siElBuzonNoRespondeSeUsaElPuenteYLuegoSeVuelve() {
        var now = 0L
        val routes = BimLinkRoutes(BimLinkRoutes.MAILBOX) { now }
        assertEquals(BimLinkRoutes.MAILBOX, routes.next())
        routes.failed()
        assertEquals(BimLinkRoutes.BRIDGE, routes.next())
        assertEquals(BimLinkRoutes.BRIDGE, routes.current())
        now += 11 * 60_000L
        assertEquals(BimLinkRoutes.MAILBOX, routes.next())
        // La clave de otro servidor no pasa por nuestro puente.
        val other = BimLinkRoutes("https://otro.example") { now }
        other.failed()
        assertEquals("https://otro.example", other.next())
    }

    @Test
    fun unFalloDeRedSeReintentaYUnaClaveRechazadaTermina() {
        var pings = 0
        var polls = 0
        var lost = 0
        var connected = 0
        val pauses = ArrayList<Long>()
        bimLinkServe(
            alive = { polls < 1 },
            ping = { if (++pings < 3) throw java.io.IOException("sin red") },
            poll = { polls++ },
            reached = { connected++ },
            lost = { lost++ },
            sleep = { pauses.add(it) }
        )
        assertEquals(listOf(3, 2, 1), listOf(pings, lost, connected))
        assertEquals(listOf(2_000L, 4_000L), pauses)
        org.junit.Assert.assertThrows(BimLinkRejected::class.java) {
            bimLinkServe({ true }, { throw BimLinkRejected("clave") }, {}, {}, {}, {})
        }
    }

    @Test
    fun estadoYListaDicenLasMedidasDelModelo() {
        val project = project()
        val level = project.document.levels().single()
        val state = project.ask("estado").data()
        assertEquals("Prueba", state.getString("proyecto"))
        assertEquals(project.document.revision, state.getLong("revision"))
        assertEquals(1, state.getJSONArray("niveles").getJSONObject(0).getInt("muros"))

        val list = project.ask("listar", JSONObject().put("nivel", level.name).put("que", "muros")).data()
        val wall = list.getJSONArray("muros").getJSONObject(0)
        assertEquals(4000.0, wall.getDouble("longitudEjeMm"), 0.0)
        assertEquals(project.document.walls().single().thicknessMm, wall.getDouble("grosorMm"), 0.0)
        assertTrue(!list.has("huecos"))
    }

    @Test
    fun verDevuelveUnaImagenDeLaPlanta() {
        val project = project()
        val answer = project.ask("ver", JSONObject().put("nivel", project.document.levels().single().id.value))
        assertTrue(answer.toString(), !answer.has("isError"))
        assertEquals("image/png", answer.item().getString("mimeType"))
        val bytes = Base64.decode(answer.item().getString("data"), Base64.NO_WRAP)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertTrue(bitmap.width > bitmap.height)
        assertTrue(maxOf(bitmap.width, bitmap.height) <= 1600)
    }

    @Test
    fun loQueNoExisteSeDiceSinInventar() {
        val project = project()
        val missing = project.ask("listar", JSONObject().put("nivel", "Ático"))
        assertTrue(missing.getBoolean("isError"))
        assertTrue(missing.item().getString("text").contains("Niveles:"))
        assertTrue(project.ask("borrar").getBoolean("isError"))
    }

    @Test
    fun soloSeAceptaUnaDireccionSegura() {
        assertEquals("https://x.workers.dev", BimLinkClient.normalize(" https://x.workers.dev/mcp/ "))
        assertNull(BimLinkClient.normalize("http://x.workers.dev"))
        assertNull(BimLinkClient.normalize("x.workers.dev"))
    }
}
