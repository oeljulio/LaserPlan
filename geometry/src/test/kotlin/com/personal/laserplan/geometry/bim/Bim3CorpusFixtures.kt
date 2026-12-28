package com.personal.laserplan.geometry.bim

/** Muro de prueba definido por su eje; extremos de igual nivel y posición comparten nodo. */
internal data class TestWall(
    val x0: Double, val y0: Double, val x1: Double, val y1: Double,
    val thickness: Double = 100.0, val height: Double = 2_800.0, val base: Double = 0.0,
    val id: String = ""
)

internal data class TestOpening(
    val wall: Int, val offset: Double, val width: Double, val sill: Double?, val height: Double,
    val id: String = ""
)

internal fun testDocument(walls: List<TestWall>, openings: List<TestOpening> = emptyList()): BimDocument {
    val source = BimDocument.empty()
    val level = source.levels().single().id
    val points = walls.flatMap { listOf(BimPoint2(it.x0, it.y0), BimPoint2(it.x1, it.y1)) }.distinct()
    val nodes = points.mapIndexed { i, point -> BimNode(BimNodeId("n$i"), level, point) }
    val ids = walls.mapIndexed { i, wall -> BimWallId(wall.id.ifEmpty { "w${1000 + i}" }) }
    val commands = nodes.map<BimNode, BimCommand> { BimCommand.PutNode(it) } +
        walls.mapIndexed { i, wall ->
            BimCommand.PutWall(
                BimWall(
                    ids[i], nodes[points.indexOf(BimPoint2(wall.x0, wall.y0))].id,
                    nodes[points.indexOf(BimPoint2(wall.x1, wall.y1))].id, level,
                    wall.base, wall.thickness, wall.height
                )
            )
        } +
        openings.filter { it.sill != null }.mapIndexed { i, opening ->
            BimCommand.PutOpening(
                BimOpening(
                    BimOpeningId(opening.id.ifEmpty { "o$i" }), ids[opening.wall], BimOpeningType.WINDOW,
                    opening.offset, opening.width, BimSillHeight.Defined(opening.sill!!), opening.height
                )
            )
        }
    return BimCommandProcessor.execute(source, BimCommand.Batch(commands)).document
}

internal fun BimDocument.derived() = Bim3WallKernel.derive(this)

/** Volumen de la partición (mm³): suma de área × altura de todas las celdas. */
internal fun Bim3WallKernelResult.volumeMm3(): Double = partitionedMeasureMm3

/** Compara volúmenes en Double con la tolerancia relativa de las áreas derivadas. */
internal fun assertVolume(expected: Double, actual: Double, message: String = "") =
    kotlin.test.assertEquals(expected, actual, kotlin.math.abs(expected) * 1e-9 + 1e-6, message)

internal fun Bim3WallKernelResult.report(): String =
    "$quality " + diagnostics.joinToString { "${it.code}: ${it.message}" }
