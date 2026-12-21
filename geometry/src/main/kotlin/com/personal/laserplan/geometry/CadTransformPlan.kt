package com.personal.laserplan.geometry

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Resultado de una operación de transformación CAD.
 *
 * @param selectedIds IDs que deben quedar seleccionados tras la operación:
 * los propios elementos transformados o los nuevos IDs creados por copia.
 */
data class CadTransformResult(
    val selectedIds: Set<GeometryId>
)

/**
 * Operaciones CAD F6.4 de transformación rígida y copia sobre el modelo.
 *
 * - Mover, Girar y Simetría conservan las identidades y actualizan de forma
 *   atómica vértices, paredes incidentes, huecos, habitaciones y anclas de
 *   cota.
 * - Copiar genera identidades nuevas, conserva los originales y remapea las
 *   referencias internas del conjunto copiado.
 * - Las operaciones se validan con [FloorPlan.validatePlan] y la guardia de
 *   capas bloqueadas de [TransactionCandidate]; cualquier fallo deja el modelo
 *   intacto.
 * - No se resuelven automáticamente nuevas intersecciones: si una
 *   transformación o copia produce solapes, vértices duplicados o
 *   intersecciones sin vértice compartido, se rechaza sin cambios parciales.
 * - `RectangleElement` permanece alineado a ejes: las transformaciones que no
 *   pueden representarse como rectángulo axis-aligned se rechazan.
 */
object CadTransformPlan {

    private val eps get() = GeometryTolerances.GEOMETRIC_EPSILON
    private val identityTol get() = GeometryTolerances.VERTEX_IDENTITY_MM

    fun move(
        model: GeometryModel,
        selectedIds: Set<GeometryId>,
        deltaX: Double,
        deltaY: Double
    ): CadTransformResult {
        requireFinite(deltaX, deltaY)
        if (deltaX == 0.0 && deltaY == 0.0) {
            throw InvalidGeometryException("El desplazamiento no puede ser nulo")
        }
        val transform = PointTransform.Translation(deltaX, deltaY)
        return applyTransform(model, selectedIds, transform, copy = false)
    }

    fun copy(
        model: GeometryModel,
        selectedIds: Set<GeometryId>,
        deltaX: Double,
        deltaY: Double
    ): CadTransformResult {
        requireFinite(deltaX, deltaY)
        if (deltaX == 0.0 && deltaY == 0.0) {
            throw InvalidGeometryException(
                "La copia requiere un desplazamiento distinto de cero"
            )
        }
        val transform = PointTransform.Translation(deltaX, deltaY)
        return applyTransform(model, selectedIds, transform, copy = true)
    }

    fun rotate(
        model: GeometryModel,
        selectedIds: Set<GeometryId>,
        pivot: Point2D,
        angleDeg: Double
    ): CadTransformResult {
        requireFinite(pivot.x, pivot.y, angleDeg)
        if (angleDeg == 0.0) {
            throw InvalidGeometryException("El ángulo de giro no puede ser cero")
        }
        val transform = PointTransform.Rotation(pivot, angleDeg)
        return applyTransform(model, selectedIds, transform, copy = false)
    }

    fun mirror(
        model: GeometryModel,
        selectedIds: Set<GeometryId>,
        axisStart: Point2D,
        axisEnd: Point2D
    ): CadTransformResult {
        requireFinite(
            axisStart.x, axisStart.y, axisEnd.x, axisEnd.y
        )
        if (axisStart.distanceTo(axisEnd) <= identityTol) {
            throw InvalidGeometryException(
                "El eje de simetría debe estar definido por dos puntos distintos"
            )
        }
        val transform = PointTransform.Reflection(axisStart, axisEnd)
        return applyTransform(model, selectedIds, transform, copy = false)
    }

