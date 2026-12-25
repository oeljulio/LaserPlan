package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.bim.derivation.BimDerivationCoordinator
import com.personal.laserplan.geometry.bim.derivation.BimDerivationDisposition
import com.personal.laserplan.geometry.bim.derivation.BimDerivationPurpose
import com.personal.laserplan.geometry.bim.derivation.BimDerivationState
import com.personal.laserplan.geometry.bim.derivation.BimDerivationUnavailability
import com.personal.laserplan.geometry.bim.derivation.BimDerivationUsability
import com.personal.laserplan.geometry.bim.derivation.BimPublicationException
import com.personal.laserplan.geometry.bim.derivation.ProbeEvaluator
import com.personal.laserplan.geometry.bim.derivation.bandsView
import com.personal.laserplan.geometry.bim.derivation.derive
import com.personal.laserplan.geometry.bim.derivation.failingUnion
import com.personal.laserplan.geometry.bim.derivation.groundPlan
import com.personal.laserplan.geometry.bim.derivation.height
import com.personal.laserplan.geometry.bim.derivation.renameGround
import com.personal.laserplan.geometry.bim.derivation.requireBands
import com.personal.laserplan.geometry.bim.derivation.solidsQuery
import com.personal.laserplan.geometry.bim.derivation.thickness
import com.personal.laserplan.geometry.bim.derivation.upperPlan
import com.personal.laserplan.geometry.bim.derivation.BimDerivationFixtures as F
import com.personal.laserplan.geometry.jts.Bim3OverlayFailure
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.BimJtsRegion
import com.personal.laserplan.geometry.jts.BimJtsWallProfile
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import java.math.BigInteger
import kotlin.math.hypot
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Corpus de aceptación versionado de `docs/BIM_GEOMETRY_ACCEPTANCE_MATRIX.md`
 * para el kernel de muros. Unidades: mm, mm² y mm³.
 *
 * Configuración registrada: [ALGORITHM_VERSION] del kernel, [JTS_VERSION] y
 * comparación exacta (sin tolerancia); [Bim3AcceptanceCorpusTest] falla si la
 * configuración real difiere. Los resultados esperados se calculan a mano a
 * partir de rectángulos (eje ± espesor/2, extremos perpendiculares), nunca a
 * partir de la salida del kernel. Cambiar un parámetro o un resultado esperado
 * exige subir [VERSION].
 */
internal object Bim3AcceptanceCases {
    const val VERSION = 7
    const val ALGORITHM_VERSION = 2
    const val JTS_VERSION = "1.20.0"

    /**
     * Caso ejecutable; [rows] son las filas de la matriz que demuestra. Sin filas
     * es evidencia complementaria o parcial y no aprueba ningún criterio.
     */
    class Case(val id: String, val rows: List<String>, val oracle: String, val verify: () -> Unit) {
        override fun toString() = id
    }

    /** Parámetros y resultado esperado de una derivación; un campo nulo no se exige. */
    private data class Solid(
        val walls: List<TestWall>,
        val openings: List<TestOpening> = emptyList(),
        val elevationMm: Double = 0.0,
        val quality: Bim3DerivationQuality? = Bim3DerivationQuality.VALID,
        val volumeMm3: Long? = null,
        val bodies: Int? = null,
        val bands: List<Pair<Double, Double>>? = null,
        /** Lista exacta de diagnósticos del sólido. */
        val solidCodes: List<String>? = null,
        /** Lista exacta de diagnósticos de la partición. */
        val planarCodes: List<String>? = null,
        /** Diagnósticos de partición que deben figurar, entre otros posibles. */
        val planarIncludes: List<String> = emptyList(),
        /** Área por conjunto exacto de contribuyentes, en la única banda. */
        val areas: Map<String, Double>? = null,
        /** Suma de longitudes de las caras verticales: perímetro de la unión. */
        val lateralPerimeterMm: Double? = null
    )

    private fun document(spec: Solid): BimDocument {
        val source = testDocument(spec.walls, spec.openings)
        if (spec.elevationMm == 0.0) return source
        return BimCommandProcessor.execute(
            source, BimCommand.PutLevel(source.levels().single().copy(elevationMm = spec.elevationMm))
        ).document
    }

    private fun check(spec: Solid) {
        val document = document(spec)
        val planar = Bim3WallKernel.derive(document)
        val result = Bim3WallSolidKernel.derive(planar)
        val report = result.report()

        assertTrue(!planar.isValidForQuantities, "Las cantidades BIM están deshabilitadas.")
        spec.quality?.let { assertEquals(it, result.quality, report) }
        if (spec.quality == Bim3DerivationQuality.VALID) {
            assertTrue(result.bodies.isNotEmpty() && result.bodies.all { it.isClosedManifold }, report)
        }
        spec.volumeMm3?.let { assertEquals(six(it), result.sixVolume(), report) }
        spec.bodies?.let { assertEquals(it, result.bodies.size, report) }
        spec.bands?.let { expected ->
            assertEquals(expected, planar.bands.map { it.interval.bottomMm to it.interval.topMm })
        }
        spec.solidCodes?.let { assertEquals(it, result.diagnostics.map { d -> d.code }, report) }
        spec.planarCodes?.let { assertEquals(it, planar.diagnostics.map { d -> d.code }) }
        for (code in spec.planarIncludes) {
            assertTrue(planar.diagnostics.any { it.code == code }, "$code en ${planar.diagnostics}")
        }
        spec.areas?.let { expected ->
            val actual = planar.bands.single().cells
                .groupBy { cell -> cell.contributingWallIds.joinToString("+") { it.value } }
                .mapValues { (_, cells) -> cells.sumOf { it.areaMm2 } }
            assertEquals(expected, actual)
        }
        spec.lateralPerimeterMm?.let { expected ->
            val lateral = result.bodies.flatMap { it.faces }.filter {
                it.kind == Bim3SolidFaceKind.VERTICAL_OUTER || it.kind == Bim3SolidFaceKind.VERTICAL_INNER
            }.sumOf {
                hypot(it.outerLoop[1].xMm - it.outerLoop[0].xMm, it.outerLoop[1].yMm - it.outerLoop[0].yMm)
            }
            assertEquals(expected, lateral)
        }
        // La derivación no muta el documento.
        assertEquals(document.walls(), document(spec).walls())
    }

    private fun six(volume: Long) =
        Bim3ExactGeometry.Rational.of(BigInteger.valueOf(volume) * BigInteger.valueOf(6))

    private fun rejected(code: String, block: () -> Unit) {
        val failure = assertFailsWith<BimModelException> { block() }
        assertTrue(code in failure.message.orEmpty(), failure.message)
    }

    /** Mismo documento con las colecciones insertadas en orden inverso. */
    private fun BimDocument.reinserted() = BimDocument(
        id, name, revision,
        levels().reversed().associateBy { it.id }, nodes().reversed().associateBy { it.id },
        walls().reversed().associateBy { it.id }, openings().reversed().associateBy { it.id },
        spaces().associateBy { it.id }, documentation().associateBy { it.id },
        draftingItems().associateBy { it.id }
    )

    /** Documento tal como lo carga el codec: admite huecos `UNSET` sin pasar por comandos. */
    private fun loadedWith(source: BimDocument, openings: List<BimOpening>) = BimDocument(
        source.id, source.name, source.revision,
        source.levels().associateBy { it.id }, source.nodes().associateBy { it.id },
        source.walls().associateBy { it.id }, openings.associateBy { it.id },
        emptyMap(), emptyMap(), emptyMap()
    )

    private fun BimDocument.vertices() = solids().bodies.flatMap { body ->
        body.faces.flatMap { face -> (listOf(face.outerLoop) + face.innerLoops).flatten() }
    }.map { it.exactXY to it.zMm }.toSet()

