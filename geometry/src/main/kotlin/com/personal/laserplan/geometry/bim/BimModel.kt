package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimJtsWallAxis
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import java.util.Collections
import java.util.UUID
import java.math.BigDecimal
import kotlin.math.hypot

/** Identificador estable del documento BIM; no depende de la ruta del fichero. */
@JvmInline
value class BimDocumentId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimDocumentId(UUID.randomUUID().toString()) }
}

/** Identificador semántico de un nivel. */
@JvmInline
value class BimLevelId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimLevelId(UUID.randomUUID().toString()) }
}

/** Identificador semántico de un nodo topológico de planta. */
@JvmInline
value class BimNodeId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimNodeId(UUID.randomUUID().toString()) }
}

/** Identificador semántico de un muro nativo. */
@JvmInline
value class BimWallId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimWallId(UUID.randomUUID().toString()) }
}

/** Identificador semántico de un tipo de muro. */
@JvmInline
value class BimWallTypeId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimWallTypeId(UUID.randomUUID().toString()) }
}

/** Función constructiva de un tipo de muro. */
enum class BimWallFunction { FACADE, PARTY, PARTITION, LOADBEARING, RETAINING }

/** Identificador semántico de un material. */
@JvmInline
value class BimMaterialId(val value: String) {
    init { require(value.isNotBlank()) }
}

/** Propiedad física numérica de un material, con su unidad. */
enum class BimMaterialProperty(val label: String, val unit: String) {
    THERMAL_CONDUCTIVITY("Conductividad λ", "W/m·K"),
    DENSITY("Densidad ρ", "kg/m³"),
    SPECIFIC_HEAT("Calor específico cp", "J/kg·K"),
    VAPOUR_FACTOR("Difusión de vapor μ", ""),
    ELASTIC_MODULUS("Módulo elástico E", "MPa"),
    STRENGTH("Resistencia fk / fck", "MPa")
}

/** Valor de una propiedad y de dónde sale. Lo que no se sabe no tiene entrada. */
data class BimPropertyValue(val value: Double, val source: String)

/** Material de una capa. [color] es «#RRGGBB» y solo sirve para representarlo. */
data class BimMaterial(
    val id: BimMaterialId,
    val name: String,
    val color: String,
    val properties: Map<BimMaterialProperty, BimPropertyValue> = emptyMap(),
    /** Clase de reacción al fuego, tal como se declara; nulo es «sin dato». */
    val fireClass: String? = null
)

/** Función de una capa; [priority] decide qué capa atraviesa a cuál en un encuentro. */
enum class BimLayerFunction(val priority: Int) {
    STRUCTURE(5), INSULATION(4), WATERPROOFING(3), CAVITY(2), FINISH(1)
}

/** Capa de un tipo de muro; las capas se ordenan de exterior a interior. */
data class BimWallLayer(
    val materialId: BimMaterialId,
    val thicknessMm: Double,
    val function: BimLayerFunction
)

/**
 * Capa de un forjado o cubierta que sostiene. El hormigón de pendientes solo
 * evacua el agua, aunque un tipo guardado lo marque como estructura.
 */
val BimWallLayer.isResistant: Boolean
    get() = function == BimLayerFunction.STRUCTURE && materialId.value != "hormigon-pendientes"

/** Grosor total: suma decimal exacta de las capas. */
fun layersThicknessMm(layers: List<BimWallLayer>): Double =
    layers.fold(BigDecimal.ZERO) { sum, layer -> sum + BigDecimal.valueOf(layer.thicknessMm) }.toDouble()

/**
 * Tipo de muro: parámetros comunes a todos sus muros. Cambiarlos cambia todos
 * los muros que lo usan, en un solo comando.
 */
data class BimWallType(
    val id: BimWallTypeId,
    val name: String,
    val function: BimWallFunction,
    val thicknessMm: Double,
    /** Vacío: tipo de una sola pieza. Si no, [thicknessMm] es la suma de las capas. */
    val layers: List<BimWallLayer> = emptyList(),
    /** Aislamiento acústico RA declarado para la solución (dBA). */
    val acousticRaDba: Double? = null,
    /** Resistencia al fuego declarada, por ejemplo «EI 90». */
    val fireResistance: String? = null
)

/** Identificador de un tipo de sección de pilar o viga. */
@JvmInline
value class BimSectionTypeId(val value: String) {
    init { require(value.isNotBlank()) { "El ID de tipo de sección no puede estar vacío." } }
    companion object { fun generate() = BimSectionTypeId(UUID.randomUUID().toString()) }
}

/** Para qué elemento es un tipo de sección. */
enum class BimSectionKind(val label: String) { COLUMN("Pilar"), BEAM("Viga") }

/**
 * Tipo de pilar o de viga: la sección y el material comunes a sus piezas, en mm.
 * En un pilar, [widthMm] y [depthMm] son los lados; si es [circular], ambos son
 * el diámetro. En una viga son el ancho y el canto, y [circular] es falso.
 */
data class BimSectionType(
    val id: BimSectionTypeId,
    val name: String,
    val kind: BimSectionKind,
    val widthMm: Double,
    val depthMm: Double,
    val materialId: BimMaterialId,
    val circular: Boolean = false
)

/** Identificador semántico de un hueco anfitrionado. */
@JvmInline
value class BimOpeningId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimOpeningId(UUID.randomUUID().toString()) }
}

/** Identificador semántico de un espacio. */
@JvmInline
value class BimSpaceId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimSpaceId(UUID.randomUUID().toString()) }
}

/** Identificador de una anotación documental asociada al modelo. */
@JvmInline
value class BimSlabId(val value: String) {
    init { require(value.isNotBlank()) { "El ID de forjado no puede estar vacío." } }
    companion object { fun generate() = BimSlabId(UUID.randomUUID().toString()) }
}

@JvmInline
value class BimSlabTypeId(val value: String) {
    init { require(value.isNotBlank()) { "El ID de tipo de forjado no puede estar vacío." } }
    companion object { fun generate() = BimSlabTypeId(UUID.randomUUID().toString()) }
}

/** Dónde está un forjado; decide cómo se calcula su transmitancia. */
enum class BimSlabUse(val label: String) {
    INTERMEDIATE("Entre plantas"), GROUND("Planta baja"), EXTERIOR("Sobre el exterior"), ROOF("Cubierta")
}

/** Tipo de forjado. Las capas van de arriba abajo y su suma es el espesor. */
data class BimSlabType(
    val id: BimSlabTypeId,
    val name: String,
    val use: BimSlabUse,
    val layers: List<BimWallLayer>
) {
    val thicknessMm: Double get() = layersThicknessMm(layers)
}

@JvmInline
value class BimDocumentationId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimDocumentationId(UUID.randomUUID().toString()) }
}

/** Identificador de una primitiva gráfica 2D independiente del modelo constructivo. */
@JvmInline
value class BimDraftingId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimDraftingId(UUID.randomUUID().toString()) }
}

/** Punto de planta expresado en milímetros; no crea conectividad por proximidad. */
data class BimPoint2(val xMm: Double, val yMm: Double) {
    init {
        require(xMm.isFinite() && yMm.isFinite()) { "Las coordenadas deben ser finitas." }
    }

    /** Distancia euclídea en milímetros. */
    fun distanceTo(other: BimPoint2): Double = hypot(xMm - other.xMm, yMm - other.yMm)
}

/** Límites de dominio aprobados en BIM-0; no son tolerancias geométricas. */
object BimDomainLimits {
    const val MIN_XY_MM = -2_000_000.0
    const val MAX_XY_MM = 2_000_000.0
    const val MAX_SPAN_XY_MM = 2_000_000.0
    const val MIN_Z_MM = -100_000.0
    const val MAX_Z_MM = 500_000.0
    const val MAX_SPAN_Z_MM = 600_000.0
    const val MIN_LINEAR_FEATURE_MM = 1.0
}

/**
 * Nivel espacial. elevationMm es el datum vertical absoluto del nivel.
 * heightMm es opcional: LevelHeight solo puede derivarse cuando se declara.
 */
data class BimLevel(
    val id: BimLevelId,
    val name: String,
    val elevationMm: Double,
    val heightMm: Double? = null,
    /** Zapatas, riostras y solera bajo esta planta; nulo si no apoya en el terreno. */
    val foundation: BimFoundation? = null,
    /** Datos para el cálculo de estructuras. */
    val structure: BimStructureData? = null
) {
    init {
        require(name.isNotBlank()) { "El nombre del nivel no puede estar vacío." }
        require(elevationMm.isFinite()) { "La elevación debe ser finita." }
        require(heightMm == null || (heightMm.isFinite() && heightMm >= BimDomainLimits.MIN_LINEAR_FEATURE_MM)) {
            "La altura del nivel debe ser positiva, finita y de al menos 1 mm."
        }
    }
}

/** Nodo XY perteneciente a un nivel; la identidad, no la igualdad numérica, define conectividad. */
data class BimNode(
    val id: BimNodeId,
    val levelId: BimLevelId,
    val position: BimPoint2,
    /** [BimWall.runId] del muro que el usuario eligió para mandar en este encuentro. */
    val throughRunId: String? = null
)

/**
 * Remate unido a un nivel: la coronación queda a [offsetMm] de su cota y la altura
 * guardada se recalcula al mover ese nivel o el de la base.
 */
data class BimTopLink(val levelId: BimLevelId, val offsetMm: Double = 0.0)

/**
 * Muro vertical nativo. Su eje se define por dos nodos compartibles.
 * zBaseMm se deriva como elevation(levelId) + baseOffsetMm.
 */
data class BimWall(
    val id: BimWallId,
    val startNodeId: BimNodeId,
    val endNodeId: BimNodeId,
    val levelId: BimLevelId,
    val baseOffsetMm: Double,
    val thicknessMm: Double,
    val heightMm: Double,
    /** Identidad del muro entero; los tramos de una división la comparten. */
    val runId: String = id.value,
    /** Tipo asignado; nulo es el tipo genérico, con grosor libre en el propio muro. */
    val typeId: BimWallTypeId? = null,
    /** La cara exterior es la izquierda del sentido inicio-fin; volteado, la derecha. */
    val flipped: Boolean = false,
    /** Si no, su remate sigue a la planta superior cuando hay una encima. */
    val fixedHeight: Boolean = false,
    /** Nivel al que se une el remate; tiene prioridad sobre [fixedHeight]. */
    val topLink: BimTopLink? = null,
    /** Cerramiento de hormigón armado que remata el muro por arriba, dentro de su altura. */
    val ringBeam: BimRingBeam? = null,
    /**
     * Arranca de la estructura del forjado y no del piso terminado. La base nominal
     * no cambia: puertas y antepechos se siguen midiendo desde ella (D4). Ver
     * [BimFloors.wallDropMm].
     */
    val onStructure: Boolean = false
)

