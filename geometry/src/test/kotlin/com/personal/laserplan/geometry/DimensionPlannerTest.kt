package com.personal.laserplan.geometry

import kotlin.test.assertFailsWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DimensionPlannerTest {

    private fun addClosedPolygon(
        model: GeometryModel,
        points: List<Point2D>,
        thickness: Double = 200.0
    ): List<GeometryId> = points.indices.map { i ->
        FloorPlan.createWallAt(
            model,
            points[i],
            points[(i + 1) % points.size],
            thickness
        )
    }

    private fun removeElement(model: GeometryModel, id: GeometryId) {
        val tx = model.beginTransaction()
        try {
            tx.applyRemoval(id)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por el fallo de validación.
            }
            throw e
        }
    }

    @Test
    fun rectanguloGeneraCadenasExterioresSinDuplicados() {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(6000.0, 4000.0),
            thicknessMm = 200.0
        )

        val dims = DimensionPlanner.exterior(model.snapshot())

        assertTrue(dims.size >= 3)
        assertTrue(dims.map { it.chainId }.distinct().size >= 3)
        assertTrue(dims.all { it.generated })
        assertTrue(dims.all { it.tier == 3 })
        val keys = dims.map { DimensionValidation.dimensionKey(it) }
        assertEquals(keys.size, keys.toSet().size)

        val resolutions = dims.map { DimensionResolver.resolveDimension(it, model.snapshot()) }
        assertTrue(resolutions.all { it.status == DimensionResolutionStatus.OK })
        val horizontalValues = dims.zip(resolutions)
            .filter { (dim, _) -> dim.orientation == DimensionOrientation.HORIZONTAL }
            .map { (_, res) -> res.valueMm!! }
        val verticalValues = dims.zip(resolutions)
            .filter { (dim, _) -> dim.orientation == DimensionOrientation.VERTICAL }
            .map { (_, res) -> res.valueMm!! }
        assertEquals(listOf(6000.0, 6000.0), horizontalValues.sorted())
        assertEquals(listOf(4000.0, 4000.0), verticalValues.sorted())

        // Los lados opuestos quedan a lados opuestos respecto de las anclas.
        val horizontalOffsets = dims.filter { it.orientation == DimensionOrientation.HORIZONTAL }
            .map { it.offsetMm }
            .sorted()
        val verticalOffsets = dims.filter { it.orientation == DimensionOrientation.VERTICAL }
            .map { it.offsetMm }
            .sorted()
        assertTrue(horizontalOffsets.first() < 0.0 && horizontalOffsets.last() > 0.0)
        assertTrue(verticalOffsets.first() < 0.0 && verticalOffsets.last() > 0.0)

        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun formaEnLGeneraCadenasExterioresDeterministasSinDuplicados() {
        val model = GeometryModel()
        addClosedPolygon(
            model,
            listOf(
                Point2D(0.0, 0.0),
                Point2D(6000.0, 0.0),
                Point2D(6000.0, 3000.0),
                Point2D(3000.0, 3000.0),
                Point2D(3000.0, 5000.0),
                Point2D(0.0, 5000.0)
            )
        )

        val first = DimensionPlanner.exterior(model.snapshot())
        val second = DimensionPlanner.exterior(model.snapshot())

        assertTrue(first.size >= 3)
        assertTrue(first.map { it.chainId }.distinct().size >= 3)
        val keys = first.map { DimensionValidation.dimensionKey(it) }
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(
            first.map { DimensionValidation.dimensionKey(it) }.sorted(),
            second.map { DimensionValidation.dimensionKey(it) }.sorted()
        )
        assertTrue(
            first.all { dim ->
                val res = DimensionResolver.resolveDimension(dim, model.snapshot())
                res.status == DimensionResolutionStatus.OK && (res.valueMm ?: 0.0) > 0.0
            }
        )
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun ladoDivididoConHuecoGeneraTresNivelesYSumasCoincidenConTotal() {
        val model = GeometryModel()
        addClosedPolygon(
            model,
            listOf(
                Point2D(0.0, 0.0),
                Point2D(6000.0, 0.0),
                Point2D(6000.0, 4000.0),
                Point2D(3000.0, 4000.0),
                Point2D(0.0, 4000.0)
            )
        )
        val topWall = model.snapshot().values
            .filterIsInstance<WallElement>()
            .first { wall ->
                kotlin.math.abs(wall.axis.start.y - 4000.0) < 1e-6 &&
                    kotlin.math.abs(wall.axis.end.y - 4000.0) < 1e-6
            }
        FloorPlan.addOpening(
            model,
            topWall.id,
            OpeningType.WINDOW,
            offsetFromStartMm = 500.0,
            widthMm = 900.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            frameDepthMm = 1.0
        )

        val dims = DimensionPlanner.exterior(model.snapshot(), tiers = 3)
        val topDims = dims.filter { it.chainId.orEmpty().startsWith("exterior:TOP:") }
        val groups = topDims.groupBy { dim ->
            dim.chainId.orEmpty().substringBefore(":tier")
        }
        val threeTierGroup = groups.entries.firstOrNull { (_, list) ->
            list.map { it.tier }.toSet() == setOf(1, 2, 3)
        }
        assertNotNull("Debe existir un lado exterior con niveles 1, 2 y 3", threeTierGroup)
        val groupDims = threeTierGroup!!.value
        fun sumTier(tier: Int): Double = groupDims
            .filter { it.tier == tier }
            .sumOf { dim ->
                DimensionResolver.resolveDimension(dim, model.snapshot()).valueMm!!
            }
        assertEquals(1, groupDims.count { it.tier == 3 })
        val total = sumTier(3)
        assertEquals(6000.0, total, 1e-6)
        assertEquals(total, sumTier(2), 1e-6)
        assertEquals(total, sumTier(1), 1e-6)
        assertEquals(2, groupDims.count { it.tier == 2 })

        val keys = dims.map { DimensionValidation.dimensionKey(it) }
        assertEquals(keys.size, keys.toSet().size)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun addExteriorDimensionsEvitaDuplicadosYReemplazaSoloGeneradas() {
        val model = GeometryModel()
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(6000.0, 4000.0),
            thicknessMm = 200.0
        )
        val firstDims = DimensionPlanner.exterior(model.snapshot())
        val first = DimensionPlan.addExteriorDimensions(model, firstDims, replaceGenerated = false)
        assertEquals(firstDims.size, first.addedIds.size)
        assertEquals(0, first.skippedDuplicateCount)
        assertEquals(firstDims.size, model.snapshot().values.count { it is DimensionElement })

        val second = DimensionPlan.addExteriorDimensions(
            model,
            DimensionPlanner.exterior(model.snapshot()),
            replaceGenerated = false
        )
        assertEquals(0, second.addedIds.size)
        assertEquals(firstDims.size, second.skippedDuplicateCount)
        assertEquals(firstDims.size, model.snapshot().values.count { it is DimensionElement })

        // Una cota manual no generada debe sobrevivir a la regeneración.
        val vertices = model.snapshot().values.filterIsInstance<VertexElement>()
        val bottomLeft = vertices.minByOrNull { it.position.x + it.position.y }!!
        val topRight = vertices.maxByOrNull { it.position.x + it.position.y }!!
        val manualId = DimensionPlan.create(
            model,
            VertexRef(bottomLeft.id),
            VertexRef(topRight.id),
            DimensionOrientation.ALIGNED,
            offsetMm = 0.0,
            generated = false
        )

        val replaced = DimensionPlan.addExteriorDimensions(
            model,
            DimensionPlanner.exterior(model.snapshot()),
            replaceGenerated = true
        )
        assertEquals(firstDims.size, replaced.removedIds.size)
        assertEquals(firstDims.size, replaced.addedIds.size)
        assertNotNull(model.getOrNull(manualId))
        val dimsAfter = model.snapshot().values.filterIsInstance<DimensionElement>()
        assertEquals(firstDims.size + 1, dimsAfter.size)
        assertEquals(firstDims.size, dimsAfter.count { it.generated })
        assertEquals(1, dimsAfter.count { !it.generated })
        FloorPlan.validatePlan(model.snapshot())
        assertTrue(rectangle.wallIds.isNotEmpty())
    }

    @Test
    fun regeneracionTrasHuerfanaLimpiaGeneradasYConservadasValidas() {
        val model = GeometryModel()
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(6000.0, 4000.0),
            thicknessMm = 200.0
        )
        val topWall = model.snapshot().values
            .filterIsInstance<WallElement>()
            .first { wall ->
                kotlin.math.abs(wall.axis.start.y - 4000.0) < 1e-6 &&
                    kotlin.math.abs(wall.axis.end.y - 4000.0) < 1e-6
            }
        val openingId = FloorPlan.addOpening(
            model,
            topWall.id,
            OpeningType.WINDOW,
            offsetFromStartMm = 1000.0,
            widthMm = 1200.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val added = DimensionPlan.addExteriorDimensions(
            model,
            DimensionPlanner.exterior(model.snapshot()),
            replaceGenerated = false
        )
        assertTrue(added.addedIds.isNotEmpty())
        assertTrue(
            model.snapshot().values.filterIsInstance<DimensionElement>()
                .any { dim ->
                    dim.anchorA is OpeningEdgeRef || dim.anchorB is OpeningEdgeRef
                }
        )

        removeElement(model, openingId)
        val orphanedAfterDelete = DimensionValidation.orphanedIds(model.snapshot())
        assertTrue(orphanedAfterDelete.isNotEmpty())
        FloorPlan.validatePlan(model.snapshot())

        val regenerated = DimensionPlan.addExteriorDimensions(
            model,
            DimensionPlanner.exterior(model.snapshot()),
            replaceGenerated = true
        )
        assertTrue(regenerated.removedIds.isNotEmpty())
        assertTrue(regenerated.addedIds.isNotEmpty())
        assertTrue(DimensionValidation.orphanedIds(model.snapshot()).isEmpty())
        assertTrue(DimensionValidation.unresolvedIds(model.snapshot()).isEmpty())
        FloorPlan.validatePlan(model.snapshot())
        assertTrue(rectangle.wallIds.isNotEmpty())
    }

    @Test
    fun sinContornoExteriorCerradoLanzaError() {
        assertFailsWith<InvalidGeometryException> {
            DimensionPlanner.exterior(emptyMap())
        }
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        assertFailsWith<InvalidGeometryException> {
            DimensionPlanner.exterior(model.snapshot())
        }
    }

    @Test
    fun plannerValidaTiersYEspaciado() {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            thicknessMm = 200.0
        )
        assertFailsWith<IllegalArgumentException> {
            DimensionPlanner.exterior(model.snapshot(), tiers = 0)
        }
        assertFailsWith<IllegalArgumentException> {
            DimensionPlanner.exterior(model.snapshot(), tiers = 4)
        }
        assertFailsWith<IllegalArgumentException> {
            DimensionPlanner.exterior(model.snapshot(), tierSpacingMm = 0.0)
        }
        val shallow = DimensionPlanner.exterior(model.snapshot(), tiers = 1)
        assertTrue(shallow.isNotEmpty())
        assertFalse(shallow.any { it.tier > 1 })
    }
}
