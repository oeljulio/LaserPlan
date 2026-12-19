package com.personal.laserplan.project

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.PointElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.persistence.PlanMetadata
import com.personal.laserplan.geometry.persistence.PlanPersistence
import com.personal.laserplan.geometry.persistence.PlanPersistenceException
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class ProjectRepositoryTest {

    private lateinit var directory: File
    private lateinit var storage: AtomicFileStorage
    private var now: Long = 1_000L

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("laserplan-project-test").toFile()
        storage = AtomicFileStorage(directory)
        now = 1_000L
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun repository(
        backing: ProjectStorage = storage
    ) = ProjectRepository(backing, clock = { now })

    private fun complexPlan(): GeometryModel {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        val anchorVertex = walls.first().startVertexId
        // Pared adicional que comparte el vértice existente (identidad compartida).
        FloorPlan.createWallBetween(
            model,
            com.personal.laserplan.geometry.WallAnchor.ExistingVertex(anchorVertex),
            com.personal.laserplan.geometry.WallAnchor.NewPoint(Point2D(0.0, -1000.0)),
            thicknessMm = 150.0
        )
        val wall = walls.first()
        FloorPlan.addOpening(
            model,
            wall.id,
            OpeningType.DOOR,
            500.0,
            900.0,
            2100.0,
            WallFace.LEFT
        )
        FloorPlan.createCircle(
            model,
            Point2D(1000.0, 1200.0),
            250.0,
            fill = FillStyle(0x8011_2233L)
        )
        FloorPlan.createGeometricRectangle(
            model,
            Point2D(4200.0, 3200.0),
            Point2D(4800.0, 3800.0),
            fill = FillStyle(0xFF12_3456L)
        )
        DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 600.0,
            tier = 2,
            chainId = "cadena-prueba",
            generated = true
        )
        val point = PointElement(GeometryId("p-1"), Point2D(10.5, -20.25), layerId = null, visible = false)
        val segment = SegmentElement(
            GeometryId("s-1"),
            Segment(Point2D(-1.0, 2.0), Point2D(3.5, 4.25))
        )
        model.add(point)
        model.add(segment)
        return model
    }

    private fun smallPlan(offsetX: Double = 0.0): GeometryModel {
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

    @Test
    fun existenFicherosDevuelveEmpty() {
        val result = repository().load()
        assertEquals(ProjectLoadResult.Empty, result)
    }

    @Test
    fun guardadoManualYCargaRoundTripExacto() {
        val model = complexPlan()
        val repo = repository()
        now = 123_456L
        val saved = repo.save("Plano complejo", model.snapshot())

        assertEquals("Plano complejo", saved.projectName)
        assertEquals(123_456L, saved.savedAtEpochMs)
        assertTrue(storage.exists(ProjectRepository.MAIN_FILE_NAME))
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertTrue(loaded.warnings.isEmpty())
        assertEquals("Plano complejo", loaded.plan.projectName)
        assertEquals(123_456L, loaded.plan.savedAtEpochMs)
        assertEquals(model.snapshot(), loaded.plan.elements)
        assertEquals(1, loaded.plan.elements.values.count { it is DimensionElement })
        assertEquals(1, loaded.plan.elements.values.filterIsInstance<com.personal.laserplan.geometry.RectangleElement>().size)
    }

    @Test
    fun segundoGuardadoConservaCopiaAnterior() {
        val repo = repository()
        val modelA = smallPlan(0.0)
        val snapshotA = modelA.snapshot()
        now = 1000L
        repo.save("A", snapshotA)

        val modelB = smallPlan(500.0)
        val snapshotB = modelB.snapshot()
        now = 2000L
        repo.save("B", snapshotB)

        val backupBytes = storage.read(ProjectRepository.BACKUP_FILE_NAME)
        assertNotNull(backupBytes)
        val backupPlan = PlanPersistence.decode(String(backupBytes!!, Charsets.UTF_8))
        assertEquals("A", backupPlan.projectName)
        assertEquals(snapshotA, backupPlan.elements)

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotB, loaded.plan.elements)
        assertEquals("B", loaded.plan.projectName)

        // La copia conserva exactamente el estado A anterior.
        storage.delete(ProjectRepository.MAIN_FILE_NAME)
        val recovered = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, recovered.source)
        assertEquals(snapshotA, recovered.plan.elements)
        assertEquals("A", recovered.plan.projectName)
    }

    @Test
    fun principalCorruptoSeRecuperaCopiaSinModificarFicheros() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(500.0).snapshot()
        now = 1000L
        repo.save("A", snapshotA)
        now = 2000L
        repo.save("B", snapshotB)

        val corruptBytes = "{ no es json".toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.MAIN_FILE_NAME, corruptBytes)

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, loaded.source)
        assertEquals(snapshotA, loaded.plan.elements)
        assertTrue(loaded.warnings.any {
            it.code == ProjectLoadWarningCode.INVALID_FILE_IGNORED &&
                it.fileName == ProjectRepository.MAIN_FILE_NAME
        })
        assertTrue(loaded.warnings.any { it.code == ProjectLoadWarningCode.BACKUP_RECOVERED })
        // Cargar nunca destruye ni repara silenciosamente el fichero corrupto.
        assertArrayEquals(corruptBytes, storage.read(ProjectRepository.MAIN_FILE_NAME))
    }

    @Test
    fun autosaveMasRecienteSeRecuperaAlCargar() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(800.0).snapshot()
        now = 1000L
        repo.save("Proyecto", snapshotA)
        now = 2000L
        repo.autosave("Proyecto", snapshotB)

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, loaded.source)
        assertEquals(snapshotB, loaded.plan.elements)
        assertEquals(2000L, loaded.plan.savedAtEpochMs)
        assertTrue(loaded.warnings.any { it.code == ProjectLoadWarningCode.AUTOSAVE_RECOVERED })
        // El guardado manual no se toca durante la carga.
        storage.delete(ProjectRepository.AUTOSAVE_FILE_NAME)
        val manual = repo.load() as ProjectLoadResult.Success
        assertEquals(snapshotA, manual.plan.elements)
    }

    @Test
    fun autosaveMasAntiguoOIgualNoSustituyePrincipal() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(800.0).snapshot()
        now = 1000L
        repo.autosave("Proyecto", snapshotB)
        now = 2000L
        repo.save("Proyecto", snapshotA)
        val savedMain = repo.load() as ProjectLoadResult.Success
        // El save manual limpia el autosave; lo recreamos con generación y
        // fecha anteriores para la misma identidad de proyecto.
        val olderAutosave = PlanPersistence.encode(
            PlanMetadata("Proyecto", 500L, savedMain.plan.projectId, 1L),
            emptyMap()
        ).toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, olderAutosave)
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotA, loaded.plan.elements)
    }

    @Test
    fun autosaveInvalidoSeIgnoraYNoSeElimina() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        now = 1000L
        repo.save("Proyecto", snapshotA)
        val corrupt = "autosave truncado".toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, corrupt)

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotA, loaded.plan.elements)
        assertTrue(loaded.warnings.any {
            it.code == ProjectLoadWarningCode.INVALID_FILE_IGNORED &&
                it.fileName == ProjectRepository.AUTOSAVE_FILE_NAME
        })
        assertArrayEquals(corrupt, storage.read(ProjectRepository.AUTOSAVE_FILE_NAME))
    }

    @Test
    fun cargaFallidaConTodosLosFicherosCorruptosNoDestruyeNada() {
        val repo = repository()
        val corruptMain = "corrupto-main".toByteArray(Charsets.UTF_8)
        val corruptBackup = "corrupto-backup".toByteArray(Charsets.UTF_8)
        val corruptAuto = "corrupto-auto".toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.MAIN_FILE_NAME, corruptMain)
        storage.writeAtomic(ProjectRepository.BACKUP_FILE_NAME, corruptBackup)
        storage.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, corruptAuto)

        val result = repo.load()
        assertTrue(result is ProjectLoadResult.Failure)
        val diagnostics = (result as ProjectLoadResult.Failure).diagnostics
        assertEquals(3, diagnostics.size)
        assertArrayEquals(corruptMain, storage.read(ProjectRepository.MAIN_FILE_NAME))
        assertArrayEquals(corruptBackup, storage.read(ProjectRepository.BACKUP_FILE_NAME))
        assertArrayEquals(corruptAuto, storage.read(ProjectRepository.AUTOSAVE_FILE_NAME))
    }

    @Test
    fun versionFuturaSeRechazaYNoModificaFicheros() {
        val repo = repository()
        val snapshot = smallPlan().snapshot()
        now = 1000L
        repo.save("Proyecto", snapshot)
        val original = storage.read(ProjectRepository.MAIN_FILE_NAME)!!
        val text = String(original, Charsets.UTF_8)
            .replace("\"schemaVersion\":2", "\"schemaVersion\":99")
        val futureBytes = text.toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.MAIN_FILE_NAME, futureBytes)

        val result = repo.load()
        assertTrue(result is ProjectLoadResult.Failure)
        val diagnostic = (result as ProjectLoadResult.Failure).diagnostics.single()
        assertTrue(diagnostic.message.contains("versión", ignoreCase = true))
        assertArrayEquals(futureBytes, storage.read(ProjectRepository.MAIN_FILE_NAME))
    }

    @Test
    fun versionFuturaEnPrincipalPermiteRecuperarCopiaValida() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(500.0).snapshot()
        now = 1000L
        repo.save("A", snapshotA)
        now = 2000L
        repo.save("B", snapshotB)
        val mainText = String(storage.read(ProjectRepository.MAIN_FILE_NAME)!!, Charsets.UTF_8)
            .replace("\"schemaVersion\":2", "\"schemaVersion\":99")
        storage.writeAtomic(ProjectRepository.MAIN_FILE_NAME, mainText.toByteArray(Charsets.UTF_8))

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, loaded.source)
        assertEquals(snapshotA, loaded.plan.elements)
    }

    @Test
    fun ficheroTruncadoTemporalAbandonadoYUtfInvalido() {
        val repo = repository()
        val snapshot = smallPlan().snapshot()
        now = 1000L
        repo.save("Proyecto", snapshot)
        val mainBytes = storage.read(ProjectRepository.MAIN_FILE_NAME)!!

        // Temporal abandonado por una escritura interrumpida: se ignora.
        val temp = File(directory, "${ProjectRepository.MAIN_FILE_NAME}.tmp")
        temp.writeBytes(mainBytes.copyOf(mainBytes.size / 2))
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshot, loaded.plan.elements)

        // Truncado real del principal sin copia: fallo de carga seguro.
        storage.writeAtomic(
            ProjectRepository.MAIN_FILE_NAME,
            mainBytes.copyOf(mainBytes.size - 1)
        )
        assertTrue(repo.load() is ProjectLoadResult.Failure)

        // Bytes no UTF-8.
        storage.writeAtomic(
            ProjectRepository.MAIN_FILE_NAME,
            byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x00, 0x01)
        )
        val invalidUtf = repo.load()
        assertTrue(invalidUtf is ProjectLoadResult.Failure)
    }

    @Test
    fun escrituraInterrumpidaMantieneUltimoGuardadoValido() {
        val failFlag = booleanArrayOf(false)
        val interrupting = object : ProjectStorage {
            override fun read(name: String): ByteArray? = storage.read(name)
            override fun writeAtomic(name: String, data: ByteArray) {
                if (failFlag[0] && name == ProjectRepository.MAIN_FILE_NAME) {
                    // Simula una caída tras escribir un temporal parcial.
                    File(directory, "$name.tmp").writeBytes(data.copyOf(data.size / 3))
                    throw ProjectStorageException("Escritura interrumpida simulada")
                }
                storage.writeAtomic(name, data)
            }
            override fun delete(name: String) = storage.delete(name)
            override fun exists(name: String) = storage.exists(name)
        }
        val repo = repository(interrupting)
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(500.0).snapshot()
        val snapshotC = smallPlan(900.0).snapshot()
        now = 1000L
        repo.save("A", snapshotA)
        now = 2000L
        repo.save("B", snapshotB) // backup = A
        val backupBefore = storage.read(ProjectRepository.BACKUP_FILE_NAME)!!

        failFlag[0] = true
        now = 3000L
        try {
            repo.save("C", snapshotC)
            fail("Debía fallar la escritura interrumpida")
        } catch (_: ProjectStorageException) {
            // Esperado.
        }

        // El principal B y la copia A siguen intactos; el temporal parcial se ignora.
        assertTrue(File(directory, "${ProjectRepository.MAIN_FILE_NAME}.tmp").exists())
        assertArrayEquals(backupBefore, storage.read(ProjectRepository.BACKUP_FILE_NAME))
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotB, loaded.plan.elements)
        assertEquals("B", loaded.plan.projectName)
        storage.delete(ProjectRepository.MAIN_FILE_NAME)
        val recovered = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, recovered.source)
        assertEquals(snapshotA, recovered.plan.elements)
    }

    @Test
    fun falloAlActualizarCopiaTrasPublicarPrincipalConservaCopiaPrevia() {
        val failFlag = booleanArrayOf(false)
        val interrupting = object : ProjectStorage {
            override fun read(name: String): ByteArray? = storage.read(name)
            override fun writeAtomic(name: String, data: ByteArray) {
                if (failFlag[0] && name == ProjectRepository.BACKUP_FILE_NAME) {
                    throw ProjectStorageException("Fallo de copia simulado")
                }
                storage.writeAtomic(name, data)
            }
            override fun delete(name: String) = storage.delete(name)
            override fun exists(name: String) = storage.exists(name)
        }
        val repo = repository(interrupting)
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(500.0).snapshot()
        val snapshotC = smallPlan(900.0).snapshot()
        now = 1000L
        repo.save("A", snapshotA)
        now = 2000L
        repo.save("B", snapshotB) // backup = A
        val backupBefore = storage.read(ProjectRepository.BACKUP_FILE_NAME)!!

        failFlag[0] = true
        now = 3000L
        val saved = repo.save("C", snapshotC)
        assertEquals("C", saved.projectName)

        // El principal nuevo se publicó y la copia previa A permanece intacta.
        assertArrayEquals(backupBefore, storage.read(ProjectRepository.BACKUP_FILE_NAME))
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotC, loaded.plan.elements)
        storage.delete(ProjectRepository.MAIN_FILE_NAME)
        val recovered = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, recovered.source)
        assertEquals(snapshotA, recovered.plan.elements)
    }

    @Test
    fun modeloInvalidoNoSeGuardaNiAlteraUltimoValido() {
        val repo = repository()
        val snapshotA = smallPlan().snapshot()
        now = 1000L
        repo.save("Proyecto", snapshotA)
        val mainBefore = storage.read(ProjectRepository.MAIN_FILE_NAME)
        val invalid = linkedMapOf<GeometryId, GeometryElement>(
            GeometryId("w1") to WallElement(
                GeometryId("w1"),
                GeometryId("no-existe-a"),
                GeometryId("no-existe-b"),
                100.0,
                Segment(Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
            )
        )
        try {
            now = 2000L
            repo.save("Proyecto", invalid)
            fail("El modelo inválido no debe guardarse")
        } catch (_: PlanPersistenceException) {
            // Esperado.
        }
        assertArrayEquals(mainBefore, storage.read(ProjectRepository.MAIN_FILE_NAME))
    }

    @Test
    fun principalAusenteRecuperaAutosaveOCopia() {
        val repo = repository()
        val snapshot = smallPlan(0.0).snapshot()
        now = 1000L
        repo.save("A", snapshot)
        storage.delete(ProjectRepository.MAIN_FILE_NAME)

        // Sin copia ni autosave no hay nada que recuperar.
        assertEquals(ProjectLoadResult.Empty, repo.load())

        // Con autoguardado válido y principal ausente se recupera autosave.
        now = 2000L
        repo.autosave("A", snapshot)
        val recovered = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, recovered.source)
        assertTrue(recovered.warnings.any { it.code == ProjectLoadWarningCode.MAIN_MISSING })
        assertEquals(snapshot, recovered.plan.elements)
    }

    @Test
    fun ausenciaPrincipalConCopiaYAutosaveEligeMasReciente() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(200.0).snapshot()
        val snapshotC = smallPlan(400.0).snapshot()
        now = 1000L
        repo.save("A", snapshotA)
        now = 2000L
        repo.save("B", snapshotB) // backup = A (savedAt 1000)
        now = 3000L
        repo.autosave("C", snapshotC)
        storage.delete(ProjectRepository.MAIN_FILE_NAME)

        // Autosave C (3000) es más reciente que la copia A (1000).
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, loaded.source)
        assertEquals(snapshotC, loaded.plan.elements)

        // Un autosave con generación/fecha anteriores a la copia no la sustituye.
        storage.delete(ProjectRepository.AUTOSAVE_FILE_NAME)
        val backupPlan = PlanPersistence.decode(
            String(storage.read(ProjectRepository.BACKUP_FILE_NAME)!!, Charsets.UTF_8)
        )
        val olderAutosave = PlanPersistence.encode(
            PlanMetadata("C", 500L, backupPlan.projectId, backupPlan.generation),
            snapshotC
        ).toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, olderAutosave)
        val loadedBackup = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, loadedBackup.source)
        assertEquals(snapshotA, loadedBackup.plan.elements)
    }



    @Test
    fun guardadoSobrePrincipalCorruptoNoDestruyeCopiaValida() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(500.0).snapshot()
        val snapshotC = smallPlan(900.0).snapshot()
        now = 1000L
        repo.save("A", snapshotA)
        now = 2000L
        repo.save("B", snapshotB) // backup = A
        storage.writeAtomic(
            ProjectRepository.MAIN_FILE_NAME,
            "main-corrupto".toByteArray(Charsets.UTF_8)
        )
        now = 3000L
        repo.save("C", snapshotC)

        // El principal nuevo es válido y la copia buena A no se sustituyó por
        // el principal corrupto.
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotC, loaded.plan.elements)

        storage.delete(ProjectRepository.MAIN_FILE_NAME)
        val recovered = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, recovered.source)
        assertEquals(snapshotA, recovered.plan.elements)
        assertEquals("A", recovered.plan.projectName)
    }

    @Test
    fun operacionesConcurrentesMantienenFicherosValidosYSinTemporales() {
        val time = AtomicLong(1_000L)
        val repo = ProjectRepository(storage, clock = { time.incrementAndGet() })
        val pool = Executors.newFixedThreadPool(4)
        try {
            val start = CountDownLatch(1)
            val futures = (0 until 4).map { thread ->
                pool.submit {
                    start.await()
                    for (i in 0 until 5) {
                        val snapshot = smallPlan((thread * 1000 + i * 50).toDouble()).snapshot()
                        if ((thread + i) % 2 == 0) {
                            repo.save("P$thread-$i", snapshot)
                        } else {
                            repo.autosave("P$thread-$i", snapshot)
                        }
                        val loaded = repo.load()
                        if (loaded is ProjectLoadResult.Failure) {
                            throw AssertionError(
                                "Carga inválida durante operaciones concurrentes: ${loaded.diagnostics}"
                            )
                        }
                    }
                }
            }
            start.countDown()
            futures.forEach { it.get(30, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
        val finalLoaded = repo.load() as ProjectLoadResult.Success
        assertTrue(finalLoaded.plan.projectId.isNotBlank())
        assertTrue(finalLoaded.plan.generation >= 1L)
        assertTrue(directory.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
    }

    @Test
    fun almacenamientoAtomicoRechazaNombresInvalidos() {
        try {
            storage.read("../fuera.plan")
            fail("Debía rechazar ruta con traversal")
        } catch (_: ProjectStorageException) {
            // Esperado.
        }
        try {
            storage.writeAtomic("a/b", byteArrayOf(1))
            fail("Debía rechazar separador de ruta")
        } catch (_: ProjectStorageException) {
            // Esperado.
        }
        try {
            storage.read("a\u0000b")
            fail("Debía rechazar carácter de control")
        } catch (_: ProjectStorageException) {
            // Esperado.
        }
        assertTrue(directory.listFiles().orEmpty().none { it.name == "a" })
    }
    @Test
    fun proyectoNuevoIdentidadDistintaNoSeContaminaConAutosaveAjenoMasReciente() {
        val repo = repository()
        val snapshotC = smallPlan(0.0).snapshot()
        val snapshotA = smallPlan(600.0).snapshot()
        now = 1_000L
        val saved = repo.save("C", snapshotC, projectId = "proyecto-C")
        assertEquals("proyecto-C", saved.projectId)

        // Autoguardado válido de otra identidad, con generación y timestamp mayores.
        val foreignAutosave = PlanPersistence.encode(
            PlanMetadata("A", 9_999L, "proyecto-A", 999L),
            snapshotA
        ).toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, foreignAutosave)

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotC, loaded.plan.elements)
        assertEquals("proyecto-C", loaded.plan.projectId)
        assertTrue(loaded.warnings.any {
            it.code == ProjectLoadWarningCode.AUTOSAVE_FROM_OTHER_PROJECT
        })
        assertArrayEquals(foreignAutosave, storage.read(ProjectRepository.AUTOSAVE_FILE_NAME))
    }

    @Test
    fun reinicioContinuaIdentidadYGeneracionYAutosaveGanaAlPrincipal() {
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(500.0).snapshot()
        val snapshotC = smallPlan(900.0).snapshot()
        now = 1_000L
        val repo1 = repository()
        val savedA = repo1.save("A", snapshotA)
        assertEquals(1L, savedA.generation)

        // Nuevo proceso/repositorio sobre el mismo almacenamiento.
        now = 2_000L
        val repo2 = repository()
        val savedAuto = repo2.autosave("B", snapshotB)
        assertNotNull(savedAuto)
        savedAuto!!
        assertEquals(savedA.projectId, savedAuto.projectId)
        assertTrue(savedAuto.generation > savedA.generation)
        val loadedAuto = repo2.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, loadedAuto.source)
        assertEquals(savedA.projectId, loadedAuto.plan.projectId)
        assertEquals(savedAuto.generation, loadedAuto.plan.generation)

        now = 3_000L
        val repo3 = repository()
        val savedC = repo3.save("C", snapshotC)
        assertEquals(savedA.projectId, savedC.projectId)
        assertTrue(savedC.generation > savedAuto.generation)
        assertFalse(storage.exists(ProjectRepository.AUTOSAVE_FILE_NAME))
        val backupPlan = PlanPersistence.decode(
            String(storage.read(ProjectRepository.BACKUP_FILE_NAME)!!, Charsets.UTF_8)
        )
        assertEquals("A", backupPlan.projectName)
        assertEquals(snapshotA, backupPlan.elements)
        val loadedMain = repo3.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loadedMain.source)
        assertEquals(snapshotC, loadedMain.plan.elements)
    }

    @Test
    fun relojRetrocedeYFalloLimpiezaNoRecuperaAutosaveAntiguo() {
        var failDeleteAutosave = false
        val deleteFailingStorage = object : ProjectStorage {
            override fun read(name: String): ByteArray? = storage.read(name)
            override fun writeAtomic(name: String, data: ByteArray) = storage.writeAtomic(name, data)
            override fun delete(name: String) {
                if (failDeleteAutosave && name == ProjectRepository.AUTOSAVE_FILE_NAME) {
                    throw ProjectStorageException("Fallo de limpieza simulado")
                }
                storage.delete(name)
            }
            override fun exists(name: String): Boolean = storage.exists(name)
        }
        val repo = repository(deleteFailingStorage)
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(500.0).snapshot()
        val snapshotC = smallPlan(900.0).snapshot()
        now = 1_000L
        val savedA = repo.save("A", snapshotA)
        now = 2_000L
        repo.autosave("B", snapshotB)
        val oldAutosaveBytes = storage.read(ProjectRepository.AUTOSAVE_FILE_NAME)!!

        // El reloj del sistema retrocede y la limpieza del autosave falla.
        now = 500L
        failDeleteAutosave = true
        val savedC = repo.save("C", snapshotC)
        assertEquals(savedA.projectId, savedC.projectId)
        assertTrue(savedC.savedAtEpochMs > 2_000L)
        assertEquals(2_001L, savedC.savedAtEpochMs)
        assertArrayEquals(oldAutosaveBytes, storage.read(ProjectRepository.AUTOSAVE_FILE_NAME))

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.MAIN, loaded.source)
        assertEquals(snapshotC, loaded.plan.elements)
        assertEquals("C", loaded.plan.projectName)
    }

    @Test
    fun puertaDeConfirmacionEnDiscoImpideRenameTrasInvalidacion() {
        val target = "prueba.plan"
        storage.writeAtomic(target, "contenido-anterior".toByteArray(Charsets.UTF_8))
        val guard = ProjectWriteGuard()
        val expected = guard.current()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val gate = object : AtomicCommitGate {
            override fun isCurrent(): Boolean = guard.current() == expected

            override fun commit(commitAction: () -> Unit): Boolean {
                entered.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                return guard.gate(expected).commit(commitAction)
            }
        }
        val pool = Executors.newSingleThreadExecutor()
        try {
            val future = pool.submit<Boolean> {
                storage.writeAtomicGuarded(target, "contenido-nuevo".toByteArray(Charsets.UTF_8), gate)
            }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            guard.invalidate()
            release.countDown()
            assertFalse(future.get(5, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
        assertEquals(
            "contenido-anterior",
            String(storage.read(target)!!, Charsets.UTF_8)
        )
        assertFalse(File(directory, "$target.tmp").exists())
    }

    @Test
    fun autosaveRepositoryCanceladoPorPuertaNoSobrescribeAutosavePrevio() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(500.0).snapshot()
        val savedAuto = repo.autosave("A", snapshotA)
        assertNotNull(savedAuto)
        val before = storage.read(ProjectRepository.AUTOSAVE_FILE_NAME)!!

        val guard = ProjectWriteGuard()
        val staleGate = guard.gate(guard.current())
        guard.invalidate()
        val canceled = repo.autosave("B", snapshotB, commitGate = staleGate)
        assertNull(canceled)
        assertArrayEquals(before, storage.read(ProjectRepository.AUTOSAVE_FILE_NAME))
        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, loaded.source)
        assertEquals(snapshotA, loaded.plan.elements)
    }

    @Test
    fun copiaDeMismaIdentidadMasNuevaSeConsideraFrenteAPrincipalYAutosave() {
        val repo = repository()
        val snapshotA = smallPlan(0.0).snapshot()
        val snapshotB = smallPlan(300.0).snapshot()
        val snapshotC = smallPlan(600.0).snapshot()
        val snapshotD = smallPlan(900.0).snapshot()
        now = 1_000L
        val savedA = repo.save("A", snapshotA)
        now = 2_000L
        repo.save("B", snapshotB) // backup = A
        now = 3_000L
        repo.autosave("C", snapshotC)

        // Manipulación externa: la copia de la misma identidad es lógicamente
        // más nueva que principal y autosave.
        val newerBackup = PlanPersistence.encode(
            PlanMetadata("D", 9_000L, savedA.projectId, 9L),
            snapshotD
        ).toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.BACKUP_FILE_NAME, newerBackup)

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, loaded.source)
        assertEquals(snapshotD, loaded.plan.elements)
        assertEquals("D", loaded.plan.projectName)
        assertEquals(9L, loaded.plan.generation)
        assertTrue(loaded.warnings.any { it.code == ProjectLoadWarningCode.BACKUP_RECOVERED })
    }

    @Test
    fun copiaDeProyectoDistintoGanaAAutosavePorGeneracionYTimestamp() {
        val repo = repository()
        val snapshotBackup = smallPlan(0.0).snapshot()
        val snapshotForeign = smallPlan(500.0).snapshot()
        now = 5_000L
        val savedMain = repo.save("Actual", snapshotBackup, projectId = "proyecto-actual")
        // Copia manual válida del proyecto actual con generación 2.
        val backup = PlanPersistence.encode(
            PlanMetadata("Actual", 5_000L, savedMain.projectId, 2L),
            snapshotBackup
        ).toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.BACKUP_FILE_NAME, backup)
        // Autosave de otro proyecto con timestamp mayor pero generación menor.
        val foreign = PlanPersistence.encode(
            PlanMetadata("Ajeno", 9_999L, "proyecto-ajeno", 1L),
            snapshotForeign
        ).toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.AUTOSAVE_FILE_NAME, foreign)
        storage.delete(ProjectRepository.MAIN_FILE_NAME)

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.BACKUP, loaded.source)
        assertEquals(snapshotBackup, loaded.plan.elements)
        assertTrue(loaded.warnings.any {
            it.code == ProjectLoadWarningCode.AUTOSAVE_FROM_OTHER_PROJECT
        })
    }

    @Test
    fun copiaDeProyectoDistintoSeIgnoraConDiagnosticoAlElegirAutosave() {
        val repo = repository()
        val snapshotAuto = smallPlan(0.0).snapshot()
        val snapshotForeignBackup = smallPlan(500.0).snapshot()
        now = 1_000L
        repo.autosave("Auto", snapshotAuto, projectId = "proyecto-auto")
        now = 1_500L
        val savedAuto = repo.autosave("Auto", snapshotAuto, projectId = "proyecto-auto")
        assertEquals(2L, savedAuto!!.generation)
        now = 2_000L
        val foreignBackup = PlanPersistence.encode(
            PlanMetadata("Ajeno", 2_000L, "proyecto-ajeno", 1L),
            snapshotForeignBackup
        ).toByteArray(Charsets.UTF_8)
        storage.writeAtomic(ProjectRepository.BACKUP_FILE_NAME, foreignBackup)
        storage.delete(ProjectRepository.MAIN_FILE_NAME)

        val loaded = repo.load() as ProjectLoadResult.Success
        assertEquals(ProjectSource.AUTOSAVE, loaded.source)
        assertEquals(snapshotAuto, loaded.plan.elements)
        assertEquals("proyecto-auto", loaded.plan.projectId)
        assertTrue(loaded.warnings.any {
            it.code == ProjectLoadWarningCode.BACKUP_FROM_OTHER_PROJECT &&
                it.fileName == ProjectRepository.BACKUP_FILE_NAME
        })
        assertArrayEquals(
            foreignBackup,
            storage.read(ProjectRepository.BACKUP_FILE_NAME)
        )
    }

}
