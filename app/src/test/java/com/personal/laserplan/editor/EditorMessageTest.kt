package com.personal.laserplan.editor

import com.personal.laserplan.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorMessageTest {

    @Test
    fun mensajeDeCadenaUsaRecursoSimple() {
        val message = EditorMessage(R.string.status_contour_closed)
        assertEquals(R.string.status_contour_closed, message.resId)
        assertFalse(message.isPlural)
        assertTrue(message.args.isEmpty())
    }

    @Test
    fun mensajeDePluralConservaCantidadYArgumentos() {
        val message = pluralEditorMessage(
            R.plurals.status_exterior_preview,
            3,
            3
        )
        assertTrue(message.isPlural)
        assertEquals(R.plurals.status_exterior_preview, message.pluralsResId)
        assertEquals(3, message.quantity)
        assertEquals(listOf(3), message.args)
    }

    @Test(expected = IllegalArgumentException::class)
    fun mensajeSinRecursoEsInvalido() {
        EditorMessage()
    }

    @Test(expected = IllegalArgumentException::class)
    fun mensajeConCadenaYPluralEsInvalido() {
        EditorMessage(
            resId = R.string.status_contour_closed,
            pluralsResId = R.plurals.status_exterior_preview,
            quantity = 1
        )
    }
}
