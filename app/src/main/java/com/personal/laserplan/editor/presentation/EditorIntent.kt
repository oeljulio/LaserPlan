package com.personal.laserplan.editor.presentation

import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.ToolCategory
import com.personal.laserplan.editor.navigation.ContextActionId
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.LinearEndpoint
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.Point2D

/**
 * Intenciones que la interfaz envía al ViewModel.
 *
 * La UI no modifica el modelo ni conoce sus transacciones: describe lo que
 * ha hecho el usuario y el ViewModel coordina casos de uso y estado.
 */
sealed interface EditorIntent {
    data class SetCanvasSize(val widthPx: Double, val heightPx: Double) : EditorIntent
    data class SetMode(val mode: EditorMode) : EditorIntent
    data class SetToolCategory(val category: ToolCategory) : EditorIntent
    data class ExpandTool(val toolId: EditorToolId) : EditorIntent
    data class ActivateModality(val modalityId: EditorToolId) : EditorIntent
    data class InvokeContextAction(val actionId: ContextActionId) : EditorIntent
    data object ExitTool : EditorIntent
    data object CloseMenu : EditorIntent
    data object CloseListing : EditorIntent
    data class SetSelection(val selection: Selection) : EditorIntent
    data class ReportError(val message: EditorMessage) : EditorIntent
    data class Tap(val screen: ScreenPoint) : EditorIntent
    data class Pan(val dxPx: Double, val dyPx: Double) : EditorIntent
    data class Zoom(val factor: Double, val focus: ScreenPoint) : EditorIntent
    data class SetGrid(val enabled: Boolean, val gridMm: Double) : EditorIntent
    data class SetDensity(val densityPxPerDp: Double) : EditorIntent
    data class SetFontScale(val fontScale: Double) : EditorIntent
    data object ClearMessages : EditorIntent
    data object CancelDraft : EditorIntent
    data object ConfirmDraft : EditorIntent
    data class DragStart(val screen: ScreenPoint) : EditorIntent
    data class DragMove(val screen: ScreenPoint) : EditorIntent
    data object DragEnd : EditorIntent
    data class SetDraftLengthText(val text: String) : EditorIntent
    data class SetDraftAngleText(val text: String) : EditorIntent
    data object ToggleOrtho : EditorIntent
    data object ToggleSnap : EditorIntent
    data class BeginVertexDrag(val id: GeometryId) : EditorIntent
    data class UpdateVertexDrag(val world: Point2D) : EditorIntent
    data object EndVertexDrag : EditorIntent
    data object CancelVertexDrag : EditorIntent
    data class ApplyThickness(val mm: Double) : EditorIntent
    data class SplitWall(val offsetFromStartMm: Double) : EditorIntent
    data object ReverseWall : EditorIntent
    data class SetWallHeight(val mm: Double) : EditorIntent
    data class SetWallLength(val mm: Double) : EditorIntent
    data class SetWallAngle(val degrees: Double) : EditorIntent
    data class SetWallPosition(val xMm: Double, val yMm: Double) : EditorIntent
    data class ApplyOpeningWidth(val mm: Double) : EditorIntent
    data class ApplyOpeningHeight(val mm: Double) : EditorIntent
    data class SetOpeningOffset(val mm: Double) : EditorIntent
    /** F6.5.1.1: confirma la creación de una ventana nueva con marco válido. */
    data class ConfirmWindowCreation(val frameDepthMm: Double) : EditorIntent
    data object CancelWindowCreation : EditorIntent
    /** F6.5.1.1: edita la profundidad de marco de una ventana existente. */
    data class SetOpeningFrameDepth(val mm: Double) : EditorIntent
    /** F6.5.1.2: edita la jamba de bisagra de una puerta batiente. */
    data class SetOpeningDoorHinge(val hinge: DoorHinge) : EditorIntent
    /** F6.5.1.2: edita el sentido de giro de una puerta batiente. */
    data class SetOpeningDoorSwing(val swing: DoorSwing) : EditorIntent
    data object FlipOpeningFace : EditorIntent
    data class SetCircleRadius(val mm: Double) : EditorIntent
    data class SetCircleCenter(val xMm: Double, val yMm: Double) : EditorIntent
    data class SetCircleFill(val fill: FillStyle?) : EditorIntent
    data class SetRectangleFill(val fill: FillStyle?) : EditorIntent
    data class CreateDimension(
        val anchorA: DimensionAnchor,
        val anchorB: DimensionAnchor,
        val orientation: DimensionOrientation,
        val offsetMm: Double? = null
    ) : EditorIntent
    data class SetDimensionOffset(val mm: Double) : EditorIntent
    data class SetDimensionTier(val tier: Int) : EditorIntent
    data object FlipDimensionSide : EditorIntent
    data class PreviewExteriorDimensions(val replaceGenerated: Boolean = false) : EditorIntent
    data object ConfirmExteriorDimensions : EditorIntent
    data object CancelExteriorDimensionsPreview : EditorIntent
    data class BeginDimensionDrag(val id: GeometryId) : EditorIntent
    data class UpdateDimensionDrag(val world: Point2D) : EditorIntent
    data object EndDimensionDrag : EditorIntent
    data object CancelDimensionDrag : EditorIntent
    data class RenameRoom(val name: String) : EditorIntent
    data class UpdateRoom(
        val roomId: GeometryId,
        val number: String,
        val name: String
    ) : EditorIntent
    data class ConfirmRoomCreation(
        val number: String = "",
        val name: String = ""
    ) : EditorIntent
    data object CancelRoomCreation : EditorIntent
    data object DeleteSelected : EditorIntent
    data class MoveSelectedVertex(val xMm: Double, val yMm: Double) : EditorIntent

