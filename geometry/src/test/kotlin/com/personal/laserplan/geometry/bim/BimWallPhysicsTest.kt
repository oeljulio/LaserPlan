package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimLayerBand
import com.personal.laserplan.geometry.jts.BimLayerGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BimWallPhysicsTest {
    private val level = BimLevelId("level-0")

    private fun type(name: String): BimWallType {
        val template = BimWallCatalog.templates.first { it.name == name }
        return BimWallType(
            BimWallTypeId(name), name, template.function, layersThicknessMm(template.layers), template.layers
        )
    }

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    @Test
    fun partitionValuesComeFromItsLayers() {
        val result = BimWallPhysics.analyze(type("Tabique cerámico"), BimWallCatalog::material)
        // 0,13 + 0,13 + 2 × 0,015/0,57 + 0,07/0,44
        assertEquals(0.4717, result.resistanceM2KW!!, 0.0001)
        assertEquals(2.120, result.transmittanceWM2K!!, 0.001)
        assertEquals(99.6, result.massKgM2!!, 0.001)
    }

    @Test
    fun missingDataIsReportedAndNotInvented() {
        val result = BimWallPhysics.analyze(type("Fachada SATE"), BimWallCatalog::material)
        assertNull(result.massKgM2)
        assertEquals(listOf("Poliestireno expandido (EPS)"), result.missing)
    }

    @Test
    fun aCornerOfDifferentTypesKeepsTheWholeFootprint() {
        val facade = type("Fachada SATE")
        val partition = type("Tabique cerámico")
        var document = BimDocument.empty()
        document = document.run(BimWallTypeCommands.create(document, facade))
        document = document.run(BimWallTypeCommands.create(document, partition))
        val first = BimWallConnection.create(
            document, level, BimWallEnd.Free(BimPoint2(0.0, 0.0)), BimWallEnd.Free(BimPoint2(3000.0, 0.0)),
            facade.thicknessMm, typeId = facade.id
        )
        document = document.run(first.command)
        val second = BimWallConnection.create(
            document, level,
            BimWallEnd.Connected(BimWallConnection.detect(document, level, BimPoint2(3000.0, 0.0), 1.0)!!),
            BimWallEnd.Free(BimPoint2(3000.0, 2000.0)), partition.thicknessMm, typeId = partition.id
        )
        document = document.run(second.command)
        val projection = (BimPlanProjector.project(document, level) as BimProjectionOutcome.Success).projection

        fun area(ring: List<BimPoint2>) = kotlin.math.abs(ring.indices.sumOf {
            val a = ring[it]
            val b = ring[(it + 1) % ring.size]
            a.xMm * b.yMm - b.xMm * a.yMm
        }) / 2.0
        fun total(band: BimLayerBand) = area(band.outerRing) - band.holes.sumOf(::area)

        assertEquals(
            projection.wallRegions.sumOf { it.areaMm2 },
            BimLayerGeometry.bands(document, projection.wallRegions).sumOf(::total),
            5.0
        )
    }
}
