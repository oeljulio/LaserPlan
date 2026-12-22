package com.personal.laserplan.bim.presentation

import androidx.lifecycle.ViewModel
import android.os.Handler
import android.os.Looper
import com.personal.laserplan.bim.data.BimDocumentStore
import com.personal.laserplan.bim.data.BimDocumentSource
import java.util.concurrent.Executors
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimModelException
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimVertexId
import com.personal.laserplan.geometry.bim.BimWallProperties
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

enum class BimEditorTool { SELECT, WALL }

data class BimEditorUiState(
    val document: BimDocument = BimDocument.empty(),
    val activeTool: BimEditorTool = BimEditorTool.SELECT,
    val pendingWallStart: BimPoint2? = null,
    val pendingWallStartVertexId: BimVertexId? = null,
    val selectedWallId: BimWallId? = null,
    val saveStatus: String = "Sin cambios guardados",
    val message: String? = "Activa «Muro» y toca dos puntos de la planta para crear una pared."
)

/**
 * Presentación MVVM de la primera rebanada del editor BIM.
 * Mantiene una única revisión del documento; la planta se deriva de ella.
 */
class BimEditorViewModel(private val documentStore: BimDocumentStore? = null) : ViewModel() {
    private val initialLoad = documentStore?.let { runCatching { it.load() } }
    private val saveExecutor = documentStore?.let {
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "LaserPlan-BIM-save").apply { isDaemon = true }
        }
    }
    private val mainHandler = documentStore?.let { Handler(Looper.getMainLooper()) }

    var state by mutableStateOf(
        BimEditorUiState(
            document = initialLoad?.getOrNull()?.document ?: BimDocument.empty(),
            message = initialLoad?.getOrNull()?.warning
                ?: initialLoad?.exceptionOrNull()?.let {
                    "No se pudo abrir el documento BIM: ${it.message}. No se sobrescribirán sus archivos."
                }
                ?: "Activa «Muro» y toca dos puntos de la planta para crear una pared.",
            saveStatus = when (initialLoad?.getOrNull()?.source) {
                BimDocumentSource.MAIN -> "Guardado recuperado"
                BimDocumentSource.BACKUP -> "Recuperado desde copia"
                BimDocumentSource.EMPTY -> "Documento nuevo"
                null -> if (initialLoad?.isFailure == true) "Error de recuperación" else "Sin almacenamiento"
            }
        )
    )
        private set

    fun activateTool(tool: BimEditorTool) {
        state = state.copy(
            activeTool = tool,
            pendingWallStart = null,
            pendingWallStartVertexId = null,
            message = if (tool == BimEditorTool.WALL) {
                "Toca el punto inicial del muro."
            } else {
                "Toca un muro para seleccionarlo."
            }
        )
    }

    fun onCanvasTap(point: BimPoint2, vertexId: BimVertexId? = null) {
        when (state.activeTool) {
            BimEditorTool.WALL -> addWallPoint(point, vertexId)
            BimEditorTool.SELECT -> selectWallAt(point)
        }
    }

    fun updateSelectedWall(lengthMm: Double, thicknessMm: Double, heightMm: Double) {
        val selectedId = state.selectedWallId ?: return
        try {
            val updated = state.document.updateWall(
                selectedId,
                BimWallProperties(lengthMm, thicknessMm, heightMm)
            )
            state = state.copy(
                document = updated,
                message = "Propiedades del muro actualizadas en la revisión " + updated.revision + "."
            )
            persist(updated)
        } catch (error: BimModelException) {
            state = state.copy(message = error.message ?: "No se pudo actualizar el muro.")
        }
    }

    private fun addWallPoint(point: BimPoint2, vertexId: BimVertexId?) {
        val start = state.pendingWallStart
        if (start == null) {
            state = state.copy(
                pendingWallStart = point,
                pendingWallStartVertexId = vertexId,
                selectedWallId = null,
                message = "Punto inicial definido. Toca el punto final."
            )
            return
        }

        try {
            val startVertexId = state.pendingWallStartVertexId
            val creation = if (startVertexId != null) {
                state.document.createWallFromVertex(startVertexId, point)
            } else {
                state.document.createWall(start, point)
            }
            state = state.copy(
                document = creation.document,
                activeTool = BimEditorTool.SELECT,
                pendingWallStart = null,
                pendingWallStartVertexId = null,
                selectedWallId = creation.wallId,
                message = "Muro creado. Puedes seleccionarlo y editar sus propiedades."
            )
            persist(creation.document)
        } catch (error: BimModelException) {
            state = state.copy(message = error.message ?: "No se pudo crear el muro.")
        }
    }


    /**
     * Cola serial de escrituras: las revisiones antiguas nunca sobrescriben
     * una revisión más reciente. Los resultados se publican en el hilo UI.
     */
    private fun persist(document: BimDocument) {
        val executor = saveExecutor ?: return
        val handler = mainHandler ?: return
        state = state.copy(saveStatus = "Guardando…")
        executor.execute {
            try {
                documentStore!!.save(document)
                handler.post {
                    if (state.document.revision == document.revision) {
                        state = state.copy(saveStatus = "Guardado · revisión ${document.revision}")
                    }
                }
            } catch (error: Exception) {
                handler.post {
                    if (state.document.revision == document.revision) {
                        state = state.copy(saveStatus = "Error al guardar: ${error.message}")
                    }
                }
            }
        }
    }

    override fun onCleared() {
        saveExecutor?.shutdown()
        super.onCleared()
    }

    private fun selectWallAt(point: BimPoint2) {
        val candidate = state.document.walls()
            .map { wall ->
                val start = state.document.vertex(wall.startVertexId)!!.position
                val end = state.document.vertex(wall.endVertexId)!!.position
                val distance = distanceToSegment(point, start, end)
                wall to distance
            }
            .filter { (wall, distance) ->
                distance <= max(250.0, wall.thicknessMm / 2.0 + 150.0)
            }
            .minByOrNull { it.second }
            ?.first

        state = state.copy(
            selectedWallId = candidate?.id,
            message = if (candidate == null) {
                "No hay ningún muro cerca del punto seleccionado."
            } else {
                "Muro seleccionado."
            }
        )
    }

    private fun distanceToSegment(
        point: BimPoint2,
        start: BimPoint2,
        end: BimPoint2
    ): Double {
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val lengthSquared = dx.pow(2) + dy.pow(2)
        if (lengthSquared <= 0.0) return point.distanceTo(start)
        val projection = (
            (point.xMm - start.xMm) * dx + (point.yMm - start.yMm) * dy
        ) / lengthSquared
        val t = projection.coerceIn(0.0, 1.0)
        val nearest = BimPoint2(start.xMm + t * dx, start.yMm + t * dy)
        return sqrt((point.xMm - nearest.xMm).pow(2) + (point.yMm - nearest.yMm).pow(2))
    }
}
