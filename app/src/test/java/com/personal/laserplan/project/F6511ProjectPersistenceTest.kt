package com.personal.laserplan.project

import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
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
 * F6.5.1.1 T3/T2: proyecto v4 con `frameDepthMm`, migración v3 legacy al
 * cargar y rechazo seguro de proyectos con huecos conflictivos sin alterar
 * archivos ni el proyecto activo.
 */
class F6511ProjectPersistenceTest {

    private lateinit var directory: File
    private var now: Long = 1_000L
    private var nextId: Int = 0

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("laserplan-f6511-project-test").toFile()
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

    private fun storageFor(key: String) = AtomicFileStorage(File(directory, key))

    private fun overwriteMainAndRemoveRecovery(key: String, text: String) {
        storageFor(key).writeAtomic(
            ProjectRepository.MAIN_FILE_NAME,
            text.toByteArray(Charsets.UTF_8)
        )
        File(File(directory, key), "project.autosave").delete()
        File(File(directory, key), "project.plan.bak").delete()
    }

    private fun modelWithFramedAndLegacyWindow(): Pair<GeometryModel, GeometryId> {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 300.0, 400.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        val wall = model.get(wallId) as WallElement
        val legacyId = GeometryId("legacy-win")
        model.add(
            WallOpeningElement(
                id = legacyId,
                wallId = wallId,
                type = OpeningType.WINDOW,
                offsetFromStartMm = 1200.0,
                widthMm = 400.0,
                heightMm = 1200.0,
                referenceFace = WallFace.RIGHT,
                placement = PlanGeometry.openingSpan(wall, 1200.0, 400.0),
                frameDepthMm = null
            )
        )
        return model to legacyId
    }

    @Test
    fun proyectoV4ConservaMarcoYVentanaLegacyEnGuardadoCargaYRecuperacion() {
        val lib = library()
        val (source, legacyId) = modelWithFramedAndLegacyWindow()
        val created = lib.createProject(
            projectName = "Obra F6511",
            elements = source.snapshot(),
            levels = source.snapshotLevels(),
            layers = source.snapshotLayers(),
            materials = source.snapshotMaterials()
        )
        val vm = viewModel(lib)
        vm.onIntent(EditorIntent.RequestOpenProject(created.key))
        val state = vm.state.value
        assertFalse(state.isHomeVisible)
        assertNull(state.errorMessage)
        val stateOpenings = state.planSnapshot.values.filterIsInstance<WallOpeningElement>()
        assertEquals(2, stateOpenings.size)
        assertEquals(1, stateOpenings.count { it.frameDepthMm == 50.0 })
        assertNull(stateOpenings.first { it.id == legacyId }.frameDepthMm)
        val cut = requireNotNull(state.wallCutGeometry)
        assertFalse(cut.isFallback)
        assertTrue(stateOpenings.all { cut.openingCutFor(it.id)?.applied == true })

        val mainText = storageFor(created.key)
            .read(ProjectRepository.MAIN_FILE_NAME)!!
            .toString(Charsets.UTF_8)
        assertTrue(mainText.contains("\"schemaVersion\":5"))
        assertTrue(mainText.contains("\"frameDepthMm\":50.0"))
        assertTrue(mainText.contains("\"frameDepthMm\":null"))
        // v5: este plano solo contiene ventanas, ambas con DoorConfig null.
        assertTrue(mainText.contains("\"doorHinge\":null"))
        assertTrue(mainText.contains("\"doorSwing\":null"))

        // Guardado manual tras una edición de marco y recarga desde otra instancia.
        val restored = lib.repositoryFor(created.key)!!
        val loaded = restored.load()
        assertTrue(loaded is ProjectLoadResult.Success)
        val plan = (loaded as ProjectLoadResult.Success).plan
        val loadedOpenings = plan.elements.values.filterIsInstance<WallOpeningElement>()
        assertEquals(1, loadedOpenings.count { it.frameDepthMm == 50.0 })
        assertNull(loadedOpenings.first { it.id == legacyId }.frameDepthMm)
    }

