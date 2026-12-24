package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import com.personal.laserplan.geometry.persistence.JsonLexer
import com.personal.laserplan.geometry.persistence.JsonParser
import com.personal.laserplan.geometry.persistence.JsonWriter
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import com.personal.laserplan.geometry.bim.BimNumericOrigin
import com.personal.laserplan.geometry.bim.BimNumericParameterIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

/** Pruebas de sesión documental y comandos del editor BIM-2. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BimEditorViewModelTest {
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
    fun legacyV1IsReadOnlyUntilUserConfirmsMigration() {
        val directory = Files.createTempDirectory("laserplan-bim-v1-readonly")
        val source = BimDocument.empty("Documento v1")
        Files.writeString(directory.resolve("model.bim"), legacyV1(source))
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
    private fun legacyV1(source: BimDocument): String {
        val encodedV2 = BimNativeCodec.encode(source)
        val root = JsonParser(JsonLexer(encodedV2).tokenize()).parse() as MutableMap<String, Any?>
        val payloadV2 = root["payload"] as MutableMap<String, Any?>
        val payloadV1 = payloadV2.toMutableMap().apply { remove("parameterProvenance") }
        val canonicalPayload = JsonWriter().write(payloadV1)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonicalPayload.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        return JsonWriter().write(linkedMapOf(
            "format" to "laserplan-bim",
            "schemaVersion" to 1,
            "payload" to payloadV1,
            "integrity" to digest
        ))
    }

}
