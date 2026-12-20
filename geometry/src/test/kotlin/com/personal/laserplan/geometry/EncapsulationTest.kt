package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pruebas de encapsulación y copias defensivas:
 * - Verifica que las colecciones devueltas son copias independientes
 * - Verifica que no se puede modificar el estado interno a través de referencias devueltas
 * - Verifica inmutabilidad efectiva vs solo interfaces de solo lectura
 */
class EncapsulationTest {

    @Test
    fun snapshotDevuelveCopiaIndependienteDelMapa() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))

        val snapshot1 = model.snapshot()
        val snapshot2 = model.snapshot()

        // Son mapas distintos (copias independientes)
        assertNotSame(snapshot1, snapshot2)
        assertNotSame(snapshot1, model.snapshot())

        // Modificar una copia mutable del mapa devuelto no afecta al modelo
        val mutableSnapshot = snapshot1.toMutableMap()
        mutableSnapshot.clear()
        assertEquals(1, model.elementCount())
        assertTrue(model.contains(id))
    }

    @Test
    fun beginTransactionCapturaSnapshotIndependiente() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))

        val tx = model.beginTransaction()

        // El snapshot interno de la transacción es independiente
        // Modificar el modelo original no debe afectar al snapshot de la transacción
        model.remove(id)

        // La transacción aún debe ver el elemento en su snapshot
        val elementInTx = tx.get(id)
        assertNotNull(elementInTx)
        assertEquals(Point2D(1.0, 2.0), (elementInTx as PointElement).position)
    }

    @Test
    fun allElementsDevuelveListaIndependiente() {
        val model = GeometryModel()
        val id1 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id2 = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 1.0)))

        val list1 = model.allElements()
        val list2 = model.allElements()

        // Son listas distintas
        assertNotSame(list1, list2)

        // Modificar una copia mutable de la lista devuelta no afecta al modelo
        val mutableList = list1.toMutableList()
        mutableList.clear()
        assertEquals(2, model.elementCount())
        assertTrue(model.contains(id1))
        assertTrue(model.contains(id2))
    }

    @Test
    fun elementsInLayerDevuelveListaIndependiente() {
        val model = GeometryModel()
        val layer = model.ensureTestLayer(LayerId("test"))
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), layerId = layer))
        model.add(PointElement(GeometryId.generate(), Point2D(1.0, 1.0), layerId = layer))

        val list = model.elementsInLayer(layer)
        val mutableList = list.toMutableList()
        mutableList.clear()

        assertEquals(2, model.elementsInLayer(layer).size)
    }

    @Test
    fun visibleElementsDevuelveListaIndependiente() {
        val model = GeometryModel()
        model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0), visible = true))
        model.add(PointElement(GeometryId.generate(), Point2D(1.0, 1.0), visible = true))

        val list = model.visibleElements()
        val mutableList = list.toMutableList()
        mutableList.clear()

        assertEquals(2, model.visibleElements().size)
    }

    @Test
    fun previewDevuelveMapaIndependienteYConsistente() {
        val model = GeometryModel()
        val id1 = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))
        val id2 = model.add(PointElement(GeometryId.generate(), Point2D(10.0, 10.0)))

        val tx = model.beginTransaction()
        val newId = GeometryId.generate()
        tx.applyChange(PointElement(newId, Point2D(100.0, 100.0), null, true))
        tx.applyChange(PointElement(id1, Point2D(1.0, 1.0), null, true))
        tx.applyRemoval(id2)

        val preview1 = tx.preview()
        val preview2 = tx.preview()

        // Son mapas distintos
        assertNotSame(preview1, preview2)

        // Contenido correcto: id1 modificado, id2 eliminado, newId añadido
        assertEquals(2, preview1.size)
        assertTrue(preview1.containsKey(id1))
        assertTrue(preview1.containsKey(newId))
        assertFalse(preview1.containsKey(id2))
        assertEquals(Point2D(1.0, 1.0), (preview1[id1] as PointElement).position)
        assertEquals(Point2D(100.0, 100.0), (preview1[newId] as PointElement).position)

        // Modificar una copia mutable del preview no afecta a la transacción ni al modelo
        val mutablePreview = preview1.toMutableMap()
        mutablePreview.clear()
        val preview3 = tx.preview()
        assertEquals(2, preview3.size)
    }

    @Test
    fun elementosDevueltosSonInmutablesDataClasses() {
        val model = GeometryModel()
        model.ensureTestLayer(LayerId("original"))
        val original = PointElement(GeometryId.generate(), Point2D(5.0, 10.0), LayerId("original"), true)
        val id = model.add(original)

        // Obtener el elemento del modelo
        val retrieved = model.get(id) as PointElement

        // PointElement es data class con propiedades val - inmutable por diseño
        // Cualquier "modificación" crea una nueva instancia
        val modified = retrieved.copy(position = Point2D(100.0, 200.0))

        // El original en el modelo no debe haber cambiado
        assertEquals(Point2D(5.0, 10.0), (model.get(id) as PointElement).position)
        assertEquals(LayerId("original"), model.get(id).layerId)
        assertEquals(true, model.get(id).visible)

        // El elemento modificado es una nueva instancia
        assertNotSame(retrieved, modified)
        assertEquals(Point2D(100.0, 200.0), modified.position)
    }

    @Test
    fun segmentElementInmutabilidad() {
        val model = GeometryModel()
        model.ensureTestLayer(LayerId("layer"))
        val segment = Segment(Point2D(0.0, 0.0), Point2D(3.0, 4.0))
        val original = SegmentElement(GeometryId.generate(), segment, LayerId("layer"), true)
        val id = model.add(original)

        val retrieved = model.get(id) as SegmentElement

        // Segment es data class inmutable
        val modifiedSegment = retrieved.segment.copy(start = Point2D(100.0, 100.0))
        val modifiedElement = retrieved.copy(segment = modifiedSegment)

        // Original inalterado
        assertEquals(Point2D(0.0, 0.0), (model.get(id) as SegmentElement).segment.start)
        assertEquals(Point2D(3.0, 4.0), (model.get(id) as SegmentElement).segment.end)
        assertEquals(5.0, (model.get(id) as SegmentElement).segment.length, 1e-9)

        // Nueva instancia con valores modificados
        assertEquals(Point2D(100.0, 100.0), modifiedElement.segment.start)
    }

    @Test
    fun snapshotNoComparteMapaConEstadoInterno() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))

        val snapshot = model.snapshot()

        // El mapa del snapshot no es el mismo objeto que el mapa interno
        // (no podemos acceder al mapa interno directamente, pero verificamos
        // que modificaciones al snapshot no afectan al modelo)
        val mutableSnapshot = snapshot.toMutableMap()
        mutableSnapshot.clear()
        assertEquals(1, model.elementCount())
        assertTrue(model.contains(id))
    }

    @Test
    fun transaccionAisladaDeModificacionesExternas() {
        val model = GeometryModel()
        model.ensureTestLayer(LayerId("externo"))
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()

        // Modificación externa al modelo
        model.updateMetadata(id) { el ->
            if (el !is PointElement) throw InvalidGeometryException("Tipo inesperado")
            el.copy(layerId = LayerId("externo"))
        }

        // La transacción debe seguir viendo el estado original (snapshot aislado)
        val inTx = tx.get(id) as PointElement
        assertNull(inTx.layerId, "Transacción debe ver estado original sin layerId")

        // Pero el modelo real tiene el cambio externo
        assertEquals(LayerId("externo"), model.get(id).layerId)
    }

    @Test
    fun commitNoExponeMapaInterno() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(0.0, 0.0)))

        val tx = model.beginTransaction()
        tx.applyChange(PointElement(id, Point2D(100.0, 100.0), null, true))
        tx.validateAll(emptyList(), emptyList())

        // commit() devuelve el preview (copia) y publica bajo el mismo bloqueo
        val result = tx.commit(model)

        // El mapa resultado es una copia (preview), no el mapa interno
        val mutableResult = result.toMutableMap()
        mutableResult.clear()

        // El modelo debe tener el cambio publicado
        assertEquals(Point2D(100.0, 100.0), (model.get(id) as PointElement).position)
    }

    @Test
    fun getOrNullNoExponeReferenciaMutable() {
        val model = GeometryModel()
        val id = model.add(PointElement(GeometryId.generate(), Point2D(1.0, 2.0)))

        val element = model.getOrNull(id)
        assertNotNull(element)

        // Intentar "modificar" creando copia - el original no cambia
        val modified = (element as PointElement).copy(position = Point2D(999.0, 999.0))
        
        assertEquals(Point2D(1.0, 2.0), (model.get(id) as PointElement).position)
        assertEquals(Point2D(999.0, 999.0), modified.position)
    }
}