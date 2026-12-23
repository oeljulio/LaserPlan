package com.personal.laserplan.geometry.bim0

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Independent, test-only source-provenance oracle for axis-aligned rectangular inputs.
 *
 * Coordinate compression creates elementary cells; contributor sets are derived from
 * source coverage, then edge-connected cells with equal contributors form separate
 * regions. No production geometry is called and expected contributor sets are not
 * used by the partition algorithm. This is a bounded oracle, not a general overlay.
 */
class Bim0SourceProvenanceOracleTest {

    @Test
    fun src01DerivesSingleWallContributionFromItsInputRectangle() {
        val regions = partition(listOf(rect("W-01", "0", "0", "10", "1")))

        assertRegions(regions, listOf(setOf("W-01") to "10"))
        assertDecimalEquals("10", totalArea(regions))
    }

    @Test
    fun src02SeparatesExclusiveAndCommonContributionAreas() {
        val inputs = listOf(
            rect("W-01", "0", "0", "4", "2"),
            rect("W-02", "2", "0", "6", "2")
        )
        val regions = partition(inputs)

        assertRegions(
            regions,
            listOf(
                setOf("W-01") to "4",
                setOf("W-01", "W-02") to "4",
                setOf("W-02") to "4"
            )
        )
        // The overlap is included once in the physical partition, not once per wall.
        assertDecimalEquals("12", totalArea(regions))
        assertEquals(regions, partition(inputs.reversed()), "provenance must not depend on input order")
    }

    @Test
    fun src03KeepsDisjointRegionsAttributedToTheirDistinctSources() {
        val regions = partition(
            listOf(
                rect("W-01", "0", "0", "2", "2"),
                rect("W-02", "5", "0", "8", "2")
            )
        )

        assertRegions(
            regions,
            listOf(
                setOf("W-01") to "4",
                setOf("W-02") to "6"
            )
        )
        assertEquals(2, regions.size)
    }

    @Test
    fun src03DoesNotMergeDisconnectedPiecesThatShareTheSameContributorSet() {
        val regions = partition(
            listOf(
                rect("W-01", "0", "0", "6", "2"),
                rect("W-02", "2", "0", "4", "2")
            )
        )

        assertRegions(
            regions,
            listOf(
                setOf("W-01") to "4",
                setOf("W-01", "W-02") to "4",
                setOf("W-01") to "4"
            )
        )
        assertEquals(3, regions.size)
        assertDecimalEquals("12", totalArea(regions))
    }

    @Test
    fun src04CoincidentSourceRectanglesProduceOnePhysicalAreaWithBothContributors() {
        val regions = partition(
            listOf(
                rect("W-01", "0", "0", "5", "2"),
                rect("W-02", "0", "0", "5", "2")
            )
        )

        assertRegions(regions, listOf(setOf("W-01", "W-02") to "10"))
        assertEquals(1, regions.size)
        assertDecimalEquals("10", totalArea(regions))
    }

    private fun partition(rectangles: List<SourceRectangle>): List<Region> {
        require(rectangles.isNotEmpty())
        val xs = rectangles.flatMap { listOf(it.minX, it.maxX) }.distinct().sorted()
        val ys = rectangles.flatMap { listOf(it.minY, it.maxY) }.distinct().sorted()
        val cells = mutableListOf<Cell>()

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
                    cells += Cell(
                        xIndex,
                        yIndex,
                        contributors,
                        maxX.subtract(minX).multiply(maxY.subtract(minY))
                    )
                }
            }
        }

        val byPosition = cells.associateBy { it.xIndex to it.yIndex }
        val visited = mutableSetOf<Pair<Int, Int>>()
        val regions = mutableListOf<Region>()

        cells.forEach { start ->
            val startPosition = start.xIndex to start.yIndex
            if (!visited.add(startPosition)) return@forEach

            val queue = ArrayDeque<Cell>()
            queue.addLast(start)
            var area = BigDecimal.ZERO
            var cellCount = 0

            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                area = area.add(current.area)
                cellCount++

                val neighbors = listOf(
                    (current.xIndex - 1) to current.yIndex,
                    (current.xIndex + 1) to current.yIndex,
                    current.xIndex to (current.yIndex - 1),
                    current.xIndex to (current.yIndex + 1)
                )
                neighbors.forEach { position ->
                    val neighbor = byPosition[position] ?: return@forEach
                    if (neighbor.contributors == start.contributors && visited.add(position)) {
                        queue.addLast(neighbor)
                    }
                }
            }
            regions += Region(start.contributors, area, cellCount)
        }

        return regions.sortedWith(
            compareBy<Region> { it.contributors.joinToString("|") }
                .thenBy { it.area }
                .thenBy { it.cellCount }
        )
    }

    private fun assertRegions(actual: List<Region>, expected: List<Pair<Set<String>, String>>) {
        val expectedCanonical = expected.map { (contributors, area) ->
            contributors.toSortedSet() to BigDecimal(area)
        }.sortedWith(
            compareBy<Pair<Set<String>, BigDecimal>> { it.first.joinToString("|") }
                .thenBy { it.second }
        )
        val actualCanonical = actual.map { it.contributors to it.area }
        assertEquals(expectedCanonical.size, actualCanonical.size)
        expectedCanonical.zip(actualCanonical).forEach { (expectedRegion, actualRegion) ->
            assertEquals(expectedRegion.first, actualRegion.first)
            assertDecimalEquals(expectedRegion.second.toPlainString(), actualRegion.second)
        }
        assertTrue(actual.all { it.area > BigDecimal.ZERO && it.cellCount > 0 })
    }

    private fun totalArea(regions: List<Region>): BigDecimal =
        regions.fold(BigDecimal.ZERO) { total, region -> total.add(region.area) }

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

    private data class Cell(
        val xIndex: Int,
        val yIndex: Int,
        val contributors: Set<String>,
        val area: BigDecimal
    )

    private data class Region(
        val contributors: Set<String>,
        val area: BigDecimal,
        val cellCount: Int
    )

    private companion object {
        val TWO = BigDecimal("2")
    }
}
