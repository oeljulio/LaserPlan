package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * F6.5.1.1 T2/D-H1: validación de huecos solapados/contiguos y de marco.
 */
class OpeningValidationTest {

    private fun modelWithWall(
        lengthMm: Double = 2000.0,
        thicknessMm: Double = 200.0
    ): Pair<GeometryModel, GeometryId> {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(lengthMm, 0.0),
            thicknessMm
        )
        return model to wallId
    }

    @Test
    fun solapeParcialTotalYContactoExactoSeRechazanAtomicamente() {
        val (model, wallId) = modelWithWall()
        FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        val beforeElements = model.snapshot()
        val beforeRevision = model.currentRevision()

        // Solape parcial (100..400 vs 350..650).
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model, wallId, OpeningType.DOOR, 350.0, 300.0, 2100.0, WallFace.LEFT
            )
        }
        // Contención total.
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model, wallId, OpeningType.DOOR, 150.0, 100.0, 2100.0, WallFace.LEFT
            )
        }
        // Contacto exacto (400).
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model, wallId, OpeningType.DOOR, 400.0, 300.0, 2100.0, WallFace.LEFT
            )
        }
        assertEquals(beforeElements, model.snapshot())
        assertEquals(beforeRevision, model.currentRevision())
    }

    @Test
    fun separacionIgualAToleranciaSeRechazaYMayorSeAcepta() {
        val (model, wallId) = modelWithWall(lengthMm = 2000.0)
        FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        // gap exactamente = JOIN_BOUNDARY_MATCH_MM (1e-4 mm): rechazado.
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model,
                wallId,
                OpeningType.DOOR,
                400.0 + GeometryTolerances.JOIN_BOUNDARY_MATCH_MM,
                200.0,
                2100.0,
                WallFace.LEFT
            )
        }
        // gap = 1e-4 + 1e-6: aceptado.
        val accepted = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            400.0 + GeometryTolerances.JOIN_BOUNDARY_MATCH_MM + 1e-6,
            200.0,
            2100.0,
            WallFace.LEFT
        )
        assertNotNull(model.getOrNull(accepted))
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun huecosEnParedesDistintasNoSeComparanPorIntervalos() {
        val model = GeometryModel()
        val wallA = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val wallB = FloorPlan.createWallAt(model, Point2D(0.0, 1000.0), Point2D(2000.0, 1000.0), 200.0)
        FloorPlan.addOpening(model, wallA, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT)
        FloorPlan.addOpening(model, wallB, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun conflictoSeDetectaAunqueHuecosOoCapaEstanOcultosOBloqueados() {
        val model = GeometryModel()
        val layer = LayerPlan.createLayer(model, "Huecos")
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0, layerId = layer
        )
        val wall = model.get(wallId) as WallElement
        val v1 = VertexElement(GeometryId("ov1"), Point2D(100.0, -100.0))
        val v2 = VertexElement(GeometryId("ov2"), Point2D(500.0, 100.0))
        // Construcción directa sintética (simula snapshot legada/corrupta)
        // con dos huecos solapados, ocultos y en capa bloqueada.
        val o1 = WallOpeningElement(
            id = GeometryId("ol1"),
            wallId = wallId,
            type = OpeningType.DOOR,
            offsetFromStartMm = 100.0,
            widthMm = 300.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 100.0, 300.0),
            layerId = layer,
            visible = false,
            doorConfig = DoorConfig.DEFAULT
        )
        val o2 = WallOpeningElement(
            id = GeometryId("ol2"),
            wallId = wallId,
            type = OpeningType.DOOR,
            offsetFromStartMm = 300.0,
            widthMm = 300.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 300.0, 300.0),
            layerId = layer,
            visible = false,
            doorConfig = DoorConfig.DEFAULT
        )
        val elements = LinkedHashMap<GeometryId, GeometryElement>()
        elements.putAll(model.snapshot())
        elements[v1.id] = v1
        elements[v2.id] = v2
        elements[o1.id] = o1
        elements[o2.id] = o2
        // Capa bloqueada además de huecos ocultos.
        LayerPlan.updateLayer(
            model, layer, "Huecos", visible = false, locked = true
        )
        assertFailsWith<TransactionException> { FloorPlan.validatePlan(elements) }
    }

    @Test
    fun edicionDeAnchoUOffsetEnTransaccionRechazaConflictoSinCambios() {
        val (model, wallId) = modelWithWall(lengthMm = 1500.0)
        val first = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        val second = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 500.0, 300.0, 2100.0, WallFace.LEFT
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()
        val opening = model.get(second) as WallOpeningElement
        val wall = model.get(wallId) as WallElement
        val tx = model.beginTransaction()
        tx.applyChange(
            opening.copy(
                offsetFromStartMm = 350.0,
                placement = PlanGeometry.openingSpan(wall, 350.0, opening.widthMm)
            )
        )
        assertFailsWith<TransactionException> {
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        }
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertTrue(model.get(first) is WallOpeningElement)
    }

    @Test
    fun validacionDeMarcoVentanaNuevaYLegacy() {
        val (model, wallId) = modelWithWall(lengthMm = 2000.0, thicknessMm = 200.0)
        // Ventana nueva sin marco: rechazada.
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model, wallId, OpeningType.WINDOW, 100.0, 300.0, 1200.0, WallFace.LEFT
            )
        }
        // Marco inválido: 0, negativo, >= espesor/2 y no finito.
        for (invalid in listOf(0.0, -5.0, 100.0, 120.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertFailsWith<Exception>("Marco $invalid debía rechazarse") {
                FloorPlan.addOpening(
                    model, wallId, OpeningType.WINDOW, 100.0, 300.0, 1200.0,
                    WallFace.LEFT, frameDepthMm = invalid
                )
            }
        }
        // Ventana nueva con marco válido (50 < 100) se crea.
        val windowId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 100.0, 300.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        assertEquals(50.0, (model.get(windowId) as WallOpeningElement).frameDepthMm)

        // DOOR/PASSAGE con marco no nulo rechazados.
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model, wallId, OpeningType.DOOR, 600.0, 300.0, 2100.0,
                WallFace.LEFT, frameDepthMm = 50.0
            )
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model, wallId, OpeningType.PASSAGE, 600.0, 300.0, 2100.0,
                WallFace.LEFT, frameDepthMm = 50.0
            )
        }

        // Ventana legacy con frameDepthMm=null válida (p. ej. migrada de v3);
        // puerta con marco no nulo y ventana fuera de rango se rechazan en validatePlan.
        val wall = model.get(wallId) as WallElement
        val legacy = WallOpeningElement(
            id = GeometryId("legacy-window"),
            wallId = wallId,
            type = OpeningType.WINDOW,
            offsetFromStartMm = 700.0,
            widthMm = 200.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 700.0, 200.0)
        )
        val doorWithFrame = WallOpeningElement(
            id = GeometryId("bad-door-frame"),
            wallId = wallId,
            type = OpeningType.DOOR,
            offsetFromStartMm = 1100.0,
            widthMm = 200.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 1100.0, 200.0),
            frameDepthMm = 10.0,
            doorConfig = DoorConfig.DEFAULT
        )
        val windowTooDeep = WallOpeningElement(
            id = GeometryId("bad-window-frame"),
            wallId = wallId,
            type = OpeningType.WINDOW,
            offsetFromStartMm = 1400.0,
            widthMm = 200.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 1400.0, 200.0),
            frameDepthMm = 100.0
        )
        val base = LinkedHashMap(model.snapshot())
        base[legacy.id] = legacy
        FloorPlan.validatePlan(base)
        base[doorWithFrame.id] = doorWithFrame
        assertFailsWith<TransactionException> { FloorPlan.validatePlan(base) }
        base.remove(doorWithFrame.id)
        base[windowTooDeep.id] = windowTooDeep
        assertFailsWith<TransactionException> { FloorPlan.validatePlan(base) }
    }

    @Test
    fun cambiarEspesorQueInvalidaMarcoSeRechazaAtomicamente() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 100.0, 300.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 80.0
        )
        val before = model.snapshot()
        val wall = model.get(wallId) as WallElement
        val tx = model.beginTransaction()
        tx.applyChange(wall.copy(thicknessMm = 150.0))
        assertFailsWith<TransactionException> {
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        }
        assertEquals(before, model.snapshot())
        // Espesor 300 mantiene válido 80 < 150.
        val tx2 = model.beginTransaction()
        tx2.applyChange(wall.copy(thicknessMm = 300.0))
        tx2.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        tx2.commit(model)
        assertEquals(300.0, (model.get(wallId) as WallElement).thicknessMm)
    }

    @Test
    fun transformacionesConservanMarcoYRevalidan() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val windowId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 200.0, 300.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        // splitWall fuera del hueco conserva frameDepthMm.
        val split = FloorPlan.splitWall(model, wallId, Point2D(1000.0, 0.0))
        val splitWindow = model.snapshot().values.filterIsInstance<WallOpeningElement>().single()
        assertEquals(50.0, splitWindow.frameDepthMm)
        assertTrue(splitWindow.wallId in setOf(split.firstWallId, split.secondWallId))

        // reverseWall conserva frame.
        val wallForWindow = model.get(splitWindow.wallId) as WallElement
        FloorPlan.reverseWall(model, wallForWindow.id)
        val reversedWindow = model.get(windowId) as WallOpeningElement
        assertEquals(50.0, reversedWindow.frameDepthMm)

        // Copia de la pared con su hueco conserva frame y genera ID nuevo.
        val wallIdAfterReverse = reversedWindow.wallId
        val result = CadTransformPlan.copy(
            model, setOf(wallIdAfterReverse), 0.0, 1000.0
        )
        val copiedWallId = result.selectedIds.single()
        val copied = model.snapshot().values
            .filterIsInstance<WallOpeningElement>()
            .first { it.wallId == copiedWallId }
        assertEquals(50.0, copied.frameDepthMm)
        assertTrue(copied.id != windowId)

        // Rotación y simetría conservan el marco tras recalcular placement/cara.
        val transformModel = GeometryModel()
        val tw = FloorPlan.createWallAt(
            transformModel, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val twWindow = FloorPlan.addOpening(
            transformModel, tw, OpeningType.WINDOW, 200.0, 300.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        CadTransformPlan.rotate(transformModel, setOf(tw), Point2D(0.0, 0.0), 90.0)
        assertEquals(50.0, (transformModel.get(twWindow) as WallOpeningElement).frameDepthMm)
        CadTransformPlan.mirror(
            transformModel, setOf(tw), Point2D(0.0, 0.0), Point2D(0.0, 1000.0)
        )
        val mirroredWindow = transformModel.get(twWindow) as WallOpeningElement
        assertEquals(50.0, mirroredWindow.frameDepthMm)
        FloorPlan.validatePlan(transformModel.snapshot())
    }
}
