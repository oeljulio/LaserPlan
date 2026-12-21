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
        toleranceMm: Double = DEFAULT_TOLERANCE,
        levelId: LevelId? = null
    ): VertexElement? {
        val vertices = model.snapshot()
            .entries
            .filter { it.value is VertexElement }
            .map { it.value as VertexElement }
            .filter { levelId == null || it.levelId == levelId }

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
        snapToleranceMm: Double = DEFAULT_TOLERANCE,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId {
        requireExistingLevel(model, levelId)
        if (thicknessMm <= 0 || !thicknessMm.isFinite()) {
            throw InvalidGeometryException("El espesor debe ser positivo y finito: $thicknessMm mm")
        }
        if (snapToleranceMm < 0) {
            throw InvalidGeometryException("La tolerancia de snap no puede ser negativa: $snapToleranceMm mm")
        }

        val snapshot = model.snapshot()

        // Resolver vértices: reutilizar uno existente o crear uno nuevo.
        val startVertex = findVertexAtInSnapshot(snapshot, start, snapToleranceMm, levelId)
        val startPos = startVertex?.position ?: start
        val startVertexId = startVertex?.id

        val endVertex = findVertexAtInSnapshot(snapshot, end, snapToleranceMm, levelId)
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

        val working = WorkingPlan(snapshot, levelId)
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
        layerId: LayerId? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId = createWallBetweenDetailed(
        model, start, end, thicknessMm, layerId, levelId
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
        layerId: LayerId? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): WallCreationResult {
        requireExistingLevel(model, levelId)
        if (thicknessMm <= 0 || !thicknessMm.isFinite()) {
            throw InvalidGeometryException("El espesor debe ser positivo y finito: $thicknessMm mm")
        }
        val snapshot = model.snapshot()
        val working = WorkingPlan(snapshot, levelId)
        val result = working.insertWall(start, end, thicknessMm, layerId)
        commitWorkingMap(model, snapshot, working.elements)
        return result
    }

    /**
     * Crea un rectángulo alineado a los ejes de forma atómica.
     *
     * En un plano vacío crea exactamente cuatro vértices compartidos y cuatro
     * paredes. Si alguna cara coincide total o parcialmente con paredes
     * existentes del mismo espesor, divide las paredes afectadas y reutiliza
     * los tramos cubiertos sin duplicar geometría; los tramos descubiertos se
     * crean como paredes nuevas. Las intersecciones con otras paredes se
     * resuelven en la misma transacción actualizando huecos y habitaciones.
     *
     * Si [createRoom] es true crea además una habitación con todos los tramos
     * del perímetro en la misma transacción. Rechaza dimensiones no mayores
     * que la tolerancia de identidad de vértice, vértices duplicados, espesores
     * incompatibles con paredes reutilizadas y rectángulos ya existentes por
     * completo sin geometría nueva.
     */
    fun createRectangle(
        model: GeometryModel,
        cornerA: Point2D,
        cornerB: Point2D,
        thicknessMm: Double,
        createRoom: Boolean = false,
        roomName: String = "Habitación",
        layerId: LayerId? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): RectangleResult {
        requireExistingLevel(model, levelId)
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
        val working = WorkingPlan(snapshot, levelId)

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
        val splitWallIds = LinkedHashSet<GeometryId>()
        var hasNewGeometry = false
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val inserted = working.insertWallReusingCollinear(
                start = WallAnchor.ExistingVertex(resolvedIds[i]),
                end = WallAnchor.ExistingVertex(resolvedIds[j]),
                thicknessMm = thicknessMm,
                layerId = layerId
            )
            wallIds.addAll(inserted.wallIds)
            splitWallIds.addAll(inserted.splitWallIds)
            if (inserted.wallIds.any { it !in inserted.reusedWallIds }) {
                hasNewGeometry = true
            }
        }
        if (!hasNewGeometry && splitWallIds.isEmpty()) {
            throw InvalidGeometryException(
                "El rectángulo ya existe completamente en el plano y no aporta geometría nueva"
            )
        }
        if (wallIds.toSet().size != wallIds.size) {
            throw InvalidGeometryException(
                "El perímetro del rectángulo contiene paredes duplicadas"
            )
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
                layerId = layerId,
                number = RoomNaming.nextAvailableNumber(working.elements, levelId),
                levelId = levelId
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
     * actualizando huecos, habitaciones y anclas de cota de forma atómica.
     *
     * Rechaza puntos fuera de la pared, divisiones demasiado próximas a los
     * extremos y cortes que atraviesen un hueco. Las anclas de pared se migran
     * al tramo que conserva su punto físico; si el ancla cae exactamente en el
     * corte no se reasigna y queda huérfana.
     */
    fun splitWall(
        model: GeometryModel,
        wallId: GeometryId,
        point: Point2D
    ): SplitResult {
        val snapshot = model.snapshot()
        val wallElement = snapshot[wallId] as? WallElement
            ?: throw ElementNotFoundException(wallId)
        val working = WorkingPlan(snapshot, wallElement.levelId)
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
     * Invierte el eje de una pared existente conservando su identidad y la
     * posición física de huecos, habitaciones y anclas de cota.
     *
     * La operación es atómica: se ejecuta sobre una copia de trabajo y se
     * publica en una única transacción validada con [validatePlan]. Si algo
     * falla, el modelo y su revisión permanecen intactos.
     */
    fun reverseWall(
        model: GeometryModel,
        wallId: GeometryId
    ): WallElement {
        val snapshot = model.snapshot()
        val wallElement = snapshot[wallId] as? WallElement
            ?: throw ElementNotFoundException(wallId)
        val working = WorkingPlan(snapshot, wallElement.levelId)
        val reversed = working.reverseWall(wallId)
        commitWorkingMap(model, snapshot, working.elements)
        return reversed
    }

    /**
     * Crea un segmento geométrico independiente y no topológico.
     *
     * Pertenece a la geometría libre de Dibujar: no crea paredes, vértices
     * topológicos ni participa en RAW_UNION.
     */
    fun createSegment(
        model: GeometryModel,
        start: Point2D,
        end: Point2D,
        layerId: LayerId? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId {
        requireExistingLevel(model, levelId)
        if (!start.x.isFinite() || !start.y.isFinite() ||
            !end.x.isFinite() || !end.y.isFinite()
        ) {
            throw InvalidGeometryException("La línea debe tener coordenadas finitas")
        }
        if (start.distanceTo(end) <= GeometryTolerances.VERTEX_IDENTITY_MM) {
            throw InvalidGeometryException(
                "La línea debe tener longitud mayor que ${GeometryTolerances.VERTEX_IDENTITY_MM} mm"
            )
        }
        val segmentId = GeometryId.generate()
        val tx = model.beginTransaction()
        try {
            tx.applyChange(SegmentElement(segmentId, Segment(start, end), layerId = layerId, levelId = levelId))
            tx.validateAll(emptyList(), listOf(::validatePlan))
            tx.commit(model)
            return segmentId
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
     * Crea un rectángulo geométrico independiente y no topológico a partir de
     * dos esquinas opuestas.
     *
     * Pertenece a la geometría libre de Dibujar: nunca crea `WallElement`,
     * vértices topológicos, habitaciones ni participa en RAW_UNION.
     */
    fun createGeometricRectangle(
        model: GeometryModel,
        cornerA: Point2D,
        cornerB: Point2D,
        layerId: LayerId? = null,
        fill: FillStyle? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId {
        requireExistingLevel(model, levelId)
        val width = kotlin.math.abs(cornerB.x - cornerA.x)
        val height = kotlin.math.abs(cornerB.y - cornerA.y)
        if (width <= GeometryTolerances.VERTEX_IDENTITY_MM ||
            height <= GeometryTolerances.VERTEX_IDENTITY_MM
        ) {
            throw InvalidGeometryException(
                "El rectángulo geométrico es degenerado: ancho=$width mm, alto=$height mm"
            )
        }
        val rectangleId = GeometryId.generate()
        val tx = model.beginTransaction()
        try {
            tx.applyChange(
                RectangleElement(
                    id = rectangleId,
                    cornerA = cornerA,
                    cornerB = cornerB,
                    layerId = layerId,
                    fill = fill,
                    levelId = levelId
                )
            )
            tx.validateAll(emptyList(), listOf(::validatePlan))
            tx.commit(model)
            return rectangleId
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
     * Crea un círculo independiente y no topológico.
     */
    fun createCircle(
        model: GeometryModel,
        center: Point2D,
        radiusMm: Double,
        layerId: LayerId? = null,
        fill: FillStyle? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId {
        requireExistingLevel(model, levelId)
        if (radiusMm <= 0 || !radiusMm.isFinite()) {
            throw InvalidGeometryException("El radio debe ser positivo y finito: $radiusMm mm")
        }
        val circleId = GeometryId.generate()
        val tx = model.beginTransaction()
        try {
            tx.applyChange(
                CircleElement(
                    id = circleId,
                    center = center,
                    radiusMm = radiusMm,
                    layerId = layerId,
                    fill = fill,
                    levelId = levelId
                )
            )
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
     * @param frameDepthMm Marco de ventana opcional (obligatorio en ventanas nuevas).
     * @param doorConfig Configuración de puerta opcional; las puertas nuevas usan
     *   `DoorConfig.DEFAULT` (START/LEFT) si se omite. Prohibida en ventanas/pasos.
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
        layerId: LayerId? = null,
        frameDepthMm: Double? = null,
        doorConfig: DoorConfig? = null
    ): GeometryId {
        val wall = model.get(wallId) as? WallElement
            ?: throw ElementNotFoundException(wallId)
        if (ElementStylePolicy.isEffectivelyLocked(wall, model.snapshotLayers())) {
            throw InvalidGeometryException(
                "No se puede añadir un hueco a la pared $wallId: su capa ${wall.layerId} está bloqueada"
            )
        }

        if (offsetFromStartMm < 0 || !offsetFromStartMm.isFinite()) {
            throw InvalidGeometryException("El offset debe ser no negativo y finito: $offsetFromStartMm mm")
        }

        if (widthMm <= 0 || !widthMm.isFinite()) {
            throw InvalidGeometryException("El ancho debe ser positivo y finito: $widthMm mm")
        }

        if (heightMm <= 0 || !heightMm.isFinite()) {
            throw InvalidGeometryException("La altura debe ser positiva y finita: $heightMm mm")
        }

        if (type == OpeningType.WINDOW && frameDepthMm == null) {
            throw InvalidGeometryException(
                "Las ventanas nuevas requieren un marco válido (frameDepthMm): " +
                    "no se asigna un valor por defecto ni se deriva proporcionalmente"
            )
        }
        if (type != OpeningType.WINDOW && frameDepthMm != null) {
            throw InvalidGeometryException(
                "Solo las ventanas pueden tener marco (frameDepthMm=$frameDepthMm mm)"
            )
        }
        if (frameDepthMm != null) {
            val maxFrame = wall.thicknessMm / 2.0
            if (!frameDepthMm.isFinite() || frameDepthMm <= 0.0 ||
                frameDepthMm >= maxFrame
            ) {
                throw InvalidGeometryException(
                    "Hueco en pared $wallId: profundidad de marco inválida " +
                        "($frameDepthMm mm); debe cumplir 0 < frameDepthMm < " +
                        "espesor/2 ($maxFrame mm)"
                )
            }
        }

        if (type != OpeningType.DOOR && doorConfig != null) {
            throw InvalidGeometryException(
                "Solo las puertas pueden tener configuración de bisagra y giro " +
                    "(DoorConfig=$doorConfig)"
            )
        }
        // D-B1/F6.5.1.2: puerta nueva por defecto START/LEFT.
        val effectiveDoorConfig = if (type == OpeningType.DOOR) {
            doorConfig ?: DoorConfig.DEFAULT
        } else {
            null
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
            layerId = layerId,
            levelId = wall.levelId,
            frameDepthMm = frameDepthMm,
            doorConfig = effectiveDoorConfig
        )

        // Comprobación temprana de integridad (marco y D-H1) con mensaje claro;
        // la transacción vuelve a validar de forma autoritativa.
        val existingOnWall = model.snapshot().values
            .filterIsInstance<WallOpeningElement>()
            .filter { it.wallId == wallId }
        OpeningValidation.validateNewOpening(wall, existingOnWall, opening)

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
        layerId: LayerId? = null,
        number: String? = null
    ): GeometryId {
        if (wallIds.size < 3) {
            throw TransactionException("Se necesitan al menos 3 paredes para una habitación")
        }

        // Verificar IDs no duplicados
        if (wallIds.toSet().size != wallIds.size) {
            throw TransactionException("Los IDs de paredes no pueden repetirse")
        }

        // Verificar todas las paredes existen, son WallElement y del mismo nivel
        val walls = wallIds.map { wallId ->
            model.get(wallId) as? WallElement
                ?: throw ElementNotFoundException(wallId)
        }
        val roomLevelId = walls.first().levelId
        if (walls.any { it.levelId != roomLevelId }) {
            throw InvalidGeometryException(
                "Las paredes de una habitación deben pertenecer al mismo nivel"
            )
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
        val snapshot = model.snapshot()
        val finalNumber = if (number.isNullOrBlank()) {
            RoomNaming.nextAvailableNumber(snapshot, roomLevelId)
        } else {
            RoomNaming.normalizeNumber(number)
        }
        if (finalNumber.isBlank()) {
            throw InvalidGeometryException("El número de la habitación no puede estar vacío")
        }
        if (RoomNaming.isNumberUsed(snapshot, finalNumber, levelId = roomLevelId)) {
            throw InvalidGeometryException("El número de habitación '$finalNumber' ya está en uso")
        }
        if (name.isBlank()) {
            throw InvalidGeometryException("El nombre de la habitación no puede estar vacío")
        }

        val roomId = GeometryId.generate()
        val room = RoomElement(
            id = roomId,
            name = name.trim(),
            wallIds = wallIds,
            outline = outline,
            layerId = layerId,
            number = finalNumber,
            levelId = roomLevelId
        )

        val tx = model.beginTransaction()
        tx.applyChange(room)
        tx.validateAll(emptyList(), listOf(::validatePlan))
        tx.commit(model)

        return roomId
    }

    /**
     * Devuelve la cara topológica cerrada que contiene estrictamente [point]
     * como candidata a habitación, sin modificar el modelo.
     *
     * Rechaza puntos exteriores, sobre paredes, en caras abiertas, no simples,
     * ambiguas o ya ocupadas por una habitación existente.
     */
    fun previewRoomAt(
        model: GeometryModel,
        point: Point2D,
        levelId: LevelId = LevelId.DEFAULT
    ): RoomFaceCandidate = RoomFaceFinder.find(
        model.snapshot().filterValues { it.levelId == levelId },
        point
    )

    /**
     * Crea una habitación a partir de un toque interior en [point],
     * detectando la cara topológica cerrada exacta que lo contiene.
     *
     * Si [number] o [name] quedan vacíos se asignan automáticamente el
     * siguiente número disponible ("001", "002", ...) y un nombre
     * "Área N" libre. La operación es atómica, valida el plano completo y
     * conserva las paredes compartidas sin duplicar geometría.
     */
    fun createRoomFromPoint(
        model: GeometryModel,
        point: Point2D,
        number: String = "",
        name: String = "",
        layerId: LayerId? = null,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId {
        requireExistingLevel(model, levelId)
        val tx = model.beginTransaction()
        try {
            val snapshot = tx.preview()
            val levelSnapshot = snapshot.filterValues { it.levelId == levelId }
            val candidate = RoomFaceFinder.find(levelSnapshot, point)
            val finalNumber = if (number.isBlank()) {
                RoomNaming.nextAvailableNumber(snapshot, levelId)
            } else {
                RoomNaming.normalizeNumber(number)
            }
            if (finalNumber.isBlank()) {
                throw InvalidGeometryException("El número de la habitación no puede estar vacío")
            }
            if (RoomNaming.isNumberUsed(snapshot, finalNumber, levelId = levelId)) {
                throw InvalidGeometryException("El número de habitación '$finalNumber' ya está en uso")
            }
            val finalName = if (name.isBlank()) {
                RoomNaming.defaultNameForNumber(snapshot, finalNumber, levelId = levelId)
            } else {
                name.trim()
            }
            if (finalName.isBlank()) {
                throw InvalidGeometryException("El nombre de la habitación no puede estar vacío")
            }
            val roomId = GeometryId.generate()
            val room = RoomElement(
                id = roomId,
                name = finalName,
                wallIds = candidate.wallIds,
                outline = candidate.outline,
                layerId = layerId,
                number = finalNumber,
                levelId = levelId
            )
            tx.applyChange(room)
            tx.validateAll(emptyList(), listOf(::validatePlan))
            tx.commit(model)
            return roomId
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por el fallo de validación.
            }
            throw e
        }
    }

    /**
     * Actualiza de forma atómica número y nombre de una habitación existente,
     * conservando su identidad, paredes, contorno y propiedades derivadas.
     */
    fun updateRoom(
        model: GeometryModel,
        roomId: GeometryId,
        number: String,
        name: String
    ): RoomElement {
        val snapshot = model.snapshot()
        val room = snapshot[roomId] as? RoomElement
            ?: throw ElementNotFoundException(roomId)
        val normalizedNumber = RoomNaming.normalizeNumber(number)
        if (normalizedNumber.isBlank()) {
            throw InvalidGeometryException("El número de la habitación no puede estar vacío")
        }
        if (RoomNaming.isNumberUsed(snapshot, normalizedNumber, excludingRoomId = roomId, levelId = room.levelId)) {
            throw InvalidGeometryException(
                "El número de habitación '$normalizedNumber' ya está en uso"
            )
        }
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            throw InvalidGeometryException("El nombre de la habitación no puede estar vacío")
        }
        val updated = room.copy(number = normalizedNumber, name = trimmedName)
        if (updated == room) return room
        val tx = model.beginTransaction()
        try {
            tx.applyChange(updated)
            tx.validateAll(emptyList(), listOf(::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por el fallo de validación.
            }
            throw e
        }
        return updated
    }

    /**
     * Listado derivado de habitaciones, ordenado por número visible, nombre e
     * identidad. Preparado para superficies, perímetros y exportación futura.
     */
    fun roomListings(
        elements: Map<GeometryId, GeometryElement>
    ): List<RoomListing> = elements.values
        .filterIsInstance<RoomElement>()
        .map { it.listing() }
        .sortedWith(
            compareBy<RoomListing>(
                { it.number },
                { it.name },
                { it.roomId.value }
            )
        )

    /**
     * Elimina una habitación sin eliminar sus paredes ni modificar otras
     * habitaciones. La operación es atómica y reversible mediante el delta
     * transaccional.
     */
    fun deleteRoom(model: GeometryModel, roomId: GeometryId) {
        val snapshot = model.snapshot()
        snapshot[roomId] as? RoomElement ?: throw ElementNotFoundException(roomId)
        val tx = model.beginTransaction()
        try {
            tx.applyRemoval(roomId)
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

    /**
     * Elimina una pared de forma atómica.
     *
     * - Si ninguna habitación referencia la pared, se eliminan en cascada sus
     *   huecos y los vértices extremos que queden sin referencia.
     * - Si una única habitación la referencia, la habitación vecina amplía su
     *   contorno al espacio libre y cerrado situado al otro lado de la pared,
     *   siempre que la cara adyacente sea acotada, simple y no esté ocupada
     *   por otra habitación. La ampliación actualiza `wallIds`, contorno y
     *   área en la misma transacción.
     * - Si la pared separa dos o más habitaciones o la ampliación no es
     *   inequívoca/segura, se rechaza toda la operación sin modificar el
     *   modelo.
     */
    fun deleteWall(model: GeometryModel, wallId: GeometryId) {
        val snapshot = model.snapshot()
        val wall = snapshot[wallId] as? WallElement
            ?: throw ElementNotFoundException(wallId)
        val referencingRooms = snapshot.values
            .filterIsInstance<RoomElement>()
            .filter { wallId in it.wallIds }
            .sortedBy { it.id.value }
        if (referencingRooms.size > 1) {
            throw InvalidGeometryException(
                "No se puede eliminar la pared $wallId: separa ${referencingRooms.size} habitaciones " +
                    "y la ampliación no es inequívoca"
            )
        }
        val expandedRoom = if (referencingRooms.size == 1) {
            expandRoomAcrossDeletedWall(
                snapshot.filterValues { it.levelId == wall.levelId },
                wall,
                referencingRooms.single()
            )
        } else {
            null
        }

        val working = LinkedHashMap(snapshot)
        if (expandedRoom != null) {
            working[expandedRoom.id] = expandedRoom
        }
        val openingIds = snapshot.values
            .filterIsInstance<WallOpeningElement>()
            .filter { it.wallId == wallId }
            .map { it.id }
        for (openingId in openingIds) {
            working.remove(openingId)
        }
        working.remove(wallId)
        val remainingWalls = working.values.filterIsInstance<WallElement>()
            .filter { it.levelId == wall.levelId }
        val orphanVertexIds = listOf(wall.startVertexId, wall.endVertexId)
            .distinct()
            .filter { vertexId ->
                snapshot[vertexId] is VertexElement &&
                    remainingWalls.none {
                        it.startVertexId == vertexId || it.endVertexId == vertexId
                    }
            }
        for (vertexId in orphanVertexIds) {
            working.remove(vertexId)
        }
        commitWorkingMap(model, snapshot, working)
    }

    private fun expandRoomAcrossDeletedWall(
        elements: Map<GeometryId, GeometryElement>,
        wall: WallElement,
        room: RoomElement
    ): RoomElement {
        val vertexPosition: (GeometryId) -> Point2D = { id ->
            (elements[id] as? VertexElement)?.position
                ?: throw InvalidGeometryException("Vértice inexistente: $id")
        }
        val roomInteriorPoint = interiorPointOf(room.outline)
            ?: throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: no se pudo determinar un punto interior"
            )
        val faces = PlanarFaceTraversal.faces(elements)
        val facesWithWall = faces.filter { face -> wall.id in face.wallIds }
        fun faceStrictlyContains(face: PlanarFaceLoop, point: Point2D): Boolean {
            val points = face.pointVertices.map(vertexPosition)
            if (!PlanGeometry.polygonContains(points, point)) return false
            return points.indices.none { i ->
                val a = points[i]
                val b = points[(i + 1) % points.size]
                PlanGeometry.distancePointToSegment(point, Segment(a, b)) <=
                    GeometryTolerances.GEOMETRIC_EPSILON
            }
        }
        val bCandidates = facesWithWall.filter { face -> faceStrictlyContains(face, roomInteriorPoint) }
        if (bCandidates.size != 1) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id} tras eliminar la pared $wall.id: " +
                    "no se identificó de forma única su cara adyacente"
            )
        }
        val loopB = bCandidates.single()
        val areaTolerance = maxOf(1e-3, room.areaMm2() * 1e-9)
        if (kotlin.math.abs(loopB.signedAreaMm2 - room.areaMm2()) > areaTolerance) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: la geometría de su cara no coincide con la habitación"
            )
        }
        val wallOccurrences = loopB.edges.count { it.wallId == wall.id }
        val bWallIdx = loopB.edges.indexOfFirst { it.wallId == wall.id }
        if (bWallIdx < 0 || wallOccurrences != 1) {
            throw InvalidGeometryException(
                "La cara de la habitación ${room.id} no contiene la pared $wall.id de forma inequívoca"
            )
        }
        val bEdge = loopB.edges[bWallIdx]
        val otherEdgeOccurrences = faces.filter { face ->
            face.edges.any {
                it.wallId == wall.id &&
                    it.fromVertexId == bEdge.toVertexId &&
                    it.toVertexId == bEdge.fromVertexId
            }
        }
        if (otherEdgeOccurrences.size != 1) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: la pared $wall.id no tiene una " +
                    "cara libre única al otro lado"
            )
        }
        val loopOther = otherEdgeOccurrences.single()
        if (loopOther === loopB) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: la pared $wall.id no separa dos caras cerradas"
            )
        }
        if (loopOther.edges.map { it.wallId }.toSet().size != loopOther.edges.size) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: la cara adyacente contiene paredes repetidas"
            )
        }
        if (loopOther.pointVertices.toSet().size != loopOther.pointVertices.size) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: la cara adyacente no es simple"
            )
        }
        if (loopOther.signedAreaMm2 <= GeometryTolerances.GEOMETRIC_EPSILON) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: el espacio al otro lado no es " +
                    "un recinto cerrado"
            )
        }
        val otherPoints = loopOther.pointVertices.map(vertexPosition)
        if (!PlanGeometry.isSimplePolygon(otherPoints)) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: el espacio adyacente no es un polígono simple"
            )
        }
        val interiorPoint = interiorPointOf(otherPoints)
            ?: throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: no se pudo verificar el espacio libre"
            )
        fun strictlyInsideFace(point: Point2D): Boolean {
            if (!PlanGeometry.polygonContains(otherPoints, point)) return false
            return otherPoints.indices.none { i ->
                val a = otherPoints[i]
                val b = otherPoints[(i + 1) % otherPoints.size]
                PlanGeometry.distancePointToSegment(point, Segment(a, b)) <=
                    GeometryTolerances.GEOMETRIC_EPSILON
            }
        }
        val occupiedByOtherRoom = elements.values
            .filterIsInstance<RoomElement>()
            .filter { it.id != room.id }
            .any { other ->
                PlanGeometry.polygonContains(other.outline, interiorPoint) ||
                    other.outline.any { vertex -> strictlyInsideFace(vertex) }
            }
        if (occupiedByOtherRoom) {
            throw InvalidGeometryException(
                "No se puede ampliar la habitación ${room.id}: el espacio adyacente está ocupado por otra habitación"
            )
        }

        val pathB = ArrayList<GeometryId>()
        for (offset in 1 until loopB.edges.size) {
            pathB.add(loopB.edges[(bWallIdx + offset) % loopB.edges.size].wallId)
        }
        val otherWallIdx = loopOther.edges.indexOfFirst {
            it.wallId == wall.id &&
                it.fromVertexId == bEdge.toVertexId &&
                it.toVertexId == bEdge.fromVertexId
        }
        if (otherWallIdx < 0) {
            throw InvalidGeometryException(
                "No se pudo orientar la ampliación de la habitación ${room.id}"
            )
        }
        val pathOther = ArrayList<GeometryId>()
        for (offset in 1 until loopOther.edges.size) {
            pathOther.add(loopOther.edges[(otherWallIdx + offset) % loopOther.edges.size].wallId)
        }
        val newWallIds = pathB + pathOther
        if (newWallIds.size < 3 || newWallIds.toSet().size != newWallIds.size) {
            throw InvalidGeometryException(
                "La ampliación de la habitación ${room.id} produciría un contorno inválido o duplicado"
            )
        }
        val newWalls = newWallIds.map { id ->
            elements[id] as? WallElement
                ?: throw InvalidGeometryException(
                    "La ampliación de la habitación ${room.id} referencia una pared inexistente: $id"
                )
        }
        val newOutline = try {
            PlanGeometry.traceClosedLoop(newWalls, vertexPosition)
        } catch (e: InvalidGeometryException) {
            throw InvalidGeometryException(
                "No se pudo formar el nuevo contorno de la habitación ${room.id}: ${e.message}"
            )
        }
        if (!PlanGeometry.isSimplePolygon(newOutline)) {
            throw InvalidGeometryException(
                "El nuevo contorno de la habitación ${room.id} no es un polígono simple"
            )
        }
        val newArea = PlanGeometry.polygonAreaMm2(newOutline)
        if (newArea <= room.areaMm2() + GeometryTolerances.GEOMETRIC_EPSILON) {
            throw InvalidGeometryException(
                "La ampliación de la habitación ${room.id} no aporta área nueva"
            )
        }
        return room.copy(wallIds = newWallIds, outline = newOutline)
    }

    private fun interiorPointOf(points: List<Point2D>): Point2D? {
        if (points.size < 3) return null
        var twiceArea = 0.0
        var cx = 0.0
        var cy = 0.0
        for (i in points.indices) {
            val j = (i + 1) % points.size
            val cross = points[i].x * points[j].y - points[j].x * points[i].y
            twiceArea += cross
            cx += (points[i].x + points[j].x) * cross
            cy += (points[i].y + points[j].y) * cross
        }
        if (kotlin.math.abs(twiceArea) <= GeometryTolerances.GEOMETRIC_EPSILON) return null
        val centroid = Point2D(cx / (3.0 * twiceArea), cy / (3.0 * twiceArea))
        val isCounterClockwise = twiceArea > 0.0
        fun strictlyInside(p: Point2D): Boolean {
            if (!PlanGeometry.polygonContains(points, p)) return false
            // Evita aceptar un punto sobre el borde del polígono.
            return points.indices.none { i ->
                val a = points[i]
                val b = points[(i + 1) % points.size]
                PlanGeometry.distancePointToSegment(p, Segment(a, b)) <=
                    GeometryTolerances.GEOMETRIC_EPSILON
            }
        }
        if (strictlyInside(centroid)) return centroid
        // Respaldo para polígonos cóncavos: punto interior junto al lado
        // con orientación conocida (el recorrido de la cara es CCW).
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = kotlin.math.hypot(dx, dy)
            if (len <= GeometryTolerances.GEOMETRIC_EPSILON) continue
            val nx = if (isCounterClockwise) -dy / len else dy / len
            val ny = if (isCounterClockwise) dx / len else -dx / len
            val step = minOf(1.0, len * 0.01)
            val probe = Point2D(
                (a.x + b.x) / 2.0 + nx * step,
                (a.y + b.y) / 2.0 + ny * step
            )
            if (strictlyInside(probe)) return probe
        }
        return null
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
    fun validatePlan(
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>
    ) {
        LevelPlan.validateLevels(levels)
        for ((id, element) in elements) {
            if (!levels.containsKey(element.levelId)) {
                throw TransactionException(
                    "Elemento $id: referencia a nivel inexistente ${element.levelId}"
                )
            }
        }
        validatePlan(elements)
    }

    /**
     * Validación completa incluyendo catálogos de niveles, capas y materiales
     * y todas sus referencias. Es la ruta autoritativa de transacciones y
     * persistencia.
     */
    fun validatePlan(
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>,
        layers: Map<LayerId, LayerElement>,
        materials: Map<MaterialId, MaterialElement>
    ) {
        LevelPlan.validateLevels(levels)
        LayerPlan.validateLayers(layers)
        MaterialPlan.validateMaterials(materials)
        for ((id, element) in elements) {
            if (!levels.containsKey(element.levelId)) {
                throw TransactionException(
                    "Elemento $id: referencia a nivel inexistente ${element.levelId}"
                )
            }
        }
        LevelPlan.validateElementLevelReferences(elements, levels)
        LayerPlan.validateElementLayerReferences(elements, layers)
        MaterialPlan.validateElementMaterialReferences(elements, materials)
        validatePlan(elements)
    }

    fun validatePlan(elements: Map<GeometryId, GeometryElement>) {
        LevelPlan.validateCrossLevelReferences(elements)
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

                is SegmentElement -> {
                    if (!element.segment.start.x.isFinite() || !element.segment.start.y.isFinite() ||
                        !element.segment.end.x.isFinite() || !element.segment.end.y.isFinite()
                    ) {
                        throw TransactionException(
                            "SegmentElement $id: coordenadas no finitas"
                        )
                    }
                    if (element.segment.length <= 0.0) {
                        throw TransactionException(
                            "SegmentElement $id: longitud no positiva"
                        )
                    }
                }

                is RectangleElement -> {
                    if (!element.cornerA.x.isFinite() || !element.cornerA.y.isFinite() ||
                        !element.cornerB.x.isFinite() || !element.cornerB.y.isFinite()
                    ) {
                        throw TransactionException(
                            "RectangleElement $id: coordenadas no finitas"
                        )
                    }
                    if (element.areaMm2() <= GeometryTolerances.GEOMETRIC_EPSILON) {
                        throw TransactionException(
                            "RectangleElement $id: área degenerada"
                        )
                    }
                }

                // Elementos no topológicos y auxiliares: sin invariantes de plano.
                is DimensionElement -> {
                    // DimensionElement validation is handled by DimensionValidation.validate()
                    // to detect duplicates and inconsistent anchor references.
                }
                else -> Unit
            }
        }

        // Validar cotas (detectar duplicados, anclas inválidas)
        DimensionValidation.validate(elements)

        // Validar huecos (D-H1 solapes/contigüidad y D-V1/T3 marco de ventana).
        OpeningValidation.validate(elements)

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

    private fun requireExistingLevel(model: GeometryModel, levelId: LevelId) {
        if (!model.containsLevel(levelId)) {
            throw InvalidGeometryException(
                "El nivel $levelId no existe en el proyecto"
            )
        }
    }

    private fun findVertexAtInSnapshot(
        snapshot: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double,
        levelId: LevelId? = null
    ): VertexElement? {
        return snapshot.values
            .filterIsInstance<VertexElement>()
            .filter { levelId == null || it.levelId == levelId }
            .filter { it.position.distanceTo(point) <= toleranceMm }
            .minWithOrNull(
                compareBy<VertexElement>(
                    { it.position.distanceTo(point) },
                    { it.id.value }
                )
            )
    }
}