    private fun applyTransform(
        model: GeometryModel,
        selectedIds: Set<GeometryId>,
        transform: PointTransform,
        copy: Boolean
    ): CadTransformResult {
        if (selectedIds.isEmpty()) {
            throw InvalidGeometryException("No hay elementos seleccionados")
        }
        val snapshot = model.snapshot()
        val layers = model.snapshotLayers()
        val roots = selectedIds.sortedBy { it.value }.map { id ->
            val element = snapshot[id]
                ?: throw ElementNotFoundException(id)
            element
        }
        val levelId = roots.first().levelId
        if (roots.any { it.levelId != levelId }) {
            throw InvalidGeometryException(
                "No se pueden transformar elementos de niveles distintos en una sola operación"
            )
        }
        for (root in roots) {
            if (root is TestOnlyTopologicalElement) {
                throw InvalidGeometryException(
                    "Elemento no transformable: ${root::class.simpleName}"
                )
            }
            if (ElementStylePolicy.isEffectivelyLocked(root, layers)) {
                throw InvalidGeometryException(
                    "No se puede transformar el elemento ${root.id}: su capa ${root.layerId} está bloqueada"
                )
            }
        }
        val working = LinkedHashMap(snapshot)
        return if (copy) {
            copyElements(model, snapshot, working, roots, transform, levelId)
        } else {
            transformElements(model, snapshot, working, roots, transform, levelId)
        }
    }

    // ------------------------------------------------------------------
    // Copia
    // ------------------------------------------------------------------

