package com.personal.laserplan.bim.presentation

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.personal.laserplan.bim.session.BimDocumentSession
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimNumericOrigin
import com.personal.laserplan.geometry.bim.BimNumericParameterIds
import com.personal.laserplan.geometry.bim.BimParameterProvenance
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPlanProjection
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSnapEngine
import com.personal.laserplan.geometry.bim.BimSnapContext
import com.personal.laserplan.geometry.bim.BimSnapKind
import com.personal.laserplan.geometry.bim.BimSnapCandidate
import com.personal.laserplan.geometry.bim.BimSnapResult
import com.personal.laserplan.geometry.bim.BimAngularConstraint
import com.personal.laserplan.geometry.bim.derivation.BimCancellation
import com.personal.laserplan.geometry.bim.derivation.BimDerivationState
import com.personal.laserplan.geometry.bim.derivation.BimDerivationTarget
import com.personal.laserplan.geometry.bim.derivation.BimDerivationUsability
import com.personal.laserplan.geometry.bim.derivation.BimDerivationValue
import com.personal.laserplan.geometry.bim.BimWallEditorCommands
import com.personal.laserplan.geometry.bim.BimWallId
import java.nio.file.Path
import java.util.concurrent.Executors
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
    val snapEnabled: Boolean = true,
    val orthoEnabled: Boolean = false,
    val gridSnapEnabled: Boolean = false,
    val polarEnabled: Boolean = false,
    val polarStepDegrees: Double = 15.0,
    val gridSizeMm: Double = 100.0,
    val distanceInputMm: String = "",
    val snapCandidate: BimSnapCandidate? = null,
    val pendingWallStart: BimPoint2? = null,
    val pendingWallStartNodeId: BimNodeId? = null,
    val previewPoint: BimPoint2? = null,
    val selectedWallId: BimWallId? = null,
    val viewport: BimViewportTransform = BimViewportTransform(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val saveStatus: String = "Documento nuevo",
    val loadWarning: String? = null,
    val migrationRequired: Boolean = false,
    val storageError: String? = null,
    val message: String = "Activa Muro, toca el inicio y arrastra el extremo para previsualizar el muro."
)

/**
 * Adaptador MVVM de la sesión documental BIM-2.
 *
 * El coordinador de la sesión publica documento, historial y derivaciones. La
 * proyección y el almacenamiento trabajan en colas independientes; la vista solo
 * muestra la planta que el agregado declara consumible para la revisión vigente.
 */
