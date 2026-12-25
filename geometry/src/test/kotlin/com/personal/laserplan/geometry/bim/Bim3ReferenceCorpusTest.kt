package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.Bim3OverlayFailure
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.BimJtsRegion
import com.personal.laserplan.geometry.jts.BimJtsWallProfile
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import java.math.BigDecimal
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Fixtures de `docs/bim3-corpus/v1` aplicables al kernel de muros, ejecutados
 * contra el código productivo. Los IDs coinciden con los del manifiesto.
 */
class Bim3ReferenceCorpusTest {

    private fun six(volume: Long) = Bim3ExactGeometry.Rational.of(BigInteger.valueOf(volume * 6))

    private fun areaByOwners(document: BimDocument) = Bim3WallKernel.derive(document).bands.single().cells
        .groupBy { cell -> cell.contributingWallIds.map { it.value } }
        .mapValues { (_, cells) -> cells.sumOf { it.areaMm2 } }

    @Test
    fun `PROFILE-UNION-001 encuentros L T y cruz`() {
        val main = TestWall(0.0, 0.0, 4_000.0, 0.0, id = "WH")
        val l = listOf(main, TestWall(4_000.0, 0.0, 4_000.0, 3_000.0, id = "WV"))
        // T y cruz exigen dividir los muros en el nodo compartido.
        val halves = listOf(TestWall(0.0, 0.0, 2_000.0, 0.0), TestWall(2_000.0, 0.0, 4_000.0, 0.0))
        val t = halves + TestWall(2_000.0, 0.0, 2_000.0, 3_000.0)
        val cross = halves + TestWall(2_000.0, 0.0, 2_000.0, 1_500.0) + TestWall(2_000.0, 0.0, 2_000.0, -1_500.0)

        for ((walls, area) in listOf(l to 697_500L, t to 695_000L, cross to 690_000L)) {
            assertEquals(area.toDouble(), areaByOwners(testDocument(walls)).values.sum())
            assertEquals(six(area * 2_800), testDocument(walls).solids().sixVolume())
        }
        assertEquals(
            mapOf(listOf("WH") to 397_500.0, listOf("WH", "WV") to 2_500.0, listOf("WV") to 297_500.0),
            areaByOwners(testDocument(l))
        )
    }

    @Test
    fun `NUM-PRECISION-001 hueco de una decima y rasgo de un milimetro`() {
        val apart = testDocument(
            listOf(TestWall(0.0, 0.0, 1_000.0, 0.0), TestWall(1_000.1, 0.0, 2_000.1, 0.0))
        ).solids()
        assertEquals(2, apart.bodies.size)
        assertTrue(apart.diagnostics.isEmpty(), apart.report())
        assertEquals(six(200_000L * 2_800), apart.sixVolume())

        val feature = testDocument(
            listOf(TestWall(1_999_999.0, 1_000.5, 2_000_000.0, 1_000.5, thickness = 1.0))
        )
        assertEquals(listOf(1.0), Bim3WallKernel.derive(feature).bands.single().cells.map { it.areaMm2 })
    }

    @Test
    fun `NUM-OBLIQUE-001 interseccion racional exacta`() {
        fun point(x: String, y: String) = Bim3ExactPoint.of(BigDecimal(x), BigDecimal(y))
        val a = point("0", "0")
        val b = point("3", "1")
        val c = point("0", "1")
        val d = point("3", "0.5")
        val arrangement = Bim3PlanarArrangement(
            listOf(a to b, c to d, a to c, b to d, a to d).mapIndexed { i, (from, to) ->
                Bim3SourceSegment(from, to, "s$i")
            }
        )
        val expected = Bim3ExactPoint.reduced(BigInteger.valueOf(6), BigInteger.valueOf(2), BigInteger.valueOf(3))

        assertTrue(arrangement.vertexFeatures.indices.any {
            arrangement.exactPoint(it) == expected && arrangement.vertexFeatures[it] == listOf("s0", "s1")
        })
    }

    @Test
    fun `Z-BANDS-001 cotas criticas y anfitrion recortado`() {
        val walls = listOf(
            TestWall(0.0, 0.0, 4_000.0, 0.0, height = 3_000.0, id = "WA"),
            TestWall(0.0, 0.0, 0.0, 3_000.0, height = 1_500.0, base = 1_000.0, id = "WB")
        )
        val result = Bim3WallKernel.derive(
            testDocument(walls, listOf(TestOpening(0, 500.0, 900.0, 900.0, 1_200.0)))
        )

        assertEquals(
            listOf(0.0 to 900.0, 900.0 to 1_000.0, 1_000.0 to 2_100.0, 2_100.0 to 2_500.0, 2_500.0 to 3_000.0),
            result.bands.map { it.interval.bottomMm to it.interval.topMm }
        )
    }

