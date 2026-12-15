package com.personal.laserplan.geometry

/**
 * Operaciones de dominio para construcción y validación de planos de vivienda 2D.
 *
 * Todas las operaciones son atómicas y usan transacciones para garantizar
 * consistencia. Las validaciones se ejecutan mediante validateAll().
 */
object FloorPlan {

    private const val DEFAULT_TOLERANCE = GeometryTolerances.VERTEX_IDENTITY_MM

    /**
     * Busca un vértice existente cercano al punto dado.
     *
     * Si hay varios vértices dentro de la tolerancia, devuelve el más cercano.
     * En caso de empate, se elige el de ID menor (determinismo).
     */
    fun findVertexAt(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double = DEFAULT_TOLERANCE
    ): VertexElement? {
        val vertices = model.snapshot()
            .entries
            .filter { it.value is VertexElement }
            .map { it.value as VertexElement }

        val candidates = vertices.filter { 
            it.position.distanceTo(point) <= toleranceMm 
        }

        return candidates.minWithOrNull(
            compareBy<VertexElement>(
                { it.position.distanceTo(point) },
                { it.id.value }
            )
        )
    }

    /**
     * Crea una pared entre dos puntos con el espesor especificado.
     *
     * Busca vértices existentes cercanos (dentro de snapToleranceMm) y los
     * reutiliza o crean nuevos según corresponda. Todo en una sola transacción.
     *
     * @param model El modelo geométrico.
     * @param start Punto inicial de la pared (en mm).
     * @param end Punto final de la pared (en mm).
     * @param thicknessMm Espesor de la pared (en mm).
     * @param layerId Capa opcional para la pared.
     * @param snapToleranceMm Tolerancia para reutilizar vértices existentes (en mm).
     * @return El ID de la pared creada.
     * @throws InvalidGeometryException Si thickness <= 0 o longitud <= snapTolerance.
     */
    fun createWallAt(
        model: GeometryModel,
        start: Point2D,
        end: Point2D,
        thicknessMm: Double,
        layerId: LayerId? = null,
        snapToleranceMm: Double = DEFAULT_TOLERANCE
    ): GeometryId {
        if (thicknessMm <= 0 || !thicknessMm.isFinite()) {
            throw InvalidGeometryException("El espesor debe ser positivo y finito: $thicknessMm mm")
        }
        if (snapToleranceMm < 0) {
            throw InvalidGeometryException("La tolerancia de snap no puede ser negativa: $snapToleranceMm mm")
        }

        val snapshot = model.snapshot()

        // Resolver vértices: reutilizar uno existente o crear uno nuevo.
        val startVertex = findVertexAtInSnapshot(snapshot, start, snapToleranceMm)
        val startPos = startVertex?.position ?: start
        val startVertexId = startVertex?.id

        val endVertex = findVertexAtInSnapshot(snapshot, end, snapToleranceMm)
        val endPos = endVertex?.position ?: end
        val endVertexId = endVertex?.id

        if (startVertexId != null && startVertexId == endVertexId) {
            throw InvalidGeometryException(
                "Los vértices de inicio y fin no pueden ser el mismo después de aplicar la tolerancia de snap ($startPos vs $endPos)"
            )
        }

        val finalLength = startPos.distanceTo(endPos)
        if (finalLength <= snapToleranceMm) {
            throw InvalidGeometryException(
                "La longitud de la pared debe ser mayor que la tolerancia de snap: $finalLength mm"
            )
        }

        val working = WorkingPlan(snapshot)
        val startAnchor = if (startVertexId != null) {
            WallAnchor.ExistingVertex(startVertexId)
        } else {
            WallAnchor.NewPoint(startPos)
        }
        val endAnchor = if (endVertexId != null) {
            WallAnchor.ExistingVertex(endVertexId)
        } else {
            WallAnchor.NewPoint(endPos)
        }
        val result = working.insertWall(startAnchor, endAnchor, thicknessMm, layerId)
        commitWorkingMap(model, snapshot, working.elements)
        return result.wallIds.first()
    }

