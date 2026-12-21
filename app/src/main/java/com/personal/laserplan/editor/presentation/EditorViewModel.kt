package com.personal.laserplan.editor.presentation

import androidx.lifecycle.ViewModel
import com.personal.laserplan.editor.DecimalInput
import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.editor.pluralEditorMessage
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.InteractionTolerances
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.ToolCategory
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.editor.isModifyMode
import com.personal.laserplan.editor.isSelectionMode
import com.personal.laserplan.editor.isTransformMode
import com.personal.laserplan.editor.selectedIds
import com.personal.laserplan.editor.selectionForId
import com.personal.laserplan.editor.selectionFromIds
import com.personal.laserplan.editor.navigation.ContextActionId
import com.personal.laserplan.editor.navigation.EditorToolCatalog
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.navigation.ToolActivation
import com.personal.laserplan.editor.navigation.ToolAvailability
import com.personal.laserplan.editor.application.AddExteriorDimensionsUseCase
import com.personal.laserplan.editor.application.AddOpeningUseCase
import com.personal.laserplan.editor.application.CreateCircleUseCase
import com.personal.laserplan.editor.application.CreateDimensionUseCase
import com.personal.laserplan.editor.application.FlipDimensionSideUseCase
import com.personal.laserplan.editor.application.UpdateDimensionOffsetUseCase
import com.personal.laserplan.editor.application.UpdateDimensionTierUseCase
import com.personal.laserplan.editor.application.UpdateLevelUseCase
import com.personal.laserplan.editor.application.CreateGeometricRectangleUseCase
import com.personal.laserplan.editor.application.CreateLayerUseCase
import com.personal.laserplan.editor.application.CreateLevelUseCase
import com.personal.laserplan.editor.application.CreateMaterialUseCase
import com.personal.laserplan.editor.application.CreateRectangleUseCase
import com.personal.laserplan.editor.application.DeleteLayerUseCase
import com.personal.laserplan.editor.application.DeleteMaterialUseCase
import com.personal.laserplan.editor.application.SetElementLayerUseCase
import com.personal.laserplan.editor.application.SetElementMaterialUseCase
import com.personal.laserplan.editor.application.SetElementVisibilityUseCase
import com.personal.laserplan.editor.application.UpdateLayerUseCase
import com.personal.laserplan.editor.application.UpdateMaterialUseCase
import com.personal.laserplan.editor.application.CreateSegmentUseCase
import com.personal.laserplan.editor.application.CreateRoomFromPointUseCase
import com.personal.laserplan.editor.application.CopySelectionUseCase
import com.personal.laserplan.editor.application.CreateWallBetweenUseCase
import com.personal.laserplan.editor.application.DeleteElementUseCase
import com.personal.laserplan.editor.application.ExtendElementUseCase
import com.personal.laserplan.editor.application.MirrorSelectionUseCase
import com.personal.laserplan.editor.application.MoveSelectionUseCase
import com.personal.laserplan.editor.application.OffsetElementUseCase
import com.personal.laserplan.editor.application.RotateSelectionUseCase
import com.personal.laserplan.editor.application.TrimElementUseCase
import com.personal.laserplan.editor.application.DeleteLevelUseCase
import com.personal.laserplan.editor.application.EditHistory
import com.personal.laserplan.editor.application.EditRecorder
import com.personal.laserplan.editor.application.FlipOpeningFaceUseCase
import com.personal.laserplan.editor.application.MoveVertexUseCase
import com.personal.laserplan.editor.application.PreviewRoomAtUseCase
import com.personal.laserplan.editor.application.RedoUseCase
import com.personal.laserplan.editor.application.ReorderLevelUseCase
import com.personal.laserplan.editor.application.RenameRoomUseCase
import com.personal.laserplan.editor.application.ReverseWallUseCase
import com.personal.laserplan.editor.application.SetCircleCenterUseCase
import com.personal.laserplan.editor.application.SetCircleFillUseCase
import com.personal.laserplan.editor.application.SetCircleRadiusUseCase
import com.personal.laserplan.editor.application.SetRectangleFillUseCase
import com.personal.laserplan.editor.application.SetOpeningDoorHingeUseCase
import com.personal.laserplan.editor.application.SetOpeningDoorSwingUseCase
import com.personal.laserplan.editor.application.SetOpeningFrameDepthUseCase
import com.personal.laserplan.editor.application.SetOpeningHeightUseCase
import com.personal.laserplan.editor.application.SetOpeningOffsetUseCase
import com.personal.laserplan.editor.application.SetOpeningWidthUseCase
import com.personal.laserplan.editor.application.SetWallAngleUseCase
import com.personal.laserplan.editor.application.SetWallHeightUseCase
import com.personal.laserplan.editor.application.SetWallLengthUseCase
import com.personal.laserplan.editor.application.SetWallPositionUseCase
import com.personal.laserplan.editor.application.SetWallThicknessUseCase
import com.personal.laserplan.editor.application.SplitWallUseCase
import com.personal.laserplan.editor.application.UndoUseCase
import com.personal.laserplan.editor.application.UpdateRoomUseCase
import com.personal.laserplan.editor.toSelection
import com.personal.laserplan.geometry.BoundingBox
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionAnchorResolution
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.DimensionPlanner
import com.personal.laserplan.geometry.DimensionResolutionStatus
import com.personal.laserplan.geometry.DimensionResolver
import com.personal.laserplan.geometry.DimensionValidation
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.ElementStylePolicy
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.InvalidGeometryException
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.LinearEndpoint
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallAnchor
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallCutCache
import com.personal.laserplan.geometry.WallCutGeometry
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallJoinCache
import com.personal.laserplan.geometry.WallJoinSnapshot
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.project.ProjectLibrary
import com.personal.laserplan.project.ProjectLoadResult
import com.personal.laserplan.project.ProjectRepository
import com.personal.laserplan.project.ProjectSaveResult
import com.personal.laserplan.project.ProjectSource
import com.personal.laserplan.project.ProjectTaskScheduler
import com.personal.laserplan.project.ProjectWriteGuard
import com.personal.laserplan.geometry.edit.AngularConstraint
import com.personal.laserplan.geometry.edit.DimensionAnchorSnapper
import com.personal.laserplan.geometry.edit.HitTester
import com.personal.laserplan.geometry.edit.IntersectionDetector
import com.personal.laserplan.geometry.edit.PlanIntersection
import com.personal.laserplan.geometry.edit.SnapCandidate
import com.personal.laserplan.geometry.edit.SnapContext
import com.personal.laserplan.geometry.edit.SnapEngine
import com.personal.laserplan.geometry.edit.SnapKind
import com.personal.laserplan.geometry.edit.SnapResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * ViewModel del editor 2D.
 *
 * Expone un [EditorUiState] inmutable mediante [StateFlow] y procesa
 * [EditorIntent]. Toda mutación del plano pasa por casos de uso de la capa
 * `application`, que a su vez usan transacciones validadas del motor
 * geométrico y registran su delta en [EditHistory].
 */
