package com.personal.laserplan.project

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.editor.presentation.PendingProjectAction
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class EditorProjectCycleTest {

    private lateinit var directory: File
    private var now: Long = 1_000L
    private var nextId: Int = 0

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("laserplan-editor-cycle-test").toFile()
        now = 1_000L
        nextId = 0
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun library(
        storageFactory: (File) -> ProjectStorage = { AtomicFileStorage(it) },
        clock: () -> Long = { now++ }
    ) = ProjectLibrary(
        rootDirectory = directory,
        clock = clock,
        projectIdGenerator = { "id-${++nextId}" },
        storageFactory = storageFactory
    )

    private fun viewModel(
        lib: ProjectLibrary,
        scheduler: ProjectTaskScheduler = DirectProjectTaskScheduler()
    ) = EditorViewModel(
        model = GeometryModel(),
        projectLibrary = lib,
        projectTaskScheduler = scheduler
    )

    private fun storage(key: String) = AtomicFileStorage(File(directory, key))

    private fun plan(offsetX: Double): GeometryModel {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(offsetX, 0.0),
            Point2D(offsetX + 1000.0, 1000.0),
            thicknessMm = 120.0,
            createRoom = true,
            roomName = "Habitación"
        )
        return model
    }

    private fun state(vm: EditorViewModel): EditorUiState = vm.state.value

    private fun messageContainsRes(message: EditorMessage?, resId: Int): Boolean {
        if (message == null) return false
        if (message.resId == resId) return true
        return message.args.any { arg ->
            when (arg) {
                is EditorMessage -> messageContainsRes(arg, resId)
                is List<*> -> arg.any { it is EditorMessage && messageContainsRes(it, resId) }
                else -> false
            }
        }
    }

    private fun statusContains(vm: EditorViewModel, resId: Int): Boolean =
        messageContainsRes(state(vm).statusMessage, resId)

    private fun send(vm: EditorViewModel, intent: EditorIntent) = vm.onIntent(intent)

    private fun screen(vm: EditorViewModel, x: Double, y: Double) =
        state(vm).viewport.worldToScreen(Point2D(x, y))

    private fun drawRectangle(
        vm: EditorViewModel,
        x0: Double,
        y0: Double,
        x1: Double,
        y1: Double
    ) {
        send(vm, EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(vm, EditorIntent.SetMode(EditorMode.RECTANGLE))
        send(vm, EditorIntent.DragStart(screen(vm, x0, y0)))
        send(vm, EditorIntent.DragMove(screen(vm, x1, y1)))
        send(vm, EditorIntent.DragEnd)
        assertNull(state(vm).errorMessage)
    }

    private fun drawCircle(
        vm: EditorViewModel,
        centerX: Double,
        centerY: Double,
        radius: Double,
        expectNoError: Boolean = true
    ) {
        send(vm, EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(vm, EditorIntent.SetMode(EditorMode.CIRCLE))
        send(vm, EditorIntent.DragStart(screen(vm, centerX, centerY)))
        send(vm, EditorIntent.DragMove(screen(vm, centerX + radius, centerY)))
        send(vm, EditorIntent.DragEnd)
        if (expectNoError) assertNull(state(vm).errorMessage)
    }

    private fun createAndDrain(
        vm: EditorViewModel,
        scheduler: QueuedProjectTaskScheduler,
        name: String
    ) {
        send(vm, EditorIntent.RequestCreateProject(name))
        scheduler.drain()
    }

    private fun openAndDrain(
        vm: EditorViewModel,
        scheduler: QueuedProjectTaskScheduler,
        key: String
    ) {
        send(vm, EditorIntent.RequestOpenProject(key))
        scheduler.drain()
    }

    private fun clearViewModel(vm: EditorViewModel) {
        val method = EditorViewModel::class.java.getDeclaredMethod("onCleared")
        method.isAccessible = true
        method.invoke(vm)
    }

    private fun latestAutosaveOf(vm: EditorViewModel): Any? {
        val field = EditorViewModel::class.java.getDeclaredField("latestAutosave")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val ref = field.get(vm) as AtomicReference<Any?>
        return ref.get()
    }

    private class StorageControl {
        var targetKey: String? = null
        var failMainWrite: Boolean = false
        var failAutosaveWrite: Boolean = false
        var blockAutosave: Boolean = false
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)

        fun factory(): (File) -> ProjectStorage = { dir ->
            val delegate = AtomicFileStorage(dir)
            object : ProjectStorage {
                override fun read(name: String): ByteArray? = delegate.read(name)
                override fun writeAtomic(name: String, data: ByteArray) {
                    if (dir.name == targetKey && failMainWrite &&
                        name == ProjectRepository.MAIN_FILE_NAME
                    ) {
                        throw ProjectStorageException("Fallo de escritura principal simulado")
                    }
                    if (dir.name == targetKey && failAutosaveWrite &&
                        name == ProjectRepository.AUTOSAVE_FILE_NAME
                    ) {
                        throw ProjectStorageException("Fallo de autoguardado simulado")
                    }
                    delegate.writeAtomic(name, data)
                }

                override fun writeAtomicGuarded(
                    name: String,
                    data: ByteArray,
                    gate: AtomicCommitGate
                ): Boolean {
                    if (dir.name == targetKey && failMainWrite &&
                        name == ProjectRepository.MAIN_FILE_NAME
                    ) {
                        throw ProjectStorageException("Fallo de escritura principal simulado")
                    }
                    if (dir.name == targetKey && failAutosaveWrite &&
                        name == ProjectRepository.AUTOSAVE_FILE_NAME
                    ) {
                        throw ProjectStorageException("Fallo de autoguardado simulado")
                    }
                    if (dir.name == targetKey && blockAutosave &&
                        name == ProjectRepository.AUTOSAVE_FILE_NAME
                    ) {
                        entered.countDown()
                        check(release.await(5, TimeUnit.SECONDS)) {
                            "Timeout esperando liberación de autosave bloqueado"
                        }
                    }
                    return delegate.writeAtomicGuarded(name, data, gate)
                }

                override fun delete(name: String) = delegate.delete(name)
                override fun exists(name: String): Boolean = delegate.exists(name)
            }
        }
    }

    private class FailOnDemandScheduler : ProjectTaskScheduler {
        private val delegate = DirectProjectTaskScheduler()
        var fail: Boolean = false

        override fun executeIo(task: () -> Unit) {
            if (fail) throw RejectedExecutionException("Fallo de scheduler simulado")
            delegate.executeIo(task)
        }

        override fun postMain(task: () -> Unit) = delegate.postMain(task)
        override fun close() {
            fail = true
        }
    }

    private fun awaitCondition(
        timeoutMs: Long,
        poster: QueueMainPoster,
        message: String,
        condition: () -> Boolean
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            poster.drain()
            if (condition()) return
            Thread.sleep(5)
        }
        poster.drain()
        assertTrue(message, condition())
    }

    // ============================================
    // Inicio, lista y creación de proyectos
    // ============================================

    @Test
    fun inicioMuestraPantallaInicialYNuncaAbreUltimoProyecto() {
        val lib = library()
        val saved = lib.createProject("Guardado", plan(0.0).snapshot())
        val vm = viewModel(lib)

        assertTrue(state(vm).isHomeVisible)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertNull(state(vm).activeProjectKey)
        assertFalse(state(vm).isLoadingProject)
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).availableProjects.isEmpty())

        // Editar o guardar desde la pantalla inicial se ignora.
        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)
        send(vm, EditorIntent.SaveProject)
        assertTrue(state(vm).planSnapshot.isEmpty())

        // Listar proyectos no abre ninguno automáticamente.
        send(vm, EditorIntent.RefreshProjects)
        assertEquals(1, state(vm).availableProjects.size)
        assertEquals(saved.key, state(vm).availableProjects.single().key)
        assertTrue(state(vm).isHomeVisible)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertNull(state(vm).activeProjectKey)
    }

    @Test
    fun crearProyectoNuevoDesdeInicioEntraAlEditorYGuardaPrincipal() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Obra nueva"))

        assertFalse(state(vm).isHomeVisible)
        val key = state(vm).activeProjectKey
        assertNotNull(key)
        assertEquals("Obra nueva", state(vm).projectName)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertFalse(state(vm).hasUnsavedChanges)
        assertFalse(state(vm).hasUncommittedChanges)
        assertEquals(R.string.status_project_created, state(vm).statusMessage?.resId)
        assertEquals(key, storage(key!!).let { st ->
            val loaded = ProjectRepository(st, clock = { now }).load() as ProjectLoadResult.Success
            assertEquals("Obra nueva", loaded.plan.projectName)
            assertTrue(loaded.plan.elements.isEmpty())
            assertEquals(ProjectSource.MAIN, loaded.source)
            key
        })

        val listed = lib.listProjects().single()
        assertEquals("Obra nueva", listed.name)
        assertEquals(key, listed.key)

        // Nueva sesión: vuelve a la pantalla inicial, sin abrir automáticamente.
        val vm2 = viewModel(lib)
        assertTrue(state(vm2).isHomeVisible)
        assertTrue(state(vm2).planSnapshot.isEmpty())
        send(vm2, EditorIntent.RefreshProjects)
        assertEquals(1, state(vm2).availableProjects.size)
        send(vm2, EditorIntent.RequestOpenProject(key))
        assertFalse(state(vm2).isHomeVisible)
        assertEquals("Obra nueva", state(vm2).projectName)
        assertEquals(key, state(vm2).activeProjectKey)
        assertEquals(R.string.status_project_loaded, state(vm2).statusMessage?.resId)
        assertFalse(state(vm2).hasUncommittedChanges)
    }

    @Test
    fun crearProyectoConNombreVacioSeRechazaYNoCreaNada() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("   "))
        assertTrue(state(vm).isHomeVisible)
        assertEquals(R.string.error_project_name_required, state(vm).errorMessage?.resId)
        assertTrue(lib.listProjects().isEmpty())

        // También se valida dentro del editor.
        send(vm, EditorIntent.RequestCreateProject("Válido"))
        assertFalse(state(vm).isHomeVisible)
        send(vm, EditorIntent.RequestCreateProject(""))
        assertEquals(R.string.error_project_name_required, state(vm).errorMessage?.resId)
        assertEquals("Válido", state(vm).projectName)
        assertEquals(1, lib.listProjects().size)
    }

    @Test
    fun abrirProyectoExistenteDesdeInicioRecuperaAutosaveYCopia() {
        val lib = library()
        val created = lib.createProject("Recuperable", plan(0.0).snapshot())
        val repo = lib.repositoryFor(created.key)!!
        val recoveredSnapshot = plan(300.0).snapshot()
        repo.autosave("Recuperable", recoveredSnapshot, projectId = created.projectId)

        val vm = viewModel(lib)
        send(vm, EditorIntent.RefreshProjects)
        val summary = state(vm).availableProjects.single()
        assertEquals(ProjectSource.AUTOSAVE, summary.source)
        assertTrue(state(vm).isHomeVisible)

        send(vm, EditorIntent.RequestOpenProject(created.key))
        assertFalse(state(vm).isHomeVisible)
        assertEquals(recoveredSnapshot, state(vm).planSnapshot)
        assertEquals(created.key, state(vm).activeProjectKey)
        assertTrue(statusContains(vm, R.string.status_autosave_recovered))
        // Un proyecto recuperado de autosave tiene cambios no confirmados en principal.
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)

        // Copia de seguridad: principal corrupto y copia válida anterior.
        val backupProject = lib.createProject("Copia", plan(0.0).snapshot())
        val backupRepo = lib.repositoryFor(backupProject.key)!!
        val backupV2 = plan(500.0).snapshot()
        now = 5_000L
        backupRepo.save("Copia v2", backupV2, projectId = backupProject.projectId)
        now = 6_000L
        backupRepo.save("Copia v3", plan(900.0).snapshot(), projectId = backupProject.projectId)
        val backupStorage = storage(backupProject.key)
        backupStorage.writeAtomic(
            ProjectRepository.MAIN_FILE_NAME,
            "principal-corrupto".toByteArray(Charsets.UTF_8)
        )
        val vm2 = viewModel(lib)
        send(vm2, EditorIntent.RefreshProjects)
        val backupSummary = state(vm2).availableProjects.first { it.key == backupProject.key }
        assertEquals(ProjectSource.BACKUP, backupSummary.source)
        send(vm2, EditorIntent.RequestOpenProject(backupProject.key))
        assertFalse(state(vm2).isHomeVisible)
        assertEquals(backupV2, state(vm2).planSnapshot)
        assertTrue(statusContains(vm2, R.string.status_backup_recovered))
        assertTrue(state(vm2).hasUncommittedChanges)
    }

    @Test
    fun abrirProyectoDanadoDesdeInicioFallaYPermaneceEnInicioSinModificarFicheros() {
        val lib = library()
        val bad = lib.createProject("Dañado", plan(0.0).snapshot())
        val st = storage(bad.key)
        val corrupt = "roto".toByteArray(Charsets.UTF_8)
        for (name in listOf(
            ProjectRepository.MAIN_FILE_NAME,
            ProjectRepository.BACKUP_FILE_NAME,
            ProjectRepository.AUTOSAVE_FILE_NAME
        )) {
            st.writeAtomic(name, corrupt)
        }
        val vm = viewModel(lib)
        send(vm, EditorIntent.RefreshProjects)
        assertFalse(state(vm).availableProjects.single().isValid)
        send(vm, EditorIntent.RequestOpenProject(bad.key))

        assertTrue(state(vm).isHomeVisible)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertNotNull(state(vm).errorMessage)
        assertEquals(R.string.error_project_load_failed, state(vm).errorMessage?.resId)
        for (name in listOf(
            ProjectRepository.MAIN_FILE_NAME,
            ProjectRepository.BACKUP_FILE_NAME,
            ProjectRepository.AUTOSAVE_FILE_NAME
        )) {
            assertArrayEquals(corrupt, st.read(name))
        }
    }

    @Test
    fun falloListadoMuestraErrorSinCambiarPantalla() {
        val lib = library(storageFactory = { throw ProjectStorageException("fallo E/S") })
        val vm = viewModel(lib)
        send(vm, EditorIntent.RefreshProjects)
        assertTrue(state(vm).isHomeVisible)
        assertFalse(state(vm).isLoadingProjects)
        assertEquals(R.string.error_projects_list_failed, state(vm).projectListErrorMessage?.resId)
    }

    @Test
    fun proyectoLegadoF61SeListaYAbreDesdeInicio() {
        val legacyRepo = ProjectRepository(AtomicFileStorage(directory), clock = { now++ })
        val legacySnapshot = plan(0.0).snapshot()
        legacyRepo.save("Legado", legacySnapshot)

        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RefreshProjects)
        val summary = state(vm).availableProjects.single()
        assertEquals(ProjectLibrary.LEGACY_KEY, summary.key)
        assertEquals("Legado", summary.name)

        send(vm, EditorIntent.RequestOpenProject(ProjectLibrary.LEGACY_KEY))
        assertFalse(state(vm).isHomeVisible)
        assertEquals("Legado", state(vm).projectName)
        assertEquals(legacySnapshot, state(vm).planSnapshot)
        assertFalse(state(vm).hasUncommittedChanges)

        drawCircle(vm, 500.0, 500.0, 100.0)
        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        val reloaded = legacyRepo.load() as ProjectLoadResult.Success
        assertEquals(state(vm).planSnapshot, reloaded.plan.elements)
        assertTrue(File(directory, ProjectRepository.MAIN_FILE_NAME).exists())
    }

    // ============================================
    // Autosave, guardado y aislamiento entre proyectos
    // ============================================

    @Test
    fun autosaveTrasEdicionSeRecuperaAlAbrirProyectoEnNuevaSesion() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Obra"))
        val key = state(vm).activeProjectKey!!
        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)

        val expected = state(vm).planSnapshot
        assertTrue(expected.values.any { it is WallElement })
        assertTrue(storage(key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        val storedBeforeClose = lib.repositoryFor(key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, storedBeforeClose.source)
        assertEquals(expected, storedBeforeClose.plan.elements)
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)
        assertNotNull(state(vm).lastSavedAtEpochMs)

        val vm2 = viewModel(lib)
        assertTrue(state(vm2).isHomeVisible)
        assertTrue(state(vm2).planSnapshot.isEmpty())
        send(vm2, EditorIntent.RequestOpenProject(key))
        assertEquals(expected, state(vm2).planSnapshot)
        assertFalse(state(vm2).canUndo)
        assertFalse(state(vm2).canRedo)
        assertTrue(statusContains(vm2, R.string.status_autosave_recovered))
        assertTrue(state(vm2).hasUncommittedChanges)
        assertNull(state(vm2).errorMessage)
    }

    @Test
    fun guardadoManualPorIntentYRecargaEnNuevaSesion() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Proyecto"))
        val key = state(vm).activeProjectKey!!
        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)
        assertTrue(storage(key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        assertTrue(state(vm).hasUncommittedChanges)

        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        assertEquals(R.string.status_project_saved, state(vm).statusMessage?.resId)
        assertFalse(state(vm).hasUnsavedChanges)
        assertFalse(state(vm).hasUncommittedChanges)
        assertTrue(storage(key).exists(ProjectRepository.MAIN_FILE_NAME))
        assertFalse(storage(key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        val expected = state(vm).planSnapshot
        val vm2 = viewModel(lib)
        send(vm2, EditorIntent.RequestOpenProject(key))
        assertEquals(expected, state(vm2).planSnapshot)
        assertEquals("Proyecto", state(vm2).projectName)
        assertEquals(R.string.status_project_loaded, state(vm2).statusMessage?.resId)
        assertFalse(state(vm2).hasUnsavedChanges)
        assertFalse(state(vm2).hasUncommittedChanges)
    }

    @Test
    fun multiplesProyectosSeConservanIdentificadosYNoSeMezclan() {
        val lib = library()
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestCreateProject("Alfa"))
        val keyA = state(vm).activeProjectKey!!
        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)
        val snapshotA = state(vm).planSnapshot
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).hasUncommittedChanges)

        // Crear Beta sin cambios pendientes cambia directamente y deja el editor vacío.
        send(vm, EditorIntent.RequestCreateProject("Beta"))
        assertNull(state(vm).pendingProjectAction)
        assertFalse(state(vm).isHomeVisible)
        val keyB = state(vm).activeProjectKey!!
        assertNotEquals(keyA, keyB)
        assertEquals("Beta", state(vm).projectName)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertFalse(state(vm).canUndo)
        assertFalse(state(vm).canRedo)

        drawCircle(vm, 500.0, 500.0, 100.0)
        val snapshotB = state(vm).planSnapshot
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).hasUncommittedChanges)

        // Volver a Alfa desde el selector: contenido y estado independientes.
        send(vm, EditorIntent.RefreshProjects)
        assertEquals(setOf(keyA, keyB), state(vm).availableProjects.map { it.key }.toSet())
        send(vm, EditorIntent.RequestOpenProject(keyA))
        assertEquals("Alfa", state(vm).projectName)
        assertEquals(keyA, state(vm).activeProjectKey)
        assertEquals(snapshotA, state(vm).planSnapshot)
        assertFalse(state(vm).canUndo)
        // El contenido de Beta permanece intacto.
        val loadedB = lib.repositoryFor(keyB)!!.load() as ProjectLoadResult.Success
        assertEquals(snapshotB, loadedB.plan.elements)
        assertEquals("Beta", loadedB.plan.projectName)
        val loadedA = lib.repositoryFor(keyA)!!.load() as ProjectLoadResult.Success
        assertEquals(snapshotA, loadedA.plan.elements)
        assertNotEquals(loadedA.plan.projectId, loadedB.plan.projectId)
    }

    @Test
    fun cambioDeProyectoReseteaHistorialSeleccionYBorrador() {
        val lib = library()
        val planA = plan(0.0)
        val snapshotB = plan(2000.0).snapshot()
        val createdA = lib.createProject("A", planA.snapshot())
        val createdB = lib.createProject("B", snapshotB)
        val vm = viewModel(lib)

        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        val revisionBefore = state(vm).planRevision
        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(state(vm).canUndo)
        send(vm, EditorIntent.SetMode(EditorMode.WALL))
        send(vm, EditorIntent.Tap(screen(vm, 3000.0, 3000.0)))
        assertTrue(state(vm).isDraftActive)
        val wallId = state(vm).planSnapshot.values.filterIsInstance<WallElement>().first().id
        send(vm, EditorIntent.SetSelection(Selection.Wall(wallId)))

        // A tiene cambios sin confirmar en principal: se pide confirmación.
        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        send(vm, EditorIntent.ConfirmPendingProjectAction)

        assertFalse(state(vm).isHomeVisible)
        assertEquals(snapshotB, state(vm).planSnapshot)
        assertEquals("B", state(vm).projectName)
        assertEquals(Selection.None, state(vm).selection)
        assertFalse(state(vm).isDraftActive)
        assertNull(state(vm).dragVertexId)
        assertNull(state(vm).measureStart)
        assertFalse(state(vm).canUndo)
        assertFalse(state(vm).canRedo)
        assertNotEquals(revisionBefore, state(vm).planRevision)
        assertNotNull(state(vm).wallJoinResult)
        assertTrue(statusContains(vm, R.string.status_project_loaded))

        // El historial anterior no puede deshacer sobre el proyecto nuevo.
        send(vm, EditorIntent.Undo)
        assertNotNull(state(vm).errorMessage)
        assertEquals(snapshotB, state(vm).planSnapshot)

        send(vm, EditorIntent.ClearMessages)
        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(state(vm).canUndo)
        send(vm, EditorIntent.Undo)
        assertEquals(snapshotB, state(vm).planSnapshot)
    }

    // ============================================
    // Protección de cambios pendientes antes de cambiar/crear
    // ============================================

    @Test
    fun cambioConCambiosPendientesOfreceGuardarYAlConfirmarGuardaYLuegoAbre() {
        val lib = library()
        val snapshotB = plan(2000.0).snapshot()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val createdB = lib.createProject("B", snapshotB)
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedA = state(vm).planSnapshot
        // Con Direct el autosave ya se completó, pero sigue pendiente en principal.
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)

        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        assertEquals(
            PendingProjectAction.Open(createdB.key),
            state(vm).pendingProjectAction
        )
        assertEquals(createdA.key, state(vm).activeProjectKey)
        assertEquals(editedA, state(vm).planSnapshot)
        assertEquals("A", state(vm).projectName)

        send(vm, EditorIntent.ConfirmPendingProjectAction)
        assertNull(state(vm).pendingProjectAction)
        assertFalse(state(vm).isHomeVisible)
        assertEquals(createdB.key, state(vm).activeProjectKey)
        assertEquals("B", state(vm).projectName)
        val mainA = lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, mainA.source)
        assertEquals(editedA, mainA.plan.elements)
        assertFalse(storage(createdA.key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        val mainB = lib.repositoryFor(createdB.key)!!.load() as ProjectLoadResult.Success
        assertEquals(snapshotB, mainB.plan.elements)
    }

    @Test
    fun cambioConCambiosPendientesCancelarPermaneceEnActual() {
        val lib = library()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val createdB = lib.createProject("B", plan(2000.0).snapshot())
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedA = state(vm).planSnapshot

        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        assertNotNull(state(vm).pendingProjectAction)
        send(vm, EditorIntent.CancelPendingProjectAction)
        assertNull(state(vm).pendingProjectAction)
        assertEquals(createdA.key, state(vm).activeProjectKey)
        assertEquals(editedA, state(vm).planSnapshot)
        assertTrue(state(vm).hasUncommittedChanges)
        // Mientras hay confirmación pendiente, editar se ignora.
        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        val before = state(vm).planSnapshot
        drawCircle(vm, 300.0, 300.0, 50.0)
        assertEquals(before, state(vm).planSnapshot)
    }

    @Test
    fun cambioConCambiosPendientesContinuarSinGuardarNoMezclaAutosave() {
        val lib = library()
        val snapshotB = plan(2000.0).snapshot()
        val createdA = lib.createProject("A")
        val createdB = lib.createProject("B", snapshotB)
        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(lib, scheduler)
        openAndDrain(vm, scheduler, createdA.key)
        assertEquals("A", state(vm).projectName)

        // Edición con autosave aún encolado (no ejecutado).
        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)
        assertEquals(1, scheduler.pendingIo)
        assertNotNull(latestAutosaveOf(vm))

        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        assertEquals(
            PendingProjectAction.Open(createdB.key),
            state(vm).pendingProjectAction
        )
        send(vm, EditorIntent.DiscardPendingProjectAction)
        assertTrue(state(vm).isLoadingProject)
        assertNull(latestAutosaveOf(vm))
        scheduler.drain()

        assertFalse(state(vm).isLoadingProject)
        assertEquals(createdB.key, state(vm).activeProjectKey)
        assertEquals("B", state(vm).projectName)
        assertEquals(snapshotB, state(vm).planSnapshot)
        // El autosave descartado de A no se escribió y no afectó a B.
        assertFalse(storage(createdA.key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        assertEquals(
            ProjectSource.MAIN,
            (lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success).source
        )
        assertEquals(
            snapshotB,
            (lib.repositoryFor(createdB.key)!!.load() as ProjectLoadResult.Success).plan.elements
        )
    }

    @Test
    fun guardadoAntesDeCambiarSiFallaNoCambiaYConservaEdicion() {
        val control = StorageControl()
        val lib = library(storageFactory = control.factory())
        val snapshotB = plan(2000.0).snapshot()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val createdB = lib.createProject("B", snapshotB)
        control.targetKey = createdA.key
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedA = state(vm).planSnapshot
        val mainABefore = storage(createdA.key).read(ProjectRepository.MAIN_FILE_NAME)!!

        control.failMainWrite = true
        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        send(vm, EditorIntent.ConfirmPendingProjectAction)

        assertFalse(state(vm).isHomeVisible)
        assertEquals(createdA.key, state(vm).activeProjectKey)
        assertEquals(editedA, state(vm).planSnapshot)
        assertNull(state(vm).pendingProjectAction)
        assertEquals(R.string.error_project_save_failed, state(vm).errorMessage?.resId)
        assertTrue(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)
        // Principal de A intacto y B no tocado.
        assertArrayEquals(mainABefore, storage(createdA.key).read(ProjectRepository.MAIN_FILE_NAME))
        assertEquals(
            snapshotB,
            (lib.repositoryFor(createdB.key)!!.load() as ProjectLoadResult.Success).plan.elements
        )
    }

    @Test
    fun guardadoAntesDeCambiarSiDestinoFallaMantieneProyectoActualYaGuardado() {
        val lib = library()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val createdB = lib.createProject("B", plan(2000.0).snapshot())
        val stB = storage(createdB.key)
        val corrupt = "destino-roto".toByteArray(Charsets.UTF_8)
        for (name in listOf(
            ProjectRepository.MAIN_FILE_NAME,
            ProjectRepository.BACKUP_FILE_NAME,
            ProjectRepository.AUTOSAVE_FILE_NAME
        )) {
            stB.writeAtomic(name, corrupt)
        }
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedA = state(vm).planSnapshot

        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        send(vm, EditorIntent.ConfirmPendingProjectAction)

        assertFalse(state(vm).isHomeVisible)
        assertEquals(createdA.key, state(vm).activeProjectKey)
        assertEquals(editedA, state(vm).planSnapshot)
        assertNull(state(vm).pendingProjectAction)
        assertEquals(R.string.error_project_load_failed, state(vm).errorMessage?.resId)
        assertFalse(state(vm).hasUnsavedChanges)
        assertFalse(state(vm).hasUncommittedChanges)
        val mainA = lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, mainA.source)
        assertEquals(editedA, mainA.plan.elements)
        assertArrayEquals(corrupt, stB.read(ProjectRepository.MAIN_FILE_NAME))
    }

    @Test
    fun crearProyectoConCambiosPendientesPideGuardarYCancelarNoCreaNada() {
        val lib = library()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedA = state(vm).planSnapshot

        send(vm, EditorIntent.RequestCreateProject("Nueva"))
        assertEquals(
            PendingProjectAction.Create("Nueva"),
            state(vm).pendingProjectAction
        )
        assertEquals(1, lib.listProjects().size)
        send(vm, EditorIntent.CancelPendingProjectAction)
        assertNull(state(vm).pendingProjectAction)
        assertEquals(createdA.key, state(vm).activeProjectKey)
        assertEquals(editedA, state(vm).planSnapshot)
        assertEquals(1, lib.listProjects().size)

        send(vm, EditorIntent.RequestCreateProject("Nueva"))
        send(vm, EditorIntent.ConfirmPendingProjectAction)
        assertFalse(state(vm).isHomeVisible)
        assertEquals("Nueva", state(vm).projectName)
        assertNotEquals(createdA.key, state(vm).activeProjectKey)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertFalse(state(vm).hasUncommittedChanges)
        assertEquals(2, lib.listProjects().size)
        val mainA = lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success
        assertEquals(editedA, mainA.plan.elements)
    }

    @Test
    fun crearProyectoConCambiosPendientesContinuarSinGuardarCreaVacio() {
        val lib = library()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        val mainABefore = storage(createdA.key).read(ProjectRepository.MAIN_FILE_NAME)!!
        drawCircle(vm, 500.0, 500.0, 100.0)

        send(vm, EditorIntent.RequestCreateProject("Nueva"))
        send(vm, EditorIntent.DiscardPendingProjectAction)
        assertEquals("Nueva", state(vm).projectName)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertEquals(2, lib.listProjects().size)
        assertArrayEquals(mainABefore, storage(createdA.key).read(ProjectRepository.MAIN_FILE_NAME))
    }

    @Test
    fun proyectoRecuperadoDeAutosavePideGuardarAntesDeCambiar() {
        val lib = library()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val createdB = lib.createProject("B", plan(2000.0).snapshot())
        val snapshotAuto = plan(400.0).snapshot()
        lib.repositoryFor(createdA.key)!!.autosave(
            "A",
            snapshotAuto,
            projectId = createdA.projectId
        )
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        assertTrue(state(vm).hasUncommittedChanges)
        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        assertNotNull(state(vm).pendingProjectAction)
        send(vm, EditorIntent.ConfirmPendingProjectAction)
        assertEquals(createdB.key, state(vm).activeProjectKey)
        val mainA = lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, mainA.source)
        assertEquals(snapshotAuto, mainA.plan.elements)
    }

    // ============================================
    // Concurrencia, cierre y regresiones F6.1
    // ============================================

    @Test
    fun proyectoNoEjecutaIoEnElHiloLlamador() {
        val lib = library()
        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(lib, scheduler)
        // La pantalla inicial no programa E/S automáticamente.
        assertTrue(state(vm).isHomeVisible)
        assertEquals(0, scheduler.pendingIo)

        send(vm, EditorIntent.RequestCreateProject("A"))
        assertTrue(state(vm).isLoadingProject)
        assertTrue(state(vm).isHomeVisible)
        assertEquals(1, scheduler.pendingIo)
        scheduler.drain()
        assertFalse(state(vm).isLoadingProject)
        assertFalse(state(vm).isHomeVisible)
        val key = state(vm).activeProjectKey!!

        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(state(vm).hasUnsavedChanges)
        assertEquals(1, scheduler.pendingIo)
        assertFalse(storage(key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        scheduler.drain()
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)
        assertTrue(storage(key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        send(vm, EditorIntent.SaveProject)
        assertTrue(state(vm).isSavingProject)
        assertEquals(1, scheduler.pendingIo)
        scheduler.drain()
        assertFalse(state(vm).isSavingProject)
        assertFalse(state(vm).hasUncommittedChanges)
        assertEquals(R.string.status_project_saved, state(vm).statusMessage?.resId)
    }

    @Test
    fun edicionDuranteCambioDeProyectoSeIgnoraHastaAplicar() {
        val lib = library()
        val snapshotA = plan(0.0).snapshot()
        val createdA = lib.createProject("A", snapshotA)
        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(lib, scheduler)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        assertTrue(state(vm).isLoadingProject)
        assertTrue(state(vm).isHomeVisible)
        assertEquals(1, scheduler.pendingIo)

        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)
        send(vm, EditorIntent.SaveProject)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertEquals(1, scheduler.pendingIo)

        scheduler.drain()
        assertFalse(state(vm).isLoadingProject)
        assertEquals(snapshotA, state(vm).planSnapshot)
        assertEquals("A", state(vm).projectName)
        assertFalse(state(vm).canUndo)
        assertFalse(state(vm).canRedo)
        assertEquals(Selection.None, state(vm).selection)
    }

    @Test
    fun falloCambioNoAlteraProyectoActivoNiDestruyeFicheros() {
        val lib = library()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val createdB = lib.createProject("B", plan(2000.0).snapshot())
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        drawCircle(vm, 500.0, 500.0, 100.0)
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).hasUncommittedChanges)
        val wallId = state(vm).planSnapshot.values.filterIsInstance<WallElement>().first().id
        send(vm, EditorIntent.SetSelection(Selection.Wall(wallId)))
        val snapshotBefore = state(vm).planSnapshot
        val selectionBefore = state(vm).selection
        val canUndoBefore = state(vm).canUndo

        val stB = storage(createdB.key)
        val corruptMain = "main-corrupto".toByteArray(Charsets.UTF_8)
        val corruptBackup = "backup-corrupto".toByteArray(Charsets.UTF_8)
        val corruptAuto = "auto-corrupto".toByteArray(Charsets.UTF_8)
        stB.writeAtomic(ProjectRepository.MAIN_FILE_NAME, corruptMain)
        stB.writeAtomic(ProjectRepository.BACKUP_FILE_NAME, corruptBackup)
        stB.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, corruptAuto)

        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        assertNull(state(vm).pendingProjectAction)
        assertNotNull(state(vm).errorMessage)
        assertEquals(createdA.key, state(vm).activeProjectKey)
        assertEquals(snapshotBefore, state(vm).planSnapshot)
        assertEquals(selectionBefore, state(vm).selection)
        assertEquals(canUndoBefore, state(vm).canUndo)
        assertArrayEquals(corruptMain, stB.read(ProjectRepository.MAIN_FILE_NAME))
        assertArrayEquals(corruptBackup, stB.read(ProjectRepository.BACKUP_FILE_NAME))
        assertArrayEquals(corruptAuto, stB.read(ProjectRepository.AUTOSAVE_FILE_NAME))
    }

    @Test
    fun falloAutosaveMantieneEdicionActivaYMarcaCambios() {
        val control = StorageControl()
        val lib = library(storageFactory = control.factory())
        val created = lib.createProject("A")
        control.targetKey = created.key
        control.failAutosaveWrite = true
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(created.key))
        drawCircle(vm, 500.0, 500.0, 100.0, expectNoError = false)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)
        assertTrue(state(vm).planSnapshot.isNotEmpty())
        assertFalse(storage(created.key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        control.failAutosaveWrite = false
        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        assertFalse(state(vm).hasUncommittedChanges)
        assertTrue(storage(created.key).exists(ProjectRepository.MAIN_FILE_NAME))
    }

    @Test
    fun falloGuardadoNoDestruyeUltimoGuardadoValidoNiPierdeEdicionActiva() {
        val control = StorageControl()
        val lib = library(storageFactory = control.factory())
        val created = lib.createProject("A")
        control.targetKey = created.key
        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(created.key))
        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)
        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        val savedMainBytes = storage(created.key).read(ProjectRepository.MAIN_FILE_NAME)!!
        val snapshotAtSave = state(vm).planSnapshot

        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedSnapshot = state(vm).planSnapshot
        control.failMainWrite = true
        send(vm, EditorIntent.SaveProject)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)
        assertEquals(editedSnapshot, state(vm).planSnapshot)
        assertArrayEquals(savedMainBytes, storage(created.key).read(ProjectRepository.MAIN_FILE_NAME))

        control.failMainWrite = false
        storage(created.key).delete(ProjectRepository.AUTOSAVE_FILE_NAME)
        val loaded = lib.repositoryFor(created.key)!!.load() as ProjectLoadResult.Success
        assertEquals(snapshotAtSave, loaded.plan.elements)
    }

    @Test
    fun falloSchedulerRevierteFlagsDeCargaYGuardadoYLiberaAutosave() {
        val lib = library()
        val snapshotA = plan(0.0).snapshot()
        val createdA = lib.createProject("A", snapshotA)
        val createdB = lib.createProject("B", plan(2000.0).snapshot())
        val scheduler = FailOnDemandScheduler()
        val vm = viewModel(lib, scheduler)
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        assertFalse(state(vm).isLoadingProject)
        assertEquals("A", state(vm).projectName)

        scheduler.fail = true
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).isSavingProject)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)
        assertEquals(snapshotA, state(vm).planSnapshot)

        // Cambio sin cambios pendientes (tras guardar fallido sigue sucio -> se pide confirmar;
        // se cancela y se prueba un cambio directo tras guardar con scheduler sano).
        scheduler.fail = false
        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        assertFalse(state(vm).hasUncommittedChanges)

        scheduler.fail = true
        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        assertFalse(state(vm).isLoadingProject)
        assertNotNull(state(vm).errorMessage)
        assertEquals(createdA.key, state(vm).activeProjectKey)
        assertEquals("A", state(vm).projectName)

        drawCircle(vm, 500.0, 500.0, 100.0, expectNoError = false)
        assertTrue(state(vm).hasUnsavedChanges)
        assertNotNull(state(vm).errorMessage)
        assertNull(latestAutosaveOf(vm))

        scheduler.fail = false
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).isSavingProject)
        assertNull(state(vm).errorMessage)
        val expected = state(vm).planSnapshot
        val loaded = lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(expected, loaded.plan.elements)
    }

    @Test
    fun ultimoAutosaveSeLiberaEnExitoFalloYDescarte() {
        val lib = library()
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val createdB = lib.createProject("B", plan(2000.0).snapshot())
        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(lib, scheduler)
        openAndDrain(vm, scheduler, createdA.key)
        assertNull(latestAutosaveOf(vm))

        drawCircle(vm, 500.0, 500.0, 100.0)
        assertNotNull(latestAutosaveOf(vm))
        scheduler.drain()
        assertNull(latestAutosaveOf(vm))

        // Descarte al solicitar cambio y continuar sin guardar.
        drawCircle(vm, 300.0, 300.0, 50.0)
        assertNotNull(latestAutosaveOf(vm))
        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        send(vm, EditorIntent.DiscardPendingProjectAction)
        assertNull(latestAutosaveOf(vm))
        scheduler.drain()
        assertEquals(createdB.key, state(vm).activeProjectKey)

        // Fallo de autoguardado en B.
        val control = StorageControl()
        val failingLib = library(storageFactory = control.factory())
        val createdC = failingLib.createProject("C")
        control.targetKey = createdC.key
        control.failAutosaveWrite = true
        val failingScheduler = QueuedProjectTaskScheduler()
        val failingVm = viewModel(failingLib, failingScheduler)
        openAndDrain(failingVm, failingScheduler, createdC.key)
        drawCircle(failingVm, 400.0, 400.0, 80.0, expectNoError = false)
        failingScheduler.drain()
        assertNull(latestAutosaveOf(failingVm))
        assertNotNull(state(failingVm).errorMessage)
    }

    @Test
    fun schedulerAndroidCierreOrdenadoNoDescartaTareasYRechazaNuevas() {
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val blockerStarted = CountDownLatch(1)
        val releaseBlocker = CountDownLatch(1)
        val queuedDone = CountDownLatch(1)
        scheduler.executeIo {
            blockerStarted.countDown()
            check(releaseBlocker.await(5, TimeUnit.SECONDS))
        }
        scheduler.executeIo { queuedDone.countDown() }
        assertTrue(blockerStarted.await(5, TimeUnit.SECONDS))

        val releaser = Thread {
            Thread.sleep(150)
            releaseBlocker.countDown()
        }.apply { start() }
        scheduler.close()
        releaser.join(2_000)
        assertTrue(
            "close() debe esperar y completar las tareas aceptadas",
            queuedDone.await(1, TimeUnit.SECONDS)
        )

        var rejected = false
        try {
            scheduler.executeIo { }
        } catch (_: RejectedExecutionException) {
            rejected = true
        }
        assertTrue("close() debe rechazar nuevos envíos tras drenar la cola", rejected)
    }

    @Test
    fun destruccionViewModelNoDescartaAutosavePendiente() {
        val lib = library(clock = { now++ })
        val created = lib.createProject("A", plan(0.0).snapshot())
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectLibrary = lib,
            projectTaskScheduler = scheduler
        )
        send(vm, EditorIntent.RequestOpenProject(created.key))
        awaitCondition(5_000, poster, "Apertura no completada") {
            !vm.state.value.isLoadingProject && !vm.state.value.isHomeVisible
        }

        val blockerStarted = CountDownLatch(1)
        val releaseBlocker = CountDownLatch(1)
        scheduler.executeIo {
            blockerStarted.countDown()
            check(releaseBlocker.await(5, TimeUnit.SECONDS))
        }
        assertTrue(blockerStarted.await(5, TimeUnit.SECONDS))

        drawCircle(vm, 500.0, 500.0, 100.0)
        val expected = state(vm).planSnapshot
        assertTrue(expected.isNotEmpty())
        assertTrue(state(vm).hasUnsavedChanges)
        assertFalse(storage(created.key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        val releaser = Thread {
            Thread.sleep(100)
            releaseBlocker.countDown()
        }.apply { start() }
        clearViewModel(vm)
        releaser.join(2_000)
        awaitCondition(5_000, poster, "El autoguardado aceptado no se persistió") {
            storage(created.key).exists(ProjectRepository.AUTOSAVE_FILE_NAME)
        }
        val loaded = lib.repositoryFor(created.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, loaded.source)
        assertEquals(expected, loaded.plan.elements)
    }

    @Test
    fun destruccionViewModelNoDescartaGuardadoManualPendiente() {
        val lib = library(clock = { now++ })
        val created = lib.createProject("A", plan(0.0).snapshot())
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectLibrary = lib,
            projectTaskScheduler = scheduler
        )
        send(vm, EditorIntent.RequestOpenProject(created.key))
        awaitCondition(5_000, poster, "Apertura no completada") {
            !vm.state.value.isLoadingProject && !vm.state.value.isHomeVisible
        }

        val blockerStarted = CountDownLatch(1)
        val releaseBlocker = CountDownLatch(1)
        scheduler.executeIo {
            blockerStarted.countDown()
            check(releaseBlocker.await(5, TimeUnit.SECONDS))
        }
        assertTrue(blockerStarted.await(5, TimeUnit.SECONDS))

        drawCircle(vm, 500.0, 500.0, 100.0)
        val expected = state(vm).planSnapshot
        send(vm, EditorIntent.SaveProject)
        assertTrue(state(vm).isSavingProject)

        val releaser = Thread {
            Thread.sleep(100)
            releaseBlocker.countDown()
        }.apply { start() }
        clearViewModel(vm)
        releaser.join(2_000)
        awaitCondition(5_000, poster, "El guardado manual aceptado no se persistió") {
            storage(created.key).exists(ProjectRepository.MAIN_FILE_NAME) &&
                !storage(created.key).exists(ProjectRepository.AUTOSAVE_FILE_NAME)
        }
        val loaded = lib.repositoryFor(created.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(expected, loaded.plan.elements)
        assertEquals("A", loaded.plan.projectName)
    }

    @Test
    fun autosavePendienteSeDescartaAnteCambioConSchedulerAndroidReal() {
        val lib = library(clock = { now++ })
        val snapshotA = plan(0.0).snapshot()
        val snapshotB = plan(4000.0).snapshot()
        val createdA = lib.createProject("A", snapshotA)
        val createdB = lib.createProject("B", snapshotB)
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectLibrary = lib,
            projectTaskScheduler = scheduler
        )
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        awaitCondition(5_000, poster, "Apertura A no completada") {
            !vm.state.value.isLoadingProject && vm.state.value.activeProjectKey == createdA.key
        }

        val blockerStarted = CountDownLatch(1)
        val releaseBlocker = CountDownLatch(1)
        scheduler.executeIo {
            blockerStarted.countDown()
            check(releaseBlocker.await(5, TimeUnit.SECONDS))
        }
        assertTrue(blockerStarted.await(5, TimeUnit.SECONDS))

        drawCircle(vm, 500.0, 500.0, 100.0)
        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        send(vm, EditorIntent.DiscardPendingProjectAction)
        assertTrue(state(vm).isLoadingProject)

        releaseBlocker.countDown()
        awaitCondition(5_000, poster, "Cambio con scheduler real no completó") {
            !state(vm).isLoadingProject && state(vm).activeProjectKey == createdB.key
        }
        assertEquals("B", state(vm).projectName)
        assertEquals(snapshotB, state(vm).planSnapshot)
        assertFalse(storage(createdA.key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        val loadedA = lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loadedA.source)
        assertEquals(snapshotA, loadedA.plan.elements)
    }

    @Test
    fun autosaveEnCursoBloqueadoSeCancelaAntesDeConfirmarYCambioCargaDestino() {
        val control = StorageControl()
        val lib = library(storageFactory = control.factory(), clock = { now++ })
        val snapshotA = plan(0.0).snapshot()
        val snapshotB = plan(4000.0).snapshot()
        val createdA = lib.createProject("A", snapshotA)
        val createdB = lib.createProject("B", snapshotB)
        control.targetKey = createdA.key
        control.blockAutosave = true

        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectLibrary = lib,
            projectTaskScheduler = scheduler
        )
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        awaitCondition(5_000, poster, "Apertura A no completada") {
            !vm.state.value.isLoadingProject && vm.state.value.activeProjectKey == createdA.key
        }

        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(control.entered.await(5, TimeUnit.SECONDS))

        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        send(vm, EditorIntent.DiscardPendingProjectAction)
        assertTrue(state(vm).isLoadingProject)
        control.release.countDown()

        awaitCondition(5_000, poster, "Cambio no completado") {
            !state(vm).isLoadingProject && state(vm).activeProjectKey == createdB.key
        }
        assertEquals(snapshotB, state(vm).planSnapshot)
        assertFalse(storage(createdA.key).exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        assertFalse(File(directory, createdA.key)
            .let { File(it, ProjectRepository.AUTOSAVE_FILE_NAME + ".tmp").exists() })
        val loadedA = lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loadedA.source)
        assertEquals(snapshotA, loadedA.plan.elements)
    }

    @Test
    fun rechazoDeSchedulerAndroidRealRevierteFlagsDeCargaYGuardado() {
        val lib = library(clock = { now++ })
        val createdA = lib.createProject("A", plan(0.0).snapshot())
        val createdB = lib.createProject("B", plan(2000.0).snapshot())
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectLibrary = lib,
            projectTaskScheduler = scheduler
        )
        send(vm, EditorIntent.RequestOpenProject(createdA.key))
        awaitCondition(5_000, poster, "Apertura A no completada") {
            !vm.state.value.isLoadingProject && vm.state.value.activeProjectKey == createdA.key
        }

        scheduler.close()
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).isSavingProject)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).hasUncommittedChanges)

        // Con cambios pendientes, el cambio pide confirmación; al confirmar con
        // el scheduler cerrado se revierten los flags y se permanece en A.
        send(vm, EditorIntent.RequestOpenProject(createdB.key))
        assertNotNull(state(vm).pendingProjectAction)
        send(vm, EditorIntent.ConfirmPendingProjectAction)
        assertFalse(state(vm).isLoadingProject)
        assertNull(state(vm).pendingProjectAction)
        assertNotNull(state(vm).errorMessage)
        assertEquals(createdA.key, state(vm).activeProjectKey)

        drawCircle(vm, 500.0, 500.0, 100.0, expectNoError = false)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertNull(latestAutosaveOf(vm))
    }

    @Test
    fun cicloProyectoConservaPrimitivasRellenoDimensionesYNumeroDeHabitacion() {
        val lib = library()
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1500.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val wall = model.snapshot().values.filterIsInstance<WallElement>().first()
        FloorPlan.createCircle(
            model,
            Point2D(1000.0, 750.0),
            150.0,
            fill = FillStyle(0x8011_2233L)
        )
        FloorPlan.createGeometricRectangle(
            model,
            Point2D(2500.0, 2000.0),
            Point2D(3000.0, 2500.0),
            fill = FillStyle(0xFF12_3456L)
        )
        DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 500.0,
            tier = 2,
            chainId = "cadena",
            generated = true
        )
        val expected = model.snapshot()
        assertTrue(expected.values.filterIsInstance<RoomElement>().single().number.isNotBlank())
        assertTrue(expected.values.any { it is RectangleElement })
        assertTrue(expected.values.any { it is DimensionElement })
        val created = lib.createProject("Completo", expected)

        val vm = viewModel(lib)
        send(vm, EditorIntent.RequestOpenProject(created.key))
        assertEquals(expected, state(vm).planSnapshot)
        assertEquals("Completo", state(vm).projectName)
        assertEquals(R.string.status_project_loaded, state(vm).statusMessage?.resId)
        assertNull(state(vm).errorMessage)

        drawCircle(vm, 600.0, 600.0, 80.0)
        val edited = state(vm).planSnapshot
        assertEquals(2, edited.values.count { it is CircleElement })
        val recoveredVm = viewModel(lib)
        send(recoveredVm, EditorIntent.RequestOpenProject(created.key))
        assertEquals(edited, state(recoveredVm).planSnapshot)
        assertTrue(statusContains(recoveredVm, R.string.status_autosave_recovered))
    }
}
