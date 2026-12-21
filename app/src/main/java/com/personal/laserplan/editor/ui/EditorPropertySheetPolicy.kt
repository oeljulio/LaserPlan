package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.Selection

/**
 * Estados del bottom sheet de propiedades. Solo existen dos: Principal
 * (propiedades esenciales y frecuentes) y Completo (todas las propiedades
 * editables necesarias para configurar el objeto seleccionado).
 */
internal enum class PropertySheetState {
    PRINCIPAL,
    COMPLETO
}

/**
 * Propiedades y acciones reales del editor que el panel puede presentar.
 * Cada entrada corresponde a un control con funcionalidad existente en el
 * ViewModel; no se declaran campos ficticios.
 */
internal enum class PropertyField {
    VERTEX_X,
    VERTEX_Y,
    WALL_LENGTH,
    WALL_THICKNESS,
    WALL_HEIGHT,
    WALL_ANGLE,
    WALL_START_POSITION,
    WALL_SPLIT,
    WALL_REVERSE,
    OPENING_WIDTH,
    OPENING_HEIGHT,
    OPENING_OFFSET,
    OPENING_DOOR_HINGE,
    OPENING_DOOR_SWING,
    OPENING_FRAME_DEPTH,
    OPENING_FLIP_FACE,
    ROOM_NUMBER,
    ROOM_NAME,
    ROOM_METRICS,
    CIRCLE_RADIUS,
    CIRCLE_CENTER,
    CIRCLE_FILL,
    SEGMENT_LENGTH,
    RECTANGLE_METRICS,
    RECTANGLE_FILL,
    DIMENSION_VALUE,
    DIMENSION_OFFSET,
    DIMENSION_TIER,
    DIMENSION_FLIP_SIDE,
    LAYER,
    ELEMENT_VISIBILITY,
    MATERIAL
}

/**
 * Política pura del panel de propiedades: contenido por tipo de entidad y
 * estado, y transición determinista del gesto vertical del bottom sheet.
 */
internal object EditorPropertySheetPolicy {

    const val DRAG_SWITCH_THRESHOLD_DP: Float = 24f

    private val VERTEX_FIELDS = setOf(
        PropertyField.VERTEX_X,
        PropertyField.VERTEX_Y
    )

    private val WALL_PRINCIPAL = setOf(
        PropertyField.WALL_LENGTH,
        PropertyField.WALL_THICKNESS
    )

    private val WALL_COMPLETE = WALL_PRINCIPAL + setOf(
        PropertyField.WALL_HEIGHT,
        PropertyField.WALL_ANGLE,
        PropertyField.WALL_START_POSITION,
        PropertyField.WALL_SPLIT,
        PropertyField.WALL_REVERSE
    )

    private val OPENING_PRINCIPAL = setOf(
        PropertyField.OPENING_WIDTH,
        PropertyField.OPENING_HEIGHT
    )

    private val OPENING_COMPLETE = OPENING_PRINCIPAL + setOf(
        PropertyField.OPENING_OFFSET,
        PropertyField.OPENING_DOOR_HINGE,
        PropertyField.OPENING_DOOR_SWING,
        PropertyField.OPENING_FRAME_DEPTH,
        PropertyField.OPENING_FLIP_FACE
    )

    private val ROOM_PRINCIPAL = setOf(
        PropertyField.ROOM_NAME,
        PropertyField.ROOM_METRICS
    )

    private val ROOM_COMPLETE = ROOM_PRINCIPAL + setOf(
        PropertyField.ROOM_NUMBER
    )

    private val CIRCLE_PRINCIPAL = setOf(
        PropertyField.CIRCLE_RADIUS,
        PropertyField.CIRCLE_CENTER
    )

    private val CIRCLE_COMPLETE = CIRCLE_PRINCIPAL + setOf(
        PropertyField.CIRCLE_FILL
    )

    private val SEGMENT_FIELDS = setOf(
        PropertyField.SEGMENT_LENGTH
    )

    private val RECTANGLE_PRINCIPAL = setOf(
        PropertyField.RECTANGLE_METRICS
    )

    private val RECTANGLE_COMPLETE = RECTANGLE_PRINCIPAL + setOf(
        PropertyField.RECTANGLE_FILL
    )

    private val DIMENSION_PRINCIPAL = setOf(
        PropertyField.DIMENSION_VALUE,
        PropertyField.DIMENSION_OFFSET
    )

    private val DIMENSION_COMPLETE = DIMENSION_PRINCIPAL + setOf(
        PropertyField.DIMENSION_TIER,
        PropertyField.DIMENSION_FLIP_SIDE
    )

    fun fieldsFor(
        selection: Selection,
        state: PropertySheetState
    ): Set<PropertyField> {
        val base = when (selection) {
            Selection.None -> emptySet()
            is Selection.Vertex -> VERTEX_FIELDS
            is Selection.Wall ->
                if (state == PropertySheetState.PRINCIPAL) WALL_PRINCIPAL else WALL_COMPLETE
            is Selection.Opening ->
                if (state == PropertySheetState.PRINCIPAL) OPENING_PRINCIPAL else OPENING_COMPLETE
            is Selection.Room ->
                if (state == PropertySheetState.PRINCIPAL) ROOM_PRINCIPAL else ROOM_COMPLETE
            is Selection.Circle ->
                if (state == PropertySheetState.PRINCIPAL) CIRCLE_PRINCIPAL else CIRCLE_COMPLETE
            is Selection.Segment -> SEGMENT_FIELDS
            is Selection.Rectangle ->
                if (state == PropertySheetState.PRINCIPAL) RECTANGLE_PRINCIPAL else RECTANGLE_COMPLETE
            is Selection.Dimension ->
                if (state == PropertySheetState.PRINCIPAL) DIMENSION_PRINCIPAL else DIMENSION_COMPLETE
            is Selection.Multiple -> emptySet()
        }
        if (selection == Selection.None || selection is Selection.Multiple ||
            state != PropertySheetState.COMPLETO
        ) {
            return base
        }
        val styleFields = mutableSetOf(
            PropertyField.LAYER,
            PropertyField.ELEMENT_VISIBILITY
        )
        if (selection is Selection.Wall || selection is Selection.Opening) {
            styleFields.add(PropertyField.MATERIAL)
        }
        return base + styleFields
    }

    /**
     * Deslizar hacia arriba (delta negativo) expande a Completo; hacia abajo
     * (delta positivo) colapsa a Principal. Si no se supera el umbral se
     * conserva el estado actual.
     */
    fun stateAfterVerticalDrag(
        current: PropertySheetState,
        totalDragPx: Float,
        thresholdPx: Float
    ): PropertySheetState = when {
        totalDragPx <= -thresholdPx -> PropertySheetState.COMPLETO
        totalDragPx >= thresholdPx -> PropertySheetState.PRINCIPAL
        else -> current
    }
}
