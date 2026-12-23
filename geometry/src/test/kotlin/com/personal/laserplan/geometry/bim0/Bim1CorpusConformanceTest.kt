package com.personal.laserplan.geometry.bim0

import com.personal.laserplan.geometry.bim.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Ejecuta sobre el modelo productivo el subconjunto NUM/DOM aplicable a BIM-1. */
class Bim1CorpusConformanceTest {
    @Test
    fun approvedNumericAndDomainFixturesMatchTheirDeclaredDisposition() {
        val fixtures = Bim0Corpus.fixtures.filter {
            it.points.isNotEmpty() &&
                it.expectedDisposition in setOf(ExpectedDisposition.ACCEPT, ExpectedDisposition.REJECT)
        }
        assertTrue(fixtures.isNotEmpty())
        for (fixture in fixtures) {
            val source = BimDocument.empty("Corpus " + fixture.id)
            val levelsByZ = LinkedHashMap<String, BimLevel>()
            val commands = ArrayList<BimCommand>()
            for ((index, point) in fixture.points.withIndex()) {
                val level = if (point.zMm == "0") {
                    source.levels().single()
                } else {
                    levelsByZ.getOrPut(point.zMm) {
                        BimLevel(
                            BimLevelId("level-" + fixture.id + "-" + levelsByZ.size),
                            "Z " + point.zMm,
                            point.zMm.toDouble()
                        ).also { commands.add(BimCommand.PutLevel(it)) }
                    }
                }
                commands.add(
                    BimCommand.PutNode(
                        BimNode(
                            BimNodeId(fixture.id + "-node-" + index),
                            level.id,
                            BimPoint2(point.xMm.toDouble(), point.yMm.toDouble())
                        )
                    )
                )
            }
            val accepted = try {
                BimCommandProcessor.execute(source, BimCommand.Batch(commands))
                true
            } catch (_: BimModelException) {
                false
            }
            val expected = fixture.expectedDisposition == ExpectedDisposition.ACCEPT
            assertEquals(expected, accepted, "Fixture " + fixture.id + ": " + fixture.rationale)
        }
    }

    @Test
    fun nonFiniteInputsAndSubMinimumWallAxesAreRejected() {
        for (value in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> { BimPoint2(value, 0.0) }
        }
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val start = BimNode(BimNodeId("start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("end"), levelId, BimPoint2(0.9, 0.0))
        val wall = BimWall(BimWallId("short"), start.id, end.id, levelId, 0.0, 100.0, 2_500.0)
        assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(
                document,
                BimCommand.Batch(listOf(BimCommand.PutNode(start), BimCommand.PutNode(end), BimCommand.PutWall(wall)))
            )
        }
    }

    @Test
    fun decimalCoordinatesAreNotRoundedDuringModelConstruction() {
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val node = BimNode(BimNodeId("decimal"), levelId, BimPoint2(12.34, 56.78))
        val updated = BimCommandProcessor.execute(document, BimCommand.PutNode(node)).document
        assertEquals(12.34, updated.node(node.id)?.position?.xMm)
        assertEquals(56.78, updated.node(node.id)?.position?.yMm)
    }

    @Test
    fun translationOfEquivalentWallPreservesProjectedArea() {
        val source = BimDocument.empty()
        val sourceLevel = source.levels().single().id
        val sourceStart = BimNode(BimNodeId("source-a"), sourceLevel, BimPoint2(0.0, 0.0))
        val sourceEnd = BimNode(BimNodeId("source-b"), sourceLevel, BimPoint2(10.0, 0.0))
        val sourceWall = BimWall(BimWallId("same-wall"), sourceStart.id, sourceEnd.id, sourceLevel, 0.0, 5.0, 2.0)
        val first = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(listOf(
                BimCommand.PutNode(sourceStart), BimCommand.PutNode(sourceEnd), BimCommand.PutWall(sourceWall)
            ))
        ).document

        val translatedLevel = BimLevel(BimLevelId("translated-level"), "Trasladado", 100_000.0)
        val translatedStart = BimNode(
            BimNodeId("translated-a"), translatedLevel.id, BimPoint2(1_000_000.0, -1_000_000.0)
        )
        val translatedEnd = BimNode(
            BimNodeId("translated-b"), translatedLevel.id, BimPoint2(1_000_010.0, -1_000_000.0)
        )
        val translatedWall = BimWall(
            sourceWall.id, translatedStart.id, translatedEnd.id, translatedLevel.id, 0.0, 5.0, 2.0
        )
        val second = BimCommandProcessor.execute(
            BimDocument.empty(),
            BimCommand.Batch(listOf(
                BimCommand.PutLevel(translatedLevel),
                BimCommand.PutNode(translatedStart),
                BimCommand.PutNode(translatedEnd),
                BimCommand.PutWall(translatedWall)
            ))
        ).document

        val a = assertIsSuccess(BimPlanProjector.project(first, sourceLevel))
        val b = assertIsSuccess(BimPlanProjector.project(second, translatedLevel.id))
        assertEquals(a.wallRegions.sumOf { it.areaMm2 }, b.wallRegions.sumOf { it.areaMm2 }, 1e-8)
        assertEquals(a.wallRegions.single().contributingWallIds, b.wallRegions.single().contributingWallIds)
    }

    private fun assertIsSuccess(outcome: BimProjectionOutcome): BimPlanProjection =
        (outcome as? BimProjectionOutcome.Success)?.projection
            ?: throw AssertionError("La proyección debía ser válida: " + outcome)
}
