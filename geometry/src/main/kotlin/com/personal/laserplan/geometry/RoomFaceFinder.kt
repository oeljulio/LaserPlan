package com.personal.laserplan.geometry

/**
 * Cara topológica cerrada candidata a convertirse en habitación.
 *
 * Se deriva del recorrido determinista de caras de la red de paredes; no
 * almacena estado ni modifica el modelo. El número y el nombre los asigna la
 * operación de creación al confirmar.
 */
data class RoomFaceCandidate(
    val wallIds: List<GeometryId>,
    val outline: List<Point2D>,
    val areaMm2: Double,
    val perimeterMm: Double
) {
    fun areaM2(): Double = areaMm2 / 1_000_000.0
    fun perimeterM(): Double = perimeterMm / 1_000.0
    fun labelPointMm(): Point2D = RoomLabelPlacement.labelPointMm(outline)
}

/**
 * Localiza la cara topológica cerrada que contiene estrictamente un punto.
 *
 * Rechaza puntos exteriores, sobre paredes, en caras no simples (puentes,
 * huecos o islas interiores), en regiones ambiguas y en caras ya ocupadas por
 * una habitación. No usa proximidad visual: la pertenencia es topológica y
 * geométrica sobre los ejes de las paredes.
 */
internal object RoomFaceFinder {

    private val eps = GeometryTolerances.GEOMETRIC_EPSILON

    private data class EvaluatedFace(
        val face: PlanarFaceLoop,
        val points: List<Point2D>,
        val valid: Boolean
    )

    fun find(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D
    ): RoomFaceCandidate {
        if (!point.x.isFinite() || !point.y.isFinite()) {
            throw InvalidGeometryException("El punto no tiene coordenadas finitas")
        }
        val vertices = elements.values
            .filterIsInstance<VertexElement>()
            .associateBy { it.id }
        val walls = elements.values.filterIsInstance<WallElement>()
        if (walls.isEmpty()) {
            throw InvalidGeometryException("No hay regiones cerradas en el plano")
        }
        val onWall = walls.any { wall ->
            PlanGeometry.distancePointToSegment(point, wall.axis) <= eps
        }
        if (onWall) {
            throw InvalidGeometryException(
                "El punto está sobre una pared; toque el interior de una región cerrada"
            )
        }

        val faces = PlanarFaceTraversal.faces(elements)
            .filter { it.signedAreaMm2 > eps }
        if (faces.isEmpty()) {
            throw InvalidGeometryException("No hay regiones cerradas en el plano")
        }

        val evaluated = faces.map { face ->
            val points = face.pointVertices.map { vertexId ->
                vertices[vertexId]?.position
                    ?: throw InvalidGeometryException(
                        "La cara referencia un vértice inexistente: $vertexId"
                    )
            }
            val uniqueWalls = face.edges.map { it.wallId }.distinct().size == face.edges.size
            val uniqueVertices =
                face.pointVertices.distinct().size == face.pointVertices.size
            val simple = points.size >= 3 && PlanGeometry.isSimplePolygon(points)
            val boundaryIds = face.pointVertices.toSet()
            val hasInteriorForeignVertex = vertices.values.any { vertex ->
                vertex.id !in boundaryIds && strictlyInside(points, vertex.position)
            }
            EvaluatedFace(
                face = face,
                points = points,
                valid = uniqueWalls && uniqueVertices && simple && !hasInteriorForeignVertex
            )
        }

        val containingValid = evaluated.filter { candidate ->
            candidate.valid && strictlyInside(candidate.points, point)
        }
        if (containingValid.size > 1) {
            throw InvalidGeometryException(
                "La región es ambigua: el punto pertenece a más de una cara cerrada"
            )
        }
        if (containingValid.isEmpty()) {
            val containingAnyInvalid = evaluated.any { candidate ->
                !candidate.valid && PlanGeometry.polygonContains(candidate.points, point)
            }
            if (containingAnyInvalid) {
                throw InvalidGeometryException(
                    "La región no es una cara cerrada simple (contiene huecos, puentes o ambigüedad)"
                )
            }
            throw InvalidGeometryException(
                "El punto no está dentro de una región cerrada"
            )
        }

        val chosen = containingValid.single()
        val candidate = RoomFaceCandidate(
            wallIds = chosen.face.wallIds,
            outline = chosen.points,
            areaMm2 = chosen.face.signedAreaMm2,
            perimeterMm = perimeterOf(chosen.points)
        )
        val rooms = elements.values.filterIsInstance<RoomElement>()
        val candidateLabel = if (rooms.isNotEmpty()) {
            runCatching { candidate.labelPointMm() }.getOrNull()
        } else {
            null
        }
        val occupied = rooms.any { room ->
            sameWallSet(room, candidate) ||
                strictlyInside(room.outline, point) ||
                (candidateLabel != null && strictlyInside(room.outline, candidateLabel))
        }
        if (occupied) {
            throw InvalidGeometryException(
                "La región ya está ocupada por una habitación existente"
            )
        }
        return candidate
    }

    private fun sameWallSet(room: RoomElement, candidate: RoomFaceCandidate): Boolean {
        if (room.wallIds.size != candidate.wallIds.size) return false
        val roomSet = room.wallIds.toSet()
        val candidateSet = candidate.wallIds.toSet()
        return roomSet == candidateSet
    }

    private fun strictlyInside(points: List<Point2D>, point: Point2D): Boolean {
        if (points.size < 3) return false
        if (!PlanGeometry.polygonContains(points, point)) return false
        val n = points.size
        for (i in 0 until n) {
            val a = points[i]
            val b = points[(i + 1) % n]
            if (PlanGeometry.distancePointToSegment(point, Segment(a, b)) <= eps) {
                return false
            }
        }
        return true
    }

    private fun perimeterOf(points: List<Point2D>): Double {
        var total = 0.0
        val n = points.size
        for (i in 0 until n) {
            total += points[i].distanceTo(points[(i + 1) % n])
        }
        return total
    }
}
