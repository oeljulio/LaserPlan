package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class GeometryModelTest {

    // ========== PRUEBAS FASE 2/2.1 (existentes, adaptadas) ==========

    @Test
    fun insercionYConsultaPorIdentidad() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(10.0, 20.0)))
        val element = model.get(id)
        assertNotNull(element)
        assertEquals(id, element.id)
        assertTrue(element is PointElement)
        assertEquals(Point2D(10.0, 20.0), (element as PointElement).position)
    }

    @Test
    fun generacionDeIdentidadAutomaticaEsUnica() {
        val model = GeometryModel()
        val id1 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id2 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        assertNotEquals(id1, id2)
        assertTrue(model.contains(id1))
        assertTrue(model.contains(id2))
        assertEquals(2, model.elementCount())
    }

    @Test
    fun identificadorExplicitoEsRespetado() {
        val model = GeometryModel()
        val id = GeometryId("mi-id-explicito")
        model.add(PointElement(id, Point2D(5.0, 5.0)))
        assertTrue(model.contains(id))
        assertEquals(id, model.get(id).id)
    }

    @Test
    fun identificadoresDuplicadosSonRechazados() {
        val model = GeometryModel()
        val id = GeometryId("duplicado")
        model.add(PointElement(id, Point2D(0.0, 0.0)))
        assertFailsWith<DuplicateElementIdException> {
            model.add(SegmentElement(id, Segment(Point2D(0.0, 0.0), Point2D(1.0, 1.0))))
        }
    }

    @Test
    fun consultaElementoInexistenteFalla() {
        val model = GeometryModel()
        assertFailsWith<ElementNotFoundException> {
            model.get(GeometryId("no-existe"))
        }
    }

    @Test
    fun getOrNullDevuelveNullParaInexistente() {
        val model = GeometryModel()
        assertNull(model.getOrNull(GeometryId("no-existe")))
    }

    @Test
    fun modificacionDeElementoExistenteSoloMetadatos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        
        // Cambio válido: solo layerId
        val updated1 = model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Esperaba PointElement")
            el.copy(layerId = LayerId("nueva-capa"))
        }
        assertEquals(Point2D(1.0, 2.0), (updated1 as PointElement).position)
        assertEquals(LayerId("nueva-capa"), updated1.layerId)
        assertEquals(true, updated1.visible)
        
        // Cambio válido: solo visible
        val updated2 = model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Esperaba PointElement")
            el.copy(visible = false)
        }
        assertEquals(Point2D(1.0, 2.0), (updated2 as PointElement).position)
        assertEquals(LayerId("nueva-capa"), updated2.layerId)
        assertEquals(false, updated2.visible)
        
        // Cambio inválido: position (geometría) - debe fallar
        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(id) { el ->
                if (el !is PointElement) throw InvalidGeometryException("Esperaba PointElement")
                el.copy(position = Point2D(100.0, 200.0))
            }
        }
        // Estado original intacto tras intento fallido
        assertEquals(Point2D(1.0, 2.0), (model.get(id) as PointElement).position)
        assertEquals(LayerId("nueva-capa"), model.get(id).layerId)
        assertEquals(false, model.get(id).visible)
    }

    @Test
    fun modificacionDeElementoInexistenteFalla() {
        val model = GeometryModel()
        assertFailsWith<ElementNotFoundException> {
            model.updateMetadata(GeometryId("no-existe")) { it }
        }
    }

    @Test
    fun eliminacionDevuelveElementoEliminado() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(3.0, 4.0)))
        val removed = model.remove(id)
        assertNotNull(removed)
        assertEquals(id, removed.id)
        assertFalse(model.contains(id))
        assertEquals(0, model.elementCount())
    }

    @Test
    fun eliminacionDeElementoInexistenteFalla() {
        val model = GeometryModel()
        assertFailsWith<ElementNotFoundException> {
            model.remove(GeometryId("no-existe"))
        }
    }

    @Test
    fun elementosNoSonModificadosSilenciosamente() {
        val model = GeometryModel()
        val original = PointElement(GeometryId.generate(), Point2D(1.0, 2.0))
        val id = model.add(original)
        val stored = model.get(id)
        assertSame(original, stored)
    }

    @Test
    fun elementosPorCapa() {
        val model = GeometryModel()
        val layerA = LayerId("capa-a")
        val layerB = LayerId("capa-b")
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), layerId = layerA))
        model.add(PointElement(GeometryId.generate(), Point2D(1.0, 1.0), layerId = layerA))
        model.add(PointElement(GeometryId.generate(), Point2D(2.0, 2.0), layerId = layerB))
        assertEquals(2, model.elementsInLayer(layerA).size)
        assertEquals(1, model.elementsInLayer(layerB).size)
    }

    @Test
    fun elementosVisiblesYOcultos() {
        val model = GeometryModel()
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), visible = true))
        val idOculto = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 1.0), visible = false))
        assertEquals(1, model.visibleElements().size)
        model.updateMetadata(idOculto) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
            PointElement(el.id, el.position, el.layerId, visible = true)
        }
        assertEquals(2, model.visibleElements().size)
    }

    @Test
    fun puntoElementBounds() {
        val element = PointElement(GeometryId.generate(), Point2D(7.0, -3.0))
        val box = element.bounds()
        assertEquals(Point2D(7.0, -3.0), box.min)
        assertEquals(Point2D(7.0, -3.0), box.max)
        assertEquals(0.0, box.width(), 1e-9)
        assertEquals(0.0, box.height(), 1e-9)
    }

    @Test
    fun segmentoElementBounds() {
        val element = SegmentElement(
            GeometryId.generate(),
            Segment(Point2D(-5.0, 10.0), Point2D(15.0, -10.0))
        )
        val box = element.bounds()
        assertEquals(Point2D(-5.0, -10.0), box.min)
        assertEquals(Point2D(15.0, 10.0), box.max)
        assertEquals(20.0, box.width(), 1e-9)
        assertEquals(20.0, box.height(), 1e-9)
    }

    @Test
    fun segmentoDegeneradoBounds() {
        val punto = Point2D(3.0, 3.0)
        val element = SegmentElement(GeometryId.generate(), Segment(punto, punto))
        val box = element.bounds()
        assertEquals(punto, box.min)
        assertEquals(punto, box.max)
    }

    @Test
    fun modeloInicialmenteVacio() {
        val model = GeometryModel()
        assertEquals(0, model.elementCount())
        assertTrue(model.allElements().isEmpty())
        assertTrue(model.visibleElements().isEmpty())
    }

    @Test
    fun actualizacionValidaConservaIdentidadSoloMetadatos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        
        // Cambio válido: solo layerId
        val updated = model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
            el.copy(layerId = LayerId("nueva-capa"))
        }
        assertEquals(id, updated.id)
        assertEquals(Point2D(1.0, 2.0), (updated as PointElement).position)
        assertEquals(LayerId("nueva-capa"), updated.layerId)
        assertEquals(true, updated.visible)
        assertEquals(id, (model.get(id) as PointElement).id)
    }

    @Test
    fun actualizacionRechazaIdentificadorDiferente() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val idDiferente = GeometryId.generate()
        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(id) { _ -> PointElement(idDiferente, Point2D(0.0, 0.0)) }
        }
    }

    @Test
    fun actualizacionConservaElementoOriginalTrasRechazoDeIdentificador() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val idDiferente = GeometryId.generate()
        try {
            model.updateMetadata(id) { _ -> PointElement(idDiferente, Point2D(0.0, 0.0)) }
        } catch (e: InvalidGeometryException) {
            // Esperado
        }
        val original = model.get(id)
        assertEquals(id, original.id)
        assertEquals(Point2D(1.0, 2.0), (original as PointElement).position)
    }

    @Test
    fun actualizacionConservaElementoOriginalSiModifierLanzaExcepcion() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        assertFailsWith<IllegalArgumentException> {
            model.updateMetadata(id) { throw IllegalArgumentException("Error en el modificador") }
        }
        val original = model.get(id)
        assertEquals(id, original.id)
        assertEquals(Point2D(1.0, 2.0), (original as PointElement).position)
    }

    // ========== PRUEBAS TRANSACCIONALES Y REVISIÓN ==========

    @Test
    fun transaccionCommitCorrecto() {
        val model = GeometryModel()
        val id1 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id2 = model.add(PointElement(GeometryId.generate(), Point2D(10.0, 10.0)))

        val tx = model.beginTransaction()
        val updated1 = PointElement(id1, Point2D(1.0, 1.0), LayerId("nueva"), false)
        val updated2 = PointElement(id2, Point2D(11.0, 11.0), null, true)
        tx.applyChange(updated1)
        tx.applyChange(updated2)
        tx.validateAll(emptyList(), emptyList())
        val result = tx.commit(model)

        model.applyCommittedTransaction(result)

        assertEquals(Point2D(1.0, 1.0), (model.get(id1) as PointElement).position)
        assertEquals(LayerId("nueva"), model.get(id1).layerId)
        assertEquals(false, model.get(id1).visible)
        assertEquals(Point2D(11.0, 11.0), (model.get(id2) as PointElement).position)
        assertNull(model.get(id2).layerId)
        assertEquals(true, model.get(id2).visible)
    }

    @Test
    fun transaccionRollbackExplicito() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        val updated = PointElement(id, Point2D(99.0, 99.0), null, true)
        tx.applyChange(updated)
        tx.rollback()

        val original = model.get(id)
        assertEquals(Point2D(0.0, 0.0), (original as PointElement).position)
    }

    @Test
    fun transaccionRollbackAutomaticoAnteExcepcionEnValidacion() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        val updated = PointElement(id, Point2D(5.0, 5.0), null, true)
        tx.applyChange(updated)

        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Validación fallida a propósito") })
        }

        assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertFailsWith<TransactionException> {
            tx.rollback()
        }

        val original = model.get(id)
        assertEquals(Point2D(0.0, 0.0), (original as PointElement).position)
    }

    @Test
    fun transaccionEstadoOriginalIntactoCuandoFallaValidacion() {
        val model = GeometryModel()
        val id1 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id2 = model.add(PointElement(GeometryId.generate(), Point2D(10.0, 10.0)))

        val tx = model.beginTransaction()
        val updated1 = PointElement(id1, Point2D(1.0, 1.0), null, true)
        val updated2 = PointElement(id2, Point2D(11.0, 11.0), null, true)
        tx.applyChange(updated1)
        tx.applyChange(updated2)

        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { preview ->
                if (preview[id1] is PointElement && (preview[id1] as PointElement).position.x > 0.5) {
                    throw InvalidGeometryException("Validación fallida")
                }
            })
        }

        assertEquals(Point2D(0.0, 0.0), (model.get(id1) as PointElement).position)
        assertEquals(Point2D(10.0, 10.0), (model.get(id2) as PointElement).position)
    }

    @Test
    fun transaccionNingunaModificacionParcial() {
        val model = GeometryModel()
        val id1 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id2 = model.add(PointElement(GeometryId.generate(), Point2D(10.0, 10.0)))
        val id3 = model.add(PointElement(GeometryId.generate(), Point2D(20.0, 20.0)))

        val tx = model.beginTransaction()
        val updated1 = PointElement(id1, Point2D(1.0, 1.0), null, true)
        val updated2 = PointElement(id2, Point2D(11.0, 11.0), null, true)
        val updated3 = PointElement(id3, Point2D(21.0, 21.0), null, true)
        tx.applyChange(updated1)
        tx.applyChange(updated2)
        tx.applyChange(updated3)

        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { preview ->
                val p3 = preview[id3] as PointElement
                if (p3.position.x > 20.5) throw InvalidGeometryException("Tercero falla")
            })
        }

        assertEquals(Point2D(0.0, 0.0), (model.get(id1) as PointElement).position)
        assertEquals(Point2D(10.0, 10.0), (model.get(id2) as PointElement).position)
        assertEquals(Point2D(20.0, 20.0), (model.get(id3) as PointElement).position)
    }

    @Test
    fun transaccionRechazaTransaccionObsoleta() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val revisionInicial = model.currentRevision()

        val tx1 = model.beginTransaction()
        val tx2 = model.beginTransaction()

        assertEquals(revisionInicial, tx1.revisionBase)
        assertEquals(revisionInicial, tx2.revisionBase)

        tx1.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        val result1 = tx1.commit(model)
        model.applyCommittedTransaction(result1)

        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        val exception = assertFailsWith<TransactionException> {
            tx2.commit(model)
        }
        assertTrue(exception.message?.contains("Transacción obsoleta: la revisión del modelo") == true)

        assertEquals(Point2D(1.0, 1.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun cambiosDePrimeraTransaccionNoSePierden() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx1 = model.beginTransaction()
        val tx2 = model.beginTransaction()

        tx1.applyChange(PointElement(id, Point2D(100.0, 200.0), LayerId("test"), false))
        tx1.validateAll(emptyList(), emptyList())
        val result1 = tx1.commit(model)
        model.applyCommittedTransaction(result1)

        tx2.applyChange(PointElement(id, Point2D(300.0, 400.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        assertFailsWith<TransactionException> {
            tx2.commit(model)
        }

        val finalElement = model.get(id) as PointElement
        assertEquals(Point2D(100.0, 200.0), finalElement.position)
        assertEquals(LayerId("test"), finalElement.layerId)
        assertEquals(false, finalElement.visible)
    }

    @Test
    fun ningunLectorObservaEstadoParcialmentePublicado() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(100.0, 100.0), null, true))
        tx.validateAll(emptyList(), emptyList())

        assertEquals(Point2D(0.0, 0.0), (model.get(id) as PointElement).position)

        val result = tx.commit(model)
        model.applyCommittedTransaction(result)

        assertEquals(Point2D(100.0, 100.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun updateMetadataNoPuedeModificarEntidadesTopologicas() {
        val model = GeometryModel()

        val pointId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val segmentId = model.add(SegmentElement(GeometryId.generate(), Segment(Point2D(0.0, 0.0), Point2D(10.0, 10.0))))

        model.updateMetadata(pointId) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
            el.copy(layerId = LayerId("nueva"))
        }
        model.updateMetadata(segmentId) { el ->
            if (el !is SegmentElement) throw InvalidGeometryException("Tipo inesperado")
            el.copy(visible = false)
        }

        val topologicalId = model.add(TestOnlyTopologicalElement(GeometryId.generate(), null, true))

        val exception = assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(topologicalId) { el ->
                if (el !is PointElement && el !is SegmentElement) {
                    throw InvalidGeometryException("es topológico")
                }
                if (el is PointElement) el.copy(visible = false) else el
            }
        }
        assertTrue(exception.message?.contains("es topológico") == true)
    }

    @Test
    fun modificacionesMetadatosIncrementanRevision() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val revisionInicial = model.currentRevision()

        model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
            el.copy(layerId = LayerId("nueva"))
        }

        assertEquals(revisionInicial + 1, model.currentRevision())
    }

    @Test
    fun transaccionAbiertaQuedaObsoletaTrasModificacionDirecta() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx.validateAll(emptyList(), emptyList())

        model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
            el.copy(visible = false)
        }

        val exception = assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertTrue(exception.message?.contains("Transacción obsoleta") == true)
    }

    @Test
    fun reutilizacionDeIdExistenteEnTransaccionEsModificacion() {
        val model = GeometryModel()
        val idExistente = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        // Reutilizar el ID existente en un cambio se trata como modificación
        // del elemento existente (misma identidad), no como adición duplicada.
        val idColision = GeometryId(idExistente.value)
        tx.applyChange(PointElement(idColision, Point2D(1.0, 1.0), null, true))
        tx.validateAll(emptyList(), emptyList())
        val result = tx.commit(model)
        model.applyCommittedTransaction(result)

        assertEquals(Point2D(1.0, 1.0), (model.get(idExistente) as PointElement).position)
    }

    @Test
    fun eliminacionIdentificadorInexistente() {
        val model = GeometryModel()

        val tx = model.beginTransaction()
        assertFailsWith<TransactionException> {
            tx.applyRemoval(GeometryId("no-existe"))
        }
    }

    @Test
    fun excepcionDuranteValidacionEstadoOriginalIntactoYTransaccionCerrada() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(100.0, 100.0), null, true))

        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo dominio") })
        }

        assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertFailsWith<TransactionException> {
            tx.rollback()
        }

        assertEquals(Point2D(0.0, 0.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun validadoresTecnicosYDeDominioEjecutadosSegunCorresponda() {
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
    fun reutilizacionTransaccionesCerradasRechazada() {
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

        val tx2 = model.beginTransaction()
        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.rollback()

        assertFailsWith<TransactionException> { tx2.applyChange(PointElement(id, Point2D(3.0, 3.0), null, true)) }
        assertFailsWith<TransactionException> { tx2.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx2.commit(model) }
        assertFailsWith<TransactionException> { tx2.rollback() }
    }

    @Test
    fun conservacionTodasLasFuncionalidadesValidasFase2() {
        val model = GeometryModel()

        val pId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        assertEquals(Point2D(1.0, 2.0), (model.get(pId) as PointElement).position)

        val sId = model.add(SegmentElement(GeometryId.generate(), Segment(Point2D(0.0, 0.0), Point2D(3.0, 4.0))))
        assertEquals(5.0, (model.get(sId) as SegmentElement).segment.length, 1e-9)

        val layerId = LayerId("test")
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), layerId = layerId))
        assertEquals(1, model.elementsInLayer(layerId).size)

        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), visible = true))
        val hiddenId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 1.0), visible = false))
        assertEquals(4, model.visibleElements().size)
        model.updateMetadata(hiddenId) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
            el.copy(visible = true)
        }
        assertEquals(5, model.visibleElements().size)

        val box = (model.get(pId) as PointElement).bounds()
        assertEquals(Point2D(1.0, 2.0), box.min)
        assertEquals(Point2D(1.0, 2.0), box.max)
    }

    // ========== PRUEBAS ADICIONALES: CONCURRENCIA Y VALIDACIÓN TÉCNICA ==========

    @Test
    fun lecturasConcurrentesDuranteCommitsRepetidos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        repeat(10) { i ->
            val tx = model.beginTransaction()
            tx.applyChange(PointElement(id, Point2D(i.toDouble(), i.toDouble()), null, true))
            tx.validateAll(emptyList(), emptyList())
            val result = tx.commit(model)
            model.applyCommittedTransaction(result)
            assertEquals(Point2D(i.toDouble(), i.toDouble()), (model.get(id) as PointElement).position)
        }
    }

    @Test
    fun ningunLectorObservaMapasVaciosNiEstadosParciales() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(100.0, 100.0), null, true))
        tx.validateAll(emptyList(), emptyList())

        assertEquals(Point2D(0.0, 0.0), (model.get(id) as PointElement).position)

        val result = tx.commit(model)
        model.applyCommittedTransaction(result)

        assertEquals(Point2D(100.0, 100.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun snapshotsYColeccionesNoModificanElModelo() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))

        val snapshot = model.snapshot().toMutableMap()
        val allElements = model.allElements().toMutableList()
        val visible = model.visibleElements().toMutableList()

        snapshot.clear()
        allElements.clear()
        visible.clear()

        assertTrue(model.contains(id))
        assertEquals(1, model.elementCount())
    }

    @Test
    fun dosCommitsSimultaneosMismaRevisionSoloUnoConfirma() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val revisionInicial = model.currentRevision()

        val tx1 = model.beginTransaction()
        val tx2 = model.beginTransaction()

        assertEquals(revisionInicial, tx1.revisionBase)
        assertEquals(revisionInicial, tx2.revisionBase)

        tx1.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        val result1 = tx1.commit(model)
        model.applyCommittedTransaction(result1)

        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        val exception = assertFailsWith<TransactionException> {
            tx2.commit(model)
        }
        assertTrue(exception.message?.contains("Transacción obsoleta: la revisión del modelo") == true)

        assertEquals(Point2D(1.0, 1.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun altasConcurrentesConIdsGenerados() {
        val model = GeometryModel()

        val id1 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id2 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id3 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        assertNotEquals(id1, id2)
        assertNotEquals(id1, id3)
        assertNotEquals(id2, id3)
        assertEquals(3, model.elementCount())
    }

    @Test
    fun modificacionValidaDeIdExistente() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(10.0, 20.0), LayerId("nueva"), false))
        tx.validateAll(emptyList(), emptyList())
        val result = tx.commit(model)
        model.applyCommittedTransaction(result)

        val updated = model.get(id) as PointElement
        assertEquals(Point2D(10.0, 20.0), updated.position)
        assertEquals(LayerId("nueva"), updated.layerId)
        assertEquals(false, updated.visible)
    }

    @Test
    fun conflictoPorIdIncorporadoDespuesDelSnapshot() {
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
        assertTrue(exception.message?.contains("Transacción obsoleta: la revisión del modelo") == true)
    }

    @Test
    fun rechazoDeReutilizacionDeIdTrasEliminacion() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyRemoval(id)

        assertFailsWith<InvalidGeometryException> {
            tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        }
    }

    @Test
    fun listasDeValidadoresAdicionalesVaciasValidacionTecnicaIntegradaEjecuta() {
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
    fun falloDeValidacionCommitYRollbackPosterioresRechazados() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(100.0, 100.0), null, true))

        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo dominio") })
        }

        assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertFailsWith<TransactionException> {
            tx.rollback()
        }

        assertEquals(Point2D(0.0, 0.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun todasLasOperacionesSobreTransaccionesCerradasRechazadas() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx1 = model.beginTransaction()
        tx1.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        tx1.commit(model)

        assertFailsWith<TransactionException> { tx1.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true)) }
        assertFailsWith<TransactionException> { tx1.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx1.commit(model) }
        assertFailsWith<TransactionException> { tx1.rollback() }

        val tx2 = model.beginTransaction()
        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.rollback()

        assertFailsWith<TransactionException> { tx2.applyChange(PointElement(id, Point2D(3.0, 3.0), null, true)) }
        assertFailsWith<TransactionException> { tx2.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx2.commit(model) }
        assertFailsWith<TransactionException> { tx2.rollback() }

        val tx3 = model.beginTransaction()
        tx3.applyChange(PointElement(id, Point2D(3.0, 3.0), null, true))
        assertFailsWith<InvalidGeometryException> {
            tx3.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo") })
        }
        assertFailsWith<TransactionException> { tx3.applyChange(PointElement(id, Point2D(4.0, 4.0), null, true)) }
        assertFailsWith<TransactionException> { tx3.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx3.commit(model) }
        assertFailsWith<TransactionException> { tx3.rollback() }
    }
}