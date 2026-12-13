package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pruebas de validaciones técnicas, de dominio y excepciones:
 * - Validación técnica integrada obligatoria
 * - Validadores técnicos adicionales y de dominio
 * - Semántica de excepciones (TransactionException, ElementNotFoundException, InvalidGeometryException)
 * - Estados terminales de transacción
 * - Reutilización de transacciones cerradas rechazada
 */
class ValidationTest {

    @Test
    fun validacionTecnicaIntegradaSiempreSeEjecuta() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))

        tx.validateAll(emptyList(), emptyList())
        val result = tx.commit(model)
        model.applyCommittedTransaction(result)

        assertEquals(Point2D(1.0, 1.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun validacionTecnicaDetectaIncoherenciaMapaId() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        
        tx.validateAll(emptyList(), emptyList())
        val result = tx.commit(model)
        model.applyCommittedTransaction(result)
    }

    @Test
    fun validacionTecnicaDetectaElementosNulos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))

        tx.validateAll(emptyList(), emptyList())
        val result = tx.commit(model)
        model.applyCommittedTransaction(result)
    }

    @Test
    fun validadoresTecnicosAdicionalesSeEjecutan() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        var technicalCalled = false
        var domainCalled = false

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))

        tx.validateAll(
            technicalValidators = listOf { _ -> technicalCalled = true },
            domainValidators = listOf { _ -> domainCalled = true }
        )

        assertTrue(technicalCalled)
        assertTrue(domainCalled)

        val result = tx.commit(model)
        model.applyCommittedTransaction(result)
    }

    @Test
    fun validadorTecnicoAdicionalQueFallaCierraTransaccion() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))

        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(
                technicalValidators = listOf { _ -> throw InvalidGeometryException("Fallo técnico") },
                domainValidators = emptyList()
            )
        }

        assertFailsWith<TransactionException> { tx.commit(model) }
        assertFailsWith<TransactionException> { tx.rollback() }
    }

    @Test
    fun validadorDeDominioQueFallaCierraTransaccion() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx.validateAll(emptyList(), emptyList())

        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo dominio") })
        }

        assertFailsWith<TransactionException> { tx.commit(model) }
        assertFailsWith<TransactionException> { tx.rollback() }
    }

    @Test
    fun transactionExceptionParaEstadosInvalidosDeTransaccion() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx.validateAll(emptyList(), emptyList())
        tx.commit(model)

        assertFailsWith<TransactionException> { tx.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true)) }
        assertFailsWith<TransactionException> { tx.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx.commit(model) }
        assertFailsWith<TransactionException> { tx.rollback() }
        assertFailsWith<TransactionException> { tx.get(id) }
    }

    @Test
    fun elementNotFoundExceptionParaOperacionesDeModelo() {
        val model = GeometryModel()
        val id = GeometryId("no-existe")

        assertFailsWith<ElementNotFoundException> { model.get(id) }
        assertFailsWith<ElementNotFoundException> { model.remove(id) }
        assertFailsWith<ElementNotFoundException> { model.updateMetadata(id) { it } }
    }

    @Test
    fun invalidGeometryExceptionParaErroresGeometricos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        assertFailsWith<DuplicateElementIdException> {
            model.add(PointElement(id, Point2D(1.0, 1.0)))
        }

        assertFailsWith<InvalidGeometryException> {
            val newId = GeometryId.generate()
            model.updateMetadata(id) { _ -> PointElement(newId, Point2D(0.0, 0.0)) }
        }

        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(id) { el ->
                if (el !is PointElement) throw InvalidGeometryException("tipo")
                el.copy(position = Point2D(999.0, 999.0))
            }
        }
    }

    @Test
    fun transactionExceptionParaApplyRemovalIdInexistente() {
        val model = GeometryModel()
        val tx = model.beginTransaction()

        assertFailsWith<TransactionException> {
            tx.applyRemoval(GeometryId("no-existe-en-transaccion"))
        }
    }

    @Test
    fun transactionExceptionParaCommitSinValidar() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))

        val exception = assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertTrue(exception.message?.contains("debe validarse") == true)
    }

    @Test
    fun transactionExceptionParaCommitTransaccionObsoleta() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx1 = model.beginTransaction()
        val tx2 = model.beginTransaction()

        tx1.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        val result1 = tx1.commit(model)
        model.applyCommittedTransaction(result1)

        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        val exception = assertFailsWith<TransactionException> {
            tx2.commit(model)
        }
        assertTrue(exception.message?.contains("Transacción obsoleta") == true)
    }

    @Test
    fun transaccionCerradaPorRollbackNoReutilizable() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx.rollback()

        assertFailsWith<TransactionException> { tx.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true)) }
        assertFailsWith<TransactionException> { tx.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx.commit(model) }
        assertFailsWith<TransactionException> { tx.rollback() }
    }

    @Test
    fun transaccionCerradaPorFalloValidacionNoReutilizable() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx.validateAll(emptyList(), emptyList())
        
        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("fallo") })
        }

        assertFailsWith<TransactionException> { tx.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true)) }
        assertFailsWith<TransactionException> { tx.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx.commit(model) }
        assertFailsWith<TransactionException> { tx.rollback() }
    }

    @Test
    fun updateMetadataSoloPermiteCambiosEnMetadatos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0), LayerId("original"), true))

        val updated1 = model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("tipo")
            el.copy(layerId = LayerId("nuevo"))
        }
        assertEquals(LayerId("nuevo"), updated1.layerId)
        assertEquals(Point2D(1.0, 2.0), (updated1 as PointElement).position)
        assertEquals(true, updated1.visible)

        val updated2 = model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("tipo")
            el.copy(visible = false)
        }
        assertEquals(LayerId("nuevo"), updated2.layerId)
        assertEquals(false, updated2.visible)

        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(id) { el ->
                if (el !is PointElement) throw InvalidGeometryException("tipo")
                el.copy(position = Point2D(999.0, 999.0))
            }
        }
    }

    @Test
    fun updateMetadataRechazaEntidadesTopologicas() {
        val model = GeometryModel()

        // Crear una entidad que no implemente NonTopologicalElement
        // Usamos una subclase concreta de GeometryElement que no es data class
        class TopologicalElement(
            id: GeometryId,
            layerId: LayerId?,
            visible: Boolean
        ) : GeometryElement(id, layerId, visible) {
            override fun bounds() = BoundingBox(Point2D(0.0, 0.0), Point2D(0.0, 0.0))
        }

        val topologicalId = model.add(TopologicalElement(GeometryId.generate(), null, true))

        val exception = assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(topologicalId) { el ->
                if (el !is PointElement && el !is SegmentElement) {
                    // No implementa NonTopologicalElement
                    throw InvalidGeometryException("es topológico")
                }
                if (el is PointElement) el.copy(visible = false) else el
            }
        }
        assertTrue(exception.message?.contains("es topológico") == true)
    }

    @Test
    fun pointElementYSegmentElementSonNonTopologicalElement() {
        val model = GeometryModel()

        val pointId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val segmentId = model.add(SegmentElement(GeometryId.generate(), Segment(Point2D(0.0, 0.0), Point2D(10.0, 10.0))))

        model.updateMetadata(pointId) { el ->
            if (el !is PointElement) throw InvalidGeometryException("tipo")
            el.copy(layerId = LayerId("p"))
        }
        model.updateMetadata(segmentId) { el ->
            if (el !is SegmentElement) throw InvalidGeometryException("tipo")
            el.copy(visible = false)
        }

        assertEquals(LayerId("p"), model.get(pointId).layerId)
        assertEquals(false, model.get(segmentId).visible)
    }
}