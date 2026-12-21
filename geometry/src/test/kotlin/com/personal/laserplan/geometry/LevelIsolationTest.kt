package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pruebas de niveles F6.2: catálogo estable, topología independiente por
 * nivel, referencias cruzadas rechazadas y operaciones de nivel atómicas.
 */
class LevelIsolationTest {

    private fun createSecondLevel(
        model: GeometryModel,
        name: String = "Planta 2",
        elevationMm: Double = 3000.0,
        heightMm: Double = 2800.0
    ): LevelId = LevelPlan.createLevel(model, name, elevationMm, heightMm)

    private fun createRectangleOn(
        model: GeometryModel,
        levelId: LevelId,
        originX: Double = 0.0,
        originY: Double = 0.0,
        size: Double = 2000.0,
        thickness: Double = 200.0,
        roomName: String = "Sala"
    ): RectangleResult = FloorPlan.createRectangle(
        model,
        Point2D(originX, originY),
        Point2D(originX + size, originY + size),
        thicknessMm = thickness,
        createRoom = true,
        roomName = roomName,
        levelId = levelId
    )

    @Test
    fun modeloPorDefectoYOperacionesDeCatalogoDeNiveles() {
        val model = GeometryModel()
        assertEquals(1, model.allLevels().size)
        assertEquals(LevelId.DEFAULT, model.allLevels().single().id)
        assertEquals(0, model.elementCount())

        val secondId = createSecondLevel(model)
        val second = model.getLevel(secondId)
        assertEquals("Planta 2", second.name)
        assertEquals(3000.0, second.elevationMm)
        assertEquals(2800.0, second.heightMm)
        assertEquals(1, second.order)

        // Editar conserva ID y orden.
        val updated = LevelPlan.updateLevel(model, secondId, "Planta Alta", -500.0, 2500.0)
        assertEquals(secondId, updated.id)
        assertEquals(1, updated.order)
        assertEquals("Planta Alta", updated.name)
        assertEquals(-500.0, updated.elevationMm)
        assertEquals(2500.0, updated.heightMm)

        // Reordenar recompacta 0..n-1.
        LevelPlan.reorderLevel(model, secondId, 0)
        val ordered = model.allLevels()
        assertEquals(listOf(secondId, LevelId.DEFAULT), ordered.map { it.id })
        assertEquals(listOf(0, 1), ordered.map { it.order })

        // Eliminar un nivel vacío recompacta; no se puede eliminar el último.
        LevelPlan.deleteLevel(model, secondId)
        assertEquals(listOf(LevelId.DEFAULT), model.allLevels().map { it.id })
        assertEquals(0, model.getLevel(LevelId.DEFAULT).order)
        assertFailsWith<InvalidGeometryException> {
            LevelPlan.deleteLevel(model, LevelId.DEFAULT)
        }
    }

    @Test
    fun validacionesDeNivelYReferenciasEnTransaccion() {
        val model = GeometryModel()
        val second = createSecondLevel(model)

        // Nivel con elementos no se elimina.
        createRectangleOn(model, second, roomName = "Planta 2 Sala")
        assertFailsWith<InvalidGeometryException> {
            LevelPlan.deleteLevel(model, second)
        }
        assertTrue(model.containsLevel(second))

        // Nombre vacío / elevación no finita / altura no positiva se rechazan
        // sin incrementar la revisión.
        val rev = model.currentRevision()
        assertFailsWith<InvalidGeometryException> {
            LevelPlan.createLevel(model, "   ", 0.0, 2600.0)
        }
        assertFailsWith<InvalidGeometryException> {
            LevelPlan.createLevel(model, "X", Double.NaN, 2600.0)
        }
        assertFailsWith<InvalidGeometryException> {
            LevelPlan.createLevel(model, "X", 0.0, 0.0)
        }
        assertFailsWith<InvalidGeometryException> {
            LevelPlan.updateLevel(model, second, "  ", 0.0, 2600.0)
        }
        assertFailsWith<InvalidGeometryException> {
            LevelPlan.reorderLevel(model, second, 99)
        }
        assertEquals(rev, model.currentRevision())
    }