    /** F6.4: transformación rígida/copia de la selección actual. */
    data class MoveSelection(val deltaX: Double, val deltaY: Double) : EditorIntent
    data class CopySelection(val deltaX: Double, val deltaY: Double) : EditorIntent
    data class RotateSelection(
        val pivotX: Double,
        val pivotY: Double,
        val angleDeg: Double
    ) : EditorIntent
    data class MirrorSelection(
        val axisStartX: Double,
        val axisStartY: Double,
        val axisEndX: Double,
        val axisEndY: Double
    ) : EditorIntent

    /** F6.4: modificación directa de paredes y segmentos. */
    data class TrimElement(
        val targetId: GeometryId,
        val cutterId: GeometryId,
        val pickPoint: Point2D
    ) : EditorIntent
    data class ExtendElement(
        val targetId: GeometryId,
        val cutterId: GeometryId,
        val endpoint: LinearEndpoint
    ) : EditorIntent
    data class OffsetElement(
        val targetId: GeometryId,
        val distanceMm: Double
    ) : EditorIntent

    data object FitToContent : EditorIntent
    data object Undo : EditorIntent
    data object Redo : EditorIntent
    data object SaveProject : EditorIntent
    /** Recarga la lista de proyectos almacenados para el selector. */
    data object RefreshProjects : EditorIntent
    /** Solicita abrir un proyecto por su clave de almacenamiento. */
    data class RequestOpenProject(val projectKey: String) : EditorIntent
    /** Solicita crear un proyecto nuevo con nombre visible. */
    data class RequestCreateProject(val projectName: String) : EditorIntent
    /** Confirma guardar los cambios pendientes antes de cambiar de proyecto. */
    data object ConfirmPendingProjectAction : EditorIntent
    /** Descarta los cambios pendientes y continúa con el cambio de proyecto. */
    data object DiscardPendingProjectAction : EditorIntent
    /** Cancela el cambio de proyecto pendiente y permanece en el actual. */
    data object CancelPendingProjectAction : EditorIntent
    /** Cambia el nivel activo de trabajo; el 2D filtra por ese nivel. */
    data class SetActiveLevel(val levelId: LevelId) : EditorIntent
    /** Crea un nivel nuevo y lo selecciona como activo. */
    data class CreateLevel(
        val name: String,
        val elevationMm: Double,
        val heightMm: Double
    ) : EditorIntent
    /** Renombra o edita elevación/altura de un nivel conservando su ID. */
    data class UpdateLevel(
        val levelId: LevelId,
        val name: String,
        val elevationMm: Double,
        val heightMm: Double
    ) : EditorIntent
    /** Reordena un nivel a la posición indicada (0 = inferior). */
    data class ReorderLevel(val levelId: LevelId, val newIndex: Int) : EditorIntent
    /** Elimina un nivel vacío (nunca el último). */
    data class DeleteLevel(val levelId: LevelId) : EditorIntent

    /** Crea una capa nueva en el catálogo del proyecto. */
    data class CreateLayer(
        val name: String,
        val colorArgb: Long,
        val lineWidthMm: Double,
        val printEnabled: Boolean
    ) : EditorIntent

    /** Edita propiedades de una capa existente conservando identidad. */
    data class UpdateLayer(
        val layerId: LayerId,
        val name: String,
        val colorArgb: Long,
        val lineWidthMm: Double,
        val printEnabled: Boolean,
        val visible: Boolean,
        val locked: Boolean
    ) : EditorIntent

    /** Muestra u oculta una capa de forma independiente. */
    data class SetLayerVisibility(val layerId: LayerId, val visible: Boolean) : EditorIntent

    /** Bloquea o desbloquea una capa de forma independiente. */
    data class SetLayerLocked(val layerId: LayerId, val locked: Boolean) : EditorIntent

    /** Elimina una capa vacía (nunca la predeterminada ni referenciada). */
    data class DeleteLayer(val layerId: LayerId) : EditorIntent

    /** Crea un material nuevo en el catálogo del proyecto. */
    data class CreateMaterial(
        val name: String,
        val category: String,
        val colorArgb: Long,
        val pattern: MaterialPattern
    ) : EditorIntent

    /** Edita propiedades de un material existente conservando identidad. */
    data class UpdateMaterial(
        val materialId: MaterialId,
        val name: String,
        val category: String,
        val colorArgb: Long,
        val pattern: MaterialPattern
    ) : EditorIntent

    /** Elimina un material no referenciado. */
    data class DeleteMaterial(val materialId: MaterialId) : EditorIntent

    /** Asigna o quita capa a un elemento existente. */
    data class SetElementLayer(val elementId: GeometryId, val layerId: LayerId?) : EditorIntent

    /** Cambia la visibilidad propia de un elemento existente. */
    data class SetElementVisibility(val elementId: GeometryId, val visible: Boolean) : EditorIntent

    /** Asigna o quita material a una pared o hueco existente. */
    data class SetElementMaterial(
        val elementId: GeometryId,
        val materialId: MaterialId?
    ) : EditorIntent
}
