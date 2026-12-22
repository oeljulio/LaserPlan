package com.personal.laserplan.geometry.bim0

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Independent, test-only source-provenance oracle for axis-aligned rectangular inputs.
 *
 * The oracle partitions the coordinate-compressed plane into elementary cells and
 * derives each cell's contributor set from rectangle coverage. It does not call
 * production geometry or encode the expected contributor sets in the algorithm.
 * This is deliberately a bounded oracle, not a general polygon overlay.
 */
class Bim0SourceProvenanceOracleTest {

    @Test
    fun src01DerivesSingleWallContributionFromItsInputRectangle() {
        val result = partition(listOf(rect("W-01", "0", "0", "10", "1")))

        assertAreas(result, mapOf(setOf("W-01") to "10"))
        assertDecimalEquals("10", result.values.fold(BigDecimal.ZERO, BigDecimal::add))
    }

    @Test
    fun src02SeparatesExclusiveAndCommonContributionAreas() {
        val result = partition(
            listOf(
                rect("W-01", "0", "0", "4", "2"),
                rect("W-02", "2", "0", "6", "2")
            )
        )

        assertAreas(
            result,
            mapOf(
                setOf("W-01") to "4",
                setOf("W-01", "W-02") to "4",
                setOf("W-02") to "4"
            )
        )
        // The overlap is included once in the physical partition, not once per wall.
        assertDecimalEquals("12", result.values.fold(BigDecimal.ZERO, BigDecimal::add))
    }

    @Test
    fun src03KeepsDisjointRegionsAttributedToTheirDistinctSources() {
        val result = partition(
            listOf(
                rect("W-01", "0", "0", "2", "2"),
                rect("W-02", "5", "0", "8", "2")
            )
        )

        assertAreas(
            result,
            mapOf(
                setOf("W-01") to "4",
                setOf("W-02") to "6"
            )
        )
        assertEquals(2, result.size)
    }

    @Test
    fun src04CoincidentSourceRectanglesProduceOnePhysicalAreaWithBothContributors() {
        val result = partition(
            listOf(
                rect("W-01", "0", "0", "5", "2"),
                rect("W-02", "0", "0", "5", "2")
            )
        )

        assertAreas(result, mapOf(setOf("W-01", "W-02") to "10"))
        assertEquals(1, result.size)
        assertDecimalEquals("10", result.values.single())
    }

    private fun partition(rectangles: List<SourceRectangle>): Map<Set<String>, BigDecimal> {
        require(rectangles.isNotEmpty())
        val xs = rectangles.flatMap { listOf(it.minX, it.maxX) }.distinct().sorted()
        val ys = rectangles.flatMap { listOf(it.minY, it.maxY) }.distinct().sorted()
        val areasByContributors = linkedMapOf<Set<String>, BigDecimal>()

        for (xIndex in 0 until xs.lastIndex) {
            for (yIndex in 0 until ys.lastIndex) {
                val minX = xs[xIndex]
                val maxX = xs[xIndex + 1]
                val minY = ys[yIndex]
                val maxY = ys[yIndex + 1]
                val sampleX = minX.add(maxX).divide(TWO)
                val sampleY = minY.add(maxY).divide(TWO)
                val contributors = rectangles
                    .filter { it.contains(sampleX, sampleY) }
                    .map { it.wallId }
                    .toSortedSet()

                if (contributors.isNotEmpty()) {
                    val cellArea = maxX.subtract(minX).multiply(maxY.subtract(minY))
                    areasByContributors[contributors] =
                        (areasByContributors[contributors] ?: BigDecimal.ZERO).add(cellArea)
                }
            }
        }
        return areasByContributors
    }

    private fun assertAreas(
        actual: Map<Set<String>, BigDecimal>,
        expected: Map<Set<String>, String>
    ) {
        assertEquals(expected.keys, actual.keys)
        expected.forEach { (contributors, area) ->
            assertDecimalEquals(area, requireNotNull(actual[contributors]))
        }
        assertTrue(actual.values.all { it > BigDecimal.ZERO })
    }

    private fun assertDecimalEquals(expected: String, actual: BigDecimal) {
        assertEquals(0, BigDecimal(expected).compareTo(actual))
    }

    private fun rect(id: String, x1: String, y1: String, x2: String, y2: String) =
        SourceRectangle(
            id,
            BigDecimal(x1),
            BigDecimal(y1),
            BigDecimal(x2),
            BigDecimal(y2)
        )

    private data class SourceRectangle(
        val wallId: String,
        val minX: BigDecimal,
        val minY: BigDecimal,
        val maxX: BigDecimal,
        val maxY: BigDecimal
    ) {
        init {
            require(minX < maxX && minY < maxY)
        }

        fun contains(x: BigDecimal, y: BigDecimal): Boolean =
            x >= minX && x < maxX && y >= minY && y < maxY
    }

    private companion object {
        val TWO = BigDecimal("2")
    }
}
