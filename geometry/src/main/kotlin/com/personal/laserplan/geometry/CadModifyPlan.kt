package com.personal.laserplan.geometry

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Extremo de un elemento lineal usado por las operaciones de modificación.
 */
enum class LinearEndpoint {
    START,
    END
}

/**
 * Operaciones CAD F6.4 de modificación sobre paredes y segmentos.
 *
 * - Recortar acorta una pared o segmento hasta la intersección real con la
 *   arista de corte, alejando el extremo situado en el lado indicado por
 *   [pickPoint].
 * - Alargar prolonga el extremo indicado hasta la intersección con la arista
 *   de corte.
 * - Desfase crea una copia paralela de pared o segmento a una distancia
 *   firmada (positiva a la izquierda del eje, negativa a la derecha).
 *
 * Todas las operaciones son atómicas, validan el plano completo y rechazan
 * cualquier resultado que afecte huecos, habitaciones, anclas de cota o capas
 * bloqueadas de forma inválida. No resuelven automáticamente intersecciones
 * nuevas: si [FloorPlan.validatePlan] las detecta, se revierte todo.
 */
object CadModifyPlan {

    private val eps get() = GeometryTolerances.GEOMETRIC_EPSILON
    private val identityTol get() = GeometryTolerances.VERTEX_IDENTITY_MM

    /**
     * Recorta [targetId] hasta la intersección con [cutterId], eliminando el
     * lado de [targetId] donde se encuentre [pickPoint].
     */
    fun trim(
        model: GeometryModel,
        targetId: GeometryId,
        cutterId: GeometryId,
        pickPoint: Point2D
    ): GeometryId {
        if (!pickPoint.x.isFinite() || !pickPoint.y.isFinite()) {
            throw InvalidGeometryException("El punto de recorte debe ser finito")
        }
        val snapshot = model.snapshot()
        val layers = model.snapshotLayers()
        val target = requireLinearTarget(snapshot, targetId, layers, requireEditable = true)
        val cutter = requireLinearTarget(snapshot, cutterId, layers, requireEditable = false)
        if (target.id == cutter.id) {
            throw InvalidGeometryException(
                "La arista de corte debe ser distinta del elemento a recortar"
            )
        }
        if (target.levelId != cutter.levelId) {
            throw InvalidGeometryException(
                "El elemento y la arista de corte deben pertenecer al mismo nivel"
            )
        }
        if (!target.isWall) {
            // Segmento: operación no topológica directa contra pared o segmento.
            return trimSegment(model, snapshot, target, cutter, pickPoint)
        }
        return trimWall(model, snapshot, target, cutter, pickPoint)
    }