    @Test
    fun topologiaIndependientePorNivelPermiteMismasCoordenadasYNumeros() {
        val model = GeometryModel()
        val second = createSecondLevel(model)
        val first = createRectangleOn(model, LevelId.DEFAULT, roomName = "Sala 1")
        val secondRect = createRectangleOn(model, second, roomName = "Sala 2")

        assertTrue(first.roomId != null && secondRect.roomId != null)
        val snapshot = model.snapshot()
        val levels = model.snapshotLevels()
        FloorPlan.validatePlan(snapshot, levels)

        val firstRoom = snapshot[first.roomId] as RoomElement
        val secondRoom = snapshot[secondRect.roomId] as RoomElement
        assertEquals(LevelId.DEFAULT, firstRoom.levelId)
        assertEquals(second, secondRoom.levelId)
        // Cada nivel numera sus habitaciones de forma independiente.
        assertEquals("001", firstRoom.number)
        assertEquals("001", secondRoom.number)
        assertTrue(snapshot.values.filterIsInstance<WallElement>().all { it.levelId in setOf(LevelId.DEFAULT, second) })
        // Vértices en las mismas coordenadas en niveles diferentes no colisionan.
        assertEquals(8, snapshot.values.count { it is VertexElement })
        assertEquals(8, snapshot.values.count { it is WallElement })

        // Si se duplica un vértice dentro del mismo nivel, la validación falla.
        val cloneVertex = (snapshot.values.filterIsInstance<VertexElement>()
            .first { it.levelId == second }).copy(id = GeometryId.generate())
        val tx = model.beginTransaction()
        tx.applyChange(cloneVertex)
        assertFailsWith<TransactionException> {
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        }
    }

    @Test
    fun creacionEnNivelNoReutilizaVerticesNiDivideParedesDeOtroNivel() {
        val model = GeometryModel()
        val second = createSecondLevel(model)
        // Pared del nivel por defecto entre (0,0) y (2000,0).
        val defaultWallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0,
            levelId = LevelId.DEFAULT
        )
        val defaultVertexIds = model.snapshot().values.filterIsInstance<VertexElement>()
            .map { it.id }.toSet()

