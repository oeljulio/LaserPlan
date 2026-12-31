package com.personal.laserplan.bim.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Reglas del teclado numérico. */
class BimKeypadTest {
    @Test
    fun theFirstDigitReplacesAndStepsAddExactly() {
        assertEquals("3", BimKeypad.press("900", "3", fresh = true))
        assertEquals("35", BimKeypad.press("3", "5", fresh = false))
        assertEquals("0.", BimKeypad.press("900", ".", fresh = true))
        assertEquals("12.", BimKeypad.press("12.", ".", fresh = false))
        assertEquals("-12", BimKeypad.press("12", BimKeypad.SIGN, fresh = true))
        assertEquals("90", BimKeypad.press("900", BimKeypad.ERASE, fresh = false))
        assertEquals("1000", BimKeypad.step("900", 100))
        assertEquals("22.5", BimKeypad.step("12,5", 10))
        assertEquals("0", BimKeypad.step("10", -10))
        assertEquals("-10", BimKeypad.step("", -10))
    }
}
