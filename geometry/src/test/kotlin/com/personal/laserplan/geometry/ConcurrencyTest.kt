package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Pruebas de concurrencia real con hilos para verificar garantías de:
 * - Atomicidad de publicación (ningún lector ve estado parcial)
 * - Optimistic locking (exactamente un commit exitoso entre transacciones concurrentes)
 * - Lecturas concurrentes consistentes durante escrituras
 * - Altas concurrentes con IDs generados únicos
 * - No observación de mapas vacíos o estados inconsistentes
 */
class ConcurrencyTest {

    private val timeoutSeconds = 10L

    @Test
    fun lectoresConcurrentesDuranteCommitsRepetidos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val executor = Executors.newFixedThreadPool(4)
        val errors = AtomicReference<Throwable?>(null)
        val readerCount = AtomicInteger(0)
        val writerCount = AtomicInteger(0)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)

        // Hilo escritor: hace 20 commits secuenciales
        executor.submit {
            try {
                startLatch.await()
                repeat(20) { i ->
                    val tx = model.beginTransaction()
                    tx.applyChange(PointElement(id, Point2D(i.toDouble(), i.toDouble()), null, true))
                    tx.validateAll(emptyList(), emptyList())
                    tx.commit(model)
                    writerCount.incrementAndGet()
                    Thread.sleep(5)
                }
            } catch (e: Exception) {
                errors.compareAndSet(null, e)
            } finally {
                doneLatch.countDown()
            }
        }

        // Hilos lectores: leen continuamente mientras el escritor hace commits
        executor.submit {
            try {
                startLatch.await()
                while (writerCount.get() < 20 && errors.get() == null) {
                    val element = model.get(id) as PointElement
                    val pos = element.position
                    assertEquals(pos.x, pos.y, "Lectura inconsistente: x=${pos.x} y=${pos.y}")
                    assertTrue(pos.x >= 0.0 && pos.x <= 19.0, "Valor fuera de rango: ${pos.x}")
                    readerCount.incrementAndGet()
                    Thread.sleep(1)
                }
            } catch (e: Exception) {
                errors.compareAndSet(null, e)
            } finally {
                doneLatch.countDown()
            }
        }

        startLatch.countDown()
        assertTrue(doneLatch.await(timeoutSeconds, TimeUnit.SECONDS), "Timeout en test")
        executor.shutdown()
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS))

        if (errors.get() != null) throw errors.get()!!

        assertEquals(20, writerCount.get())
        assertTrue(readerCount.get() > 0, "No hubo lecturas concurrentes")
        assertEquals(Point2D(19.0, 19.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun dosTransaccionesMismaRevisionCommitSimultaneoSoloUnaConfirma() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val revisionInicial = model.currentRevision()
        val executor = Executors.newFixedThreadPool(2)
        val results = Array(2) { AtomicReference<Map<GeometryId, GeometryElement>?>(null) }
        val exceptions = Array(2) { AtomicReference<Throwable?>(null) }
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)
        val commitLatch = CountDownLatch(2)

        val tx1 = model.beginTransaction()
        val tx2 = model.beginTransaction()
        assertEquals(revisionInicial, tx1.revisionBase)
        assertEquals(revisionInicial, tx2.revisionBase)

        tx1.applyChange(PointElement(id, Point2D(100.0, 100.0), null, true))
        tx1.validateAll(emptyList(), emptyList())

        tx2.applyChange(PointElement(id, Point2D(200.0, 200.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        executor.submit {
            try {
                startLatch.await()
                commitLatch.countDown()
                commitLatch.await()
                tx1.commit(model)
                results[0].set(model.snapshot())
            } catch (e: Exception) {
                exceptions[0].set(e)
            } finally {
                doneLatch.countDown()
            }
        }

        executor.submit {
            try {
                startLatch.await()
                commitLatch.countDown()
                commitLatch.await()
                tx2.commit(model)
                results[1].set(model.snapshot())
            } catch (e: Exception) {
                exceptions[1].set(e)
            } finally {
                doneLatch.countDown()
            }
        }

        startLatch.countDown()
        assertTrue(doneLatch.await(timeoutSeconds, TimeUnit.SECONDS), "Timeout en test")
        executor.shutdown()
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS))

        val successCount = results.count { it.get() != null }
        val failCount = exceptions.count { it.get() != null && it.get() is TransactionException }

        assertEquals(1, successCount, "Exactamente una transacción debe confirmarse")
        assertEquals(1, failCount, "Exactamente una transacción debe fallar por revisión obsoleta")

        val finalPos = (model.get(id) as PointElement).position
        assertTrue(
            finalPos == Point2D(100.0, 100.0) || finalPos == Point2D(200.0, 200.0),
            "Estado final debe ser de una de las dos transacciones, era: $finalPos"
        )
    }

    @Test
    fun altasConcurrentesConIdsGeneradosUnicos() {
        val model = GeometryModel()
        val executor = Executors.newFixedThreadPool(4)
        val errors = AtomicReference<Throwable?>(null)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(4)
        val addedIds = java.util.concurrent.ConcurrentHashMap<GeometryId, Boolean>()

        repeat(4) { threadIdx ->
            executor.submit {
                try {
                    startLatch.await()
                    repeat(25) { i ->
                        val element = PointElement(GeometryId.generate(), Point2D((threadIdx * 25 + i).toDouble(), 0.0))
                        val id = model.add(element)
                        val alreadyExists = addedIds.putIfAbsent(id, true)
                        if (alreadyExists != null) {
                            throw AssertionError("ID duplicado generado concurrentemente: $id")
                        }
                        Thread.sleep(1)
                    }
                } catch (e: Exception) {
                    errors.compareAndSet(null, e)
                } finally {
                    doneLatch.countDown()
                }
            }
        }

        startLatch.countDown()
        assertTrue(doneLatch.await(timeoutSeconds, TimeUnit.SECONDS), "Timeout en test")
        executor.shutdown()
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS))

        if (errors.get() != null) throw errors.get()!!

        assertEquals(100, model.elementCount())
        assertEquals(100, addedIds.size)
    }

    @Test
    fun lecturasSimultaneasDeTodosLosMetodosConsistentes() {
        val model = GeometryModel()
        val executor = Executors.newFixedThreadPool(6)
        val errors = AtomicReference<Throwable?>(null)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(6)
        val readCount = AtomicInteger(0)

        repeat(50) { i -> model.ensureTestLayer(LayerId("writer-$i")) }
        val ids = mutableListOf<GeometryId>()
        repeat(10) { i ->
            ids.add(model.add(PointElement(GeometryId.generate(), Point2D(i.toDouble(), i.toDouble()))))
        }

        val methods = listOf(
            { model.allElements() },
            { model.visibleElements() },
            { model.elementsInLayer(LayerId("default")) },
            { model.get(ids[0]) },
            { model.contains(ids[0]) },
            { model.elementCount() }
        )

        repeat(6) { idx ->
            executor.submit {
                try {
                    startLatch.await()
                    repeat(100) {
                        methods[idx]()
                        readCount.incrementAndGet()
                        Thread.sleep(1)
                    }
                } catch (e: Exception) {
                    errors.compareAndSet(null, e)
                } finally {
                    doneLatch.countDown()
                }
            }
        }

        val writerThread = Thread {
            try {
                startLatch.await()
                repeat(50) { i ->
                    val id = ids[i % ids.size]
                    model.updateMetadata(id) { el ->
                        if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
                        el.copy(layerId = LayerId("writer-$i"))
                    }
                    Thread.sleep(2)
                }
            } catch (e: Exception) {
                errors.compareAndSet(null, e)
            }
        }
        writerThread.start()

        startLatch.countDown()
        assertTrue(doneLatch.await(timeoutSeconds, TimeUnit.SECONDS), "Timeout en test")
        writerThread.join(timeoutSeconds * 1000)
        executor.shutdown()
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS))

        if (errors.get() != null) throw errors.get()!!

        assertTrue(readCount.get() > 0, "No hubo lecturas concurrentes")
        assertEquals(10, model.elementCount())
    }

    @Test
    fun ningunLectorObservaEstadoVacioNiParcialDuranteCommit() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val executor = Executors.newFixedThreadPool(2)
        val errors = AtomicReference<Throwable?>(null)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)
        val emptyObserved = AtomicInteger(0)
        val partialObserved = AtomicInteger(0)

        executor.submit {
            try {
                startLatch.await()
                repeat(50) { i ->
                    val tx = model.beginTransaction()
                    tx.applyChange(PointElement(id, Point2D(i.toDouble(), i.toDouble()), null, true))
                    tx.validateAll(emptyList(), emptyList())
                    tx.commit(model)
                    Thread.sleep(2)
                }
            } catch (e: Exception) {
                errors.compareAndSet(null, e)
            } finally {
                doneLatch.countDown()
            }
        }

        executor.submit {
            try {
                startLatch.await()
                repeat(200) {
                    val count = model.elementCount()
                    if (count == 0) {
                        emptyObserved.incrementAndGet()
                    }
                    val elem = model.getOrNull(id)
                    if (elem == null) {
                        partialObserved.incrementAndGet()
                    } else {
                        val pos = (elem as PointElement).position
                        if (pos.x != pos.y) {
                            partialObserved.incrementAndGet()
                        }
                    }
                    Thread.sleep(1)
                }
            } catch (e: Exception) {
                errors.compareAndSet(null, e)
            } finally {
                doneLatch.countDown()
            }
        }

        startLatch.countDown()
        assertTrue(doneLatch.await(timeoutSeconds, TimeUnit.SECONDS), "Timeout en test")
        executor.shutdown()
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS))

        if (errors.get() != null) throw errors.get()!!

        assertEquals(0, emptyObserved.get(), "Lector observó modelo vacío (elementCount == 0)")
        assertEquals(0, partialObserved.get(), "Lector observó estado parcial/inconsistente")
    }

    @Test
    fun transaccionesConcurrentesDesdeSnapshotDiferente() {
        val model = GeometryModel()
        val id1 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id2 = model.add(PointElement(GeometryId.generate(), Point2D(10.0, 10.0)))
        val revisionBase = model.currentRevision()

        // Snapshots creados de forma determinista en el hilo principal, antes de
        // lanzar los hilos, para que ambas transacciones partan de la misma revisión.
        val tx1 = model.beginTransaction()
        val tx2 = model.beginTransaction()
        assertEquals(revisionBase, tx1.revisionBase)
        assertEquals(revisionBase, tx2.revisionBase)

        tx1.applyChange(PointElement(id1, Point2D(100.0, 100.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        tx2.applyChange(PointElement(id2, Point2D(200.0, 200.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        val executor = Executors.newFixedThreadPool(2)
        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)
        val successes = AtomicInteger(0)
        val staleRejections = AtomicInteger(0)
        val unexpected = AtomicReference<Throwable?>(null)

        listOf(tx1, tx2).forEach { tx ->
            executor.submit {
                try {
                    startLatch.await()
                    try {
                        // commit atómico: valida revisión y publica bajo el mismo bloqueo
                        tx.commit(model)
                        successes.incrementAndGet()
                    } catch (e: TransactionException) {
                        // Esperado: exactamente una transacción queda obsoleta.
                        if (e.message?.contains("obsoleta") != true) throw e
                        staleRejections.incrementAndGet()
                    }
                } catch (e: Throwable) {
                    unexpected.compareAndSet(null, e)
                } finally {
                    doneLatch.countDown()
                }
            }
        }

        startLatch.countDown()
        assertTrue(doneLatch.await(timeoutSeconds, TimeUnit.SECONDS), "Timeout en test")
        executor.shutdown()
        assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS))
        unexpected.get()?.let { throw it }

        assertEquals(1, successes.get(), "Exactamente una transacción puede confirmar desde la misma revisión")
        assertEquals(1, staleRejections.get(), "La otra transacción debe rechazarse como obsoleta")

        // La ganadora publica su cambio; la perdedora no deja rastro (atomicidad).
        val pos1 = (model.get(id1) as PointElement).position
        val pos2 = (model.get(id2) as PointElement).position
        if (pos1 == Point2D(100.0, 100.0)) {
            assertEquals(Point2D(10.0, 10.0), pos2, "La transacción perdedora no debe publicar cambios")
        } else {
            assertEquals(Point2D(0.0, 0.0), pos1, "La transacción perdedora no debe publicar cambios")
            assertEquals(Point2D(200.0, 200.0), pos2)
        }
        assertEquals(revisionBase + 1, model.currentRevision())
    }

    @Test
    fun validacionFallidaCierraTransaccionYRechazaCommitRollback() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val originalPos = (model.get(id) as PointElement).position

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(999.0, 999.0), null, true))

        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo intencional") })
        }

        assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertFailsWith<TransactionException> {
            tx.rollback()
        }

        assertEquals(originalPos, (model.get(id) as PointElement).position)
    }

    @Test
    fun reutilizacionIdTrasEliminacionEnMismaTransaccionRechazada() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyRemoval(id)

        assertFailsWith<InvalidGeometryException> {
            tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        }
    }
}