    private fun copyElements(
        model: GeometryModel,
        snapshot: Map<GeometryId, GeometryElement>,
        working: LinkedHashMap<GeometryId, GeometryElement>,
        roots: List<GeometryElement>,
        transform: PointTransform,
        levelId: LevelId
    ): CadTransformResult {
        val rootWalls = LinkedHashSet<GeometryId>()
        val rootRooms = LinkedHashSet<GeometryId>()
        val rootVertices = LinkedHashSet<GeometryId>()
        val rootOpenings = LinkedHashSet<GeometryId>()
        val rootPrimitives = LinkedHashSet<GeometryId>()
        val rootDimensions = LinkedHashSet<GeometryId>()

        for (root in roots) {
            when (root) {
                is VertexElement -> rootVertices.add(root.id)
                is WallElement -> rootWalls.add(root.id)
                is RoomElement -> rootRooms.add(root.id)
                is WallOpeningElement -> rootOpenings.add(root.id)
                is DimensionElement -> rootDimensions.add(root.id)
                is CircleElement,
                is SegmentElement,
                is RectangleElement,
                is PointElement -> rootPrimitives.add(root.id)
                is TestOnlyTopologicalElement -> throw InvalidGeometryException(
                    "Elemento no copiable: ${root::class.simpleName}"
                )
            }
        }

        val roomWalls = LinkedHashSet<GeometryId>()
        for (roomId in rootRooms) {
            val room = snapshot[roomId] as RoomElement
            roomWalls.addAll(room.wallIds)
        }
        val wallsToCopy = LinkedHashSet<GeometryId>()
        wallsToCopy.addAll(rootWalls)
        wallsToCopy.addAll(roomWalls)

        val verticesToCopy = LinkedHashSet<GeometryId>()
        verticesToCopy.addAll(rootVertices)
        for (wallId in wallsToCopy) {
            val wall = snapshot[wallId] as? WallElement
                ?: throw InvalidGeometryException(
                    "La copia referencia una pared inexistente: $wallId"
                )
            if (wall.levelId != levelId) {
                throw InvalidGeometryException(
                    "La pared $wallId pertenece a otro nivel que la selección"
                )
            }
            verticesToCopy.add(wall.startVertexId)
            verticesToCopy.add(wall.endVertexId)
        }

        val openingsToCopy = LinkedHashSet<GeometryId>()
        openingsToCopy.addAll(rootOpenings)
        for (element in snapshot.values) {
            if (element is WallOpeningElement &&
                element.levelId == levelId &&
                element.wallId in wallsToCopy
            ) {
                openingsToCopy.add(element.id)
            }
        }
        for (openingId in rootOpenings) {
            val opening = snapshot[openingId] as? WallOpeningElement
                ?: throw InvalidGeometryException(
                    "El hueco $openingId no es válido para copia"
                )
            if (opening.wallId !in wallsToCopy) {
                throw InvalidGeometryException(
                    "No se puede copiar el hueco $openingId sin copiar su pared ${opening.wallId}"
                )
            }
        }

        // Las habitaciones seleccionadas incluyen sus paredes, vértices y huecos.
        // Copiar paredes de una habitación no seleccionada no crea habitaciones.
        val idMap = LinkedHashMap<GeometryId, GeometryId>()
        val orderedIds = (
            verticesToCopy + wallsToCopy + openingsToCopy + rootRooms + rootPrimitives + rootDimensions
            ).sortedBy { it.value }
        for (oldId in orderedIds) {
            idMap[oldId] = GeometryId.generate()
        }

        // Nueva geometría de vértices.
        val newVertexPosition = LinkedHashMap<GeometryId, Point2D>()
        for (oldId in verticesToCopy.sortedBy { it.value }) {
            val vertex = snapshot[oldId] as? VertexElement
                ?: throw InvalidGeometryException("El vértice $oldId no existe")
            if (vertex.levelId != levelId) {
                throw InvalidGeometryException(
                    "El vértice $oldId pertenece a otro nivel que la selección"
                )
            }
            val position = transform.apply(vertex.position)
            val newId = idMap.getValue(oldId)
            newVertexPosition[newId] = position
            working[newId] = vertex.copy(
                id = newId,
                position = position
            )
        }

        // Nuevas paredes.
        val newWallsById = LinkedHashMap<GeometryId, WallElement>()
        for (oldId in wallsToCopy.sortedBy { it.value }) {
            val wall = snapshot[oldId] as? WallElement
                ?: throw InvalidGeometryException("La pared $oldId no existe")
            val newId = idMap.getValue(oldId)
            val newStartId = idMap.getValue(wall.startVertexId)
            val newEndId = idMap.getValue(wall.endVertexId)
            val newStart = newVertexPosition.getValue(newStartId)
            val newEnd = newVertexPosition.getValue(newEndId)
            val newAxis = Segment(newStart, newEnd)
            if (newAxis.length <= eps) {
                throw InvalidGeometryException(
                    "La copia de la pared $oldId tendría longitud degenerada"
                )
            }
            val newWall = wall.copy(
                id = newId,
                startVertexId = newStartId,
                endVertexId = newEndId,
                axis = newAxis
            )
            newWallsById[newId] = newWall
            working[newId] = newWall
        }

        // Nuevos huecos.
        for (oldId in openingsToCopy.sortedBy { it.value }) {
            val opening = snapshot[oldId] as? WallOpeningElement
                ?: throw InvalidGeometryException("El hueco $oldId no existe")
            val newId = idMap.getValue(oldId)
            val newWallId = idMap.getValue(opening.wallId)
            val newWall = newWallsById.getValue(newWallId)
            val newFace = if (transform.isReflection) {
                opening.referenceFace.opposite()
            } else {
                opening.referenceFace
            }
            // F6.5.1.2: una simetría refleja la pared conservando la identidad
            // de sus vértices (misma jamba) pero invierte la orientación del
            // eje, por lo que el giro local debe invertirse para conservar el
            // símbolo físico.
            val newDoorConfig = opening.doorConfig?.let { config ->
                if (transform.isReflection) {
                    config.copy(swing = config.swing.opposite())
                } else {
                    config
                }
            }
            val newPlacement = PlanGeometry.openingSpan(
                newWall,
                opening.offsetFromStartMm,
                opening.widthMm
            )
            val newOpening = opening.copy(
                id = newId,
                wallId = newWallId,
                referenceFace = newFace,
                placement = newPlacement,
                doorConfig = newDoorConfig
            )
            if (!PlanGeometry.isWithinWall(newWall, newOpening)) {
                throw InvalidGeometryException(
                    "El hueco copiado $newId quedaría fuera de su pared"
                )
            }
            working[newId] = newOpening
        }

        // Nuevas habitaciones con número visible único.
        for (oldId in rootRooms.sortedBy { it.value }) {
            val room = snapshot[oldId] as? RoomElement
                ?: throw InvalidGeometryException("La habitación $oldId no existe")
            val newId = idMap.getValue(oldId)
            val newWallIds = room.wallIds.map { oldWallId ->
                idMap[oldWallId] ?: throw InvalidGeometryException(
                    "La habitación $oldId referencia una pared no copiada: $oldWallId"
                )
            }
            val newWalls = newWallIds.map { wallId ->
                working[wallId] as? WallElement
                    ?: throw InvalidGeometryException(
                        "La habitación copiada referencia una pared inexistente: $wallId"
                    )
            }
            val vertexPosition: (GeometryId) -> Point2D = { vertexId ->
                (working[vertexId] as? VertexElement)?.position
                    ?: throw InvalidGeometryException(
                        "La habitación copiada referencia un vértice inexistente: $vertexId"
                    )
            }
            val outline = try {
                PlanGeometry.traceClosedLoop(newWalls, vertexPosition)
            } catch (e: InvalidGeometryException) {
                throw InvalidGeometryException(
                    "No se pudo formar el contorno de la habitación copiada: ${e.message}"
                )
            }
            val number = RoomNaming.nextAvailableNumber(working, levelId)
            val newRoom = room.copy(
                id = newId,
                wallIds = newWallIds,
                outline = outline,
                number = number
            )
            working[newId] = newRoom
        }

        // Primitivas independientes.
        for (oldId in rootPrimitives.sortedBy { it.value }) {
            val element = snapshot[oldId]
                ?: throw InvalidGeometryException("El elemento $oldId no existe")
            val newId = idMap.getValue(oldId)
            working[newId] = transformPrimitive(element, newId, transform)
        }

        // Cotas seleccionadas: solo si todas sus anclas están en el conjunto copiado.
        for (oldId in rootDimensions.sortedBy { it.value }) {
            val dimension = snapshot[oldId] as? DimensionElement
                ?: throw InvalidGeometryException("La cota $oldId no existe")
            val newA = remapAnchor(dimension.anchorA, idMap, transform.isReflection)
            val newB = remapAnchor(dimension.anchorB, idMap, transform.isReflection)
            val newId = idMap.getValue(oldId)
            val newDimension = dimension.copy(
                id = newId,
                anchorA = newA,
                anchorB = newB
            )
            working[newId] = newDimension
        }

        verifyPreviouslyOkDimensions(snapshot, working)
        FloorPlan.commitWorkingMap(model, snapshot, working)
        // Seleccionar las copias de las raíces elegidas por el usuario, no
        // los vértices/huecos auxiliares creados para completar dependencias.
        return CadTransformResult(
            selectedIds = roots.map { root -> idMap.getValue(root.id) }.toSet()
        )
    }