    /**
     * Crea una pared entre dos anclas de forma atómica y sin re-snapizar el
     * punto elegido, resolviendo las intersecciones con la topología existente.
     *
     * Contrato:
     * - [WallAnchor.ExistingVertex] reutiliza exactamente esa identidad.
     * - [WallAnchor.NewPoint] reutiliza un vértice existente dentro de la
     *   tolerancia de identidad (1 mm) o crea uno nuevo en la misma transacción.
     * - Las uniones L comparten el vértice existente; las uniones T dividen la
     *   pared receptora; cruces y oblicuas dividen las paredes implicadas y
     *   comparten un único vértice. La pared nueva también se subdivide si
     *   atraviesa intersecciones intermedias. En un solo commit validado con
     *   [validatePlan], o rollback completo si algo falla.
     * - **Valor devuelto:** el ID del primer tramo creado (en orden desde
     *   `start` hasta `end`), por compatibilidad con F1. Todos los tramos
     *   creados permanecen en el modelo. Para obtener la lista completa de
     *   tramos y las paredes existentes divididas usar
     *   [createWallBetweenDetailed].
     * - Rechaza espesor no positivo o no finito, anclas que resuelven al mismo
     *   vértice, longitudes no mayores que la tolerancia de identidad de
     *   vértice, paredes duplicadas, solapes colineales y cortes que atraviesen
     *   huecos sin solución inequívoca. Si se rechaza, el modelo no cambia.
     */
    fun createWallBetween(
        model: GeometryModel,
        start: WallAnchor,
        end: WallAnchor,
        thicknessMm: Double,
        layerId: LayerId? = null
    ): GeometryId = createWallBetweenDetailed(
        model, start, end, thicknessMm, layerId
    ).wallIds.first()

    /**
     * Variante detallada de [createWallBetween] con el mismo contrato de
     * atomicidad, anclas, resolución topológica y errores.
     *
     * Devuelve un [WallCreationResult] con:
     * - [WallCreationResult.wallIds]: todos los tramos nuevos en orden desde
     *   `start` hasta `end` (puede ser más de uno si hay cruces u otra
     *   intersección interior).
     * - [WallCreationResult.splitWallIds]: conjunto de IDs de paredes
     *   existentes que fueron divididas por la inserción. Los huecos y
     *   habitaciones afectados se actualizan atómicamente; si el corte
     *   atraviesa un hueco la operación se rechaza sin modificar el modelo.
     */
    fun createWallBetweenDetailed(
        model: GeometryModel,
        start: WallAnchor,
        end: WallAnchor,
        thicknessMm: Double,
        layerId: LayerId? = null
    ): WallCreationResult {
        if (thicknessMm <= 0 || !thicknessMm.isFinite()) {
            throw InvalidGeometryException("El espesor debe ser positivo y finito: $thicknessMm mm")
        }
        val snapshot = model.snapshot()
        val working = WorkingPlan(snapshot)
        val result = working.insertWall(start, end, thicknessMm, layerId)
        commitWorkingMap(model, snapshot, working.elements)
        return result
    }

