package com.personal.laserplan.project

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Persistencia F6.3 integrada con el ciclo de proyecto: capas, materiales y
 * asignaciones se guardan, autoguardan y recuperan con el esquema v3.
 */
class LayerMaterialProjectPersistenceTest {

    private lateinit var directory: File
    private var now: Long = 1_000L
    private var nextId: Int = 0

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("laserplan-layer-project-test").toFile()
        now = 1_000L
        nextId = 0
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun library() = ProjectLibrary(
        rootDirectory = directory,
        clock = { now++ },
        projectIdGenerator = { "id-${++nextId}" }
    )

    private fun viewModel(lib: ProjectLibrary) = EditorViewModel(
        model = GeometryModel(),
        projectLibrary = lib,
        projectTaskScheduler = DirectProjectTaskScheduler()
    )

    private fun state(vm: EditorViewModel): EditorUiState = vm.state.value

    private fun send(vm: EditorViewModel, vararg intents: EditorIntent) {
        intents.forEach { vm.onIntent(it) }
    }

    private fun screen(vm: EditorViewModel, x: Double, y: Double): ScreenPoint =
        state(vm).viewport.worldToScreen(Point2D(x, y))

    private fun createWall(
        vm: EditorViewModel,
        startX: Double,
        startY: Double,
        endX: Double,
        endY: Double
    ): WallElement {
        send(
            vm,
            EditorIntent.SetCanvasSize(1000.0, 1000.0),
            EditorIntent.SetGrid(false, 100.0),
            EditorIntent.SetMode(EditorMode.WALL)
        )
        send(
            vm,
            EditorIntent.Tap(screen(vm, startX, startY)),
            EditorIntent.Tap(screen(vm, endX, endY)),
            EditorIntent.ExitTool
        )
        assertNull(state(vm).errorMessage)
        return state(vm).planSnapshot.values.filterIsInstance<WallElement>().last()
    }

    @Test
    fun guardarYCargarProyectoConservaCapasMaterialesYAsignaciones() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Obra estilos"))
        assertFalse(state(vm).isHomeVisible)

        send(vm, EditorIntent.CreateLayer("Acabados", 0xFF123456L, 0.5, false))
        val layerId = state(vm).layers.first { it.name == "Acabados" }.id
        send(vm, EditorIntent.CreateMaterial("Madera", "Carpintería", 0xFFAA7744L, MaterialPattern.DIAGONAL_HATCH))
        val materialId = state(vm).materials.single().id

        val wall = createWall(vm, 0.0, 0.0, 2000.0, 0.0)
        send(
            vm,
            EditorIntent.SetElementLayer(wall.id, layerId),
            EditorIntent.SetElementMaterial(wall.id, materialId)
        )
        // Bloquear la capa: el estado persistido debe conservarlo.
        send(vm, EditorIntent.SetLayerLocked(layerId, true))
        assertNull(state(vm).errorMessage)

        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        assertFalse(state(vm).isSavingProject)
        assertFalse(state(vm).hasUnsavedChanges)
        assertFalse(state(vm).hasUncommittedChanges)

        val summary = lib.listProjects().single()
        assertTrue(summary.isValid)
        val mainText = AtomicFileStorage(File(directory, summary.key))
            .read(ProjectRepository.MAIN_FILE_NAME)!!
            .toString(Charsets.UTF_8)
        assertTrue(mainText.contains("\"schemaVersion\":4"))
        assertTrue(mainText.contains("\"layers\":["))
        assertTrue(mainText.contains("\"materials\":["))
        assertTrue(mainText.contains("\"materialId\":\"${materialId.value}\""))

        val vm2 = viewModel(lib)
        assertTrue(state(vm2).isHomeVisible)
        send(vm2, EditorIntent.RequestOpenProject(summary.key))
        assertFalse(state(vm2).isHomeVisible)
        assertEquals(2, state(vm2).layers.size)
        val restoredLayer = state(vm2).layers.first { it.id == layerId }
        assertEquals("Acabados", restoredLayer.name)
        assertEquals(0xFF123456L, restoredLayer.colorArgb)
        assertEquals(0.5, restoredLayer.lineWidthMm, 1e-9)
        assertFalse(restoredLayer.printEnabled)
        assertTrue(restoredLayer.locked)

        val restoredMaterial = state(vm2).materials.single()
        assertEquals(materialId, restoredMaterial.id)
        assertEquals("Madera", restoredMaterial.name)
        assertEquals("Carpintería", restoredMaterial.category)
        assertEquals(MaterialPattern.DIAGONAL_HATCH, restoredMaterial.pattern)

        assertTrue(state(vm2).planSnapshot.containsKey(wall.id))
        val restoredWall = state(vm2).planSnapshot.getValue(wall.id) as WallElement
        assertEquals(layerId, restoredWall.layerId)
        assertEquals(materialId, restoredWall.materialId)
        assertEquals(2000.0, restoredWall.axis.length, 1e-9)
    }

    @Test
    fun autosaveYRecuperacionConservanCatalogos() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Autosave estilos"))
        send(vm, EditorIntent.CreateLayer("Capa autosave", 0xFF00AA00L, 0.3, true))
        send(vm, EditorIntent.CreateMaterial("Material autosave", "General", 0xFFCCCCCCL, MaterialPattern.DOTS))
        val layerId = state(vm).layers.first { it.name == "Capa autosave" }.id
        val materialId = state(vm).materials.single().id
        val wall = createWall(vm, 0.0, 0.0, 1500.0, 0.0)
        send(vm, EditorIntent.SetElementLayer(wall.id, layerId))
        send(vm, EditorIntent.SetElementMaterial(wall.id, materialId))
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)

        val summary = lib.listProjects().single()
        assertTrue(summary.hasAutosave)
        assertEquals(ProjectSource.AUTOSAVE, summary.source)

        val vm2 = viewModel(lib)
        send(vm2, EditorIntent.RequestOpenProject(summary.key))
        assertEquals(2, state(vm2).layers.size)
        assertEquals("Capa autosave", state(vm2).layers.first { it.id == layerId }.name)
        assertEquals(materialId, state(vm2).materials.single().id)
        val reloadedWall = state(vm2).planSnapshot.getValue(wall.id) as WallElement
        assertEquals(layerId, reloadedWall.layerId)
        assertEquals(materialId, reloadedWall.materialId)
    }

    @Test
    fun proyectoNuevoParteDeCapaPredeterminadaYSinMateriales() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Vacío estilos"))
        assertEquals(listOf(LayerId.DEFAULT), state(vm).layers.map { it.id })
        assertTrue(state(vm).materials.isEmpty())
        val summary = lib.listProjects().single()
        val loaded = lib.repositoryFor(summary.key)!!.load() as ProjectLoadResult.Success
        assertEquals(listOf(LayerId.DEFAULT), loaded.plan.layers.keys.toList())
        assertTrue(loaded.plan.materials.isEmpty())
        assertNotNull(loaded.plan.layers[LayerId.DEFAULT])
    }
}
