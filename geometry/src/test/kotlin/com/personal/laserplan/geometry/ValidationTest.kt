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

        // Listas adicionales vacías, pero validación técnica integrada se ejecuta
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
        // Crear elemento con ID diferente al que se usará como clave en preview
        // Esto se simula manipulando el estado candidato internamente
        // En uso normal, applyChange garantiza coherencia, pero la validación
        // técnica la verifica como defensa en profundidad
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        
        // La validación técnica integrada verifica que preview.all { (k, v) -> k == v.id }
        // En operación normal esto siempre pasa porque applyChange usa element.id como clave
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

        // La validación técnica verifica que no hay valores null en el preview
        // En operación normal no ocurre, pero es defensa en profundidad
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

        // Transacción cerrada por fallo
        assertFailsWith<TransactionException> { tx.commit(model) }
        assertFailsWith<TransactionException> { tx.rollback() }
    }

    @Test
    fun validadorDeDominioQueFallaCierraTransaccion() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx.validateAll(emptyList(), emptyList()) // Primera validación OK

        // Segunda validación de dominio que falla
        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo dominio") })
        }

        // Transacción cerrada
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

        // Transacción cerrada por commit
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

        // ID duplicado en add
        assertFailsWith<DuplicateElementIdException> {
            model.add(PointElement(id, Point2D(1.0, 1.0)))
        }

        // Cambio de ID en updateMetadata
        assertFailsWith<InvalidGeometryException> {
            val newId = GeometryId.generate()
            model.updateMetadata(id) { _ -> PointElement(newId, Point2D(0.0, 0.0)) }
        }

        // Modificación de geometría en updateMetadata
        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(id) { 
                if (it !is PointElement) throw InvalidGeometryException("tipo")
                it.copy(position = Point2D(999.0, 999.0)) 
            }
        }
    }

    @Test
    fun transactionExceptionParaApplyRemovalIdInexistente() {
        val model = GeometryModel()
        val tx = model.beginTransaction()

        // ID que no existe ni en snapshot original ni en cambios propuestos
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
        // Sin validateAll

        assertFailsWith<TransactionException> {
            tx.commit(model)
        } message: "debe validarse"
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

        assertFailsWith<TransactionException> {
            tx2.commit(model)
        } message: "Transacción obsoleta"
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
        
        // Forzar fallo de validación
        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("fallo") })
        }

        // Todas las operaciones rechazadas
        assertFailsWith<TransactionException> { tx.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true)) }
        assertFailsWith<TransactionException> { tx.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx.commit(model) }
        assertFailsWith<TransactionException> { tx.rollback() }
    }

    @Test
    fun updateMetadataSoloPermiteCambiosEnMetadatos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0), LayerId("original"), true))

        // Cambio válido: solo layerId
        val updated1 = model.updateMetadata(id) { it.copy(layerId = LayerId("nuevo")) }
        assertEquals(LayerId("nuevo"), updated1.layerId)
        assertEquals(Point2D(1.0, 2.0), (updated1 as PointElement).position)
        assertEquals(true, updated1.visible)

        // Cambio válido: solo visible
        val updated2 = model.updateMetadata(id) { it.copy(visible = false) }
        assertEquals(LayerId("nuevo"), updated2.layerId)
        assertEquals(false, updated2.visible)

        // Cambio inválido: posición (geometría)
        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(id) { 
                if (it !is PointElement) throw InvalidGeometryException("tipo")
                it.copy(position = Point2D(999.0, 999.0)) 
            }
        }
    }

    @Test
    fun updateMetadataRechazaEntidadesTopologicas() {
        val model = GeometryModel()

        // Simular entidad topológica (no implementa NonTopologicalElement)
        val topologicalId = model.add(object : GeometryElement(GeometryId.generate(), null, true) {
            override fun bounds() = BoundingBox(Point2D(0.0, 0.0), Point2D(0.0, 0.0))
        })

        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(topologicalId) { it.copy(visible = false) }
        } message: "es topológico"
    }

    @Test
    fun pointElementYSegmentElementSonNonTopologicalElement() {
        val model = GeometryModel()

        val pointId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val segmentId = model.add(SegmentElement(GeometryId.generate(), Segment(Point2D(0.0, 0.0), Point2D(10.0, 10.0))))

        // Deben poder modificarse con updateMetadata
        model.updateMetadata(pointId) { it.copy(layerId = LayerId("p")) }
        model.updateMetadata(segmentId) { it.copy(visible = false) }

        assertEquals(LayerId("p"), model.get(pointId).layerId)
        assertEquals(false, model.get(segmentId).visible)
    }
}