    /**
     * Alarga [targetId] por [endpoint] hasta la intersección con [cutterId].
     */
    fun extend(
        model: GeometryModel,
        targetId: GeometryId,
        cutterId: GeometryId,
        endpoint: LinearEndpoint
    ): GeometryId {
        val snapshot = model.snapshot()
        val layers = model.snapshotLayers()
        val target = requireLinearTarget(snapshot, targetId, layers, requireEditable = true)
        val cutter = requireLinearTarget(snapshot, cutterId, layers, requireEditable = false)
        if (target.id == cutter.id) {
            throw InvalidGeometryException(
                "La arista de corte debe ser distinta del elemento a alargar"
            )
        }
        if (target.levelId != cutter.levelId) {
            throw InvalidGeometryException(
                "El elemento y la arista de corte deben pertenecer al mismo nivel"
            )
        }
        val intersection = PlanGeometry.lineIntersection(target.segment, cutter.segment)
            ?: throw InvalidGeometryException(
                "No hay intersección entre la prolongación y la arista de corte"
            )
        if (!PlanGeometry.pointOnSegment(cutter.segment, intersection)) {
            throw InvalidGeometryException(
                "La intersección no cae dentro de la arista de corte"
            )
        }
        val length = target.segment.length
        val t = projectScalar(target.segment, intersection)
        val extension = when (endpoint) {
            LinearEndpoint.END -> {
                if (t <= length + identityTol) {
                    throw InvalidGeometryException(
                        "La intersección no está más allá del extremo final"
                    )
                }
                t - length
            }
            LinearEndpoint.START -> {
                if (t >= -identityTol) {
                    throw InvalidGeometryException(
                        "La intersección no está más allá del extremo inicial"
                    )
                }
                -t
            }
        }
        if (extension <= eps) {
            throw InvalidGeometryException("La prolongación no aporta longitud útil")
        }
        if (!target.isWall) {
            val current = snapshot.getValue(targetId) as SegmentElement
            val newSegment = when (endpoint) {
                LinearEndpoint.START -> Segment(intersection, current.segment.end)
                LinearEndpoint.END -> Segment(current.segment.start, intersection)
            }
            if (newSegment.length <= eps) {
                throw InvalidGeometryException("El segmento alargado sería degenerado")
            }
            val working = LinkedHashMap(snapshot)
            working[targetId] = current.copy(segment = newSegment)
            verifyPreviouslyOkDimensions(snapshot, working)
            FloorPlan.commitWorkingMap(model, snapshot, working)
            return targetId
        }
        return extendWall(
            model = model,
            snapshot = snapshot,
            wall = snapshot.getValue(targetId) as WallElement,
            cutter = cutter,
            intersection = intersection,
            extension = extension,
            endpoint = endpoint
        )
    }

    /**
     * Crea una copia paralela de [targetId] desplazada [distanceMm] hacia la
     * izquierda si es positiva o hacia la derecha si es negativa.
     *
     * La pared original no se modifica y la nueva pared no hereda huecos;
     * conserva espesor, altura, capa, visibilidad, nivel y material.
     */
    fun offset(
        model: GeometryModel,
        targetId: GeometryId,
        distanceMm: Double
    ): GeometryId {
        if (!distanceMm.isFinite()) {
            throw InvalidGeometryException("La distancia de desfase debe ser finita")
        }
        if (abs(distanceMm) <= eps) {
            throw InvalidGeometryException("La distancia de desfase no puede ser cero")
        }
        val snapshot = model.snapshot()
        val layers = model.snapshotLayers()
        val target = requireLinearTarget(snapshot, targetId, layers, requireEditable = true)
        val directionX: Double
        val directionY: Double
        val segment = target.segment
        val length = segment.length
        if (length <= eps) {
            throw InvalidGeometryException("El elemento a desfasar es degenerado")
        }
        directionX = (segment.end.x - segment.start.x) / length
        directionY = (segment.end.y - segment.start.y) / length
        val normalX = -directionY
        val normalY = directionX
        val newStart = Point2D(
            segment.start.x + normalX * distanceMm,
            segment.start.y + normalY * distanceMm
        )
        val newEnd = Point2D(
            segment.end.x + normalX * distanceMm,
            segment.end.y + normalY * distanceMm
        )
        val working = LinkedHashMap(snapshot)
        if (!target.isWall) {
            val current = snapshot.getValue(targetId) as SegmentElement
            val newId = GeometryId.generate()
            val newSegment = Segment(newStart, newEnd)
            if (newSegment.length <= eps) {
                throw InvalidGeometryException("El segmento desfasado sería degenerado")
            }
            working[newId] = current.copy(
                id = newId,
                segment = newSegment
            )
            verifyPreviouslyOkDimensions(snapshot, working)
            FloorPlan.commitWorkingMap(model, snapshot, working)
            return newId
        }
        val wall = snapshot.getValue(targetId) as WallElement
        val newStartVertexId = GeometryId.generate()
        val newEndVertexId = GeometryId.generate()
        val newAxis = Segment(newStart, newEnd)
        if (newAxis.length <= eps) {
            throw InvalidGeometryException("La pared desfasada sería degenerada")
        }
        working[newStartVertexId] = VertexElement(
            id = newStartVertexId,
            position = newStart,
            levelId = wall.levelId
        )
        working[newEndVertexId] = VertexElement(
            id = newEndVertexId,
            position = newEnd,
            levelId = wall.levelId
        )
        val newWallId = GeometryId.generate()
        working[newWallId] = wall.copy(
            id = newWallId,
            startVertexId = newStartVertexId,
            endVertexId = newEndVertexId,
            axis = newAxis
        )
        verifyPreviouslyOkDimensions(snapshot, working)
        FloorPlan.commitWorkingMap(model, snapshot, working)
        return newWallId
    }

