package com.personal.laserplan.project

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class EditorProjectCycleTest {

    private lateinit var directory: File
    private lateinit var storage: AtomicFileStorage
    private var now: Long = 1_000L

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("laserplan-editor-cycle-test").toFile()
        storage = AtomicFileStorage(directory)
        now = 1_000L
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun repository(backing: ProjectStorage = storage) =
        ProjectRepository(backing, clock = { now++ })

    private fun viewModel(
        repo: ProjectRepository,
        scheduler: ProjectTaskScheduler = DirectProjectTaskScheduler()
    ) = EditorViewModel(
        model = GeometryModel(),
        projectRepository = repo,
        projectTaskScheduler = scheduler
    )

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

    @Test
    fun cargaInicialRecuperaProyectoGuardado() {
        val repo = repository()
        val model = plan(0.0)
        val expected = model.snapshot()
        repo.save("Obra", expected)
        val vm = viewModel(repo)

        assertEquals(expected, state(vm).planSnapshot)
        assertEquals("Obra", state(vm).projectName)
        assertEquals(1_000L, state(vm).lastSavedAtEpochMs)
        assertFalse(state(vm).hasUnsavedChanges)
        assertFalse(state(vm).canUndo)
        assertFalse(state(vm).canRedo)
        assertEquals(R.string.status_project_loaded, state(vm).statusMessage?.resId)
        assertNull(state(vm).errorMessage)
    }

    @Test
    fun autosaveTrasEdicionSeRecuperaTrasCierreSinGuardadoManual() {
        val repo = repository()
        val vm = viewModel(repo)
        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)

        val expected = state(vm).planSnapshot
        assertTrue(expected.values.any { it is WallElement })
        assertTrue(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        assertFalse(storage.exists(ProjectRepository.MAIN_FILE_NAME))
        assertFalse(state(vm).hasUnsavedChanges)
        assertNotNull(state(vm).lastSavedAtEpochMs)

        // Nueva sesión equivalente tras cierre: recupera el autoguardado.
        val vm2 = viewModel(repo)
        assertEquals(expected, state(vm2).planSnapshot)
        assertFalse(state(vm2).canUndo)
        assertFalse(state(vm2).canRedo)
        assertTrue(statusContains(vm2, R.string.status_autosave_recovered))
        assertNull(state(vm2).errorMessage)
    }

    @Test
    fun guardadoManualPorIntentYRecargaEnNuevaSesion() {
        val repo = repository()
        val vm = viewModel(repo)
        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)
        assertTrue(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        assertEquals(R.string.status_project_saved, state(vm).statusMessage?.resId)
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(storage.exists(ProjectRepository.MAIN_FILE_NAME))
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        val expected = state(vm).planSnapshot
        val vm2 = viewModel(repo)
        assertEquals(expected, state(vm2).planSnapshot)
        assertEquals("Proyecto", state(vm2).projectName)
        assertEquals(R.string.status_project_loaded, state(vm2).statusMessage?.resId)
        assertFalse(state(vm2).hasUnsavedChanges)
    }

    @Test
    fun cargaSustituyeProyectoYReseteaHistorialSeleccionYBorrador() {
        val repo = repository()
        val planA = plan(0.0)
        repo.save("A", planA.snapshot())
        val vm = viewModel(repo)
        val vmRevisionBefore = state(vm).planRevision

        // Edición que genera historial y estado transitorio.
        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(state(vm).canUndo)
        send(vm, EditorIntent.SetMode(EditorMode.WALL))
        send(vm, EditorIntent.Tap(screen(vm, 3000.0, 3000.0)))
        assertTrue(state(vm).isDraftActive)
        val wallId = state(vm).planSnapshot.values.filterIsInstance<WallElement>().first().id
        send(vm, EditorIntent.SetSelection(Selection.Wall(wallId)))
        assertTrue(state(vm).selection is Selection.Wall)

        // Nuevo proyecto B guardado en el repositorio.
        val planB = plan(2000.0)
        val snapshotB = planB.snapshot()
        repo.save("B", snapshotB)

        send(vm, EditorIntent.LoadProject)
        assertNull(state(vm).errorMessage)
        assertEquals(snapshotB, state(vm).planSnapshot)
        assertEquals("B", state(vm).projectName)
        assertEquals(Selection.None, state(vm).selection)
        assertFalse(state(vm).isDraftActive)
        assertNull(state(vm).dragVertexId)
        assertNull(state(vm).measureStart)
        assertFalse(state(vm).canUndo)
        assertFalse(state(vm).canRedo)
        assertNotEquals(vmRevisionBefore, state(vm).planRevision)
        assertNotNull(state(vm).wallJoinResult)
        assertTrue(statusContains(vm, R.string.status_project_loaded))

        // El historial anterior no puede deshacer sobre el proyecto nuevo.
        send(vm, EditorIntent.Undo)
        assertNotNull(state(vm).errorMessage)
        assertEquals(snapshotB, state(vm).planSnapshot)

        // Tras cargar, nuevas ediciones vuelven a registrar historial válido.
        send(vm, EditorIntent.ClearMessages)
        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(state(vm).canUndo)
        send(vm, EditorIntent.Undo)
        assertEquals(snapshotB, state(vm).planSnapshot)
    }

    @Test
    fun falloCargaNoAlteraEstadoActivoNiDestruyeFicheros() {
        val repo = repository()
        repo.save("A", plan(0.0).snapshot())
        val vm = viewModel(repo)
        drawCircle(vm, 500.0, 500.0, 100.0)
        val wallId = state(vm).planSnapshot.values.filterIsInstance<WallElement>().first().id
        send(vm, EditorIntent.SetSelection(Selection.Wall(wallId)))
        val snapshotBefore = state(vm).planSnapshot
        val selectionBefore = state(vm).selection
        val canUndoBefore = state(vm).canUndo

        val corruptMain = "main-corrupto".toByteArray(Charsets.UTF_8)
        val corruptBackup = "backup-corrupto".toByteArray(Charsets.UTF_8)
        val corruptAuto = "auto-corrupto".toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.MAIN_FILE_NAME, corruptMain)
        storage.writeAtomic(ProjectRepository.BACKUP_FILE_NAME, corruptBackup)
        storage.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, corruptAuto)

        send(vm, EditorIntent.LoadProject)
        assertNotNull(state(vm).errorMessage)
        assertEquals(snapshotBefore, state(vm).planSnapshot)
        assertEquals(selectionBefore, state(vm).selection)
        assertEquals(canUndoBefore, state(vm).canUndo)
        assertArrayEquals(corruptMain, storage.read(ProjectRepository.MAIN_FILE_NAME))
        assertArrayEquals(corruptBackup, storage.read(ProjectRepository.BACKUP_FILE_NAME))
        assertArrayEquals(corruptAuto, storage.read(ProjectRepository.AUTOSAVE_FILE_NAME))
    }

    @Test
    fun cargaInicialFallidaNoLanzaExcepcionNiModificaFicheros() {
        val corruptMain = "main-roto".toByteArray(Charsets.UTF_8)
        val corruptBackup = "backup-roto".toByteArray(Charsets.UTF_8)
        val corruptAuto = "auto-roto".toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.MAIN_FILE_NAME, corruptMain)
        storage.writeAtomic(ProjectRepository.BACKUP_FILE_NAME, corruptBackup)
        storage.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, corruptAuto)

        val repo = repository()
        val vm = viewModel(repo)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertNotNull(state(vm).errorMessage)
        assertFalse(state(vm).canUndo)
        assertArrayEquals(corruptMain, storage.read(ProjectRepository.MAIN_FILE_NAME))
        assertArrayEquals(corruptBackup, storage.read(ProjectRepository.BACKUP_FILE_NAME))
        assertArrayEquals(corruptAuto, storage.read(ProjectRepository.AUTOSAVE_FILE_NAME))
    }

    @Test
    fun falloAutosaveMantieneEdicionActivaYMarcaCambiosSinGuardar() {
        val failingStorage = object : ProjectStorage {
            override fun read(name: String): ByteArray? = storage.read(name)
            override fun writeAtomic(name: String, data: ByteArray) {
                if (name == ProjectRepository.AUTOSAVE_FILE_NAME) {
                    throw ProjectStorageException("Fallo de autoguardado simulado")
                }
                storage.writeAtomic(name, data)
            }
            override fun delete(name: String) = storage.delete(name)
            override fun exists(name: String) = storage.exists(name)
        }
        val repo = repository(failingStorage)
        val vm = viewModel(repo)
        drawCircle(vm, 500.0, 500.0, 100.0, expectNoError = false)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertTrue(state(vm).planSnapshot.isNotEmpty())
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        // El guardado manual posterior sí puede persistir el modelo activo.
        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(storage.exists(ProjectRepository.MAIN_FILE_NAME))
    }

    @Test
    fun falloGuardadoNoDestruyeUltimoGuardadoValidoNiPierdeEdicionActiva() {
        val failMain = booleanArrayOf(false)
        val failingStorage = object : ProjectStorage {
            override fun read(name: String): ByteArray? = storage.read(name)
            override fun writeAtomic(name: String, data: ByteArray) {
                if (failMain[0] && name == ProjectRepository.MAIN_FILE_NAME) {
                    throw ProjectStorageException("Fallo de guardado simulado")
                }
                storage.writeAtomic(name, data)
            }
            override fun delete(name: String) = storage.delete(name)
            override fun exists(name: String) = storage.exists(name)
        }
        val repo = repository(failingStorage)
        val vm = viewModel(repo)
        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)
        send(vm, EditorIntent.SaveProject)
        assertNull(state(vm).errorMessage)
        val savedMainBytes = storage.read(ProjectRepository.MAIN_FILE_NAME)!!
        val snapshotAtSave = state(vm).planSnapshot

        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedSnapshot = state(vm).planSnapshot
        failMain[0] = true
        send(vm, EditorIntent.SaveProject)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertEquals(editedSnapshot, state(vm).planSnapshot)

        // El guardado manual anterior permanece byte a byte intacto.
        assertArrayEquals(savedMainBytes, storage.read(ProjectRepository.MAIN_FILE_NAME))
        storage.delete(ProjectRepository.AUTOSAVE_FILE_NAME)
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(snapshotAtSave, loaded.plan.elements)
    }
    @Test
    fun proyectoNoEjecutaIoEnElHiloLlamador() {
        val repo = repository()
        val planA = plan(0.0)
        val snapshotA = planA.snapshot()
        repo.save("A", snapshotA)

        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(repo, scheduler)
        // La carga inicial está planificada pero no se ha ejecutado en el constructor.
        assertTrue(state(vm).isLoadingProject)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertEquals(1, scheduler.pendingIo)

        scheduler.drain()
        assertFalse(state(vm).isLoadingProject)
        assertEquals(snapshotA, state(vm).planSnapshot)
        assertEquals("A", state(vm).projectName)

        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(state(vm).hasUnsavedChanges)
        assertEquals(1, scheduler.pendingIo)
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        scheduler.drain()
        assertFalse(state(vm).hasUnsavedChanges)
        assertTrue(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        send(vm, EditorIntent.SaveProject)
        assertTrue(state(vm).isSavingProject)
        assertEquals(1, scheduler.pendingIo)
        scheduler.drain()
        assertFalse(state(vm).isSavingProject)
        assertEquals(R.string.status_project_saved, state(vm).statusMessage?.resId)
    }

    @Test
    fun edicionDuranteCargaInicialSeIgnoraHastaAplicarProyecto() {
        val repo = repository()
        val planA = plan(0.0)
        val snapshotA = planA.snapshot()
        repo.save("A", snapshotA)

        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(repo, scheduler)
        assertTrue(state(vm).isLoadingProject)

        // Intentos de edición y guardado mientras la carga está en curso.
        send(vm, EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(vm, EditorIntent.SetMode(EditorMode.RECTANGLE))
        send(vm, EditorIntent.DragStart(screen(vm, 100.0, 100.0)))
        send(vm, EditorIntent.DragMove(screen(vm, 500.0, 500.0)))
        send(vm, EditorIntent.DragEnd)
        send(vm, EditorIntent.SaveProject)
        assertTrue(state(vm).planSnapshot.isEmpty())
        assertFalse(storage.exists(ProjectRepository.MAIN_FILE_NAME + ".tmp"))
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
    fun autosaveCoalescidoYOrdenadoAlrededorDeGuardadoManual() {
        val repo = repository()
        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(repo, scheduler)
        scheduler.drain()

        drawRectangle(vm, 0.0, 0.0, 1000.0, 1000.0)
        val snapshotA = state(vm).planSnapshot
        assertEquals(1, scheduler.pendingIo)
        // Guardado manual de A.
        send(vm, EditorIntent.SaveProject)
        assertTrue(state(vm).isSavingProject)
        // Edición posterior B antes de que se ejecute la cola.
        drawCircle(vm, 500.0, 500.0, 100.0)
        val snapshotB = state(vm).planSnapshot
        assertTrue(state(vm).hasUnsavedChanges)
        assertEquals(3, scheduler.pendingIo)

        // 1) El autoguardado de A se descarta porque B ya lo reemplazó.
        assertTrue(scheduler.runNextIo())
        assertEquals(0, scheduler.pendingMain)
        // 2) Se guarda manualmente A en el principal.
        assertTrue(scheduler.runNextIo())
        assertTrue(storage.exists(ProjectRepository.MAIN_FILE_NAME))
        assertTrue(scheduler.runNextMain())
        assertEquals(R.string.status_project_saved, state(vm).statusMessage?.resId)
        assertFalse(state(vm).isSavingProject)
        // Al existir una edición posterior B, el estado sigue sucio.
        assertTrue(state(vm).hasUnsavedChanges)
        assertEquals(snapshotB, state(vm).planSnapshot)

        // 3) El autoguardado de B se escribe después del guardado manual.
        assertTrue(scheduler.runNextIo())
        assertTrue(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        assertTrue(scheduler.runNextMain())
        assertFalse(state(vm).hasUnsavedChanges)
        assertEquals(snapshotB, state(vm).planSnapshot)

        val recovered = viewModel(repo)
        assertEquals(snapshotB, state(recovered).planSnapshot)
        assertTrue(statusContains(recovered, R.string.status_autosave_recovered))
        // El principal conserva exactamente A.
        storage.delete(ProjectRepository.AUTOSAVE_FILE_NAME)
        val mainOnly = viewModel(repo)
        assertEquals(snapshotA, state(mainOnly).planSnapshot)
        assertEquals(R.string.status_project_loaded, state(mainOnly).statusMessage?.resId)
    }

    @Test
    fun autosavePendienteNoSobrescribeProyectoNuevoTrasCargar() {
        val repo = repository()
        val planB = plan(0.0)
        val snapshotB = planB.snapshot()
        repo.save("B", snapshotB)

        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(repo, scheduler)
        scheduler.drain()
        assertEquals(snapshotB, state(vm).planSnapshot)

        // Edición de B con autoguardado pendiente (aún no ejecutado).
        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedB = state(vm).planSnapshot
        assertTrue(state(vm).hasUnsavedChanges)
        assertEquals(1, scheduler.pendingIo)

        // Un proyecto nuevo C se guarda como principal y se solicita cargarlo.
        val planC = plan(4000.0)
        val snapshotC = planC.snapshot()
        repo.save("C", snapshotC)
        send(vm, EditorIntent.LoadProject)
        assertTrue(state(vm).isLoadingProject)

        scheduler.drain()

        assertFalse(state(vm).isLoadingProject)
        assertEquals(snapshotC, state(vm).planSnapshot)
        assertEquals("C", state(vm).projectName)
        assertEquals(Selection.None, state(vm).selection)
        assertFalse(state(vm).canUndo)
        assertFalse(state(vm).canRedo)
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        // El autoguardado pendiente de B nunca llegó al disco ni sustituye a C.
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotC, loaded.plan.elements)

        // Nuevas ediciones de C se autoguardan como C, no como B.
        drawCircle(vm, 500.0, 500.0, 100.0)
        scheduler.drain()
        val expectedC = state(vm).planSnapshot
        assertNotEquals(editedB, expectedC)
        val reloaded = viewModel(repo)
        assertEquals(expectedC, state(reloaded).planSnapshot)
        assertEquals("C", state(reloaded).projectName)
    }

    @Test
    fun cargaFallidaNoAlteraProyectoActivoYReintentaAutosavePendiente() {
        val repo = repository()
        val snapshotA = plan(0.0).snapshot()
        repo.save("A", snapshotA)

        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(repo, scheduler)
        scheduler.drain()

        drawCircle(vm, 500.0, 500.0, 100.0)
        val editedSnapshot = state(vm).planSnapshot
        assertTrue(state(vm).hasUnsavedChanges)

        val corruptMain = "main-roto".toByteArray(Charsets.UTF_8)
        val corruptBackup = "backup-roto".toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.MAIN_FILE_NAME, corruptMain)
        storage.writeAtomic(ProjectRepository.BACKUP_FILE_NAME, corruptBackup)

        send(vm, EditorIntent.LoadProject)
        scheduler.drain()

        assertFalse(state(vm).isLoadingProject)
        assertNotNull(state(vm).errorMessage)
        assertEquals(editedSnapshot, state(vm).planSnapshot)
        assertArrayEquals(corruptMain, storage.read(ProjectRepository.MAIN_FILE_NAME))
        assertArrayEquals(corruptBackup, storage.read(ProjectRepository.BACKUP_FILE_NAME))
        // El autoguardado pendiente se reintentó para no perder la edición activa.
        val recovered = viewModel(repo)
        assertEquals(editedSnapshot, state(recovered).planSnapshot)
        assertTrue(statusContains(recovered, R.string.status_autosave_recovered))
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

    private class BlockingAutosaveGuardStorage(
        private val delegate: ProjectStorage
    ) : ProjectStorage {
        val blockAutosave = AtomicBoolean(false)
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)

        override fun read(name: String): ByteArray? = delegate.read(name)

        override fun writeAtomic(name: String, data: ByteArray) {
            delegate.writeAtomic(name, data)
        }

        override fun writeAtomicGuarded(
            name: String,
            data: ByteArray,
            gate: AtomicCommitGate
        ): Boolean {
            if (blockAutosave.get() && name == ProjectRepository.AUTOSAVE_FILE_NAME) {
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
        assertTrue("close() debe esperar y completar las tareas aceptadas", queuedDone.await(1, TimeUnit.SECONDS))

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
        val time = AtomicLong(1_000L)
        val repo = ProjectRepository(storage, clock = { time.incrementAndGet() })
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectRepository = repo,
            projectTaskScheduler = scheduler
        )
        awaitCondition(5_000, poster, "Carga inicial no completada") {
            !vm.state.value.isLoadingProject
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
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        val releaser = Thread {
            Thread.sleep(100)
            releaseBlocker.countDown()
        }.apply { start() }
        clearViewModel(vm)
        releaser.join(2_000)
        awaitCondition(5_000, poster, "El autoguardado aceptado no se persistió") {
            storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME)
        }
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, loaded.source)
        assertEquals(expected, loaded.plan.elements)
    }

    @Test
    fun destruccionViewModelNoDescartaGuardadoManualPendiente() {
        val time = AtomicLong(1_000L)
        val repo = ProjectRepository(storage, clock = { time.incrementAndGet() })
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectRepository = repo,
            projectTaskScheduler = scheduler
        )
        awaitCondition(5_000, poster, "Carga inicial vacía no completada") {
            !vm.state.value.isLoadingProject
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
            storage.exists(ProjectRepository.MAIN_FILE_NAME) &&
                !storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME)
        }
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(expected, loaded.plan.elements)
        assertEquals("Proyecto", loaded.plan.projectName)
    }

    @Test
    fun autosaveEnCursoBloqueadoSeCancelaAntesDeConfirmarYLoadCargaProyectoNuevo() {
        val blockingStorage = BlockingAutosaveGuardStorage(storage)
        val time = AtomicLong(1_000L)
        val repo = ProjectRepository(blockingStorage, clock = { time.incrementAndGet() })
        val planB = plan(0.0)
        val snapshotB = planB.snapshot()
        val savedB = repo.save("B", snapshotB)
        val projectId = savedB.projectId

        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectRepository = repo,
            projectTaskScheduler = scheduler
        )
        awaitCondition(5_000, poster, "Carga inicial B no completada") {
            !vm.state.value.isLoadingProject
        }
        assertEquals(snapshotB, state(vm).planSnapshot)

        val planC = plan(4000.0)
        val snapshotC = planC.snapshot()
        // Misma identidad de proyecto: la generación y la puerta de commit
        // deben impedir que el autosave antiguo gane al principal nuevo.
        repo.save("C", snapshotC, projectId = projectId)

        blockingStorage.blockAutosave.set(true)
        drawCircle(vm, 500.0, 500.0, 100.0)
        assertTrue(blockingStorage.entered.await(5, TimeUnit.SECONDS))

        send(vm, EditorIntent.LoadProject)
        assertTrue(state(vm).isLoadingProject)
        blockingStorage.release.countDown()

        awaitCondition(5_000, poster, "LoadProject no completado") {
            !state(vm).isLoadingProject
        }
        assertEquals(snapshotC, state(vm).planSnapshot)
        assertEquals("C", state(vm).projectName)
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        assertFalse(File(directory, "${ProjectRepository.AUTOSAVE_FILE_NAME}.tmp").exists())
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotC, loaded.plan.elements)
    }

    @Test
    fun falloSchedulerRevierteFlagsDeCargaYGuardadoYLiberaAutosave() {
        val repo = repository()
        val snapshotA = plan(0.0).snapshot()
        repo.save("A", snapshotA)
        val scheduler = FailOnDemandScheduler()
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectRepository = repo,
            projectTaskScheduler = scheduler
        )
        assertEquals(snapshotA, state(vm).planSnapshot)
        assertFalse(state(vm).isLoadingProject)

        scheduler.fail = true
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).isSavingProject)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertEquals(snapshotA, state(vm).planSnapshot)

        send(vm, EditorIntent.LoadProject)
        assertFalse(state(vm).isLoadingProject)
        assertNotNull(state(vm).errorMessage)
        assertEquals(snapshotA, state(vm).planSnapshot)

        drawCircle(vm, 500.0, 500.0, 100.0, expectNoError = false)
        assertTrue(state(vm).hasUnsavedChanges)
        assertNotNull(state(vm).errorMessage)
        assertNull(latestAutosaveOf(vm))

        scheduler.fail = false
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).isSavingProject)
        assertNull(state(vm).errorMessage)
        val expected = state(vm).planSnapshot
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(expected, loaded.plan.elements)
    }

    @Test
    fun latestAutosaveSeLiberaEnExitoFalloYDescarte() {
        val repo = repository()
        val scheduler = QueuedProjectTaskScheduler()
        val vm = viewModel(repo, scheduler)
        scheduler.drain()
        assertNull(latestAutosaveOf(vm))

        drawCircle(vm, 500.0, 500.0, 100.0)
        assertNotNull(latestAutosaveOf(vm))
        scheduler.drain()
        assertNull(latestAutosaveOf(vm))

        // Descarte al solicitar carga.
        drawCircle(vm, 300.0, 300.0, 50.0)
        assertNotNull(latestAutosaveOf(vm))
        send(vm, EditorIntent.LoadProject)
        assertNull(latestAutosaveOf(vm))
        scheduler.drain()

        // Fallo de autoguardado.
        var failAutosave = true
        val failingStorage = object : ProjectStorage {
            override fun read(name: String): ByteArray? = storage.read(name)
            override fun writeAtomic(name: String, data: ByteArray) {
                if (failAutosave && name == ProjectRepository.AUTOSAVE_FILE_NAME) {
                    throw ProjectStorageException("Fallo simulado")
                }
                storage.writeAtomic(name, data)
            }
            override fun delete(name: String) = storage.delete(name)
            override fun exists(name: String): Boolean = storage.exists(name)
        }
        val failingVm = viewModel(repository(failingStorage))
        drawCircle(failingVm, 400.0, 400.0, 80.0, expectNoError = false)
        assertNull(latestAutosaveOf(failingVm))
        assertNotNull(state(failingVm).errorMessage)
        failAutosave = false
    }

    @Test
    fun autosavePendienteSeDescartaAnteLoadConSchedulerAndroidReal() {
        val time = AtomicLong(1_000L)
        val repo = ProjectRepository(storage, clock = { time.incrementAndGet() })
        val planB = plan(0.0)
        val snapshotB = planB.snapshot()
        val savedB = repo.save("B", snapshotB)
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectRepository = repo,
            projectTaskScheduler = scheduler
        )
        awaitCondition(5_000, poster, "Carga inicial B no completada") {
            !vm.state.value.isLoadingProject
        }
        assertEquals(snapshotB, state(vm).planSnapshot)

        val blockerStarted = CountDownLatch(1)
        val releaseBlocker = CountDownLatch(1)
        scheduler.executeIo {
            blockerStarted.countDown()
            check(releaseBlocker.await(5, TimeUnit.SECONDS))
        }
        assertTrue(blockerStarted.await(5, TimeUnit.SECONDS))

        // Edición con autosave encolado (no iniciado).
        drawCircle(vm, 500.0, 500.0, 100.0)
        val planC = plan(4000.0)
        val snapshotC = planC.snapshot()
        repo.save("C", snapshotC, projectId = savedB.projectId)
        send(vm, EditorIntent.LoadProject)
        assertTrue(state(vm).isLoadingProject)

        releaseBlocker.countDown()
        awaitCondition(5_000, poster, "LoadProject con scheduler real no completó") {
            !state(vm).isLoadingProject
        }
        assertEquals(snapshotC, state(vm).planSnapshot)
        assertEquals("C", state(vm).projectName)
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotC, loaded.plan.elements)
    }

    @Test
    fun rechazoDeSchedulerAndroidRealRevierteFlagsDeCargaYGuardado() {
        val repo = repository()
        val snapshotA = plan(0.0).snapshot()
        repo.save("A", snapshotA)
        val poster = QueueMainPoster()
        val scheduler = AndroidProjectTaskScheduler(poster)
        val vm = EditorViewModel(
            model = GeometryModel(),
            projectRepository = repo,
            projectTaskScheduler = scheduler
        )
        awaitCondition(5_000, poster, "Carga inicial A no completada") {
            !vm.state.value.isLoadingProject
        }
        assertEquals(snapshotA, state(vm).planSnapshot)

        scheduler.close()
        send(vm, EditorIntent.SaveProject)
        assertFalse(state(vm).isSavingProject)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)

        send(vm, EditorIntent.LoadProject)
        assertFalse(state(vm).isLoadingProject)
        assertNotNull(state(vm).errorMessage)
        assertEquals(snapshotA, state(vm).planSnapshot)

        drawCircle(vm, 500.0, 500.0, 100.0, expectNoError = false)
        assertNotNull(state(vm).errorMessage)
        assertTrue(state(vm).hasUnsavedChanges)
        assertNull(latestAutosaveOf(vm))
    }

    @Test
    fun cicloProyectoConservaPrimitivasRellenoDimensionesYNumeroDeHabitacion() {
        val repo = repository()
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
        repo.save("Completo", expected)

        val vm = viewModel(repo)
        assertEquals(expected, state(vm).planSnapshot)
        assertEquals("Completo", state(vm).projectName)
        assertEquals(R.string.status_project_loaded, state(vm).statusMessage?.resId)
        assertNull(state(vm).errorMessage)

        // Una edición posterior y su autoguardado conservan todas las entidades.
        drawCircle(vm, 600.0, 600.0, 80.0)
        val edited = state(vm).planSnapshot
        assertEquals(2, edited.values.count { it is com.personal.laserplan.geometry.CircleElement })
        val recovered = viewModel(repo)
        assertEquals(edited, state(recovered).planSnapshot)
    }

}
