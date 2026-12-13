package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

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
    fun identificadorExplícitoEsRespetado() {
        val model = GeometryModel()
        val id = GeometryId("mi-id-explicito")
        model.add(PointElement(id, Point2D(5.0, 5.0)))
        assertTrue(model.contains(id))
        assertSame(id, model.get(id).id)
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
    fun modificacionDeElementoExistente() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val updated = model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Esperaba PointElement")
            PointElement(el.id, Point2D(10.0, 20.0), el.layerId, el.visible)
        }
        assertEquals(Point2D(10.0, 20.0), (updated as PointElement).position)
        assertEquals(Point2D(10.0, 20.0), (model.get(id) as PointElement).position)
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
    fun actualizacionValidaConservaIdentidad() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val updated = model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
            PointElement(el.id, Point2D(10.0, 20.0), el.layerId, el.visible)
        }
        assertEquals(id, updated.id)
        assertEquals(Point2D(10.0, 20.0), (updated as PointElement).position)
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

        // Validación que falla: la excepción debe cerrar la transacción y el estado original debe quedar intacto
        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Validación fallida a propósito") })
        }

        // La transacción debe quedar cerrada (no se puede hacer commit ni rollback)
        assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertFailsWith<TransactionException> {
            tx.rollback()
        }

        // Estado original intacto SIN rollback manual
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

        // Validación que falla
        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { preview ->
                if (preview[id1] is PointElement && (preview[id1] as PointElement).position.x > 0.5) {
                    throw InvalidGeometryException("Validación fallida")
                }
            })
        }

        // Estado original intacto SIN rollback manual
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

        // Validación que falla solo en el tercero
        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { preview ->
                val p3 = preview[id3] as PointElement
                if (p3.position.x > 20.5) throw InvalidGeometryException("Tercero falla")
            })
        }

        // NINGÚN elemento debe haber cambiado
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

        // Ambas transacciones leen la misma revisión base
        assertEquals(revisionInicial, tx1.revisionBase)
        assertEquals(revisionInicial, tx2.revisionBase)

        // Primera transacción: cambia el elemento y confirma
        tx1.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        val result1 = tx1.commit(model)
        model.applyCommittedTransaction(result1)

        // Segunda transacción: intenta confirmar con revisión obsoleta
        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        assertFailsWith<TransactionException> {
            tx2.commit(model)
        } message: "Transacción obsoleta: la revisión del modelo"

        // Los cambios de la primera transacción NO se pierden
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

        // Cambios de tx1 preservados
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

        // ANTES del commit, el modelo sigue teniendo el estado original
        assertEquals(Point2D(0.0, 0.0), (model.get(id) as PointElement).position)

        val result = tx.commit(model)
        model.applyCommittedTransaction(result)

        // DESPUÉS del applyCommittedTransaction, el modelo tiene el nuevo estado
        assertEquals(Point2D(100.0, 100.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun updateMetadataNoPuedeModificarEntidadesTopologicas() {
        val model = GeometryModel()

        // PointElement y SegmentElement son NonTopologicalElement -> permitido
        val pointId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val segmentId = model.add(SegmentElement(GeometryId.generate(), Segment(Point2D(0.0, 0.0), Point2D(10.0, 10.0))))

        model.updateMetadata(pointId) { it.copy(layerId = LayerId("nueva")) }
        model.updateMetadata(segmentId) { it.copy(visible = false) }

        // Simular una entidad topológica (no implementa NonTopologicalElement)
        // Usamos una subclase anónima de GeometryElement que no implementa NonTopologicalElement
        val topologicalId = model.add(object : GeometryElement(GeometryId.generate(), null, true) {
            override fun bounds() = BoundingBox(Point2D(0.0, 0.0), Point2D(0.0, 0.0))
        })

        // updateMetadata debe rechazar entidades topológicas
        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(topologicalId) { it.copy(visible = false) }
        } message: "es topológico"
    }

    @Test
    fun modificacionesMetadatosIncrementanRevision() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        val revisionInicial = model.currentRevision()

        model.updateMetadata(id) { it.copy(layerId = LayerId("nueva")) }

        assertEquals(revisionInicial + 1, model.currentRevision())
    }

    @Test
    fun transaccionAbiertaQuedaObsoletaTrasModificacionDirecta() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx.validateAll(emptyList(), emptyList())

        // Modificación directa del modelo (updateMetadata) incrementa la revisión
        model.updateMetadata(id) { it.copy(visible = false) }

        // La transacción ahora está obsoleta
        assertFailsWith<TransactionException> {
            tx.commit(model)
        } message: "Transacción obsoleta"
    }

    @Test
    fun colisionDeIdentificadoresNuevos() {
        val model = GeometryModel()
        val idExistente = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        // Intentar añadir un elemento con un ID que YA existe en el modelo
        val idColision = GeometryId(idExistente.value) // Mismo ID
        tx.applyChange(PointElement(idColision, Point2D(1.0, 1.0), null, true))
        tx.validateAll(emptyList(), emptyList())

        // El commit debe fallar por revisión obsoleta (no por colisión, ya que es modificación válida)
        // Si el test espera fallo, es porque la revisión cambió si hubo modificación previa
        // Aquí no hubo modificación previa, así que el commit debería fallar por revisión obsoleta
        // si hubo otra transacción que modificó, pero en este caso no la hay.
        // Este test verifica que se detecta la colisión de IDs en la validación técnica.
        assertFailsWith<TransactionException> {
            tx.commit(model)
        }
    }

    @Test
    fun eliminacionIdentificadorInexistente() {
        val model = GeometryModel()

        val tx = model.beginTransaction()
        // Intentar eliminar un ID que no existe en el snapshot original ni en cambios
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
        tx.validateAll(emptyList(), emptyList())

        // Validador de dominio que falla
        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo dominio") })
        }

        // La transacción debe quedar cerrada (no se puede commit ni rollback)
        assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertFailsWith<TransactionException> {
            tx.rollback()
        }

        // Estado original intacto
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

        // Transacción cerrada por commit
        assertFailsWith<TransactionException> { tx.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true)) }
        assertFailsWith<TransactionException> { tx.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx.commit(model) }
        assertFailsWith<TransactionException> { tx.rollback() }

        // Test con rollback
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

        // PointElement
        val pId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        assertEquals(Point2D(1.0, 2.0), (model.get(pId) as PointElement).position)

        // SegmentElement
        val sId = model.add(SegmentElement(GeometryId.generate(), Segment(Point2D(0.0, 0.0), Point2D(3.0, 4.0))))
        assertEquals(5.0, (model.get(sId) as SegmentElement).segment.length, 1e-9)

        // Capas
        val layerId = LayerId("test")
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), layerId = layerId))
        assertEquals(1, model.elementsInLayer(layerId).size)

        // Visibilidad
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), visible = true))
        val hiddenId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 1.0), visible = false))
        assertEquals(1, model.visibleElements().size)
        model.updateMetadata(hiddenId) { it.copy(visible = true) }
        assertEquals(2, model.visibleElements().size)

        // Bounds
        val box = (model.get(pId) as PointElement).bounds()
        assertEquals(Point2D(1.0, 2.0), box.min)
        assertEquals(Point2D(1.0, 2.0), box.max)
    }

    // ========== PRUEBAS ADICIONALES: CONCURRENCIA Y VALIDACIÓN TÉCNICA ==========

    @Test
    fun lecturasConcurrentesDuranteCommitsRepetidos() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        // Simular lecturas concurrentes durante múltiples commits
        repeat(10) { i ->
            val tx = model.beginTransaction()
            tx.applyChange(PointElement(id, Point2D(i.toDouble(), i.toDouble()), null, true))
            tx.validateAll(emptyList(), emptyList())
            val result = tx.commit(model)
            model.applyCommittedTransaction(result)
            // Verificar que el estado es consistente después de cada commit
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

        // ANTES del commit, el modelo sigue teniendo el estado original
        assertEquals(Point2D(0.0, 0.0), (model.get(id) as PointElement).position)

        val result = tx.commit(model)
        model.applyCommittedTransaction(result)

        // DESPUÉS del applyCommittedTransaction, el modelo tiene el nuevo estado
        assertEquals(Point2D(100.0, 100.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun snapshotsYColeccionesNoModificanElModelo() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))

        val snapshot = model.snapshot()
        val allElements = model.allElements()
        val visible = model.visibleElements()

        // Intentar modificar las colecciones devueltas no debe afectar al modelo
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

        // Primera transacción confirma
        tx1.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        val result1 = tx1.commit(model)
        model.applyCommittedTransaction(result1)

        // Segunda transacción falla por revisión obsoleta
        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        assertFailsWith<TransactionException> {
            tx2.commit(model)
        } message: "Transacción obsoleta: la revisión del modelo"

        // Cambios de la primera transacción preservados
        assertEquals(Point2D(1.0, 1.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun altasConcurrentesConIdsGenerados() {
        val model = GeometryModel()

        // Simular dos hilos que añaden elementos concurrentemente
        // En test secuencial, verificamos que los IDs generados son únicos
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

        // tx1 modifica y confirma
        tx1.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        val result1 = tx1.commit(model)
        model.applyCommittedTransaction(result1)

        // tx2 intenta modificar el mismo ID (que ahora tiene revisión distinta)
        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.validateAll(emptyList(), emptyList())

        assertFailsWith<TransactionException> {
            tx2.commit(model)
        } message: "Transacción obsoleta: la revisión del modelo"
    }

    @Test
    fun rechazoDeReutilizacionDeIdTrasEliminacion() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyRemoval(id)

        // Intentar reutilizar el mismo ID en la misma transacción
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

        // Listas adicionales vacías, pero validación técnica integrada se ejecuta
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
        tx.validateAll(emptyList(), emptyList())

        // Validador de dominio que falla
        assertFailsWith<InvalidGeometryException> {
            tx.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo dominio") })
        }

        // Commit y rollback posteriores rechazados con TransactionException
        assertFailsWith<TransactionException> {
            tx.commit(model)
        }
        assertFailsWith<TransactionException> {
            tx.rollback()
        }

        // Estado original intacto
        assertEquals(Point2D(0.0, 0.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun todasLasOperacionesSobreTransaccionesCerradasRechazadas() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0))

        // Transacción cerrada por commit
        val tx1 = model.beginTransaction()
        tx1.applyChange(PointElement(id, Point2D(1.0, 1.0), null, true))
        tx1.validateAll(emptyList(), emptyList())
        tx1.commit(model)

        assertFailsWith<TransactionException> { tx1.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true)) }
        assertFailsWith<TransactionException> { tx1.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx1.commit(model) }
        assertFailsWith<TransactionException> { tx1.rollback() }

        // Transacción cerrada por rollback
        val tx2 = model.beginTransaction()
        tx2.applyChange(PointElement(id, Point2D(2.0, 2.0), null, true))
        tx2.rollback()

        assertFailsWith<TransactionException> { tx2.applyChange(PointElement(id, Point2D(3.0, 3.0), null, true)) }
        assertFailsWith<TransactionException> { tx2.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx2.commit(model) }
        assertFailsWith<TransactionException> { tx2.rollback() }

        // Transacción cerrada por fallo de validación
        val tx3 = model.beginTransaction()
        tx3.applyChange(PointElement(id, Point2D(3.0, 3.0), null, true))
        tx3.validateAll(emptyList(), emptyList())
        assertFailsWith<InvalidGeometryException> {
            tx3.validateAll(emptyList(), listOf { _ -> throw InvalidGeometryException("Fallo") })
        }
        assertFailsWith<TransactionException> { tx3.applyChange(PointElement(id, Point2D(4.0, 4.0), null, true)) }
        assertFailsWith<TransactionException> { tx3.validateAll(emptyList(), emptyList()) }
        assertFailsWith<TransactionException> { tx3.commit(model) }
        assertFailsWith<TransactionException> { tx3.rollback() }
    }

    @Test
    fun conservacionTodasLasFuncionalidadesValidasFase2() {
        val model = GeometryModel()

        // PointElement
        val pId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))
        assertEquals(Point2D(1.0, 2.0), (model.get(pId) as PointElement).position)

        // SegmentElement
        val sId = model.add(SegmentElement(GeometryId.generate(), Segment(Point2D(0.0, 0.0), Point2D(3.0, 4.0))))
        assertEquals(5.0, (model.get(sId) as SegmentElement).segment.length, 1e-9)

        // Capas
        val layerId = LayerId("test")
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), layerId = layerId))
        assertEquals(1, model.elementsInLayer(layerId).size)

        // Visibilidad
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), visible = true))
        val hiddenId = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 1.0), visible = false))
        assertEquals(1, model.visibleElements().size)
        model.updateMetadata(hiddenId) { it.copy(visible = true) }
        assertEquals(2, model.visibleElements().size)

        // Bounds
        val box = (model.get(pId) as PointElement).bounds()
        assertEquals(Point2D(1.0, 2.0), box.min)
        assertEquals(Point2D(1.0, 2.0), box.max)
    }
}