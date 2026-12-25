package com.personal.laserplan.geometry.bim

import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Escenarios de escala reproducibles. Imprimen los tiempos JVM del equipo que
 * los ejecuta (no son FPS ni una medición en Android); el presupuesto solo
 * detecta regresiones de orden de magnitud.
 */
class Bim3ScaleTest {
    private fun grid(side: Int): List<TestWall> = (0..side).flatMap { i ->
        (0..side).flatMap { j ->
            listOfNotNull(
                if (i < side) TestWall(i * 3_000.0, j * 3_000.0, (i + 1) * 3_000.0, j * 3_000.0, 150.0) else null,
                if (j < side) TestWall(i * 3_000.0, j * 3_000.0, i * 3_000.0, (j + 1) * 3_000.0, 150.0) else null
            )
        }
    }

    private fun measure(name: String, walls: List<TestWall>, openings: List<TestOpening> = emptyList()) {
        val document = testDocument(walls, openings)
        lateinit var planar: Bim3WallKernelResult
        lateinit var solids: Bim3WallSolidKernelResult
        val planarMillis = measureTimeMillis { planar = Bim3WallKernel.derive(document) }
        val solidMillis = measureTimeMillis { solids = Bim3WallSolidKernel.derive(planar) }
        println("ESCALA $name muros=${walls.size} huecos=${openings.size} planar=${planarMillis}ms solidos=${solidMillis}ms")
        assertEquals(Bim3DerivationQuality.VALID, solids.quality, solids.report())
        assert(planarMillis + solidMillis < 120_000) { "$name: ${planarMillis + solidMillis} ms" }
    }

    @Test
    fun scalingScenarios() {
        measure("rejilla-4", grid(4))
        measure("rejilla-8", grid(8))
        measure("rejilla-10", grid(10))
        measure(
            "cadena-zigzag",
            (0 until 100).map {
                TestWall(it * 1_000.0, (it % 2) * 700.0, (it + 1) * 1_000.0, ((it + 1) % 2) * 700.0, 150.0)
            }
        )
        val separate = (0 until 200).map { TestWall(0.0, it * 1_000.0, 3_000.0, it * 1_000.0, 150.0) }
        measure("aislados", separate)
        measure(
            "aislados-con-ventanas", separate,
            (0 until 50).map { TestOpening(it, 500.0, 900.0, 900.0, 1_000.0) }
        )
        val windows = grid(6)
        measure(
            "rejilla-con-ventanas-a-varias-cotas", windows,
            windows.indices.filter { it % 2 == 0 }
                .map { TestOpening(it, 500.0, 900.0, 300.0 + 100.0 * (it % 8), 900.0) }
        )
    }
}
