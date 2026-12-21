package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.DoorConfig
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * F6.5.1.2: esquema v5 con `DoorConfig` persistido en `doorHinge`/`doorSwing`,
 * migración v4→v5 (START/LEFT para puertas existentes, null para ventanas y
 * pasos), cadena v1→v5 y validación estricta.
 */
class PlanPersistenceV5Test {

    private fun metadata() = PlanMetadata("Obra v5", 9_000L, "proyecto-v5", 12L)

    private fun json(
        version: Int,
        openingsJson: String
    ): String = """
        {
          "format": "laserplan-plan",
          "schemaVersion": $version,
          "project": {"name":"P","savedAtEpochMs":1000,"projectId":"p","generation":1},
          "levels": [{"id":"default","name":"Nivel 1","elevationMm":0.0,"heightMm":2600.0,"order":0}],
          "layers": [{"id":"default","name":"Capa 0","visible":true,"locked":false,"colorArgb":1164385700,"lineWidthMm":0.25,"printEnabled":true}],
          "materials": [],
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"},
              {"id":"v2","xMm":2000.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true,"levelId":"default","materialId":null}
            ],
            "openings": $openingsJson,
            "rooms": [], "circles": [], "rectangles": [], "points": [], "segments": [], "dimensions": []
          }
        }
    """.trimIndent()

