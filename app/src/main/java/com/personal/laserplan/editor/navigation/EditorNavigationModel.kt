package com.personal.laserplan.editor.navigation

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.ToolCategory

/**
 * Identificador estable de una herramienta o modalidad del catálogo.
 *
 * No depende de Android/Compose ni del orden visual de la UI.
 */
@JvmInline
value class EditorToolId(val value: String)

/**
 * Forma de activación de una herramienta principal.
 */
enum class ToolActivation {
    /** Herramienta modal de lienzo: al activarse oculta el chrome de navegación. */
    CANVAS,
    /** Herramienta/acción de edición sin sesión de lienzo propia. */
    INSTANT_ACTION,
    /** Panel de consulta/edición, como Listados. */
    PANEL
}

/**
 * Capa semántica sobre la que actúa una herramienta.
 *
 * Separa estrictamente geometría independiente de objetos arquitectónicos.
 */
enum class ToolTarget {
    GEOMETRY,
    ARCHITECTURAL_OBJECT,
    MEASUREMENT,
    LISTING,
    EDIT
}

/**
 * Estado de disponibilidad honesto de una herramienta o modalidad.
 */
enum class ToolAvailability {
    AVAILABLE,
    PLANNED
}

/**
 * Modalidad concreta de una herramienta principal.
 *
 * Las modalidades agrupadas (p. ej. Paredes → Lineal / Rectangular) tienen
 * identidad, icono, nombre, descripción accesible y estado propios.
 */
data class EditorModalitySpec(
    val id: EditorToolId,
    val label: String,
    val symbol: String,
    val description: String,
    val legacyMode: EditorMode? = null,
    val availability: ToolAvailability = ToolAvailability.AVAILABLE
)

/**
 * Herramienta principal declarada en el catálogo de navegación.
 */
data class EditorToolSpec(
    val id: EditorToolId,
    val category: ToolCategory,
    val label: String,
    val symbol: String,
    val description: String,
    val activation: ToolActivation,
    val target: ToolTarget,
    val availability: ToolAvailability = ToolAvailability.AVAILABLE,
    val modalities: List<EditorModalitySpec>
) {
    init {
        require(modalities.isNotEmpty()) {
            "La herramienta ${id.value} debe declarar al menos una modalidad"
        }
    }

    val isGrouped: Boolean get() = modalities.size > 1

    fun modality(id: EditorToolId): EditorModalitySpec? =
        modalities.firstOrNull { it.id == id }

    fun hasAvailableModality(): Boolean =
        modalities.any { it.availability == ToolAvailability.AVAILABLE }
}

/**
 * Herramienta y modalidad resueltas.
 */
data class ResolvedEditorTool(
    val tool: EditorToolSpec,
    val modality: EditorModalitySpec
)

/**
 * Catálogo declarativo único de categorías, herramientas y modalidades.
 *
 * Reutiliza [ToolCategory] como fuente única de categorías. Añadir una
 * modalidad o herramienta nueva solo requiere extender [tools] (y, si es
 * ejecutable, su mapeo a [EditorMode] y su handler/caso de uso); no se modifica
 * la estructura de la navegación principal. Máximo tres niveles:
 * categoría → herramienta → modalidad.
 */
object EditorToolCatalog {

    private const val PLANNED_SUFFIX = " (próximamente)"

    /** Modalidad del listado de habitaciones actualmente ejecutable. */
    val roomsListingModalityId: EditorToolId = EditorToolId("listings.rooms.view")

    /** Modalidad de selección directa del editor. */
    val directSelectionModalityId: EditorToolId = EditorToolId("edit.selection.direct")

    val categories: List<ToolCategory> = ToolCategory.values().toList()

