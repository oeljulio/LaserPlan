package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Forjado sanitario sobre tabiques palomeros en un recinto de 6 × 10 m. */
class BimSanitaryFloorTest {
    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    private fun house(floor: BimSanitaryFloor): BimDocument {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val corners = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(6000.0, 0.0), BimPoint2(6000.0, 10000.0), BimPoint2(0.0, 10000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        val walls = corners.indices.map { i ->
            BimCommand.PutWall(
                BimWall(
                    BimWallId("w$i"), corners[i].id, corners[(i + 1) % 4].id, level.id, 0.0, 200.0, 2600.0,
                    onStructure = true
                )
            )
        }
        document = run(document, BimCommand.Batch(corners.map { BimCommand.PutNode(it) } + walls))
        return run(
            document,
            BimCommand.PutLevel(
                level.copy(foundation = BimFoundation(footingTopMm = 1200.0, automaticBeams = false, sanitary = floor))
            )
        )
    }

    private fun solids(document: BimDocument) =
        BimFoundationGeometry.solids(document, document.levels().single())

    @Test
    fun theLayersHangFromTheFinishedFloorDownToTheSlabOnGrade() {
        val document = house(BimSanitaryFloor())
        val parts = solids(document).groupBy { it.part }
        fun range(part: BimFoundationPart) =
            parts.getValue(part).minOf { it.bottomMm } to parts.getValue(part).maxOf { it.topMm }
        assertEquals(-95.0 to 0.0, range(BimFoundationPart.FINISH))
        assertEquals(-195.0 to -95.0, range(BimFoundationPart.DECK))
        assertEquals(-230.0 to -195.0, range(BimFoundationPart.BOARD))
        assertEquals(-330.0 to -230.0, range(BimFoundationPart.STRAP))
        assertEquals(-850.0 to -330.0, range(BimFoundationPart.PALOMERO))
        assertEquals(-1000.0 to -850.0, range(BimFoundationPart.SLAB))
        assertEquals(-1200.0 to -1000.0, range(BimFoundationPart.GRAVEL))
        assertEquals(-1200.0 to -95.0, range(BimFoundationPart.CHAMBER_WALL))
        // El muro que apoya en el forjado sanitario arranca de su losa.
        val level = document.levels().single()
        val shells = BimStoreys.shells(document, level.id)
        assertEquals(95.0, BimFloors.wallDropMm(document, document.walls().first(), shells), 1e-9)
    }

    @Test
    fun partitionsAreSpreadEvenlyAndLeaveHoles() {
        val floor = BimSanitaryFloor()
        val ring = BimSanitaryGeometry.interior(floor, BimFoundationGeometry.shells(
            house(floor), house(floor).levels().single()
        ).single()).single()
        val lines = BimSanitaryGeometry.partitions(floor, ring)
        val heights = lines.map { it.first.yMm }
        assertTrue(heights.zipWithNext().all { (a, b) -> b - a in 1.0..floor.spacingMm + 1e-6 })
        assertEquals(ring.minOf { it.yMm } + 75.0, heights.first(), 1e-6)
        assertEquals(ring.maxOf { it.yMm } - 75.0, heights.last(), 1e-6)
        val pierced = solids(house(floor)).count { it.part == BimFoundationPart.PALOMERO }
        val blind = solids(house(floor.copy(gapMm = 0.0))).count { it.part == BimFoundationPart.PALOMERO }
        assertEquals(lines.size * 2, blind)
        assertTrue(pierced > blind)
    }

    @Test
    fun aVentOpensThePerimeterWallAndCountsForTheCode() {
        val plain = house(BimSanitaryFloor())
        val vented = house(BimSanitaryFloor(vents = listOf(BimVent("V1", BimPoint2(3000.0, 10100.0)))))
        fun volume(document: BimDocument) = solids(document)
            .filter { it.part == BimFoundationPart.CHAMBER_WALL }
            .sumOf { solid ->
                solid.rings.sumOf { BimRoomGeometry.signedArea(it) } * (solid.topMm - solid.bottomMm) / 1e9
            }
        assertTrue(volume(vented) < volume(plain))
        assertTrue(solids(vented).any { it.part == BimFoundationPart.VENT })
        val notes = BimSanitaryGeometry.summary(vented, vented.levels().single())
        assertTrue(notes.toString(), notes.any { it.startsWith("Ventilación: 225 cm²") })
        // Contorno exterior de 6,20 × 10,20 menos 15 cm de muro por cada lado.
        assertTrue(notes.toString(), notes.any { it.startsWith("Cámara: 58,41 m²") })
        assertTrue(notes.toString(), notes.any { it.startsWith("Aviso: faltan rejillas") })
    }

    @Test
    fun itIsSavedInVersion34AndReadBack() {
        val document = house(BimSanitaryFloor(vents = listOf(BimVent("V1", BimPoint2(3000.0, 10100.0)))))
        val text = BimNativeCodec.encode(document)
        assertEquals(34, BimNativeCodec.schemaVersionOf(text))
        assertEquals(document.levels().single().foundation, BimNativeCodec.decode(text).levels().single().foundation)
    }

    @Test
    fun footingsCannotRiseIntoTheChamber() {
        assertThrows(IllegalArgumentException::class.java) {
            BimFoundation(footingTopMm = 900.0, sanitary = BimSanitaryFloor())
        }
    }
}
