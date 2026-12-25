package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.locationtech.jts.JTSVersion
import java.io.File

/** Ejecuta cada caso de [Bim3AcceptanceCases] como una prueba con su ID. */
@RunWith(Parameterized::class)
class Bim3AcceptanceCorpusTest(private val caseId: String) {

    @Test
    fun acceptanceCase() = Bim3AcceptanceCases.all.single { it.id == caseId }.verify()

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun ids(): List<Array<Any>> = Bim3AcceptanceCases.all.map { arrayOf<Any>(it.id) }
    }
}

/**
 * Impide que la matriz declare una fila aprobada sin un caso ejecutable, o que
 * el corpus se ejecute con una configuración distinta de la registrada.
 */
class Bim3AcceptanceTraceabilityTest {
    private val root = File("..")
    private val matrix = File(root, "docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md").readText()
    private val inventory = matrix.substringBefore("\n## 13. ")
    private val status = Regex("""(?m)^\| ([A-Z]+-\d{3}) \| ([A-ZÁ ]+?) \|""")
        .findAll(matrix.substringAfter("\n## 13. "))
        .map { it.groupValues[1] to it.groupValues[2] }.toList()

    @Test
    fun `cada fila inventariada tiene un unico estado conocido`() {
        val declared = Regex("""(?m)^\| ([A-Z]+-\d{3}) \|""").findAll(inventory)
            .map { it.groupValues[1] }.toSet()

        assertEquals(status.size, status.map { it.first }.toSet().size)
        assertEquals(declared, status.map { it.first }.toSet())
        assertTrue(status.all { it.second in setOf("APROBADA", "NO IMPLEMENTADA", "NO APLICA") })
    }

    @Test
    fun `las filas aprobadas son exactamente las que tienen caso ejecutable`() {
        val cases = Bim3AcceptanceCases.all
        assertEquals(cases.size, cases.map { it.id }.toSet().size)
        assertTrue(cases.all { it.oracle.isNotBlank() })

        assertEquals(
            status.filter { it.second == "APROBADA" }.map { it.first }.toSortedSet(),
            (cases.flatMap { it.rows } + Bim3AcceptanceCases.external.keys).toSortedSet()
        )
        for ((file, function) in Bim3AcceptanceCases.external.values) {
            assertTrue(file, "fun $function(" in File(root, file).readText())
        }
    }

    /** La fila de sección §9 no tiene ID; se ata a su caso metamórfico. */
    @Test
    fun `la fila de metamorfismos aprobada tiene sus casos`() {
        val row = matrix.lines().single { it.startsWith("| §9 metamorfismos |") }
        assertTrue("APROBADA" in row)
        val ids = Bim3AcceptanceCases.all.map { it.id }.toSet()
        for (id in listOf("MET-009/escala-y-elevacion", "W-006/permutacion", "W-002/inversion")) {
            assertTrue(id, id in ids && "`$id`" in row)
        }
    }

    @Test
    fun `T-002 sigue sin implementar aunque tenga evidencia parcial`() {
        assertEquals("NO IMPLEMENTADA", status.toMap().getValue("T-002"))
        val partial = Bim3AcceptanceCases.all.filter { it.id.startsWith("T-002/") }
        assertEquals(2, partial.size)
        assertTrue(partial.all { it.rows.isEmpty() })
        val row = matrix.substringAfter("\n## 13. ").lines().single { it.startsWith("| T-002 |") }
        assertTrue(partial.all { "`${it.id}`" in row })
    }

    @Test
    fun `el recuento publicado coincide con la tabla`() {
        val count = status.groupingBy { it.second }.eachCount()
        val expected = listOf("APROBADA", "NO IMPLEMENTADA", "NO APLICA")
            .joinToString { "$it: ${count[it] ?: 0}" }
        assertTrue(expected, "Recuento de filas: $expected (${status.size} filas con ID" in matrix)
    }

    @Test
    fun `la configuracion registrada coincide con la ejecutada`() {
        assertEquals(1, Bim3AcceptanceCases.VERSION)
        assertEquals(Bim3AcceptanceCases.ALGORITHM_VERSION, Bim3WallKernel.ALGORITHM_VERSION)
        assertEquals(Bim3AcceptanceCases.JTS_VERSION, JTSVersion.CURRENT_VERSION.toString())
    }
}