class EditorViewModel(
    private val model: GeometryModel = GeometryModel(),
    private val wallJoinCache: WallJoinCache = WallJoinCache(),
    private val resolveJoined: (GeometryModel) -> WallJoinSnapshot? =
        { wallJoinCache.resolveConsistent(it) },
    private val projectLibrary: ProjectLibrary? = null,
    private val projectTaskScheduler: ProjectTaskScheduler? = null,
    private val wallCutCache: WallCutCache = WallCutCache()
) : ViewModel() {

    private val history = EditHistory()
    private val recorder = EditRecorder(model, history)

    /**
     * IDs excluidos del snapping mientras se arrastra un vértice: el propio
     * vértice, sus paredes incidentes y los huecos de esas paredes. Se calcula
     * una vez al iniciar el arrastre porque el modelo no cambia hasta soltar.
     */
    private var vertexDragExcludedIds: Set<GeometryId> = emptySet()

    /**
     * Última selección válida en SELECT antes de entrar en una herramienta de
     * lienzo. Se conserva para restaurarla al salir si la herramienta no dejó
     * una selección nueva válida.
     */
    private var selectionBeforeTool: Selection = Selection.None

    private val writeGuard = ProjectWriteGuard()
    private val substitutionGeneration = AtomicLong(0L)
    private val projectsRefreshGeneration = AtomicLong(0L)
    private val latestAutosave = AtomicReference<AutosaveRequest?>(null)
    private var activeRepository: ProjectRepository? = null
    private var activeProjectId: String? = null
    private var persistedRevision: Long? = null
    private var pendingSaveCount: Int = 0
    private var loadingProject: Boolean = false
    private var autosaveErrorMessage: EditorMessage? = null
    private var autosaveErrorDetail: String? = null

    @Volatile
    private var uiClosed: Boolean = false

    private val hasPersistence = projectLibrary != null && projectTaskScheduler != null

    private val createWallBetweenUseCase = CreateWallBetweenUseCase(model, recorder)
    private val createRectangleUseCase = CreateRectangleUseCase(model, recorder)
    private val createGeometricRectangleUseCase = CreateGeometricRectangleUseCase(model, recorder)
    private val createSegmentUseCase = CreateSegmentUseCase(model, recorder)
    private val createCircleUseCase = CreateCircleUseCase(model, recorder)
    private val previewRoomAtUseCase = PreviewRoomAtUseCase(model)
    private val createRoomUseCase = CreateRoomFromPointUseCase(model, recorder)
    private val addOpeningUseCase = AddOpeningUseCase(model, recorder)
    private val moveVertexUseCase = MoveVertexUseCase(model, recorder)
    private val splitWallUseCase = SplitWallUseCase(model, recorder)
    private val reverseWallUseCase = ReverseWallUseCase(model, recorder)
    private val setWallThicknessUseCase = SetWallThicknessUseCase(model, recorder)
    private val setWallHeightUseCase = SetWallHeightUseCase(model, recorder)
    private val setWallLengthUseCase = SetWallLengthUseCase(model, recorder)
    private val setWallAngleUseCase = SetWallAngleUseCase(model, recorder)
    private val setWallPositionUseCase = SetWallPositionUseCase(model, recorder)
    private val setOpeningWidthUseCase = SetOpeningWidthUseCase(model, recorder)
    private val setOpeningHeightUseCase = SetOpeningHeightUseCase(model, recorder)
    private val setOpeningOffsetUseCase = SetOpeningOffsetUseCase(model, recorder)
    private val setOpeningFrameDepthUseCase = SetOpeningFrameDepthUseCase(model, recorder)
    private val setOpeningDoorHingeUseCase = SetOpeningDoorHingeUseCase(model, recorder)
    private val setOpeningDoorSwingUseCase = SetOpeningDoorSwingUseCase(model, recorder)
    private val flipOpeningFaceUseCase = FlipOpeningFaceUseCase(model, recorder)
    private val setCircleRadiusUseCase = SetCircleRadiusUseCase(model, recorder)
    private val setCircleCenterUseCase = SetCircleCenterUseCase(model, recorder)
    private val setCircleFillUseCase = SetCircleFillUseCase(model, recorder)
    private val setRectangleFillUseCase = SetRectangleFillUseCase(model, recorder)
    private val createDimensionUseCase = CreateDimensionUseCase(model, recorder)
    private val updateDimensionOffsetUseCase = UpdateDimensionOffsetUseCase(model, recorder)
    private val updateDimensionTierUseCase = UpdateDimensionTierUseCase(model, recorder)
    private val flipDimensionSideUseCase = FlipDimensionSideUseCase(model, recorder)
    private val addExteriorDimensionsUseCase = AddExteriorDimensionsUseCase(model, recorder)
    private val renameRoomUseCase = RenameRoomUseCase(model, recorder)
    private val updateRoomUseCase = UpdateRoomUseCase(model, recorder)
    private val deleteElementUseCase = DeleteElementUseCase(model, recorder)
    private val createLevelUseCase = CreateLevelUseCase(model, recorder)
    private val updateLevelUseCase = UpdateLevelUseCase(model, recorder)
    private val reorderLevelUseCase = ReorderLevelUseCase(model, recorder)
    private val deleteLevelUseCase = DeleteLevelUseCase(model, recorder)
    private val createLayerUseCase = CreateLayerUseCase(model, recorder)
    private val updateLayerUseCase = UpdateLayerUseCase(model, recorder)
    private val deleteLayerUseCase = DeleteLayerUseCase(model, recorder)
    private val createMaterialUseCase = CreateMaterialUseCase(model, recorder)
    private val updateMaterialUseCase = UpdateMaterialUseCase(model, recorder)
    private val deleteMaterialUseCase = DeleteMaterialUseCase(model, recorder)
    private val setElementLayerUseCase = SetElementLayerUseCase(model, recorder)
    private val setElementVisibilityUseCase = SetElementVisibilityUseCase(model, recorder)
    private val setElementMaterialUseCase = SetElementMaterialUseCase(model, recorder)
    private val moveSelectionUseCase = MoveSelectionUseCase(model, recorder)
    private val copySelectionUseCase = CopySelectionUseCase(model, recorder)
    private val rotateSelectionUseCase = RotateSelectionUseCase(model, recorder)
    private val mirrorSelectionUseCase = MirrorSelectionUseCase(model, recorder)
    private val trimElementUseCase = TrimElementUseCase(model, recorder)
    private val extendElementUseCase = ExtendElementUseCase(model, recorder)
    private val offsetElementUseCase = OffsetElementUseCase(model, recorder)
    private val undoUseCase = UndoUseCase(history)
    private val redoUseCase = RedoUseCase(history)
    private val initialWallJoin = requireNotNull(
        resolveJoined(model)
    ) {
        "No se pudo capturar un estado coherente inicial del modelo para RAW_UNION"
    }

    private val initialLevels: List<LevelElement> = model.allLevels()
    private val initialLayers: List<LayerElement> = model.allLayers()
    private val initialMaterials: List<MaterialElement> = model.allMaterials()
    private val initialLayerMap: Map<LayerId, LayerElement> = model.snapshotLayers()
    private val initialActiveLevelId: LevelId =
        initialLevels.firstOrNull()?.id ?: LevelId.DEFAULT
    private val initialActiveSnapshot: Map<GeometryId, GeometryElement> =
        ElementStylePolicy.visibleElements(
            filterElementsByLevel(initialWallJoin.snapshot, initialActiveLevelId),
            initialLayerMap
        )
    private val initialActiveJoinResult =
        if (initialActiveSnapshot.size == initialWallJoin.snapshot.size) {
            initialWallJoin.result
        } else {
            wallJoinCache.resolve(
                initialActiveSnapshot,
                initialWallJoin.revision,
                initialActiveLevelId.value
            )
        }
    private val initialCutGeometry: WallCutGeometry = wallCutCache.resolve(
        initialActiveSnapshot,
        initialWallJoin.revision,
        initialActiveLevelId.value,
        initialActiveJoinResult
    )

    private val _uiState = MutableStateFlow(
        EditorUiState(
            levels = initialLevels,
            activeLevelId = initialActiveLevelId,
            layers = initialLayers,
            materials = initialMaterials,
            roomListings = FloorPlan.roomListings(initialActiveSnapshot),
            unresolvedDimensionIds = DimensionValidation.unresolvedIds(initialActiveSnapshot),
            planSnapshot = initialActiveSnapshot,
            planRevision = initialWallJoin.revision,
            wallJoinResult = initialActiveJoinResult,
            wallCutGeometry = initialCutGeometry,
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            undoLabel = history.undoLabel,
            redoLabel = history.redoLabel,
            projectName = ProjectRepository.DEFAULT_PROJECT_NAME,
            hasUnsavedChanges = false,
            hasUncommittedChanges = false,
            isLoadingProject = false,
            isSavingProject = false,
            isHomeVisible = hasPersistence
        )
    )
    val state: StateFlow<EditorUiState> = _uiState.asStateFlow()

    init {
        require(projectLibrary == null || projectTaskScheduler != null) {
            "Se requiere ProjectTaskScheduler cuando hay ProjectLibrary"
        }
        history.bind(model.currentRevision())
        persistedRevision = model.currentRevision()
        // La pantalla inicial nunca abre automáticamente el último proyecto.
    }

    fun onIntent(intent: EditorIntent) {
        if (loadingProject && !isAllowedWhileProjectLoading(intent)) return
        if (_uiState.value.isHomeVisible && !isAllowedWhileProjectHome(intent)) return
        if (_uiState.value.pendingProjectAction != null &&
            !isAllowedWhilePendingProjectAction(intent)
        ) {
            return
        }
        try {
            when (intent) {
                is EditorIntent.SetCanvasSize -> setCanvasSize(intent.widthPx, intent.heightPx)
                is EditorIntent.SetMode -> setMode(intent.mode)
                is EditorIntent.SetToolCategory -> setToolCategory(intent.category)
                is EditorIntent.ExpandTool -> expandTool(intent.toolId)
                is EditorIntent.ActivateModality -> activateModality(intent.modalityId)
                is EditorIntent.InvokeContextAction -> invokeContextAction(intent.actionId)
                EditorIntent.ExitTool -> exitTool()
                EditorIntent.CloseMenu -> closeMenu()
                EditorIntent.CloseListing -> closeListing()
                is EditorIntent.SetSelection -> update { it.copy(selection = intent.selection) }
                is EditorIntent.ReportError -> update {
                    it.copy(errorMessage = intent.message, errorDetail = null)
                }
                is EditorIntent.Tap -> tap(intent.screen)
                is EditorIntent.Pan -> pan(intent.dxPx, intent.dyPx)
                is EditorIntent.Zoom -> zoom(intent.factor, intent.focus)
                is EditorIntent.SetGrid -> setGrid(intent.enabled, intent.gridMm)
                is EditorIntent.SetDensity -> setDensity(intent.densityPxPerDp)
                is EditorIntent.SetFontScale -> setFontScale(intent.fontScale)
                EditorIntent.ClearMessages -> clearMessages()
                EditorIntent.CancelDraft -> cancelDraft()
                EditorIntent.ConfirmDraft -> confirmDraft()
                is EditorIntent.DragStart -> dragStart(intent.screen)
                is EditorIntent.DragMove -> dragMove(intent.screen)
                EditorIntent.DragEnd -> dragEnd()
                is EditorIntent.SetDraftLengthText -> setDraftLengthText(intent.text)
                is EditorIntent.SetDraftAngleText -> setDraftAngleText(intent.text)
                EditorIntent.ToggleOrtho -> toggleOrtho()
                EditorIntent.ToggleSnap -> toggleSnap()
                is EditorIntent.BeginVertexDrag -> beginVertexDrag(intent.id)
                is EditorIntent.UpdateVertexDrag -> updateVertexDrag(intent.world)
                EditorIntent.EndVertexDrag -> endVertexDrag()
                EditorIntent.CancelVertexDrag -> cancelVertexDrag()
                is EditorIntent.ApplyThickness -> applyThickness(intent.mm)
                is EditorIntent.SplitWall -> splitWall(intent.offsetFromStartMm)
                EditorIntent.ReverseWall -> reverseWall()
                is EditorIntent.SetWallHeight -> applyWallHeight(intent.mm)
                is EditorIntent.SetWallLength -> applyWallLength(intent.mm)
                is EditorIntent.SetWallAngle -> applyWallAngle(intent.degrees)
                is EditorIntent.SetWallPosition ->
                    applyWallPosition(intent.xMm, intent.yMm)
                is EditorIntent.ApplyOpeningWidth -> applyOpeningWidth(intent.mm)
                is EditorIntent.ApplyOpeningHeight -> applyOpeningHeight(intent.mm)
                is EditorIntent.SetOpeningOffset -> applyOpeningOffset(intent.mm)
                is EditorIntent.ConfirmWindowCreation ->
                    confirmWindowCreation(intent.frameDepthMm)
                EditorIntent.CancelWindowCreation -> cancelWindowCreation()
                is EditorIntent.SetOpeningFrameDepth ->
                    applyOpeningFrameDepth(intent.mm)
                is EditorIntent.SetOpeningDoorHinge ->
                    applyOpeningDoorHinge(intent.hinge)
                is EditorIntent.SetOpeningDoorSwing ->
                    applyOpeningDoorSwing(intent.swing)
                EditorIntent.FlipOpeningFace -> flipOpeningFace()
                is EditorIntent.SetCircleRadius -> applyCircleRadius(intent.mm)
                is EditorIntent.SetCircleCenter ->
                    applyCircleCenter(intent.xMm, intent.yMm)
                is EditorIntent.SetCircleFill -> applyCircleFill(intent.fill)
                is EditorIntent.SetRectangleFill -> applyRectangleFill(intent.fill)
                is EditorIntent.CreateDimension -> createDimensionDirect(
                    intent.anchorA,
                    intent.anchorB,
                    intent.orientation,
                    intent.offsetMm
                )
                is EditorIntent.SetDimensionOffset -> applyDimensionOffset(intent.mm)
                is EditorIntent.SetDimensionTier -> applyDimensionTier(intent.tier)
                EditorIntent.FlipDimensionSide -> flipDimensionSide()
                is EditorIntent.PreviewExteriorDimensions ->
                    previewExteriorDimensions(intent.replaceGenerated)
                EditorIntent.ConfirmExteriorDimensions -> confirmExteriorDimensions()
                EditorIntent.CancelExteriorDimensionsPreview -> cancelExteriorDimensionsPreview()
                is EditorIntent.BeginDimensionDrag -> beginDimensionDrag(intent.id)
                is EditorIntent.UpdateDimensionDrag -> updateDimensionDrag(intent.world)
                EditorIntent.EndDimensionDrag -> endDimensionDrag()
                EditorIntent.CancelDimensionDrag -> cancelDimensionDrag()
                is EditorIntent.RenameRoom -> renameRoom(intent.name)
                is EditorIntent.UpdateRoom ->
                    updateRoom(intent.roomId, intent.number, intent.name)
                is EditorIntent.ConfirmRoomCreation ->
                    confirmRoomCreation(intent.number, intent.name)
                EditorIntent.CancelRoomCreation -> cancelRoomCreation()
                EditorIntent.DeleteSelected -> deleteSelected()
                is EditorIntent.MoveSelectedVertex ->
                    moveSelectedVertex(intent.xMm, intent.yMm)
                is EditorIntent.MoveSelection ->
                    moveSelection(intent.deltaX, intent.deltaY)
                is EditorIntent.CopySelection ->
                    copySelection(intent.deltaX, intent.deltaY)
                is EditorIntent.RotateSelection ->
                    rotateSelection(
                        Point2D(intent.pivotX, intent.pivotY),
                        intent.angleDeg
                    )
                is EditorIntent.MirrorSelection ->
                    mirrorSelection(
                        Point2D(intent.axisStartX, intent.axisStartY),
                        Point2D(intent.axisEndX, intent.axisEndY)
                    )
                is EditorIntent.TrimElement ->
                    trimElement(intent.targetId, intent.cutterId, intent.pickPoint)
                is EditorIntent.ExtendElement ->
                    extendElement(intent.targetId, intent.cutterId, intent.endpoint)
                is EditorIntent.OffsetElement ->
                    offsetElement(intent.targetId, intent.distanceMm)
                EditorIntent.FitToContent -> fitToContent()
                EditorIntent.Undo -> undo()
                EditorIntent.Redo -> redo()
                EditorIntent.SaveProject -> saveProject()
                EditorIntent.RefreshProjects -> refreshProjects()
                is EditorIntent.RequestOpenProject -> requestOpenProject(intent.projectKey)
                is EditorIntent.RequestCreateProject -> requestCreateProject(intent.projectName)
                EditorIntent.ConfirmPendingProjectAction -> confirmPendingProjectAction()
                EditorIntent.DiscardPendingProjectAction -> discardPendingProjectAction()
                EditorIntent.CancelPendingProjectAction -> cancelPendingProjectAction()
                is EditorIntent.SetActiveLevel -> setActiveLevel(intent.levelId)
                is EditorIntent.CreateLevel -> createLevel(
                    intent.name,
                    intent.elevationMm,
                    intent.heightMm
                )
                is EditorIntent.UpdateLevel -> updateLevel(
                    intent.levelId,
                    intent.name,
                    intent.elevationMm,
                    intent.heightMm
                )
                is EditorIntent.ReorderLevel -> reorderLevel(intent.levelId, intent.newIndex)
                is EditorIntent.DeleteLevel -> deleteLevel(intent.levelId)
                is EditorIntent.CreateLayer -> createLayer(
                    intent.name,
                    intent.colorArgb,
                    intent.lineWidthMm,
                    intent.printEnabled
                )
                is EditorIntent.UpdateLayer -> updateLayer(intent)
                is EditorIntent.SetLayerVisibility -> setLayerVisibility(
                    intent.layerId,
                    intent.visible
                )
                is EditorIntent.SetLayerLocked -> setLayerLocked(intent.layerId, intent.locked)
                is EditorIntent.DeleteLayer -> deleteLayer(intent.layerId)
                is EditorIntent.CreateMaterial -> createMaterial(
                    intent.name,
                    intent.category,
                    intent.colorArgb,
                    intent.pattern
                )
                is EditorIntent.UpdateMaterial -> updateMaterial(
                    intent.materialId,
                    intent.name,
                    intent.category,
                    intent.colorArgb,
                    intent.pattern
                )
                is EditorIntent.DeleteMaterial -> deleteMaterial(intent.materialId)
                is EditorIntent.SetElementLayer -> setElementLayer(
                    intent.elementId,
                    intent.layerId
                )
                is EditorIntent.SetElementVisibility -> setElementVisibility(
                    intent.elementId,
                    intent.visible
                )
                is EditorIntent.SetElementMaterial -> setElementMaterial(
                    intent.elementId,
                    intent.materialId
                )
            }
        } catch (e: Exception) {
            val error = EditorErrorMessages.fromThrowable(e)
            setError(error.message, error.detail)
        }
    }

    private fun update(transform: (EditorUiState) -> EditorUiState) {
        val next = transform(_uiState.value)
        _uiState.value = if (next.errorMessage == null) {
            next.copy(errorDetail = null)
        } else {
            next
        }
    }

    /**
     * Refresca el snapshot del modelo, la selección normalizada y el estado
     * del historial tras una mutación.
     */
    private fun refresh(transform: (EditorUiState) -> EditorUiState = { it }) {
        val joined = resolveJoined(model)
        if (joined == null) {
            // No se publica un estado de una revisión obsoleta: se conserva el
            // último estado coherente y se informa del fallo de captura.
            _uiState.value = _uiState.value.copy(
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                undoLabel = history.undoLabel,
                redoLabel = history.redoLabel,
                errorMessage = EditorMessage(R.string.error_no_coherent_state),
                errorDetail = null
            )
            return
        }
        val fullSnapshot = joined.snapshot
        val modelLevels = model.allLevels()
        val modelLayers = model.allLayers()
        val modelMaterials = model.allMaterials()
        val layerMap = model.snapshotLayers()
        val materialMap = model.snapshotMaterials()
        val base = transform(_uiState.value)
        val normalizedBase = if (base.errorMessage == null) {
            base.copy(errorDetail = null)
        } else {
            base
        }
        val activeLevel = modelLevels.firstOrNull { it.id == normalizedBase.activeLevelId }
            ?: modelLevels.firstOrNull()
            ?: LevelElement.DEFAULT
        val activeLevelSnapshot = filterElementsByLevel(fullSnapshot, activeLevel.id)
        val activeSnapshot = ElementStylePolicy.visibleElements(activeLevelSnapshot, layerMap)
        val activeJoinResult = if (activeSnapshot.size == fullSnapshot.size) {
            joined.result
        } else {
            wallJoinCache.resolve(activeSnapshot, joined.revision, activeLevel.id.value)
        }
        val activeCutGeometry = wallCutCache.resolve(
            activeSnapshot,
            joined.revision,
            activeLevel.id.value,
            activeJoinResult
        )
        val interactiveSnapshot = ElementStylePolicy.interactiveElements(
            activeSnapshot,
            layerMap
        )
        val normalizedSelection = normalizeSelection(
            normalizedBase.selection,
            interactiveSnapshot
        )
        val revisionChanged = normalizedBase.planRevision != joined.revision
        val hasUnsaved = if (revisionChanged && hasPersistence) true else normalizedBase.hasUnsavedChanges
        val hasUncommitted = if (revisionChanged && hasPersistence) {
            true
        } else {
            normalizedBase.hasUncommittedChanges
        }
        _uiState.value = normalizedBase.copy(
            levels = modelLevels,
            activeLevelId = activeLevel.id,
            layers = modelLayers,
            materials = modelMaterials,
            selection = normalizedSelection,
            roomListings = FloorPlan.roomListings(activeSnapshot),
            unresolvedDimensionIds = DimensionValidation.unresolvedIds(activeSnapshot),
            planSnapshot = activeSnapshot,
            planRevision = joined.revision,
            wallJoinResult = activeJoinResult,
            wallCutGeometry = activeCutGeometry,
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            undoLabel = history.undoLabel,
            redoLabel = history.redoLabel,
            hasUnsavedChanges = hasUnsaved,
            hasUncommittedChanges = hasUncommitted
        )
        if (revisionChanged && hasPersistence && !loadingProject && !uiClosed &&
            !normalizedBase.isHomeVisible && activeRepository != null
        ) {
            scheduleAutosave(
                normalizedBase.projectName,
                fullSnapshot,
                model.snapshotLevels(),
                layerMap,
                materialMap,
                joined.revision
            )
        }
    }

    // ============================================
    // Ciclo de proyecto: inicio, lista, cambio y guardado
    // ============================================

    private fun refreshProjects() {
        val library = projectLibrary ?: return
        val scheduler = projectTaskScheduler ?: return
        if (uiClosed) return
        val generation = projectsRefreshGeneration.incrementAndGet()
        update {
            it.copy(
                isLoadingProjects = true,
                projectListErrorMessage = null,
                projectListErrorDetail = null
            )
        }
        try {
            scheduler.executeIo {
                val outcome = try {
                    Result.success(library.listProjects())
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (uiClosed) return@executeIo
                scheduler.postMain {
                    if (!uiClosed && projectsRefreshGeneration.get() == generation) {
                        val projects = outcome.getOrNull()
                        val error = outcome.exceptionOrNull()
                        _uiState.value = _uiState.value.copy(
                            isLoadingProjects = false,
                            availableProjects = projects ?: _uiState.value.availableProjects,
                            projectListErrorMessage = if (error != null) {
                                EditorMessage(R.string.error_projects_list_failed)
                            } else {
                                null
                            },
                            projectListErrorDetail = error?.message
                        )
                    }
                }
            }
        } catch (e: Exception) {
            projectsRefreshGeneration.incrementAndGet()
            _uiState.value = _uiState.value.copy(
                isLoadingProjects = false,
                projectListErrorMessage = EditorMessage(R.string.error_projects_list_failed),
                projectListErrorDetail = e.message ?: "error desconocido"
            )
        }
    }

    private fun requestOpenProject(projectKey: String) {
        val library = projectLibrary
        val scheduler = projectTaskScheduler
        if (library == null || scheduler == null) {
            setError(EditorMessage(R.string.error_persistence_load_unavailable), null)
            return
        }
        if (loadingProject || uiClosed) return
        if (projectKey.isBlank()) {
            setError(EditorMessage(R.string.error_project_load_failed), null)
            return
        }
        requestProjectAction(PendingProjectAction.Open(projectKey))
    }

    private fun requestCreateProject(projectName: String) {
        val library = projectLibrary
        val scheduler = projectTaskScheduler
        if (library == null || scheduler == null) {
            setError(EditorMessage(R.string.error_persistence_save_unavailable), null)
            return
        }
        if (loadingProject || uiClosed) return
        val trimmed = projectName.trim()
        if (trimmed.isEmpty()) {
            setError(EditorMessage(R.string.error_project_name_required), null)
            return
        }
        requestProjectAction(PendingProjectAction.Create(trimmed))
    }

    private fun requestProjectAction(action: PendingProjectAction) {
        val state = _uiState.value
        val needsSavePrompt = !state.isHomeVisible &&
            activeRepository != null &&
            (state.hasUncommittedChanges || state.hasUnsavedChanges)
        if (needsSavePrompt) {
            update {
                it.copy(
                    pendingProjectAction = action,
                    errorMessage = null,
                    errorDetail = null
                )
            }
            return
        }
        beginProjectSwitch(action, saveCurrent = false)
    }

    private fun confirmPendingProjectAction() {
        val action = _uiState.value.pendingProjectAction ?: return
        if (loadingProject || uiClosed) return
        beginProjectSwitch(action, saveCurrent = true)
    }

    private fun discardPendingProjectAction() {
        val action = _uiState.value.pendingProjectAction ?: return
        if (loadingProject || uiClosed) return
        beginProjectSwitch(action, saveCurrent = false)
    }

    private fun cancelPendingProjectAction() {
        if (loadingProject || uiClosed) return
        if (_uiState.value.pendingProjectAction == null) return
        update { it.copy(pendingProjectAction = null) }
    }

    private fun beginProjectSwitch(
        action: PendingProjectAction,
        saveCurrent: Boolean
    ) {
        val library = projectLibrary
        val scheduler = projectTaskScheduler
        if (library == null || scheduler == null) {
            setError(EditorMessage(R.string.error_persistence_load_unavailable), null)
            return
        }
        if (loadingProject || uiClosed) return
        val state = _uiState.value
        val fromHome = state.isHomeVisible
        val oldRepository = activeRepository
        if (saveCurrent && (fromHome || oldRepository == null)) {
            update {
                it.copy(
                    pendingProjectAction = null,
                    errorMessage = EditorMessage(R.string.error_persistence_save_unavailable),
                    errorDetail = null
                )
            }
            return
        }
        val oldProjectId = activeProjectId
        val oldProjectName = state.projectName
        val oldElements = if (saveCurrent) model.snapshot() else emptyMap()
        val oldLevels = if (saveCurrent) model.snapshotLevels() else emptyMap()
        val oldLayers = if (saveCurrent) model.snapshotLayers() else emptyMap()
        val oldMaterials = if (saveCurrent) model.snapshotMaterials() else emptyMap()
        val oldRevision = model.currentRevision()
        val requestSubstitution = substitutionGeneration.get()

        loadingProject = true
        writeGuard.invalidate()
        clearLatestAutosave()
        update {
            it.copy(
                isLoadingProject = true,
                errorMessage = null,
                errorDetail = null
            )
        }

        try {
            scheduler.executeIo {
                val outcome = executeProjectSwitch(
                    library = library,
                    action = action,
                    saveCurrent = saveCurrent,
                    oldRepository = oldRepository,
                    oldProjectId = oldProjectId,
                    oldProjectName = oldProjectName,
                    oldElements = oldElements,
                    oldLevels = oldLevels,
                    oldLayers = oldLayers,
                    oldMaterials = oldMaterials,
                    oldRevision = oldRevision
                )
                if (uiClosed) return@executeIo
                scheduler.postMain {
                    if (!uiClosed) {
                        applyProjectSwitchOutcome(
                            outcome = outcome,
                            fromHome = fromHome,
                            requestSubstitution = requestSubstitution,
                            oldRepository = oldRepository
                        )
                    }
                }
            }
        } catch (e: Exception) {
            loadingProject = false
            update {
                it.copy(
                    isLoadingProject = false,
                    pendingProjectAction = null,
                    errorMessage = EditorMessage(R.string.error_project_load_failed),
                    errorDetail = e.message ?: "error desconocido"
                )
            }
            rescheduleAutosaveIfNeeded()
        }
    }

    private fun executeProjectSwitch(
        library: ProjectLibrary,
        action: PendingProjectAction,
        saveCurrent: Boolean,
        oldRepository: ProjectRepository?,
        oldProjectId: String?,
        oldProjectName: String,
        oldElements: Map<GeometryId, GeometryElement>,
        oldLevels: Map<LevelId, LevelElement>,
        oldLayers: Map<LayerId, LayerElement>,
        oldMaterials: Map<MaterialId, MaterialElement>,
        oldRevision: Long
    ): ProjectSwitchOutcome {
        var savedOld: SavedOldState? = null
        if (saveCurrent) {
            val repository = oldRepository
            if (repository == null) {
                return ProjectSwitchOutcome.Failure(
                    message = EditorMessage(R.string.error_persistence_save_unavailable),
                    detail = null,
                    savedOld = null
                )
            }
            try {
                val saved = repository.save(
                    projectName = oldProjectName,
                    elements = oldElements,
                    projectId = oldProjectId,
                    levels = oldLevels,
                    layers = oldLayers,
                    materials = oldMaterials
                )
                savedOld = SavedOldState(
                    revision = oldRevision,
                    savedAtEpochMs = saved.savedAtEpochMs
                )
            } catch (e: Exception) {
                return ProjectSwitchOutcome.Failure(
                    message = EditorMessage(R.string.error_project_save_failed),
                    detail = e.message ?: e::class.simpleName,
                    savedOld = null,
                    saveFailed = true
                )
            }
        }

        return try {
            when (action) {
                is PendingProjectAction.Open -> {
                    val repository = library.repositoryFor(action.projectKey)
                    if (repository == null) {
                        ProjectSwitchOutcome.Failure(
                            message = EditorMessage(R.string.error_project_load_failed),
                            detail = "Proyecto desconocido o clave inválida",
                            savedOld = savedOld
                        )
                    } else {
                        when (val result = repository.load()) {
                            is ProjectLoadResult.Success -> ProjectSwitchOutcome.OpenSuccess(
                                repository = repository,
                                projectKey = action.projectKey,
                                result = result,
                                savedOld = savedOld
                            )
                            is ProjectLoadResult.Failure -> ProjectSwitchOutcome.Failure(
                                message = EditorMessage(R.string.error_project_load_failed),
                                detail = formatLoadFailure(result),
                                savedOld = savedOld
                            )
                            ProjectLoadResult.Empty -> ProjectSwitchOutcome.Failure(
                                message = EditorMessage(R.string.error_project_load_failed),
                                detail = "No hay ningún guardado recuperable en el proyecto",
                                savedOld = savedOld
                            )
                        }
                    }
                }
                is PendingProjectAction.Create -> {
                    val created = library.createProject(
                        projectName = action.projectName,
                        elements = emptyMap()
                    )
                    ProjectSwitchOutcome.CreateSuccess(
                        repository = created.repository,
                        projectKey = created.key,
                        projectId = created.projectId,
                        projectName = created.projectName,
                        savedAtEpochMs = created.savedAtEpochMs,
                        savedOld = savedOld
                    )
                }
            }
        } catch (e: Exception) {
            ProjectSwitchOutcome.Failure(
                message = EditorMessage(
                    when (action) {
                        is PendingProjectAction.Open -> R.string.error_project_load_failed
                        is PendingProjectAction.Create -> R.string.error_project_create_failed
                    }
                ),
                detail = e.message ?: e::class.simpleName,
                savedOld = savedOld
            )
        }
    }

    private fun applyProjectSwitchOutcome(
        outcome: ProjectSwitchOutcome,
        fromHome: Boolean,
        requestSubstitution: Long,
        oldRepository: ProjectRepository?
    ) {
        if (requestSubstitution != substitutionGeneration.get()) {
            loadingProject = false
            _uiState.value = _uiState.value.copy(
                isLoadingProject = false,
                pendingProjectAction = null,
                errorMessage = EditorMessage(R.string.error_project_load_failed),
                errorDetail = "Cambio de proyecto obsoleto"
            )
            return
        }
        when (outcome) {
            is ProjectSwitchOutcome.Failure -> {
                applyProjectSwitchFailure(
                    message = outcome.message,
                    detail = outcome.detail,
                    savedOld = outcome.savedOld,
                    saveFailed = outcome.saveFailed,
                    fromHome = fromHome,
                    oldRepository = oldRepository
                )
            }
            is ProjectSwitchOutcome.OpenSuccess -> {
                val result = outcome.result
                try {
                    replaceModelState(
                        result.plan.elements,
                        result.plan.levels,
                        result.plan.layers,
                        result.plan.materials
                    )
                } catch (e: Exception) {
                    applyProjectSwitchFailure(
                        message = EditorMessage(R.string.error_project_apply_failed),
                        detail = e.message ?: e::class.simpleName,
                        savedOld = outcome.savedOld,
                        saveFailed = false,
                        fromHome = fromHome,
                        oldRepository = oldRepository
                    )
                    return
                }
                finalizeProjectOpen(
                    repository = outcome.repository,
                    projectKey = outcome.projectKey,
                    projectId = result.plan.projectId,
                    projectName = result.plan.projectName,
                    savedAtEpochMs = result.plan.savedAtEpochMs,
                    hasUncommittedChanges = result.source != ProjectSource.MAIN,
                    statusMessage = buildLoadStatusMessage(result)
                )
            }
            is ProjectSwitchOutcome.CreateSuccess -> {
                try {
                    replaceModelState(
                        emptyMap(),
                        mapOf(LevelId.DEFAULT to LevelElement.DEFAULT),
                        mapOf(LayerId.DEFAULT to LayerElement.DEFAULT),
                        emptyMap()
                    )
                } catch (e: Exception) {
                    applyProjectSwitchFailure(
                        message = EditorMessage(R.string.error_project_create_failed),
                        detail = e.message ?: e::class.simpleName,
                        savedOld = outcome.savedOld,
                        saveFailed = false,
                        fromHome = fromHome,
                        oldRepository = oldRepository
                    )
                    return
                }
                finalizeProjectOpen(
                    repository = outcome.repository,
                    projectKey = outcome.projectKey,
                    projectId = outcome.projectId,
                    projectName = outcome.projectName,
                    savedAtEpochMs = outcome.savedAtEpochMs,
                    hasUncommittedChanges = false,
                    statusMessage = EditorMessage(R.string.status_project_created)
                )
            }
        }
    }

    private fun applyProjectSwitchFailure(
        message: EditorMessage,
        detail: String?,
        savedOld: SavedOldState?,
        saveFailed: Boolean,
        fromHome: Boolean,
        oldRepository: ProjectRepository?
    ) {
        loadingProject = false
        val currentState = _uiState.value
        var persistedUpdated = currentState
        if (!fromHome && savedOld != null && oldRepository != null &&
            activeRepository === oldRepository
        ) {
            val previousPersisted = persistedRevision
            val shouldAdvance = previousPersisted == null || savedOld.revision >= previousPersisted
            if (shouldAdvance) persistedRevision = savedOld.revision
            val modelRevision = model.currentRevision()
            val hasUnsaved = modelRevision != persistedRevision
            persistedUpdated = currentState.copy(
                lastSavedAtEpochMs = if (shouldAdvance) {
                    savedOld.savedAtEpochMs
                } else {
                    currentState.lastSavedAtEpochMs
                },
                hasUnsavedChanges = hasUnsaved,
                hasUncommittedChanges = hasUnsaved,
                isSavingProject = pendingSaveCount > 0
            )
        } else if (!fromHome && saveFailed) {
            // El intento de guardar antes de cambiar falló: la edición sigue
            // sin persistir en principal y debe tratarse como pendiente.
            persistedUpdated = currentState.copy(
                hasUnsavedChanges = true,
                hasUncommittedChanges = true,
                isSavingProject = pendingSaveCount > 0
            )
        }
        _uiState.value = persistedUpdated.copy(
            isLoadingProject = false,
            pendingProjectAction = null,
            errorMessage = message,
            errorDetail = detail
        )
        if (!fromHome) {
            rescheduleAutosaveIfNeeded()
        }
    }

    private fun finalizeProjectOpen(
        repository: ProjectRepository,
        projectKey: String,
        projectId: String,
        projectName: String,
        savedAtEpochMs: Long,
        hasUncommittedChanges: Boolean,
        statusMessage: EditorMessage
    ) {
        substitutionGeneration.incrementAndGet()
        clearLatestAutosave()
        history.clear()
        history.bind(model.currentRevision())
        selectionBeforeTool = Selection.None
        vertexDragExcludedIds = emptySet()
        val snapshot = model.snapshot()
        val revision = model.currentRevision()
        val joined = resolveJoined(model) ?: WallJoinSnapshot(
            snapshot = snapshot,
            revision = revision,
            result = wallJoinCache.resolve(snapshot, revision)
        )
        val levels = model.allLevels()
        val layers = model.allLayers()
        val materials = model.allMaterials()
        val layerMap = model.snapshotLayers()
        val activeLevel = levels.firstOrNull() ?: LevelElement.DEFAULT
        val activeSnapshot = ElementStylePolicy.visibleElements(
            filterElementsByLevel(joined.snapshot, activeLevel.id),
            layerMap
        )
        val activeJoinResult = if (activeSnapshot.size == joined.snapshot.size) {
            joined.result
        } else {
            wallJoinCache.resolve(activeSnapshot, joined.revision, activeLevel.id.value)
        }
        val activeCutGeometry = wallCutCache.resolve(
            activeSnapshot,
            joined.revision,
            activeLevel.id.value,
            activeJoinResult
        )
        activeRepository = repository
        activeProjectId = projectId
        persistedRevision = joined.revision
        pendingSaveCount = 0
        loadingProject = false
        autosaveErrorMessage = null
        autosaveErrorDetail = null
        val base = _uiState.value.clearedDraft()
        _uiState.value = base.copy(
            levels = levels,
            activeLevelId = activeLevel.id,
            layers = layers,
            materials = materials,
            selection = Selection.None,
            roomListings = FloorPlan.roomListings(activeSnapshot),
            unresolvedDimensionIds = DimensionValidation.unresolvedIds(activeSnapshot),
            planSnapshot = activeSnapshot,
            planRevision = joined.revision,
            wallJoinResult = activeJoinResult,
            wallCutGeometry = activeCutGeometry,
            canUndo = history.canUndo,
            canRedo = history.canRedo,
            undoLabel = history.undoLabel,
            redoLabel = history.redoLabel,
            dragVertexId = null,
            dragPreviewPosition = null,
            snapCandidate = null,
            previewIntersections = emptyList(),
            measureStart = null,
            measureEnd = null,
            projectName = projectName,
            lastSavedAtEpochMs = savedAtEpochMs,
            hasUnsavedChanges = false,
            hasUncommittedChanges = hasUncommittedChanges,
            isLoadingProject = false,
            isSavingProject = false,
            isHomeVisible = false,
            activeProjectKey = projectKey,
            pendingProjectAction = null,
            statusMessage = statusMessage,
            errorMessage = null,
            errorDetail = null
        )
    }

    private fun saveProject() {
        val repository = activeRepository
        val scheduler = projectTaskScheduler
        if (repository == null || scheduler == null) {
            setError(EditorMessage(R.string.error_persistence_save_unavailable), null)
            return
        }
        if (loadingProject || uiClosed) return
        if (_uiState.value.isHomeVisible) return
        val current = _uiState.value
        val request = SaveRequest(
            substitutionGeneration = substitutionGeneration.get(),
            projectId = activeProjectId,
            projectName = current.projectName,
            elements = model.snapshot(),
            levels = model.snapshotLevels(),
            layers = model.snapshotLayers(),
            materials = model.snapshotMaterials(),
            revision = model.currentRevision()
        )
        pendingSaveCount += 1
        update { it.copy(isSavingProject = true) }
        try {
            // Un guardado manual aceptado no se cancela por un cambio posterior
            // de proyecto: el planificador FIFO lo ejecuta antes de la carga.
            scheduler.executeIo {
                val outcome = try {
                    Result.success(
                        repository.save(
                            projectName = request.projectName,
                            elements = request.elements,
                            projectId = request.projectId,
                            levels = request.levels,
                            layers = request.layers,
                            materials = request.materials
                        )
                    )
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (uiClosed) return@executeIo
                scheduler.postMain {
                    if (!uiClosed) onSaveCompleted(request, outcome)
                }
            }
        } catch (e: Exception) {
            if (pendingSaveCount > 0) pendingSaveCount -= 1
            _uiState.value = _uiState.value.copy(
                hasUnsavedChanges = true,
                hasUncommittedChanges = true,
                isSavingProject = pendingSaveCount > 0,
                errorMessage = EditorMessage(R.string.error_project_save_failed),
                errorDetail = e.message ?: "error desconocido"
            )
        }
    }

    private fun rescheduleAutosaveIfNeeded() {
        if (!hasPersistence || loadingProject || uiClosed) return
        val state = _uiState.value
        if (state.isHomeVisible || activeRepository == null) return
        val revision = model.currentRevision()
        if (state.hasUnsavedChanges && persistedRevision != revision) {
            scheduleAutosave(
                state.projectName,
                model.snapshot(),
                model.snapshotLevels(),
                model.snapshotLayers(),
                model.snapshotMaterials(),
                revision
            )
        }
    }

    private fun scheduleAutosave(
        projectName: String,
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>,
        layers: Map<LayerId, LayerElement>,
        materials: Map<MaterialId, MaterialElement>,
        revision: Long
    ) {
        val repository = activeRepository ?: return
        val scheduler = projectTaskScheduler ?: return
        if (loadingProject || uiClosed || _uiState.value.isHomeVisible) return
        val request = AutosaveRequest(
            autosaveGeneration = writeGuard.current(),
            substitutionGeneration = substitutionGeneration.get(),
            projectId = activeProjectId,
            projectName = projectName,
            elements = elements,
            levels = levels,
            layers = layers,
            materials = materials,
            revision = revision
        )
        latestAutosave.set(request)
        try {
            scheduler.executeIo {
                if (latestAutosave.get() !== request) return@executeIo
                if (request.autosaveGeneration != writeGuard.current()) {
                    latestAutosave.compareAndSet(request, null)
                    return@executeIo
                }
                if (request.substitutionGeneration != substitutionGeneration.get()) {
                    latestAutosave.compareAndSet(request, null)
                    return@executeIo
                }
                val gate = writeGuard.gate(request.autosaveGeneration)
                val outcome = try {
                    Result.success(
                        repository.autosave(
                            projectName = request.projectName,
                            elements = request.elements,
                            projectId = request.projectId,
                            commitGate = gate,
                            levels = request.levels,
                            layers = request.layers,
                            materials = request.materials
                        )
                    )
                } catch (e: Exception) {
                    Result.failure(e)
                }
                latestAutosave.compareAndSet(request, null)
                val saved = outcome.getOrNull()
                if (outcome.isSuccess && saved == null) return@executeIo
                if (uiClosed) return@executeIo
                scheduler.postMain {
                    if (!uiClosed) onAutosaveCompleted(request, outcome)
                }
            }
        } catch (e: Exception) {
            latestAutosave.compareAndSet(request, null)
            val message = EditorMessage(R.string.error_autosave_schedule_failed)
            val detail = e.message ?: "error desconocido"
            val currentState = _uiState.value
            if (currentState.errorMessage == null) {
                _uiState.value = currentState.copy(
                    hasUnsavedChanges = true,
                    hasUncommittedChanges = true,
                    errorMessage = message,
                    errorDetail = detail
                )
            } else {
                _uiState.value = currentState.copy(
                    hasUnsavedChanges = true,
                    hasUncommittedChanges = true
                )
            }
        }
    }

    private fun clearLatestAutosave() {
        while (true) {
            val current = latestAutosave.get() ?: return
            if (latestAutosave.compareAndSet(current, null)) return
        }
    }

    private fun onAutosaveCompleted(
        request: AutosaveRequest,
        outcome: Result<ProjectSaveResult?>
    ) {
        if (request.autosaveGeneration != writeGuard.current()) return
        if (request.substitutionGeneration != substitutionGeneration.get()) return
        val saved = outcome.getOrNull()
        if (saved != null) {
            if (activeProjectId == null) activeProjectId = saved.projectId
            val previousPersisted = persistedRevision
            val shouldAdvance = previousPersisted == null || request.revision >= previousPersisted
            if (shouldAdvance) persistedRevision = request.revision
            val currentState = _uiState.value
            val previousAutosaveError = autosaveErrorMessage
            val clearError = previousAutosaveError != null &&
                currentState.errorMessage == previousAutosaveError
            if (clearError) {
                autosaveErrorMessage = null
                autosaveErrorDetail = null
            }
            _uiState.value = currentState.copy(
                lastSavedAtEpochMs = if (shouldAdvance) {
                    saved.savedAtEpochMs
                } else {
                    currentState.lastSavedAtEpochMs
                },
                hasUnsavedChanges = model.currentRevision() != persistedRevision,
                // El autoguardado protege la edición, pero no sustituye al
                // guardado principal: antes de cambiar de proyecto se ofrece guardar.
                hasUncommittedChanges = currentState.hasUncommittedChanges ||
                    model.currentRevision() != persistedRevision,
                errorMessage = if (clearError) null else currentState.errorMessage,
                errorDetail = if (clearError) null else currentState.errorDetail
            )
        } else {
            val e = outcome.exceptionOrNull()
            val message = EditorMessage(R.string.error_autosave_failed)
            val detail = e?.message ?: "error desconocido"
            autosaveErrorMessage = message
            autosaveErrorDetail = detail
            val currentState = _uiState.value
            _uiState.value = if (currentState.errorMessage == null) {
                currentState.copy(
                    hasUnsavedChanges = true,
                    hasUncommittedChanges = true,
                    errorMessage = message,
                    errorDetail = detail
                )
            } else {
                currentState.copy(
                    hasUnsavedChanges = true,
                    hasUncommittedChanges = true
                )
            }
        }
    }

    private fun onSaveCompleted(
        request: SaveRequest,
        outcome: Result<ProjectSaveResult>
    ) {
        if (request.substitutionGeneration != substitutionGeneration.get()) return
        if (pendingSaveCount > 0) pendingSaveCount -= 1
        val isSaving = pendingSaveCount > 0
        val saved = outcome.getOrNull()
        if (saved != null) {
            if (activeProjectId == null) activeProjectId = saved.projectId
            val previousPersisted = persistedRevision
            val shouldAdvance = previousPersisted == null || request.revision >= previousPersisted
            if (shouldAdvance) persistedRevision = request.revision
            autosaveErrorMessage = null
            autosaveErrorDetail = null
            val currentState = _uiState.value
            val modelRevision = model.currentRevision()
            val hasUnsaved = modelRevision != persistedRevision
            _uiState.value = currentState.copy(
                lastSavedAtEpochMs = if (shouldAdvance) {
                    saved.savedAtEpochMs
                } else {
                    currentState.lastSavedAtEpochMs
                },
                hasUnsavedChanges = hasUnsaved,
                hasUncommittedChanges = hasUnsaved,
                isSavingProject = isSaving,
                statusMessage = EditorMessage(R.string.status_project_saved),
                errorMessage = null,
                errorDetail = null
            )
        } else {
            val e = outcome.exceptionOrNull()
            _uiState.value = _uiState.value.copy(
                hasUnsavedChanges = true,
                hasUncommittedChanges = true,
                isSavingProject = isSaving,
                errorMessage = EditorMessage(R.string.error_project_save_failed),
                errorDetail = e?.message ?: "error desconocido"
            )
        }
    }

    private fun isAllowedWhileProjectLoading(intent: EditorIntent): Boolean = when (intent) {
        is EditorIntent.SetCanvasSize,
        is EditorIntent.SetToolCategory,
        is EditorIntent.ExpandTool,
        EditorIntent.CloseMenu,
        EditorIntent.CloseListing,
        is EditorIntent.SetSelection,
        is EditorIntent.ReportError,
        is EditorIntent.Pan,
        is EditorIntent.Zoom,
        is EditorIntent.SetGrid,
        is EditorIntent.SetDensity,
        is EditorIntent.SetFontScale,
        EditorIntent.ClearMessages -> true
        else -> false
    }

    private fun isAllowedWhileProjectHome(intent: EditorIntent): Boolean = when (intent) {
        EditorIntent.RefreshProjects,
        is EditorIntent.RequestOpenProject,
        is EditorIntent.RequestCreateProject,
        is EditorIntent.ReportError,
        is EditorIntent.SetDensity,
        is EditorIntent.SetFontScale,
        EditorIntent.ClearMessages -> true
        else -> false
    }

    private fun isAllowedWhilePendingProjectAction(intent: EditorIntent): Boolean = when (intent) {
        EditorIntent.ConfirmPendingProjectAction,
        EditorIntent.DiscardPendingProjectAction,
        EditorIntent.CancelPendingProjectAction,
        is EditorIntent.ReportError,
        is EditorIntent.SetDensity,
        is EditorIntent.SetFontScale,
        EditorIntent.ClearMessages -> true
        else -> false
    }

    override fun onCleared() {
        // Solo se cierra la publicación de estado en UI. Las escrituras ya
        // aceptadas siguen su curso con cierre ordenado del planificador.
        uiClosed = true
        projectTaskScheduler?.close()
        super.onCleared()
    }

    private fun replaceModelState(
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>,
        layers: Map<LayerId, LayerElement>,
        materials: Map<MaterialId, MaterialElement>
    ) {
        val currentElements = model.snapshot()
        val currentLevels = model.snapshotLevels()
        val currentLayers = model.snapshotLayers()
        val currentMaterials = model.snapshotMaterials()
        val tx = model.beginTransaction()
        try {
            for (id in currentElements.keys) {
                if (!elements.containsKey(id)) {
                    tx.applyRemoval(id)
                }
            }
            for ((id, element) in elements) {
                if (currentElements[id] != element) {
                    tx.applyChange(element)
                }
            }
            for (id in currentLevels.keys) {
                if (!levels.containsKey(id)) {
                    tx.applyLevelRemoval(id)
                }
            }
            for ((id, level) in levels) {
                if (currentLevels[id] != level) {
                    tx.applyLevelChange(level)
                }
            }
            for (id in currentLayers.keys) {
                if (!layers.containsKey(id)) {
                    tx.applyLayerRemoval(id)
                }
            }
            for ((id, layer) in layers) {
                if (currentLayers[id] != layer) {
                    tx.applyLayerChange(layer)
                }
            }
            for (id in currentMaterials.keys) {
                if (!materials.containsKey(id)) {
                    tx.applyMaterialRemoval(id)
                }
            }
            for ((id, material) in materials) {
                if (currentMaterials[id] != material) {
                    tx.applyMaterialChange(material)
                }
            }
            tx.allowLockedLayerMutationsForProjectLoad()
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción pudo cerrarse por fallo de validación.
            }
            throw e
        }
    }

    private fun formatLoadFailure(failure: ProjectLoadResult.Failure): String =
        failure.diagnostics.joinToString("; ") { "${it.fileName}: ${it.message}" }

    private fun buildLoadStatusMessage(result: ProjectLoadResult.Success): EditorMessage {
        val baseMessage = EditorMessage(
            when (result.source) {
                ProjectSource.MAIN -> R.string.status_project_loaded
                ProjectSource.AUTOSAVE -> R.string.status_autosave_recovered
                ProjectSource.BACKUP -> R.string.status_backup_recovered
            }
        )
        if (result.warnings.isEmpty()) return baseMessage
        return EditorMessage(
            R.string.status_project_loaded_with_warnings,
            listOf(baseMessage, result.warnings.joinToString("; ") { it.message })
        )
    }

    private fun normalizeSelection(
        selection: Selection,
        snapshot: Map<GeometryId, GeometryElement>
    ): Selection = when (selection) {
        is Selection.Vertex ->
            if (snapshot[selection.id] is VertexElement) selection else Selection.None
        is Selection.Wall ->
            if (snapshot[selection.id] is WallElement) selection else Selection.None
        is Selection.Opening ->
            if (snapshot[selection.id] is WallOpeningElement) selection else Selection.None
        is Selection.Room ->
            if (snapshot[selection.id] is RoomElement) selection else Selection.None
        is Selection.Circle ->
            if (snapshot[selection.id] is CircleElement) selection else Selection.None
        is Selection.Segment ->
            if (snapshot[selection.id] is SegmentElement) selection else Selection.None
        is Selection.Rectangle ->
            if (snapshot[selection.id] is RectangleElement) selection else Selection.None
        is Selection.Dimension ->
            if (snapshot[selection.id] is DimensionElement) selection else Selection.None
        is Selection.Multiple -> {
            val valid = selection.ids.sortedBy { it.value }
                .mapNotNull { id -> selectionForId(id, snapshot) }
            when (valid.size) {
                0 -> Selection.None
                1 -> valid.single()
                else -> Selection.Multiple(valid.map { it.selectedIds().single() }.toSet())
            }
        }
        Selection.None -> Selection.None
    }

    private fun setCanvasSize(widthPx: Double, heightPx: Double) {
        val viewport = _uiState.value.viewport
        if (viewport.widthPx == widthPx && viewport.heightPx == heightPx) return
        update { it.copy(viewport = viewport.withSize(widthPx, heightPx)) }
    }

    private fun setMode(mode: EditorMode) {
        if (_uiState.value.mode == mode) return
        val resolved = EditorToolCatalog.resolveByMode(mode)
        if (!mode.isSelectionMode() &&
            (resolved == null || resolved.modality.availability != ToolAvailability.AVAILABLE)
        ) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_tool_unavailable),
                    errorDetail = null
                )
            }
            return
        }
        val current = _uiState.value
        val interactive = current.interactiveSnapshot()
        val normalizedSelection = normalizeSelection(current.selection, interactive)
        val restoredFromBefore = normalizeSelection(selectionBeforeTool, interactive)

        if (mode.isSelectionMode()) {
            val nextSelection = if (normalizedSelection != Selection.None) {
                normalizedSelection
            } else {
                restoredFromBefore
            }
            val category = current.selectedCategory
                ?: EditorToolCatalog.categoryForMode(mode)
                ?: ToolCategory.EDIT
            selectionBeforeTool = Selection.None
            update {
                it.clearedDraft().copy(
                    mode = mode,
                    selectedCategory = category,
                    openMenuCategory = null,
                    expandedToolId = null,
                    selectedListingToolId = null,
                    selection = nextSelection,
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    modifyTargetId = null,
                    modifyPickPoint = null,
                    modifyEndpoint = null,
                    measureStart = null,
                    measureEnd = null,
                    snapCandidate = null,
                    previewIntersections = emptyList(),
                    statusMessage = null,
                    errorMessage = null
                )
            }
            return
        }

        if (mode.isTransformMode()) {
            if (normalizedSelection == Selection.None) {
                update {
                    it.copy(
                        errorMessage = EditorMessage(R.string.error_no_selection),
                        errorDetail = null
                    )
                }
                return
            }
            if (current.mode.isSelectionMode() || normalizedSelection != Selection.None) {
                selectionBeforeTool = normalizedSelection
            }
            val category = EditorToolCatalog.categoryForMode(mode)
                ?: current.selectedCategory
                ?: ToolCategory.EDIT
            update {
                it.clearedDraft().copy(
                    mode = mode,
                    selectedCategory = category,
                    openMenuCategory = null,
                    expandedToolId = null,
                    selectedListingToolId = null,
                    selection = normalizedSelection,
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    modifyTargetId = null,
                    modifyPickPoint = null,
                    modifyEndpoint = null,
                    measureStart = null,
                    measureEnd = null,
                    snapCandidate = null,
                    previewIntersections = emptyList(),
                    statusMessage = null,
                    errorMessage = null
                )
            }
            return
        }

        if (mode.isModifyMode()) {
            if (current.mode.isSelectionMode() || normalizedSelection != Selection.None) {
                selectionBeforeTool = normalizedSelection
            }
            val category = EditorToolCatalog.categoryForMode(mode)
                ?: current.selectedCategory
                ?: ToolCategory.EDIT
            update {
                it.clearedDraft().copy(
                    mode = mode,
                    selectedCategory = category,
                    openMenuCategory = null,
                    expandedToolId = null,
                    selectedListingToolId = null,
                    selection = Selection.None,
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    modifyTargetId = null,
                    modifyPickPoint = null,
                    modifyEndpoint = null,
                    measureStart = null,
                    measureEnd = null,
                    snapCandidate = null,
                    previewIntersections = emptyList(),
                    statusMessage = null,
                    errorMessage = null
                )
            }
            return
        }

        val category = if (mode == EditorMode.SELECT) {
            current.selectedCategory
        } else {
            EditorToolCatalog.categoryForMode(mode) ?: current.selectedCategory
        }
        if (mode != EditorMode.SELECT) {
            if (current.mode.isSelectionMode() || normalizedSelection != Selection.None) {
                selectionBeforeTool = normalizedSelection
            }
        }
        val nextSelection = if (mode == EditorMode.SELECT) {
            if (normalizedSelection != Selection.None) {
                normalizedSelection
            } else {
                restoredFromBefore
            }
        } else {
            Selection.None
        }
        if (mode == EditorMode.SELECT) {
            selectionBeforeTool = Selection.None
        }
        update {
            it.clearedDraft().copy(
                mode = mode,
                selectedCategory = category,
                openMenuCategory = null,
                expandedToolId = null,
                selectedListingToolId = null,
                selection = nextSelection,
                dragVertexId = null,
                dragPreviewPosition = null,
                measureStart = null,
                measureEnd = null,
                snapCandidate = null,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    /**
     * Tocar una categoría solo abre o cierra su menú contextual.
     *
     * No activa herramientas, no cambia el modo de edición, no muestra listados
     * ni modifica la selección o el borrador actual.
     */
    private fun setToolCategory(category: ToolCategory) {
        val current = _uiState.value
        val closingOpenMenu =
            current.isContextMenuOpen && current.openMenuCategory == category
        val canOpenMenu = current.isNavigationChromeVisible
        update {
            if (closingOpenMenu) {
                it.copy(
                    selectedCategory = null,
                    openMenuCategory = null,
                    expandedToolId = null,
                    selectedListingToolId = null,
                    errorMessage = null,
                    statusMessage = null
                )
            } else {
                it.copy(
                    selectedCategory = category,
                    openMenuCategory = if (canOpenMenu) category else null,
                    expandedToolId = null,
                    selectedListingToolId = null,
                    errorMessage = null,
                    statusMessage = null
                )
            }
        }
    }

    private fun closeMenu() {
        update {
            it.copy(
                selectedCategory = null,
                openMenuCategory = null,
                expandedToolId = null,
                selectedListingToolId = null,
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    private fun closeListing() {
        if (_uiState.value.selectedListingToolId == null) return
        update { it.copy(selectedListingToolId = null) }
    }

    private fun expandTool(toolId: EditorToolId) {
        val spec = EditorToolCatalog.tool(toolId) ?: return
        val current = _uiState.value
        if (!current.isContextMenuOpen || spec.category != current.contextMenuCategory) return
        update {
            it.copy(
                expandedToolId = if (it.expandedToolId == toolId) null else toolId
            )
        }
    }

    private fun activateModality(modalityId: EditorToolId) {
        val resolved = EditorToolCatalog.resolveByModality(modalityId)
        if (resolved == null) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_unknown_modality),
                    errorDetail = null
                )
            }
            return
        }
        if (resolved.tool.availability != ToolAvailability.AVAILABLE ||
            resolved.modality.availability != ToolAvailability.AVAILABLE
        ) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_tool_coming_soon, listOf(resolved.modality.label)),
                    errorDetail = null
                )
            }
            return
        }
        if (modalityId == EditorToolCatalog.directSelectionModalityId) {
            activateDirectSelection(resolved.tool.category)
            return
        }
        val legacyMode = resolved.modality.legacyMode
        when {
            legacyMode != null -> {
                val alreadyActive = _uiState.value.mode == legacyMode
                if (alreadyActive) {
                    update {
                        it.copy(
                            selectedCategory = resolved.tool.category,
                            openMenuCategory = null,
                            expandedToolId = null,
                            selectedListingToolId = null,
                            errorMessage = null
                        )
                    }
                } else {
                    update {
                        it.copy(
                            selectedCategory = resolved.tool.category,
                            openMenuCategory = null,
                            expandedToolId = null,
                            selectedListingToolId = null
                        )
                    }
                    setMode(legacyMode)
                }
            }
            resolved.tool.activation == ToolActivation.PANEL -> {
                val current = _uiState.value
                val closingSameListing = current.selectedListingToolId == modalityId
                val currentSelection = normalizeSelection(
                    current.selection,
                    current.interactiveSnapshot()
                )
                val restoredSelection = if (current.mode == EditorMode.SELECT) {
                    currentSelection
                } else if (currentSelection != Selection.None) {
                    currentSelection
                } else {
                    normalizeSelection(selectionBeforeTool, current.interactiveSnapshot())
                }
                selectionBeforeTool = Selection.None
                update {
                    it.clearedDraft().copy(
                        mode = EditorMode.SELECT,
                        selectedCategory = resolved.tool.category,
                        openMenuCategory = null,
                        expandedToolId = null,
                        selectedListingToolId = if (closingSameListing) null else modalityId,
                        selection = restoredSelection,
                        roomCreationPreview = null,
                        roomCreationPoint = null,
                        dragVertexId = null,
                        dragPreviewPosition = null,
                        measureStart = null,
                        measureEnd = null,
                        statusMessage = null,
                        errorMessage = null
                    )
                }
            }
            else -> {
                update {
                    it.copy(
                        errorMessage = EditorMessage(R.string.error_tool_coming_soon, listOf(resolved.modality.label)),
                        errorDetail = null
                    )
                }
            }
        }
    }

    /**
     * Activa la selección directa como acción terminal: entra en SELECT,
     * cierra el menú contextual, limpia estados temporales y conserva la
     * categoría seleccionada y la selección válida sin tocar modelo ni
     * historial.
     */
    private fun activateDirectSelection(category: ToolCategory) {
        val current = _uiState.value
        val currentSelection = normalizeSelection(current.selection, current.interactiveSnapshot())
        val validSelection = if (currentSelection != Selection.None) {
            currentSelection
        } else {
            normalizeSelection(selectionBeforeTool, current.interactiveSnapshot())
        }
        selectionBeforeTool = Selection.None
        update {
            it.clearedDraft().copy(
                mode = EditorMode.SELECT,
                selectedCategory = category,
                openMenuCategory = null,
                expandedToolId = null,
                selectedListingToolId = null,
                selection = validSelection,
                dragVertexId = null,
                dragPreviewPosition = null,
                measureStart = null,
                measureEnd = null,
                snapCandidate = null,
                previewIntersections = emptyList(),
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    private fun invokeContextAction(actionId: ContextActionId) {
        when (actionId) {
            ContextActionId.DELETE_SELECTION -> deleteSelected()
            ContextActionId.REVERSE_WALL -> reverseWall()
            ContextActionId.FLIP_OPENING_FACE -> flipOpeningFace()
            ContextActionId.UNDO -> undo()
            ContextActionId.REDO -> redo()
        }
    }

    /**
     * Sale de la herramienta activa (o cierra el menú contextual si se invoca
     * en SELECT): cancela borradores, previews y gestos temporales, vuelve a
     * SELECT, cierra el menú y conserva la categoría seleccionada y la barra
     * inferior visible. Nunca modifica el modelo ni el historial.
     */
    private fun exitTool() {
        val current = _uiState.value
        val leavingCanvasTool = !current.mode.isSelectionMode()
        val category = current.selectedCategory
            ?: if (leavingCanvasTool) EditorToolCatalog.categoryForMode(current.mode) else null
        val interactive = current.interactiveSnapshot()
        val validSelection = normalizeSelection(current.selection, interactive)
        val restoredSelection = if (leavingCanvasTool) {
            if (validSelection != Selection.None) {
                validSelection
            } else {
                normalizeSelection(selectionBeforeTool, interactive)
            }
        } else {
            validSelection
        }
        selectionBeforeTool = Selection.None
        update {
            it.clearedDraft().copy(
                mode = EditorMode.SELECT,
                selectedCategory = category,
                openMenuCategory = null,
                expandedToolId = null,
                selectedListingToolId = if (leavingCanvasTool) {
                    null
                } else {
                    it.selectedListingToolId
                },
                selection = restoredSelection,
                dragVertexId = null,
                dragPreviewPosition = null,
                modifyTargetId = null,
                modifyPickPoint = null,
                modifyEndpoint = null,
                measureStart = null,
                measureEnd = null,
                snapCandidate = null,
                previewIntersections = emptyList(),
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    private fun pan(dxPx: Double, dyPx: Double) {
        if (dxPx == 0.0 && dyPx == 0.0) return
        update { it.copy(viewport = it.viewport.panBy(dxPx, dyPx)) }
    }

    private fun zoom(factor: Double, focus: ScreenPoint) {
        if (factor == 1.0) return
        update { it.copy(viewport = it.viewport.zoomAt(factor, focus)) }
    }

    private fun setGrid(enabled: Boolean, gridMm: Double) {
        val current = _uiState.value
        if (current.gridEnabled == enabled && current.gridMm == gridMm) return
        update { it.copy(gridEnabled = enabled, gridMm = gridMm) }
    }

    private fun setDensity(densityPxPerDp: Double) {
        if (!densityPxPerDp.isFinite() || densityPxPerDp <= 0.0) return
        if (_uiState.value.densityPxPerDp == densityPxPerDp) return
        update { it.copy(densityPxPerDp = densityPxPerDp) }
    }

    private fun setFontScale(fontScale: Double) {
        val safe = if (fontScale.isFinite() && fontScale > 0.0) fontScale else 1.0
        if (_uiState.value.fontScale == safe) return
        update { it.copy(fontScale = safe) }
    }

    private fun clearMessages() {
        val current = _uiState.value
        if (current.statusMessage == null && current.errorMessage == null) return
        update { it.copy(statusMessage = null, errorMessage = null) }
    }

    // ============================================
    // Snapping y borrador de dibujo
    // ============================================

    /**
     * Devuelve el snapshot coherente del estado si sigue correspondiendo a la
     * revisión actual del modelo; si el modelo cambió fuera del ViewModel usa
     * una captura fresca. Evita copiar el mapa en cada evento de puntero sin
     * perder actualización ante mutaciones externas.
     */
    private fun currentCutGeometry(
        state: EditorUiState
    ): WallCutGeometry? = if (model.currentRevision() == state.planRevision) {
        state.wallCutGeometry
    } else {
        null
    }

    private fun currentElements(
        state: EditorUiState
    ): Map<GeometryId, GeometryElement> {
        val sameRevision = model.currentRevision() == state.planRevision
        val base = if (sameRevision) {
            state.planSnapshot
        } else {
            filterElementsByLevel(model.snapshot(), state.activeLevelId)
        }
        val layerMap = if (sameRevision) {
            state.layers.associateBy { it.id }
        } else {
            model.snapshotLayers()
        }
        return ElementStylePolicy.interactiveElements(base, layerMap)
    }

    private fun snapAt(world: Point2D, reference: Point2D?): SnapResult {
        val current = _uiState.value
        val tolerance = InteractionTolerances.snapToleranceMm(
            current.viewport.scalePxPerMm,
            current.densityPxPerDp
        )
        val context = SnapContext(
            gridMm = current.gridMm,
            gridEnabled = current.gridEnabled,
            referencePoint = reference
        )
        // SNAP off desactiva los candidatos geométricos sin duplicar ni
        // alterar SnapEngine: se le pasa un plano vacío y GRID conserva su
        // semántica independiente como fallback.
        val elements = if (current.snapEnabled) currentElements(current) else emptyMap()
        return SnapEngine.snap(elements, world, tolerance, context)
    }

    /**
     * Aplica ORTO después de SNAP, sin modificar la generación de candidatos
     * del motor de snapping. Un ajuste explícito a una referencia geométrica
     * se preserva; el resto de destinos se restringen a 45° respecto de
     * [reference].
     */
    private fun constrainOrtho(reference: Point2D?, snap: SnapResult): SnapResult =
        AngularConstraint.applyToSnap(reference, snap, _uiState.value.orthoEnabled)

    private fun resolveAnchor(point: Point2D, candidate: SnapCandidate?): WallAnchor {
        if (candidate != null &&
            candidate.kind == SnapKind.VERTEX &&
            candidate.point.distanceTo(point) <= GeometryTolerances.GEOMETRIC_EPSILON
        ) {
            val vertexId = candidate.sourceIds.firstOrNull()
            if (vertexId != null) return WallAnchor.ExistingVertex(vertexId)
        }
        return WallAnchor.NewPoint(point)
    }

    private fun computeDraftEnd(
        start: Point2D,
        snapPoint: Point2D?,
        lengthMm: Double?,
        angleDeg: Double?
    ): Point2D {
        val angleRad = when {
            angleDeg != null -> Math.toRadians(angleDeg)
            snapPoint != null -> atan2(snapPoint.y - start.y, snapPoint.x - start.x)
            else -> 0.0
        }
        val ux = cos(angleRad)
        val uy = sin(angleRad)
        if (lengthMm != null) {
            return Point2D(start.x + ux * lengthMm, start.y + uy * lengthMm)
        }
        if (angleDeg != null && snapPoint != null) {
            val along = (snapPoint.x - start.x) * ux + (snapPoint.y - start.y) * uy
            val distance = if (along > 0.0) along else 0.0
            return Point2D(start.x + ux * distance, start.y + uy * distance)
        }
        return snapPoint ?: start
    }

    private fun previewIntersectionsFor(
        mode: EditorMode,
        start: Point2D,
        end: Point2D,
        elements: Map<GeometryId, GeometryElement>
    ): List<PlanIntersection> {
        if (start.distanceTo(end) <= GeometryTolerances.GEOMETRIC_EPSILON) return emptyList()
        return when (mode) {
            EditorMode.WALL -> IntersectionDetector.intersectionsWithPlan(
                elements,
                Segment(start, end)
            )
            EditorMode.RECTANGLE -> {
                val minX = minOf(start.x, end.x)
                val maxX = maxOf(start.x, end.x)
                val minY = minOf(start.y, end.y)
                val maxY = maxOf(start.y, end.y)
                if (maxX - minX <= GeometryTolerances.GEOMETRIC_EPSILON ||
                    maxY - minY <= GeometryTolerances.GEOMETRIC_EPSILON
                ) {
                    emptyList()
                } else {
                    val corners = listOf(
                        Point2D(minX, minY),
                        Point2D(maxX, minY),
                        Point2D(maxX, maxY),
                        Point2D(minX, maxY)
                    )
                    val all = mutableListOf<PlanIntersection>()
                    for (i in 0 until 4) {
                        val edge = Segment(corners[i], corners[(i + 1) % 4])
                        all.addAll(
                            IntersectionDetector.intersectionsWithPlan(elements, edge)
                        )
                    }
                    all
                }
            }
            else -> emptyList()
        }
    }

    private fun startDraftAt(world: Point2D, status: EditorMessage) {
        val current = _uiState.value
        val snap = snapAt(world, null)
        val point = snap.point
        val anchor = resolveAnchor(point, snap.candidate)
        val vertexId = (anchor as? WallAnchor.ExistingVertex)?.vertexId
        update {
            it.copy(
                wallChainStart = point,
                draftStartVertexId = vertexId,
                wallChainOriginVertexId = if (current.mode == EditorMode.WALL) vertexId else null,
                wallChainWallCount = 0,
                draftCursorWorld = null,
                draftCurrent = null,
                draftLengthText = "",
                draftAngleText = "",
                draftLengthMm = null,
                draftAngleDeg = null,
                snapCandidate = snap.candidate,
                previewIntersections = emptyList(),
                statusMessage = status,
                errorMessage = null,
                errorDetail = null
            )
        }
    }

    private fun recomputeDraftWith(rawWorld: Point2D) {
        val current = _uiState.value
        val start = current.wallChainStart ?: return
        val snap = snapAt(rawWorld, start)
        val target = constrainOrtho(start, snap)
        val end = computeDraftEnd(
            start,
            target.point,
            current.draftLengthMm,
            current.draftAngleDeg
        )
        val usedSnap = end.distanceTo(target.point) <= GeometryTolerances.GEOMETRIC_EPSILON
        val candidate = if (usedSnap) target.candidate else null
        val hasGeometry = end.distanceTo(start) > GeometryTolerances.GEOMETRIC_EPSILON
        val intersections = previewIntersectionsFor(
            current.mode,
            start,
            end,
            currentElements(current)
        )
        update {
            it.copy(
                draftCursorWorld = rawWorld,
                draftCurrent = if (hasGeometry) end else null,
                snapCandidate = candidate,
                previewIntersections = intersections
            )
        }
    }

    private fun recomputeDraft() {
        val current = _uiState.value
        val start = current.wallChainStart ?: return
        val raw = current.draftCursorWorld
        if (raw != null) {
            recomputeDraftWith(raw)
            return
        }
        val end = computeDraftEnd(
            start,
            null,
            current.draftLengthMm,
            current.draftAngleDeg
        )
        val hasGeometry = end.distanceTo(start) > GeometryTolerances.GEOMETRIC_EPSILON
        update {
            it.copy(
                draftCurrent = if (hasGeometry) end else null,
                snapCandidate = null,
                previewIntersections = if (hasGeometry) {
                    previewIntersectionsFor(it.mode, start, end, currentElements(it))
                } else {
                    emptyList()
                }
            )
        }
    }

    private fun cancelDraft() {
        if (!_uiState.value.isDraftActive) return
        update {
            it.clearedDraft().copy(
                statusMessage = null,
                errorMessage = null,
                errorDetail = null
            )
        }
    }

    private fun setDraftLengthText(text: String) {
        val parsed = DecimalInput.parse(text)
        when {
            text.isNotBlank() && parsed == null -> {
                update {
                    it.copy(
                        draftLengthText = text,
                        draftLengthMm = null,
                        errorMessage = EditorMessage(R.string.error_invalid_length),
                        errorDetail = null
                    )
                }
            }
            parsed != null && parsed <= 0.0 -> {
                update {
                    it.copy(
                        draftLengthText = text,
                        draftLengthMm = null,
                        errorMessage = EditorMessage(R.string.error_length_not_positive),
                        errorDetail = null
                    )
                }
            }
            else -> {
                update {
                    it.copy(
                        draftLengthText = text,
                        draftLengthMm = parsed,
                        errorMessage = null
                    )
                }
            }
        }
        recomputeDraft()
    }

    private fun setDraftAngleText(text: String) {
        val parsed = DecimalInput.parse(text)
        if (text.isNotBlank() && parsed == null) {
            update {
                it.copy(
                    draftAngleText = text,
                    draftAngleDeg = null,
                    errorMessage = EditorMessage(R.string.error_invalid_angle),
                    errorDetail = null
                )
            }
        } else {
            update {
                it.copy(
                    draftAngleText = text,
                    draftAngleDeg = parsed,
                    errorMessage = null
                )
            }
        }
        recomputeDraft()
    }

    private fun toggleOrtho() {
        update { it.copy(orthoEnabled = !it.orthoEnabled) }
        recomputeDraft()
    }

    private fun toggleSnap() {
        update { it.copy(snapEnabled = !it.snapEnabled) }
        recomputeDraft()
    }

    private fun tap(screen: ScreenPoint) {
        val current = _uiState.value
        val world = current.viewport.screenToWorld(screen)
        when (current.mode) {
            EditorMode.SELECT -> {
                val hit = HitTester.hit(
                    currentElements(current),
                    world,
                    InteractionTolerances.HIT_TOLERANCE_MM,
                    current.wallJoinResult,
                    currentCutGeometry(current)
                ).toSelection()
                update { it.copy(selection = hit) }
            }
            EditorMode.SELECT_MULTIPLE -> {
                val hitIds = HitTester.hit(
                    currentElements(current),
                    world,
                    InteractionTolerances.HIT_TOLERANCE_MM,
                    current.wallJoinResult,
                    currentCutGeometry(current)
                ).toSelection().selectedIds()
                if (hitIds.isEmpty()) {
                    update { it.copy(selection = Selection.None) }
                    return
                }
                val existing = current.selection.selectedIds().toMutableSet()
                val hitId = hitIds.first()
                if (!existing.add(hitId)) {
                    existing.remove(hitId)
                }
                val snapshot = currentElements(current)
                val next = selectionFromIds(existing, snapshot)
                update { it.copy(selection = next) }
            }
            EditorMode.TRANSFORM_MOVE,
            EditorMode.TRANSFORM_COPY,
            EditorMode.TRANSFORM_ROTATE,
            EditorMode.TRANSFORM_MIRROR -> Unit
            EditorMode.MODIFY_TRIM,
            EditorMode.MODIFY_EXTEND,
            EditorMode.MODIFY_OFFSET -> handleModifyTap(world)
            EditorMode.WALL -> handleWallTap(world)
            EditorMode.RECTANGLE -> handleRectangleTap(world)
            EditorMode.GEOMETRY_RECTANGLE -> handleGeometryRectangleTap(world)
            EditorMode.LINE -> handleLineTap(world)
            EditorMode.CIRCLE -> handleCircleTap(world)
            EditorMode.ROOM -> handleRoomTap(world)
            EditorMode.DOOR -> handleOpeningTap(world, OpeningType.DOOR)
            EditorMode.WINDOW -> handleOpeningTap(world, OpeningType.WINDOW)
            EditorMode.MEASURE -> handleMeasureTap(world)
            EditorMode.DIMENSION_LINEAR -> handleDimensionTap(world, aligned = false)
            EditorMode.DIMENSION_ALIGNED -> handleDimensionTap(world, aligned = true)
        }
    }

    private fun handleModifyTap(world: Point2D) {
        val current = _uiState.value
        val hit = HitTester.hit(
            currentElements(current),
            world,
            InteractionTolerances.HIT_TOLERANCE_MM,
            current.wallJoinResult,
            currentCutGeometry(current)
        ).toSelection()
        val hitId = when (hit) {
            is Selection.Wall -> hit.id
            is Selection.Segment -> hit.id
            else -> null
        }
        val targetId = current.modifyTargetId
        if (targetId == null) {
            if (hitId == null) {
                setError(EditorMessage(R.string.error_modify_pick_linear), null)
                return
            }
            val snapshot = currentElements(current)
            val targetElement = snapshot[hitId]
            val endpoint = if (current.mode == EditorMode.MODIFY_EXTEND) {
                nearestEndpointOf(targetElement, world)
            } else {
                null
            }
            val status = when (current.mode) {
                EditorMode.MODIFY_TRIM -> EditorMessage(R.string.modify_trim_hint_cutter)
                EditorMode.MODIFY_EXTEND -> EditorMessage(R.string.modify_extend_hint_cutter)
                EditorMode.MODIFY_OFFSET -> EditorMessage(R.string.modify_offset_hint_distance)
                else -> null
            }
            update {
                it.copy(
                    modifyTargetId = hitId,
                    modifyPickPoint = world,
                    modifyEndpoint = endpoint,
                    selection = hit,
                    statusMessage = status,
                    errorMessage = null
                )
            }
            return
        }
        when (current.mode) {
            EditorMode.MODIFY_TRIM -> {
                if (hitId == null || hitId == targetId) {
                    setError(EditorMessage(R.string.error_modify_pick_cutter), null)
                    return
                }
                val pickPoint = current.modifyPickPoint ?: world
                try {
                    trimElementUseCase(targetId, hitId, pickPoint)
                    refresh {
                        it.copy(
                            selection = Selection.Multiple(setOf(targetId)),
                            modifyTargetId = null,
                            modifyPickPoint = null,
                            modifyEndpoint = null,
                            statusMessage = EditorMessage(R.string.status_trim_element),
                            errorMessage = null
                        )
                    }
                } catch (e: Exception) {
                    val error = EditorErrorMessages.fromThrowable(e)
                    setError(error.message, error.detail)
                }
            }
            EditorMode.MODIFY_EXTEND -> {
                if (hitId == null || hitId == targetId) {
                    setError(EditorMessage(R.string.error_modify_pick_cutter), null)
                    return
                }
                val endpoint = current.modifyEndpoint ?: return
                try {
                    extendElementUseCase(targetId, hitId, endpoint)
                    refresh {
                        it.copy(
                            selection = Selection.Multiple(setOf(targetId)),
                            modifyTargetId = null,
                            modifyPickPoint = null,
                            modifyEndpoint = null,
                            statusMessage = EditorMessage(R.string.status_extend_element),
                            errorMessage = null
                        )
                    }
                } catch (e: Exception) {
                    val error = EditorErrorMessages.fromThrowable(e)
                    setError(error.message, error.detail)
                }
            }
            EditorMode.MODIFY_OFFSET -> {
                if (hitId != null && hitId != targetId) {
                    update {
                        it.copy(
                            modifyTargetId = hitId,
                            modifyPickPoint = world,
                            selection = hit,
                            statusMessage = EditorMessage(R.string.modify_offset_hint_distance),
                            errorMessage = null
                        )
                    }
                }
            }
            else -> Unit
        }
    }

    private fun nearestEndpointOf(
        element: GeometryElement?,
        point: Point2D
    ): LinearEndpoint? = when (element) {
        is WallElement -> {
            val start = element.axis.start
            val end = element.axis.end
            if (point.distanceTo(start) <= point.distanceTo(end)) {
                LinearEndpoint.START
            } else {
                LinearEndpoint.END
            }
        }
        is SegmentElement -> {
            val start = element.segment.start
            val end = element.segment.end
            if (point.distanceTo(start) <= point.distanceTo(end)) {
                LinearEndpoint.START
            } else {
                LinearEndpoint.END
            }
        }
        else -> null
    }

    private fun handleMeasureTap(world: Point2D) {
        val current = _uiState.value
        val snap = snapAt(world, null)
        val point = snap.point
        val start = current.measureStart
        if (start == null || current.measureEnd != null) {
            update {
                it.copy(
                    measureStart = point,
                    measureEnd = null,
                    snapCandidate = snap.candidate,
                    statusMessage = EditorMessage(R.string.status_measure_second_point),
                    errorMessage = null
                )
            }
        } else {
            val distance = start.distanceTo(point)
            update {
                it.copy(
                    measureEnd = point,
                    snapCandidate = snap.candidate,
                    statusMessage = EditorMessage(R.string.status_measure_distance, listOf(distance)),
                    errorMessage = null
                )
            }
        }
    }

    private fun dragStart(screen: ScreenPoint) {
        val current = _uiState.value
        val world = current.viewport.screenToWorld(screen)
        when (current.mode) {
            EditorMode.WALL -> {
                if (current.wallChainStart == null) {
                    startDraftAt(world, EditorMessage(R.string.status_drag_wall_end))
                }
            }
            EditorMode.RECTANGLE -> {
                if (current.wallChainStart == null) {
                    startDraftAt(world, EditorMessage(R.string.status_drag_opposite_corner))
                }
            }
            EditorMode.GEOMETRY_RECTANGLE -> {
                if (current.wallChainStart == null) {
                    startDraftAt(world, EditorMessage(R.string.status_drag_geom_opposite_corner))
                }
            }
            EditorMode.LINE -> {
                if (current.wallChainStart == null) {
                    startDraftAt(world, EditorMessage(R.string.status_drag_line_end))
                }
            }
            EditorMode.CIRCLE -> {
                if (current.wallChainStart == null) {
                    startDraftAt(world, EditorMessage(R.string.status_drag_circle_edge))
                }
            }
            else -> Unit
        }
    }

    private fun dragMove(screen: ScreenPoint) {
        val current = _uiState.value
        val start = current.wallChainStart ?: return
        val world = current.viewport.screenToWorld(screen)
        when (current.mode) {
            EditorMode.WALL, EditorMode.LINE -> recomputeDraftWith(world)
            EditorMode.RECTANGLE, EditorMode.GEOMETRY_RECTANGLE, EditorMode.CIRCLE -> {
                val snap = snapAt(world, start)
                val target = constrainOrtho(start, snap)
                val end = target.point
                val candidate = target.candidate?.takeIf {
                    it.point.distanceTo(end) <= GeometryTolerances.GEOMETRIC_EPSILON
                }
                val intersections = previewIntersectionsFor(
                    current.mode,
                    start,
                    end,
                    currentElements(current)
                )
                update {
                    it.copy(
                        draftCursorWorld = world,
                        draftCurrent = end,
                        snapCandidate = candidate,
                        previewIntersections = intersections
                    )
                }
            }
            else -> Unit
        }
    }

    private fun dragEnd() {
        val current = _uiState.value
        val start = current.wallChainStart ?: return
        when (current.mode) {
            EditorMode.WALL -> {
                val end = current.draftCurrent
                if (end == null) {
                    cancelDraft()
                    return
                }
                val candidate = current.snapCandidate?.takeIf {
                    it.point.distanceTo(end) <= GeometryTolerances.GEOMETRIC_EPSILON
                }
                commitWallFromState(end, resolveAnchor(end, candidate))
            }
            EditorMode.RECTANGLE -> {
                val end = current.draftCurrent
                if (end == null) {
                    cancelDraft()
                    return
                }
                commitRectangle(start, end)
            }
            EditorMode.GEOMETRY_RECTANGLE -> {
                val end = current.draftCurrent
                if (end == null) {
                    cancelDraft()
                    return
                }
                commitGeometryRectangle(start, end)
            }
            EditorMode.LINE -> {
                val end = current.draftCurrent
                if (end == null) {
                    cancelDraft()
                    return
                }
                commitLine(start, end)
            }
            EditorMode.CIRCLE -> {
                val end = current.draftCurrent
                if (end == null) {
                    cancelDraft()
                    return
                }
                commitCircle(start, end)
            }
            else -> Unit
        }
    }

    private fun confirmDraft() {
        val current = _uiState.value
        val start = current.wallChainStart ?: return
        when (current.mode) {
            EditorMode.RECTANGLE -> {
                val end = current.draftCurrent
                if (end == null) {
                    update {
                        it.copy(
                            errorMessage = EditorMessage(R.string.error_define_opposite_corner),
                            errorDetail = null
                        )
                    }
                    return
                }
                commitRectangle(start, end)
            }
            EditorMode.GEOMETRY_RECTANGLE -> {
                val end = current.draftCurrent
                if (end == null) {
                    update {
                        it.copy(
                            errorMessage = EditorMessage(R.string.error_define_geom_opposite_corner),
                            errorDetail = null
                        )
                    }
                    return
                }
                commitGeometryRectangle(start, end)
            }
            EditorMode.LINE -> {
                val end = current.draftCurrent
                if (end == null) {
                    update {
                        it.copy(
                            errorMessage = EditorMessage(R.string.error_define_line_end),
                            errorDetail = null
                        )
                    }
                    return
                }
                commitLine(start, end)
            }
            EditorMode.CIRCLE -> {
                val end = current.draftCurrent
                if (end == null) {
                    update {
                        it.copy(
                            errorMessage = EditorMessage(R.string.error_define_circle_radius),
                            errorDetail = null
                        )
                    }
                    return
                }
                commitCircle(start, end)
            }
            else -> Unit
        }
    }

    private fun handleWallTap(world: Point2D) {
        val current = _uiState.value
        val start = current.wallChainStart
        if (start == null) {
            startDraftAt(world, EditorMessage(R.string.status_tap_wall_end))
            return
        }
        val snap = snapAt(world, start)
        val target = constrainOrtho(start, snap)
        val end = computeDraftEnd(
            start,
            target.point,
            current.draftLengthMm,
            current.draftAngleDeg
        )
        val candidate = target.candidate?.takeIf {
            it.point.distanceTo(end) <= GeometryTolerances.GEOMETRIC_EPSILON
        }
        commitWallFromState(end, resolveAnchor(end, candidate))
    }

    private fun commitWallFromState(end: Point2D, endAnchor: WallAnchor) {
        val current = _uiState.value
        val start = current.wallChainStart ?: return
        val lengthMm = start.distanceTo(end)
        if (lengthMm <= GeometryTolerances.VERTEX_IDENTITY_MM) {
            setError(
                EditorErrorMessages.WALL_TOO_SHORT,
                "Longitud calculada: $lengthMm mm; mínimo: " +
                    "${GeometryTolerances.VERTEX_IDENTITY_MM} mm"
            )
            return
        }
        val startAnchor = current.draftStartVertexId?.let {
            WallAnchor.ExistingVertex(it)
        } ?: WallAnchor.NewPoint(start)
        val originBefore = current.wallChainOriginVertexId ?: current.draftStartVertexId
        val endVertexId = (endAnchor as? WallAnchor.ExistingVertex)?.vertexId
        val closingAttempt = originBefore != null && endVertexId == originBefore
        if (closingAttempt &&
            current.wallChainWallCount < 2 &&
            endVertexId != current.draftStartVertexId
        ) {
            setError(
                EditorErrorMessages.WALL_CLOSE_MIN_THREE,
                "Intento de cierre con ${current.wallChainWallCount + 1} paredes; " +
                    "se requieren al menos 3"
            )
            return
        }

        val creation = try {
            createWallBetweenUseCase(
                startAnchor,
                endAnchor,
                current.thicknessMm,
                current.activeLevelId
            )
        } catch (e: Exception) {
            val error = EditorErrorMessages.fromThrowable(
                e,
                fallbackMessage = EditorErrorMessages.WALL_GENERIC
            )
            setError(error.message, error.detail)
            return
        }
        val wallId = creation.wallIds.last()
        val wall = model.get(wallId) as WallElement
        val firstWall = model.get(creation.wallIds.first()) as WallElement
        val endVertex = model.getOrNull(wall.endVertexId) as? VertexElement
        val originId = originBefore ?: firstWall.startVertexId
        val closesContour = originBefore != null && wall.endVertexId == originBefore

        if (closesContour) {
            refresh {
                it.clearedDraft().copy(
                    selection = Selection.Wall(wallId),
                    statusMessage = EditorMessage(R.string.status_contour_closed),
                    errorMessage = null
                )
            }
        } else {
            refresh {
                it.copy(
                    wallChainStart = endVertex?.position ?: end,
                    draftStartVertexId = wall.endVertexId,
                    wallChainOriginVertexId = originId,
                    wallChainWallCount = current.wallChainWallCount + 1,
                    draftCursorWorld = null,
                    draftCurrent = null,
                    draftLengthText = "",
                    draftAngleText = "",
                    draftLengthMm = null,
                    draftAngleDeg = null,
                    snapCandidate = null,
                    previewIntersections = emptyList(),
                    selection = Selection.Wall(wallId),
                    statusMessage = EditorMessage(R.string.status_tap_next_point_or_exit),
                    errorMessage = null,
                    errorDetail = null
                )
            }
        }
    }

    private fun setError(message: EditorMessage, detail: String? = null) {
        update {
            it.copy(
                errorMessage = message,
                errorDetail = detail
            )
        }
    }

    private fun handleRectangleTap(world: Point2D) {
        val current = _uiState.value
        val start = current.wallChainStart
        if (start == null) {
            startDraftAt(world, EditorMessage(R.string.status_tap_opposite_corner))
            return
        }
        val snap = snapAt(world, start)
        val target = constrainOrtho(start, snap)
        commitRectangle(start, target.point)
    }

    private fun commitRectangle(cornerA: Point2D, cornerB: Point2D) {
        val current = _uiState.value
        createRectangleUseCase(
            cornerA = cornerA,
            cornerB = cornerB,
            thicknessMm = current.thicknessMm,
            createRoom = false,
            levelId = current.activeLevelId
        )
        refresh {
            it.clearedDraft().copy(
                selection = Selection.None,
                statusMessage = EditorMessage(R.string.status_rectangle_created),
                errorMessage = null
            )
        }
    }

    private fun handleGeometryRectangleTap(world: Point2D) {
        val current = _uiState.value
        val start = current.wallChainStart
        if (start == null) {
            startDraftAt(world, EditorMessage(R.string.status_tap_geom_opposite_corner))
            return
        }
        val snap = snapAt(world, start)
        val target = constrainOrtho(start, snap)
        commitGeometryRectangle(start, target.point)
    }

    private fun commitGeometryRectangle(cornerA: Point2D, cornerB: Point2D) {
        createGeometricRectangleUseCase(
            cornerA,
            cornerB,
            levelId = _uiState.value.activeLevelId
        )
        refresh {
            it.clearedDraft().copy(
                selection = Selection.None,
                statusMessage = EditorMessage(R.string.status_geom_rectangle_created),
                errorMessage = null
            )
        }
    }

    private fun handleLineTap(world: Point2D) {
        val current = _uiState.value
        val start = current.wallChainStart
        if (start == null) {
            startDraftAt(world, EditorMessage(R.string.status_tap_line_end))
            return
        }
        val snap = snapAt(world, start)
        val target = constrainOrtho(start, snap)
        val end = computeDraftEnd(
            start,
            target.point,
            current.draftLengthMm,
            current.draftAngleDeg
        )
        commitLine(start, end)
    }

    private fun commitLine(start: Point2D, end: Point2D) {
        if (start.distanceTo(end) <= GeometryTolerances.VERTEX_IDENTITY_MM) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_line_too_short),
                    errorDetail = null
                )
            }
            return
        }
        createSegmentUseCase(start, end, levelId = _uiState.value.activeLevelId)
        refresh {
            it.clearedDraft().copy(
                selection = Selection.None,
                statusMessage = EditorMessage(R.string.status_line_created),
                errorMessage = null
            )
        }
    }

    private fun handleCircleTap(world: Point2D) {
        val current = _uiState.value
        val start = current.wallChainStart
        if (start == null) {
            startDraftAt(world, EditorMessage(R.string.status_tap_circle_edge))
            return
        }
        val snap = snapAt(world, start)
        val target = constrainOrtho(start, snap)
        commitCircle(start, target.point)
    }

    private fun commitCircle(center: Point2D, edgePoint: Point2D) {
        val radius = center.distanceTo(edgePoint)
        if (radius <= GeometryTolerances.VERTEX_IDENTITY_MM) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_circle_radius_too_small),
                    errorDetail = null
                )
            }
            return
        }
        createCircleUseCase(center, radius, levelId = _uiState.value.activeLevelId)
        refresh {
            it.clearedDraft().copy(
                selection = Selection.None,
                statusMessage = EditorMessage(R.string.status_circle_created),
                errorMessage = null
            )
        }
    }

    private fun handleRoomTap(world: Point2D) {
        val candidate = try {
            previewRoomAtUseCase(world, _uiState.value.activeLevelId)
        } catch (e: Exception) {
            val error = EditorErrorMessages.fromThrowable(
                e,
                fallbackMessage = EditorMessage(R.string.error_room_not_detected)
            )
            update {
                it.copy(
                    roomCreationPreview = null,
                    roomCreationPoint = null,
                    selection = Selection.None,
                    statusMessage = null,
                    errorMessage = error.message,
                    errorDetail = error.detail
                )
            }
            return
        }
        update {
            it.clearedDraft().copy(
                roomCreationPreview = candidate,
                roomCreationPoint = world,
                selection = Selection.None,
                statusMessage = EditorMessage(
                    R.string.status_room_candidate,
                    listOf(candidate.areaM2(), candidate.perimeterM())
                ),
                errorMessage = null
            )
        }
    }

    private fun confirmRoomCreation(number: String, name: String) {
        val current = _uiState.value
        val point = current.roomCreationPoint
        if (current.roomCreationPreview == null || point == null) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_no_room_preview),
                    errorDetail = null
                )
            }
            return
        }
        val roomId = createRoomUseCase(point, number, name, current.activeLevelId)
        refresh {
            it.clearedDraft().copy(
                roomCreationPreview = null,
                roomCreationPoint = null,
                selection = Selection.Room(roomId),
                statusMessage = EditorMessage(R.string.status_room_created),
                errorMessage = null
            )
        }
    }

    private fun cancelRoomCreation() {
        if (_uiState.value.roomCreationPreview == null) return
        update {
            it.copy(
                roomCreationPreview = null,
                roomCreationPoint = null,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    private fun updateRoom(roomId: GeometryId, number: String, name: String) {
        updateRoomUseCase(roomId, number, name)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_room_updated)
            )
        }
    }

    private fun handleOpeningTap(world: Point2D, type: OpeningType) {
        val current = _uiState.value
        val selection = HitTester.hit(
            currentElements(current),
            world,
            InteractionTolerances.HIT_TOLERANCE_MM,
            current.wallJoinResult,
            currentCutGeometry(current)
        ).toSelection()

        if (selection !is Selection.Wall) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_tap_wall_for_opening),
                    errorDetail = null
                )
            }
            return
        }

        val wall = model.getOrNull(selection.id) as? WallElement ?: return
        if (current.openingWidthMm > wall.lengthMm) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_opening_exceeds_wall),
                    errorDetail = null
                )
            }
            return
        }

        val proj = PlanGeometry.projectOnSegment(wall.axis, world)
        val offset = (proj - current.openingWidthMm / 2.0)
            .coerceIn(0.0, wall.lengthMm - current.openingWidthMm)

        if (type == OpeningType.WINDOW) {
            // T6: una ventana nueva exige marco explícito válido antes de
            // confirmar la creación; no se crea con marco nulo ni por defecto.
            update {
                it.copy(
                    pendingWindowCreation = PendingWindowCreation(
                        wallId = selection.id,
                        offsetMm = offset,
                        widthMm = current.openingWidthMm,
                        heightMm = current.openingHeightMm,
                        wallThicknessMm = wall.thicknessMm,
                        referenceFace = WallFace.LEFT
                    ),
                    statusMessage = null,
                    errorMessage = null,
                    errorDetail = null
                )
            }
            return
        }

        val openingId = addOpeningUseCase(
            selection.id,
            type,
            offset,
            current.openingWidthMm,
            current.openingHeightMm,
            WallFace.LEFT
        )
        refresh {
            it.copy(
                selection = Selection.Opening(openingId),
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    private fun confirmWindowCreation(frameDepthMm: Double) {
        val pending = _uiState.value.pendingWindowCreation ?: return
        try {
            val openingId = addOpeningUseCase(
                pending.wallId,
                OpeningType.WINDOW,
                pending.offsetMm,
                pending.widthMm,
                pending.heightMm,
                pending.referenceFace,
                frameDepthMm = frameDepthMm
            )
            refresh {
                it.copy(
                    pendingWindowCreation = null,
                    selection = Selection.Opening(openingId),
                    statusMessage = null,
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            val error = EditorErrorMessages.fromThrowable(e)
            update {
                it.copy(
                    pendingWindowCreation = null,
                    errorMessage = error.message,
                    errorDetail = error.detail
                )
            }
        }
    }

    private fun cancelWindowCreation() {
        if (_uiState.value.pendingWindowCreation == null) return
        update {
            it.copy(
                pendingWindowCreation = null,
                errorMessage = null,
                errorDetail = null
            )
        }
    }

    // ============================================
    // Arrastre de vértice
    // ============================================

    private fun beginVertexDrag(id: GeometryId) {
        val current = _uiState.value
        val snapshot = currentElements(current)
        val element = snapshot[id] as? VertexElement ?: return
        val incidentWallIds = HashSet<GeometryId>()
        for (candidate in snapshot.values) {
            if (candidate is WallElement &&
                (candidate.startVertexId == id || candidate.endVertexId == id)
            ) {
                incidentWallIds.add(candidate.id)
            }
        }
        val excluded = HashSet<GeometryId>()
        excluded.add(id)
        excluded.addAll(incidentWallIds)
        for (candidate in snapshot.values) {
            if (candidate is WallOpeningElement && candidate.wallId in incidentWallIds) {
                excluded.add(candidate.id)
            }
        }
        vertexDragExcludedIds = excluded
        update {
            it.copy(
                dragVertexId = id,
                dragPreviewPosition = element.position,
                selection = Selection.Vertex(id),
                errorMessage = null
            )
        }
    }

    private fun updateVertexDrag(world: Point2D) {
        val current = _uiState.value
        current.dragVertexId ?: return
        if (!world.x.isFinite() || !world.y.isFinite()) return

        // Excluir el vértice arrastrado y sus paredes/huecos incidentes del
        // snapping para evitar que el imán lo atraiga a su posición anterior.
        val elements = currentElements(current)
        val tolerance = InteractionTolerances.snapToleranceMm(
            current.viewport.scalePxPerMm,
            current.densityPxPerDp
        )
        val context = SnapContext(
            gridMm = current.gridMm,
            gridEnabled = current.gridEnabled,
            referencePoint = null
        )
        val snap = SnapEngine.snap(
            elements = if (current.snapEnabled) elements else emptyMap(),
            cursor = world,
            toleranceMm = tolerance,
            context = context,
            excludedIds = if (current.snapEnabled) vertexDragExcludedIds else emptySet()
        )
        val dragReference = (elements[current.dragVertexId] as? VertexElement)?.position
        val target = constrainOrtho(dragReference, snap)
        update {
            it.copy(
                dragPreviewPosition = target.point,
                snapCandidate = target.candidate
            )
        }
    }

    private fun endVertexDrag() {
        val current = _uiState.value
        val vertexId = current.dragVertexId ?: return
        val preview = current.dragPreviewPosition ?: run {
            vertexDragExcludedIds = emptySet()
            return
        }

        try {
            moveVertexUseCase(vertexId, preview)
            vertexDragExcludedIds = emptySet()
            refresh {
                it.copy(
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    snapCandidate = null,
                    statusMessage = EditorMessage(R.string.status_vertex_moved),
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            vertexDragExcludedIds = emptySet()
            val error = EditorErrorMessages.fromThrowable(e)
            setError(error.message, error.detail)
            update {
                it.copy(
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    snapCandidate = null
                )
            }
        }
    }

    private fun cancelVertexDrag() {
        vertexDragExcludedIds = emptySet()
        update {
            it.copy(
                dragVertexId = null,
                dragPreviewPosition = null,
                snapCandidate = null
            )
        }
    }

    // ============================================
    // Propiedades de elementos seleccionados
    // ============================================

    private fun applyThickness(mm: Double) {
        val wallId = (_uiState.value.selection as? Selection.Wall)?.id ?: return
        setWallThicknessUseCase(wallId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_thickness_updated)) }
    }

    private fun splitWall(offsetFromStartMm: Double) {
        val wallId = (_uiState.value.selection as? Selection.Wall)?.id ?: return
        if (!offsetFromStartMm.isFinite()) {
            throw InvalidGeometryException("La posición de división debe ser finita")
        }
        val wall = _uiState.value.planSnapshot[wallId] as? WallElement ?: return
        val direction = PlanGeometry.direction(wall)
        val point = Point2D(
            wall.axis.start.x + direction.x * offsetFromStartMm,
            wall.axis.start.y + direction.y * offsetFromStartMm
        )
        val result = splitWallUseCase(wallId, point)
        refresh {
            it.copy(
                selection = Selection.Wall(result.firstWallId),
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_wall_split)
            )
        }
    }

    private fun reverseWall() {
        val wallId = (_uiState.value.selection as? Selection.Wall)?.id ?: return
        reverseWallUseCase(wallId)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_wall_reversed)
            )
        }
    }

    private fun applyWallHeight(mm: Double) {
        val wallId = (_uiState.value.selection as? Selection.Wall)?.id ?: return
        setWallHeightUseCase(wallId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_height_updated)) }
    }

    private fun applyWallLength(mm: Double) {
        val wallId = (_uiState.value.selection as? Selection.Wall)?.id ?: return
        setWallLengthUseCase(wallId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_length_updated)) }
    }

    private fun applyWallAngle(degrees: Double) {
        val wallId = (_uiState.value.selection as? Selection.Wall)?.id ?: return
        setWallAngleUseCase(wallId, degrees)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_angle_updated)) }
    }

    private fun applyWallPosition(xMm: Double, yMm: Double) {
        val wallId = (_uiState.value.selection as? Selection.Wall)?.id ?: return
        setWallPositionUseCase(wallId, xMm, yMm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_position_updated)) }
    }

    private fun applyOpeningWidth(mm: Double) {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        setOpeningWidthUseCase(openingId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_width_updated)) }
    }

    private fun applyOpeningHeight(mm: Double) {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        setOpeningHeightUseCase(openingId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_height_updated)) }
    }

    private fun applyOpeningOffset(mm: Double) {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        setOpeningOffsetUseCase(openingId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_position_updated)) }
    }

    private fun applyOpeningFrameDepth(mm: Double) {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        setOpeningFrameDepthUseCase(openingId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_frame_updated)) }
    }

    private fun applyOpeningDoorHinge(hinge: DoorHinge) {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        setOpeningDoorHingeUseCase(openingId, hinge)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_door_hinge_updated)
            )
        }
    }

    private fun applyOpeningDoorSwing(swing: DoorSwing) {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        setOpeningDoorSwingUseCase(openingId, swing)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_door_swing_updated)
            )
        }
    }

    private fun flipOpeningFace() {
        val openingId = (_uiState.value.selection as? Selection.Opening)?.id ?: return
        flipOpeningFaceUseCase(openingId)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_face_flipped)) }
    }

    private fun applyCircleRadius(mm: Double) {
        val circleId = (_uiState.value.selection as? Selection.Circle)?.id ?: return
        setCircleRadiusUseCase(circleId, mm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_radius_updated)) }
    }

    private fun applyCircleCenter(xMm: Double, yMm: Double) {
        val circleId = (_uiState.value.selection as? Selection.Circle)?.id ?: return
        setCircleCenterUseCase(circleId, xMm, yMm)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_center_updated)) }
    }

    private fun applyCircleFill(fill: FillStyle?) {
        val circleId = (_uiState.value.selection as? Selection.Circle)?.id ?: return
        setCircleFillUseCase(circleId, fill)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = if (fill == null) {
                    EditorMessage(R.string.status_fill_disabled)
                } else {
                    EditorMessage(R.string.status_fill_updated)
                }
            )
        }
    }

    private fun applyRectangleFill(fill: FillStyle?) {
        val rectangleId = (_uiState.value.selection as? Selection.Rectangle)?.id ?: return
        setRectangleFillUseCase(rectangleId, fill)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = if (fill == null) {
                    EditorMessage(R.string.status_fill_disabled)
                } else {
                    EditorMessage(R.string.status_fill_updated)
                }
            )
        }
    }

    // ============================================
    // Acotación arquitectónica
    // ============================================

    private fun handleDimensionTap(world: Point2D, aligned: Boolean) {
        val current = _uiState.value
        val tolerance = InteractionTolerances.snapToleranceMm(
            current.viewport.scalePxPerMm,
            current.densityPxPerDp
        )
        val snap = DimensionAnchorSnapper.snap(
            current.planSnapshot,
            world,
            tolerance
        )
        if (snap == null) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_dimension_tap_anchor),
                    errorDetail = null
                )
            }
            return
        }

        val snapCandidate = SnapCandidate(
            point = snap.point,
            kind = snap.kind,
            sourceIds = snap.sourceIds,
            distanceMm = snap.distanceMm,
            priority = 100
        )
        val anchorA = current.dimensionAnchorA
        if (anchorA == null) {
            update {
                it.copy(
                    dimensionAnchorA = snap.anchor,
                    snapCandidate = snapCandidate,
                    statusMessage = EditorMessage(R.string.status_dimension_second_anchor),
                    errorMessage = null
                )
            }
            return
        }

        if (anchorA == snap.anchor) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_dimension_same_anchor),
                    errorDetail = null
                )
            }
            return
        }

        val resolvedA = DimensionResolver.resolveAnchor(anchorA, current.planSnapshot)
        val pointA = (resolvedA as? DimensionAnchorResolution.Resolved)?.point
        if (pointA == null) {
            update {
                it.copy(
                    dimensionAnchorA = null,
                    errorMessage = EditorMessage(R.string.error_dimension_anchor_invalid),
                    errorDetail = null
                )
            }
            return
        }

        val dx = kotlin.math.abs(snap.point.x - pointA.x)
        val dy = kotlin.math.abs(snap.point.y - pointA.y)
        val orientation = if (aligned) {
            DimensionOrientation.ALIGNED
        } else if (dx >= dy) {
            DimensionOrientation.HORIZONTAL
        } else {
            DimensionOrientation.VERTICAL
        }

        try {
            val dimensionId = createDimensionUseCase(
                anchorA,
                snap.anchor,
                orientation,
                DimensionPlan.DEFAULT_OFFSET_MM,
                current.activeLevelId
            )
            refresh {
                it.copy(
                    selection = Selection.Dimension(dimensionId),
                    dimensionAnchorA = null,
                    snapCandidate = null,
                    statusMessage = EditorMessage(R.string.status_dimension_created),
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            val error = EditorErrorMessages.fromThrowable(e)
            setError(error.message, error.detail)
        }
    }

    private fun createDimensionDirect(
        anchorA: DimensionAnchor,
        anchorB: DimensionAnchor,
        orientation: DimensionOrientation,
        offsetMm: Double?
    ) {
        val dimensionId = createDimensionUseCase(
            anchorA,
            anchorB,
            orientation,
            offsetMm ?: DimensionPlan.DEFAULT_OFFSET_MM,
            _uiState.value.activeLevelId
        )
        refresh {
            it.copy(
                selection = Selection.Dimension(dimensionId),
                dimensionAnchorA = null,
                snapCandidate = null,
                statusMessage = EditorMessage(R.string.status_dimension_created),
                errorMessage = null
            )
        }
    }

    private fun applyDimensionOffset(mm: Double) {
        val dimensionId = (_uiState.value.selection as? Selection.Dimension)?.id ?: return
        updateDimensionOffsetUseCase(dimensionId, mm)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_dimension_moved)
            )
        }
    }

    private fun applyDimensionTier(tier: Int) {
        val dimensionId = (_uiState.value.selection as? Selection.Dimension)?.id ?: return
        updateDimensionTierUseCase(dimensionId, tier)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_dimension_tier_updated)
            )
        }
    }

    private fun flipDimensionSide() {
        val dimensionId = (_uiState.value.selection as? Selection.Dimension)?.id ?: return
        flipDimensionSideUseCase(dimensionId)
        refresh {
            it.copy(
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_dimension_side_changed)
            )
        }
    }

    private fun previewExteriorDimensions(replaceGenerated: Boolean) {
        val candidates = DimensionPlanner.exterior(
            _uiState.value.planSnapshot,
            levelId = _uiState.value.activeLevelId
        )
        if (candidates.isEmpty()) {
            throw IllegalArgumentException(
                "No hay contorno exterior cerrado para generar cotas"
            )
        }
        update {
            it.copy(
                dimensionExteriorPreview = candidates,
                dimensionExteriorPreviewReplaceGenerated = replaceGenerated,
                selection = Selection.None,
                dimensionAnchorA = null,
                snapCandidate = null,
                statusMessage = pluralEditorMessage(
                    R.plurals.status_exterior_preview,
                    candidates.size,
                    candidates.size
                ),
                errorMessage = null
            )
        }
    }

    private fun confirmExteriorDimensions() {
        val current = _uiState.value
        if (current.dimensionExteriorPreview.isEmpty()) return
        val result = addExteriorDimensionsUseCase(
            current.dimensionExteriorPreview,
            current.dimensionExteriorPreviewReplaceGenerated,
            current.activeLevelId
        )
        val status = if (result.addedIds.isEmpty() && result.removedIds.isEmpty()) {
            pluralEditorMessage(
                R.plurals.status_no_new_dimensions,
                result.skippedDuplicateCount,
                result.skippedDuplicateCount
            )
        } else {
            pluralEditorMessage(
                R.plurals.status_exterior_applied,
                result.addedIds.size,
                result.addedIds.size,
                result.removedIds.size,
                result.skippedDuplicateCount
            )
        }
        refresh {
            it.copy(
                dimensionExteriorPreview = emptyList(),
                dimensionExteriorPreviewReplaceGenerated = false,
                selection = Selection.None,
                statusMessage = status,
                errorMessage = null
            )
        }
    }

    private fun cancelExteriorDimensionsPreview() {
        update {
            it.copy(
                dimensionExteriorPreview = emptyList(),
                dimensionExteriorPreviewReplaceGenerated = false,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    private fun beginDimensionDrag(id: GeometryId) {
        val dimension = _uiState.value.planSnapshot[id] as? DimensionElement ?: return
        update {
            it.copy(
                dragDimensionId = id,
                dragDimensionOffsetMm = dimension.offsetMm,
                selection = Selection.Dimension(id),
                errorMessage = null
            )
        }
    }

    private fun updateDimensionDrag(world: Point2D) {
        val current = _uiState.value
        val dimensionId = current.dragDimensionId ?: return
        val dimension = current.planSnapshot[dimensionId] as? DimensionElement ?: return
        val resolution = DimensionResolver.resolveDimension(
            dimension,
            current.planSnapshot
        )
        if (resolution.status != DimensionResolutionStatus.OK) return
        val pointA = resolution.pointA ?: return
        val pointB = resolution.pointB ?: return
        val normal = resolution.normal ?: return
        val midX = (pointA.x + pointB.x) / 2.0
        val midY = (pointA.y + pointB.y) / 2.0
        val offset = (world.x - midX) * normal.x + (world.y - midY) * normal.y
        if (!offset.isFinite()) return
        val normalized = if (offset == -0.0) 0.0 else offset
        update {
            it.copy(
                dragDimensionOffsetMm = normalized,
                snapCandidate = null
            )
        }
    }

    private fun endDimensionDrag() {
        val current = _uiState.value
        val dimensionId = current.dragDimensionId ?: return
        val offset = current.dragDimensionOffsetMm
        val dimension = current.planSnapshot[dimensionId] as? DimensionElement
        if (offset != null && dimension != null && offset != dimension.offsetMm) {
            try {
                updateDimensionOffsetUseCase(dimensionId, offset)
                refresh {
                    it.copy(
                        dragDimensionId = null,
                        dragDimensionOffsetMm = null,
                        statusMessage = EditorMessage(R.string.status_dimension_moved),
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                val error = EditorErrorMessages.fromThrowable(e)
                setError(error.message, error.detail)
                update {
                    it.copy(
                        dragDimensionId = null,
                        dragDimensionOffsetMm = null
                    )
                }
            }
        } else {
            update {
                it.copy(
                    dragDimensionId = null,
                    dragDimensionOffsetMm = null
                )
            }
        }
    }

    private fun cancelDimensionDrag() {
        update {
            it.copy(
                dragDimensionId = null,
                dragDimensionOffsetMm = null
            )
        }
    }

    private fun renameRoom(name: String) {
        val roomId = (_uiState.value.selection as? Selection.Room)?.id ?: return
        renameRoomUseCase(roomId, name)
        refresh { it.copy(errorMessage = null, statusMessage = EditorMessage(R.string.status_room_renamed)) }
    }

    private fun deleteSelected() {
        when (val selection = _uiState.value.selection) {
            is Selection.Opening -> deleteAndRefresh(selection.id)
            is Selection.Room -> deleteAndRefresh(selection.id)
            is Selection.Wall -> deleteAndRefresh(selection.id)
            is Selection.Vertex -> deleteAndRefresh(selection.id)
            is Selection.Circle -> deleteAndRefresh(selection.id)
            is Selection.Segment -> deleteAndRefresh(selection.id)
            is Selection.Rectangle -> deleteAndRefresh(selection.id)
            is Selection.Dimension -> deleteAndRefresh(selection.id)
            is Selection.Multiple -> update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_delete_multiple_unavailable),
                    errorDetail = null
                )
            }
            Selection.None -> update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_no_selection),
                    errorDetail = null
                )
            }
        }
    }

    private fun currentSelectionIds(): Set<GeometryId> =
        _uiState.value.selection.selectedIds().toSet()

    private fun moveSelection(deltaX: Double, deltaY: Double) {
        val ids = currentSelectionIds()
        if (ids.isEmpty()) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_no_selection),
                    errorDetail = null
                )
            }
            return
        }
        moveSelectionUseCase(ids, deltaX, deltaY)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_move_selection),
                errorMessage = null
            )
        }
    }

    private fun copySelection(deltaX: Double, deltaY: Double) {
        val ids = currentSelectionIds()
        if (ids.isEmpty()) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_no_selection),
                    errorDetail = null
                )
            }
            return
        }
        val newIds = copySelectionUseCase(ids, deltaX, deltaY)
        refresh {
            it.copy(
                selection = Selection.Multiple(newIds),
                statusMessage = EditorMessage(R.string.status_copy_selection),
                errorMessage = null
            )
        }
    }

    private fun rotateSelection(pivot: Point2D, angleDeg: Double) {
        val ids = currentSelectionIds()
        if (ids.isEmpty()) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_no_selection),
                    errorDetail = null
                )
            }
            return
        }
        rotateSelectionUseCase(ids, pivot, angleDeg)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_rotate_selection),
                errorMessage = null
            )
        }
    }

    private fun mirrorSelection(axisStart: Point2D, axisEnd: Point2D) {
        val ids = currentSelectionIds()
        if (ids.isEmpty()) {
            update {
                it.copy(
                    errorMessage = EditorMessage(R.string.error_no_selection),
                    errorDetail = null
                )
            }
            return
        }
        mirrorSelectionUseCase(ids, axisStart, axisEnd)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_mirror_selection),
                errorMessage = null
            )
        }
    }

    private fun trimElement(
        targetId: GeometryId,
        cutterId: GeometryId,
        pickPoint: Point2D
    ) {
        trimElementUseCase(targetId, cutterId, pickPoint)
        refresh {
            it.copy(
                selection = Selection.Multiple(setOf(targetId)),
                statusMessage = EditorMessage(R.string.status_trim_element),
                errorMessage = null
            )
        }
    }

    private fun extendElement(
        targetId: GeometryId,
        cutterId: GeometryId,
        endpoint: LinearEndpoint
    ) {
        extendElementUseCase(targetId, cutterId, endpoint)
        refresh {
            it.copy(
                selection = Selection.Multiple(setOf(targetId)),
                statusMessage = EditorMessage(R.string.status_extend_element),
                errorMessage = null
            )
        }
    }

    private fun offsetElement(targetId: GeometryId, distanceMm: Double) {
        val newId = offsetElementUseCase(targetId, distanceMm)
        refresh {
            it.copy(
                selection = Selection.Multiple(setOf(newId)),
                modifyTargetId = null,
                modifyPickPoint = null,
                modifyEndpoint = null,
                statusMessage = EditorMessage(R.string.status_offset_element),
                errorMessage = null
            )
        }
    }

    private fun deleteAndRefresh(elementId: GeometryId) {
        deleteElementUseCase(elementId)
        refresh {
            it.copy(
                selection = Selection.None,
                errorMessage = null,
                statusMessage = EditorMessage(R.string.status_element_deleted)
            )
        }
    }

    private fun moveSelectedVertex(xMm: Double, yMm: Double) {
        val vertexId = (_uiState.value.selection as? Selection.Vertex)?.id ?: return
        moveVertexUseCase(vertexId, Point2D(xMm, yMm))
        refresh { it.copy(errorMessage = null) }
    }

    private fun undo() {
        try {
            val label = undoUseCase(model)
            refresh {
                it.clearedDraft().copy(
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    statusMessage = EditorMessage(R.string.status_undone, listOf(label)),
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            val error = EditorErrorMessages.fromThrowable(
                e,
                fallbackMessage = EditorMessage(R.string.error_undo_failed)
            )
            refresh {
                it.copy(
                    errorMessage = error.message,
                    errorDetail = error.detail
                )
            }
        }
    }

    private fun redo() {
        try {
            val label = redoUseCase(model)
            refresh {
                it.clearedDraft().copy(
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    statusMessage = EditorMessage(R.string.status_redone, listOf(label)),
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            val error = EditorErrorMessages.fromThrowable(
                e,
                fallbackMessage = EditorMessage(R.string.error_redo_failed)
            )
            refresh {
                it.copy(
                    errorMessage = error.message,
                    errorDetail = error.detail
                )
            }
        }
    }

    private fun fitToContent() {
        val current = _uiState.value
        val elements = currentElements(current)
        val currentViewport = current.viewport
        val boxes = elements.values.mapNotNull { element ->
            if (element is DimensionElement) {
                DimensionResolver.bounds(element, elements)
            } else {
                element.bounds()
            }
        }
        if (boxes.isEmpty()) {
            update {
                it.copy(
                    viewport = Viewport(
                        center = Point2D(0.0, 0.0),
                        scalePxPerMm = 0.1,
                        widthPx = currentViewport.widthPx,
                        heightPx = currentViewport.heightPx
                    )
                )
            }
            return
        }

        val bounds = boxes.fold(null as BoundingBox?) { acc, b ->
            if (acc == null) b else BoundingBox(
                Point2D(minOf(acc.min.x, b.min.x), minOf(acc.min.y, b.min.y)),
                Point2D(maxOf(acc.max.x, b.max.x), maxOf(acc.max.y, b.max.y))
            )
        }!!

        val width = maxOf(bounds.width(), 1.0)
        val height = maxOf(bounds.height(), 1.0)
        val center = Point2D(
            (bounds.min.x + bounds.max.x) / 2.0,
            (bounds.min.y + bounds.max.y) / 2.0
        )

        val marginFactor = 1.1
        val targetWidthPx = maxOf(currentViewport.widthPx * 0.9, 1.0)
        val targetHeightPx = maxOf(currentViewport.heightPx * 0.9, 1.0)
        val scaleX = targetWidthPx / (width * marginFactor)
        val scaleY = targetHeightPx / (height * marginFactor)
        val scale = minOf(scaleX, scaleY)
            .coerceIn(Viewport.MIN_SCALE, Viewport.MAX_SCALE)

        update {
            it.copy(
                viewport = Viewport(
                    center = center,
                    scalePxPerMm = scale,
                    widthPx = currentViewport.widthPx,
                    heightPx = currentViewport.heightPx
                )
            )
        }
    }

    // ============================================
    // Gestión de niveles
    // ============================================

    private fun filterElementsByLevel(
        snapshot: Map<GeometryId, GeometryElement>,
        levelId: LevelId
    ): Map<GeometryId, GeometryElement> =
        snapshot.filterValues { it.levelId == levelId }

    private fun setActiveLevel(levelId: LevelId) {
        if (!model.containsLevel(levelId)) return
        if (_uiState.value.activeLevelId == levelId) return
        refresh {
            it.clearedDraft().copy(
                activeLevelId = levelId,
                selection = Selection.None,
                dragVertexId = null,
                dragPreviewPosition = null,
                measureStart = null,
                measureEnd = null,
                snapCandidate = null,
                previewIntersections = emptyList(),
                roomCreationPreview = null,
                roomCreationPoint = null,
                dimensionAnchorA = null,
                dimensionExteriorPreview = emptyList(),
                dimensionExteriorPreviewReplaceGenerated = false,
                errorMessage = null
            )
        }
    }

    private fun createLevel(name: String, elevationMm: Double, heightMm: Double) {
        val newId = createLevelUseCase(name, elevationMm, heightMm)
        refresh {
            it.clearedDraft().copy(
                activeLevelId = newId,
                selection = Selection.None,
                dragVertexId = null,
                dragPreviewPosition = null,
                measureStart = null,
                measureEnd = null,
                snapCandidate = null,
                previewIntersections = emptyList(),
                roomCreationPreview = null,
                roomCreationPoint = null,
                dimensionAnchorA = null,
                dimensionExteriorPreview = emptyList(),
                dimensionExteriorPreviewReplaceGenerated = false,
                statusMessage = EditorMessage(R.string.status_level_created),
                errorMessage = null
            )
        }
    }

    private fun updateLevel(
        levelId: LevelId,
        name: String,
        elevationMm: Double,
        heightMm: Double
    ) {
        updateLevelUseCase(levelId, name, elevationMm, heightMm)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_level_updated),
                errorMessage = null
            )
        }
    }

    private fun reorderLevel(levelId: LevelId, newIndex: Int) {
        reorderLevelUseCase(levelId, newIndex)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_level_reordered),
                errorMessage = null
            )
        }
    }

    private fun deleteLevel(levelId: LevelId) {
        val deletingActive = _uiState.value.activeLevelId == levelId
        deleteLevelUseCase(levelId)
        val remaining = model.allLevels()
        val nextActive = if (deletingActive) {
            remaining.firstOrNull()?.id ?: LevelId.DEFAULT
        } else {
            _uiState.value.activeLevelId
        }
        refresh {
            val cleared = if (deletingActive) {
                it.clearedDraft().copy(
                    selection = Selection.None,
                    dragVertexId = null,
                    dragPreviewPosition = null,
                    measureStart = null,
                    measureEnd = null,
                    snapCandidate = null,
                    previewIntersections = emptyList(),
                    roomCreationPreview = null,
                    roomCreationPoint = null,
                    dimensionAnchorA = null,
                    dimensionExteriorPreview = emptyList(),
                    dimensionExteriorPreviewReplaceGenerated = false
                )
            } else {
                it
            }
            cleared.copy(
                activeLevelId = nextActive,
                statusMessage = EditorMessage(R.string.status_level_deleted),
                errorMessage = null
            )
        }
    }

    // ============================================
    // Gestión de capas y materiales
    // ============================================

    private fun createLayer(
        name: String,
        colorArgb: Long,
        lineWidthMm: Double,
        printEnabled: Boolean
    ) {
        createLayerUseCase(name, colorArgb, lineWidthMm, printEnabled)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_layer_created),
                errorMessage = null
            )
        }
    }

    private fun updateLayer(intent: EditorIntent.UpdateLayer) {
        updateLayerUseCase(
            layerId = intent.layerId,
            name = intent.name,
            colorArgb = intent.colorArgb,
            lineWidthMm = intent.lineWidthMm,
            printEnabled = intent.printEnabled,
            visible = intent.visible,
            locked = intent.locked
        )
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_layer_updated),
                errorMessage = null
            )
        }
    }

    private fun setLayerVisibility(layerId: LayerId, visible: Boolean) {
        val layer = model.getLayer(layerId)
        updateLayerUseCase(
            layerId = layerId,
            name = layer.name,
            colorArgb = layer.colorArgb,
            lineWidthMm = layer.lineWidthMm,
            printEnabled = layer.printEnabled,
            visible = visible,
            locked = layer.locked
        )
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_layer_updated),
                errorMessage = null
            )
        }
    }

    private fun setLayerLocked(layerId: LayerId, locked: Boolean) {
        val layer = model.getLayer(layerId)
        updateLayerUseCase(
            layerId = layerId,
            name = layer.name,
            colorArgb = layer.colorArgb,
            lineWidthMm = layer.lineWidthMm,
            printEnabled = layer.printEnabled,
            visible = layer.visible,
            locked = locked
        )
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_layer_updated),
                errorMessage = null
            )
        }
    }

    private fun deleteLayer(layerId: LayerId) {
        deleteLayerUseCase(layerId)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_layer_deleted),
                errorMessage = null
            )
        }
    }

    private fun createMaterial(
        name: String,
        category: String,
        colorArgb: Long,
        pattern: MaterialPattern
    ) {
        createMaterialUseCase(name, category, colorArgb, pattern)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_material_created),
                errorMessage = null
            )
        }
    }

    private fun updateMaterial(
        materialId: MaterialId,
        name: String,
        category: String,
        colorArgb: Long,
        pattern: MaterialPattern
    ) {
        updateMaterialUseCase(materialId, name, category, colorArgb, pattern)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_material_updated),
                errorMessage = null
            )
        }
    }

    private fun deleteMaterial(materialId: MaterialId) {
        deleteMaterialUseCase(materialId)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_material_deleted),
                errorMessage = null
            )
        }
    }

    private fun setElementLayer(elementId: GeometryId, layerId: LayerId?) {
        setElementLayerUseCase(elementId, layerId)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_layer_assignment_updated),
                errorMessage = null
            )
        }
    }

    private fun setElementVisibility(elementId: GeometryId, visible: Boolean) {
        setElementVisibilityUseCase(elementId, visible)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_element_visibility_updated),
                errorMessage = null
            )
        }
    }

    private fun setElementMaterial(elementId: GeometryId, materialId: MaterialId?) {
        setElementMaterialUseCase(elementId, materialId)
        refresh {
            it.copy(
                statusMessage = EditorMessage(R.string.status_material_assignment_updated),
                errorMessage = null
            )
        }
    }

}

