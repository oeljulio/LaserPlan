package com.personal.laserplan.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DecimalInputTest {

    @Test
    fun parseAceptaComaYPuntoDecimal() {
        assertEquals(3000.5, DecimalInput.parse("3000,5") ?: Double.NaN, 1e-9)
        assertEquals(3000.5, DecimalInput.parse("3000.5") ?: Double.NaN, 1e-9)
        assertEquals(3.25, DecimalInput.parse(" 3,25 ") ?: Double.NaN, 1e-9)
        assertEquals(-45.5, DecimalInput.parse("-45,5") ?: Double.NaN, 1e-9)
        assertEquals(3000.0, DecimalInput.parse("3000") ?: Double.NaN, 1e-9)
    }

    @Test
    fun parseRechazaVaciosTextoNoNumericoYNoFinitos() {
        assertNull(DecimalInput.parse(""))
        assertNull(DecimalInput.parse("   "))
        assertNull(DecimalInput.parse("abc"))
        assertNull(DecimalInput.parse("1,2,3"))
        assertNull(DecimalInput.parse("NaN"))
        assertNull(DecimalInput.parse("Infinity"))
        assertNull(DecimalInput.parse("-Infinity"))
    }
}
