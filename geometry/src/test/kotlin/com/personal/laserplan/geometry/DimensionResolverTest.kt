package com.personal.laserplan.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DimensionResolverTest {

    private fun singleWall(
        model: GeometryModel,
        start: Point2D = Point2D(0.0, 0.0),
        end: Point2D = Point2D(5000.0, 0.0),
        thickness: Double = 200.0
    ): WallElement {
        val wallId = FloorPlan.createWallAt(model, start, end, thickness)
        return model.get(wallId) as WallElement
    }

    private fun changeWallThickness(
        model: GeometryModel,
        wallId: GeometryId,
        thicknessMm: Double
    ) {
        val wall = model.get(wallId) as WallElement
        val tx = model.beginTransaction()
        try {
            tx.applyChange(wall.copy(thicknessMm = thicknessMm))
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo cerrarse por el fallo de validación.
            }
            throw e
        }
    }

    private fun changeOpeningOffset(
        model: GeometryModel,
        openingId: GeometryId,
        newOffsetMm: Double
    ) {
        val opening = model.get(openingId) as WallOpeningElement
        val wall = model.get(opening.wallId) as WallElement
        val placement = PlanGeometry.openingSpan(wall, newOffsetMm, opening.widthMm)
        val tx = model.beginTransaction()
        try {
            tx.applyChange(
                opening.copy(
                    offsetFromStartMm = newOffsetMm,
                    placement = placement
                )
            )
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo cerrarse por el fallo de validación.
            }
            throw e
        }
    }

    @Test
    fun resuelveVertexRefEnHorizontalVerticalYAlineada() {
        val model = GeometryModel()
        val wall = singleWall(
            model,
            start = Point2D(0.0, 0.0),
            end = Point2D(3000.0, 4000.0)
        )
        val a = VertexRef(wall.startVertexId)
        val b = VertexRef(wall.endVertexId)

        val horizontal = DimensionResolver.resolveDimension(
            DimensionElement(
                GeometryId("d-h"),
                a,
                b,
                DimensionOrientation.HORIZONTAL,
                offsetMm = 500.0,
                tier = 1
            ),
            model
        )
        assertEquals(DimensionResolutionStatus.OK, horizontal.status)
        assertEquals(3000.0, horizontal.valueMm!!, 1e-9)
        assertEquals(Point2D(0.0, 2500.0), horizontal.lineStart)
        assertEquals(Point2D(3000.0, 2500.0), horizontal.lineEnd)
        assertEquals(Point2D(0.0, 1.0), horizontal.normal)
        assertEquals(Point2D(0.0, 1250.0), horizontal.extensionA!!.midpoint)
        assertEquals(Point2D(3000.0, 3250.0), horizontal.extensionB!!.midpoint)

        val vertical = DimensionResolver.resolveDimension(
            DimensionElement(
                GeometryId("d-v"),
                a,
                b,
                DimensionOrientation.VERTICAL,
                offsetMm = -700.0,
                tier = 1
            ),
            model
        )
        assertEquals(DimensionResolutionStatus.OK, vertical.status)
        assertEquals(4000.0, vertical.valueMm!!, 1e-9)
        // x = (0+3000)/2 - 700 = 800; lineStart usa y de A, lineEnd y de B
        assertEquals(Point2D(800.0, 0.0), vertical.lineStart)
        assertEquals(Point2D(800.0, 4000.0), vertical.lineEnd)
        assertEquals(Point2D(1.0, 0.0), vertical.normal)

        val aligned = DimensionResolver.resolveDimension(
            DimensionElement(
                GeometryId("d-a"),
                a,
                b,
                DimensionOrientation.ALIGNED,
                offsetMm = 100.0,
                tier = 1
            ),
            model
        )
        assertEquals(DimensionResolutionStatus.OK, aligned.status)
        assertEquals(5000.0, aligned.valueMm!!, 1e-9)
        // u=(0.6, 0.8), n=(-0.8, 0.6); desplazamiento de 100 mm
        assertEquals(-80.0, aligned.lineStart!!.x, 1e-9)
        assertEquals(60.0, aligned.lineStart!!.y, 1e-9)
        assertEquals(3000.0 - 80.0, aligned.lineEnd!!.x, 1e-9)
        assertEquals(4000.0 + 60.0, aligned.lineEnd!!.y, 1e-9)
        assertEquals(-0.8, aligned.normal!!.x, 1e-9)
        assertEquals(0.6, aligned.normal!!.y, 1e-9)
    }

    @Test
    fun normalAlineadaEsCanonicaIndependienteDelOrdenDeAnclas() {
        val model = GeometryModel()
        val wall = singleWall(
            model,
            start = Point2D(1000.0, 1000.0),
            end = Point2D(0.0, 0.0)
        )
        val a = VertexRef(wall.endVertexId)
        val b = VertexRef(wall.startVertexId)
        val dim = DimensionElement(
            GeometryId("d"),
            a,
            b,
            DimensionOrientation.ALIGNED,
            offsetMm = 200.0,
            tier = 1
        )
        val res = DimensionResolver.resolveDimension(dim, model)
        assertEquals(DimensionResolutionStatus.OK, res.status)
        assertEquals(java.lang.Math.sqrt(2.0) * 1000.0, res.valueMm!!, 1e-6)
        // u canónica (A->B normalizada) = (sqrt2/2, sqrt2/2), n=(-sqrt2/2, sqrt2/2)
        val inv = 1.0 / kotlin.math.sqrt(2.0)
        assertEquals(-inv, res.normal!!.x, 1e-9)
        assertEquals(inv, res.normal!!.y, 1e-9)
    }

    @Test
    fun moverVerticeActualizaValorSinMutarDimensionElement() {
        val model = GeometryModel()
        val wall = singleWall(model, Point2D(0.0, 0.0), Point2D(5000.0, 0.0))
        val dimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0
        )
        val before = model.get(dimId) as DimensionElement
        assertEquals(5000.0, DimensionResolver.resolveDimension(before, model).valueMm!!, 1e-9)

        FloorPlan.moveVertex(model, wall.endVertexId, Point2D(5200.0, 0.0))

        val after = model.get(dimId) as DimensionElement
        assertEquals(before, after)
        val resolution = DimensionResolver.resolveDimension(after, model)
        assertEquals(DimensionResolutionStatus.OK, resolution.status)
        assertEquals(5200.0, resolution.valueMm!!, 1e-9)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun espesorNoAlteraCotaAEjePeroSiACara() {
        val model = GeometryModel()
        val wall = singleWall(model, Point2D(0.0, 0.0), Point2D(5000.0, 0.0), 200.0)
        val axisDim = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0
        )
        val faceDim = DimensionPlan.create(
            model,
            WallFaceRef(wall.id, WallFace.LEFT, 0.0),
            WallFaceRef(wall.id, WallFace.RIGHT, 0.0),
            DimensionOrientation.VERTICAL,
            offsetMm = 500.0
        )

        assertEquals(
            5000.0,
            DimensionResolver.resolveDimension(model.get(axisDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        assertEquals(
            200.0,
            DimensionResolver.resolveDimension(model.get(faceDim) as DimensionElement, model).valueMm!!,
            1e-9
        )

        changeWallThickness(model, wall.id, 400.0)

        assertEquals(
            5000.0,
            DimensionResolver.resolveDimension(model.get(axisDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        assertEquals(
            400.0,
            DimensionResolver.resolveDimension(model.get(faceDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun huecoDesplazadoActualizaCotasDeBorde() {
        val model = GeometryModel()
        val wall = singleWall(model, Point2D(0.0, 0.0), Point2D(5000.0, 0.0), 200.0)
        val openingId = FloorPlan.addOpening(
            model,
            wall.id,
            OpeningType.DOOR,
            offsetFromStartMm = 1000.0,
            widthMm = 900.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT
        )
        val widthDim = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )
        val gapDim = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )

        assertEquals(
            900.0,
            DimensionResolver.resolveDimension(model.get(widthDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        assertEquals(
            1000.0,
            DimensionResolver.resolveDimension(model.get(gapDim) as DimensionElement, model).valueMm!!,
            1e-9
        )

        changeOpeningOffset(model, openingId, 1500.0)

        assertEquals(
            900.0,
            DimensionResolver.resolveDimension(model.get(widthDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        assertEquals(
            1500.0,
            DimensionResolver.resolveDimension(model.get(gapDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun huecoEnParedConEjeInvertidoResuelveYEvoluciona() {
        val model = GeometryModel()
        val wall = singleWall(
            model,
            start = Point2D(4000.0, 0.0),
            end = Point2D(0.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wall.id,
            OpeningType.WINDOW,
            offsetFromStartMm = 1000.0,
            widthMm = 900.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val widthDim = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )
        val gapDim = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0
        )
        assertEquals(
            900.0,
            DimensionResolver.resolveDimension(model.get(widthDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        assertEquals(
            1000.0,
            DimensionResolver.resolveDimension(model.get(gapDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        changeOpeningOffset(model, openingId, 1500.0)
        assertEquals(
            1500.0,
            DimensionResolver.resolveDimension(model.get(gapDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        assertEquals(
            900.0,
            DimensionResolver.resolveDimension(model.get(widthDim) as DimensionElement, model).valueMm!!,
            1e-9
        )
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarParedOHuecoDejaCotaHuerfanaSinValorInventado() {
        val model = GeometryModel()
        val wall = singleWall(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val dimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wall.id,
            OpeningType.WINDOW,
            offsetFromStartMm = 800.0,
            widthMm = 1000.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val openingDimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )

        FloorPlan.deleteWall(model, wall.id)

        val wallResolution = DimensionResolver.resolveDimension(
            model.get(dimId) as DimensionElement,
            model
        )
        assertEquals(DimensionResolutionStatus.ORPHANED, wallResolution.status)
        assertNull(wallResolution.valueMm)
        assertNotNull(wallResolution.reason)

        val openingResolution = DimensionResolver.resolveDimension(
            model.get(openingDimId) as DimensionElement,
            model
        )
        assertEquals(DimensionResolutionStatus.ORPHANED, openingResolution.status)
        assertNull(openingResolution.valueMm)

        // Borrar la pared no falla por cotas huérfanas; validatePlan las tolera.
        FloorPlan.validatePlan(model.snapshot())
        assertEquals(
            listOf(dimId, openingDimId).map { it.value }.sorted(),
            DimensionValidation.orphanedIds(model.snapshot()).map { it.value }.sorted()
        )
    }

    @Test
    fun anclaInvalidaYFueraDeRangoSeDistinguenDeHuerfana() {
        val model = GeometryModel()
        val wall = singleWall(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val vertexB = VertexRef(wall.endVertexId)

        val outOfRange = DimensionElement(
            GeometryId("out-range"),
            WallPointRef(wall.id, 1500.0),
            vertexB,
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        val outResolution = DimensionResolver.resolveDimension(outOfRange, model)
        assertEquals(DimensionResolutionStatus.INVALID, outResolution.status)
        assertNull(outResolution.valueMm)

        val wrongType = DimensionElement(
            GeometryId("wrong-type"),
            VertexRef(wall.id),
            vertexB,
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        val wrongResolution = DimensionResolver.resolveDimension(wrongType, model)
        assertEquals(DimensionResolutionStatus.INVALID, wrongResolution.status)

        val missing = DimensionElement(
            GeometryId("missing"),
            VertexRef(GeometryId("no-existe")),
            vertexB,
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        val missingResolution = DimensionResolver.resolveDimension(missing, model)
        assertEquals(DimensionResolutionStatus.ORPHANED, missingResolution.status)
        assertNull(missingResolution.valueMm)

        // Una ancla huérfana tiene prioridad sobre una inválida.
        val both = DimensionElement(
            GeometryId("both"),
            VertexRef(GeometryId("no-existe")),
            WallPointRef(wall.id, 1500.0),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 100.0,
            tier = 1
        )
        assertEquals(
            DimensionResolutionStatus.ORPHANED,
            DimensionResolver.resolveDimension(both, model).status
        )
    }

    @Test
    fun boundsSoloSeCalculanParaCotasResueltas() {
        val model = GeometryModel()
        val wall = singleWall(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val dim = DimensionElement(
            GeometryId("d"),
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0,
            tier = 1
        )
        val box = DimensionResolver.bounds(dim, model.snapshot())
        assertNotNull(box)
        assertEquals(0.0, box!!.min.x, 1e-9)
        assertEquals(2000.0, box.max.x, 1e-9)
        assertEquals(0.0, box.min.y, 1e-9)
        assertEquals(500.0, box.max.y, 1e-9)

        val orphan = dim.copy(
            id = GeometryId("orphan"),
            anchorA = VertexRef(GeometryId("no-existe"))
        )
        assertNull(DimensionResolver.bounds(orphan, model.snapshot()))
    }

    @Test
    fun dimensionElementNoExponeValorAlmacenadoYValidaParametros() {
        val model = GeometryModel()
        val wall = singleWall(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val a = VertexRef(wall.startVertexId)
        val b = VertexRef(wall.endVertexId)
        val offsetOk = runCatching {
            DimensionElement(GeometryId("x"), a, b, DimensionOrientation.HORIZONTAL, 100.0, 1)
        }.isSuccess
        assertTrue(offsetOk)

        val nanOffset = runCatching {
            DimensionElement(GeometryId("x"), a, b, DimensionOrientation.HORIZONTAL, Double.NaN, 1)
        }.isFailure
        assertTrue(nanOffset)

        val zeroTier = runCatching {
            DimensionElement(GeometryId("x"), a, b, DimensionOrientation.HORIZONTAL, 100.0, 0)
        }.isFailure
        assertTrue(zeroTier)

        val sameAnchor = runCatching {
            DimensionElement(GeometryId("x"), a, a, DimensionOrientation.HORIZONTAL, 100.0, 1)
        }.isFailure
        assertTrue(sameAnchor)

        val negativeOffset = runCatching {
            WallPointRef(wall.id, -1.0)
        }.isFailure
        assertTrue(negativeOffset)
    }
}