    private fun window(
        id: String, offset: Double, width: Double, sill: BimSillHeight, height: Double,
        type: BimOpeningType = BimOpeningType.WINDOW, wall: String = "host"
    ) = BimOpening(BimOpeningId(id), BimWallId(wall), type, offset, width, sill, height)

    private fun hostDocument(length: Double = 4_000.0) =
        testDocument(listOf(TestWall(0.0, 0.0, length, 0.0, id = "host")))

    private fun BimDocument.with(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /* Geometrías compartidas por varios casos. */
    private val single = listOf(TestWall(0.0, 0.0, 4_000.0, 0.0))
    private val lWalls = listOf(
        TestWall(0.0, 0.0, 4_000.0, 0.0, id = "a"), TestWall(4_000.0, 0.0, 4_000.0, 3_000.0, id = "b")
    )
    private val halves = listOf(
        TestWall(0.0, 0.0, 2_000.0, 0.0, id = "a"), TestWall(2_000.0, 0.0, 4_000.0, 0.0, id = "b")
    )
    private val tWalls = halves + TestWall(2_000.0, 0.0, 2_000.0, 3_000.0, id = "c")
    private val crossWalls = halves + TestWall(2_000.0, 0.0, 2_000.0, 1_500.0, id = "c") +
        TestWall(2_000.0, 0.0, 2_000.0, -1_500.0, id = "d")
    private val tSpec = Solid(
        tWalls, volumeMm3 = 695_000L * 2_800, bodies = 1, lateralPerimeterMm = 14_100.0,
        areas = mapOf("a" to 197_500.0, "b" to 197_500.0, "c" to 295_000.0, "a+c" to 2_500.0, "b+c" to 2_500.0)
    )
    private val crossSpec = Solid(
        crossWalls, volumeMm3 = 690_000L * 2_800, bodies = 1, lateralPerimeterMm = 14_000.0,
        areas = mapOf(
            "a" to 195_000.0, "b" to 195_000.0, "c" to 145_000.0, "d" to 145_000.0,
            "a+c" to 2_500.0, "a+d" to 2_500.0, "b+c" to 2_500.0, "b+d" to 2_500.0
        )
    )
    private val oblique = listOf(
        TestWall(0.0, 0.0, 3_000.0, 500.0, thickness = 200.0),
        TestWall(0.0, 0.0, -1_000.0, 2_500.0, thickness = 120.0),
        TestWall(0.0, 0.0, -2_000.0, -700.0, thickness = 350.0, height = 1_500.0)
    )
    private val obliqueOpenings = listOf(
        TestOpening(0, 800.0, 600.0, 900.0, 1_000.0), TestOpening(1, 700.0, 500.0, 0.0, 2_100.0)
    )
    private val interfaceSpec = Solid(
        listOf(
            TestWall(0.0, 50.0, 50.0, 50.0, height = 10.0),
            TestWall(50.0, 50.0, 100.0, 50.0, height = 10.0),
            TestWall(50.0, 50.0, 100.0, 50.0, height = 10.0, base = 10.0),
            TestWall(100.0, 50.0, 150.0, 50.0, height = 10.0, base = 10.0)
        ),
        volumeMm3 = 200_000, bodies = 1
    )
    private val narrowSpec = Solid(
        listOf(
            TestWall(0.0, 0.0, 100.0, 0.0, height = 1_000.0),
            TestWall(0.0, 0.0, 0.0, 100.0, height = 1_000.1),
            TestWall(0.0, 0.0, -100.0, 0.0, height = 2_000.0)
        ),
        quality = null,
        bands = listOf(0.0 to 1_000.0, 1_000.0 to 1_000.1, 1_000.1 to 2_000.0),
        planarIncludes = listOf("Z_BAND_BELOW_MIN_FEATURE")
    )
    private val occlusionSpec = Solid(
        listOf(
            TestWall(0.0, 50.0, 1_000.0, 50.0, id = "host"),
            TestWall(500.0, 51.0, 500.0, 501.0, id = "other")
        ),
        listOf(TestOpening(0, 400.0, 200.0, 0.0, 2_800.0)),
        quality = null, planarCodes = listOf("OPENING_PARTIALLY_OCCLUDED")
    )

    private val cases = ArrayList<Case>()

    private fun case(id: String, vararg rows: String, oracle: String, verify: () -> Unit) {
        cases += Case(id, rows.toList(), oracle, verify)
    }

    private fun solid(id: String, vararg rows: String, oracle: String, spec: Solid) {
        cases += Case(id, rows.toList(), oracle) { check(spec) }
    }

    private fun walls() {
        for ((name, wall, length) in listOf(
            Triple("horizontal-corto", TestWall(0.0, 0.0, 10.0, 0.0, thickness = 200.0), 10L),
            Triple("vertical-largo", TestWall(0.0, 0.0, 0.0, 1_000_000.0, thickness = 200.0), 1_000_000L),
            Triple("diagonal-corto", TestWall(0.0, 0.0, 30.0, 40.0, thickness = 200.0), 50L),
            Triple("diagonal-largo", TestWall(0.0, 0.0, -600_000.0, 800_000.0, thickness = 200.0), 1_000_000L)
        )) {
            solid(
                "W-001/$name", "W-001", "SOL-001", oracle = "longitud 3-4-5 entera × espesor × altura",
                spec = Solid(listOf(wall), volumeMm3 = length * 200 * 2_800, bodies = 1)
            )
        }
        case("W-001/seis-caras", "W-001", "SOL-001", oracle = "un prisma rectangular tiene seis caras") {
            val faces = testDocument(single).solids().bodies.single().faces
            assertEquals(6, faces.size)
        }
        case("W-002/inversion", "W-002", oracle = "offset invertido = L - offset - ancho; mismos vértices") {
            val walls = listOf(
                TestWall(0.0, 0.0, 4_000.0, 0.0),
                TestWall(4_000.0, 0.0, 4_000.0, 3_000.0, thickness = 200.0),
                TestWall(0.0, 0.0, -3_000.0, -4_000.0, thickness = 120.0)
            )
            val reversed = walls.map { it.copy(x0 = it.x1, y0 = it.y1, x1 = it.x0, y1 = it.y0) }
            val original = testDocument(walls, listOf(TestOpening(0, 500.0, 900.0, 900.0, 1_000.0)))
            val inverted = testDocument(reversed, listOf(TestOpening(0, 2_600.0, 900.0, 900.0, 1_000.0)))

            assertEquals(Bim3DerivationQuality.VALID, original.solids().quality)
            assertEquals(Bim3DerivationQuality.VALID, inverted.solids().quality)
            assertEquals(original.vertices(), inverted.vertices())
            assertEquals(original.solids().sixVolume(), inverted.solids().sixVolume())
        }
        solid(
            "W-003/ele", "W-003", oracle = "inglete: 400000 + 300000 sin solape",
            spec = Solid(
                lWalls, volumeMm3 = 700_000L * 2_800, bodies = 1,
                areas = mapOf("a" to 400_000.0, "b" to 300_000.0)
            )
        )
        solid(
            "W-004/te", "W-004", "W-016", "SRC-008",
            oracle = "atribución por celda y perímetro de la unión; sin caras interiores", spec = tSpec
        )
        solid(
            "W-005/cruz", "W-005", "W-017", "SRC-008", "SRC-011",
            oracle = "cuatro brazos; 690000 mm² sin doble conteo", spec = crossSpec
        )
        case("W-016/un-grupo", "W-016", "W-017", oracle = "un grupo y un componente conectados por IDs") {
            for (walls in listOf(tWalls, crossWalls)) {
                val planar = Bim3WallKernel.derive(testDocument(walls))
                assertEquals(1, planar.bands.single().cells.map { it.topologyGroupId }.distinct().size)
                assertEquals(1, planar.connectedComponents.size)
            }
        }
        case("W-006/permutacion", "W-006", "W-014", "SOL-007", oracle = "metamórfico: orden de inserción") {
            val document = testDocument(oblique, obliqueOpenings)
            val first = document.solids()
            assertEquals(Bim3DerivationQuality.VALID, first.quality, first.report())
            assertEquals(first, document.reinserted().solids())
        }
        case("W-007/nodos-distintos", "W-007", oracle = "coincidir en coordenadas no conecta") {
            val source = BimDocument.empty()
            val level = source.levels().single().id
            val nodes = listOf(
                BimPoint2(0.0, 0.0), BimPoint2(1_000.0, 0.0), BimPoint2(1_000.0, 0.0), BimPoint2(1_000.0, 900.0)
            ).mapIndexed { i, point -> BimNode(BimNodeId("n$i"), level, point) }
            val walls = listOf(0 to 1, 2 to 3).mapIndexed { i, (a, b) ->
                BimCommand.PutWall(BimWall(BimWallId("w$i"), nodes[a].id, nodes[b].id, level, 0.0, 100.0, 2_800.0))
            }
            rejected("WALL_INTERSECTION_NOT_SHARED") {
                source.with(BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls))
            }
        }
        solid(
            "W-008/espesores", "W-008", oracle = "inglete: 400000 + 900000 sin solape",
            spec = Solid(
                listOf(lWalls[0], lWalls[1].copy(thickness = 300.0)),
                volumeMm3 = 1_300_000L * 2_800,
                areas = mapOf("a" to 400_000.0, "b" to 900_000.0)
            )
        )
        solid(
            "W-009/bases", "W-009", oracle = "dos prismas 1000×100×1000 sin solape",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, 1_000.0, 0.0, height = 1_000.0, base = -500.0),
                    TestWall(0.0, 0.0, -1_000.0, 0.0, height = 1_000.0, base = 250.0)
                ),
                volumeMm3 = 200_000_000, bodies = 1,
                bands = listOf(-500.0 to 250.0, 250.0 to 500.0, 500.0 to 1_250.0)
            )
        )
        solid(
            "W-010/alturas", "W-010", oracle = "400000×2800 + 300000×1500 - 2500×1500",
            spec = Solid(
                listOf(lWalls[0], lWalls[1].copy(height = 1_500.0)),
                volumeMm3 = 1_566_250_000, bodies = 1, bands = listOf(0.0 to 1_500.0, 1_500.0 to 2_800.0)
            )
        )
        solid(
            "W-011/contacto-lateral", "W-011", oracle = "cara con cara: dos cuerpos, sin soldar",
            spec = Solid(
                single + TestWall(2_000.0, 50.0, 2_000.0, 1_050.0),
                volumeMm3 = 1_400_000_000, bodies = 2, solidCodes = listOf("SOLID_BODY_FACE_CONTACT")
            )
        )
        solid(
            "W-011/solape-lateral", "W-011", oracle = "penetra 30 mm en el muro sin nodo",
            spec = Solid(
                single + TestWall(2_000.0, 20.0, 2_000.0, 1_020.0),
                quality = Bim3DerivationQuality.INVALID, planarCodes = listOf("DISCONNECTED_GROUP_OVERLAP")
            )
        )
        case("W-012/degeneraciones", "W-012", oracle = "rechazo semántico antes de derivar") {
            val wall = TestWall(0.0, 0.0, 1_000.0, 0.0)
            rejected("WALL_AXIS_INVALID") { testDocument(listOf(wall.copy(x1 = 0.0))) }
            for (value in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
                rejected("WALL_THICKNESS_INVALID") { testDocument(listOf(wall.copy(thickness = value))) }
                rejected("WALL_HEIGHT_INVALID") { testDocument(listOf(wall.copy(height = value))) }
            }
            assertFailsWith<IllegalArgumentException> { BimPoint2(Double.NaN, 0.0) }
            for (height in listOf(Double.NaN, Double.POSITIVE_INFINITY)) {
                rejected("WALL_HEIGHT_INVALID") {
                    testDocument(
                        listOf(wall.copy(height = height)), listOf(TestOpening(0, 100.0, 500.0, 0.0, 1_000.0))
                    )
                }
            }
        }
        solid(
            "W-013/separacion-una-decima", "W-013", oracle = "0,1 mm de separación: no se fusiona",
            spec = Solid(
                listOf(TestWall(0.0, 0.0, 1_000.0, 0.0), TestWall(1_000.1, 0.0, 2_000.1, 0.0)),
                volumeMm3 = 560_000_000, bodies = 2, solidCodes = emptyList()
            )
        )
        solid(
            "W-013/rasgo-un-milimetro", "W-013", oracle = "1 mm × 1 mm lejos del origen",
            spec = Solid(
                listOf(TestWall(1_999_999.0, 1_000.5, 2_000_000.0, 1_000.5, thickness = 1.0, id = "w")),
                volumeMm3 = 2_800, areas = mapOf("w" to 1.0)
            )
        )
        case("W-015/sin-nodo", "W-015", oracle = "T y cruz sin nodo compartido se rechazan") {
            for (other in listOf(
                TestWall(2_000.0, 0.0, 2_000.0, 3_000.0), TestWall(2_000.0, -2_000.0, 2_000.0, 2_000.0)
            )) {
                rejected("WALL_INTERSECTION_NOT_SHARED") { testDocument(single + other) }
            }
        }
        case("W-018/desconectados-solapados", "W-018", oracle = "volumen físico agregado indefinido: INVALID") {
            val document = testDocument(
                listOf(TestWall(0.0, 0.0, 1_000.0, 0.0), TestWall(0.0, 50.0, 1_000.0, 50.0))
            )
            val planar = Bim3WallKernel.derive(document)
            val solids = Bim3WallSolidKernel.derive(planar)

            assertEquals(listOf("DISCONNECTED_GROUP_OVERLAP"), planar.diagnostics.map { it.code })
            assertEquals(2, planar.connectedComponents.size)
            assertEquals(
                listOf(Bim3DerivationQuality.INVALID, Bim3DerivationQuality.INVALID),
                planar.groupQualities.map { it.quality }
            )
            assertEquals(Bim3DerivationQuality.INVALID, solids.quality)
            assertTrue(solids.bodies.none { it.isClosedManifold || it.doubleMesh() != null })
            assertTrue(!planar.isValidForQuantities)
        }
    }

    private fun bands() {
        solid(
            "Z-001/una-banda", "Z-001", oracle = "un solo intervalo",
            spec = Solid(single, volumeMm3 = 1_120_000_000, bands = listOf(0.0 to 2_800.0))
        )
        solid(
            "Z-002/bases-escalonadas", "Z-002", oracle = "cotas 0, 500, 1000, 1500",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, 1_000.0, 0.0, height = 1_000.0),
                    TestWall(0.0, 0.0, -1_000.0, 0.0, height = 1_000.0, base = 500.0)
                ),
                volumeMm3 = 200_000_000, bands = listOf(0.0 to 500.0, 500.0 to 1_000.0, 1_000.0 to 1_500.0)
            )
        )
        solid(
            "Z-003/coronaciones", "Z-003", oracle = "1000×100×(1000 + 2000)",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, 1_000.0, 0.0, height = 1_000.0),
                    TestWall(0.0, 0.0, -1_000.0, 0.0, height = 2_000.0)
                ),
                volumeMm3 = 300_000_000, bands = listOf(0.0 to 1_000.0, 1_000.0 to 2_000.0)
            )
        )
        solid(
            "Z-004/interfaz-de-area", "Z-004", oracle = "solape XY 50×50: un cuerpo sin volumen cero",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, -1_000.0, 0.0, height = 1_400.0),
                    TestWall(0.0, 0.0, 0.0, 1_000.0, height = 1_400.0, base = 1_400.0)
                ),
                volumeMm3 = 280_000_000, bodies = 1, bands = listOf(0.0 to 1_400.0, 1_400.0 to 2_800.0)
            )
        )
        solid(
            "Z-004/solo-arista", "Z-004", "SOL-004", oracle = "contacto de arista: dos cuerpos",
            spec = Solid(
                listOf(
                    TestWall(0.0, 50.0, 100.0, 50.0, height = 10.0),
                    TestWall(100.0, 50.0, 200.0, 50.0, height = 10.0, base = 10.0)
                ),
                volumeMm3 = 200_000, bodies = 2, solidCodes = listOf("SOLID_BODY_EDGE_CONTACT")
            )
        )
        solid(
            "Z-005/disjuntas", "Z-005", oracle = "cruce en planta sin solape Z: independientes",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, 4_000.0, 0.0, height = 1_000.0),
                    TestWall(2_000.0, -2_000.0, 2_000.0, 2_000.0, height = 1_000.0, base = 1_500.0)
                ),
                volumeMm3 = 800_000_000, bodies = 2, solidCodes = emptyList(), planarCodes = emptyList()
            )
        )
        solid("Z-006/banda-estrecha", "Z-006", "Z-009", oracle = "banda de 0,1 mm conservada", spec = narrowSpec)
        solid(
            "Z-007/cinco-bandas", "Z-007", oracle = "cotas críticas 0, 900, 1000, 2100, 2500, 3000",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, 4_000.0, 0.0, height = 3_000.0),
                    TestWall(0.0, 0.0, 0.0, 3_000.0, height = 1_500.0, base = 1_000.0)
                ),
                listOf(TestOpening(0, 500.0, 900.0, 900.0, 1_200.0)),
                quality = null,
                bands = listOf(
                    0.0 to 900.0, 900.0 to 1_000.0, 1_000.0 to 2_100.0, 2_100.0 to 2_500.0, 2_500.0 to 3_000.0
                )
            )
        )
        solid("Z-008/interfaz-interna", "Z-008", "SOL-003", oracle = "4 prismas de 50000 mm³", spec = interfaceSpec)
        solid(
            "Z-010/cotas-iguales", "Z-010", oracle = "0.1 + 0.2 + 2800 = 0.1 + 2800.2 en decimal",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, 1_000.0, 0.0, height = 2_800.0, base = 0.2),
                    TestWall(0.0, 5_000.0, 1_000.0, 5_000.0, height = 2_800.2)
                ),
                elevationMm = 0.1, quality = null, bands = listOf(0.1 to 0.3, 0.3 to 2_800.3)
            )
        )
        case("Z-011/no-representable", "Z-011", oracle = "1000 + 1e-20 se confunde con 1000 en Double") {
            val document = document(
                Solid(
                    listOf(
                        TestWall(0.0, 0.0, 1_000.0, 0.0),
                        TestWall(0.0, 5_000.0, 1_000.0, 5_000.0, base = 1e-20)
                    ),
                    elevationMm = 1_000.0
                )
            )
            val planar = Bim3WallKernel.derive(document)
            val solids = Bim3WallSolidKernel.derive(planar)

            assertTrue("Z_BOUNDARY_NOT_REPRESENTABLE" in planar.diagnostics.map { it.code })
            assertEquals(Bim3DerivationQuality.INVALID, solids.quality, solids.report())
            assertTrue(solids.bodies.none { it.isClosedManifold || it.doubleMesh() != null })
        }
    }

    private fun openings() {
        case("O-001/puertas", "O-001", oracle = "(4000×2800 - 600×1900 - 1200×2800)×100") {
            val document = hostDocument().with(
                BimCommand.Batch(
                    listOf(
                        window("narrow", 200.0, 600.0, BimSillHeight.Defined(0.0), 1_900.0, BimOpeningType.DOOR),
                        window("full", 1_500.0, 1_200.0, BimSillHeight.Defined(0.0), 2_800.0, BimOpeningType.DOOR)
                    ).map { BimCommand.PutOpening(it) }
                )
            )
            val result = document.solids()
            assertEquals(Bim3DerivationQuality.VALID, result.quality, result.report())
            assertEquals(six(670_000_000), result.sixVolume())
        }
        case("O-002/paso", "O-002", oracle = "(4000×2800 - 900×2100)×100") {
            val passage = window("p", 1_000.0, 900.0, BimSillHeight.Defined(0.0), 2_100.0, BimOpeningType.PASSAGE)
            val result = hostDocument().with(BimCommand.PutOpening(passage)).solids()
            assertEquals(Bim3DerivationQuality.VALID, result.quality, result.report())
            assertEquals(six(931_000_000), result.sixVolume())
        }
        solid(
            "O-003/base-negativa", "O-003", oracle = "zBase = 3000 - 200",
            spec = Solid(
                listOf(TestWall(0.0, 0.0, 4_000.0, 0.0, base = -200.0)),
                listOf(TestOpening(0, 1_000.0, 900.0, 900.0, 1_000.0)),
                elevationMm = 3_000.0, volumeMm3 = 1_030_000_000,
                bands = listOf(2_800.0 to 3_700.0, 3_700.0 to 4_700.0, 4_700.0 to 5_600.0)
            )
        )
        case("O-003/varios-niveles", "O-003", oracle = "cada muro usa la elevación de su nivel") {
            val source = BimDocument.empty()
            val lower = source.levels().single()
            val upper = BimLevel(BimLevelId("level-1"), "Nivel 1", 3_000.0, null)
            val commands = mutableListOf<BimCommand>(BimCommand.PutLevel(upper))
            for ((i, level) in listOf(lower, upper).withIndex()) {
                val start = BimNode(BimNodeId("s$i"), level.id, BimPoint2(0.0, 0.0))
                val end = BimNode(BimNodeId("e$i"), level.id, BimPoint2(4_000.0, 0.0))
                commands += BimCommand.PutNode(start)
                commands += BimCommand.PutNode(end)
                commands += BimCommand.PutWall(
                    BimWall(BimWallId("w$i"), start.id, end.id, level.id, 0.0, 100.0, 2_800.0)
                )
                commands += BimCommand.PutOpening(
                    window("o$i", 1_000.0, 900.0, BimSillHeight.Defined(900.0), 1_000.0, wall = "w$i")
                )
            }
            val document = source.with(BimCommand.Batch(commands))

            assertEquals(
                listOf(
                    0.0 to 900.0, 900.0 to 1_900.0, 1_900.0 to 2_800.0,
                    3_000.0 to 3_900.0, 3_900.0 to 4_900.0, 4_900.0 to 5_800.0
                ),
                Bim3WallKernel.derive(document).bands.map { it.interval.bottomMm to it.interval.topMm }
            )
            val result = document.solids()
            assertEquals(Bim3DerivationQuality.VALID, result.quality, result.report())
            assertEquals(six(2L * 1_030_000_000), result.sixVolume())
        }
        case("O-004/unset", "O-004", "T-010", oracle = "sin corte: 4000×100 = 400000 mm², con símbolo") {
            val legacy = window("legacy", 900.0, 600.0, BimSillHeight.Unset, 1_000.0)
            val loaded = loadedWith(hostDocument(), listOf(legacy))
            val planar = Bim3WallKernel.derive(loaded)
            val outcome = BimPlanProjector.project(loaded, loaded.levels().single().id)
            val mark = (outcome as BimProjectionOutcome.Success).projection.openings.single()

            assertEquals(legacy, loaded.openings().single())
            assertEquals(legacy.id, mark.openingId)
            assertEquals(BimSillHeight.Unset, mark.sillHeightMm)
            assertEquals(Bim3DerivationQuality.DEGRADED, planar.quality)
            assertEquals(listOf(400_000.0), planar.bands.single().cells.map { it.areaMm2 })
            assertTrue(planar.diagnostics.isNotEmpty())
            assertTrue(!planar.isValidForQuantities)
        }
        case("O-005/limites-horizontales", "O-005", oracle = "extremos en decimal, sin recorte") {
            fun at(length: Double, offset: Double, width: Double) = testDocument(
                listOf(TestWall(0.0, 0.0, length, 0.0)),
                listOf(TestOpening(0, offset, width, 500.0, 1_000.0))
            )
            for (document in listOf(
                at(4_000.0, 0.0, 900.0), at(4_000.0, 3_100.0, 900.0),
                // En Double 1024.4 + 48.9 > 1073.3; en decimal termina justo en el extremo.
                at(1_073.3, 1_024.4, 48.9)
            )) {
                assertEquals(Bim3DerivationQuality.VALID, document.solids().quality)
            }
            rejected("OPENING_OUTSIDE_HOST") { at(4_000.0, 3_100.0001, 900.0) }
            rejected("OPENING_OFFSET_INVALID") { at(4_000.0, -0.0001, 900.0) }
        }
        case("O-006/limites-verticales", "O-006", oracle = "coronación exacta admitida, exceso rechazado") {
            fun at(sill: Double, height: Double) = testDocument(
                single, listOf(TestOpening(0, 1_000.0, 900.0, sill, height))
            )
            assertEquals(Bim3DerivationQuality.VALID, at(0.0, 1_000.0).solids().quality)
            assertEquals(Bim3DerivationQuality.VALID, at(800.0, 2_000.0).solids().quality)
            rejected("OPENING_TOP_OUTSIDE_HOST") { at(800.0, 2_000.0001) }
            rejected("OPENING_SILL_INVALID") { at(-0.0001, 1_000.0) }
            // En Double 1.1 + 1.2 > 2.3; en decimal encaja exactamente.
            val exact = testDocument(
                listOf(TestWall(0.0, 0.0, 5_000.0, 0.0, height = 2.3)),
                listOf(TestOpening(0, 500.0, 500.0, 1.1, 1.2))
            )
            assertEquals(Bim3DerivationQuality.VALID, exact.solids().quality)
        }
        case("O-006/decimal-de-origen", "O-006", oracle = "solo el decimal de origen distingue el exceso") {
            val source = testDocument(listOf(TestWall(0.0, 0.0, 4_000.0, 0.0, height = 2_300.0, id = "host")))
            fun provenance(id: String, parameter: String, decimal: String) = BimCommand.PutParameterProvenance(
                BimParameterProvenance(id, parameter, BimNumericOrigin.MANUAL, decimal)
            )
            rejected("OPENING_TOP_OUTSIDE_HOST") {
                source.with(
                    BimCommand.Batch(
                        listOf(
                            BimCommand.PutOpening(window("o", 500.0, 500.0, BimSillHeight.Defined(0.0), 2_300.0)),
                            provenance("host", BimNumericParameterIds.WALL_HEIGHT, "2300.0000000000000000001"),
                            provenance("o", BimNumericParameterIds.OPENING_HEIGHT, "2300.000000000000000005")
                        )
                    )
                )
            }
        }
        // Un hueco que invade la zona del inglete deja la esquina con testero recto.
        for ((name, end, removed) in listOf(
            Triple("antes", 3_900.0, 90_000L), Triple("coincide", 3_950.0, 90_000L),
            Triple("atraviesa", 4_000.0, 87_500L)
        )) {
            val union = if (end == 4_000.0) 697_500L else 700_000L
            solid(
                "O-007/$name", "O-007", oracle = "unión menos la parte no ocluida, ×2100",
                spec = Solid(
                    lWalls, listOf(TestOpening(0, end - 900.0, 900.0, 0.0, 2_100.0)),
                    volumeMm3 = union * 2_800 - removed * 2_100,
                    planarCodes = if (end == 4_000.0) listOf("OPENING_PARTIALLY_OCCLUDED") else emptyList()
                )
            )
        }
        fun pair(first: TestOpening, second: TestOpening, volume: Long) =
            Solid(single, listOf(first, second), volumeMm3 = volume)
        val base = TestOpening(0, 500.0, 500.0, 0.0, 1_000.0)
        solid(
            "O-008/separados", "O-008", oracle = "(4000×2800 - 2×500×1000)×100",
            spec = pair(base, base.copy(offset = 2_000.0), 1_020_000_000)
        )
        solid(
            "O-008/tangentes", "O-008", "O-017", oracle = "borde vertical común: sin solape",
            spec = pair(base, base.copy(offset = 1_000.0), 1_020_000_000)
        )
        solid(
            "O-017/borde-horizontal", "O-017", oracle = "apilados: 500×(1000 + 500)",
            spec = pair(base, base.copy(sill = 1_000.0, height = 500.0), 1_045_000_000)
        )
        solid(
            "O-016/offsets-disjuntos", "O-016", oracle = "cotas solapadas, offsets disjuntos",
            spec = pair(base.copy(sill = 500.0), base.copy(offset = 2_000.0, sill = 1_000.0), 1_020_000_000)
        )
        solid(
            "O-015/cotas-disjuntas", "O-015", "O-008", oracle = "offsets solapados, cotas disjuntas",
            spec = pair(base, TestOpening(0, 800.0, 500.0, 1_200.0, 400.0), 1_050_000_000)
        )
        case("O-014/solape-de-area", "O-014", "O-008", oracle = "área positiva común: rechazo atómico") {
            val source = hostDocument().with(
                BimCommand.PutOpening(window("a", 500.0, 1_000.0, BimSillHeight.Defined(0.0), 1_000.0))
            )
            val before = source.openings()
            rejected("OPENINGS_OVERLAP") {
                source.with(
                    BimCommand.PutOpening(window("c", 1_200.0, 600.0, BimSillHeight.Defined(800.0), 800.0))
                )
            }
            assertEquals(before, source.openings())
        }
        case("O-009/anfitrion-compartido", "O-009", oracle = "200000 + 100000 - 2500 - (50000 - 2500)") {
            check(
                Solid(
                    listOf(
                        TestWall(0.0, 0.0, 2_000.0, 0.0, id = "host"),
                        TestWall(2_000.0, 0.0, 2_000.0, 1_000.0, id = "other")
                    ),
                    listOf(TestOpening(0, 1_500.0, 500.0, 0.0, 2_800.0)),
                    volumeMm3 = 250_000L * 2_800,
                    areas = mapOf("host" to 150_000.0, "other" to 100_000.0),
                    planarCodes = listOf("OPENING_PARTIALLY_OCCLUDED")
                )
            )
        }
        case("O-011/cambio-de-muro", "O-011", oracle = "revalida sin mover el hueco") {
            val document = testDocument(single, listOf(TestOpening(0, 3_000.0, 900.0, 900.0, 1_200.0)))
            val wall = document.walls().single()
            val end = document.node(wall.endNodeId)!!

            rejected("OPENING_TOP_OUTSIDE_HOST") {
                document.with(BimCommand.PutWall(wall.copy(heightMm = 2_000.0)))
            }
            rejected("OPENING_OUTSIDE_HOST") {
                document.with(BimCommand.PutNode(end.copy(position = BimPoint2(3_899.0, 0.0))))
            }
            val changed = document.with(BimCommand.PutWall(wall.copy(baseOffsetMm = 100.0, thicknessMm = 250.0)))
            assertEquals(document.openings(), changed.openings())
            assertEquals(Bim3DerivationQuality.VALID, changed.solids().quality)
        }
        solid(
            "O-012/oclusion-parcial", "O-012", "SRC-009", oracle = "solo se resta el anfitrión",
            spec = occlusionSpec
        )
        case("O-012/areas", "O-012", "SRC-009", oracle = "80000 del anfitrión y 45000 del otro") {
            val cells = Bim3WallKernel.derive(document(occlusionSpec)).bands.single().cells
            fun area(id: String) =
                cells.filter { BimWallId(id) in it.contributingWallIds }.sumOf { it.areaMm2 }
            assertEquals(80_000.0, area("host"))
            assertEquals(45_000.0, area("other"))
        }
        solid(
            "O-013/oclusion-total", "O-013", oracle = "el otro muro queda íntegro",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, 1_000.0, 0.0, id = "host"),
                    TestWall(300.0, 1.0, 700.0, 1.0, thickness = 200.0, id = "other")
                ),
                listOf(TestOpening(0, 400.0, 200.0, 0.0, 2_800.0)),
                quality = Bim3DerivationQuality.INVALID,
                areas = mapOf("host" to 80_000.0, "other" to 80_000.0),
                planarIncludes = listOf("OPENING_FULLY_OCCLUDED")
            )
        )
        case("O-018/unset-solapado", "O-018", "O-019", oracle = "conservar, avisar y rechazar nuevos conflictos") {
            val both = listOf(
                window("legacy", 900.0, 600.0, BimSillHeight.Unset, 1_000.0),
                window("new", 900.0, 600.0, BimSillHeight.Defined(1_500.0), 1_000.0)
            )
            val loaded = loadedWith(hostDocument(5_000.0), both)

            assertEquals(both.toSet(), loaded.openings().toSet())
            assertEquals(
                listOf("OPENING_SILL_UNSET", "OPENING_UNSET_CONFLICT"),
                BimDocumentValidator.validate(loaded).map { it.code }
            )
            assertEquals(Bim3DerivationQuality.DEGRADED, Bim3WallKernel.derive(loaded).quality)
            rejected("OPENING_UNSET_CONFLICT") {
                loaded.with(
                    BimCommand.PutOpening(window("third", 900.0, 600.0, BimSillHeight.Defined(100.0), 200.0))
                )
            }
            rejected("OPENING_UNSET_CONFLICT") { loaded.with(BimCommand.PutOpening(both[1].copy(widthMm = 500.0))) }
            loaded.with(BimCommand.PutWall(loaded.walls().single().copy(thicknessMm = 150.0)))
            loaded.with(BimCommand.RemoveOpening(BimOpeningId("legacy")))
        }
    }

    private fun transactions() {
        // Casos sin fila: cubren el validador y el kernel puros. La fila T-002 la
        // aprueba T-002/publicacion, que ejercita la publicación.
        case("T-002/comando-rechazado", oracle = "documento, revisión e historial intactos") {
            val history = BimCommandHistory(
                testDocument(single, listOf(TestOpening(0, 3_000.0, 900.0, 900.0, 1_200.0)))
            )
            val before = history.document
            rejected("OPENING_TOP_OUTSIDE_HOST") {
                history.execute(BimCommand.PutWall(before.walls().single().copy(heightMm = 2_000.0)))
            }
            assertTrue(before === history.document)
            assertTrue(history.undo() == null)
        }
        case("T-002/comando-sin-geometria", oracle = "el comando se aplica; la derivación pura diagnostica INVALID") {
            val history = BimCommandHistory(
                testDocument(
                    listOf(TestWall(0.0, 0.0, 1_000.0, 0.0, id = "host")),
                    listOf(TestOpening(0, 400.0, 200.0, 0.0, 2_800.0))
                )
            )
            val level = history.document.levels().single().id
            val nodes = listOf(BimPoint2(300.0, 1.0), BimPoint2(700.0, 1.0))
                .mapIndexed { i, point -> BimNode(BimNodeId("m$i"), level, point) }
            val other = BimWall(BimWallId("other"), nodes[0].id, nodes[1].id, level, 0.0, 200.0, 2_800.0)
            history.execute(
                BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + BimCommand.PutWall(other))
            )
            val planar = Bim3WallKernel.derive(history.document)

            assertEquals(Bim3DerivationQuality.INVALID, planar.quality)
            assertTrue(planar.diagnostics.any { it.code == "OPENING_FULLY_OCCLUDED" })
            assertTrue(!planar.isValidForQuantities)
        }
        case("T-003/fallos-de-overlay", "T-003", oracle = "fallo inyectado: nada afectado se publica VALID") {
            val document = testDocument(
                listOf(TestWall(0.0, 0.0, 1_000.0, 0.0), TestWall(1_000.0, 0.0, 2_000.0, 0.0),
                    TestWall(0.0, 50.0, 1_000.0, 50.0))
            )
            val failures = listOf(
                object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
                    override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> =
                        throw Bim3OverlayFailure("partition")
                } to "OVERLAY_PARTITION_FAILED",
                object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
                    override fun hasPositiveAreaOverlap(first: Bim3PlanarFaces, second: Bim3PlanarFaces): Boolean =
                        throw Bim3OverlayFailure("overlap")
                } to "OVERLAY_GROUP_OVERLAP_CHECK_FAILED",
                object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
                    override fun hasPositiveLengthBoundaryIntersection(
                        first: Bim3PlanarFaces, second: Bim3PlanarFaces
                    ): Boolean = throw Bim3OverlayFailure("connectivity")
                } to "OVERLAY_CONNECTIVITY_CHECK_FAILED"
            )
            for ((overlay, code) in failures) {
                val planar = Bim3WallKernel.derive(document, overlay)
                assertTrue(planar.diagnostics.any { it.code == code }, "$code en ${planar.diagnostics}")
                assertEquals(Bim3DerivationQuality.INVALID, planar.quality)
                assertEquals(Bim3DerivationQuality.INVALID, Bim3WallSolidKernel.derive(planar).quality)
            }
        }
        case("T-005/undo-redo", "T-005", oracle = "revisiones nuevas; la geometría se recalcula") {
            val history = BimCommandHistory(testDocument(single))
            val original = history.document.solids()
            history.execute(BimCommand.PutWall(history.document.walls().single().copy(heightMm = 2_000.0)))
            val edited = history.document.solids()
            history.undo()
            val undone = history.document.solids()
            history.redo()
            val redone = history.document.solids()

            val revisions = listOf(original, edited, undone, redone).map { it.sourceRevision }
            assertEquals(revisions.distinct().sorted(), revisions)
            assertEquals(six(1_120_000_000), undone.sixVolume())
            assertEquals(six(800_000_000), redone.sixVolume())
            assertEquals(history.document.revision, redone.sourceRevision)
        }
        case("T-009/fallback", "T-009", oracle = "prismas sueltos DEGRADED, sin cuerpos") {
            val failingUnion = object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
                override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> {
                    if (profiles.size > 1) throw Bim3OverlayFailure("union")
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
            assertTrue(!planar.isValidForQuantities)
        }
        case("T-012/sin-fallback", "T-012", oracle = "tampoco deriva el perfil: INVALID sin fallback") {
            val failing = object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
                override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> =
                    throw Bim3OverlayFailure("profile")
            }
            val planar = Bim3WallKernel.derive(testDocument(single), failing)
            val solids = Bim3WallSolidKernel.derive(planar)

            assertEquals(Bim3DerivationQuality.INVALID, planar.quality)
            assertTrue(planar.diagnosticPrisms.isEmpty() && planar.bands.all { it.cells.isEmpty() })
            assertEquals(Bim3DerivationQuality.INVALID, solids.quality)
            assertTrue(solids.bodies.isEmpty())
        }
    }

    private fun derivationPublication() {
        case("T-001/dependencias", "T-001", oracle = "solo se invalida la derivación que lee el parámetro") {
            val probe = ProbeEvaluator()
            val coordinator = BimDerivationCoordinator(F.document(), probe)
            val targets = listOf(groundPlan, upperPlan, bandsView)
            fun stale() = targets.filter { coordinator.state.derivation(it) is BimDerivationState.Stale }
            fun deriveAll() = targets.forEach { coordinator.derive(it) }
            deriveAll()

            coordinator.execute(renameGround(coordinator.state.document))
            assertEquals(emptyList(), stale())
            // La altura interviene en la planta: decide el inglete de las esquinas.
            coordinator.execute(height(2_900.0))
            assertEquals(listOf(groundPlan, bandsView), stale())
            deriveAll()
            coordinator.execute(thickness(200.0))
            assertEquals(listOf(groundPlan, bandsView), stale())
            deriveAll()
            assertEquals(7, probe.calls.get())
            for (target in targets) {
                assertTrue(coordinator.state.usability(target) is BimDerivationUsability.Usable)
            }
        }
        case("T-002/publicacion", "T-002", oracle = "con derivación exigida no publica; sin ella, diagnostica") {
            val coordinator = BimDerivationCoordinator(
                testDocument(
                    listOf(TestWall(0.0, 0.0, 1_000.0, 0.0, id = "host")),
                    listOf(TestOpening(0, 400.0, 200.0, 0.0, 2_800.0, id = "hole"))
                )
            )
            val host = BimWallId("host")
            val level = coordinator.state.document.levels().single().id
            val nodes = listOf(BimPoint2(300.0, 1.0), BimPoint2(700.0, 1.0))
                .mapIndexed { i, point -> BimNode(BimNodeId("m$i"), level, point) }
            // El muro nuevo ocupa todo el hueco del anfitrión.
            val occlude = BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } +
                    BimCommand.PutWall(BimWall(BimWallId("other"), nodes[0].id, nodes[1].id, level, 0.0, 200.0, 2_800.0))
            )
            fun occluded(diagnostics: List<BimDiagnostic>) =
                diagnostics.any { it.code == "OPENING_FULLY_OCCLUDED" && "hole" in it.elementIds }
            coordinator.derive(bandsView)
            assertTrue(coordinator.state.usability(bandsView) is BimDerivationUsability.Usable)

            val before = coordinator.state
            val rejection = assertFailsWith<BimPublicationException.Rejected> {
                coordinator.execute(occlude, requireBands(host))
            }
            assertEquals(BimDerivationUnavailability.Quality.INVALID, rejection.reason)
            assertTrue(occluded(rejection.diagnostics))
            assertTrue(before === coordinator.state)

            coordinator.execute(occlude)
            assertEquals(before.document.revision + 1, coordinator.state.document.revision)
            coordinator.derive(bandsView)
            assertEquals(
                BimDerivationUsability.Unavailable(BimDerivationUnavailability.Quality.INVALID),
                coordinator.state.usability(bandsView)
            )
            val slot = coordinator.state.derivation(bandsView) as BimDerivationState.Current
            assertTrue(occluded(slot.computed.diagnostics))
        }
        case("T-004/revision-obsoleta", "T-004", oracle = "la respuesta antigua se descarta y no pisa la nueva") {
            val probe = ProbeEvaluator()
            val coordinator = BimDerivationCoordinator(F.document(), probe)
            fun stale() = coordinator.state.derivation(bandsView) is BimDerivationState.Stale
            fun recomputed() {
                coordinator.derive(bandsView)
                val slot = coordinator.state.derivation(bandsView) as BimDerivationState.Current
                assertEquals(coordinator.state.document.revision, slot.computedId.sourceRevision)
            }
            val old = coordinator.request(bandsView)!!
            coordinator.execute(height(2_900.0))
            assertEquals(BimDerivationDisposition.DISCARDED_OBSOLETE, coordinator.run(old))
            assertTrue(stale())
            recomputed()
            val fresh = coordinator.state
            assertEquals(BimDerivationDisposition.DISCARDED_OBSOLETE, coordinator.run(old))
            assertTrue(fresh === coordinator.state)

            coordinator.execute(height(2_700.0))
            val running = coordinator.request(bandsView)!!
            probe.before = {
                probe.before = {}
                coordinator.execute(height(2_600.0))
            }
            assertEquals(BimDerivationDisposition.DISCARDED_OBSOLETE, coordinator.run(running))
            assertTrue(stale())
            recomputed()
            assertFailsWith<BimPublicationException.Conflict> {
                coordinator.execute(height(2_500.0), expectedRevision = 0L)
            }
        }
        case("T-007/no-solicitada", "T-007", oracle = "NOT_REQUESTED y ningún cálculo") {
            val probe = ProbeEvaluator()
            val coordinator = BimDerivationCoordinator(F.document(), probe)
            coordinator.execute(height(2_900.0))
            assertTrue(coordinator.state.derivation(solidsQuery) is BimDerivationState.NotRequested)
            assertEquals(
                BimDerivationUsability.Unavailable(BimDerivationUnavailability.Lifecycle.NOT_REQUESTED),
                coordinator.state.usability(solidsQuery)
            )
            assertEquals(0, probe.calls.get())
            assertEquals(
                BimDerivationUsability.Unavailable(BimDerivationUnavailability.Lifecycle.NOT_REQUESTED),
                coordinator.state.groupUsability(solidsQuery, F.w1.id)
            )
            // Exigir una precondición no solicita las derivaciones de otras finalidades.
            coordinator.execute(height(2_700.0), requireBands())
            assertTrue(coordinator.state.derivation(bandsView) is BimDerivationState.NotRequested)
            assertTrue(coordinator.state.derivation(solidsQuery) is BimDerivationState.NotRequested)
        }
        case("T-008/ciclo-y-calidad", "T-008", oracle = "STALE/FAILED son ciclo de vida, no calidad; no consumibles") {
            val probe = ProbeEvaluator(failingUnion)
            val coordinator = BimDerivationCoordinator(F.document(), probe)
            fun reason() =
                (coordinator.state.usability(solidsQuery) as BimDerivationUsability.Unavailable).reason
            probe.before = { error("fallo") }
            coordinator.derive(solidsQuery)
            assertEquals(BimDerivationUnavailability.Lifecycle.FAILED, reason())
            probe.before = {}
            coordinator.derive(solidsQuery)
            assertEquals(BimDerivationUnavailability.Quality.DEGRADED, reason())
            coordinator.execute(height(2_900.0))
            assertEquals(BimDerivationUnavailability.Lifecycle.STALE, reason())
            assertEquals(
                BimDerivationUsability.Unavailable(BimDerivationUnavailability.Lifecycle.STALE),
                coordinator.state.groupUsability(solidsQuery, F.w3.id)
            )

            // Medición: la finalidad QUANTITIES no consume ni un resultado VALID.
            val measured = BimDerivationCoordinator(F.document())
            val quantities = bandsView.copy(purpose = BimDerivationPurpose.QUANTITIES)
            measured.derive(quantities)
            val slot = measured.state.derivation(quantities) as BimDerivationState.Current
            assertEquals(Bim3DerivationQuality.VALID, slot.computed.quality)
            val blocked =
                BimDerivationUsability.Unavailable(BimDerivationUnavailability.Policy.PURPOSE_NOT_ENABLED)
            assertEquals(blocked, measured.state.usability(quantities))
            assertEquals(blocked, measured.state.groupUsability(quantities, F.w1.id))
        }
    }

    /** Deriva un prisma aislado alterando sus caras antes de construir la topología. */
    private fun defective(code: String, fault: (List<Bim3SolidFace>) -> List<Bim3SolidFace>) {
        val planar = Bim3WallKernel.derive(testDocument(single))
        val result = Bim3WallSolidKernel.derive(planar, fault)

        assertEquals(Bim3DerivationQuality.INVALID, result.quality, result.report())
        assertEquals(listOf(code), result.diagnostics.map { it.code }, result.report())
        assertTrue(result.bodies.none { it.isClosedManifold || it.doubleMesh() != null })
    }

    private fun solidsValidity() {
        solid(
            "SOL-002/anillo", "SOL-002", oracle = "esquinas en inglete: 4×400000×2800",
            spec = Solid(
                listOf(
                    TestWall(0.0, 0.0, 4_000.0, 0.0), TestWall(4_000.0, 0.0, 4_000.0, 4_000.0),
                    TestWall(4_000.0, 4_000.0, 0.0, 4_000.0), TestWall(0.0, 4_000.0, 0.0, 0.0)
                ),
                volumeMm3 = 4_480_000_000, bodies = 1
            )
        )
        case("SOL-002/caras-interiores", "SOL-002", oracle = "el vacío conserva sus caras") {
            val ring = listOf(
                TestWall(0.0, 0.0, 4_000.0, 0.0), TestWall(4_000.0, 0.0, 4_000.0, 4_000.0),
                TestWall(4_000.0, 4_000.0, 0.0, 4_000.0), TestWall(0.0, 4_000.0, 0.0, 0.0)
            )
            val faces = testDocument(ring).solids().bodies.single().faces
            assertTrue(faces.any { it.kind == Bim3SolidFaceKind.VERTICAL_INNER })
        }
        solid(
            "SOL-004/un-punto", "SOL-004", oracle = "contacto puntual: dos cuerpos",
            spec = Solid(
                listOf(
                    TestWall(0.0, 50.0, 100.0, 50.0, height = 10.0),
                    TestWall(100.0, 150.0, 200.0, 150.0, height = 10.0, base = 10.0)
                ),
                volumeMm3 = 200_000, bodies = 2, solidCodes = listOf("SOLID_BODY_EDGE_CONTACT")
            )
        )
        case("SOL-005/union-en-te", "SOL-005", oracle = "vértice en un solo parche: arista sin pareja") {
            defective("SOLID_BOUNDARY_NOT_MANIFOLD") { faces ->
                faces.map { face ->
                    if (face.kind != Bim3SolidFaceKind.TOP_CAP) return@map face
                    val a = face.outerLoop[0]
                    val b = face.outerLoop[1]
                    val middle = Bim3Point3((a.xMm + b.xMm) / 2, (a.yMm + b.yMm) / 2, a.zMm)
                    val segment = face.outerSegmentFeatureKeys[0]
                    fun <T> List<T>.inserted(value: T) = take(1) + value + drop(1)
                    face.copy(
                        outerLoop = face.outerLoop.inserted(middle),
                        outerSegmentFeatureKeys = face.outerSegmentFeatureKeys.inserted(segment),
                        outerVertexFeatureKeys = face.outerVertexFeatureKeys.inserted(
                            (segment + "fault:midpoint").distinct().sorted()
                        )
                    )
                }
            }
        }
        case("SOL-006/cara-duplicada", "SOL-006", oracle = "identidad de cara repetida") {
            defective("SOLID_TOPOLOGY_IDENTITY_INCONSISTENT") { it + it.first() }
        }
        case("SOL-006/cara-invertida", "SOL-006", oracle = "dos usos en el mismo sentido") {
            defective("SOLID_BOUNDARY_NOT_MANIFOLD") { faces ->
                val face = faces.first()
                val count = face.outerLoop.size
                listOf(
                    face.copy(
                        outerLoop = face.outerLoop.reversed(),
                        // La arista i del bucle invertido es la original n-2-i.
                        outerSegmentFeatureKeys = List(count) {
                            face.outerSegmentFeatureKeys[(2 * count - 2 - it) % count]
                        },
                        outerVertexFeatureKeys = face.outerVertexFeatureKeys.reversed()
                    )
                ) + faces.drop(1)
            }
        }
        case("MET-009/escala-y-elevacion", oracle = "volumen × factor³, invariante a la elevación") {
            fun volume(factor: Int, elevation: Double): Bim3ExactGeometry.Rational {
                val result = document(
                    Solid(
                        listOf(
                            TestWall(0.0, 0.0, 2_000.0 * factor, 0.0, 100.0 * factor, 1_400.0 * factor),
                            TestWall(0.0, 0.0, 0.0, 1_500.0 * factor, 200.0 * factor, 1_400.0 * factor)
                        ),
                        listOf(TestOpening(0, 500.0 * factor, 600.0 * factor, 300.0 * factor, 800.0 * factor)),
                        elevationMm = elevation
                    )
                ).solids()
                assertEquals(Bim3DerivationQuality.VALID, result.quality, result.report())
                return result.sixVolume()
            }
            // Inglete de 2000x100 y 1500x200 (sin solape), menos el hueco 600x800x100.
            val base = (200_000L + 300_000) * 1_400 - 600L * 800 * 100

            assertEquals(six(base), volume(1, 0.0))
            assertEquals(six(base), volume(1, -12_345.5))
            assertEquals(six(base * 27), volume(3, 7_000.0))
        }
    }

    /** Todos los casos del corpus, en orden estable. */
    val all: List<Case> by lazy {
        cases.clear()
        walls()
        bands()
        openings()
        transactions()
        solidsValidity()
        derivationPublication()
        cases.toList() + Bim3TopologyCommandCases.cases
    }

    private const val CONNECTION_TEST =
        "app/src/test/java/com/personal/laserplan/bim/presentation/BimEditorConnectionTest.kt"

    /** Filas cuya evidencia ejecutable vive fuera de este módulo: archivo y función. */
    val external = mapOf(
        "T-006" to (
            "app/src/test/java/com/personal/laserplan/bim/presentation/BimEditorViewModelTest.kt" to
                "saveFailureKeepsDocumentDirtyAndPreviousFilesIntact"
            ),
        "T-017" to (CONNECTION_TEST to "axisSnapOffersATypedCandidateWithoutChangingTheDocument"),
        "T-018" to (CONNECTION_TEST to "confirmingABranchSplitsAndCreatesInOneRevision"),
        "T-019" to (CONNECTION_TEST to "confirmingACrossingSplitsBothHostsWithOneSharedNode"),
        "T-020" to (CONNECTION_TEST to "crossingWithoutAcceptingACandidateConnectsNothing"),
        "T-021" to (CONNECTION_TEST to "cancellingThePreviewLeavesNoTrace"),
        "T-022" to (CONNECTION_TEST to "connectingThroughAnOpeningIsRejectedAtomically"),
        "T-027" to (CONNECTION_TEST to "coincidentNodesAreNotJoinedWithoutAnExplicitChoice"),
        "T-034" to (
            "geometry/src/test/kotlin/com/personal/laserplan/geometry/bim/BimPlanProjectorTest.kt" to
                "trifurcationYUsesExactPlanarGroupFromKernel"
            ),
        "T-035" to (CONNECTION_TEST to "multiHostIntersectionRejectsPartialSelectionAtomically"),
        "T-036" to (
            "geometry/src/test/kotlin/com/personal/laserplan/geometry/bim/BimPlanProjectorTest.kt" to
                "topologicallySeparateWallsAtDisjointHeightsRemainSeparateInPlan"
            )
    )
}
