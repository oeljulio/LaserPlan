package com.personal.laserplan.geometry.bim

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Casos de BIM-3 P4: comandos topológicos. Los resultados esperados se calculan
 * a mano sobre ejes y offsets en mm, nunca a partir de la salida de un comando.
 */
internal object Bim3TopologyCommandCases {
    private val host = BimWallId("host")
    private val tail = BimWallId("tail")
    private val middle = BimNodeId("middle")
    private val first = BimOpeningId("first")
    private val second = BimOpeningId("second")

    private fun straight(vararg openings: TestOpening) =
        testDocument(listOf(TestWall(0.0, 0.0, 4_000.0, 0.0, id = "host")), openings.toList())

    private fun twoWindows() = straight(
        TestOpening(0, 500.0, 600.0, 900.0, 1_000.0, id = "first"),
        TestOpening(0, 2_500.0, 600.0, 900.0, 1_000.0, id = "second")
    )

    private fun split(at: BimPoint2 = BimPoint2(2_000.0, 0.0), wall: BimWallId = host) =
        BimCommand.SplitWall(wall, at, middle, tail)

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Todo lo persistente salvo la revisión. */
    fun content(document: BimDocument): List<Any> = listOf(
        document.levels(), document.nodes(), document.walls(), document.openings(), document.spaces(),
        document.documentation(), document.draftingItems(), document.parameterProvenance()
    )

    /** El rechazo deja el mismo documento y las mismas pilas. */
    private fun rejected(source: BimDocument, code: String, command: BimCommand) {
        val history = BimCommandHistory(source)
        val failure = assertFailsWith<BimModelException> { history.execute(command) }
        assertTrue(code in failure.message.orEmpty(), failure.message)
        assertTrue(history.document === source && !history.canUndo() && !history.canRedo())
    }

    /** Ejecuta y comprueba dos ciclos Undo/Redo exactos; devuelve el resultado. */
    private fun roundTrip(source: BimDocument, vararg commands: BimCommand): BimDocument {
        val history = BimCommandHistory(source)
        val states = mutableListOf(content(source))
        commands.forEach { states += content(history.execute(it).document) }
        val result = history.document
        repeat(2) {
            for (index in commands.indices.reversed()) {
                assertEquals(states[index], content(history.undo()!!.document))
            }
            for (index in commands.indices) {
                assertEquals(states[index + 1], content(history.redo()!!.document))
            }
        }
        assertEquals(source.revision + commands.size * 5, history.document.revision)
        return result
    }

    /** Extremos físicos de cada hueco, sin depender del sentido de su muro. */
    private fun marks(document: BimDocument): Map<BimOpeningId, Set<BimPoint2>> {
        val level = document.levels().single().id
        val projection = (BimPlanProjector.project(document, level) as BimProjectionOutcome.Success).projection
        return projection.openings.associate { it.openingId to setOf(it.start, it.end) }
    }

    private fun BimDocument.axis(id: BimWallId) = wall(id)!!.let {
        node(it.startNodeId)!!.position to node(it.endNodeId)!!.position
    }

    private fun BimDocument.offset(id: BimOpeningId) = opening(id)!!.let { it.hostWallId to it.offsetFromStartMm }

    /** Dos niveles de muros apilados con nodos distintos en el mismo punto. */
    private fun stacked(secondNodeX: Double = 1_000.0): BimDocument {
        val source = BimDocument.empty()
        val level = source.levels().single().id
        fun node(id: String, x: Double, y: Double) =
            BimCommand.PutNode(BimNode(BimNodeId(id), level, BimPoint2(x, y)))
        fun wall(id: String, a: String, b: String, base: Double) =
            BimCommand.PutWall(BimWall(BimWallId(id), BimNodeId(a), BimNodeId(b), level, base, 100.0, 1_000.0))
        return source.run(
            BimCommand.Batch(
                listOf(
                    node("a", 0.0, 0.0), node("b", 1_000.0, 0.0), node("b2", secondNodeX, 0.0),
                    node("c", 1_000.0, 800.0),
                    wall("low", "a", "b", 0.0), wall("high", "b2", "c", 2_000.0)
                )
            )
        )
    }

