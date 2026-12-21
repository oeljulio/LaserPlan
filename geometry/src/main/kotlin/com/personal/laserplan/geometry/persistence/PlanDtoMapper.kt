package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DoorConfig
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOpeningEdge
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LayerPlan
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.LevelPlan
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.MaterialPlan
import com.personal.laserplan.geometry.OpeningEdgeRef
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.PointElement
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.TestOnlyTopologicalElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallFaceRef
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.WallPointRef

/**
 * Mapeador explícito y validado entre DTOs de persistencia y dominio.
 *
 * - [toDto] rechaza entradas no persistibles o inválidas.
 * - [fromDto] valida IDs únicos, referencias, enumerados, metadatos y ejecuta
 *   [FloorPlan.validatePlan]; cualquier incoherencia lanza
 *   [PlanValidationException].
 */
/**
 * Contenido decodificado y validado de un documento (metadatos, elementos y niveles).
 */
data class DecodedPlanContent(
    val metadata: PlanMetadata,
    val elements: Map<GeometryId, GeometryElement>,
    val levels: Map<LevelId, LevelElement>,
    val layers: Map<LayerId, LayerElement>,
    val materials: Map<MaterialId, MaterialElement>
)

object PlanDtoMapper {

    fun toDto(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>
    ): PlanDocumentDto {
        val implicitLevels = if (elements.values.all { it.levelId == LevelId.DEFAULT }) {
            mapOf(LevelId.DEFAULT to LevelElement.DEFAULT)
        } else {
            emptyMap()
        }
        return toDto(
            metadata = metadata,
            elements = elements,
            levels = implicitLevels,
            layers = LayerPlan.implicitLayers(elements),
            materials = emptyMap()
        )
    }

    fun toDto(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>
    ): PlanDocumentDto = toDto(
        metadata = metadata,
        elements = elements,
        levels = levels,
        layers = LayerPlan.implicitLayers(elements),
        materials = emptyMap()
    )

