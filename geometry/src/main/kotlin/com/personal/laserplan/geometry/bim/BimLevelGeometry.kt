package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimLayerBand
import com.personal.laserplan.geometry.jts.BimLayerGeometry
import com.personal.laserplan.geometry.jts.BimRoomGeometry

/**
 * Encuentros de los muros de una planta: contornos recortados y bandas de capas.
 * Calcularlos es lo más caro de la escena y solo dependen de los muros, así que
 * se reutilizan mientras no cambie nada de lo que los forma.
 */
internal class BimLevelGeometry(
    val profiles: List<BimWallOutline>,
    val layers: List<BimLayerBand>,
    /** Verdadero si el reparto en capas falló y los muros salen macizos. */
    val layersFailed: Boolean,
    private val joined: Lazy<List<BimPlanRegion>>
) {
    /** Muros de la planta ya unidos; los comparten la escena 3D y la planta en pantalla. */
    val regions: List<BimPlanRegion> get() = joined.value

    /** Contornos exteriores del edificio en la planta; se calculan una sola vez. */
    val shells: List<List<BimPoint2>> by lazy {
        BimRoomGeometry.shells(profiles.map { BimPlanRegion(it.ring, emptyList(), listOf(it.wallId), 0.0) })
    }

    companion object {
        private const val CAPACITY = 16
        private val cache = object : LinkedHashMap<List<Any?>, Lazy<BimLevelGeometry>>(CAPACITY, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Any?>, Lazy<BimLevelGeometry>>?) =
                size > CAPACITY
        }

        /** Olvida lo calculado; las pruebas comparan con el cálculo desde cero. */
        internal fun clearCache() = synchronized(cache) { cache.clear() }

        /**
         * Plantas distintas se calculan a la vez; dos peticiones de la misma comparten el cálculo.
         */
        fun of(document: BimDocument, levelId: BimLevelId): BimLevelGeometry {
            val walls = document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }
            val types = walls.mapNotNull { wall -> wall.typeId?.let(document::wallType) }.distinct()
            val key = listOf(
                document.level(levelId), walls,
                walls.map { document.node(it.startNodeId) to document.node(it.endNodeId) },
                types, types.flatMap { type -> type.layers.map { document.material(it.materialId) } }
            )
            // El candado solo cubre la tabla: el cálculo se hace fuera de él.
            return synchronized(cache) { cache.getOrPut(key) { lazy { compute(document, levelId) } } }.value
        }

        private fun compute(document: BimDocument, levelId: BimLevelId): BimLevelGeometry {
            val profiles = Bim3WallKernel.planProfiles(document, levelId)
            val outlines = profiles.map { BimWallOutline(it.wallId, it.planarGroup!!.outline(it.wallId)) }
            val layered = profiles.any { profile ->
                document.wall(profile.wallId)?.typeId?.let(document::wallType)?.layers?.isNotEmpty() == true
            }
            val regions = lazy { BimPlanProjector.wallRegions(profiles) }
            // Si el reparto en capas falla, los muros se muestran macizos.
            val bands = if (!layered) null else runCatching { BimLayerGeometry.bands(document, regions.value) }
            return BimLevelGeometry(outlines, bands?.getOrNull().orEmpty(), bands?.isFailure == true, regions)
        }
    }
}

/** Contorno de un muro con sus uniones ya recortadas. */
internal data class BimWallOutline(val wallId: BimWallId, val ring: List<BimPoint2>)