    private fun remapAnchor(
        anchor: DimensionAnchor,
        idMap: Map<GeometryId, GeometryId>,
        reflection: Boolean
    ): DimensionAnchor = when (anchor) {
        is VertexRef -> VertexRef(
            idMap[anchor.elementId] ?: throw InvalidGeometryException(
                "No se puede copiar una cota cuyo vértice ancla ${anchor.elementId} no se copia"
            )
        )
        is WallPointRef -> WallPointRef(
            elementId = idMap[anchor.elementId] ?: throw InvalidGeometryException(
                "No se puede copiar una cota cuya pared ancla ${anchor.elementId} no se copia"
            ),
            offsetFromStartMm = anchor.offsetFromStartMm
        )
        is WallFaceRef -> WallFaceRef(
            elementId = idMap[anchor.elementId] ?: throw InvalidGeometryException(
                "No se puede copiar una cota cuya pared ancla ${anchor.elementId} no se copia"
            ),
            face = if (reflection) anchor.face.opposite() else anchor.face,
            offsetFromStartMm = anchor.offsetFromStartMm
        )
        is OpeningEdgeRef -> OpeningEdgeRef(
            elementId = idMap[anchor.elementId] ?: throw InvalidGeometryException(
                "No se puede copiar una cota cuyo hueco ancla ${anchor.elementId} no se copia"
            ),
            edge = anchor.edge
        )
    }

    // ------------------------------------------------------------------
    // Transformación sin copia
    // ------------------------------------------------------------------

