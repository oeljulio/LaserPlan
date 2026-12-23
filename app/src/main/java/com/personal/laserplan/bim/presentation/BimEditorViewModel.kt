package com.personal.laserplan.bim.presentation

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.personal.laserplan.geometry.bim.BimCommandHistory
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPlanProjection
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimWallEditorCommands
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import com.personal.laserplan.geometry.persistence.BimNativeLoadSource
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.sqrt

/** Herramienta activa del editor de planta BIM. */
enum class BimEditorTool { SELECT, WALL }

/** Estado inmutable de presentación; no contiene un segundo modelo editable. */
data class BimEditorUiState(
    val document: BimDocument,
    val activeLevelId: BimLevelId,
    val projection: BimPlanProjection? = null,
    val projectionError: String? = null,
    val projectionRevision: Long? = null,
    val activeTool: BimEditorTool = BimEditorTool.SELECT,
    val pendingWallStart: BimPoint2? = null,
    val pendingWallStartNodeId: BimNodeId? = null,
    val selectedWallId: BimWallId? = null,
    val viewport: BimViewportTransform = BimViewportTransform(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val saveStatus: String = "Documento nuevo",
    val loadWarning: String? = null,
    val storageError: String? = null,
    val message: String = "Activa Muro y toca dos puntos para crear un muro BIM."
)

/**
 * Adaptador MVVM de la sesión documental BIM-2.
 *
 * El historial serializa los comandos sobre un único snapshot. La proyección
 * y el almacenamiento trabajan en colas independientes; cada resultado de
 * proyección se publica solo si conserva documento, revisión y nivel vigentes.
 */
class BimEditorViewModel(private val directory: Path) : ViewModel() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val projectionExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LaserPlan-BIM-projection").apply { isDaemon = true }
    }
    private val saveExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LaserPlan-BIM-save").apply { isDaemon = true }
    }
    private val projectionGeneration = AtomicLong(0L)
    @Volatile private var closed = false

    private val loadResult = runCatching { BimNativeFileStore.load(directory) }
    private val initialDocument = loadResult.getOrNull()?.document ?: BimDocument.empty()
    private var history = BimCommandHistory(initialDocument)
    private val initialLevelError = if (initialDocument.levels().isEmpty()) {
        "El documento BIM no contiene niveles; la edición queda bloqueada."
    } else null
    private val initialLevelId = initialDocument.levels().firstOrNull()?.id
        ?: BimLevelId("unavailable")

    /** Estado observado directamente por Compose. */
    var state by mutableStateOf(
        BimEditorUiState(
            document = initialDocument,
            activeLevelId = initialLevelId,
            loadWarning = loadResult.getOrNull()?.warning,
            storageError = loadResult.exceptionOrNull()?.let {
                it.message ?: "No se pudo abrir el documento BIM."
            } ?: initialLevelError,
            saveStatus = if (loadResult.isFailure || initialLevelError != null) {
                "Edición bloqueada"
            } else when (loadResult.getOrNull()?.source) {
                BimNativeLoadSource.MAIN -> "Documento cargado"
                BimNativeLoadSource.BACKUP -> "Documento recuperado desde backup"
                BimNativeLoadSource.EMPTY -> "Documento nuevo"
                null -> "Edición bloqueada"
            },
            message = loadResult.getOrNull()?.warning
                ?: loadResult.exceptionOrNull()?.let {
                    "La carga falló. No se sobrescribirán los archivos existentes."
                }
                ?: initialLevelError
                ?: "Activa Muro y toca dos puntos para crear un muro BIM."
        )
    )
        private set

    init {
        scheduleProjection(initialDocument, initialLevelId)
    }

    /** Cambia la herramienta y descarta cualquier previsualización anterior. */
    fun setTool(tool: BimEditorTool) {
        state = state.copy(
            activeTool = tool,
            pendingWallStart = null,
            pendingWallStartNodeId = null,
            message = if (tool == BimEditorTool.WALL) {
                "Toca el punto inicial del muro."
            } else {
                "Toca un muro para seleccionarlo."
            }
        )
    }

    /**
     * Recibe un punto convertido desde el viewport. nodeId solo se informa
     * cuando el usuario ha tocado explícitamente un nodo existente.
     */
    fun onCanvasTap(
        point: BimPoint2,
        nodeId: BimNodeId? = null,
        hitToleranceMm: Double = 250.0
    ) {
        if (state.storageError != null) return
        if (state.activeTool == BimEditorTool.SELECT) {
            selectWallAt(point, hitToleranceMm)
            return
        }
        val start = state.pendingWallStart
        if (start == null) {
            state = state.copy(
                pendingWallStart = point,
                pendingWallStartNodeId = nodeId,
                selectedWallId = null,
                message = "Punto inicial definido. Toca el punto final."
            )
            return
        }
        try {
            val creation = BimWallEditorCommands.create(
                document = state.document,
                levelId = state.activeLevelId,
                start = start,
                end = point,
                startNodeId = state.pendingWallStartNodeId,
                endNodeId = nodeId
            )
            val result = history.execute(creation.command)
            commitDocument(
                result.document,
                selectedWallId = creation.wallId,
                message = "Muro creado en la revisión " + result.document.revision + "."
            )
            state = state.copy(activeTool = BimEditorTool.SELECT)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo crear el muro.")
        }
    }

    /** Publica un mensaje de validación de la interfaz sin tocar el documento. */
    fun showMessage(message: String) {
        state = state.copy(message = message)
    }

    /** Selecciona o deselecciona un muro por identidad BIM. */
    fun selectWall(id: BimWallId?) {
        state = state.copy(
            selectedWallId = id,
            message = if (id == null) "Sin selección." else "Muro seleccionado."
        )
    }

    /** Edita longitud, espesor y altura mediante un comando validado. */
    fun updateSelectedWall(lengthMm: Double, thicknessMm: Double, heightMm: Double) {
        val selected = state.selectedWallId ?: return
        if (state.storageError != null) return
        try {
            val command = BimWallEditorCommands.updateProperties(
                state.document, selected, lengthMm, thicknessMm, heightMm
            )
            val result = history.execute(command)
            commitDocument(
                result.document,
                selectedWallId = selected,
                message = "Propiedades aplicadas en la revisión " + result.document.revision + "."
            )
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudieron aplicar las propiedades.")
        }
    }

    /** Deshace la última operación como una revisión compensatoria nueva. */
    fun undo() {
        if (state.storageError != null) return
        val result = history.undo() ?: return
        commitDocument(result.document, state.selectedWallId, "Cambio deshecho.")
    }

    /** Rehace la última operación deshecha. */
    fun redo() {
        if (state.storageError != null) return
        val result = history.redo() ?: return
        commitDocument(result.document, state.selectedWallId, "Cambio rehecho.")
    }

    /** Encola un guardado explícito del snapshot vigente. */
    fun saveNow() {
        if (state.storageError != null) return
        enqueueSave(state.document)
    }

    /** Actualiza la cámara sin modificar el documento ni su revisión. */
    fun transformViewport(
        zoomChange: Double,
        panXpx: Double,
        panYpx: Double,
        centroidXpx: Double,
        centroidYpx: Double
    ) {
        state = state.copy(
            viewport = state.viewport.transformed(
                zoomChange, panXpx, panYpx, centroidXpx, centroidYpx
            )
        )
    }

    /** Encuadra los nodos del nivel activo dentro del área útil del Canvas. */
    fun fitViewport(widthPx: Double, heightPx: Double, paddingPx: Double) {
        val points = state.document.nodes()
            .filter { it.levelId == state.activeLevelId }
            .map { it.position }
        if (points.isEmpty()) {
            state = state.copy(viewport = BimViewportTransform())
            return
        }
        state = state.copy(
            viewport = BimViewportTransform.fitToBounds(
                points.minOf { it.xMm }, points.minOf { it.yMm },
                points.maxOf { it.xMm }, points.maxOf { it.yMm },
                widthPx, heightPx, paddingPx
            )
        )
    }

    private fun selectWallAt(point: BimPoint2, hitToleranceMm: Double) {
        val candidate = state.document.walls()
            .filter { it.levelId == state.activeLevelId }
            .mapNotNull { wall ->
                val start = state.document.node(wall.startNodeId)?.position ?: return@mapNotNull null
                val end = state.document.node(wall.endNodeId)?.position ?: return@mapNotNull null
                val distance = distanceToSegment(point, start, end)
                wall to distance
            }
            .filter { (wall, distance) -> distance <= wall.thicknessMm / 2.0 + hitToleranceMm }
            .minByOrNull { it.second }
            ?.first
        selectWall(candidate?.id)
    }

    private fun distanceToSegment(point: BimPoint2, start: BimPoint2, end: BimPoint2): Double {
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared <= 0.0) return point.distanceTo(start)
        val t = (((point.xMm - start.xMm) * dx + (point.yMm - start.yMm) * dy) /
            lengthSquared).coerceIn(0.0, 1.0)
        val nearestX = start.xMm + t * dx
        val nearestY = start.yMm + t * dy
        val deltaX = point.xMm - nearestX
        val deltaY = point.yMm - nearestY
        return sqrt(deltaX * deltaX + deltaY * deltaY)
    }

    private fun commitDocument(
        document: BimDocument,
        selectedWallId: BimWallId?,
        message: String
    ) {
        state = state.copy(
            document = document,
            selectedWallId = selectedWallId?.takeIf { document.wall(it) != null },
            pendingWallStart = null,
            pendingWallStartNodeId = null,
            canUndo = history.canUndo(),
            canRedo = history.canRedo(),
            hasUnsavedChanges = true,
            saveStatus = "Cambios pendientes · revisión " + document.revision,
            message = message,
            projection = null,
            projectionRevision = null,
            projectionError = null
        )
        scheduleProjection(document, state.activeLevelId)
        enqueueSave(document)
    }

    /** Deriva fuera del hilo UI y descarta respuestas obsoletas por generación/revisión. */
    private fun scheduleProjection(document: BimDocument, levelId: BimLevelId) {
        val generation = projectionGeneration.incrementAndGet()
        projectionExecutor.execute {
            val outcome = BimPlanProjector.project(document, levelId)
            mainHandler.post {
                if (closed || generation != projectionGeneration.get()) return@post
                if (state.document.id != document.id ||
                    state.document.revision != document.revision ||
                    state.activeLevelId != levelId
                ) return@post
                when (outcome) {
                    is BimProjectionOutcome.Success -> state = state.copy(
                        projection = outcome.projection,
                        projectionRevision = outcome.projection.sourceRevision,
                        projectionError = null
                    )
                    is BimProjectionOutcome.Failure -> state = state.copy(
                        projection = null,
                        projectionRevision = null,
                        projectionError = outcome.diagnostic.message
                    )
                }
            }
        }
    }

    /** Un único escritor FIFO evita que una revisión antigua sobrescriba otra posterior. */
    private fun enqueueSave(document: BimDocument) {
        state = state.copy(saveStatus = "Guardando · revisión " + document.revision)
        saveExecutor.execute {
            val failure = runCatching { BimNativeFileStore.save(directory, document) }.exceptionOrNull()
            mainHandler.post {
                if (closed || state.document.id != document.id) return@post
                if (failure == null) {
                    if (state.document.revision == document.revision) {
                        state = state.copy(
                            hasUnsavedChanges = false,
                            saveStatus = "Guardado · revisión " + document.revision
                        )
                    }
                } else if (state.document.revision == document.revision) {
                    state = state.copy(
                        hasUnsavedChanges = true,
                        saveStatus = "Error al guardar · revisión " + document.revision + ": " +
                            (failure.message ?: "error desconocido")
                    )
                }
            }
        }
    }

    override fun onCleared() {
        closed = true
        projectionGeneration.incrementAndGet()
        projectionExecutor.shutdown()
        saveExecutor.shutdown()
        super.onCleared()
    }
}
