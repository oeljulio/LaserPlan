package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorErrorMessages
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.edit.SnapKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Integración F6.3 en EditorViewModel: catálogos, asignación, visibilidad,
 * bloqueo, hit-test, SNAP, RAW_UNION, Undo/Redo y errores.
 */
class LayerMaterialEditorTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) = viewModel.onIntent(intent)

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetGrid(false, 100.0))
    }

    @Test
    fun crearEditarYUndoRedoDeCatalogosDeCapasYMateriales() {
        send(EditorIntent.CreateLayer("Muros", 0xFF123456L, 0.5, true))
        assertEquals(2, state().layers.size)
        val layerId = state().layers.first { it.name == "Muros" }.id
        assertTrue(state().canUndo)

        send(EditorIntent.UpdateLayer(layerId, "Muros 2", 0xFF654321L, 0.75, false, false, true))
        val updated = state().layers.first { it.id == layerId }
        assertEquals("Muros 2", updated.name)
        assertEquals(0xFF654321L, updated.colorArgb)
        assertEquals(0.75, updated.lineWidthMm, 1e-9)
        assertFalse(updated.printEnabled)
        assertFalse(updated.visible)
        assertTrue(updated.locked)

        send(EditorIntent.Undo)
        assertTrue(state().layers.first { it.id == layerId }.visible)
        assertFalse(state().layers.first { it.id == layerId }.locked)
        send(EditorIntent.Redo)
        assertFalse(state().layers.first { it.id == layerId }.visible)

        // La capa predeterminada no se elimina.
        send(EditorIntent.DeleteLayer(LayerId.DEFAULT))
        assertEquals(EditorErrorMessages.LAYER_DELETE_DEFAULT, state().errorMessage)

        send(EditorIntent.CreateLayer("Vacía", 0xFF000000L, 0.25, true))
        val emptyLayerId = state().layers.first { it.name == "Vacía" }.id
        send(EditorIntent.DeleteLayer(emptyLayerId))
        assertTrue(state().layers.none { it.id == emptyLayerId })
        send(EditorIntent.Undo)
        assertTrue(state().layers.any { it.id == emptyLayerId })

        send(EditorIntent.CreateMaterial("Ladrillo", "Muro", 0xFFAA5500L, MaterialPattern.DIAGONAL_HATCH))
        assertEquals(1, state().materials.size)
        val materialId = state().materials.single().id
        send(
            EditorIntent.UpdateMaterial(
                materialId,
                "Ladrillo visto",
                "Fachada",
                0xFFBB6600L,
                MaterialPattern.CROSS_HATCH
            )
        )
        val updatedMaterial = state().materials.single()
        assertEquals("Ladrillo visto", updatedMaterial.name)
        assertEquals("Fachada", updatedMaterial.category)
        assertEquals(MaterialPattern.CROSS_HATCH, updatedMaterial.pattern)
        send(EditorIntent.Undo)
        assertEquals("Ladrillo", state().materials.single().name)
        send(EditorIntent.Redo)
        assertEquals("Ladrillo visto", state().materials.single().name)
    }

    @Test
    fun asignacionTransaccionalDeCapaVisibilidadYMaterialConUndoRedo() {
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            com.personal.laserplan.geometry.OpeningType.DOOR,
            500.0,
            900.0,
            2100.0,
            com.personal.laserplan.geometry.WallFace.LEFT
        )
        val circleId = FloorPlan.createCircle(model, Point2D(3000.0, 3000.0), 200.0)
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))

        send(EditorIntent.CreateLayer("Estructura", 0xFF334455L, 0.25, true))
        val layerId = state().layers.first { it.name == "Estructura" }.id
        send(EditorIntent.CreateMaterial("Hormigón", "Estructura", 0xFF777777L, MaterialPattern.SOLID))
        val materialId = state().materials.single().id

        send(EditorIntent.SetElementLayer(wallId, layerId))
        send(EditorIntent.SetElementLayer(openingId, layerId))
        send(EditorIntent.SetElementMaterial(wallId, materialId))
        send(EditorIntent.SetElementMaterial(openingId, materialId))
        val wall = model.get(wallId) as WallElement
        assertEquals(layerId, wall.layerId)
        assertEquals(materialId, wall.materialId)
        assertEquals(2000.0, wall.axis.length, 1e-9)
        assertNull(state().errorMessage)

        // El material no puede asignarse a un círculo.
        send(EditorIntent.SetElementMaterial(circleId, materialId))
        assertEquals(EditorErrorMessages.ELEMENT_STYLE_GENERIC, state().errorMessage)

        // Deshacer y rehacer asignaciones.
        send(EditorIntent.Undo)
        assertEquals(materialId, (model.get(wallId) as WallElement).materialId)
        send(EditorIntent.Undo)
        assertEquals(layerId, (model.get(wallId) as WallElement).layerId)
        send(EditorIntent.Redo)
        assertEquals(materialId, (model.get(wallId) as WallElement).materialId)

        send(EditorIntent.SetElementVisibility(wallId, false))
        assertFalse(model.get(wallId).visible)
        assertFalse(state().planSnapshot.containsKey(wallId))
        send(EditorIntent.Undo)
        assertTrue(model.get(wallId).visible)
        assertTrue(state().planSnapshot.containsKey(wallId))
    }

    @Test
    fun capaOcultaExcluyeRenderHitSnapSeleccionYRawUnion() {
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val vertexId = (model.get(wallId) as WallElement).startVertexId
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetGrid(false, 100.0))
        send(EditorIntent.CreateLayer("Paredes", 0xFF111111L, 0.25, true))
        val layerId = state().layers.first { it.name == "Paredes" }.id
        send(EditorIntent.SetElementLayer(wallId, layerId))
        send(EditorIntent.SetElementLayer(vertexId, layerId))
        assertTrue(state().planSnapshot.containsKey(wallId))

        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        assertEquals(Selection.Wall(wallId), state().selection)

        send(EditorIntent.SetLayerVisibility(layerId, false))
        assertFalse(state().layers.first { it.id == layerId }.visible)
        assertFalse(state().planSnapshot.containsKey(wallId))
        assertEquals(Selection.None, state().selection)
        // RAW_UNION visible queda vacío.
        val join = state().wallJoinResult
        assertTrue(join is com.personal.laserplan.geometry.WallJoinResult.Success)
        assertTrue((join as com.personal.laserplan.geometry.WallJoinResult.Success).geometry.outlines.isEmpty())

        // Hit-test no selecciona la pared oculta.
        send(EditorIntent.SetMode(EditorMode.SELECT))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertEquals(Selection.None, state().selection)

        // SNAP no usa el vértice oculto.
        send(EditorIntent.SetMode(EditorMode.MEASURE))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertFalse(state().snapCandidate?.kind == SnapKind.VERTEX)
        send(EditorIntent.ExitTool)

        // Mostrar de nuevo restaura render/hit/RAW_UNION.
        send(EditorIntent.SetLayerVisibility(layerId, true))
        assertTrue(state().planSnapshot.containsKey(wallId))
        val joinVisible = state().wallJoinResult as com.personal.laserplan.geometry.WallJoinResult.Success
        assertTrue(joinVisible.geometry.outlines.isNotEmpty())
        assertNotNull(joinVisible.geometry.outlineFor(wallId))
        assertEquals(2000.0 * 200.0, joinVisible.geometry.unionAreaMm2!!, 0.5)
        send(EditorIntent.SetMode(EditorMode.SELECT))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertEquals(Selection.Wall(wallId), state().selection)
    }

    @Test
    fun capaBloqueadaSeDibujaPeroNoSeSeleccionaNiModifica() {
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetGrid(false, 100.0))
        send(EditorIntent.CreateLayer("Bloqueada", 0xFF222222L, 0.25, true))
        val layerId = state().layers.first { it.name == "Bloqueada" }.id
        send(EditorIntent.SetElementLayer(wallId, layerId))
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        assertEquals(Selection.Wall(wallId), state().selection)

        send(EditorIntent.SetLayerLocked(layerId, true))
        assertTrue(state().layers.first { it.id == layerId }.locked)
        // Sigue en el snapshot visible (se dibuja), pero no es interactivo.
        assertTrue(state().planSnapshot.containsKey(wallId))
        assertEquals(Selection.None, state().selection)
        send(EditorIntent.SetMode(EditorMode.SELECT))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertEquals(Selection.None, state().selection)

        // Cualquier intento de modificación se rechaza sin cambios.
        val before = model.snapshot()
        send(EditorIntent.SetElementVisibility(wallId, false))
        assertEquals(EditorErrorMessages.LAYER_LOCKED, state().errorMessage)
        send(EditorIntent.SetElementLayer(wallId, null))
        assertEquals(EditorErrorMessages.LAYER_LOCKED, state().errorMessage)
        send(EditorIntent.ApplyThickness(300.0))
        assertEquals(before, model.snapshot())

        // Desbloquear restaura interacción y edición.
        send(EditorIntent.SetLayerLocked(layerId, false))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertEquals(Selection.Wall(wallId), state().selection)
        send(EditorIntent.ApplyThickness(300.0))
        assertNull(state().errorMessage)
        assertEquals(300.0, (model.get(wallId) as WallElement).thicknessMm, 1e-9)
    }

    @Test
    fun eliminarCapaOMaterialReferenciadoSeRechazaSinCambios() {
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 100.0)
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.CreateLayer("Capa", 0xFF111111L, 0.25, true))
        val layerId = state().layers.first { it.name == "Capa" }.id
        send(EditorIntent.CreateMaterial("Mat", "Cat", 0xFF222222L, MaterialPattern.NONE))
        val materialId = state().materials.single().id
        send(EditorIntent.SetElementLayer(wallId, layerId))
        send(EditorIntent.SetElementMaterial(wallId, materialId))

        send(EditorIntent.DeleteLayer(layerId))
        assertEquals(EditorErrorMessages.LAYER_DELETE_NOT_EMPTY, state().errorMessage)
        assertTrue(state().layers.any { it.id == layerId })

        send(EditorIntent.DeleteMaterial(materialId))
        assertEquals(EditorErrorMessages.MATERIAL_DELETE_NOT_EMPTY, state().errorMessage)
        assertTrue(state().materials.any { it.id == materialId })
    }
}