    private fun transformElements(
        model: GeometryModel,
        snapshot: Map<GeometryId, GeometryElement>,
        working: LinkedHashMap<GeometryId, GeometryElement>,
        roots: List<GeometryElement>,
        transform: PointTransform,
        levelId: LevelId
    ): CadTransformResult {
        val rootWalls = LinkedHashSet<GeometryId>()
        val rootRooms = LinkedHashSet<GeometryId>()
        val rootVertices = LinkedHashSet<GeometryId>()
        val rootOpenings = LinkedHashSet<GeometryId>()
        val rootPrimitives = LinkedHashSet<GeometryId>()
        val rootDimensions = LinkedHashSet<GeometryId>()

        for (root in roots) {
            when (root) {
                is VertexElement -> rootVertices.add(root.id)
                is WallElement -> rootWalls.add(root.id)
                is RoomElement -> rootRooms.add(root.id)
                is WallOpeningElement -> rootOpenings.add(root.id)
                is DimensionElement -> rootDimensions.add(root.id)
                is CircleElement,
                is SegmentElement,
                is RectangleElement,
                is PointElement -> rootPrimitives.add(root.id)
                is TestOnlyTopologicalElement -> throw InvalidGeometryException(
                    "Elemento no transformable: ${root::class.simpleName}"
                )
            }
        }

        val directWallIds = LinkedHashSet<GeometryId>()
        directWallIds.addAll(rootWalls)
        for (roomId in rootRooms) {
            val room = snapshot[roomId] as RoomElement
            directWallIds.addAll(room.wallIds)
        }
        for (openingId in rootOpenings) {
            val opening = snapshot[openingId] as WallOpeningElement
            if (opening.wallId !in directWallIds) {
                throw InvalidGeometryException(
                    "No se puede transformar el hueco $openingId sin transformar su pared ${opening.wallId}"
                )
            }
        }
        val hasGeometryRoot = rootVertices.isNotEmpty() ||
            directWallIds.isNotEmpty() ||
            rootPrimitives.isNotEmpty()
        if (rootDimensions.isNotEmpty() && !hasGeometryRoot) {
            throw InvalidGeometryException(
                "La cota no se transforma directamente: selecciona la geometría a la que está anclada"
            )
        }
        if (!hasGeometryRoot) {
            throw InvalidGeometryException(
                "La selección no contiene geometría transformable"
            )
        }

        val movedVertexIds = LinkedHashSet<GeometryId>()
        movedVertexIds.addAll(rootVertices)
        for (wallId in directWallIds) {
            val wall = snapshot[wallId] as? WallElement
                ?: throw InvalidGeometryException("La pared $wallId no existe")
            if (wall.levelId != levelId) {
                throw InvalidGeometryException(
                    "La pared $wallId pertenece a otro nivel que la selección"
                )
            }
            movedVertexIds.add(wall.startVertexId)
            movedVertexIds.add(wall.endVertexId)
        }

        // Actualizar vértices desplazados.
        for (vertexId in movedVertexIds.sortedBy { it.value }) {
            val vertex = snapshot[vertexId] as? VertexElement
                ?: throw InvalidGeometryException("El vértice $vertexId no existe")
            if (vertex.levelId != levelId) {
                throw InvalidGeometryException(
                    "El vértice $vertexId pertenece a otro nivel que la selección"
                )
            }
            working[vertexId] = vertex.copy(
                position = transform.apply(vertex.position)
            )
        }

        // Paredes cuyos ejes cambian porque uno o ambos vértices se mueven.
        val affectedWallIds = LinkedHashSet<GeometryId>()
        if (movedVertexIds.isNotEmpty()) {
            for (element in snapshot.values) {
                if (element is WallElement &&
                    element.levelId == levelId &&
                    (element.startVertexId in movedVertexIds ||
                        element.endVertexId in movedVertexIds)
                ) {
                    affectedWallIds.add(element.id)
                }
            }
        }

        val reflectedWallIds = LinkedHashSet<GeometryId>()
        for (wallId in affectedWallIds.sortedBy { it.value }) {
            val wall = snapshot[wallId] as WallElement
            val startPos = vertexPosition(working, wall.startVertexId)
            val endPos = vertexPosition(working, wall.endVertexId)
            val newAxis = Segment(startPos, endPos)
            if (newAxis.length <= eps) {
                throw InvalidGeometryException(
                    "La transformación dejaría la pared $wallId con longitud cero"
                )
            }
            working[wallId] = wall.copy(axis = newAxis)
            if (transform.isReflection &&
                wall.startVertexId in movedVertexIds &&
                wall.endVertexId in movedVertexIds
            ) {
                reflectedWallIds.add(wallId)
            }
        }

        // Huecos: conservar offset físico y reflejar cara solo en paredes
        // realmente reflejadas (ambos extremos transformados).
        for (element in snapshot.values) {
            if (element !is WallOpeningElement || element.levelId != levelId) continue
            if (element.wallId !in affectedWallIds) continue
            val updatedWall = working[element.wallId] as WallElement
            val newFace = if (element.wallId in reflectedWallIds) {
                element.referenceFace.opposite()
            } else {
                element.referenceFace
            }
            // F6.5.1.2: en paredes realmente reflejadas se conserva la bisagra
            // (los vértices mantienen su identidad) y se invierte el giro local.
            val newDoorConfig = element.doorConfig?.let { config ->
                if (element.wallId in reflectedWallIds) {
                    config.copy(swing = config.swing.opposite())
                } else {
                    config
                }
            }
            val newPlacement = PlanGeometry.openingSpan(
                updatedWall,
                element.offsetFromStartMm,
                element.widthMm
            )
            val updated = element.copy(
                referenceFace = newFace,
                placement = newPlacement,
                doorConfig = newDoorConfig
            )
            if (!PlanGeometry.isWithinWall(updatedWall, updated)) {
                throw InvalidGeometryException(
                    "El hueco ${element.id} quedaría fuera de los límites de la pared ${element.wallId} al transformar"
                )
            }
            working[element.id] = updated
        }

        // Contornos de habitaciones afectadas (incluidas paredes compartidas).
        if (affectedWallIds.isNotEmpty()) {
            val affectedRooms = snapshot.values
                .filterIsInstance<RoomElement>()
                .filter { it.levelId == levelId && it.wallIds.any { id -> id in affectedWallIds } }
                .sortedBy { it.id.value }
            for (room in affectedRooms) {
                val roomWalls = room.wallIds.map { wallId ->
                    working[wallId] as? WallElement
                        ?: throw InvalidGeometryException(
                            "La habitación ${room.id} referencia una pared inexistente: $wallId"
                        )
                }
                val vertexPosition: (GeometryId) -> Point2D = { vertexId ->
                    vertexPosition(working, vertexId)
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

        // Primitivas no topológicas.
        for (primitiveId in rootPrimitives.sortedBy { it.value }) {
            val element = snapshot[primitiveId]
                ?: throw InvalidGeometryException("El elemento $primitiveId no existe")
            working[primitiveId] = transformPrimitive(element, element.id, transform)
        }

        // Simetría: conservar la cara física de cotas ancladas a caras de
        // paredes realmente reflejadas.
        if (reflectedWallIds.isNotEmpty()) {
            for (element in snapshot.values) {
                if (element !is DimensionElement || element.levelId != levelId) continue
                val newA = flipWallFaceIfReflected(element.anchorA, reflectedWallIds)
                val newB = flipWallFaceIfReflected(element.anchorB, reflectedWallIds)
                if (newA != element.anchorA || newB != element.anchorB) {
                    working[element.id] = element.copy(anchorA = newA, anchorB = newB)
                }
            }
        }

        verifyPreviouslyOkDimensions(snapshot, working)
        FloorPlan.commitWorkingMap(model, snapshot, working)

        val selectedAfter = roots.map { it.id }.filter { it in working }.toSet()
        return CadTransformResult(selectedIds = selectedAfter)
    }

    private fun flipWallFaceIfReflected(
        anchor: DimensionAnchor,
        reflectedWallIds: Set<GeometryId>
    ): DimensionAnchor = when (anchor) {
        is WallFaceRef -> if (anchor.elementId in reflectedWallIds) {
            anchor.copy(face = anchor.face.opposite())
        } else {
            anchor
        }
        else -> anchor
    }

    private fun transformPrimitive(
        element: GeometryElement,
        newId: GeometryId,
        transform: PointTransform
    ): GeometryElement = when (element) {
        is SegmentElement -> {
            val newStart = transform.apply(element.segment.start)
            val newEnd = transform.apply(element.segment.end)
            val length = newStart.distanceTo(newEnd)
            if (length <= eps) {
                throw InvalidGeometryException(
                    "La transformación dejaría el segmento ${element.id} degenerado"
                )
            }
            element.copy(
                id = newId,
                segment = Segment(newStart, newEnd)
            )
        }
        is CircleElement -> element.copy(
            id = newId,
            center = transform.apply(element.center)
        )
        is RectangleElement -> transformRectangle(element, newId, transform)
        is PointElement -> element.copy(
            id = newId,
            position = transform.apply(element.position)
        )
        else -> throw InvalidGeometryException(
            "Tipo de elemento no transformable: ${element::class.simpleName}"
        )
    }

    /**
     * `RectangleElement` solo representa rectángulos alineados a ejes. La
     * transformación se acepta únicamente si las cuatro esquinas transformadas
     * coinciden con las esquinas de su caja envolvente.
     */
    private fun transformRectangle(
        rectangle: RectangleElement,
        newId: GeometryId,
        transform: PointTransform
    ): RectangleElement {
        val corners = rectangle.corners().map { transform.apply(it) }
        val minX = corners.minOf { it.x }
        val maxX = corners.maxOf { it.x }
        val minY = corners.minOf { it.y }
        val maxY = corners.maxOf { it.y }
        val width = maxX - minX
        val height = maxY - minY
        if (width <= eps || height <= eps) {
            throw InvalidGeometryException(
                "La transformación dejaría el rectángulo ${rectangle.id} degenerado"
            )
        }
        val bboxCorners = listOf(
            Point2D(minX, minY),
            Point2D(maxX, minY),
            Point2D(maxX, maxY),
            Point2D(minX, maxY)
        )
        val tolerance = 1e-5
        val allAligned = corners.all { corner ->
            bboxCorners.any { candidate ->
                candidate.distanceTo(corner) <= tolerance
            }
        }
        if (!allAligned) {
            throw InvalidGeometryException(
                "La transformación no es representable para RectangleElement ${rectangle.id}: " +
                    "el resultado dejaría de estar alineado a los ejes"
            )
        }
        return rectangle.copy(
            id = newId,
            cornerA = Point2D(minX, minY),
            cornerB = Point2D(maxX, maxY)
        )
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
                ?: throw InvalidGeometryException(
                    "La operación eliminaría la cota $dimensionId"
                )
            val resolution = DimensionResolver.resolveDimension(dimension, working)
            if (resolution.status != DimensionResolutionStatus.OK) {
                throw InvalidGeometryException(
                    "La operación dejaría la cota $dimensionId inválida: " +
                        (resolution.reason ?: resolution.status.name)
                )
            }
        }
    }

    private fun vertexPosition(
        elements: Map<GeometryId, GeometryElement>,
        vertexId: GeometryId
    ): Point2D {
        val vertex = elements[vertexId] as? VertexElement
            ?: throw InvalidGeometryException("El vértice $vertexId no existe")
        return vertex.position
    }

    private fun requireFinite(vararg values: Double) {
        if (values.any { !it.isFinite() }) {
            throw InvalidGeometryException("Los parámetros de la transformación deben ser finitos")
        }
    }

    private sealed interface PointTransform {
        val isReflection: Boolean

        fun apply(point: Point2D): Point2D

        data class Translation(
            val deltaX: Double,
            val deltaY: Double
        ) : PointTransform {
            override val isReflection: Boolean = false
            override fun apply(point: Point2D): Point2D =
                Point2D(point.x + deltaX, point.y + deltaY)
        }

        data class Rotation(
            val pivot: Point2D,
            val angleDeg: Double
        ) : PointTransform {
            override val isReflection: Boolean = false
            override fun apply(point: Point2D): Point2D {
                val radians = Math.toRadians(angleDeg)
                val c = cos(radians)
                val s = sin(radians)
                val dx = point.x - pivot.x
                val dy = point.y - pivot.y
                return Point2D(
                    pivot.x + dx * c - dy * s,
                    pivot.y + dx * s + dy * c
                )
            }
        }

        data class Reflection(
            val axisStart: Point2D,
            val axisEnd: Point2D
        ) : PointTransform {
            override val isReflection: Boolean = true
            override fun apply(point: Point2D): Point2D {
                val dx = axisEnd.x - axisStart.x
                val dy = axisEnd.y - axisStart.y
                val length = hypot(dx, dy)
                val ux = dx / length
                val uy = dy / length
                val vx = point.x - axisStart.x
                val vy = point.y - axisStart.y
                val projection = vx * ux + vy * uy
                val projX = axisStart.x + ux * projection
                val projY = axisStart.y + uy * projection
                return Point2D(
                    2.0 * projX - point.x,
                    2.0 * projY - point.y
                )
            }
        }
    }
}
