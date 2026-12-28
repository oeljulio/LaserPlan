package com.personal.laserplan.geometry.bim

import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** Tiempos JVM de la planta en una casa de tres plantas; no son tiempos de Android. */
class BimPlanPerformanceTest {
    private fun house(): BimDocument {
        val walls = (0..4).flatMap { i ->
            (0..4).flatMap { j ->
                listOfNotNull(
                    if (i < 4) TestWall(i * 3_000.0, j * 3_000.0, (i + 1) * 3_000.0, j * 3_000.0, 200.0) else null,
                    if (j < 4) TestWall(i * 3_000.0, j * 3_000.0, i * 3_000.0, (j + 1) * 3_000.0, 200.0) else null
                )
            }
        }
        var document = testDocument(walls, (0 until 20).map { TestOpening(it * 2, 800.0, 1_000.0, 900.0, 1_000.0) })
        val ground = document.levels().single().id
        repeat(2) {
            val command = BimBuildingCommands.addLevel(document, ground, 250.0).second
            document = BimCommandProcessor.execute(document, command).document
        }
        return document
    }

    /** Muestreo temporal para localizar el cuello de botella. */
    private fun profile(name: String, millis: Long, work: (Int) -> Unit) {
        val target = Thread.currentThread()
        val counts = HashMap<String, Int>()
        var samples = 0
        val running = java.util.concurrent.atomic.AtomicBoolean(true)
        val sampler = Thread {
            while (running.get()) {
                Thread.sleep(2)
                val own = target.stackTrace.filter { it.className.startsWith("com.personal") && !it.className.contains("Test") }
                if (own.isEmpty()) continue
                samples++
                own.map { it.className.substringAfterLast('.') + "." + it.methodName + ":" + it.lineNumber }
                    .distinct().forEach { counts[it] = (counts[it] ?: 0) + 1 }
            }
        }
        sampler.start()
        val end = System.currentTimeMillis() + millis
        var runs = 0
        while (System.currentTimeMillis() < end) work(runs++)
        running.set(false)
        sampler.join()
        println("PERFIL $name vueltas=$runs media=${millis / runs}ms muestras=$samples")
        counts.entries.sortedByDescending { it.value }.take(30).forEach { println("PERFIL $name ${it.value * 100 / samples}% ${it.key}") }
    }

    @Test
    fun whereTheTimeGoes() {
        val first = house()
        val level = first.levels().first().id
        val second = BimCommandProcessor.execute(
            first, BimCommand.PutLevel(first.level(level)!!.copy(name = "Baja"))
        ).document
        profile("escena", 8_000) { BimSceneBuilder.build(if (it % 2 == 0) first else second) }
        val scene = BimSceneBuilder.build(first)
        profile("planta", 6_000) { BimPlanViewBuilder.of(first, level, 1_000.0 + (it % 2000) * 0.5, scene) }
    }

    @Test
    fun planIsBuiltReusingTheSceneAndTheWallJoints() {
        val document = house()
        val level = document.levels().first().id
        lateinit var scene: BimScene
        val joints = measureTimeMillis {
            document.levels().forEach { Bim3WallKernel.planProfiles(document, it.id) }
        }
        val cold = measureTimeMillis { scene = BimSceneBuilder.build(document) }
        lateinit var view: BimPlanView
        val plan = measureTimeMillis { view = BimPlanViewBuilder.of(document, level, 1_200.0, scene) }
        val cut = measureTimeMillis { BimPlanViewBuilder.of(document, level, 500.0) }
        val moved = BimCommandProcessor.execute(
            document, BimCommand.PutLevel(document.level(level)!!.copy(name = "Baja"))
        ).document
        val again = measureTimeMillis { BimSceneBuilder.build(moved) }
        val edited = BimCommandProcessor.execute(
            document, BimCommand.PutWall(document.walls().first { it.levelId == level }.let { it.copy(heightMm = it.heightMm - 100.0) })
        ).document
        val afterEdit = measureTimeMillis { BimPlanViewBuilder.of(edited, level, 1_200.0) }
        println("PLANTA trasEditar=${afterEdit}ms")
        println("PLANTA muros=${document.walls().size} encuentros=${joints}ms escena=${cold}ms planta=${plan}ms otroCorte=${cut}ms otraRevision=${again}ms")
        assertSame(BimSceneBuilder.build(moved), BimSceneBuilder.build(moved))
        assertEquals(view.walls.size, BimPlanViewBuilder.of(moved, level, 1_200.0).walls.size)
    }
}
