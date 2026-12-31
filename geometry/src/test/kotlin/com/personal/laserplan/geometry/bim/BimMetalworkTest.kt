package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimMetalworkTest {
    private var document = BimDocument.empty()
    private val level get() = document.levels().single().id

    private fun run(command: BimCommand) {
        document = BimCommandProcessor.execute(document, command).document
    }

    private fun stair() = BimStair(
        BimBuildingId("e"), "Escalera", level, BimPoint2(0.0, 0.0), BimStairShape.L, 0.0, 900.0, 2800.0, 16, 280.0
    )

    private fun hosted(kind: BimRailingKind) = BimRailing(
        BimBuildingId("p"), "Pasamanos", level, BimPoint2(0.0, 0.0), kind, stairId = BimBuildingId("e")
    )

    @Test
    fun barsNeverLeaveMoreThanTheClearance() {
        val stations = BimMetalwork.barStations(2800.0, 30.0, 100.0)
        assertEquals(15.0, stations.first(), 1e-9)
        assertEquals(2785.0, stations.last(), 1e-9)
        assertTrue(stations.zipWithNext().all { (a, b) -> b - a - 30.0 <= 100.0 + 1e-9 })
    }

    @Test
    fun aHostedRailingHasOneRunPerFlightAndLeavesWithItsStair() {
        run(BimCommand.PutElement(stair()))
        run(BimCommand.PutElement(hosted(BimRailingKind.BARS)))
        val runs = BimMetalwork.runs(hosted(BimRailingKind.BARS), stair())
        assertEquals(2, runs.size)
        assertEquals(175.0, runs.first().fromZ, 1e-9)
        assertEquals(2800.0, runs.last().toZ, 1e-9)
        run(BimCommand.RemoveElement(BimBuildingId("e")))
        assertTrue(document.elements().isEmpty())
    }

    @Test
    fun metalworkIsSavedInVersion33AndReadBack() {
        run(BimCommand.PutElement(stair()))
        run(BimCommand.PutElement(hosted(BimRailingKind.HANDRAIL)))
        run(BimCommand.PutElement(BimGate(
            BimBuildingId("g"), "Puerta", level, BimPoint2(0.0, 3000.0), BimPoint2(2300.0, 3000.0),
            firstLeafMm = 1300.0, infill = BimGateInfill.BARS
        )))
        val text = BimNativeCodec.encode(document)
        assertEquals(33, BimNativeCodec.schemaVersionOf(text))
        assertEquals(document.elements(), BimNativeCodec.decode(text).elements())
    }

    @Test(expected = BimModelException::class)
    fun aLeafNarrowerThan300IsRejected() {
        run(BimCommand.PutElement(BimGate(
            BimBuildingId("g"), "Puerta", level, BimPoint2(0.0, 0.0), BimPoint2(1000.0, 0.0), firstLeafMm = 800.0
        )))
    }

    @Test
    fun gateSwingsHingeAtBothEnds() {
        val gate = BimGate(BimBuildingId("g"), "Puerta", level, BimPoint2(0.0, 0.0), BimPoint2(2300.0, 0.0),
            firstLeafMm = 1300.0)
        val lines = BimMetalwork.swings(gate)
        assertEquals(BimPoint2(0.0, 0.0), lines.first().first)
        assertEquals(1300.0, lines.first().second.yMm, 1e-6)
        assertTrue(lines.any { it.first == BimPoint2(2300.0, 0.0) })
    }

    @Test
    fun aLowGuardIsReported() {
        val low = BimRailing(BimBuildingId("b"), "B", level, BimPoint2(0.0, 0.0), BimRailingKind.BARS,
            BimPoint2(1000.0, 0.0), 800.0)
        assertTrue(BimMetalwork.notes(low).contains("900"))
    }
}
