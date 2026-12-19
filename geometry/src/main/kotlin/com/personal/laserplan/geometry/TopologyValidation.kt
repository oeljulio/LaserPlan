package com.personal.laserplan.geometry

/**
 * Validaciones topológicas globales del plano.
 *
 * Se ejecutan desde [FloorPlan.validatePlan] una vez comprobadas las
 * invariantes individuales de cada elemento.
 */
internal object TopologyValidation {

    private val EPS = GeometryTolerances.GEOMETRIC_EPSILON
    private val IDENTITY_TOL = GeometryTolerances.VERTEX_IDENTITY_MM

    fun validate(elements: Map<GeometryId, GeometryElement>) {
        val levelIds = elements.values.map { it.levelId }.distinct().sortedBy { it.value }
        for (levelId in levelIds) {
            val levelElements = elements.values.filter { it.levelId == levelId }
            val vertices = levelElements.filterIsInstance<VertexElement>()
                .sortedBy { it.id.value }
            val walls = levelElements.filterIsInstance<WallElement>()
                .sortedBy { it.id.value }
            val rooms = levelElements.filterIsInstance<RoomElement>()
                .sortedBy { it.id.value }

            validateUniqueVertices(vertices)
            validateUniqueWalls(walls)
            validateWallOverlaps(walls)
            validateWallIntersections(walls)
            validateWallEndpointsConnected(vertices, walls)
            validateRooms(rooms)
        }
    }

    private fun validateUniqueVertices(vertices: List<VertexElement>) {
        for (i in vertices.indices) {
            for (j in i + 1 until vertices.size) {
                val distance = vertices[i].position.distanceTo(vertices[j].position)
                if (distance <= IDENTITY_TOL) {
                    throw TransactionException(
                        "Vértices duplicados dentro de la tolerancia de identidad ($IDENTITY_TOL mm): " +
                            "${vertices[i].id} y ${vertices[j].id} están a $distance mm"
                    )
                }
            }
        }
    }

    private fun validateUniqueWalls(walls: List<WallElement>) {
        val seen = mutableMapOf<Pair<GeometryId, GeometryId>, GeometryId>()
        for (wall in walls) {
            val pair = vertexPair(wall.startVertexId, wall.endVertexId)
            val previous = seen.put(pair, wall.id)
            if (previous != null) {
                throw TransactionException(
                    "Paredes duplicadas entre los vértices ${pair.first} y ${pair.second}: " +
                        "$previous y ${wall.id}"
                )
            }
        }
    }

    private fun validateWallOverlaps(walls: List<WallElement>) {
        for (i in walls.indices) {
            for (j in i + 1 until walls.size) {
                val overlap = PlanGeometry.collinearOverlapLength(walls[i].axis, walls[j].axis)
                if (overlap > EPS) {
                    throw TransactionException(
                        "Paredes solapadas (${overlap} mm): ${walls[i].id} y ${walls[j].id}"
                    )
                }
            }
        }
    }

    private fun validateWallIntersections(walls: List<WallElement>) {
        for (i in walls.indices) {
            for (j in i + 1 until walls.size) {
                val a = walls[i]
                val b = walls[j]
                val point = PlanGeometry.segmentIntersection(a.axis, b.axis) ?: continue

                val aEndpointVertexId = endpointVertexAt(a, point)
                val bEndpointVertexId = endpointVertexAt(b, point)

                if (aEndpointVertexId == null || bEndpointVertexId == null) {
                    throw TransactionException(
                        "Intersección sin resolver entre paredes ${a.id} y ${b.id} en $point: " +
                            "las paredes deben estar divididas y compartir un vértice"
                    )
                }
                if (aEndpointVertexId != bEndpointVertexId) {
                    throw TransactionException(
                        "Intersección entre paredes ${a.id} y ${b.id} en $point sin vértice compartido: " +
                            "vértices $aEndpointVertexId y $bEndpointVertexId"
                    )
                }
            }
        }
    }

    private fun endpointVertexAt(wall: WallElement, point: Point2D): GeometryId? {
        return when {
            point.distanceTo(wall.axis.start) <= EPS -> wall.startVertexId
            point.distanceTo(wall.axis.end) <= EPS -> wall.endVertexId
            else -> null
        }
    }

    private fun validateWallEndpointsConnected(
        vertices: List<VertexElement>,
        walls: List<WallElement>
    ) {
        val verticesById = vertices.associateBy { it.id }
        for (wall in walls) {
            val endpoints = listOf(
                wall.startVertexId to wall.axis.start,
                wall.endVertexId to wall.axis.end
            )
            for ((vertexId, endpointPosition) in endpoints) {
                val vertex = verticesById[vertexId] ?: continue
                for (other in walls) {
                    if (other.id == wall.id) continue
                    if (other.startVertexId == vertexId || other.endVertexId == vertexId) continue
                    val distance = PlanGeometry.distancePointToSegment(
                        endpointPosition,
                        other.axis
                    )
                    if (distance <= IDENTITY_TOL) {
                        throw TransactionException(
                            "Extremo desconectado: el vértice $vertexId de la pared ${wall.id} " +
                                "está a $distance mm de la pared ${other.id} sin estar conectado"
                        )
                    }
                }
                // La posición usada coincide con la del vértice validado.
                if (vertex.position != endpointPosition) {
                    throw TransactionException(
                        "Vértice $vertexId no coincide con el extremo de la pared ${wall.id}"
                    )
                }
            }
        }
    }

    private fun validateRooms(rooms: List<RoomElement>) {
        val seenNumbers = LinkedHashMap<String, GeometryId>()
        for (room in rooms) {
            if (!PlanGeometry.isSimplePolygon(room.outline)) {
                throw TransactionException(
                    "RoomElement ${room.id}: el contorno no es un polígono simple"
                )
            }
            val normalizedNumber = RoomNaming.normalizeNumber(room.number)
            if (normalizedNumber.isBlank()) {
                throw TransactionException(
                    "RoomElement ${room.id}: el número visible no puede estar vacío"
                )
            }
            val key = normalizedNumber.lowercase(java.util.Locale.ROOT)
            val previous = seenNumbers.put(key, room.id)
            if (previous != null) {
                throw TransactionException(
                    "RoomElement ${room.id}: número '$normalizedNumber' duplicado con la habitación $previous"
                )
            }
        }
    }

    private fun vertexPair(a: GeometryId, b: GeometryId): Pair<GeometryId, GeometryId> {
        return if (a.value <= b.value) a to b else b to a
    }
}