private data class SavedOldState(
    val revision: Long,
    val savedAtEpochMs: Long
)

private sealed interface ProjectSwitchOutcome {
    data class OpenSuccess(
        val repository: ProjectRepository,
        val projectKey: String,
        val result: ProjectLoadResult.Success,
        val savedOld: SavedOldState?
    ) : ProjectSwitchOutcome

    data class CreateSuccess(
        val repository: ProjectRepository,
        val projectKey: String,
        val projectId: String,
        val projectName: String,
        val savedAtEpochMs: Long,
        val savedOld: SavedOldState?
    ) : ProjectSwitchOutcome

    data class Failure(
        val message: EditorMessage,
        val detail: String?,
        val savedOld: SavedOldState?,
        val saveFailed: Boolean = false
    ) : ProjectSwitchOutcome
}

private data class AutosaveRequest(
    val autosaveGeneration: Long,
    val substitutionGeneration: Long,
    val projectId: String?,
    val projectName: String,
    val elements: Map<GeometryId, GeometryElement>,
    val levels: Map<LevelId, LevelElement>,
    val layers: Map<LayerId, LayerElement>,
    val materials: Map<MaterialId, MaterialElement>,
    val revision: Long
)

private data class SaveRequest(
    val substitutionGeneration: Long,
    val projectId: String?,
    val projectName: String,
    val elements: Map<GeometryId, GeometryElement>,
    val levels: Map<LevelId, LevelElement>,
    val layers: Map<LayerId, LayerElement>,
    val materials: Map<MaterialId, MaterialElement>,
    val revision: Long
)

private fun EditorUiState.interactiveSnapshot(): Map<GeometryId, GeometryElement> =
    ElementStylePolicy.interactiveElements(
        planSnapshot,
        layers.associateBy { it.id }
    )

private fun EditorUiState.clearedDraft(): EditorUiState = copy(
    pendingWindowCreation = null,
    wallChainStart = null,
    draftStartVertexId = null,
    wallChainOriginVertexId = null,
    wallChainWallCount = 0,
    draftCursorWorld = null,
    draftCurrent = null,
    draftLengthText = "",
    draftAngleText = "",
    draftLengthMm = null,
    draftAngleDeg = null,
    snapCandidate = null,
    previewIntersections = emptyList(),
    roomCreationPreview = null,
    roomCreationPoint = null,
    modifyTargetId = null,
    modifyPickPoint = null,
    modifyEndpoint = null,
    dimensionAnchorA = null,
    dimensionExteriorPreview = emptyList(),
    dimensionExteriorPreviewReplaceGenerated = false,
    dragDimensionId = null,
    dragDimensionOffsetMm = null
)
