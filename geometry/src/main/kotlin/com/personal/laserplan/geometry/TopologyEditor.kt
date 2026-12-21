package com.personal.laserplan.geometry

/**
 * Resultado de dividir una pared en dos tramos que comparten un vértice.
 */
data class SplitResult(
    val originalWallId: GeometryId,
    val firstWallId: GeometryId,
    val secondWallId: GeometryId,
    val vertexId: GeometryId,
    val offsetMm: Double
)

/**
 * Resultado de insertar una pared con resolución topológica.
 *
 * [wallIds] contiene los tramos creados en orden desde el ancla inicial hasta
 * la final; [splitWallIds] las paredes existentes que fueron divididas.
 */
data class WallCreationResult(
    val wallIds: List<GeometryId>,
    val splitWallIds: Set<GeometryId>,
    /**
     * IDs de tramos existentes reutilizados sin duplicar geometría (solo en
     * operaciones que permiten reutilización de paredes, como rectángulos).
     */
    val reusedWallIds: Set<GeometryId> = emptySet()
)

/**
 * Editor interno de una copia de trabajo del plano.
 *
 * Todas las mutaciones se realizan sobre `elements` (snapshot mutable) y solo
 * se publican al modelo al finalizar la transacción mediante
 * [FloorPlan.commitWorkingMap]. Si cualquier paso falla, el modelo original
 * permanece intacto.
 */