/**
 * Cerramiento (zuncho de coronación). El armado es un dato declarado: la app no lo calcula.
 */
data class BimRingBeam(
    val heightMm: Double = 200.0,
    val barCount: Int = 4,
    val barMm: Double = 10.0,
    val stirrupMm: Double = 6.0,
    val stirrupSpacingMm: Double = 200.0
) {
    init {
        require(heightMm.isFinite() && heightMm in 50.0..1000.0) { "El zuncho debe medir de 50 a 1000 mm." }
        require(barCount in 2..32) { "El zuncho lleva de 2 a 32 barras." }
        require(listOf(barMm, stirrupMm).all { it.isFinite() && it in 4.0..40.0 }) {
            "Los diámetros van de 4 a 40 mm."
        }
        require(stirrupSpacingMm.isFinite() && stirrupSpacingMm in 50.0..600.0) {
            "Los estribos se separan de 50 a 600 mm."
        }
    }
}

/** Tipología semántica cerrada de huecos BIM v1. */
enum class BimOpeningType { DOOR, WINDOW, PASSAGE }

/** Identificador de un tipo de puerta o ventana. */
@JvmInline
value class BimOpeningStyleId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimOpeningStyleId(UUID.randomUUID().toString()) }
}

/** Forma de apertura de una carpintería. */
enum class BimOpeningOperation(val label: String) {
    SWING("Abatible"), TILT_TURN("Oscilobatiente"), SLIDING("Corredera"),
    SLIDING_POCKET("Corredera empotrada"), FIXED("Fija")
}

/**
 * Tipo de puerta o ventana, en mm. En puertas [widthMm] y [heightMm] son los de
 * cada hoja y el hueco de obra añade el marco; en ventanas son los del hueco.
 *
 * [frameDepthMm] nulo es un cerco que ocupa todo el grosor del muro; si no,
 * [setbackMm] es su retranqueo desde la cara exterior. [sashWidthMm] y
 * [glassThicknessMm] solo cuentan en ventanas.
 */
data class BimOpeningStyle(
    val id: BimOpeningStyleId,
    val name: String,
    val category: BimOpeningType,
    val operation: BimOpeningOperation,
    val leaves: Int,
    val widthMm: Double,
    val heightMm: Double,
    val sillMm: Double,
    val frameWidthMm: Double,
    val frameDepthMm: Double?,
    val setbackMm: Double,
    val leafThicknessMm: Double,
    val sashWidthMm: Double,
    val glassThicknessMm: Double,
    /** Marco y vidrio a efectos térmicos; nulos si no se han declarado. */
    val frameMaterial: BimFrameMaterial? = null,
    val glazing: BimGlazing? = null,
    /** U del hueco declarada por el fabricante, en W/(m²·K). */
    val declaredUValue: Double? = null,
    /** Aislamiento acústico RA declarado (dBA). */
    val acousticRaDba: Double? = null,
    /** Resistencia al fuego declarada, por ejemplo «EI2 30». */
    val fireResistance: String? = null,
    /** La hoja o el paño son de lamas fijas en lugar de tablero o vidrio. */
    val louvred: Boolean = false,
    /** Contraventana exterior; nula si no lleva. */
    val shutter: BimShutter? = null
) {
    /** Ancho del hueco de obra. */
    val holeWidthMm: Double
        get() = if (category == BimOpeningType.DOOR) widthMm * leaves + 2 * frameWidthMm else widthMm

    /** Alto del hueco de obra. */
    val holeHeightMm: Double
        get() = if (category == BimOpeningType.DOOR) heightMm + frameWidthMm else heightMm
}

/** Estado explícito del alféizar; UNSET nunca se convierte en una cota inventada. */
sealed interface BimSillHeight {
    data class Defined(val valueMm: Double) : BimSillHeight
    data object Unset : BimSillHeight
}

/**
 * Hueco nativo asociado a un único muro anfitrión.
 * offsetFromStartMm se mide sobre el eje del muro desde startNodeId.
 * sillHeightMm es relativo a la base real del muro, incluido baseOffsetMm.
 * [hingeAtEnd] pone la bisagra en el extremo más alejado del nodo inicial y
 * [opensRight] abre la hoja hacia la derecha del muro, mirando de inicio a fin.
 */
data class BimOpening(
    val id: BimOpeningId,
    val hostWallId: BimWallId,
    val type: BimOpeningType,
    val offsetFromStartMm: Double,
    val widthMm: Double,
    val sillHeightMm: BimSillHeight,
    val heightMm: Double,
    val hingeAtEnd: Boolean = false,
    val opensRight: Boolean = false,
    /** Tipo de carpintería; nulo es un hueco sin ella. */
    val styleId: BimOpeningStyleId? = null,
    /** El paso forma parte de un itinerario accesible. */
    val accessible: Boolean = false,
    /** La puerta está prevista para evacuación. */
    val evacuation: Boolean = false
)

/** Extensión vertical de un espacio conforme a D5. */
sealed interface BimSpaceVerticalExtent {
    /** La coronación se deriva de la altura declarada del nivel; no se persiste una altura artificial. */
    data object LevelHeight : BimSpaceVerticalExtent
    /** Altura libre explícita medida desde el datum del nivel. */
    data class Unconnected(val heightMm: Double) : BimSpaceVerticalExtent
}

/**
 * Espacio delimitado por una secuencia ordenada de nodos y muros compartidos.
 * El contorno y el área son derivados; nunca se persiste una copia geométrica.
 */
data class BimSpace(
    val id: BimSpaceId,
    val name: String,
    val levelId: BimLevelId,
    val boundaryNodeIds: List<BimNodeId>,
    val boundaryWallIds: List<BimWallId>,
    val verticalExtent: BimSpaceVerticalExtent,
    /**
     * Punto de un recinto que se deduce de las caras de los muros; en ese caso
     * las listas de contorno están vacías.
     */
    val location: BimPoint2? = null,
    /** Número que enseña la etiqueta en planta; vacío en recintos que aún no lo tienen. */
    val number: String = ""
)

/**
 * Forjado o suelo. Su contorno no se guarda: es la cara exterior del conjunto de
 * muros que rodea [location], así que los sigue al editarlos. [topOffsetMm] es
 * la cota de la cara superior respecto al nivel; el espesor crece hacia abajo.
 */
data class BimSlab(
    val id: BimSlabId,
    val name: String,
    val levelId: BimLevelId,
    val location: BimPoint2,
    val thicknessMm: Double,
    val topOffsetMm: Double = 0.0,
    /** Nulo: forjado genérico de espesor libre. */
    val typeId: BimSlabTypeId? = null,
    /** Contorno editado a mano; vacío sigue a los muros. */
    val outline: List<BimPoint2> = emptyList()
)

/** Anotación documental vinculada a un nivel; no es una entidad constructiva. */
data class BimDocumentationItem(
    val id: BimDocumentationId,
    val levelId: BimLevelId,
    val anchor: BimPoint2,
    val text: String,
    val textHeightMm: Double
)

/**
 * Primitiva de dibujo 2D separada de los elementos BIM.
 * No genera sólidos, no crea relaciones topológicas y no se convierte automáticamente.
 */
sealed interface BimDraftingItem {
    val id: BimDraftingId
    val levelId: BimLevelId
}

/**
 * Línea que divide una zona en dos recintos sin levantar un muro. No genera
 * sólidos ni se desplaza con los muros.
 */
data class BimRoomSeparator(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val start: BimPoint2,
    val end: BimPoint2
) : BimDraftingItem

/** Segmento gráfico libre, sin relación topológica con nodos o muros BIM. */
data class BimDraftingLine(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val start: BimPoint2,
    val end: BimPoint2
) : BimDraftingItem

/** Polilínea gráfica libre; sus puntos no son nodos BIM. */
data class BimDraftingPolyline(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val points: List<BimPoint2>
) : BimDraftingItem

/** Círculo gráfico libre en planta. */
data class BimDraftingCircle(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val center: BimPoint2,
    val radiusMm: Double
) : BimDraftingItem

/** Punto gráfico libre; no crea un nodo ni conectividad BIM. */
data class BimDraftingPoint(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val position: BimPoint2
) : BimDraftingItem

/** Eje de replanteo con su etiqueta; se ve en todas las plantas. */
data class BimGridLine(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val start: BimPoint2,
    val end: BimPoint2,
    val label: String
) : BimDraftingItem

/** Rectángulo gráfico libre alineado con los ejes locales XY. */
data class BimDraftingRectangle(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val origin: BimPoint2,
    val widthMm: Double,
    val heightMm: Double
) : BimDraftingItem

/** Texto gráfico libre en planta. */
data class BimDraftingText(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val anchor: BimPoint2,
    val text: String,
    val heightMm: Double
) : BimDraftingItem

/** Diagnóstico estable de validación documental/espacial. */
data class BimDiagnostic(
    val code: String,
    val severity: BimDiagnosticSeverity,
    val message: String,
    val elementIds: List<String> = emptyList()
)

/** Severidad de un diagnóstico del modelo o de una derivación. */
enum class BimDiagnosticSeverity { INFO, WARNING, ERROR }

/** Rechazo explícito de una operación que produciría un documento BIM inválido. */
class BimModelException(message: String) : IllegalArgumentException(message)

/**
 * Snapshot inmutable del documento BIM espacial.
 *
 * Contiene semántica e identidades. Huellas, contornos, áreas y escenas son
 * derivaciones reconstruibles y no forman parte del estado persistente.
 */
