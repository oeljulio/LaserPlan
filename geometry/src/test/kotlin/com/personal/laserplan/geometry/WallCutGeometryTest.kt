package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.edit.GeometryHit
import com.personal.laserplan.geometry.edit.HitTester
import com.personal.laserplan.geometry.jts.CutSubtractOutcome
import com.personal.laserplan.geometry.jts.JtsOverlayAdapter
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * F6.5.1.1 T4: vista derivada del recorte de huecos sobre RAW_UNION.
 */
class WallCutGeometryTest {

    private fun modelWithWall(
        lengthMm: Double = 1000.0,
        thicknessMm: Double = 200.0
    ): Triple<GeometryModel, GeometryId, WallElement> {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(lengthMm, 0.0),
            thicknessMm
        )
        return Triple(model, wallId, model.get(wallId) as WallElement)
    }

    private fun boundarySegmentsContaining(
        segments: List<Segment>,
        a: Point2D,
        b: Point2D
    ): List<Segment> {
        val tol = GeometryTolerances.JOIN_BOUNDARY_MATCH_MM * 10
        return segments.filter { seg ->
            (seg.start.distanceTo(a) <= tol && seg.end.distanceTo(b) <= tol) ||
                (seg.start.distanceTo(b) <= tol && seg.end.distanceTo(a) <= tol)
        }
    }

    @Test
    fun huellaCompartidaConRawUnionYRecorteSimpleDeHueco() {
        val (model, wallId, wall) = modelWithWall()
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val opening = model.get(openingId) as WallOpeningElement
        val footprint = PlanGeometry.openingFootprint(wall, opening)
        assertEquals(300.0 * 200.0, PlanGeometry.polygonAreaMm2(footprint), 1e-6)
        assertEquals(opening.placement.start, Point2D(200.0, 0.0))
        assertEquals(opening.placement.end, Point2D(500.0, 0.0))

        val snapshotBefore = model.snapshot()
        val joinResult = WallJoinResolver.resolve(snapshotBefore)
        assertTrue(joinResult is WallJoinResult.Success)
        val joinGeometry = (joinResult as WallJoinResult.Success).geometry
        val cut = WallCutResolver.resolve(snapshotBefore, joinResult)

        assertFalse(cut.isFallback)
        val outline = assertNotNull(cut.cutOutlineFor(wallId))
        assertEquals(700.0 * 200.0, outline.areaMm2(), 1e-6)
        assertEquals(2, outline.polygons.size)
        val cutOpening = assertNotNull(cut.openingCutFor(openingId))
        assertTrue(cutOpening.applied)
        assertNull(cutOpening.reason)
        assertEquals(2, cutOpening.jambSegments.size)

        val boundary = cut.cutBoundarySegmentsForWall(wallId)
        // Jambas presentes exactamente una vez (deduplicadas frente al contorno).
        val jambS = boundarySegmentsContaining(
            boundary, Point2D(200.0, -100.0), Point2D(200.0, 100.0)
        )
        val jambE = boundarySegmentsContaining(
            boundary, Point2D(500.0, -100.0), Point2D(500.0, 100.0)
        )
        assertEquals(1, jambS.size)
        assertEquals(1, jambE.size)
        // El modelo y RAW_UNION no se mutan.
        assertEquals(snapshotBefore, model.snapshot())
        val joinAfter = WallJoinResolver.resolve(model.snapshot()) as WallJoinResult.Success
        assertEquals(joinGeometry, joinAfter.geometry)
    }

    @Test
    fun multiplesHuecosDisjuntosSeRecortanIndividualmente() {
        val (model, wallId, _) = modelWithWall(lengthMm = 2000.0)
        val first = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val second = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 1000.0, 400.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        val cut = WallCutResolver.resolve(model.snapshot())
        assertFalse(cut.isFallback)
        assertTrue(cut.openingCutFor(first)!!.applied)
        assertTrue(cut.openingCutFor(second)!!.applied)
        val outline = cut.cutOutlineFor(wallId)!!
        assertEquals(3, outline.polygons.size)
        assertEquals((2000.0 - 300.0 - 400.0) * 200.0, outline.areaMm2(), 1e-6)
    }

    @Test
    fun huecoOcultoNoGeneraRecorteNiSimboloEnLaVistaPuraD2() {
        val (model, wallId, _) = modelWithWall(lengthMm = 1000.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        ElementStylePlan.setVisible(model, openingId, false)
        val snapshotWithHidden = model.snapshot()
        // El resolver puro debe imponer D-H2 por sí mismo, sin depender de que
        // el llamante haya pre-filtrado el snapshot visible.
        val cut = WallCutResolver.resolve(snapshotWithHidden)
        assertFalse(cut.isFallback)
        assertNull(cut.openingCutFor(openingId))
        assertEquals(1000.0 * 200.0, cut.cutOutlineFor(wallId)!!.areaMm2(), 1e-6)
        val boundary = cut.cutBoundarySegmentsForWall(wallId)
        assertTrue(
            boundarySegmentsContaining(
                boundary, Point2D(200.0, -100.0), Point2D(200.0, 100.0)
            ).isEmpty()
        )
    }

    @Test
    fun huecosEnExtremosDeduplicanJambaConExtremoDePared() {
        val (modelStart, wallStart, _) = modelWithWall(lengthMm = 600.0)
        val startOpening = FloorPlan.addOpening(
            modelStart, wallStart, OpeningType.DOOR, 0.0, 300.0, 2100.0, WallFace.LEFT
        )
        val cutStart = WallCutResolver.resolve(modelStart.snapshot())
        assertTrue(cutStart.openingCutFor(startOpening)!!.applied)
        val boundaryStart = cutStart.cutBoundarySegmentsForWall(wallStart)
        val startJamb = boundarySegmentsContaining(
            boundaryStart, Point2D(0.0, -100.0), Point2D(0.0, 100.0)
        )
        assertEquals(1, startJamb.size)
        val otherJamb = boundarySegmentsContaining(
            boundaryStart, Point2D(300.0, -100.0), Point2D(300.0, 100.0)
        )
        assertEquals(1, otherJamb.size)

        val (modelEnd, wallEnd, _) = modelWithWall(lengthMm = 600.0)
        val endOpening = FloorPlan.addOpening(
            modelEnd, wallEnd, OpeningType.DOOR, 300.0, 300.0, 2100.0, WallFace.LEFT
        )
        val cutEnd = WallCutResolver.resolve(modelEnd.snapshot())
        assertTrue(cutEnd.openingCutFor(endOpening)!!.applied)
        val boundaryEnd = cutEnd.cutBoundarySegmentsForWall(wallEnd)
        val endJamb = boundarySegmentsContaining(
            boundaryEnd, Point2D(600.0, -100.0), Point2D(600.0, 100.0)
        )
        assertEquals(1, endJamb.size)
    }

    @Test
    fun huecoQueVaciaParedConservaOutlineVacioYDiagnostico() {
        val (model, wallId, _) = modelWithWall(lengthMm = 500.0, thicknessMm = 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.PASSAGE, 0.0, 500.0, 2100.0, WallFace.LEFT
        )
        val cut = WallCutResolver.resolve(model.snapshot())
        assertFalse(cut.isFallback)
        val outline = assertNotNull(cut.cutOutlineFor(wallId))
        assertTrue(outline.polygons.isEmpty())
        assertEquals(0.0, outline.areaMm2(), 1e-9)
        val openingCut = assertNotNull(cut.openingCutFor(openingId))
        assertTrue(openingCut.applied)
        assertEquals(2, openingCut.jambSegments.size)
        assertTrue(cut.diagnostics.any { it.code == WallJoinDiagnosticCode.CUTOUT_EMPTY_REGION })
        // Una pared sin región visible no expone frontera de pared ni perfil
        // crudo; las jambas siguen en OpeningCut para el hueco.
        assertTrue(cut.cutBoundarySegmentsForWall(wallId).isEmpty())
        // No se dibuja perfil crudo: no hay región interior golpeable.
        val hit = HitTester.hitWall(model.snapshot(), Point2D(250.0, 0.0), 1.0, cut)
        assertNull(hit)
    }

    @Test
    fun coberturaInsuficienteEnUnionTNoRecortaParcialmenteYConservaDiagnostico() {
        val model = GeometryModel()
        // T con pared horizontal gruesa (300) y rama vertical fina (100).
        val left = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 300.0)
        val right = FloorPlan.createWallAt(model, Point2D(1000.0, 0.0), Point2D(2000.0, 0.0), 300.0)
        val branch = FloorPlan.createWallAt(model, Point2D(1000.0, 0.0), Point2D(1000.0, 1000.0), 100.0)
        val openingId = FloorPlan.addOpening(
            model, branch, OpeningType.DOOR, 20.0, 200.0, 2100.0, WallFace.LEFT
        )
        val snapshot = model.snapshot()
        val joinResult = WallJoinResolver.resolve(snapshot)
        assertTrue(joinResult is WallJoinResult.Success)
        val joinGeometry = (joinResult as WallJoinResult.Success).geometry
        val joinDiagnostic = joinGeometry.diagnostics.firstOrNull {
            it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN && it.openingId == openingId
        }
        assertNotNull(joinDiagnostic, "El escenario T debe producir cobertura insuficiente")
        assertTrue(joinDiagnostic!!.coverageFraction!! < 1.0)

        val cut = WallCutResolver.resolve(snapshot, joinResult)
        assertFalse(cut.isFallback)
        val cutOpening = assertNotNull(cut.openingCutFor(openingId))
        assertFalse(cutOpening.applied)
        assertNotNull(cutOpening.reason)
        assertTrue(cutOpening.jambSegments.isEmpty())
        assertTrue(cut.diagnostics.any { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN })
        assertTrue(cut.diagnostics.any {
            it.code == WallJoinDiagnosticCode.CUTOUT_OPENING_NOT_CONTAINED
        })
        // La región de la rama se conserva igual a RAW_UNION (sin recorte parcial).
        val rawOutline = joinGeometry.outlineFor(branch)
        val cutOutline = cut.cutOutlineFor(branch)
        assertEquals(rawOutline?.areaMm2() ?: 0.0, cutOutline?.areaMm2() ?: 0.0, 1e-6)
        assertTrue(cut.openingCutFor(openingId)!!.reason != null)
        assertNotNull(model.getOrNull(left))
        assertNotNull(model.getOrNull(right))
    }

    @Test
    fun unionesLYCruzOOblicuasConCoberturaInsuficienteNoRecortanParcialmente() {
        // L: horizontal gruesa + rama vertical fina.
        val lModel = GeometryModel()
        val lThick = FloorPlan.createWallAt(
            lModel, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 300.0
        )
        val lBranch = FloorPlan.createWallAt(
            lModel, Point2D(0.0, 0.0), Point2D(0.0, 1000.0), 100.0
        )
        val lOpening = FloorPlan.addOpening(
            lModel, lBranch, OpeningType.DOOR, 20.0, 200.0, 2100.0, WallFace.LEFT
        )
        assertInsufficientCoverageNoPartial(lModel, lBranch, lOpening, "L")
        assertNotNull(lThick)

        // Cruz: dos medias horizontales gruesas y dos ramas verticales finas.
        val crossModel = GeometryModel()
        FloorPlan.createWallAt(crossModel, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 300.0)
        FloorPlan.createWallAt(crossModel, Point2D(1000.0, 0.0), Point2D(2000.0, 0.0), 300.0)
        val crossUp = FloorPlan.createWallAt(
            crossModel, Point2D(1000.0, 0.0), Point2D(1000.0, 1000.0), 100.0
        )
        val crossDown = FloorPlan.createWallAt(
            crossModel, Point2D(1000.0, 0.0), Point2D(1000.0, -1000.0), 100.0
        )
        val crossOpening = FloorPlan.addOpening(
            crossModel, crossUp, OpeningType.DOOR, 20.0, 200.0, 2100.0, WallFace.LEFT
        )
        assertInsufficientCoverageNoPartial(crossModel, crossUp, crossOpening, "cruz")
        assertNotNull(crossDown)

        // Oblicua: horizontal gruesa + pared a 45° fina.
        val obliqueModel = GeometryModel()
        FloorPlan.createWallAt(obliqueModel, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 300.0)
        val oblique = FloorPlan.createWallAt(
            obliqueModel, Point2D(0.0, 0.0), Point2D(700.0, 700.0), 100.0
        )
        val obliqueOpening = FloorPlan.addOpening(
            obliqueModel, oblique, OpeningType.DOOR, 20.0, 200.0, 2100.0, WallFace.LEFT
        )
        assertInsufficientCoverageNoPartial(obliqueModel, oblique, obliqueOpening, "oblicua")
    }

    private fun assertInsufficientCoverageNoPartial(
        model: GeometryModel,
        wallId: GeometryId,
        openingId: GeometryId,
        label: String
    ) {
        val snapshot = model.snapshot()
        val join = WallJoinResolver.resolve(snapshot)
        assertTrue(join is WallJoinResult.Success, "$label: se esperaba Success")
        val geometry = (join as WallJoinResult.Success).geometry
        val near = geometry.diagnostics.firstOrNull {
            it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN && it.openingId == openingId
        }
        assertNotNull(near, "$label: debía diagnosticarse OPENING_NEAR_JOIN")
        val cut = WallCutResolver.resolve(snapshot, join)
        assertFalse(cut.isFallback, "$label: no debe ser fallback")
        val cutOpening = assertNotNull(cut.openingCutFor(openingId))
        assertFalse(cutOpening.applied, "$label: no debe recortarse parcialmente")
        assertNotNull(cutOpening.reason, "$label: debe exponer motivo")
        assertTrue(cutOpening.jambSegments.isEmpty())
        assertTrue(
            cut.diagnostics.any { it.code == WallJoinDiagnosticCode.CUTOUT_OPENING_NOT_CONTAINED },
            "$label: diagnóstico de cobertura insuficiente"
        )
        val rawArea = geometry.outlineFor(wallId)!!.areaMm2()
        val cutArea = cut.cutOutlineFor(wallId)!!.areaMm2()
        assertEquals(rawArea, cutArea, 1e-6, "$label: región RAW_UNION intacta")
    }

    @Test
    fun holguraMinimaConfiguradaImpideRecorteIndependiente() {
        val (model, wallId, _) = modelWithWall(lengthMm = 1000.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        val snapshot = model.snapshot()
        val options = WallJoinOptions(minimumOpeningClearanceMm = 200.0)
        val join = WallJoinResolver.resolve(snapshot, options)
        assertTrue(join is WallJoinResult.Success)
        val cut = WallCutResolver.resolve(snapshot, join, options)
        assertFalse(cut.isFallback)
        val cutOpening = assertNotNull(cut.openingCutFor(openingId))
        assertFalse(cutOpening.applied)
        val cutArea = cut.cutOutlineFor(wallId)!!.areaMm2()
        val joinArea = ((join as WallJoinResult.Success).geometry.outlineFor(wallId))!!.areaMm2()
        assertEquals(joinArea, cutArea, 1e-6)
        assertTrue(cut.diagnostics.any { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN })
    }

    @Test
    fun fallbackDeUnionSePropagaSinAplicarRecortes() {
        val (model, wallId, _) = modelWithWall()
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val snapshot = model.snapshot()
        val badOptions = WallJoinOptions(precisionGridMm = -1.0)
        val cut = WallCutResolver.resolve(snapshot, badOptions)
        assertTrue(cut.isFallback)
        assertFalse(cut.openingCutFor(openingId)!!.applied)
        assertTrue(cut.diagnostics.any { it.code == WallJoinDiagnosticCode.INVALID_PRECISION })
        val outline = cut.cutOutlineFor(wallId)!!
        assertEquals(1000.0 * 200.0, outline.areaMm2(), 1e-6)
    }

    @Test
    fun conflictoSinteticoDeHuecosProduceFallbackSinUnionBooleana() {
        val (model, wallId, wall) = modelWithWall(lengthMm = 1000.0)
        val o1 = WallOpeningElement(
            id = GeometryId("o1"),
            wallId = wallId,
            type = OpeningType.DOOR,
            offsetFromStartMm = 100.0,
            widthMm = 300.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 100.0, 300.0),
            doorConfig = DoorConfig.DEFAULT
        )
        val o2 = WallOpeningElement(
            id = GeometryId("o2"),
            wallId = wallId,
            type = OpeningType.DOOR,
            offsetFromStartMm = 200.0,
            widthMm = 300.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 200.0, 300.0),
            doorConfig = DoorConfig.DEFAULT
        )
        model.add(o1)
        model.add(o2)
        val snapshot = model.snapshot()
        val join = WallJoinResolver.resolve(snapshot)
        assertTrue(join is WallJoinResult.Success)
        val cut = WallCutResolver.resolve(snapshot, join)
        assertTrue(cut.isFallback)
        assertTrue(cut.diagnostics.any { it.code == WallJoinDiagnosticCode.CUTOUT_CONFLICT })
        assertFalse(cut.openingCutFor(o1.id)!!.applied)
        assertFalse(cut.openingCutFor(o2.id)!!.applied)
        // Geometría RAW_UNION sin recortes.
        val rawArea = (join as WallJoinResult.Success).geometry.outlineFor(wallId)!!.areaMm2()
        assertEquals(rawArea, cut.cutOutlineFor(wallId)!!.areaMm2(), 1e-6)
        assertEquals(snapshot, model.snapshot())
    }

    @Test
    fun limpiezaDeSliversYEliminacionDeAristasCortas() {
        val square = WallPolygon(
            listOf(
                Point2D(0.0, 0.0),
                Point2D(10.0, 0.0),
                Point2D(10.0, 10.0),
                Point2D(0.0, 10.0)
            )
        )
        val sliverSmall = WallPolygon(
            listOf(
                Point2D(0.0, 0.0),
                Point2D(0.005, 0.0),
                Point2D(0.005, 0.02),
                Point2D(0.0, 0.02)
            )
        ) // área 1e-4 exacta -> descartado
        val sliverKept = WallPolygon(
            listOf(
                Point2D(0.0, 0.0),
                Point2D(0.01, 0.0),
                Point2D(0.01, 0.02),
                Point2D(0.0, 0.02)
            )
        ) // área 2e-4 -> conservado
        val withShortEdge = WallPolygon(
            listOf(
                Point2D(0.0, 0.0),
                Point2D(5.0, 0.0),
                Point2D(5.0 + GeometryTolerances.JOIN_BOUNDARY_MATCH_MM / 2.0, 0.0),
                Point2D(10.0, 0.0),
                Point2D(10.0, 10.0),
                Point2D(0.0, 10.0)
            )
        )
        val cleaned = CutGeometryCleanup.cleanPolygons(
            listOf(square, sliverSmall, sliverKept, withShortEdge)
        )
        assertEquals(3, cleaned.size)
        val large = cleaned.filter { abs(it.areaMm2() - 100.0) < 1e-6 }
        assertEquals(2, large.size, "Ambos cuadrados de área 100 deben conservarse")
        assertEquals(
            listOf(4, 5),
            large.map { it.exterior.size }.sorted(),
            "El polígono con arista corta debe colapsar el vértice duplicado (5 vértices, no 6)"
        )
        assertTrue(cleaned.any { abs(it.areaMm2() - 2e-4) < 1e-9 })
        val edgeTolerance = GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
        for (polygon in cleaned) {
            val rings = listOf(polygon.exterior) + polygon.holes
            for (ring in rings) {
                for (i in ring.indices) {
                    val j = (i + 1) % ring.size
                    assertTrue(
                        ring[i].distanceTo(ring[j]) > edgeTolerance,
                        "No deben quedar aristas <= $edgeTolerance mm tras la limpieza"
                    )
                }
            }
        }
    }

    @Test
    fun recorteQueDejaSoloSliverLoDescartaYEmitDiagnosticoEmpty() {
        val model = GeometryModel()
        // Pared muy delgada: el resto de 1.5e-4 mm de longitud tiene área
        // 1.5e-6 mm² <= CUTOUT_SLIVER_AREA_MM2 y se descarta.
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(10.0, 0.0), 0.01,
            snapToleranceMm = 0.0
        )
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 0.0, 9.99985, 2100.0, WallFace.LEFT
        )
        val cut = WallCutResolver.resolve(model.snapshot())
        assertFalse(cut.isFallback)
        assertTrue(cut.openingCutFor(openingId)!!.applied)
        assertTrue(cut.cutOutlineFor(wallId)!!.polygons.isEmpty())
        assertTrue(cut.diagnostics.any { it.code == WallJoinDiagnosticCode.CUTOUT_EMPTY_REGION })
    }

    @Test
    fun cacheSeInvalidaPorRevisionYAmbitoYNoReutilizaGeometriaAntigua() {
        val (model, wallId, _) = modelWithWall(lengthMm = 2000.0)
        val first = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val cache = WallCutCache()
        val snapshot1 = model.snapshot()
        val revision1 = model.currentRevision()
        val join1 = WallJoinResolver.resolve(snapshot1)
        val cut1 = cache.resolve(snapshot1, revision1, "default", join1)
        assertTrue(cut1.openingCutFor(first)!!.applied)
        assertEquals(1L, cache.cacheMisses())
        cache.resolve(snapshot1, revision1, "default", join1)
        assertEquals(1L, cache.cacheHits())

        // Cambio de ámbito no reutiliza ni siquiera con misma revisión.
        cache.resolve(snapshot1, revision1, "otro-nivel", join1)
        assertEquals(2L, cache.cacheMisses())

        // Nueva revisión por modificación real del modelo: nuevo resultado.
        val second = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 1000.0, 300.0, 2100.0, WallFace.LEFT
        )
        val snapshot2 = model.snapshot()
        val revision2 = model.currentRevision()
        assertTrue(revision2 > revision1)
        val join2 = WallJoinResolver.resolve(snapshot2)
        val cut2 = cache.resolve(snapshot2, revision2, "default", join2)
        assertTrue(cut2.openingCutFor(first)!!.applied)
        assertTrue(cut2.openingCutFor(second)!!.applied)
        assertEquals(3L, cache.cacheMisses())

        // Cambio de visibilidad de un hueco (nueva revisión y snapshot visible).
        ElementStylePlan.setVisible(model, second, false)
        val visibleSnapshot = ElementStylePolicy.visibleElements(
            model.snapshot(),
            model.snapshotLayers()
        )
        val revision3 = model.currentRevision()
        assertTrue(revision3 > revision2)
        val cut3 = cache.resolve(
            visibleSnapshot,
            revision3,
            "default",
            WallJoinResolver.resolve(visibleSnapshot)
        )
        assertNull(cut3.openingCutFor(second))
        assertTrue(cut3.openingCutFor(first)!!.applied)

        val hitBefore = HitTester.hitWall(
            model.snapshot(),
            Point2D(350.0, 0.0),
            10.0,
            cut2
        )
        assertNull(hitBefore)
        val hitInside = HitTester.hitWall(
            model.snapshot(),
            Point2D(50.0, 0.0),
            10.0,
            cut2
        )
        assertTrue(hitInside is GeometryHit.Wall)
        assertEquals(wallId, hitInside.id)
    }

    @Test
    fun fronteraRecortadaEnUnionesLTCruzYOblicuasExcluyeInterfacesInternasConYSinHuecos() {
        val l = GeometryModel()
        val lHorizontal = FloorPlan.createWallAt(l, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0)
        val lVertical = FloorPlan.createWallAt(l, Point2D(0.0, 0.0), Point2D(0.0, 1200.0), 100.0)
        assertUnionCutScenario(
            label = "L",
            model = l,
            openings = listOf(
                Triple(lHorizontal, 300.0, 400.0),
                Triple(lVertical, 300.0, 400.0)
            )
        )

        val t = GeometryModel()
        val tLeft = FloorPlan.createWallAt(t, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0)
        val tRight = FloorPlan.createWallAt(t, Point2D(1500.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val tBranch = FloorPlan.createWallAt(t, Point2D(1500.0, 0.0), Point2D(1500.0, 1200.0), 100.0)
        assertNotNull(tRight)
        assertUnionCutScenario(
            label = "T",
            model = t,
            openings = listOf(
                Triple(tLeft, 300.0, 400.0),
                Triple(tBranch, 300.0, 400.0)
            )
        )
        val tCut = WallCutResolver.resolve(t.snapshot())
        assertTrue(
            tCut.cutBoundarySegmentsForWall(tBranch).none { segment ->
                abs(segment.start.y - 100.0) < 1e-6 &&
                    abs(segment.end.y - 100.0) < 1e-6 &&
                    minOf(segment.start.x, segment.end.x) >= 1450.0 - 1e-6 &&
                    maxOf(segment.start.x, segment.end.x) <= 1550.0 + 1e-6
            },
            "La rama T no debe exponer la interfaz interna con la pared pasante"
        )

        val cross = GeometryModel()
        val crossLeft = FloorPlan.createWallAt(
            cross, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0
        )
        val crossRight = FloorPlan.createWallAt(
            cross, Point2D(1500.0, 0.0), Point2D(3000.0, 0.0), 200.0
        )
        val crossUp = FloorPlan.createWallAt(
            cross, Point2D(1500.0, 0.0), Point2D(1500.0, 1200.0), 100.0
        )
        val crossDown = FloorPlan.createWallAt(
            cross, Point2D(1500.0, 0.0), Point2D(1500.0, -1000.0), 100.0
        )
        assertNotNull(crossRight)
        assertNotNull(crossDown)
        assertUnionCutScenario(
            label = "cruz",
            model = cross,
            openings = listOf(
                Triple(crossLeft, 300.0, 400.0),
                Triple(crossUp, 300.0, 400.0)
            )
        )

        val oblique = GeometryModel()
        FloorPlan.createWallAt(oblique, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        FloorPlan.createWallAt(oblique, Point2D(1000.0, -1000.0), Point2D(2000.0, 1000.0), 100.0)
        val obliqueHorizontal = wallStartingAt(oblique, Point2D(0.0, 0.0))
        val obliqueWall = wallStartingAt(oblique, Point2D(1000.0, -1000.0))
        assertUnionCutScenario(
            label = "oblicua",
            model = oblique,
            openings = listOf(
                Triple(obliqueHorizontal, 300.0, 400.0),
                Triple(obliqueWall, 300.0, 400.0)
            )
        )
    }

    private fun wallStartingAt(model: GeometryModel, point: Point2D): GeometryId =
        model.snapshot().values
            .filterIsInstance<WallElement>()
            .first { it.axis.start.distanceTo(point) <= 1e-3 }
            .id

    @Test
    fun fronteraRecortadaEnAnilloConservaAgujerosYAtribucion() {
        val ring = GeometryModel()
        FloorPlan.createRectangle(
            ring,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 1000.0),
            thicknessMm = 200.0,
            createRoom = false
        )
        val snapshot = ring.snapshot()
        val cut = WallCutResolver.resolve(snapshot)
        assertFalse(cut.isFallback)
        val hole = cut.boundaryLoops.firstOrNull { it.isHole }
        assertNotNull(hole, "El anillo debe conservar el agujero interior en boundaryLoops")
        assertTrue(hole.wallIds.size >= 2)
        assertCutBoundaryVisibleAndAttributed(snapshot, cut, "anillo sin huecos")

        val wall = snapshot.values
            .filterIsInstance<WallElement>()
            .sortedBy { it.id.value }
            .first()
        val openingId = FloorPlan.addOpening(
            ring, wall.id, OpeningType.WINDOW, 300.0, 300.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        val cutWithOpening = WallCutResolver.resolve(ring.snapshot())
        val openingCut = assertNotNull(cutWithOpening.openingCutFor(openingId))
        assertTrue(
            openingCut.applied,
            "El hueco del anillo debe recortarse (${openingCut.reason})"
        )
        assertCutBoundaryVisibleAndAttributed(
            ring.snapshot(),
            cutWithOpening,
            "anillo con hueco"
        )
    }

    @Test
    fun falloDeRecorteDevuelveFallbackCutoutFailedSinModificarRawUnion() {
        val (model, wallId, _) = modelWithWall(lengthMm = 1000.0, thicknessMm = 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val snapshot = model.snapshot()
        val joinResult = WallJoinResolver.resolve(snapshot)
        assertTrue(joinResult is WallJoinResult.Success)
        val joinGeometry = (joinResult as WallJoinResult.Success).geometry
        val originalOutline = joinGeometry.outlineFor(wallId)!!

        // Se fuerza un fallo de la operación de recorte con una región de
        // entrada inválida (lazo cruzado) en una vista RAW_UNION sintética.
        val invalidPolygon = WallPolygon(
            listOf(
                Point2D(0.0, -100.0),
                Point2D(1000.0, 100.0),
                Point2D(1000.0, -100.0),
                Point2D(0.0, 100.0)
            )
        )
        val syntheticOutline = WallOutline(wallId, listOf(invalidPolygon))
        val syntheticGeometry = joinGeometry.copy(
            outlines = joinGeometry.outlines.map { outline ->
                if (outline.wallId == wallId) syntheticOutline else outline
            }
        )
        val cut = WallCutResolver.resolve(snapshot, WallJoinResult.Success(syntheticGeometry))
        assertTrue(
            cut.isFallback,
            "Debe degradar a fallback; diagnósticos=${cut.diagnostics.map { it.code }}"
        )
        assertTrue(
            cut.diagnostics.any { it.code == WallJoinDiagnosticCode.CUTOUT_FAILED },
            "Debe emitirse CUTOUT_FAILED; diagnósticos=${cut.diagnostics.map { it.code }}"
        )
        val openingCut = assertNotNull(cut.openingCutFor(openingId))
        assertFalse(openingCut.applied)
        assertEquals("CUTOUT_FAILED", openingCut.reason)
        assertTrue(openingCut.jambSegments.isEmpty())
        // Fallback determinista: conserva la base de respaldo sin recortes y
        // no muta el modelo ni el RAW_UNION recomputado desde el modelo.
        val fallbackOutline = assertNotNull(cut.cutOutlineFor(wallId))
        assertEquals(wallId, fallbackOutline.wallId)
        assertEquals(syntheticOutline.polygons, fallbackOutline.polygons)
        assertEquals(snapshot, model.snapshot())
        val joinAfter = WallJoinResolver.resolve(model.snapshot())
        assertTrue(joinAfter is WallJoinResult.Success)
        assertEquals(joinGeometry, (joinAfter as WallJoinResult.Success).geometry)
        assertEquals(originalOutline, joinGeometry.outlineFor(wallId))
    }

    @Test
    fun adaptadorSubtractFootprintsDevuelveFailureAnteRegionInvalida() {
        val bowTie = WallPolygon(
            listOf(
                Point2D(0.0, 0.0),
                Point2D(100.0, 100.0),
                Point2D(100.0, 0.0),
                Point2D(0.0, 100.0)
            )
        )
        val footprint = listOf(
            Point2D(40.0, 40.0),
            Point2D(60.0, 40.0),
            Point2D(60.0, 60.0),
            Point2D(40.0, 60.0)
        )
        val outcome = JtsOverlayAdapter.subtractFootprints(
            region = listOf(bowTie),
            footprints = listOf(footprint),
            precisionGridMm = null
        )
        assertTrue(
            outcome is CutSubtractOutcome.Failure,
            "Una región inválida debe devolver CutSubtractOutcome.Failure"
        )
    }

    @Test
    fun resolverPuroRequiereSnapshotEfectivamenteVisiblePorCapa() {
        val (model, wallId, _) = modelWithWall(lengthMm = 1000.0, thicknessMm = 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val layerId = LayerPlan.createLayer(model, "Capa oculta")
        ElementStylePlan.setLayer(model, wallId, layerId)
        ElementStylePlan.setLayer(model, openingId, layerId)
        LayerPlan.updateLayer(model, layerId, "Capa oculta", visible = false)

        val rawSnapshot = model.snapshot()
        val layers = model.snapshotLayers()
        val wall = rawSnapshot[wallId] as WallElement
        val opening = rawSnapshot[openingId] as WallOpeningElement
        assertTrue(wall.visible && opening.visible, "La visibilidad propia sigue siendo true")
        assertFalse(ElementStylePolicy.isEffectivelyVisible(wall, layers))
        assertFalse(ElementStylePolicy.isEffectivelyVisible(opening, layers))

        // Precondicionado D-H2: el llamante entrega el snapshot efectivamente
        // visible; el resolutor puro no conoce catálogos de capas.
        val visibleSnapshot = ElementStylePolicy.visibleElements(rawSnapshot, layers)
        assertNull(visibleSnapshot[wallId])
        assertNull(visibleSnapshot[openingId])
        val hiddenCut = WallCutResolver.resolve(visibleSnapshot)
        assertFalse(hiddenCut.isFallback)
        assertTrue(hiddenCut.outlines.isEmpty())
        assertTrue(hiddenCut.openings.isEmpty())
        assertTrue(hiddenCut.boundaryLoops.isEmpty())

        // Capa bloqueada: sigue siendo visible para la vista derivada (se
        // recorta/dibuja); su exclusión es de interacción (ElementStylePolicy).
        LayerPlan.updateLayer(model, layerId, "Capa bloqueada", visible = true, locked = true)
        val visibleLayers = model.snapshotLayers()
        val visibleForRender = ElementStylePolicy.visibleElements(model.snapshot(), visibleLayers)
        val interactive = ElementStylePolicy.interactiveElements(model.snapshot(), visibleLayers)
        assertNotNull(visibleForRender[wallId])
        assertNotNull(visibleForRender[openingId])
        assertNull(interactive[wallId])
        assertNull(interactive[openingId])
        val lockedCut = WallCutResolver.resolve(visibleForRender)
        assertFalse(lockedCut.isFallback)
        assertTrue(lockedCut.openingCutFor(openingId)!!.applied)
        assertTrue(lockedCut.cutBoundarySegmentsForWall(wallId).isNotEmpty())
    }

    @Test
    fun cacheBajoContencionSostenidaNoCacheaRevisionInestable() {
        val (model, wallId, _) = modelWithWall(lengthMm = 2000.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 200.0, 300.0, 2100.0, WallFace.LEFT
        )
        val snapshot = model.snapshot()
        val cache = WallCutCache()
        var revisionReads = 0L
        val contention = cache.resolveConsistent(
            revisionProvider = {
                revisionReads++
                revisionReads
            },
            snapshotProvider = { snapshot },
            scopeKey = "default"
        )
        assertTrue(contention.openingCutFor(openingId)!!.applied)
        assertEquals(8L, revisionReads, "Deben agotarse los 4 intentos (2 lecturas cada uno)")
        assertEquals(1L, cache.cacheMisses())
        assertEquals(0L, cache.cacheHits())

        // La resolución no cacheada no deja una entrada asociada a una
        // revisión inestable: la siguiente consulta estable vuelve a calcular.
        val stableRevision = 100L
        val stable1 = cache.resolve(snapshot, stableRevision, "default")
        assertTrue(stable1.openingCutFor(openingId)!!.applied)
        assertEquals(2L, cache.cacheMisses())
        assertEquals(0L, cache.cacheHits())
        val stable2 = cache.resolve(snapshot, stableRevision, "default")
        assertSame(stable1, stable2)
        assertEquals(1L, cache.cacheHits())
    }

    @Test
    fun rendimientoYCachéConDoscientasParedesYCincuentaHuecos() {
        val elements = buildLargeCutElements(200, 50)
        val model = GeometryModel()
        val tx = model.beginTransaction()
        for ((id, element) in elements) tx.applyChange(element)
        tx.validateAll(emptyList(), emptyList())
        tx.commit(model)
        assertEquals(200, model.snapshot().values.count { it is WallElement })
        assertEquals(50, model.snapshot().values.count { it is WallOpeningElement })

        val cache = WallCutCache()
        val start = System.nanoTime()
        val first = cache.resolve(model)
        val resolveMs = (System.nanoTime() - start) / 1_000_000.0
        assertFalse(first.isFallback)
        assertEquals(200, first.outlines.size)
        assertEquals(50, first.openings.count { it.applied })
        assertTrue(first.boundaryLoops.isNotEmpty())
        assertTrue(first.boundaryLoops.all { it.wallIds.isNotEmpty() })
        assertEquals(1L, cache.cacheMisses())
        assertTrue(
            resolveMs < 10_000.0,
            "Recorte de 200 paredes + 50 huecos demasiado lento: $resolveMs ms"
        )

        val secondStart = System.nanoTime()
        val second = cache.resolve(model)
        val cacheMs = (System.nanoTime() - secondStart) / 1_000_000.0
        assertSame(first, second)
        assertEquals(1L, cache.cacheHits())
        assertTrue(cacheMs < 100.0, "Lectura de caché demasiado lenta: $cacheMs ms")
        assertEquals(elements, model.snapshot())
    }

    private fun assertUnionCutScenario(
        label: String,
        model: GeometryModel,
        openings: List<Triple<GeometryId, Double, Double>>
    ) {
        val beforeSnapshot = model.snapshot()
        val cutBefore = WallCutResolver.resolve(beforeSnapshot)
        assertCutBoundaryVisibleAndAttributed(beforeSnapshot, cutBefore, "$label sin huecos")
        for ((wallId, offset, width) in openings) {
            val openingId = FloorPlan.addOpening(
                model, wallId, OpeningType.DOOR, offset, width, 2100.0, WallFace.LEFT
            )
            val snapshot = model.snapshot()
            val cut = WallCutResolver.resolve(snapshot)
            val openingCut = assertNotNull(
                cut.openingCutFor(openingId),
                "$label: hueco visible ausente"
            )
            assertTrue(
                openingCut.applied,
                "$label: el hueco debe recortarse (${openingCut.reason})"
            )
            assertCutBoundaryVisibleAndAttributed(snapshot, cut, "$label con hueco")
        }
    }

    private fun assertCutBoundaryVisibleAndAttributed(
        snapshot: Map<GeometryId, GeometryElement>,
        cut: WallCutGeometry,
        label: String
    ) {
        assertFalse(cut.isFallback, "$label: no debe ser fallback")
        assertTrue(cut.boundaryLoops.isNotEmpty(), "$label: debe haber frontera visible")
        val visibleWallIds = snapshot.values
            .filterIsInstance<WallElement>()
            .filter { it.visible }
            .map { it.id }
            .toSet()
        for (loop in cut.boundaryLoops) {
            assertTrue(loop.wallIds.isNotEmpty(), "$label: bucle sin pared propietaria")
            assertTrue(
                loop.wallIds.all { it in visibleWallIds },
                "$label: bucle con pared inexistente"
            )
        }
        for (wall in snapshot.values.filterIsInstance<WallElement>()) {
            val outline = cut.cutOutlineFor(wall.id) ?: continue
            if (outline.polygons.isEmpty()) continue
            val segments = cut.cutBoundarySegmentsForWall(wall.id)
            assertTrue(segments.isNotEmpty(), "$label: ${wall.id.value} sin frontera visible")
            for (segment in segments) {
                val midpoint = segmentMidpoint(segment)
                val isJamb = coincidesWithAppliedJamb(segment, cut)
                assertTrue(
                    pointOnCutBoundaryLoops(midpoint, cut) || isJamb,
                    "$label: ${wall.id.value} devuelve un segmento fuera de la frontera " +
                        "visible recortada (${segment.start} -> ${segment.end})"
                )
                assertTrue(
                    outline.distanceToBoundary(midpoint) <=
                        GeometryTolerances.JOIN_BOUNDARY_MATCH_MM || isJamb,
                    "$label: ${wall.id.value} devuelve un segmento no atribuido a su " +
                        "frontera recortada (${segment.start} -> ${segment.end})"
                )
                if (isJamb) continue
                for (other in cut.outlines) {
                    if (other.wallId == wall.id || other.polygons.isEmpty()) continue
                    assertFalse(
                        other.distanceToBoundary(midpoint) >
                            GeometryTolerances.JOIN_BOUNDARY_MATCH_MM &&
                            other.contains(midpoint),
                        "$label: la frontera de ${wall.id.value} atraviesa el interior de " +
                            "${other.wallId.value}"
                    )
                }
            }
        }
    }

    private fun segmentMidpoint(segment: Segment): Point2D = Point2D(
        (segment.start.x + segment.end.x) / 2.0,
        (segment.start.y + segment.end.y) / 2.0
    )

    private fun pointOnCutBoundaryLoops(point: Point2D, cut: WallCutGeometry): Boolean {
        val tol = GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
        for (loop in cut.boundaryLoops) {
            for (i in loop.points.indices) {
                val a = loop.points[i]
                val b = loop.points[(i + 1) % loop.points.size]
                if (PlanGeometry.distancePointToSegment(point, Segment(a, b)) <= tol) return true
            }
        }
        return false
    }

    private fun coincidesWithAppliedJamb(segment: Segment, cut: WallCutGeometry): Boolean {
        val tol = GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
        return cut.openings
            .filter { it.applied }
            .flatMap { it.jambSegments }
            .any { jamb ->
                (segment.start.distanceTo(jamb.start) <= tol &&
                    segment.end.distanceTo(jamb.end) <= tol) ||
                    (segment.start.distanceTo(jamb.end) <= tol &&
                        segment.end.distanceTo(jamb.start) <= tol)
            }
    }

    private fun buildLargeCutElements(
        wallTarget: Int = 200,
        openingTarget: Int = 50
    ): Map<GeometryId, GeometryElement> {
        val rows = 9
        val cols = 10
        val cell = 3000.0
        val elements = LinkedHashMap<GeometryId, GeometryElement>()
        fun vid(r: Int, c: Int): GeometryId = GeometryId("v_${r}_${c}")
        for (r in 0..rows) for (c in 0..cols) {
            val id = vid(r, c)
            elements[id] = VertexElement(id, Point2D(c * cell, r * cell))
        }
        fun addWall(
            id: String,
            a: GeometryId,
            b: GeometryId,
            thickness: Double,
            height: Double = 2700.0
        ): GeometryId {
            val va = elements[a] as VertexElement
            val vb = elements[b] as VertexElement
            val gid = GeometryId(id)
            elements[gid] = WallElement(
                id = gid,
                startVertexId = a,
                endVertexId = b,
                thicknessMm = thickness,
                axis = Segment(va.position, vb.position),
                heightMm = height
            )
            return gid
        }
        val wallIds = ArrayList<GeometryId>()
        for (r in 0..rows) for (c in 0 until cols) {
            val thickness = if (r == 0 || r == rows) 240.0 else 120.0
            wallIds.add(addWall("w_h_${r}_${c}", vid(r, c), vid(r, c + 1), thickness))
        }
        for (r in 0 until rows) for (c in 0..cols) {
            val thickness = if (c == 0 || c == cols) 240.0 else 120.0
            wallIds.add(addWall("w_v_${r}_${c}", vid(r, c), vid(r + 1, c), thickness))
        }
        val spurVertex = GeometryId("v_spur")
        elements[spurVertex] = VertexElement(spurVertex, Point2D(-1000.0, rows * cell))
        wallIds.add(addWall("w_spur", spurVertex, vid(rows, 0), 240.0, 2800.0))
        assertEquals(wallTarget, wallIds.size)

        var openingCount = 0
        for ((idx, wallId) in wallIds.withIndex()) {
            if (openingCount >= openingTarget) break
            if (wallId.value == "w_spur") continue
            val wall = elements[wallId] as WallElement
            val offset = 300.0 + (idx % 3) * 50.0
            val width = 600.0
            if (offset + width > wall.lengthMm) continue
            val type = if (idx % 3 == 0) OpeningType.DOOR else OpeningType.WINDOW
            val height = if (type == OpeningType.DOOR) 2100.0 else 1200.0
            val face = if (idx % 2 == 0) WallFace.LEFT else WallFace.RIGHT
            val openingId = GeometryId("o_${openingCount}")
            val frame = if (type == OpeningType.WINDOW) 50.0 else null
            elements[openingId] = WallOpeningElement(
                id = openingId,
                wallId = wallId,
                type = type,
                offsetFromStartMm = offset,
                widthMm = width,
                heightMm = height,
                referenceFace = face,
                placement = PlanGeometry.openingSpan(wall, offset, width),
                frameDepthMm = frame,
                doorConfig = if (type == OpeningType.DOOR) DoorConfig.DEFAULT else null
            )
            openingCount++
        }
        assertEquals(openingTarget, openingCount)
        return elements
    }
}