    val tools: List<EditorToolSpec> = listOf(
        // ---------------------------------------------------------------
        // EDITAR
        // ---------------------------------------------------------------
        EditorToolSpec(
            id = EditorToolId("edit.selection"),
            category = ToolCategory.EDIT,
            label = "Seleccionar",
            symbol = "➤",
            description = "Selecciona elementos en el lienzo y consulta sus acciones contextuales",
            activation = ToolActivation.INSTANT_ACTION,
            target = ToolTarget.EDIT,
            modalities = listOf(
                EditorModalitySpec(
                    id = directSelectionModalityId,
                    label = "Directa",
                    symbol = "➤",
                    description = "Toca un elemento para seleccionarlo; toca vacío para despejar la selección",
                    legacyMode = EditorMode.SELECT
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.selection.multiple"),
                    label = "Múltiple",
                    symbol = "☑",
                    description = "Selecciona varios elementos a la vez${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("edit.transform"),
            category = ToolCategory.EDIT,
            label = "Transformar",
            symbol = "⟳",
            description = "Mueve, copia, gira y aplica simetría a los elementos seleccionados",
            activation = ToolActivation.INSTANT_ACTION,
            target = ToolTarget.EDIT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("edit.transform.move"),
                    label = "Mover",
                    symbol = "✥",
                    description = "Desplaza los elementos seleccionados${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.transform.copy"),
                    label = "Copiar",
                    symbol = "⧉",
                    description = "Copia los elementos seleccionados${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.transform.rotate"),
                    label = "Girar",
                    symbol = "↻",
                    description = "Gira los elementos seleccionados${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.transform.mirror"),
                    label = "Simetría",
                    symbol = "⇋",
                    description = "Refleja los elementos seleccionados respecto a un eje de simetría${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("edit.modify"),
            category = ToolCategory.EDIT,
            label = "Modificar",
            symbol = "✂",
            description = "Recorta, alarga o aplica desfase a la geometría",
            activation = ToolActivation.INSTANT_ACTION,
            target = ToolTarget.EDIT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("edit.modify.trim"),
                    label = "Recortar",
                    symbol = "✂",
                    description = "Recorta un elemento contra otro${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.modify.extend"),
                    label = "Alargar",
                    symbol = "⇥",
                    description = "Alarga un elemento hasta otro${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.modify.offset"),
                    label = "Desfase",
                    symbol = "⇎",
                    description = "Crea o desplaza una copia paralela mediante desfase${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),

        // ---------------------------------------------------------------
        // CONSTRUIR (objetos arquitectónicos reales)
        // ---------------------------------------------------------------
        EditorToolSpec(
            id = EditorToolId("build.wall"),
            category = ToolCategory.BUILD,
            label = "Paredes",
            symbol = "▬",
            description = "Crea paredes arquitectónicas reales con espesor, identidad y topología compartida",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.wall.linear"),
                    label = "Lineal",
                    symbol = "▬",
                    description = "Pared lineal entre dos puntos; resuelve intersecciones L/T/cruz/oblicuas y comparte vértices",
                    legacyMode = EditorMode.WALL
                ),
                EditorModalitySpec(
                    id = EditorToolId("build.wall.rectangular"),
                    label = "Rectangular",
                    symbol = "▭",
                    description = "Dos esquinas opuestas generan cuatro paredes arquitectónicas conectadas; reutiliza paredes existentes",
                    legacyMode = EditorMode.RECTANGLE
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.room"),
            category = ToolCategory.BUILD,
            label = "Habitaciones",
            symbol = "⌂",
            description = "Crea una habitación tocando el interior de una cara cerrada del plano",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.room.create"),
                    label = "Crear habitación",
                    symbol = "⌂",
                    description = "Detecta la cara topológica cerrada y crea la habitación con número y nombre",
                    legacyMode = EditorMode.ROOM
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.openings"),
            category = ToolCategory.BUILD,
            label = "Huecos",
            symbol = "▯",
            description = "Coloca puertas y ventanas como huecos arquitectónicos alojados en paredes",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.openings.door"),
                    label = "Puertas",
                    symbol = "▯",
                    description = "Coloca una puerta sobre una pared, con ancho, alto, posición y cara",
                    legacyMode = EditorMode.DOOR
                ),
                EditorModalitySpec(
                    id = EditorToolId("build.openings.window"),
                    label = "Ventanas",
                    symbol = "▣",
                    description = "Coloca una ventana sobre una pared, con ancho, alto, posición y cara",
                    legacyMode = EditorMode.WINDOW
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.floor"),
            category = ToolCategory.BUILD,
            label = "Suelos",
            symbol = "▤",
            description = "Crea suelos arquitectónicos con geometría, propiedades y relación con habitaciones",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.floor.create"),
                    label = "Crear suelo",
                    symbol = "▤",
                    description = "Suelo arquitectónico relacionado con la habitación y su superficie${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.roof"),
            category = ToolCategory.BUILD,
            label = "Cubiertas",
            symbol = "△",
            description = "Crea cubiertas arquitectónicas con geometría y propiedades constructivas",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.roof.create"),
                    label = "Crear cubierta",
                    symbol = "△",
                    description = "Cubierta arquitectónica preparada para pendientes y dimensiones${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.pillars"),
            category = ToolCategory.BUILD,
            label = "Pilares y columnas",
            symbol = "◉",
            description = "Crea pilares y columnas arquitectónicas",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.pillars.circular"),
                    label = "Pilar circular",
                    symbol = "◉",
                    description = "Pilar de sección circular${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("build.pillars.rectangular"),
                    label = "Columna rectangular",
                    symbol = "▥",
                    description = "Columna de sección rectangular${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.stairs"),
            category = ToolCategory.BUILD,
            label = "Escaleras",
            symbol = "▨",
            description = "Crea escaleras arquitectónicas",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.stairs.create"),
                    label = "Crear escalera",
                    symbol = "▨",
                    description = "Escalera arquitectónica con geometría y propiedades${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),

        // ---------------------------------------------------------------
        // MEDIR (medición y acotación)
        // ---------------------------------------------------------------
        EditorToolSpec(
            id = EditorToolId("measure.distance"),
            category = ToolCategory.MEASURE,
            label = "Distancia temporal",
            symbol = "↔",
            description = "Mide una distancia entre dos puntos sin crear entidades ni historial",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.distance.manual"),
                    label = "Manual",
                    symbol = "↔",
                    description = "Medición manual temporal entre dos puntos con snapping",
                    legacyMode = EditorMode.MEASURE
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("measure.dimensions"),
            category = ToolCategory.MEASURE,
            label = "Acotación",
            symbol = "⟷",
            description = "Cotas arquitectónicas derivadas y estables",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.linear"),
                    label = "Lineal",
                    symbol = "↔",
                    description = "Cota lineal horizontal o vertical",
                    legacyMode = EditorMode.DIMENSION_LINEAR
                ),
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.aligned"),
                    label = "Alineada",
                    symbol = "⤢",
                    description = "Cota alineada con la dirección medida",
                    legacyMode = EditorMode.DIMENSION_ALIGNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.angular"),
                    label = "Angular",
                    symbol = "∠",
                    description = "Cota angular entre dos direcciones${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.radial"),
                    label = "Radial",
                    symbol = "↗",
                    description = "Cota de radio de un arco o círculo${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.diametral"),
                    label = "Diametral",
                    symbol = "⌀",
                    description = "Cota de diámetro de un círculo${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("measure.surfaces"),
            category = ToolCategory.MEASURE,
            label = "Superficies",
            symbol = "▢",
            description = "Mide superficies de recintos",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.surface.manual"),
                    label = "Superficie",
                    symbol = "▢",
                    description = "Medición temporal de superficie${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("measure.perimeters"),
            category = ToolCategory.MEASURE,
            label = "Perímetros",
            symbol = "◌",
            description = "Mide perímetros de recintos",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.perimeter.manual"),
                    label = "Perímetro",
                    symbol = "◌",
                    description = "Medición temporal de perímetro${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("measure.laser"),
            category = ToolCategory.MEASURE,
            label = "Medición láser BLE",
            symbol = "◈",
            description = "Medición mediante medidor láser Bluetooth BLE",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.laser.ble"),
                    label = "Láser BLE",
                    symbol = "◈",
                    description = "Captura de distancia mediante medidor láser Bluetooth BLE${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),

        // ---------------------------------------------------------------
        // DIBUJAR (geometría independiente)
        // ---------------------------------------------------------------
        EditorToolSpec(
            id = EditorToolId("draw.shapes"),
            category = ToolCategory.DRAWING,
            label = "Formas geométricas",
            symbol = "✎",
            description = "Primitivas geométricas independientes; nunca crean paredes ni objetos arquitectónicos",
            activation = ToolActivation.CANVAS,
            target = ToolTarget.GEOMETRY,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("draw.line"),
                    label = "Línea",
                    symbol = "╱",
                    description = "Línea geométrica independiente entre dos puntos",
                    legacyMode = EditorMode.LINE
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.rectangle"),
                    label = "Rectángulo",
                    symbol = "▭",
                    description = "Rectángulo geométrico independiente; nunca crea paredes automáticamente",
                    legacyMode = EditorMode.GEOMETRY_RECTANGLE
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.circle"),
                    label = "Círculo",
                    symbol = "○",
                    description = "Círculo geométrico independiente y no topológico",
                    legacyMode = EditorMode.CIRCLE
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.polyline"),
                    label = "Polilínea",
                    symbol = "⌇",
                    description = "Polilínea geométrica independiente${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.arc"),
                    label = "Arco",
                    symbol = "⌒",
                    description = "Arco geométrico independiente${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.polygon"),
                    label = "Polígono",
                    symbol = "⬠",
                    description = "Polígono geométrico independiente${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.ellipse"),
                    label = "Elipse",
                    symbol = "⬭",
                    description = "Elipse geométrica independiente${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),

        // ---------------------------------------------------------------
        // LISTADOS (consulta; todos dentro de esta categoría)
        // ---------------------------------------------------------------
        EditorToolSpec(
            id = EditorToolId("listings.rooms"),
            category = ToolCategory.LISTINGS,
            label = "Habitaciones",
            symbol = "≡",
            description = "Listado editable de habitaciones con número, nombre, superficie y perímetro",
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            modalities = listOf(
                EditorModalitySpec(
                    id = roomsListingModalityId,
                    label = "Habitaciones",
                    symbol = "≡",
                    description = "Muestra y edita número y nombre de habitaciones con superficie y perímetro derivados"
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.surfaces"),
            category = ToolCategory.LISTINGS,
            label = "Superficies",
            symbol = "▢",
            description = "Listado de superficies del proyecto",
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.surfaces.view"),
                    label = "Superficies",
                    symbol = "▢",
                    description = "Lista superficies de habitaciones y recintos${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.perimeters"),
            category = ToolCategory.LISTINGS,
            label = "Perímetros",
            symbol = "◌",
            description = "Listado de perímetros del proyecto",
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.perimeters.view"),
                    label = "Perímetros",
                    symbol = "◌",
                    description = "Lista perímetros de habitaciones y recintos${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.openings"),
            category = ToolCategory.LISTINGS,
            label = "Puertas y ventanas",
            symbol = "▯",
            description = "Listado de puertas y ventanas con dimensiones y pared asociada",
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.openings.view"),
                    label = "Puertas y ventanas",
                    symbol = "▯",
                    description = "Lista puertas y ventanas con tipo, tamaño y pared${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.pillars"),
            category = ToolCategory.LISTINGS,
            label = "Pilares",
            symbol = "◉",
            description = "Listado de pilares y columnas",
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.pillars.view"),
                    label = "Pilares",
                    symbol = "◉",
                    description = "Lista pilares y columnas del plano${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.materials"),
            category = ToolCategory.LISTINGS,
            label = "Materiales",
            symbol = "▦",
            description = "Listado de materiales constructivos",
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.materials.view"),
                    label = "Materiales",
                    symbol = "▦",
                    description = "Lista materiales y acabados${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.measurements"),
            category = ToolCategory.LISTINGS,
            label = "Mediciones",
            symbol = "↔",
            description = "Listado e historial de mediciones",
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.measurements.view"),
                    label = "Mediciones",
                    symbol = "↔",
                    description = "Lista mediciones manuales y BLE${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.reports"),
            category = ToolCategory.LISTINGS,
            label = "Informes",
            symbol = "▤",
            description = "Futuros informes técnicos y exportación",
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.reports.view"),
                    label = "Informes",
                    symbol = "▤",
                    description = "Futuros informes técnicos del plano${PLANNED_SUFFIX}",
                    availability = ToolAvailability.PLANNED
                )
            )
        )
    )

    fun toolsIn(category: ToolCategory): List<EditorToolSpec> =
        tools.filter { it.category == category }

    fun tool(id: EditorToolId): EditorToolSpec? =
        tools.firstOrNull { it.id == id }

    fun resolveByModality(modalityId: EditorToolId): ResolvedEditorTool? {
        for (tool in tools) {
            val modality = tool.modality(modalityId) ?: continue
            return ResolvedEditorTool(tool, modality)
        }
        return null
    }

    fun resolveByMode(mode: EditorMode): ResolvedEditorTool? {
        for (tool in tools) {
            val modality = tool.modalities.firstOrNull { it.legacyMode == mode } ?: continue
            return ResolvedEditorTool(tool, modality)
        }
        return null
    }

    fun categoryForMode(mode: EditorMode): ToolCategory? =
        resolveByMode(mode)?.tool?.category

    fun activeModalityId(category: ToolCategory, mode: EditorMode): EditorToolId? {
        val resolved = resolveByMode(mode) ?: return null
        if (resolved.tool.category != category) return null
        if (mode == EditorMode.SELECT && category != ToolCategory.EDIT) return null
        return resolved.modality.id
    }

    /**
     * Indica si el modo representa una herramienta modal de lienzo que debe
     * ocultar la barra inferior y el menú contextual derecho.
     */
    fun isCanvasToolMode(mode: EditorMode): Boolean {
        if (mode == EditorMode.SELECT) return false
        return resolveByMode(mode)?.tool?.activation == ToolActivation.CANVAS
    }
}

