package com.personal.laserplan.bim.presentation

import kotlin.math.abs
import com.personal.laserplan.geometry.bim.BimFreeContour
import com.personal.laserplan.geometry.bim.BimBeams
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimFoundationPart
import com.personal.laserplan.geometry.bim.BimFoundationGeometry
import com.personal.laserplan.geometry.bim.BimSiteIssue
import com.personal.laserplan.geometry.bim.BimStructureData
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimRoomSeparator
import com.personal.laserplan.geometry.bim.BimSpaceVerticalExtent
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.jts.BimRoomFace
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimPaper
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPrintView
import com.personal.laserplan.geometry.bim.BimRoomCommands
import com.personal.laserplan.geometry.bim.BimSlab
import com.personal.laserplan.geometry.bim.BimSlabCommands
import com.personal.laserplan.geometry.bim.BimSlabCatalog
import com.personal.laserplan.geometry.bim.BimSlabId
import com.personal.laserplan.geometry.bim.BimModelException
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimStairShape
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimRoofForm
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimColumnPlacement
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimGridSpec
import com.personal.laserplan.geometry.bim.BimFoundation
import com.personal.laserplan.geometry.bim.BimFoundationIds
import com.personal.laserplan.geometry.bim.BimStoreys
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimBuildingGeometry
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimBuildingDefaults
import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimSlabType
import com.personal.laserplan.geometry.bim.BimSlabTypeId
import com.personal.laserplan.geometry.bim.BimSpaceId
import com.personal.laserplan.geometry.bim.BimSpace
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.personal.laserplan.bim.session.BimDocumentSession
import com.personal.laserplan.geometry.bim.BimCutPlane
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimNumericOrigin
import com.personal.laserplan.geometry.bim.BimNumericParameterIds
import com.personal.laserplan.geometry.bim.BimParameterProvenance
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPlanProjection
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimStairFit
import com.personal.laserplan.geometry.bim.BimOutlines
import com.personal.laserplan.geometry.bim.BimRingBeam
import com.personal.laserplan.geometry.bim.BimRingBeams
import com.personal.laserplan.geometry.bim.BimSnapReference
import com.personal.laserplan.geometry.bim.BimRoofHole
import com.personal.laserplan.geometry.bim.BimSnapEngine
import com.personal.laserplan.geometry.bim.BimSnapContext
import com.personal.laserplan.geometry.bim.BimSnapKind
import com.personal.laserplan.geometry.bim.BimSnapCandidate
import com.personal.laserplan.geometry.bim.BimSnapResult
import com.personal.laserplan.geometry.bim.BimAngularConstraint
import com.personal.laserplan.geometry.bim.BimCornerSnap
import com.personal.laserplan.geometry.bim.BimDimensionReference
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimTitleBlock
import com.personal.laserplan.geometry.bim.BimAnchorKind
import com.personal.laserplan.geometry.bim.BimDimensionAnchor
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDimensionOrientation
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimWallDimensions
import com.personal.laserplan.geometry.bim.derivation.BimCancellation
import com.personal.laserplan.geometry.bim.derivation.BimDerivationState
import com.personal.laserplan.geometry.bim.derivation.BimDerivationTarget
import com.personal.laserplan.geometry.bim.derivation.BimDerivationUsability
import com.personal.laserplan.geometry.bim.derivation.BimDerivationValue
import com.personal.laserplan.geometry.bim.BimWallEditorCommands
import com.personal.laserplan.geometry.bim.BimWallRuns
import com.personal.laserplan.geometry.bim.BimWallConnection
import com.personal.laserplan.geometry.bim.BimWallCreationCommand
import com.personal.laserplan.geometry.bim.BimWallReference
import com.personal.laserplan.geometry.bim.BimWallReferenceBuilder
import com.personal.laserplan.bim.project.BimDrawingPreferences
import com.personal.laserplan.bim.project.BimDrawingSettings
import com.personal.laserplan.geometry.bim.BimWallEnd
import com.personal.laserplan.geometry.bim.BimConnectionCandidate
import com.personal.laserplan.geometry.bim.BimExactGeometry
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimWallType
import com.personal.laserplan.geometry.bim.BimWallTypeId
import com.personal.laserplan.geometry.bim.BimWallTypeCommands
import com.personal.laserplan.geometry.bim.BimWallFunction
import com.personal.laserplan.geometry.bim.BimWallCatalog
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimOpeningPlacement
import com.personal.laserplan.geometry.bim.BimOpeningStyle
import com.personal.laserplan.geometry.bim.BimOpeningStyleId
import com.personal.laserplan.geometry.bim.BimOpeningStyleCommands
import com.personal.laserplan.geometry.bim.BimOpeningCatalog
import com.personal.laserplan.geometry.bim.BimMaterial
import com.personal.laserplan.geometry.bim.BimWallLayer
import com.personal.laserplan.geometry.bim.layersThicknessMm
import java.nio.file.Path
import java.util.concurrent.Executors
import kotlin.math.sqrt
import com.personal.laserplan.geometry.bim.BimLevelCommands
import com.personal.laserplan.geometry.bim.BimTopLink

/** Herramienta activa del editor de planta BIM. */
enum class BimEditorTool { TEXT, AREA, DIMENSION, SELECT, WALL, OPENING, ROOM, SLAB, HOLE, COLUMN, STAIR, ROOF, BEAM }

/** Medidas con las que se coloca un hueco; el alféizar solo cuenta en ventanas. */
data class BimOpeningSize(val widthMm: Double, val heightMm: Double, val sillMm: Double = 0.0)

private val DEFAULT_OPENING_SIZES = mapOf(
    BimOpeningType.DOOR to BimOpeningSize(900.0, 2100.0),
    BimOpeningType.WINDOW to BimOpeningSize(1200.0, 1200.0, 900.0),
    BimOpeningType.PASSAGE to BimOpeningSize(900.0, 2100.0)
)

/** Dos extremos a la espera de confirmación; no ha creado identidades ni cambios. */
data class BimPendingConnection(val start: BimWallEnd, val end: BimWallEnd)

/** Capturas que el usuario puede activar, con su nombre visible y en el orden del menú. */
val BIM_SNAP_OPTIONS: List<Pair<String, Set<BimSnapKind>>> = listOf(
    "Extremo / nodo" to setOf(
        BimSnapKind.NODE, BimSnapKind.VERTEX, BimSnapKind.ENDPOINT, BimSnapKind.DRAFTING_POINT
    ),
    "Punto medio" to setOf(BimSnapKind.MIDPOINT),
    "Intersección" to setOf(BimSnapKind.INTERSECTION),
    "Perpendicular" to setOf(BimSnapKind.PERPENDICULAR),
    "Sobre el eje" to setOf(BimSnapKind.ON_AXIS),
    "Esquina de muro" to setOf(BimSnapKind.FACE_CORNER),
    "Cara de muro" to setOf(BimSnapKind.FACE),
    "Alineado (horizontal / vertical)" to setOf(BimSnapKind.TRACKING),
    "Extensión" to setOf(BimSnapKind.EXTENSION),
    "Paralelo" to setOf(BimSnapKind.PARALLEL),
    "Centro y cuadrante" to setOf(BimSnapKind.CENTER, BimSnapKind.QUADRANT)
)

/** Capturas del eje, que no se usan al dibujar por una cara. */
private val AXIS_SNAP_KINDS = setOf(
    BimSnapKind.NODE, BimSnapKind.MIDPOINT, BimSnapKind.ON_AXIS, BimSnapKind.INTERSECTION,
    BimSnapKind.PERPENDICULAR, BimSnapKind.EXTENSION, BimSnapKind.PARALLEL
)

/** Qué hace un toque mientras se edita un contorno. */
enum class BimOutlineMode { MOVE, ADD, REMOVE, HOLE }

/** Modo de edición de ejes: el elegido, el que se arrastra y cómo se mueve. */
data class BimAxisEdit(
    val selected: BimDraftingId? = null,
    /** El siguiente toque sitúa un eje paralelo al elegido. */
    val adding: Boolean = false,
    val withElements: Boolean = false,
    /** Desplazamiento en mm mientras se arrastra. */
    val delta: Double? = null
)

/** Edición de contorno: de un forjado o de una cubierta, con la silueta que se está arrastrando. */
data class BimOutlineEdit(
    val slabId: BimSlabId? = null,
    val roofId: BimBuildingId? = null,
    val mode: BimOutlineMode = BimOutlineMode.MOVE,
    val preview: List<BimPoint2>? = null,
    /** Borde tocado, para escribir cuánto moverlo. */
    val askEdge: Int? = null,
    /** Hueco que se está retocando; nulo es el contorno exterior. */
    val holeId: BimBuildingId? = null,
    /** Referencias a las que está enganchado lo que se arrastra. */
    val guides: List<BimSnapReference> = emptyList()
)

/** Opciones de la escalera [stairId]; [index] es la puesta. */
data class BimStairChoice(val stairId: BimBuildingId, val options: List<BimStair>, val index: Int = 0) {
    val current: BimStair get() = options[index]
}

