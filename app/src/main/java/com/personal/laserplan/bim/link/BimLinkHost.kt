package com.personal.laserplan.bim.link

import android.os.Handler
import android.os.Looper
import com.personal.laserplan.bim.presentation.applyExternal
import com.personal.laserplan.bim.project.BimProjectsViewModel
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import org.json.JSONArray
import org.json.JSONObject

/**
 * Atiende las consultas y órdenes de Claude sobre el proyecto abierto. Lee y escribe
 * en el hilo de la interfaz; el trabajo pesado se hace en el hilo que llama.
 */
class BimLinkHost(val projects: BimProjectsViewModel) {
    /** Proyectos de los que ya se guardó copia en esta conexión. */
    private val copied = HashSet<String>()

    /** Últimos lotes aplicados: si la red los repite, se contesta lo mismo sin aplicarlos otra vez. */
    private val done = LinkedHashMap<String, String>()

    /** Nueva conexión: la siguiente orden vuelve a guardar copia. */
    @Synchronized
    fun newSession() {
        copied.clear()
        done.clear()
    }

    /** Respuesta MCP a la consulta [tool]. */
    @Synchronized
    fun handle(tool: String, args: JSONObject): JSONObject = try {
        val project = onMain { snapshot() }
        if (tool == "modelar") model(project, args) else BimLinkQueries.answer(project, tool, args)
    } catch (failure: Exception) {
        BimLinkQueries.error(failure.message ?: "No se pudo responder.")
    }

    private fun snapshot(): BimLinkProject {
        val state = projects.editor.state
        check(state.storageError == null && !state.migrationRequired) { "El proyecto abierto no se puede leer." }
        return BimLinkProject(projects.current.name, state.document, state.cutHeightMm, projects.current.id)
    }

    private fun model(project: BimLinkProject, args: JSONObject): JSONObject {
        check(BimLink.canModify) {
            "En LaserPlan no está activado «Permitir que Claude modifique» (inicio → Claude)."
        }
        val batch = args.optString("lote").trim()
        require(batch.isNotEmpty()) { "Falta «lote»." }
        done["${project.id}/$batch"]?.let { return JSONObject(it) }
        val revision = (args.opt("revision") as? Number)?.toLong()
        require(revision == project.document.revision) {
            "El modelo está en la revisión ${project.document.revision}. Vuelve a leerlo y repite el lote."
        }
        val plan = BimLinkOrders.plan(
            project.document, requireNotNull(args.optJSONArray("ordenes")) { "Falta «ordenes»." }
        )
        var copy: String? = null
        val applied = onMain {
            check(projects.current.id == project.id) { "Se cambió de proyecto; no se ha cambiado nada." }
            if (project.id !in copied) {
                copy = projects.backupForClaude()
                copied += project.id
            }
            projects.editor.applyExternal(plan.command, revision!!)
        }
        val summary = JSONObject()
            .put("aplicado", true)
            .put("revision", applied)
            .put("creados", plan.created)
            .put("avisos", JSONArray(plan.notes))
        copy?.let { summary.put("copiaDeSeguridad", it) }
        val result = JSONObject().put(
            "content", JSONArray().put(JSONObject().put("type", "text").put("text", summary.toString()))
        )
        done["${project.id}/$batch"] = result.toString()
        if (done.size > KEPT) done.remove(done.keys.first())
        return result
    }

    /** Ejecuta [block] en el hilo de la interfaz y espera; si no llega a empezar, se anula. */
    private fun <T> onMain(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        val task = FutureTask(block)
        Handler(Looper.getMainLooper()).post(task)
        return try {
            task.get(WAIT_SECONDS, TimeUnit.SECONDS)
        } catch (failure: ExecutionException) {
            throw failure.cause ?: failure
        } catch (failure: TimeoutException) {
            // Anulada antes de empezar: no puede aplicarse después de haber dicho que no.
            if (task.cancel(false)) throw IllegalStateException("LaserPlan está ocupada; no se ha cambiado nada.")
            task.get()
        }
    }

    private companion object {
        const val WAIT_SECONDS = 20L
        const val KEPT = 20
    }
}
