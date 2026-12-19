package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.LevelPlan
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Integración F6.2 en el ViewModel: nivel activo, filtrado de UI/hit,
 * creación de entidades en el nivel activo, gestión y Undo/Redo de niveles.
 */
class LevelEditorTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) = viewModel.onIntent(intent)

    private fun screen(worldX: Double, worldY: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(worldX, worldY))

    private fun drawCircle(centerX: Double, centerY: Double, radius: Double) {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetMode(EditorMode.CIRCLE))
        send(EditorIntent.DragStart(screen(centerX, centerY)))
        send(EditorIntent.DragMove(screen(centerX + radius, centerY)))
        send(EditorIntent.DragEnd)
        assertNull(state().errorMessage)
    }

    private fun createLevel(
        name: String,
        elevation: Double = 3000.0,
        height: Double = 2800.0
    ): LevelId {
        send(EditorIntent.CreateLevel(name, elevation, height))
        assertNull(state().errorMessage)
        return state().activeLevelId
    }

    @Test
    fun crearNivelLoSeleccionaYFiltraElLienzoActivo() {
        assertEquals(1, state().levels.size)
        assertEquals(LevelId.DEFAULT, state().activeLevelId)
        assertTrue(state().planSnapshot.isEmpty())

        val upperId = createLevel("Planta primera", 3000.0, 2800.0)
        assertEquals(upperId, state().activeLevelId)
        assertEquals(2, state().levels.size)
        assertEquals(listOf(LevelId.DEFAULT, upperId), state().levels.map { it.id })
        assertTrue(state().planSnapshot.isEmpty())
        assertEquals(
            EditorMessage(R.string.status_level_created),
            state().statusMessage
        )

        drawCircle(0.0, 0.0, 500.0)
        val created = state().planSnapshot.values.filterIsInstance<CircleElement>().single()
        assertEquals(upperId, created.levelId)
        assertEquals(upperId, model.get(created.id).levelId)
        assertEquals(1, model.snapshot().size)

        // El nivel por defecto no muestra elementos del otro nivel.
        send(EditorIntent.SetActiveLevel(LevelId.DEFAULT))
        assertEquals(LevelId.DEFAULT, state().activeLevelId)
        assertTrue(state().planSnapshot.isEmpty())
        assertEquals(0, state().roomListings.size)

        // Selección de un elemento invisible en el nivel activo se limpia.
        send(EditorIntent.SetActiveLevel(upperId))
        assertTrue(state().planSnapshot.containsKey(created.id))

        // Cambiar de nivel limpia selección y borrador.
        send(EditorIntent.SetSelection(Selection.Circle(created.id)))
        assertEquals(Selection.Circle(created.id), state().selection)
        send(EditorIntent.SetActiveLevel(LevelId.DEFAULT))
        assertEquals(Selection.None, state().selection)
        assertNull(state().wallChainStart)
    }

    @Test
    fun hitYSeleccionRespetanNivelActivo() {
        val upperId = createLevel("Planta 2")
        drawCircle(0.0, 0.0, 800.0)
        send(EditorIntent.ExitTool)
        val circleId = state().planSnapshot.values.filterIsInstance<CircleElement>().single().id

        // Tocar en el nivel activo selecciona el círculo.
        send(EditorIntent.SetMode(EditorMode.SELECT))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertEquals(Selection.Circle(circleId), state().selection)

        // El mismo toque en el nivel por defecto no ve geometría del otro nivel.
        send(EditorIntent.SetActiveLevel(LevelId.DEFAULT))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertEquals(Selection.None, state().selection)

        // Volver al nivel superior permite seleccionarlo de nuevo.
        send(EditorIntent.SetActiveLevel(upperId))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertEquals(Selection.Circle(circleId), state().selection)
    }

    @Test
    fun paredHuecoHabitacionYCotaSeAsocianAlNivelActivo() {
        val upperId = createLevel("Planta 2")
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetMode(EditorMode.RECTANGLE))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(2000.0, 1500.0)))
        send(EditorIntent.DragEnd)
        send(EditorIntent.ExitTool)
        assertNull(state().errorMessage)
        val walls = state().planSnapshot.values.filterIsInstance<WallElement>()
        assertEquals(4, walls.size)
        assertTrue(walls.all { it.levelId == upperId })
        val vertices = state().planSnapshot.values.filterIsInstance<VertexElement>()
        assertTrue(vertices.all { it.levelId == upperId })

        // Crear habitación en el nivel activo.
        send(EditorIntent.SetMode(EditorMode.ROOM))
        send(EditorIntent.Tap(screen(1000.0, 750.0)))
        send(EditorIntent.ConfirmRoomCreation("001", "Sala alta"))
        send(EditorIntent.ExitTool)
        val room = state().planSnapshot.values.filterIsInstance<RoomElement>().single()
        assertEquals(upperId, room.levelId)

        // Añadir hueco a una pared del nivel activo.
        val bottomWall = walls.first { it.axis.start.y == 0.0 && it.axis.end.y == 0.0 }
        send(EditorIntent.SetMode(EditorMode.DOOR))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        send(EditorIntent.ExitTool)
        val opening = state().planSnapshot.values.filterIsInstance<com.personal.laserplan.geometry.WallOpeningElement>().single()
        assertEquals(upperId, opening.levelId)
        assertEquals(bottomWall.id, opening.wallId)

        // Cota manual entre dos vértices del nivel activo.
        val startVertex = vertices.first()
        val endVertex = vertices.first { it.id != startVertex.id }
        send(
            EditorIntent.CreateDimension(
                VertexRef(startVertex.id),
                VertexRef(endVertex.id),
                com.personal.laserplan.geometry.DimensionOrientation.HORIZONTAL,
                offsetMm = 600.0
            )
        )
        val dimension = state().planSnapshot.values.filterIsInstance<DimensionElement>().single()
        assertEquals(upperId, dimension.levelId)

        // En el nivel por defecto no aparece nada de esa planta.
        send(EditorIntent.SetActiveLevel(LevelId.DEFAULT))
        assertTrue(state().planSnapshot.isEmpty())
        assertTrue(state().roomListings.isEmpty())
        assertTrue(state().unresolvedDimensionIds.isEmpty())
    }

    @Test
    fun editarReordenarYEliminarNivelesConUndoRedo() {
        val upperId = createLevel("Planta 2", 3000.0, 2800.0)
        send(EditorIntent.UpdateLevel(upperId, "Planta Alta", 3200.0, 2700.0))
        assertEquals("Planta Alta", state().levels.first { it.id == upperId }.name)
        assertEquals(3200.0, state().levels.first { it.id == upperId }.elevationMm, 1e-9)
        assertEquals(2700.0, state().levels.first { it.id == upperId }.heightMm, 1e-9)
        assertEquals(
            EditorMessage(R.string.status_level_updated),
            state().statusMessage
        )

        send(EditorIntent.ReorderLevel(upperId, 0))
        assertEquals(listOf(upperId, LevelId.DEFAULT), state().levels.map { it.id })
        assertEquals(
            EditorMessage(R.string.status_level_reordered),
            state().statusMessage
        )

        // Undo del reordenado, de la edición y de la creación.
        send(EditorIntent.Undo)
        assertEquals(listOf(LevelId.DEFAULT, upperId), state().levels.map { it.id })
        assertEquals("Planta Alta", state().levels.first { it.id == upperId }.name)
        assertEquals(3200.0, state().levels.first { it.id == upperId }.elevationMm, 1e-9)

        send(EditorIntent.Undo)
        assertEquals("Planta 2", state().levels.first { it.id == upperId }.name)
        assertEquals(3000.0, state().levels.first { it.id == upperId }.elevationMm, 1e-9)

        send(EditorIntent.Undo)
        assertEquals(listOf(LevelId.DEFAULT), state().levels.map { it.id })
        assertEquals(LevelId.DEFAULT, state().activeLevelId)

        // Redo restaura la creación y los cambios sucesivos.
        send(EditorIntent.Redo)
        assertEquals(2, state().levels.size)
        val restoredId = state().levels.last().id
        assertEquals("Planta 2", state().levels.last().name)
        send(EditorIntent.Redo)
        assertEquals("Planta Alta", state().levels.last().name)
        send(EditorIntent.Redo)
        assertEquals(restoredId, state().levels.first().id)

        // Eliminar un nivel vacío se puede deshacer y rehacer.
        send(EditorIntent.DeleteLevel(restoredId))
        assertEquals(listOf(LevelId.DEFAULT), state().levels.map { it.id })
        assertEquals(
            EditorMessage(R.string.status_level_deleted),
            state().statusMessage
        )
        send(EditorIntent.Undo)
        assertEquals(2, state().levels.size)
        send(EditorIntent.Redo)
        assertEquals(listOf(LevelId.DEFAULT), state().levels.map { it.id })
    }

    @Test
    fun eliminarNivelConElementosOElUltimoSeRechazaSinCambios() {
        val upperId = createLevel("Planta 2")
        drawCircle(0.0, 0.0, 500.0)
        val levelsBefore = state().levels
        val snapshotBefore = model.snapshot()
        val revBefore = model.currentRevision()

        send(EditorIntent.DeleteLevel(upperId))
        assertNotNull(state().errorMessage)
        assertEquals(EditorMessage(R.string.error_level_delete_not_empty), state().errorMessage)
        assertEquals(levelsBefore, state().levels)
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(revBefore, model.currentRevision())

        // El último nivel restante tampoco se puede eliminar.
        val freshVm = EditorViewModel(GeometryModel())
        freshVm.onIntent(EditorIntent.DeleteLevel(LevelId.DEFAULT))
        assertEquals(
            EditorMessage(R.string.error_level_delete_last),
            freshVm.state.value.errorMessage
        )
        assertEquals(1, freshVm.state.value.levels.size)
        assertEquals(LevelId.DEFAULT, freshVm.state.value.activeLevelId)
    }

    @Test
    fun cotasExterioresSeGeneranYReemplazanSoloEnElNivelActivo() {
        val upperId = createLevel("Planta 2")
        FloorPlan.createRectangle(
            model,
            Point2D(3000.0, 0.0),
            Point2D(6000.0, 3000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Baja",
            levelId = LevelId.DEFAULT
        )
        // Nota: el modelo cambió fuera del ViewModel; refrescamos con una acción.
        send(EditorIntent.CreateLevel("Planta 3", 6000.0, 2600.0))
        val upper2Id = state().activeLevelId
        send(EditorIntent.SetActiveLevel(upperId))
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            thicknessMm = 150.0,
            createRoom = true,
            roomName = "Alta",
            levelId = upperId
        )
        // Refresco mediante toggle de rejilla no recalcula snapshot; usamos
        // un cambio de nivel para forzar refresh coherente con el modelo.
        send(EditorIntent.SetActiveLevel(upper2Id))
        send(EditorIntent.SetActiveLevel(upperId))
        assertTrue(state().planSnapshot.values.all { it.levelId == upperId })

        send(EditorIntent.PreviewExteriorDimensions(replaceGenerated = false))
        assertFalse(state().dimensionExteriorPreview.isEmpty())
        assertTrue(state().dimensionExteriorPreview.all { it.levelId == upperId })
        send(EditorIntent.ConfirmExteriorDimensions)
        val upperDimensions = state().planSnapshot.values.filterIsInstance<DimensionElement>()
        assertTrue(upperDimensions.isNotEmpty())
        assertTrue(upperDimensions.all { it.levelId == upperId })
        val firstAllowedIds = upperDimensions.map { it.id }.toSet()

        // La generación/reemplazo en el nivel por defecto no elimina las del superior.
        send(EditorIntent.SetActiveLevel(LevelId.DEFAULT))
        send(EditorIntent.PreviewExteriorDimensions(replaceGenerated = true))
        send(EditorIntent.ConfirmExteriorDimensions)
        val defaultDimensions = state().planSnapshot.values.filterIsInstance<DimensionElement>()
        assertTrue(defaultDimensions.isNotEmpty())
        assertTrue(defaultDimensions.all { it.levelId == LevelId.DEFAULT })
        val upperStillThere = model.snapshot().values.filterIsInstance<DimensionElement>()
            .filter { it.levelId == upperId }
        assertEquals(firstAllowedIds, upperStillThere.map { it.id }.toSet())
    }
}