class BimDocument internal constructor(
    val id: BimDocumentId,
    val name: String,
    val revision: Long,
    levels: Map<BimLevelId, BimLevel>,
    nodes: Map<BimNodeId, BimNode>,
    walls: Map<BimWallId, BimWall>,
    openings: Map<BimOpeningId, BimOpening>,
    spaces: Map<BimSpaceId, BimSpace>,
    documentation: Map<BimDocumentationId, BimDocumentationItem>,
    drafting: Map<BimDraftingId, BimDraftingItem>,
    parameterProvenance: Map<Pair<String, String>, BimParameterProvenance> = emptyMap(),
    wallTypes: Map<BimWallTypeId, BimWallType> = emptyMap(),
    materials: Map<BimMaterialId, BimMaterial> = emptyMap(),
    openingStyles: Map<BimOpeningStyleId, BimOpeningStyle> = emptyMap(),
    slabs: Map<BimSlabId, BimSlab> = emptyMap(),
    slabTypes: Map<BimSlabTypeId, BimSlabType> = emptyMap(),
    elements: Map<BimBuildingId, BimBuildingElement> = emptyMap(),
    sectionTypes: Map<BimSectionTypeId, BimSectionType> = emptyMap(),
    partTypes: Map<BimPartTypeId, BimPartType> = emptyMap(),
    /** Emplazamiento: ubicación, norte, parcela y terreno. */
    val site: BimSite = BimSite(),
    /** Definiciones de objetos del proyecto: las colocadas y las creadas por el usuario. */
    objectDefinitions: Map<String, BimObjectDefinition> = emptyMap()
) {
    internal val objectDefinitionStore: Map<String, BimObjectDefinition> = immutableMap(objectDefinitions)
    internal val elementStore: Map<BimBuildingId, BimBuildingElement> = immutableMap(elements)
    internal val slabTypeStore: Map<BimSlabTypeId, BimSlabType> = immutableMap(slabTypes)
    internal val slabStore: Map<BimSlabId, BimSlab> = immutableMap(slabs)
    internal val sectionTypeStore: Map<BimSectionTypeId, BimSectionType> = immutableMap(sectionTypes)
    internal val partTypeStore: Map<BimPartTypeId, BimPartType> = immutableMap(partTypes)
    internal val materialStore: Map<BimMaterialId, BimMaterial> = immutableMap(materials)
    internal val openingStyleStore: Map<BimOpeningStyleId, BimOpeningStyle> = immutableMap(openingStyles)
    internal val wallTypeStore: Map<BimWallTypeId, BimWallType> = immutableMap(wallTypes)
    internal val levelStore: Map<BimLevelId, BimLevel> = immutableMap(levels)
    internal val nodeStore: Map<BimNodeId, BimNode> = immutableMap(nodes)
    internal val wallStore: Map<BimWallId, BimWall> = immutableMap(walls)
    internal val openingStore: Map<BimOpeningId, BimOpening> = immutableMap(openings)
    internal val spaceStore: Map<BimSpaceId, BimSpace> = immutableMap(
        spaces.mapValues { (_, value) ->
            value.copy(
                boundaryNodeIds = immutableList(value.boundaryNodeIds),
                boundaryWallIds = immutableList(value.boundaryWallIds)
            )
        }
    )
    internal val documentationStore: Map<BimDocumentationId, BimDocumentationItem> = immutableMap(documentation)
    internal val draftingStore: Map<BimDraftingId, BimDraftingItem> = immutableMap(
        drafting.mapValues { (_, value) ->
            if (value is BimDraftingPolyline) value.copy(points = immutableList(value.points)) else value
        }
    )
    internal val parameterProvenanceStore: Map<Pair<String, String>, BimParameterProvenance> =
        immutableMap(parameterProvenance)

    /**
     * El mismo contenido como documento distinto. Se usa al importar una copia, para que
     * no comparta identidad (ni preferencias de dibujo) con el proyecto del que salió.
     */
    fun withNewIdentity(newId: BimDocumentId = BimDocumentId.generate()): BimDocument = BimDocument(
        newId, name, revision, levelStore, nodeStore, wallStore, openingStore, spaceStore,
        documentationStore, draftingStore, parameterProvenanceStore, wallTypeStore, materialStore,
        openingStyleStore, slabStore, slabTypeStore, elementStore, sectionTypeStore, partTypeStore, site, objectDefinitionStore
    )

    init {
        if (name.isBlank()) throw BimModelException("El nombre del documento no puede estar vacío.")
        if (revision < 0L) throw BimModelException("La revisión no puede ser negativa.")
        val diagnostics = BimDocumentValidator.validate(this)
        val errors = diagnostics.filter { it.severity == BimDiagnosticSeverity.ERROR }
        if (errors.isNotEmpty()) throw BimModelException(errors.joinToString("; ") { it.code + ": " + it.message })
    }

    /** Devuelve niveles en orden estable por ID. */
    fun levels(): List<BimLevel> = immutableList(levelStore.values.sortedBy { it.id.value })
    /** Devuelve nodos topológicos en orden estable por ID. */
    fun nodes(): List<BimNode> = immutableList(nodeStore.values.sortedBy { it.id.value })
    /** Devuelve segmentos muro en orden estable por ID. */
    fun walls(): List<BimWall> = immutableList(wallStore.values.sortedBy { it.id.value })
    /** Devuelve los materiales en orden estable por ID. */
    fun materials(): List<BimMaterial> = immutableList(materialStore.values.sortedBy { it.id.value })
    /** Busca un material por su identidad. */
    fun material(id: BimMaterialId): BimMaterial? = materialStore[id]
    /** Devuelve los tipos de muro en orden estable por ID. */
    fun wallTypes(): List<BimWallType> = immutableList(wallTypeStore.values.sortedBy { it.id.value })
    /** Busca un tipo de muro por su identidad. */
    fun wallType(id: BimWallTypeId): BimWallType? = wallTypeStore[id]

    /** Tipos de puerta y ventana en orden estable por ID. */
    fun openingStyles(): List<BimOpeningStyle> = immutableList(openingStyleStore.values.sortedBy { it.id.value })

    /** Busca un tipo de puerta o ventana. */
    fun openingStyle(id: BimOpeningStyleId): BimOpeningStyle? = openingStyleStore[id]
    /** Devuelve huecos en orden estable por ID. */
    fun openings(): List<BimOpening> = immutableList(openingStore.values.sortedBy { it.id.value })
    /** Pilares, cubiertas, escaleras y huecos en orden estable por ID. */
    fun elements(): List<BimBuildingElement> = immutableList(elementStore.values.sortedBy { it.id.value })
    /** Busca uno de esos elementos. */
    fun element(id: BimBuildingId): BimBuildingElement? = elementStore[id]
    /** Tipos de forjado en orden estable por ID. */
    fun slabTypes(): List<BimSlabType> = immutableList(slabTypeStore.values.sortedBy { it.id.value })
    /** Busca un tipo de forjado. */
    fun slabType(id: BimSlabTypeId): BimSlabType? = slabTypeStore[id]
    /** Devuelve los tipos de pilar y viga en orden estable por ID. */
    fun objectDefinitions(): List<BimObjectDefinition> =
        immutableList(objectDefinitionStore.values.sortedBy { it.id })

    fun objectDefinition(id: String): BimObjectDefinition? = objectDefinitionStore[id]

    fun sectionTypes(): List<BimSectionType> = immutableList(sectionTypeStore.values.sortedBy { it.id.value })
    /** Tipo de sección con [id], si existe. */
    fun sectionType(id: BimSectionTypeId): BimSectionType? = sectionTypeStore[id]
    /** Devuelve los tipos de escalera, barandilla y puerta en orden estable por ID. */
    fun partTypes(): List<BimPartType> = immutableList(partTypeStore.values.sortedBy { it.id.value })
    /** Tipo con [id], si existe. */
    fun partType(id: BimPartTypeId): BimPartType? = partTypeStore[id]
    /** Forjados en orden estable por ID. */
    fun slabs(): List<BimSlab> = immutableList(slabStore.values.sortedBy { it.id.value })
    /** Busca un forjado por su identidad. */
    fun slab(id: BimSlabId): BimSlab? = slabStore[id]
    /** Devuelve espacios en orden estable por ID. */
    fun spaces(): List<BimSpace> = immutableList(spaceStore.values.sortedBy { it.id.value })
    /** Devuelve anotaciones documentales en orden estable por ID. */
    fun documentation(): List<BimDocumentationItem> = immutableList(documentationStore.values.sortedBy { it.id.value })
    /** Devuelve primitivas gráficas en orden estable por ID. */
    fun draftingItems(): List<BimDraftingItem> = immutableList(draftingStore.values.sortedBy { it.id.value })
    /** Devuelve procedencia numérica tipada en orden estable por elemento y parámetro. */
    fun parameterProvenance(): List<BimParameterProvenance> =
        immutableList(parameterProvenanceStore.values.sortedWith(
            compareBy<BimParameterProvenance>({ it.elementId }, { it.parameterId })
        ))

    /** Busca un nivel por su identidad. */
    fun level(id: BimLevelId): BimLevel? = levelStore[id]
    /** Busca un nodo topológico por su identidad. */
    fun node(id: BimNodeId): BimNode? = nodeStore[id]
    /** Busca un muro por su identidad. */
    fun wall(id: BimWallId): BimWall? = wallStore[id]
    /** Busca un hueco por su identidad. */
    fun opening(id: BimOpeningId): BimOpening? = openingStore[id]
    /** Busca un espacio por su identidad. */
    fun space(id: BimSpaceId): BimSpace? = spaceStore[id]

    /** Devuelve la longitud derivada del eje topológico del muro en milímetros. */
    fun wallLengthMm(id: BimWallId): Double {
        val wall = wallStore[id] ?: throw BimModelException("No existe el muro " + id.value + ".")
        val start = nodeStore[wall.startNodeId] ?: throw BimModelException("Falta el nodo inicial del muro.")
        val end = nodeStore[wall.endNodeId] ?: throw BimModelException("Falta el nodo final del muro.")
        return start.position.distanceTo(end.position)
    }

    /** Devuelve la cota absoluta de base del muro derivada de su nivel y desfase. */
    fun wallBaseZMm(id: BimWallId): Double {
        val wall = wallStore[id] ?: throw BimModelException("No existe el muro " + id.value + ".")
        val level = levelStore[wall.levelId] ?: throw BimModelException("Falta el nivel del muro.")
        return level.elevationMm + wall.baseOffsetMm
    }

    /** Deriva el rectángulo de huella de un muro aislado sin persistir geometría duplicada. */
    fun wallFootprint(id: BimWallId): List<BimPoint2> {
        val wall = wallStore[id] ?: throw BimModelException("No existe el muro " + id.value + ".")
        val start = nodeStore[wall.startNodeId]?.position ?: throw BimModelException("Falta el nodo inicial.")
        val end = nodeStore[wall.endNodeId]?.position ?: throw BimModelException("Falta el nodo final.")
        val length = start.distanceTo(end)
        if (!length.isFinite() || length <= 0.0) throw BimModelException("El eje del muro no es válido.")
        val nx = -(end.yMm - start.yMm) / length * wall.thicknessMm / 2.0
        val ny = (end.xMm - start.xMm) / length * wall.thicknessMm / 2.0
        return immutableList(
            listOf(
                BimPoint2(start.xMm + nx, start.yMm + ny),
                BimPoint2(end.xMm + nx, end.yMm + ny),
                BimPoint2(end.xMm - nx, end.yMm - ny),
                BimPoint2(start.xMm - nx, start.yMm - ny)
            )
        )
    }

    /** Copia con otro emplazamiento y la misma revisión, para calcular antes de guardar. */
    fun withSite(value: BimSite): BimDocument = evolve(revision = revision, site = value)

    /** Construye un snapshot nuevo con revisión explícita; solo lo usa el motor de comandos. */
    internal fun evolve(
        revision: Long = nextRevision(),
        levels: Map<BimLevelId, BimLevel> = levelStore,
        nodes: Map<BimNodeId, BimNode> = nodeStore,
        walls: Map<BimWallId, BimWall> = wallStore,
        openings: Map<BimOpeningId, BimOpening> = openingStore,
        spaces: Map<BimSpaceId, BimSpace> = spaceStore,
        documentation: Map<BimDocumentationId, BimDocumentationItem> = documentationStore,
        drafting: Map<BimDraftingId, BimDraftingItem> = draftingStore,
        parameterProvenance: Map<Pair<String, String>, BimParameterProvenance> = parameterProvenanceStore,
        wallTypes: Map<BimWallTypeId, BimWallType> = wallTypeStore,
        materials: Map<BimMaterialId, BimMaterial> = materialStore,
        openingStyles: Map<BimOpeningStyleId, BimOpeningStyle> = openingStyleStore,
        slabs: Map<BimSlabId, BimSlab> = slabStore,
        slabTypes: Map<BimSlabTypeId, BimSlabType> = slabTypeStore,
        elements: Map<BimBuildingId, BimBuildingElement> = elementStore,
        sectionTypes: Map<BimSectionTypeId, BimSectionType> = sectionTypeStore,
        partTypes: Map<BimPartTypeId, BimPartType> = partTypeStore,
        site: BimSite = this.site,
        objectDefinitions: Map<String, BimObjectDefinition> = objectDefinitionStore
    ): BimDocument = BimDocument(
        id, name, revision, levels, nodes, walls, openings, spaces, documentation, drafting, parameterProvenance,
        wallTypes, materials, openingStyles, slabs, slabTypes, elements, sectionTypes, partTypes, site,
        objectDefinitions
    )

    internal fun nextRevision(): Long {
        if (revision == Long.MAX_VALUE) throw BimModelException("Se agotó el contador de revisiones.")
        return revision + 1L
    }

    companion object {
        /** Documento nuevo con un nivel de referencia de elevación 0 y altura no declarada. */
        fun empty(name: String = "Proyecto BIM", id: BimDocumentId = BimDocumentId.generate()): BimDocument {
            val level = BimLevel(BimLevelId("level-0"), "Nivel 0", 0.0, null)
            return BimDocument(id, name, 0L, mapOf(level.id to level), emptyMap(), emptyMap(),
                emptyMap(), emptyMap(), emptyMap(), emptyMap())
        }

        /** Restaura un documento ya decodificado; la validación completa se ejecuta en el constructor. */
        internal fun restore(
            id: BimDocumentId,
            name: String,
            revision: Long,
            levels: List<BimLevel>,
            nodes: List<BimNode>,
            walls: List<BimWall>,
            openings: List<BimOpening>,
            spaces: List<BimSpace>,
            documentation: List<BimDocumentationItem>,
            drafting: List<BimDraftingItem>,
            parameterProvenance: List<BimParameterProvenance> = emptyList(),
            wallTypes: List<BimWallType> = emptyList(),
            materials: List<BimMaterial> = emptyList(),
            openingStyles: List<BimOpeningStyle> = emptyList(),
            slabs: List<BimSlab> = emptyList(),
            slabTypes: List<BimSlabType> = emptyList(),
            elements: List<BimBuildingElement> = emptyList(),
            sectionTypes: List<BimSectionType> = emptyList(),
            partTypes: List<BimPartType> = emptyList(),
            site: BimSite = BimSite(),
            objectDefinitions: List<BimObjectDefinition> = emptyList()
        ): BimDocument {
            val provenance = LinkedHashMap<Pair<String, String>, BimParameterProvenance>()
            for (item in parameterProvenance) {
                val key = item.elementId to item.parameterId
                if (provenance.put(key, item) != null) {
                    throw BimModelException("Procedencia numérica duplicada: " + item.elementId + "/" + item.parameterId)
                }
            }
            return BimDocument(
                id, name, revision,
                uniqueMap(levels, { it.id }, "nivel"),
                uniqueMap(nodes, { it.id }, "nodo"),
                uniqueMap(walls, { it.id }, "muro"),
                uniqueMap(openings, { it.id }, "hueco"),
                uniqueMap(spaces, { it.id }, "espacio"),
                uniqueMap(documentation, { it.id }, "anotación"),
                uniqueMap(drafting, { it.id }, "primitiva gráfica"),
                provenance,
                uniqueMap(wallTypes, { it.id }, "tipo de muro"),
                uniqueMap(materials, { it.id }, "material"),
                uniqueMap(openingStyles, { it.id }, "tipo de hueco"),
                uniqueMap(slabs, { it.id }, "forjado"),
                uniqueMap(slabTypes, { it.id }, "tipo de forjado"),
                uniqueMap(elements, { it.id }, "elemento"),
                uniqueMap(sectionTypes, { it.id }, "tipo de sección"),
                uniqueMap(partTypes, { it.id }, "tipo de elemento"),
                site,
                uniqueMap(objectDefinitions, { it.id }, "objeto de la biblioteca")
            )
        }

        private fun <K, V> uniqueMap(values: List<V>, key: (V) -> K, label: String): Map<K, V> {
            val result = LinkedHashMap<K, V>()
            for (value in values) {
                val id = key(value)
                if (result.put(id, value) != null) throw BimModelException("Identificador duplicado en " + label + ": " + id)
            }
            return result
        }
    }
}