    private fun opening(
        id: String,
        type: String,
        offset: Double,
        width: Double,
        height: Double,
        face: String = "LEFT",
        frameDepth: String = "null",
        includeFrame: Boolean = true,
        includeDoorKeys: Boolean = true,
        doorHinge: String? = null,
        doorSwing: String? = null
    ): String {
        val parts = mutableListOf(
            "\"id\":\"$id\"",
            "\"wallId\":\"w1\"",
            "\"type\":\"$type\"",
            "\"offsetFromStartMm\":$offset",
            "\"widthMm\":$width",
            "\"heightMm\":$height",
            "\"referenceFace\":\"$face\"",
            "\"layerId\":null",
            "\"visible\":true",
            "\"levelId\":\"default\"",
            "\"materialId\":null"
        )
        if (includeFrame) parts.add("\"frameDepthMm\":$frameDepth")
        if (includeDoorKeys) {
            parts.add("\"doorHinge\":${doorHinge?.let { "\"$it\"" } ?: "null"}")
            parts.add("\"doorSwing\":${doorSwing?.let { "\"$it\"" } ?: "null"}")
        }
        return "{${parts.joinToString(",")}}"
    }

    @Test
    fun roundTripV5ConservaLasCuatroConfiguracionesDePuertaYNullEnVentanaYPaso() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val configs = listOf(
            DoorConfig(DoorHinge.START, DoorSwing.LEFT),
            DoorConfig(DoorHinge.START, DoorSwing.RIGHT),
            DoorConfig(DoorHinge.END, DoorSwing.LEFT),
            DoorConfig(DoorHinge.END, DoorSwing.RIGHT)
        )
        val doorIds = configs.mapIndexed { index, config ->
            FloorPlan.addOpening(
                model,
                wallId,
                OpeningType.DOOR,
                100.0 + index * 250.0,
                200.0,
                2100.0,
                WallFace.LEFT,
                doorConfig = config
            )
        }
        val windowId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            1200.0,
            300.0,
            1200.0,
            WallFace.RIGHT,
            frameDepthMm = 50.0
        )
        val passageId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.PASSAGE,
            1600.0,
            200.0,
            2100.0,
            WallFace.LEFT
        )

        val text = PlanPersistence.encode(
            metadata(),
            model.snapshot(),
            model.snapshotLevels(),
            model.snapshotLayers(),
            model.snapshotMaterials()
        )
        assertTrue(text.contains("\"schemaVersion\":5"))
        assertTrue(text.contains("\"doorHinge\":\"START\""))
        assertTrue(text.contains("\"doorHinge\":\"END\""))
        assertTrue(text.contains("\"doorSwing\":\"LEFT\""))
        assertTrue(text.contains("\"doorSwing\":\"RIGHT\""))
        assertTrue(text.contains("\"doorHinge\":null"))
        assertTrue(text.contains("\"doorSwing\":null"))

        val decoded = PlanPersistence.decode(text)
        assertEquals(5, decoded.sourceSchemaVersion)
        assertEquals(model.snapshot(), decoded.elements)
        for ((index, id) in doorIds.withIndex()) {
            assertEquals(
                configs[index],
                (decoded.elements[id] as WallOpeningElement).doorConfig
            )
        }
        val decodedWindow = decoded.elements[windowId] as WallOpeningElement
        assertNull(decodedWindow.doorConfig)
        assertEquals(50.0, decodedWindow.frameDepthMm)
        val decodedPassage = decoded.elements[passageId] as WallOpeningElement
        assertNull(decodedPassage.doorConfig)
        assertNull(decodedPassage.frameDepthMm)
    }

    @Test
    fun migracionV4aV5AsignaStartLeftAPuertasYNullAVentanasYPasos() {
        val v4 = json(
            version = 4,
            openingsJson = """[
              ${opening("door", "DOOR", 100.0, 300.0, 2100.0, frameDepth = "null", includeDoorKeys = false)},
              ${opening("window", "WINDOW", 600.0, 400.0, 1200.0, face = "RIGHT", frameDepth = "50.0", includeDoorKeys = false)},
              ${opening("passage", "PASSAGE", 1200.0, 300.0, 2100.0, frameDepth = "null", includeDoorKeys = false)}
            ]"""
        )
        val decoded = PlanPersistence.decode(v4)
        assertEquals(4, decoded.sourceSchemaVersion)
        val door = decoded.elements[GeometryId("door")] as WallOpeningElement
        assertEquals(DoorConfig(DoorHinge.START, DoorSwing.LEFT), door.doorConfig)
        assertNull(door.frameDepthMm)
        val window = decoded.elements[GeometryId("window")] as WallOpeningElement
        assertNull(window.doorConfig)
        assertEquals(50.0, window.frameDepthMm)
        val passage = decoded.elements[GeometryId("passage")] as WallOpeningElement
        assertNull(passage.doorConfig)
        assertNull(passage.frameDepthMm)

        val reencoded = PlanPersistence.encode(
            PlanMetadata(
                decoded.projectName,
                decoded.savedAtEpochMs,
                decoded.projectId,
                decoded.generation
            ),
            decoded.elements,
            decoded.levels,
            decoded.layers,
            decoded.materials
        )
        assertTrue(reencoded.contains("\"schemaVersion\":5"))
        assertTrue(reencoded.contains("\"doorHinge\":\"START\""))
        assertTrue(reencoded.contains("\"doorSwing\":\"LEFT\""))
        assertTrue(reencoded.contains("\"doorHinge\":null"))
    }

    @Test
    fun migracionV4RechazaDoorHingeODoorSwingYaPresentes() {
        val withHinge = json(
            version = 4,
            openingsJson = """[
              ${opening("door", "DOOR", 100.0, 300.0, 2100.0, frameDepth = "null", doorHinge = "START", doorSwing = "LEFT")}
            ]"""
        )
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(withHinge) }

        val withSwingOnly = json(
            version = 4,
            openingsJson = """[
              ${opening("door", "DOOR", 100.0, 300.0, 2100.0, frameDepth = "null", doorSwing = "RIGHT")}
            ]"""
        )
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(withSwingOnly) }
    }

    @Test
    fun v5RechazaDoorConfigIncompletaInvalidaOAusenteEnPuertas() {
        // Campos doorHinge/doorSwing ausentes en v5 (estricto).
        val missingKeys = json(
            version = 5,
            openingsJson = """[
              ${opening("door", "DOOR", 100.0, 300.0, 2100.0, frameDepth = "null", includeDoorKeys = false)}
            ]"""
        )
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(missingKeys) }

        // Ambos null en una puerta: DoorConfig obligatoria.
        val bothNull = json(
            version = 5,
            openingsJson = """[
              ${opening("door", "DOOR", 100.0, 300.0, 2100.0, frameDepth = "null")}
            ]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(bothNull) }

        // Solo uno de los dos campos presente con valor.
        for (invalid in listOf(
            opening(
                "door", "DOOR", 100.0, 300.0, 2100.0,
                frameDepth = "null", doorHinge = "START", doorSwing = null
            ),
            opening(
                "door", "DOOR", 100.0, 300.0, 2100.0,
                frameDepth = "null", doorHinge = null, doorSwing = "LEFT"
            )
        )) {
            assertFailsWith<PlanValidationException> {
                PlanPersistence.decode(json(version = 5, openingsJson = "[$invalid]"))
            }
        }

        // Enums inválidos.
        for (invalid in listOf(
            opening(
                "door", "DOOR", 100.0, 300.0, 2100.0,
                frameDepth = "null", doorHinge = "MIDDLE", doorSwing = "LEFT"
            ),
            opening(
                "door", "DOOR", 100.0, 300.0, 2100.0,
                frameDepth = "null", doorHinge = "START", doorSwing = "UP"
            )
        )) {
            assertFailsWith<PlanValidationException> {
                PlanPersistence.decode(json(version = 5, openingsJson = "[$invalid]"))
            }
        }

        // DoorConfig en ventana y paso: prohibida.
        val windowWithConfig = json(
            version = 5,
            openingsJson = """[
              ${opening("window", "WINDOW", 100.0, 300.0, 1200.0, frameDepth = "50.0", doorHinge = "START", doorSwing = "LEFT")}
            ]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(windowWithConfig) }
        val passageWithConfig = json(
            version = 5,
            openingsJson = """[
              ${opening("passage", "PASSAGE", 100.0, 300.0, 2100.0, frameDepth = "null", doorHinge = "END", doorSwing = "RIGHT")}
            ]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(passageWithConfig) }
    }

    @Test
    fun v5RechazaCamposDesconocidosVersionFuturaYCorrupcion() {
        val valid = json(
            version = 5,
            openingsJson = """[
              ${opening("door", "DOOR", 100.0, 300.0, 2100.0, frameDepth = "null", doorHinge = "START", doorSwing = "LEFT")}
            ]"""
        )
        val unknown = valid.replace(
            "\"doorSwing\":\"LEFT\"",
            "\"doorSwing\":\"LEFT\",\"extra\":1"
        )
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(unknown) }

        val future = assertFailsWith<PlanUnsupportedVersionException> {
            PlanPersistence.decode(valid.replace("\"schemaVersion\": 5", "\"schemaVersion\": 6"))
        }
        assertEquals(6, future.foundVersion)
        assertEquals(5, future.supportedVersion)

        for (length in listOf(0, 10, valid.length / 2, valid.length - 1)) {
            assertFailsWith<PlanPersistenceException> {
                PlanPersistence.decode(valid.substring(0, length))
            }
        }
    }

    @Test
    fun cadenaV1aV5AsignaStartLeftAPuertaLegacyYNullAVentana() {
        val v1 = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 1,
          "project": {"name":"Legado","savedAtEpochMs":1000,"projectId":"p","generation":1},
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
              {"id":"v2","xMm":2000.0,"yMm":0.0,"layerId":null,"visible":true}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}
            ],
            "openings": [
              {"id":"door","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true},
              {"id":"win","wallId":"w1","type":"WINDOW","offsetFromStartMm":600.0,"widthMm":500.0,"heightMm":1200.0,"referenceFace":"LEFT","layerId":null,"visible":true}
            ],
            "rooms": [], "circles": [], "rectangles": [], "points": [], "segments": [], "dimensions": []
          }
        }
        """.trimIndent()
        val decoded = PlanPersistence.decode(v1)
        assertEquals(1, decoded.sourceSchemaVersion)
        val door = decoded.elements[GeometryId("door")] as WallOpeningElement
        assertEquals(DoorConfig(DoorHinge.START, DoorSwing.LEFT), door.doorConfig)
        assertNull(door.frameDepthMm)
        val window = decoded.elements[GeometryId("win")] as WallOpeningElement
        assertNull(window.doorConfig)
        assertNull(window.frameDepthMm)

        val reencoded = PlanPersistence.encode(
            PlanMetadata(
                decoded.projectName,
                decoded.savedAtEpochMs,
                decoded.projectId,
                decoded.generation
            ),
            decoded.elements,
            decoded.levels,
            decoded.layers,
            decoded.materials
        )
        assertTrue(reencoded.contains("\"schemaVersion\":5"))
        assertTrue(reencoded.contains("\"doorHinge\":\"START\""))
        assertTrue(reencoded.contains("\"doorSwing\":\"LEFT\""))
    }
}