        // Pared del segundo nivel que parte de la misma coordenada (0,0).
        val secondWallId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(0.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1000.0)),
            150.0,
            levelId = second
        )
        val secondVertexAtOrigin = model.snapshot().values.filterIsInstance<VertexElement>()
            .filter { it.levelId == second }
            .first { it.position == Point2D(0.0, 0.0) }
        assertTrue(secondVertexAtOrigin.id !in defaultVertexIds)
        assertEquals(second, secondVertexAtOrigin.levelId)

        // Pared del segundo nivel que cruza geométricamente la del primero:
        // no debe dividir la pared del nivel por defecto.
        val crossingId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, -500.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 500.0)),
            100.0,
            levelId = second
        )
        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        assertEquals(1, walls.count { it.levelId == LevelId.DEFAULT })
        assertEquals(defaultWallId, walls.first { it.levelId == LevelId.DEFAULT }.id)
        assertEquals(2, walls.count { it.levelId == second })
        assertEquals(second, model.get(secondWallId).levelId)
        assertEquals(second, model.get(crossingId).levelId)

        // Hueco y habitación heredan el nivel de su pared.
        val openingId = FloorPlan.addOpening(
            model,
            defaultWallId,
            OpeningType.DOOR,
            500.0,
            900.0,
            2100.0,
            WallFace.LEFT
        )
        assertEquals(LevelId.DEFAULT, model.get(openingId).levelId)
    }

    @Test
    fun referenciasCruzadasEntreNivelesSeRechazan() {
        val model = GeometryModel()
        val second = createSecondLevel(model)
        val firstRect = createRectangleOn(model, LevelId.DEFAULT)
        val secondRect = createRectangleOn(model, second)
        val snapshot = model.snapshot()
        val firstWall = snapshot[firstRect.wallIds.first()] as WallElement
        val secondWall = snapshot[secondRect.wallIds.first()] as WallElement
        val secondRoom = snapshot[secondRect.roomId] as RoomElement

        val rev = model.currentRevision()

        // Pared del nivel por defecto usando un vértice del segundo nivel.
        val badWall = firstWall.copy(
            id = GeometryId.generate(),
            startVertexId = secondWall.startVertexId,
            endVertexId = firstWall.endVertexId
        )
        assertFailsWith<TransactionException> {
            val tx = model.beginTransaction()
            tx.applyChange(badWall)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        }

        // Hueco de un nivel sobre pared de otro.
        val badOpening = WallOpeningElement(
            id = GeometryId.generate(),
            wallId = firstWall.id,
            type = OpeningType.DOOR,
            offsetFromStartMm = 0.0,
            widthMm = 800.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(firstWall, 0.0, 800.0),
            levelId = second,
            doorConfig = DoorConfig.DEFAULT
        )
        assertFailsWith<TransactionException> {
            val tx = model.beginTransaction()
            tx.applyChange(badOpening)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        }

        // Habitación de un nivel con paredes de otro.
        val badRoom = secondRoom.copy(
            id = GeometryId.generate(),
            wallIds = firstRect.wallIds
        )
        assertFailsWith<TransactionException> {
            val tx = model.beginTransaction()
            tx.applyChange(badRoom)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        }

        // Cota de un nivel con ancla en otro nivel.
        val badDimension = DimensionElement(
            id = GeometryId.generate(),
            anchorA = VertexRef(secondWall.startVertexId),
            anchorB = VertexRef(secondWall.endVertexId),
            orientation = DimensionOrientation.HORIZONTAL,
            offsetMm = 0.0,
            tier = 1,
            levelId = LevelId.DEFAULT
        )
        assertFailsWith<TransactionException> {
            val tx = model.beginTransaction()
            tx.applyChange(badDimension)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        }

        // Referencia a nivel inexistente.
        val badLevelElement = PointElement(
            id = GeometryId.generate(),
            position = Point2D(1.0, 1.0),
            levelId = LevelId("no-existe")
        )
        assertFailsWith<TransactionException> {
            val tx = model.beginTransaction()
            tx.applyChange(badLevelElement)
            tx.validateAll(emptyList(), emptyList())
        }

        // El modelo no cambió tras los rechazos atómicos.
        assertEquals(snapshot, model.snapshot())
        assertEquals(model.snapshotLevels(), model.snapshotLevels())
        assertTrue(model.currentRevision() >= rev)
    }

    @Test
    fun moverVerticeYEliminarParedAislanElNivel() {
        val model = GeometryModel()
        val second = createSecondLevel(model)
        val firstRect = createRectangleOn(model, LevelId.DEFAULT, roomName = "Baja")
        val secondRect = createRectangleOn(model, second, roomName = "Alta")
        val firstRoomBefore = model.get(firstRect.roomId!!) as RoomElement
        val secondVertex = model.snapshot().values.filterIsInstance<VertexElement>()
            .first { it.levelId == second }

        FloorPlan.moveVertex(
            model,
            secondVertex.id,
            Point2D(2500.0, 2500.0)
        )
        val firstRoomAfter = model.get(firstRect.roomId!!) as RoomElement
        val secondRoomAfter = model.get(secondRect.roomId!!) as RoomElement
        assertEquals(firstRoomBefore.outline, firstRoomAfter.outline)
        assertTrue(secondRoomAfter.outline.any { it == Point2D(2500.0, 2500.0) })

        // Eliminar una pared con hueco en el segundo nivel solo afecta a ese nivel.
        val extraWallId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(5000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(6000.0, 0.0)),
            120.0,
            levelId = second
        )
        val extraOpeningId = FloorPlan.addOpening(
            model,
            extraWallId,
            OpeningType.DOOR,
            100.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val defaultWallIdsBefore = model.snapshot().values.filterIsInstance<WallElement>()
            .filter { it.levelId == LevelId.DEFAULT }.map { it.id }.toSet()
        FloorPlan.deleteWall(model, extraWallId)
        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        assertEquals(defaultWallIdsBefore, walls.filter { it.levelId == LevelId.DEFAULT }.map { it.id }.toSet())
        assertEquals(null, model.getOrNull(extraOpeningId))
        assertTrue(walls.filter { it.levelId == second }.isNotEmpty())
        FloorPlan.validatePlan(model.snapshot(), model.snapshotLevels())
    }

    @Test
    fun crearHabitacionDesdePuntoRespetaNivelActivo() {
        val model = GeometryModel()
        val second = createSecondLevel(model)
        // Planta baja: rectángulo con habitación. Planta alta: mismo contorno
        // sin habitación, por lo que la detección no debe mezclar niveles.
        createRectangleOn(model, LevelId.DEFAULT, roomName = "Baja")
        val secondRect = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 2000.0),
            thicknessMm = 200.0,
            createRoom = false,
            levelId = second
        )
        val point = Point2D(1000.0, 1000.0)
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(model, point, LevelId.DEFAULT)
        }
        val previewSecond = FloorPlan.previewRoomAt(model, point, second)
        assertEquals(secondRect.wallIds.toSet(), previewSecond.wallIds.toSet())
        val roomId = FloorPlan.createRoomFromPoint(
            model,
            point,
            name = "Alta",
            levelId = second
        )
        assertEquals(second, model.get(roomId).levelId)
        assertNotNull(model.get(roomId) as? RoomElement)
        assertNotEquals(LevelId.DEFAULT, model.get(roomId).levelId)
        // La habitación de la planta alta no altera la de la planta baja.
        assertEquals(1, model.snapshot().values.count { it is RoomElement && it.levelId == LevelId.DEFAULT })
        assertEquals(1, model.snapshot().values.count { it is RoomElement && it.levelId == second })
    }

    @Test
    fun nivelInexistenteEnCreacionSeRechaza() {
        val model = GeometryModel()
        val missing = LevelId("no-existe")
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createWallAt(
                model,
                Point2D(0.0, 0.0),
                Point2D(1000.0, 0.0),
                200.0,
                levelId = missing
            )
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createCircle(model, Point2D(0.0, 0.0), 100.0, levelId = missing)
        }
        assertFailsWith<InvalidGeometryException> {
            DimensionPlan.create(
                model,
                VertexRef(GeometryId("a")),
                VertexRef(GeometryId("b")),
                DimensionOrientation.HORIZONTAL,
                levelId = missing
            )
        }
    }
}
