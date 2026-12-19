package com.personal.laserplan.project

import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.persistence.PlanPersistenceException
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ProjectLibraryTest {

    private lateinit var root: File
    private var now: Long = 1_000L
    private var nextId: Int = 0

    @Before
    fun setUp() {
        root = Files.createTempDirectory("laserplan-library-test").toFile()
        now = 1_000L
        nextId = 0
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun library(
        storageFactory: (File) -> ProjectStorage = { AtomicFileStorage(it) },
        clock: () -> Long = { now++ },
        idGenerator: () -> String = { "proyecto-${++nextId}" }
    ) = ProjectLibrary(
        rootDirectory = root,
        clock = clock,
        projectIdGenerator = idGenerator,
        storageFactory = storageFactory
    )

    private fun plan(offsetX: Double = 0.0): GeometryModel {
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

    private fun projectStorage(key: String) = AtomicFileStorage(File(root, key))

    @Test
    fun bibliotecaVaciaNoListaProyectos() {
        assertTrue(library().listProjects().isEmpty())
    }

    @Test
    fun crearVariosProyectosAislaDirectoriosYListaDeterministicamente() {
        val lib = library(clock = { now })
        val snapshotA = plan(0.0).snapshot()
        val snapshotB = plan(2_000.0).snapshot()
        val createdA = lib.createProject("Casa", snapshotA)
        now = 2_000L
        val createdB = lib.createProject("Oficina", snapshotB)

        assertNotEquals(createdA.projectId, createdB.projectId)
        assertNotEquals(createdA.key, createdB.key)
        assertEquals(ProjectLibrary.projectKeyFor(createdA.projectId), createdA.key)
        assertEquals(66, createdA.key.length)
        assertTrue(File(root, createdA.key).isDirectory)
        assertTrue(File(root, createdB.key).isDirectory)
        assertTrue(projectStorage(createdA.key).exists(ProjectRepository.MAIN_FILE_NAME))
        assertTrue(projectStorage(createdB.key).exists(ProjectRepository.MAIN_FILE_NAME))

        val listed = lib.listProjects()
        assertEquals(listOf("Oficina", "Casa"), listed.map { it.name })
        assertEquals(listOf(createdB.key, createdA.key), listed.map { it.key })
        assertTrue(listed.all { it.isValid })
        assertEquals(createdA.projectId, listed[1].projectId)
        assertEquals(1L, listed[1].generation)

        val loadedA = lib.repositoryFor(createdA.key)!!.load() as ProjectLoadResult.Success
        val loadedB = lib.repositoryFor(createdB.key)!!.load() as ProjectLoadResult.Success
        assertEquals(snapshotA, loadedA.plan.elements)
        assertEquals(snapshotB, loadedB.plan.elements)
        assertEquals(createdA.projectId, loadedA.plan.projectId)
        assertEquals(createdB.projectId, loadedB.plan.projectId)

        // Guardar/autoguardar A no toca los ficheros de B.
        val mainBBefore = projectStorage(createdB.key).read(ProjectRepository.MAIN_FILE_NAME)!!
        now = 3_000L
        lib.repositoryFor(createdA.key)!!.save(
            "Casa",
            plan(500.0).snapshot(),
            projectId = createdA.projectId
        )
        now = 4_000L
        lib.repositoryFor(createdA.key)!!.autosave(
            "Casa",
            plan(600.0).snapshot(),
            projectId = createdA.projectId
        )
        assertArrayEquals(mainBBefore, projectStorage(createdB.key).read(ProjectRepository.MAIN_FILE_NAME))
        val listedA = lib.listProjects().first { it.key == createdA.key }
        assertEquals(ProjectSource.AUTOSAVE, listedA.source)
        assertEquals("Oficina", lib.repositoryFor(createdB.key)!!.load()
            .let { (it as ProjectLoadResult.Success).plan.projectName })
    }

    @Test
    fun crearProyectoRechazaNombreVacio() {
        val lib = library()
        for (name in listOf("", "   ", "\t\n")) {
            try {
                lib.createProject(name)
                fail("Debía rechazar nombre '$name'")
            } catch (_: PlanPersistenceException) {
                // Esperado.
            } catch (_: IllegalArgumentException) {
                // Esperado.
            }
        }
        assertTrue(lib.listProjects().isEmpty())
    }

    @Test
    fun crearProyectoEvitaIdentificadoresDuplicados() {
        val ids = ArrayDeque(listOf("dup", "dup", "unico"))
        val lib = library(idGenerator = { ids.removeFirst() })
        val first = lib.createProject("Primero")
        val second = lib.createProject("Segundo")
        assertEquals("dup", first.projectId)
        assertEquals("unico", second.projectId)
        assertNotEquals(first.key, second.key)
        assertEquals(2, lib.listProjects().size)

        val exhausted = library(idGenerator = { "dup" })
        try {
            exhausted.createProject("Tercero")
            fail("Debía agotar intentos de identificador")
        } catch (_: PlanPersistenceException) {
            // Esperado.
        }
        assertEquals(2, lib.listProjects().size)
    }

    @Test
    fun autosaveYCopiaSeListanYSeRecuperan() {
        val lib = library(clock = { now })
        val created = lib.createProject("A", plan(0.0).snapshot())
        val repo = lib.repositoryFor(created.key)!!
        now = 2_000L
        val snapshotAuto = plan(400.0).snapshot()
        repo.autosave("A autosave", snapshotAuto, projectId = created.projectId)

        val listedAuto = lib.listProjects().single()
        assertEquals(ProjectSource.AUTOSAVE, listedAuto.source)
        assertEquals("A autosave", listedAuto.name)
        assertTrue(listedAuto.hasAutosave)
        assertTrue(listedAuto.warnings.any {
            it.code == ProjectLoadWarningCode.AUTOSAVE_RECOVERED
        })
        val loadedAuto = lib.repositoryFor(created.key)!!.load() as ProjectLoadResult.Success
        assertEquals(snapshotAuto, loadedAuto.plan.elements)
        assertEquals(ProjectSource.AUTOSAVE, loadedAuto.source)

        // Segunda escritura manual: la copia conserva la versión anterior.
        now = 3_000L
        val snapshotMain = plan(900.0).snapshot()
        lib.repositoryFor(created.key)!!.save("A final", snapshotMain, projectId = created.projectId)
        val mainBytes = projectStorage(created.key).read(ProjectRepository.MAIN_FILE_NAME)!!
        projectStorage(created.key).writeAtomic(
            ProjectRepository.MAIN_FILE_NAME,
            "{ corrupto".toByteArray(Charsets.UTF_8)
        )
        val listedBackup = lib.listProjects().single()
        assertEquals(ProjectSource.BACKUP, listedBackup.source)
        assertTrue(listedBackup.isValid)
        assertTrue(listedBackup.hasBackup)
        val loadedBackup = lib.repositoryFor(created.key)!!.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, loadedBackup.source)
        // Cargar no repara el corrupto ni modifica ficheros.
        assertArrayEquals(
            "{ corrupto".toByteArray(Charsets.UTF_8),
            projectStorage(created.key).read(ProjectRepository.MAIN_FILE_NAME)
        )
        assertTrue(mainBytes.isNotEmpty())
    }

    @Test
    fun proyectoDanadoSeListaComoInvalidoSinOcultarOtrosNiModificarFicheros() {
        val lib = library(clock = { now })
        val good = lib.createProject("Bueno", plan(0.0).snapshot())
        val bad = lib.createProject("Dañado", plan(500.0).snapshot())

        val storage = projectStorage(bad.key)
        val bytes = "no-es-json".toByteArray(Charsets.UTF_8)
        for (name in listOf(
            ProjectRepository.MAIN_FILE_NAME,
            ProjectRepository.BACKUP_FILE_NAME,
            ProjectRepository.AUTOSAVE_FILE_NAME
        )) {
            storage.writeAtomic(name, bytes)
        }

        val listed = lib.listProjects()
        assertEquals(2, listed.size)
        val goodSummary = listed.first { it.key == good.key }
        val badSummary = listed.first { it.key == bad.key }
        assertTrue(goodSummary.isValid)
        assertEquals("Bueno", goodSummary.name)
        assertFalse(badSummary.isValid)
        assertNull(badSummary.name)
        assertNull(badSummary.projectId)
        assertFalse(badSummary.diagnostics.isEmpty())
        for (name in listOf(
            ProjectRepository.MAIN_FILE_NAME,
            ProjectRepository.BACKUP_FILE_NAME,
            ProjectRepository.AUTOSAVE_FILE_NAME
        )) {
            assertArrayEquals(bytes, storage.read(name))
        }
        val failure = lib.repositoryFor(bad.key)!!.load()
        assertTrue(failure is ProjectLoadResult.Failure)
        for (name in listOf(
            ProjectRepository.MAIN_FILE_NAME,
            ProjectRepository.BACKUP_FILE_NAME,
            ProjectRepository.AUTOSAVE_FILE_NAME
        )) {
            assertArrayEquals(bytes, storage.read(name))
        }
    }

    @Test
    fun compatibilidadLegacyRaizF61ConviveConProyectosNuevos() {
        val legacyStorage = AtomicFileStorage(root)
        val legacyRepo = ProjectRepository(legacyStorage, clock = { now++ })
        val legacySnapshot = plan(0.0).snapshot()
        val savedLegacy = legacyRepo.save("Legado", legacySnapshot)
        val legacyMainBefore = legacyStorage.read(ProjectRepository.MAIN_FILE_NAME)!!

        val lib = library(clock = { now++ })
        val listedLegacy = lib.listProjects().single()
        assertEquals(ProjectLibrary.LEGACY_KEY, listedLegacy.key)
        assertEquals("Legado", listedLegacy.name)
        assertEquals(savedLegacy.projectId, listedLegacy.projectId)
        assertTrue(listedLegacy.isValid)

        val created = lib.createProject("Nuevo", plan(2_000.0).snapshot())
        assertEquals(2, lib.listProjects().size)
        // Crear el proyecto nuevo no toca los ficheros legados.
        assertArrayEquals(legacyMainBefore, legacyStorage.read(ProjectRepository.MAIN_FILE_NAME))
        assertEquals(1, root.listFiles().orEmpty().count { it.name == ProjectRepository.MAIN_FILE_NAME })

        val loadedLegacy = lib.repositoryFor(ProjectLibrary.LEGACY_KEY)!!.load() as ProjectLoadResult.Success
        assertEquals("Legado", loadedLegacy.plan.projectName)
        assertEquals(legacySnapshot, loadedLegacy.plan.elements)

        // Guardar sobre el proyecto legado conserva su espacio raíz y no toca el nuevo.
        val mainNewBefore = projectStorage(created.key).read(ProjectRepository.MAIN_FILE_NAME)!!
        now = 9_000L
        val legacyUpdated = plan(300.0).snapshot()
        lib.repositoryFor(ProjectLibrary.LEGACY_KEY)!!.save(
            "Legado editado",
            legacyUpdated,
            projectId = savedLegacy.projectId
        )
        val legacyStorageAfter = legacyStorage.read(ProjectRepository.MAIN_FILE_NAME)!!
        assertTrue(legacyMainBefore.contentEquals(legacyStorageAfter).not())
        assertArrayEquals(mainNewBefore, projectStorage(created.key).read(ProjectRepository.MAIN_FILE_NAME))
        val reloadedLegacy = legacyRepo.load() as ProjectLoadResult.Success
        assertEquals("Legado editado", reloadedLegacy.plan.projectName)
        assertEquals(legacyUpdated, reloadedLegacy.plan.elements)
    }

    @Test
    fun legacySoloConAutosaveSeListaYRecupera() {
        val legacyStorage = AtomicFileStorage(root)
        val legacyRepo = ProjectRepository(legacyStorage, clock = { now++ })
        val snapshot = plan(0.0).snapshot()
        legacyRepo.autosave("Auto legado", snapshot, projectId = "legacy-id")

        val lib = library()
        val summary = lib.listProjects().single()
        assertEquals(ProjectLibrary.LEGACY_KEY, summary.key)
        assertEquals(ProjectSource.AUTOSAVE, summary.source)
        val loaded = lib.repositoryFor(ProjectLibrary.LEGACY_KEY)!!.load() as ProjectLoadResult.Success
        assertEquals(snapshot, loaded.plan.elements)
    }

    @Test
    fun clavesInvalidasRechazadasYEntradasAjenasIgnoradas() {
        val lib = library()
        val valid = lib.createProject("Válido")
        File(root, "directorio-ajeno").mkdirs()
        File(root, "p-${"z".repeat(64)}").mkdirs()
        File(root, "notas.txt").writeText("hola")

        assertEquals(listOf(valid.key), lib.listProjects().map { it.key })
        for (invalid in listOf(
            "../fuera",
            "",
            "p-",
            "p-${"a".repeat(63)}",
            "p-${"G".repeat(64)}",
            "p-${"a".repeat(64)}/../x",
            "legacy/otro",
            "\u0000"
        )) {
            assertNull("Debía rechazar '$invalid'", lib.repositoryFor(invalid))
        }
        assertNotNull(lib.repositoryFor(valid.key))
        assertNotNull(lib.repositoryFor(ProjectLibrary.LEGACY_KEY))
        assertFalse(File(root.parentFile, "fuera").exists())
        assertTrue(File(root, "directorio-ajeno").isDirectory)
    }

    @Test
    fun falloCreacionNoDejaProyectoParcialNiAfectaExistentes() {
        var failMainWrite = false
        val factory: (File) -> ProjectStorage = { dir ->
            val delegate = AtomicFileStorage(dir)
            object : ProjectStorage {
                override fun read(name: String): ByteArray? = delegate.read(name)
                override fun writeAtomic(name: String, data: ByteArray) {
                    if (failMainWrite && name == ProjectRepository.MAIN_FILE_NAME) {
                        throw ProjectStorageException("Fallo de creación simulado")
                    }
                    delegate.writeAtomic(name, data)
                }
                override fun delete(name: String) = delegate.delete(name)
                override fun exists(name: String): Boolean = delegate.exists(name)
            }
        }
        val lib = library(storageFactory = factory, clock = { now++ })
        val existing = lib.createProject("Existente", plan(0.0).snapshot())
        failMainWrite = true
        val generatedId = "proyecto-${nextId + 1}"
        try {
            lib.createProject("Fallido", plan(1_000.0).snapshot())
            fail("Debía fallar la escritura principal")
        } catch (_: ProjectStorageException) {
            // Esperado.
        }
        val failedKey = ProjectLibrary.projectKeyFor(generatedId)
        assertFalse(File(root, failedKey).exists())
        assertEquals(listOf(existing.key), lib.listProjects().map { it.key })

        failMainWrite = false
        val createdAfter = lib.createProject("Posterior", plan(2_000.0).snapshot())
        assertEquals(2, lib.listProjects().size)
        assertNotNull(lib.repositoryFor(createdAfter.key))
    }

    @Test
    fun falloListadoNoExponeExcepcionEnListProjects() {
        val lib = library(storageFactory = { throw ProjectStorageException("fallo de E/S") })
        try {
            lib.listProjects()
            fail("Debía propagar el fallo de almacenamiento al llamador")
        } catch (_: ProjectStorageException) {
            // El ViewModel lo traduce a error de lista sin cerrar la pantalla.
        }
    }
}
