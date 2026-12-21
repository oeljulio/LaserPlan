package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.ElementStylePlan
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LayerPlan
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.MaterialPlan
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Persistencia F6.3: esquema v3 con catálogos de capas y materiales,
 * determinismo, importación de referencias e integridad.
 */
class PlanPersistenceLayersMaterialsTest {

    private fun metadata() = PlanMetadata("Obra capas", 5_000L, "proyecto-capas", 7L)

    private fun modelWithStyles(): GeometryModel {
        val model = GeometryModel()
        val wallsLayer = LayerPlan.createLayer(
            model,
            "Muros",
            colorArgb = 0xFF336699L,
            lineWidthMm = 0.5,
            printEnabled = true
        )
        val wallMaterial = MaterialPlan.createMaterial(
            model,
            "Hormigón",
            category = "Estructura",
            colorArgb = 0xFF8899AAL,
            pattern = MaterialPattern.CROSS_HATCH
        )
        val openingMaterial = MaterialPlan.createMaterial(
            model,
            "Madera",
            category = "Carpintería",
            colorArgb = 0xFFAA7744L,
            pattern = MaterialPattern.DIAGONAL_HATCH
        )
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        ElementStylePlan.setLayer(model, wallId, wallsLayer)
        ElementStylePlan.setMaterial(model, wallId, wallMaterial)
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            500.0,
            1000.0,
            1200.0,
            WallFace.RIGHT,
            frameDepthMm = 1.0
        )
        ElementStylePlan.setLayer(model, openingId, wallsLayer)
        ElementStylePlan.setMaterial(model, openingId, openingMaterial)
        FloorPlan.createCircle(model, Point2D(4000.0, 4000.0), 150.0)
        LayerPlan.updateLayer(
            model,
            wallsLayer,
            "Muros exteriores",
            colorArgb = 0xFF224466L,
            lineWidthMm = 0.6,
            printEnabled = false,
            visible = false,
            locked = true
        )
        return model
    }

    @Test
    fun roundTripV3ConservaCapasMaterialesYReferencias() {
        val model = modelWithStyles()
        val elements = model.snapshot()
        val levels = model.snapshotLevels()
        val layers = model.snapshotLayers()
        val materials = model.snapshotMaterials()
        val text = PlanPersistence.encode(metadata(), elements, levels, layers, materials)
        val decoded = PlanPersistence.decode(text)

        assertEquals(4, decoded.sourceSchemaVersion)
        assertEquals(metadata(), PlanMetadata(
            decoded.projectName,
            decoded.savedAtEpochMs,
            decoded.projectId,
            decoded.generation
        ))
        assertEquals(elements, decoded.elements)
        assertEquals(levels, decoded.levels)
        assertEquals(layers, decoded.layers)
        assertEquals(materials, decoded.materials)

        val wall = decoded.elements.values.filterIsInstance<WallElement>().single()
        val opening = decoded.elements.values.filterIsInstance<WallOpeningElement>().single()
        assertEquals(LayerId("default").let { _ ->
            layers.values.first { it.name == "Muros exteriores" }.id
        }, wall.layerId)
        val material = materials.values.first { it.name == "Hormigón" }
        assertEquals(material.id, wall.materialId)
        assertEquals(materials.values.first { it.name == "Madera" }.id, opening.materialId)
        assertFalse(layers.values.first { it.name == "Muros exteriores" }.visible)
        assertTrue(layers.values.first { it.name == "Muros exteriores" }.locked)
        assertTrue(text.contains("\"schemaVersion\":4"))
        assertTrue(text.contains("\"materials\":["))
        assertTrue(text.contains("\"layers\":["))
    }

    @Test
    fun codificacionV3EsDeterministaIndependienteDelOrden() {
        val model = modelWithStyles()
        val elements = model.snapshot()
        val levels = model.snapshotLevels()
        val layers = model.snapshotLayers()
        val materials = model.snapshotMaterials()
        val a = PlanPersistence.encode(metadata(), elements, levels, layers, materials)
        val reversedElements = linkedMapOf<com.personal.laserplan.geometry.GeometryId, com.personal.laserplan.geometry.GeometryElement>()
        elements.entries.reversed().forEach { reversedElements[it.key] = it.value }
        val reversedLevels = linkedMapOf<com.personal.laserplan.geometry.LevelId, com.personal.laserplan.geometry.LevelElement>()
        levels.entries.reversed().forEach { reversedLevels[it.key] = it.value }
        val reversedLayers = linkedMapOf<LayerId, LayerElement>()
        layers.entries.reversed().forEach { reversedLayers[it.key] = it.value }
        val reversedMaterials = linkedMapOf<MaterialId, MaterialElement>()
        materials.entries.reversed().forEach { reversedMaterials[it.key] = it.value }
        val b = PlanPersistence.encode(
            metadata(),
            reversedElements,
            reversedLevels,
            reversedLayers,
            reversedMaterials
        )
        assertEquals(a, b)
    }

    @Test
    fun migracionV2aV3ConservaIdsExistentesYNullSinReasignar() {
        val v2 = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 2,
          "project": {"name": "Legado v2", "savedAtEpochMs": 2000, "projectId": "legado-v2", "generation": 3},
          "levels": [{"id":"default","name":"Nivel 1","elevationMm":0.0,"heightMm":2600.0,"order":0}],
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"},
              {"id":"v2","xMm":2000.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":"Muros","visible":true,"levelId":"default"}
            ],
            "openings": [
              {"id":"o1","wallId":"w1","type":"DOOR","offsetFromStartMm":500.0,"widthMm":900.0,"heightMm":2100.0,"referenceFace":"LEFT","layerId":"Huecos","visible":false,"levelId":"default"}
            ],
            "rooms": [],
            "circles": [
              {"id":"c1","centerX":10.0,"centerY":10.0,"radiusMm":100.0,"layerId":null,"visible":true,"fill":null,"levelId":"default"}
            ],
            "rectangles": [],
            "points": [],
            "segments": [],
            "dimensions": []
          }
        }
        """.trimIndent()
        val decoded = PlanPersistence.decode(v2)
        assertEquals(2, decoded.sourceSchemaVersion)
        val layers = decoded.layers
        assertEquals(setOf(LayerId.DEFAULT, LayerId("Huecos"), LayerId("Muros")), layers.keys)
        assertEquals(LayerElement.DEFAULT, layers.getValue(LayerId.DEFAULT))
        assertEquals("Muros", layers.getValue(LayerId("Muros")).name)
        assertTrue(layers.getValue(LayerId("Muros")).visible)
        assertFalse(layers.getValue(LayerId("Muros")).locked)
        assertEquals(0xB1_45_5A_64L.let { LayerElement.DEFAULT_COLOR_ARGB }, layers.getValue(LayerId("Muros")).colorArgb)

        val wall = decoded.elements[com.personal.laserplan.geometry.GeometryId("w1")] as WallElement
        assertEquals(LayerId("Muros"), wall.layerId)
        assertNull(wall.materialId)
        val opening = decoded.elements[com.personal.laserplan.geometry.GeometryId("o1")] as WallOpeningElement
        assertEquals(LayerId("Huecos"), opening.layerId)
        assertNull(opening.materialId)
        assertFalse(opening.visible)
        val circle = decoded.elements[com.personal.laserplan.geometry.GeometryId("c1")] as CircleElement
        assertNull(circle.layerId)
        assertTrue(decoded.materials.isEmpty())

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
        assertTrue(reencoded.contains("\"schemaVersion\":4"))
        assertTrue(reencoded.contains("\"id\":\"Muros\""))
        assertTrue(reencoded.contains("\"layers\":["))
        assertTrue(reencoded.contains("\"materials\":[]"))
    }

    @Test
    fun rechazaReferenciasColgantesYCatalogosInvalidos() {
        val model = modelWithStyles()
        val dto = PlanDtoMapper.toDto(
            metadata(),
            model.snapshot(),
            model.snapshotLevels(),
            model.snapshotLayers(),
            model.snapshotMaterials()
        )

        // Capa inexistente referenciada por un elemento.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                dto.copy(
                    elements = dto.elements.copy(
                        walls = dto.elements.walls.map { it.copy(layerId = "no-existe") }
                    )
                )
            )
        }
        // Material inexistente referenciado por una pared.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                dto.copy(
                    elements = dto.elements.copy(
                        walls = dto.elements.walls.map { it.copy(materialId = "no-existe") }
                    )
                )
            )
        }
        // Falta la capa predeterminada.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                dto.copy(layers = dto.layers.filter { it.id != LayerId.DEFAULT_VALUE })
            )
        }
        // Color de capa fuera de 32 bits.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                dto.copy(
                    layers = dto.layers.mapIndexed { i, layer ->
                        if (i == 0) layer.copy(colorArgb = -1L) else layer
                    }
                )
            )
        }
        // Trama de material inválida.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                dto.copy(
                    materials = dto.materials.mapIndexed { i, material ->
                        if (i == 0) material.copy(pattern = "NO_EXISTE") else material
                    }
                )
            )
        }
        // Capa duplicada.
        assertFailsWith<PlanValidationException> {
            PlanDtoMapper.fromDtoWithLevels(
                dto.copy(layers = dto.layers + dto.layers.first())
            )
        }
    }

    @Test
    fun rechazaCamposDesconocidosYVersionFuturaV4() {
        val model = modelWithStyles()
        val text = PlanPersistence.encode(
            metadata(),
            model.snapshot(),
            model.snapshotLevels(),
            model.snapshotLayers(),
            model.snapshotMaterials()
        )
        assertFailsWith<PlanUnsupportedVersionException> {
            PlanPersistence.decode(text.replace("\"schemaVersion\":4", "\"schemaVersion\":5"))
        }
        assertFailsWith<PlanFormatException> {
            PlanPersistence.decode(
                text.replace("\"enabled\":", "\"unknown\":") // no debe existir; provoca rechazo si no hay cambio
                    .replace("\"schemaVersion\":4", "\"schemaVersion\":4,\"extra\":1")
            )
        }
        val v2WithMaterial = """
        {
          "format": "laserplan-plan",
          "schemaVersion": 2,
          "project": {"name": "P", "savedAtEpochMs": 1000, "projectId": "p", "generation": 1},
          "levels": [{"id":"default","name":"Nivel 1","elevationMm":0.0,"heightMm":2600.0,"order":0}],
          "elements": {
            "vertices": [
              {"id":"v1","xMm":0.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"},
              {"id":"v2","xMm":1000.0,"yMm":0.0,"layerId":null,"visible":true,"levelId":"default"}
            ],
            "walls": [
              {"id":"w1","startVertexId":"v1","endVertexId":"v2","thicknessMm":200.0,"heightMm":2600.0,"layerId":null,"visible":true,"levelId":"default","materialId":null}
            ],
            "openings": [], "rooms": [], "circles": [], "rectangles": [],
            "points": [], "segments": [], "dimensions": []
          }
        }
        """.trimIndent()
        assertFailsWith<PlanFormatException> {
            PlanPersistence.decode(v2WithMaterial)
        }
    }

    @Test
    fun encodeV3ExigeCatalogoCompletoYValidaMaterialEnEntidadesNoAdmitidas() {
        val model = GeometryModel()
        val materialId = MaterialPlan.createMaterial(model, "M")
        val circleId = FloorPlan.createCircle(model, Point2D(0.0, 0.0), 100.0)
        // La API transaccional rechaza material en círculos.
        assertFailsWith<Exception> {
            ElementStylePlan.setMaterial(model, circleId, materialId)
        }
        // Codificar con capa/material inexistentes en los mapas se rechaza.
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            100.0
        )
        ElementStylePlan.setMaterial(model, wallId, materialId)
        assertFailsWith<PlanValidationException> {
            PlanPersistence.encode(
                metadata(),
                model.snapshot(),
                model.snapshotLevels(),
                model.snapshotLayers(),
                emptyMap()
            )
        }
    }
}
