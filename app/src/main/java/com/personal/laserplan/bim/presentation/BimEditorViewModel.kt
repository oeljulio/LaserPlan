package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimObjectDefinition
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimTag
import java.util.concurrent.ConcurrentHashMap
import com.personal.laserplan.geometry.bim.BimViewRange
import com.personal.laserplan.geometry.bim.BimViewContent
import com.personal.laserplan.geometry.bim.BimSheetSet
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.bim.project.BimSheetStore
import com.personal.laserplan.geometry.bim.BimCrop
import com.personal.laserplan.geometry.bim.BimVisibility
import kotlin.math.abs
import com.personal.laserplan.geometry.bim.BimFreeContour
import com.personal.laserplan.geometry.bim.BimBeams
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimDrainage
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimRailingKind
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
import com.personal.laserplan.geometry.bim.BimRoofSlopes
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
enum class BimEditorTool { TEXT, AREA, DIMENSION, TAG, SELECT, WALL, OPENING, ROOM, SLAB, HOLE, COLUMN, STAIR, ROOF, BEAM, DRAIN, GUTTER, DOWNPIPE, OVERFLOW, RAILING, GATE, VENT, CEILING, TILING, CHANNEL, OBJECT }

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
    /** Lo que tardó el último cálculo de recintos y datos de la planta. */
    val projectionMillis: Long? = null,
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
    /** Lo que se solapaba en el último toque, para elegir cuál; vacío si solo había una cosa. */
    val picks: List<BimPick> = emptyList(),
    /** Elegido en esa lista: tocar otra vez el mismo sitio no vuelve a la prioridad normal. */
    val pickedId: String? = null,
    /** Objeto que se está arrastrando o girando, aún sin guardar. */
    val elementPreview: BimBuildingElement? = null,
    /** Silueta de lo que se creará al soltar el dedo. */
    val previewGhost: BimBuildingElement? = null,
    /** Zona o contorno que se usará al soltar el dedo. */
    val previewRing: List<BimPoint2>? = null,
    /** Lo que ocurrirá al soltar el dedo, en palabras. */
    val previewNote: String? = null,
    /** Posición que tendrá el muro seleccionado mientras se arrastra uno de sus tiradores. */
    val wallDrag: BimWallDrag? = null,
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
    /** Lo oculto en las vistas; no forma parte del documento. */
    val visibility: BimVisibility = BimVisibility(),
    /** Recorte de la vista 3D; no forma parte del documento. */
    val crop3d: BimCrop = BimCrop(),
    /** Se ven las caras arrastrables de la caja de recorte. */
    val cropHandles: Boolean = false,
    /** Vista 3D guardada que está abierta. */
    val open3d: BimOpen3D? = null,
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
    /** Un toque con dos dedos cancela lo empezado o deshace. */
    val twoFingerUndo: Boolean = true,
    /** Objetos elegidos para mover o copiar a la vez; nulo fuera de ese modo. */
    val group: List<BimBuildingId>? = null,
    /** Último objeto movido arrastrando, para poder escribir la distancia exacta. */
    val lastMove: BimLastMove? = null,
    /** Línea del muro que se marca al dibujar. */
    val wallReference: BimWallReference = BimWallReference.AXIS,
    /** Grosor de los muros nuevos genéricos. */
    val wallThicknessMm: Double = 150.0,
    /** Tipo de los muros nuevos; nulo (o ausente en este plano) es genérico. */
    val wallTypeId: BimWallTypeId? = null,
    /** Zona climática de invierno (α, A-E) elegida para el proyecto. */
    val climateZone: String? = null,
    /** Altura del plano de corte de la planta, desde el suelo del nivel. */
    /** Altura de corte de las plantas y vistas que no tienen una propia. */
    val generalCutHeightMm: Double = BimCutPlane.DEFAULT_HEIGHT_MM,
    /** Altura de corte propia de cada planta, por su identificador. */
    val levelCuts: Map<String, Double> = emptyMap(),
    /** «Desde», «Hasta» y corte de cimentación cambiados a mano; ver [BimRangeTarget.key]. */
    val workRanges: Map<String, BimViewRange> = emptyMap(),
    /** Lo que el rango de la planta deja fuera: no se dibuja ni se toca en 2D. */
    val rangeHidden: Set<String> = emptySet(),
    /** Altura de corte de la vista abierta; nula sin vista abierta. */
    val viewCutHeightMm: Double? = null,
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
    /** Cota por puntos; si no, se toca un elemento entero. Al abrir la herramienta, elemento. */
    val cotaByPoints: Boolean = false,
    /** Cotas de un elemento a falta de colocar su línea, y cómo quedarían donde está el dedo. */
    val cotaElement: List<BimDimensionLine> = emptyList(),
    val previewCotas: List<BimDimensionLine> = emptyList(),
    /** Etiqueta que se está colocando o cambiando, y si las nuevas llevan línea. */
    val tagPending: BimTag? = null,
    val tagLeader: Boolean = false,
    /** La etiqueta se cogió con Seleccionar, y a Seleccionar se vuelve. */
    val tagFromSelect: Boolean = false,
    /** Ajustes de la herramienta Cota. */
    val cotaReference: BimDimensionReference = BimDimensionReference.INTERIOR,
    val cotaCenters: Boolean = false,
    val cotaOrientation: BimDimensionOrientation = BimDimensionOrientation.ALIGNED,
    /** Primer punto de la siguiente cota y paso de la línea en una cadena. */
    val cotaStart: BimDimensionAnchor? = null,
    val cotaThrough: BimPoint2? = null,
    /** Primera cota de una cadena, con sus dos extremos, a falta de colocar la línea. */
    val cotaPending: BimDimensionLine? = null,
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
    /** Bajante que espera el punto al que se desvía. */
    val divertPipe: BimBuildingId? = null,
    /** Falso techo que espera el punto de una trampilla. */
    val trapdoorCeiling: BimBuildingId? = null,
    /** Conexión previsualizada que cambiaría muros existentes. */
    val pendingConnection: BimPendingConnection? = null,
    val previewCandidate: BimConnectionCandidate? = null,
    val previewPoint: BimPoint2? = null,
    /** Cota tentativa mientras se apunta el segundo extremo. */
    val previewCota: BimDimensionLine? = null,
    /** Línea de referencia a la que se engancharía la cota. */
    val previewReference: BimDimensionAnchor? = null,
    val selectedWallId: BimWallId? = null,
    /** El usuario tocó el muro seleccionado: se muestran solo sus propiedades. */
    val propertiesOpen: Boolean = false,
    /** Cuenta los avisos pedidos por la interfaz, para volver a mostrar uno repetido. */
    val messageSerial: Int = 0,
    val viewport: BimViewportTransform = BimViewportTransform(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val saveStatus: String = "Documento nuevo",
    val loadWarning: String? = null,
    val migrationRequired: Boolean = false,
    val storageError: String? = null,
    /** Cotas y textos que son de una vista de lámina: la planta del modelo no los muestra. */
    val ownedDrafting: Set<String> = emptySet(),
    /** Vista de impresión que se está editando sobre la planta; nulo en el modelo. */
    val openView: BimOpenView? = null,
    val message: String = "Activa Muro, toca el inicio y arrastra el extremo para previsualizar el muro.",
    /** Objeto de la biblioteca que se coloca con la herramienta Objeto. */
    val objectId: String = "cat:inodoro",
    /** Definición abierta en el editor de objetos. */
    val objectDraft: BimObjectDefinition? = null
) {
    /** Altura de corte de lo que se está viendo. */
    val cutHeightMm: Double get() = viewCutHeightMm ?: levelCuts[activeLevelId.value] ?: generalCutHeightMm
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

/** De qué depende el dibujo de una vista: mientras no cambie se reutiliza. */
internal data class BimSheetKey(
    val view: BimDrawingView, val revision: Long, val cutHeightMm: Double, val owned: Set<String>,
    val textScales: Map<String, Int>,
    /** Secciones que se marcan en la planta. */
    val marks: List<BimDrawingView> = emptyList()
)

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
    internal val mainHandler = Handler(Looper.getMainLooper())
    internal val projectionExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LaserPlan-BIM-projection").apply { isDaemon = true }
    }
    @Volatile internal var closed = false

    internal val session = BimDocumentSession.open(directory)

    private val loadedSheets = BimSheetStore.load(directory)

    /** Vistas y láminas del proyecto. */
    var sheets by mutableStateOf(loadedSheets.getOrDefault(BimSheetSet()))
        private set

    /** Fallo al leer o guardar las láminas; si no se pudieron leer, no se sobrescriben. */
    var sheetsError by mutableStateOf(
        if (loadedSheets.isFailure) "No se pueden leer las láminas guardadas; no se modificarán." else null
    )
        private set

    /** Dibujos ya hechos de las vistas: solo se rehace lo que cambia. */
    internal val sheetContents = ConcurrentHashMap<BimSheetKey, BimViewContent>()

    /** Cambia las vistas o láminas y las guarda. */
    fun updateSheets(next: BimSheetSet) {
        if (loadedSheets.isFailure) return
        sheets = next
        state = state.copy(ownedDrafting = next.ownedIds)
        sheetsError = runCatching { BimSheetStore.save(directory, next) }.exceptionOrNull()
            ?.let { "No se pudieron guardar las láminas: " + it.message }
        syncOpenView()
    }

    /** Deshacer y rehacer de la vista abierta; nulo en el modelo. */
    internal var viewHistory: BimViewHistory? by mutableStateOf(null)
        internal set
    /** Mientras se apunta un paso de la vista, sus cambios no se apuntan por separado. */
    internal var recordingStep = false
    /** Lo que se veía en el modelo antes de abrir la vista. */
    internal var beforeView: BimModelSnapshot? = null
    /** Cambio a una vista compartida que espera a que se decida dónde aplicarlo. */
    internal var pendingViewChange: ((BimDrawingView, (BimDraftingId) -> BimDraftingId) -> Unit)? = null
    internal val initialDocument = session.initialDocument
    internal val initialLevelId = initialDocument.levels().firstOrNull()?.id
        ?: BimLevelId("unavailable")

    /** Estado observado directamente por Compose. */
    /** Alzado o sección en pantalla; nulo si no hay ninguno. */
    var vertical by mutableStateOf<BimOpenVertical?>(null)
        internal set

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
        internal set

    init {
        state = state.copy(ownedDrafting = sheets.ownedIds)
        preferences?.load(initialDocument.id.value)?.let { saved ->
            state = state.copy(
                wallReference = saved.wallReference ?: state.wallReference,
                wallThicknessMm = saved.wallThicknessMm ?: state.wallThicknessMm,
                wallTypeId = saved.wallTypeId?.let(::BimWallTypeId),
                climateZone = saved.climateZone,
                generalCutHeightMm = saved.cutHeightMm ?: state.generalCutHeightMm,
                levelCuts = saved.levelCuts.orEmpty().split(';').mapNotNull { entry ->
                    val value = entry.substringAfter('=', "").toDoubleOrNull()
                    if (value == null || !value.isFinite() || value <= 0.0) null else entry.substringBefore('=') to value
                }.toMap(),
                workRanges = decodeRanges(saved.viewRanges),
                planSettings = decodePlan(saved.plan),
                printViews = BimPrintView.decode(saved.printViews),
                printViewIndex = saved.printView ?: -1,
                titleBlock = BimTitleBlock.decode(saved.titleBlock),
                chainWalls = saved.chainWalls ?: true,
                cotaReference = saved.cota?.split(':')?.getOrNull(0)?.let { name ->
                    BimDimensionReference.values().firstOrNull { it.name == name }
                } ?: BimDimensionReference.INTERIOR,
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
                twoFingerUndo = saved.twoFingerUndo ?: state.twoFingerUndo,
                snapKinds = saved.snapKinds ?: state.snapKinds
            )
        }
        scheduleProjection()
        // Los textos escritos antes de anotar su escala toman la de su vista o la de la planta.
        sheets.withTextScales(initialDocument, state.planSettings.scale).let { if (it != sheets) updateSheets(it) }
    }

    /** Cambia la herramienta y descarta cualquier previsualización anterior. */
    fun setTool(tool: BimEditorTool) {
        state = state.copy(beamStart = null, divertPipe = null, trapdoorCeiling = null)
        state = state.copy(
            activeTool = tool,
            group = null,
            previewGhost = null, previewRing = null, previewNote = null, previewCota = null, previewReference = null,
            axis = null,
            selectedFoundation = null,
            cotaStart = null,
            cotaThrough = null,
            cotaPending = null,
            cotaByPoints = false,
            cotaElement = emptyList(),
            previewCotas = emptyList(),
            tagPending = null,
            tagFromSelect = false,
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
                BimEditorTool.OBJECT -> "Elige el objeto y toca donde va."
                BimEditorTool.STAIR -> "Toca donde arranca la escalera."
                BimEditorTool.ROOF -> "Toca dentro del edificio para cubrirlo."
                BimEditorTool.BEAM -> "Toca el pilar o punto donde empieza la viga."
                BimEditorTool.DRAIN -> "Toca la cubierta donde va el sumidero."
                BimEditorTool.GUTTER -> "Toca el principio del canalón."
                BimEditorTool.DOWNPIPE -> "Toca el sumidero o el punto por donde baja."
                BimEditorTool.OVERFLOW -> "Toca el peto por donde rebosa."
                BimEditorTool.RAILING -> "Toca una escalera para su pasamanos, o el principio de la barandilla."
                BimEditorTool.GATE -> "Toca el principio de la puerta."
                BimEditorTool.VENT -> "Toca el muro exterior donde va la rejilla de la cámara."
                BimEditorTool.CEILING -> "Toca la estancia que lleva falso techo."
                BimEditorTool.TILING -> "Toca la estancia que va alicatada."
                BimEditorTool.CHANNEL -> "Toca el principio de la canaleta."
                BimEditorTool.SLAB -> "Toca dentro del edificio para poner su forjado."
                BimEditorTool.TEXT -> "Toca dónde va el texto."
                BimEditorTool.AREA -> "Arrastra para marcar el área que quieres imprimir."
                BimEditorTool.DIMENSION -> "Toca un muro, un hueco o un pilar."
                BimEditorTool.TAG -> "Toca una puerta, ventana, pilar o recinto."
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
        if (tapOnViewBorder(point, hitToleranceMm)) return
        if (state.activeTool == BimEditorTool.SELECT && state.group != null) {
            toggleGroup(point, hitToleranceMm)
            return
        }
        if (outsideOpenView(point)) {
            state = state.copy(message = "Fuera del recuadro de la vista. Toca su borde para agrandarlo.")
            return
        }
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
        if (state.activeTool == BimEditorTool.TAG) {
            placeTag(point, hitToleranceMm)
            return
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
            if (tagAt(point, hitToleranceMm) != null) {
                setTool(BimEditorTool.TAG)
                placeTag(point, hitToleranceMm)
                state = state.copy(tagFromSelect = true)
                return
            }
            val dimension = dimensionAt(point, hitToleranceMm)
            if (dimension != null) {
                selectDimension(dimension.id)
                return
            }
            val picks = picksAt(point, hitToleranceMm)
            val chosen = state.pickedId
            if (chosen != null && chosen == selectedPickId() && picks.any { it.id == chosen }) {
                openPicked()
                return
            }
            tapSelect(point, hitToleranceMm)
            state = state.copy(picks = if (picks.size > 1) picks else emptyList(), pickedId = null)
            return
        }
        if (state.activeTool == BimEditorTool.BEAM) {
            placeBeam(point, hitToleranceMm)
            return
        }
        if (state.activeTool in setOf(BimEditorTool.DRAIN, BimEditorTool.GUTTER, BimEditorTool.DOWNPIPE,
                BimEditorTool.OVERFLOW, BimEditorTool.CHANNEL)) {
            placeDrainage(point, hitToleranceMm)
            return
        }
        if (state.activeTool == BimEditorTool.RAILING || state.activeTool == BimEditorTool.GATE) {
            placeMetalwork(point, hitToleranceMm)
            return
        }
        if (state.activeTool == BimEditorTool.CEILING || state.activeTool == BimEditorTool.TILING) {
            placeFinish(point, hitToleranceMm)
            return
        }
        if (state.activeTool == BimEditorTool.VENT) {
            placeVent(point)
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
        if (state.activeTool == BimEditorTool.OBJECT) {
            placeObject(point, hitToleranceMm)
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
    internal fun restsOnWall(end: BimWallEnd): Boolean =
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

    internal fun needsChoice(end: BimWallEnd): Boolean =
        end is BimWallEnd.Connected && end.candidate is BimConnectionCandidate.AmbiguousCoincidentNodes

    /** En un cruce la única solución válida es dividir todos los muros que pasan por él. */
    internal fun allHosts(end: BimWallEnd): BimWallEnd {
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

    internal fun updatePendingEnd(atStart: Boolean, change: (BimWallEnd.Connected) -> BimWallEnd.Connected) {
        val pending = state.pendingConnection ?: return
        val end = (if (atStart) pending.start else pending.end) as? BimWallEnd.Connected ?: return
        val updated = change(end)
        state = state.copy(
            pendingConnection = if (atStart) pending.copy(start = updated) else pending.copy(end = updated)
        )
    }

    internal fun createWall(start: BimWallEnd, end: BimWallEnd) {
        // Acabar sobre algo que ya existe cierra la cadena.
        publishWall(end.point, closes = end is BimWallEnd.Connected) {
            BimWallConnection.create(
                state.document, state.activeLevelId, start, end, state.drawingThicknessMm,
                typeId = state.drawingType?.id
            )
        }
    }

    internal fun createReferencedWall(start: BimPoint2, end: BimPoint2) {
        publishWall(end, closes = restsOnWall(BimWallEnd.Free(end))) {
            BimWallReferenceBuilder.create(
                state.document, state.activeLevelId, start, end,
                state.wallReference, state.drawingThicknessMm, state.snapEnabled,
                typeId = state.drawingType?.id
            )
        }
    }

    internal fun publishWall(next: BimPoint2, closes: Boolean, compose: () -> BimWallCreationCommand) {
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
    internal fun continueFrom(point: BimPoint2?) {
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
    internal fun squareCorner(result: BimSnapResult): BimSnapResult {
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
    internal fun resolveEnd(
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
    internal fun captured(point: BimPoint2, marker: BimSnapCandidate?, start: BimPoint2?): BimPoint2 {
        when (marker?.kind) {
            BimSnapKind.VERTEX, BimSnapKind.ENDPOINT, BimSnapKind.DRAFTING_POINT,
            BimSnapKind.CENTER, BimSnapKind.QUADRANT, BimSnapKind.AXIS_CROSS -> return point
            else -> Unit
        }
        val x = if (point.xMm == start?.xMm) point.xMm else BimExactGeometry.capture(point.xMm)
        val y = if (point.yMm == start?.yMm) point.yMm else BimExactGeometry.capture(point.yMm)
        return BimPoint2(x, y)
    }

    internal fun describe(candidate: BimConnectionCandidate): String = when (candidate) {
        is BimConnectionCandidate.ExistingNode -> "Conectado a un nodo existente."
        is BimConnectionCandidate.WallAxisPoint -> "Se dividirá el muro resaltado."
        is BimConnectionCandidate.WallAxisIntersection -> "Se dividirán los muros del cruce."
        is BimConnectionCandidate.AmbiguousCoincidentNodes -> "Hay varios nodos en el mismo punto."
        is BimConnectionCandidate.CollinearOverlap ->
            "Hay muros superpuestos: no se divide ninguno. Desactiva Snap para dibujar sin conectar."
        is BimConnectionCandidate.NotRepresentable ->
            "No hay un punto exacto sobre ese muro en este lugar. Desactiva Snap para dibujar sin conectar."
    }

    /** Deja lo tocado con la ficha compacta, como tras un primer toque. */
    fun collapseSelection() {
        state = state.copy(propertiesOpen = false, detailsId = null)
    }

    /** Publica un mensaje de validación de la interfaz sin tocar el documento. */
    fun showMessage(message: String) {
        state = state.copy(message = message, messageSerial = state.messageSerial + 1)
    }

    /** Actualiza la previsualización temporal del extremo del muro en construcción. */
    fun updatePreviewPoint(
        point: BimPoint2?,
        toleranceMm: Double = 250.0,
        gridSizeMm: Double = state.gridSizeMm
    ) {
        if (state.activeTool != BimEditorTool.WALL) {
            previewTool(point, toleranceMm)
            return
        }
        if (state.pendingConnection != null) return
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

    /** Zona climática de invierno del proyecto; solo orienta el valor U. */
    fun setClimateZone(zone: String?) {
        state = state.copy(climateZone = zone)
        savePreferences()
    }

    /** Cambia el plano de corte de la vista abierta o, sin ella, de la planta activa. */
    fun setCutHeight(heightMm: Double) {
        if (!heightMm.isFinite() || heightMm <= 0.0) {
            state = state.copy(message = "La altura de corte debe ser mayor que cero.")
            return
        }
        if (state.openView != null) {
            changeView { it.copy(cutHeightMm = heightMm) }
            syncOpenView()
            return
        }
        state = state.copy(levelCuts = state.levelCuts + (state.activeLevelId.value to heightMm))
        savePreferences()
    }

    /** Guarda los cortes y rangos de las plantas del modelo. */
    internal fun storeRanges(levelCuts: Map<String, Double>, workRanges: Map<String, BimViewRange>) {
        state = state.copy(levelCuts = levelCuts, workRanges = workRanges)
        savePreferences()
    }

    /** Lo que el rango visible deja fuera. */
    fun setRangeHidden(ids: Set<String>) {
        if (ids != state.rangeHidden) state = state.copy(rangeHidden = ids)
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

    internal fun decodePlan(text: String?): BimPlanSettings {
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

    internal fun encodeBuilding(d: BimBuildingDefaults) = listOf(
        d.columnCircular, d.columnWidthMm, d.columnDepthMm, d.columnRotationDeg, d.columnMaterial,
        d.roofForm.name, d.roofSlopePercent, d.roofDirectionDeg, d.roofOverhangMm, d.stairShape.name,
        d.stairWidthMm, d.stairTreadMm, d.stairDirectionDeg, d.holeWidthMm, d.holeDepthMm,
        d.columnTypeId.orEmpty(), d.beamTypeId.orEmpty(), d.stairTypeId.orEmpty(),
        d.railingTypeId.orEmpty(), d.handrailTypeId.orEmpty(), d.gateTypeId.orEmpty(),
        d.ceilingTypeId.orEmpty(), d.tilingTypeId.orEmpty()
    ).joinToString(";")

    internal fun decodeBuilding(text: String?): BimBuildingDefaults = runCatching {
        val p = text!!.split(';')
        BimBuildingDefaults(
            p[0].toBoolean(), p[1].toDouble(), p[2].toDouble(), p[3].toDouble(), p[4],
            BimRoofForm.valueOf(p[5]), p[6].toDouble(), p[7].toDouble(), p[8].toDouble(),
            BimStairShape.valueOf(p[9]), p[10].toDouble(), p[11].toDouble(), p[12].toDouble(),
            p[13].toDouble(), p[14].toDouble(),
            columnTypeId = p.getOrNull(15)?.ifBlank { null }, beamTypeId = p.getOrNull(16)?.ifBlank { null },
            stairTypeId = p.getOrNull(17)?.ifBlank { null }, railingTypeId = p.getOrNull(18)?.ifBlank { null },
            handrailTypeId = p.getOrNull(19)?.ifBlank { null }, gateTypeId = p.getOrNull(20)?.ifBlank { null },
            ceilingTypeId = p.getOrNull(21)?.ifBlank { null }, tilingTypeId = p.getOrNull(22)?.ifBlank { null }
        )
    }.getOrDefault(BimBuildingDefaults())

    internal fun savePreferences() {
        preferences?.save(
            BimDrawingSettings(
                state.wallReference, state.wallThicknessMm, state.offsetAim, state.snapKinds,
                state.wallTypeId?.value, state.climateZone,
                state.openingSizes.entries.joinToString(";") { (type, size) ->
                    listOf(type.name, size.widthMm, size.heightMm, size.sillMm).joinToString(":")
                },
                state.openingStyleIds.entries.joinToString(";") { (type, id) -> type.name + "=" + id },
                state.generalCutHeightMm,
                state.planSettings.run { "${paper.name}:$scale:$hatched:$tags:$schedule" },
                state.chainWalls,
                state.cornerSnapEnabled,
                state.dimensionReference.name,
                state.run {
                    "${cotaReference.name}:false:$cotaCenters:${cotaOrientation.name}"
                },
                BimPrintView.encode(state.printViews),
                state.printViewIndex,
                state.titleBlock.encode(),
                state.slabThicknessMm,
                state.slabTypeId?.value,
                encodeBuilding(state.building),
                state.roofTypeId?.value,
                twoFingerUndo = state.twoFingerUndo,
                levelCuts = state.levelCuts.entries.joinToString(";") { it.key + "=" + it.value },
                viewRanges = encodeRanges(state.workRanges)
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
    internal fun changePrecision(updated: BimEditorUiState) {
        state = updated.copy(
            pendingConnection = null, previewPoint = null, previewCandidate = null, snapCandidate = null
        )
    }

    /** Actualiza la longitud fija temporal expresada en milímetros. */
    fun setDistanceInput(value: String) {
        state = state.copy(distanceInputMm = value, pendingConnection = null)
    }

    internal fun resolveDrawingPoint(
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

    internal fun applyDistanceInput(start: BimPoint2, target: BimPoint2): BimPoint2 {
        val raw = state.distanceInputMm.trim().replace(',', '.').toDoubleOrNull() ?: return target
        if (!raw.isFinite() || raw <= 0.0) return target
        return BimAngularConstraint.withLength(start, target, raw)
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
            group = null,
            propertiesOpen = id != null, detailsId = null,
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
            val trimmed = BimWallRuns.of(result.document, selected).wallIds.mapNotNull(result.document::wall)
                .firstNotNullOfOrNull { BimStoreys.trimmedHeight(result.document, it) }
            commitDocument(
                result.document,
                selectedWallId = selected,
                message = if (trimmed == null) "Propiedades aplicadas en la revisión " + result.document.revision + "."
                else "El muro se corta a " + Math.round(trimmed) + " mm, bajo el forjado o la cubierta. " +
                    "Para una planta más alta, cambia la cota de la planta."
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

    internal fun runWallCommand(command: BimCommand, message: String) {
        if (state.storageError != null || state.migrationRequired) return
        if (holdSharedViewChange(command, message)) return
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

    internal fun runSelectedWallEdit(message: String, command: () -> BimCommand) {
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
            commitDocument(result.document, state.selectedWallId, "Cambio deshecho.", adopt = false)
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
            commitDocument(result.document, state.selectedWallId, "Cambio rehecho.", adopt = false)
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

    /** Muestra la planta [id]. */
    fun goToLevel(id: BimLevelId) {
        val level = state.document.level(id)?.takeIf { it.id != state.activeLevelId } ?: return
        showLevel(level)
    }

    internal fun stairNote(stair: BimStair): String {
        val level = state.document.level(stair.levelId) ?: return ""
        val arrival = level.elevationMm + stair.riseMm
        val above = state.document.levels().any { it.elevationMm > level.elevationMm + 1.0 }
        return " Sube de " + level.elevationMm.toInt() + " a " + arrival.toInt() + " mm" +
            if (above) "." else "; no hay planta encima, llega a la azotea."
    }

    /** Falla con un mensaje claro si la forma no sirve para esa planta. */
    internal fun checkRoof(roof: BimRoof) {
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
            // Con la cubierta, las bajantes que cuelgan de sus sumideros.
            if (element is BimRoof) BimRoofSlopes.commands(state.document, element)
            else BimBuildingCommands.put(state.document, element),
            "«" + element.name + "» guardado." + holeNote
        )
        if (state.document.element(element.id) != element) return
        val old = state.building
        state = state.copy(
            building = when (element) {
                is BimObject -> old
                is BimColumn -> old.copy(
                    columnCircular = element.circular, columnWidthMm = element.widthMm,
                    columnDepthMm = element.depthMm, columnRotationDeg = element.rotationDeg,
                    columnMaterial = element.materialId.value, columnTypeId = element.typeId?.value
                )
                is BimRoof -> old.copy(
                    roofForm = element.form, roofSlopePercent = element.slopePercent,
                    roofDirectionDeg = element.directionDeg, roofOverhangMm = element.overhangMm
                )
                is BimStair -> old.copy(
                    stairShape = element.shape, stairWidthMm = element.widthMm, stairTreadMm = element.treadMm,
                    stairDirectionDeg = element.directionDeg, stairTypeId = element.typeId?.value
                )
                is BimSlabHole -> old.copy(holeWidthMm = element.widthMm, holeDepthMm = element.depthMm)
                is BimBeam -> old.copy(beamTypeId = element.typeId?.value)
                is BimRailing -> if (element.kind == BimRailingKind.HANDRAIL) {
                    old.copy(handrailTypeId = element.typeId?.value)
                } else old.copy(railingTypeId = element.typeId?.value)
                is BimGate -> old.copy(gateTypeId = element.typeId?.value)
                // Un techo exterior no cambia el tipo de los interiores.
                is BimCeiling -> if (element.outline.isEmpty()) old.copy(ceilingTypeId = element.typeId?.value) else old
                is BimTiling -> old.copy(tilingTypeId = element.typeId?.value)
                is BimDrainage -> old
            }
        )
        savePreferences()
    }

    /** Lo que el dedo puede arrastrar en planta. */
    internal sealed interface DragTarget {
        data class Element(val element: BimBuildingElement) : DragTarget
        data class Opening(val opening: BimOpening) : DragTarget
    }

    internal var dragTarget: DragTarget? = null

    /** Zonas cerradas de la última previsualización, para no rehacerlas con cada movimiento. */
    internal var previewFaces: Pair<Pair<Long, BimLevelId>, List<BimRoomFace>>? = null
    internal var previewShells: Pair<Pair<Long, BimLevelId>, List<List<BimPoint2>>>? = null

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

    /** Muestra la planta siguiente o la anterior. */
    fun addLevelBelow() {
        val (level, command) = BimBuildingCommands.addLevelBelow(state.document)
        runWallCommand(command, level.name + " creado.")
        if (state.document.level(level.id) != null) showLevel(level)
    }

    /** Selecciona un forjado y muestra sus propiedades. */
    fun selectSlab(id: BimSlabId?) {
        selectWall(null)
        state = state.copy(selectedSlabId = id, message = if (id == null) "Sin selección." else "Forjado seleccionado.")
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

    internal val STRAIGHTEN_MM = 1.0

    /** Selecciona lo que hay bajo el dedo, por orden de prioridad. */
    private fun tapSelect(point: BimPoint2, hitToleranceMm: Double) {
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
        // Dentro de un recinto manda el recinto, salvo que se toque el muro o justo a su lado.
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
        val room = if (wallAt(point, wallReach(hitToleranceMm)) == null) roomAt(point) else null
        // Fuera de recintos y muros se puede tocar el forjado.
        val slab = if (room == null && wallAt(point, hitToleranceMm) == null) slabAt(point) else null
        when {
            room != null -> selectSpace(room.id)
            slab != null -> selectSlab(slab.id)
            else -> touchWallAt(point, hitToleranceMm)
        }
    }

    /** Primer toque: ficha compacta. Segundo sobre el mismo muro: ficha completa, como en huecos y elementos. */
    private fun touchWallAt(point: BimPoint2, hitToleranceMm: Double) {
        val hit = wallAt(point, hitToleranceMm)?.id
        val selected = state.selectedWallId?.takeIf { state.document.wall(it) != null }
        if (hit != null && selected != null && hit in BimWallRuns.of(state.document, selected).wallIds) {
            state = state.copy(propertiesOpen = true)
        } else {
            selectWall(hit)
            state = state.copy(propertiesOpen = false)
        }
    }

    internal fun wallAt(point: BimPoint2, hitToleranceMm: Double) =
        state.document.walls()
            .filter { it.levelId == state.activeLevelId && it.id.value !in state.hiddenIds }
            .mapNotNull { wall ->
                val start = state.document.node(wall.startNodeId)?.position ?: return@mapNotNull null
                val end = state.document.node(wall.endNodeId)?.position ?: return@mapNotNull null
                val distance = distanceToSegment(point, start, end)
                wall to distance
            }
            .filter { (wall, distance) -> distance <= wall.thicknessMm / 2.0 + hitToleranceMm }
            .minByOrNull { it.second }
            ?.first

    internal fun decodeSizes(text: String?): Map<BimOpeningType, BimOpeningSize> =
        text.orEmpty().split(';').mapNotNull { entry ->
            val parts = entry.split(':')
            val type = BimOpeningType.values().firstOrNull { it.name == parts[0] } ?: return@mapNotNull null
            val numbers = parts.drop(1).mapNotNull { it.toDoubleOrNull()?.takeIf(Double::isFinite) }
            if (numbers.size != 3) null else type to BimOpeningSize(numbers[0], numbers[1], numbers[2])
        }.toMap()

    internal fun decodeStyles(text: String?): Map<BimOpeningType, String> =
        text.orEmpty().split(';').mapNotNull { entry ->
            val type = BimOpeningType.values().firstOrNull { it.name == entry.substringBefore('=') }
            if (type == null || '=' !in entry) null else type to entry.substringAfter('=')
        }.toMap()

    internal fun distanceToSegment(point: BimPoint2, start: BimPoint2, end: BimPoint2): Double {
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

    internal fun commitDocument(
        document: BimDocument,
        selectedWallId: BimWallId?,
        message: String,
        /** Falso al deshacer y rehacer: no son cambios nuevos de la vista abierta. */
        adopt: Boolean = true
    ) {
        val previous = state.document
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
        if (adopt) adoptIntoOpenView(previous, document)
        syncOpenView()
        scheduleProjection()
        enqueueSave(document)
    }

    /** Avisa cuando un cambio deja un forjado o una cubierta sin contorno. */
    internal fun lostOutlineNotice(before: BimDocument, after: BimDocument): String? {
        if (after.slabs().isEmpty() && after.elements().none { it is BimRoof }) return null
        val lost = BimStoreys.uncovered(after) - BimStoreys.uncovered(before).keys
        if (lost.isEmpty()) return null
        return "Aviso: " + lost.values.joinToString { "«$it»" } +
            " se queda sin contorno cerrado y no se ve en 3D. Cierra los muros o deshaz."
    }

    /** Solicita la planta vigente y la deriva fuera del hilo UI si hace falta. */
    internal fun scheduleProjection() {
        val job = session.requestDerivation(BimDerivationTarget.planView(state.activeLevelId))
        showProjection()
        if (job == null) return
        val target = BimDerivationTarget.planView(state.activeLevelId)
        val asked = System.nanoTime()
        projectionExecutor.execute {
            session.runDerivation(job, BimCancellation { closed })
            // Los recintos se detectan aquí, fuera del hilo de la interfaz, y la pantalla los reutiliza.
            warmRooms(target)
            val millis = (System.nanoTime() - asked) / 1_000_000L
            mainHandler.post {
                if (!closed) {
                    showProjection()
                    state = state.copy(projectionMillis = millis)
                }
            }
        }
    }

    private fun warmRooms(target: BimDerivationTarget) {
        val usable = session.published.usability(target)
        val plan = ((usable as? BimDerivationUsability.Usable)?.value as? BimDerivationValue.Plan)?.projection ?: return
        // Si fallara, la pantalla lo vuelve a intentar al pedirlo.
        val ignored = runCatching {
            BimRoomGeometry.faces(plan.wallRegions, plan.drafting.filterIsInstance<BimRoomSeparator>())
            BimRoomGeometry.faces(plan.wallRegions)
        }
    }

    /** Refleja el agregado publicado; nunca conserva una planta de otra revisión. */
    internal fun showProjection() {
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
    internal fun enqueueSave(document: BimDocument) {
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

    internal companion object {
        const val DIMENSION_OFFSET_MM = 500.0
    }
}
