package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.edit.GeometryHit

/**
 * Modo de edición legado de ejecución de las herramientas de lienzo.
 *
 * La navegación se define en el catálogo declarativo
 * (`editor.navigation.EditorToolCatalog`); este enum se conserva como detalle
 * de ejecución de los gestos existentes y para compatibilidad con el editor.
 *
 * - `RECTANGLE` conserva la semántica histórica de pared rectangular
 *   (crea `WallElement` reales con reutilización topológica).
 * - `GEOMETRY_RECTANGLE` es la primitiva geométrica independiente de Dibujar:
 *   nunca crea paredes.
 */
enum class EditorMode {
    SELECT,
    SELECT_MULTIPLE,
    TRANSFORM_MOVE,
    TRANSFORM_COPY,
    TRANSFORM_ROTATE,
    TRANSFORM_MIRROR,
    MODIFY_TRIM,
    MODIFY_EXTEND,
    MODIFY_OFFSET,
    WALL,
    RECTANGLE,
    GEOMETRY_RECTANGLE,
    LINE,
    CIRCLE,
    ROOM,
    DOOR,
    WINDOW,
    MEASURE,
    DIMENSION_LINEAR,
    DIMENSION_ALIGNED
}

/**
 * Indica si el modo es una modalidad de selección (directa o múltiple).
 * Conserva el chrome de navegación y el panel de propiedades.
 */
fun EditorMode.isSelectionMode(): Boolean =
    this == EditorMode.SELECT || this == EditorMode.SELECT_MULTIPLE

/** Indica si el modo es una transformación F6.4 sobre la selección actual. */
fun EditorMode.isTransformMode(): Boolean = when (this) {
    EditorMode.TRANSFORM_MOVE,
    EditorMode.TRANSFORM_COPY,
    EditorMode.TRANSFORM_ROTATE,
    EditorMode.TRANSFORM_MIRROR -> true
    else -> false
}

/** Indica si el modo es una herramienta de modificación F6.4. */
fun EditorMode.isModifyMode(): Boolean = when (this) {
    EditorMode.MODIFY_TRIM,
    EditorMode.MODIFY_EXTEND,
    EditorMode.MODIFY_OFFSET -> true
    else -> false
}

/**
 * Indica si el modo corresponde a una modalidad de acotación arquitectónica.
 */
fun EditorMode.isDimensionMode(): Boolean =
    this == EditorMode.DIMENSION_LINEAR || this == EditorMode.DIMENSION_ALIGNED

/**
 * Categorías fijas de la barra inferior, en orden funcional obligatorio.
 *
 * Es la única fuente de categorías; el catálogo de herramientas las referencia
 * y la UI no debe declarar categorías propias.
 */
enum class ToolCategory(val label: EditorMessage) {
    EDIT(EditorMessage(R.string.category_edit)),
    BUILD(EditorMessage(R.string.category_build)),
    MEASURE(EditorMessage(R.string.category_measure)),
    DRAWING(EditorMessage(R.string.category_drawing)),
    LISTINGS(EditorMessage(R.string.category_listings))
}

/**
 * Estado de selección en el editor.
 */
sealed interface Selection {
    /**
     * No hay nada seleccionado.
     */
    data object None : Selection

    /**
     * Un vértice está seleccionado.
     */
    data class Vertex(val id: GeometryId) : Selection

    /**
     * Una pared está seleccionada.
     */
    data class Wall(val id: GeometryId) : Selection

    /**
     * Un hueco está seleccionado.
     */
    data class Opening(val id: GeometryId) : Selection

    /**
     * Una habitación está seleccionada.
     */
    data class Room(val id: GeometryId) : Selection

    /**
     * Un círculo no topológico está seleccionado.
     */
    data class Circle(val id: GeometryId) : Selection

    /**
     * Un segmento geométrico independiente está seleccionado.
     */
    data class Segment(val id: GeometryId) : Selection

    /**
     * Un rectángulo geométrico independiente está seleccionado.
     */
    data class Rectangle(val id: GeometryId) : Selection

    /**
     * Una cota arquitectónica está seleccionada.
     */
    data class Dimension(val id: GeometryId) : Selection

    /**
     * Varios elementos están seleccionados simultáneamente.
     *
     * Solo almacena identidades únicas y no se anida: la normalización del
     * ViewModel colapsa a simple/`None` cuando quedan 0 o 1 elementos válidos.
     */
    data class Multiple(val ids: Set<GeometryId>) : Selection {
        init {
            require(ids.isNotEmpty()) {
                "Selection.Multiple requiere al menos un identificador"
            }
        }
    }
}

/**
 * Identificadores de todos los elementos de la selección en orden canónico.
 */
fun Selection.selectedIds(): List<GeometryId> = when (this) {
    Selection.None -> emptyList()
    is Selection.Multiple -> ids.sortedBy { it.value }
    is Selection.Vertex -> listOf(id)
    is Selection.Wall -> listOf(id)
    is Selection.Opening -> listOf(id)
    is Selection.Room -> listOf(id)
    is Selection.Circle -> listOf(id)
    is Selection.Segment -> listOf(id)
    is Selection.Rectangle -> listOf(id)
    is Selection.Dimension -> listOf(id)
}

/**
 * Número de elementos seleccionados.
 */
fun Selection.selectedCount(): Int = selectedIds().size

/**
 * Convierte el resultado geométrico de un hit-test en selección de editor.
 */
fun GeometryHit.toSelection(): Selection = when (this) {
    GeometryHit.None -> Selection.None
    is GeometryHit.Vertex -> Selection.Vertex(id)
    is GeometryHit.Wall -> Selection.Wall(id)
    is GeometryHit.Opening -> Selection.Opening(id)
    is GeometryHit.Room -> Selection.Room(id)
    is GeometryHit.Circle -> Selection.Circle(id)
    is GeometryHit.Segment -> Selection.Segment(id)
    is GeometryHit.Rectangle -> Selection.Rectangle(id)
    is GeometryHit.Dimension -> Selection.Dimension(id)
}

/**
 * Convierte un identificador de elemento y el snapshot del plano en la
 * selección simple correspondiente, o null si no existe/tipo desconocido.
 */
fun selectionForId(
    id: GeometryId,
    snapshot: Map<GeometryId, com.personal.laserplan.geometry.GeometryElement>
): Selection? = when (snapshot[id]) {
    is com.personal.laserplan.geometry.VertexElement -> Selection.Vertex(id)
    is com.personal.laserplan.geometry.WallElement -> Selection.Wall(id)
    is com.personal.laserplan.geometry.WallOpeningElement -> Selection.Opening(id)
    is com.personal.laserplan.geometry.RoomElement -> Selection.Room(id)
    is com.personal.laserplan.geometry.CircleElement -> Selection.Circle(id)
    is com.personal.laserplan.geometry.SegmentElement -> Selection.Segment(id)
    is com.personal.laserplan.geometry.RectangleElement -> Selection.Rectangle(id)
    is com.personal.laserplan.geometry.DimensionElement -> Selection.Dimension(id)
    else -> null
}

/**
 * Normaliza una colección de identificadores en una selección canónica:
 * vacío → None, uno → selección simple, varios → Multiple ordenado por ID.
 */
fun selectionFromIds(
    ids: Collection<GeometryId>,
    snapshot: Map<GeometryId, com.personal.laserplan.geometry.GeometryElement>
): Selection {
    val single = ids.sortedBy { it.value }
        .mapNotNull { selectionForId(it, snapshot) }
    return when (single.size) {
        0 -> Selection.None
        1 -> single.single()
        else -> Selection.Multiple(single.map { it.selectedIds().single() }.toSet())
    }
}