package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.edit.HitTester
import com.personal.laserplan.geometry.edit.GeometryHit
import com.personal.laserplan.geometry.edit.SnapContext
import com.personal.laserplan.geometry.edit.SnapEngine
import com.personal.laserplan.geometry.edit.SnapKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LayerMaterialDomainTest {

    @Test
    fun catalogoDeCapasCreaEditaYProtegePredeterminadaYReferencias() {
        val model = GeometryModel()
        assertEquals(listOf(LayerId.DEFAULT), model.allLayers().map { it.id })
        assertEquals(LayerElement.DEFAULT, model.getLayer(LayerId.DEFAULT))

        val customId = LayerPlan.createLayer(
            model,
            "Muros",
            colorArgb = 0xFF112233L,
            lineWidthMm = 0.5,
            printEnabled = false
        )
        val custom = model.getLayer(customId)
        assertEquals("Muros", custom.name)
        assertEquals(0xFF112233L, custom.colorArgb)
        assertEquals(0.5, custom.lineWidthMm)
        assertFalse(custom.printEnabled)
        assertTrue(custom.visible)
        assertFalse(custom.locked)

        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            100.0,
            layerId = customId,
            levelId = LevelId.DEFAULT
        )
        assertNotNull(model.get(wallId))

        val updated = LayerPlan.updateLayer(
            model,
            customId,
            "Muros portantes",
            colorArgb = 0xFF445566L,
            lineWidthMm = 0.35,
            printEnabled = true,
            visible = false,
            locked = true
        )
        assertEquals(customId, updated.id)
        assertFalse(updated.visible)
        assertTrue(updated.locked)
        assertEquals("Muros portantes", updated.name)

        // Eliminar capa referenciada se rechaza.
        assertFailsWith<InvalidGeometryException> {
            LayerPlan.deleteLayer(model, customId)
        }
        // Eliminar la capa predeterminada se rechaza.
        assertFailsWith<InvalidGeometryException> {
            LayerPlan.deleteLayer(model, LayerId.DEFAULT)
        }

        // Una capa sin elementos se elimina.
        val emptyId = LayerPlan.createLayer(model, "Vacía")
        LayerPlan.deleteLayer(model, emptyId)
        assertFalse(model.containsLayer(emptyId))

        // Validaciones de catálogo.
        assertFailsWith<InvalidGeometryException> {
            LayerPlan.createLayer(model, "   ")
        }
        assertFailsWith<InvalidGeometryException> {
            LayerPlan.createLayer(model, "Color inválido", colorArgb = -1L)
        }
        assertFailsWith<InvalidGeometryException> {
            LayerPlan.createLayer(model, "Grosor inválido", lineWidthMm = 0.0)
        }
        assertFailsWith<TransactionException> {
            LayerPlan.validateLayers(emptyMap())
        }
        assertFailsWith<TransactionException> {
            LayerPlan.validateLayers(mapOf(customId to custom))
        }
    }

    @Test
    fun capaBloqueadaImpideCrearElementosNuevosYOperarTopologia() {
        val model = GeometryModel()
        val layerId = LayerPlan.createLayer(model, "Bloqueada")
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0,
            layerId = layerId
        )
        LayerPlan.updateLayer(
            model,
            layerId,
            "Bloqueada",
            colorArgb = LayerElement.DEFAULT_COLOR_ARGB,
            lineWidthMm = LayerElement.DEFAULT_LINE_WIDTH_MM,
            printEnabled = true,
            visible = true,
            locked = true
        )
        val before = model.snapshot()
        val rev = model.currentRevision()

        assertFailsWith<Exception> {
            FloorPlan.createWallAt(
                model,
                Point2D(0.0, 500.0),
                Point2D(1000.0, 500.0),
                100.0,
                layerId = layerId
            )
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model,
                wallId,
                OpeningType.DOOR,
                500.0,
                900.0,
                2100.0,
                WallFace.LEFT
            )
        }
        assertFailsWith<Exception> {
            FloorPlan.splitWall(model, wallId, Point2D(1000.0, 0.0))
        }
        assertFailsWith<Exception> {
            FloorPlan.reverseWall(model, wallId)
        }
        val vertexId = (model.get(wallId) as WallElement).startVertexId
        assertFailsWith<Exception> {
            FloorPlan.moveVertex(model, vertexId, Point2D(0.0, 100.0))
        }
        assertFailsWith<Exception> {
            FloorPlan.deleteWall(model, wallId)
        }
        assertFailsWith<InvalidGeometryException> {
            ElementStylePlan.setVisible(model, wallId, false)
        }
        assertFailsWith<InvalidGeometryException> {
            ElementStylePlan.setLayer(model, wallId, null)
        }
        assertFailsWith<InvalidGeometryException> {
            model.remove(wallId)
        }

        assertEquals(before, model.snapshot())
        assertEquals(rev, model.currentRevision())

        // Desbloquear permite de nuevo editar.
        LayerPlan.updateLayer(
            model,
            layerId,
            "Bloqueada",
            colorArgb = LayerElement.DEFAULT_COLOR_ARGB,
            lineWidthMm = LayerElement.DEFAULT_LINE_WIDTH_MM,
            printEnabled = true,
            visible = true,
            locked = false
        )
        ElementStylePlan.setVisible(model, wallId, false)
        assertFalse(model.get(wallId).visible)
    }

    @Test
    fun catalogoDeMaterialesSeAsignaSoloAParedesYHuecos() {
        val model = GeometryModel()
        assertTrue(model.allMaterials().isEmpty())
        val materialId = MaterialPlan.createMaterial(
            model,
            "Ladrillo",
            category = "Muro",
            colorArgb = 0xFFAA5533L,
            pattern = MaterialPattern.DIAGONAL_HATCH
        )
        val updated = MaterialPlan.updateMaterial(
            model,
            materialId,
            "Ladrillo visto",
            category = "Fachada",
            colorArgb = 0xFFBB6644L,
            pattern = MaterialPattern.CROSS_HATCH
        )
        assertEquals(materialId, updated.id)
        assertEquals("Ladrillo visto", updated.name)
        assertEquals(MaterialPattern.CROSS_HATCH, updated.pattern)

        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            500.0,
            900.0,
            2100.0,
            WallFace.LEFT
        )
        val circleId = FloorPlan.createCircle(model, Point2D(0.0, 500.0), 100.0)
        val pointId = model.add(PointElement(GeometryId.generate(), Point2D(10.0, 10.0)))

        ElementStylePlan.setMaterial(model, wallId, materialId)
        ElementStylePlan.setMaterial(model, openingId, materialId)
        assertEquals(materialId, (model.get(wallId) as WallElement).materialId)
        assertEquals(materialId, (model.get(openingId) as WallOpeningElement).materialId)

        assertFailsWith<InvalidGeometryException> {
            ElementStylePlan.setMaterial(model, circleId, materialId)
        }
        assertFailsWith<InvalidGeometryException> {
            ElementStylePlan.setMaterial(model, pointId, materialId)
        }
        assertFailsWith<InvalidGeometryException> {
            ElementStylePlan.setMaterial(model, wallId, MaterialId("inexistente"))
        }
        assertFailsWith<InvalidGeometryException> {
            MaterialPlan.deleteMaterial(model, materialId)
        }
        assertFailsWith<InvalidGeometryException> {
            MaterialPlan.createMaterial(model, "   ")
        }
        assertFailsWith<InvalidGeometryException> {
            MaterialPlan.createMaterial(model, "M", category = " ")
        }
        assertFailsWith<InvalidGeometryException> {
            MaterialPlan.createMaterial(model, "M", colorArgb = -5L)
        }
        val unusedId = MaterialPlan.createMaterial(model, "Sin uso")
        MaterialPlan.deleteMaterial(model, unusedId)
        assertFalse(model.containsMaterial(unusedId))

        ElementStylePlan.setMaterial(model, wallId, null)
        assertNull((model.get(wallId) as WallElement).materialId)
    }

    @Test
    fun visibilidadYBloqueoEfectivosFiltranRenderHitSnapInteraccionYRawUnion() {
        val model = GeometryModel()
        val layerId = LayerPlan.createLayer(model, "Capa pared")
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0,
            layerId = layerId
        )
        val wall = model.get(wallId) as WallElement
        ElementStylePlan.setLayer(model, wall.startVertexId, layerId)
        ElementStylePlan.setLayer(model, wall.endVertexId, layerId)
        val layersVisible = model.snapshotLayers()
        val visible = ElementStylePolicy.visibleElements(model.snapshot(), layersVisible)
        assertTrue(visible.containsKey(wallId))
        assertTrue(ElementStylePolicy.interactiveElements(model.snapshot(), layersVisible).containsKey(wallId))

        // Ocultar capa: fuera de visibles, interactivos, hit, snap y RAW_UNION.
        LayerPlan.updateLayer(
            model,
            layerId,
            "Capa pared",
            colorArgb = LayerElement.DEFAULT_COLOR_ARGB,
            lineWidthMm = LayerElement.DEFAULT_LINE_WIDTH_MM,
            printEnabled = true,
            visible = false,
            locked = false
        )
        val hiddenLayers = model.snapshotLayers()
        val visibleHidden = ElementStylePolicy.visibleElements(model.snapshot(), hiddenLayers)
        assertFalse(visibleHidden.containsKey(wallId))
        assertTrue(ElementStylePolicy.interactiveElements(model.snapshot(), hiddenLayers).isEmpty())
        // El elemento conserva su visible propio; la capa lo oculta de forma efectiva.
        assertTrue(model.get(wallId).visible)

        val hitHidden = HitTester.hit(
            visibleHidden,
            Point2D(1000.0, 0.0),
            50.0
        )
        assertEquals(GeometryHit.None, hitHidden)
        val snapHidden = SnapEngine.snap(
            visibleHidden,
            Point2D(0.0, 5.0),
            50.0,
            SnapContext(gridEnabled = false)
        )
        assertFalse(snapHidden.isSnapped)

        val cache = WallJoinCache()
        val revHidden = model.currentRevision()
        val joinHidden = cache.resolve(visibleHidden, revHidden, "default")
        assertTrue((joinHidden as WallJoinResult.Success).geometry.outlines.isEmpty())

        // Mostrar y bloquear: se dibuja (visible) pero no interactúa.
        LayerPlan.updateLayer(
            model,
            layerId,
            "Capa pared",
            colorArgb = LayerElement.DEFAULT_COLOR_ARGB,
            lineWidthMm = LayerElement.DEFAULT_LINE_WIDTH_MM,
            printEnabled = true,
            visible = true,
            locked = true
        )
        val lockedLayers = model.snapshotLayers()
        val visibleLocked = ElementStylePolicy.visibleElements(model.snapshot(), lockedLayers)
        assertTrue(visibleLocked.containsKey(wallId))
        val interactiveLocked = ElementStylePolicy.interactiveElements(
            visibleLocked,
            lockedLayers
        )
        assertTrue(interactiveLocked.isEmpty())
        val hitLocked = HitTester.hit(
            interactiveLocked,
            Point2D(1000.0, 0.0),
            50.0
        )
        assertEquals(GeometryHit.None, hitLocked)
        val snapLocked = SnapEngine.snap(
            interactiveLocked,
            Point2D(0.0, 5.0),
            50.0,
            SnapContext(gridEnabled = false)
        )
        assertFalse(snapLocked.isSnapped)

        // RAW_UNION se recalcula al cambiar revisión (cambio de capa).
        val joinLocked = cache.resolve(visibleLocked, model.currentRevision(), "default")
        val geometry = (joinLocked as WallJoinResult.Success).geometry
        assertTrue(geometry.outlines.isNotEmpty())
        assertNotNull(geometry.outlineFor(wallId))
        assertEquals(2000.0 * 200.0, geometry.unionAreaMm2!!, 0.5)
        assertEquals(SnapKind.VERTEX, SnapEngine.snap(
            visibleLocked,
            Point2D(0.0, 0.0),
            50.0
        ).candidate?.kind)
    }

    @Test
    fun preservaCapaYMaterialEnSplitReverseReutilizacionYHuecos() {
        val model = GeometryModel()
        val layerId = LayerPlan.createLayer(model, "Muros")
        val materialWall = MaterialPlan.createMaterial(model, "Hormigón", "Estructura")
        val materialOpening = MaterialPlan.createMaterial(model, "Madera", "Carpintería")

        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0,
            layerId = layerId
        )
        ElementStylePlan.setMaterial(model, wallId, materialWall)
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            200.0,
            800.0,
            2100.0,
            WallFace.LEFT,
            layerId = layerId
        )
        ElementStylePlan.setMaterial(model, openingId, materialOpening)

        val split = FloorPlan.splitWall(model, wallId, Point2D(1500.0, 0.0))
        val part1 = model.get(split.firstWallId) as WallElement
        val part2 = model.get(split.secondWallId) as WallElement
        assertEquals(layerId, part1.layerId)
        assertEquals(layerId, part2.layerId)
        assertEquals(materialWall, part1.materialId)
        assertEquals(materialWall, part2.materialId)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(split.firstWallId, opening.wallId)
        assertEquals(materialOpening, opening.materialId)
        assertEquals(layerId, opening.layerId)

        val reversed = FloorPlan.reverseWall(model, split.firstWallId)
        assertEquals(layerId, reversed.layerId)
        assertEquals(materialWall, reversed.materialId)
        assertEquals(materialOpening, (model.get(openingId) as WallOpeningElement).materialId)

        // Reutilización de tramo colineal exacto conserva el material del tramo.
        val reused = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(1500.0, 1000.0),
            thicknessMm = 200.0,
            layerId = layerId
        )
        assertTrue(split.firstWallId in reused.wallIds)
        assertEquals(materialWall, (model.get(split.firstWallId) as WallElement).materialId)
        val newWall = model.snapshot().values.filterIsInstance<WallElement>()
            .first { it.id !in setOf(split.firstWallId, split.secondWallId) }
        assertEquals(layerId, newWall.layerId)
        assertNull(newWall.materialId)
    }

    @Test
    fun contratoDeExtensionCubreTodasLasEntidadesYRechazaElementoTest() {
        val model = GeometryModel()
        val layerId = LayerPlan.createLayer(model, "Estilo")
        val elements = listOf<GeometryElement>(
            VertexElement(GeometryId.generate(), Point2D(0.0, 0.0)),
            WallElement(
                GeometryId.generate(),
                GeometryId("v1"),
                GeometryId("v2"),
                100.0,
                Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0))
            ),
            WallOpeningElement(
                GeometryId.generate(),
                GeometryId("w1"),
                OpeningType.DOOR,
                0.0,
                100.0,
                200.0,
                WallFace.LEFT,
                Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0)),
                doorConfig = DoorConfig.DEFAULT
            ),
            RoomElement(
                GeometryId.generate(),
                "Sala",
                listOf(GeometryId("w1"), GeometryId("w2"), GeometryId("w3")),
                listOf(Point2D(0.0, 0.0), Point2D(100.0, 0.0), Point2D(0.0, 100.0))
            ),
            PointElement(GeometryId.generate(), Point2D(0.0, 0.0)),
            SegmentElement(
                GeometryId.generate(),
                Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0))
            ),
            RectangleElement(
                GeometryId.generate(),
                Point2D(0.0, 0.0),
                Point2D(100.0, 100.0)
            ),
            CircleElement(GeometryId.generate(), Point2D(0.0, 0.0), 50.0),
            DimensionElement(
                id = GeometryId.generate(),
                anchorA = VertexRef(GeometryId("v1")),
                anchorB = VertexRef(GeometryId("v2")),
                orientation = DimensionOrientation.HORIZONTAL,
                offsetMm = 100.0,
                tier = 1
            )
        )
        for (element in elements) {
            val copied = ElementStylePlan.copyStyle(element, layerId, visible = false)
            assertEquals(layerId, copied.layerId)
            assertFalse(copied.visible)
            assertEquals(element.id, copied.id)
            assertEquals(element::class, copied::class)
        }
        assertFailsWith<InvalidGeometryException> {
            ElementStylePlan.copyStyle(
                TestOnlyTopologicalElement(GeometryId.generate(), null, true),
                layerId,
                true
            )
        }
        // Asignación de capa transaccional sobre entidad topológica válida.
        val model2 = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model2,
            Point2D(0.0, 0.0),
            Point2D(500.0, 0.0),
            100.0
        )
        assertNull(model2.get(wallId).layerId)
        assertFailsWith<InvalidGeometryException> {
            ElementStylePlan.setLayer(model2, wallId, LayerId("no-existe"))
        }
    }
}
