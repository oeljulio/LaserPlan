package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimPoint2
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Colocar objetos de la biblioteca y editar sus definiciones. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorObjectsTest {
    private fun editor() = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-objects"))

    private fun BimEditorViewModel.objects() = state.document.elements().filterIsInstance<BimObject>()

    private fun BimEditorViewModel.put(id: String, x: Double, y: Double) {
        setTool(BimEditorTool.OBJECT)
        chooseObject("cat:$id")
        onCanvasTap(BimPoint2(x, y))
    }

    @Test
    fun seColocaSeSeleccionaAlRepetirElToqueYSeDeshace() {
        val editor = editor()
        editor.put("mesa", 1000.0, 1000.0)
        assertEquals(listOf("cat:mesa"), editor.state.document.objectDefinitions().map { it.id })
        val table = editor.objects().single()

        editor.onCanvasTap(BimPoint2(1000.0, 1000.0))
        assertEquals(1, editor.objects().size)
        assertEquals(table.id, editor.state.selectedElementId)
        editor.undo()
        assertEquals(0, editor.objects().size)
        assertEquals(0, editor.state.document.objectDefinitions().size)
    }

    @Test
    fun elMuebleAltoSeColocaEncimaDelBajo() {
        val editor = editor()
        editor.put("mueble-bajo", 1000.0, 1000.0)
        editor.put("mueble-alto", 1000.0, 1000.0)
        assertEquals(2, editor.objects().size)
    }

    @Test
    fun editarUnoDePartidaSinUsarloCreaUnoPropio() {
        val editor = editor()
        val stock = editor.objectLibrary().first { it.id == "cat:silla" }
        editor.editObject(stock)
        editor.changeObjectDraft(stock.copy(heightMm = 1000.0))
        editor.saveObjectDraft(false)
        assertNull(editor.state.objectDraft)
        val own = editor.state.document.objectDefinitions().single()
        assertNotEquals(stock.id, own.id)
        assertEquals(1000.0, own.heightMm, 0.0)
        assertEquals(own.id, editor.state.objectId)
    }

    @Test
    fun guardarUnoUsadoCambiaLosColocadosYGuardarComoCopiaNo() {
        val editor = editor()
        editor.put("silla", 1000.0, 1000.0)
        val stored = editor.state.document.objectDefinitions().single()
        editor.editObject(stored)
        editor.changeObjectDraft(stored.copy(heightMm = 950.0))
        editor.saveObjectDraft(false)
        assertEquals(950.0, editor.objects().single().heightMm, 0.0)

        val changed = editor.state.document.objectDefinitions().single()
        editor.editObject(changed)
        editor.changeObjectDraft(changed.copy(heightMm = 700.0))
        editor.saveObjectDraft(true)
        assertEquals(950.0, editor.objects().single().heightMm, 0.0)
        assertEquals(2, editor.state.document.objectDefinitions().size)
        assertNotNull(editor.objectLibrary().firstOrNull { it.heightMm == 700.0 })
    }

    @Test
    fun desdeElTresDSePoneDondeSeApunta() {
        val editor = editor()
        editor.setTool(BimEditorTool.OBJECT)
        editor.chooseObject("cat:mesa")
        editor.aimColumnAt(BimPoint2(2000.0, 500.0), 100.0)
        assertNotNull(editor.state.previewGhost)
        editor.placeColumnAt(BimPoint2(2000.0, 500.0), 100.0)
        assertEquals(BimPoint2(2000.0, 500.0), editor.objects().single().location)
    }
}
