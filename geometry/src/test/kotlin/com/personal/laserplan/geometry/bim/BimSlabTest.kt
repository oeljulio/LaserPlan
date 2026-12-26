package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimSlabTest {
    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Planta en L a ejes, con muros de 200. */
    private fun shape(): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(6000.0, 0.0), BimPoint2(6000.0, 3000.0),
            BimPoint2(3000.0, 3000.0), BimPoint2(3000.0, 6000.0), BimPoint2(0.0, 6000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        return empty.run(
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
                    BimCommand.PutWall(
                        BimWall(
                            BimWallId.generate(), nodes[it].id, nodes[(it + 1) % nodes.size].id, level.id,
                            0.0, 200.0, 2600.0
                        )
                    )
                }
            )
        )
    }

    private fun shells(document: BimDocument) = (
        BimPlanProjector.project(document, document.levels().single().id) as BimProjectionOutcome.Success
        ).projection.wallRegions.let(BimRoomGeometry::shells)

    private fun add(document: BimDocument): BimDocument {
        val slab = BimSlabCommands.create(
            document, document.levels().single().id, shells(document), BimPoint2(1000.0, 1000.0), 300.0
        )
        return document.run(BimCommand.PutSlab(slab))
    }

    @Test
    fun theSlabCoversTheOuterFacesOfAConcaveBuildingAndIsSolidBelowTheLevel() {
        val document = add(shape())
        val scene = BimSceneBuilder.build(document)
        val mesh = scene.meshes.single { it.kind == BimMeshKind.SLAB }
        val top = mesh.triangles.chunked(3).filter { triangle -> triangle.all { it.zMm == 0.0 } }
        val area = top.sumOf { (a, b, c) ->
            BimRoomGeometry.signedArea(listOf(a, b, c).map { BimPoint2(it.xMm, it.yMm) })
        }
        // Cara exterior: 6200 × 6200 menos el entrante de 3000 × 3000.
        assertEquals(6200.0 * 6200.0 - 3000.0 * 3000.0, area, 5000.0)
        assertEquals(-300.0, mesh.triangles.minOf { it.zMm }, 1e-9)
        assertTrue(scene.minimum.zMm < 0.0)
    }

    @Test
    fun aSlabIsSavedUndoneAndKeptWhenTheWallsOpen() {
        val plain = shape()
        val slabbed = add(plain)
        val text = BimNativeCodec.encode(slabbed)
        assertEquals(13, BimNativeCodec.schemaVersionOf(text))
        assertEquals(slabbed.slabs(), BimNativeCodec.decode(text).slabs())
        assertTrue(BimNativeCodec.schemaVersionOf(BimNativeCodec.encode(plain)) < 13)

        val result = BimCommandProcessor.execute(plain, BimCommand.PutSlab(slabbed.slabs().single()))
        val undone = BimCommandProcessor.undo(result.document, result.changeSet).document
        assertTrue(undone.slabs().isEmpty())

        val open = slabbed.run(BimWallEditorCommands.delete(slabbed, slabbed.walls().first().id))
        assertEquals(1, open.slabs().size)
        assertTrue(BimSceneBuilder.build(open).meshes.none { it.kind == BimMeshKind.SLAB })
    }
}