    /** Dos espacios que comparten el muro b2-f y tocan en planta al nodo b. */
    private fun spaces(): BimDocument {
        val source = BimDocument.empty()
        val level = source.levels().single().id
        fun node(id: String, x: Double, y: Double) =
            BimCommand.PutNode(BimNode(BimNodeId(id), level, BimPoint2(x, y)))
        fun wall(id: String, a: String, b: String, base: Double) =
            BimCommand.PutWall(BimWall(BimWallId(id), BimNodeId(a), BimNodeId(b), level, base, 100.0, 1_000.0))
        fun space(id: String, nodes: List<String>, walls: List<String>) = BimCommand.PutSpace(
            BimSpace(
                BimSpaceId(id), id, level, nodes.map(::BimNodeId), walls.map(::BimWallId),
                BimSpaceVerticalExtent.Unconnected(2_500.0)
            )
        )
        return source.run(
            BimCommand.Batch(
                listOf(
                    node("a", 0.0, 0.0), node("b", 1_000.0, 0.0), node("b2", 1_000.0, 0.0),
                    node("e", 2_000.0, 0.0), node("f", 2_000.0, 1_000.0), node("g", 1_000.0, 1_000.0),
                    wall("low", "a", "b", 0.0),
                    wall("b2e", "b2", "e", 2_000.0), wall("ef", "e", "f", 2_000.0),
                    wall("fb2", "f", "b2", 2_000.0), wall("fg", "f", "g", 2_000.0), wall("gb2", "g", "b2", 2_000.0),
                    space("right", listOf("b2", "e", "f"), listOf("b2e", "ef", "fb2")),
                    space("upper", listOf("b2", "f", "g"), listOf("fb2", "fg", "gb2"))
                )
            )
        )
    }

    private fun triple() = straight(
        TestOpening(0, 100.0, 600.0, 900.0, 1_000.0, id = "first"),
        TestOpening(0, 1_200.0, 700.0, 900.0, 1_000.0, id = "second"),
        TestOpening(0, 3_000.0, 1_000.0, 900.0, 1_000.0, id = "third")
    )

    private fun case(id: String, vararg rows: String, oracle: String, verify: () -> Unit) =
        Bim3AcceptanceCases.Case(id, rows.toList(), oracle, verify)