    // ------------------------------------------------------------------
    // Recorte
    // ------------------------------------------------------------------

    private fun trimSegment(
        model: GeometryModel,
        snapshot: Map<GeometryId, GeometryElement>,
        target: LinearTarget,
        cutter: LinearTarget,
        pickPoint: Point2D
    ): GeometryId {
        val intersection = PlanGeometry.segmentIntersection(
            target.segment,
            cutter.segment
        ) ?: throw InvalidGeometryException(
            "No hay intersección entre el segmento y la arista de corte"
        )
        val length = target.segment.length
        val cut = projectScalar(target.segment, intersection)
        if (cut <= identityTol || length - cut <= identityTol) {
            throw InvalidGeometryException(
                "La intersección coincide con un extremo del segmento y no recorta nada"
            )
        }
        val pick = projectScalar(target.segment, pickPoint)
        if (abs(pick - cut) <= identityTol) {
            throw InvalidGeometryException(
                "Toque una zona del segmento alejada de la intersección para indicar qué lado recortar"
            )
        }
        val removeStart = pick < cut
        val current = snapshot.getValue(target.id) as SegmentElement
        val newSegment = if (removeStart) {
            Segment(intersection, current.segment.end)
        } else {
            Segment(current.segment.start, intersection)
        }
        if (newSegment.length <= identityTol) {
            throw InvalidGeometryException("El recorte dejaría un segmento degenerado")
        }
        val working = LinkedHashMap(snapshot)
        working[target.id] = current.copy(segment = newSegment)
        verifyPreviouslyOkDimensions(snapshot, working)
        FloorPlan.commitWorkingMap(model, snapshot, working)
        return target.id
    }

