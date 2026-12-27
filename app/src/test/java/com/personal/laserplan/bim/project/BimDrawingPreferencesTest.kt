package com.personal.laserplan.bim.project

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class BimDrawingPreferencesTest {
    @Test
    fun recuperaLaCopiaAnteriorSiElArchivoQuedaIlegible() {
        val root = Files.createTempDirectory("preferences")
        try {
            val file = root.resolve("drawing.properties")
            val preferences = BimDrawingPreferences(file)
            preferences.save(BimDrawingSettings(titleBlock = "primero"), "casa")
            preferences.save(BimDrawingSettings(titleBlock = "segundo"), "casa")
            assertEquals("segundo", preferences.load("casa").titleBlock)

            // Una secuencia \u incompleta hace que Properties rechace el archivo.
            Files.write(file, "block.casa=\\u12".toByteArray())
            assertEquals("primero", preferences.load("casa").titleBlock)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
