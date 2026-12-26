package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BimRoomTest {
    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Rectángulo de 4000 × 3000 a ejes con muros de 200. */
    private fun rectangle(): Pair<BimDocument, List<BimWallId>> {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 3000.0), BimPoint2(0.0, 3000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        val walls = nodes.indices.map { BimWallId.generate() }
        document = document.run(
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + nodes.indices.map {
                    BimCommand.PutWall(
                        BimWall(walls[it], nodes[it].id, nodes[(it + 1) % 4].id, level.id, 0.0, 200.0, 2600.0)
                    )
                }
            )
        )
        return document to walls
    }

    private fun faces(document: BimDocument) = (
        BimPlanProjector.project(document, document.levels().single().id) as BimProjectionOutcome.Success
        ).projection.wallRegions.let(BimRoomGeometry::faces)

    @Test
    fun usefulAreaIsMeasuredBetweenInnerFacesAndFollowsTheWalls() {
        val (document, walls) = rectangle()
        val level = document.levels().single().id
        val face = faces(document).single()
        assertEquals(3800.0 * 2800.0, face.areaMm2, 500.0)
        val room = BimRoomCommands.create(document, level, face, "Salón")
        val withRoom = document.run(BimCommand.PutSpace(room))

        val wider = withRoom.run(
            BimWallEditorCommands.updateProperties(withRoom, walls[0], 5000.0, 200.0, 2600.0)
        )
        val grown = faces(wider).single()
        assertEquals(4800.0 * 2800.0, grown.areaMm2, 500.0)
        assertEquals(room.id, BimRoomCommands.roomIn(wider, level, grown)?.id)
        assertEquals("Salón 2", BimRoomCommands.freeName(wider, "Salón"))

        // Al abrir el contorno el recinto se conserva.
        val open = wider.run(BimWallEditorCommands.delete(wider, walls[0]))
        assertTrue(faces(open).isEmpty())
        assertEquals(1, open.spaces().size)
    }

    @Test
    fun roomsSurviveSavingAsVersion10() {
        val (document, _) = rectangle()
        val face = faces(document).single()
        val changed = document.run(
            BimCommand.PutSpace(
                BimRoomCommands.create(document, document.levels().single().id, face, "Cocina")
            )
        )
        val json = BimNativeCodec.encode(changed)
        assertTrue(json.contains("\"schemaVersion\":10"))
        assertEquals(changed.spaces(), BimNativeCodec.decode(json).spaces())
        assertNull(BimRoomGeometry.faceAt(faces(changed), BimPoint2(-1000.0, 0.0)))
    }
}