    @Test
    fun `Z-NARROW-001 banda submilimetrica sin fusion`() {
        val result = Bim3WallKernel.derive(
            testDocument(
                listOf(
                    TestWall(0.0, 0.0, 100.0, 0.0, height = 1_000.0),
                    TestWall(0.0, 0.0, 0.0, 100.0, height = 1_000.1),
                    TestWall(0.0, 0.0, -100.0, 0.0, height = 2_000.0)
                )
            )
        )

        assertEquals(
            listOf(0.0 to 1_000.0, 1_000.0 to 1_000.1, 1_000.1 to 2_000.0),
            result.bands.map { it.interval.bottomMm to it.interval.topMm }
        )
        assertTrue(result.diagnostics.any { it.code == "Z_BAND_BELOW_MIN_FEATURE" })
        assertFalse(result.isValidForQuantities)
    }

    @Test
    fun `Z-010 cotas iguales en decimal con distinta descomposicion forman una sola frontera`() {
        val source = testDocument(
            listOf(
                TestWall(0.0, 0.0, 1_000.0, 0.0, height = 2_800.0, base = 0.2),
                TestWall(0.0, 5_000.0, 1_000.0, 5_000.0, height = 2_800.2)
            )
        )
        val level = source.levels().single()
        val document = BimCommandProcessor.execute(
            source, BimCommand.PutLevel(level.copy(elevationMm = 0.1))
        ).document

        // En Double 0.1 + 0.2 + 2800.0 y 0.1 + 2800.2 no coinciden necesariamente.
        assertEquals(
            listOf(0.1 to 0.3, 0.3 to 2_800.3),
            Bim3WallKernel.derive(document).bands.map { it.interval.bottomMm to it.interval.topMm }
        )
    }

    @Test
    fun `BODY-INTERFACE-001 interfaz interna eliminada y un solo cuerpo`() {
        val result = testDocument(
            listOf(
                TestWall(0.0, 50.0, 50.0, 50.0, height = 10.0),
                TestWall(50.0, 50.0, 100.0, 50.0, height = 10.0),
                TestWall(50.0, 50.0, 100.0, 50.0, height = 10.0, base = 10.0),
                TestWall(100.0, 50.0, 150.0, 50.0, height = 10.0, base = 10.0)
            )
        ).solids()

        assertEquals(1, result.bodies.size, result.report())
        assertEquals(Bim3DerivationQuality.VALID, result.quality, result.report())
        assertEquals(six(200_000), result.sixVolume())
    }

    @Test
    fun `BODY-EDGE-001 contacto de arista separa cuerpos`() {
        val result = testDocument(
            listOf(
                TestWall(0.0, 50.0, 100.0, 50.0, height = 10.0),
                TestWall(100.0, 50.0, 200.0, 50.0, height = 10.0, base = 10.0)
            )
        ).solids()

        assertEquals(2, result.bodies.size, result.report())
        assertEquals(listOf("SOLID_BODY_EDGE_CONTACT"), result.diagnostics.map { it.code })
    }

    @Test
    fun `OCCLUSION-001 el hueco solo recorta a su anfitrion`() {
        // El manifiesto cruza ambos ejes, algo que el documento BIM prohíbe: el
        // muro no anfitrión arranca 1 mm por encima del eje del anfitrión.
        val walls = listOf(
            TestWall(0.0, 50.0, 1_000.0, 50.0, id = "host"),
            TestWall(500.0, 51.0, 500.0, 501.0, id = "other")
        )
        val document = testDocument(walls, listOf(TestOpening(0, 400.0, 200.0, 0.0, 2_800.0)))
        val result = Bim3WallKernel.derive(document)

        val cells = result.bands.single().cells
        assertEquals(80_000.0, cells.filter { BimWallId("host") in it.contributingWallIds }.sumOf { it.areaMm2 })
        assertEquals(45_000.0, cells.filter { BimWallId("other") in it.contributingWallIds }.sumOf { it.areaMm2 })
        assertEquals(listOf("OPENING_PARTIALLY_OCCLUDED"), result.diagnostics.map { it.code })
    }

    @Test
    fun `OCCLUSION-001 variante de oclusion total`() {
        val result = Bim3WallKernel.derive(
            testDocument(
                listOf(
                    TestWall(0.0, 0.0, 1_000.0, 0.0),
                    TestWall(300.0, 1.0, 700.0, 1.0, thickness = 200.0)
                ),
                listOf(TestOpening(0, 400.0, 200.0, 0.0, 2_800.0))
            )
        )

        assertTrue(result.diagnostics.any { it.code == "OPENING_FULLY_OCCLUDED" }, result.diagnostics.toString())
    }

