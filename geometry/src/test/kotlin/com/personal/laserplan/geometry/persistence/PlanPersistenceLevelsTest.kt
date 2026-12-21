package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.LevelPlan
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Persistencia multinivel F6.2: esquema v2, round-trip exacto, determinismo,
 * rechazo de niveles inválidos y migración exacta desde v1.
 */
class PlanPersistenceLevelsTest {

    private fun metadata() = PlanMetadata("Obra con niveles", 2_000_000L, "proyecto-niveles", 3L)

    private fun multiLevelPlan(): GeometryModel {
        val model = GeometryModel()
        val upperId = LevelPlan.createLevel(model, "Planta segunda", 3000.0, 2800.0)
        val interId = LevelPlan.createLevel(model, "Planta primera", -1500.0, 2600.0)
        LevelPlan.reorderLevel(model, interId, 1)
        // Planta por defecto (orden 0) y planta segunda (orden 2); la primera
        // queda en orden 1 con elevación negativa.
        val lower = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(3000.0, 2000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Baja",
            levelId = LevelId.DEFAULT
        )
        val upper = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2500.0, 1500.0),
            thicknessMm = 150.0,
            createRoom = true,
            roomName = "Alta",
            levelId = upperId
        )
        val lowerWall = model.get(lower.wallIds.first()) as WallElement
        val upperWall = model.get(upper.wallIds.first()) as WallElement
        FloorPlan.addOpening(
            model,
            lowerWall.id,
            OpeningType.WINDOW,
            500.0,
            1200.0,
            1200.0,
            WallFace.RIGHT,
            frameDepthMm = 1.0
        )
        FloorPlan.addOpening(
            model,
            upperWall.id,
            OpeningType.DOOR,
            300.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val upperStart = model.get(upperWall.startVertexId) as VertexElement
        val upperEnd = model.get(upperWall.endVertexId) as VertexElement
        com.personal.laserplan.geometry.DimensionPlan.create(
            model,
            VertexRef(upperStart.id),
            VertexRef(upperEnd.id),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 600.0,
            tier = 2,
            levelId = upperId
        )
        FloorPlan.createCircle(
            model,
            Point2D(5000.0, 5000.0),
            100.0,
            levelId = interId
        )
        return model
    }

    @Test
    fun roundTripMultinivelConservaIdsNivelesYRelaciones() {
        val model = multiLevelPlan()
        val elements = model.snapshot()
        val levels = model.snapshotLevels()
        val text = PlanPersistence.encode(metadata(), elements, levels)
        val decoded = PlanPersistence.decode(text)

        assertEquals(5, decoded.sourceSchemaVersion)
        assertEquals(metadata(), PlanMetadata(
            decoded.projectName,
            decoded.savedAtEpochMs,
            decoded.projectId,
            decoded.generation
        ))
        assertEquals(levels, decoded.levels)
        assertEquals(elements, decoded.elements)
        assertEquals(3, decoded.levels.size)
        assertEquals(levels.keys, decoded.elements.values.map { it.levelId }.toSet())

        val upperLevelId = decoded.levels.values.first { it.name == "Planta segunda" }.id
        val circle = decoded.elements.values.filterIsInstance<CircleElement>().single()
        assertTrue(circle.levelId.value.isNotBlank())
        assertTrue(circle.levelId != upperLevelId)
        val dimensions = decoded.elements.values.filterIsInstance<DimensionElement>()
        assertEquals(1, dimensions.size)
        assertEquals(upperLevelId, dimensions.single().levelId)
    }

    @Test
    fun determinismoIndependienteDelOrdenDeListasYMapas() {
        val model = multiLevelPlan()
        val elements = model.snapshot()
        val levels = model.snapshotLevels()
        val a = PlanPersistence.encode(metadata(), elements, levels)
        val reversedElements = linkedMapOf<GeometryId, com.personal.laserplan.geometry.GeometryElement>()
        elements.entries.reversed().forEach { reversedElements[it.key] = it.value }
        val reversedLevels = linkedMapOf<LevelId, LevelElement>()
        levels.entries.reversed().forEach { reversedLevels[it.key] = it.value }
        val b = PlanPersistence.encode(metadata(), reversedElements, reversedLevels)
        assertEquals(a, b)
    }

    @Test
    fun rechazaNivelesInvalidosYReferenciasCruzadasEnDocumento() {
        val model = multiLevelPlan()
        val elements = model.snapshot()
        val levels = model.snapshotLevels()
        val base = PlanDtoMapper.toDto(metadata(), elements, levels)
        assertEquals(PlanPersistence.CURRENT_SCHEMA_VERSION, base.schemaVersion)
        assertEquals(3, base.levels.size)

        // Nivel duplicado.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(base.copy(levels = base.levels + base.levels.first()))
        }
        // Sin niveles.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(base.copy(levels = emptyList()))
        }
        // Orden no contiguo/duplicado.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                base.copy(
                    levels = base.levels.mapIndexed { i, l -> l.copy(order = i + 1) }
                )
            )
        }
        // Identificador vacío, nombre vacío, altura no positiva.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                base.copy(levels = base.levels.mapIndexed { i, l ->
                    if (i == 0) l.copy(id = "") else l
                })
            )
        }
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                base.copy(levels = base.levels.mapIndexed { i, l ->
                    if (i == 0) l.copy(name = "  ") else l
                })
            )
        }
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                base.copy(levels = base.levels.mapIndexed { i, l ->
                    if (i == 0) l.copy(heightMm = 0.0) else l
                })
            )
        }
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                base.copy(levels = base.levels.mapIndexed { i, l ->
                    if (i == 0) l.copy(elevationMm = Double.NaN) else l
                })
            )
        }
        // Entidad con levelId inexistente.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                base.copy(
                    elements = base.elements.copy(
                        circles = base.elements.circles.mapIndexed { i, c ->
                            if (i == 0) c.copy(levelId = "inexistente") else c
                        }
                    )
                )
            )
        }
        // Pared de un nivel con vértice de otro nivel.
        val vertexByLevel = elements.values.filterIsInstance<VertexElement>()
            .groupBy { it.levelId }
        val defaultVertex = vertexByLevel.getValue(LevelId.DEFAULT).first()
        val upperLevelId = model.allLevels().first { it.name == "Planta segunda" }.id
        val upperWall = elements.values.filterIsInstance<WallElement>()
            .first { it.levelId == upperLevelId }
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                base.copy(
                    elements = base.elements.copy(
                        walls = base.elements.walls.map { w ->
                            if (w.id == upperWall.id.value) {
                                w.copy(startVertexId = defaultVertex.id.value)
                            } else {
                                w
                            }
                        }
                    )
                )
            )
        }
    }

    @Test
    fun migracionV1ExactaCreaNivelPorDefectoEnTodasLasEntidades() {
        val v1 = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 1,
          "project": {"name": "Legado", "savedAtEpochMs": 1000, "projectId": "legado-1", "generation": 4},
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
              {"id":"v2","xMm":2000.0,"yMm":0.0,"layerId":null,"visible":true},
              {"id":"v3","xMm":2000.0,"yMm":1500.0,"layerId":null,"visible":true},
              {"id":"v4","xMm":0.0,"yMm":1500.0,"layerId":null,"visible":true}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true},
              {"id":"w2","startVertexId":"v2","endVertexId":"v3","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true},
              {"id":"w3","startVertexId":"v3","endVertexId":"v4","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true},
              {"id":"w4","startVertexId":"v4","endVertexId":"v1","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}
            ],
            "openings": [
              {"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":500.0,"widthMm":900.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true}
            ],
            "rooms": [
              {"id":"r1","name":"Sala","wallIds":["w1","w2","w3","w4"],"outline":[{"xMm":0.0,"yMm":0.0},{"xMm":2000.0,"yMm":0.0},{"xMm":2000.0,"yMm":1500.0},{"xMm":0.0,"yMm":1500.0}],"number":"001","layerId":null,"visible":true}
            ],
            "circles": [
              {"id":"c1","centerX":3000.0,"centerY":3000.0,"radiusMm":100.0,"layerId":null,"visible":true,"fill":null}
            ],
            "rectangles": [
              {"id":"rect1","cornerAXMm":4000.0,"cornerAYMm":0.0,"cornerBXMm":4500.0,"cornerBYMm":500.0,"layerId":null,"visible":true,"fill":null}
            ],
            "points": [
              {"id":"p1","xMm":10.0,"yMm":20.0,"layerId":null,"visible":true}
            ],
            "segments": [
              {"id":"s1","startXMm":0.0,"startYMm":0.0,"endXMm":100.0,"endYMm":100.0,"layerId":null,"visible":true}
            ],
            "dimensions": [
              {"id":"d1","anchorA":{"kind":"VERTEX","elementId":"v1","offsetFromStartMm":null,"face":null,"edge":null},"anchorB":{"kind":"VERTEX","elementId":"v2","offsetFromStartMm":null,"face":null,"edge":null},"orientation":"HORIZONTAL","offsetMm":600.0,"tier":3,"chainId":null,"generated":false,"layerId":null,"visible":true}
            ]
          }
        }
        """.trimIndent()

        val decoded = PlanPersistence.decode(v1)
        assertEquals(1, decoded.sourceSchemaVersion)
        assertEquals("Legado", decoded.projectName)
        assertEquals(4L, decoded.generation)
        assertEquals(
            mapOf(LevelId.DEFAULT to LevelElement.DEFAULT),
            decoded.levels
        )
        assertEquals(15, decoded.elements.size)
        assertTrue(decoded.elements.values.all { it.levelId == LevelId.DEFAULT })
        val wall = decoded.elements[GeometryId("w1")] as WallElement
        assertEquals(200.0, wall.thicknessMm)
        assertEquals(LevelId.DEFAULT, wall.levelId)
        // Re-codificar produce el esquema actual v2.
        val v2 = PlanPersistence.encode(
            PlanMetadata(decoded.projectName, decoded.savedAtEpochMs, decoded.projectId, decoded.generation),
            decoded.elements,
            decoded.levels
        )
        assertTrue(v2.contains("\"schemaVersion\":5"))
        assertTrue(v2.contains("\"levelId\":\"default\""))
        assertTrue(v2.contains("\"levels\":["))
    }

    @Test
    fun encodeAntiguoRechazaElementosDeNivelesNoDefaultSinCatalogo() {
        val model = multiLevelPlan()
        assertFailsWith<PlanValidationException> {
            PlanPersistence.encode(metadata(), model.snapshot())
        }
    }
}