    fun toDto(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>,
        layers: Map<LayerId, LayerElement>,
        materials: Map<MaterialId, MaterialElement>
    ): PlanDocumentDto {
        validateMetadata(metadata)
        try {
            LevelPlan.validateLevels(levels)
            LevelPlan.validateElementLevelReferences(elements, levels)
            LayerPlan.validateLayers(layers)
            MaterialPlan.validateMaterials(materials)
            LayerPlan.validateElementLayerReferences(elements, layers)
            MaterialPlan.validateElementMaterialReferences(elements, materials)
        } catch (e: Exception) {
            throw PlanValidationException(
                "Catálogos del proyecto inválidos: ${e.message}",
                e
            )
        }
        val levelDtos = mutableListOf<LevelDto>()
        for ((key, level) in levels) {
            if (key != level.id) {
                throw PlanValidationException(
                    "Clave de nivel $key no coincide con el id del nivel ${level.id}"
                )
            }
            levelDtos.add(
                LevelDto(
                    id = level.id.value,
                    name = level.name,
                    elevationMm = level.elevationMm,
                    heightMm = level.heightMm,
                    order = level.order
                )
            )
        }
        val layerDtos = mutableListOf<LayerDto>()
        for ((key, layer) in layers) {
            if (key != layer.id) {
                throw PlanValidationException(
                    "Clave de capa $key no coincide con el id de la capa ${layer.id}"
                )
            }
            layerDtos.add(
                LayerDto(
                    id = layer.id.value,
                    name = layer.name,
                    visible = layer.visible,
                    locked = layer.locked,
                    colorArgb = layer.colorArgb,
                    lineWidthMm = layer.lineWidthMm,
                    printEnabled = layer.printEnabled
                )
            )
        }
        val materialDtos = mutableListOf<MaterialDto>()
        for ((key, material) in materials) {
            if (key != material.id) {
                throw PlanValidationException(
                    "Clave de material $key no coincide con el id del material ${material.id}"
                )
            }
            materialDtos.add(
                MaterialDto(
                    id = material.id.value,
                    name = material.name,
                    category = material.category,
                    colorArgb = material.colorArgb,
                    pattern = material.pattern.name
                )
            )
        }
        val vertices = mutableListOf<VertexDto>()
        val walls = mutableListOf<WallDto>()
        val openings = mutableListOf<OpeningDto>()
        val rooms = mutableListOf<RoomDto>()
        val circles = mutableListOf<CircleDto>()
        val rectangles = mutableListOf<RectangleDto>()
        val points = mutableListOf<PointElementDto>()
        val segments = mutableListOf<SegmentElementDto>()
        val dimensions = mutableListOf<DimensionDto>()

        try {
            for ((keyId, element) in elements) {
                if (keyId != element.id) {
                    throw PlanValidationException(
                        "Clave de mapa $keyId no coincide con el id del elemento ${element.id}"
                    )
                }
                when (element) {
                    is VertexElement -> vertices.add(
                        VertexDto(
                            id = element.id.value,
                            xMm = element.position.x,
                            yMm = element.position.y,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            levelId = element.levelId.value
                        )
                    )
                    is WallElement -> walls.add(
                        WallDto(
                            id = element.id.value,
                            startVertexId = element.startVertexId.value,
                            endVertexId = element.endVertexId.value,
                            thicknessMm = element.thicknessMm,
                            heightMm = element.heightMm,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            levelId = element.levelId.value,
                            materialId = element.materialId?.value
                        )
                    )
                    is WallOpeningElement -> openings.add(
                        OpeningDto(
                            id = element.id.value,
                            wallId = element.wallId.value,
                            type = element.type.name,
                            offsetFromStartMm = element.offsetFromStartMm,
                            widthMm = element.widthMm,
                            heightMm = element.heightMm,
                            referenceFace = element.referenceFace.name,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            levelId = element.levelId.value,
                            materialId = element.materialId?.value,
                            frameDepthMm = element.frameDepthMm,
                            doorHinge = element.doorConfig?.hinge?.name,
                            doorSwing = element.doorConfig?.swing?.name
                        )
                    )
                    is RoomElement -> rooms.add(
                        RoomDto(
                            id = element.id.value,
                            name = element.name,
                            wallIds = element.wallIds.map { it.value },
                            outline = element.outline.map { PointDto(it.x, it.y) },
                            number = element.number,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            levelId = element.levelId.value
                        )
                    )
                    is CircleElement -> circles.add(
                        CircleDto(
                            id = element.id.value,
                            centerX = element.center.x,
                            centerY = element.center.y,
                            radiusMm = element.radiusMm,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            fill = element.fill?.let { FillDto(it.colorArgb) },
                            levelId = element.levelId.value
                        )
                    )
                    is RectangleElement -> rectangles.add(
                        RectangleDto(
                            id = element.id.value,
                            cornerAXMm = element.cornerA.x,
                            cornerAYMm = element.cornerA.y,
                            cornerBXMm = element.cornerB.x,
                            cornerBYMm = element.cornerB.y,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            fill = element.fill?.let { FillDto(it.colorArgb) },
                            levelId = element.levelId.value
                        )
                    )
                    is PointElement -> points.add(
                        PointElementDto(
                            id = element.id.value,
                            xMm = element.position.x,
                            yMm = element.position.y,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            levelId = element.levelId.value
                        )
                    )
                    is SegmentElement -> segments.add(
                        SegmentElementDto(
                            id = element.id.value,
                            startXMm = element.segment.start.x,
                            startYMm = element.segment.start.y,
                            endXMm = element.segment.end.x,
                            endYMm = element.segment.end.y,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            levelId = element.levelId.value
                        )
                    )
                    is DimensionElement -> dimensions.add(
                        DimensionDto(
                            id = element.id.value,
                            anchorA = toAnchorDto(element.anchorA),
                            anchorB = toAnchorDto(element.anchorB),
                            orientation = element.orientation.name,
                            offsetMm = element.offsetMm,
                            tier = element.tier.toLong(),
                            chainId = element.chainId,
                            generated = element.generated,
                            layerId = element.layerId?.value,
                            visible = element.visible,
                            levelId = element.levelId.value
                        )
                    )
                    is TestOnlyTopologicalElement -> throw PlanValidationException(
                        "TestOnlyTopologicalElement no es persistible (id=${element.id})"
                    )
                }
            }

            val dto = PlanDocumentDto(
                format = PlanPersistence.FORMAT_ID,
                schemaVersion = PlanPersistence.CURRENT_SCHEMA_VERSION,
                project = ProjectMetadataDto(
                    name = metadata.projectName,
                    savedAtEpochMs = metadata.savedAtEpochMs,
                    projectId = metadata.projectId,
                    generation = metadata.generation
                ),
                levels = levelDtos,
                layers = layerDtos,
                materials = materialDtos,
                elements = ElementsDto(
                    vertices = vertices,
                    walls = walls,
                    openings = openings,
                    rooms = rooms,
                    circles = circles,
                    rectangles = rectangles,
                    points = points,
                    segments = segments,
                    dimensions = dimensions
                )
            )
            // Validación completa antes de devolver el DTO: referencias, IDs
            // únicos, restricciones del dominio y coherencia geométrica.
            fromDtoWithLevels(dto)
            return dto
        } catch (e: PlanPersistenceException) {
            throw e
        } catch (e: Exception) {
            throw PlanValidationException(
                "El modelo no se puede persistir: ${e.message}",
                e
            )
        }
    }

