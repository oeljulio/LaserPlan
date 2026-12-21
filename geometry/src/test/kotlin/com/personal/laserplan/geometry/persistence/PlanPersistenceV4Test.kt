package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.DoorConfig
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * F6.5.1.1 T3/D-V1 y F6.5.1.2: compatibilidad del esquema v4 con
 * `frameDepthMm`, migración v3→v4→v5, cadena v1→v5 y validación estricta.
 */
class PlanPersistenceV4Test {

    private fun metadata() = PlanMetadata("Obra v5", 7_000L, "proyecto-v5", 9L)

    private fun v4Json(
        openingsJson: String,
        wallThickness: Double = 200.0,
        version: Int = 4,
        includeFrameOnOpenings: Boolean = true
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
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":$wallThickness,"heightMm":2600.0,"layerId":null,"visible":true,"levelId":"default","materialId":null}
            ],
            "openings": $openingsJson,
            "rooms": [],
            "circles": [],
            "rectangles": [],
            "points": [],
            "segments": [],
            "dimensions": []
          }
        }
    """.trimIndent()

    @Test
    fun roundTripV5ConservaMarcoDeVentanaYDoorConfigPorDefecto() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val doorId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        val windowId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 600.0, 400.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        val text = PlanPersistence.encode(
            metadata(),
            model.snapshot(),
            model.snapshotLevels(),
            model.snapshotLayers(),
            model.snapshotMaterials()
        )
        assertTrue(text.contains("\"schemaVersion\":5"))
        assertTrue(text.contains("\"frameDepthMm\":50.0"))
        assertTrue(text.contains("\"frameDepthMm\":null"))
        assertTrue(text.contains("\"doorHinge\":\"START\""))
        assertTrue(text.contains("\"doorSwing\":\"LEFT\""))

        val decoded = PlanPersistence.decode(text)
        assertEquals(5, decoded.sourceSchemaVersion)
        assertEquals(model.snapshot(), decoded.elements)
        val decodedWindow = decoded.elements[windowId] as WallOpeningElement
        assertEquals(50.0, decodedWindow.frameDepthMm)
        assertNull(decodedWindow.doorConfig)
        val decodedDoor = decoded.elements[doorId] as WallOpeningElement
        assertNull(decodedDoor.frameDepthMm)
        assertEquals(DoorConfig(DoorHinge.START, DoorSwing.LEFT), decodedDoor.doorConfig)
    }

    @Test
    fun ventanaLegacyNullEnV4SeConservaYRoundTripExacto() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val wall = model.get(wallId) as WallElement
        val legacyId = GeometryId("legacy-window")
        model.add(
            WallOpeningElement(
                id = legacyId,
                wallId = wallId,
                type = OpeningType.WINDOW,
                offsetFromStartMm = 400.0,
                widthMm = 500.0,
                heightMm = 1200.0,
                referenceFace = WallFace.RIGHT,
                placement = PlanGeometry.openingSpan(wall, 400.0, 500.0),
                frameDepthMm = null
            )
        )
        val text = PlanPersistence.encode(
            metadata(),
            model.snapshot(),
            model.snapshotLevels(),
            model.snapshotLayers(),
            model.snapshotMaterials()
        )
        val decoded = PlanPersistence.decode(text)
        assertEquals(model.snapshot(), decoded.elements)
        assertNull((decoded.elements[legacyId] as WallOpeningElement).frameDepthMm)
    }

    @Test
    fun migracionV3aV4AnadeNullAVentanasHuecosExistentes() {
        val v3 = v4Json(
            openingsJson = """[
              {"id":"door","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null},
              {"id":"window","wallId":"w1","type":"WINDOW","offsetFromStartMm":600.0,"widthMm":400.0,"heightMm":1200.0,"referenceFace":"RIGHT","layerId":null,"visible":true,"levelId":"default","materialId":null},
              {"id":"passage","wallId":"w1","type":"PASSAGE","offsetFromStartMm":1200.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null}
            ]""",
            version = 3,
            includeFrameOnOpenings = false
        )
        val decoded = PlanPersistence.decode(v3)
        assertEquals(3, decoded.sourceSchemaVersion)
        val openings = decoded.elements.values.filterIsInstance<WallOpeningElement>()
        assertEquals(3, openings.size)
        assertTrue(openings.all { it.frameDepthMm == null })
        assertEquals(
            DoorConfig(DoorHinge.START, DoorSwing.LEFT),
            openings.first { it.type == OpeningType.DOOR }.doorConfig
        )
        assertNull(openings.first { it.type == OpeningType.WINDOW }.doorConfig)
        assertNull(openings.first { it.type == OpeningType.PASSAGE }.doorConfig)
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
        assertTrue(reencoded.contains("\"frameDepthMm\":null"))
        assertTrue(reencoded.contains("\"doorHinge\":\"START\""))
        assertTrue(reencoded.contains("\"doorSwing\":\"LEFT\""))
    }

    @Test
    fun cadenaV1aV5ConservaVentanaLegacyConMarcoNullYDoorConfigNull() {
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
              {"id":"win","wallId":"w1","type":"WINDOW","offsetFromStartMm":500.0,"widthMm":500.0,"heightMm":1200.0,"referenceFace":"LEFT","layerId":null,"visible":true}
            ],
            "rooms": [], "circles": [], "rectangles": [], "points": [], "segments": [], "dimensions": []
          }
        }
        """.trimIndent()
        val decoded = PlanPersistence.decode(v1)
        assertEquals(1, decoded.sourceSchemaVersion)
        val window = decoded.elements[GeometryId("win")] as WallOpeningElement
        assertNull(window.frameDepthMm)
        assertNull(window.doorConfig)
        assertEquals(OpeningType.WINDOW, window.type)
    }

    @Test
    fun v4RechazaCamposDesconocidosFaltantesCorrupcionYVersionFutura() {
        val valid = v4Json(
            openingsJson = """[
              {"id":"window","wallId":"w1","type":"WINDOW","offsetFromStartMm":600.0,"widthMm":400.0,"heightMm":1200.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":50.0}
            ]"""
        )
        assertNotNull(PlanPersistence.decode(valid))

        // Falta frameDepthMm en esquema v4: rechazo estricto.
        val missingFrame = valid.replace(",\"frameDepthMm\":50.0", "")
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(missingFrame) }

        // Campo desconocido.
        val unknown = valid.replace(
            "\"frameDepthMm\":50.0",
            "\"frameDepthMm\":50.0,\"extra\":1"
        )
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(unknown) }

        // Versión futura.
        val future = assertFailsWith<PlanUnsupportedVersionException> {
            PlanPersistence.decode(valid.replace("\"schemaVersion\": 4", "\"schemaVersion\": 6"))
        }
        assertEquals(6, future.foundVersion)
        assertEquals(5, future.supportedVersion)

        // Truncado.
        for (length in listOf(0, 10, valid.length / 2, valid.length - 1)) {
            assertFailsWith<PlanPersistenceException> {
                PlanPersistence.decode(valid.substring(0, length))
            }
        }
    }

    @Test
    fun v3ConFrameDepthMmSeRechazaEnMigracion() {
        val v3WithFrame = v4Json(
            openingsJson = """[
              {"id":"window","wallId":"w1","type":"WINDOW","offsetFromStartMm":600.0,"widthMm":400.0,"heightMm":1200.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":50.0}
            ]""",
            version = 3
        )
        assertFailsWith<PlanFormatException> { PlanPersistence.decode(v3WithFrame) }
    }

    @Test
    fun v4RechazaMarcoEnPuertaYMarcoFueraDeRangoEnVentana() {
        val doorWithFrame = v4Json(
            openingsJson = """[
              {"id":"door","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":50.0}
            ]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(doorWithFrame) }

        for (invalid in listOf(0.0, -1.0, 100.0, 120.0)) {
            val badWindow = v4Json(
                openingsJson = """[
                  {"id":"window","wallId":"w1","type":"WINDOW","offsetFromStartMm":600.0,"widthMm":400.0,"heightMm":1200.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":$invalid}
                ]"""
            )
            assertFailsWith<PlanValidationException>("Marco $invalid debía rechazarse") {
                PlanPersistence.decode(badWindow)
            }
        }
    }

    @Test
    fun v4RechazaHuecosSolapadosOContiguosAlCargar() {
        val overlapping = v4Json(
            openingsJson = """[
              {"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":null},
              {"id":"o2","wallId":"w1","type":"DOOR","offsetFromStartMm":300.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":null}
            ]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(overlapping) }

        val adjacent = v4Json(
            openingsJson = """[
              {"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":null},
              {"id":"o2","wallId":"w1","type":"DOOR","offsetFromStartMm":400.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null,"frameDepthMm":null}
            ]"""
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(adjacent) }

        // También se rechaza un proyecto v3 legacy con conflicto al migrarlo.
        val legacyConflict = v4Json(
            openingsJson = """[
              {"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null},
              {"id":"o2","wallId":"w1","type":"DOOR","offsetFromStartMm":350.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default","materialId":null}
            ]""",
            version = 3
        )
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(legacyConflict) }

        // v2 legacy con conflicto (sin materialId/frameDepthMm) también se rechaza.
        val v2Conflict = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 2,
          "project": {"name":"P","savedAtEpochMs":1000,"projectId":"p","generation":1},
          "levels": [{"id":"default","name":"Nivel 1","elevationMm":0.0,"heightMm":2600.0,"order":0}],
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"},
              {"id":"v2","xMm":2000.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true,"levelId":"default"}
            ],
            "openings": [
              {"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default"},
              {"id":"o2","wallId":"w1","type":"DOOR","offsetFromStartMm":399.99995,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true,"levelId":"default"}
            ],
            "rooms": [], "circles": [], "rectangles": [], "points": [], "segments": [], "dimensions": []
          }
        }
        """.trimIndent()
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(v2Conflict) }

        // v1 legacy con conflicto (sin niveles/capas/material). El gap de
        // 5e-5 mm <= 1e-4 mm es contiguo irresoluble.
        val v1Conflict = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 1,
          "project": {"name":"P","savedAtEpochMs":1000,"projectId":"p","generation":1},
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true},
              {"id":"v2","xMm":2000.0,"yMm":0.0,"layerId":null,"visible":true}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true}
            ],
            "openings": [
              {"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":100.0,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true},
              {"id":"o2","wallId":"w1","type":"DOOR","offsetFromStartMm":399.99995,"widthMm":300.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":null,"visible":true}
            ],
            "rooms": [], "circles": [], "rectangles": [], "points": [], "segments": [], "dimensions": []
          }
        }
        """.trimIndent()
        assertFailsWith<PlanValidationException> { PlanPersistence.decode(v1Conflict) }
    }
}
