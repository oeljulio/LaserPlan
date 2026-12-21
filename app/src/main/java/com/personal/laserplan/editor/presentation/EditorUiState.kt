package com.personal.laserplan.editor.presentation

import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.ToolCategory
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.editor.navigation.EditorModalitySpec
import com.personal.laserplan.editor.navigation.EditorToolCatalog
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.navigation.EditorToolSpec
import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.LinearEndpoint
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomFaceCandidate
import com.personal.laserplan.geometry.RoomListing
import com.personal.laserplan.geometry.WallCutGeometry
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallJoinResult
import com.personal.laserplan.geometry.edit.PlanIntersection
import com.personal.laserplan.geometry.edit.SnapCandidate
import com.personal.laserplan.project.ProjectSummary

/**
 * Acción de cambio o creación de proyecto pendiente de confirmación cuando el
 * proyecto activo tiene cambios sin guardar.
 */
sealed interface PendingProjectAction {
    data class Open(val projectKey: String) : PendingProjectAction
    data class Create(val projectName: String) : PendingProjectAction
}

/**
 * Datos de una ventana nueva pendiente de confirmación con marco explícito
 * válido (T6). No crea geometría hasta que el usuario introduce y confirma
 * una profundidad de marco válida.
 */
data class PendingWindowCreation(
    val wallId: GeometryId,
    val offsetMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val wallThicknessMm: Double,
    val referenceFace: WallFace = WallFace.LEFT
)

/**
 * Estado de UI del editor (inmutable).
 *
 * Es la única entrada de la que depende la interfaz Compose: contiene el
 * estado de interacción, el borrador de dibujo, la previsualización de
 * snapping/intersecciones y un snapshot de solo lectura del modelo.
 */
