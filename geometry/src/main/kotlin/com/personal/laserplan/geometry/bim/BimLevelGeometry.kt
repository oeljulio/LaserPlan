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
        private val cache = object : LinkedHashMap<List<Any?>, BimLevelGeometry>(CAPACITY, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Any?>, BimLevelGeometry>?) =
                size > CAPACITY
        }

        @Synchronized
        fun of(document: BimDocument, levelId: BimLevelId): BimLevelGeometry {
            val walls = document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }
            val types = walls.mapNotNull { wall -> wall.typeId?.let(document::wallType) }.distinct()
            val key = listOf(
                document.level(levelId), walls,
                walls.map { document.node(it.startNodeId) to document.node(it.endNodeId) },
                types, types.flatMap { type -> type.layers.map { document.material(it.materialId) } }
            )
            return cache[key] ?: compute(document, levelId).also { cache[key] = it }
        }

        private fun compute(document: BimDocument, levelId: BimLevelId): BimLevelGeometry {
            val profiles = Bim3WallKernel.planProfiles(document, levelId)
            val outlines = profiles.map { BimWallOutline(it.wallId, it.planarGroup!!.outline(it.wallId)) }
            val layered = profiles.any { profile ->
                document.wall(profile.wallId)?.typeId?.let(document::wallType)?.layers?.isNotEmpty() == true
            }
            val regions = lazy { BimPlanProjector.wallRegions(profiles) }
            // Si el reparto en capas falla, los muros se muestran macizos.
            val layers = if (!layered) emptyList() else runCatching {
                BimLayerGeometry.bands(document, regions.value)
            }.getOrDefault(emptyList())
            return BimLevelGeometry(outlines, layers, regions)
        }
    }
}

/** Contorno de un muro con sus uniones ya recortadas. */
internal data class BimWallOutline(val wallId: BimWallId, val ring: List<BimPoint2>)