    /**
     * Crea un rectángulo alineado a los ejes con exactamente cuatro vértices
     * (compartidos por las cuatro paredes) y cuatro paredes, de forma atómica.
     *
     * Si [createRoom] es true crea además una habitación con las cuatro
     * paredes en la misma transacción. Rechaza dimensiones no mayores que la
     * tolerancia de identidad de vértice o vértices duplicados.
     */
    fun createRectangle(
        model: GeometryModel,
        cornerA: Point2D,
        cornerB: Point2D,
        thicknessMm: Double,
        createRoom: Boolean = false,
        roomName: String = "Habitación",
        layerId: LayerId? = null
    ): RectangleResult {
        if (thicknessMm <= 0 || !thicknessMm.isFinite()) {
            throw InvalidGeometryException("El espesor debe ser positivo y finito: $thicknessMm mm")
        }
        val minX = minOf(cornerA.x, cornerB.x)
        val maxX = maxOf(cornerA.x, cornerB.x)
        val minY = minOf(cornerA.y, cornerB.y)
        val maxY = maxOf(cornerA.y, cornerB.y)
        val width = maxX - minX
        val height = maxY - minY
        if (width <= GeometryTolerances.VERTEX_IDENTITY_MM ||
            height <= GeometryTolerances.VERTEX_IDENTITY_MM
        ) {
            throw InvalidGeometryException(
                "El rectángulo es degenerado: ancho=$width mm, alto=$height mm"
            )
        }
        if (createRoom && roomName.isBlank()) {
            throw InvalidGeometryException("El nombre de la habitación no puede estar vacío")
        }

        val rawCorners = listOf(
            Point2D(minX, minY),
            Point2D(maxX, minY),
            Point2D(maxX, maxY),
            Point2D(minX, maxY)
        )
        val snapshot = model.snapshot()
        val working = WorkingPlan(snapshot)

        val resolvedIds = mutableListOf<GeometryId>()
        val resolvedPositions = mutableListOf<Point2D>()
        for (corner in rawCorners) {
            val existing = working.findVertexWithin(
                corner,
                GeometryTolerances.VERTEX_IDENTITY_MM
            )
            if (existing != null) {
                resolvedIds.add(existing.id)
                resolvedPositions.add(existing.position)
            } else {
                val newId = working.addVertex(corner)
                resolvedIds.add(newId)
                resolvedPositions.add(corner)
            }
        }

        if (resolvedIds.toSet().size != 4) {
            throw InvalidGeometryException(
                "El rectángulo resolvería vértices duplicados dentro de la tolerancia de identidad"
            )
        }

        for (i in 0 until 4) {
            val a = resolvedPositions[i]
            val b = resolvedPositions[(i + 1) % 4]
            if (a.distanceTo(b) <= GeometryTolerances.VERTEX_IDENTITY_MM) {
                throw InvalidGeometryException(
                    "El rectángulo tiene un lado degenerado tras resolver vértices"
                )
            }
        }

        val area = PlanGeometry.polygonAreaMm2(resolvedPositions)
        if (area <= GeometryTolerances.GEOMETRIC_EPSILON) {
            throw InvalidGeometryException("El rectángulo tiene área cero")
        }

        val wallIds = mutableListOf<GeometryId>()
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val inserted = working.insertWall(
                start = WallAnchor.ExistingVertex(resolvedIds[i]),
                end = WallAnchor.ExistingVertex(resolvedIds[j]),
                thicknessMm = thicknessMm,
                layerId = layerId
            )
            wallIds.addAll(inserted.wallIds)
        }

        var roomId: GeometryId? = null
        if (createRoom) {
            roomId = GeometryId.generate()
            val roomWalls = wallIds.map { id ->
                working.elements[id] as? WallElement
                    ?: throw InvalidGeometryException("Pared de rectángulo inexistente: $id")
            }
            val vertexPosition: (GeometryId) -> Point2D = { id ->
                (working.elements[id] as? VertexElement)?.position
                    ?: throw InvalidGeometryException("Vértice de rectángulo inexistente: $id")
            }
            val outline = try {
                PlanGeometry.traceClosedLoop(roomWalls, vertexPosition)
            } catch (e: InvalidGeometryException) {
                throw InvalidGeometryException(
                    "No se pudo formar el contorno de la habitación del rectángulo: ${e.message}"
                )
            }
            if (PlanGeometry.polygonAreaMm2(outline) <= GeometryTolerances.GEOMETRIC_EPSILON) {
                throw InvalidGeometryException("La habitación del rectángulo tiene área cero")
            }
            working.elements[roomId] = RoomElement(
                id = roomId,
                name = roomName,
                wallIds = wallIds.toList(),
                outline = outline,
                layerId = layerId
            )
        }

