package com.personal.laserplan.editor

import com.personal.laserplan.editor.presentation.EditorErrorMessages
import com.personal.laserplan.geometry.InvalidGeometryException
import com.personal.laserplan.geometry.TransactionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorErrorMessagesTest {

    @Test
    fun mensajesDeParedCortaYSolapeSonLegiblesYConservanDetalle() {
        val short = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "La longitud de la pared debe ser mayor que la tolerancia de vértices: 0.5 mm"
            )
        )
        assertEquals(EditorErrorMessages.WALL_TOO_SHORT, short.message)
        assertNotNull(short.detail)
        assertTrue(short.detail!!.contains("tolerancia de vértices"))

        val overlap = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "La pared se solapa 120.0 mm con la pared existente GeometryId(value=w1)"
            )
        )
        assertEquals(EditorErrorMessages.WALL_OVERLAP, overlap.message)
        assertTrue(overlap.detail!!.contains("120.0 mm"))

        val duplicate = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "Ya existe una pared entre los vértices GeometryId(value=v1) y GeometryId(value=v2): w1"
            )
        )
        assertEquals(EditorErrorMessages.WALL_DUPLICATE, duplicate.message)
        assertNotNull(duplicate.detail)
    }

    @Test
    fun mensajesDeEspesorHuecoEInterseccionSeMapeanCorrectamente() {
        val mismatch = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "La pared se solapa con la pared existente w1 de espesor distinto (100.0 mm frente a 200.0 mm)"
            )
        )
        assertEquals(EditorErrorMessages.WALL_THICKNESS_MISMATCH, mismatch.message)

        val crosses = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "No se puede dividir la pared w1: el corte atraviesa el hueco o1"
            )
        )
        assertEquals(EditorErrorMessages.WALL_CROSSES_OPENING, crosses.message)

        val intersection = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "Múltiples intersecciones distintas demasiado próximas al inicio de la pared"
            )
        )
        assertEquals(EditorErrorMessages.WALL_INTERSECTION, intersection.message)

        val openingFit = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "El hueco excede los límites de la pared: offset=500, width=900, length=1000"
            )
        )
        assertEquals(EditorErrorMessages.INVALID_OPENING_FIT, openingFit.message)
    }

    @Test
    fun mensajesF6511DeHuecosSolapadosYMarcoInvalidoSeLocalizan() {
        val overlap = EditorErrorMessages.fromThrowable(
            TransactionException(
                "Huecos solapados o contiguos en la pared w1: o1 [100.0, 400.0] y " +
                    "o2 [300.0, 600.0], separación=-100.0 mm <= 1.0E-4 mm"
            )
        )
        assertEquals(EditorErrorMessages.OVERLAPPING_OPENINGS, overlap.message)
        assertTrue(overlap.detail!!.contains("separación"))

        val frame = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "Hueco en pared w1: profundidad de marco inválida (100.0 mm); " +
                    "debe cumplir 0 < frameDepthMm < espesor/2 (100.0 mm)"
            )
        )
        assertEquals(EditorErrorMessages.INVALID_FRAME_DEPTH, frame.message)
        assertNotNull(frame.detail)

        val doorFrame = EditorErrorMessages.fromThrowable(
            InvalidGeometryException(
                "Solo las ventanas pueden tener marco (frameDepthMm=50.0 mm)"
            )
        )
        assertEquals(EditorErrorMessages.INVALID_FRAME_DEPTH, doorFrame.message)
    }

    @Test
    fun validacionesNumericasYFallbackMantienenMensajeBreveYDetalle() {
        assertEquals(
            EditorErrorMessages.INVALID_THICKNESS,
            EditorErrorMessages.fromThrowable(
                InvalidGeometryException("El espesor debe ser positivo y finito: -5.0 mm")
            ).message
        )
        assertEquals(
            EditorErrorMessages.INVALID_WIDTH,
            EditorErrorMessages.fromThrowable(
                InvalidGeometryException("El ancho debe ser positivo y finito: 0.0 mm")
            ).message
        )
        assertEquals(
            EditorErrorMessages.INVALID_RADIUS,
            EditorErrorMessages.fromThrowable(
                InvalidGeometryException("El radio debe ser positivo y finito: 0.0 mm")
            ).message
        )

        val unknown = EditorErrorMessages.fromThrowable(
            TransactionException("Detalle técnico interno muy largo"),
            fallbackMessage = EditorErrorMessages.WALL_GENERIC
        )
        assertEquals(EditorErrorMessages.WALL_GENERIC, unknown.message)
        assertEquals("Detalle técnico interno muy largo", unknown.detail)

        val noMessage = EditorErrorMessages.fromThrowable(
            RuntimeException()
        )
        assertEquals(EditorErrorMessages.GENERIC, noMessage.message)
        assertEquals("RuntimeException", noMessage.detail)
    }
}