data class EditorUiState(
    val mode: EditorMode = EditorMode.SELECT,
    /**
     * Categoría seleccionada en la barra inferior; null al iniciar o al
     * deseleccionar explícitamente. Puede permanecer seleccionada con el menú
     * cerrado (p. ej. tras abrir un listado o activar Selección directa).
     */
    val selectedCategory: ToolCategory? = null,
    /**
     * Categoría cuyo menú contextual está abierto; null si no hay menú
     * abierto. Separada de [selectedCategory] para poder ocultar el menú sin
     * perder la categoría seleccionada.
     */
    val openMenuCategory: ToolCategory? = null,
    val expandedToolId: EditorToolId? = null,
    /** Listado seleccionado expresamente; solo entonces se muestra su contenido. */
    val selectedListingToolId: EditorToolId? = null,
    val viewport: Viewport = Viewport(),
    val selection: Selection = Selection.None,
    val thicknessMm: Double = 200.0,
    val openingWidthMm: Double = 900.0,
    val openingHeightMm: Double = 2100.0,
    val gridMm: Double = 100.0,
    val gridEnabled: Boolean = true,
    /** SNAP geométrico (vértices, ejes, huecos, intersecciones, etc.). */
    val snapEnabled: Boolean = true,
    val densityPxPerDp: Double = 1.0,
    /** Escala de fuente de presentación (no se persiste ni es estado de modelo). */
    val fontScale: Double = 1.0,
    /** Ventana nueva pendiente de introducir marco válido antes de crearla. */
    val pendingWindowCreation: PendingWindowCreation? = null,
    val wallChainStart: Point2D? = null,
    val draftStartVertexId: GeometryId? = null,
    val wallChainOriginVertexId: GeometryId? = null,
    val wallChainWallCount: Int = 0,
    val draftCursorWorld: Point2D? = null,
    val draftCurrent: Point2D? = null,
    val draftLengthText: String = "",
    val draftAngleText: String = "",
    val draftLengthMm: Double? = null,
    val draftAngleDeg: Double? = null,
    val orthoEnabled: Boolean = false,
    val snapCandidate: SnapCandidate? = null,
    val previewIntersections: List<PlanIntersection> = emptyList(),
    val dragVertexId: GeometryId? = null,
    val dragPreviewPosition: Point2D? = null,
    /** F6.4: objetivo elegido en herramientas Recortar/Alargar/Desfase. */
    val modifyTargetId: GeometryId? = null,
    /** F6.4: punto tocado sobre el objetivo (indica lado/extremo). */
    val modifyPickPoint: Point2D? = null,
    /** F6.4: extremo elegido al alargar. */
    val modifyEndpoint: LinearEndpoint? = null,
    val measureStart: Point2D? = null,
    val measureEnd: Point2D? = null,
    val statusMessage: EditorMessage? = null,
    /** Mensaje breve y comprensible para el usuario. */
    val errorMessage: EditorMessage? = null,
    /** Detalle técnico original conservado para diagnóstico. */
    val errorDetail: String? = null,
    val roomCounter: Int = 1,
    val roomCreationPreview: RoomFaceCandidate? = null,
    val roomCreationPoint: Point2D? = null,
    val roomListings: List<RoomListing> = emptyList(),
    /** Primera ancla seleccionada para crear una cota manual. */
    val dimensionAnchorA: DimensionAnchor? = null,
    /** Previsualización de cotas exteriores pendiente de confirmación. */
    val dimensionExteriorPreview: List<DimensionElement> = emptyList(),
    /** Indica si la confirmación de la previsualización reemplaza las generadas. */
    val dimensionExteriorPreviewReplaceGenerated: Boolean = false,
    val dragDimensionId: GeometryId? = null,
    val dragDimensionOffsetMm: Double? = null,
    /** Cotas con anclas huérfanas o inválidas (aviso de diagnóstico). */
    val unresolvedDimensionIds: List<GeometryId> = emptyList(),
    /** Niveles del proyecto ordenados de forma determinista. */
    val levels: List<LevelElement> = listOf(LevelElement.DEFAULT),
    /** Nivel activo del editor; el 2D filtra por él. */
    val activeLevelId: LevelId = LevelId.DEFAULT,
    /** Catálogo de capas del proyecto ordenado de forma determinista. */
    val layers: List<LayerElement> = listOf(LayerElement.DEFAULT),
    /** Catálogo de materiales del proyecto ordenado de forma determinista. */
    val materials: List<MaterialElement> = emptyList(),
    /**
     * Snapshot de solo lectura visible del nivel activo (excluye elementos
     * ocultos y los de capas ocultas). Hit-test y snapping aplican además la
     * política de bloqueo de capa.
     */
    val planSnapshot: Map<GeometryId, GeometryElement> = emptyMap(),
    val planRevision: Long = 0L,
    val wallJoinResult: WallJoinResult? = null,
    /** Vista derivada del recorte de huecos sobre RAW_UNION (T4/D-H2). */
    val wallCutGeometry: WallCutGeometry? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: EditorMessage? = null,
    val redoLabel: EditorMessage? = null,
    val projectName: String = "Proyecto",
    val lastSavedAtEpochMs: Long? = null,
    /**
     * Hay ediciones aún no persistidas ni por autoguardado. Se usa para
     * reprogramar el autoguardado tras un fallo o carga fallida.
     */
    val hasUnsavedChanges: Boolean = false,
    /**
     * Hay ediciones o estado recuperado que aún no coinciden con el guardado
     * principal. Antes de cambiar o crear otro proyecto se ofrece guardarlos.
     */
    val hasUncommittedChanges: Boolean = false,
    val isLoadingProject: Boolean = false,
    val isSavingProject: Boolean = false,
    /** Pantalla inicial LaserPlan con Nuevo proyecto y Cargar proyecto. */
    val isHomeVisible: Boolean = false,
    /** Clave de almacenamiento del proyecto abierto en el editor. */
    val activeProjectKey: String? = null,
    /** Proyectos disponibles para el selector de carga. */
    val availableProjects: List<ProjectSummary> = emptyList(),
    val isLoadingProjects: Boolean = false,
    val projectListErrorMessage: EditorMessage? = null,
    val projectListErrorDetail: String? = null,
    /** Cambio o creación pendiente de confirmación por cambios sin guardar. */
    val pendingProjectAction: PendingProjectAction? = null
) {
    val isDraftActive: Boolean get() = wallChainStart != null

    /** Nivel activo resuelto a partir de [levels] y [activeLevelId]. */
    val activeLevel: LevelElement
        get() = levels.firstOrNull { it.id == activeLevelId }
            ?: levels.firstOrNull()
            ?: LevelElement.DEFAULT

    /**
     * Herramienta modal de lienzo activa, derivada del catálogo y del modo
     * legado. Null en selección directa, paneles o modos no canónicos.
     */
    val activeCanvasTool: EditorToolSpec?
        get() = if (EditorToolCatalog.isCanvasToolMode(mode)) {
            EditorToolCatalog.resolveByMode(mode)?.tool
        } else {
            null
        }

    /**
     * Modalidad activa de la herramienta de lienzo, derivada del catálogo.
     */
    val activeCanvasModality: EditorModalitySpec?
        get() = if (EditorToolCatalog.isCanvasToolMode(mode)) {
            EditorToolCatalog.resolveByMode(mode)?.modality
        } else {
            null
        }

    val isCanvasToolActive: Boolean
        get() = EditorToolCatalog.isCanvasToolMode(mode)

    /**
     * Chrome de navegación = barra inferior + menú contextual derecho.
     * Se oculta solo mientras hay una herramienta modal de lienzo activa;
     * Editar, Listados y los paneles conservan el chrome.
     */
    val isNavigationChromeVisible: Boolean
        get() = !isCanvasToolActive

    /**
     * Hay un menú de categoría abierto y realmente visible.
     *
     * El menú solo se muestra cuando [isNavigationChromeVisible] es true (no
     * hay herramienta modal de lienzo activa), [openMenuCategory] no es null
     * y no hay un listado abierto que ocupe el lienzo. [selectedCategory] es
     * independiente y no implica que el menú esté visible.
     */
    val isContextMenuOpen: Boolean
        get() = openMenuCategory != null &&
            isNavigationChromeVisible &&
            !isRoomsListingOpen

    /**
     * Categoría efectivamente visible en el menú contextual derecho, o null
     * si el menú debe permanecer oculto (herramienta de lienzo, listado
     * abierto o menú cerrado).
     */
    val contextMenuCategory: ToolCategory?
        get() = openMenuCategory?.takeIf { isContextMenuOpen }

    /** El listado de habitaciones está abierto explícitamente. */
    val isRoomsListingOpen: Boolean
        get() = selectedListingToolId == EditorToolCatalog.roomsListingModalityId

    /**
     * Determina si el puntero debe ignorarse en el Canvas porque cae dentro de
     * un overlay visible (menú contextual o listado de habitaciones).
     *
     * Solo bloquea el puntero cuando el overlay está visible y el toque ocurre
     * dentro de sus límites; fuera de ellos el Canvas sigue siendo interactivo.
     */
    fun isCanvasPointerBlockedByOverlay(
        pointerInContextMenu: Boolean,
        pointerInListingOverlay: Boolean
    ): Boolean = (isContextMenuOpen && pointerInContextMenu) ||
        (isRoomsListingOpen && pointerInListingOverlay)
}