        commitWorkingMap(model, snapshot, working.elements)
        return RectangleResult(
            vertexIds = resolvedIds.toList(),
            wallIds = wallIds.toList(),
            roomId = roomId
        )
    }

    /**
     * Divide una pared existente en dos tramos que comparten un vértice,
     * actualizando huecos y habitaciones de forma atómica.
     *
     * Rechaza puntos fuera de la pared, divisiones demasiado próximas a los
     * extremos y cortes que atraviesen un hueco.
     */
    fun splitWall(
        model: GeometryModel,
        wallId: GeometryId,
        point: Point2D
    ): SplitResult {
        val snapshot = model.snapshot()
        val working = WorkingPlan(snapshot)
        val wall = working.wall(wallId)
        val projected = PlanGeometry.projectPointOnSegment(wall.axis, point)
        if (point.distanceTo(projected) > GeometryTolerances.VERTEX_IDENTITY_MM) {
            throw InvalidGeometryException(
                "El punto de división no está sobre la pared $wallId (distancia " +
                    "${point.distanceTo(projected)} mm)"
            )
        }
        val offset = PlanGeometry.projectOnSegment(wall.axis, projected)
        if (offset <= GeometryTolerances.VERTEX_IDENTITY_MM ||
            wall.lengthMm - offset <= GeometryTolerances.VERTEX_IDENTITY_MM
        ) {
            throw InvalidGeometryException(
                "El punto de división debe estar en el interior de la pared y a más de " +
                    "${GeometryTolerances.VERTEX_IDENTITY_MM} mm de sus extremos"
            )
        }
        val existingVertex = working.findVertexWithin(
            projected,
            GeometryTolerances.GEOMETRIC_EPSILON
        )
        val vertexId = existingVertex?.id ?: working.addVertex(projected)
        val result = working.splitWall(wallId, vertexId)
        commitWorkingMap(model, snapshot, working.elements)
        return result
    }

    /**
     * Crea un círculo independiente y no topológico.
     */
    fun createCircle(
        model: GeometryModel,
        center: Point2D,
        radiusMm: Double,
        layerId: LayerId? = null
    ): GeometryId {
        if (radiusMm <= 0 || !radiusMm.isFinite()) {
            throw InvalidGeometryException("El radio debe ser positivo y finito: $radiusMm mm")
        }
        val circleId = GeometryId.generate()
        val tx = model.beginTransaction()
        try {
            tx.applyChange(CircleElement(circleId, center, radiusMm, layerId = layerId))
            tx.validateAll(emptyList(), listOf(::validatePlan))
            tx.commit(model)
            return circleId
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
    }

    /**
     * Mueve un vértice a una nueva posición.
     *
     * Actualiza el vértice y el eje de todas las paredes incidentes.
     * Si alguna apertura queda fuera de los límites de su pared, la transacción
     * se rechaza y el modelo queda intacto.
     */
    fun moveVertex(
        model: GeometryModel,
        vertexId: GeometryId,
        newPosition: Point2D
    ) {
        val currentSnapshot = model.snapshot()
        
        val tx = model.beginTransaction()

        // Obtener vértice actual y nueva versión
        val currentVertex = currentSnapshot[vertexId] as? VertexElement
            ?: throw ElementNotFoundException(vertexId)

        val updatedVertex = currentVertex.copy(position = newPosition)
        tx.applyChange(updatedVertex)

        // Encontrar todas las paredes que usan este vértice
        val walls = currentSnapshot.values
            .filterIsInstance<WallElement>()
            .filter { it.startVertexId == vertexId || it.endVertexId == vertexId }

        // Actualizar el eje de cada pared
        for (wall in walls) {
            // Obtener posiciones de los vértices (usar currentSnapshot para no confundir)
            val startPos = if (wall.startVertexId == vertexId) newPosition
                           else { val v = currentSnapshot[wall.startVertexId] as VertexElement; v.position }
            val endPos = if (wall.endVertexId == vertexId) newPosition
                         else { val v = currentSnapshot[wall.endVertexId] as VertexElement; v.position }

            val newAxis = Segment(startPos, endPos)
            
            // Verificar que la longitud sigue siendo positiva
            if (newAxis.length <= GeometryTolerances.GEOMETRIC_EPSILON) {
                throw InvalidGeometryException(
                    "No se puede mover el vértice $vertexId: la pared ${wall.id} quedaría de longitud cero"
                )
            }

            val updatedWall = wall.copy(axis = newAxis)
            tx.applyChange(updatedWall)

            // Actualizar placements de aperturas en esta pared
            val openings = currentSnapshot.values
                .filterIsInstance<WallOpeningElement>()
                .filter { it.wallId == wall.id }

            for (opening in openings) {
                if (!PlanGeometry.isWithinWall(updatedWall, opening)) {
                    throw InvalidGeometryException(
                        "El hueco ${opening.id} quedaría fuera de los límites de la pared ${wall.id} al mover el vértice"
                    )
                }
                val newPlacement = PlanGeometry.openingSpan(updatedWall, opening)
                val updatedOpening = opening.copy(placement = newPlacement)
                tx.applyChange(updatedOpening)
            }
        }

        // Actualizar contornos derivados de las habitaciones afectadas:
        // el contorno se recalcula desde las paredes ordenadas y las nuevas
        // posiciones de vértices en la misma transacción.
        val affectedWallIds = walls.map { it.id }.toSet()
        val vertexPosition: (GeometryId) -> Point2D = { id ->
            if (id == vertexId) {
                newPosition
            } else {
                val vertex = currentSnapshot[id] as? VertexElement
                    ?: throw ElementNotFoundException(id)
                vertex.position
            }
        }
        val affectedRooms = currentSnapshot.values
            .filterIsInstance<RoomElement>()
            .filter { room -> room.wallIds.any { it in affectedWallIds } }
        for (room in affectedRooms) {
            val roomWalls = room.wallIds.map { wallId ->
                currentSnapshot[wallId] as? WallElement
                    ?: throw ElementNotFoundException(wallId)
            }
            val newOutline = PlanGeometry.traceClosedLoop(roomWalls, vertexPosition)
            tx.applyChange(room.copy(outline = newOutline))
        }

        tx.validateAll(emptyList(), listOf(::validatePlan))
        tx.commit(model)
    }

    /**
     * Añade un hueco a una pared existente.
     *
     * @param model El modelo geométrico.
     * @param wallId ID de la pared.
     * @param type Tipo de hueco (DOOR, WINDOW, PASSAGE).
     * @param offsetFromStartMm Distancia desde el vértice inicial al borde del hueco (mm).
     * @param widthMm Ancho del hueco a lo largo de la pared (mm).
     * @param heightMm Altura del hueco (mm).
     * @param referenceFace Cara de referencia para el anclaje.
     * @param layerId Capa opcional.
     * @return El ID del hueco creado.
     * @throws InvalidGeometryException Si los parámetros son inválidos o el hueco excede la pared.
     */
    fun addOpening(
        model: GeometryModel,
        wallId: GeometryId,
        type: OpeningType,
        offsetFromStartMm: Double,
        widthMm: Double,
        heightMm: Double,
        referenceFace: WallFace,
        layerId: LayerId? = null
    ): GeometryId {
        val wall = model.get(wallId) as? WallElement
            ?: throw ElementNotFoundException(wallId)

        if (offsetFromStartMm < 0 || !offsetFromStartMm.isFinite()) {
            throw InvalidGeometryException("El offset debe ser no negativo y finito: $offsetFromStartMm mm")
        }

        if (widthMm <= 0 || !widthMm.isFinite()) {
            throw InvalidGeometryException("El ancho debe ser positivo y finito: $widthMm mm")
        }

        if (heightMm <= 0 || !heightMm.isFinite()) {
            throw InvalidGeometryException("La altura debe ser positiva y finita: $heightMm mm")
        }

        val endOffset = offsetFromStartMm + widthMm
        val epsilon = GeometryTolerances.GEOMETRIC_EPSILON
        if (endOffset > wall.lengthMm + epsilon) {
            throw InvalidGeometryException(
                "El hueco excede los límites de la pared: offset=$offsetFromStartMm, width=$widthMm, length=${wall.lengthMm}"
            )
        }

        // Calcular placement usando el helper de PlanGeometry
        val placement = PlanGeometry.openingSpan(wall, offsetFromStartMm, widthMm)

        val openingId = GeometryId.generate()
        val opening = WallOpeningElement(
            id = openingId,
            wallId = wallId,
            type = type,
            offsetFromStartMm = offsetFromStartMm,
            widthMm = widthMm,
            heightMm = heightMm,
            referenceFace = referenceFace,
            placement = placement,
            layerId = layerId
        )

        val tx = model.beginTransaction()
        tx.applyChange(opening)
        tx.validateAll(emptyList(), listOf(::validatePlan))
        tx.commit(model)

        return openingId
    }

    /**
     * Crea una habitación a partir de un ciclo de paredes.
     *
     * @param model El modelo geométrico.
     * @param wallIds IDs de las paredes en orden de recorrido (deben formar un ciclo cerrado).
     * @param name Nombre de la habitación.
     * @param layerId Capa opcional.
     * @return El ID de la habitación creada.
     * @throws TransactionException Si el ciclo no cierra o hay orientaciones mixtas.
     * @throws InvalidGeometryException Si el área resultante es cero o negativa.
     */
    fun createRoom(
        model: GeometryModel,
        wallIds: List<GeometryId>,
        name: String,
        layerId: LayerId? = null
    ): GeometryId {
        if (wallIds.size < 3) {
            throw TransactionException("Se necesitan al menos 3 paredes para una habitación")
        }

        // Verificar IDs no duplicados
        if (wallIds.toSet().size != wallIds.size) {
            throw TransactionException("Los IDs de paredes no pueden repetirse")
        }

        // Verificar todas las paredes existen y son WallElement
        val walls = wallIds.map { wallId ->
            model.get(wallId) as? WallElement
                ?: throw ElementNotFoundException(wallId)
        }

        // Verificar que forman un ciclo cerrado usando el trazador
        val vertexPosition: (GeometryId) -> Point2D = { id ->
            (model.get(id) as VertexElement).position
        }
        
        val outline = try {
            PlanGeometry.traceClosedLoop(walls, vertexPosition)
        } catch (e: InvalidGeometryException) {
            throw TransactionException(e.message ?: "Ciclo de paredes inválido")
        }

        // Verificar que el área es positiva
        val area = PlanGeometry.polygonAreaMm2(outline)
        if (area <= 0) {
            throw TransactionException("El contorno de la habitación tiene área cero")
        }

        val roomId = GeometryId.generate()
        val room = RoomElement(
            id = roomId,
            name = name,
            wallIds = wallIds,
            outline = outline,
            layerId = layerId
        )

        val tx = model.beginTransaction()
        tx.applyChange(room)
        tx.validateAll(emptyList(), listOf(::validatePlan))
        tx.commit(model)

        return roomId
    }

    /**
     * Valida la coherencia topológica y geométrica de un plano.
     *
     * Se llama como validador de dominio en las transacciones. Lanza
     * TransactionException con detalles si encuentra incoherencias.
     *
     * Verifica:
     * - Para cada vértice: existe y es VertexElement.
     * - Para cada pared: axis coincide exactamente con posiciones de vértices, longitud > 1e-6.
     * - Para cada hueco: pared existe, placement coincide con derivado.
     * - Para cada habitación: paredes existen, forman ciclo cerrado, outline es correcto, área > 0.
     */
    fun validatePlan(elements: Map<GeometryId, GeometryElement>) {
        for ((id, element) in elements) {
            when (element) {
                is VertexElement -> {
                    // Vértice válido por definición (position ya validado en init)
                }

                is WallElement -> {
                    // Verificar vértices existen
                    val startVertex = elements[element.startVertexId] as? VertexElement
                        ?: throw TransactionException(
                            "WallElement $id: vértice inicial ${element.startVertexId} no existe o no es VertexElement"
                        )
                    val endVertex = elements[element.endVertexId] as? VertexElement
                        ?: throw TransactionException(
                            "WallElement $id: vértice final ${element.endVertexId} no existe o no es VertexElement"
                        )

                    // Verificar axis coincide exactamente con posiciones de vértices
                    if (element.axis.start != startVertex.position) {
                        throw TransactionException(
                            "WallElement $id: axis.start (${element.axis.start}) no coincide con " +
                            "posición del vértice inicial (${startVertex.position})"
                        )
                    }
                    if (element.axis.end != endVertex.position) {
                        throw TransactionException(
                            "WallElement $id: axis.end (${element.axis.end}) no coincide con " +
                            "posición del vértice final (${endVertex.position})"
                        )
                    }

                    // Verificar espesor positivo
                    if (element.thicknessMm <= 0 || !element.thicknessMm.isFinite()) {
                        throw TransactionException(
                            "WallElement $id: espesor inválido (${element.thicknessMm})"
                        )
                    }

                    // Verificar altura positiva
                    if (element.heightMm <= 0 || !element.heightMm.isFinite()) {
                        throw TransactionException(
                            "WallElement $id: altura inválida (${element.heightMm})"
                        )
                    }
                    
                    // Verificar longitud positiva
                    if (element.axis.length <= GeometryTolerances.GEOMETRIC_EPSILON) {
                        throw TransactionException(
                            "WallElement $id: longitud del eje degenerada (${element.axis.length})"
                        )
                    }
                }

                is WallOpeningElement -> {
                    // Verificar pared existe
                    val wall = elements[element.wallId] as? WallElement
                        ?: throw TransactionException(
                            "WallOpeningElement $id: pared ${element.wallId} no existe o no es WallElement"
                        )

                    // Verificar placement coincide con derivado
                    val expectedSpan = PlanGeometry.openingSpan(wall, element.offsetFromStartMm, element.widthMm)
                    if (kotlin.math.abs(element.placement.start.x - expectedSpan.start.x) > GeometryTolerances.OUTLINE_EPSILON ||
                        kotlin.math.abs(element.placement.start.y - expectedSpan.start.y) > GeometryTolerances.OUTLINE_EPSILON ||
                        kotlin.math.abs(element.placement.end.x - expectedSpan.end.x) > GeometryTolerances.OUTLINE_EPSILON ||
                        kotlin.math.abs(element.placement.end.y - expectedSpan.end.y) > GeometryTolerances.OUTLINE_EPSILON) {
                        throw TransactionException(
                            "WallOpeningElement $id: placement no coincide con el span derivado de la pared"
                        )
                    }

                    // Verificar está dentro de la pared
                    if (!PlanGeometry.isWithinWall(wall, element)) {
                        throw TransactionException(
                            "WallOpeningElement $id: fuera de los límites de la pared ${element.wallId}"
                        )
                    }
                }

                is RoomElement -> {
                    // Verificar al menos 3 paredes
                    if (element.wallIds.size < 3) {
                        throw TransactionException(
                            "RoomElement $id: necesita al menos 3 paredes"
                        )
                    }

                    // Verificar paredes existen
                    val wallElements = element.wallIds.map { wallId ->
                        elements[wallId] as? WallElement
                            ?: throw TransactionException(
                                "RoomElement $id: pared $wallId no existe o no es WallElement"
                            )
                    }

                    // Verificar ciclo cerrado usando el trazador
                    val vertexPosition: (GeometryId) -> Point2D = { vid ->
                        val v = elements[vid] as? VertexElement
                        if (v == null) {
                            throw TransactionException("RoomElement $id: vértice $vid no existe")
                        }
                        v.position
                    }
                    
                    // Verificar ciclo cerrado y obtener el contorno derivado (una sola traza)
                    val derivedOutline = try {
                        PlanGeometry.traceClosedLoop(wallElements, vertexPosition)
                    } catch (e: InvalidGeometryException) {
                        throw TransactionException("RoomElement $id: ${e.message}")
                    }

                    if (derivedOutline.size != element.outline.size) {
                        throw TransactionException(
                            "RoomElement $id: outline de tamaño ${element.outline.size} vs esperado ${derivedOutline.size}"
                        )
                    }

                    for (i in derivedOutline.indices) {
                        if (kotlin.math.abs(derivedOutline[i].x - element.outline[i].x) > GeometryTolerances.OUTLINE_EPSILON ||
                            kotlin.math.abs(derivedOutline[i].y - element.outline[i].y) > GeometryTolerances.OUTLINE_EPSILON) {
                            throw TransactionException(
                                "RoomElement $id: outline no coincide con contorno derivado"
                            )
                        }
                    }

                    // Verificar área positiva
                    val area = PlanGeometry.polygonAreaMm2(element.outline)
                    if (area <= 0) {
                        throw TransactionException(
                            "RoomElement $id: área del contorno es cero"
                        )
                    }
                }

                is CircleElement -> {
                    if (!element.center.x.isFinite() || !element.center.y.isFinite()) {
                        throw TransactionException(
                            "CircleElement $id: centro no finito (${element.center})"
                        )
                    }
                    if (element.radiusMm <= 0 || !element.radiusMm.isFinite()) {
                        throw TransactionException(
                            "CircleElement $id: radio inválido (${element.radiusMm})"
                        )
                    }
                }

                // Elementos no topológicos y auxiliares: sin invariantes de plano.
                else -> Unit
            }
        }
        TopologyValidation.validate(elements)
    }

    /**
     * Publica en el modelo los cambios de una copia de trabajo dentro de una
     * única transacción validada. Si algo falla, el modelo queda intacto.
     */
    internal fun commitWorkingMap(
        model: GeometryModel,
        original: Map<GeometryId, GeometryElement>,
        working: Map<GeometryId, GeometryElement>
    ) {
        val tx = model.beginTransaction()
        try {
            for (id in original.keys) {
                if (!working.containsKey(id)) {
                    tx.applyRemoval(id)
                }
            }
            for ((id, element) in working) {
                if (original[id] != element) {
                    tx.applyChange(element)
                }
            }
            tx.validateAll(emptyList(), listOf(::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
    }

    private fun findVertexAtInSnapshot(
        snapshot: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): VertexElement? {
        return snapshot.values
            .filterIsInstance<VertexElement>()
            .filter { it.position.distanceTo(point) <= toleranceMm }
            .minWithOrNull(
                compareBy<VertexElement>(
                    { it.position.distanceTo(point) },
                    { it.id.value }
                )
            )
    }
}