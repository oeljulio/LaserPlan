package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import java.util.LinkedHashMap

/**
 * Caché LRU de proyecciones inmutables, indexada por identidad/revisión/nivel
 * y versión del algoritmo. Nunca comparte una proyección entre revisiones.
 */
class BimPlanProjectionCache(private val capacity: Int = 8) {
    private data class Key(
        val documentId: String,
        val revision: Long,
        val levelId: String,
        val algorithmVersion: Int
    )

    private val entries = object : LinkedHashMap<Key, BimProjectionOutcome>(capacity + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, BimProjectionOutcome>?): Boolean =
            size > capacity
    }

    init {
        require(capacity > 0) { "La capacidad de caché debe ser positiva." }
    }

    /** Devuelve la derivación almacenada o la calcula para el snapshot exacto. */
    @Synchronized
    fun project(document: BimDocument, levelId: BimLevelId): BimProjectionOutcome {
        val key = Key(
            document.id.value,
            document.revision,
            levelId.value,
            BimPlanProjector.ALGORITHM_VERSION
        )
        return entries[key] ?: BimPlanProjector.project(document, levelId).also {
            entries[key] = it
        }
    }

    /** Elimina todas las proyecciones retenidas, sin alterar documentos ni vistas. */
    @Synchronized
    fun clear() {
        entries.clear()
    }

    /** Número de revisiones/niveles retenidos actualmente. */
    @Synchronized
    fun size(): Int = entries.size
}