class BimEditorViewModel(private val directory: Path) : ViewModel() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val projectionExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LaserPlan-BIM-projection").apply { isDaemon = true }
    }
    @Volatile private var closed = false

    private val session = BimDocumentSession.open(directory)
    private val initialDocument = session.initialDocument
    private val initialLevelId = initialDocument.levels().firstOrNull()?.id
        ?: BimLevelId("unavailable")

    /** Estado observado directamente por Compose. */
    var state by mutableStateOf(
        BimEditorUiState(
            document = initialDocument,
            activeLevelId = initialLevelId,
            loadWarning = session.loadWarning,
            migrationRequired = session.migrationRequired,
            storageError = session.storageError,
            saveStatus = if (session.storageError != null) {
                "Edición bloqueada"
            } else if (session.migrationRequired) {
                "Migración v1 requerida"
            } else when (session.loadSource) {
                com.personal.laserplan.geometry.persistence.BimNativeLoadSource.MAIN -> "Documento cargado"
                com.personal.laserplan.geometry.persistence.BimNativeLoadSource.BACKUP -> "Documento recuperado desde backup"
                com.personal.laserplan.geometry.persistence.BimNativeLoadSource.EMPTY -> "Documento nuevo"
                null -> "Edición bloqueada"
            },
            message = if (session.migrationRequired) {
                "Documento v1 en solo lectura. Confirma la migración a v2 para poder editar."
            } else session.loadWarning
                ?: session.storageError?.let {
                    "La carga está bloqueada. No se sobrescribirán los archivos existentes."
                }
                ?: "Activa Muro, toca el inicio y arrastra el extremo para previsualizar el muro."
        )
    )
        private set

    init {
        scheduleProjection()
    }

    /** Cambia la herramienta y descarta cualquier previsualización anterior. */
    fun setTool(tool: BimEditorTool) {
        state = state.copy(
            activeTool = tool,
            pendingWallStart = null,
            pendingWallStartNodeId = null,
            previewPoint = null,
            snapCandidate = null,
            distanceInputMm = "",
            message = if (tool == BimEditorTool.WALL) {
                "Toca el punto inicial; después arrastra el extremo para previsualizar o toca el punto final."
            } else {
                "Toca un muro para seleccionarlo."
            }
        )
    }

    /**
     * Resuelve un toque de pantalla contra el documento BIM y confirma el punto
     * mediante un comando. nodeId es una identidad explícita opcional; Snap
     * puede resolverla de forma determinista desde el propio documento.
     */
    fun onCanvasTap(
        point: BimPoint2,
        nodeId: BimNodeId? = null,
        hitToleranceMm: Double = 250.0,
        gridSizeMm: Double = state.gridSizeMm
    ) {
        if (state.storageError != null || state.migrationRequired) return
        if (state.activeTool == BimEditorTool.SELECT) {
            selectWallAt(point, hitToleranceMm)
            return
        }
        val resolved = resolveDrawingPoint(point, hitToleranceMm, gridSizeMm)
        val resolvedNodeId = resolved.candidate
            ?.takeIf { it.kind == BimSnapKind.NODE }
            ?.sourceIds?.singleOrNull()?.let(::BimNodeId) ?: nodeId
        val start = state.pendingWallStart
        if (start == null) {
            val resolvedStart = resolvedNodeId?.let { state.document.node(it)?.position } ?: resolved.point
            state = state.copy(
                pendingWallStart = resolvedStart,
                pendingWallStartNodeId = resolvedNodeId,
                previewPoint = resolvedStart,
                snapCandidate = resolved.candidate,
                selectedWallId = null,
                message = "Inicio definido. Arrastra el extremo y suelta para crear, o toca el punto final."
            )
            return
        }
        val distanceText = state.distanceInputMm.trim()
        if (distanceText.isNotEmpty()) {
            val distance = distanceText.replace(',', '.').toDoubleOrNull()
            if (distance == null || !distance.isFinite() || distance <= 0.0) {
                state = state.copy(message = "La longitud fija debe ser un número positivo y finito en mm.")
                return
            }
        }
        try {
            val finalPoint = applyDistanceInput(start, resolved.point)
            val finalNodeId = resolvedNodeId.takeIf { finalPoint == resolved.point }
            val creation = BimWallEditorCommands.create(
                document = state.document,
                levelId = state.activeLevelId,
                start = start,
                end = finalPoint,
                startNodeId = state.pendingWallStartNodeId,
                endNodeId = finalNodeId
            )
            val result = session.dispatch(creation.command, state.document.revision)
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

    /** Actualiza la previsualización temporal del extremo del muro en construcción. */
    fun updatePreviewPoint(
        point: BimPoint2?,
        toleranceMm: Double = 250.0,
        gridSizeMm: Double = state.gridSizeMm
    ) {
        val start = state.pendingWallStart
        if (state.activeTool != BimEditorTool.WALL || start == null) return
        if (point == null) {
            state = state.copy(previewPoint = null, snapCandidate = null)
            return
        }
        val resolved = resolveDrawingPoint(point, toleranceMm, gridSizeMm)
        val preview = applyDistanceInput(start, resolved.point)
        val marker = resolved.candidate.takeIf { preview == resolved.point }
        if (state.previewPoint != preview || state.snapCandidate != marker) {
            state = state.copy(previewPoint = preview, snapCandidate = marker)
        }
    }

    /** Activa/desactiva las capturas geométricas del documento BIM. */
    fun toggleSnap() { state = state.copy(snapEnabled = !state.snapEnabled, snapCandidate = null) }

    /** Activa/desactiva la restricción ortogonal de 90° y desactiva Polar. */
    fun toggleOrtho() { state = state.copy(orthoEnabled = !state.orthoEnabled, polarEnabled = false, snapCandidate = null) }

    /** Activa/desactiva la captura a la rejilla visible del viewport. */
    fun toggleGridSnap() { state = state.copy(gridSnapEnabled = !state.gridSnapEnabled, snapCandidate = null) }

    /** Activa/desactiva el rastreo polar y desactiva Orto. */
    fun togglePolar() { state = state.copy(polarEnabled = !state.polarEnabled, orthoEnabled = false, snapCandidate = null) }

    /** Rota el incremento polar por 15°, 30°, 45° y 90°. */
    fun cyclePolarStep() {
        val next = when (state.polarStepDegrees) {
            15.0 -> 30.0
            30.0 -> 45.0
            45.0 -> 90.0
            else -> 15.0
        }
        state = state.copy(polarStepDegrees = next, polarEnabled = true, orthoEnabled = false)
    }
    /** Actualiza la longitud fija temporal expresada en milímetros. */
    fun setDistanceInput(value: String) { state = state.copy(distanceInputMm = value) }

    private fun resolveDrawingPoint(
        point: BimPoint2,
        toleranceMm: Double,
        gridSizeMm: Double
    ): BimSnapResult {
        val enabled = buildSet {
            if (state.snapEnabled) addAll(setOf(
                BimSnapKind.NODE, BimSnapKind.VERTEX, BimSnapKind.ENDPOINT, BimSnapKind.DRAFTING_POINT,
                BimSnapKind.MIDPOINT, BimSnapKind.CENTER, BimSnapKind.QUADRANT,
                BimSnapKind.INTERSECTION, BimSnapKind.PERPENDICULAR, BimSnapKind.EXTENSION, BimSnapKind.PARALLEL
            ))
            if (state.polarEnabled) add(BimSnapKind.ALIGNMENT)
        }
        val raw = if (state.snapEnabled || state.gridSnapEnabled || state.polarEnabled) {
            BimSnapEngine.snap(
                state.document, state.activeLevelId, point, toleranceMm,
                BimSnapContext(
                    enabledKinds = enabled,
                    referencePoint = state.pendingWallStart,
                    gridEnabled = state.gridSnapEnabled,
                    gridMm = gridSizeMm,
                    alignmentAnglesDeg = if (state.polarEnabled) {
                        (0..<(360.0 / state.polarStepDegrees).toInt()).map { it * state.polarStepDegrees }
                    } else emptyList()
                )
            )
        } else BimSnapResult(point, null)
        return BimAngularConstraint.applyToSnap(
            state.pendingWallStart, raw, state.orthoEnabled,
            state.polarEnabled, state.polarStepDegrees
        )
    }

    private fun applyDistanceInput(start: BimPoint2, target: BimPoint2): BimPoint2 {
        val raw = state.distanceInputMm.trim().replace(',', '.').toDoubleOrNull() ?: return target
        if (!raw.isFinite() || raw <= 0.0) return target
        return BimAngularConstraint.withLength(start, target, raw)
    }

    /** Selecciona o deselecciona un muro por identidad BIM. */
    fun selectWall(id: BimWallId?) {
        state = state.copy(
            selectedWallId = id,
            message = if (id == null) "Sin selección." else "Muro seleccionado."
        )
    }

    /** Edita longitud, espesor y altura mediante un comando validado. */
    fun updateSelectedWall(
        lengthMm: Double,
        thicknessMm: Double,
        heightMm: Double,
        thicknessSourceDecimal: String?,
        heightSourceDecimal: String?
    ) {
        val selected = state.selectedWallId ?: return
        if (state.storageError != null || state.migrationRequired) return
        try {
            val commands = mutableListOf<BimCommand>(
                BimWallEditorCommands.updateProperties(
                    state.document, selected, lengthMm, thicknessMm, heightMm
                )
            )
            thicknessSourceDecimal?.let { source ->
                commands += BimCommand.PutParameterProvenance(BimParameterProvenance(
                    selected.value, BimNumericParameterIds.WALL_THICKNESS,
                    BimNumericOrigin.MANUAL, source.trim().replace(',', '.')
                ))
            }
            heightSourceDecimal?.let { source ->
                commands += BimCommand.PutParameterProvenance(BimParameterProvenance(
                    selected.value, BimNumericParameterIds.WALL_HEIGHT,
                    BimNumericOrigin.MANUAL, source.trim().replace(',', '.')
                ))
            }
            val command = BimCommand.Batch(commands)
            val result = session.dispatch(command, state.document.revision)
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
        if (state.storageError != null || state.migrationRequired) return
        try {
            val result = session.undo(state.document.revision) ?: return
            commitDocument(result.document, state.selectedWallId, "Cambio deshecho.")
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo deshacer.")
        }
    }

    /** Rehace la última operación deshecha. */
    fun redo() {
        if (state.storageError != null || state.migrationRequired) return
        try {
            val result = session.redo(state.document.revision) ?: return
            commitDocument(result.document, state.selectedWallId, "Cambio rehecho.")
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo rehacer.")
        }
    }

    /** Ejecuta la migración v1→v2 solo tras una acción explícita del usuario. */
    fun migrateToV2() {
        if (!state.migrationRequired || state.storageError != null) return
        try {
            val migrated = session.migrateToV2()
            state = state.copy(
                document = migrated,
                migrationRequired = false,
                loadWarning = null,
                selectedWallId = null,
                pendingWallStart = null,
                pendingWallStartNodeId = null,
                previewPoint = null,
                snapCandidate = null,
                canUndo = false,
                canRedo = false,
                hasUnsavedChanges = false,
                saveStatus = "Documento migrado a v2",
                message = "Migración completada. La copia v1 íntegra se conserva como backup.",
                projection = null,
                projectionRevision = null,
                projectionError = null
            )
            scheduleProjection()
        } catch (error: Exception) {
            state = state.copy(
                saveStatus = "Error de migración",
                message = error.message ?: "No se pudo completar la migración; el original se conserva."
            )
        }
    }

    /** Encola un guardado explícito del snapshot vigente. */
    fun saveNow() {
        if (state.storageError != null || state.migrationRequired) return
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
            previewPoint = null,
            snapCandidate = null,
            distanceInputMm = "",
            canUndo = session.canUndo(),
            canRedo = session.canRedo(),
            hasUnsavedChanges = true,
            saveStatus = "Cambios pendientes · revisión " + document.revision,
            message = message,
            projection = null,
            projectionRevision = null,
            projectionError = null
        )
        scheduleProjection()
        enqueueSave(document)
    }

    /** Solicita la planta vigente y la deriva fuera del hilo UI si hace falta. */
    private fun scheduleProjection() {
        val job = session.requestDerivation(BimDerivationTarget.planView(state.activeLevelId))
        showProjection()
        if (job == null) return
        projectionExecutor.execute {
            session.runDerivation(job, BimCancellation { closed })
            mainHandler.post { if (!closed) showProjection() }
        }
    }

    /** Refleja el agregado publicado; nunca conserva una planta de otra revisión. */
    private fun showProjection() {
        val published = session.published
        if (published.document !== state.document) return
        val target = BimDerivationTarget.planView(state.activeLevelId)
        val value = when (val usability = published.usability(target)) {
            is BimDerivationUsability.Usable -> usability.value
            is BimDerivationUsability.DiagnosticOnly -> usability.value
            is BimDerivationUsability.Unavailable -> null
        }
        val projection = (value as? BimDerivationValue.Plan)?.projection
        state = state.copy(
            projection = projection,
            // La planta reutilizada conserva su revisión de cálculo; esta es la vigente.
            projectionRevision = projection?.let { published.document.revision },
            projectionError = (published.derivation(target) as? BimDerivationState.Failed)?.diagnostic?.message
        )
    }

    /** Encola el snapshot en el escritor FIFO propiedad de la sesión documental. */
    private fun enqueueSave(document: BimDocument) {
        state = state.copy(saveStatus = "Guardando · revisión " + document.revision)
        session.saveAsync(document) { revision, failure ->
            mainHandler.post {
                if (closed || state.document.id != document.id) return@post
                if (failure == null) {
                    if (state.document.revision == revision) {
                        state = state.copy(
                            hasUnsavedChanges = false,
                            saveStatus = "Guardado · revisión " + revision
                        )
                    }
                } else if (state.document.revision == revision) {
                    state = state.copy(
                        hasUnsavedChanges = true,
                        saveStatus = "Error al guardar · revisión " + revision + ": " +
                            (failure.message ?: "error desconocido")
                    )
                }
            }
        }
    }

    override fun onCleared() {
        closed = true
        projectionExecutor.shutdown()
        session.close()
        super.onCleared()
    }
}
