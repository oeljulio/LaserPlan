package com.personal.laserplan.project

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.RejectedExecutionException

/**
 * Planificador de pruebas que ejecuta ambas fases de forma inmediata y
 * síncrona. Mantiene la semántica de los tests de ciclo ya existentes, que
 * comprueban el estado justo después de cada intent.
 */
class DirectProjectTaskScheduler : ProjectTaskScheduler {
    override fun executeIo(task: () -> Unit) = task()
    override fun postMain(task: () -> Unit) = task()
    override fun close() = Unit
}

/**
 * Planificador de pruebas determinista con colas FIFO separadas para E/S y
 * hilo principal. Sirve para controlar el intercalado paso a paso; la
 * semántica real de ejecutor/cierre Android se prueba con
 * [AndroidProjectTaskScheduler] y [QueueMainPoster].
 */
class QueuedProjectTaskScheduler : ProjectTaskScheduler {
    private val ioQueue = ArrayDeque<() -> Unit>()
    private val mainQueue = ArrayDeque<() -> Unit>()

    var closed: Boolean = false
        private set

    val pendingIo: Int get() = ioQueue.size
    val pendingMain: Int get() = mainQueue.size

    override fun executeIo(task: () -> Unit) {
        if (closed) throw RejectedExecutionException("Planificador cerrado")
        ioQueue.addLast(task)
    }

    override fun postMain(task: () -> Unit) {
        // Como el Handler principal de Android, sigue aceptando callbacks ya
        // producidos aunque el ejecutor de E/S haya iniciado su cierre.
        mainQueue.addLast(task)
    }

    override fun close() {
        // Cierre ordenado: las tareas ya encoladas siguen siendo ejecutables.
        closed = true
    }

    fun runNextIo(): Boolean {
        val task = ioQueue.removeFirstOrNull() ?: return false
        task()
        return true
    }

    fun runNextMain(): Boolean {
        val task = mainQueue.removeFirstOrNull() ?: return false
        task()
        return true
    }

    fun runAllIo() {
        while (ioQueue.isNotEmpty()) runNextIo()
    }

    fun runAllMain() {
        while (mainQueue.isNotEmpty()) runNextMain()
    }

    fun drain() {
        var iterations = 0
        while ((ioQueue.isNotEmpty() || mainQueue.isNotEmpty()) && iterations < 10_000) {
            iterations++
            while (ioQueue.isNotEmpty()) runNextIo()
            while (mainQueue.isNotEmpty()) runNextMain()
        }
        check(iterations < 10_000) { "Demasiadas iteraciones al vaciar el planificador" }
    }
}

/**
 * Publicador principal de pruebas para [AndroidProjectTaskScheduler]. Permite
 * ejecutar el planificador real (ejecutor de un hilo + shutdown ordenado) sin
 * depender del looper de Android.
 */
class QueueMainPoster : ProjectMainPoster {
    private val queue = ConcurrentLinkedQueue<() -> Unit>()

    override fun post(task: () -> Unit) {
        queue.add(task)
    }

    fun drain() {
        while (true) {
            val task = queue.poll() ?: return
            task()
        }
    }
}
