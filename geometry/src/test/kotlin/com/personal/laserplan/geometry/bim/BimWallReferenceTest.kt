package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals

class BimWallReferenceTest {
    private fun draw(
        document: BimDocument,
        from: BimPoint2,
        to: BimPoint2,
        reference: BimWallReference = BimWallReference.LEFT_FACE
    ): BimDocument {
        val creation = BimWallReferenceBuilder.create(
            document, document.levels().single().id, from, to, reference, 200.0, true
        )
        return BimCommandProcessor.execute(document, creation.command).document
    }

    private fun lengths(document: BimDocument): List<Double> = document.walls().map {
        document.node(it.startNodeId)!!.position.distanceTo(document.node(it.endNodeId)!!.position)
    }

    @Test fun roomDrawnByItsOuterFacesMeasures3800BetweenAxes() {
        val corners = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0),
            BimPoint2(4_000.0, -4_000.0), BimPoint2(0.0, -4_000.0)
        )
        var document = BimDocument.empty()
        corners.indices.forEach { document = draw(document, corners[it], corners[(it + 1) % 4]) }

        assertEquals(4, document.walls().size)
        assertEquals(4, document.nodes().size)
        assertEquals(List(4) { 3_800.0 }, lengths(document))
        assertEquals(
            setOf(
                BimPoint2(100.0, -100.0), BimPoint2(3_900.0, -100.0),
                BimPoint2(3_900.0, -3_900.0), BimPoint2(100.0, -3_900.0)
            ),
            document.nodes().map { it.position }.toSet()
        )
    }

    @Test fun touchingAFaceInTheMiddleSplitsTheHost() {
        var document = draw(
            BimDocument.empty(), BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0), BimWallReference.AXIS
        )
        // Llega a la cara superior (y = 100) marcando su propia cara.
        document = draw(document, BimPoint2(2_000.0, 2_000.0), BimPoint2(2_000.0, 100.0))

        assertEquals(3, document.walls().size)
        assertEquals(4, document.nodes().size)
    }

    @Test fun eachFaceLeavesTheWallOnTheOtherSide() {
        val from = BimPoint2(0.0, 0.0)
        val to = BimPoint2(1_000.0, 0.0)
        assertEquals(
            BimPoint2(0.0, -100.0),
            BimWallReferenceBuilder.axis(from, to, BimWallReference.LEFT_FACE, 200.0).first
        )
        assertEquals(
            BimPoint2(0.0, 100.0),
            BimWallReferenceBuilder.axis(from, to, BimWallReference.RIGHT_FACE, 200.0).first
        )
    }

    @Test fun anAxisWallEndingOnAFaceReachesTheAxisOfAnInclinedHost() {
        var document = draw(
            BimDocument.empty(), BimPoint2(0.0, 0.0), BimPoint2(1_234.0, 3_021.0), BimWallReference.AXIS
        )
        // Acaba dentro del cuerpo del muro inclinado, sin llegar a su eje.
        document = draw(document, BimPoint2(3_000.0, 1_500.0), BimPoint2(690.0, 1_500.0), BimWallReference.AXIS)

        assertEquals(3, document.walls().size)
        assertEquals(4, document.nodes().size)
    }
}