    private fun trimWall(
        model: GeometryModel,
        snapshot: Map<GeometryId, GeometryElement>,
        target: LinearTarget,
        cutter: LinearTarget,
        pickPoint: Point2D
    ): GeometryId {
        val intersection = PlanGeometry.segmentIntersection(
            target.segment,
            cutter.segment
        ) ?: throw InvalidGeometryException(
            "No hay intersección entre la pared y la arista de corte"
        )
        val wall = snapshot.getValue(target.id) as WallElement
        val length = wall.lengthMm
        val cut = projectScalar(wall.axis, intersection)
        if (cut <= identityTol || length - cut <= identityTol) {
            throw InvalidGeometryException(
                "La intersección coincide con un extremo de la pared y no recorta nada"
            )
        }
        val pick = projectScalar(wall.axis, pickPoint)
        if (abs(pick - cut) <= identityTol) {
            throw InvalidGeometryException(
                "Toque una zona de la pared alejada de la intersección para indicar qué lado recortar"
            )
        }
        val removeStart = pick < cut
        val newLength = if (removeStart) length - cut else cut
        if (newLength <= identityTol) {
            throw InvalidGeometryException("El recorte dejaría una pared degenerada")
        }

        val targetOpenings = snapshot.values
            .filterIsInstance<WallOpeningElement>()
            .filter { it.wallId == target.id }
            .sortedBy { it.id.value }
        val migratedOffsets = LinkedHashMap<GeometryId, Double>()
        for (opening in targetOpenings) {
            if (removeStart) {
                if (opening.offsetFromStartMm < cut - eps) {
                    throw InvalidGeometryException(
                        "El recorte atravesaría o eliminaría el hueco ${opening.id}"
                    )
                }
                val newOffset = opening.offsetFromStartMm - cut
                migratedOffsets[opening.id] = if (abs(newOffset) <= eps) 0.0 else newOffset
            } else {
                if (opening.offsetFromStartMm + opening.widthMm > cut + eps) {
                    throw InvalidGeometryException(
                        "El recorte atravesaría o eliminaría el hueco ${opening.id}"
                    )
                }
            }
        }

        val working = LinkedHashMap(snapshot)
        migrateWallDimensionAnchorsForTrim(
            working = working,
            wallId = target.id,
            cutMm = cut,
            removeStart = removeStart
        )

        val movedVertexId = if (removeStart) wall.startVertexId else wall.endVertexId
        working[movedVertexId] = (snapshot.getValue(movedVertexId) as VertexElement).copy(
            position = intersection
        )

        propagateVertexMove(
            working = working,
            snapshot = snapshot,
            movedVertexId = movedVertexId,
            levelId = wall.levelId,
            explicitOpeningOffsets = mapOf(target.id to migratedOffsets)
        )
        resolveWallCutterTopology(
            working = working,
            cutter = cutter,
            intersection = intersection,
            movedVertexId = movedVertexId
        )

        verifyPreviouslyOkDimensions(snapshot, working)
        FloorPlan.commitWorkingMap(model, snapshot, working)
        return target.id
    }

    // ------------------------------------------------------------------
    // Alargamiento
    // ------------------------------------------------------------------

    private fun extendWall(
        model: GeometryModel,
        snapshot: Map<GeometryId, GeometryElement>,
        wall: WallElement,
        cutter: LinearTarget,
        intersection: Point2D,
        extension: Double,
        endpoint: LinearEndpoint
    ): GeometryId {
        val working = LinkedHashMap(snapshot)
        val targetOpenings = snapshot.values
            .filterIsInstance<WallOpeningElement>()
            .filter { it.wallId == wall.id }
            .sortedBy { it.id.value }
        val migratedOffsets = LinkedHashMap<GeometryId, Double>()
        if (endpoint == LinearEndpoint.START) {
            for (opening in targetOpenings) {
                migratedOffsets[opening.id] = opening.offsetFromStartMm + extension
            }
            migrateWallDimensionAnchorsForExtendStart(
                working = working,
                wallId = wall.id,
                extensionMm = extension
            )
        }
        val movedVertexId = when (endpoint) {
            LinearEndpoint.START -> wall.startVertexId
            LinearEndpoint.END -> wall.endVertexId
        }
        working[movedVertexId] = (snapshot.getValue(movedVertexId) as VertexElement).copy(
            position = intersection
        )
        propagateVertexMove(
            working = working,
            snapshot = snapshot,
            movedVertexId = movedVertexId,
            levelId = wall.levelId,
            explicitOpeningOffsets = mapOf(wall.id to migratedOffsets)
        )
        resolveWallCutterTopology(
            working = working,
            cutter = cutter,
            intersection = intersection,
            movedVertexId = movedVertexId
        )
        verifyPreviouslyOkDimensions(snapshot, working)
        FloorPlan.commitWorkingMap(model, snapshot, working)
        return wall.id
    }

