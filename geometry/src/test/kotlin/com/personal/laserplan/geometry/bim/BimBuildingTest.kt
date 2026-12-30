package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BimBuildingTest {
    private val square = listOf(
        BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 6000.0), BimPoint2(0.0, 6000.0)
    )
    private val level = BimLevelId("planta-0")
    private val middle = BimPoint2(2000.0, 3000.0)

    private fun roof(form: BimRoofForm) = BimRoof(
        BimBuildingId("c"), "Cubierta 1", level, middle, form, 50.0, 90.0, 0.0, 2600.0, 300.0
    )

    @Test
    fun roofFacesRiseFromTheWalls() {
        val gable = BimBuildingGeometry.faces(roof(BimRoofForm.GABLE), square)
        assertEquals(2, gable.size)
        // Cumbrera a lo largo de Y: media luz de 2000 al 50 %.
        assertEquals(1000.0, gable.flatMap { f -> f.ring.map(f.heightAt) }.maxOf { it }, 1e-6)
        assertEquals(0.0, gable.flatMap { f -> f.ring.map(f.heightAt) }.minOf { it }, 1e-6)

        val hip = BimBuildingGeometry.faces(roof(BimRoofForm.HIP), square)
        assertEquals(4, hip.size)
        assertEquals(24_000_000.0, hip.sumOf { abs(BimRoomGeometry.signedArea(it.ring)) }, 1.0)
        assertEquals(1000.0, hip.flatMap { f -> f.ring.map(f.heightAt) }.maxOf { it }, 1e-6)
    }

    @Test
    fun aStairClimbsItsRiseAndAHoleCutsTheSlab() {
        for (shape in BimStairShape.values()) {
            val stair = BimStair(BimBuildingId("e"), "Escalera 1", level, middle, shape, 0.0, 900.0, 2900.0, 16, 280.0)
            val steps = BimBuildingGeometry.steps(stair)
            assertEquals(2900.0 - stair.riserMm, steps.maxOf { it.topMm }, 1e-6)
            assertTrue(steps.all { BimRoomGeometry.signedArea(it.ring) > 0.0 })
        }
        val pieces = BimRoomGeometry.minus(square, listOf(BimBuildingGeometry.rectangle(middle, 1000.0, 1000.0, 0.0)))
        val area = BimRoomGeometry.triangles(pieces.single().first(), pieces.single().drop(1))
            .sumOf { BimRoomGeometry.signedArea(it) }
        assertEquals(23_000_000.0, area, 1.0)
    }

    @Test
    fun theStairOpeningKeepsTheHeadroomAndCanBeSetByHand() {
        val stair = BimStair(
            BimBuildingId("e"), "Escalera 1", level, BimPoint2(0.0, 0.0), BimStairShape.STRAIGHT, 0.0, 900.0,
            2900.0, 16, 280.0
        )
        // Bajo un forjado a 2600 con 2200 libres, los dos primeros peldaños no necesitan hueco.
        assertEquals(13, BimBuildingGeometry.stairOpening(stair, 2600.0).size)
        val size = BimBuildingGeometry.openingSize(stair, 2600.0)!!
        assertEquals(13 * 280.0, size.first, 1e-6)
        assertEquals(900.0, size.second, 1e-6)
        val manual = stair.copy(holeLengthMm = 3000.0, holeWidthMm = 1000.0)
        val ring = BimBuildingGeometry.stairOpening(manual, 2600.0).single()
        // Conserva el desembarco, en x = 15 huellas.
        assertEquals(15 * 280.0, ring.maxOf { it.xMm }, 1e-6)
        assertEquals(15 * 280.0 - 3000.0, ring.minOf { it.xMm }, 1e-6)

        val document = BimCommandProcessor.execute(BimDocument.empty(), BimCommand.PutElement(
            manual.copy(levelId = BimDocument.empty().levels().single().id)
        )).document
        val encoded = BimNativeCodec.encode(document)
        assertEquals(17, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(document.elements().single(), BimNativeCodec.decode(encoded).elements().single())
    }

    @Test
    fun whatIsTiedToALevelFollowsItWhenItMoves() {
        val empty = BimDocument.empty()
        val ground = empty.levels().single().id
        val upper = BimLevel(BimLevelId("level-1"), "Planta 1", 3000.0)
        val column = BimColumn(
            BimBuildingId("p"), "Pilar 1", ground, middle, false, 300.0, 300.0, 0.0, 2600.0,
            BimMaterialId("hormigon-armado")
        )
        var document = BimCommandProcessor.execute(empty, BimCommand.Batch(listOf(
            BimCommand.PutLevel(upper), BimCommand.PutMaterial(BimSlabCatalog.material(column.materialId)!!),
            BimCommand.PutNode(BimNode(BimNodeId("a"), ground, BimPoint2(0.0, 0.0))),
            BimCommand.PutNode(BimNode(BimNodeId("b"), ground, BimPoint2(4000.0, 0.0))),
            BimCommand.PutWall(BimWall(BimWallId("m"), BimNodeId("a"), BimNodeId("b"), ground, 0.0, 200.0, 2600.0)),
            BimCommand.PutElement(column)
        ))).document
        document = BimCommandProcessor.execute(document, BimCommand.Batch(listOf(
            BimCommand.PutWall(BimLevelCommands.linked(document, document.walls().single(), BimTopLink(upper.id))),
            BimCommand.PutElement(BimLevelCommands.linked(document, column, BimTopLink(upper.id, -200.0)))
        ))).document
        assertEquals(3000.0, document.walls().single().heightMm, 1e-6)

        val moved = BimCommandProcessor.execute(
            document, BimLevelCommands.update(document, upper.id, "Planta 1", 3500.0)
        ).document
        assertEquals(3500.0, moved.walls().single().heightMm, 1e-6)
        assertEquals(3300.0, (moved.elements().single() as BimColumn).heightMm, 1e-6)
        val encoded = BimNativeCodec.encode(moved)
        assertEquals(18, BimNativeCodec.schemaVersionOf(encoded))
        val read = BimNativeCodec.decode(encoded)
        assertEquals(moved.walls().single(), read.walls().single())
        assertEquals(moved.elements().single(), read.elements().single())

        val without = BimCommandProcessor.execute(moved, BimLevelCommands.delete(moved, upper.id)).document
        assertEquals(3500.0, without.walls().single().heightMm, 1e-6)
        assertTrue(without.walls().single().fixedHeight)
    }

    @Test
    fun aStairBetweenLevelsRecountsItsStepsWhenTheLevelMoves() {
        val empty = BimDocument.empty()
        val upper = BimLevel(BimLevelId("level-1"), "Planta 1", 2900.0)
        var document = BimCommandProcessor.execute(empty, BimCommand.PutLevel(upper)).document
        val stair = BimBuildingCommands.stair(document, empty.levels().single().id, middle, BimBuildingDefaults())
        assertEquals(upper.id, stair.topLink!!.levelId)
        assertEquals(16, stair.riserCount)
        document = BimCommandProcessor.execute(document, BimCommand.PutElement(stair)).document

        val moved = BimCommandProcessor.execute(
            document, BimLevelCommands.update(document, upper.id, "Planta 1", 3330.0)
        ).document
        val taller = moved.elements().single() as BimStair
        assertEquals(3330.0, taller.riseMm, 1e-6)
        assertEquals(18, taller.riserCount)
        assertEquals(280.0, taller.treadMm, 1e-6)
        val home = taller.copy(restrictedUse = true).adapted()
        assertEquals(17, home.riserCount)
        assertEquals(240.0, home.treadMm, 1e-6)

        val encoded = BimNativeCodec.encode(moved)
        assertEquals(19, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(taller, BimNativeCodec.decode(encoded).elements().single())
    }

    @Test
    fun settingOutAxesAreSavedEditedAndCaughtByTheSnap() {
        var document = BimDocument.empty()
        val spec = BimGridSpec(listOf(4000.0, 3500.0), listOf(5000.0), BimPoint2(100.0, 200.0), 30.0)
        document = BimCommandProcessor.execute(document, BimGridCommands.replace(document, spec)).document
        assertEquals(listOf("1", "2", "3", "A", "B"), BimGridCommands.lines(document).map { it.label }.sorted())
        assertEquals(6, BimGridCommands.crossings(BimGridCommands.lines(document)).size)
        val read = BimGridCommands.spec(document)!!
        assertEquals(spec.numbered, read.numbered)
        assertEquals(spec.lettered, read.lettered)
        assertEquals(100.0, read.origin.xMm, 1e-3)
        assertEquals(200.0, read.origin.yMm, 1e-3)
        assertEquals(30.0, read.angleDeg, 1e-6)

        val encoded = BimNativeCodec.encode(document)
        assertEquals(20, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(BimGridCommands.lines(document), BimGridCommands.lines(BimNativeCodec.decode(encoded)))

        // Borrar la planta que los guarda no los borra.
        val (below, add) = BimBuildingCommands.addLevelBelow(document)
        assertTrue(below.elevationMm < 0.0)
        document = BimCommandProcessor.execute(document, add).document
        val first = BimGridCommands.lines(document).first().levelId
        document = BimCommandProcessor.execute(document, BimLevelCommands.delete(document, first)).document
        assertEquals(5, BimGridCommands.lines(document).size)
    }

    @Test
    fun anOutlineGrowsABalconyAndIsSaved() {
        val square = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(8000.0, 0.0), BimPoint2(8000.0, 6000.0), BimPoint2(0.0, 6000.0)
        )
        val wider = BimOutlines.moveEdge(square, 0, 500.0)
        assertEquals(-500.0, wider.minOf { it.yMm }, 1e-6)
        assertEquals(4, wider.size)
        // Dos esquinas nuevas y sacar el tramo central hace un balcón.
        val split = BimOutlines.insert(
            BimOutlines.insert(square, 0, BimPoint2(2000.0, 0.0)), 1, BimPoint2(5000.0, 0.0)
        )
        val balcony = BimOutlines.moveEdge(split, 1, 1200.0)
        assertEquals(8, balcony.size)
        assertNull(BimOutlines.problem(balcony))
        assertTrue(BimPoint2(2000.0, -1200.0) in balcony && BimPoint2(5000.0, -1200.0) in balcony)
        assertTrue(BimOutlines.problem(BimOutlines.moveVertex(square, 0, BimPoint2(9000.0, 3000.0))) != null)

        var document = BimDocument.empty()
        val level = document.levels().single().id
        val slab = BimSlab(
            BimSlabId.generate(), "Forjado 1", level, BimPoint2(1000.0, 1000.0), 300.0, outline = balcony
        )
        document = BimCommandProcessor.execute(document, BimCommand.PutSlab(slab)).document
        val encoded = BimNativeCodec.encode(document)
        assertEquals(21, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(balcony, BimNativeCodec.decode(encoded).slabs().single().outline)
        assertTrue(BimStoreys.uncovered(document).isEmpty())
    }

    @Test
    fun aStairHoleIsEditedWithoutChangingTheStair() {
        var document = BimDocument.empty()
        val ground = document.levels().single().id
        val stair = BimStair(
            BimBuildingId.generate(), "Escalera", ground, BimPoint2(0.0, 0.0), BimStairShape.U,
            30.0, 1000.0, 3000.0, 17, 280.0
        )
        document = BimCommandProcessor.execute(document, BimCommand.PutElement(stair)).document
        val (upper, command) = BimBuildingCommands.addLevel(document, null)
        document = BimCommandProcessor.execute(document, command).document
        val automatic = BimBuildingGeometry.editableHoles(document, upper).single().second
        assertNull(BimOutlines.problem(automatic))
        assertTrue(automatic.size <= 12)
        assertEquals(0.0, BimBuildingGeometry.holeShortfall(
            document, stair.copy(holeOutline = automatic.map { BimOutlines.toLocal(stair.location, 30.0, it) })
        ), 10_000.0)

        val smaller = BimOutlines.moveEdge(automatic, 0, -300.0)
        val drawn = stair.copy(holeOutline = smaller.map { BimOutlines.toLocal(stair.location, 30.0, it) })
        assertTrue(BimBuildingGeometry.holeShortfall(document, drawn) > 10_000.0)
        assertEquals(BimBuildingGeometry.steps(stair), BimBuildingGeometry.steps(drawn))
        document = BimCommandProcessor.execute(document, BimCommand.PutElement(drawn)).document
        val saved = BimNativeCodec.decode(BimNativeCodec.encode(document))
        assertEquals(drawn, saved.element(stair.id))
        val cut = BimBuildingGeometry.slabCuts(saved, upper).single()
        cut.zip(smaller).forEach { (a, b) -> assertTrue(a.distanceTo(b) < 0.01) }
        // El hueco viaja con la escalera.
        val moved = BimBuildingGeometry.stairOpening(drawn.copy(location = BimPoint2(500.0, 0.0)), 2700.0).single()
        assertEquals(cut.first().xMm + 500.0, moved.first().xMm, 0.01)
    }

    @Test
    fun aStairHasASlopedSlabAndARoofKeepsItsHoles() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        val stair = BimStair(
            BimBuildingId.generate(), "Escalera", level, BimPoint2(0.0, 0.0), BimStairShape.STRAIGHT,
            0.0, 1000.0, 3000.0, 17, 280.0
        )
        val drop = 150.0 * kotlin.math.sqrt(1.0 + (stair.riserMm / 280.0).let { it * it })
        val solids = BimBuildingGeometry.solids(stair)
        // Bajo el último peldaño la losa es inclinada: un espesor bajo la línea de narices.
        val last = solids.last()
        val low = BimPoint2(15 * 280.0, 0.0)
        val high = BimPoint2(16 * 280.0, 0.0)
        assertEquals(15 * stair.riserMm - drop, last.bottomAt(low), 0.01)
        assertEquals(16 * stair.riserMm - drop, last.bottomAt(high), 0.01)
        assertTrue(solids.all { part -> part.ring.all { part.bottomAt(it) >= 0.0 } })

        val hole = BimRoofHole(
            BimBuildingId.generate(),
            listOf(
                BimPoint2(1000.0, 1000.0), BimPoint2(2000.0, 1000.0),
                BimPoint2(2000.0, 2000.0), BimPoint2(1000.0, 2000.0)
            )
        )
        val roof = BimRoof(
            BimBuildingId.generate(), "Cubierta", level, BimPoint2(100.0, 100.0), BimRoofForm.FLAT,
            0.0, 0.0, 0.0, 3000.0, 300.0,
            outline = listOf(
                BimPoint2(0.0, 0.0), BimPoint2(8000.0, 0.0), BimPoint2(8000.0, 6000.0), BimPoint2(0.0, 6000.0)
            ),
            holes = listOf(hole)
        )
        document = BimCommandProcessor.execute(document, BimCommand.PutElement(roof)).document
        document = BimCommandProcessor.execute(document, BimCommand.PutElement(stair.copy(waistMm = 180.0))).document
        val saved = BimNativeCodec.decode(BimNativeCodec.encode(document))
        assertEquals(roof, saved.element(roof.id))
        assertEquals(180.0, (saved.element(stair.id) as BimStair).waistMm, 0.0)
        assertTrue(BimBuildingGeometry.roofHoles(saved, roof, 3000.0).any { it.first == hole.id })
    }

    @Test
    fun anOutlineSnapsToWallsAndColumnsAndSaysWhichOne() {
        val face = BimSnapReference(BimPoint2(0.0, -150.0), BimPoint2(8000.0, -150.0), "cara de muro")
        val ring = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(8000.0, 0.0), BimPoint2(8000.0, 6000.0), BimPoint2(0.0, 6000.0)
        )
        val edge = BimOutlines.snappedDistance(listOf(face), ring, 0, 120.0, 100.0)
        assertEquals(150.0, edge.first, 1e-6)
        assertEquals("cara de muro", edge.second?.label)
        assertNull(BimOutlines.snappedDistance(listOf(face), ring, 0, 400.0, 100.0).second)

        val corner = BimOutlines.snappedVertex(listOf(face), ring, 0, BimPoint2(40.0, -100.0), 100.0, 0.0)
        assertEquals(BimPoint2(0.0, -150.0), corner.first)
        val alongFace = BimOutlines.snappedVertex(listOf(face), ring, 0, BimPoint2(3000.0, -100.0), 100.0, 0.0)
        assertEquals(-150.0, alongFace.first.yMm, 1e-6)
        val slope = BimSnapReference(BimPoint2(0.0, 0.0), BimPoint2(4000.0, 3000.0), "eje de muro")
        val on = BimOutlines.snappedVertex(listOf(slope), ring, 0, BimPoint2(2040.0, 1450.0), 100.0, 0.0)
        assertEquals("eje de muro", on.second.single().label)
    }

    @Test
    fun aRingBeamTakesTheTopOfTheWallAndIsSaved() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        val creation = BimWallEditorCommands.create(
            document, level, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), thicknessMm = 200.0, heightMm = 2600.0
        )
        document = BimCommandProcessor.execute(document, creation.command).document.onFloor()
        val wall = BimRingBeams.eligible(document, level).single()
        document = BimCommandProcessor.execute(
            document, BimCommand.PutWall(wall.copy(ringBeam = BimRingBeam()))
        ).document
        val meshes = BimSceneBuilder.build(document).meshes
        val beam = meshes.single { it.kind == BimMeshKind.RING_BEAM }
        assertEquals(2400.0, beam.triangles.minOf { it.zMm }, 1e-6)
        assertEquals(2600.0, beam.triangles.maxOf { it.zMm }, 1e-6)
        assertEquals(2400.0, meshes.single { it.kind == BimMeshKind.WALL }.triangles.maxOf { it.zMm }, 1e-6)
        val encoded = BimNativeCodec.encode(document)
        assertEquals(22, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(BimRingBeam(), BimNativeCodec.decode(encoded).walls().single().ringBeam)
    }

    @Test
    fun aStairFitsTheCellBetweenAxes() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        val grid = BimGridSpec(listOf(4000.0), listOf(3000.0))
        document = BimCommandProcessor.execute(document, BimGridCommands.replace(document, grid)).document
        val cell = BimStairFit.cell(document, level, BimPoint2(2000.0, 1500.0))!!
        assertEquals(4000.0, cell.widthMm, 1e-6)
        assertEquals(3000.0, cell.depthMm, 1e-6)
        val base = BimBuildingCommands.stair(document, level, BimPoint2(0.0, 0.0), BimBuildingDefaults())
        val options = BimStairFit.options(base, cell)
        assertEquals(BimStairShape.U, options.first().shape)
        options.forEach { stair ->
            BimBuildingGeometry.steps(stair).flatMap { it.ring }.forEach {
                assertTrue(it.xMm > -1.0 && it.xMm < 4001.0 && it.yMm > -1.0 && it.yMm < 3001.0)
            }
        }
        assertNull(BimStairFit.cell(document, level, BimPoint2(9000.0, 1500.0)))

        // El hueco de una U incluye el ojo entre tramos.
        val u = options.first().copy(location = BimPoint2(0.0, 0.0), directionDeg = 0.0, turnsLeft = true)
        val gap = BimPoint2((u.riserCount - 1) / 2 * u.treadMm - 10.0, u.widthMm / 2.0 + 50.0)
        assertTrue(BimBuildingGeometry.stairOpening(u, 2600.0).any { ring ->
            gap.xMm > ring.minOf { it.xMm } && gap.xMm < ring.maxOf { it.xMm } &&
                gap.yMm > ring.minOf { it.yMm } && gap.yMm < ring.maxOf { it.yMm }
        })
    }

    @Test
    fun aCornerColumnStaysFlushWithTheOuterFaces() {
        var document = BimDocument.empty()
        val id = document.levels().single().id
        val nodes = square.indices.map { BimNode(BimNodeId("n$it"), id, square[it]) }
        document = BimCommandProcessor.execute(document, BimCommand.Batch(
            nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
                BimCommand.PutWall(BimWall(
                    BimWallId("m$it"), nodes[it].id, nodes[(it + 1) % 4].id, id, 0.0, 200.0, 2600.0
                ))
            }
        )).document
        val column = BimColumn(
            BimBuildingId("p"), "Pilar 1", id, BimPoint2(30.0, -40.0), false, 300.0, 300.0, 0.0, 2600.0,
            BimMaterialId("hormigon-armado")
        )
        val shell = listOf(
            BimPoint2(-100.0, -100.0), BimPoint2(4100.0, -100.0), BimPoint2(4100.0, 6100.0),
            BimPoint2(-100.0, 6100.0)
        )
        val placed = BimColumnPlacement.align(document, column, listOf(shell), 100.0)
        assertEquals(50.0, placed.location.xMm, 1e-6)
        assertEquals(50.0, placed.location.yMm, 1e-6)
    }

    @Test
    fun wallsAndColumnsMeetTheStoreyAbove() {
        var document = BimDocument.empty()
        val first = document.levels().single().id
        fun run(command: BimCommand) {
            document = BimCommandProcessor.execute(document, command).document
        }
        val nodes = square.indices.map { BimNode(BimNodeId("n$it"), first, square[it]) }
        run(BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
            BimCommand.PutWall(BimWall(
                BimWallId("m$it"), nodes[it].id, nodes[(it + 1) % 4].id, first, 0.0, 200.0, 2500.0
            ))
        }))
        val column = BimBuildingCommands.column(document, first, BimPoint2(50.0, 50.0), BimBuildingDefaults())
        run(BimBuildingCommands.put(document, column))
        val (level, command) = BimBuildingCommands.addLevel(document, first, 370.0)
        run(command)
        assertEquals(2870.0, level.elevationMm, 1e-9)

        val upper = BimStoreys.shells(document, level.id)
        val wall = document.wall(BimWallId("m0"))!!
        assertEquals(2870.0, BimStoreys.wallTop(document, wall, upper), 1e-9)
        run(BimCommand.PutSlab(BimSlabCommands.create(document, level.id, upper, middle, 370.0)))
        assertEquals(2500.0, BimStoreys.wallTop(document, wall, upper), 1e-9)
        assertEquals(2870.0, BimStoreys.columnTop(document, column, upper), 1e-9)
        // El pilar copiado continúa el de abajo.
        assertEquals(2, BimStoreys.columnsOn(document, level.id).size + 1)

        run(BimCommand.PutWall(wall.copy(fixedHeight = true)))
        val text = BimNativeCodec.encode(document)
        assertEquals(16, BimNativeCodec.schemaVersionOf(text))
        assertTrue(BimNativeCodec.decode(text).wall(wall.id)!!.fixedHeight)
    }

    @Test
    fun levelsCanBeEditedAndDeleted() {
        var document = BimDocument.empty()
        val first = document.levels().single().id
        fun run(command: BimCommand) {
            document = BimCommandProcessor.execute(document, command).document
        }
        val nodes = square.indices.map { BimNode(BimNodeId("n$it"), first, square[it]) }
        run(BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
            BimCommand.PutWall(BimWall(
                BimWallId("m$it"), nodes[it].id, nodes[(it + 1) % 4].id, first, 0.0, 200.0, 2500.0
            ))
        }))
        val (level, command) = BimBuildingCommands.addLevel(document, first)
        run(command)
        val shells = BimStoreys.shells(document, level.id)
        run(BimCommand.PutSlab(BimSlabCommands.create(document, level.id, shells, middle, 300.0)))
        run(BimLevelCommands.update(document, level.id, "Primera", 3000.0))
        assertEquals("Primera", document.level(level.id)!!.name)
        assertTrue(runCatching { BimLevelCommands.update(document, level.id, "Primera", 0.0) }.isFailure)
        assertTrue(BimStoreys.uncovered(document).isEmpty())
        run(BimCommand.RemoveWall(document.walls().first { it.levelId == level.id }.id))
        assertEquals(1, BimStoreys.uncovered(document).size)
        run(BimLevelCommands.delete(document, level.id))
        assertEquals(1, document.levels().size)
        assertEquals(4, document.walls().size)
        assertTrue(document.slabs().isEmpty())
    }

    @Test
    fun elementsAreSavedAndUndoneAndALevelCopiesTheWalls() {
        var document = BimDocument.empty()
        val first = document.levels().single().id
        fun run(command: BimCommand) {
            document = BimCommandProcessor.execute(document, command).document
        }
        val defaults = BimBuildingDefaults()
        val column = BimBuildingCommands.column(document, first, middle, defaults)
        run(BimBuildingCommands.put(document, column))
        run(BimBuildingCommands.put(document, BimBuildingCommands.stair(document, first, middle, defaults)))
        run(BimBuildingCommands.put(document, BimBuildingCommands.hole(document, first, middle, defaults)))
        run(BimBuildingCommands.put(document, BimBuildingCommands.roof(document, first, middle, defaults, null)))

        val text = BimNativeCodec.encode(document)
        // La escalera nueva calcula sus peldaños según norma: formato 19.
        assertEquals(19, BimNativeCodec.schemaVersionOf(text))
        assertEquals(document.elements(), BimNativeCodec.decode(text).elements())

        val (level, command) = BimBuildingCommands.addLevel(document, first)
        run(command)
        assertEquals(2900.0, level.elevationMm, 1e-9)
        assertEquals(2, document.levels().size)
    }
}
