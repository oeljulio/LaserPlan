package com.personal.laserplan.geometry

import kotlin.math.atan2

/**
 * Arista dirigida de una cara plana de la red de paredes.
 */
internal data class PlanarFaceEdge(
    val wallId: GeometryId,
    val fromVertexId: GeometryId,
    val toVertexId: GeometryId
)

/**
 * Bucle de una cara conexa de la red de paredes.
 *
 * Los vértices se orientan dejando la cara a la izquierda; las caras
 * acotadas tienen área firmada positiva y las exteriores negativa. El
 * recorrido es determinista para poder rechazar estados ambiguos sin
 * depender del orden del mapa de elementos.
 */
internal data class PlanarFaceLoop(
    val edges: List<PlanarFaceEdge>,
    val pointVertices: List<GeometryId>,
    val signedAreaMm2: Double
) {
    val wallIds: List<GeometryId> get() = edges.map { it.wallId }
}

/**
 * Recorrido de caras de la red plana de paredes mediante media-arista.
 *
 * Solo usa `WallElement` y `VertexElement` del plano. No modifica el modelo.
 */
internal object PlanarFaceTraversal {

    private val eps = GeometryTolerances.GEOMETRIC_EPSILON

    private fun edgeKey(wallId: GeometryId, from: GeometryId, to: GeometryId): String =
        "${wallId.value}|${from.value}|${to.value}"

    fun faces(elements: Map<GeometryId, GeometryElement>): List<PlanarFaceLoop> {
        val vertices = elements.values.filterIsInstance<VertexElement>()
            .associateBy { it.id }
        val walls = elements.values.filterIsInstance<WallElement>()
            .sortedBy { it.id.value }
        if (walls.isEmpty()) return emptyList()

        val directed = ArrayList<PlanarFaceEdge>()
        val byWall = HashMap<GeometryId, MutableList<PlanarFaceEdge>>()
        for (wall in walls) {
            if (!vertices.containsKey(wall.startVertexId) ||
                !vertices.containsKey(wall.endVertexId)
            ) {
                continue
            }
            val forward = PlanarFaceEdge(wall.id, wall.startVertexId, wall.endVertexId)
            val reverse = PlanarFaceEdge(wall.id, wall.endVertexId, wall.startVertexId)
            directed.add(forward)
            directed.add(reverse)
            byWall.getOrPut(wall.id) { ArrayList() }.add(forward)
            byWall.getOrPut(wall.id) { ArrayList() }.add(reverse)
        }
        if (directed.isEmpty()) return emptyList()

        val outgoing = LinkedHashMap<GeometryId, MutableList<PlanarFaceEdge>>()
        for (edge in directed) {
            outgoing.getOrPut(edge.fromVertexId) { ArrayList() }.add(edge)
        }
        for ((vertexId, edges) in outgoing) {
            val origin = vertices.getValue(vertexId).position
            edges.sortWith(
                compareBy<PlanarFaceEdge>(
                    {
                        val target = vertices.getValue(it.toVertexId).position
                        val angle = atan2(target.y - origin.y, target.x - origin.x)
                        if (angle < 0.0) angle + 2.0 * Math.PI else angle
                    },
                    { it.wallId.value }
                )
            )
        }

        val next = HashMap<String, PlanarFaceEdge>()
        for (edge in directed) {
            val at = vertices.getValue(edge.toVertexId).position
            val candidates = outgoing[edge.toVertexId].orEmpty()
            val reverseIndex = candidates.indexOfFirst {
                it.wallId == edge.wallId && it.toVertexId == edge.fromVertexId
            }
            if (reverseIndex < 0 || candidates.isEmpty()) continue
            val nextIndex = if (reverseIndex == 0) candidates.lastIndex else reverseIndex - 1
            val chosen = candidates[nextIndex]
            // Verificación geométrica defensiva: el sentido del ángulo se
            // apoya en el orden CCW de las aristas salientes.
            if (at.x.isNaN() || at.y.isNaN()) continue
            next[edgeKey(edge.wallId, edge.fromVertexId, edge.toVertexId)] = chosen
        }

        val visited = HashSet<String>()
        val loops = ArrayList<PlanarFaceLoop>()
        for (start in directed) {
            val startKey = edgeKey(start.wallId, start.fromVertexId, start.toVertexId)
            if (startKey in visited) continue
            val edges = ArrayList<PlanarFaceEdge>()
            val vertexIds = ArrayList<GeometryId>()
            var current = start
            var closed = false
            while (true) {
                val key = edgeKey(current.wallId, current.fromVertexId, current.toVertexId)
                if (key in visited) {
                    closed = key == startKey
                    break
                }
                visited.add(key)
                edges.add(current)
                vertexIds.add(current.fromVertexId)
                val nextEdge = next[key] ?: break
                current = nextEdge
                if (current == start) {
                    closed = true
                    break
                }
                if (edges.size > directed.size + 1) break
            }
            if (!closed || edges.isEmpty()) continue
            val points = vertexIds.mapNotNull { vertices[it]?.position }
            if (points.size != vertexIds.size) continue
            var sum = 0.0
            for (i in points.indices) {
                val j = (i + 1) % points.size
                sum += points[i].x * points[j].y - points[j].x * points[i].y
            }
            val area = sum / 2.0
            if (kotlin.math.abs(area) <= eps) {
                // Caras degeneradas (puentes/árboles) no son regiones útiles.
                continue
            }
            loops.add(PlanarFaceLoop(edges, vertexIds, area))
        }
        return loops.sortedWith(
            compareBy<PlanarFaceLoop>(
                { it.pointVertices.joinToString(",") { id -> id.value } },
                { it.wallIds.joinToString(",") { id -> id.value } }
            )
        )
    }
}
