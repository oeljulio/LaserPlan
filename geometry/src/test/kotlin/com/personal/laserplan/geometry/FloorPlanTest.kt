package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FloorPlanTest {

    // Test 1: createWallAt crea 2 vértices y 1 pared con eje y longitud correctos
    @Test
    fun createWallAtCreaVerticeYParedConEjeCorrecto() {
        val model = GeometryModel()

        val wallId = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.0, 0.0),
            end = Point2D(1000.0, 0.0),
            thicknessMm = 200.0
        )

        // Verificar que se creó una pared
        val wall = model.get(wallId) as WallElement
        assertEquals(wallId, wall.id)
        assertEquals(1000.0, wall.axis.length, 1e-9)
        assertEquals(Point2D(0.0, 0.0), wall.axis.start)
        assertEquals(Point2D(1000.0, 0.0), wall.axis.end)
        assertEquals(200.0, wall.thicknessMm, 1e-9)

        // Verificar que se crearon 2 vértices
        val vertices = model.snapshot().values.filterIsInstance<VertexElement>()
        assertEquals(2, vertices.size)

        // Verificar que el bounds incluye el espesor
        val bounds = wall.bounds()
        assertEquals(1000.0, bounds.width(), 1e-9)
        assertEquals(200.0, bounds.height(), 1e-9)
    }

    // Test 2: Dos paredes que comparten extremo reutilizan el MISMO vértice
    @Test
    fun createWallAtReutilizaVerticeCompartido() {
        val model = GeometryModel()

        // Primera pared: (0,0) -> (1000, 0)
        val wall1Id = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.0, 0.0),
            end = Point2D(1000.0, 0.0),
            thicknessMm = 200.0
        )

        // Segunda pared: (1000, 0) -> (2000, 0)
        val wall2Id = FloorPlan.createWallAt(
            model = model,
            start = Point2D(1000.0, 0.0),
            end = Point2D(2000.0, 0.0),
            thicknessMm = 200.0
        )

        val wall1 = model.get(wall1Id) as WallElement
        val wall2 = model.get(wall2Id) as WallElement

        // El vértice final de la pared 1 debe ser el mismo que el inicial de la pared 2
        assertEquals(wall1.endVertexId, wall2.startVertexId)

        // Verificar que hay solo 3 vértices (no 4)
        val vertexCount = model.snapshot().values.filterIsInstance<VertexElement>().size
        assertEquals(3, vertexCount)
    }

    // Test 3: Punto a distancia <= tolerancia reutiliza vértice; fuera de tolerancia crea otro
    @Test
    fun createWallAtSnappingTolerancia() {
        val model = GeometryModel()

        // Pared de referencia (0,0) -> (1000,0)
        val wall1Id = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.0, 0.0),
            end = Point2D(1000.0, 0.0),
            thicknessMm = 200.0,
            snapToleranceMm = 1.0
        )
        val wall1 = model.get(wall1Id) as WallElement

        // Nuevo inicio a 0.5 mm: debe reutilizar el vértice (0,0),
        // con un extremo final nuevo sin solapar la pared existente.
        val wall2Id = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.5, 0.0),
            end = Point2D(0.0, 2000.0),
            thicknessMm = 200.0,
            snapToleranceMm = 1.0
        )
        val wall2 = model.get(wall2Id) as WallElement

        assertEquals(wall1.startVertexId, wall2.startVertexId)
        val vertexCountDentro = model.snapshot().values.count { it is VertexElement }
        assertEquals(3, vertexCountDentro) // (0,0), (1000,0) y (0,2000)

        // Inicio a 5 mm: fuera de tolerancia, debe crear un vértice nuevo.
        FloorPlan.createWallAt(
            model = model,
            start = Point2D(5.0, 1000.0),
            end = Point2D(2000.0, 1000.0),
            thicknessMm = 200.0,
            snapToleranceMm = 1.0
        )

        val vertexCountFuera = model.snapshot().values.count { it is VertexElement }
        assertEquals(5, vertexCountFuera) // se añaden (5,1000) y (2000,1000)
    }

    // Test 4: Espesor <= 0 y longitud 0 rechazados con InvalidGeometryException
    @Test
    fun createWallAtRechazaEspesorYCero() {
        val model = GeometryModel()

        // Espesor <= 0
        val exception1 = assertFailsWith<InvalidGeometryException> {
            FloorPlan.createWallAt(
                model = model,
                start = Point2D(0.0, 0.0),
                end = Point2D(1000.0, 0.0),
                thicknessMm = 0.0
            )
        }
        assertTrue(exception1.message?.contains("espesor") == true || exception1.message?.contains("Espesor") == true)

        // Longitud 0 (mismo punto)
        val model2 = GeometryModel()
        val exception2 = assertFailsWith<InvalidGeometryException> {
            FloorPlan.createWallAt(
                model = model2,
                start = Point2D(0.0, 0.0),
                end = Point2D(0.0, 0.0),
                thicknessMm = 200.0
            )
        }
        assertTrue(exception2.message?.contains("longitud") == true || exception2.message?.contains("longitud") == true)
    }

    // Test 5: corners de pared horizontal (0,0)→(1000,0), espesor 200: LEFT = y=100, RIGHT = y=-100
    @Test
    fun cornersParedHorizontal() {
        // Pared de (0,0) -> (1000, 0), espesor 200
        // Normal izquierda = (-0, 1) = (0, 1)
        // LEFT: +normal * 100 = (0, 100)
        // RIGHT: -normal * 100 = (0, -100)
        
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.0, 0.0),
            end = Point2D(1000.0, 0.0),
            thicknessMm = 200.0
        )
        
        val wall = model.get(wallId) as WallElement
        val corners = PlanGeometry.corners(wall)
        
        // Orden: [startLEFT, endLEFT, endRIGHT, startRIGHT]
        assertEquals(Point2D(0.0, 100.0), corners[0]) // startLEFT
        assertEquals(Point2D(1000.0, 100.0), corners[1]) // endLEFT
        assertEquals(Point2D(1000.0, -100.0), corners[2]) // endRIGHT
        assertEquals(Point2D(0.0, -100.0), corners[3]) // startRIGHT
    }

    // Test 6: moveVertex mueve el vértice y actualiza el eje de todas las paredes incidentes
    @Test
    fun moveVertexActualizaEjesIncidentes() {
        val model = GeometryModel()

        // Vértice de prueba
        val vertexId = GeometryId("vertex-1")
        model.add(VertexElement(vertexId, Point2D(500.0, 1000.0)))

        // Pared 1 que incide en este vértice (como fin)
        val wall1Id = GeometryId("wall-1")
        val startVertexId1 = GeometryId("start-1")
        model.add(VertexElement(startVertexId1, Point2D(0.0, 0.0)))
        model.add(WallElement(
            id = wall1Id,
            startVertexId = startVertexId1,
            endVertexId = vertexId,
            thicknessMm = 200.0,
            axis = Segment(Point2D(0.0, 0.0), Point2D(500.0, 1000.0))
        ))

        // Pared 2 que incide en este vértice (como inicio)
        val wall2Id = GeometryId("wall-2")
        val endVertexId2 = GeometryId("end-2")
        model.add(VertexElement(endVertexId2, Point2D(1000.0, 0.0)))
        model.add(WallElement(
            id = wall2Id,
            startVertexId = vertexId,
            endVertexId = endVertexId2,
            thicknessMm = 150.0,
            axis = Segment(Point2D(500.0, 1000.0), Point2D(1000.0, 0.0))
        ))

        // Mover el vértice a (600, 800)
        FloorPlan.moveVertex(model, vertexId, Point2D(600.0, 800.0))

        // Verificar posición del vértice
        val movedVertex = model.get(vertexId) as VertexElement
        assertEquals(Point2D(600.0, 800.0), movedVertex.position)

        // Verificar que los ejes se actualizaron
        val wall1 = model.get(wall1Id) as WallElement
        assertEquals(Point2D(0.0, 0.0), wall1.axis.start)
        assertEquals(Point2D(600.0, 800.0), wall1.axis.end)
        assertEquals(wall1Id.value, wall1.id.value) // El ID se mantuvo

        val wall2 = model.get(wall2Id) as WallElement
        assertEquals(Point2D(600.0, 800.0), wall2.axis.start)
        assertEquals(Point2D(1000.0, 0.0), wall2.axis.end)
        assertEquals(150.0, wall2.thicknessMm) // El espesor se mantuvo
    }

    // Test 7: moveVertex que acorta una pared e invalida una apertura se rechaza
    @Test
    fun moveVertexRechazaAperturaInvalida() {
        val model = GeometryModel()

        // Crear pared
        val wallId = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.0, 0.0),
            end = Point2D(2000.0, 0.0),
            thicknessMm = 200.0
        )

        // Añadir hueco en el medio
        val openingId = FloorPlan.addOpening(
            model = model,
            wallId = wallId,
            type = OpeningType.DOOR,
            offsetFromStartMm = 500.0,
            widthMm = 1000.0, // Ocupa hasta 1500
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT
        )

        // Guardar estado original
        val wallBefore = model.get(wallId) as WallElement
        val axisBeforeStart = wallBefore.axis.start
        val axisBeforeEnd = wallBefore.axis.end
        val placementBefore = (model.get(openingId) as WallOpeningElement).placement

        // Intentar mover vértice final hacia adentro, acortando la pared demasiado
        val endVertexId = wallBefore.endVertexId
        val exception = assertFailsWith<InvalidGeometryException> {
            FloorPlan.moveVertex(model, endVertexId, Point2D(1000.0, 0.0)) // Acorta a 1000
        }

        assertTrue(exception.message?.contains("hueco") == true)

        // Verificar que el modelo quedó intacto
        val wallAfter = model.get(wallId) as WallElement
        assertEquals(axisBeforeStart, wallAfter.axis.start)
        assertEquals(axisBeforeEnd, wallAfter.axis.end)

        val openingAfter = model.get(openingId) as WallOpeningElement
        assertEquals(placementBefore.start, openingAfter.placement.start)
        assertEquals(placementBefore.end, openingAfter.placement.end)
    }

    // Test 8: addOpening válido genera placement y openingCenter correctos
    @Test
    fun addOpeningGeneraPlacementCorrecto() {
        val model = GeometryModel()

        val wallId = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.0, 0.0),
            end = Point2D(2000.0, 0.0),
            thicknessMm = 200.0
        )

        val openingId = FloorPlan.addOpening(
            model = model,
            wallId = wallId,
            type = OpeningType.WINDOW,
            offsetFromStartMm = 500.0,
            widthMm = 400.0,
            heightMm = 1500.0,
            referenceFace = WallFace.LEFT,
            frameDepthMm = 1.0
        )

        val wall = model.get(wallId) as WallElement
        val opening = model.get(openingId) as WallOpeningElement

        // Verificar placement
        assertEquals(Point2D(500.0, 0.0), opening.placement.start)
        assertEquals(Point2D(900.0, 0.0), opening.placement.end)

        // Verificar openingCenter
        val center = PlanGeometry.openingCenter(wall, opening)
        assertEquals(Point2D(700.0, 0.0), center)

        // Verificar heightMm
        assertEquals(1500.0, opening.heightMm)
    }

    // Test 9: addOpening con offset negativo o que excede la pared se rechaza
    @Test
    fun addOpeningRechazaOffsetInvalido() {
        val model = GeometryModel()

        val wallId = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.0, 0.0),
            end = Point2D(1000.0, 0.0),
            thicknessMm = 200.0
        )

        // Offset negativo
        val exception1 = assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model = model,
                wallId = wallId,
                type = OpeningType.DOOR,
                offsetFromStartMm = -100.0,
                widthMm = 200.0,
                heightMm = 2000.0,
                referenceFace = WallFace.LEFT
            )
        }
        assertTrue(exception1.message?.contains("offset") == true)

        // Offset que excede la pared
        val exception2 = assertFailsWith<InvalidGeometryException> {
            FloorPlan.addOpening(
                model = model,
                wallId = wallId,
                type = OpeningType.DOOR,
                offsetFromStartMm = 900.0,
                widthMm = 500.0, // Excede longitud 1000
                heightMm = 2000.0,
                referenceFace = WallFace.LEFT
            )
        }
        assertTrue(exception2.message?.contains("límite") == true || exception2.message?.contains("excede") == true)
    }

    // Test 10: createRoom con 4 paredes rectangulares 4000x3000 produce área 12_000_000 mm²
    @Test
    fun createRoomAreaRectangular() {
        val model = GeometryModel()

        // Crear rectángulo 4000 x 3000 mm (sentido horario)
        // Pared 1: (0,0) -> (4000, 0)
        val wall1Id = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(4000.0, 0.0), 200.0)
        // Pared 2: (4000, 0) -> (4000, 3000)
        val wall2Id = FloorPlan.createWallAt(model, Point2D(4000.0, 0.0), Point2D(4000.0, 3000.0), 200.0)
        // Pared 3: (4000, 3000) -> (0, 3000)
        val wall3Id = FloorPlan.createWallAt(model, Point2D(4000.0, 3000.0), Point2D(0.0, 3000.0), 200.0)
        // Pared 4: (0, 3000) -> (0, 0)
        val wall4Id = FloorPlan.createWallAt(model, Point2D(0.0, 3000.0), Point2D(0.0, 0.0), 200.0)

        // Crear habitación
        val roomId = FloorPlan.createRoom(
            model = model,
            wallIds = listOf(wall1Id, wall2Id, wall3Id, wall4Id),
            name = "Sala"
        )

        val room = model.get(roomId) as RoomElement
        assertEquals(12_000_000.0, room.areaMm2(), 1.0)
        assertEquals(12.0, room.areaM2(), 0.001)

        // Verificar bounds
        val bounds = room.bounds()
        assertEquals(0.0, bounds.min.x, 1e-9)
        assertEquals(0.0, bounds.min.y, 1e-9)
        assertEquals(4000.0, bounds.max.x, 1e-9)
        assertEquals(3000.0, bounds.max.y, 1e-9)
    }

    // Test 11: createRoom con ciclo no cerrado se rechaza
    @Test
    fun createRoomRechazaCicloNoCerrado() {
        val model = GeometryModel()

        // Crear 3 paredes que NO forman ciclo cerrado
        val wall1Id = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val wall2Id = FloorPlan.createWallAt(model, Point2D(1000.0, 0.0), Point2D(1000.0, 1000.0), 200.0)
        // Pared 3 que no conecta con el ciclo ni cruza paredes existentes
        val wall3Id = FloorPlan.createWallAt(model, Point2D(0.0, 500.0), Point2D(500.0, 500.0), 200.0)

        val exception = assertFailsWith<TransactionException> {
            FloorPlan.createRoom(
                model = model,
                wallIds = listOf(wall1Id, wall2Id, wall3Id),
                name = "Habitación inválida"
            )
        }

        assertTrue(exception.message?.contains("ciclo") == true || exception.message?.contains("cerrado") == true)
    }

    // Test 12: createRoom con orden no adyacente se rechaza
    @Test
    fun createRoomRechazaOrdenNoAdyacente() {
        val model = GeometryModel()

        // Crear paredes de un cuadrado
        val wall1Id = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val wall2Id = FloorPlan.createWallAt(model, Point2D(1000.0, 0.0), Point2D(1000.0, 1000.0), 200.0)
        val wall3Id = FloorPlan.createWallAt(model, Point2D(1000.0, 1000.0), Point2D(0.0, 1000.0), 200.0)
        val wall4Id = FloorPlan.createWallAt(model, Point2D(0.0, 1000.0), Point2D(0.0, 0.0), 200.0)

        // Intentar crear habitación con paredes en orden no adyacente [w1, w3, w2, w4]
        val exception = assertFailsWith<TransactionException> {
            FloorPlan.createRoom(
                model = model,
                wallIds = listOf(wall1Id, wall3Id, wall2Id, wall4Id), // w3 no conecta con w1
                name = "Habitación con orden inválido"
            )
        }

        assertTrue(exception.message?.contains("ciclo") == true || exception.message?.contains("cerrado") == true)
    }

    // Test 13: validatePlan detecta pared con eje desincronizado
    @Test
    fun validatePlanDetectaParedDesincronizada() {
        val model = GeometryModel()

        // Crear vértice y pared válidos
        val vertexId1 = GeometryId("v1")
        val vertexId2 = GeometryId("v2")
        model.add(VertexElement(vertexId1, Point2D(0.0, 0.0)))
        model.add(VertexElement(vertexId2, Point2D(1000.0, 0.0)))

        val wallId = GeometryId("wall-disinco")
        model.add(WallElement(
            id = wallId,
            startVertexId = vertexId1,
            endVertexId = vertexId2,
            thicknessMm = 200.0,
            axis = Segment(Point2D(0.0, 0.0), Point2D(500.0, 0.0)) // Eje incorrecto (debe ser 1000)
        ))

        val elements = model.snapshot()
        val exception = assertFailsWith<TransactionException> {
            FloorPlan.validatePlan(elements)
        }

        assertTrue(exception.message?.contains(wallId.value) == true)
    }

    // Test 14: Dos habitaciones que comparten una pared
    @Test
    fun dosHabitacionesCompartenPared() {
        // Construir plano con 6 vértices y 7 paredes:
        // - Paredes exteriores formando rectángulo 4000x3000
        // - Pared interior (tabique) dividiendo por la mitad
        
        val model = GeometryModel()

        // Paredes exteriores (sentido horario)
        val edge1 = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val edge2 = FloorPlan.createWallAt(model, Point2D(2000.0, 0.0), Point2D(4000.0, 0.0), 200.0)
        val edge3 = FloorPlan.createWallAt(model, Point2D(4000.0, 0.0), Point2D(4000.0, 3000.0), 200.0)
        val edge4 = FloorPlan.createWallAt(model, Point2D(4000.0, 3000.0), Point2D(2000.0, 3000.0), 200.0)
        val edge5 = FloorPlan.createWallAt(model, Point2D(2000.0, 3000.0), Point2D(0.0, 3000.0), 200.0)
        val edge6 = FloorPlan.createWallAt(model, Point2D(0.0, 3000.0), Point2D(0.0, 0.0), 200.0)

        // Tabique central (sentido de abajo a arriba)
        val partition = FloorPlan.createWallAt(model, Point2D(2000.0, 0.0), Point2D(2000.0, 3000.0), 200.0)

        // Habitación izquierda: [edge1, partition, edge5, edge6]
        //Nota: La habitación derecha usa el tabique en sentido invertido
        val leftRoomId = FloorPlan.createRoom(
            model = model,
            wallIds = listOf(edge1, partition, edge5, edge6),
            name = "Habitación Izquierda"
        )

        // Habitación derecha: [edge2, edge3, edge4, partition (invertido)]
        // El tabique se usa en sentido opuesto: fin de partition = inicio de edge2
        val rightWall4 = model.get(partition) as WallElement
        // Para la habitación derecha, el tabique se recorre de (2000,3000) a (2000,0)
        // que es el sentido opuesto. Pero como la pared ya existe, tenemos que usar
        // la misma pared pero el recorrido será: edge4.end == partition.end
        // por lo que la habitación derecha usa el tabique en sentido invertido
        
        val rightRoomId = FloorPlan.createRoom(
            model = model,
            wallIds = listOf(edge2, edge3, edge4, partition), // partition se usa en sentido opuesto
            name = "Habitación Derecha"
        )

        // Verificar
        val leftRoom = model.get(leftRoomId) as RoomElement
        val rightRoom = model.get(rightRoomId) as RoomElement

        // Area h1 = 2000 * 3000 = 6,000,000
        assertEquals(6_000_000.0, leftRoom.areaMm2(), 1.0)
        // Area h2 = 2000 * 3000 = 6,000,000
        assertEquals(6_000_000.0, rightRoom.areaMm2(), 1.0)

        // Verificar que ambas habitaciones contienen el id del tabique
        assertTrue(leftRoom.wallIds.contains(partition))
        assertTrue(rightRoom.wallIds.contains(partition))

        // Verificar no hay elementos duplicados
        // 6 vértices + 7 paredes + 2 habitaciones = 15 elementos
        assertEquals(15, model.elementCount())
    }

    // Test 15: mover un vértice compartido actualiza contornos de ambas habitaciones
    @Test
    fun moveVertexActualizaContornosDeHabitacionesCompartidas() {
        val model = GeometryModel()

        val wBottomLeft = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(200.0, 0.0), 100.0)
        val wBottomRight = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(400.0, 0.0), 100.0)
        val wRight = FloorPlan.createWallAt(model, Point2D(400.0, 0.0), Point2D(400.0, 200.0), 100.0)
        val wTopRight = FloorPlan.createWallAt(model, Point2D(400.0, 200.0), Point2D(200.0, 200.0), 100.0)
        val wTopLeft = FloorPlan.createWallAt(model, Point2D(200.0, 200.0), Point2D(0.0, 200.0), 100.0)
        val wLeft = FloorPlan.createWallAt(model, Point2D(0.0, 200.0), Point2D(0.0, 0.0), 100.0)
        val sharedWall = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(200.0, 200.0), 100.0)

        val leftRoomId = FloorPlan.createRoom(
            model,
            listOf(wBottomLeft, sharedWall, wTopLeft, wLeft),
            "Izquierda"
        )
        val rightRoomId = FloorPlan.createRoom(
            model,
            listOf(wBottomRight, wRight, wTopRight, sharedWall),
            "Derecha"
        )
        val leftBefore = model.get(leftRoomId) as RoomElement
        val rightBefore = model.get(rightRoomId) as RoomElement

        val sharedVertex = model.snapshot().values
            .filterIsInstance<VertexElement>()
            .first { it.position == Point2D(200.0, 0.0) }

        FloorPlan.moveVertex(model, sharedVertex.id, Point2D(200.0, 50.0))

        val leftAfter = model.get(leftRoomId) as RoomElement
        val rightAfter = model.get(rightRoomId) as RoomElement
        assertTrue(leftAfter.outline.contains(Point2D(200.0, 50.0)))
        assertTrue(rightAfter.outline.contains(Point2D(200.0, 50.0)))
        assertTrue(!leftAfter.outline.contains(Point2D(200.0, 0.0)))
        assertTrue(!rightAfter.outline.contains(Point2D(200.0, 0.0)))
        assertEquals(leftBefore.wallIds, leftAfter.wallIds)
        assertEquals(rightBefore.wallIds, rightAfter.wallIds)
        assertEquals(leftBefore.id, leftAfter.id)
        assertEquals(rightBefore.id, rightAfter.id)
        assertTrue(leftAfter.areaMm2() > 0.0)
        assertTrue(rightAfter.areaMm2() > 0.0)

        val sharedWallAfter = model.get(sharedWall) as WallElement
        assertEquals(Point2D(200.0, 50.0), sharedWallAfter.axis.start)
    }

    // Test 16: mover el vértice superior compartido conserva orientación de contornos
    @Test
    fun moveVertexVerticeSuperiorCompartidoConservaOrientacionDeContornos() {
        val model = GeometryModel()

        val wBottomLeft = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(200.0, 0.0), 100.0)
        val wBottomRight = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(400.0, 0.0), 100.0)
        val wRight = FloorPlan.createWallAt(model, Point2D(400.0, 0.0), Point2D(400.0, 200.0), 100.0)
        val wTopRight = FloorPlan.createWallAt(model, Point2D(400.0, 200.0), Point2D(200.0, 200.0), 100.0)
        val wTopLeft = FloorPlan.createWallAt(model, Point2D(200.0, 200.0), Point2D(0.0, 200.0), 100.0)
        val wLeft = FloorPlan.createWallAt(model, Point2D(0.0, 200.0), Point2D(0.0, 0.0), 100.0)
        val sharedWall = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(200.0, 200.0), 100.0)

        val leftRoomId = FloorPlan.createRoom(
            model,
            listOf(wBottomLeft, sharedWall, wTopLeft, wLeft),
            "Izquierda"
        )
        val rightRoomId = FloorPlan.createRoom(
            model,
            listOf(wBottomRight, wRight, wTopRight, sharedWall),
            "Derecha"
        )

        fun signedArea(outline: List<Point2D>): Double {
            var sum = 0.0
            for (i in outline.indices) {
                val a = outline[i]
                val b = outline[(i + 1) % outline.size]
                sum += a.x * b.y - b.x * a.y
            }
            return sum / 2.0
        }

        val leftBefore = model.get(leftRoomId) as RoomElement
        val rightBefore = model.get(rightRoomId) as RoomElement
        val leftSignBefore = signedArea(leftBefore.outline) > 0.0
        val rightSignBefore = signedArea(rightBefore.outline) > 0.0

        val topSharedVertex = model.snapshot().values
            .filterIsInstance<VertexElement>()
            .first { it.position == Point2D(200.0, 200.0) }

        FloorPlan.moveVertex(model, topSharedVertex.id, Point2D(200.0, 150.0))

        val leftAfter = model.get(leftRoomId) as RoomElement
        val rightAfter = model.get(rightRoomId) as RoomElement
        assertEquals(leftSignBefore, signedArea(leftAfter.outline) > 0.0)
        assertEquals(rightSignBefore, signedArea(rightAfter.outline) > 0.0)
        assertTrue(leftAfter.outline.contains(Point2D(200.0, 150.0)))
        assertTrue(rightAfter.outline.contains(Point2D(200.0, 150.0)))
        assertTrue(!leftAfter.outline.contains(Point2D(200.0, 200.0)))
        assertTrue(!rightAfter.outline.contains(Point2D(200.0, 200.0)))
    }

    // Test 17: bounds de pared incluye el espesor
    @Test
    fun wallBoundsIncluyeEspesor() {
        val model = GeometryModel()

        // Pared horizontal de 1000 mm de largo y 200 mm de espesor
        val wallId = FloorPlan.createWallAt(
            model = model,
            start = Point2D(0.0, 0.0),
            end = Point2D(1000.0, 0.0),
            thicknessMm = 200.0
        )

        val wall = model.get(wallId) as WallElement
        val bounds = wall.bounds()

        // Width = 1000, Height = 200 (espesor)
        assertEquals(1000.0, bounds.width(), 1e-9)
        assertEquals(200.0, bounds.height(), 1e-9)
    }
}