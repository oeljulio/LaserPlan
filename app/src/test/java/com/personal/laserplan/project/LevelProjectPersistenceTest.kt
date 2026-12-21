package com.personal.laserplan.project

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.Point2D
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
 * Persistencia F6.2 integrada con el ciclo de proyecto F6.1: guardado manual,
 * autosave/recuperación, migración de ficheros v1 y recarga multinivel.
 */
class LevelProjectPersistenceTest {

    private lateinit var directory: File
    private var now: Long = 1_000L
    private var nextId: Int = 0

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("laserplan-level-project-test").toFile()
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

    private fun send(vm: EditorViewModel, intent: EditorIntent) = vm.onIntent(intent)

    private fun screen(vm: EditorViewModel, x: Double, y: Double): ScreenPoint =
        state(vm).viewport.worldToScreen(Point2D(x, y))

    private fun drawCircle(
        vm: EditorViewModel,
        centerX: Double,
        centerY: Double,
        radius: Double
    ) {
        send(vm, EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(vm, EditorIntent.SetMode(EditorMode.CIRCLE))
        send(vm, EditorIntent.DragStart(screen(vm, centerX, centerY)))
        send(vm, EditorIntent.DragMove(screen(vm, centerX + radius, centerY)))
        send(vm, EditorIntent.DragEnd)
        assertNull(state(vm).errorMessage)
    }

    @Test
    fun guardarYCargarProyectoMultinivelConservaNivelesYElementos() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Obra niveles"))
        assertFalse(state(vm).isHomeVisible)
        assertEquals(1, state(vm).levels.size)

        send(vm, EditorIntent.CreateLevel("Planta primera", 3000.0, 2800.0))
        val upperId = state(vm).activeLevelId
        send(vm, EditorIntent.UpdateLevel(upperId, "Planta 1ª", -500.0, 2750.0))
        send(vm, EditorIntent.CreateLevel("Planta segunda", 5500.0, 2600.0))
        val secondId = state(vm).activeLevelId
        drawCircle(vm, 0.0, 0.0, 400.0)
        send(vm, EditorIntent.ExitTool)
        val secondCircleId = state(vm).planSnapshot.values.filterIsInstance<CircleElement>().single().id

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
        assertTrue(mainText.contains("\"schemaVersion\":5"))
        assertTrue(mainText.contains("\"levels\":"))
        assertTrue(mainText.contains(secondId.value))
        assertTrue(mainText.contains("\"levelId\":\"${secondId.value}\""))

        // Nueva sesión: cargar desde el selector recupera los niveles.
        val vm2 = viewModel(lib)
        assertTrue(state(vm2).isHomeVisible)
        send(vm2, EditorIntent.RequestOpenProject(summary.key))
        assertFalse(state(vm2).isHomeVisible)
        assertEquals(3, state(vm2).levels.size)
        assertEquals(LevelId.DEFAULT, state(vm2).levels[0].id)
        assertEquals(upperId, state(vm2).levels[1].id)
        assertEquals("Planta 1ª", state(vm2).levels[1].name)
        assertEquals(-500.0, state(vm2).levels[1].elevationMm, 1e-9)
        assertEquals(2750.0, state(vm2).levels[1].heightMm, 1e-9)
        assertEquals(secondId, state(vm2).levels[2].id)
        assertEquals(LevelId.DEFAULT, state(vm2).activeLevelId)
        assertTrue(state(vm2).planSnapshot.isEmpty())

        send(vm2, EditorIntent.SetActiveLevel(secondId))
        val circle = state(vm2).planSnapshot[secondCircleId] as CircleElement
        assertEquals(secondId, circle.levelId)
        assertEquals(400.0, circle.radiusMm, 1e-9)

        // Undo/Redo tras carga no se mezcla con niveles del proyecto nuevo.
        send(vm2, EditorIntent.Undo)
        assertEquals(3, state(vm2).levels.size)
    }