    /**
     * Cuando la arista de corte es una pared y la intersección cae en su
     * interior, la pared de corte se divide en el vértice ya movido para que
     * la unión sea topológica (vértice compartido) y se actualicen huecos,
     * habitaciones y anclas. Si la intersección coincide con un extremo de la
     * pared de corte se rechaza para no fusionar vértices de forma implícita.
     */
    private fun resolveWallCutterTopology(
        working: LinkedHashMap<GeometryId, GeometryElement>,
        cutter: LinearTarget,
        intersection: Point2D,
        movedVertexId: GeometryId
    ) {
        if (!cutter.isWall) return
        val cutterWall = working[cutter.id] as? WallElement ?: return
        val startPos = vertexPosition(working, cutterWall.startVertexId)
        val endPos = vertexPosition(working, cutterWall.endVertexId)
        if (intersection.distanceTo(startPos) <= identityTol ||
            intersection.distanceTo(endPos) <= identityTol
        ) {
            throw InvalidGeometryException(
                "La intersección coincide con un extremo de la pared de corte; " +
                    "use un segmento como arista de corte"
            )
        }
        val plane = WorkingPlan(working, cutterWall.levelId)
        plane.splitWall(cutter.id, movedVertexId)
        working.clear()
        working.putAll(plane.elements)
    }

    // ------------------------------------------------------------------
    // Propagación topológica al mover un vértice extremo
    // ------------------------------------------------------------------

    private fun propagateVertexMove(
        working: LinkedHashMap<GeometryId, GeometryElement>,
        snapshot: Map<GeometryId, GeometryElement>,
        movedVertexId: GeometryId,
        levelId: LevelId,
        explicitOpeningOffsets: Map<GeometryId, Map<GeometryId, Double>>
    ) {
        val affectedWallIds = snapshot.values
            .filterIsInstance<WallElement>()
            .filter {
                it.levelId == levelId &&
                    (it.startVertexId == movedVertexId || it.endVertexId == movedVertexId)
            }
            .map { it.id }
            .sortedBy { it.value }

        for (wallId in affectedWallIds) {
            val wall = snapshot.getValue(wallId) as WallElement
            val startPos = vertexPosition(working, wall.startVertexId)
            val endPos = vertexPosition(working, wall.endVertexId)
            val newAxis = Segment(startPos, endPos)
            if (newAxis.length <= eps) {
                throw InvalidGeometryException(
                    "La modificación dejaría la pared $wallId con longitud cero"
                )
            }
            val updatedWall = wall.copy(axis = newAxis)
            working[wallId] = updatedWall
            val offsetOverrides = explicitOpeningOffsets[wallId].orEmpty()
            val wallOpenings = snapshot.values
                .filterIsInstance<WallOpeningElement>()
                .filter { it.wallId == wallId }
                .sortedBy { it.id.value }
            for (opening in wallOpenings) {
                val newOffset = offsetOverrides[opening.id] ?: opening.offsetFromStartMm
                val placement = PlanGeometry.openingSpan(
                    updatedWall,
                    newOffset,
                    opening.widthMm
                )
                val updatedOpening = opening.copy(
                    offsetFromStartMm = newOffset,
                    placement = placement
                )
                if (!PlanGeometry.isWithinWall(updatedWall, updatedOpening)) {
                    throw InvalidGeometryException(
                        "El hueco ${opening.id} quedaría fuera de los límites de la pared $wallId"
                    )
                }
                working[opening.id] = updatedOpening
            }
        }

        if (affectedWallIds.isEmpty()) return
        val affectedRooms = snapshot.values
            .filterIsInstance<RoomElement>()
            .filter {
                it.levelId == levelId && it.wallIds.any { wallId -> wallId in affectedWallIds }
            }
            .sortedBy { it.id.value }
        for (room in affectedRooms) {
            val roomWalls = room.wallIds.map { wallId ->
                working[wallId] as? WallElement
                    ?: throw InvalidGeometryException(
                        "La habitación ${room.id} referencia una pared inexistente: $wallId"
                    )
            }
            val vertexPosition: (GeometryId) -> Point2D = { id ->
                vertexPosition(working, id)
            }
            val newOutline = try {
                PlanGeometry.traceClosedLoop(roomWalls, vertexPosition)
            } catch (e: InvalidGeometryException) {
                throw InvalidGeometryException(
                    "No se pudo actualizar el contorno de la habitación ${room.id}: ${e.message}"
                )
            }
            working[room.id] = room.copy(outline = newOutline)
        }
    }