/**
 * Acción contextual ofrecida por el menú derecho en la categoría Editar.
 */
enum class ContextActionId {
    DELETE_SELECTION,
    REVERSE_WALL,
    FLIP_OPENING_FACE,
    UNDO,
    REDO
}

data class ContextActionSpec(
    val id: ContextActionId,
    val label: String,
    val symbol: String,
    val description: String,
    val enabled: Boolean = true,
    val disabledReason: String? = null
)

data class ContextModalityItem(
    val modality: EditorModalitySpec,
    val selected: Boolean
)

data class ContextToolItem(
    val tool: EditorToolSpec,
    val expanded: Boolean,
    val activeModalityId: EditorToolId?,
    val modalities: List<ContextModalityItem>
)

/**
 * Modelo puro del menú contextual vertical derecho.
 *
 * Se deriva exclusivamente de categoría, selección, modo y estado de historial,
 * sin lambdas ni tipos Compose. Las acciones contextuales solo existen en la
 * categoría Editar y únicamente cuando corresponden a la selección o al
 * historial.
 */
data class ContextMenuModel(
    val category: ToolCategory,
    val tools: List<ContextToolItem>,
    val actions: List<ContextActionSpec>
)

data class NavigationViewState(
    val category: ToolCategory,
    val mode: EditorMode,
    val expandedToolId: EditorToolId? = null,
    val selection: Selection = Selection.None,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: String? = null,
    val redoLabel: String? = null
)