    @Test
    fun autosaveYRecuperacionConservanNivelesYElementos() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Autosave niveles"))
        send(vm, EditorIntent.CreateLevel("Planta alta", 3000.0, 2800.0))
        val upperId = state(vm).activeLevelId
        drawCircle(vm, 0.0, 0.0, 250.0)
        send(vm, EditorIntent.ExitTool)
        // DirectProjectTaskScheduler autoguarda de forma síncrona tras la edición.
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)

        val summary = lib.listProjects().single()
        assertTrue(summary.hasAutosave)
        assertEquals(ProjectSource.AUTOSAVE, summary.source)

        val vm2 = viewModel(lib)
        send(vm2, EditorIntent.RequestOpenProject(summary.key))
        assertEquals(2, state(vm2).levels.size)
        assertEquals(upperId, state(vm2).levels[1].id)
        send(vm2, EditorIntent.SetActiveLevel(upperId))
        assertEquals(1, state(vm2).planSnapshot.values.filterIsInstance<CircleElement>().size)
    }

    @Test
    fun repositorioPersisteYRecuperaNivelesEnPrincipalAutosaveYCopia() {
        val repoDir = File(directory, "repo-levels")
        repoDir.mkdirs()
        val storage = AtomicFileStorage(repoDir)
        val repo = ProjectRepository(
            storage = storage,
            clock = { now++ },
            projectIdGenerator = { "repo-id" }
        )
        val model = GeometryModel()
        val upperId = com.personal.laserplan.geometry.LevelPlan.createLevel(
            model,
            "Planta alta",
            3000.0,
            2800.0
        )
        com.personal.laserplan.geometry.FloorPlan.createCircle(
            model,
            Point2D(0.0, 0.0),
            250.0,
            levelId = upperId
        )
        val elements1 = model.snapshot()
        val levels1 = model.snapshotLevels()
        val saved1 = repo.save(
            projectName = "Niveles repo",
            elements = elements1,
            projectId = "p-repo-niveles",
            levels = levels1
        )
        val loaded1 = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded1.source)
        assertEquals("p-repo-niveles", loaded1.plan.projectId)
        assertEquals(levels1, loaded1.plan.levels)
        assertEquals(elements1, loaded1.plan.elements)
        assertEquals(saved1.generation, loaded1.plan.generation)

        // Autosave con un nivel nuevo y elevación modificada.
        com.personal.laserplan.geometry.LevelPlan.updateLevel(
            model,
            upperId,
            "Planta alta mod",
            3200.0,
            2700.0
        )
        val thirdId = com.personal.laserplan.geometry.LevelPlan.createLevel(
            model,
            "Ático",
            6000.0,
            2500.0
        )
        val elements2 = model.snapshot()
        val levels2 = model.snapshotLevels()
        repo.autosave(
            projectName = "Niveles repo",
            elements = elements2,
            projectId = "p-repo-niveles",
            levels = levels2
        )
        val loadedAuto = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, loadedAuto.source)
        assertEquals(levels2, loadedAuto.plan.levels)
        assertEquals(elements2, loadedAuto.plan.elements)
        assertEquals("Ático", loadedAuto.plan.levels.getValue(thirdId).name)

        // Nuevo guardado manual publica principal y copia con niveles.
        repo.save(
            projectName = "Niveles repo",
            elements = elements2,
            projectId = "p-repo-niveles",
            levels = levels2
        )
        val loadedMain = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loadedMain.source)
        assertEquals(levels2, loadedMain.plan.levels)
        val backupBytes = storage.read(ProjectRepository.BACKUP_FILE_NAME)
        assertNotNull(backupBytes)
        val backupDecoded = com.personal.laserplan.geometry.persistence.PlanPersistence.decode(
            backupBytes!!.toString(Charsets.UTF_8)
        )
        assertEquals(levels1, backupDecoded.levels)
    }

    @Test
    fun proyectoLegadoV1SeMigraConNivelPorDefectoAlCargar() {
        val v1 = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 1,
          "project": {"name": "Legado", "savedAtEpochMs": 1000, "projectId": "legado-f62", "generation": 2},
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
              {"id":"v2","xMm":1500.0,"yMm":0.0,"layerId":null,"visible":true}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}
            ],
            "openings": [],
            "rooms": [],
            "circles": [],
            "rectangles": [],
            "points": [],
            "segments": [],
            "dimensions": []
          }
        }
        """.trimIndent()
        AtomicFileStorage(directory).writeAtomic(
            ProjectRepository.MAIN_FILE_NAME,
            v1.toByteArray(Charsets.UTF_8)
        )
        val lib = library()
        val summary = lib.listProjects().single()
        assertEquals(ProjectLibrary.LEGACY_KEY, summary.key)
        assertTrue(summary.isValid)
        assertEquals("Legado", summary.name)

        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(ProjectLibrary.LEGACY_KEY))
        assertFalse(state(vm).isHomeVisible)
        assertFalse(state(vm).isLoadingProject)
        assertEquals(1, state(vm).levels.size)
        assertEquals(LevelId.DEFAULT, state(vm).levels.single().id)
        assertEquals(2, state(vm).planSnapshot.values.count { it is com.personal.laserplan.geometry.VertexElement })
        assertEquals(1, state(vm).planSnapshot.values.count { it is com.personal.laserplan.geometry.WallElement })
        assertTrue(state(vm).planSnapshot.values.all { it.levelId == LevelId.DEFAULT })
        assertNotNull(state(vm).planSnapshot)

        // Guardar de nuevo publica el esquema v2 con niveles.
        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        val saved = AtomicFileStorage(directory).read(ProjectRepository.MAIN_FILE_NAME)!!
            .toString(Charsets.UTF_8)
        assertTrue(saved.contains("\"schemaVersion\":5"))
        assertTrue(saved.contains("\"levels\""))
    }
}
