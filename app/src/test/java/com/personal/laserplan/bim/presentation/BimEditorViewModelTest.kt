package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSite
import com.personal.laserplan.geometry.bim.BimSiteImport
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import com.personal.laserplan.geometry.bim.BimNumericOrigin
import com.personal.laserplan.geometry.bim.BimNumericParameterIds
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.nio.file.Files

/** Pruebas de sesión documental y comandos del editor BIM-2. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorViewModelTest {
    @Test
    fun theChosenWallTypeStaysUntilChangedByHand() {
        val viewModel = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-type"))
        fun wall(y: Double) {
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, y))
            viewModel.onCanvasTap(BimPoint2(3000.0, y))
        }
        wall(0.0)
        val first = viewModel.state.selectedWallId!!
        // Elegido desde un muro ya colocado.
        viewModel.selectWall(first)
        viewModel.newWallType()
        val type = viewModel.state.wallTypeId!!
        wall(2000.0)
        wall(4000.0)
        assertEquals(3, viewModel.state.document.walls().count { it.typeId == type })

        // Tocar un muro no cambia el tipo de dibujo; elegir genérico sí.
        viewModel.selectWall(first)
        assertEquals(type, viewModel.state.wallTypeId)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.chooseWallType(null)
        wall(6000.0)
        assertNull(viewModel.state.document.wall(viewModel.state.selectedWallId!!)!!.typeId)
    }

    @Test
    fun aPlacedStairIsDraggedAndTurnedAndCanBeUndone() {
        val viewModel = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-drag"))
        viewModel.setTool(BimEditorTool.STAIR)
        viewModel.onCanvasTap(BimPoint2(1000.0, 1000.0))
        val placed = viewModel.state.document.elements().single()

        // El dedo cae en el medio de la escalera, sea cual sea su orientación.
        val middle = com.personal.laserplan.geometry.bim.BimElementPlacement.centre(placed)
        // Sin seleccionarla no se arrastra: el dedo desplaza el plano.
        viewModel.setTool(BimEditorTool.SELECT)
        assertFalse(viewModel.grabAt(middle, 100.0))
        viewModel.selectElement(placed.id)
        assertTrue(viewModel.grabAt(middle, 100.0))
        viewModel.dragBy(500.0, 700.0, BimPoint2(middle.xMm + 500.0, middle.yMm + 700.0), 100.0)
        // Mientras se arrastra no se guarda nada.
        assertEquals(placed, viewModel.state.document.elements().single())
        viewModel.dropDrag()
        val moved = viewModel.state.document.elements().single()
        assertEquals(1500.0, moved.location.xMm, 1e-6)
        assertEquals(1700.0, moved.location.yMm, 1e-6)
        assertEquals(moved.id, viewModel.state.selectedElementId)

        viewModel.turnSelectedElement()
        val turned = viewModel.state.document.elements().single()
        assertFalse(turned == moved)
        viewModel.undo()
        assertEquals(moved, viewModel.state.document.elements().single())
    }

    @Test
    fun aMovableObjectShowsItsPropertiesOnTheSecondTap() {
        val viewModel = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-second-tap"))
        viewModel.setTool(BimEditorTool.STAIR)
        viewModel.onCanvasTap(BimPoint2(1000.0, 1000.0))
        val middle = com.personal.laserplan.geometry.bim.BimElementPlacement.centre(
            viewModel.state.document.elements().single()
        )
        viewModel.setTool(BimEditorTool.SELECT)
        viewModel.selectElement(null)
        viewModel.onCanvasTap(middle)
        assertNotNull(viewModel.state.selectedElementId)
        assertNull(viewModel.state.detailsId)
        viewModel.onCanvasTap(middle)
        assertEquals(viewModel.state.selectedElementId!!.value, viewModel.state.detailsId)
    }

    @Test
    fun wallCreationUndoRedoUsesSingleDocumentHistory() {
        val directory = Files.createTempDirectory("laserplan-bim-session")
        val viewModel = BimEditorViewModel(directory)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))

        assertEquals(1, viewModel.state.document.walls().size)
        assertEquals(1L, viewModel.state.document.revision)
        assertNotNull(viewModel.state.selectedWallId)
        assertEquals(true, viewModel.state.canUndo)

        viewModel.undo()
        assertEquals(0, viewModel.state.document.walls().size)
        assertEquals(2L, viewModel.state.document.revision)
        assertNull(viewModel.state.selectedWallId)

        viewModel.redo()
        assertEquals(1, viewModel.state.document.walls().size)
        assertEquals(3L, viewModel.state.document.revision)
    }

    @Test
    fun consecutiveUndoRedoShowsOnlyThePlanOfTheCurrentRevision() {
        val viewModel = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-multi-undo"))
        fun awaitPlan(walls: Int) {
            repeat(1_000) {
                shadowOf(Looper.getMainLooper()).idle()
                val state = viewModel.state
                if (state.projection != null) {
                    assertEquals(state.document.revision, state.projectionRevision)
                    assertEquals(walls, state.projection!!.wallRegions.flatMap { it.contributingWallIds }.toSet().size)
                    return
                }
                Thread.sleep(10)
            }
            throw AssertionError("Sin planta: " + viewModel.state.projectionError)
        }
        fun wall(y: Double) {
            viewModel.setTool(BimEditorTool.WALL)
            viewModel.onCanvasTap(BimPoint2(0.0, y))
            viewModel.onCanvasTap(BimPoint2(3000.0, y))
        }
        awaitPlan(0)
        wall(0.0)
        wall(2000.0)
        awaitPlan(2)
        viewModel.undo()
        viewModel.undo()
        awaitPlan(0)
        assertFalse(viewModel.state.canUndo)
        viewModel.redo()
        viewModel.redo()
        awaitPlan(2)
        assertEquals(6L, viewModel.state.document.revision)
    }

    @Test
    fun wallPreviewIsTransientAndDoesNotAdvanceDocumentRevision() {
        val directory = Files.createTempDirectory("laserplan-bim-preview")
        val viewModel = BimEditorViewModel(directory)
        viewModel.setTool(BimEditorTool.WALL)
        val start = BimPoint2(0.0, 0.0)
        val end = BimPoint2(1800.0, 0.0)
        viewModel.onCanvasTap(start)
        viewModel.updatePreviewPoint(end)

        assertEquals(0L, viewModel.state.document.revision)
        assertEquals(end, viewModel.state.previewPoint)
        viewModel.setTool(BimEditorTool.SELECT)
        assertNull(viewModel.state.pendingWallStart)
        assertNull(viewModel.state.previewPoint)
    }

    @Test
    fun wallPropertiesAreCommittedThroughTheDocumentSession() {
        val directory = Files.createTempDirectory("laserplan-bim-properties")
        val viewModel = BimEditorViewModel(directory)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
        val wallId = viewModel.state.selectedWallId!!

        viewModel.updateSelectedWall(4200.0, 200.0, 2700.0, "200.00", "2700.0")

        assertEquals(2L, viewModel.state.document.revision)
        assertEquals(4200.0, viewModel.state.document.wallLengthMm(wallId), 0.001)
        assertEquals(200.0, viewModel.state.document.wall(wallId)!!.thicknessMm, 0.0)
        assertEquals(2700.0, viewModel.state.document.wall(wallId)!!.heightMm, 0.0)
        val provenance = viewModel.state.document.parameterProvenance()
        assertEquals("200.00", provenance.single {
            it.elementId == wallId.value && it.parameterId == BimNumericParameterIds.WALL_THICKNESS
        }.sourceDecimal)
        assertEquals("2700.0", provenance.single {
            it.elementId == wallId.value && it.parameterId == BimNumericParameterIds.WALL_HEIGHT
        }.sourceDecimal)
        assertEquals(BimNumericOrigin.MANUAL, provenance.first { it.elementId == wallId.value }.origin)

        viewModel.undo()
        assertEquals(0, viewModel.state.document.parameterProvenance().size)
        viewModel.redo()
        assertEquals("200.00", viewModel.state.document.parameterProvenance().single {
            it.elementId == wallId.value && it.parameterId == BimNumericParameterIds.WALL_THICKNESS
        }.sourceDecimal)
    }

    @Test
    fun editingOnlyLengthDoesNotInventManualProvenance() {
        val directory = Files.createTempDirectory("laserplan-bim-length-only")
        val viewModel = BimEditorViewModel(directory)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))

        viewModel.updateSelectedWall(4200.0, 150.0, 2700.0, null, null)

        assertEquals(4200.0, viewModel.state.document.wallLengthMm(viewModel.state.selectedWallId!!), 0.001)
        assertTrue(viewModel.state.document.parameterProvenance().isEmpty())
    }

    @Test
    fun editingThicknessDoesNotClaimHeightWasManuallyEntered() {
        val directory = Files.createTempDirectory("laserplan-bim-thickness-only")
        val viewModel = BimEditorViewModel(directory)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
        val wallId = viewModel.state.selectedWallId!!

        viewModel.updateSelectedWall(3000.0, 175.0, 2700.0, "175.00", null)

        val provenance = viewModel.state.document.parameterProvenance()
        assertEquals(1, provenance.size)
        assertEquals(wallId.value, provenance.single().elementId)
        assertEquals(BimNumericParameterIds.WALL_THICKNESS, provenance.single().parameterId)
        assertEquals("175.00", provenance.single().sourceDecimal)
    }

    @Test
    fun legacyV1IsReadOnlyUntilUserConfirmsMigration() {
        val directory = Files.createTempDirectory("laserplan-bim-v1-readonly")
        Files.writeString(directory.resolve("model.bim"), legacyV1())
        val viewModel = BimEditorViewModel(directory)

        assertTrue(viewModel.state.migrationRequired)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
        assertEquals(0, viewModel.state.document.walls().size)
        assertEquals(1, BimNativeCodec.schemaVersionOf(Files.readString(directory.resolve("model.bim"))))

        viewModel.migrateToV2()

        assertFalse(viewModel.state.migrationRequired)
        assertEquals(2, BimNativeCodec.schemaVersionOf(Files.readString(directory.resolve("model.bim"))))
        assertTrue(Files.exists(directory.resolve("model.bim.bak")))
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
        assertEquals(1, viewModel.state.document.walls().size)
    }

    @Test
    fun damagedStoreBlocksEditsAndDoesNotReplaceExistingFiles() {
        val directory = Files.createTempDirectory("laserplan-bim-damaged")
        Files.writeString(directory.resolve("model.bim"), "damaged")
        Files.writeString(directory.resolve("model.bim.bak"), "also damaged")
        val viewModel = BimEditorViewModel(directory)
        assertNotNull(viewModel.state.storageError)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
        assertEquals(0, viewModel.state.document.walls().size)
        assertEquals("damaged", Files.readString(directory.resolve("model.bim")))
    }
    /**
     * Fila T-006 de la matriz BIM-3: si el guardado falla, el documento en
     * memoria sigue coherente y marcado como pendiente, y el principal y la
     * copia anteriores quedan byte a byte.
     */
    @Test
    fun saveFailureKeepsDocumentDirtyAndPreviousFilesIntact() {
        val directory = Files.createTempDirectory("laserplan-bim-save-failure")
        val viewModel = BimEditorViewModel(directory)
        fun await(condition: () -> Boolean) {
            repeat(1_000) {
                shadowOf(Looper.getMainLooper()).idle()
                if (condition()) return
                Thread.sleep(10)
            }
            throw AssertionError("Sin respuesta del guardado: " + viewModel.state.saveStatus)
        }
        fun saved() = !viewModel.state.hasUnsavedChanges

        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
        await(::saved)
        viewModel.updateSelectedWall(3000.0, 200.0, 2700.0, "200", "2700")
        await(::saved)

        val main = directory.resolve("model.bim")
        val backup = directory.resolve("model.bim.bak")
        val mainBefore = Files.readAllBytes(main)
        val backupBefore = Files.readAllBytes(backup)
        assertTrue(directory.toFile().setWritable(false))
        try {
            // Precondición: con privilegios de superusuario el fallo no se produciría.
            assertFalse(Files.isWritable(directory))
            viewModel.updateSelectedWall(3000.0, 250.0, 2700.0, "250", "2700")
            await { viewModel.state.saveStatus.startsWith("Error al guardar") }

            assertTrue(viewModel.state.hasUnsavedChanges)
            assertEquals(3L, viewModel.state.document.revision)
            assertEquals(250.0, viewModel.state.document.walls().single().thicknessMm, 0.0)
            assertTrue(mainBefore.contentEquals(Files.readAllBytes(main)))
            assertTrue(backupBefore.contentEquals(Files.readAllBytes(backup)))
        } finally {
            directory.toFile().setWritable(true)
        }
    }

    private fun legacyV1(): String =
        """{"format":"laserplan-bim","integrity":"4389e13758c6f6b68c50d1eb8e797232bba2d7a3837ab9a1e48abbae35bc185d","payload":{"documentId":"doc-v1","documentation":[],"drafting":[],"levels":[{"elevationMm":0.0,"heightMm":null,"id":"level-0","name":"Nivel 0"}],"name":"Documento v1","nodes":[],"openings":[],"revision":0,"spaces":[],"walls":[]},"schemaVersion":1}"""


    @Test
    fun aParcelIsKeptWithTheProjectAndCanBeUndone() {
        val directory = Files.createTempDirectory("laserplan-bim-site")
        val viewModel = BimEditorViewModel(directory)
        val traverse = BimSiteImport.traverse("20 90\n10 0\n20 270\n10 180")
        val result = BimSiteImport.withParcel(
            viewModel.documentWithSite(BimSite(northDegrees = 30.0)), traverse.ring, traverse.message
        )
        // Calcular no guarda nada todavía.
        assertTrue(viewModel.state.document.site.isDefault)
        viewModel.setSite(result.site, result.message)
        assertEquals(200.0, viewModel.state.document.site.parcelAreaM2(), 1e-6)
        assertEquals(30.0, viewModel.state.effectiveTitleBlock.northDegrees!!, 0.0)
        viewModel.shutdown()

        val reopened = BimEditorViewModel(directory)
        assertEquals(result.site, reopened.state.document.site)
        reopened.setSite(result.site.copy(municipality = "Arona"), "Guardado.")
        reopened.undo()
        assertEquals(result.site, reopened.state.document.site)
        reopened.shutdown()
    }

    @Test
    fun deletingAColumnDropsItsPadAndTiesInOneStep() {
        val viewModel = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-pads"))
        viewModel.setTool(BimEditorTool.COLUMN)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(4000.0, 0.0))
        val columns = viewModel.state.document.elements().map { it.id }
        val foundation = com.personal.laserplan.geometry.bim.BimFoundation(
            pads = listOf(com.personal.laserplan.geometry.bim.BimPad("ZM1", listOf(columns[0]), 1400.0, 800.0, 500.0)),
            ties = listOf(com.personal.laserplan.geometry.bim.BimTieBeam("R1", columns[0], columns[1], 400.0, 400.0))
        )
        viewModel.setFoundation(foundation)
        viewModel.selectElement(columns[0])
        viewModel.deleteSelectedElement()

        val after = viewModel.state.document.levels().single().foundation!!
        assertTrue(after.pads.isEmpty())
        assertTrue(after.ties.isEmpty())
        assertEquals(1, viewModel.state.document.elements().size)
        viewModel.undo()
        assertEquals(foundation, viewModel.state.document.levels().single().foundation)
        viewModel.shutdown()
    }
}
