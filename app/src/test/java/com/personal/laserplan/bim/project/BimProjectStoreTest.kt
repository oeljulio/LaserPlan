package com.personal.laserplan.bim.project

import java.nio.file.Files
import org.junit.Assert.assertEquals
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
}