    fun fromDto(dto: PlanDocumentDto): Pair<PlanMetadata, Map<GeometryId, GeometryElement>> {
        val decoded = fromDtoWithLevels(dto)
        return decoded.metadata to decoded.elements
    }

    fun fromDtoWithLevels(dto: PlanDocumentDto): DecodedPlanContent {
        if (dto.format != PlanPersistence.FORMAT_ID) {
            throw PlanFormatException(
                "Formato no reconocido: '${dto.format}'"
            )
        }
        val metadata = PlanMetadata(
            projectName = dto.project.name,
            savedAtEpochMs = dto.project.savedAtEpochMs,
            projectId = dto.project.projectId,
            generation = dto.project.generation
        )
        validateMetadata(metadata)

        val levels = linkedMapOf<LevelId, LevelElement>()
        val seenLevelIds = HashSet<String>()
        for (d in dto.levels) {
            if (d.id.isBlank()) {
                throw PlanValidationException("Nivel: identificador vacío")
            }
            if (!seenLevelIds.add(d.id)) {
                throw PlanValidationException("Nivel duplicado: '${d.id}'")
            }
            val level = try {
                LevelElement(
                    id = LevelId(d.id),
                    name = d.name,
                    elevationMm = d.elevationMm,
                    heightMm = d.heightMm,
                    order = d.order
                )
            } catch (e: IllegalArgumentException) {
                throw PlanValidationException("Nivel ${d.id} inválido: ${e.message}", e)
            }
            levels[level.id] = level
        }

        val layers = linkedMapOf<LayerId, LayerElement>()
        val seenLayerIds = HashSet<String>()
        for (d in dto.layers) {
            if (d.id.isBlank()) {
                throw PlanValidationException("Capa: identificador vacío")
            }
            if (!seenLayerIds.add(d.id)) {
                throw PlanValidationException("Capa duplicada: '${d.id}'")
            }
            val layer = try {
                LayerElement(
                    id = LayerId(d.id),
                    name = d.name,
                    visible = d.visible,
                    locked = d.locked,
                    colorArgb = d.colorArgb,
                    lineWidthMm = d.lineWidthMm,
                    printEnabled = d.printEnabled
                )
            } catch (e: IllegalArgumentException) {
                throw PlanValidationException("Capa ${d.id} inválida: ${e.message}", e)
            }
            layers[layer.id] = layer
        }
        try {
            LayerPlan.validateLayers(layers)
        } catch (e: Exception) {
            throw PlanValidationException("Capas inválidas: ${e.message}", e)
        }

        val materials = linkedMapOf<MaterialId, MaterialElement>()
        val seenMaterialIds = HashSet<String>()
        for (d in dto.materials) {
            if (d.id.isBlank()) {
                throw PlanValidationException("Material: identificador vacío")
            }
            if (!seenMaterialIds.add(d.id)) {
                throw PlanValidationException("Material duplicado: '${d.id}'")
            }
            val pattern = try {
                MaterialPattern.valueOf(d.pattern)
            } catch (e: IllegalArgumentException) {
                throw PlanValidationException(
                    "Material ${d.id}: trama inválida '${d.pattern}'",
                    e
                )
            }
            val material = try {
                MaterialElement(
                    id = MaterialId(d.id),
                    name = d.name,
                    category = d.category,
                    colorArgb = d.colorArgb,
                    pattern = pattern
                )
            } catch (e: IllegalArgumentException) {
                throw PlanValidationException("Material ${d.id} inválido: ${e.message}", e)
            }
            materials[material.id] = material
        }
        try {
            MaterialPlan.validateMaterials(materials)
        } catch (e: Exception) {
            throw PlanValidationException("Materiales inválidos: ${e.message}", e)
        }

        val elements = linkedMapOf<GeometryId, GeometryElement>()
        val seenIds = HashSet<String>()
        fun register(id: String, kind: String): GeometryId {
            if (id.isBlank()) {
                throw PlanValidationException("$kind: identificador vacío")
            }
            if (!seenIds.add(id)) {
                throw PlanValidationException("Identificador duplicado: '$id' ($kind)")
            }
            return GeometryId(id)
        }
        fun layer(value: String?): LayerId? {
            if (value == null) return null
            if (value.isBlank()) {
                throw PlanValidationException("layerId vacío no permitido")
            }
            return LayerId(value)
        }
        fun material(value: String?): MaterialId? {
            if (value == null) return null
            if (value.isBlank()) {
                throw PlanValidationException("materialId vacío no permitido")
            }
            return MaterialId(value)
        }
        fun level(value: String): LevelId {
            if (value.isBlank()) {
                throw PlanValidationException("levelId vacío no permitido")
            }
            return LevelId(value)
        }

        try {
            for (d in dto.elements.vertices) {
                val id = register(d.id, "vértice")
                elements[id] = VertexElement(
                    id = id,
                    position = Point2D(d.xMm, d.yMm),
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    levelId = level(d.levelId)
                )
            }
            for (d in dto.elements.walls) {
                val id = register(d.id, "pared")
                if (d.startVertexId.isBlank() || d.endVertexId.isBlank()) {
                    throw PlanValidationException("Pared ${d.id}: referencia de vértice vacía")
                }
                val startId = GeometryId(d.startVertexId)
                val endId = GeometryId(d.endVertexId)
                val start = elements[startId] as? VertexElement
                    ?: throw PlanValidationException(
                        "Pared ${d.id}: vértice inicial '${d.startVertexId}' no existe o no es vértice"
                    )
                val end = elements[endId] as? VertexElement
                    ?: throw PlanValidationException(
                        "Pared ${d.id}: vértice final '${d.endVertexId}' no existe o no es vértice"
                    )
                if (d.thicknessMm <= 0 || !d.thicknessMm.isFinite()) {
                    throw PlanValidationException("Pared ${d.id}: espesor inválido (${d.thicknessMm})")
                }
                if (d.heightMm <= 0 || !d.heightMm.isFinite()) {
                    throw PlanValidationException("Pared ${d.id}: altura inválida (${d.heightMm})")
                }
                elements[id] = WallElement(
                    id = id,
                    startVertexId = startId,
                    endVertexId = endId,
                    thicknessMm = d.thicknessMm,
                    heightMm = d.heightMm,
                    axis = Segment(start.position, end.position),
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    levelId = level(d.levelId),
                    materialId = material(d.materialId)
                )
            }
            for (d in dto.elements.openings) {
                val id = register(d.id, "hueco")
                if (d.wallId.isBlank()) {
                    throw PlanValidationException("Hueco ${d.id}: pared vacía")
                }
                val wall = elements[GeometryId(d.wallId)] as? WallElement
                    ?: throw PlanValidationException(
                        "Hueco ${d.id}: pared '${d.wallId}' no existe o no es pared"
                    )
                val type = try {
                    OpeningType.valueOf(d.type)
                } catch (e: IllegalArgumentException) {
                    throw PlanValidationException(
                        "Hueco ${d.id}: tipo inválido '${d.type}'",
                        e
                    )
                }
                val face = try {
                    WallFace.valueOf(d.referenceFace)
                } catch (e: IllegalArgumentException) {
                    throw PlanValidationException(
                        "Hueco ${d.id}: cara de referencia inválida '${d.referenceFace}'",
                        e
                    )
                }
                if (d.offsetFromStartMm < 0 || !d.offsetFromStartMm.isFinite()) {
                    throw PlanValidationException(
                        "Hueco ${d.id}: offset inválido (${d.offsetFromStartMm})"
                    )
                }
                if (d.widthMm <= 0 || !d.widthMm.isFinite()) {
                    throw PlanValidationException("Hueco ${d.id}: ancho inválido (${d.widthMm})")
                }
                if (d.heightMm <= 0 || !d.heightMm.isFinite()) {
                    throw PlanValidationException("Hueco ${d.id}: altura inválida (${d.heightMm})")
                }
                val frameDepth = d.frameDepthMm
                if (frameDepth != null) {
                    if (type != OpeningType.WINDOW) {
                        throw PlanValidationException(
                            "Hueco ${d.id}: solo las ventanas pueden tener marco " +
                                "(frameDepthMm=$frameDepth)"
                        )
                    }
                    val maxFrame = wall.thicknessMm / 2.0
                    if (!frameDepth.isFinite() || frameDepth <= 0.0 || frameDepth >= maxFrame) {
                        throw PlanValidationException(
                            "Hueco ${d.id}: profundidad de marco inválida (${frameDepth}); " +
                                "debe cumplir 0 < frameDepthMm < espesor/2 (${maxFrame})"
                        )
                    }
                }
                val doorConfig = when {
                    d.doorHinge == null && d.doorSwing == null -> null
                    d.doorHinge != null && d.doorSwing != null -> {
                        val hinge = try {
                            DoorHinge.valueOf(d.doorHinge)
                        } catch (e: IllegalArgumentException) {
                            throw PlanValidationException(
                                "Hueco ${d.id}: bisagra inválida '${d.doorHinge}'",
                                e
                            )
                        }
                        val swing = try {
                            DoorSwing.valueOf(d.doorSwing)
                        } catch (e: IllegalArgumentException) {
                            throw PlanValidationException(
                                "Hueco ${d.id}: sentido de giro inválido '${d.doorSwing}'",
                                e
                            )
                        }
                        DoorConfig(hinge, swing)
                    }
                    else -> throw PlanValidationException(
                        "Hueco ${d.id}: DoorConfig incompleto (doorHinge=${d.doorHinge}, " +
                            "doorSwing=${d.doorSwing})"
                    )
                }
                if (type == OpeningType.DOOR) {
                    if (doorConfig == null) {
                        throw PlanValidationException(
                            "Hueco ${d.id}: las puertas requieren configuración " +
                                "de bisagra y giro (DoorConfig)"
                        )
                    }
                } else if (doorConfig != null) {
                    throw PlanValidationException(
                        "Hueco ${d.id}: solo las puertas pueden tener configuración " +
                            "de bisagra y giro (DoorConfig=$doorConfig)"
                    )
                }
                val placement = PlanGeometry.openingSpan(wall, d.offsetFromStartMm, d.widthMm)
                elements[id] = WallOpeningElement(
                    id = id,
                    wallId = wall.id,
                    type = type,
                    offsetFromStartMm = d.offsetFromStartMm,
                    widthMm = d.widthMm,
                    heightMm = d.heightMm,
                    referenceFace = face,
                    placement = placement,
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    levelId = level(d.levelId),
                    materialId = material(d.materialId),
                    frameDepthMm = frameDepth,
                    doorConfig = doorConfig
                )
            }
            for (d in dto.elements.rooms) {
                val id = register(d.id, "habitación")
                if (d.name.isBlank()) {
                    throw PlanValidationException("Habitación ${d.id}: nombre vacío")
                }
                if (d.wallIds.size < 3) {
                    throw PlanValidationException(
                        "Habitación ${d.id}: necesita al menos 3 paredes"
                    )
                }
                if (d.wallIds.toSet().size != d.wallIds.size) {
                    throw PlanValidationException(
                        "Habitación ${d.id}: wallIds duplicados"
                    )
                }
                val wallIds = d.wallIds.map { raw ->
                    if (raw.isBlank()) {
                        throw PlanValidationException("Habitación ${d.id}: wallId vacío")
                    }
                    val wid = GeometryId(raw)
                    if (elements[wid] !is WallElement) {
                        throw PlanValidationException(
                            "Habitación ${d.id}: pared '$raw' no existe o no es pared"
                        )
                    }
                    wid
                }
                if (d.outline.size < 3) {
                    throw PlanValidationException(
                        "Habitación ${d.id}: contorno con menos de 3 puntos"
                    )
                }
                val outline = d.outline.map { Point2D(it.xMm, it.yMm) }
                elements[id] = RoomElement(
                    id = id,
                    name = d.name,
                    wallIds = wallIds,
                    outline = outline,
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    number = d.number,
                    levelId = level(d.levelId)
                )
            }
            for (d in dto.elements.circles) {
                val id = register(d.id, "círculo")
                if (d.radiusMm <= 0 || !d.radiusMm.isFinite()) {
                    throw PlanValidationException(
                        "Círculo ${d.id}: radio inválido (${d.radiusMm})"
                    )
                }
                elements[id] = CircleElement(
                    id = id,
                    center = Point2D(d.centerX, d.centerY),
                    radiusMm = d.radiusMm,
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    fill = fromFillDto(d.fill, "Círculo ${d.id}"),
                    levelId = level(d.levelId)
                )
            }
            for (d in dto.elements.rectangles) {
                val id = register(d.id, "rectángulo")
                val cornerA = Point2D(d.cornerAXMm, d.cornerAYMm)
                val cornerB = Point2D(d.cornerBXMm, d.cornerBYMm)
                if (!cornerA.x.isFinite() || !cornerA.y.isFinite() ||
                    !cornerB.x.isFinite() || !cornerB.y.isFinite()
                ) {
                    throw PlanValidationException(
                        "Rectángulo ${d.id}: coordenadas no finitas"
                    )
                }
                elements[id] = RectangleElement(
                    id = id,
                    cornerA = cornerA,
                    cornerB = cornerB,
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    fill = fromFillDto(d.fill, "Rectángulo ${d.id}"),
                    levelId = level(d.levelId)
                )
            }
            for (d in dto.elements.points) {
                val id = register(d.id, "punto")
                elements[id] = PointElement(
                    id = id,
                    position = Point2D(d.xMm, d.yMm),
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    levelId = level(d.levelId)
                )
            }
            for (d in dto.elements.segments) {
                val id = register(d.id, "segmento")
                elements[id] = SegmentElement(
                    id = id,
                    segment = Segment(
                        Point2D(d.startXMm, d.startYMm),
                        Point2D(d.endXMm, d.endYMm)
                    ),
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    levelId = level(d.levelId)
                )
            }

            for (d in dto.elements.dimensions) {
                val id = register(d.id, "cota")
                val orientation = try {
                    DimensionOrientation.valueOf(d.orientation)
                } catch (e: IllegalArgumentException) {
                    throw PlanValidationException(
                        "Cota ${d.id}: orientación inválida '${d.orientation}'",
                        e
                    )
                }
                if (d.tier < 1L || d.tier > Int.MAX_VALUE.toLong()) {
                    throw PlanValidationException(
                        "Cota ${d.id}: nivel inválido (${d.tier})"
                    )
                }
                if (!d.offsetMm.isFinite()) {
                    throw PlanValidationException(
                        "Cota ${d.id}: offset no finito (${d.offsetMm})"
                    )
                }
                elements[id] = DimensionElement(
                    id = id,
                    anchorA = fromAnchorDto(d.anchorA, id, "anchorA"),
                    anchorB = fromAnchorDto(d.anchorB, id, "anchorB"),
                    orientation = orientation,
                    offsetMm = d.offsetMm,
                    tier = d.tier.toInt(),
                    chainId = d.chainId,
                    generated = d.generated,
                    layerId = layer(d.layerId),
                    visible = d.visible,
                    levelId = level(d.levelId)
                )
            }

            FloorPlan.validatePlan(elements, levels, layers, materials)
        } catch (e: PlanPersistenceException) {
            throw e
        } catch (e: Exception) {
            throw PlanValidationException(
                "El plano persistido no supera la validación: ${e.message}",
                e
            )
        }
        return DecodedPlanContent(metadata, elements, levels, layers, materials)
    }