    @Test
    fun `TOPOLOGY-DISCONNECTED-001 un cruce sin nodo compartido se rechaza en el documento`() {
        val failure = assertFailsWith<BimModelException> {
            testDocument(listOf(TestWall(0.0, 0.0, 4_000.0, 0.0), TestWall(2_000.0, -2_000.0, 2_000.0, 2_000.0)))
        }
        assertTrue("WALL_INTERSECTION_NOT_SHARED" in failure.message.orEmpty())
    }

    @Test
    fun `FALLBACK-001 prismas individuales degradados si falla la union`() {
        val failingUnion = object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
            override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> {
                if (profiles.size > 1) throw Bim3OverlayFailure("synthetic union failure")
                return BimPlanarOverlayAdapter.partition(profiles)
            }
        }
        val document = testDocument(
            listOf(TestWall(0.0, 0.0, 1_000.0, 0.0, id = "a"), TestWall(1_000.0, 0.0, 1_000.0, 900.0, id = "b"))
        )
        val planar = Bim3WallKernel.derive(document, failingUnion)
        val solids = Bim3WallSolidKernel.derive(planar)

        assertEquals(Bim3DerivationQuality.DEGRADED, planar.quality)
        assertEquals(listOf("a", "b"), planar.diagnosticPrisms.map { it.wallId.value })
        assertTrue(planar.bands.all { it.cells.isEmpty() } && planar.connectedComponents.isEmpty())
        assertEquals(Bim3DerivationQuality.DEGRADED, solids.quality)
        assertTrue(solids.bodies.isEmpty())
        assertFalse(planar.isValidForQuantities)
    }

    @Test
    fun `OPEN-OVERLAP-001 solape solo con area positiva`() {
        val wall = listOf(TestWall(0.0, 0.0, 5_000.0, 0.0, height = 3_000.0))
        val a = TestOpening(0, 500.0, 1_000.0, 0.0, 1_000.0, "a")
        fun document(other: TestOpening) = testDocument(wall, listOf(a, other))

        document(TestOpening(0, 700.0, 1_000.0, 1_000.0, 800.0, "b"))
        assertFailsWith<BimModelException> { document(TestOpening(0, 1_200.0, 600.0, 800.0, 800.0, "c")) }
        val stacked = document(TestOpening(0, 800.0, 400.0, 1_200.0, 400.0, "d")).solids()
        assertEquals(Bim3DerivationQuality.VALID, stacked.quality, stacked.report())
        assertEquals(six((5_000L * 3_000 - 1_000_000 - 160_000) * 100), stacked.sixVolume())
    }

    @Test
    fun `OPEN-UNSET-001 sin alfeizar no se demuestra separacion`() {
        val source = testDocument(listOf(TestWall(0.0, 0.0, 5_000.0, 0.0, id = "host")))
        val legacy = BimOpening(
            BimOpeningId("legacy"), BimWallId("host"), BimOpeningType.WINDOW,
            900.0, 600.0, BimSillHeight.Unset, 1_000.0
        )
        val loaded = BimDocument(
            source.id, source.name, source.revision,
            source.levels().associateBy { it.id }, source.nodes().associateBy { it.id },
            source.walls().associateBy { it.id }, mapOf(legacy.id to legacy),
            emptyMap(), emptyMap(), emptyMap()
        )

        assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(
                loaded,
                BimCommand.PutOpening(
                    legacy.copy(
                        id = BimOpeningId("new"), offsetFromStartMm = 1_100.0, widthMm = 500.0,
                        sillHeightMm = BimSillHeight.Defined(1_200.0)
                    )
                )
            )
        }
        val result = Bim3WallKernel.derive(loaded)
        assertEquals(Bim3DerivationQuality.DEGRADED, result.quality)
        assertEquals(listOf(500_000.0), result.bands.single().cells.map { it.areaMm2 })
    }

    @Test
    fun `D4 el encaje vertical se compara en decimal`() {
        // En Double 1.1 + 1.2 = 2.3000000000000003 > 2.3; en decimal encaja exactamente.
        val fits = testDocument(
            listOf(TestWall(0.0, 0.0, 5_000.0, 0.0, height = 2.3)),
            listOf(TestOpening(0, 500.0, 500.0, 1.1, 1.2))
        ).solids()
        assertEquals(Bim3DerivationQuality.VALID, fits.quality, fits.report())
    }
}
