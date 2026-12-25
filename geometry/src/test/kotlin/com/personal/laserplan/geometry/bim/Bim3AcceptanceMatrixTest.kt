package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.Bim3OverlayFailure
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.BimJtsRegion
import com.personal.laserplan.geometry.jts.BimJtsWallProfile
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Filas de `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md` dentro del alcance del
 * kernel de muros que no tenían evidencia directa. El nombre de cada prueba
 * empieza por el ID de la fila; los volúmenes esperados se calculan a mano.
 */
class Bim3AcceptanceMatrixTest {

    private fun six(volume: Long) = Bim3ExactGeometry.Rational.of(BigInteger.valueOf(volume) * BigInteger.valueOf(6))

    private fun assertValid(result: Bim3WallSolidKernelResult) {
        assertEquals(Bim3DerivationQuality.VALID, result.quality, result.report())
        assertTrue(result.bodies.all { it.isClosedManifold }, result.report())
    }

    private fun codes(result: Bim3WallSolidKernelResult) = result.diagnostics.map { it.code }

    private fun rejected(expectedCode: String, block: () -> Unit) {
        val failure = assertFailsWith<BimModelException> { block() }
        assertTrue(expectedCode in failure.message.orEmpty(), failure.message)
    }

    /** Mismo documento con las colecciones insertadas en orden inverso. */
    private fun BimDocument.reinserted() = BimDocument(
        id, name, revision,
        levels().reversed().associateBy { it.id }, nodes().reversed().associateBy { it.id },
        walls().reversed().associateBy { it.id }, openings().reversed().associateBy { it.id },
        spaces().associateBy { it.id }, documentation().associateBy { it.id },
        draftingItems().associateBy { it.id }
    )

    @Test
    fun `W-001 muro aislado horizontal vertical y diagonal corto y largo`() {
        // Ejes 3-4-5 para que la longitud diagonal sea entera.
        val cases = listOf(
            TestWall(0.0, 0.0, 10.0, 0.0, thickness = 200.0) to 10L,
            TestWall(0.0, 0.0, 0.0, 1_000_000.0, thickness = 200.0) to 1_000_000L,
            TestWall(0.0, 0.0, 30.0, 40.0, thickness = 200.0) to 50L,
            TestWall(0.0, 0.0, -600_000.0, 800_000.0, thickness = 200.0) to 1_000_000L
        )
        for ((wall, length) in cases) {
            val document = testDocument(listOf(wall))
            val source = document.walls().single()
            val result = document.solids()

            assertValid(result)
            assertEquals(6, result.bodies.single().faces.size, "$wall")
            assertEquals(six(length * 200 * 2_800), result.sixVolume(), "$wall")
            assertEquals(source, document.walls().single())
        }
    }

    private fun Bim3WallSolidKernelResult.vertices() = bodies.flatMap { body ->
        body.faces.flatMap { face -> (listOf(face.outerLoop) + face.innerLoops).flatten() }
    }.map { it.exactXY to it.zMm }.toSet()

    @Test
    fun `W-002 invertir los ejes conserva los mismos vertices`() {
        val walls = listOf(
            TestWall(0.0, 0.0, 4_000.0, 0.0),
            TestWall(4_000.0, 0.0, 4_000.0, 3_000.0, thickness = 200.0),
            TestWall(0.0, 0.0, -3_000.0, -4_000.0, thickness = 120.0)
        )
        val reversed = walls.map { it.copy(x0 = it.x1, y0 = it.y1, x1 = it.x0, y1 = it.y0) }

        val original = testDocument(walls, listOf(TestOpening(0, 500.0, 900.0, 900.0, 1_000.0))).solids()
        val inverted = testDocument(reversed, listOf(TestOpening(0, 2_600.0, 900.0, 900.0, 1_000.0))).solids()

        assertValid(original)
        assertValid(inverted)
        assertEquals(original.vertices(), inverted.vertices())
        assertEquals(original.sixVolume(), inverted.sixVolume())
    }

