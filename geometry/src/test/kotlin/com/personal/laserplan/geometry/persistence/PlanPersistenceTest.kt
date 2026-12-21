package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOpeningEdge
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.OpeningEdgeRef
import com.personal.laserplan.geometry.PointElement
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.TestOnlyTopologicalElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallAnchor
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallFaceRef
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.WallPointRef
import com.personal.laserplan.geometry.ensureTestLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PlanPersistenceTest {

    private fun emptyJson(
        vertices: String = "[]",
        walls: String = "[]",
        openings: String = "[]",
        rooms: String = "[]",
        circles: String = "[]",
        rectangles: String = "[]",
        points: String = "[]",
        segments: String = "[]",
        dimensions: String = "[]",
        projectName: String = "\"Proyecto\"",
        savedAt: String = "1000",
        projectId: String = "\"proyecto-1\"",
        generation: String = "1",
        version: String = "1",
        format: String = "\"laserplan-plan\""
    ): String = """
        {
          "format": $format,
          "schemaVersion": $version,
          "project": {"name": $projectName, "savedAtEpochMs": $savedAt, "projectId": $projectId, "generation": $generation},
          "elements": {
            "vertices": $vertices,
            "walls": $walls,
            "openings": $openings,
            "rooms": $rooms,
            "circles": $circles,
            "rectangles": $rectangles,
            "points": $points,
            "segments": $segments,
            "dimensions": $dimensions
          }
        }
    """.trimIndent()

    private fun simpleJson(): String = emptyJson(
        vertices = """[
            {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
            {"id":"v2","xMm":1000.0,"yMm":0.0,"layerId":null,"visible":true}
        ]""",
        walls = """[
            {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}
        ]"""
    )

    private fun emptyMetadata(
        name: String = "Proyecto",
        savedAt: Long = 1000L,
        projectId: String = "proyecto-1",
        generation: Long = 1L
    ) = PlanMetadata(name, savedAt, projectId, generation)

    private fun complexPlan(): GeometryModel {
        val model = GeometryModel()
        val layerMuros = model.ensureTestLayer(LayerId("Muros"))
        model.ensureTestLayer(LayerId("Tabiques"))
        model.ensureTestLayer(LayerId("Huecos"))
        model.ensureTestLayer(LayerId("Pilares"))
        model.ensureTestLayer(LayerId("Auxiliares"))
        // Dos habitaciones adyacentes que comparten una pared.
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 2000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala",
            layerId = layerMuros
        )
        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        val sharedWall = walls.first { wall ->
            wall.axis.start.x == 2000.0 && wall.axis.end.x == 2000.0
        }
        val sharedStart = sharedWall.startVertexId
        val sharedEnd = sharedWall.endVertexId
        val startVertex = model.get(sharedStart) as VertexElement
        val endVertex = model.get(sharedEnd) as VertexElement
        val s = startVertex.position
        val e = endVertex.position
        val bottom = FloorPlan.createWallBetween(
            model,
            WallAnchor.ExistingVertex(sharedStart),
            WallAnchor.NewPoint(Point2D(4000.0, s.y)),
            thicknessMm = 150.0,
            layerId = LayerId("Tabiques")
        )
        val right = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(4000.0, s.y)),
            WallAnchor.NewPoint(Point2D(4000.0, e.y)),
            thicknessMm = 150.0
        )
        val top = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(4000.0, e.y)),
            WallAnchor.ExistingVertex(sharedEnd),
            thicknessMm = 150.0
        )
        FloorPlan.createRoom(model, listOf(bottom, right, top, sharedWall.id), "Cocina")

        // Altura no por defecto en una pared (transacción validada).
        val wallToResize = model.get(right) as WallElement
        val tx = model.beginTransaction()
        tx.applyChange(wallToResize.copy(heightMm = 2800.0, thicknessMm = 250.0))
        tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        tx.commit(model)

        // Huecos de los tres tipos y ambas caras.
        val horizontal = model.snapshot().values.filterIsInstance<WallElement>()
            .first { it.axis.start.y == 0.0 && it.axis.end.y == 0.0 }
        val vertical = model.snapshot().values.filterIsInstance<WallElement>()
            .first { it.axis.start.x == 4000.0 && it.axis.end.x == 4000.0 }
        val doorId = FloorPlan.addOpening(
            model, horizontal.id, OpeningType.DOOR, 400.0, 800.0, 2100.0, WallFace.LEFT,
            layerId = LayerId("Huecos")
        )
        val windowId = FloorPlan.addOpening(
            model, horizontal.id, OpeningType.WINDOW, 1300.0, 400.0, 1200.0, WallFace.RIGHT,
            frameDepthMm = 1.0
        )
        FloorPlan.addOpening(
            model, vertical.id, OpeningType.PASSAGE, 300.0, 500.0, 2200.0, WallFace.LEFT
        )

        val doorStart = OpeningEdgeRef(doorId, DimensionOpeningEdge.START)
        val windowEnd = OpeningEdgeRef(windowId, DimensionOpeningEdge.END)
        val wallPointA = WallPointRef(horizontal.id, 200.0)
        val wallPointB = WallPointRef(horizontal.id, 1200.0)
        val faceLeft = WallFaceRef(vertical.id, WallFace.LEFT, 300.0)
        val faceRight = WallFaceRef(vertical.id, WallFace.RIGHT, 300.0)
        DimensionPlan.create(
            model,
            VertexRef(sharedStart),
            VertexRef(sharedEnd),
            DimensionOrientation.VERTICAL,
            offsetMm = 600.0,
            tier = 1,
            chainId = "cadena-1",
            generated = false
        )
        DimensionPlan.create(
            model,
            wallPointA,
            wallPointB,
            DimensionOrientation.HORIZONTAL,
            offsetMm = 800.0,
            tier = 2,
            chainId = "cadena-2",
            generated = true
        )
        DimensionPlan.create(
            model,
            doorStart,
            windowEnd,
            DimensionOrientation.HORIZONTAL,
            offsetMm = -300.0,
            tier = 3
        )
        DimensionPlan.create(
            model,
            faceLeft,
            faceRight,
            DimensionOrientation.ALIGNED,
            offsetMm = 450.0,
            tier = 1
        )

        FloorPlan.createCircle(
            model,
            Point2D(-1500.5, 250.25),
            120.5,
            layerId = LayerId("Pilares"),
            fill = FillStyle(0xFF11_2233L)
        )
        FloorPlan.createGeometricRectangle(
            model,
            Point2D(-3200.0, -2400.0),
            Point2D(-2500.0, -1700.0),
            layerId = LayerId("Auxiliares"),
            fill = FillStyle(0x6679_5548L)
        )
        val customPointId = GeometryId("punto-personalizado")
        model.add(
            PointElement(
                id = customPointId,
                position = Point2D(123.4567890123, -0.000000123),
                layerId = LayerId("Auxiliares"),
                visible = false
            )
        )
        val customSegmentId = GeometryId("segmento-personalizado")
        model.add(
            SegmentElement(
                id = customSegmentId,
                segment = Segment(Point2D(-10.0, 20.0), Point2D(30.123456789, 40.987654321)),
                layerId = LayerId("Auxiliares"),
                visible = true
            )
        )
        return model
    }

    @Test
    fun roundTripPlanoComplejoConservaIdsRelacionesYValores() {
        val model = complexPlan()
        val snapshot = model.snapshot()
        val metadata = PlanMetadata(
            "Obra ñ / \"comillas\" \\ línea\nnueva",
            1_234_567_890_123L,
            "proyecto-obra",
            7L
        )

        val text = PlanPersistence.encode(metadata, snapshot)
        val decoded = PlanPersistence.decode(text)

        assertEquals(PlanPersistence.CURRENT_SCHEMA_VERSION, decoded.sourceSchemaVersion)
        assertEquals(metadata.projectName, decoded.projectName)
        assertEquals(metadata.savedAtEpochMs, decoded.savedAtEpochMs)
        assertEquals(metadata.projectId, decoded.projectId)
        assertEquals(metadata.generation, decoded.generation)
        assertEquals(snapshot, decoded.elements)
        assertEquals(snapshot.keys, decoded.elements.keys)
        assertTrue(decoded.elements.keys.contains(GeometryId("punto-personalizado")))
        assertTrue(decoded.elements.keys.contains(GeometryId("segmento-personalizado")))

        val rooms = decoded.elements.values.filterIsInstance<RoomElement>()
        assertEquals(2, rooms.size)
        assertTrue(rooms.all { it.number.isNotBlank() })
        assertEquals(1, decoded.elements.values.filterIsInstance<RectangleElement>().size)
        assertEquals(4, decoded.elements.values.filterIsInstance<DimensionElement>().size)
        val decodedCircle = decoded.elements.values.filterIsInstance<CircleElement>().single()
        assertEquals(FillStyle(0xFF11_2233L), decodedCircle.fill)
        val decodedRect = decoded.elements.values.filterIsInstance<RectangleElement>().single()
        assertEquals(FillStyle(0x6679_5548L), decodedRect.fill)
        val sharedWallIds = rooms[0].wallIds.toSet().intersect(rooms[1].wallIds.toSet())
        assertEquals(1, sharedWallIds.size)
        val threshold = decoded.elements.values.filterIsInstance<WallElement>()
            .single { (it.id == sharedWallIds.single()) }
        assertTrue(decoded.elements.keys.containsAll(
            listOf(threshold.startVertexId, threshold.endVertexId)
        ))
    }

    @Test
    fun codificacionEsDeterministaEIndependienteDelOrdenDelMapa() {
        val model = complexPlan()
        val metadata = emptyMetadata("Determinista", 42L)
        val snapshot = model.snapshot()
        val a = PlanPersistence.encode(metadata, snapshot)
        val b = PlanPersistence.encode(metadata, snapshot)
        assertEquals(a, b)

        val reversed = linkedMapOf<GeometryId, com.personal.laserplan.geometry.GeometryElement>()
        snapshot.entries.reversed().forEach { reversed[it.key] = it.value }
        val c = PlanPersistence.encode(metadata, reversed)
        assertEquals(a, c)
    }

    @Test
    fun precisionDoubleNegativosYRangoExacto() {
        val model = GeometryModel()
        val pointId = GeometryId("p")
        model.add(
            PointElement(
                pointId,
                Point2D(-1234.5678901234567, 1.0 / 3.0),
                visible = false
            )
        )
        val metadata = emptyMetadata("Precisión", 0L)
        val decoded = PlanPersistence.decode(PlanPersistence.encode(metadata, model.snapshot()))
        assertEquals(model.snapshot(), decoded.elements)
        val point = decoded.elements[pointId] as PointElement
        assertEquals(-1234.5678901234567, point.position.x)
        assertEquals(1.0 / 3.0, point.position.y)
    }

    @Test
    fun planoVacioRoundTrip() {
        val text = PlanPersistence.encode(emptyMetadata(), emptyMap())
        val decoded = PlanPersistence.decode(text)
        assertTrue(decoded.elements.isEmpty())
        assertEquals("Proyecto", decoded.projectName)
        assertEquals(1000L, decoded.savedAtEpochMs)
        assertEquals("proyecto-1", decoded.projectId)
        assertEquals(1L, decoded.generation)
    }

    @Test
    fun idsDuplicadosOVaciosSeRechazan() {
        val duplicateAcrossTypes = emptyJson(
            vertices = """[{"id":"dup","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true}]""",
            circles = """[{"id":"dup","centerX":0.0,"centerY":0.0,"radiusMm":10.0,"layerId":null,"visible":true,"fill":null}]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(duplicateAcrossTypes) }

        val duplicateInList = emptyJson(
            vertices = """[
                {"id":"v","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
                {"id":"v","xMm":1.0,"yMm":0.0,"layerId":null,"visible":true}
            ]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(duplicateInList) }

        val emptyId = emptyJson(
            circles = """[{"id":"","centerX":0.0,"centerY":0.0,"radiusMm":10.0,"layerId":null,"visible":true,"fill":null}]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(emptyId) }
    }

    @Test
    fun relacionesInvalidasSeRechazan() {
        // Pared con vértice inexistente.
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(
                emptyJson(
                    walls = """[{"id":"w","startVertexId":"nope","endVertexId":"nope2","thicknessMm":100.0,"heightMm":2600.0,"layerId":null,"visible":true}]"""
                )
            )
        }
        // Hueco con pared inexistente.
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(
                emptyJson(
                    openings = """[{"id":"o","wallId":"nope","type":"DOOR","offsetFromStartMm":0.0,"widthMm":800.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true}]"""
                )
            )
        }
        // Habitación con pared inexistente.
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(
                emptyJson(
                    rooms = """[{"id":"r","name":"Sala","wallIds":["a","b","c"],"outline":[{"xMm":0.0,"yMm":0.0},{"xMm":1.0,"yMm":0.0},{"xMm":1.0,"yMm":1.0}],"number":"001","layerId":null,"visible":true}]"""
                )
            )
        }
        // Hueco fuera de la pared.
        val openingOutside = emptyJson(
            vertices = """[
                {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
                {"id":"v2","xMm":1000.0,"yMm":0.0,"layerId":null,"visible":true}
            ]""",
            walls = """[{"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}]""",
            openings = """[{"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":900.0,"widthMm":500.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true}]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(openingOutside) }

        // Contorno de habitación incoherente con las paredes.
        val badOutline = emptyJson(
            vertices = """[
                {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
                {"id":"v2","xMm":1000.0,"yMm":0.0,"layerId":null,"visible":true},
                {"id":"v3","xMm":1000.0,"yMm":1000.0,"layerId":null,"visible":true},
                {"id":"v4","xMm":0.0,"yMm":1000.0,"layerId":null,"visible":true}
            ]""",
            walls = """[
                {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true},
                {"id":"w2","startVertexId":"v2","endVertexId":"v3","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true},
                {"id":"w3","startVertexId":"v3","endVertexId":"v4","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true},
                {"id":"w4","startVertexId":"v4","endVertexId":"v1","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}
            ]""",
            rooms = """[{"id":"r1","name":"Sala","wallIds":["w1","w2","w3","w4"],"outline":[{"xMm":0.0,"yMm":0.0},{"xMm":900.0,"yMm":0.0},{"xMm":900.0,"yMm":900.0},{"xMm":0.0,"yMm":900.0}],"number":"001","layerId":null,"visible":true}]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(badOutline) }

        // Pared con inicio y fin en el mismo vértice.
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(
                emptyJson(
                    vertices = """[{"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true}]""",
                    walls = """[{"id":"w1","startVertexId":"v1","endVertexId":"v1","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}]"""
                )
            )
        }
    }

    @Test
    fun valoresYEnumsInvalidosSeRechazan() {
        val badEnum = emptyJson(
            vertices = """[
                {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
                {"id":"v2","xMm":1000.0,"yMm":0.0,"layerId":null,"visible":true}
            ]""",
            walls = """[{"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}]""",
            openings = """[{"id":"o1","wallId":"w1","type":"PUERTA","offsetFromStartMm":0.0,"widthMm":800.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true}]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(badEnum) }

        val badFace = emptyJson(
            vertices = """[
                {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
                {"id":"v2","xMm":1000.0,"yMm":0.0,"layerId":null,"visible":true}
            ]""",
            walls = """[{"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}]""",
            openings = """[{"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":0.0,"widthMm":800.0,"heightMm":2100.0,"referenceFace":"TOP","layerId":null,"visible":true}]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(badFace) }

        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(
                emptyJson(
                    circles = """[{"id":"c","centerX":0.0,"centerY":0.0,"radiusMm":0.0,"layerId":null,"visible":true,"fill":null}]"""
                )
            )
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(
                emptyJson(
                    vertices = """[{"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true}]""",
                    walls = """[{"id":"w1","startVertexId":"v1","endVertexId":"v1","thicknessMm":0.0,"heightMm":2600.0,"layerId":null,"visible":true}]"""
                )
            )
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(emptyJson(projectName = "\"   \""))
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(emptyJson(savedAt = "-1"))
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(
                emptyJson(
                    circles = """[{"id":"c","centerX":0.0,"centerY":0.0,"radiusMm":10.0,"layerId":"  ","visible":true,"fill":null}]"""
                )
            )
        }
    }

    @Test
    fun estructuraInvalidaYCorruptaSeRechazaSiempreConExcepcionDePersistencia() {
        val corruptInputs = listOf(
            "",
            "   ",
            "{",
            "{}",
            "[]",
            """{"format":"laserplan-plan"}""",
            emptyJson(format = "\"otro\""),
            emptyJson().replace("  \"format\": \"laserplan-plan\",\n", ""),
            emptyJson() + " basura",
            """{"format":"laserplan-plan","schemaVersion":1,"schemaVersion":1,"project":{"name":"P","savedAtEpochMs":1000,"projectId":"p","generation":1},"elements":{"vertices":[],"walls":[],"openings":[],"rooms":[],"circles":[],"rectangles":[],"points":[],"segments":[],"dimensions":[]}}""",
            emptyJson(vertices = """[{"id":"v1","xMm":0.0,"yMm":0.0,"z":1,"layerId":null,"visible":true}]"""),
            emptyJson().replace("\"vertices\": []", "\"vertices\": [], \"extra\": []"),
            emptyJson(vertices = "{}"),
            emptyJson(vertices = """[{"id":"v1","xMm":"0.0","yMm":0.0,"layerId":null,"visible":true}]"""),
            emptyJson(vertices = """[{"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null}]"""),
            emptyJson(vertices = """[{"id":"v1","xMm":0.0,"yMm":0.0,"layerId":5,"visible":true}]"""),
            emptyJson(vertices = """[{"id":"v1","xMm":01.0,"yMm":0.0,"layerId":null,"visible":true}]"""),
            emptyJson(vertices = """[{"id":"v1","xMm":NaN,"yMm":0.0,"layerId":null,"visible":true}]"""),
            emptyJson(vertices = """[{"id":"v1","xMm":1e999,"yMm":0.0,"layerId":null,"visible":true}]"""),
            emptyJson().replace("\"Proyecto\"", "\"Proyecto\\x\""),
            "{\"format\":\"laserplan-plan\",\"schemaVersion\":1,\"project\":{\"name\":\"P\\u00ZZ\",\"savedAtEpochMs\":1,\"projectId\":\"p\",\"generation\":1},\"elements\":{\"vertices\":[],\"walls\":[],\"openings\":[],\"rooms\":[],\"circles\":[],\"points\":[],\"segments\":[]}}"
        )
        for (input in corruptInputs) {
            assertFailsWith<PlanPersistenceException>("Debía rechazar: $input") {
                PlanPersistence.decode(input)
            }
        }
    }

    @Test
    fun truncadoEnCualquierPrefijoSeRechaza() {
        val full = simpleJson()
        for (length in 0 until full.length) {
            val prefix = full.substring(0, length)
            assertFailsWith<PlanPersistenceException>("Prefijo aceptado con longitud $length") {
                PlanPersistence.decode(prefix)
            }
        }
    }

    @Test
    fun versionesNoSoportadasSeRechazan() {
        val migrated = PlanPersistence.decode(simpleJson())
        val currentJson = PlanPersistence.encode(
            emptyMetadata(),
            migrated.elements,
            migrated.levels
        )
        val future = assertFailsWith<PlanUnsupportedVersionException> {
            PlanPersistence.decode(currentJson.replace("\"schemaVersion\":5", "\"schemaVersion\":6"))
        }
        assertEquals(6, future.foundVersion)
        assertEquals(PlanPersistence.CURRENT_SCHEMA_VERSION, future.supportedVersion)

        assertFailsWith<PlanFormatException> {
            PlanPersistence.decode(currentJson.replace("\"schemaVersion\":5", "\"schemaVersion\":0"))
        }
        assertFailsWith<PlanFormatException> {
            PlanPersistence.decode(currentJson.replace("\"schemaVersion\":5", "\"schemaVersion\":\"5\""))
        }
        assertFailsWith<PlanFormatException> {
            PlanPersistence.decode(currentJson.replace(",\"schemaVersion\":5", ""))
        }
    }

    @Test
    fun migracionV1aV2YFalloDeCadena() {
        // Fixture v1 válido: se migra al esquema v2 creando el nivel por defecto
        // y asignándolo exactamente a todas las entidades existentes.
        val legacyV1 = simpleJson()
        val migrated = PlanPersistence.decode(legacyV1)
        assertEquals(1, migrated.sourceSchemaVersion)
        assertEquals(PlanPersistence.CURRENT_SCHEMA_VERSION, 5)
        assertEquals(mapOf(com.personal.laserplan.geometry.LevelId.DEFAULT to com.personal.laserplan.geometry.LevelElement.DEFAULT), migrated.levels)
        assertEquals(mapOf(com.personal.laserplan.geometry.LayerId.DEFAULT to com.personal.laserplan.geometry.LayerElement.DEFAULT), migrated.layers)
        assertTrue(migrated.elements.values.all {
            it.levelId == com.personal.laserplan.geometry.LevelId.DEFAULT
        })
        val wall = migrated.elements[GeometryId("w1")] as WallElement
        assertEquals(2600.0, wall.heightMm)

        // v1 estricto: un campo ausente no se inventa durante la migración.
        val missingHeight = simpleJson().replace("\"heightMm\":2600.0,", "")
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(missingHeight) }

        // Sin migración disponible falla explícitamente.
        assertFailsWith<PlanMigrationException> {
            PlanCodec(currentSchemaVersion = 2, migrations = emptyList()).decode(legacyV1)
        }
        // Versión 0 inválida.
        assertFailsWith<PlanFormatException> {
            PlanPersistence.decode(
                legacyV1.replace("\"schemaVersion\": 1", "\"schemaVersion\": 0")
            )
        }
        // Versión futura respecto al codec v2.
        val v2Codec = PlanCodec(currentSchemaVersion = 2)
        assertFailsWith<PlanUnsupportedVersionException> {
            v2Codec.decode(legacyV1.replace("\"schemaVersion\": 1", "\"schemaVersion\": 3"))
        }
        // v1 con campo desconocido (p. ej. levelId ya presente) se rechaza.
        val invalidV1WithLevel = legacyV1.replace(
            "\"layerId\":null,\"visible\":true",
            "\"layerId\":null,\"visible\":true,\"levelId\":\"default\""
        )
        assertTrue(invalidV1WithLevel != legacyV1)
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(invalidV1WithLevel) }

        // Cadena de dos pasos (v1 -> v2 -> v3) con transformación acumulativa.
        val step2 = PlanSchemaMigration(2, 3) { root ->
            root["format"] = PlanPersistence.FORMAT_ID
            root
        }
        val v4Codec = PlanCodec(
            currentSchemaVersion = 4,
            migrations = PlanCodec.defaultMigrations() + step2
        )
        assertEquals(1, v4Codec.decode(legacyV1).sourceSchemaVersion)
    }

    @Test
    fun metadatosInvalidosYElementoNoPersistibleSeRechazan() {
        assertFailsWith<PlanValidationException> {
            PlanPersistence.encode(PlanMetadata("   ", 1L, "p", 1L), emptyMap())
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.encode(PlanMetadata("Proyecto", -1L, "p", 1L), emptyMap())
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.encode(PlanMetadata("Proyecto", 1L, "   ", 1L), emptyMap())
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.encode(PlanMetadata("Proyecto", 1L, "p", 0L), emptyMap())
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(emptyJson(projectId = "\"\""))
        }
        assertFailsWith<PlanValidationException> {
            PlanPersistence.decode(emptyJson(generation = "0"))
        }
        assertFailsWith<PlanFormatException> {
            PlanPersistence.decode(emptyJson().replace(", \"generation\": 1", ""))
        }
        val model = GeometryModel()
        val element: com.personal.laserplan.geometry.GeometryElement =
            TestOnlyTopologicalElement(GeometryId("test"), null, true)
        model.add(element)
        assertFailsWith<PlanValidationException> {
            PlanPersistence.encode(emptyMetadata(), model.snapshot())
        }
    }

    @Test
    fun dtoEsIndependienteYElMapeadorValidaReferencias() {
        val dto = PlanDtoMapper.toDto(emptyMetadata("DTO", 55L), emptyMap())
        assertEquals(PlanPersistence.FORMAT_ID, dto.format)
        assertEquals(PlanPersistence.CURRENT_SCHEMA_VERSION, dto.schemaVersion)
        assertEquals("DTO", dto.project.name)
        assertEquals(55L, dto.project.savedAtEpochMs)
        assertEquals("proyecto-1", dto.project.projectId)
        assertEquals(1L, dto.project.generation)
        val (metadata, elements) = PlanDtoMapper.fromDto(dto)
        assertEquals("DTO", metadata.projectName)
        assertEquals("proyecto-1", metadata.projectId)
        assertTrue(elements.isEmpty())

        val broken = dto.copy(
            elements = ElementsDto(
                walls = listOf(
                    WallDto("w", "v-inexistente", "v-inexistente-2", 100.0, 2600.0)
                )
            )
        )
        assertFailsWith<PlanValidationException> { PlanDtoMapper.fromDto(broken) }
    }
}
