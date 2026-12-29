package com.personal.laserplan.bim.project

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Varios proyectos sin mover el plano que ya existía. */
class BimProjectStoreTest {
    @Test
    fun creaRenombraYRecuerdaElProyectoAbierto() {
        val root = Files.createTempDirectory("projects")
        try {
            val store = BimProjectStore(root)
            assertEquals(BimProjectStore.MAIN_ID, store.current().id)
            assertEquals(root.resolve("bim"), store.current().directory)

            val house = store.create("  Casa  ")
            store.select(house.id)
            assertEquals("Casa", BimProjectStore(root).current().name)

            store.rename(BimProjectStore.MAIN_ID, "Taller")
            assertEquals(listOf("Taller", "Casa"), store.list().map { it.name })
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun exportaImportaBorraYRecupera() {
        val root = Files.createTempDirectory("projects")
        try {
            val store = BimProjectStore(root)
            val copy = java.io.ByteArrayOutputStream()
            val document = com.personal.laserplan.geometry.bim.BimDocument.empty()
            val preferences = java.util.Properties().apply { setProperty("block." + document.id.value, "cajetín") }
            store.export("Casa", document, preferences, copy)

            val (project, loaded, settings) = store.import(copy.toByteArray().inputStream())
            assertEquals("cajetín", settings.getProperty("block." + loaded.id.value))
            assertEquals("Casa", project.name)
            assertNotEquals(document.id, loaded.id)

            store.delete(project.id)
            assertEquals(1, store.list().size)
            assertEquals(listOf("Casa"), store.deleted().map { it.name })
            store.restore(project.id)
            assertEquals(2, store.list().size)

            val invalid = runCatching { store.import("no es un zip".byteInputStream()) }
            assertEquals(true, invalid.isFailure)
            assertEquals(2, store.list().size)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun laCopiaLlevaLasLaminas() {
        val root = Files.createTempDirectory("projects")
        try {
            val store = BimProjectStore(root)
            val sheets = com.personal.laserplan.geometry.bim.BimSheetSet().withNewSheet("a")
            val directory = root.resolve("bim")
            BimSheetStore.save(directory, sheets)
            val copy = java.io.ByteArrayOutputStream()
            val document = com.personal.laserplan.geometry.bim.BimDocument.empty()
            store.export("Casa", document, java.util.Properties(), copy, directory)

            val (project) = store.import(copy.toByteArray().inputStream())
            assertEquals(sheets, BimSheetStore.load(project.directory).getOrThrow())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun unasLaminasIlegiblesNoImpidenRecuperarElEdificio() {
        val root = Files.createTempDirectory("projects")
        try {
            val store = BimProjectStore(root)
            val directory = Files.createDirectories(root.resolve("bim"))
            Files.write(directory.resolve("laminas.json"), "roto".toByteArray())
            val copy = java.io.ByteArrayOutputStream()
            val document = com.personal.laserplan.geometry.bim.BimDocument.empty()
            store.export("Casa", document, java.util.Properties(), copy, directory)

            val (project) = store.import(copy.toByteArray().inputStream())
            assertEquals("roto", String(Files.readAllBytes(project.directory.resolve("laminas.json"))))
            assertEquals(true, BimSheetStore.load(project.directory).isFailure)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