    @Test
    fun `MET-009 escalar y elevar la planta transforma el volumen de forma exacta`() {
        fun volume(factor: Int, elevation: Double): Bim3ExactGeometry.Rational {
            val source = testDocument(
                listOf(
                    TestWall(0.0, 0.0, 2_000.0 * factor, 0.0, 100.0 * factor, 1_400.0 * factor),
                    TestWall(0.0, 0.0, 0.0, 1_500.0 * factor, 200.0 * factor, 1_400.0 * factor)
                ),
                listOf(TestOpening(0, 500.0 * factor, 600.0 * factor, 300.0 * factor, 800.0 * factor))
            )
            val document = BimCommandProcessor.execute(
                source, BimCommand.PutLevel(source.levels().single().copy(elevationMm = elevation))
            ).document
            val result = document.solids()
            assertValid(result)
            return result.sixVolume()
        }
        // Unión de 2000x100 y 1500x200 (solape 100x50), menos el hueco 600x800x100.
        val base = (200_000L + 300_000 - 5_000) * 1_400 - 600L * 800 * 100

        assertEquals(six(base), volume(1, 0.0))
        assertEquals(six(base), volume(1, -12_345.5))
        assertEquals(six(base * 27), volume(3, 7_000.0))
    }

    @Test
    fun `W-006 y W-014 el orden de entrada no cambia solidos identidades ni diagnosticos`() {
        val oblique = listOf(
            TestWall(0.0, 0.0, 3_000.0, 500.0, thickness = 200.0),
            TestWall(0.0, 0.0, -1_000.0, 2_500.0, thickness = 120.0),
            TestWall(0.0, 0.0, -2_000.0, -700.0, thickness = 350.0, height = 1_500.0)
        )
        val openings = listOf(
            TestOpening(0, 800.0, 600.0, 900.0, 1_000.0),
            TestOpening(1, 700.0, 500.0, 0.0, 2_100.0)
        )
        val document = testDocument(oblique, openings)

        val first = document.solids()
        assertValid(first)
        assertEquals(first, document.reinserted().solids())
    }