/** Estado inmutable de presentación; no contiene un segundo modelo editable. */
data class BimEditorUiState(
    val document: BimDocument,
    val activeLevelId: BimLevelId,
    val projection: BimPlanProjection? = null,
    val projectionError: String? = null,
    val projectionRevision: Long? = null,
    val activeTool: BimEditorTool = BimEditorTool.SELECT,
    /** Nombre que recibirá el próximo recinto. */
    val roomName: String = "Salón",
    val selectedSpaceId: BimSpaceId? = null,
    val selectedSlabId: BimSlabId? = null,
    /** Pilar, cubierta, escalera o hueco seleccionado. */
    val selectedElementId: BimBuildingId? = null,
    /** El siguiente toque lleva allí el elemento seleccionado. */
    /** Objeto cuyas propiedades están abiertas en planta; el primer toque solo lo selecciona. */
    val detailsId: String? = null,
    /** Objeto que se está arrastrando o girando, aún sin guardar. */
    val elementPreview: BimBuildingElement? = null,
    /** Forjado o cubierta cuyo contorno se está editando con tiradores. */
    val outline: BimOutlineEdit? = null,
    /** Pieza de cimentación tocada en 3D. */
    val selectedFoundation: String? = null,
    /** Edición de ejes en el plano; nulo fuera de ese modo. */
    val axis: BimAxisEdit? = null,
    /** Escalera recién encajada en un recuadro y las demás que caben en él. */
    val stairFit: BimStairChoice? = null,
    val elementGuides: List<Pair<BimPoint2, BimPoint2>> = emptyList(),
    /** Valores con los que nace cada elemento nuevo. */
    val building: BimBuildingDefaults = BimBuildingDefaults(),
    val roofTypeId: BimSlabTypeId? = null,
    /** En 3D las cubiertas pueden ocultarse para ver el interior. */
    val showRoofs: Boolean = true,
    /** Tipo para los forjados nuevos; nulo es genérico. */
    val slabTypeId: BimSlabTypeId? = null,
    val editingSlabTypeId: BimSlabTypeId? = null,
    val slabThicknessMm: Double = BimSlabCommands.DEFAULT_THICKNESS_MM,
    /** La herramienta Recinto traza líneas divisorias en vez de crear recintos. */
    val dividingRooms: Boolean = false,
    val separatorStart: BimPoint2? = null,
    val selectedSeparatorId: BimDraftingId? = null,
    val snapEnabled: Boolean = true,
    /** Capturas activas cuando Snap está encendido. */
    val snapKinds: Set<BimSnapKind> = BIM_SNAP_OPTIONS.flatMapTo(LinkedHashSet()) { it.second },
    /** Dibuja el punto por encima del dedo, para no taparlo. */
    val offsetAim: Boolean = true,
    /** Línea del muro que se marca al dibujar. */
    val wallReference: BimWallReference = BimWallReference.AXIS,
    /** Grosor de los muros nuevos genéricos. */
    val wallThicknessMm: Double = 150.0,
    /** Tipo de los muros nuevos; nulo (o ausente en este plano) es genérico. */
    val wallTypeId: BimWallTypeId? = null,
    /** Zona climática de invierno (α, A-E) elegida para el proyecto. */
    val climateZone: String? = null,
    /** Altura del plano de corte de la planta, desde el suelo del nivel. */
    val cutHeightMm: Double = BimCutPlane.DEFAULT_HEIGHT_MM,
    /** Papel, escala y trama de la vista de plano. */
    val planSettings: BimPlanSettings = BimPlanSettings(),
    /** Vistas de impresión guardadas y la elegida; -1 es la planta entera. */
    val printViews: List<BimPrintView> = emptyList(),
    val printViewIndex: Int = -1,
    /** Clase de hueco que se está colocando. */
    val openingType: BimOpeningType = BimOpeningType.DOOR,
    val openingSizes: Map<BimOpeningType, BimOpeningSize> = DEFAULT_OPENING_SIZES,
    /** Tipo elegido por clase; vacío es el primero del catálogo, «» sin carpintería. */
    val openingStyleIds: Map<BimOpeningType, String> = emptyMap(),
    /** Tipo de puerta o ventana abierto en su editor. */
    val editingStyleId: BimOpeningStyleId? = null,
    /** Hueco que se ve bajo el dedo, todavía sin colocar. */
    val openingPreview: BimOpening? = null,
    val selectedOpeningId: BimOpeningId? = null,
    /** Tipo abierto en su editor. */
    val editingTypeId: BimWallTypeId? = null,
    val orthoEnabled: Boolean = false,
    /** Al seguir un muro con un giro cercano a 90°, se fija la esquina en L. */
    val cornerSnapEnabled: Boolean = true,
    /** Aviso de la esquina en L que se va a crear. */
    val cornerHint: String? = null,
    /** Ajustes de la herramienta Cota; sin referencia, de punto a punto. */
    val cotaReference: BimDimensionReference? = BimDimensionReference.INTERIOR,
    val cotaWholeWall: Boolean = false,
    val cotaCenters: Boolean = false,
    val cotaOrientation: BimDimensionOrientation = BimDimensionOrientation.ALIGNED,
    /** Primer punto de la siguiente cota y paso de la línea en una cadena. */
    val cotaStart: BimDimensionAnchor? = null,
    val cotaThrough: BimPoint2? = null,
    val selectedDimensionId: BimDraftingId? = null,
    /** El próximo toque recoloca la cota seleccionada. */
    val movingDimension: Boolean = false,
    /** Texto elegido, o punto donde se está escribiendo uno nuevo. */
    val selectedTextId: BimDraftingId? = null,
    val textPoint: BimPoint2? = null,
    val movingText: Boolean = false,
    /** Altura en papel de los textos nuevos. */
    val textSizeMm: Double = 3.5,
    /** Datos del cajetín y norte del proyecto. */
    val titleBlock: BimTitleBlock = BimTitleBlock(),
    /** Línea por la que miden las cotas al tocar. */
    val dimensionReference: BimDimensionReference = BimDimensionReference.INTERIOR,
    /** El siguiente muro sale del final del anterior. */
    val chainWalls: Boolean = false,
    val gridSnapEnabled: Boolean = false,
    val polarEnabled: Boolean = false,
    val polarStepDegrees: Double = 15.0,
    val gridSizeMm: Double = 100.0,
    val distanceInputMm: String = "",
    val snapCandidate: BimSnapCandidate? = null,
    val pendingWallStart: BimPoint2? = null,
    /** Extremo inicial ya resuelto, ligado a la revisión en que se eligió. */
    val pendingStart: BimWallEnd? = null,
    /** Forjado o cubierta por dos esquinas, sin muros que lo cierren. */
    val freeContour: Boolean = false,
    /** Primer punto de la viga o del contorno libre que se está trazando. */
    val beamStart: BimPoint2? = null,
    /** Conexión previsualizada que cambiaría muros existentes. */
    val pendingConnection: BimPendingConnection? = null,
    val previewCandidate: BimConnectionCandidate? = null,
    val previewPoint: BimPoint2? = null,
    val selectedWallId: BimWallId? = null,
    /** El usuario tocó el muro seleccionado: se muestran solo sus propiedades. */
    val propertiesOpen: Boolean = false,
    val viewport: BimViewportTransform = BimViewportTransform(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val saveStatus: String = "Documento nuevo",
    val loadWarning: String? = null,
    val migrationRequired: Boolean = false,
    val storageError: String? = null,
    val message: String = "Activa Muro, toca el inicio y arrastra el extremo para previsualizar el muro."
) {
    /** Tipo con el que se dibuja en este plano. */
    val drawingType: BimWallType? get() = wallTypeId?.let(document::wallType)
    /** Carpintería de los huecos nuevos de la clase activa; nulo si va sin ella. */
    val drawingStyle: BimOpeningStyle? get() {
        val chosen = openingStyleIds[openingType]
        if (chosen == "" || openingType == BimOpeningType.PASSAGE) return null
        val stored = chosen?.let { document.openingStyle(BimOpeningStyleId(it)) }?.takeIf { it.category == openingType }
        if (stored != null) return stored
        val template = BimOpeningCatalog.templates.first { it.category == openingType }
        return document.openingStyles().firstOrNull { it.category == openingType && it.name == template.name }
            ?: template
    }
    /** Grosor del muro que se va a dibujar. */
    val drawingThicknessMm: Double get() = drawingType?.thicknessMm ?: wallThicknessMm
}

/**
 * Adaptador MVVM de la sesión documental BIM-2.
 *
 * El coordinador de la sesión publica documento, historial y derivaciones. La
 * proyección y el almacenamiento trabajan en colas independientes; la vista solo
 * muestra la planta que el agregado declara consumible para la revisión vigente.
 */
class BimEditorViewModel(
    private val directory: Path,
    private val preferences: BimDrawingPreferences? = null
) : ViewModel() {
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
        preferences?.load(initialDocument.id.value)?.let { saved ->
            state = state.copy(
                wallReference = saved.wallReference ?: state.wallReference,
                wallThicknessMm = saved.wallThicknessMm ?: state.wallThicknessMm,
                wallTypeId = saved.wallTypeId?.let(::BimWallTypeId),
                climateZone = saved.climateZone,
                cutHeightMm = saved.cutHeightMm ?: state.cutHeightMm,
                planSettings = decodePlan(saved.plan),
                printViews = BimPrintView.decode(saved.printViews),
                printViewIndex = saved.printView ?: -1,
                titleBlock = BimTitleBlock.decode(saved.titleBlock),
                chainWalls = saved.chainWalls ?: true,
                cotaReference = saved.cota?.split(':')?.getOrNull(0)?.let { name ->
                    BimDimensionReference.values().firstOrNull { it.name == name }
                } ?: if (saved.cota?.startsWith("POINTS") == true) null else BimDimensionReference.INTERIOR,
                cotaWholeWall = saved.cota?.split(':')?.getOrNull(1) == "true",
                cotaCenters = saved.cota?.split(':')?.getOrNull(2) == "true",
                cotaOrientation = BimDimensionOrientation.values()
                    .firstOrNull { it.name == saved.cota?.split(':')?.getOrNull(3) }
                    ?: BimDimensionOrientation.ALIGNED,
                dimensionReference = BimDimensionReference.values()
                    .firstOrNull { it.name == saved.dimensionReference } ?: BimDimensionReference.INTERIOR,
                cornerSnapEnabled = saved.cornerSnap ?: true,
                openingSizes = state.openingSizes + decodeSizes(saved.openingSizes),
                openingStyleIds = decodeStyles(saved.openingStyles),
                slabThicknessMm = saved.slabThicknessMm ?: state.slabThicknessMm,
                slabTypeId = saved.slabTypeId?.let(::BimSlabTypeId),
                building = decodeBuilding(saved.building),
                roofTypeId = saved.roofTypeId?.let(::BimSlabTypeId),
                offsetAim = saved.offsetAim ?: state.offsetAim,
                snapKinds = saved.snapKinds ?: state.snapKinds
            )
        }
        scheduleProjection()
    }

    /** Cambia la herramienta y descarta cualquier previsualización anterior. */
    fun setTool(tool: BimEditorTool) {
        state = state.copy(beamStart = null)
        state = state.copy(
            activeTool = tool,
            axis = null,
            selectedFoundation = null,
            cotaStart = null,
            cotaThrough = null,
            selectedDimensionId = null,
            movingDimension = false,
            selectedTextId = null,
            textPoint = null,
            movingText = false,
            cornerHint = null,
            pendingWallStart = null,
            pendingStart = null,
            pendingConnection = null,
            previewCandidate = null,
            previewPoint = null,
            snapCandidate = null,
            distanceInputMm = "",
            openingPreview = null,
            selectedOpeningId = null,
            selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, elementPreview = null, elementGuides = emptyList(),
            stairFit = null,
            outline = null,
            separatorStart = null,
            selectedSeparatorId = null,
            editingStyleId = null,
            selectedWallId = if (tool == BimEditorTool.OPENING) null else state.selectedWallId,
            message = when (tool) {
                BimEditorTool.WALL ->
                    "Toca el punto inicial; después arrastra el extremo para previsualizar o toca el punto final."
                BimEditorTool.OPENING -> "Toca un muro, desliza y suelta."
                BimEditorTool.ROOM -> "Toca dentro de una zona cerrada."
                BimEditorTool.HOLE -> "Toca el centro del hueco en el forjado."
                BimEditorTool.COLUMN -> "Toca donde va el pilar."
                BimEditorTool.STAIR -> "Toca donde arranca la escalera."
                BimEditorTool.ROOF -> "Toca dentro del edificio para cubrirlo."
                BimEditorTool.BEAM -> "Toca el pilar o punto donde empieza la viga."
                BimEditorTool.SLAB -> "Toca dentro del edificio para poner su forjado."
                BimEditorTool.TEXT -> "Toca dónde va el texto."
                BimEditorTool.AREA -> "Arrastra para marcar el área que quieres imprimir."
                BimEditorTool.DIMENSION -> if (state.cotaWholeWall) "Toca un muro para acotarlo entero."
                    else "Toca el primer punto de la cota."
                BimEditorTool.SELECT -> "Toca un muro, un hueco o un recinto para seleccionarlo."
            }
        )
    }

    /**
     * Resuelve un toque contra el documento BIM. El primer punto de un muro es
     * transitorio; el segundo lo crea, salvo que conectar cambie la topología
     * existente, en cuyo caso queda una previsualización a la espera de
     * [confirmConnection] o [cancelConnection].
     */
    fun onCanvasTap(
        point: BimPoint2,
        hitToleranceMm: Double = 250.0,
        gridSizeMm: Double = state.gridSizeMm
    ) {
        if (state.storageError != null || state.migrationRequired) return
        if (state.activeTool == BimEditorTool.OPENING) {
            previewOpening(point, hitToleranceMm)
            placeOpening()
            return
        }
        if (state.activeTool == BimEditorTool.TEXT || state.activeTool == BimEditorTool.SELECT) {
            val moving = selectedText()
            if (state.movingText && moving != null) {
                state = state.copy(movingText = false)
                runDimensionEdit("Texto movido.") { BimCommand.PutDrafting(moving.copy(anchor = point)) }
                return
            }
            val found = textAt(point, hitToleranceMm)
            if (found != null) {
                selectText(found.id)
                return
            }
            if (state.activeTool == BimEditorTool.TEXT) {
                state = state.copy(selectedTextId = null, textPoint = point, message = "Escribe el texto.")
                return
            }
            if (state.selectedTextId != null) state = state.copy(selectedTextId = null)
        }
        if (state.activeTool == BimEditorTool.DIMENSION) {
            placeDimension(point, hitToleranceMm)
            return
        }
        if (state.activeTool == BimEditorTool.SELECT) {
            val moving = selectedDimension()
            if (state.movingDimension && moving != null) {
                moveDimension(moving, point)
                return
            }
            val dimension = dimensionAt(point, hitToleranceMm)
            if (dimension != null) {
                selectDimension(dimension.id)
                return
            }
            if (state.selectedDimensionId != null) state = state.copy(selectedDimensionId = null)
            val opening = openingAt(point, hitToleranceMm)
            if (opening != null) {
                if (opening.id == state.selectedOpeningId) state = state.copy(detailsId = opening.id.value)
                else selectOpening(opening.id)
                return
            }
            val element = elementAt(point, hitToleranceMm, false)
            if (element != null) {
                if (element.id == state.selectedElementId) state = state.copy(detailsId = element.id.value)
                else selectElement(element.id)
                return
            }
            if (state.selectedElementId != null) state = state.copy(selectedElementId = null)
            // Dentro de un recinto manda el recinto, salvo que se toque el propio muro.
            val line = separatorAt(point, hitToleranceMm)
            if (line != null) {
                selectSeparator(line.id)
                return
            }
            val footing = if (wallAt(point, hitToleranceMm) == null) foundationAt(point) else null
            if (footing != null) {
                selectFoundation(footing)
                return
            }
            if (state.selectedFoundation != null) state = state.copy(selectedFoundation = null)
            val room = if (wallAt(point, 0.0) == null) roomAt(point) else null
            // Fuera de recintos y muros se puede tocar el forjado.
            val slab = if (room == null && wallAt(point, hitToleranceMm) == null) slabAt(point) else null
            when {
                room != null -> selectSpace(room.id)
                slab != null -> selectSlab(slab.id)
                else -> selectWallAt(point, hitToleranceMm)
            }
            return
        }
        if (state.activeTool == BimEditorTool.BEAM) {
            placeBeam(point, hitToleranceMm)
            return
        }
        if (state.freeContour &&
            (state.activeTool == BimEditorTool.SLAB || state.activeTool == BimEditorTool.ROOF)
        ) {
            placeFree(point, hitToleranceMm)
            return
        }
        if (state.activeTool == BimEditorTool.SLAB) {
            placeSlab(point)
            return
        }
        if (state.activeTool in setOf(
                BimEditorTool.HOLE, BimEditorTool.COLUMN, BimEditorTool.STAIR, BimEditorTool.ROOF
            )
        ) {
            placeElement(point, hitToleranceMm)
            return
        }
        if (state.activeTool == BimEditorTool.ROOM) {
            if (state.dividingRooms) placeSeparatorPoint(point, hitToleranceMm) else placeRoom(point)
            return
        }
        if (state.pendingConnection != null) {
            state = state.copy(message = "Confirma o cancela la conexión antes de seguir dibujando.")
            return
        }
        val start = state.pendingStart
        if (start != null) {
            val distanceText = state.distanceInputMm.trim()
            if (distanceText.isNotEmpty()) {
                val distance = distanceText.replace(',', '.').toDoubleOrNull()
                if (distance == null || !distance.isFinite() || distance <= 0.0) {
                    state = state.copy(message = "La longitud fija debe ser un número positivo y finito en mm.")
                    return
                }
            }
        }
        val (end, marker) = resolveEnd(point, hitToleranceMm, gridSizeMm)
        val candidate = (end as? BimWallEnd.Connected)?.candidate
        if (candidate is BimConnectionCandidate.NotRepresentable ||
            candidate is BimConnectionCandidate.CollinearOverlap
        ) {
            state = state.copy(previewCandidate = candidate, message = describe(candidate))
            return
        }
        if (start == null) {
            state = state.copy(
                pendingWallStart = end.point,
                pendingStart = end,
                previewPoint = end.point,
                previewCandidate = candidate,
                snapCandidate = marker,
                selectedWallId = null,
                message = "Inicio definido. " + (candidate?.let { describe(it) + " " } ?: "") +
                    "Arrastra el extremo y suelta, o toca el punto final."
            )
            return
        }
        val byFace = state.snapEnabled && state.distanceInputMm.isBlank() &&
            (restsOnWall(start) || restsOnWall(end))
        if (state.wallReference != BimWallReference.AXIS || byFace) {
            createReferencedWall(start.point, end.point)
            return
        }
        // El punto se fija al soltar. Solo se pregunta cuando hay varias soluciones.
        if (needsChoice(start) || needsChoice(end)) {
            state = state.copy(
                pendingConnection = BimPendingConnection(allHosts(start), allHosts(end)),
                previewPoint = end.point,
                previewCandidate = candidate,
                snapCandidate = marker,
                message = "Hay varios nodos en ese punto: elige cuál conservar."
            )
        } else {
            createWall(allHosts(start), allHosts(end))
        }
    }

    /** Extremo suelto apoyado en la cara o el cuerpo de un muro: se une a su eje. */
    private fun restsOnWall(end: BimWallEnd): Boolean =
        end is BimWallEnd.Free && state.document.walls().any { wall ->
            if (wall.levelId != state.activeLevelId) return@any false
            val start = state.document.node(wall.startNodeId)?.position ?: return@any false
            val stop = state.document.node(wall.endNodeId)?.position ?: return@any false
            distanceToSegment(end.point, start, stop) <= wall.thicknessMm / 2.0 + 0.5
        }

    /** Publica en un único comando las divisiones, uniones y el muro previsualizados. */
    fun confirmConnection() {
        if (state.storageError != null || state.migrationRequired) return
        val pending = state.pendingConnection ?: return
        createWall(pending.start, pending.end)
    }

    private fun needsChoice(end: BimWallEnd): Boolean =
        end is BimWallEnd.Connected && end.candidate is BimConnectionCandidate.AmbiguousCoincidentNodes

    /** En un cruce la única solución válida es dividir todos los muros que pasan por él. */
    private fun allHosts(end: BimWallEnd): BimWallEnd {
        val candidate = (end as? BimWallEnd.Connected)?.candidate
        return if (candidate is BimConnectionCandidate.WallAxisIntersection) {
            end.copy(hostWallIds = candidate.hostWallIds)
        } else end
    }

    /** Descarta la previsualización sin tocar documento, historial ni archivos. */
    fun cancelConnection() {
        state = state.copy(
            pendingConnection = null,
            previewPoint = null,
            previewCandidate = null,
            snapCandidate = null,
            message = "Conexión cancelada. Toca otro punto final o cancela el muro."
        )
    }

    /** Elige el nodo que se conserva entre varios coincidentes. */
    fun chooseSurvivorNode(atStart: Boolean, nodeId: BimNodeId) {
        updatePendingEnd(atStart) { it.copy(survivorId = nodeId) }
    }

    /** Incluye o excluye un anfitrión de un cruce. */
    fun toggleHostWall(atStart: Boolean, wallId: BimWallId) {
        updatePendingEnd(atStart) { end ->
            val candidate = end.candidate as? BimConnectionCandidate.WallAxisIntersection
                ?: return@updatePendingEnd end
            if (wallId !in candidate.hostWallIds) return@updatePendingEnd end
            val current = end.hostWallIds.orEmpty()
            end.copy(hostWallIds = if (wallId in current) current - wallId else current + wallId)
        }
    }

    private fun updatePendingEnd(atStart: Boolean, change: (BimWallEnd.Connected) -> BimWallEnd.Connected) {
        val pending = state.pendingConnection ?: return
        val end = (if (atStart) pending.start else pending.end) as? BimWallEnd.Connected ?: return
        val updated = change(end)
        state = state.copy(
            pendingConnection = if (atStart) pending.copy(start = updated) else pending.copy(end = updated)
        )
    }

    private fun createWall(start: BimWallEnd, end: BimWallEnd) {
        // Acabar sobre algo que ya existe cierra la cadena.
        publishWall(end.point, closes = end is BimWallEnd.Connected) {
            BimWallConnection.create(
                state.document, state.activeLevelId, start, end, state.drawingThicknessMm,
                typeId = state.drawingType?.id
            )
        }
    }

    private fun createReferencedWall(start: BimPoint2, end: BimPoint2) {
        publishWall(end, closes = restsOnWall(BimWallEnd.Free(end))) {
            BimWallReferenceBuilder.create(
                state.document, state.activeLevelId, start, end,
                state.wallReference, state.drawingThicknessMm, state.snapEnabled,
                typeId = state.drawingType?.id
            )
        }
    }

    private fun publishWall(next: BimPoint2, closes: Boolean, compose: () -> BimWallCreationCommand) {
        try {
            val creation = compose()
            val result = session.dispatch(creation.command, state.document.revision)
            commitDocument(
                result.document,
                selectedWallId = creation.wallId,
                message = "Muro creado en la revisión " + result.document.revision + "."
            )
            if (!state.chainWalls) {
                state = state.copy(activeTool = BimEditorTool.SELECT, propertiesOpen = false)
            } else {
                continueFrom(next.takeUnless { closes })
            }
        } catch (error: Exception) {
            state = state.copy(
                pendingConnection = null,
                previewPoint = null,
                previewCandidate = null,
                snapCandidate = null,
                message = error.message ?: "No se pudo crear el muro."
            )
        }
    }

    /** Con «Encadenar», deja la herramienta lista; sin [point], espera un inicio nuevo. */
    private fun continueFrom(point: BimPoint2?) {
        val end = point?.let { start ->
            val candidate = if (state.snapEnabled && state.wallReference == BimWallReference.AXIS) {
                BimWallConnection.detect(state.document, state.activeLevelId, start, 1.0)
            } else null
            candidate?.let { BimWallEnd.Connected(it) } ?: BimWallEnd.Free(start)
        }
        state = state.copy(
            activeTool = BimEditorTool.WALL,
            propertiesOpen = false,
            selectedWallId = null,
            cornerHint = null,
            distanceInputMm = "",
            snapCandidate = null,
            previewCandidate = null,
            pendingStart = end,
            pendingWallStart = end?.point,
            previewPoint = end?.point,
            message = if (end == null) "Cadena cerrada. Toca otro punto de inicio o Cancelar."
            else "Sigue el muro: arrastra el siguiente extremo, o Cancelar para terminar."
        )
    }

    private fun selectedText(): BimDraftingText? = state.selectedTextId?.let { id ->
        state.document.draftingItems().firstOrNull { it.id == id } as? BimDraftingText
    }

    /** El texto se ancla por su esquina inferior izquierda. */
    private fun textAt(point: BimPoint2, toleranceMm: Double): BimDraftingText? =
        state.document.draftingItems().filterIsInstance<BimDraftingText>()
            .filter { it.levelId == state.activeLevelId }
            .firstOrNull {
                point.xMm >= it.anchor.xMm - toleranceMm &&
                    point.xMm <= it.anchor.xMm + it.heightMm * 0.55 * it.text.length + toleranceMm &&
                    point.yMm >= it.anchor.yMm - toleranceMm &&
                    point.yMm <= it.anchor.yMm + it.heightMm + toleranceMm
            }

    /** Selecciona un texto o, con nulo, lo suelta. */
    fun selectText(id: BimDraftingId?) {
        state = state.copy(
            selectedTextId = id, textPoint = null, movingText = false, selectedWallId = null,
            selectedOpeningId = null, selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, selectedSeparatorId = null,
            selectedDimensionId = null, propertiesOpen = false,
            message = if (id == null) "Sin selección." else "Texto seleccionado."
        )
    }

    /** Coloca el texto nuevo o cambia el elegido, con la altura actual en papel. */
    fun saveText(content: String) {
        val value = content.trim()
        if (value.isEmpty()) return
        val height = state.textSizeMm * state.planSettings.scale
        val current = selectedText()
        val next = current?.copy(text = value) ?: state.textPoint?.let {
            BimDraftingText(BimDraftingId.generate(), state.activeLevelId, it, value, height)
        } ?: return
        runDimensionEdit("Texto guardado.") { BimCommand.PutDrafting(next) }
        state = state.copy(textPoint = null)
    }

    /** Altura en papel de los textos; cambia también la del elegido. */
    fun setTextSize(sizeMm: Double) {
        state = state.copy(textSizeMm = sizeMm)
        val current = selectedText() ?: return
        runDimensionEdit("Tamaño cambiado.") {
            BimCommand.PutDrafting(current.copy(heightMm = sizeMm * state.planSettings.scale))
        }
    }

    /** Activa o cancela la recolocación del texto elegido. */
    fun startMovingText() {
        state = state.copy(
            movingText = !state.movingText,
            message = if (state.movingText) "Texto seleccionado." else "Toca su nuevo sitio."
        )
    }

    /** Borra el texto elegido o descarta el que se estaba escribiendo. */
    fun deleteText() {
        selectedText()?.let { current ->
            runDimensionEdit("Texto borrado.") { BimCommand.RemoveDrafting(current.id) }
        }
        state = state.copy(selectedTextId = null, textPoint = null)
    }

    /** Guarda el cajetín y el norte del proyecto. */
    fun setTitleBlock(block: BimTitleBlock) {
        state = state.copy(titleBlock = block)
        savePreferences()
    }

    private fun selectedDimension(): BimDimensionLine? = state.selectedDimensionId?.let { id ->
        state.document.draftingItems().firstOrNull { it.id == id } as? BimDimensionLine
    }

    private fun dimensions() = state.document.draftingItems().filterIsInstance<BimDimensionLine>()
        .filter { it.levelId == state.activeLevelId }

    private fun dimensionAt(point: BimPoint2, toleranceMm: Double): BimDimensionLine? = dimensions()
        .map { it to BimDimensions.layout(state.document, it) }
        .map { (line, layout) -> line to distanceToSegment(point, layout.lineFrom, layout.lineTo) }
        .filter { it.second <= toleranceMm }
        .minByOrNull { it.second }?.first

    /** Selecciona una cota o, con nulo, la suelta. */
    fun selectDimension(id: BimDraftingId?) {
        state = state.copy(
            selectedDimensionId = id, movingDimension = false, selectedWallId = null, selectedTextId = null,
            selectedOpeningId = null, selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, selectedSeparatorId = null,
            propertiesOpen = false, message = if (id == null) "Sin selección." else "Cota seleccionada."
        )
    }

    private fun runDimensionEdit(message: String, command: () -> BimCommand) {
        try {
            runWallCommand(command(), message)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo cambiar la cota.")
        }
    }

    /** Cambia el modelo para que la cota seleccionada mida [valueMm]. */
    fun setDimensionValue(valueMm: Double) {
        val line = selectedDimension() ?: return
        runDimensionEdit("Medida cambiada.") { BimDimensions.change(state.document, line, valueMm) }
    }

    /** El candado impide cambios que alteren la medida. */
    fun toggleDimensionLock() {
        val line = selectedDimension() ?: return
        runDimensionEdit(if (line.locked) "Cota libre." else "Cota con candado.") {
            BimCommand.PutDrafting(line.copy(locked = !line.locked))
        }
    }

    /** Activa o cancela la recolocación de la línea de cota. */
    fun startMovingDimension() {
        state = state.copy(
            movingDimension = !state.movingDimension,
            message = if (state.movingDimension) "Cota seleccionada." else "Toca dónde quieres la línea."
        )
    }

    private fun moveDimension(line: BimDimensionLine, point: BimPoint2) {
        val layout = BimDimensions.layout(state.document, line)
        state = state.copy(movingDimension = false)
        runDimensionEdit("Cota movida.") {
            BimCommand.PutDrafting(
                line.copy(offsetMm = BimDimensions.offsetThrough(line, layout.from, layout.to, point))
            )
        }
    }

    /** Borra la cota seleccionada. */
    fun deleteDimension() {
        val line = selectedDimension() ?: return
        runDimensionEdit("Cota borrada.") { BimCommand.RemoveDrafting(line.id) }
        state = state.copy(selectedDimensionId = null)
    }

    private fun changeCota(next: BimEditorUiState) {
        state = next.copy(cotaStart = null, cotaThrough = null)
        savePreferences()
    }

    /** Referencia de las cotas nuevas; nula, de punto a punto. */
    fun setCotaReference(reference: BimDimensionReference?) = changeCota(state.copy(cotaReference = reference))

    fun setCotaWholeWall(wholeWall: Boolean) = changeCota(state.copy(cotaWholeWall = wholeWall))

    fun toggleCotaCenters() = changeCota(state.copy(cotaCenters = !state.cotaCenters))

    fun setCotaOrientation(orientation: BimDimensionOrientation) =
        changeCota(state.copy(cotaOrientation = orientation))

    private fun inRoom(): (BimPoint2) -> Boolean {
        val projection = BimPlanProjector.project(state.document, state.activeLevelId)
        return if (projection is BimProjectionOutcome.Success) BimDimensions.roomTest(projection.projection)
        else { _ -> false }
    }

    /** Separación hacia fuera del muro del primer punto. */
    private fun defaultOffset(line: BimDimensionLine): Double {
        val anchor = line.from
        val wallId = when (anchor.kind) {
            BimAnchorKind.WALL_START, BimAnchorKind.WALL_END -> anchor.target?.let { BimWallId(it) }
            BimAnchorKind.JAMB_START, BimAnchorKind.JAMB_CENTER, BimAnchorKind.JAMB_END ->
                anchor.target?.let { state.document.opening(BimOpeningId(it))?.hostWallId }
            else -> null
        }
        val wall = wallId?.let(state.document::wall) ?: return DIMENSION_OFFSET_MM
        val a = state.document.node(wall.startNodeId)!!.position
        val b = state.document.node(wall.endNodeId)!!.position
        val (ux, uy) = BimDimensions.direction(line, line.from.point, line.to.point)
        val away = (-(b.yMm - a.yMm) * -uy + (b.xMm - a.xMm) * ux) * (if (anchor.side == 0) 1 else anchor.side)
        return if (away >= 0) DIMENSION_OFFSET_MM else -DIMENSION_OFFSET_MM
    }

    private fun newDimension(from: BimDimensionAnchor, to: BimDimensionAnchor, through: BimPoint2?): BimDimensionLine {
        val orientation = if (state.cotaReference == null) state.cotaOrientation
            else BimDimensionOrientation.ALIGNED
        val line = BimDimensionLine(
            BimDraftingId.generate(), state.activeLevelId, from, to, 0.0, orientation
        )
        val offset = if (through == null) defaultOffset(line)
            else BimDimensions.offsetThrough(line, from.point, to.point, through)
        return line.copy(offsetMm = offset)
    }

    private fun placeDimension(point: BimPoint2, toleranceMm: Double) {
        try {
            if (state.cotaWholeWall && state.cotaReference != null) placeWallDimensions(point, toleranceMm)
            else placeSingleDimension(point, toleranceMm)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo acotar.")
        }
    }

    /** Cadena del muro tocado; en un tabique cuenta la cara más cercana al dedo. */
    private fun placeWallDimensions(point: BimPoint2, toleranceMm: Double) {
        val reference = state.cotaReference ?: return
        val wall = wallAt(point, toleranceMm)
        if (wall == null) {
            state = state.copy(message = "Toca un muro para acotarlo entero.")
            return
        }
        val test = inRoom()
        val interior = BimWallDimensions.interiorSide(state.document, wall.id, test)
        val run = BimWallRuns.of(state.document, wall.id)
        val a = state.document.node(run.startNodeId)!!.position
        val b = state.document.node(run.endNodeId)!!.position
        val touched = if ((b.xMm - a.xMm) * (point.yMm - a.yMm) - (b.yMm - a.yMm) * (point.xMm - a.xMm) >= 0) 1 else -1
        val sides = BimDimensions.facingSides(state.document, wall.id, reference, interior, test)
        val side = if (touched in sides) touched else sides.first()
        val chain = BimDimensions.wholeWall(state.document, wall.id, side, state.cotaCenters)
        var through: BimPoint2? = null
        val commands = chain.zipWithNext().map { (from, to) ->
            val line = newDimension(from, to, through)
            through = through ?: BimDimensions.layout(state.document, line).lineFrom
            BimCommand.PutDrafting(line)
        }
        if (commands.isNotEmpty()) runWallCommand(BimCommand.Batch(commands), "Muro acotado.")
    }

    private fun placeSingleDimension(point: BimPoint2, toleranceMm: Double) {
        val reach = maxOf(toleranceMm, 1.0)
        val found = BimDimensions.candidates(state.document, state.activeLevelId, state.cotaReference, inRoom())
            .filter { it.point.distanceTo(point) <= reach }
            .minByOrNull { it.point.distanceTo(point) }
            ?: if (state.cotaReference == null) BimDimensionAnchor(BimAnchorKind.FREE, null, 0, point) else null
        if (found == null) {
            state = state.copy(message = "Acerca el toque a una esquina o a una jamba.")
            return
        }
        val start = state.cotaStart
        if (start == null) {
            state = state.copy(cotaStart = found, cotaThrough = null, message = "Toca el segundo punto.")
            return
        }
        if (start.point.distanceTo(found.point) < 1.0) {
            state = state.copy(cotaStart = null, cotaThrough = null, message = "Cadena terminada.")
            return
        }
        val line = newDimension(start, found, state.cotaThrough)
        val through = BimDimensions.layout(state.document, line).lineFrom
        runWallCommand(BimCommand.PutDrafting(line), "Cota creada. Toca otro punto para seguir la cadena.")
        if (state.document.draftingItems().any { it.id == line.id }) {
            state = state.copy(cotaStart = found, cotaThrough = through)
        }
    }

    /** Pasa a medir por la siguiente línea y lo recuerda. */
    fun cycleDimensionReference() {
        val all = BimDimensionReference.values()
        state = state.copy(dimensionReference = all[(state.dimensionReference.ordinal + 1) % all.size])
        savePreferences()
    }

    /**
     * Deja la línea medida del muro seleccionado en [lengthMm]. Los ángulos no
     * cambian, así que cara y eje crecen lo mismo.
     */
    fun setWallFaceLength(lengthMm: Double, currentMm: Double, moveStart: Boolean) {
        val selected = state.selectedWallId ?: return
        val wall = state.document.wall(selected) ?: return
        val axis = BimWallRuns.of(state.document, selected).lengthMm + lengthMm - currentMm
        runSelectedWallEdit("Longitud cambiada.") {
            BimWallEditorCommands.updateProperties(
                state.document, selected, axis, wall.thicknessMm, wall.heightMm, moveStart
            )
        }
    }

    /** Activa o desactiva el encadenado de muros. */
    fun toggleChainWalls() {
        state = state.copy(chainWalls = !state.chainWalls)
        savePreferences()
    }

    /** Activa o desactiva la esquina en L. */
    fun toggleCornerSnap() {
        changePrecision(state.copy(cornerSnapEnabled = !state.cornerSnapEnabled, cornerHint = null))
        savePreferences()
    }

    /** Ajusta a la perpendicular exacta si el trazo sale de un muro casi a 90°. */
    private fun squareCorner(result: BimSnapResult): BimSnapResult {
        val start = state.pendingWallStart
        if (state.cornerHint != null) state = state.copy(cornerHint = null)
        if (start == null || !state.cornerSnapEnabled || state.orthoEnabled || state.polarEnabled) return result
        val square = BimCornerSnap.perpendicular(state.document, state.activeLevelId, start, result.point)
            ?: return result
        // Una referencia explícita (nodo, intersección…) manda si no está ya a 90°.
        val auxiliary = result.candidate?.kind in setOf(
            null, BimSnapKind.GRID, BimSnapKind.ALIGNMENT, BimSnapKind.ON_AXIS, BimSnapKind.FACE,
            BimSnapKind.TRACKING
        )
        val exact = square.distanceTo(result.point) <= 0.5
        if (!auxiliary && !exact) return result
        state = state.copy(
            cornerHint = "Esquina en L en (" + Math.round(start.xMm) + ", " + Math.round(start.yMm) + ") · Orto 90°"
        )
        return if (exact && !auxiliary) result
        else BimSnapResult(square, result.candidate?.takeIf { it.point.distanceTo(square) <= 1e-9 })
    }

    /**
     * Extremo que produciría el puntero: conectado a un candidato si Snap está
     * activo y hay uno compatible con la longitud fija; si no, libre.
     */
    private fun resolveEnd(
        point: BimPoint2,
        toleranceMm: Double,
        gridSizeMm: Double
    ): Pair<BimWallEnd, BimSnapCandidate?> {
        val start = state.pendingWallStart
        val resolved = squareCorner(resolveDrawingPoint(point, toleranceMm, gridSizeMm))
        val target = if (start == null) resolved.point else applyDistanceInput(start, resolved.point)
        val marker = resolved.candidate.takeIf { target == resolved.point }
        // Cara y esquina son puntos fuera del eje: se respetan, sin conectar.
        val onFace = marker?.kind == BimSnapKind.FACE || marker?.kind == BimSnapKind.FACE_CORNER
        if (state.snapEnabled && !onFace && state.wallReference == BimWallReference.AXIS) {
            val candidate = BimWallConnection.detect(state.document, state.activeLevelId, target, toleranceMm)
            val fixedLength = start != null && state.distanceInputMm.isNotBlank()
            if (candidate != null && (!fixedLength || candidate.point == target)) {
                return BimWallEnd.Connected(candidate) to marker
            }
        }
        return BimWallEnd.Free(captured(target, marker, start)) to marker
    }

    /**
     * Un punto nuevo se registra a 0,001 mm para que su eje admita divisiones
     * exactas. Las referencias explícitas y las coordenadas heredadas del inicio
     * (Orto) se conservan tal cual.
     */
    private fun captured(point: BimPoint2, marker: BimSnapCandidate?, start: BimPoint2?): BimPoint2 {
        when (marker?.kind) {
            BimSnapKind.VERTEX, BimSnapKind.ENDPOINT, BimSnapKind.DRAFTING_POINT,
            BimSnapKind.CENTER, BimSnapKind.QUADRANT, BimSnapKind.AXIS_CROSS -> return point
            else -> Unit
        }
        val x = if (point.xMm == start?.xMm) point.xMm else BimExactGeometry.capture(point.xMm)
        val y = if (point.yMm == start?.yMm) point.yMm else BimExactGeometry.capture(point.yMm)
        return BimPoint2(x, y)
    }

    private fun changesTopology(end: BimWallEnd): Boolean =
        end is BimWallEnd.Connected && end.candidate !is BimConnectionCandidate.ExistingNode

    private fun describe(candidate: BimConnectionCandidate): String = when (candidate) {
        is BimConnectionCandidate.ExistingNode -> "Conectado a un nodo existente."
        is BimConnectionCandidate.WallAxisPoint -> "Se dividirá el muro resaltado."
        is BimConnectionCandidate.WallAxisIntersection -> "Se dividirán los muros del cruce."
        is BimConnectionCandidate.AmbiguousCoincidentNodes -> "Hay varios nodos en el mismo punto."
        is BimConnectionCandidate.CollinearOverlap ->
            "Hay muros superpuestos: no se divide ninguno. Desactiva Snap para dibujar sin conectar."
        is BimConnectionCandidate.NotRepresentable ->
            "No hay un punto exacto sobre ese muro en este lugar. Desactiva Snap para dibujar sin conectar."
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
        if (state.activeTool != BimEditorTool.WALL || state.pendingConnection != null
        ) return
        if (point == null) {
            state = state.copy(previewPoint = null, previewCandidate = null, snapCandidate = null)
            return
        }
        val (end, marker) = resolveEnd(point, toleranceMm, gridSizeMm)
        val candidate = (end as? BimWallEnd.Connected)?.candidate
        if (state.previewPoint != end.point || state.snapCandidate != marker ||
            state.previewCandidate != candidate
        ) {
            state = state.copy(previewPoint = end.point, previewCandidate = candidate, snapCandidate = marker)
        }
    }

    /** Activa/desactiva las capturas geométricas del documento BIM. */
    fun toggleSnap() { changePrecision(state.copy(snapEnabled = !state.snapEnabled)) }

    /** Activa o desactiva un grupo de capturas. */
    fun toggleSnapKinds(kinds: Set<BimSnapKind>) {
        val active = state.snapKinds.containsAll(kinds)
        changePrecision(state.copy(snapKinds = if (active) state.snapKinds - kinds else state.snapKinds + kinds))
        savePreferences()
    }

    /** Alterna entre dibujar por encima del dedo o justo bajo él. */
    fun toggleOffsetAim() {
        state = state.copy(offsetAim = !state.offsetAim)
        savePreferences()
    }

    /** Elige y recuerda la línea por la que se dibujan los muros. */
    fun setWallReference(reference: BimWallReference) {
        changePrecision(state.copy(wallReference = reference))
        savePreferences()
    }

    /** Cambia y recuerda el grosor de los muros nuevos. */
    fun setWallThickness(thicknessMm: Double) {
        if (!thicknessMm.isFinite() || thicknessMm <= 0.0) return
        state = state.copy(wallThicknessMm = thicknessMm)
        savePreferences()
    }

    /**
     * Elige el tipo con el que se dibuja desde ahora y, con un muro seleccionado,
     * también el de ese muro. Tocar un muro, sin elegir tipo, no lo cambia.
     */
    fun chooseWallType(typeId: BimWallTypeId?) {
        val selected = state.selectedWallId
        if (state.activeTool == BimEditorTool.SELECT && selected != null) {
            runSelectedWallEdit("Tipo del muro cambiado.") {
                BimWallTypeCommands.assign(state.document, selected, typeId)
            }
            state = state.copy(wallTypeId = typeId)
        } else {
            changePrecision(state.copy(wallTypeId = typeId))
        }
        savePreferences()
    }

    /** Crea un tipo con el grosor actual, lo usa y abre su editor. */
    fun newWallType() {
        val selected = state.selectedWallId?.takeIf { state.activeTool == BimEditorTool.SELECT }
        val wall = selected?.let(state.document::wall)
        createWallType(
            "Tipo de muro", wall?.typeId?.let(state.document::wallType)?.function ?: BimWallFunction.PARTITION,
            wall?.thicknessMm ?: state.drawingThicknessMm
        )
    }

    /** Copia independiente de un tipo, que pasa a ser el usado. */
    fun duplicateWallType(typeId: BimWallTypeId) {
        val source = state.document.wallType(typeId) ?: return
        createWallType(source.name, source.function, source.thicknessMm, source.layers, source)
    }

    /** Crea un tipo a partir de una solución predefinida. */
    fun newWallTypeFromTemplate(template: BimWallCatalog.Template) {
        createWallType(
            template.name, template.function, layersThicknessMm(template.layers), template.layers
        )
    }

    /** Cambia de lado la cara exterior del muro seleccionado. */
    fun flipSelectedWall() {
        val selected = state.selectedWallId ?: return
        runSelectedWallEdit("Muro volteado.") { BimWallTypeCommands.flip(state.document, selected) }
    }

    private fun createWallType(
        baseName: String,
        function: BimWallFunction,
        thicknessMm: Double,
        layers: List<BimWallLayer> = emptyList(),
        source: BimWallType? = null
    ) {
        if (state.storageError != null || state.migrationRequired) return
        val type = BimWallType(
            BimWallTypeId.generate(), BimWallTypeCommands.freeName(state.document, baseName),
            function, thicknessMm, layers, source?.acousticRaDba, source?.fireResistance
        )
        val selected = state.selectedWallId?.takeIf { state.activeTool == BimEditorTool.SELECT }
        val message = "Tipo «" + type.name + "» creado."
        if (selected != null) {
            runSelectedWallEdit(message) {
                BimWallTypeCommands.assign(state.document, selected, type.id, type)
            }
        } else {
            runWallCommand(BimWallTypeCommands.create(state.document, type), message)
        }
        if (state.document.wallType(type.id) != null) {
            state = state.copy(wallTypeId = type.id, editingTypeId = type.id)
            savePreferences()
        }
    }

    /** Zona climática de invierno del proyecto; solo orienta el valor U. */
    fun setClimateZone(zone: String?) {
        state = state.copy(climateZone = zone)
        savePreferences()
    }

    /** Cambia la altura del plano de corte; es un ajuste de la vista. */
    fun setCutHeight(heightMm: Double) {
        if (!heightMm.isFinite() || heightMm <= 0.0) {
            state = state.copy(message = "La altura de corte debe ser mayor que cero.")
            return
        }
        state = state.copy(cutHeightMm = heightMm)
        savePreferences()
    }

    /** Cambia el papel, la escala o la trama del plano. */
    fun setPlanSettings(settings: BimPlanSettings) {
        state = state.copy(planSettings = settings)
        savePreferences()
    }

    /** Guarda las vistas de impresión y cuál está elegida. */
    fun setPrintViews(views: List<BimPrintView>, index: Int) {
        state = state.copy(printViews = views, printViewIndex = index.coerceIn(-1, views.size - 1))
        savePreferences()
    }

    private fun decodePlan(text: String?): BimPlanSettings {
        val parts = text?.split(':').orEmpty()
        val defaults = BimPlanSettings()
        return BimPlanSettings(
            BimPaper.values().firstOrNull { it.name == parts.getOrNull(0) } ?: defaults.paper,
            parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in BimPlanSettings.SCALES } ?: defaults.scale,
            parts.getOrNull(2)?.toBooleanStrictOrNull() ?: defaults.hatched,
            parts.getOrNull(3)?.toBooleanStrictOrNull() ?: defaults.tags,
            parts.getOrNull(4)?.toBooleanStrictOrNull() ?: defaults.schedule
        )
    }

    /** Guarda un material y sus datos; afecta a todos los tipos que lo usan. */
    fun saveMaterial(material: BimMaterial) {
        runWallCommand(BimCommand.PutMaterial(material), "Material «" + material.name + "» guardado.")
    }

    /** Abre o cierra el editor de un tipo. */
    fun editWallType(typeId: BimWallTypeId?) {
        state = state.copy(editingTypeId = typeId)
    }

    /** Guarda el tipo y actualiza todos sus muros en un solo paso. */
    fun saveWallType(type: BimWallType) {
        try {
            runWallCommand(
                BimWallTypeCommands.update(state.document, type.copy(name = type.name.trim())),
                "Tipo «" + type.name.trim() + "» guardado."
            )
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo guardar el tipo.")
        }
    }

    /** Borra un tipo que no use ningún muro. */
    fun deleteWallType(typeId: BimWallTypeId) {
        if (state.document.walls().any { it.typeId == typeId }) {
            state = state.copy(message = "Hay muros con este tipo: cámbialos antes de borrarlo.")
            return
        }
        runWallCommand(BimCommand.RemoveWallType(typeId), "Tipo borrado.")
        if (state.document.wallType(typeId) == null) state = state.copy(editingTypeId = null, editingSlabTypeId = null)
    }

    private fun encodeBuilding(d: BimBuildingDefaults) = listOf(
        d.columnCircular, d.columnWidthMm, d.columnDepthMm, d.columnRotationDeg, d.columnMaterial,
        d.roofForm.name, d.roofSlopePercent, d.roofDirectionDeg, d.roofOverhangMm, d.stairShape.name,
        d.stairWidthMm, d.stairTreadMm, d.stairDirectionDeg, d.holeWidthMm, d.holeDepthMm
    ).joinToString(";")

    private fun decodeBuilding(text: String?): BimBuildingDefaults = runCatching {
        val p = text!!.split(';')
        BimBuildingDefaults(
            p[0].toBoolean(), p[1].toDouble(), p[2].toDouble(), p[3].toDouble(), p[4],
            BimRoofForm.valueOf(p[5]), p[6].toDouble(), p[7].toDouble(), p[8].toDouble(),
            BimStairShape.valueOf(p[9]), p[10].toDouble(), p[11].toDouble(), p[12].toDouble(),
            p[13].toDouble(), p[14].toDouble()
        )
    }.getOrDefault(BimBuildingDefaults())

    private fun savePreferences() {
        preferences?.save(
            BimDrawingSettings(
                state.wallReference, state.wallThicknessMm, state.offsetAim, state.snapKinds,
                state.wallTypeId?.value, state.climateZone,
                state.openingSizes.entries.joinToString(";") { (type, size) ->
                    listOf(type.name, size.widthMm, size.heightMm, size.sillMm).joinToString(":")
                },
                state.openingStyleIds.entries.joinToString(";") { (type, id) -> type.name + "=" + id },
                state.cutHeightMm,
                state.planSettings.run { "${paper.name}:$scale:$hatched:$tags:$schedule" },
                state.chainWalls,
                state.cornerSnapEnabled,
                state.dimensionReference.name,
                state.run {
                    "${cotaReference?.name ?: "POINTS"}:$cotaWholeWall:$cotaCenters:${cotaOrientation.name}"
                },
                BimPrintView.encode(state.printViews),
                state.printViewIndex,
                state.titleBlock.encode(),
                state.slabThicknessMm,
                state.slabTypeId?.value,
                encodeBuilding(state.building),
                state.roofTypeId?.value
            ),
            state.document.id.value
        )
    }

    /** Activa/desactiva la restricción ortogonal de 90° y desactiva Polar. */
    fun toggleOrtho() { changePrecision(state.copy(orthoEnabled = !state.orthoEnabled, polarEnabled = false)) }

    /** Activa/desactiva la captura a la rejilla visible del viewport. */
    fun toggleGridSnap() { changePrecision(state.copy(gridSnapEnabled = !state.gridSnapEnabled)) }

    /** Activa/desactiva el rastreo polar y desactiva Orto. */
    fun togglePolar() { changePrecision(state.copy(polarEnabled = !state.polarEnabled, orthoEnabled = false)) }

    /** Rota el incremento polar por 15°, 30°, 45° y 90°. */
    fun cyclePolarStep() {
        val next = when (state.polarStepDegrees) {
            15.0 -> 30.0
            30.0 -> 45.0
            45.0 -> 90.0
            else -> 15.0
        }
        changePrecision(state.copy(polarStepDegrees = next, polarEnabled = true, orthoEnabled = false))
    }
    /** Cambiar cómo se captura invalida lo previsualizado, que hay que volver a elegir. */
    private fun changePrecision(updated: BimEditorUiState) {
        state = updated.copy(
            pendingConnection = null, previewPoint = null, previewCandidate = null, snapCandidate = null
        )
    }

    /** Actualiza la longitud fija temporal expresada en milímetros. */
    fun setDistanceInput(value: String) {
        state = state.copy(distanceInputMm = value, pendingConnection = null)
    }

    private fun resolveDrawingPoint(
        point: BimPoint2,
        toleranceMm: Double,
        gridSizeMm: Double
    ): BimSnapResult {
        val enabled = buildSet {
            if (state.snapEnabled) addAll(
                if (state.wallReference == BimWallReference.AXIS) state.snapKinds
                else state.snapKinds - AXIS_SNAP_KINDS
            )
            if (state.polarEnabled) add(BimSnapKind.ALIGNMENT)
        }
        val raw = if (state.snapEnabled || state.gridSnapEnabled || state.polarEnabled) {
            BimSnapEngine.snap(
                state.document, state.activeLevelId, point, toleranceMm,
                BimSnapContext(
                    enabledKinds = enabled,
                    referencePoint = state.pendingWallStart,
                    faceLoops = state.projection?.wallRegions.orEmpty()
                        .flatMap { listOf(it.outerRing) + it.holes },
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

    /** Cambia la clase de hueco que se coloca. */
    fun setOpeningType(type: BimOpeningType) {
        state = state.copy(openingType = type, openingPreview = null)
    }

    /** Recuerda las medidas de los huecos nuevos de la clase activa. */
    fun setOpeningSize(size: BimOpeningSize) {
        if (size.widthMm < 1.0 || size.heightMm < 1.0 || size.sillMm < 0.0) return
        state = state.copy(openingSizes = state.openingSizes + (state.openingType to size))
        savePreferences()
    }

    /**
     * Elige el tipo de los huecos nuevos y, con un hueco seleccionado, el suyo.
     * Nulo deja el hueco sin carpintería.
     */
    fun chooseOpeningStyle(category: BimOpeningType, styleId: BimOpeningStyleId?) {
        val selected = state.selectedOpeningId
        if (selected != null) {
            runStyleEdit("Tipo del hueco cambiado.") {
                BimOpeningStyleCommands.assign(state.document, selected, styleId)
            }
        }
        state = state.copy(
            openingStyleIds = state.openingStyleIds + (category to (styleId?.value ?: "")), openingPreview = null
        )
        savePreferences()
    }

    /** Crea un tipo a partir de [source], lo usa y abre su editor. */
    fun newOpeningStyle(source: BimOpeningStyle) {
        if (state.storageError != null || state.migrationRequired) return
        val style = source.copy(
            id = BimOpeningStyleId.generate(),
            name = BimOpeningStyleCommands.freeName(state.document, source.name)
        )
        val selected = state.selectedOpeningId
        runStyleEdit("Tipo «" + style.name + "» creado.") {
            if (selected != null) BimOpeningStyleCommands.assign(state.document, selected, style.id, style)
            else BimCommand.PutOpeningStyle(style)
        }
        if (state.document.openingStyle(style.id) != null) {
            state = state.copy(
                openingStyleIds = state.openingStyleIds + (style.category to style.id.value),
                editingStyleId = style.id
            )
            savePreferences()
        }
    }

    /** Abre o cierra el editor de un tipo de puerta o ventana. */
    fun editOpeningStyle(id: BimOpeningStyleId?) {
        state = state.copy(editingStyleId = id)
    }

    /** Guarda el tipo y actualiza todos sus huecos en un solo paso. */
    fun saveOpeningStyle(style: BimOpeningStyle) {
        runStyleEdit("Tipo «" + style.name.trim() + "» guardado.") {
            BimOpeningStyleCommands.update(state.document, style.copy(name = style.name.trim()))
        }
    }

    /** Borra un tipo que no use ningún hueco. */
    fun deleteOpeningStyle(id: BimOpeningStyleId) {
        if (state.document.openings().any { it.styleId == id }) {
            state = state.copy(message = "Hay huecos con este tipo: cámbialos antes de borrarlo.")
            return
        }
        runWallCommand(BimCommand.RemoveOpeningStyle(id), "Tipo borrado.")
        if (state.document.openingStyle(id) == null) state = state.copy(editingStyleId = null)
    }

    private fun runStyleEdit(message: String, command: () -> BimCommand) {
        try {
            runWallCommand(command(), message)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo aplicar el cambio.")
        }
    }

    /** Muestra dónde quedaría el hueco bajo el dedo; fuera de un muro no muestra nada. */
    fun previewOpening(point: BimPoint2?, toleranceMm: Double) {
        if (state.activeTool != BimEditorTool.OPENING) return
        val wall = point?.let { wallAt(it, toleranceMm) }
        if (point == null || wall == null) {
            state = state.copy(openingPreview = null)
            return
        }
        val style = state.drawingStyle
        val size = style?.let { BimOpeningSize(it.holeWidthMm, it.holeHeightMm, it.sillMm) }
            ?: state.openingSizes.getValue(state.openingType)
        try {
            val preview = BimOpeningPlacement.place(
                state.document, wall.id, point, state.openingType,
                size.widthMm, size.heightMm, size.sillMm,
                state.openingPreview?.id ?: BimOpeningId.generate()
            )
            state = state.copy(openingPreview = preview.copy(styleId = style?.id))
        } catch (error: Exception) {
            state = state.copy(openingPreview = null, message = error.message ?: "Aquí no cabe.")
        }
    }

    /** Coloca el hueco que se está viendo, sin confirmación. */
    fun placeOpening() {
        val preview = state.openingPreview ?: return
        state = state.copy(openingPreview = null)
        if (state.storageError != null || state.migrationRequired) return
        try {
            val message = "Hueco colocado. Pulsa Deshacer para quitarlo."
            val style = state.drawingStyle?.takeIf { preview.styleId != null }
            val put = BimOpeningPlacement.put(state.document, preview)
            // Un tipo de catálogo entra en el plano la primera vez que se usa.
            val command = if (style != null && state.document.openingStyle(style.id) == null) {
                val added = style.copy(id = BimOpeningStyleId.generate(),
                    name = BimOpeningStyleCommands.freeName(state.document, style.name))
                state = state.copy(openingStyleIds = state.openingStyleIds + (preview.type to added.id.value))
                savePreferences()
                BimCommand.Batch(listOf(
                    BimCommand.PutOpeningStyle(added), BimCommand.PutOpening(preview.copy(styleId = added.id))
                ))
            } else put
            runWallCommand(command, message)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo colocar el hueco.")
        }
    }

    /** Selecciona un hueco y muestra sus propiedades. */
    fun selectOpening(id: BimOpeningId?) {
        state = state.copy(
            selectedOpeningId = id, selectedFoundation = null, selectedDimensionId = null, selectedTextId = null, selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, selectedSeparatorId = null, selectedWallId = null, propertiesOpen = false, editingTypeId = null, editingSlabTypeId = null,
            editingStyleId = null, detailsId = null,
            message = if (id == null) "Sin selección."
            else "Hueco seleccionado. Arrástralo o tócalo otra vez para ver sus propiedades."
        )
    }

    /** Guarda los cambios del hueco seleccionado, si sigue cabiendo. */
    fun updateOpening(opening: BimOpening) {
        try {
            runWallCommand(BimOpeningPlacement.put(state.document, opening), "Hueco actualizado.")
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo cambiar el hueco.")
        }
    }

    /** Borra el hueco seleccionado. */
    fun deleteSelectedOpening() {
        val selected = state.selectedOpeningId ?: return
        runWallCommand(
            BimOpeningPlacement.delete(state.document, selected), "Hueco borrado. Pulsa Deshacer para recuperarlo."
        )
    }

    private fun openingAt(point: BimPoint2, toleranceMm: Double): BimOpening? {
        val wall = wallAt(point, toleranceMm) ?: return null
        val start = state.document.node(wall.startNodeId)!!.position
        val end = state.document.node(wall.endNodeId)!!.position
        val length = start.distanceTo(end)
        val station = ((point.xMm - start.xMm) * (end.xMm - start.xMm) +
            (point.yMm - start.yMm) * (end.yMm - start.yMm)) / length
        return state.document.openings().firstOrNull {
            it.hostWallId == wall.id && station >= it.offsetFromStartMm &&
                station <= it.offsetFromStartMm + it.widthMm
        }
    }

    /** Selecciona o deselecciona un muro por identidad BIM. */
    fun selectFoundation(id: String) {
        val name = BimFoundationIds.describe(state.document, id) ?: return
        selectWall(null)
        state = state.copy(selectedFoundation = id, message = name)
    }

    fun selectWall(id: BimWallId?) {
        state = state.copy(
            selectedFoundation = null,
            selectedWallId = id,
            selectedOpeningId = null,
            selectedDimensionId = null,
            selectedTextId = null,
            selectedSpaceId = null, selectedSlabId = null, selectedElementId = null,
            selectedSeparatorId = null,
            propertiesOpen = id != null,
            editingTypeId = null, editingSlabTypeId = null,
            message = if (id == null) "Sin selección." else "Muro seleccionado."
        )
    }

    /** Edita longitud, espesor y altura mediante un comando validado. */
    fun updateSelectedWall(
        lengthMm: Double,
        thicknessMm: Double,
        heightMm: Double,
        thicknessSourceDecimal: String?,
        heightSourceDecimal: String?,
        moveStart: Boolean? = null
    ) {
        val selected = state.selectedWallId ?: return
        if (state.storageError != null || state.migrationRequired) return
        try {
            val commands = mutableListOf<BimCommand>(
                BimWallEditorCommands.updateProperties(
                    state.document, selected, lengthMm, thicknessMm, heightMm, moveStart
                )
            )
            BimWallRuns.of(state.document, selected).wallIds.forEach { segment ->
                thicknessSourceDecimal?.let { source ->
                    commands += BimCommand.PutParameterProvenance(BimParameterProvenance(
                        segment.value, BimNumericParameterIds.WALL_THICKNESS,
                        BimNumericOrigin.MANUAL, source.trim().replace(',', '.')
                    ))
                }
                heightSourceDecimal?.let { source ->
                    commands += BimCommand.PutParameterProvenance(BimParameterProvenance(
                        segment.value, BimNumericParameterIds.WALL_HEIGHT,
                        BimNumericOrigin.MANUAL, source.trim().replace(',', '.')
                    ))
                }
            }
            // Quien escribe otra altura la quiere: el muro deja de seguir a la planta superior.
            val typed = state.document.wall(selected)?.heightMm != heightMm
            if (typed && state.document.levels().size > 1) {
                val preview = BimCommandProcessor.execute(state.document, BimCommand.Batch(commands)).document
                BimWallRuns.of(preview, selected).wallIds.mapNotNull(preview::wall).forEach {
                    commands += BimCommand.PutWall(it.copy(fixedHeight = true, topLink = null))
                }
            }
            val result = session.dispatch(BimCommand.Batch(commands), state.document.revision)
            commitDocument(
                result.document,
                selectedWallId = selected,
                message = "Propiedades aplicadas en la revisión " + result.document.revision + "."
            )
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudieron aplicar las propiedades.")
        }
    }

    /** Remate del muro entero: unido a un nivel, automático o con altura fija. */
    fun setWallTop(id: BimWallId, link: BimTopLink?, fixed: Boolean) {
        val walls = BimWallRuns.of(state.document, id).wallIds.mapNotNull(state.document::wall)
        try {
            runWallCommand(
                BimCommand.Batch(walls.map {
                    BimCommand.PutWall(BimLevelCommands.linked(state.document, it.copy(fixedHeight = fixed), link))
                }),
                when {
                    link != null -> "Remate unido a " + state.document.level(link.levelId)?.name + "."
                    fixed -> "El muro conserva su altura."
                    else -> "El muro llega a la planta superior."
                }
            )
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo cambiar el remate.")
        }
    }

    /** Convierte en un solo muro los tramos alineados del nivel activo, a petición del usuario. */
    fun mergeAlignedWalls() {
        val command = BimWallRuns.mergeAlignedCommand(state.document, state.activeLevelId) ?: return
        runWallCommand(command, "Tramos alineados unidos en un solo muro.")
    }

    /** Alterna si el muro seleccionado manda en sus encuentros. */
    fun toggleSelectedWallDominance() {
        val selected = state.selectedWallId ?: return
        try {
            runWallCommand(
                BimWallRuns.toggleDominanceCommand(state.document, selected),
                "Encuentros del muro actualizados."
            )
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo cambiar el encuentro.")
        }
    }

    private fun runWallCommand(command: BimCommand, message: String) {
        if (state.storageError != null || state.migrationRequired) return
        try {
            val result = session.dispatch(command, state.document.revision)
            commitDocument(result.document, selectedWallId = state.selectedWallId, message = message)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo aplicar el cambio.")
        }
    }

    /** Borra el muro entero seleccionado. */
    fun deleteSelectedWall() {
        val selected = state.selectedWallId ?: return
        runSelectedWallEdit("Muro borrado. Pulsa Deshacer para recuperarlo.") {
            BimWallEditorCommands.delete(state.document, selected)
        }
    }

    /** Desplaza el muro entero seleccionado, en milímetros del modelo. */
    fun moveSelectedWall(dxMm: Double, dyMm: Double) {
        val selected = state.selectedWallId ?: return
        runSelectedWallEdit("Muro movido.") {
            BimWallEditorCommands.move(state.document, selected, dxMm, dyMm)
        }
    }

    private fun runSelectedWallEdit(message: String, command: () -> BimCommand) {
        try {
            runWallCommand(command(), message)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo aplicar el cambio.")
        }
    }

    /** Libera los recursos al cambiar de proyecto, esperando los guardados en cola. */
    fun shutdown() {
        if (closed) return
        closed = true
        projectionExecutor.shutdown()
        session.closeAndWait()
    }

    /** Deshace la última operación como una revisión compensatoria nueva. */
    fun undo() {
        state = state.copy(stairFit = null, outline = state.outline?.copy(preview = null, askEdge = null))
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
        state = state.copy(stairFit = null, outline = state.outline?.copy(preview = null, askEdge = null))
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
                pendingStart = null,
                pendingConnection = null,
                previewCandidate = null,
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
            .map { it.position } + BimGridCommands.lines(state.document).flatMap { listOf(it.start, it.end) }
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

    /** Zonas cerradas de la planta vigente. */
    private fun roomFaces(): List<BimRoomFace> {
        val current = state.projection?.takeIf { state.projectionRevision == state.document.revision }
            ?: (BimPlanProjector.project(state.document, state.activeLevelId) as? BimProjectionOutcome.Success)
                ?.projection
        return current?.let { BimRoomGeometry.faces(it.wallRegions, separators()) }.orEmpty()
    }

    private fun roomAt(point: BimPoint2): BimSpace? {
        if (state.document.spaces().isEmpty()) return null
        val face = BimRoomGeometry.faceAt(roomFaces(), point) ?: return null
        return BimRoomCommands.roomIn(state.document, state.activeLevelId, face)
    }

    private fun placeRoom(point: BimPoint2) {
        val face = BimRoomGeometry.faceAt(roomFaces(), point)
        if (face == null) {
            state = state.copy(message = "Ahí no hay una zona cerrada por muros.")
            return
        }
        try {
            val room = BimRoomCommands.create(state.document, state.activeLevelId, face, state.roomName)
            runWallCommand(BimCommand.PutSpace(room), "«" + room.name + "» creado.")
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo crear el recinto.")
        }
    }

    private fun slabShells(): List<List<BimPoint2>> {
        val current = state.projection?.takeIf { state.projectionRevision == state.document.revision }
            ?: (BimPlanProjector.project(state.document, state.activeLevelId) as? BimProjectionOutcome.Success)
                ?.projection
        return current?.let { BimRoomGeometry.shells(it.wallRegions) }.orEmpty()
    }

    private fun slabAt(point: BimPoint2): BimSlab? {
        if (state.document.slabs().isEmpty()) return null
        // Primero los de contorno propio, que pueden estar fuera de los muros.
        state.document.slabs().firstOrNull {
            it.levelId == state.activeLevelId && it.outline.isNotEmpty() &&
                BimRoomGeometry.shellAt(listOf(it.outline), point) != null
        }?.let { return it }
        val ring = BimRoomGeometry.shellAt(slabShells(), point) ?: return null
        return BimSlabCommands.slabIn(state.document, state.activeLevelId, ring)
    }

    fun toggleFreeContour() {
        val free = !state.freeContour
        state = state.copy(
            freeContour = free, beamStart = null,
            message = if (free) "Toca una esquina y después la opuesta." else "Toca dentro del edificio."
        )
    }

    /** Dos esquinas opuestas; se engancha a muros, pilares, ejes y contornos, y no solapa lo existente. */
    private fun placeFree(point: BimPoint2, toleranceMm: Double) {
        val levelId = state.activeLevelId
        val angle = BimFreeContour.angle(state.document, levelId)
        val at = BimOutlines.snappedVertex(
            BimOutlines.references(state.document, levelId), emptyList(), -1, point, toleranceMm, angle
        ).first
        val start = state.beamStart
        if (start == null) {
            state = state.copy(beamStart = at, message = "Toca la esquina opuesta.")
            return
        }
        val ring = BimFreeContour.rectangle(start, at, angle)
        if (ring == null) {
            state = state.copy(beamStart = null, message = "Demasiado pequeño: empieza otra vez.")
            return
        }
        try {
            val shells = slabShells()
            fun own(outline: List<BimPoint2>, location: BimPoint2) =
                outline.ifEmpty { BimRoomGeometry.shellAt(shells, location).orEmpty() }
            val roof = state.activeTool == BimEditorTool.ROOF
            val taken = if (roof) {
                state.document.elements().filterIsInstance<BimRoof>().filter { it.levelId == levelId }
                    .map { own(it.outline, it.location) }
            } else {
                state.document.slabs().filter { it.levelId == levelId }.map { own(it.outline, it.location) }
            }.filter { it.isNotEmpty() }
            val outline = BimFreeContour.without(ring, taken)
            val note = if (abs(BimRoomGeometry.signedArea(outline) - BimRoomGeometry.signedArea(ring)) > 1.0) {
                " Recortado para no solapar lo que ya había."
            } else ""
            val centre = BimPoint2(outline.sumOf { it.xMm } / outline.size, outline.sumOf { it.yMm } / outline.size)
            if (roof) {
                val element = BimBuildingCommands.roof(
                    state.document, levelId, centre, state.building,
                    state.roofTypeId?.let(state.document::slabType)
                ).copy(outline = outline, overhangMm = 0.0)
                checkRoof(element)
                runWallCommand(
                    BimBuildingCommands.put(state.document, element), "«" + element.name + "» creada." + note
                )
            } else {
                val type = state.slabTypeId?.let(state.document::slabType)
                val used = state.document.slabs().map { it.name }.toSet()
                val slab = BimSlab(
                    BimSlabId.generate(), generateSequence(1) { it + 1 }.map { "Forjado $it" }.first { it !in used },
                    levelId, centre, type?.thicknessMm ?: state.slabThicknessMm, typeId = type?.id, outline = outline
                )
                runWallCommand(BimCommand.PutSlab(slab), "«" + slab.name + "» creado." + note)
            }
            state = state.copy(beamStart = null)
        } catch (error: Exception) {
            state = state.copy(beamStart = null, message = error.message ?: "No se pudo crear el contorno.")
        }
    }

    private fun placeSlab(point: BimPoint2) {
        val existing = slabAt(point)
        if (existing != null) {
            editOutline(BimOutlineEdit(slabId = existing.id), existing.name)
            return
        }
        try {
            val slab = BimSlabCommands.create(
                state.document, state.activeLevelId, slabShells(), point, state.slabThicknessMm,
                state.slabTypeId?.let(state.document::slabType)
            )
            runWallCommand(BimCommand.PutSlab(slab), "«" + slab.name + "» creado. Míralo en 3D.")
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo crear el forjado.")
        }
    }

    /** Selecciona un pilar, cubierta, escalera o hueco. */
    fun selectElement(id: BimBuildingId?) {
        selectWall(null)
        val element = id?.let(state.document::element)
        state = state.copy(
            selectedElementId = element?.id, selectedSlabId = null, elementPreview = null, elementGuides = emptyList(),
            message = when (element) {
                null -> "Sin selección."
                is BimRoof -> element.name + " seleccionado."
                else -> element.name + " seleccionado. Arrástralo o tócalo otra vez para ver sus propiedades."
            },
            // La cubierta no se arrastra: se abre directamente.
            detailsId = (element as? BimRoof)?.id?.value
        )
    }

    /** Elemento de la planta activa bajo el dedo; la cubierta solo con su herramienta. */
    /** Zapata o riostra de la planta activa bajo el dedo. */
    private fun foundationAt(point: BimPoint2): String? {
        val level = state.document.level(state.activeLevelId) ?: return null
        val solids = BimFoundationGeometry.solids(state.document, level).withIndex().toList()
        return listOf(BimFoundationPart.FOOTING, BimFoundationPart.BEAM).firstNotNullOfOrNull { part ->
            solids.firstOrNull { (_, solid) ->
                solid.part == part && BimRoomGeometry.shellAt(listOf(solid.rings.first()), point) != null
            }?.let { (index, solid) ->
                BimFoundationIds.of(level.id, part, solid.columnId?.value ?: index.toString())
            }
        }
    }

    private fun elementAt(point: BimPoint2, toleranceMm: Double, roofs: Boolean): BimBuildingElement? {
        val level = state.activeLevelId
        fun inside(ring: List<BimPoint2>) = BimRoomGeometry.shellAt(listOf(ring), point) != null
        val elements = state.document.elements().filter { it.levelId == level }
        return BimStoreys.columnsOn(state.document, level).firstOrNull {
            it.column.location.distanceTo(point) <= toleranceMm || inside(it.footprint)
        }?.column ?: elements.filterIsInstance<BimStair>().firstOrNull { stair ->
            BimBuildingGeometry.steps(stair).any { inside(it.ring) }
        } ?: elements.filterIsInstance<BimSlabHole>().firstOrNull { inside(BimBuildingGeometry.footprint(it)) }
            // Sobre un muro manda el muro, salvo con la herramienta Viga.
            ?: elements.filterIsInstance<BimBeam>().firstOrNull {
                inside(BimBeams.footprint(state.document, it)) &&
                    (state.activeTool == BimEditorTool.BEAM || wallAt(point, 0.0) == null)
            }
            ?: if (!roofs) null else BimRoomGeometry.shellAt(slabShells(), point)?.let { ring ->
                elements.filterIsInstance<BimRoof>().firstOrNull { inside(ring) && BimRoomGeometry.shellAt(listOf(ring), it.location) != null }
            } ?: if (!roofs) null else elements.filterIsInstance<BimRoof>().firstOrNull {
                it.outline.isNotEmpty() && inside(it.outline)
            }
    }

    /** Dos toques: inicio y final. Se engancha a pilares y esquinas y encadena la siguiente. */
    private fun placeBeam(point: BimPoint2, toleranceMm: Double) {
        val column = BimStoreys.columnsOn(state.document, state.activeLevelId)
            .map { it.column.location }.filter { it.distanceTo(point) <= maxOf(toleranceMm, 300.0) }
            .minByOrNull { it.distanceTo(point) }
        val start = state.beamStart
        if (start == null) {
            val existing = if (column != null) null
                else elementAt(point, toleranceMm, false) as? BimBeam
            if (existing != null) {
                setTool(BimEditorTool.SELECT)
                selectElement(existing.id)
                return
            }
            state = state.copy(beamStart = column ?: nearestNode(point, toleranceMm), message = "Toca el final de la viga.")
            return
        }
        val end = column ?: nearestNode(point, toleranceMm)
        if (start.distanceTo(end) < 100.0) {
            state = state.copy(beamStart = null, message = "Viga cancelada.")
            return
        }
        val beams = state.document.elements().filterIsInstance<BimBeam>()
        val last = beams.lastOrNull()
        val used = beams.map { it.name }.toSet()
        val beam = BimBeam(
            BimBuildingId.generate(), generateSequence(1) { it + 1 }.map { "Viga $it" }.first { it !in used },
            state.activeLevelId, start, end, last?.widthMm ?: BimBeam.DEFAULT_WIDTH_MM,
            last?.depthMm ?: BimBeam.DEFAULT_DEPTH_MM, BimMaterialId("hormigon-armado")
        )
        runWallCommand(BimBuildingCommands.put(state.document, beam), "«" + beam.name + "» creada.")
        if (state.document.element(beam.id) != null) state = state.copy(beamStart = end)
    }

    private fun placeElement(point: BimPoint2, toleranceMm: Double) {
        val tool = state.activeTool
        val existing = elementAt(point, toleranceMm, tool == BimEditorTool.ROOF)
        val same = when (tool) {
            BimEditorTool.COLUMN -> existing is BimColumn
            BimEditorTool.STAIR -> existing is BimStair
            BimEditorTool.HOLE -> existing is BimSlabHole
            else -> existing is BimRoof
        }
        if (existing is BimRoof && same) {
            editOutline(BimOutlineEdit(roofId = existing.id), existing.name)
            return
        }
        if (existing != null && same) {
            setTool(BimEditorTool.SELECT)
            selectElement(existing.id)
            return
        }
        state = state.copy(stairFit = null)
        if (tool == BimEditorTool.STAIR && fitStair(point)) return
        try {
            // Cerca de una esquina o extremo de muro se coloca justo en él.
            val at = nearestNode(point, toleranceMm)
            val element: BimBuildingElement = when (tool) {
                BimEditorTool.COLUMN -> onAxes(
                    BimBuildingCommands.column(state.document, state.activeLevelId, point, state.building), toleranceMm
                ) ?: aligned(
                    BimBuildingCommands.column(state.document, state.activeLevelId, point, state.building), toleranceMm
                )
                BimEditorTool.STAIR -> BimBuildingCommands.stair(state.document, state.activeLevelId, at, state.building)
                BimEditorTool.HOLE -> BimBuildingCommands.hole(state.document, state.activeLevelId, at, state.building)
                else -> {
                    if (BimRoomGeometry.shellAt(slabShells(), at) == null) {
                        throw BimModelException("Toca dentro de un espacio cerrado por muros.")
                    }
                    BimBuildingCommands.roof(
                        state.document, state.activeLevelId, at, state.building,
                        state.roofTypeId?.let(state.document::slabType)
                    ).also { checkRoof(it) }
                }
            }
            val note = if (element is BimStair) stairNote(element) else ""
            runWallCommand(BimBuildingCommands.put(state.document, element), "«" + element.name + "» creado." + note)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo crear el elemento.")
        }
    }

    /**
     * Encaja una escalera en el recuadro de muros o ejes que rodea [point]. Devuelve `false` si ahí
     * no hay recuadro, para colocarla libre.
     */
    private fun fitStair(point: BimPoint2): Boolean = try {
        val cell = BimStairFit.cell(state.document, state.activeLevelId, point)
        if (cell == null) false else {
            val base = BimBuildingCommands.stair(state.document, state.activeLevelId, point, state.building)
            val options = BimStairFit.options(base, cell)
            if (options.isEmpty()) {
                val need = BimStairFit.smallest(base)
                state = state.copy(
                    message = "No cabe: el recuadro mide " + cell.widthMm.toInt() + " × " + cell.depthMm.toInt() +
                        " mm y la más compacta necesita " + need.first.toInt() + " × " + need.second.toInt() + " mm."
                )
            } else {
                putStair(BimStairChoice(base.id, options), "«" + base.name + "» creada.")
            }
            true
        }
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo crear la escalera.")
        true
    }

    private fun putStair(choice: BimStairChoice, message: String) {
        val previous = state.document.element(choice.stairId) as? BimStair
        // El asistente propone desde cero: conserva el hueco dibujado solo si la forma no cambia.
        val (element, holeNote) = keepHole(
            choice.current.copy(
                id = choice.stairId, holeOutline = previous?.holeOutline.orEmpty(),
                waistMm = previous?.waistMm ?: choice.current.waistMm
            )
        )
        val stair = element as BimStair
        runWallCommand(BimBuildingCommands.put(state.document, stair), message + stairNote(stair) + holeNote)
        if (state.document.element(stair.id) != null) state = state.copy(stairFit = choice)
    }

    /** Cambia a la opción más cómoda de la forma [shape]. */
    fun chooseStairShape(shape: BimStairShape) {
        val choice = state.stairFit ?: return
        val index = choice.options.indexOfFirst { it.shape == shape }
        if (index >= 0) putStair(choice.copy(index = index), "Escalera cambiada.")
    }

    /** Siguiente arranque y sentido posible de la misma forma. */
    fun turnFittedStair() {
        val choice = state.stairFit ?: return
        val same = choice.options.indices.filter { choice.options[it].shape == choice.current.shape }
        val next = same[(same.indexOf(choice.index) + 1) % same.size]
        putStair(choice.copy(index = next), "Escalera girada.")
    }

    /** Uso restringido (interior de vivienda) o general: cambia peldaños y vuelve a encajar. */
    fun setStairUse(restricted: Boolean) {
        val choice = state.stairFit ?: return
        val stair = choice.current
        val points = BimBuildingGeometry.steps(stair).flatMap { it.ring }
        val centre = BimPoint2(
            (points.minOf { it.xMm } + points.maxOf { it.xMm }) / 2.0,
            (points.minOf { it.yMm } + points.maxOf { it.yMm }) / 2.0
        )
        val cell = BimStairFit.cell(state.document, stair.levelId, centre) ?: return
        val options = BimStairFit.options(
            stair.copy(id = choice.stairId, restrictedUse = restricted).adapted(), cell
        )
        if (options.isEmpty()) {
            state = state.copy(message = "Con ese uso no cabe en el recuadro.")
            return
        }
        val index = options.indexOfFirst { it.shape == stair.shape }.coerceAtLeast(0)
        putStair(BimStairChoice(choice.stairId, options, index), "Peldaños recalculados.")
    }

    /** La misma escalera en la planta de encima, hasta la siguiente. */
    fun repeatStairAbove() {
        val choice = state.stairFit ?: return
        val stair = state.document.element(choice.stairId) as? BimStair ?: return
        val above = state.document.level(stair.levelId)?.let { BimStoreys.next(state.document, it) } ?: return
        val copy = BimBuildingCommands.stair(state.document, above.id, stair.location, state.building).copy(
            shape = stair.shape, directionDeg = stair.directionDeg, widthMm = stair.widthMm,
            turnsLeft = stair.turnsLeft, restrictedUse = stair.restrictedUse
        ).adapted()
        runWallCommand(
            BimBuildingCommands.put(state.document, copy), "Repetida en " + above.name + "." + stairNote(copy)
        )
    }

    private fun editOutline(edit: BimOutlineEdit, name: String) {
        state = state.copy(
            outline = edit,
            message = "Editando «" + name + "»: arrastra un borde (cuadrado) o una esquina (círculo)."
        )
        if (outlineRing() == null) {
            state = state.copy(outline = null, message = "No hay contorno: faltan muros que lo cierren.")
        }
    }

    /** Contorno que se edita: el propio, o el que sale de los muros. */
    fun outlineRing(): List<BimPoint2>? {
        val edit = state.outline ?: return null
        if (edit.holeId == null) edit.preview?.let { return it }
        val slab = edit.slabId?.let(state.document::slab)
        val roof = edit.roofId?.let(state.document::element) as? BimRoof
        val own = slab?.outline ?: roof?.outline ?: return null
        if (own.isNotEmpty()) return own
        val shell = BimRoomGeometry.shellAt(slabShells(), slab?.location ?: roof!!.location) ?: return null
        // La cubierta se edita por su borde visible, con el alero incluido.
        val edge = if (roof == null) shell else BimRoomGeometry.expanded(shell, roof.overhangMm)
        return BimOutlines.clean(edge)
    }

    /** Huecos que atraviesan el forjado en edición, con la silueta que se arrastra. */
    fun outlineHoles(): List<Pair<BimBuildingId, List<BimPoint2>>> {
        val edit = state.outline ?: return emptyList()
        val slab = edit.slabId?.let(state.document::slab)
        val roof = edit.roofId?.let(state.document::element) as? BimRoof
        val holes = if (slab != null) {
            val level = state.document.level(slab.levelId) ?: return emptyList()
            BimBuildingGeometry.editableHoles(state.document, level)
        } else if (roof != null) {
            val level = state.document.level(roof.levelId) ?: return emptyList()
            BimBuildingGeometry.roofHoles(state.document, roof, level.elevationMm + roof.baseOffsetMm)
        } else emptyList()
        return holes.map { (id, ring) -> id to if (id == edit.holeId) edit.preview ?: ring else ring }
    }

    private fun editedRoof(): BimRoof? = state.outline?.roofId?.let(state.document::element) as? BimRoof

    /** Hueco nuevo de 1 × 1 m centrado en [at], girado como los ejes. */
    fun addHole(at: BimPoint2) {
        val edit = state.outline ?: return
        val angle = BimGridCommands.spec(state.document)?.angleDeg ?: 0.0
        fun tens(value: Double) = Math.round(value / 10.0) * 10.0
        val centre = BimPoint2(tens(at.xMm), tens(at.yMm))
        val ring = listOf(-500.0 to -500.0, 500.0 to -500.0, 500.0 to 500.0, -500.0 to 500.0)
            .map { (u, v) -> BimOutlines.toModel(centre, angle, BimPoint2(u, v)) }
        val id = BimBuildingId.generate()
        val roof = editedRoof()
        state = state.copy(outline = edit.copy(mode = BimOutlineMode.MOVE, holeId = id, preview = null))
        if (roof != null) {
            runWallCommand(
                BimCommand.PutElement(roof.copy(holes = roof.holes + BimRoofHole(id, ring))),
                "Hueco añadido a la cubierta."
            )
            return
        }
        val slab = edit.slabId?.let(state.document::slab) ?: return
        val used = state.document.elements().map { it.name }.toSet()
        val name = generateSequence(1) { it + 1 }.map { "Hueco $it" }.first { it !in used }
        runWallCommand(
            BimCommand.PutElement(BimSlabHole(id, name, slab.levelId, centre, 1000.0, 1000.0, angle)),
            "Hueco añadido al forjado."
        )
    }

    /** El hueco elegido se puede quitar; los de escalera salen de la escalera. */
    fun removableHole(): Boolean {
        val id = state.outline?.holeId ?: return false
        return editedRoof()?.holes?.any { it.id == id } == true || state.document.element(id) is BimSlabHole
    }

    fun removeHole() {
        val edit = state.outline ?: return
        val id = edit.holeId ?: return
        val roof = editedRoof()
        val command = if (roof != null && roof.holes.any { it.id == id }) {
            BimCommand.PutElement(roof.copy(holes = roof.holes.filter { it.id != id }))
        } else if (state.document.element(id) is BimSlabHole) BimCommand.RemoveElement(id) else return
        state = state.copy(outline = edit.copy(holeId = null, preview = null))
        runWallCommand(command, "Hueco quitado.")
    }

    /** Anillo sobre el que actúa la edición: un hueco o, si [holeId] es nulo, el exterior. */
    fun editedRing(holeId: BimBuildingId? = state.outline?.holeId): List<BimPoint2>? =
        if (holeId == null) outlineRing() else outlineHoles().firstOrNull { it.first == holeId }?.second

    fun setOutlineTarget(holeId: BimBuildingId?) {
        val edit = state.outline ?: return
        if (edit.holeId != holeId) state = state.copy(outline = edit.copy(holeId = holeId, preview = null))
    }

    /** El hueco elegido tiene forma o medidas puestas a mano. */
    fun customHole(): Boolean = when (val element = state.outline?.holeId?.let(state.document::element)) {
        is BimStair -> element.holeOutline.isNotEmpty() || element.holeLengthMm != null
        is BimSlabHole -> element.outline.isNotEmpty()
        else -> false
    }

    fun resetHole() {
        val element = state.outline?.holeId?.let(state.document::element) ?: return
        val automatic = when (element) {
            is BimStair -> element.copy(holeOutline = emptyList(), holeLengthMm = null, holeWidthMm = null)
            is BimSlabHole -> element.copy(outline = emptyList())
            else -> return
        }
        runWallCommand(BimCommand.PutElement(automatic), "Hueco automático.")
    }

    private fun commitHole(id: BimBuildingId, ring: List<BimPoint2>) {
        val roof = editedRoof()
        if (roof != null && roof.holes.any { it.id == id }) {
            val holes = roof.holes.map { if (it.id == id) it.copy(ring = ring) else it }
            runWallCommand(BimCommand.PutElement(roof.copy(holes = holes)), "Hueco cambiado.")
            return
        }
        when (val element = state.document.element(id)) {
            is BimStair -> {
                val changed = element.copy(
                    holeOutline = ring.map { BimOutlines.toLocal(element.location, element.directionDeg, it) },
                    holeLengthMm = null, holeWidthMm = null
                )
                val short = BimBuildingGeometry.holeShortfall(state.document, changed) > 10_000.0
                runWallCommand(
                    BimCommand.PutElement(changed),
                    "Hueco de la escalera cambiado." +
                        if (short) " Ojo: es menor de lo que pide la norma (altura libre)." else ""
                )
            }
            is BimSlabHole -> runWallCommand(
                BimCommand.PutElement(element.copy(
                    outline = ring.map { BimOutlines.toLocal(element.location, element.rotationDeg, it) }
                )), "Hueco cambiado."
            )
            else -> Unit
        }
    }

    /** Si cambia la forma de lo que abre el hueco, el dibujado a mano deja de servir. */
    private fun keepHole(element: BimBuildingElement): Pair<BimBuildingElement, String> {
        val old = state.document.element(element.id)
        val note = " El hueco vuelve a ser automático porque ha cambiado su forma."
        return when {
            element is BimStair && old is BimStair && element.holeOutline.isNotEmpty() &&
                (element.shape != old.shape || element.widthMm != old.widthMm ||
                    element.turnsLeft != old.turnsLeft || element.treadMm != old.treadMm ||
                    element.riserCount != old.riserCount) -> element.copy(holeOutline = emptyList()) to note
            element is BimSlabHole && old is BimSlabHole && element.outline.isNotEmpty() &&
                (element.widthMm != old.widthMm || element.depthMm != old.depthMm) ->
                element.copy(outline = emptyList()) to note
            else -> element to ""
        }
    }

    fun setOutlineMode(mode: BimOutlineMode) {
        val edit = state.outline ?: return
        val next = if (edit.mode == mode) BimOutlineMode.MOVE else mode
        state = state.copy(
            outline = edit.copy(mode = next, preview = null),
            message = when (next) {
                BimOutlineMode.ADD -> "Toca un borde donde quieras la esquina nueva."
                BimOutlineMode.REMOVE -> "Toca la esquina que sobra."
                BimOutlineMode.MOVE -> "Arrastra un borde o una esquina."
                BimOutlineMode.HOLE -> "Toca donde quieras el hueco nuevo."
            }
        )
    }

    /** Silueta durante el arrastre; no guarda nada. */
    fun previewOutline(ring: List<BimPoint2>?, guides: List<BimSnapReference> = emptyList()) {
        val edit = state.outline ?: return
        state = state.copy(outline = edit.copy(preview = ring, guides = guides))
    }

    /** Pone cerramiento en los muros de bloque de la planta; si ya lo tienen todos, lo quita. */
    fun toggleLevelRingBeams() {
        val walls = BimRingBeams.eligible(state.document, state.activeLevelId)
        if (walls.isEmpty()) {
            state = state.copy(message = "No hay muros de bloque en esta planta.")
            return
        }
        val add = walls.any { it.ringBeam == null }
        val changed = if (add) walls.filter { it.ringBeam == null }.map { it.copy(ringBeam = BimRingBeam()) }
        else state.document.walls().filter { it.levelId == state.activeLevelId && it.ringBeam != null }
            .map { it.copy(ringBeam = null) }
        runWallCommand(
            BimCommand.Batch(changed.map { BimCommand.PutWall(it) }),
            if (add) "Cerramientos puestos en " + changed.size + " muro(s). Míralos en 3D."
            else "Cerramientos quitados de la planta."
        )
    }

    /** Cerramiento del muro entero; nulo lo quita. */
    fun setRingBeam(id: BimWallId, beam: BimRingBeam?) {
        val walls = BimWallRuns.of(state.document, id).wallIds.mapNotNull(state.document::wall)
        runWallCommand(
            BimCommand.Batch(walls.map { BimCommand.PutWall(it.copy(ringBeam = beam)) }),
            if (beam == null) "Cerramiento quitado." else "Cerramiento guardado."
        )
    }

    fun askOutlineEdge(edge: Int?) {
        val edit = state.outline ?: return
        state = state.copy(outline = edit.copy(askEdge = edge, preview = null))
    }

    /** Guarda [ring] como contorno propio. */
    fun commitOutline(ring: List<BimPoint2>) {
        val edit = state.outline ?: return
        state = state.copy(outline = edit.copy(preview = null, askEdge = null))
        BimOutlines.problem(ring)?.let { state = state.copy(message = it); return }
        edit.holeId?.let { commitHole(it, ring); return }
        val slab = edit.slabId?.let(state.document::slab)
        if (slab != null) {
            runWallCommand(BimCommand.PutSlab(slab.copy(outline = ring)), "Contorno del forjado cambiado.")
            return
        }
        val roof = edit.roofId?.let(state.document::element) as? BimRoof ?: return
        // El alero pasa a estar dibujado; el apoyo baja lo justo para que los faldones no se muevan.
        val drop = if (roof.outline.isEmpty() && roof.form != BimRoofForm.FLAT) {
            roof.overhangMm * roof.slopePercent / 100.0
        } else 0.0
        val changed = roof.copy(outline = ring, overhangMm = 0.0, baseOffsetMm = roof.baseOffsetMm - drop)
        try {
            checkRoof(changed)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "Forma no válida.")
            return
        }
        runWallCommand(BimCommand.PutElement(changed), "Contorno de la cubierta cambiado.")
    }

    /** Recupera el contorno automático de los muros. */
    fun resetOutline() {
        val edit = state.outline ?: return
        val slab = edit.slabId?.let(state.document::slab)
        if (slab != null) {
            runWallCommand(BimCommand.PutSlab(slab.copy(outline = emptyList())), "El forjado vuelve a los muros.")
            return
        }
        val roof = edit.roofId?.let(state.document::element) as? BimRoof ?: return
        runWallCommand(BimCommand.PutElement(roof.copy(outline = emptyList())), "La cubierta vuelve a los muros.")
    }

    /** Sale de los tiradores y abre las propiedades. */
    fun openOutlineProperties() {
        val edit = state.outline ?: return
        setTool(BimEditorTool.SELECT)
        edit.slabId?.let(::selectSlab)
        edit.roofId?.let(::selectElement)
    }

    /** Muestra la planta [id]. */
    fun goToLevel(id: BimLevelId) {
        state.document.level(id)?.takeIf { it.id != state.activeLevelId }?.let(::showLevel)
    }

    private fun stairNote(stair: BimStair): String {
        val level = state.document.level(stair.levelId) ?: return ""
        val arrival = level.elevationMm + stair.riseMm
        val above = state.document.levels().any { it.elevationMm > level.elevationMm + 1.0 }
        return " Sube de " + level.elevationMm.toInt() + " a " + arrival.toInt() + " mm" +
            if (above) "." else "; no hay planta encima, llega a la azotea."
    }

    /** Falla con un mensaje claro si la forma no sirve para esa planta. */
    private fun checkRoof(roof: BimRoof) {
        val shell = roof.outline.ifEmpty { BimRoomGeometry.shellAt(slabShells(), roof.location).orEmpty() }
        if (shell.isEmpty()) return
        BimBuildingGeometry.faces(roof, shell)
        val level = state.document.level(roof.levelId) ?: return
        val open = BimRoomGeometry.minus(shell, BimStoreys.shellsAbove(state.document, level))
        require(open.sumOf { abs(BimRoomGeometry.signedArea(it.first())) } > 10_000.0) {
            "Toda la planta tiene otra encima: ahí va un forjado, no una cubierta."
        }
    }

    /** Guarda los cambios de un elemento y los recuerda para los siguientes. */
    fun updateElement(changed: BimBuildingElement) {
        val (element, holeNote) = keepHole(changed)
        try {
            if (element is BimRoof) checkRoof(element)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "Forma no válida.")
            return
        }
        runWallCommand(
            BimBuildingCommands.put(state.document, element), "«" + element.name + "» guardado." + holeNote
        )
        if (state.document.element(element.id) != element) return
        val old = state.building
        state = state.copy(
            building = when (element) {
                is BimColumn -> old.copy(
                    columnCircular = element.circular, columnWidthMm = element.widthMm,
                    columnDepthMm = element.depthMm, columnRotationDeg = element.rotationDeg,
                    columnMaterial = element.materialId.value
                )
                is BimRoof -> old.copy(
                    roofForm = element.form, roofSlopePercent = element.slopePercent,
                    roofDirectionDeg = element.directionDeg, roofOverhangMm = element.overhangMm
                )
                is BimStair -> old.copy(
                    stairShape = element.shape, stairWidthMm = element.widthMm, stairTreadMm = element.treadMm,
                    stairDirectionDeg = element.directionDeg
                )
                is BimSlabHole -> old.copy(holeWidthMm = element.widthMm, holeDepthMm = element.depthMm)
                is BimBeam -> old
            }
        )
        savePreferences()
    }

    /** Lo que el dedo puede arrastrar en planta. */
    private sealed interface DragTarget {
        data class Element(val element: BimBuildingElement) : DragTarget
        data class Opening(val opening: BimOpening) : DragTarget
    }

    private var dragTarget: DragTarget? = null

    /** Toma el hueco u objeto que hay en [point] para arrastrarlo; `false` si no hay ninguno. */
    fun grabAt(point: BimPoint2, toleranceMm: Double): Boolean {
        dragTarget = null
        if (state.storageError != null || state.migrationRequired) return false
        val draggingTools = setOf(
            BimEditorTool.SELECT, BimEditorTool.COLUMN, BimEditorTool.STAIR,
            BimEditorTool.HOLE, BimEditorTool.ROOF
        )
        if (state.activeTool !in draggingTools) return false
        dragTarget = openingAt(point, toleranceMm)?.let { DragTarget.Opening(it) }
            ?: elementAt(point, toleranceMm, false)?.let { DragTarget.Element(it) }
        return dragTarget != null
    }

    /** Toma el objeto seleccionado por su tirador de giro. */
    fun grabSelected(): Boolean {
        val element = state.selectedElementId?.let(state.document::element)
        dragTarget = element?.let { DragTarget.Element(it) }
        return element != null
    }

    /** Vista previa del arrastre: desplazamiento desde donde se tomó, y el punto bajo el dedo. */
    fun dragBy(dxMm: Double, dyMm: Double, finger: BimPoint2, toleranceMm: Double) {
        when (val target = dragTarget) {
            is DragTarget.Opening -> dragOpening(target.opening, dxMm, dyMm, finger, toleranceMm)
            is DragTarget.Element -> {
                val original = target.element
                val raw = BimElementPlacement.moved(original, dxMm, dyMm)
                val aligned = if (raw is BimColumn && state.snapEnabled) {
                    onAxes(raw, toleranceMm) ?: aligned(raw, toleranceMm)
                } else raw
                val snap = if (!state.snapEnabled || aligned != raw) null else BimElementPlacement.snap(
                    state.document, raw, toleranceMm, stackedWith(original).map { it.id }.toSet()
                )
                state = state.copy(
                    elementPreview = snap?.element ?: aligned, elementGuides = snap?.guides.orEmpty(),
                    message = when {
                        aligned != raw -> "Ajustado."
                        snap?.toWall == true -> "Apoyado en la cara del muro."
                        snap?.guides?.isNotEmpty() == true -> "Alineado con otro objeto."
                        else -> "Suelta para dejarlo aquí."
                    }
                )
            }
            null -> return
        }
    }

    /** Vista previa del giro, con imán a los muros y a los múltiplos de 45°. */
    fun turnTo(degrees: Double) {
        val element = (dragTarget as? DragTarget.Element)?.element ?: return
        val angle = if (state.snapEnabled) {
            BimElementPlacement.magnetAngle(state.document, element.levelId, degrees)
        } else degrees
        val turned = BimElementPlacement.turned(element, angle)
        state = state.copy(
            elementPreview = turned, elementGuides = emptyList(),
            message = "Giro " + Math.round(BimElementPlacement.angle(turned)) + "°."
        )
    }

    /** Gira 90° el objeto seleccionado. */
    fun turnSelectedElement() {
        val element = state.selectedElementId?.let(state.document::element) ?: return
        commitElement(element, BimElementPlacement.turned(element, BimElementPlacement.angle(element) + 90.0))
    }

    /** Guarda lo arrastrado; se puede deshacer. */
    fun dropDrag() {
        val target = dragTarget ?: return
        dragTarget = null
        when (target) {
            is DragTarget.Element -> {
                val preview = state.elementPreview
                state = state.copy(elementPreview = null, elementGuides = emptyList())
                if (preview == null) return
                if (state.activeTool != BimEditorTool.SELECT) setTool(BimEditorTool.SELECT)
                selectElement(preview.id)
                if (preview != target.element) commitElement(target.element, preview)
            }
            is DragTarget.Opening -> {
                val preview = state.openingPreview
                state = state.copy(openingPreview = null)
                if (preview == null) return
                if (state.activeTool != BimEditorTool.SELECT) setTool(BimEditorTool.SELECT)
                selectOpening(preview.id)
                if (preview != target.opening) updateOpening(preview)
            }
        }
    }

    /** Abandona el arrastre sin cambiar nada. */
    fun cancelDrag() {
        if (dragTarget == null) return
        dragTarget = null
        state = state.copy(elementPreview = null, elementGuides = emptyList(), openingPreview = null)
    }

    /** El hueco se desliza por su muro y salta a otro si el dedo llega a él. */
    private fun dragOpening(
        original: BimOpening, dxMm: Double, dyMm: Double, finger: BimPoint2, toleranceMm: Double
    ) {
        val host = state.document.wall(original.hostWallId) ?: return
        val start = state.document.node(host.startNodeId)!!.position
        val end = state.document.node(host.endNodeId)!!.position
        val length = start.distanceTo(end)
        val ux = (end.xMm - start.xMm) / length
        val uy = (end.yMm - start.yMm) / length
        val wall = wallAt(finger, toleranceMm) ?: host
        // En el mismo muro conserva el punto por el que se tomó.
        val station = original.offsetFromStartMm + original.widthMm / 2.0 + dxMm * ux + dyMm * uy
        val touch = if (wall.id != host.id) finger
        else BimPoint2(start.xMm + ux * station, start.yMm + uy * station)
        try {
            val placed = BimOpeningPlacement.place(
                state.document, wall.id, touch, original.type, original.widthMm, original.heightMm,
                0.0, original.id
            )
            state = state.copy(
                openingPreview = original.copy(
                    hostWallId = wall.id, offsetFromStartMm = placed.offsetFromStartMm
                ),
                message = "Suelta para dejar el hueco aquí."
            )
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "Aquí no cabe.")
        }
    }

    /** Un pilar apilado en varias plantas es uno solo para quien dibuja: se mueve entero. */
    private fun stackedWith(element: BimBuildingElement): List<BimColumn> =
        if (element !is BimColumn) emptyList() else state.document.elements()
            .filterIsInstance<BimColumn>()
            .filter { it.id != element.id && it.location.distanceTo(element.location) < 1.0 }

    private fun commitElement(original: BimBuildingElement, moved: BimBuildingElement) {
        val stacked = if (moved !is BimColumn) emptyList() else stackedWith(original)
            .map { BimCommand.PutElement(it.copy(location = moved.location, rotationDeg = moved.rotationDeg)) }
        runWallCommand(
            if (stacked.isEmpty()) BimCommand.PutElement(moved)
            else BimCommand.Batch(listOf(BimCommand.PutElement(moved)) + stacked),
            "«" + original.name + "» colocado." +
                if (stacked.isEmpty()) "" else " También " + stacked.size + " alineado(s) en otras plantas."
        )
    }

    private fun nearestNode(point: BimPoint2, toleranceMm: Double): BimPoint2 =
        state.document.nodes().filter { it.levelId == state.activeLevelId }.map { it.position }
            .filter { it.distanceTo(point) <= toleranceMm }.minByOrNull { it.distanceTo(point) } ?: point

    /** El pilar centrado en el cruce de ejes más cercano y orientado con ellos, si lo hay a mano. */
    private fun onAxes(column: BimColumn, toleranceMm: Double): BimColumn? {
        if (!state.snapEnabled) return null
        val at = BimGridCommands.crossings(BimGridCommands.lines(state.document))
            .filter { it.distanceTo(column.location) <= toleranceMm }
            .minByOrNull { it.distanceTo(column.location) } ?: return null
        val turn = BimGridCommands.spec(state.document)?.angleDeg ?: column.rotationDeg
        return column.copy(location = at, rotationDeg = turn)
    }

    private fun aligned(column: BimColumn, toleranceMm: Double): BimColumn =
        BimColumnPlacement.align(state.document, column, slabShells(), toleranceMm)

    fun deleteSelectedElement() {
        val id = state.selectedElementId ?: return
        runWallCommand(BimCommand.RemoveElement(id), "Borrado. Pulsa Deshacer para recuperarlo.")
    }

    fun chooseRoofType(id: BimSlabTypeId?) {
        state = state.copy(roofTypeId = id)
        savePreferences()
    }

    fun assignRoofType(id: BimSlabTypeId?) {
        val roof = state.selectedElementId?.let(state.document::element) as? BimRoof ?: return
        chooseRoofType(id)
        val type = id?.let(state.document::slabType)
        updateElement(roof.copy(typeId = type?.id, thicknessMm = type?.thicknessMm ?: roof.thicknessMm))
    }

    fun toggleRoofs() {
        state = state.copy(showRoofs = !state.showRoofs)
    }

    /** Muestra la planta siguiente o la anterior. */
    fun addLevelBelow() {
        val (level, command) = BimBuildingCommands.addLevelBelow(state.document)
        runWallCommand(command, level.name + " creado.")
        if (state.document.level(level.id) != null) showLevel(level)
    }

    /** Crea, cambia o quita (con `null`) los ejes de replanteo. */
    fun editAxes(selected: BimDraftingId? = null) {
        setTool(BimEditorTool.SELECT)
        selectWall(null)
        state = state.copy(
            axis = BimAxisEdit(selected), selectedElementId = null, selectedSlabId = null,
            message = "Toca un eje y arrástralo, o usa los botones de abajo."
        )
    }

    fun closeAxes() {
        state = state.copy(axis = null, message = "Ejes guardados.")
    }

    fun updateAxis(edit: BimAxisEdit) {
        state = state.copy(axis = edit)
    }

    /** Mueve el eje elegido [delta] mm: hacia la derecha o hacia arriba si es positivo. */
    fun moveAxis(delta: Double) {
        val edit = state.axis ?: return
        val id = edit.selected ?: return
        state = state.copy(axis = edit.copy(delta = null))
        if (Math.abs(delta) < 1.0) return
        applyAxis(
            if (edit.withElements) "Eje movido con sus muros y pilares." else "Eje movido."
        ) { BimGridCommands.move(state.document, id, delta, edit.withElements) }
    }

    fun addAxis(offset: Double) {
        val edit = state.axis ?: return
        val id = edit.selected ?: return
        state = state.copy(axis = edit.copy(adding = false))
        applyAxis("Eje añadido.") { BimGridCommands.add(state.document, id, offset) }
    }

    fun removeAxis() {
        val edit = state.axis ?: return
        val id = edit.selected ?: return
        state = state.copy(axis = edit.copy(selected = null, adding = false))
        applyAxis("Eje borrado.") { BimGridCommands.remove(state.document, id) }
    }

    private fun applyAxis(message: String, command: () -> BimCommand) {
        try {
            runWallCommand(command(), message)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudieron cambiar los ejes.")
        }
    }

    /** Pone, cambia o quita la cimentación bajo la planta más baja. */
    fun setFoundation(foundation: BimFoundation?, column: BimColumn? = null) {
        val level = state.document.levels().minByOrNull { it.elevationMm } ?: return
        // Los pilares con un tipo quitado vuelven a la zapata general.
        val names = foundation?.types?.map { it.name }.orEmpty().toSet()
        val columns = state.document.elements().filterIsInstance<BimColumn>().mapNotNull { current ->
            val wanted = if (current.id == column?.id) column.footing else current.footing
            val footing = wanted?.takeIf { it in names }
            if (footing == current.footing) null else BimCommand.PutElement(current.copy(footing = footing))
        }
        runWallCommand(
            BimCommand.Batch(columns + BimCommand.PutLevel(level.copy(foundation = foundation))),
            if (foundation == null) "Cimentación quitada." else "Cimentación guardada en «" + level.name + "»."
        )
    }

    /** Guarda los datos de cálculo en la planta activa o en todas. */
    fun setStructure(data: BimStructureData, everyLevel: Boolean) {
        val levels = state.document.levels().filter { everyLevel || it.id == state.activeLevelId }
        runWallCommand(
            BimCommand.Batch(levels.map { BimCommand.PutLevel(it.copy(structure = data.takeUnless { d -> d.isEmpty })) }),
            "Datos de cálculo guardados."
        )
    }

    /** Va a la planta de un elemento y lo selecciona. */
    fun showElement(levelId: BimLevelId, id: BimBuildingId) {
        state.document.level(levelId)?.let(::showLevel)
        selectElement(id)
        state = state.copy(detailsId = id.value)
    }

    /** Lleva a lo que señala un aviso de la revisión. */
    fun showIssue(issue: BimSiteIssue) {
        state.document.level(issue.levelId)?.let(::showLevel)
        issue.elementId?.let { showElement(issue.levelId, it) }
        issue.openingId?.let {
            selectOpening(it)
            state = state.copy(detailsId = it.value)
        }
        issue.slabId?.let(::selectSlab)
        state = state.copy(message = issue.message)
    }

    fun setGrid(spec: BimGridSpec?) {
        try {
            runWallCommand(
                if (spec == null) BimGridCommands.clear(state.document)
                else BimGridCommands.replace(state.document, spec),
                if (spec == null) "Ejes borrados." else "Ejes guardados."
            )
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudieron crear los ejes.")
        }
    }

    fun changeLevel(step: Int) {
        val levels = state.document.levels().sortedBy { it.elevationMm }
        val index = levels.indexOfFirst { it.id == state.activeLevelId }
        val next = levels.getOrNull(index + step) ?: run {
            state = state.copy(message = if (step > 0) "No hay planta superior." else "No hay planta inferior.")
            return
        }
        showLevel(next)
    }

    private fun showLevel(level: BimLevel) {
        setTool(BimEditorTool.SELECT)
        selectWall(null)
        state = state.copy(
            activeLevelId = level.id, selectedElementId = null, projection = null, projectionRevision = null,
            message = level.name + " · cota " + level.elevationMm.toInt() + " mm"
        )
        scheduleProjection()
    }

    /** Planta nueva encima, vacía o con los muros de la actual. */
    fun addLevel(copyWalls: Boolean) {
        val (level, command) = BimBuildingCommands.addLevel(
            state.document, state.activeLevelId.takeIf { copyWalls },
            state.slabTypeId?.let(state.document::slabType)?.thicknessMm ?: state.slabThicknessMm
        )
        runWallCommand(command, level.name + " creada.")
        if (state.document.level(level.id) != null) showLevel(level)
    }

    /** Cambia nombre y cota de una planta; lo unido a ella se ajusta. */
    fun updateLevel(name: String, elevationMm: Double, id: BimLevelId = state.activeLevelId) {
        try {
            val command = BimLevelCommands.update(state.document, id, name, elevationMm)
            runWallCommand(command, "Planta guardada.")
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo cambiar la planta.")
        }
    }

    /** Borra la planta activa con todo su contenido. */
    fun deleteLevel() {
        val level = state.document.level(state.activeLevelId) ?: return
        val command = try {
            BimLevelCommands.delete(state.document, level.id)
        } catch (error: Exception) {
            state = state.copy(message = error.message ?: "No se pudo borrar la planta.")
            return
        }
        setTool(BimEditorTool.SELECT)
        selectWall(null)
        runWallCommand(command, level.name + " borrada. Pulsa Deshacer para recuperarla.")
    }

    /** Selecciona un forjado y muestra sus propiedades. */
    fun selectSlab(id: BimSlabId?) {
        selectWall(null)
        state = state.copy(selectedSlabId = id, message = if (id == null) "Sin selección." else "Forjado seleccionado.")
    }

    /** Elige el tipo de los forjados nuevos hasta que se cambie. */
    fun chooseSlabType(id: BimSlabTypeId?) {
        state = state.copy(slabTypeId = id)
        savePreferences()
    }

    /** Crea un tipo desde una plantilla, o usa el que ya exista con su nombre. */
    fun slabTypeFromTemplate(template: BimSlabCatalog.Template): BimSlabTypeId? {
        state.document.slabTypes().firstOrNull { it.name == template.name }?.let { return it.id }
        val type = BimSlabType(BimSlabTypeId.generate(), template.name, template.use, template.layers)
        runWallCommand(BimSlabCommands.createType(state.document, type), "Tipo «" + type.name + "» creado.")
        return type.id.takeIf { state.document.slabType(it) != null }
    }

    /** Asigna un tipo al forjado seleccionado y lo deja elegido. */
    fun assignSlabType(id: BimSlabTypeId?) {
        val slab = state.selectedSlabId?.let(state.document::slab) ?: return
        chooseSlabType(id)
        runWallCommand(BimSlabCommands.assign(slab, id?.let(state.document::slabType)), "Tipo del forjado cambiado.")
    }

    fun editSlabType(id: BimSlabTypeId?) {
        state = state.copy(editingSlabTypeId = id)
    }

    fun saveSlabType(type: BimSlabType) {
        runWallCommand(BimSlabCommands.updateType(state.document, type), "Tipo de forjado guardado.")
    }

    fun duplicateSlabType(id: BimSlabTypeId) {
        val source = state.document.slabType(id) ?: return
        val copy = source.copy(
            id = BimSlabTypeId.generate(), name = BimSlabCommands.freeTypeName(state.document, source.name)
        )
        runWallCommand(BimSlabCommands.createType(state.document, copy), "Tipo duplicado.")
        if (state.document.slabType(copy.id) != null) state = state.copy(editingSlabTypeId = copy.id)
    }

    fun deleteSlabType(id: BimSlabTypeId) {
        if (state.document.slabs().any { it.typeId == id } ||
            state.document.elements().any { it is BimRoof && it.typeId == id }
        ) {
            state = state.copy(message = "Ese tipo está en uso: cambia antes sus forjados.")
            return
        }
        runWallCommand(BimCommand.RemoveSlabType(id), "Tipo borrado.")
        if (state.document.slabType(id) == null) {
            state = state.copy(editingSlabTypeId = null)
            if (state.slabTypeId == id) chooseSlabType(null)
            if (state.roofTypeId == id) chooseRoofType(null)
        }
    }

    /** Cambia espesor y cota; el espesor queda elegido para los siguientes. */
    fun updateSelectedSlab(thicknessMm: Double?, topOffsetMm: Double?) {
        val slab = state.selectedSlabId?.let(state.document::slab) ?: return
        if (thicknessMm == null || !thicknessMm.isFinite() || thicknessMm < 1.0 ||
            topOffsetMm == null || !topOffsetMm.isFinite()
        ) {
            state = state.copy(message = "Indica un espesor y una cota válidos en milímetros.")
            return
        }
        if (slab.typeId == null) state = state.copy(slabThicknessMm = thicknessMm)
        savePreferences()
        runWallCommand(
            BimCommand.PutSlab(slab.copy(thicknessMm = thicknessMm, topOffsetMm = topOffsetMm)),
            "Forjado actualizado."
        )
    }

    fun deleteSelectedSlab() {
        val id = state.selectedSlabId ?: return
        runWallCommand(BimCommand.RemoveSlab(id), "Forjado borrado. Pulsa Deshacer para recuperarlo.")
    }

    fun setRoomName(name: String) {
        state = state.copy(roomName = name, dividingRooms = false, separatorStart = null)
    }

    /** Pasa a trazar líneas divisorias. */
    fun startDividing() {
        state = state.copy(dividingRooms = true, separatorStart = null, message = "Toca los dos extremos de la línea.")
    }

    private fun separators() = state.document.draftingItems()
        .filterIsInstance<BimRoomSeparator>().filter { it.levelId == state.activeLevelId }

    private fun separatorAt(point: BimPoint2, toleranceMm: Double) =
        separators().map { it to distanceToSegment(point, it.start, it.end) }
            .filter { it.second <= toleranceMm }.minByOrNull { it.second }?.first

    private fun placeSeparatorPoint(point: BimPoint2, toleranceMm: Double) {
        val faces = roomFaces()
        var target = BimRoomGeometry.snapToBoundary(faces, point, toleranceMm)
        if (target == null) {
            state = state.copy(message = "Toca sobre la cara de un muro.")
            return
        }
        val first = state.separatorStart
        if (first == null) {
            state = state.copy(separatorStart = target, message = "Toca el otro extremo.")
            return
        }
        // Se endereza si casi es horizontal o vertical y sigue cayendo sobre una cara.
        val level = if (abs(target.yMm - first.yMm) < abs(target.xMm - first.xMm)) {
            BimPoint2(target.xMm, first.yMm)
        } else {
            BimPoint2(first.xMm, target.yMm)
        }
        if (level.distanceTo(target) <= toleranceMm) {
            BimRoomGeometry.snapToBoundary(faces, level, STRAIGHTEN_MM)?.takeIf { it.distanceTo(level) <= STRAIGHTEN_MM }
                ?.let { target = level }
        }
        val line = BimRoomSeparator(BimDraftingId.generate(), state.activeLevelId, first, target!!)
        runWallCommand(BimCommand.PutDrafting(line), "Línea divisoria creada.")
        state = state.copy(separatorStart = null)
    }

    fun selectSeparator(id: BimDraftingId?) {
        state = state.copy(
            selectedSeparatorId = id, selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, selectedOpeningId = null, selectedWallId = null,
            propertiesOpen = false, editingTypeId = null, editingSlabTypeId = null, editingStyleId = null,
            message = if (id == null) "Sin selección." else "Línea divisoria seleccionada."
        )
    }

    fun deleteSelectedSeparator() {
        val id = state.selectedSeparatorId ?: return
        runWallCommand(BimCommand.RemoveDrafting(id), "Línea borrada. Pulsa Deshacer para recuperarla.")
        state = state.copy(selectedSeparatorId = null)
    }

    fun selectSpace(id: BimSpaceId?) {
        state = state.copy(
            selectedSpaceId = id, selectedSlabId = null, selectedElementId = null, selectedSeparatorId = null, selectedOpeningId = null, selectedWallId = null, propertiesOpen = false,
            editingTypeId = null, editingSlabTypeId = null, editingStyleId = null,
            message = if (id == null) "Sin selección." else "Recinto seleccionado."
        )
    }

    /** Cambia nombre y altura libre del recinto seleccionado. */
    fun updateSelectedSpace(name: String, heightMm: Double?) {
        val room = state.selectedSpaceId?.let(state.document::space) ?: return
        if (name.isBlank() || heightMm == null || !heightMm.isFinite() || heightMm <= 0.0) {
            state = state.copy(message = "Indica un nombre y una altura válida en milímetros.")
            return
        }
        runWallCommand(
            BimCommand.PutSpace(
                room.copy(name = name.trim(), verticalExtent = BimSpaceVerticalExtent.Unconnected(heightMm))
            ),
            "Recinto actualizado."
        )
    }

    fun deleteSelectedSpace() {
        val id = state.selectedSpaceId ?: return
        runWallCommand(BimCommand.RemoveSpace(id), "Recinto borrado. Pulsa Deshacer para recuperarlo.")
        if (state.document.space(id) == null) state = state.copy(selectedSpaceId = null)
    }

    private val STRAIGHTEN_MM = 1.0

    private fun selectWallAt(point: BimPoint2, hitToleranceMm: Double) {
        selectWall(wallAt(point, hitToleranceMm)?.id)
    }

    private fun wallAt(point: BimPoint2, hitToleranceMm: Double) =
        state.document.walls()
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

    private fun decodeSizes(text: String?): Map<BimOpeningType, BimOpeningSize> =
        text.orEmpty().split(';').mapNotNull { entry ->
            val parts = entry.split(':')
            val type = BimOpeningType.values().firstOrNull { it.name == parts[0] } ?: return@mapNotNull null
            val numbers = parts.drop(1).mapNotNull { it.toDoubleOrNull()?.takeIf(Double::isFinite) }
            if (numbers.size != 3) null else type to BimOpeningSize(numbers[0], numbers[1], numbers[2])
        }.toMap()

    private fun decodeStyles(text: String?): Map<BimOpeningType, String> =
        text.orEmpty().split(';').mapNotNull { entry ->
            val type = BimOpeningType.values().firstOrNull { it.name == entry.substringBefore('=') }
            if (type == null || '=' !in entry) null else type to entry.substringAfter('=')
        }.toMap()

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
        val notice = lostOutlineNotice(state.document, document)
        state = state.copy(
            document = document,
            selectedWallId = selectedWallId?.takeIf { document.wall(it) != null },
            selectedOpeningId = state.selectedOpeningId?.takeIf { document.opening(it) != null },
            openingPreview = null,
            selectedSlabId = state.selectedSlabId?.takeIf { document.slab(it) != null },
            selectedElementId = state.selectedElementId?.takeIf { document.element(it) != null },
            // Deshacer puede quitar la planta que se estaba viendo.
            activeLevelId = state.activeLevelId.takeIf { document.level(it) != null }
                ?: document.levels().first().id,
            pendingWallStart = null,
            pendingStart = null,
            pendingConnection = null,
            previewCandidate = null,
            previewPoint = null,
            snapCandidate = null,
            distanceInputMm = "",
            canUndo = session.canUndo(),
            canRedo = session.canRedo(),
            hasUnsavedChanges = true,
            saveStatus = "Cambios pendientes · revisión " + document.revision,
            message = notice ?: message,
            projection = null,
            projectionRevision = null,
            projectionError = null
        )
        scheduleProjection()
        enqueueSave(document)
    }

    /** Avisa cuando un cambio deja un forjado o una cubierta sin contorno. */
    private fun lostOutlineNotice(before: BimDocument, after: BimDocument): String? {
        if (after.slabs().isEmpty() && after.elements().none { it is BimRoof }) return null
        val lost = BimStoreys.uncovered(after) - BimStoreys.uncovered(before).keys
        if (lost.isEmpty()) return null
        return "Aviso: " + lost.values.joinToString { "«$it»" } +
            " se queda sin contorno cerrado y no se ve en 3D. Cierra los muros o deshaz."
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
        shutdown()
        super.onCleared()
    }

    private companion object {
        const val DIMENSION_OFFSET_MM = 500.0
    }
}
