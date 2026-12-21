package com.personal.laserplan.project

import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.DoorConfig
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * F6.5.1.2: persistencia v5 del proyecto con `DoorConfig` de puerta,
 * conservación en guardado/recarga y migración de proyecto v4.
 */
class F6512ProjectPersistenceTest {

    private lateinit var directory: File
    private var now: Long = 1_000L
    private var nextId: Int = 0

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("laserplan-f6512-project-test").toFile()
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

    @Test
    fun proyectoV5ConservaDoorConfigEnGuardadoCargaYRecuperacion() {
        val lib = library()
        val source = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            source, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val doorId = FloorPlan.addOpening(
            source,
            wallId,
            OpeningType.DOOR,
            300.0,
            300.0,
            2100.0,
            WallFace.LEFT,
            doorConfig = DoorConfig(DoorHinge.END, DoorSwing.RIGHT)
        )
        val passageId = FloorPlan.addOpening(
            source,
            wallId,
            OpeningType.PASSAGE,
            900.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val created = lib.createProject(
            projectName = "Obra F6512",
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
        val openings = state.planSnapshot.values.filterIsInstance<WallOpeningElement>()
        assertEquals(
            DoorConfig(DoorHinge.END, DoorSwing.RIGHT),
            openings.first { it.id == doorId }.doorConfig
        )
        assertNull(openings.first { it.id == passageId }.doorConfig)

        val mainText = storageFor(created.key)
            .read(ProjectRepository.MAIN_FILE_NAME)!!
            .toString(Charsets.UTF_8)
        assertTrue(mainText.contains("\"schemaVersion\":5"))
        assertTrue(mainText.contains("\"doorHinge\":\"END\""))
        assertTrue(mainText.contains("\"doorSwing\":\"RIGHT\""))
        assertTrue(mainText.contains("\"doorHinge\":null"))

        // Edición + guardado manual + recarga desde otra instancia.
        vm.onIntent(EditorIntent.SetSelection(com.personal.laserplan.editor.Selection.Opening(doorId)))
        vm.onIntent(EditorIntent.SetOpeningDoorHinge(DoorHinge.START))
        vm.onIntent(EditorIntent.SetOpeningDoorSwing(DoorSwing.LEFT))
        vm.onIntent(EditorIntent.SaveProject)
        assertNull(vm.state.value.errorMessage)
        assertFalse(vm.state.value.isSavingProject)
        assertFalse(vm.state.value.hasUnsavedChanges)

        val loaded = lib.repositoryFor(created.key)!!.load()
        assertTrue(loaded is ProjectLoadResult.Success)
        val plan = (loaded as ProjectLoadResult.Success).plan
        val restoredDoor = plan.elements[doorId] as WallOpeningElement
        assertEquals(DoorConfig(DoorHinge.START, DoorSwing.LEFT), restoredDoor.doorConfig)
        assertNull((plan.elements[passageId] as WallOpeningElement).doorConfig)
    }

    @Test
    fun proyectoV4LegacySeMigraAlCargarConStartLeftEnPuertas() {
        val lib = library()
        val created = lib.createProject("Legado v4 door")
        val v4 = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 4,
          "project": {"name":"Legado v4 door","savedAtEpochMs":2000,"projectId":"${created.projectId}","generation":2},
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
              {"id":"door","wallId":"w1","type":"DOOR","offsetFromStartMm":400.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":null}
            ],
            "rooms": [], "circles": [], "rectangles": [], "points": [], "segments": [], "dimensions": []
          }
        }
        """.trimIndent()
        storageFor(created.key).writeAtomic(
            ProjectRepository.MAIN_FILE_NAME,
            v4.toByteArray(Charsets.UTF_8)
        )
        File(File(directory, created.key), "project.autosave").delete()
        File(File(directory, created.key), "project.plan.bak").delete()

        val vm = viewModel(lib)
        vm.onIntent(EditorIntent.RequestOpenProject(created.key))
        val state = vm.state.value
        assertFalse(state.isHomeVisible)
        assertNull(state.errorMessage)
        val door = state.planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
            .single { it.id == GeometryId("door") }
        assertEquals(DoorConfig(DoorHinge.START, DoorSwing.LEFT), door.doorConfig)
    }
}