/** Validador estructural y semántico del documento; no corrige ni normaliza datos. */
object BimDocumentValidator {
    /**
     * Valor decimal de un parámetro fuente finito: el literal de origen cuando
     * existe y representa ese Double (contrato BIM-3 §5 y §7.2); si no, la forma
     * decimal canónica del Double almacenado.
     */
    private fun decimalOf(document: BimDocument, id: String, parameter: String, value: Double): BigDecimal =
        document.parameterProvenanceStore[id to parameter]?.sourceDecimal
            ?.let(::BigDecimal)?.takeIf { it.toDouble() == value }
            ?: BigDecimal.valueOf(value)

    /** Extremo longitudinal decimal del hueco, medido desde el nodo inicial. */
    private fun endOf(document: BimDocument, opening: BimOpening): BigDecimal =
        decimalOf(document, opening.id.value, BimNumericParameterIds.OPENING_OFFSET, opening.offsetFromStartMm) +
            decimalOf(document, opening.id.value, BimNumericParameterIds.OPENING_WIDTH, opening.widthMm)

    /** Intervalo vertical decimal relativo a la base del muro, o null si no puede demostrarse. */
    private fun verticalOf(document: BimDocument, opening: BimOpening): Pair<BigDecimal, BigDecimal>? {
        val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: return null
        if (!sill.isFinite() || !opening.heightMm.isFinite()) return null
        val bottom = decimalOf(document, opening.id.value, BimNumericParameterIds.OPENING_SILL, sill)
        return bottom to bottom +
            decimalOf(document, opening.id.value, BimNumericParameterIds.OPENING_HEIGHT, opening.heightMm)
    }

