package com.personal.laserplan.project

import android.os.Handler
import android.os.Looper
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit

/**
 * Planificador de tareas del ciclo de proyecto.
 *
 * Contrato:
 * - [executeIo] encola trabajo de almacenamiento/codificación fuera del hilo
 *   principal y lo ejecuta de forma estrictamente secuencial en el orden de
 *   envío (un único trabajador). Así nunca hay dos lecturas/escrituras
 *   concurrentes ni un guardado antiguo puede adelantar a uno nuevo.
 * - [postMain] publica el resultado en el hilo principal, conservando el orden
 *   de envío, para que el ViewModel actualice su estado y el modelo geométrico
 *   solo en ese hilo.
 * - [close] es ordenado: no descarta tareas ya aceptadas; deja que el
 *   trabajador termine la cola y rechaza nuevos envíos.
 */
interface ProjectTaskScheduler {
    fun executeIo(task: () -> Unit)
    fun postMain(task: () -> Unit)
    fun close()
}

/**
 * Publicador de tareas en el hilo principal. Se abstrae para poder probar la
 * semántica real del planificador Android (ejecutor real, cierre ordenado) en
 * pruebas JVM sin depender del looper de Android.
 */
fun interface ProjectMainPoster {
    fun post(task: () -> Unit)
}

/**
 * Implementación Android: un ejecutor de un solo hilo para E/S y un
 * [Handler] del looper principal para publicar estado.
 *
 * El ejecutor se crea de forma diferida para no arrancar hilos si el
 * ViewModel existente se reutiliza tras una recreación de la Activity.
 */
class AndroidProjectTaskScheduler private constructor(
    private val mainPoster: ProjectMainPoster,
    executorProvider: () -> ExecutorService
) : ProjectTaskScheduler {

    /** Constructor de producción: Handler del looper principal y ejecutor real. */
    constructor() : this(
        mainPoster = AndroidMainPoster(),
        executorProvider = { createIoExecutor() }
    )

    /** Constructor para pruebas: misma semántica de ejecución/cierre. */
    constructor(mainPoster: ProjectMainPoster) : this(
        mainPoster = mainPoster,
        executorProvider = { createIoExecutor() }
    )

    private val stateLock = Any()
    private var closed: Boolean = false
    private val executorThread = java.util.concurrent.atomic.AtomicReference<Thread?>()
    private val ioExecutorDelegate = lazy(executorProvider)
    private val ioExecutor: ExecutorService by ioExecutorDelegate

    override fun executeIo(task: () -> Unit) {
        synchronized(stateLock) {
            if (closed) throw RejectedExecutionException("Planificador cerrado")
            ioExecutor.execute {
                executorThread.set(Thread.currentThread())
                try {
                    task()
                } finally {
                    executorThread.set(null)
                }
            }
        }
    }

    override fun postMain(task: () -> Unit) {
        mainPoster.post(task)
    }

    override fun close() {
        val executorToWait: ExecutorService? = synchronized(stateLock) {
            if (closed) return
            closed = true
            if (ioExecutorDelegate.isInitialized()) {
                // Cierre ordenado: las tareas ya aceptadas se ejecutan hasta terminar.
                ioExecutor.shutdown()
                ioExecutor
            } else {
                null
            }
        }
        if (executorToWait != null && Thread.currentThread() !== executorThread.get()) {
            try {
                executorToWait.awaitTermination(CLOSE_AWAIT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private class AndroidMainPoster : ProjectMainPoster {
        private val handler = Handler(Looper.getMainLooper())

        override fun post(task: () -> Unit) {
            handler.post(task)
        }
    }

    private companion object {
        const val CLOSE_AWAIT_TIMEOUT_MS: Long = 2_000L

        fun createIoExecutor(): ExecutorService =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "laserplan-project-io").apply { isDaemon = true }
            }
    }
}