    @Test
    fun `W-007 extremos coincidentes con nodos distintos no se conectan`() {
        val source = BimDocument.empty()
        val level = source.levels().single().id
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0), BimPoint2(1_000.0, 0.0), BimPoint2(1_000.0, 900.0)
        ).mapIndexed { i, point -> BimNode(BimNodeId("n$i"), level, point) }
        val walls = listOf(0 to 1, 2 to 3).mapIndexed { i, (a, b) ->
            BimCommand.PutWall(BimWall(BimWallId("w$i"), nodes[a].id, nodes[b].id, level, 0.0, 100.0, 2_800.0))
        }

        rejected("WALL_INTERSECTION_NOT_SHARED") {
            BimCommandProcessor.execute(source, BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls))
        }
    }

    @Test
    fun `W-009 base negativa y base elevada comparten nodo sin volumen inventado`() {
        val result = testDocument(
            listOf(
                TestWall(0.0, 0.0, 1_000.0, 0.0, height = 1_000.0, base = -500.0),
                TestWall(0.0, 0.0, -1_000.0, 0.0, height = 1_000.0, base = 250.0)
            )
        ).solids()

        assertValid(result)
        assertEquals(1, result.bodies.size)
        assertEquals(six(2L * 1_000 * 100 * 1_000), result.sixVolume())
    }

    @Test
    fun `W-011 final contra lateral sin nodo se informa y no se suelda`() {
        val main = TestWall(0.0, 0.0, 4_000.0, 0.0)
        val touching = testDocument(listOf(main, TestWall(2_000.0, 50.0, 2_000.0, 1_050.0))).solids()
        assertValid(touching)
        assertEquals(2, touching.bodies.size)
        assertEquals(listOf("SOLID_BODY_FACE_CONTACT"), codes(touching))

        val overlapping = Bim3WallKernel.derive(
            testDocument(listOf(main, TestWall(2_000.0, 20.0, 2_000.0, 1_020.0)))
        )
        assertEquals(Bim3DerivationQuality.INVALID, overlapping.quality)
        assertEquals(listOf("DISCONNECTED_GROUP_OVERLAP"), overlapping.diagnostics.map { it.code })
    }

    @Test
    fun `W-012 degeneraciones se rechazan en el documento`() {
        val wall = TestWall(0.0, 0.0, 1_000.0, 0.0)
        rejected("WALL_AXIS_INVALID") { testDocument(listOf(wall.copy(x1 = 0.0))) }
        for (value in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            rejected("WALL_THICKNESS_INVALID") { testDocument(listOf(wall.copy(thickness = value))) }
            rejected("WALL_HEIGHT_INVALID") { testDocument(listOf(wall.copy(height = value))) }
        }
        assertFailsWith<IllegalArgumentException> { BimPoint2(Double.NaN, 0.0) }
    }

    @Test
    fun `Z-005 cruce en planta con cotas disjuntas no une volumenes`() {
        val result = testDocument(
            listOf(
                TestWall(0.0, 0.0, 4_000.0, 0.0, height = 1_000.0),
                TestWall(2_000.0, -2_000.0, 2_000.0, 2_000.0, height = 1_000.0, base = 1_500.0)
            )
        ).solids()

        assertValid(result)
        assertEquals(2, result.bodies.size)
        assertTrue(result.diagnostics.isEmpty(), result.report())
        assertEquals(six(2L * 4_000 * 100 * 1_000), result.sixVolume())
    }

    @Test
    fun `Z-011 cotas decimales distintas que coinciden en Double invalidan`() {
        val source = testDocument(
            listOf(
                TestWall(0.0, 0.0, 1_000.0, 0.0),
                TestWall(0.0, 5_000.0, 1_000.0, 5_000.0, base = 1e-20)
            )
        )
        val level = source.levels().single()
        val document = BimCommandProcessor.execute(
            source, BimCommand.PutLevel(level.copy(elevationMm = 1_000.0))
        ).document

        val result = document.solids()

        assertEquals(Bim3DerivationQuality.INVALID, result.quality, result.report())
        assertTrue("Z_BOUNDARY_NOT_REPRESENTABLE" in Bim3WallKernel.derive(document).diagnostics.map { it.code })
        assertTrue(result.bodies.none { it.isClosedManifold || it.doubleMesh() != null })
    }

    @Test
    fun `O-002 un paso corta desde la base sin inventar alfeizar`() {
        val source = testDocument(listOf(TestWall(0.0, 0.0, 4_000.0, 0.0)))
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.PutOpening(
                BimOpening(
                    BimOpeningId("passage"), source.walls().single().id, BimOpeningType.PASSAGE,
                    1_000.0, 900.0, BimSillHeight.Defined(0.0), 2_100.0
                )
            )
        ).document

        val result = document.solids()

        assertValid(result)
        assertEquals(six((4_000L * 2_800 - 900 * 2_100) * 100), result.sixVolume())
    }

    @Test
    fun `O-003 la ventana se mide desde la base real del muro`() {
        val source = testDocument(
            listOf(TestWall(0.0, 0.0, 4_000.0, 0.0, base = -200.0)),
            listOf(TestOpening(0, 1_000.0, 900.0, 900.0, 1_000.0))
        )
        val document = BimCommandProcessor.execute(
            source, BimCommand.PutLevel(source.levels().single().copy(elevationMm = 3_000.0))
        ).document

        assertEquals(
            listOf(2_800.0 to 3_700.0, 3_700.0 to 4_700.0, 4_700.0 to 5_600.0),
            Bim3WallKernel.derive(document).bands.map { it.interval.bottomMm to it.interval.topMm }
        )
        val result = document.solids()
        assertValid(result)
        assertEquals(six((4_000L * 2_800 - 900 * 1_000) * 100), result.sixVolume())
    }

    @Test
    fun `O-005 limites horizontales exactos en decimal y sin recorte`() {
        fun document(length: Double, offset: Double, width: Double) = testDocument(
            listOf(TestWall(0.0, 0.0, length, 0.0)),
            listOf(TestOpening(0, offset, width, 500.0, 1_000.0))
        )
        assertValid(document(4_000.0, 0.0, 900.0).solids())
        assertValid(document(4_000.0, 3_100.0, 900.0).solids())
        // En Double 1024.4 + 48.9 > 1073.3; en decimal termina justo en el extremo.
        assertValid(document(1_073.3, 1_024.4, 48.9).solids())
        rejected("OPENING_OUTSIDE_HOST") { document(4_000.0, 3_100.0001, 900.0) }
        rejected("OPENING_OFFSET_INVALID") { document(4_000.0, -0.0001, 900.0) }
    }

    @Test
    fun `O-006 limites verticales sin tolerancia`() {
        fun document(sill: Double, height: Double) = testDocument(
            listOf(TestWall(0.0, 0.0, 4_000.0, 0.0)),
            listOf(TestOpening(0, 1_000.0, 900.0, sill, height))
        )
        assertValid(document(0.0, 1_000.0).solids())
        assertValid(document(800.0, 2_000.0).solids())
        rejected("OPENING_TOP_OUTSIDE_HOST") { document(800.0, 2_000.0001) }
        rejected("OPENING_SILL_INVALID") { document(-0.0001, 1_000.0) }
    }

    @Test
    fun `O-007 hueco antes justo y dentro de la zona de encuentro`() {
        val walls = listOf(
            TestWall(0.0, 0.0, 4_000.0, 0.0),
            TestWall(4_000.0, 0.0, 4_000.0, 3_000.0)
        )
        val union = 697_500L * 2_800
        // fin del hueco, área realmente retirada en planta, ocluido
        for ((end, removed, occluded) in listOf(
            Triple(3_900.0, 90_000L, false),
            Triple(3_950.0, 90_000L, false),
            Triple(4_000.0, 87_500L, true)
        )) {
            val document = testDocument(walls, listOf(TestOpening(0, end - 900.0, 900.0, 0.0, 2_100.0)))
            val result = document.solids()

            assertValid(result)
            assertEquals(six(union - removed * 2_100), result.sixVolume(), "fin $end")
            assertEquals(
                occluded,
                Bim3WallKernel.derive(document).diagnostics.any { it.code == "OPENING_PARTIALLY_OCCLUDED" },
                "fin $end"
            )
        }
    }

    @Test
    fun `O-011 cambiar muro o nodo revalida los huecos sin moverlos`() {
        val document = testDocument(
            listOf(TestWall(0.0, 0.0, 4_000.0, 0.0)),
            listOf(TestOpening(0, 3_000.0, 900.0, 900.0, 1_200.0))
        )
        val wall = document.walls().single()
        val end = document.node(wall.endNodeId)!!

        rejected("OPENING_TOP_OUTSIDE_HOST") {
            BimCommandProcessor.execute(document, BimCommand.PutWall(wall.copy(heightMm = 2_000.0)))
        }
        rejected("OPENING_OUTSIDE_HOST") {
            BimCommandProcessor.execute(
                document, BimCommand.PutNode(end.copy(position = BimPoint2(3_899.0, 0.0)))
            )
        }
        val opening = document.openings().single()
        val changed = BimCommandProcessor.execute(
            document, BimCommand.PutWall(wall.copy(baseOffsetMm = 100.0, thicknessMm = 250.0))
        ).document
        assertEquals(opening, changed.openings().single())
        assertValid(changed.solids())
    }

    @Test
    fun `O-018 y O-019 un UNSET solapado se conserva y no admite huecos nuevos`() {
        val source = testDocument(listOf(TestWall(0.0, 0.0, 5_000.0, 0.0, id = "host")))
        fun opening(id: String, sill: BimSillHeight) = BimOpening(
            BimOpeningId(id), BimWallId("host"), BimOpeningType.WINDOW, 900.0, 600.0, sill, 1_000.0
        )
        val both = listOf(
            opening("legacy", BimSillHeight.Unset), opening("new", BimSillHeight.Defined(1_500.0))
        )
        val loaded = BimDocument(
            source.id, source.name, source.revision,
            source.levels().associateBy { it.id }, source.nodes().associateBy { it.id },
            source.walls().associateBy { it.id }, both.associateBy { it.id },
            emptyMap(), emptyMap(), emptyMap()
        )

        assertEquals(both.toSet(), loaded.openings().toSet())
        assertEquals(
            listOf("OPENING_SILL_UNSET", "OPENING_UNSET_CONFLICT"),
            BimDocumentValidator.validate(loaded).map { it.code }
        )
        assertEquals(Bim3DerivationQuality.DEGRADED, Bim3WallKernel.derive(loaded).quality)
        rejected("OPENING_UNSET_CONFLICT") {
            BimCommandProcessor.execute(
                loaded, BimCommand.PutOpening(opening("third", BimSillHeight.Defined(100.0)).copy(heightMm = 200.0))
            )
        }
        rejected("OPENING_UNSET_CONFLICT") {
            BimCommandProcessor.execute(loaded, BimCommand.PutOpening(both[1].copy(widthMm = 500.0)))
        }
        // Un cambio ajeno al conflicto y su resolución explícita siguen permitidos.
        val wall = loaded.walls().single()
        BimCommandProcessor.execute(loaded, BimCommand.PutWall(wall.copy(thicknessMm = 150.0)))
        BimCommandProcessor.execute(loaded, BimCommand.RemoveOpening(BimOpeningId("legacy")))
    }

    @Test
    fun `O-008 solape longitudinal parcial con intervalos verticales disjuntos`() {
        val result = testDocument(
            listOf(TestWall(0.0, 0.0, 4_000.0, 0.0)),
            listOf(TestOpening(0, 500.0, 500.0, 0.0, 1_000.0), TestOpening(0, 800.0, 500.0, 1_200.0, 400.0))
        ).solids()

        assertValid(result)
        assertEquals(six((4_000L * 2_800 - 500 * 1_000 - 500 * 400) * 100), result.sixVolume())
    }

    @Test
    fun `O-006 el encaje usa el decimal de origen cuando existe`() {
        val source = testDocument(listOf(TestWall(0.0, 0.0, 4_000.0, 0.0, height = 2_300.0, id = "host")))
        val opening = BimOpening(
            BimOpeningId("o"), BimWallId("host"), BimOpeningType.WINDOW,
            500.0, 500.0, BimSillHeight.Defined(0.0), 2_300.0
        )
        fun source(id: String, parameter: String, decimal: String) = BimCommand.PutParameterProvenance(
            BimParameterProvenance(id, parameter, BimNumericOrigin.MANUAL, decimal)
        )
        // Ambos literales redondean a 2300.0; solo el decimal de origen distingue el exceso.
        rejected("OPENING_TOP_OUTSIDE_HOST") {
            BimCommandProcessor.execute(
                source,
                BimCommand.Batch(listOf(
                    BimCommand.PutOpening(opening),
                    source("host", BimNumericParameterIds.WALL_HEIGHT, "2300.0000000000000000001"),
                    source("o", BimNumericParameterIds.OPENING_HEIGHT, "2300.000000000000000005")
                ))
            )
        }
    }

    @Test
    fun `W-012 altura de muro no finita con huecos se rechaza con diagnostico`() {
        for (height in listOf(Double.NaN, Double.POSITIVE_INFINITY)) {
            rejected("WALL_HEIGHT_INVALID") {
                testDocument(
                    listOf(TestWall(0.0, 0.0, 4_000.0, 0.0, height = height)),
                    listOf(TestOpening(0, 500.0, 500.0, 0.0, 1_000.0))
                )
            }
        }
    }

    @Test
    fun `T-012 si tampoco deriva cada perfil el grupo queda INVALID sin fallback`() {
        val failing = object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
            override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> =
                throw Bim3OverlayFailure("synthetic profile failure")
        }
        val planar = Bim3WallKernel.derive(testDocument(listOf(TestWall(0.0, 0.0, 1_000.0, 0.0))), failing)
        val solids = Bim3WallSolidKernel.derive(planar)

        assertEquals(Bim3DerivationQuality.INVALID, planar.quality)
        assertTrue(planar.diagnosticPrisms.isEmpty() && planar.bands.all { it.cells.isEmpty() })
        assertEquals(Bim3DerivationQuality.INVALID, solids.quality)
        assertTrue(solids.bodies.isEmpty())
    }

    @Test
    fun `SOL-002 recinto cerrado conserva el anillo interior`() {
        val result = testDocument(
            listOf(
                TestWall(0.0, 0.0, 4_000.0, 0.0),
                TestWall(4_000.0, 0.0, 4_000.0, 4_000.0),
                TestWall(4_000.0, 4_000.0, 0.0, 4_000.0),
                TestWall(0.0, 4_000.0, 0.0, 0.0)
            )
        ).solids()

        assertValid(result)
        assertTrue(result.bodies.single().faces.any { it.kind == Bim3SolidFaceKind.VERTICAL_INNER })
        // Extremos perpendiculares, sin ingletes (contrato): cada esquina deja
        // sin material un cuadrado exterior de 50 x 50 mm.
        assertEquals(six((4 * 400_000L - 4 * 2_500L) * 2_800), result.sixVolume())
    }
}
