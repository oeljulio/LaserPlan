package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.Selection
import com.personal.laserplan.geometry.GeometryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorPropertySheetPolicyTest {

    private val id = GeometryId.generate()

    private fun principal(selection: Selection) =
        EditorPropertySheetPolicy.fieldsFor(selection, PropertySheetState.PRINCIPAL)

    private fun complete(selection: Selection) =
        EditorPropertySheetPolicy.fieldsFor(selection, PropertySheetState.COMPLETO)

    @Test
    fun seleccionVaciaNoMuestraPropiedades() {
        assertTrue(principal(Selection.None).isEmpty())
        assertTrue(complete(Selection.None).isEmpty())
    }

    @Test
    fun paredPrincipalMuestraLongitudYEspesorYCompletoAnadeConfiguracion() {
        val selection = Selection.Wall(id)
        assertEquals(
            setOf(PropertyField.WALL_LENGTH, PropertyField.WALL_THICKNESS),
            principal(selection)
        )
        assertEquals(
            setOf(
                PropertyField.WALL_LENGTH,
                PropertyField.WALL_THICKNESS,
                PropertyField.WALL_HEIGHT,
                PropertyField.WALL_ANGLE,
                PropertyField.WALL_START_POSITION,
                PropertyField.WALL_SPLIT,
                PropertyField.WALL_REVERSE,
                PropertyField.LAYER,
                PropertyField.ELEMENT_VISIBILITY,
                PropertyField.MATERIAL
            ),
            complete(selection)
        )
        assertTrue(complete(selection).containsAll(principal(selection)))
    }

    @Test
    fun huecoPrincipalMuestraDimensionesYCompletoAnadePosicionCaraPuertaYMarco() {
        val selection = Selection.Opening(id)
        assertEquals(
            setOf(PropertyField.OPENING_WIDTH, PropertyField.OPENING_HEIGHT),
            principal(selection)
        )
        assertEquals(
            setOf(
                PropertyField.OPENING_WIDTH,
                PropertyField.OPENING_HEIGHT,
                PropertyField.OPENING_OFFSET,
                PropertyField.OPENING_DOOR_HINGE,
                PropertyField.OPENING_DOOR_SWING,
                PropertyField.OPENING_FRAME_DEPTH,
                PropertyField.OPENING_FLIP_FACE,
                PropertyField.LAYER,
                PropertyField.ELEMENT_VISIBILITY,
                PropertyField.MATERIAL
            ),
            complete(selection)
        )
        assertFalse(PropertyField.OPENING_DOOR_HINGE in principal(selection))
        assertFalse(PropertyField.OPENING_DOOR_SWING in principal(selection))
    }

    @Test
    fun habitacionPrincipalMuestraNombreYMetricasYCompletoAnadeNumero() {
        val selection = Selection.Room(id)
        assertEquals(
            setOf(PropertyField.ROOM_NAME, PropertyField.ROOM_METRICS),
            principal(selection)
        )
        assertEquals(
            setOf(
                PropertyField.ROOM_NUMBER,
                PropertyField.ROOM_NAME,
                PropertyField.ROOM_METRICS,
                PropertyField.LAYER,
                PropertyField.ELEMENT_VISIBILITY
            ),
            complete(selection)
        )
        assertFalse(PropertyField.ROOM_NUMBER in principal(selection))
    }

    @Test
    fun circuloPrincipalMuestraGeometriaYCompletoAnadeRelleno() {
        val selection = Selection.Circle(id)
        assertEquals(
            setOf(PropertyField.CIRCLE_RADIUS, PropertyField.CIRCLE_CENTER),
            principal(selection)
        )
        assertEquals(
            setOf(
                PropertyField.CIRCLE_RADIUS,
                PropertyField.CIRCLE_CENTER,
                PropertyField.CIRCLE_FILL,
                PropertyField.LAYER,
                PropertyField.ELEMENT_VISIBILITY
            ),
            complete(selection)
        )
        assertFalse(PropertyField.CIRCLE_FILL in principal(selection))
    }

    @Test
    fun rectanguloYLineaSoloOfrecenPropiedadesReales() {
        val rectangle = Selection.Rectangle(id)
        assertEquals(setOf(PropertyField.RECTANGLE_METRICS), principal(rectangle))
        assertEquals(
            setOf(
                PropertyField.RECTANGLE_METRICS,
                PropertyField.RECTANGLE_FILL,
                PropertyField.LAYER,
                PropertyField.ELEMENT_VISIBILITY
            ),
            complete(rectangle)
        )
        val segment = Selection.Segment(id)
        assertEquals(setOf(PropertyField.SEGMENT_LENGTH), principal(segment))
        assertEquals(
            setOf(
                PropertyField.SEGMENT_LENGTH,
                PropertyField.LAYER,
                PropertyField.ELEMENT_VISIBILITY
            ),
            complete(segment)
        )
    }

    @Test
    fun cotaPrincipalMuestraValorYOffsetYCompletoAnadeNivelYLado() {
        val selection = Selection.Dimension(id)
        assertEquals(
            setOf(PropertyField.DIMENSION_VALUE, PropertyField.DIMENSION_OFFSET),
            principal(selection)
        )
        assertEquals(
            setOf(
                PropertyField.DIMENSION_VALUE,
                PropertyField.DIMENSION_OFFSET,
                PropertyField.DIMENSION_TIER,
                PropertyField.DIMENSION_FLIP_SIDE,
                PropertyField.LAYER,
                PropertyField.ELEMENT_VISIBILITY
            ),
            complete(selection)
        )
    }

    @Test
    fun verticeMantieneSusDosCoordenadasEnAmbosEstados() {
        val selection = Selection.Vertex(id)
        assertEquals(
            setOf(PropertyField.VERTEX_X, PropertyField.VERTEX_Y),
            principal(selection)
        )
        assertEquals(
            setOf(
                PropertyField.VERTEX_X,
                PropertyField.VERTEX_Y,
                PropertyField.LAYER,
                PropertyField.ELEMENT_VISIBILITY
            ),
            complete(selection)
        )
    }

    @Test
    fun gestoVerticalCambiaEntreLosDosEstadosConUmbral() {
        assertEquals(
            PropertySheetState.COMPLETO,
            EditorPropertySheetPolicy.stateAfterVerticalDrag(
                current = PropertySheetState.PRINCIPAL,
                totalDragPx = -30f,
                thresholdPx = 24f
            )
        )
        assertEquals(
            PropertySheetState.PRINCIPAL,
            EditorPropertySheetPolicy.stateAfterVerticalDrag(
                current = PropertySheetState.COMPLETO,
                totalDragPx = 30f,
                thresholdPx = 24f
            )
        )
        assertEquals(
            PropertySheetState.PRINCIPAL,
            EditorPropertySheetPolicy.stateAfterVerticalDrag(
                current = PropertySheetState.PRINCIPAL,
                totalDragPx = -10f,
                thresholdPx = 24f
            )
        )
        assertEquals(
            PropertySheetState.COMPLETO,
            EditorPropertySheetPolicy.stateAfterVerticalDrag(
                current = PropertySheetState.COMPLETO,
                totalDragPx = 10f,
                thresholdPx = 24f
            )
        )
    }
}
