package com.personal.laserplan.editor.navigation

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage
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
    val label: EditorMessage,
    val symbol: String,
    val description: EditorMessage,
    val legacyMode: EditorMode? = null,
    val availability: ToolAvailability = ToolAvailability.AVAILABLE
)

/**
 * Herramienta principal declarada en el catálogo de navegación.
 */
data class EditorToolSpec(
    val id: EditorToolId,
    val category: ToolCategory,
    val label: EditorMessage,
    val symbol: String,
    val description: EditorMessage,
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
            label = EditorMessage(R.string.nav_tool_edit_selection_label),
            symbol = "➤",
            description = EditorMessage(R.string.nav_tool_edit_selection_description),
            activation = ToolActivation.INSTANT_ACTION,
            target = ToolTarget.EDIT,
            modalities = listOf(
                EditorModalitySpec(
                    id = directSelectionModalityId,
                    label = EditorMessage(R.string.nav_modality_edit_selection_direct_label),
                    symbol = "➤",
                    description = EditorMessage(R.string.nav_modality_edit_selection_direct_description),
                    legacyMode = EditorMode.SELECT
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.selection.multiple"),
                    label = EditorMessage(R.string.nav_modality_edit_selection_multiple_label),
                    symbol = "☑",
                    description = EditorMessage(R.string.nav_modality_edit_selection_multiple_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("edit.transform"),
            category = ToolCategory.EDIT,
            label = EditorMessage(R.string.nav_tool_edit_transform_label),
            symbol = "⟳",
            description = EditorMessage(R.string.nav_tool_edit_transform_description),
            activation = ToolActivation.INSTANT_ACTION,
            target = ToolTarget.EDIT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("edit.transform.move"),
                    label = EditorMessage(R.string.nav_modality_edit_transform_move_label),
                    symbol = "✥",
                    description = EditorMessage(R.string.nav_modality_edit_transform_move_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.transform.copy"),
                    label = EditorMessage(R.string.nav_modality_edit_transform_copy_label),
                    symbol = "⧉",
                    description = EditorMessage(R.string.nav_modality_edit_transform_copy_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.transform.rotate"),
                    label = EditorMessage(R.string.nav_modality_edit_transform_rotate_label),
                    symbol = "↻",
                    description = EditorMessage(R.string.nav_modality_edit_transform_rotate_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.transform.mirror"),
                    label = EditorMessage(R.string.nav_modality_edit_transform_mirror_label),
                    symbol = "⇋",
                    description = EditorMessage(R.string.nav_modality_edit_transform_mirror_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("edit.modify"),
            category = ToolCategory.EDIT,
            label = EditorMessage(R.string.nav_tool_edit_modify_label),
            symbol = "✂",
            description = EditorMessage(R.string.nav_tool_edit_modify_description),
            activation = ToolActivation.INSTANT_ACTION,
            target = ToolTarget.EDIT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("edit.modify.trim"),
                    label = EditorMessage(R.string.nav_modality_edit_modify_trim_label),
                    symbol = "✂",
                    description = EditorMessage(R.string.nav_modality_edit_modify_trim_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.modify.extend"),
                    label = EditorMessage(R.string.nav_modality_edit_modify_extend_label),
                    symbol = "⇥",
                    description = EditorMessage(R.string.nav_modality_edit_modify_extend_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("edit.modify.offset"),
                    label = EditorMessage(R.string.nav_modality_edit_modify_offset_label),
                    symbol = "⇎",
                    description = EditorMessage(R.string.nav_modality_edit_modify_offset_description),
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
            label = EditorMessage(R.string.nav_tool_build_wall_label),
            symbol = "▬",
            description = EditorMessage(R.string.nav_tool_build_wall_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.wall.linear"),
                    label = EditorMessage(R.string.nav_modality_build_wall_linear_label),
                    symbol = "▬",
                    description = EditorMessage(R.string.nav_modality_build_wall_linear_description),
                    legacyMode = EditorMode.WALL
                ),
                EditorModalitySpec(
                    id = EditorToolId("build.wall.rectangular"),
                    label = EditorMessage(R.string.nav_modality_build_wall_rectangular_label),
                    symbol = "▭",
                    description = EditorMessage(R.string.nav_modality_build_wall_rectangular_description),
                    legacyMode = EditorMode.RECTANGLE
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.room"),
            category = ToolCategory.BUILD,
            label = EditorMessage(R.string.nav_tool_build_room_label),
            symbol = "⌂",
            description = EditorMessage(R.string.nav_tool_build_room_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.room.create"),
                    label = EditorMessage(R.string.nav_modality_build_room_create_label),
                    symbol = "⌂",
                    description = EditorMessage(R.string.nav_modality_build_room_create_description),
                    legacyMode = EditorMode.ROOM
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.openings"),
            category = ToolCategory.BUILD,
            label = EditorMessage(R.string.nav_tool_build_openings_label),
            symbol = "▯",
            description = EditorMessage(R.string.nav_tool_build_openings_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.openings.door"),
                    label = EditorMessage(R.string.nav_modality_build_openings_door_label),
                    symbol = "▯",
                    description = EditorMessage(R.string.nav_modality_build_openings_door_description),
                    legacyMode = EditorMode.DOOR
                ),
                EditorModalitySpec(
                    id = EditorToolId("build.openings.window"),
                    label = EditorMessage(R.string.nav_modality_build_openings_window_label),
                    symbol = "▣",
                    description = EditorMessage(R.string.nav_modality_build_openings_window_description),
                    legacyMode = EditorMode.WINDOW
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.floor"),
            category = ToolCategory.BUILD,
            label = EditorMessage(R.string.nav_tool_build_floor_label),
            symbol = "▤",
            description = EditorMessage(R.string.nav_tool_build_floor_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.floor.create"),
                    label = EditorMessage(R.string.nav_modality_build_floor_create_label),
                    symbol = "▤",
                    description = EditorMessage(R.string.nav_modality_build_floor_create_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.roof"),
            category = ToolCategory.BUILD,
            label = EditorMessage(R.string.nav_tool_build_roof_label),
            symbol = "△",
            description = EditorMessage(R.string.nav_tool_build_roof_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.roof.create"),
                    label = EditorMessage(R.string.nav_modality_build_roof_create_label),
                    symbol = "△",
                    description = EditorMessage(R.string.nav_modality_build_roof_create_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.pillars"),
            category = ToolCategory.BUILD,
            label = EditorMessage(R.string.nav_tool_build_pillars_label),
            symbol = "◉",
            description = EditorMessage(R.string.nav_tool_build_pillars_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.pillars.circular"),
                    label = EditorMessage(R.string.nav_modality_build_pillars_circular_label),
                    symbol = "◉",
                    description = EditorMessage(R.string.nav_modality_build_pillars_circular_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("build.pillars.rectangular"),
                    label = EditorMessage(R.string.nav_modality_build_pillars_rectangular_label),
                    symbol = "▥",
                    description = EditorMessage(R.string.nav_modality_build_pillars_rectangular_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("build.stairs"),
            category = ToolCategory.BUILD,
            label = EditorMessage(R.string.nav_tool_build_stairs_label),
            symbol = "▨",
            description = EditorMessage(R.string.nav_tool_build_stairs_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.ARCHITECTURAL_OBJECT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("build.stairs.create"),
                    label = EditorMessage(R.string.nav_modality_build_stairs_create_label),
                    symbol = "▨",
                    description = EditorMessage(R.string.nav_modality_build_stairs_create_description),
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
            label = EditorMessage(R.string.nav_tool_measure_distance_label),
            symbol = "↔",
            description = EditorMessage(R.string.nav_tool_measure_distance_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.distance.manual"),
                    label = EditorMessage(R.string.nav_modality_measure_distance_manual_label),
                    symbol = "↔",
                    description = EditorMessage(R.string.nav_modality_measure_distance_manual_description),
                    legacyMode = EditorMode.MEASURE
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("measure.dimensions"),
            category = ToolCategory.MEASURE,
            label = EditorMessage(R.string.nav_tool_measure_dimensions_label),
            symbol = "⟷",
            description = EditorMessage(R.string.nav_tool_measure_dimensions_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.linear"),
                    label = EditorMessage(R.string.nav_modality_measure_dimensions_linear_label),
                    symbol = "↔",
                    description = EditorMessage(R.string.nav_modality_measure_dimensions_linear_description),
                    legacyMode = EditorMode.DIMENSION_LINEAR
                ),
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.aligned"),
                    label = EditorMessage(R.string.nav_modality_measure_dimensions_aligned_label),
                    symbol = "⤢",
                    description = EditorMessage(R.string.nav_modality_measure_dimensions_aligned_description),
                    legacyMode = EditorMode.DIMENSION_ALIGNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.angular"),
                    label = EditorMessage(R.string.nav_modality_measure_dimensions_angular_label),
                    symbol = "∠",
                    description = EditorMessage(R.string.nav_modality_measure_dimensions_angular_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.radial"),
                    label = EditorMessage(R.string.nav_modality_measure_dimensions_radial_label),
                    symbol = "↗",
                    description = EditorMessage(R.string.nav_modality_measure_dimensions_radial_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("measure.dimensions.diametral"),
                    label = EditorMessage(R.string.nav_modality_measure_dimensions_diametral_label),
                    symbol = "⌀",
                    description = EditorMessage(R.string.nav_modality_measure_dimensions_diametral_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("measure.surfaces"),
            category = ToolCategory.MEASURE,
            label = EditorMessage(R.string.nav_tool_measure_surfaces_label),
            symbol = "▢",
            description = EditorMessage(R.string.nav_tool_measure_surfaces_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.surface.manual"),
                    label = EditorMessage(R.string.nav_modality_measure_surface_manual_label),
                    symbol = "▢",
                    description = EditorMessage(R.string.nav_modality_measure_surface_manual_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("measure.perimeters"),
            category = ToolCategory.MEASURE,
            label = EditorMessage(R.string.nav_tool_measure_perimeters_label),
            symbol = "◌",
            description = EditorMessage(R.string.nav_tool_measure_perimeters_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.perimeter.manual"),
                    label = EditorMessage(R.string.nav_modality_measure_perimeter_manual_label),
                    symbol = "◌",
                    description = EditorMessage(R.string.nav_modality_measure_perimeter_manual_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("measure.laser"),
            category = ToolCategory.MEASURE,
            label = EditorMessage(R.string.nav_tool_measure_laser_label),
            symbol = "◈",
            description = EditorMessage(R.string.nav_tool_measure_laser_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.MEASUREMENT,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("measure.laser.ble"),
                    label = EditorMessage(R.string.nav_modality_measure_laser_ble_label),
                    symbol = "◈",
                    description = EditorMessage(R.string.nav_modality_measure_laser_ble_description),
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
            label = EditorMessage(R.string.nav_tool_draw_shapes_label),
            symbol = "✎",
            description = EditorMessage(R.string.nav_tool_draw_shapes_description),
            activation = ToolActivation.CANVAS,
            target = ToolTarget.GEOMETRY,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("draw.line"),
                    label = EditorMessage(R.string.nav_modality_draw_line_label),
                    symbol = "╱",
                    description = EditorMessage(R.string.nav_modality_draw_line_description),
                    legacyMode = EditorMode.LINE
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.rectangle"),
                    label = EditorMessage(R.string.nav_modality_draw_rectangle_label),
                    symbol = "▭",
                    description = EditorMessage(R.string.nav_modality_draw_rectangle_description),
                    legacyMode = EditorMode.GEOMETRY_RECTANGLE
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.circle"),
                    label = EditorMessage(R.string.nav_modality_draw_circle_label),
                    symbol = "○",
                    description = EditorMessage(R.string.nav_modality_draw_circle_description),
                    legacyMode = EditorMode.CIRCLE
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.polyline"),
                    label = EditorMessage(R.string.nav_modality_draw_polyline_label),
                    symbol = "⌇",
                    description = EditorMessage(R.string.nav_modality_draw_polyline_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.arc"),
                    label = EditorMessage(R.string.nav_modality_draw_arc_label),
                    symbol = "⌒",
                    description = EditorMessage(R.string.nav_modality_draw_arc_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.polygon"),
                    label = EditorMessage(R.string.nav_modality_draw_polygon_label),
                    symbol = "⬠",
                    description = EditorMessage(R.string.nav_modality_draw_polygon_description),
                    availability = ToolAvailability.PLANNED
                ),
                EditorModalitySpec(
                    id = EditorToolId("draw.ellipse"),
                    label = EditorMessage(R.string.nav_modality_draw_ellipse_label),
                    symbol = "⬭",
                    description = EditorMessage(R.string.nav_modality_draw_ellipse_description),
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
            label = EditorMessage(R.string.nav_tool_listings_rooms_label),
            symbol = "≡",
            description = EditorMessage(R.string.nav_tool_listings_rooms_description),
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            modalities = listOf(
                EditorModalitySpec(
                    id = roomsListingModalityId,
                    label = EditorMessage(R.string.nav_modality_listings_rooms_view_label),
                    symbol = "≡",
                    description = EditorMessage(R.string.nav_modality_listings_rooms_view_description)
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.surfaces"),
            category = ToolCategory.LISTINGS,
            label = EditorMessage(R.string.nav_tool_listings_surfaces_label),
            symbol = "▢",
            description = EditorMessage(R.string.nav_tool_listings_surfaces_description),
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.surfaces.view"),
                    label = EditorMessage(R.string.nav_modality_listings_surfaces_view_label),
                    symbol = "▢",
                    description = EditorMessage(R.string.nav_modality_listings_surfaces_view_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.perimeters"),
            category = ToolCategory.LISTINGS,
            label = EditorMessage(R.string.nav_tool_listings_perimeters_label),
            symbol = "◌",
            description = EditorMessage(R.string.nav_tool_listings_perimeters_description),
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.perimeters.view"),
                    label = EditorMessage(R.string.nav_modality_listings_perimeters_view_label),
                    symbol = "◌",
                    description = EditorMessage(R.string.nav_modality_listings_perimeters_view_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.openings"),
            category = ToolCategory.LISTINGS,
            label = EditorMessage(R.string.nav_tool_listings_openings_label),
            symbol = "▯",
            description = EditorMessage(R.string.nav_tool_listings_openings_description),
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.openings.view"),
                    label = EditorMessage(R.string.nav_modality_listings_openings_view_label),
                    symbol = "▯",
                    description = EditorMessage(R.string.nav_modality_listings_openings_view_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.pillars"),
            category = ToolCategory.LISTINGS,
            label = EditorMessage(R.string.nav_tool_listings_pillars_label),
            symbol = "◉",
            description = EditorMessage(R.string.nav_tool_listings_pillars_description),
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.pillars.view"),
                    label = EditorMessage(R.string.nav_modality_listings_pillars_view_label),
                    symbol = "◉",
                    description = EditorMessage(R.string.nav_modality_listings_pillars_view_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.materials"),
            category = ToolCategory.LISTINGS,
            label = EditorMessage(R.string.nav_tool_listings_materials_label),
            symbol = "▦",
            description = EditorMessage(R.string.nav_tool_listings_materials_description),
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.materials.view"),
                    label = EditorMessage(R.string.nav_modality_listings_materials_view_label),
                    symbol = "▦",
                    description = EditorMessage(R.string.nav_modality_listings_materials_view_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.measurements"),
            category = ToolCategory.LISTINGS,
            label = EditorMessage(R.string.nav_tool_listings_measurements_label),
            symbol = "↔",
            description = EditorMessage(R.string.nav_tool_listings_measurements_description),
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.measurements.view"),
                    label = EditorMessage(R.string.nav_modality_listings_measurements_view_label),
                    symbol = "↔",
                    description = EditorMessage(R.string.nav_modality_listings_measurements_view_description),
                    availability = ToolAvailability.PLANNED
                )
            )
        ),
        EditorToolSpec(
            id = EditorToolId("listings.reports"),
            category = ToolCategory.LISTINGS,
            label = EditorMessage(R.string.nav_tool_listings_reports_label),
            symbol = "▤",
            description = EditorMessage(R.string.nav_tool_listings_reports_description),
            activation = ToolActivation.PANEL,
            target = ToolTarget.LISTING,
            availability = ToolAvailability.PLANNED,
            modalities = listOf(
                EditorModalitySpec(
                    id = EditorToolId("listings.reports.view"),
                    label = EditorMessage(R.string.nav_modality_listings_reports_view_label),
                    symbol = "▤",
                    description = EditorMessage(R.string.nav_modality_listings_reports_view_description),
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
    val label: EditorMessage,
    val symbol: String,
    val description: EditorMessage,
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
    val undoLabel: EditorMessage? = null,
    val redoLabel: EditorMessage? = null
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
                                label = EditorMessage(R.string.nav_action_delete_selection_label),
                                symbol = "⌫",
                                description = EditorMessage(R.string.nav_action_delete_opening_description)
                            )
                        )
                        add(
                            ContextActionSpec(
                                id = ContextActionId.FLIP_OPENING_FACE,
                                label = EditorMessage(R.string.nav_action_flip_opening_face_label),
                                symbol = "⇄",
                                description = EditorMessage(R.string.nav_action_flip_opening_face_description)
                            )
                        )
                    }
                    is Selection.Wall -> {
                        add(
                            ContextActionSpec(
                                id = ContextActionId.DELETE_SELECTION,
                                label = EditorMessage(R.string.nav_action_delete_selection_label),
                                symbol = "⌫",
                                description = EditorMessage(R.string.nav_action_delete_selection_description)
                            )
                        )
                        add(
                            ContextActionSpec(
                                id = ContextActionId.REVERSE_WALL,
                                label = EditorMessage(R.string.nav_action_reverse_wall_label),
                                symbol = "⇄",
                                description = EditorMessage(R.string.nav_action_reverse_wall_description)
                            )
                        )
                    }
                    is Selection.None -> Unit
                    else -> {
                        add(
                            ContextActionSpec(
                                id = ContextActionId.DELETE_SELECTION,
                                label = EditorMessage(R.string.nav_action_delete_selection_label),
                                symbol = "⌫",
                                description = EditorMessage(R.string.nav_action_delete_selection_description)
                            )
                        )
                    }
                }
                if (state.canUndo) {
                    add(
                        ContextActionSpec(
                            id = ContextActionId.UNDO,
                            label = state.undoLabel?.let {
                                EditorMessage(R.string.action_undo_with_label, listOf(it))
                            } ?: EditorMessage(R.string.action_undo),
                            symbol = "↶",
                            description = EditorMessage(R.string.nav_action_undo_description)
                        )
                    )
                }
                if (state.canRedo) {
                    add(
                        ContextActionSpec(
                            id = ContextActionId.REDO,
                            label = state.redoLabel?.let {
                                EditorMessage(R.string.action_redo_with_label, listOf(it))
                            } ?: EditorMessage(R.string.action_redo),
                            symbol = "↷",
                            description = EditorMessage(R.string.nav_action_redo_description)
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
