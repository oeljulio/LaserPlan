package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BimFloorsTest {
    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Cuadrado de 6 × 4 m con un forjado que lleva acabados. */
    private fun house(onStructure: Boolean): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(6000.0, 0.0), BimPoint2(6000.0, 4000.0), BimPoint2(0.0, 4000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        val walls = nodes.indices.map {
            BimWall(
                BimWallId.generate(), nodes[it].id, nodes[(it + 1) % nodes.size].id, level.id,
                0.0, 200.0, 2600.0, onStructure = onStructure
            )
        }
        val walled = empty.run(
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        )
        val projection = BimPlanProjector.project(walled, level.id) as BimProjectionOutcome.Success
        val slab = BimSlabCommands.create(
            walled, level.id, BimRoomGeometry.shells(projection.projection.wallRegions),
            BimPoint2(1000.0, 1000.0), 300.0
        )
        val slabbed = walled.run(BimCommand.PutSlab(slab))
        val template = BimSlabCatalog.templates.first()
        val type = BimSlabType(BimSlabTypeId.generate(), template.name, template.use, template.layers)
        val created = slabbed.run(BimSlabCommands.createType(slabbed, type))
        return created.run(BimSlabCommands.assign(created.slabs().single(), type))
    }

    private fun wallBottom(document: BimDocument) = BimSceneBuilder.build(document).meshes
        .filter { it.kind == BimMeshKind.WALL }.flatMap { it.triangles }.minOf { it.zMm }

    private fun floorArea(document: BimDocument): Double = BimSceneBuilder.build(document).meshes
        .filter { it.kind == BimMeshKind.SLAB }.flatMap { it.triangles.chunked(3) }
        .filter { triangle -> triangle.all { kotlin.math.abs(it.zMm) < 1e-6 } }
        .sumOf { (a, b, c) ->
            kotlin.math.abs(BimRoomGeometry.signedArea(listOf(a, b, c).map { BimPoint2(it.xMm, it.yMm) }))
        }

    @Test
    fun aWallOnTheSlabStartsUnderTheFinishesAndOneOnTheFloorDoesNot() {
        val onSlab = house(true)
        val finish = BimFloors.finishMm(onSlab, onSlab.slabs().single())
        assertTrue(finish > 0.0)
        assertEquals(-finish, wallBottom(onSlab), 1e-6)
        assertEquals(0.0, wallBottom(house(false)), 1e-6)
        // Los acabados no pasan por debajo de los muros que apoyan en el forjado.
        assertTrue(floorArea(onSlab) < floorArea(house(false)) - 1.0e6)
    }

    @Test
    fun aDoorOpensDownToTheSlabAndItsPanelStaysOnTheFinishedFloor() {
        val plain = house(true)
        val door = BimOpening(
            BimOpeningId.generate(), plain.walls().first().id, BimOpeningType.DOOR, 1000.0, 900.0,
            BimSillHeight.Defined(0.0), 2100.0
        )
        val document = plain.run(BimCommand.PutOpening(door))
        val panel = BimSceneBuilder.build(document).meshes.filter { it.elementId == door.id.value }
            .flatMap { it.triangles }
        assertEquals(0.0, panel.minOf { it.zMm }, 1e-6)
        assertEquals(2100.0, panel.maxOf { it.zMm }, 1e-6)
    }

    @Test
    fun theWallBaseIsChangedOnRequestAndSaved() {
        val onSlab = house(true)
        val ids = onSlab.walls().map { it.id }
        assertNull(onSlab.wallBaseCommand(ids, true))
        val finished = onSlab.run(onSlab.wallBaseCommand(ids, false)!!)
        assertEquals(0.0, wallBottom(finished), 1e-6)

        val text = BimNativeCodec.encode(onSlab)
        assertEquals(BimNativeCodec.WALL_BASE_SCHEMA_VERSION, BimNativeCodec.schemaVersionOf(text))
        assertEquals(onSlab.walls(), BimNativeCodec.decode(text).walls())
        assertTrue(BimNativeCodec.schemaVersionOf(BimNativeCodec.encode(finished)) < 26)
    }

    @Test
    fun theLevelTableGivesFinishedAndStructureLevels() {
        val document = house(true)
        val finish = BimFloors.finishMm(document, document.slabs().single())
        val row = BimFloors.table(document).single()
        assertEquals(0.0, row.finishedMm, 1e-9)
        assertEquals(-finish, row.structureMm.single(), 1e-9)
        assertEquals("±0,00", BimFloors.label(0.0))
        assertEquals("−0,06", BimFloors.label(-55.0))
        assertEquals("+3,00", BimFloors.label(3000.0))
    }

    @Test
    fun theZeroAltitudeTravelsInTheTitleBlockAndOldBlocksStillLoad() {
        val block = BimTitleBlock(project = "Casa", zeroAltitudeM = 125.4)
        assertEquals(block, BimTitleBlock.decode(block.encode()))
        val old = BimTitleBlock(project = "Casa")
        assertEquals(7, old.encode().split('|').size)
        assertEquals(old, BimTitleBlock.decode(old.encode()))
    }
}
