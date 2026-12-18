package com.personal.laserplan.geometry

import kotlin.test.assertFailsWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DimensionValidationTest {

    private fun modelWithWall(): Pair<GeometryModel, WallElement> {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(3000.0, 1000.0),
            200.0
        )
        return model to (model.get(wallId) as WallElement)
    }

    @Test
    fun dimensionPlanRechazaDuplicadoConAnclasInvertidasYMismaOrientacion() {
        val (model, wall) = modelWithWall()
        val a = VertexRef(wall.startVertexId)
        val b = VertexRef(wall.endVertexId)
        DimensionPlan.create(
            model,
            a,
            b,
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )

        val error = assertFailsWith<InvalidGeometryException> {
            DimensionPlan.create(
                model,
                b,
                a,
                DimensionOrientation.HORIZONTAL,
                offsetMm = -300.0
            )
        }
        assertTrue(error.message.orEmpty().contains("Ya existe una cota"))

        // Distinta orientación sí es una medida distinta permitida.
        val verticalId = DimensionPlan.create(
            model,
            a,
            b,
            DimensionOrientation.VERTICAL,
            offsetMm = 300.0
        )
        assertNotNull(model.getOrNull(verticalId))
        assertEquals(2, model.snapshot().values.count { it is DimensionElement })
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun dimensionPlanRechazaAnclaInexistenteODegenerada() {
        val (model, wall) = modelWithWall()
        val missing = VertexRef(GeometryId("no-existe"))
        assertFailsWith<InvalidGeometryException> {
            DimensionPlan.create(
                model,
                missing,
                VertexRef(wall.endVertexId),
                DimensionOrientation.HORIZONTAL
            )
        }
        assertFailsWith<InvalidGeometryException> {
            DimensionPlan.create(
                model,
                VertexRef(wall.startVertexId),
                VertexRef(wall.startVertexId),
                DimensionOrientation.HORIZONTAL
            )
        }
        // Dos anclas distintas en el mismo punto producen medida degenerada.
        assertFailsWith<InvalidGeometryException> {
            DimensionPlan.create(
                model,
                VertexRef(wall.startVertexId),
                WallPointRef(wall.id, 0.0),
                DimensionOrientation.VERTICAL
            )
        }
    }

    @Test
    fun validatePlanDetectaDuplicadosConstruidosEnElModelo() {
        val (model, wall) = modelWithWall()
        val a = VertexRef(wall.startVertexId)
        val b = VertexRef(wall.endVertexId)
        val first = DimensionElement(
            GeometryId("d1"),
            a,
            b,
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        val duplicate = DimensionElement(
            GeometryId("d2"),
            b,
            a,
            DimensionOrientation.HORIZONTAL,
            offsetMm = 400.0,
            tier = 2
        )
        model.add(first)
        model.add(duplicate)

        assertEquals(1, DimensionValidation.findDuplicates(model.snapshot()).size)
        assertEquals(
            listOf("d1", "d2"),
            DimensionValidation.findDuplicates(model.snapshot()).single().map { it.value }.sorted()
        )
        assertFailsWith<TransactionException> {
            FloorPlan.validatePlan(model.snapshot())
        }
    }

    @Test
    fun validatePlanRechazaAnclaExistenteDeTipoIncorrecto() {
        val (model, wall) = modelWithWall()
        val wrong = DimensionElement(
            GeometryId("wrong"),
            VertexRef(wall.id),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        model.add(wrong)
        assertFailsWith<TransactionException> {
            FloorPlan.validatePlan(model.snapshot())
        }
        assertEquals(
            DimensionResolutionStatus.INVALID,
            DimensionResolver.resolveDimension(wrong, model.snapshot()).status
        )
    }

    @Test
    fun validatePlanPermiteAnclaInexistenteParaConservarEstadoHuerfano() {
        val (model, wall) = modelWithWall()
        val orphan = DimensionElement(
            GeometryId("orphan"),
            VertexRef(GeometryId("no-existe")),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        model.add(orphan)

        // No debe lanzar: la cota huérfana se diagnostica, no invalida el plano.
        FloorPlan.validatePlan(model.snapshot())
        assertEquals(listOf(orphan.id), DimensionValidation.orphanedIds(model.snapshot()))
        assertEquals(listOf(orphan.id), DimensionValidation.unresolvedIds(model.snapshot()))
        val resolution = DimensionResolver.resolveDimension(orphan, model.snapshot())
        assertEquals(DimensionResolutionStatus.ORPHANED, resolution.status)
        assertEquals(null, resolution.valueMm)
    }

    @Test
    fun unresolvedIdsIncluyeInvalidYHuerfanas() {
        val (model, wall) = modelWithWall()
        val orphan = DimensionElement(
            GeometryId("orphan"),
            VertexRef(GeometryId("no-existe")),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        val invalid = DimensionElement(
            GeometryId("invalid"),
            WallPointRef(wall.id, 4000.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        model.add(orphan)
        model.add(invalid)
        FloorPlan.validatePlan(model.snapshot())

        assertEquals(listOf(orphan.id), DimensionValidation.orphanedIds(model.snapshot()))
        assertEquals(
            listOf("invalid", "orphan"),
            DimensionValidation.unresolvedIds(model.snapshot()).map { it.value }.sorted()
        )
    }

    @Test
    fun clavesIgnoranOrdenTierOffsetYChainId() {
        val (_, wall) = modelWithWall()
        val a = VertexRef(wall.startVertexId)
        val b = VertexRef(wall.endVertexId)
        val first = DimensionElement(
            GeometryId("d1"),
            a,
            b,
            DimensionOrientation.ALIGNED,
            offsetMm = 100.0,
            tier = 1,
            chainId = "c1"
        )
        val second = DimensionElement(
            GeometryId("d2"),
            b,
            a,
            DimensionOrientation.ALIGNED,
            offsetMm = 900.0,
            tier = 3,
            chainId = "c2"
        )
        assertEquals(
            DimensionValidation.dimensionKey(first),
            DimensionValidation.dimensionKey(second)
        )
        val third = second.copy(orientation = DimensionOrientation.HORIZONTAL)
        assertTrue(
            DimensionValidation.dimensionKey(first) != DimensionValidation.dimensionKey(third)
        )
    }
}
