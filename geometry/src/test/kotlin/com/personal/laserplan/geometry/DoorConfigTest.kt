package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * F6.5.1.2: configuración explícita de puertas batientes (bisagra/giro),
 * geometría exacta en las cuatro combinaciones, invariancia física bajo
 * reverseWall y simetría, y conservación en el resto de transformaciones.
 */
class DoorConfigTest {

    private val allConfigs = listOf(
        DoorConfig(DoorHinge.START, DoorSwing.LEFT),
        DoorConfig(DoorHinge.START, DoorSwing.RIGHT),
        DoorConfig(DoorHinge.END, DoorSwing.LEFT),
        DoorConfig(DoorHinge.END, DoorSwing.RIGHT)
    )

    private data class WallSpec(
        val name: String,
        val startX: Double,
        val startY: Double,
        val endX: Double,
        val endY: Double
    )

    private val wallSpecs = listOf(
        WallSpec("horizontal", 0.0, 0.0, 1000.0, 0.0),
        WallSpec("vertical", 0.0, 0.0, 0.0, 1000.0),
        WallSpec("diagonal", 0.0, 0.0, 600.0, 800.0)
    )

    private fun modelWithDoor(
        spec: WallSpec = wallSpecs.first(),
        config: DoorConfig = DoorConfig.DEFAULT,
        thicknessMm: Double = 200.0,
        offsetMm: Double = 200.0,
        widthMm: Double = 300.0
    ): Triple<GeometryModel, GeometryId, GeometryId> {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(spec.startX, spec.startY),
            Point2D(spec.endX, spec.endY),
            thicknessMm
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            offsetMm,
            widthMm,
            2100.0,
            WallFace.LEFT,
            doorConfig = config
        )
        return Triple(model, wallId, openingId)
    }

    private fun symbol(
        model: GeometryModel,
        wallId: GeometryId,
        openingId: GeometryId
    ): DoorSymbolGeometry = OpeningSymbolResolver.resolve(
        model.get(wallId) as WallElement,
        model.get(openingId) as WallOpeningElement
    ) as DoorSymbolGeometry

    private fun expectedSymbol(
        wall: WallElement,
        opening: WallOpeningElement,
        config: DoorConfig
    ): DoorSymbolGeometry {
        val u = PlanGeometry.direction(wall)
        val n = PlanGeometry.leftNormal(wall)
        val hingePoint = if (config.hinge == DoorHinge.START) {
            opening.placement.start
        } else {
            opening.placement.end
        }
        val swingSign = if (config.swing == DoorSwing.LEFT) 1.0 else -1.0
        val pivot = Point2D(
            hingePoint.x + n.x * (wall.thicknessMm / 2.0) * swingSign,
            hingePoint.y + n.y * (wall.thicknessMm / 2.0) * swingSign
        )
        val closedDir = if (config.hinge == DoorHinge.START) {
            u
        } else {
            Point2D(-u.x, -u.y)
        }
        val sideDir = Point2D(n.x * swingSign, n.y * swingSign)
        val closedEnd = Point2D(
            pivot.x + closedDir.x * opening.widthMm,
            pivot.y + closedDir.y * opening.widthMm
        )
        val openEnd = Point2D(
            pivot.x + sideDir.x * opening.widthMm,
            pivot.y + sideDir.y * opening.widthMm
        )
        val cross = closedDir.x * sideDir.y - closedDir.y * sideDir.x
        return DoorSymbolGeometry(
            openingId = opening.id,
            wallId = wall.id,
            pivot = pivot,
            closedLeaf = Segment(pivot, closedEnd),
            openLeaf = Segment(pivot, openEnd),
            arc = OpeningArc(
                center = pivot,
                radiusMm = opening.widthMm,
                startPoint = closedEnd,
                endPoint = openEnd,
                counterClockwise = cross > 0.0
            )
        )
    }

    private fun assertPointEquals(
        expected: Point2D,
        actual: Point2D,
        tolerance: Double = 1e-6,
        message: String = ""
    ) {
        assertEquals(expected.x, actual.x, tolerance, "$message x")
        assertEquals(expected.y, actual.y, tolerance, "$message y")
    }

    private fun assertSymbolEquals(
        expected: DoorSymbolGeometry,
        actual: DoorSymbolGeometry,
        tolerance: Double = 1e-6
    ) {
        assertPointEquals(expected.pivot, actual.pivot, tolerance, "pivote")
        assertPointEquals(expected.closedLeaf.start, actual.closedLeaf.start, tolerance, "hoja cerrada inicio")
        assertPointEquals(expected.closedLeaf.end, actual.closedLeaf.end, tolerance, "hoja cerrada fin")
        assertPointEquals(expected.openLeaf.start, actual.openLeaf.start, tolerance, "hoja abierta inicio")
        assertPointEquals(expected.openLeaf.end, actual.openLeaf.end, tolerance, "hoja abierta fin")
        assertPointEquals(expected.arc.center, actual.arc.center, tolerance, "centro arco")
        assertPointEquals(expected.arc.startPoint, actual.arc.startPoint, tolerance, "arco inicio")
        assertPointEquals(expected.arc.endPoint, actual.arc.endPoint, tolerance, "arco fin")
        assertEquals(expected.arc.radiusMm, actual.arc.radiusMm, tolerance)
        assertEquals(expected.arc.counterClockwise, actual.arc.counterClockwise)
    }

    @Test
    fun cuatroCombinacionesEnParedesHorizontalVerticalYDiagonalSonExactas() {
        for (spec in wallSpecs) {
            for (config in allConfigs) {
                val (model, wallId, openingId) = modelWithDoor(spec, config)
                val wall = model.get(wallId) as WallElement
                val opening = model.get(openingId) as WallOpeningElement
                val actual = symbol(model, wallId, openingId)
                assertEquals(config, opening.doorConfig)
                assertSymbolEquals(
                    expectedSymbol(wall, opening, config),
                    actual
                )
                // Invariantes geométricas del símbolo.
                assertPointEquals(actual.pivot, actual.closedLeaf.start)
                assertPointEquals(actual.pivot, actual.openLeaf.start)
                assertEquals(300.0, actual.closedLeaf.length, 1e-9)
                assertEquals(300.0, actual.openLeaf.length, 1e-9)
                assertEquals(0.0, actual.closedLeaf.length - actual.openLeaf.length, 1e-9)
                assertEquals(300.0, actual.arc.radiusMm, 1e-9)
                assertPointEquals(actual.closedLeaf.end, actual.arc.startPoint)
                assertPointEquals(actual.openLeaf.end, actual.arc.endPoint)
                val points = actual.arc.samplePoints(32)
                assertEquals(33, points.size)
                assertPointEquals(actual.arc.startPoint, points.first())
                assertPointEquals(actual.arc.endPoint, points.last())
                // La hoja abierta y la cerrada son perpendiculares.
                val closedVector = Point2D(
                    actual.closedLeaf.end.x - actual.pivot.x,
                    actual.closedLeaf.end.y - actual.pivot.y
                )
                val openVector = Point2D(
                    actual.openLeaf.end.x - actual.pivot.x,
                    actual.openLeaf.end.y - actual.pivot.y
                )
                assertEquals(
                    0.0,
                    closedVector.x * openVector.x + closedVector.y * openVector.y,
                    1e-6
                )
            }
        }
    }

    @Test
    fun paredHorizontalCoordenadasExactasDeLasCuatroCombinaciones() {
        val spec = wallSpecs.first()
        val expected = mapOf(
            DoorConfig(DoorHinge.START, DoorSwing.LEFT) to DoorSymbolGeometry(
                openingId = GeometryId("ignored"),
                wallId = GeometryId("ignored"),
                pivot = Point2D(200.0, 100.0),
                closedLeaf = Segment(Point2D(200.0, 100.0), Point2D(500.0, 100.0)),
                openLeaf = Segment(Point2D(200.0, 100.0), Point2D(200.0, 400.0)),
                arc = OpeningArc(
                    Point2D(200.0, 100.0), 300.0,
                    Point2D(500.0, 100.0), Point2D(200.0, 400.0), true
                )
            ),
            DoorConfig(DoorHinge.END, DoorSwing.LEFT) to DoorSymbolGeometry(
                openingId = GeometryId("ignored"),
                wallId = GeometryId("ignored"),
                pivot = Point2D(500.0, 100.0),
                closedLeaf = Segment(Point2D(500.0, 100.0), Point2D(200.0, 100.0)),
                openLeaf = Segment(Point2D(500.0, 100.0), Point2D(500.0, 400.0)),
                arc = OpeningArc(
                    Point2D(500.0, 100.0), 300.0,
                    Point2D(200.0, 100.0), Point2D(500.0, 400.0), false
                )
            ),
            DoorConfig(DoorHinge.START, DoorSwing.RIGHT) to DoorSymbolGeometry(
                openingId = GeometryId("ignored"),
                wallId = GeometryId("ignored"),
                pivot = Point2D(200.0, -100.0),
                closedLeaf = Segment(Point2D(200.0, -100.0), Point2D(500.0, -100.0)),
                openLeaf = Segment(Point2D(200.0, -100.0), Point2D(200.0, -400.0)),
                arc = OpeningArc(
                    Point2D(200.0, -100.0), 300.0,
                    Point2D(500.0, -100.0), Point2D(200.0, -400.0), false
                )
            ),
            DoorConfig(DoorHinge.END, DoorSwing.RIGHT) to DoorSymbolGeometry(
                openingId = GeometryId("ignored"),
                wallId = GeometryId("ignored"),
                pivot = Point2D(500.0, -100.0),
                closedLeaf = Segment(Point2D(500.0, -100.0), Point2D(200.0, -100.0)),
                openLeaf = Segment(Point2D(500.0, -100.0), Point2D(500.0, -400.0)),
                arc = OpeningArc(
                    Point2D(500.0, -100.0), 300.0,
                    Point2D(200.0, -100.0), Point2D(500.0, -400.0), true
                )
            )
        )
        for ((config, expectedSymbol) in expected) {
            val (model, wallId, openingId) = modelWithDoor(spec, config)
            val actual = symbol(model, wallId, openingId)
            assertSymbolEquals(expectedSymbol, actual)
        }
    }

    @Test
    fun reverseWallConservaFisicamentePivoteHojaYArcoParaLasCuatroCombinaciones() {
        for (spec in listOf(wallSpecs[0], wallSpecs[2])) {
            for (config in allConfigs) {
                val (model, wallId, openingId) = modelWithDoor(spec, config)
                val beforeOpening = model.get(openingId) as WallOpeningElement
                val beforeSymbol = symbol(model, wallId, openingId)
                val beforeStart = beforeOpening.placement.start
                val beforeEnd = beforeOpening.placement.end

                FloorPlan.reverseWall(model, wallId)

                val afterOpening = model.get(openingId) as WallOpeningElement
                val afterSymbol = symbol(model, wallId, openingId)
                // Configuración local invertida y posición física conservada.
                assertEquals(
                    DoorConfig(config.hinge.opposite(), config.swing.opposite()),
                    afterOpening.doorConfig
                )
                assertPointEquals(beforeStart, afterOpening.placement.end)
                assertPointEquals(beforeEnd, afterOpening.placement.start)
                assertSymbolEquals(beforeSymbol, afterSymbol)
            }
        }
    }

    @Test
    fun simetriaConservaFisicamentePivoteHojaYArcoEInvierteSoloGiro() {
        val mirrorAxisStart = Point2D(0.0, -100.0)
        val mirrorAxisEnd = Point2D(0.0, 100.0)
        fun reflect(point: Point2D): Point2D = Point2D(-point.x, point.y)

        for (config in allConfigs) {
            val (model, wallId, openingId) = modelWithDoor(wallSpecs.first(), config)
            val beforeOpening = model.get(openingId) as WallOpeningElement
            val beforeSymbol = symbol(model, wallId, openingId)
            val beforeMid = beforeSymbol.arc.samplePoints(32)[16]

            CadTransformPlan.mirror(
                model,
                setOf(wallId),
                mirrorAxisStart,
                mirrorAxisEnd
            )

            val wallAfter = model.get(wallId) as WallElement
            val afterOpening = model.get(openingId) as WallOpeningElement
            val afterSymbol = symbol(model, wallId, openingId)
            // La pared conserva identidad de vértices inicio/fin: la bisagra
            // se mantiene y el giro local se invierte.
            assertEquals(config.hinge, afterOpening.doorConfig?.hinge)
            assertEquals(config.swing.opposite(), afterOpening.doorConfig?.swing)
            assertEquals(WallFace.RIGHT, afterOpening.referenceFace)

            assertPointEquals(reflect(beforeSymbol.pivot), afterSymbol.pivot)
            assertPointEquals(
                reflect(beforeSymbol.closedLeaf.end),
                afterSymbol.closedLeaf.end
            )
            assertPointEquals(
                reflect(beforeSymbol.openLeaf.end),
                afterSymbol.openLeaf.end
            )
            assertPointEquals(reflect(beforeSymbol.arc.startPoint), afterSymbol.arc.startPoint)
            assertPointEquals(reflect(beforeSymbol.arc.endPoint), afterSymbol.arc.endPoint)
            assertEquals(beforeSymbol.arc.radiusMm, afterSymbol.arc.radiusMm, 1e-9)
            assertNotEquals(beforeSymbol.arc.counterClockwise, afterSymbol.arc.counterClockwise)
            assertPointEquals(
                reflect(beforeMid),
                afterSymbol.arc.samplePoints(32)[16],
                1e-6
            )
            // La pared realmente reflejada tiene extremos opuestos en X; el
            // offset se conserva respecto al inicio y el tramo se refleja.
            assertEquals(-beforeOpening.placement.start.x, afterOpening.placement.start.x, 1e-6)
            assertEquals(-beforeOpening.placement.end.x, afterOpening.placement.end.x, 1e-6)
            assertEquals(0.0, wallAfter.axis.start.x, 1e-9)
            assertEquals(-1000.0, wallAfter.axis.end.x, 1e-9)
        }
    }

    @Test
    fun moverGirarYCopiarConservanConfiguracionYTransformanElSimbolo() {
        // Mover.
        val (moveModel, moveWallId, moveOpeningId) = modelWithDoor(
            config = DoorConfig(DoorHinge.END, DoorSwing.RIGHT)
        )
        val moveBefore = symbol(moveModel, moveWallId, moveOpeningId)
        CadTransformPlan.move(moveModel, setOf(moveWallId), 500.0, 250.0)
        val moveAfter = symbol(moveModel, moveWallId, moveOpeningId)
        assertEquals(
            DoorConfig(DoorHinge.END, DoorSwing.RIGHT),
            (moveModel.get(moveOpeningId) as WallOpeningElement).doorConfig
        )
        assertPointEquals(
            Point2D(moveBefore.pivot.x + 500.0, moveBefore.pivot.y + 250.0),
            moveAfter.pivot
        )
        assertPointEquals(
            Point2D(moveBefore.openLeaf.end.x + 500.0, moveBefore.openLeaf.end.y + 250.0),
            moveAfter.openLeaf.end
        )

        // Girar 90° alrededor del origen.
        val (rotateModel, rotateWallId, rotateOpeningId) = modelWithDoor(
            config = DoorConfig(DoorHinge.START, DoorSwing.RIGHT)
        )
        val rotateBefore = symbol(rotateModel, rotateWallId, rotateOpeningId)
        fun rotate90(p: Point2D) = Point2D(-p.y, p.x)
        CadTransformPlan.rotate(rotateModel, setOf(rotateWallId), Point2D(0.0, 0.0), 90.0)
        val rotateAfter = symbol(rotateModel, rotateWallId, rotateOpeningId)
        assertEquals(
            DoorConfig(DoorHinge.START, DoorSwing.RIGHT),
            (rotateModel.get(rotateOpeningId) as WallOpeningElement).doorConfig
        )
        assertPointEquals(rotate90(rotateBefore.pivot), rotateAfter.pivot)
        assertPointEquals(rotate90(rotateBefore.closedLeaf.end), rotateAfter.closedLeaf.end)
        assertPointEquals(rotate90(rotateBefore.openLeaf.end), rotateAfter.openLeaf.end)
        assertPointEquals(rotate90(rotateBefore.arc.startPoint), rotateAfter.arc.startPoint)
        assertPointEquals(rotate90(rotateBefore.arc.endPoint), rotateAfter.arc.endPoint)
        assertEquals(rotateBefore.arc.counterClockwise, rotateAfter.arc.counterClockwise)

        // Copiar mantiene configuración y desplaza el símbolo.
        val (copyModel, copyWallId, copyOpeningId) = modelWithDoor(
            config = DoorConfig(DoorHinge.END, DoorSwing.LEFT)
        )
        val copyBefore = symbol(copyModel, copyWallId, copyOpeningId)
        val result = CadTransformPlan.copy(copyModel, setOf(copyWallId), 0.0, 500.0)
        val copiedOpening = copyModel.snapshot().values
            .filterIsInstance<WallOpeningElement>()
            .first { it.id != copyOpeningId }
        assertEquals(
            DoorConfig(DoorHinge.END, DoorSwing.LEFT),
            copiedOpening.doorConfig
        )
        assertTrue(copiedOpening.wallId in result.selectedIds)
        val copiedWall = copyModel.get(copiedOpening.wallId) as WallElement
        val copiedSymbol = OpeningSymbolResolver.resolve(copiedWall, copiedOpening)
            as DoorSymbolGeometry
        assertPointEquals(
            Point2D(copyBefore.pivot.x, copyBefore.pivot.y + 500.0),
            copiedSymbol.pivot
        )
        assertPointEquals(
            Point2D(copyBefore.openLeaf.end.x, copyBefore.openLeaf.end.y + 500.0),
            copiedSymbol.openLeaf.end
        )
        // El original permanece intacto.
        assertSymbolEquals(copyBefore, symbol(copyModel, copyWallId, copyOpeningId))
    }

    @Test
    fun dividirRecortarYAlargarConservanConfiguracionYPosicionFisica() {
        // Dividir pared sin atravesar el hueco.
        val (splitModel, splitWallId, splitOpeningId) = modelWithDoor(
            spec = WallSpec("horizontal", 0.0, 0.0, 2000.0, 0.0),
            config = DoorConfig(DoorHinge.END, DoorSwing.RIGHT),
            offsetMm = 1200.0,
            widthMm = 300.0
        )
        val splitBefore = symbol(splitModel, splitWallId, splitOpeningId)
        val splitResult = FloorPlan.splitWall(
            splitModel,
            splitWallId,
            Point2D(600.0, 0.0)
        )
        val splitOpening = splitModel.get(splitOpeningId) as WallOpeningElement
        assertEquals(DoorConfig(DoorHinge.END, DoorSwing.RIGHT), splitOpening.doorConfig)
        assertEquals(splitResult.secondWallId, splitOpening.wallId)
        assertSymbolEquals(splitBefore, symbol(splitModel, splitOpening.wallId, splitOpeningId))

        // Recortar el extremo inicial de la pared (desplaza el offset, no el hueco).
        val (trimModel, trimWallId, trimOpeningId) = modelWithDoor(
            config = DoorConfig(DoorHinge.START, DoorSwing.LEFT),
            offsetMm = 600.0,
            widthMm = 300.0
        )
        val trimBefore = symbol(trimModel, trimWallId, trimOpeningId)
        val cutterId = FloorPlan.createSegment(
            trimModel,
            Point2D(400.0, -200.0),
            Point2D(400.0, 200.0)
        )
        CadModifyPlan.trim(trimModel, trimWallId, cutterId, Point2D(50.0, 0.0))
        val trimOpening = trimModel.get(trimOpeningId) as WallOpeningElement
        assertEquals(DoorConfig(DoorHinge.START, DoorSwing.LEFT), trimOpening.doorConfig)
        assertEquals(200.0, trimOpening.offsetFromStartMm, 1e-9)
        assertSymbolEquals(trimBefore, symbol(trimModel, trimWallId, trimOpeningId))

        // Alargar el extremo inicial hasta x=0 conserva el hueco físico.
        val extendModel = GeometryModel()
        val extendWallId = FloorPlan.createWallAt(
            extendModel,
            Point2D(400.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val extendOpeningId = FloorPlan.addOpening(
            extendModel,
            extendWallId,
            OpeningType.DOOR,
            200.0,
            300.0,
            2100.0,
            WallFace.LEFT,
            doorConfig = DoorConfig(DoorHinge.END, DoorSwing.LEFT)
        )
        val extendBefore = symbol(extendModel, extendWallId, extendOpeningId)
        val extendCutter = FloorPlan.createSegment(
            extendModel,
            Point2D(0.0, -200.0),
            Point2D(0.0, 200.0)
        )
        CadModifyPlan.extend(
            extendModel,
            extendWallId,
            extendCutter,
            LinearEndpoint.START
        )
        val extendOpening = extendModel.get(extendOpeningId) as WallOpeningElement
        assertEquals(DoorConfig(DoorHinge.END, DoorSwing.LEFT), extendOpening.doorConfig)
        assertEquals(600.0, extendOpening.offsetFromStartMm, 1e-9)
        assertSymbolEquals(extendBefore, symbol(extendModel, extendWallId, extendOpeningId))
    }

    @Test
    fun puertaNuevaUsaDoorConfigPorDefectoYRechazaConfigEnNoPuertas() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val doorId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        val door = model.get(doorId) as WallOpeningElement
        assertEquals(DoorConfig.DEFAULT, door.doorConfig)
        assertEquals(DoorHinge.START, door.doorConfig?.hinge)
        assertEquals(DoorSwing.LEFT, door.doorConfig?.swing)

        val explicitId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            600.0,
            300.0,
            2100.0,
            WallFace.LEFT,
            doorConfig = DoorConfig(DoorHinge.END, DoorSwing.RIGHT)
        )
        assertEquals(
            DoorConfig(DoorHinge.END, DoorSwing.RIGHT),
            (model.get(explicitId) as WallOpeningElement).doorConfig
        )

        val before = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model,
                wallId,
                OpeningType.WINDOW,
                1000.0,
                300.0,
                1200.0,
                WallFace.LEFT,
                frameDepthMm = 50.0,
                doorConfig = DoorConfig.DEFAULT
            )
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model,
                wallId,
                OpeningType.PASSAGE,
                1000.0,
                300.0,
                2100.0,
                WallFace.LEFT,
                doorConfig = DoorConfig.DEFAULT
            )
        }
        assertEquals(before, model.snapshot())

        // Invariante de construcción directa.
        val wall = model.get(wallId) as WallElement
        assertFailsWith<IllegalArgumentException> {
            WallOpeningElement(
                id = GeometryId("door-without-config"),
                wallId = wallId,
                type = OpeningType.DOOR,
                offsetFromStartMm = 1000.0,
                widthMm = 200.0,
                heightMm = 2100.0,
                referenceFace = WallFace.LEFT,
                placement = PlanGeometry.openingSpan(wall, 1000.0, 200.0)
            )
        }
        assertFailsWith<IllegalArgumentException> {
            WallOpeningElement(
                id = GeometryId("window-with-config"),
                wallId = wallId,
                type = OpeningType.WINDOW,
                offsetFromStartMm = 1000.0,
                widthMm = 200.0,
                heightMm = 1200.0,
                referenceFace = WallFace.LEFT,
                placement = PlanGeometry.openingSpan(wall, 1000.0, 200.0),
                doorConfig = DoorConfig.DEFAULT
            )
        }
    }

    @Test
    fun flipCaraNoModificaSimboloDePuertaConfigurada() {
        for (config in allConfigs) {
            val (model, wallId, openingId) = modelWithDoor(
                spec = wallSpecs[2],
                config = config
            )
            val wall = model.get(wallId) as WallElement
            val opening = model.get(openingId) as WallOpeningElement
            val before = OpeningSymbolResolver.resolve(wall, opening)
            val flipped = opening.copy(
                referenceFace = opening.referenceFace.opposite()
            )
            val after = OpeningSymbolResolver.resolve(wall, flipped)
            assertIs<DoorSymbolGeometry>(after)
            assertEquals(before, after)
            assertEquals(config, flipped.doorConfig)
        }
    }

    @Test
    fun arcMuestreadoPermaneceEnElLadoDeGiroYSobreLaCaraCorrecta() {
        for (config in allConfigs) {
            val (model, wallId, openingId) = modelWithDoor(
                spec = wallSpecs[1],
                config = config
            )
            val wall = model.get(wallId) as WallElement
            val opening = model.get(openingId) as WallOpeningElement
            val symbol = symbol(model, wallId, openingId)
            val n = PlanGeometry.leftNormal(wall)
            val sign = if (config.swing == DoorSwing.LEFT) 1.0 else -1.0
            // El pivote está en la cara del lado de giro.
            val axisPoint = if (config.hinge == DoorHinge.START) {
                opening.placement.start
            } else {
                opening.placement.end
            }
            val pivotOffset = Point2D(
                symbol.pivot.x - axisPoint.x,
                symbol.pivot.y - axisPoint.y
            )
            val expectedOffset = Point2D(
                n.x * (wall.thicknessMm / 2.0) * sign,
                n.y * (wall.thicknessMm / 2.0) * sign
            )
            assertPointEquals(expectedOffset, pivotOffset)
            // Puntos interiores del arco quedan del lado de giro respecto al eje.
            val points = symbol.arc.samplePoints(32)
            for (point in points.drop(1).dropLast(1)) {
                val projectionOnNormal =
                    (point.x - axisPoint.x) * n.x * sign +
                        (point.y - axisPoint.y) * n.y * sign
                assertTrue(
                    projectionOnNormal > wall.thicknessMm / 2.0,
                    "El arco debe quedar fuera de la cara de giro ($config): $point"
                )
            }
            // La hoja abierta parte del pivote, mide el ancho del hueco y
            // termina en el lado de giro.
            val openVector = Point2D(
                symbol.openLeaf.end.x - symbol.pivot.x,
                symbol.openLeaf.end.y - symbol.pivot.y
            )
            assertEquals(300.0, kotlin.math.hypot(openVector.x, openVector.y), 1e-6)
            val openProjectionOnNormal =
                openVector.x * n.x * sign + openVector.y * n.y * sign
            assertEquals(300.0, openProjectionOnNormal, 1e-6)
        }
    }
}