    // ------------------------------------------------------------------
    // Migración de anclas de cota
    // ------------------------------------------------------------------

    private fun migrateWallDimensionAnchorsForTrim(
        working: LinkedHashMap<GeometryId, GeometryElement>,
        wallId: GeometryId,
        cutMm: Double,
        removeStart: Boolean
    ) {
        val dimensions = working.values.filterIsInstance<DimensionElement>()
            .sortedBy { it.id.value }
        for (dimension in dimensions) {
            var changed = false
            var anchorA = dimension.anchorA
            var anchorB = dimension.anchorB
            if (removeStart) {
                val migratedA = migrateAnchorForTrimStart(anchorA, wallId, cutMm, dimension.id)
                val migratedB = migrateAnchorForTrimStart(anchorB, wallId, cutMm, dimension.id)
                if (migratedA != anchorA || migratedB != anchorB) {
                    anchorA = migratedA
                    anchorB = migratedB
                    changed = true
                }
            } else {
                val newLength = cutMm
                rejectAnchorBeyondTrimEnd(anchorA, wallId, newLength, dimension.id)
                rejectAnchorBeyondTrimEnd(anchorB, wallId, newLength, dimension.id)
            }
            if (changed) {
                working[dimension.id] = dimension.copy(anchorA = anchorA, anchorB = anchorB)
            }
        }
    }

    private fun migrateAnchorForTrimStart(
        anchor: DimensionAnchor,
        wallId: GeometryId,
        cutMm: Double,
        dimensionId: GeometryId
    ): DimensionAnchor {
        return when (anchor) {
            is WallPointRef -> {
                if (anchor.elementId != wallId) {
                    anchor
                } else {
                    if (anchor.offsetFromStartMm < cutMm - eps) {
                        throw InvalidGeometryException(
                            "El recorte eliminaría el ancla de la cota $dimensionId"
                        )
                    }
                    val newOffset = anchor.offsetFromStartMm - cutMm
                    anchor.copy(
                        offsetFromStartMm = if (abs(newOffset) <= eps) 0.0 else newOffset
                    )
                }
            }
            is WallFaceRef -> {
                if (anchor.elementId != wallId) {
                    anchor
                } else {
                    if (anchor.offsetFromStartMm < cutMm - eps) {
                        throw InvalidGeometryException(
                            "El recorte eliminaría el ancla de la cota $dimensionId"
                        )
                    }
                    val newOffset = anchor.offsetFromStartMm - cutMm
                    anchor.copy(
                        offsetFromStartMm = if (abs(newOffset) <= eps) 0.0 else newOffset
                    )
                }
            }
            else -> anchor
        }
    }

    private fun rejectAnchorBeyondTrimEnd(
        anchor: DimensionAnchor,
        wallId: GeometryId,
        newLength: Double,
        dimensionId: GeometryId
    ) {
        val offset = when (anchor) {
            is WallPointRef -> if (anchor.elementId == wallId) anchor.offsetFromStartMm else null
            is WallFaceRef -> if (anchor.elementId == wallId) anchor.offsetFromStartMm else null
            else -> null
        } ?: return
        if (offset > newLength + eps) {
            throw InvalidGeometryException(
                "El recorte dejaría el ancla de la cota $dimensionId fuera de la pared"
            )
        }
    }

    private fun migrateWallDimensionAnchorsForExtendStart(
        working: LinkedHashMap<GeometryId, GeometryElement>,
        wallId: GeometryId,
        extensionMm: Double
    ) {
        val dimensions = working.values.filterIsInstance<DimensionElement>()
            .sortedBy { it.id.value }
        for (dimension in dimensions) {
            val migratedA = shiftAnchorForExtendStart(dimension.anchorA, wallId, extensionMm)
            val migratedB = shiftAnchorForExtendStart(dimension.anchorB, wallId, extensionMm)
            if (migratedA != dimension.anchorA || migratedB != dimension.anchorB) {
                working[dimension.id] = dimension.copy(
                    anchorA = migratedA,
                    anchorB = migratedB
                )
            }
        }
    }