internal class WorkingPlan(
    initial: Map<GeometryId, GeometryElement>,
    val levelId: LevelId = LevelId.DEFAULT
) {

    val elements: LinkedHashMap<GeometryId, GeometryElement> = LinkedHashMap(initial)

    private class RawEvent(
        val wallId: GeometryId,
        val existingVertexId: GeometryId?,
        val point: Point2D
    )

    private class IntersectionGroup(
        var point: Point2D,
        var existingVertexId: GeometryId?,
        val events: MutableList<RawEvent>
    ) {
        var vertexId: GeometryId? = null
    }

    private data class ResolvedAnchor(
        val vertexId: GeometryId?,
        val point: Point2D
    )

    private val eps = GeometryTolerances.GEOMETRIC_EPSILON
    private val identityTol = GeometryTolerances.VERTEX_IDENTITY_MM

    fun vertex(id: GeometryId): VertexElement {
        return elements[id] as? VertexElement
            ?: throw ElementNotFoundException(id)
    }

    fun wall(id: GeometryId): WallElement {
        return elements[id] as? WallElement
            ?: throw ElementNotFoundException(id)
    }

    fun findVertexWithin(point: Point2D, toleranceMm: Double): VertexElement? {
        return elements.values
            .filterIsInstance<VertexElement>()
            .filter { it.levelId == levelId }
            .filter { it.position.distanceTo(point) <= toleranceMm }
            .minWithOrNull(
                compareBy<VertexElement>(
                    { it.position.distanceTo(point) },
                    { it.id.value }
                )
            )
    }

    fun addVertex(point: Point2D): GeometryId {
        val id = GeometryId.generate()
        elements[id] = VertexElement(id, point, levelId = levelId)
        return id
    }

    private fun vertexPosition(id: GeometryId): Point2D = vertex(id).position

    private fun resolveAnchor(anchor: WallAnchor): ResolvedAnchor = when (anchor) {
        is WallAnchor.ExistingVertex -> {
            val vertex = vertex(anchor.vertexId)
            if (vertex.levelId != levelId) {
                throw InvalidGeometryException(
                    "El vértice ${vertex.id} pertenece a otro nivel (${vertex.levelId} frente a $levelId)"
                )
            }
            ResolvedAnchor(vertex.id, vertex.position)
        }
        is WallAnchor.NewPoint -> {
            val existing = findVertexWithin(anchor.position, identityTol)
            if (existing != null) {
                ResolvedAnchor(existing.id, existing.position)
            } else {
                ResolvedAnchor(null, anchor.position)
            }
        }
    }

    /**
     * Inserta una pared resolviendo todas sus intersecciones con las paredes
     * existentes:
     * - L: reutiliza el vértice existente.
     * - T: divide la pared receptora y comparte el vértice.
     * - Cruz/oblicua: divide la pared existente y la nueva pared en el cruce,
     *   creando un único vértice compartido.
     *
     * Devuelve los IDs de los tramos creados en orden desde `start` hasta `end`.
     */
    fun insertWall(
        start: WallAnchor,
        end: WallAnchor,
        thicknessMm: Double,
        layerId: LayerId?
    ): WallCreationResult {
        if (thicknessMm <= 0 || !thicknessMm.isFinite()) {
            throw InvalidGeometryException("El espesor debe ser positivo y finito: $thicknessMm mm")
        }

        val resolvedStart = resolveAnchor(start)
        val resolvedEnd = resolveAnchor(end)
        val start0 = resolvedStart.point
        val end0 = resolvedEnd.point

        if (resolvedStart.vertexId != null &&
            resolvedStart.vertexId == resolvedEnd.vertexId
        ) {
            throw InvalidGeometryException(
                "Los vértices de inicio y fin no pueden ser el mismo tras resolver las anclas"
            )
        }

        val initialLength = start0.distanceTo(end0)
        if (initialLength <= identityTol) {
            throw InvalidGeometryException(
                "La longitud de la pared debe ser mayor que la tolerancia de vértices: $initialLength mm"
            )
        }

        val initialSegment = Segment(start0, end0)

        // Duplicado exacto entre vértices ya resueltos.
        if (resolvedStart.vertexId != null && resolvedEnd.vertexId != null) {
            val duplicate = findWallBetween(resolvedStart.vertexId, resolvedEnd.vertexId)
            if (duplicate != null) {
                throw InvalidGeometryException(
                    "Ya existe una pared entre los vértices ${resolvedStart.vertexId} y " +
                        "${resolvedEnd.vertexId}: ${duplicate.id}"
                )
            }
        }

        // Solapes colineales con paredes existentes (incluye duplicados geométricos).
        val existingWalls = elements.values.filterIsInstance<WallElement>()
            .filter { it.levelId == levelId }
            .sortedBy { it.id.value }
        for (wall in existingWalls) {
            val overlap = PlanGeometry.collinearOverlapLength(initialSegment, wall.axis)
            if (overlap > eps) {
                throw InvalidGeometryException(
                    "La pared se solapa $overlap mm con la pared existente ${wall.id}"
                )
            }
        }

        // Recoger intersecciones con paredes existentes.
        val rawEvents = mutableListOf<RawEvent>()
        for (wall in existingWalls) {
            val point = PlanGeometry.segmentIntersection(initialSegment, wall.axis) ?: continue
            val distanceToStart = point.distanceTo(wall.axis.start)
            val distanceToEnd = point.distanceTo(wall.axis.end)
            when {
                distanceToStart <= identityTol -> {
                    val v = vertex(wall.startVertexId)
                    rawEvents.add(RawEvent(wall.id, v.id, v.position))
                }
                distanceToEnd <= identityTol -> {
                    val v = vertex(wall.endVertexId)
                    rawEvents.add(RawEvent(wall.id, v.id, v.position))
                }
                else -> {
                    rawEvents.add(RawEvent(wall.id, null, point))
                }
            }
        }

        // Agrupar eventos que representan el mismo punto/vertice.
        val groups = mutableListOf<IntersectionGroup>()
        for (event in rawEvents) {
            val group = groups.firstOrNull { g ->
                when {
                    event.existingVertexId != null && g.existingVertexId == event.existingVertexId -> true
                    event.existingVertexId != null && g.point.distanceTo(event.point) <= identityTol -> true
                    g.existingVertexId != null && g.point.distanceTo(event.point) <= identityTol -> true
                    else -> g.point.distanceTo(event.point) <= eps
                }
            }
            if (group == null) {
                groups.add(
                    IntersectionGroup(
                        point = event.point,
                        existingVertexId = event.existingVertexId,
                        events = mutableListOf(event)
                    )
                )
            } else {
                if (event.existingVertexId != null) {
                    if (group.existingVertexId != null &&
                        group.existingVertexId != event.existingVertexId
                    ) {
                        throw InvalidGeometryException(
                            "Vértices duplicados en la intersección: " +
                                "${group.existingVertexId} y ${event.existingVertexId}"
                        )
                    }
                    group.existingVertexId = event.existingVertexId
                    group.point = vertex(event.existingVertexId).position
                }
                group.events.add(event)
            }
        }

        // Resolver el vértice real de cada grupo.
        for (group in groups) {
            val existingId = group.existingVertexId
            if (existingId != null) {
                val v = vertex(existingId)
                group.point = v.position
                group.vertexId = existingId
            } else {
                val exact = findVertexWithin(group.point, eps)
                if (exact != null) {
                    group.point = exact.position
                    group.vertexId = exact.id
                } else {
                    val newId = addVertex(group.point)
                    group.vertexId = newId
                }
            }
        }

        // Dividir paredes existentes en las intersecciones interiores.
        val splitWallIds = mutableSetOf<GeometryId>()
        for (group in groups) {
            val vertexId = group.vertexId ?: continue
            for (event in group.events) {
                if (event.existingVertexId == null) {
                    val result = splitWall(event.wallId, vertexId)
                    splitWallIds.add(result.originalWallId)
                }
            }
        }

        // Determinar qué grupos corresponden a los extremos de la nueva pared.
        var startGroup: IntersectionGroup? = null
        var endGroup: IntersectionGroup? = null
        val interiorGroups = mutableListOf<IntersectionGroup>()
        for (group in groups) {
            val distanceToStart = group.point.distanceTo(start0)
            val distanceToEnd = group.point.distanceTo(end0)
            val isStart = distanceToStart <= identityTol
            val isEnd = distanceToEnd <= identityTol
            if (isStart && isEnd) {
                throw InvalidGeometryException(
                    "Intersección ambigua en ambos extremos de la pared nueva"
                )
            }
            when {
                isStart -> {
                    if (startGroup != null && startGroup !== group) {
                        throw InvalidGeometryException(
                            "Múltiples intersecciones distintas demasiado próximas al inicio de la pared"
                        )
                    }
                    startGroup = group
                }
                isEnd -> {
                    if (endGroup != null && endGroup !== group) {
                        throw InvalidGeometryException(
                            "Múltiples intersecciones distintas demasiado próximas al fin de la pared"
                        )
                    }
                    endGroup = group
                }
                else -> interiorGroups.add(group)
            }
        }

        fun resolveEndpoint(
            group: IntersectionGroup?,
            resolved: ResolvedAnchor
        ): GeometryId {
            if (group != null) {
                val vertexId = group.vertexId
                    ?: throw InvalidGeometryException("Vértice de intersección no resuelto")
                if (resolved.vertexId != null && resolved.vertexId != vertexId) {
                    throw InvalidGeometryException(
                        "El ancla ${resolved.vertexId} no coincide con el vértice de intersección $vertexId"
                    )
                }
                return vertexId
            }
            if (resolved.vertexId != null) return resolved.vertexId
            return addVertex(resolved.point)
        }

        val startVertexId = resolveEndpoint(startGroup, resolvedStart)
        val endVertexId = resolveEndpoint(endGroup, resolvedEnd)
        if (startVertexId == endVertexId) {
            throw InvalidGeometryException(
                "Los vértices de inicio y fin no pueden ser el mismo tras resolver intersecciones"
            )
        }

        val unitX = (end0.x - start0.x) / initialLength
        val unitY = (end0.y - start0.y) / initialLength
        val sortedInterior = interiorGroups.sortedBy { group ->
            (group.point.x - start0.x) * unitX + (group.point.y - start0.y) * unitY
        }
        for (group in sortedInterior) {
            val along = (group.point.x - start0.x) * unitX +
                (group.point.y - start0.y) * unitY
            if (along <= identityTol || along >= initialLength - identityTol) {
                throw InvalidGeometryException(
                    "La intersección en ${group.point} está demasiado próxima a un extremo de la pared"
                )
            }
        }

        val sequence = mutableListOf<GeometryId>()
        sequence.add(startVertexId)
        for (group in sortedInterior) {
            val vertexId = group.vertexId
                ?: throw InvalidGeometryException("Vértice de intersección no resuelto")
            sequence.add(vertexId)
        }
        sequence.add(endVertexId)

        for (i in 0 until sequence.size - 1) {
            if (sequence[i] == sequence[i + 1]) {
                throw InvalidGeometryException(
                    "La subdivisión de la pared produce vértices consecutivos repetidos"
                )
            }
            val segmentLength = vertexPosition(sequence[i]).distanceTo(vertexPosition(sequence[i + 1]))
            if (segmentLength <= identityTol) {
                throw InvalidGeometryException(
                    "La subdivisión de la pared produce un tramo demasiado corto: $segmentLength mm"
                )
            }
        }

        // Duplicados finales entre tramos nuevos y paredes restantes.
        for (i in 0 until sequence.size - 1) {
            val duplicate = findWallBetween(sequence[i], sequence[i + 1])
            if (duplicate != null) {
                throw InvalidGeometryException(
                    "Ya existe una pared entre los vértices ${sequence[i]} y ${sequence[i + 1]}: ${duplicate.id}"
                )
            }
        }

        val createdWallIds = mutableListOf<GeometryId>()
        for (i in 0 until sequence.size - 1) {
            val startId = sequence[i]
            val endId = sequence[i + 1]
            val startPos = vertexPosition(startId)
            val endPos = vertexPosition(endId)
            val wallId = GeometryId.generate()
            val wall = WallElement(
                id = wallId,
                startVertexId = startId,
                endVertexId = endId,
                thicknessMm = thicknessMm,
                axis = Segment(startPos, endPos),
                layerId = layerId,
                levelId = levelId
            )
            elements[wallId] = wall
            createdWallIds.add(wallId)
        }

        return WallCreationResult(createdWallIds, splitWallIds)
    }

    /**
     * Inserta una pared reutilizando tramos colineales existentes.
     *
     * A diferencia de [insertWall], los solapes colineales no se rechazan:
     * las paredes existentes se dividen en sus puntos de acuerdo y los tramos
     * cubiertos se reutilizan conservando su identidad; los tramos descubiertos
     * se crean como paredes nuevas. Las intersecciones no colineales se
     * resuelven igual que en [insertWall]. Si el espesor solicitado no coincide
     * con el de una pared existente solapada, o cualquier corte atraviesa un
     * hueco sin solución, se lanza una excepción y la copia de trabajo no se
     * publica.
     */
    fun insertWallReusingCollinear(
        start: WallAnchor,
        end: WallAnchor,
        thicknessMm: Double,
        layerId: LayerId?
    ): WallCreationResult {
        if (thicknessMm <= 0 || !thicknessMm.isFinite()) {
            throw InvalidGeometryException("El espesor debe ser positivo y finito: $thicknessMm mm")
        }

        val resolvedStart = resolveAnchor(start)
        val resolvedEnd = resolveAnchor(end)
        val start0 = resolvedStart.point
        val end0 = resolvedEnd.point

        if (resolvedStart.vertexId != null &&
            resolvedStart.vertexId == resolvedEnd.vertexId
        ) {
            throw InvalidGeometryException(
                "Los vértices de inicio y fin no pueden ser el mismo tras resolver las anclas"
            )
        }
        val initialLength = start0.distanceTo(end0)
        if (initialLength <= identityTol) {
            throw InvalidGeometryException(
                "La longitud de la pared debe ser mayor que la tolerancia de vértices: $initialLength mm"
            )
        }
        val initialSegment = Segment(start0, end0)
        val existingWalls = elements.values.filterIsInstance<WallElement>()
            .filter { it.levelId == levelId }
            .sortedBy { it.id.value }

        val collinearOverlapWalls = ArrayList<WallElement>()
        for (wall in existingWalls) {
            val overlap = PlanGeometry.collinearOverlapLength(initialSegment, wall.axis)
            if (overlap > eps) {
                if (kotlin.math.abs(wall.thicknessMm - thicknessMm) >
                    GeometryTolerances.GEOMETRIC_EPSILON
                ) {
                    throw InvalidGeometryException(
                        "La pared se solapa con la pared existente ${wall.id} de espesor " +
                            "distinto (${wall.thicknessMm} mm frente a $thicknessMm mm)"
                    )
                }
                collinearOverlapWalls.add(wall)
            }
        }

        val rawEvents = mutableListOf<RawEvent>()
        for (wall in existingWalls) {
            val point = PlanGeometry.segmentIntersection(initialSegment, wall.axis) ?: continue
            val distanceToStart = point.distanceTo(wall.axis.start)
            val distanceToEnd = point.distanceTo(wall.axis.end)
            when {
                distanceToStart <= identityTol -> {
                    val v = vertex(wall.startVertexId)
                    rawEvents.add(RawEvent(wall.id, v.id, v.position))
                }
                distanceToEnd <= identityTol -> {
                    val v = vertex(wall.endVertexId)
                    rawEvents.add(RawEvent(wall.id, v.id, v.position))
                }
                else -> rawEvents.add(RawEvent(wall.id, null, point))
            }
        }
        // Puntos de acuerdo de paredes colineales existentes que solapan el
        // tramo nuevo: extremos existentes interiores y extremos del tramo
        // nuevo que caen dentro de una pared existente.
        for (wall in collinearOverlapWalls) {
            for (vertexId in listOf(wall.startVertexId, wall.endVertexId)) {
                val v = vertex(vertexId)
                if (PlanGeometry.pointOnSegment(initialSegment, v.position)) {
                    rawEvents.add(RawEvent(wall.id, vertexId, v.position))
                }
            }
            for (point in listOf(start0, end0)) {
                if (isStrictlyInsideWallAxis(wall, point)) {
                    rawEvents.add(RawEvent(wall.id, null, point))
                }
            }
        }

        val groups = mutableListOf<IntersectionGroup>()
        for (event in rawEvents) {
            val group = groups.firstOrNull { g ->
                when {
                    event.existingVertexId != null && g.existingVertexId == event.existingVertexId -> true
                    event.existingVertexId != null && g.point.distanceTo(event.point) <= identityTol -> true
                    g.existingVertexId != null && g.point.distanceTo(event.point) <= identityTol -> true
                    else -> g.point.distanceTo(event.point) <= eps
                }
            }
            if (group == null) {
                groups.add(
                    IntersectionGroup(
                        point = event.point,
                        existingVertexId = event.existingVertexId,
                        events = mutableListOf(event)
                    )
                )
            } else {
                if (event.existingVertexId != null) {
                    if (group.existingVertexId != null &&
                        group.existingVertexId != event.existingVertexId
                    ) {
                        throw InvalidGeometryException(
                            "Vértices duplicados en la intersección: " +
                                "${group.existingVertexId} y ${event.existingVertexId}"
                        )
                    }
                    group.existingVertexId = event.existingVertexId
                    group.point = vertex(event.existingVertexId).position
                }
                group.events.add(event)
            }
        }

        for (group in groups) {
            val existingId = group.existingVertexId
            if (existingId != null) {
                val v = vertex(existingId)
                group.point = v.position
                group.vertexId = existingId
            } else {
                val exact = findVertexWithin(group.point, eps)
                if (exact != null) {
                    group.point = exact.position
                    group.vertexId = exact.id
                } else {
                    val newId = addVertex(group.point)
                    group.vertexId = newId
                }
            }
        }

        // Recolectar y ejecutar las divisiones de paredes existentes. Una
        // misma pared colineal puede necesitar varias divisiones sucesivas.
        val originalWallsById = existingWalls.associateBy { it.id }
        val splitWallIds = LinkedHashSet<GeometryId>()
        for (group in groups) {
            val vertexId = group.vertexId ?: continue
            for (event in group.events) {
                if (event.existingVertexId != null) continue
                val original = originalWallsById[event.wallId]
                    ?: throw InvalidGeometryException("Pared a dividir inexistente: ${event.wallId}")
                val current = findCurrentWallCoveringPoint(original, event.point)
                    ?: throw InvalidGeometryException(
                        "No se encontró la pared que contiene el punto de división ${event.point}"
                    )
                splitWall(current.id, vertexId)
                splitWallIds.add(original.id)
            }
        }

        var startGroup: IntersectionGroup? = null
        var endGroup: IntersectionGroup? = null
        val interiorGroups = mutableListOf<IntersectionGroup>()
        for (group in groups) {
            val distanceToStart = group.point.distanceTo(start0)
            val distanceToEnd = group.point.distanceTo(end0)
            val isStart = distanceToStart <= identityTol
            val isEnd = distanceToEnd <= identityTol
            if (isStart && isEnd) {
                throw InvalidGeometryException(
                    "Intersección ambigua en ambos extremos de la pared nueva"
                )
            }
            when {
                isStart -> {
                    if (startGroup != null && startGroup !== group) {
                        throw InvalidGeometryException(
                            "Múltiples intersecciones distintas demasiado próximas al inicio de la pared"
                        )
                    }
                    startGroup = group
                }
                isEnd -> {
                    if (endGroup != null && endGroup !== group) {
                        throw InvalidGeometryException(
                            "Múltiples intersecciones distintas demasiado próximas al fin de la pared"
                        )
                    }
                    endGroup = group
                }
                else -> interiorGroups.add(group)
            }
        }

        fun resolveEndpoint(
            group: IntersectionGroup?,
            resolved: ResolvedAnchor
        ): GeometryId {
            if (group != null) {
                val vertexId = group.vertexId
                    ?: throw InvalidGeometryException("Vértice de intersección no resuelto")
                if (resolved.vertexId != null && resolved.vertexId != vertexId) {
                    throw InvalidGeometryException(
                        "El ancla ${resolved.vertexId} no coincide con el vértice de intersección $vertexId"
                    )
                }
                return vertexId
            }
            if (resolved.vertexId != null) return resolved.vertexId
            return addVertex(resolved.point)
        }

        val startVertexId = resolveEndpoint(startGroup, resolvedStart)
        val endVertexId = resolveEndpoint(endGroup, resolvedEnd)
        if (startVertexId == endVertexId) {
            throw InvalidGeometryException(
                "Los vértices de inicio y fin no pueden ser el mismo tras resolver intersecciones"
            )
        }

        val unitX = (end0.x - start0.x) / initialLength
        val unitY = (end0.y - start0.y) / initialLength
        val sortedInterior = interiorGroups.sortedBy { group ->
            (group.point.x - start0.x) * unitX + (group.point.y - start0.y) * unitY
        }
        for (group in sortedInterior) {
            val along = (group.point.x - start0.x) * unitX +
                (group.point.y - start0.y) * unitY
            if (along <= identityTol || along >= initialLength - identityTol) {
                throw InvalidGeometryException(
                    "La intersección en ${group.point} está demasiado próxima a un extremo de la pared"
                )
            }
        }

        val sequence = mutableListOf<GeometryId>()
        sequence.add(startVertexId)
        for (group in sortedInterior) {
            val vertexId = group.vertexId
                ?: throw InvalidGeometryException("Vértice de intersección no resuelto")
            sequence.add(vertexId)
        }
        sequence.add(endVertexId)

        for (i in 0 until sequence.size - 1) {
            if (sequence[i] == sequence[i + 1]) {
                throw InvalidGeometryException(
                    "La subdivisión de la pared produce vértices consecutivos repetidos"
                )
            }
            val segmentLength = vertexPosition(sequence[i]).distanceTo(vertexPosition(sequence[i + 1]))
            if (segmentLength <= identityTol) {
                throw InvalidGeometryException(
                    "La subdivisión de la pared produce un tramo demasiado corto: $segmentLength mm"
                )
            }
        }

        val createdOrReused = mutableListOf<GeometryId>()
        val reusedWallIds = LinkedHashSet<GeometryId>()
        for (i in 0 until sequence.size - 1) {
            val a = sequence[i]
            val b = sequence[i + 1]
            val existing = findWallBetween(a, b)
            if (existing != null) {
                if (kotlin.math.abs(existing.thicknessMm - thicknessMm) >
                    GeometryTolerances.GEOMETRIC_EPSILON
                ) {
                    throw InvalidGeometryException(
                        "La pared existente ${existing.id} tiene un espesor incompatible"
                    )
                }
                createdOrReused.add(existing.id)
                reusedWallIds.add(existing.id)
            } else {
                val aPos = vertexPosition(a)
                val bPos = vertexPosition(b)
                val newSegment = Segment(aPos, bPos)
                for (wall in elements.values.filterIsInstance<WallElement>()
                    .filter { it.levelId == levelId }
                ) {
                    val overlap = PlanGeometry.collinearOverlapLength(newSegment, wall.axis)
                    if (overlap > eps) {
                        throw InvalidGeometryException(
                            "La pared se solapa $overlap mm con la pared existente ${wall.id}"
                        )
                    }
                }
                val wallId = GeometryId.generate()
                elements[wallId] = WallElement(
                    id = wallId,
                    startVertexId = a,
                    endVertexId = b,
                    thicknessMm = thicknessMm,
                    axis = newSegment,
                    layerId = layerId,
                    levelId = levelId
                )
                createdOrReused.add(wallId)
            }
        }

        return WallCreationResult(
            wallIds = createdOrReused,
            splitWallIds = splitWallIds,
            reusedWallIds = reusedWallIds
        )
    }

    private fun isStrictlyInsideWallAxis(wall: WallElement, point: Point2D): Boolean {
        if (PlanGeometry.distancePointToSegment(point, wall.axis) > eps) return false
        val offset = PlanGeometry.projectOnSegment(wall.axis, point)
        return offset > identityTol && wall.lengthMm - offset > identityTol
    }

    private fun findCurrentWallCoveringPoint(
        original: WallElement,
        point: Point2D
    ): WallElement? {
        val direct = elements[original.id] as? WallElement
        if (direct != null && isStrictlyInsideWallAxis(direct, point)) return direct
        val candidates = elements.values.filterIsInstance<WallElement>()
            .filter { wall ->
                wall.levelId == levelId &&
                    wall.thicknessMm == original.thicknessMm &&
                    wall.heightMm == original.heightMm &&
                    wall.layerId == original.layerId &&
                    wall.materialId == original.materialId &&
                    isStrictlyInsideWallAxis(wall, point) &&
                    PlanGeometry.collinearOverlapLength(wall.axis, original.axis) > eps
            }
            .sortedBy { it.id.value }
        if (candidates.isEmpty()) return null
        if (candidates.size > 1) {
            val first = candidates[0]
            val second = candidates[1]
            // Dos paredes colineales del mismo espesor no deberían solaparse;
            // si ambas contienen el punto es un estado ambiguo.
            if (PlanGeometry.collinearOverlapLength(first.axis, second.axis) > eps) {
                throw InvalidGeometryException(
                    "División ambigua: varias paredes contienen el punto $point"
                )
            }
        }
        return candidates.first()
    }

    /**
     * Divide una pared existente en el vértice indicado, actualizando huecos y
     * habitaciones en la misma copia de trabajo de forma atómica.
     */
    fun splitWall(wallId: GeometryId, vertexId: GeometryId): SplitResult {
        val wall = wall(wallId)
        if (vertexId == wall.startVertexId || vertexId == wall.endVertexId) {
            throw InvalidGeometryException(
                "El vértice de división no puede ser un extremo de la pared $wallId"
            )
        }
        val splitVertex = vertex(vertexId)
        if (splitVertex.levelId != wall.levelId) {
            throw InvalidGeometryException(
                "El vértice $vertexId pertenece a otro nivel que la pared $wallId"
            )
        }
        val startPos = vertexPosition(wall.startVertexId)
        val endPos = vertexPosition(wall.endVertexId)
        val splitPos = splitVertex.position

        val distanceToAxis = PlanGeometry.distancePointToSegment(splitPos, wall.axis)
        if (distanceToAxis > eps) {
            throw InvalidGeometryException(
                "El vértice $vertexId no está sobre el eje de la pared $wallId " +
                    "(distancia $distanceToAxis mm)"
            )
        }

        val offset = PlanGeometry.projectOnSegment(wall.axis, splitPos)
        if (offset <= identityTol || wall.lengthMm - offset <= identityTol) {
            throw InvalidGeometryException(
                "La división de la pared $wallId produciría un tramo de longitud no válida " +
                    "(offset $offset de ${wall.lengthMm} mm)"
            )
        }

        val part1Id = GeometryId.generate()
        val part2Id = GeometryId.generate()
        val part1 = wall.copy(
            id = part1Id,
            startVertexId = wall.startVertexId,
            endVertexId = vertexId,
            axis = Segment(startPos, splitPos)
        )
        val part2 = wall.copy(
            id = part2Id,
            startVertexId = vertexId,
            endVertexId = wall.endVertexId,
            axis = Segment(splitPos, endPos)
        )

        // Calcular nuevas versiones de huecos antes de mutar (puede rechazar).
        val updatedOpenings = mutableListOf<WallOpeningElement>()
        for (opening in elements.values.filterIsInstance<WallOpeningElement>()
            .filter { it.wallId == wallId }
            .sortedBy { it.id.value }
        ) {
            val startOffset = opening.offsetFromStartMm
            val endOffset = startOffset + opening.widthMm
            when {
                endOffset <= offset + eps -> {
                    val placement = PlanGeometry.openingSpan(
                        part1,
                        startOffset,
                        opening.widthMm
                    )
                    updatedOpenings.add(
                        opening.copy(wallId = part1Id, placement = placement)
                    )
                }
                startOffset >= offset - eps -> {
                    val rawNewOffset = startOffset - offset
                    val newOffset = if (rawNewOffset < 0.0 && rawNewOffset >= -eps) {
                        0.0
                    } else {
                        rawNewOffset
                    }
                    val placement = PlanGeometry.openingSpan(
                        part2,
                        newOffset,
                        opening.widthMm
                    )
                    updatedOpenings.add(
                        opening.copy(
                            wallId = part2Id,
                            offsetFromStartMm = newOffset,
                            placement = placement
                        )
                    )
                }
                else -> {
                    throw InvalidGeometryException(
                        "No se puede dividir la pared $wallId en $offset mm: " +
                            "el corte atraviesa el hueco ${opening.id}"
                    )
                }
            }
        }

        // Migrar anclas de cota que referenciaban la pared original. Si el
        // offset cae en el corte exacto no se reasigna (queda ORPHANED).
        val updatedDimensions = elements.values.filterIsInstance<DimensionElement>()
            .sortedBy { it.id.value }
            .mapNotNull { dimension ->
                val migratedA = DimensionAnchorMigration.migrateAcrossSplit(
                    anchor = dimension.anchorA,
                    originalWallId = wallId,
                    wallLengthMm = wall.lengthMm,
                    splitOffsetMm = offset,
                    firstWallId = part1Id,
                    secondWallId = part2Id
                )
                val migratedB = DimensionAnchorMigration.migrateAcrossSplit(
                    anchor = dimension.anchorB,
                    originalWallId = wallId,
                    wallLengthMm = wall.lengthMm,
                    splitOffsetMm = offset,
                    firstWallId = part1Id,
                    secondWallId = part2Id
                )
                if (migratedA != dimension.anchorA || migratedB != dimension.anchorB) {
                    dimension.copy(anchorA = migratedA, anchorB = migratedB)
                } else {
                    null
                }
            }

        // Orientaciones de las habitaciones antes de dividir la pared.
        val affectedRooms = elements.values.filterIsInstance<RoomElement>()
            .filter { wallId in it.wallIds }
            .sortedBy { it.id.value }
        val roomOrientations = affectedRooms.associate { room ->
            room.id to roomWallOrientations(room)
        }

        elements.remove(wallId)
        elements[part1Id] = part1
        elements[part2Id] = part2
        for (opening in updatedOpenings) {
            elements[opening.id] = opening
        }
        for (dimension in updatedDimensions) {
            elements[dimension.id] = dimension
        }

        // Actualizar habitaciones afectadas (incluidas paredes compartidas).
        for (room in affectedRooms) {
            val orientations = roomOrientations.getValue(room.id)
            val newWallIds = mutableListOf<GeometryId>()
            for ((index, oldWallId) in room.wallIds.withIndex()) {
                if (oldWallId == wallId) {
                    if (orientations[index]) {
                        newWallIds.add(part1Id)
                        newWallIds.add(part2Id)
                    } else {
                        newWallIds.add(part2Id)
                        newWallIds.add(part1Id)
                    }
                } else {
                    newWallIds.add(oldWallId)
                }
            }
            val newWalls = newWallIds.map { id ->
                elements[id] as? WallElement
                    ?: throw InvalidGeometryException(
                        "La habitación ${room.id} referencia una pared inexistente: $id"
                    )
            }
            val vertexPosition: (GeometryId) -> Point2D = { id ->
                (elements[id] as? VertexElement)?.position
                    ?: throw InvalidGeometryException(
                        "La habitación ${room.id} referencia un vértice inexistente: $id"
                    )
            }
            val newOutline = try {
                PlanGeometry.traceClosedLoop(newWalls, vertexPosition)
            } catch (e: InvalidGeometryException) {
                throw InvalidGeometryException(
                    "No se pudo actualizar el contorno de la habitación ${room.id} " +
                        "tras dividir la pared $wallId: ${e.message}"
                )
            }
            elements[room.id] = room.copy(wallIds = newWallIds, outline = newOutline)
        }

        return SplitResult(
            originalWallId = wallId,
            firstWallId = part1Id,
            secondWallId = part2Id,
            vertexId = vertexId,
            offsetMm = offset
        )
    }

    /**
     * Invierte el eje de una pared conservando su identidad y la posición
     * física de huecos, habitaciones y anclas de cota.
     *
     * - Intercambia vértices inicial/final y el eje.
     * - Recalcula cada hueco como `L - offset - ancho`, intercambia su
     *   `referenceFace` y deriva el nuevo `placement`.
     * - Migra las anclas de cota que referencian la pared o sus huecos para
     *   conservar el punto físico; si un ancla no puede resolverse no se
     *   reasigna.
     * - Recalcula el contorno derivado de las habitaciones afectadas.
     */
    fun reverseWall(wallId: GeometryId): WallElement {
        val wall = wall(wallId)
        val length = wall.lengthMm
        if (!length.isFinite() || length <= eps) {
            throw InvalidGeometryException(
                "No se puede invertir la pared $wallId: longitud no válida ($length mm)"
            )
        }

        val reversedWall = wall.copy(
            startVertexId = wall.endVertexId,
            endVertexId = wall.startVertexId,
            axis = Segment(wall.axis.end, wall.axis.start)
        )

        val wallOpenings = elements.values.filterIsInstance<WallOpeningElement>()
            .filter { it.wallId == wallId }
            .sortedBy { it.id.value }
        val updatedOpenings = wallOpenings.map { opening ->
            if (opening.offsetFromStartMm < -eps ||
                opening.offsetFromStartMm + opening.widthMm > length + eps
            ) {
                throw InvalidGeometryException(
                    "No se puede invertir la pared $wallId: el hueco ${opening.id} " +
                        "está fuera de sus límites"
                )
            }
            val maxOffset = (length - opening.widthMm).coerceAtLeast(0.0)
            val rawNewOffset = length - opening.offsetFromStartMm - opening.widthMm
            if (rawNewOffset < -eps || rawNewOffset > maxOffset + eps) {
                throw InvalidGeometryException(
                    "No se puede invertir la pared $wallId: offset inválido para el hueco " +
                        "${opening.id} ($rawNewOffset mm)"
                )
            }
            val newOffset = when {
                rawNewOffset <= eps -> 0.0
                maxOffset - rawNewOffset <= eps -> maxOffset
                else -> rawNewOffset
            }
            val newPlacement = PlanGeometry.openingSpan(reversedWall, newOffset, opening.widthMm)
            // F6.5.1.2: al invertir el eje, la jamba y el lado local se
            // invierten ambos para conservar físicamente el símbolo de puerta.
            val newDoorConfig = opening.doorConfig?.let { config ->
                DoorConfig(
                    hinge = config.hinge.opposite(),
                    swing = config.swing.opposite()
                )
            }
            opening.copy(
                offsetFromStartMm = newOffset,
                referenceFace = opening.referenceFace.opposite(),
                placement = newPlacement,
                doorConfig = newDoorConfig
            )
        }

        val openingIds = wallOpenings.map { it.id }.toSet()
        val updatedDimensions = elements.values.filterIsInstance<DimensionElement>()
            .sortedBy { it.id.value }
            .mapNotNull { dimension ->
                val migratedA = DimensionAnchorMigration.migrateAcrossReverse(
                    anchor = dimension.anchorA,
                    wallId = wallId,
                    wallLengthMm = length,
                    openingIdsOnWall = openingIds
                )
                val migratedB = DimensionAnchorMigration.migrateAcrossReverse(
                    anchor = dimension.anchorB,
                    wallId = wallId,
                    wallLengthMm = length,
                    openingIdsOnWall = openingIds
                )
                if (migratedA != dimension.anchorA || migratedB != dimension.anchorB) {
                    dimension.copy(anchorA = migratedA, anchorB = migratedB)
                } else {
                    null
                }
            }

        elements[wallId] = reversedWall
        for (opening in updatedOpenings) {
            elements[opening.id] = opening
        }
        for (dimension in updatedDimensions) {
            elements[dimension.id] = dimension
        }

        val affectedRooms = elements.values.filterIsInstance<RoomElement>()
            .filter { wallId in it.wallIds }
            .sortedBy { it.id.value }
        for (room in affectedRooms) {
            val roomWalls = room.wallIds.map { id ->
                elements[id] as? WallElement
                    ?: throw InvalidGeometryException(
                        "La habitación ${room.id} referencia una pared inexistente: $id"
                    )
            }
            val vertexPosition: (GeometryId) -> Point2D = { id ->
                (elements[id] as? VertexElement)?.position
                    ?: throw InvalidGeometryException(
                        "La habitación ${room.id} referencia un vértice inexistente: $id"
                    )
            }
            val newOutline = try {
                PlanGeometry.traceClosedLoop(roomWalls, vertexPosition)
            } catch (e: InvalidGeometryException) {
                throw InvalidGeometryException(
                    "No se pudo actualizar el contorno de la habitación ${room.id} " +
                        "tras invertir la pared $wallId: ${e.message}"
                )
            }
            elements[room.id] = room.copy(outline = newOutline)
        }

        return reversedWall
    }

    private fun roomWallOrientations(room: RoomElement): List<Boolean> {
        fun tryOrientations(firstForward: Boolean): List<Boolean>? {
            val walls = room.wallIds.map { id ->
                elements[id] as? WallElement ?: return null
            }
            if (walls.isEmpty()) return null
            val first = walls[0]
            val startVertex = if (firstForward) first.startVertexId else first.endVertexId
            var current = if (firstForward) first.endVertexId else first.startVertexId
            val orientations = MutableList(walls.size) { false }
            orientations[0] = firstForward
            for (i in 1 until walls.size) {
                val w = walls[i]
                val forward = when (current) {
                    w.startVertexId -> true
                    w.endVertexId -> false
                    else -> return null
                }
                orientations[i] = forward
                current = if (forward) w.endVertexId else w.startVertexId
            }
            return if (current == startVertex) orientations else null
        }
        return tryOrientations(true)
            ?: tryOrientations(false)
            ?: throw InvalidGeometryException(
                "No se pudo determinar la orientación del ciclo de la habitación ${room.id}"
            )
    }

    private fun findWallBetween(a: GeometryId, b: GeometryId): WallElement? {
        return elements.values
            .filterIsInstance<WallElement>()
            .filter { it.levelId == levelId }
            .firstOrNull {
                (it.startVertexId == a && it.endVertexId == b) ||
                    (it.startVertexId == b && it.endVertexId == a)
            }
    }
}