    /** Valida referencias, dominios y relaciones sin reparar ni normalizar el documento. */
    fun validate(document: BimDocument): List<BimDiagnostic> {
        val out = ArrayList<BimDiagnostic>()
        fun error(code: String, message: String, vararg ids: String) {
            out += BimDiagnostic(code, BimDiagnosticSeverity.ERROR, message, ids.toList())
        }
        fun warning(code: String, message: String, vararg ids: String) {
            out += BimDiagnostic(code, BimDiagnosticSeverity.WARNING, message, ids.toList())
        }

        val levels = document.levelStore
        val nodes = document.nodeStore
        val walls = document.wallStore
        val openings = document.openingStore

        val numericSources = BimNumericParameterIds.sourceValues(document)
        for ((key, provenance) in document.parameterProvenanceStore.entries.sortedWith(
            compareBy<Map.Entry<Pair<String, String>, BimParameterProvenance>>(
                { it.key.first }, { it.key.second }
            )
        )) {
            val sourceValue = numericSources[key]
            if (sourceValue == null) {
                error("PARAMETER_PROVENANCE_TARGET_MISSING",
                    "La procedencia numérica no referencia un parámetro fuente existente.",
                    provenance.elementId, provenance.parameterId)
                continue
            }
            if (key.first != provenance.elementId || key.second != provenance.parameterId) {
                error("PARAMETER_PROVENANCE_KEY_MISMATCH",
                    "La clave de procedencia no coincide con su identidad.",
                    provenance.elementId, provenance.parameterId)
            }
            val sourceDecimal = provenance.sourceDecimal
            if (sourceDecimal != null) {
                val parsed = try { java.math.BigDecimal(sourceDecimal).toDouble() } catch (_: Exception) { Double.NaN }
                if (!parsed.isFinite() || parsed != sourceValue) {
                    error("PARAMETER_PROVENANCE_VALUE_MISMATCH",
                        "El decimal de origen no representa el valor fuente BIM vigente.",
                        provenance.elementId, provenance.parameterId)
                }
            }
        }

        for (level in levels.values.sortedBy { it.id.value }) {
            if (level.elevationMm !in BimDomainLimits.MIN_Z_MM..BimDomainLimits.MAX_Z_MM) {
                error("LEVEL_ELEVATION_OUT_OF_RANGE", "La elevación del nivel excede el dominio Z.", level.id.value)
            }
            if (level.heightMm != null && level.elevationMm + level.heightMm > BimDomainLimits.MAX_Z_MM) {
                error("LEVEL_TOP_OUT_OF_RANGE", "La coronación del nivel excede el dominio Z.", level.id.value)
            }
        }

        BimSiteRules.problems(document.site).forEach { error("SITE_INVALID", it, "site") }
        for (node in nodes.values.sortedBy { it.id.value }) {
            if (node.levelId !in levels) error("NODE_LEVEL_MISSING", "El nodo referencia un nivel inexistente.", node.id.value)
            val p = node.position
            if (p.xMm !in BimDomainLimits.MIN_XY_MM..BimDomainLimits.MAX_XY_MM ||
                p.yMm !in BimDomainLimits.MIN_XY_MM..BimDomainLimits.MAX_XY_MM
            ) error("NODE_OUT_OF_RANGE", "El nodo excede el dominio local X/Y.", node.id.value)
        }

        for (material in document.materialStore.values.sortedBy { it.id.value }) {
            if (material.name.isBlank()) error("MATERIAL_NAME_EMPTY", "El material necesita un nombre.", material.id.value)
            if (!material.color.matches(Regex("#[0-9A-F]{6}"))) {
                error("MATERIAL_COLOR_INVALID", "El color del material no es válido.", material.id.value)
            }
            if (material.properties.values.any { !it.value.isFinite() || it.value <= 0.0 }) {
                error("MATERIAL_PROPERTY_INVALID", "Las propiedades deben ser mayores que cero.", material.id.value)
            }
        }
        val typeNames = HashSet<String>()
        for (type in document.wallTypeStore.values.sortedBy { it.id.value }) {
            if (type.name.isBlank()) error("WALL_TYPE_NAME_EMPTY", "El tipo de muro necesita un nombre.", type.id.value)
            else if (!typeNames.add(type.name.trim().lowercase())) {
                error("WALL_TYPE_NAME_DUPLICATED", "Ya existe un tipo de muro con ese nombre.", type.id.value)
            }
            if (!type.thicknessMm.isFinite() || type.thicknessMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                error("WALL_TYPE_THICKNESS_INVALID", "El grosor del tipo debe ser de al menos 1 mm.", type.id.value)
            }
            if (type.acousticRaDba?.let { !it.isFinite() || it <= 0.0 } == true) {
                error("WALL_TYPE_ACOUSTIC_INVALID", "El aislamiento acústico debe ser mayor que cero.", type.id.value)
            }
            if (type.layers.isNotEmpty()) {
                if (type.layers.any { !it.thicknessMm.isFinite() || it.thicknessMm <= 0.0 }) {
                    error("WALL_LAYER_THICKNESS_INVALID", "Cada capa necesita un grosor mayor que cero.", type.id.value)
                } else if (layersThicknessMm(type.layers) != type.thicknessMm) {
                    error("WALL_TYPE_LAYERS_MISMATCH", "El grosor del tipo es la suma de sus capas.", type.id.value)
                }
                if (type.layers.any { it.materialId !in document.materialStore }) {
                    error("MATERIAL_MISSING", "El material está en uso o no existe.", type.id.value)
                }
            }
        }

        for (wall in walls.values.sortedBy { it.id.value }) {
            wall.typeId?.let { typeId ->
                val type = document.wallTypeStore[typeId]
                if (type == null) error("WALL_TYPE_MISSING", "El tipo de muro está en uso o no existe.", wall.id.value)
                else if (type.thicknessMm != wall.thicknessMm) {
                    error("WALL_TYPE_THICKNESS_MISMATCH", "El grosor del muro lo fija su tipo.", wall.id.value)
                }
            }
            val start = nodes[wall.startNodeId]
            val end = nodes[wall.endNodeId]
            val level = levels[wall.levelId]
            if (level == null) error("WALL_LEVEL_MISSING", "El muro referencia un nivel inexistente.", wall.id.value)
            if (start == null) error("WALL_START_NODE_MISSING", "Falta el nodo inicial del muro.", wall.id.value)
            if (end == null) error("WALL_END_NODE_MISSING", "Falta el nodo final del muro.", wall.id.value)
            if (start != null && end != null) {
                if (start.levelId != wall.levelId || end.levelId != wall.levelId) {
                    error("WALL_NODE_LEVEL_MISMATCH", "Los nodos del muro deben pertenecer a su nivel.", wall.id.value)
                }
                val length = start.position.distanceTo(end.position)
                if (!length.isFinite() || length < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                    error("WALL_AXIS_INVALID", "El eje del muro debe medir al menos 1 mm.", wall.id.value)
                }
                if (absSpanExceeds(start.position.xMm, end.position.xMm, BimDomainLimits.MAX_SPAN_XY_MM) ||
                    absSpanExceeds(start.position.yMm, end.position.yMm, BimDomainLimits.MAX_SPAN_XY_MM)
                ) error("WALL_SPAN_OUT_OF_RANGE", "La extensión del muro excede el dominio horizontal.", wall.id.value)
            }
            if (!wall.baseOffsetMm.isFinite()) error("WALL_BASE_OFFSET_NON_FINITE", "El desfase de base debe ser finito.", wall.id.value)
            if (!wall.thicknessMm.isFinite() || wall.thicknessMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                error("WALL_THICKNESS_INVALID", "El espesor del muro debe ser de al menos 1 mm.", wall.id.value)
            }
            if (!wall.heightMm.isFinite() || wall.heightMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                error("WALL_HEIGHT_INVALID", "La altura del muro debe ser de al menos 1 mm.", wall.id.value)
            }
            if (level != null) {
                val zBase = level.elevationMm + wall.baseOffsetMm
                val zTop = zBase + wall.heightMm
                if (!zBase.isFinite() || !zTop.isFinite() ||
                    zBase < BimDomainLimits.MIN_Z_MM || zTop > BimDomainLimits.MAX_Z_MM
                ) error("WALL_Z_OUT_OF_RANGE", "La extensión vertical del muro excede el dominio Z.", wall.id.value)
                wall.topLink?.let { link ->
                    val top = levels[link.levelId]
                    if (top == null) error("WALL_TOP_LEVEL_MISSING", "El nivel de remate no existe.", wall.id.value)
                    else if (kotlin.math.abs(top.elevationMm + link.offsetMm - zTop) > 0.01) {
                        error("WALL_TOP_MISMATCH", "La altura no coincide con el nivel de remate.", wall.id.value)
                    }
                }
            }
        }

        val wallAxes = walls.values.mapNotNull { wall ->
            val start = nodes[wall.startNodeId]
            val end = nodes[wall.endNodeId]
            val level = levels[wall.levelId]
            if (start == null || end == null || level == null ||
                !wall.baseOffsetMm.isFinite() || !wall.heightMm.isFinite()
            ) null else {
                val zBase = level.elevationMm + wall.baseOffsetMm
                val zTop = zBase + wall.heightMm
                val axisLength = start.position.distanceTo(end.position)
                if (!zBase.isFinite() || !zTop.isFinite() || !axisLength.isFinite() ||
                    axisLength < BimDomainLimits.MIN_LINEAR_FEATURE_MM || start.id == end.id
                ) null else BimJtsWallAxis(
                    wall.id, wall.levelId, start.id, end.id,
                    start.position, end.position, zBase, zTop
                )
            }
        }.sortedBy { it.wallId.value }
        for (intersection in BimPlanarOverlayAdapter.findUnsharedIntersections(wallAxes)) {
            error(
                "WALL_INTERSECTION_NOT_SHARED",
                "Los ejes de muros con solape vertical deben dividirse en el encuentro y compartir el mismo nodo.",
                intersection.firstWallId.value, intersection.secondWallId.value
            )
        }
        for (i in wallAxes.indices) {
            val first = wallAxes[i]
            for (j in i + 1 until wallAxes.size) {
                val second = wallAxes[j]
                val sameAxis = (first.startNodeId == second.startNodeId && first.endNodeId == second.endNodeId) ||
                    (first.startNodeId == second.endNodeId && first.endNodeId == second.startNodeId)
                val verticalOverlap = first.zBaseMm < second.zTopMm && second.zBaseMm < first.zTopMm
                if (sameAxis && verticalOverlap) {
                    error(
                        "WALL_AXIS_DUPLICATED",
                        "Dos entidades muro duplican el mismo eje topológico con solape vertical; las estancias deben referenciar un único wallId compartido.",
                        first.wallId.value, second.wallId.value
                    )
                }
            }
        }

        val styleNames = HashSet<String>()
        for (style in document.openingStyleStore.values.sortedBy { it.id.value }) {
            val id = style.id.value
            if (style.name.isBlank() || !styleNames.add(style.name.trim().lowercase())) {
                error("OPENING_STYLE_NAME_INVALID", "El tipo necesita un nombre propio.", id)
            }
            val sizes = listOfNotNull(
                style.widthMm, style.heightMm, style.frameWidthMm, style.frameDepthMm,
                style.leafThicknessMm, style.sashWidthMm, style.glassThicknessMm
            )
            if (style.category == BimOpeningType.PASSAGE || style.leaves !in 1..2 ||
                sizes.any { !it.isFinite() || it < 1.0 } ||
                !style.sillMm.isFinite() || style.sillMm < 0.0 ||
                !style.setbackMm.isFinite() || style.setbackMm < 0.0
            ) error("OPENING_STYLE_INVALID", "Las medidas del tipo no son válidas.", id)
            else if (style.category == BimOpeningType.WINDOW &&
                2 * (style.frameWidthMm + style.leaves * style.sashWidthMm) >= style.widthMm
            ) error("OPENING_STYLE_FRAME_TOO_WIDE", "Marcos y hojas no caben en el ancho de la ventana.", id)
        }
        for (style in document.openingStyleStore.values.sortedBy { it.id.value }) {
            if (listOfNotNull(style.declaredUValue, style.acousticRaDba).any { !it.isFinite() || it <= 0.0 }) {
                error("OPENING_STYLE_INVALID", "La U y el aislamiento declarados deben ser positivos.", style.id.value)
            }
            val shutter = style.shutter ?: continue
            val leaf = shutter.leafWidthMm
            if (shutter.leaves !in 1..2 || (leaf != null && (!leaf.isFinite() || leaf < 100.0 || leaf > 5000.0))) {
                error("OPENING_SHUTTER_INVALID", "La contraventana lleva 1 o 2 hojas de 100 a 5000 mm.", style.id.value)
            }
        }
        for (opening in openings.values) {
            val styleId = opening.styleId ?: continue
            val style = document.openingStyleStore[styleId]
            if (style == null) {
                error("OPENING_STYLE_MISSING", "El hueco usa un tipo que no existe.", opening.id.value)
            } else if (style.category != opening.type ||
                kotlin.math.abs(opening.widthMm - style.holeWidthMm) > 1e-6 ||
                kotlin.math.abs(opening.heightMm - style.holeHeightMm) > 1e-6
            ) error("OPENING_STYLE_MISMATCH", "El hueco no coincide con las medidas de su tipo.", opening.id.value)
        }

        for (opening in openings.values.sortedBy { it.id.value }) {
            val wall = walls[opening.hostWallId]
            if (wall == null) {
                error("OPENING_HOST_MISSING", "El hueco referencia un muro anfitrión inexistente.", opening.id.value)
                continue
            }
            val width = opening.widthMm
            val offset = opening.offsetFromStartMm
            val height = opening.heightMm
            if (!offset.isFinite() || offset < 0.0) error("OPENING_OFFSET_INVALID", "El desplazamiento del hueco no es válido.", opening.id.value)
            if (!width.isFinite() || width < BimDomainLimits.MIN_LINEAR_FEATURE_MM) error("OPENING_WIDTH_INVALID", "La anchura del hueco debe ser de al menos 1 mm.", opening.id.value)
            if (!height.isFinite() || height < BimDomainLimits.MIN_LINEAR_FEATURE_MM) error("OPENING_HEIGHT_INVALID", "La altura del hueco debe ser de al menos 1 mm.", opening.id.value)
            val wallLength = if (nodes[wall.startNodeId] != null && nodes[wall.endNodeId] != null) {
                nodes.getValue(wall.startNodeId).position.distanceTo(nodes.getValue(wall.endNodeId).position)
            } else Double.NaN
            // Contrato BIM-3 §5: el encaje se compara sobre los decimales almacenados;
            // en Double, 1024.4 + 48.9 supera a 1073.3.
            // La longitud Double de un tramo puede quedar por debajo de la decimal
            // exacta: se rechaza solo si ambas comparaciones lo sitúan fuera.
            if (offset.isFinite() && width.isFinite() && wallLength.isFinite() &&
                endOf(document, opening).let { end ->
                    end > BigDecimal.valueOf(wallLength) && end * end > BimExactGeometry.lengthSquared(
                        nodes.getValue(wall.startNodeId).position, nodes.getValue(wall.endNodeId).position
                    )
                }
            ) {
                error("OPENING_OUTSIDE_HOST", "El hueco excede el eje de su muro anfitrión.", opening.id.value, wall.id.value)
            }
            when (val sill = opening.sillHeightMm) {
                BimSillHeight.Unset -> {
                    if (opening.type == BimOpeningType.WINDOW) {
                        warning("OPENING_SILL_UNSET", "La ventana no tiene alféizar definido y no puede derivarse verticalmente.", opening.id.value)
                    } else {
                        error("OPENING_SILL_REQUIRED_ZERO", "Puertas y pasos requieren alféizar explícito en 0 mm.", opening.id.value)
                    }
                }
                is BimSillHeight.Defined -> {
                    if (!sill.valueMm.isFinite() || sill.valueMm < 0.0) {
                        error("OPENING_SILL_INVALID", "El alféizar debe ser finito y no negativo.", opening.id.value)
                    } else if (!height.isFinite() || (wall.heightMm.isFinite() &&
                            verticalOf(document, opening)!!.second > decimalOf(
                                document, wall.id.value, BimNumericParameterIds.WALL_HEIGHT, wall.heightMm
                            ))
                    ) {
                        error("OPENING_TOP_OUTSIDE_HOST", "La coronación del hueco excede la altura local del muro.", opening.id.value, wall.id.value)
                    }
                    if (opening.type == BimOpeningType.PASSAGE && sill.valueMm != 0.0) {
                        error("OPENING_SILL_TYPE_MISMATCH", "Los pasos deben usar alféizar definido en 0 mm.", opening.id.value)
                    }
                }
            }
        }

        val openingHosts = openings.values.map { it.hostWallId }.distinct().sortedBy { it.value }
        for (hostWallId in openingHosts) {
            val hostOpenings = openings.values.filter { it.hostWallId == hostWallId }
            val ordered = hostOpenings
                .filter { it.offsetFromStartMm.isFinite() && it.widthMm.isFinite() && it.widthMm > 0.0 }
                .sortedWith(compareBy<BimOpening>({ it.offsetFromStartMm }, { it.id.value }))
            // Contrato BIM-3 §5: rectángulos locales offset×alféizar. Solo el área
            // positiva es solape. Sin alféizar no puede demostrarse la separación:
            // el dato heredado se conserva con aviso y el procesador de comandos
            // impide crear o modificar ese conflicto.
            for (index in ordered.indices) {
                val first = ordered[index]
                val end = endOf(document, first)
                for (next in index + 1 until ordered.size) {
                    val second = ordered[next]
                    val start = decimalOf(
                        document, second.id.value, BimNumericParameterIds.OPENING_OFFSET, second.offsetFromStartMm
                    )
                    if (end <= start) break
                    if (first.sillHeightMm == BimSillHeight.Unset || second.sillHeightMm == BimSillHeight.Unset) {
                        warning("OPENING_UNSET_CONFLICT", "Sin alféizar no puede demostrarse que los huecos no se solapen.", first.id.value, second.id.value, hostWallId.value)
                        continue
                    }
                    val a = verticalOf(document, first)
                    val b = verticalOf(document, second)
                    if (a != null && b != null && (a.second <= b.first || b.second <= a.first)) continue
                    error("OPENINGS_OVERLAP", "Dos huecos se solapan sobre el mismo muro anfitrión.", first.id.value, second.id.value, hostWallId.value)
                }
            }
        }

        for (definition in document.objectDefinitionStore.values.sortedBy { it.id }) {
            BimObjects.problem(definition)?.let { error("OBJECT_DEFINITION_INVALID", it, definition.id) }
        }
        for (placed in document.elementStore.values.filterIsInstance<BimObject>()) {
            if (document.objectDefinitionStore[placed.definition.id] != placed.definition) {
                error("OBJECT_DEFINITION_MISSING", "El objeto no coincide con su definición.", placed.id.value)
            }
        }
        for (type in document.sectionTypeStore.values.sortedBy { it.id.value }) {
            val id = type.id.value
            if (type.name.isBlank()) error("SECTION_TYPE_NAME_EMPTY", "El tipo necesita un nombre.", id)
            if (document.sectionTypeStore.values.count {
                    it.kind == type.kind && it.name.trim().equals(type.name.trim(), true)
                } > 1
            ) error("SECTION_TYPE_NAME_DUPLICATED", "Ya existe un tipo con ese nombre.", id)
            if (!listOf(type.widthMm, type.depthMm).all { it.isFinite() && it >= 1.0 } ||
                type.circular && (type.kind == BimSectionKind.BEAM || type.widthMm != type.depthMm)
            ) error("SECTION_TYPE_INVALID", "La sección del tipo no es válida.", id)
            if (type.materialId !in document.materialStore) {
                error("MATERIAL_MISSING", "El material está en uso o no existe.", id)
            }
        }
        for (element in document.elementStore.values.sortedBy { it.id.value }) {
            val typeId = when (element) {
                is BimColumn -> element.typeId
                is BimBeam -> element.typeId
                else -> null
            } ?: continue
            val type = document.sectionTypeStore[typeId]
            val matches = when (element) {
                is BimColumn -> type?.kind == BimSectionKind.COLUMN && element.circular == type.circular &&
                    element.widthMm == type.widthMm && (type.circular || element.depthMm == type.depthMm) &&
                    element.materialId == type.materialId
                is BimBeam -> type?.kind == BimSectionKind.BEAM && element.widthMm == type.widthMm &&
                    element.depthMm == type.depthMm && element.materialId == type.materialId
                else -> true
            }
            if (type == null) error("SECTION_TYPE_MISSING", "El tipo está en uso o no existe.", element.id.value)
            else if (!matches) {
                error("SECTION_TYPE_MISMATCH", "La sección y el material los fija su tipo.", element.id.value)
            }
        }
        for (type in document.partTypeStore.values.sortedBy { it.id.value }) {
            val id = type.id.value
            if (type.name.isBlank()) error("PART_TYPE_NAME_EMPTY", "El tipo necesita un nombre.", id)
            if (document.partTypeStore.values.count {
                    it.kind == type.kind && it.name.trim().equals(type.name.trim(), true)
                } > 1
            ) error("PART_TYPE_NAME_DUPLICATED", "Ya existe un tipo con ese nombre.", id)
            fun positive(vararg values: Double) = values.all { it.isFinite() && it > 0.0 }
            val valid = when (type) {
                is BimStairType -> positive(type.widthMm, type.treadMm) && type.waistMm in 60.0..500.0 &&
                    type.headroomMm.isFinite() && type.headroomMm >= 1800.0
                is BimRailingType -> positive(type.heightMm, type.barMm, type.clearMm, type.railMm)
                is BimGateType -> positive(type.heightMm) && type.leaves in 1..2
                is BimCeilingType -> type.boardMm in 6.0..40.0
                is BimTilingType -> type.thicknessMm in 3.0..40.0
            }
            if (!valid) error("PART_TYPE_INVALID", "Las medidas del tipo no son válidas.", id)
        }
        for (element in document.elementStore.values.sortedBy { it.id.value }) {
            val typeId = element.partTypeId ?: continue
            val type = document.partTypeStore[typeId]
            if (type == null) error("PART_TYPE_MISSING", "El tipo está en uso o no existe.", element.id.value)
            else if (!BimPartTypeCommands.matches(element, type)) {
                error("PART_TYPE_MISMATCH", "Esas medidas las fija su tipo.", element.id.value)
            }
        }
        for (type in document.slabTypeStore.values.sortedBy { it.id.value }) {
            val id = type.id.value
            if (type.name.isBlank()) error("SLAB_TYPE_NAME_EMPTY", "El tipo de forjado necesita un nombre.", id)
            if (document.slabTypeStore.values.count { it.name.trim().equals(type.name.trim(), true) } > 1) {
                error("SLAB_TYPE_NAME_DUPLICATED", "Ya existe un tipo de forjado con ese nombre.", id)
            }
            if (type.layers.isEmpty() || type.layers.any { !it.thicknessMm.isFinite() || it.thicknessMm <= 0.0 }) {
                error("SLAB_TYPE_LAYERS_INVALID", "El forjado necesita capas con espesor.", id)
            }
            if (type.layers.any { it.materialId !in document.materialStore }) {
                error("MATERIAL_MISSING", "El material está en uso o no existe.", id)
            }
        }
        for (level in document.levelStore.values.sortedBy { it.id.value }) {
            val foundation = level.foundation ?: continue
            val referenced = foundation.pads.flatMap { it.columns } + foundation.ties.flatMap { listOf(it.from, it.to) }
            if (referenced.any { (document.elementStore[it] as? BimColumn)?.levelId != level.id }) {
                error("FOUNDATION_COLUMN_MISSING", "Una zapata o riostra usa un pilar que no está en la planta.", level.id.value)
            }
        }
        for (element in document.elementStore.values.sortedBy { it.id.value }) {
            val id = element.id.value
            fun positive(vararg values: Double) = values.all { it.isFinite() && it >= 1.0 }
            if (element.name.isBlank()) error("ELEMENT_NAME_EMPTY", "El elemento necesita un nombre.", id)
            if (element.levelId !in document.levelStore) {
                error("ELEMENT_LEVEL_MISSING", "La planta del elemento no existe.", id)
            }
            (element as? BimColumn)?.topLink?.let { link ->
                val base = document.levelStore[element.levelId]
                val top = document.levelStore[link.levelId]
                if (top == null) error("ELEMENT_TOP_LEVEL_MISSING", "El nivel de remate no existe.", id)
                else if (base != null &&
                    kotlin.math.abs(top.elevationMm + link.offsetMm - base.elevationMm - element.heightMm) > 0.01
                ) error("ELEMENT_TOP_MISMATCH", "La altura no coincide con el nivel de remate.", id)
            }
            (element as? BimStair)?.topLink?.let { link ->
                val base = document.levelStore[element.levelId]
                val top = document.levelStore[link.levelId]
                if (top == null) error("STAIR_TOP_LEVEL_MISSING", "El nivel de llegada no existe.", id)
                else if (base != null &&
                    kotlin.math.abs(top.elevationMm + link.offsetMm - base.elevationMm - element.riseMm) > 0.01
                ) error("STAIR_TOP_MISMATCH", "El desnivel no coincide con el nivel de llegada.", id)
            }
            val valid = when (element) {
                is BimColumn -> positive(element.widthMm, element.depthMm, element.heightMm) &&
                    element.rotationDeg.isFinite() && element.materialId in document.materialStore
                is BimRoof -> positive(element.thicknessMm) && element.slopePercent in 0.0..200.0 &&
                    element.overhangMm in 0.0..5000.0 && element.directionDeg.isFinite() &&
                    element.baseOffsetMm.isFinite()
                is BimStair -> positive(element.widthMm, element.riseMm, element.treadMm) &&
                    element.riserCount in 3..100 && element.directionDeg.isFinite() &&
                    (element.startLandingMm == 0.0 || element.startLandingMm in element.treadMm..3000.0)
                is BimSlabHole -> positive(element.widthMm, element.depthMm) && element.rotationDeg.isFinite()
                is BimBeam -> positive(element.widthMm, element.depthMm) &&
                    (element.startTopMm == null) == (element.endTopMm == null) &&
                    listOfNotNull(element.startTopMm, element.endTopMm).all { it.isFinite() } &&
                    element.offsetMm in -2000.0..2000.0 &&
                    element.location.distanceTo(element.end) >= 100.0 && element.materialId in document.materialStore
                is BimDrainage -> element.diameterMm in 20.0..500.0 && element.widthMm in 0.0..2000.0 &&
                    element.depthMm in 0.0..1000.0 && element.slopePercent in 0.0..20.0 && when (element.part) {
                        BimDrainPart.DRAIN -> element.widthMm >= element.diameterMm
                        BimDrainPart.GUTTER -> element.location.distanceTo(element.end) >= 100.0 &&
                            element.widthMm >= 50.0 && element.depthMm >= 20.0
                        BimDrainPart.CHANNEL -> element.location.distanceTo(element.end) >= 100.0 &&
                            element.widthMm >= 50.0 && element.depthMm >= 40.0
                        BimDrainPart.OVERFLOW -> element.location.distanceTo(element.end) >= 100.0
                        BimDrainPart.DOWNPIPE -> element.route.size in 2..20 &&
                            element.route.all { it.xMm.isFinite() && it.yMm.isFinite() && it.zMm.isFinite() }
                    }
                is BimRailing -> element.heightMm in 300.0..2000.0 && element.baseOffsetMm.isFinite() &&
                    element.bottomGapMm in 0.0..500.0 && element.barMm in 8.0..120.0 &&
                    element.clearMm in 20.0..2000.0 && element.railMm in 20.0..120.0 &&
                    element.wallGapMm in 0.0..200.0 && element.heightMm > element.bottomGapMm + 2 * element.railMm &&
                    if (element.stairId == null) element.location.distanceTo(element.end) >= 100.0
                    else (document.elementStore[element.stairId] as? BimStair)?.levelId == element.levelId
                is BimObject -> element.rotationDeg.isFinite() && element.elevationMm.isFinite() &&
                    element.elevationMm in -BimObjects.MAX_MM..BimObjects.MAX_MM &&
                    element.values.all { (name, value) ->
                        value.isFinite() && element.definition.parameters.any { it.name == name }
                    } && BimObjects.problem(
                        element.definition, element.widthMm, element.depthMm, element.heightMm, element.values
                    ) == null
                is BimCeiling -> (element.heightMm == null || element.heightMm in 1500.0..6000.0) &&
                    element.boardMm in 6.0..40.0 && element.trapdoors.size <= 10 &&
                    (element.outline.isEmpty() || element.outline.size >= 3) &&
                    (element.outline + element.trapdoors).all { it.xMm.isFinite() && it.yMm.isFinite() }
                is BimTiling -> element.heightMm in 300.0..4000.0 && element.thicknessMm in 3.0..40.0
                is BimGate -> element.heightMm in 500.0..4000.0 && element.baseOffsetMm.isFinite() &&
                    element.bottomGapMm in 0.0..500.0 && element.leaves in 1..2 &&
                    element.widthMm <= 8000.0 &&
                    element.leafWidths().all { it >= BimGate.MIN_LEAF_MM }
            }
            if (!valid) error("ELEMENT_INVALID", "Revisa las medidas y el material del elemento.", id)
            if (element is BimRoof) element.typeId?.let { typeId ->
                val type = document.slabTypeStore[typeId]
                if (type == null) error("SLAB_TYPE_MISSING", "El tipo está en uso o no existe.", id)
                else if (type.thicknessMm != element.thicknessMm) {
                    error("SLAB_TYPE_THICKNESS_MISMATCH", "El espesor de la cubierta lo fija su tipo.", id)
                }
            }
        }
        for (slab in document.slabStore.values) {
            val id = slab.id.value
            slab.typeId?.let { typeId ->
                val type = document.slabTypeStore[typeId]
                if (type == null) error("SLAB_TYPE_MISSING", "El tipo de forjado está en uso o no existe.", id)
                else if (type.layers.isNotEmpty() && type.thicknessMm != slab.thicknessMm) {
                    error("SLAB_TYPE_THICKNESS_MISMATCH", "El espesor del forjado lo fija su tipo.", id)
                }
            }
            if (slab.name.isBlank()) error("SLAB_NAME_EMPTY", "El forjado necesita un nombre.", id)
            if (slab.levelId !in levels) error("SLAB_LEVEL_MISSING", "El forjado referencia un nivel inexistente.", id)
            if (!slab.thicknessMm.isFinite() || slab.thicknessMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                error("SLAB_THICKNESS_INVALID", "El espesor del forjado debe ser de al menos 1 mm.", id)
            }
            if (!slab.topOffsetMm.isFinite() || !slab.location.xMm.isFinite() || !slab.location.yMm.isFinite()) {
                error("SLAB_GEOMETRY_INVALID", "La posición del forjado no es válida.", id)
            }
        }
        for (space in document.spaceStore.values.sortedBy { it.id.value }) {
            if (space.name.isBlank()) error("SPACE_NAME_EMPTY", "El espacio necesita un nombre.", space.id.value)
            if (space.levelId !in levels) error("SPACE_LEVEL_MISSING", "El espacio referencia un nivel inexistente.", space.id.value)
            val location = space.location
            if (location != null) {
                if (!location.xMm.isFinite() || !location.yMm.isFinite() ||
                    space.boundaryNodeIds.isNotEmpty() || space.boundaryWallIds.isNotEmpty()
                ) error("SPACE_LOCATION_INVALID", "El recinto por punto no admite contorno propio.", space.id.value)
            } else if (space.boundaryNodeIds.size < 3 || space.boundaryNodeIds.distinct().size != space.boundaryNodeIds.size) {
                error("SPACE_BOUNDARY_INVALID", "El contorno del espacio necesita al menos tres nodos distintos.", space.id.value)
            }
            val boundaryNodes = space.boundaryNodeIds.mapNotNull(nodes::get)
            if (boundaryNodes.size != space.boundaryNodeIds.size) {
                error("SPACE_NODE_MISSING", "El espacio referencia nodos inexistentes.", space.id.value)
            } else if (boundaryNodes.any { it.levelId != space.levelId }) {
                error("SPACE_NODE_LEVEL_MISMATCH", "Todos los nodos del espacio deben pertenecer al mismo nivel.", space.id.value)
            } else if (boundaryNodes.size >= 3) {
                try {
                    BimPlanarOverlayAdapter.validateSimplePolygon(boundaryNodes.map { it.position })
                } catch (failure: Exception) {
                    error("SPACE_CONTOUR_INVALID", failure.message ?: "El contorno del espacio no es un polígono simple.", space.id.value)
                }
            }
            if (space.boundaryWallIds.distinct().size != space.boundaryWallIds.size) {
                error("SPACE_WALL_DUPLICATE", "El espacio contiene referencias de muro duplicadas.", space.id.value)
            }
            if (space.boundaryNodeIds.size >= 3) {
                fun edgeKey(a: BimNodeId, b: BimNodeId): String =
                    if (a.value <= b.value) a.value + "|" + b.value else b.value + "|" + a.value
                val expectedEdges = space.boundaryNodeIds.indices.map { index ->
                    edgeKey(space.boundaryNodeIds[index], space.boundaryNodeIds[(index + 1) % space.boundaryNodeIds.size])
                }.toSet()
                val actualEdges = space.boundaryWallIds.mapNotNull { id ->
                    walls[id]?.let { edgeKey(it.startNodeId, it.endNodeId) }
                }
                if (actualEdges.size != expectedEdges.size || actualEdges.toSet() != expectedEdges) {
                    error("SPACE_BOUNDARY_WALL_MISMATCH", "Los muros delimitadores no corresponden exactamente al anillo ordenado de nodos.", space.id.value)
                }
            }
            for (wallId in space.boundaryWallIds) {
                val wall = walls[wallId]
                if (wall == null) error("SPACE_WALL_MISSING", "El espacio referencia un muro inexistente.", space.id.value, wallId.value)
                else if (wall.levelId != space.levelId) error("SPACE_WALL_LEVEL_MISMATCH", "El muro delimitador pertenece a otro nivel.", space.id.value, wallId.value)
            }
            val level = levels[space.levelId]
            when (val extent = space.verticalExtent) {
                BimSpaceVerticalExtent.LevelHeight -> {
                    if (level?.heightMm == null) error("SPACE_LEVEL_HEIGHT_UNDEFINED", "LevelHeight requiere una altura declarada en el nivel.", space.id.value)
                }
                is BimSpaceVerticalExtent.Unconnected -> {
                    if (!extent.heightMm.isFinite() || extent.heightMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                        error("SPACE_HEIGHT_INVALID", "La altura libre del espacio debe ser de al menos 1 mm.", space.id.value)
                    }
                }
            }
            val spaceHeight = when (val extent = space.verticalExtent) {
                BimSpaceVerticalExtent.LevelHeight -> level?.heightMm
                is BimSpaceVerticalExtent.Unconnected -> extent.heightMm
            }
            if (level != null && spaceHeight != null && spaceHeight.isFinite()) {
                val expectedBase = level.elevationMm
                val expectedTop = expectedBase + spaceHeight
                for (wallId in space.boundaryWallIds) {
                    val wall = walls[wallId] ?: continue
                    val wallBase = level.elevationMm + wall.baseOffsetMm
                    val wallTop = wallBase + wall.heightMm
                    if (wallBase != expectedBase || wallTop != expectedTop) {
                        warning(
                            "SPACE_WALL_VERTICAL_MISMATCH",
                            "La extensión vertical del espacio no coincide exactamente con la del muro delimitador; no se ha ajustado ninguna geometría.",
                            space.id.value, wall.id.value
                        )
                    }
                }
            }
        }

        for (item in document.documentationStore.values.sortedBy { it.id.value }) {
            if (item.levelId !in levels) error("DOCUMENTATION_LEVEL_MISSING", "La anotación referencia un nivel inexistente.", item.id.value)
            if (item.text.isBlank()) error("DOCUMENTATION_TEXT_EMPTY", "La anotación no puede estar vacía.", item.id.value)
            if (!item.textHeightMm.isFinite() || item.textHeightMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                error("DOCUMENTATION_TEXT_HEIGHT_INVALID", "La altura de texto debe ser de al menos 1 mm.", item.id.value)
            }
        }

        for (item in document.draftingStore.values.sortedBy { it.id.value }) {
            if (item.levelId !in levels) error("DRAFTING_LEVEL_MISSING", "La primitiva gráfica referencia un nivel inexistente.", item.id.value)
            when (item) {
                is BimRoomSeparator -> if (item.start.distanceTo(item.end) < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                    error("ROOM_SEPARATOR_DEGENERATE", "La línea divisoria debe medir al menos 1 mm.", item.id.value)
                }
                is BimDraftingLine -> if (item.start.distanceTo(item.end) < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                    error("DRAFTING_LINE_DEGENERATE", "La línea gráfica debe medir al menos 1 mm.", item.id.value)
                }
                is BimDraftingPolyline -> if (item.points.size < 2 || item.points.zipWithNext().any { it.first.distanceTo(it.second) < BimDomainLimits.MIN_LINEAR_FEATURE_MM }) {
                    error("DRAFTING_POLYLINE_INVALID", "La polilínea necesita segmentos de al menos 1 mm.", item.id.value)
                }
                is BimDraftingCircle -> {
                    val bounds = listOf(
                        item.center.xMm - item.radiusMm, item.center.xMm + item.radiusMm,
                        item.center.yMm - item.radiusMm, item.center.yMm + item.radiusMm
                    )
                    if (!item.radiusMm.isFinite() || item.radiusMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM / 2.0 ||
                        bounds.any { !it.isFinite() }
                    ) error("DRAFTING_CIRCLE_INVALID", "El radio y la extensión del círculo deben ser finitos y positivos.", item.id.value)
                }
                is BimDraftingPoint -> Unit
                is BimGridLine -> if (item.label.isBlank() ||
                    item.start.distanceTo(item.end) < BimDomainLimits.MIN_LINEAR_FEATURE_MM
                ) error("GRID_LINE_INVALID", "El eje necesita etiqueta y longitud.", item.id.value)
                is BimDimensionLine -> if (!item.offsetMm.isFinite() ||
                    listOf(item.from, item.to).any { !it.point.xMm.isFinite() || !it.point.yMm.isFinite() }
                ) error("DIMENSION_INVALID", "La cota tiene valores no finitos.", item.id.value)
                is BimDraftingRectangle -> {
                    val right = item.origin.xMm + item.widthMm
                    val top = item.origin.yMm + item.heightMm
                    if (!item.widthMm.isFinite() || !item.heightMm.isFinite() ||
                        item.widthMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM ||
                        item.heightMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM ||
                        !right.isFinite() || !top.isFinite()
                    ) error("DRAFTING_RECTANGLE_INVALID", "El rectángulo gráfico requiere dimensiones finitas de al menos 1 mm.", item.id.value)
                }
                is BimTag -> if (!item.dxMm.isFinite() || !item.dyMm.isFinite() || item.targetId.isBlank()) {
                    error("TAG_INVALID", "La etiqueta necesita elemento y posición.", item.id.value)
                }
                is BimDraftingText -> if (item.text.isBlank() || !item.heightMm.isFinite() || item.heightMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                    error("DRAFTING_TEXT_INVALID", "El texto gráfico y su altura deben ser válidos.", item.id.value)
                }
            }
        }

        val wallPoints = walls.values.flatMap { wall ->
            try { document.wallFootprint(wall.id) } catch (_: Exception) { emptyList() }
        }
        val allPoints = nodes.values.map { it.position } + wallPoints +
            document.draftingStore.values.flatMap { item ->
                when (item) {
                    is BimRoomSeparator -> listOf(item.start, item.end)
                    is BimDraftingLine -> listOf(item.start, item.end)
                    is BimGridLine -> listOf(item.start, item.end)
                    is BimDraftingPolyline -> item.points
                    is BimDraftingCircle -> {
                        val minX = item.center.xMm - item.radiusMm
                        val maxX = item.center.xMm + item.radiusMm
                        val minY = item.center.yMm - item.radiusMm
                        val maxY = item.center.yMm + item.radiusMm
                        if (listOf(minX, maxX, minY, maxY).all { it.isFinite() }) {
                            listOf(BimPoint2(minX, minY), BimPoint2(maxX, maxY))
                        } else listOf(item.center)
                    }
                    is BimDraftingPoint -> listOf(item.position)
                    is BimDraftingRectangle -> {
                        val right = item.origin.xMm + item.widthMm
                        val top = item.origin.yMm + item.heightMm
                        if (right.isFinite() && top.isFinite()) listOf(item.origin, BimPoint2(right, top))
                        else listOf(item.origin)
                    }
                    is BimDraftingText -> listOf(item.anchor)
                    // Su sitio se deduce del elemento etiquetado.
                    is BimTag -> emptyList<BimPoint2>()
                    is BimDimensionLine -> listOf(item.from.point, item.to.point)
                }
            } +
            document.documentationStore.values.map { it.anchor }
        if (allPoints.isNotEmpty()) {
            if (allPoints.any { it.xMm !in BimDomainLimits.MIN_XY_MM..BimDomainLimits.MAX_XY_MM ||
                    it.yMm !in BimDomainLimits.MIN_XY_MM..BimDomainLimits.MAX_XY_MM }) {
                error("DOCUMENT_COORDINATE_OUT_OF_RANGE", "Una geometría del documento excede el dominio local X/Y.")
            }
            val spanX = allPoints.maxOf { it.xMm } - allPoints.minOf { it.xMm }
            val spanY = allPoints.maxOf { it.yMm } - allPoints.minOf { it.yMm }
            if (spanX > BimDomainLimits.MAX_SPAN_XY_MM || spanY > BimDomainLimits.MAX_SPAN_XY_MM) {
                error("DOCUMENT_HORIZONTAL_SPAN_EXCEEDED", "La extensión horizontal del documento excede 2.000.000 mm.")
            }
        }

        val zValues = ArrayList<Double>()
        for (level in levels.values) {
            zValues += level.elevationMm
            if (level.heightMm != null) zValues += level.elevationMm + level.heightMm
        }
        for (wall in walls.values) {
            val level = levels[wall.levelId] ?: continue
            val base = level.elevationMm + wall.baseOffsetMm
            zValues += base
            zValues += base + wall.heightMm
        }
        for (space in document.spaceStore.values) {
            val level = levels[space.levelId] ?: continue
            val height = when (val extent = space.verticalExtent) {
                BimSpaceVerticalExtent.LevelHeight -> level.heightMm
                is BimSpaceVerticalExtent.Unconnected -> extent.heightMm
            }
            if (height != null) {
                zValues += level.elevationMm
                zValues += level.elevationMm + height
            }
        }
        if (zValues.isNotEmpty()) {
            if (zValues.any { !it.isFinite() || it !in BimDomainLimits.MIN_Z_MM..BimDomainLimits.MAX_Z_MM }) {
                error("DOCUMENT_Z_OUT_OF_RANGE", "El documento excede el dominio vertical aprobado.")
            } else if (zValues.max() - zValues.min() > BimDomainLimits.MAX_SPAN_Z_MM) {
                error("DOCUMENT_VERTICAL_SPAN_EXCEEDED", "La extensión vertical total excede 600.000 mm.")
            }
        }
        return immutableList(out)
    }

    private fun absSpanExceeds(a: Double, b: Double, max: Double): Boolean = kotlin.math.abs(a - b) > max
}

private fun <K, V> immutableMap(source: Map<K, V>): Map<K, V> =
    Collections.unmodifiableMap(LinkedHashMap(source))

private fun <T> immutableList(source: Collection<T>): List<T> =
    Collections.unmodifiableList(ArrayList(source))