    @Test
    fun proyectoV3LegacySeMigraAlCargarYConservaVentanaSinMarco() {
        val lib = library()
        val created = lib.createProject("Legado v3")
        val v3 = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 3,
          "project": {"name":"Legado v3","savedAtEpochMs":2000,"projectId":"${created.projectId}","generation":2},
          "levels": [{"id":"default","name":"Nivel 1","elevationMm":0.0,"heightMm":2600.0,"order":0}],
          "layers": [{"id":"default","name":"Capa 0","visible":true,"locked":false,"colorArgb":1164385700,"lineWidthMm":0.25,"printEnabled":true}],
          "materials": [],
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"},
              {"id":"v2","xMm":2000.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true,"levelId":"default","materialId":null}
            ],
            "openings": [
              {"id":"win","wallId":"w1","type":"WINDOW","offsetFromStartMm":400.0,"widthMm":500.0,"heightMm":1200.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null}
            ],
            "rooms": [], "circles": [], "rectangles": [], "points": [], "segments": [], "dimensions": []
          }
        }
        """.trimIndent()
        overwriteMainAndRemoveRecovery(created.key, v3)
        val vm = viewModel(lib)
        vm.onIntent(EditorIntent.RequestOpenProject(created.key))
        val state = vm.state.value
        assertFalse(state.isHomeVisible)
        assertNull(state.errorMessage)
        val window = state.planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
            .single()
        assertEquals(OpeningType.WINDOW, window.type)
        assertNull(window.frameDepthMm)
        // El recorte derivado sigue aplicándose sobre la ventana legacy.
        assertTrue(state.wallCutGeometry!!.openingCutFor(window.id)!!.applied)
    }

    @Test
    fun proyectoConHuecosConflictivosSeRechazaSinAlterarArchivoNiProyectoActivo() {
        val lib = library()
        val activeModel = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            activeModel, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        FloorPlan.addOpening(
            activeModel, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        val active = lib.createProject(
            "Proyecto activo",
            activeModel.snapshot(),
            activeModel.snapshotLevels(),
            activeModel.snapshotLayers(),
            activeModel.snapshotMaterials()
        )
        val bad = lib.createProject("Proyecto conflictivo")
        val conflictJson = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 4,
          "project": {"name":"Proyecto conflictivo","savedAtEpochMs":3000,"projectId":"${bad.projectId}","generation":2},
          "levels": [{"id":"default","name":"Nivel 1","elevationMm":0.0,"heightMm":2600.0,"order":0}],
          "layers": [{"id":"default","name":"Capa 0","visible":true,"locked":false,"colorArgb":1164385700,"lineWidthMm":0.25,"printEnabled":true}],
          "materials": [],
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"},
              {"id":"v2","xMm":2000.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true,"levelId":"default","materialId":null}
            ],
            "openings": [
              {"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":null},
              {"id":"o2","wallId":"w1","type":"DOOR","offsetFromStartMm":250.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":null}
            ],
            "rooms": [], "circles": [], "rectangles": [], "points": [], "segments": [], "dimensions": []
          }
        }
        """.trimIndent()
        overwriteMainAndRemoveRecovery(bad.key, conflictJson)
        val badBytesBefore = storageFor(bad.key)
            .read(ProjectRepository.MAIN_FILE_NAME)!!
            .toList()
        val activeBytesBefore = storageFor(active.key)
            .read(ProjectRepository.MAIN_FILE_NAME)!!
            .toList()

        val vm = viewModel(lib)
        vm.onIntent(EditorIntent.RequestOpenProject(active.key))
        assertFalse(vm.state.value.isHomeVisible)
        val activeSnapshotBefore = vm.state.value.planSnapshot

        vm.onIntent(EditorIntent.RequestOpenProject(bad.key))
        val after = vm.state.value
        assertEquals(active.key, after.activeProjectKey)
        assertEquals(activeSnapshotBefore, after.planSnapshot)
        assertEquals(R.string.error_project_load_failed, after.errorMessage?.resId)
        assertEquals(badBytesBefore, storageFor(bad.key)
            .read(ProjectRepository.MAIN_FILE_NAME)!!.toList())
        assertEquals(activeBytesBefore, storageFor(active.key)
            .read(ProjectRepository.MAIN_FILE_NAME)!!.toList())

        // Carga desde inicio: permanece en inicio sin alterar archivos.
        val homeVm = viewModel(lib)
        assertTrue(homeVm.state.value.isHomeVisible)
        homeVm.onIntent(EditorIntent.RequestOpenProject(bad.key))
        assertTrue(homeVm.state.value.isHomeVisible)
        assertEquals(R.string.error_project_load_failed, homeVm.state.value.errorMessage?.resId)
        assertEquals(badBytesBefore, storageFor(bad.key)
            .read(ProjectRepository.MAIN_FILE_NAME)!!.toList())
    }
}