    private fun shiftAnchorForExtendStart(
        anchor: DimensionAnchor,
        wallId: GeometryId,
        extensionMm: Double
    ): DimensionAnchor = when (anchor) {
        is WallPointRef -> if (anchor.elementId == wallId) {
            anchor.copy(offsetFromStartMm = anchor.offsetFromStartMm + extensionMm)
        } else {
            anchor
        }
        is WallFaceRef -> if (anchor.elementId == wallId) {
            anchor.copy(offsetFromStartMm = anchor.offsetFromStartMm + extensionMm)
        } else {
            anchor
        }
        else -> anchor
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private data class LinearTarget(
        val id: GeometryId,
        val levelId: LevelId,
        val segment: Segment,
        val isWall: Boolean
    )

    private fun requireLinearTarget(
        snapshot: Map<GeometryId, GeometryElement>,
        id: GeometryId,
        layers: Map<LayerId, LayerElement>,
        requireEditable: Boolean
    ): LinearTarget {
        val element = snapshot[id] ?: throw ElementNotFoundException(id)
        if (requireEditable && ElementStylePolicy.isEffectivelyLocked(element, layers)) {
            throw InvalidGeometryException(
                "No se puede modificar el elemento $id: su capa ${element.layerId} está bloqueada"
            )
        }
        return when (element) {
            is WallElement -> LinearTarget(
                id = element.id,
                levelId = element.levelId,
                segment = element.axis,
                isWall = true
            )
            is SegmentElement -> LinearTarget(
                id = element.id,
                levelId = element.levelId,
                segment = element.segment,
                isWall = false
            )
            else -> throw InvalidGeometryException(
                "La operación solo admite paredes o segmentos lineales (elemento $id: ${element::class.simpleName})"
            )
        }
    }

    /**
     * Distancia firmada a lo largo del segmento (puede ser negativa o superar
     * la longitud). A diferencia de [PlanGeometry.projectOnSegment] no acota.
     */
    private fun projectScalar(segment: Segment, point: Point2D): Double {
        val dx = segment.end.x - segment.start.x
        val dy = segment.end.y - segment.start.y
        val length = hypot(dx, dy)
        if (length <= eps) return 0.0
        val ux = dx / length
        val uy = dy / length
        return (point.x - segment.start.x) * ux + (point.y - segment.start.y) * uy
    }

    private fun vertexPosition(
        elements: Map<GeometryId, GeometryElement>,
        vertexId: GeometryId
    ): Point2D {
        val vertex = elements[vertexId] as? VertexElement
            ?: throw InvalidGeometryException("El vértice $vertexId no existe")
        return vertex.position
    }

    private fun verifyPreviouslyOkDimensions(
        snapshot: Map<GeometryId, GeometryElement>,
        working: Map<GeometryId, GeometryElement>
    ) {
        val okBefore = snapshot.values
            .filterIsInstance<DimensionElement>()
            .filter { dimension ->
                DimensionResolver.resolveDimension(dimension, snapshot).status ==
                    DimensionResolutionStatus.OK
            }
            .map { it.id }
            .sortedBy { it.value }
        for (dimensionId in okBefore) {
            val dimension = working[dimensionId] as? DimensionElement
                ?: throw InvalidGeometryException("La operación eliminaría la cota $dimensionId")
            val resolution = DimensionResolver.resolveDimension(dimension, working)
            if (resolution.status != DimensionResolutionStatus.OK) {
                throw InvalidGeometryException(
                    "La operación dejaría la cota $dimensionId inválida: " +
                        (resolution.reason ?: resolution.status.name)
                )
            }
        }
    }
}