    private fun toAnchorDto(anchor: DimensionAnchor): DimensionAnchorDto = when (anchor) {
        is VertexRef -> DimensionAnchorDto(
            kind = "VERTEX",
            elementId = anchor.elementId.value
        )
        is WallPointRef -> DimensionAnchorDto(
            kind = "WALL_POINT",
            elementId = anchor.elementId.value,
            offsetFromStartMm = anchor.offsetFromStartMm
        )
        is WallFaceRef -> DimensionAnchorDto(
            kind = "WALL_FACE",
            elementId = anchor.elementId.value,
            offsetFromStartMm = anchor.offsetFromStartMm,
            face = anchor.face.name
        )
        is OpeningEdgeRef -> DimensionAnchorDto(
            kind = "OPENING_EDGE",
            elementId = anchor.elementId.value,
            edge = anchor.edge.name
        )
    }

    private fun fromAnchorDto(
        dto: DimensionAnchorDto,
        dimensionId: GeometryId,
        field: String
    ): DimensionAnchor {
        if (dto.elementId.isBlank()) {
            throw PlanValidationException(
                "Cota $dimensionId: $field.elementId vacío"
            )
        }
        val elementId = GeometryId(dto.elementId)
        fun requireNoExtra() {
            if (dto.offsetFromStartMm != null || dto.face != null || dto.edge != null) {
                throw PlanValidationException(
                    "Cota $dimensionId: $field tiene campos incompatibles con '${dto.kind}'"
                )
            }
        }
        return when (dto.kind) {
            "VERTEX" -> {
                requireNoExtra()
                VertexRef(elementId)
            }
            "WALL_POINT" -> {
                val offset = dto.offsetFromStartMm
                    ?: throw PlanValidationException(
                        "Cota $dimensionId: $field WALL_POINT sin offsetFromStartMm"
                    )
                if (!offset.isFinite() || offset < 0.0) {
                    throw PlanValidationException(
                        "Cota $dimensionId: $field offset inválido ($offset)"
                    )
                }
                if (dto.face != null || dto.edge != null) {
                    throw PlanValidationException(
                        "Cota $dimensionId: $field WALL_POINT con face/edge no permitidos"
                    )
                }
                WallPointRef(elementId, offset)
            }
            "WALL_FACE" -> {
                val offset = dto.offsetFromStartMm
                    ?: throw PlanValidationException(
                        "Cota $dimensionId: $field WALL_FACE sin offsetFromStartMm"
                    )
                if (!offset.isFinite() || offset < 0.0) {
                    throw PlanValidationException(
                        "Cota $dimensionId: $field offset inválido ($offset)"
                    )
                }
                if (dto.edge != null) {
                    throw PlanValidationException(
                        "Cota $dimensionId: $field WALL_FACE con edge no permitido"
                    )
                }
                val faceName = dto.face
                    ?: throw PlanValidationException(
                        "Cota $dimensionId: $field WALL_FACE sin face"
                    )
                val face = try {
                    WallFace.valueOf(faceName)
                } catch (e: IllegalArgumentException) {
                    throw PlanValidationException(
                        "Cota $dimensionId: $field cara inválida '$faceName'",
                        e
                    )
                }
                WallFaceRef(elementId, face, offset)
            }
            "OPENING_EDGE" -> {
                if (dto.offsetFromStartMm != null || dto.face != null) {
                    throw PlanValidationException(
                        "Cota $dimensionId: $field OPENING_EDGE con offset/face no permitidos"
                    )
                }
                val edgeName = dto.edge
                    ?: throw PlanValidationException(
                        "Cota $dimensionId: $field OPENING_EDGE sin edge"
                    )
                val edge = try {
                    DimensionOpeningEdge.valueOf(edgeName)
                } catch (e: IllegalArgumentException) {
                    throw PlanValidationException(
                        "Cota $dimensionId: $field borde inválido '$edgeName'",
                        e
                    )
                }
                OpeningEdgeRef(elementId, edge)
            }
            else -> throw PlanValidationException(
                "Cota $dimensionId: $field tipo de ancla inválido '${dto.kind}'"
            )
        }
    }

    private fun fromFillDto(dto: FillDto?, owner: String): FillStyle? {
        if (dto == null) return null
        if (dto.colorArgb !in 0L..0xFFFF_FFFFL) {
            throw PlanValidationException(
                "$owner: color de relleno inválido (${dto.colorArgb})"
            )
        }
        return FillStyle(dto.colorArgb)
    }

    private fun validateMetadata(metadata: PlanMetadata) {
        if (metadata.projectName.isBlank()) {
            throw PlanValidationException("El nombre del proyecto no puede estar vacío")
        }
        if (metadata.savedAtEpochMs < 0) {
            throw PlanValidationException(
                "savedAtEpochMs no puede ser negativo: ${metadata.savedAtEpochMs}"
            )
        }
        if (metadata.projectId.isBlank()) {
            throw PlanValidationException("El identificador de proyecto no puede estar vacío")
        }
        if (metadata.generation < 1L) {
            throw PlanValidationException(
                "La generación del proyecto debe ser >= 1: ${metadata.generation}"
            )
        }
    }
}
