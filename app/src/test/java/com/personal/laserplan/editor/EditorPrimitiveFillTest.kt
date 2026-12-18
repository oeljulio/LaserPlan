package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.WallElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EditorPrimitiveFillTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun canvas() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
    }

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    private fun tapWorld(x: Double, y: Double) {
        send(EditorIntent.Tap(screen(x, y)))
    }

    private fun activate(modality: String) {
        send(EditorIntent.ActivateModality(EditorToolId(modality)))
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun rectanguloYcirculoNuevosTienenRellenoNullPorDefecto() {
        val rectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0)
        )
        val circleId = FloorPlan.createCircle(model, Point2D(4000.0, 500.0), 300.0)
        viewModel = EditorViewModel(model)
        canvas()

        assertNull((state().planSnapshot[rectangleId] as RectangleElement).fill)
        assertNull((state().planSnapshot[circleId] as CircleElement).fill)
    }

    @Test
    fun dibujarRectanguloYCirculoPorToquesCreanSinRelleno() {
        canvas()
        activate("draw.rectangle")
        tapWorld(0.0, 0.0)
        tapWorld(1000.0, 500.0)
        val rectangle = model.snapshot().values.filterIsInstance<RectangleElement>().single()
        assertNull(rectangle.fill)
        assertFalse(state().isDraftActive)
        assertNull(state().errorMessage)

        activate("draw.circle")
        tapWorld(2000.0, 2000.0)
        tapWorld(2500.0, 2000.0)
        val circle = model.snapshot().values.filterIsInstance<CircleElement>().single()
        assertNull(circle.fill)
        assertFalse(state().isDraftActive)
        assertNull(state().errorMessage)
        assertTrue(model.snapshot().values.none { it is WallElement })
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun editarRellenoDeCirculoConservaGeometriaYSeRevierteConUndoRedo() {
        val circleId = FloorPlan.createCircle(model, Point2D(1000.0, 500.0), 250.0)
        viewModel = EditorViewModel(model)
        canvas()
        val original = model.get(circleId) as CircleElement
        send(EditorIntent.SetSelection(Selection.Circle(circleId)))

        val fill = FillStyle(0x802E7D32L)
        send(EditorIntent.SetCircleFill(fill))

        val filled = model.get(circleId) as CircleElement
        assertEquals(fill, filled.fill)
        assertEquals(original.center, filled.center)
        assertEquals(original.radiusMm, filled.radiusMm, 1e-9)
        assertEquals(original.id, filled.id)
        assertTrue(state().canUndo)
        assertEquals(EditorMessage(R.string.status_fill_updated), state().statusMessage)
        assertNull(state().errorMessage)
        assertEquals(Selection.Circle(circleId), state().selection)

        send(EditorIntent.Undo)
        assertNull((model.get(circleId) as CircleElement).fill)
        assertEquals(original, model.get(circleId))
        assertTrue(state().canRedo)

        send(EditorIntent.Redo)
        assertEquals(fill, (model.get(circleId) as CircleElement).fill)
        assertEquals(original.center, (model.get(circleId) as CircleElement).center)
        assertEquals(original.radiusMm, (model.get(circleId) as CircleElement).radiusMm, 1e-9)

        // Quitar el relleno también es reversible.
        send(EditorIntent.SetCircleFill(null))
        assertNull((model.get(circleId) as CircleElement).fill)
        assertEquals(EditorMessage(R.string.status_fill_disabled), state().statusMessage)
        send(EditorIntent.Undo)
        assertEquals(fill, (model.get(circleId) as CircleElement).fill)
        send(EditorIntent.Redo)
        assertNull((model.get(circleId) as CircleElement).fill)
    }

    @Test
    fun editarRellenoDeRectanguloConservaGeometriaYSeRevierteConUndoRedo() {
        val rectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0)
        )
        viewModel = EditorViewModel(model)
        canvas()
        val original = model.get(rectangleId) as RectangleElement
        send(EditorIntent.SetSelection(Selection.Rectangle(rectangleId)))

        val fill = FillStyle(0x66FF9800L)
        send(EditorIntent.SetRectangleFill(fill))

        val filled = model.get(rectangleId) as RectangleElement
        assertEquals(fill, filled.fill)
        assertEquals(original.cornerA, filled.cornerA)
        assertEquals(original.cornerB, filled.cornerB)
        assertEquals(original.id, filled.id)
        assertTrue(state().canUndo)
        assertEquals(EditorMessage(R.string.status_fill_updated), state().statusMessage)
        assertNull(state().errorMessage)

        send(EditorIntent.Undo)
        assertNull((model.get(rectangleId) as RectangleElement).fill)
        assertEquals(original, model.get(rectangleId))
        assertTrue(state().canRedo)

        send(EditorIntent.Redo)
        assertEquals(fill, (model.get(rectangleId) as RectangleElement).fill)
        assertEquals(original.cornerA, (model.get(rectangleId) as RectangleElement).cornerA)
        assertEquals(original.cornerB, (model.get(rectangleId) as RectangleElement).cornerB)

        send(EditorIntent.SetRectangleFill(null))
        assertNull((model.get(rectangleId) as RectangleElement).fill)
        send(EditorIntent.Undo)
        assertEquals(fill, (model.get(rectangleId) as RectangleElement).fill)
    }

    @Test
    fun cambiarRellenoNoAlteraParedesHabitacionesNiOtrosElementos() {
        val rectangleWall = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val roomId = rectangleWall.roomId!!
        val circleId = FloorPlan.createCircle(model, Point2D(2000.0, 1500.0), 300.0)
        val geometricRectId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(5000.0, 0.0),
            Point2D(6000.0, 1000.0)
        )
        viewModel = EditorViewModel(model)
        canvas()
        val wallsBefore = model.snapshot().values.filterIsInstance<WallElement>().toList()
        val roomBefore = model.get(roomId) as RoomElement
        val otherRectBefore = model.get(geometricRectId) as RectangleElement
        val circleBefore = model.get(circleId) as CircleElement

        send(EditorIntent.SetSelection(Selection.Circle(circleId)))
        send(EditorIntent.SetCircleFill(FillStyle(0x6678909CL)))
        send(EditorIntent.SetSelection(Selection.Rectangle(geometricRectId)))
        send(EditorIntent.SetRectangleFill(FillStyle(0x66795548L)))

        assertEquals(wallsBefore, model.snapshot().values.filterIsInstance<WallElement>().toList())
        assertEquals(roomBefore, model.get(roomId))
        assertEquals(
            otherRectBefore.cornerA to otherRectBefore.cornerB,
            (model.get(geometricRectId) as RectangleElement).let { it.cornerA to it.cornerB }
        )
        assertEquals(
            circleBefore.center to circleBefore.radiusMm,
            (model.get(circleId) as CircleElement).let { it.center to it.radiusMm }
        )
        assertNotEquals(otherRectBefore.fill, (model.get(geometricRectId) as RectangleElement).fill)
        assertNotNull((model.get(circleId) as CircleElement).fill)
        FloorPlan.validatePlan(model.snapshot())

        // Undo/Redo devuelve las dos ediciones de relleno sin tocar paredes/habitación.
        send(EditorIntent.Undo)
        assertNull((model.get(geometricRectId) as RectangleElement).fill)
        assertNotNull((model.get(circleId) as CircleElement).fill)
        send(EditorIntent.Undo)
        assertNull((model.get(circleId) as CircleElement).fill)
        assertEquals(roomBefore, model.get(roomId))
    }

    @Test
    fun cambioDeRellenoNoDependeDeSeleccionDeOtroTipoYNoMutaSiNoHaySeleccion() {
        val circleId = FloorPlan.createCircle(model, Point2D(1000.0, 500.0), 200.0)
        val rectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(500.0, 500.0)
        )
        viewModel = EditorViewModel(model)
        canvas()
        val snapshotBefore = model.snapshot()

        // Sin selección: no debe mutar nada.
        send(EditorIntent.SetCircleFill(FillStyle(0xFF112233L)))
        send(EditorIntent.SetRectangleFill(FillStyle(0xFF445566L)))
        assertEquals(snapshotBefore, model.snapshot())
        assertFalse(state().canUndo)

        // Seleccionar un tipo y emitir el intent del otro no altera el modelo.
        send(EditorIntent.SetSelection(Selection.Circle(circleId)))
        send(EditorIntent.SetRectangleFill(FillStyle(0xFF445566L)))
        assertEquals(snapshotBefore, model.snapshot())
        assertFalse(state().canUndo)

        send(EditorIntent.SetSelection(Selection.Rectangle(rectangleId)))
        send(EditorIntent.SetCircleFill(FillStyle(0xFF112233L)))
        assertEquals(snapshotBefore, model.snapshot())
        assertFalse(state().canUndo)
    }
}
