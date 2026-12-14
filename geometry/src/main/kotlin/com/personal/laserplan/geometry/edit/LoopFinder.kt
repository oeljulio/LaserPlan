package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.WallElement

/**
 * Utilidades puras para encontrar ciclos cerrados de paredes.
 */
object LoopFinder {

    /**
     * Encuentra un ciclo cerrado de paredes comenzando desde la primera pared.
     *
     * Usa DFS determinista desde la primera pared (orientación propia) siguiendo
     * por el vértice final. Los vecinos se ordenan por ID de pared.
     *
     * @param model El modelo geométrico.
     * @param firstWallId ID de la primera pared del ciclo.
     * @param maxWalls Límite máximo de paredes para evitar bucles infinitos.
     * @return Lista de IDs de paredes en orden del ciclo, o null si no se cierra.
     */
    fun findLoop(
        model: GeometryModel,
        firstWallId: GeometryId,
        maxWalls: Int = 64
    ): List<GeometryId>? {
        val snapshot = model.snapshot()
        val walls = snapshot.values.filterIsInstance<WallElement>().associateBy { it.id }

        val firstWall = walls[firstWallId] ?: return null
        val startVertexId = firstWall.startVertexId

        // Mapa vértice → paredes incidentes, ordenadas por id para determinismo.
        val vertexToWalls = mutableMapOf<GeometryId, MutableList<GeometryId>>()
        for ((id, wall) in walls) {
            vertexToWalls.getOrPut(wall.startVertexId) { mutableListOf() }.add(id)
            vertexToWalls.getOrPut(wall.endVertexId) { mutableListOf() }.add(id)
        }
        for (key in vertexToWalls.keys) {
            vertexToWalls.getValue(key).sortBy { it.value }
        }

        val result = mutableListOf<GeometryId>()
        val visited = mutableSetOf<GeometryId>()

        // Devuelve el otro extremo de la pared respecto al vértice dado.
        fun otherEnd(wall: WallElement, vertex: GeometryId): GeometryId? = when (vertex) {
            wall.startVertexId -> wall.endVertexId
            wall.endVertexId -> wall.startVertexId
            else -> null
        }

        fun dfs(currentWallId: GeometryId, exitVertexId: GeometryId): Boolean {
            if (result.size >= maxWalls) return false
            val currentWall = walls[currentWallId] ?: return false

            // Vecinos no visitados desde el vértice de salida.
            val neighbors = vertexToWalls[exitVertexId].orEmpty()
                .filter { it != currentWallId && !visited.contains(it) }

            for (neighborId in neighbors) {
                val neighborWall = walls[neighborId] ?: continue
                val neighborExit = otherEnd(neighborWall, exitVertexId) ?: continue

                if (neighborExit == startVertexId) {
                    // Cierra el ciclo al volver al vértice inicial.
                    if (result.size + 1 >= 3) {
                        result.add(neighborId)
                        return true
                    }
                    continue
                }

                visited.add(neighborId)
                result.add(neighborId)
                if (dfs(neighborId, neighborExit)) return true
                result.removeAt(result.size - 1)
                visited.remove(neighborId)
            }
            return false
        }

        result.add(firstWallId)
        visited.add(firstWallId)
        val firstExit = firstWall.endVertexId

        // Cierre directo con una única pared: no es una habitación (menos de 3 paredes).
        return if (dfs(firstWallId, firstExit)) result.toList() else null
    }
}