    val cases: List<Bim3AcceptanceCases.Case> = listOf(
        case("O-010/dividir-e-invertir", "O-010", oracle = "4000-2000=2000; 2500-2000=500; 2000-1100=900") {
            val source = twoWindows()
            val result = roundTrip(source, split(), BimCommand.ReverseWall(tail))
            assertEquals(host to 500.0, result.offset(first))
            assertEquals(tail to 900.0, result.offset(second))
            assertEquals(marks(source), marks(result))
        },
        case("T-013/huecos-a-cada-lado", "T-013", oracle = "2500-2000=500; el borde en el corte no lo atraviesa") {
            val source = twoWindows().run(
                BimCommand.PutParameterProvenance(
                    BimParameterProvenance("host", BimNumericParameterIds.WALL_THICKNESS, BimNumericOrigin.MANUAL, "100")
                )
            )
            val result = roundTrip(source, split())
            assertEquals(BimPoint2(0.0, 0.0) to BimPoint2(2_000.0, 0.0), result.axis(host))
            assertEquals(BimPoint2(2_000.0, 0.0) to BimPoint2(4_000.0, 0.0), result.axis(tail))
            assertEquals(host to 500.0, result.offset(first))
            assertEquals(tail to 500.0, result.offset(second))
            assertEquals(marks(source), marks(result))
            assertEquals(
                listOf("host" to "100", "tail" to "100"),
                result.parameterProvenance().map { it.elementId to it.sourceDecimal }
            )
            assertEquals(source.solids().sixVolume(), result.solids().sixVolume())

            val atEnd = source.run(split(BimPoint2(1_100.0, 0.0)))
            assertEquals(host to 500.0, atEnd.offset(first))
            val atStart = source.run(split(BimPoint2(2_500.0, 0.0)))
            assertEquals(tail to 0.0, atStart.offset(second))
        },
        case("T-013/oblicuo-3-4-5", "T-013", oracle = "estación 2500 exacta; 3000-2500=500") {
            val source = testDocument(
                listOf(TestWall(0.0, 0.0, 3_000.0, 4_000.0, id = "host")),
                listOf(TestOpening(0, 3_000.0, 500.0, 900.0, 1_000.0, id = "first"))
            )
            val result = roundTrip(source, split(BimPoint2(1_500.0, 2_000.0)))
            assertEquals(tail to 500.0, result.offset(first))
        },
        case("T-014/corte-en-hueco", "T-014", oracle = "500 < 800 < 1100: rechazo atómico") {
            rejected(twoWindows(), "SPLIT_CUTS_OPENING", split(BimPoint2(800.0, 0.0)))
        },
        case("T-015/invertir", "T-015", "T-029", oracle = "offset' = 4000-(offset+anchura)") {
            val source = triple()
            val result = roundTrip(source, BimCommand.ReverseWall(host))
            assertEquals(BimPoint2(4_000.0, 0.0) to BimPoint2(0.0, 0.0), result.axis(host))
            assertEquals(host to 3_300.0, result.offset(first))
            assertEquals(host to 2_100.0, result.offset(second))
            assertEquals(host to 0.0, result.offset(BimOpeningId("third")))
            assertEquals(marks(source), marks(result))
            assertEquals(source.solids().sixVolume(), result.solids().sixVolume())
        },
        case("T-016/undo-redo", "T-016", oracle = "contenido idéntico, ventana heredada incluida") {
            val source = twoWindows()
            val unset = source.run(
                BimCommand.PutOpening(source.opening(second)!!.copy(sillHeightMm = BimSillHeight.Unset))
            )
            val result = roundTrip(unset, split(), BimCommand.ReverseWall(tail), BimCommand.ReverseWall(host))
            assertEquals(BimSillHeight.Unset, result.opening(second)!!.sillHeightMm)
        },
        case("T-023/union-exacta", "T-023", oracle = "solo cambia la referencia al nodo absorbido") {
            val source = stacked()
            val result = roundTrip(source, BimCommand.JoinNodes(BimNodeId("b"), BimNodeId("b2")))
            assertEquals(BimNodeId("b"), result.wall(BimWallId("high"))!!.startNodeId)
            assertEquals(null, result.node(BimNodeId("b2")))
            assertEquals(source.nodes().filter { it.id.value != "b2" }, result.nodes())
        },
        case("T-024/posiciones-distintas", "T-024", oracle = "1e-9 mm ya no es la misma coordenada") {
            rejected(
                stacked(1_000.000000001), "JOIN_POSITION_MISMATCH",
                BimCommand.JoinNodes(BimNodeId("b"), BimNodeId("b2"))
            )
        },
        case("T-025/eje-duplicado", "T-025", oracle = "dos muros sobre el mismo par de nodos") {
            val source = stacked()
            val level = source.levels().single().id
            val doubled = source.run(
                BimCommand.Batch(
                    listOf(
                        BimCommand.PutNode(BimNode(BimNodeId("a2"), level, BimPoint2(0.0, 0.0))),
                        BimCommand.PutWall(
                            BimWall(BimWallId("top"), BimNodeId("a2"), BimNodeId("b2"), level, 4_000.0, 100.0, 1_000.0)
                        )
                    )
                )
            ).run(BimCommand.JoinNodes(BimNodeId("b"), BimNodeId("b2")))
            rejected(doubled, "JOIN_DUPLICATE_AXIS", BimCommand.JoinNodes(BimNodeId("a"), BimNodeId("a2")))
        },
        case("T-026/varios-espacios", "T-026", oracle = "los dos anillos cambian b2 por b") {
            val result = roundTrip(spaces(), BimCommand.JoinNodes(BimNodeId("b"), BimNodeId("b2")))
            assertEquals(listOf("b", "e", "f"), result.space(BimSpaceId("right"))!!.boundaryNodeIds.map { it.value })
            assertEquals(listOf("b", "f", "g"), result.space(BimSpaceId("upper"))!!.boundaryNodeIds.map { it.value })
        },
        case("T-028/upsert-invertido", "T-028", oracle = "solo ReverseWall invierte") {
            val source = twoWindows()
            val wall = source.wall(host)!!
            rejected(
                source, "TOPOLOGY_REQUIRES_EXPLICIT_COMMAND",
                BimCommand.PutWall(wall.copy(startNodeId = wall.endNodeId, endNodeId = wall.startNodeId))
            )
        },
        case("T-030/upsert-extremos", "T-030", oracle = "tampoco borrando y recreando en el mismo lote") {
            val source = twoWindows()
            val level = source.levels().single().id
            val wall = source.wall(host)!!
            val extra = BimCommand.PutNode(BimNode(BimNodeId("x"), level, BimPoint2(5_000.0, 0.0)))
            val moved = BimCommand.PutWall(wall.copy(endNodeId = BimNodeId("x")))
            for (commands in listOf(listOf(extra, moved), listOf(extra, BimCommand.RemoveWall(host), moved))) {
                rejected(source, "TOPOLOGY_REQUIRES_EXPLICIT_COMMAND", BimCommand.Batch(commands))
            }
        },
        case("T-031/upsert-nivel", "T-031", oracle = "no existe reasignación de nivel") {
            val source = twoWindows().run(BimCommand.PutLevel(BimLevel(BimLevelId("up"), "Alta", 3_000.0)))
            rejected(
                source, "TOPOLOGY_REQUIRES_EXPLICIT_COMMAND",
                BimCommand.PutWall(source.wall(host)!!.copy(levelId = BimLevelId("up")))
            )
            val node = source.nodes().first()
            rejected(
                source, "TOPOLOGY_REQUIRES_EXPLICIT_COMMAND",
                BimCommand.PutNode(node.copy(levelId = BimLevelId("up")))
            )
        },
        case("T-032/cambio-de-anfitrion", "T-032", oracle = "solo con destino y ubicación explícitos") {
            val source = testDocument(
                listOf(
                    TestWall(0.0, 0.0, 4_000.0, 0.0, id = "host"),
                    TestWall(0.0, 2_000.0, 1_500.0, 2_000.0, id = "other")
                ),
                listOf(TestOpening(0, 500.0, 600.0, 900.0, 1_000.0, id = "first"))
            )
            val other = BimWallId("other")
            val opening = source.opening(first)!!
            rejected(source, "TOPOLOGY_REQUIRES_EXPLICIT_COMMAND", BimCommand.PutOpening(opening.copy(hostWallId = other)))
            fun rehost(wall: BimWallId, offset: Double) =
                BimCommand.RehostOpening(first, wall, offset, BimSillHeight.Defined(800.0), 1_100.0)
            rejected(source, "OPENING_OUTSIDE_HOST", rehost(other, 1_000.0))
            rejected(source, "REHOST_SAME_HOST", rehost(host, 700.0))
            val result = roundTrip(source, rehost(other, 900.0))
            assertEquals(
                opening.copy(
                    hostWallId = other, offsetFromStartMm = 900.0,
                    sillHeightMm = BimSillHeight.Defined(800.0), heightMm = 1_100.0
                ),
                result.opening(first)
            )
        },
        case("T-033/undo-redo", "T-033", oracle = "anfitrión, offsets y parámetros idénticos") {
            val source = testDocument(
                listOf(
                    TestWall(0.0, 0.0, 4_000.0, 0.0, id = "host"),
                    TestWall(0.0, 2_000.0, 1_500.0, 2_000.0, id = "other")
                ),
                listOf(TestOpening(0, 500.1, 600.2, 900.0, 1_000.0, id = "first"))
            )
            roundTrip(
                source, BimCommand.ReverseWall(host),
                BimCommand.RehostOpening(first, BimWallId("other"), 100.0, BimSillHeight.Defined(900.0), 1_000.0),
                BimCommand.ReverseWall(BimWallId("other"))
            )
        },
        // Sin fila: límites geométricos de la división (riesgos R1 a R5).
        case("SPLIT/oblicuo-exacto", oracle = "el punto queda exactamente en el eje; el volumen no cambia") {
            val start = BimPoint2(0.0, 0.0)
            val end = BimPoint2(3_000.0, 1_000.0)
            val source = testDocument(listOf(TestWall(start.xMm, start.yMm, end.xMm, end.yMm, id = "host")))
            val point = assertNotNull(BimExactGeometry.pointOnAxis(start, end, BimPoint2(1_000.0, 333.33)))
            assertTrue(BimExactGeometry.isStrictlyInside(start, end, point))
            val result = roundTrip(source, split(point))
            assertEquals(Bim3DerivationQuality.VALID, result.solids().quality, result.solids().report())
            assertEquals(source.solids().sixVolume(), result.solids().sixVolume())
            rejected(source, "SPLIT_POINT_NOT_ON_AXIS", split(BimPoint2(1_000.0, 1_000.0 / 3.0)))
        },
        case("SPLIT/estacion-irracional", oracle = "no se aproxima un offset: raíz de 2 500 000 es irracional") {
            fun oblique(offset: Double) = testDocument(
                listOf(TestWall(0.0, 0.0, 3_000.0, 1_000.0, id = "host")),
                listOf(TestOpening(0, offset, 500.0, 900.0, 1_000.0, id = "first"))
            )
            val cut = split(BimPoint2(1_500.0, 500.0))
            rejected(oblique(2_000.0), "SPLIT_STATION_NOT_REPRESENTABLE", cut)
            assertEquals(host to 100.0, oblique(100.0).run(cut).offset(first))
            rejected(oblique(100.0), "REVERSE_LENGTH_NOT_REPRESENTABLE", BimCommand.ReverseWall(host))
        },
        case("SPLIT/junto-a-esquina", oracle = "a 20 mm de la esquina el primer tramo penetra el muro vecino") {
            val source = testDocument(
                listOf(
                    TestWall(0.0, 0.0, 4_000.0, 0.0, id = "host"),
                    TestWall(4_000.0, 0.0, 4_000.0, 3_000.0, id = "side")
                )
            )
            rejected(source, "TOPOLOGY_CONTACT_WITHOUT_SHARED_IDENTITY", split(BimPoint2(3_980.0, 0.0)))
            val result = source.run(split(BimPoint2(3_900.0, 0.0)))
            assertEquals(Bim3DerivationQuality.VALID, result.solids().quality, result.solids().report())
        },
        case("SPLIT/espacio", oracle = "el nodo entra en el anillo entre los extremos del muro") {
            val source = spaces()
            val result = roundTrip(source, split(BimPoint2(1_500.0, 0.0), BimWallId("b2e")))
            val space = result.space(BimSpaceId("right"))!!
            assertEquals(listOf("b2", "middle", "e", "f"), space.boundaryNodeIds.map { it.value })
            assertEquals(listOf("b2e", "tail", "ef", "fb2"), space.boundaryWallIds.map { it.value })
        },
        case("CONNECT/te-y-cruz", oracle = "unión en T 545 000 mm² y en cruz 690 000 mm², por 2800 mm") {
            val level = BimLevelId("level-0")
            fun connect(document: BimDocument, from: BimPoint2, to: BimPoint2): BimDocument {
                fun end(point: BimPoint2): BimWallEnd =
                    BimWallConnection.detect(document, level, point, 100.0)?.let { BimWallEnd.Connected(it) }
                        ?: BimWallEnd.Free(point)
                return document.run(
                    BimWallConnection.create(document, level, end(from), end(to), 100.0, 2_800.0).command
                )
            }
            fun volume(area: Long) = Bim3ExactGeometry.Rational.of(
                java.math.BigInteger.valueOf(area * 2_800 * 6)
            )
            val base = straight()
            val tee = connect(base, BimPoint2(2_000.0, 1_500.0), BimPoint2(2_000.0, 4.0))
            assertEquals(3, tee.walls().size)
            assertEquals(Bim3DerivationQuality.VALID, tee.solids().quality, tee.solids().report())
            val cross = connect(tee, BimPoint2(2_000.0, 0.0), BimPoint2(2_000.0, -1_500.0))
            assertEquals(4, cross.walls().size)
            assertEquals(volume(690_000), cross.solids().sixVolume(), cross.solids().report())
            assertEquals(volume(545_000), tee.solids().sixVolume())
        }
    )
}
