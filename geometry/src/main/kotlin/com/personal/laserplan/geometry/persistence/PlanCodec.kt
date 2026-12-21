package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LayerPlan
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.OpeningType

/**
 * Codec JSON estricto de planes con esquema versionado y migraciones explícitas.
 *
 * - Rechaza JSON corrupto/truncado, claves duplicadas y contenido adicional.
 * - Rechaza campos desconocidos o faltantes en el esquema actual.
 * - Rechaza versiones futuras con [PlanUnsupportedVersionException].
 * - Aplica migraciones contiguas `version -> version + 1` hasta la versión actual.
 * - Mantiene determinismo: campos ordenados y elementos ordenados por ID.
 */
internal class PlanCodec(
    val currentSchemaVersion: Int = PlanPersistence.CURRENT_SCHEMA_VERSION,
    val migrations: List<PlanSchemaMigration> = defaultMigrations()
) {

    init {
        require(currentSchemaVersion >= 1) {
            "currentSchemaVersion debe ser >= 1: $currentSchemaVersion"
        }
    }

    fun decode(text: String): LoadedPlan {
        val root = parseJson(text)
        val originalVersion = readSchemaVersion(root)
        val format = requireString(root, "format", "$")
        if (format != PlanPersistence.FORMAT_ID) {
            throw PlanFormatException(
                "Formato no reconocido: '$format' (esperado '${PlanPersistence.FORMAT_ID}')"
            )
        }
        if (originalVersion > currentSchemaVersion) {
            throw PlanUnsupportedVersionException(
                foundVersion = originalVersion,
                supportedVersion = currentSchemaVersion
            )
        }

        var currentVersion = originalVersion
        var dom = root
        while (currentVersion < currentSchemaVersion) {
            val expectedNext = currentVersion + 1
            val migration = migrations.firstOrNull {
                it.fromVersion == currentVersion && it.toVersion == expectedNext
            } ?: throw PlanMigrationException(
                "No hay migración disponible de versión $currentVersion a $expectedNext"
            )
            dom = try {
                migration.transform(dom.toMutableMap())
            } catch (e: PlanPersistenceException) {
                throw e
            } catch (e: Exception) {
                throw PlanMigrationException(
                    "Error durante la migración de versión $currentVersion a $expectedNext: ${e.message}",
                    e
                )
            }
            dom["schemaVersion"] = expectedNext.toLong()
            currentVersion = expectedNext
        }

        validateAllowedKeys(dom, ROOT_KEYS, "$")
        val versionValue = requireLong(dom, "schemaVersion", "$")
        if (versionValue != currentSchemaVersion.toLong()) {
            throw PlanFormatException(
                "schemaVersion incoherente tras migración: $versionValue"
            )
        }
        val formatAfter = requireString(dom, "format", "$")
        if (formatAfter != PlanPersistence.FORMAT_ID) {
            throw PlanFormatException("Formato alterado tras migración: '$formatAfter'")
        }

        val project = requireObject(dom, "project", "$")
        validateAllowedKeys(project, PROJECT_KEYS, "$.project")
        val projectName = requireString(project, "name", "$.project")
        val savedAt = requireLong(project, "savedAtEpochMs", "$.project")
        val projectId = requireString(project, "projectId", "$.project")
        val generation = requireLong(project, "generation", "$.project")

        val levelsDto = parseLevels(requireArray(dom, "levels", "$"), "$.levels")
        val layersDto = parseLayers(requireArray(dom, "layers", "$"), "$.layers")
        val materialsDto = parseMaterials(requireArray(dom, "materials", "$"), "$.materials")

        val elementsObj = requireObject(dom, "elements", "$")
        validateAllowedKeys(elementsObj, ELEMENTS_KEYS, "$.elements")
        val elementsDto = parseElements(elementsObj)

        val dto = PlanDocumentDto(
            format = PlanPersistence.FORMAT_ID,
            schemaVersion = currentSchemaVersion,
            project = ProjectMetadataDto(
                name = projectName,
                savedAtEpochMs = savedAt,
                projectId = projectId,
                generation = generation
            ),
            levels = levelsDto,
            layers = layersDto,
            materials = materialsDto,
            elements = elementsDto
        )
        val decoded = PlanDtoMapper.fromDtoWithLevels(dto)
        val metadata = decoded.metadata
        return LoadedPlan(
            projectName = metadata.projectName,
            savedAtEpochMs = metadata.savedAtEpochMs,
            projectId = metadata.projectId,
            generation = metadata.generation,
            sourceSchemaVersion = originalVersion,
            elements = decoded.elements,
            levels = decoded.levels,
            layers = decoded.layers,
            materials = decoded.materials
        )
    }

    fun encode(metadata: PlanMetadata, elements: Map<GeometryId, GeometryElement>): String {
        val dto = PlanDtoMapper.toDto(metadata, elements)
        val dom = dtoToMap(dto)
        dom["schemaVersion"] = currentSchemaVersion.toLong()
        return JsonWriter().write(dom)
    }

    fun encode(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>
    ): String = encode(metadata, elements, levels, LayerPlan.implicitLayers(elements), emptyMap())

    fun encode(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>,
        layers: Map<LayerId, LayerElement>,
        materials: Map<MaterialId, MaterialElement>
    ): String {
        val dto = PlanDtoMapper.toDto(metadata, elements, levels, layers, materials)
        val dom = dtoToMap(dto)
        dom["schemaVersion"] = currentSchemaVersion.toLong()
        return JsonWriter().write(dom)
    }

    private fun parseJson(text: String): MutableMap<String, Any?> {
        if (text.isBlank()) {
            throw PlanFormatException("Entrada vacía")
        }
        val tokens = JsonLexer(text).tokenize()
        val result = JsonParser(tokens).parse()
        return result as? MutableMap<String, Any?>
            ?: throw PlanFormatException("El documento JSON debe ser un objeto raíz")
    }

    private fun readSchemaVersion(root: Map<String, Any?>): Int {
        val raw = root["schemaVersion"]
            ?: throw PlanFormatException("Campo 'schemaVersion' no encontrado")
        val value = when (raw) {
            is Long -> {
                if (raw < 1L || raw > Int.MAX_VALUE.toLong()) {
                    throw PlanFormatException("Versión de esquema inválida: $raw")
                }
                raw.toInt()
            }
            else -> throw PlanFormatException(
                "Campo 'schemaVersion' debe ser un entero: ${typeName(raw)}"
            )
        }
        return value
    }

    private fun parseLevels(raw: List<*>, parentPath: String): List<LevelDto> =
        raw.mapIndexed { i, item ->
            val path = "$parentPath[$i]"
            val map = item as? Map<*, *>
                ?: throw PlanFormatException("$path debe ser un objeto")
            @Suppress("UNCHECKED_CAST")
            val o = map as Map<String, Any?>
            validateAllowedKeys(o, LEVEL_KEYS, path)
            val orderLong = requireLong(o, "order", path)
            if (orderLong < 0L || orderLong > Int.MAX_VALUE.toLong()) {
                throw PlanFormatException("$path.order fuera de rango: $orderLong")
            }
            LevelDto(
                id = requireString(o, "id", path),
                name = requireString(o, "name", path),
                elevationMm = requireDouble(o, "elevationMm", path),
                heightMm = requireDouble(o, "heightMm", path),
                order = orderLong.toInt()
            )
        }

    private fun parseLayers(raw: List<*>, parentPath: String): List<LayerDto> =
        raw.mapIndexed { i, item ->
            val path = "$parentPath[$i]"
            val map = item as? Map<*, *>
                ?: throw PlanFormatException("$path debe ser un objeto")
            @Suppress("UNCHECKED_CAST")
            val o = map as Map<String, Any?>
            validateAllowedKeys(o, LAYER_KEYS, path)
            LayerDto(
                id = requireString(o, "id", path),
                name = requireString(o, "name", path),
                visible = requireBoolean(o, "visible", path),
                locked = requireBoolean(o, "locked", path),
                colorArgb = requireLong(o, "colorArgb", path),
                lineWidthMm = requireDouble(o, "lineWidthMm", path),
                printEnabled = requireBoolean(o, "printEnabled", path)
            )
        }

    private fun parseMaterials(raw: List<*>, parentPath: String): List<MaterialDto> =
        raw.mapIndexed { i, item ->
            val path = "$parentPath[$i]"
            val map = item as? Map<*, *>
                ?: throw PlanFormatException("$path debe ser un objeto")
            @Suppress("UNCHECKED_CAST")
            val o = map as Map<String, Any?>
            validateAllowedKeys(o, MATERIAL_KEYS, path)
            MaterialDto(
                id = requireString(o, "id", path),
                name = requireString(o, "name", path),
                category = requireString(o, "category", path),
                colorArgb = requireLong(o, "colorArgb", path),
                pattern = requireString(o, "pattern", path)
            )
        }

    private fun parseElements(obj: Map<String, Any?>): ElementsDto = ElementsDto(
        vertices = parseArrayOfObjects(obj, "vertices", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.vertices[$i]"
            validateAllowedKeys(o, VERTEX_KEYS, path)
            VertexDto(
                id = requireString(o, "id", path),
                xMm = requireDouble(o, "xMm", path),
                yMm = requireDouble(o, "yMm", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                levelId = requireString(o, "levelId", path)
            )
        },
        walls = parseArrayOfObjects(obj, "walls", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.walls[$i]"
            validateAllowedKeys(o, WALL_KEYS, path)
            WallDto(
                id = requireString(o, "id", path),
                startVertexId = requireString(o, "startVertexId", path),
                endVertexId = requireString(o, "endVertexId", path),
                thicknessMm = requireDouble(o, "thicknessMm", path),
                heightMm = requireDouble(o, "heightMm", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                levelId = requireString(o, "levelId", path),
                materialId = requireNullableString(o, "materialId", path)
            )
        },
        openings = parseArrayOfObjects(obj, "openings", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.openings[$i]"
            validateAllowedKeys(o, OPENING_KEYS, path)
            OpeningDto(
                id = requireString(o, "id", path),
                wallId = requireString(o, "wallId", path),
                type = requireString(o, "type", path),
                offsetFromStartMm = requireDouble(o, "offsetFromStartMm", path),
                widthMm = requireDouble(o, "widthMm", path),
                heightMm = requireDouble(o, "heightMm", path),
                referenceFace = requireString(o, "referenceFace", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                levelId = requireString(o, "levelId", path),
                materialId = requireNullableString(o, "materialId", path),
                frameDepthMm = requireNullableDouble(o, "frameDepthMm", path),
                doorHinge = requireNullableString(o, "doorHinge", path),
                doorSwing = requireNullableString(o, "doorSwing", path)
            )
        },
        rooms = parseArrayOfObjects(obj, "rooms", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.rooms[$i]"
            validateAllowedKeys(o, ROOM_KEYS, path)
            val wallIds = requireStringList(o, "wallIds", path)
            val outline = requireArray(o, "outline", path).mapIndexed { j, raw ->
                val pointPath = "$path.outline[$j]"
                val pointObj = raw as? Map<*, *>
                    ?: throw PlanFormatException("$pointPath debe ser un objeto")
                @Suppress("UNCHECKED_CAST")
                val p = pointObj as Map<String, Any?>
                validateAllowedKeys(p, POINT_KEYS, pointPath)
                PointDto(
                    xMm = requireDouble(p, "xMm", pointPath),
                    yMm = requireDouble(p, "yMm", pointPath)
                )
            }
            RoomDto(
                id = requireString(o, "id", path),
                name = requireString(o, "name", path),
                wallIds = wallIds,
                outline = outline,
                number = requireString(o, "number", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                levelId = requireString(o, "levelId", path)
            )
        },
        circles = parseArrayOfObjects(obj, "circles", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.circles[$i]"
            validateAllowedKeys(o, CIRCLE_KEYS, path)
            CircleDto(
                id = requireString(o, "id", path),
                centerX = requireDouble(o, "centerX", path),
                centerY = requireDouble(o, "centerY", path),
                radiusMm = requireDouble(o, "radiusMm", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                fill = parseFill(o, "fill", path),
                levelId = requireString(o, "levelId", path)
            )
        },
        rectangles = parseArrayOfObjects(obj, "rectangles", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.rectangles[$i]"
            validateAllowedKeys(o, RECTANGLE_KEYS, path)
            RectangleDto(
                id = requireString(o, "id", path),
                cornerAXMm = requireDouble(o, "cornerAXMm", path),
                cornerAYMm = requireDouble(o, "cornerAYMm", path),
                cornerBXMm = requireDouble(o, "cornerBXMm", path),
                cornerBYMm = requireDouble(o, "cornerBYMm", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                fill = parseFill(o, "fill", path),
                levelId = requireString(o, "levelId", path)
            )
        },
        points = parseArrayOfObjects(obj, "points", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.points[$i]"
            validateAllowedKeys(o, POINT_ELEMENT_KEYS, path)
            PointElementDto(
                id = requireString(o, "id", path),
                xMm = requireDouble(o, "xMm", path),
                yMm = requireDouble(o, "yMm", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                levelId = requireString(o, "levelId", path)
            )
        },
        segments = parseArrayOfObjects(obj, "segments", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.segments[$i]"
            validateAllowedKeys(o, SEGMENT_ELEMENT_KEYS, path)
            SegmentElementDto(
                id = requireString(o, "id", path),
                startXMm = requireDouble(o, "startXMm", path),
                startYMm = requireDouble(o, "startYMm", path),
                endXMm = requireDouble(o, "endXMm", path),
                endYMm = requireDouble(o, "endYMm", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                levelId = requireString(o, "levelId", path)
            )
        },
        dimensions = parseArrayOfObjects(obj, "dimensions", "$.elements").mapIndexed { i, o ->
            val path = "$.elements.dimensions[$i]"
            validateAllowedKeys(o, DIMENSION_KEYS, path)
            DimensionDto(
                id = requireString(o, "id", path),
                anchorA = parseDimensionAnchor(o, "anchorA", path),
                anchorB = parseDimensionAnchor(o, "anchorB", path),
                orientation = requireString(o, "orientation", path),
                offsetMm = requireDouble(o, "offsetMm", path),
                tier = requireLong(o, "tier", path),
                chainId = requireNullableString(o, "chainId", path),
                generated = requireBoolean(o, "generated", path),
                layerId = requireNullableString(o, "layerId", path),
                visible = requireBoolean(o, "visible", path),
                levelId = requireString(o, "levelId", path)
            )
        }
    )

    private fun parseFill(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): FillDto? {
        if (key !in obj) {
            throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        }
        val raw = obj[key]
        if (raw == null) return null
        val map = raw as? Map<*, *>
            ?: throw PlanFormatException("$parentPath.$key debe ser un objeto o null")
        @Suppress("UNCHECKED_CAST")
        val fillObj = map as Map<String, Any?>
        validateAllowedKeys(fillObj, FILL_KEYS, "$parentPath.$key")
        return FillDto(requireLong(fillObj, "colorArgb", "$parentPath.$key"))
    }

    private fun parseDimensionAnchor(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): DimensionAnchorDto {
        val map = requireObject(obj, key, parentPath)
        val path = "$parentPath.$key"
        validateAllowedKeys(map, ANCHOR_KEYS, path)
        return DimensionAnchorDto(
            kind = requireString(map, "kind", path),
            elementId = requireString(map, "elementId", path),
            offsetFromStartMm = requireNullableDouble(map, "offsetFromStartMm", path),
            face = requireNullableString(map, "face", path),
            edge = requireNullableString(map, "edge", path)
        )
    }

    private fun requireNullableDouble(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): Double? {
        if (key !in obj) {
            throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        }
        val value = obj[key] ?: return null
        val result = when (value) {
            is Double -> value
            is Long -> value.toDouble()
            else -> throw PlanFormatException(
                "$parentPath.$key debe ser numérico o null (encontrado ${typeName(value)})"
            )
        }
        if (!result.isFinite()) {
            throw PlanFormatException("$parentPath.$key no es finito")
        }
        return result
    }

    private fun parseArrayOfObjects(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): List<Map<String, Any?>> {
        val raw = requireArray(obj, key, parentPath)
        return raw.mapIndexed { index, item ->
            val map = item as? Map<*, *>
                ?: throw PlanFormatException("$parentPath.$key[$index] debe ser un objeto")
            @Suppress("UNCHECKED_CAST")
            map as Map<String, Any?>
        }
    }

    private fun requireArray(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): List<*> {
        val value = obj[key]
            ?: throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        return value as? List<*>
            ?: throw PlanFormatException(
                "$parentPath.$key debe ser un array (encontrado ${typeName(value)})"
            )
    }

    private fun requireObject(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): Map<String, Any?> {
        val value = obj[key]
            ?: throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        val map = value as? Map<*, *>
            ?: throw PlanFormatException(
                "$parentPath.$key debe ser un objeto (encontrado ${typeName(value)})"
            )
        @Suppress("UNCHECKED_CAST")
        return map as Map<String, Any?>
    }

    private fun requireString(obj: Map<String, Any?>, key: String, parentPath: String): String {
        val value = obj[key]
            ?: throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        return value as? String
            ?: throw PlanFormatException(
                "$parentPath.$key debe ser una cadena (encontrado ${typeName(value)})"
            )
    }

    private fun requireNullableString(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): String? {
        if (key !in obj) {
            throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        }
        val value = obj[key] ?: return null
        return value as? String
            ?: throw PlanFormatException(
                "$parentPath.$key debe ser cadena o null (encontrado ${typeName(value)})"
            )
    }

    private fun requireBoolean(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): Boolean {
        val value = obj[key]
            ?: throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        return value as? Boolean
            ?: throw PlanFormatException(
                "$parentPath.$key debe ser booleano (encontrado ${typeName(value)})"
            )
    }

    private fun requireLong(obj: Map<String, Any?>, key: String, parentPath: String): Long {
        val value = obj[key]
            ?: throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        return value as? Long
            ?: throw PlanFormatException(
                "$parentPath.$key debe ser un entero (encontrado ${typeName(value)})"
            )
    }

    private fun requireDouble(obj: Map<String, Any?>, key: String, parentPath: String): Double {
        val value = obj[key]
            ?: throw PlanFormatException("$parentPath: campo '$key' no encontrado")
        val result = when (value) {
            is Double -> value
            is Long -> value.toDouble()
            else -> throw PlanFormatException(
                "$parentPath.$key debe ser numérico (encontrado ${typeName(value)})"
            )
        }
        if (!result.isFinite()) {
            throw PlanFormatException("$parentPath.$key no es finito")
        }
        return result
    }

    private fun requireStringList(
        obj: Map<String, Any?>,
        key: String,
        parentPath: String
    ): List<String> {
        val raw = requireArray(obj, key, parentPath)
        return raw.mapIndexed { index, item ->
            item as? String
                ?: throw PlanFormatException(
                    "$parentPath.$key[$index] debe ser una cadena"
                )
        }
    }

    private fun validateAllowedKeys(
        obj: Map<String, Any?>,
        allowed: Set<String>,
        path: String
    ) {
        val unknown = obj.keys.filter { it !in allowed }
        if (unknown.isNotEmpty()) {
            throw PlanFormatException(
                "$path: campos desconocidos ${unknown.sorted()}"
            )
        }
        val missing = allowed.filter { it !in obj }
        if (missing.isNotEmpty()) {
            throw PlanFormatException(
                "$path: faltan campos obligatorios ${missing.sorted()}"
            )
        }
    }

    private fun typeName(value: Any?): String = when (value) {
        null -> "null"
        is String -> "cadena"
        is Long, is Double, is Int -> "número"
        is Boolean -> "booleano"
        is List<*> -> "array"
        is Map<*, *> -> "objeto"
        else -> value::class.simpleName ?: "desconocido"
    }

    private fun dtoToMap(dto: PlanDocumentDto): MutableMap<String, Any?> {
        val levels = dto.levels.sortedBy { it.id }.map { l ->
            linkedMapOf<String, Any?>(
                "id" to l.id,
                "name" to l.name,
                "elevationMm" to l.elevationMm,
                "heightMm" to l.heightMm,
                "order" to l.order.toLong()
            )
        }
        val layers = dto.layers.sortedBy { it.id }.map { l ->
            linkedMapOf<String, Any?>(
                "id" to l.id,
                "name" to l.name,
                "visible" to l.visible,
                "locked" to l.locked,
                "colorArgb" to l.colorArgb,
                "lineWidthMm" to l.lineWidthMm,
                "printEnabled" to l.printEnabled
            )
        }
        val materials = dto.materials.sortedBy { it.id }.map { m ->
            linkedMapOf<String, Any?>(
                "id" to m.id,
                "name" to m.name,
                "category" to m.category,
                "colorArgb" to m.colorArgb,
                "pattern" to m.pattern
            )
        }
        val vertices = dto.elements.vertices.sortedBy { it.id }.map { v ->
            linkedMapOf<String, Any?>(
                "id" to v.id,
                "xMm" to v.xMm,
                "yMm" to v.yMm,
                "layerId" to v.layerId,
                "visible" to v.visible,
                "levelId" to v.levelId
            )
        }
        val walls = dto.elements.walls.sortedBy { it.id }.map { w ->
            linkedMapOf<String, Any?>(
                "id" to w.id,
                "startVertexId" to w.startVertexId,
                "endVertexId" to w.endVertexId,
                "thicknessMm" to w.thicknessMm,
                "heightMm" to w.heightMm,
                "layerId" to w.layerId,
                "visible" to w.visible,
                "levelId" to w.levelId,
                "materialId" to w.materialId
            )
        }
        val openings = dto.elements.openings.sortedBy { it.id }.map { o ->
            linkedMapOf<String, Any?>(
                "id" to o.id,
                "wallId" to o.wallId,
                "type" to o.type,
                "offsetFromStartMm" to o.offsetFromStartMm,
                "widthMm" to o.widthMm,
                "heightMm" to o.heightMm,
                "referenceFace" to o.referenceFace,
                "layerId" to o.layerId,
                "visible" to o.visible,
                "levelId" to o.levelId,
                "materialId" to o.materialId,
                "frameDepthMm" to o.frameDepthMm,
                "doorHinge" to o.doorHinge,
                "doorSwing" to o.doorSwing
            )
        }
        val rooms = dto.elements.rooms.sortedBy { it.id }.map { r ->
            linkedMapOf<String, Any?>(
                "id" to r.id,
                "name" to r.name,
                "wallIds" to r.wallIds.toList(),
                "outline" to r.outline.map {
                    linkedMapOf<String, Any?>("xMm" to it.xMm, "yMm" to it.yMm)
                },
                "number" to r.number,
                "layerId" to r.layerId,
                "visible" to r.visible,
                "levelId" to r.levelId
            )
        }
        val circles = dto.elements.circles.sortedBy { it.id }.map { c ->
            linkedMapOf<String, Any?>(
                "id" to c.id,
                "centerX" to c.centerX,
                "centerY" to c.centerY,
                "radiusMm" to c.radiusMm,
                "layerId" to c.layerId,
                "visible" to c.visible,
                "fill" to fillToMap(c.fill),
                "levelId" to c.levelId
            )
        }
        val rectangles = dto.elements.rectangles.sortedBy { it.id }.map { r ->
            linkedMapOf<String, Any?>(
                "id" to r.id,
                "cornerAXMm" to r.cornerAXMm,
                "cornerAYMm" to r.cornerAYMm,
                "cornerBXMm" to r.cornerBXMm,
                "cornerBYMm" to r.cornerBYMm,
                "layerId" to r.layerId,
                "visible" to r.visible,
                "fill" to fillToMap(r.fill),
                "levelId" to r.levelId
            )
        }
        val points = dto.elements.points.sortedBy { it.id }.map { p ->
            linkedMapOf<String, Any?>(
                "id" to p.id,
                "xMm" to p.xMm,
                "yMm" to p.yMm,
                "layerId" to p.layerId,
                "visible" to p.visible,
                "levelId" to p.levelId
            )
        }
        val segments = dto.elements.segments.sortedBy { it.id }.map { s ->
            linkedMapOf<String, Any?>(
                "id" to s.id,
                "startXMm" to s.startXMm,
                "startYMm" to s.startYMm,
                "endXMm" to s.endXMm,
                "endYMm" to s.endYMm,
                "layerId" to s.layerId,
                "visible" to s.visible,
                "levelId" to s.levelId
            )
        }
        val dimensions = dto.elements.dimensions.sortedBy { it.id }.map { d ->
            linkedMapOf<String, Any?>(
                "id" to d.id,
                "anchorA" to anchorToMap(d.anchorA),
                "anchorB" to anchorToMap(d.anchorB),
                "orientation" to d.orientation,
                "offsetMm" to d.offsetMm,
                "tier" to d.tier,
                "chainId" to d.chainId,
                "generated" to d.generated,
                "layerId" to d.layerId,
                "visible" to d.visible,
                "levelId" to d.levelId
            )
        }
        val elements = linkedMapOf<String, Any?>(
            "vertices" to vertices,
            "walls" to walls,
            "openings" to openings,
            "rooms" to rooms,
            "circles" to circles,
            "rectangles" to rectangles,
            "points" to points,
            "segments" to segments,
            "dimensions" to dimensions
        )
        val project = linkedMapOf<String, Any?>(
            "name" to dto.project.name,
            "savedAtEpochMs" to dto.project.savedAtEpochMs,
            "projectId" to dto.project.projectId,
            "generation" to dto.project.generation
        )
        return linkedMapOf(
            "format" to dto.format,
            "schemaVersion" to dto.schemaVersion.toLong(),
            "project" to project,
            "levels" to levels,
            "layers" to layers,
            "materials" to materials,
            "elements" to elements
        )
    }

    private fun fillToMap(fill: FillDto?): Any? =
        fill?.let { linkedMapOf<String, Any?>("colorArgb" to it.colorArgb) }

    private fun anchorToMap(anchor: DimensionAnchorDto): Map<String, Any?> =
        linkedMapOf(
            "kind" to anchor.kind,
            "elementId" to anchor.elementId,
            "offsetFromStartMm" to anchor.offsetFromStartMm,
            "face" to anchor.face,
            "edge" to anchor.edge
        )

    companion object {
        private val ROOT_KEYS = setOf(
            "format", "schemaVersion", "project", "levels", "layers", "materials", "elements"
        )
        private val V1_ROOT_KEYS = setOf("format", "schemaVersion", "project", "elements")
        private val V2_ROOT_KEYS = setOf("format", "schemaVersion", "project", "levels", "elements")
        private val V3_ROOT_KEYS = ROOT_KEYS
        private val V4_ROOT_KEYS = ROOT_KEYS
        private val PROJECT_KEYS = setOf("name", "savedAtEpochMs", "projectId", "generation")
        private val LEVEL_KEYS = setOf("id", "name", "elevationMm", "heightMm", "order")
        private val LAYER_KEYS = setOf(
            "id", "name", "visible", "locked", "colorArgb", "lineWidthMm", "printEnabled"
        )
        private val MATERIAL_KEYS = setOf(
            "id", "name", "category", "colorArgb", "pattern"
        )
        private val ELEMENTS_KEYS = setOf(
            "vertices", "walls", "openings", "rooms", "circles", "rectangles",
            "points", "segments", "dimensions"
        )
        private val LEVEL_ASSIGNED_ELEMENT_ARRAYS = ELEMENTS_KEYS
        private val VERTEX_KEYS = setOf("id", "xMm", "yMm", "layerId", "visible", "levelId")
        private val WALL_KEYS = setOf(
            "id", "startVertexId", "endVertexId", "thicknessMm", "heightMm",
            "layerId", "visible", "levelId", "materialId"
        )
        private val OPENING_KEYS = setOf(
            "id", "wallId", "type", "offsetFromStartMm", "widthMm", "heightMm",
            "referenceFace", "layerId", "visible", "levelId", "materialId",
            "frameDepthMm", "doorHinge", "doorSwing"
        )
        private val ROOM_KEYS = setOf(
            "id", "name", "wallIds", "outline", "number", "layerId", "visible", "levelId"
        )
        private val POINT_KEYS = setOf("xMm", "yMm")
        private val CIRCLE_KEYS = setOf(
            "id", "centerX", "centerY", "radiusMm", "layerId", "visible", "fill", "levelId"
        )
        private val RECTANGLE_KEYS = setOf(
            "id", "cornerAXMm", "cornerAYMm", "cornerBXMm", "cornerBYMm",
            "layerId", "visible", "fill", "levelId"
        )
        private val FILL_KEYS = setOf("colorArgb")
        private val DIMENSION_KEYS = setOf(
            "id", "anchorA", "anchorB", "orientation", "offsetMm", "tier",
            "chainId", "generated", "layerId", "visible", "levelId"
        )
        private val ANCHOR_KEYS = setOf(
            "kind", "elementId", "offsetFromStartMm", "face", "edge"
        )
        private val POINT_ELEMENT_KEYS = setOf(
            "id", "xMm", "yMm", "layerId", "visible", "levelId"
        )
        private val SEGMENT_ELEMENT_KEYS = setOf(
            "id", "startXMm", "startYMm", "endXMm", "endYMm",
            "layerId", "visible", "levelId"
        )

        fun defaultMigrations(): List<PlanSchemaMigration> = listOf(
            PlanSchemaMigration(1, 2, ::migrateV1ToV2),
            PlanSchemaMigration(2, 3, ::migrateV2ToV3),
            PlanSchemaMigration(3, 4, ::migrateV3ToV4),
            PlanSchemaMigration(4, 5, ::migrateV4ToV5)
        )

        /**
         * Migración explícita v4 → v5 (F6.5.1.2):
         * - rechaza campos desconocidos del esquema v4 (en particular
         *   `doorHinge`/`doorSwing` ya presentes en un documento v4);
         * - añade `doorHinge`/`doorSwing` a todos los huecos: `START`/`LEFT`
         *   para puertas existentes (reproduce el símbolo D-B1 vigente) y
         *   `null` para ventanas y pasos.
         */
        internal fun migrateV4ToV5(root: JsonObject): JsonObject {
            val unknownRoot = root.keys - V4_ROOT_KEYS
            if (unknownRoot.isNotEmpty()) {
                throw PlanFormatException(
                    "v4: campos desconocidos ${unknownRoot.sorted()}"
                )
            }
            val elements = root["elements"]
            if (elements is MutableMap<*, *>) {
                @Suppress("UNCHECKED_CAST")
                val elementsMap = elements as MutableMap<String, Any?>
                val openings = elementsMap["openings"]
                if (openings is List<*>) {
                    for (item in openings) {
                        if (item !is MutableMap<*, *>) continue
                        @Suppress("UNCHECKED_CAST")
                        val itemMap = item as MutableMap<String, Any?>
                        if (itemMap.containsKey("doorHinge") || itemMap.containsKey("doorSwing")) {
                            throw PlanFormatException(
                                "v4: campos desconocidos 'doorHinge'/'doorSwing' en $.elements.openings"
                            )
                        }
                        val isDoor = itemMap["type"] == OpeningType.DOOR.name
                        itemMap["doorHinge"] = if (isDoor) DoorHinge.START.name else null
                        itemMap["doorSwing"] = if (isDoor) DoorSwing.LEFT.name else null
                    }
                }
            }
            return root
        }

        /**
         * Migración explícita v3 → v4:
         * - rechaza campos desconocidos del esquema v3 (en particular
         *   `frameDepthMm` ya presente en un documento v3);
         * - añade `frameDepthMm: null` a todos los huecos existentes para que
         *   las ventanas legacy conserven su símbolo simplificado y las
         *   puertas/pasos queden con marco nulo.
         */
        internal fun migrateV3ToV4(root: JsonObject): JsonObject {
            val unknownRoot = root.keys - V3_ROOT_KEYS
            if (unknownRoot.isNotEmpty()) {
                throw PlanFormatException(
                    "v3: campos desconocidos ${unknownRoot.sorted()}"
                )
            }
            val elements = root["elements"]
            if (elements is MutableMap<*, *>) {
                @Suppress("UNCHECKED_CAST")
                val elementsMap = elements as MutableMap<String, Any?>
                val openings = elementsMap["openings"]
                if (openings is List<*>) {
                    for (item in openings) {
                        if (item !is MutableMap<*, *>) continue
                        @Suppress("UNCHECKED_CAST")
                        val itemMap = item as MutableMap<String, Any?>
                        if (itemMap.containsKey("frameDepthMm")) {
                            throw PlanFormatException(
                                "v3: campo desconocido 'frameDepthMm' en $.elements.openings"
                            )
                        }
                        itemMap["frameDepthMm"] = null
                    }
                }
            }
            return root
        }

        /**
         * Migración explícita v2 → v3:
         * - rechaza campos desconocidos del esquema v2;
         * - añade la capa predeterminada determinista;
         * - sintetiza una capa por cada `layerId` no nulo existente,
         *   conservando exactamente su ID y sin reasignar `null`;
         * - añade catálogo de materiales vacío y `materialId = null` en
         *   paredes y huecos.
         */
        internal fun migrateV2ToV3(root: JsonObject): JsonObject {
            val unknownRoot = root.keys - V2_ROOT_KEYS
            if (unknownRoot.isNotEmpty()) {
                throw PlanFormatException(
                    "v2: campos desconocidos ${unknownRoot.sorted()}"
                )
            }
            val elements = root["elements"]
            if (elements is MutableMap<*, *>) {
                @Suppress("UNCHECKED_CAST")
                val elementsMap = elements as MutableMap<String, Any?>
                val referencedLayerIds = sortedSetOf<String>()
                for (arrayKey in LEVEL_ASSIGNED_ELEMENT_ARRAYS) {
                    val array = elementsMap[arrayKey] ?: continue
                    if (array !is List<*>) continue
                    for (item in array) {
                        if (item !is MutableMap<*, *>) continue
                        @Suppress("UNCHECKED_CAST")
                        val itemMap = item as MutableMap<String, Any?>
                        if (!itemMap.containsKey("layerId")) continue
                        val raw = itemMap["layerId"]
                        if (raw != null) {
                            if (raw !is String) {
                                throw PlanFormatException(
                                    "v2: layerId inválido en $.elements.$arrayKey"
                                )
                            }
                            referencedLayerIds.add(raw)
                        }
                    }
                }
                for (arrayKey in listOf("walls", "openings")) {
                    val array = elementsMap[arrayKey] ?: continue
                    if (array !is List<*>) continue
                    for (item in array) {
                        if (item !is MutableMap<*, *>) continue
                        @Suppress("UNCHECKED_CAST")
                        val itemMap = item as MutableMap<String, Any?>
                        if (itemMap.containsKey("materialId")) {
                            throw PlanFormatException(
                                "v2: campo desconocido 'materialId' en $.elements.$arrayKey"
                            )
                        }
                        itemMap["materialId"] = null
                    }
                }
                val layers = mutableListOf<Any?>()
                layers.add(layerToMap(LayerElement.DEFAULT))
                for (id in referencedLayerIds) {
                    if (id == LayerId.DEFAULT_VALUE) continue
                    layers.add(
                        linkedMapOf<String, Any?>(
                            "id" to id,
                            "name" to id,
                            "visible" to true,
                            "locked" to false,
                            "colorArgb" to LayerElement.DEFAULT_COLOR_ARGB,
                            "lineWidthMm" to LayerElement.DEFAULT_LINE_WIDTH_MM,
                            "printEnabled" to true
                        )
                    )
                }
                root["layers"] = layers
                root["materials"] = mutableListOf<Any?>()
            }
            return root
        }

        private fun layerToMap(layer: LayerElement): MutableMap<String, Any?> =
            linkedMapOf(
                "id" to layer.id.value,
                "name" to layer.name,
                "visible" to layer.visible,
                "locked" to layer.locked,
                "colorArgb" to layer.colorArgb,
                "lineWidthMm" to layer.lineWidthMm,
                "printEnabled" to layer.printEnabled
            )

        /**
         * Migración explícita v1 → v2:
         * - rechaza campos desconocidos del esquema v1;
         * - añade el nivel por defecto determinista;
         * - asigna ese nivel a todas las entidades v1 existentes.
         */
        internal fun migrateV1ToV2(root: JsonObject): JsonObject {
            val unknownRoot = root.keys - V1_ROOT_KEYS
            if (unknownRoot.isNotEmpty()) {
                throw PlanFormatException(
                    "v1: campos desconocidos ${unknownRoot.sorted()}"
                )
            }
            val elements = root["elements"]
            if (elements is MutableMap<*, *>) {
                @Suppress("UNCHECKED_CAST")
                val elementsMap = elements as MutableMap<String, Any?>
                for (arrayKey in LEVEL_ASSIGNED_ELEMENT_ARRAYS) {
                    val array = elementsMap[arrayKey] ?: continue
                    if (array !is List<*>) continue
                    for (item in array) {
                        if (item !is MutableMap<*, *>) continue
                        @Suppress("UNCHECKED_CAST")
                        val itemMap = item as MutableMap<String, Any?>
                        if (itemMap.containsKey("levelId")) {
                            throw PlanFormatException(
                                "v1: campo desconocido 'levelId' en $.elements.$arrayKey"
                            )
                        }
                        itemMap["levelId"] = LevelId.DEFAULT_VALUE
                    }
                }
            }
            root["levels"] = mutableListOf<Any?>(
                linkedMapOf<String, Any?>(
                    "id" to LevelElement.DEFAULT.id.value,
                    "name" to LevelElement.DEFAULT.name,
                    "elevationMm" to LevelElement.DEFAULT.elevationMm,
                    "heightMm" to LevelElement.DEFAULT.heightMm,
                    "order" to LevelElement.DEFAULT.order.toLong()
                )
            )
            return root
        }
    }
}