object EditorContextMenuModel {

    fun build(state: NavigationViewState): ContextMenuModel {
        val activeModalityId = EditorToolCatalog.activeModalityId(state.category, state.mode)
        val tools = EditorToolCatalog.toolsIn(state.category).map { tool ->
            val expanded = tool.isGrouped && tool.id == state.expandedToolId
            ContextToolItem(
                tool = tool,
                expanded = expanded,
                activeModalityId = activeModalityId?.takeIf { id ->
                    tool.modality(id) != null
                },
                modalities = tool.modalities.map { modality ->
                    ContextModalityItem(
                        modality = modality,
                        selected = modality.id == activeModalityId
                    )
                }
            )
        }
        val actions = if (state.category == ToolCategory.EDIT) {
            buildList {
                when (state.selection) {
                    is Selection.Opening -> {
                        add(
                            ContextActionSpec(
                                id = ContextActionId.DELETE_SELECTION,
                                label = "Eliminar selección",
                                symbol = "⌫",
                                description = "Elimina el hueco seleccionado con confirmación; se puede deshacer"
                            )
                        )
                        add(
                            ContextActionSpec(
                                id = ContextActionId.FLIP_OPENING_FACE,
                                label = "Invertir cara del hueco",
                                symbol = "⇄",
                                description = "Intercambia la cara de referencia del hueco seleccionado"
                            )
                        )
                    }
                    is Selection.Wall -> {
                        add(
                            ContextActionSpec(
                                id = ContextActionId.DELETE_SELECTION,
                                label = "Eliminar selección",
                                symbol = "⌫",
                                description = "Elimina el elemento seleccionado con confirmación; se puede deshacer"
                            )
                        )
                        add(
                            ContextActionSpec(
                                id = ContextActionId.REVERSE_WALL,
                                label = "Invertir eje de pared",
                                symbol = "⇄",
                                description = "Invierte el eje de la pared conservando la posición física de los huecos"
                            )
                        )
                    }
                    is Selection.None -> Unit
                    else -> {
                        add(
                            ContextActionSpec(
                                id = ContextActionId.DELETE_SELECTION,
                                label = "Eliminar selección",
                                symbol = "⌫",
                                description = "Elimina el elemento seleccionado con confirmación; se puede deshacer"
                            )
                        )
                    }
                }
                if (state.canUndo) {
                    add(
                        ContextActionSpec(
                            id = ContextActionId.UNDO,
                            label = state.undoLabel?.let { "Deshacer: $it" } ?: "Deshacer",
                            symbol = "↶",
                            description = "Deshace la última edición"
                        )
                    )
                }
                if (state.canRedo) {
                    add(
                        ContextActionSpec(
                            id = ContextActionId.REDO,
                            label = state.redoLabel?.let { "Rehacer: $it" } ?: "Rehacer",
                            symbol = "↷",
                            description = "Rehace la última edición deshecha"
                        )
                    )
                }
            }
        } else {
            emptyList()
        }
        return ContextMenuModel(
            category = state.category,
            tools = tools,
            actions = actions
        )
    }
}

/**
 * Indica si el chrome de navegación (barra inferior y menú derecho) debe
 * mostrarse para el modo actual. Es una función derivada: no existe un booleano
 * de ocultación duplicado en el estado.
 */
fun isNavigationChromeVisible(mode: EditorMode): Boolean =
    !EditorToolCatalog.isCanvasToolMode(mode)
