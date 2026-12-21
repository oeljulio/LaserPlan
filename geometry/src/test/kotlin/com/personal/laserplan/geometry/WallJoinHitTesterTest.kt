package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.WallAnchor
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallJoinResolver
import com.personal.laserplan.geometry.WallJoinResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * HitTester sobre la geometría derivada RAW_UNION: regiones propietarias,
 * fronteras ambiguas, huecos, habitaciones, fallback y determinismo.
 */
class WallJoinHitTesterTest {

    @Test
    fun seleccionEnRegionCompartidaUsaPropietarioUnicoNoRamaRecortada() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branchId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        val snapshot = model.snapshot()
        val result = WallJoinResolver.resolve(snapshot)
        assertTrue(result is WallJoinResult.Success)
        val geometry = (result as WallJoinResult.Success).geometry
        val walls = snapshot.values.filterIsInstance<WallElement>()
        val throughIds = walls.map { it.id }.filter { it != branchId }

        // Punto en la zona de solape cruda: pertenece a una pared pasante, no a la rama.
        val overlapPoint = Point2D(1500.0, 50.0)
        val hit = HitTester.hitWall(model, overlapPoint, 10.0, result)
        assertNotNull(hit)
        assertTrue(hit.id in throughIds, "El punto de solape no debe seleccionar la rama recortada")
        assertTrue(geometry.outlineFor(branchId)!!.contains(overlapPoint).not())
        val containingOwners = geometry.outlines
            .filter { it.contains(overlapPoint) }
            .map { it.wallId }
            .sortedBy { it.value }
        assertEquals(containingOwners.first(), hit.id, "Desempate determinista por ID en frontera")

        // Punto exclusivo de la rama: propietario rama.
        val branchPoint = Point2D(1500.0, 500.0)
        val branchHit = HitTester.hitWall(model, branchPoint, 10.0, result)
        assertEquals(branchId, branchHit?.id)

        // Repetir desde otro orden de snapshot y con otra llamada produce el mismo resultado.
        val reordered = LinkedHashMap<GeometryId, com.personal.laserplan.geometry.GeometryElement>()
        for ((id, element) in snapshot.entries.reversed()) reordered[id] = element
        val reversedResult = WallJoinResolver.resolve(reordered)
        val hitAgain = HitTester.hitWall(model, overlapPoint, 10.0, reversedResult)
        assertEquals(hit.id, hitAgain?.id)
    }

    @Test
    fun huecoTienePrioridadSobreParedYSeleccion() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            500.0,
            900.0,
            2100.0,
            WallFace.LEFT
        )
        val result = WallJoinResolver.resolve(model.snapshot())
        assertTrue(result is WallJoinResult.Success)
        val pointOnOpening = Point2D(900.0, 0.0)
        val hit = HitTester.hit(model, pointOnOpening, 20.0, result)
        assertTrue(hit is GeometryHit.Opening)
        assertEquals(openingId, hit.id)
        val wallHit = HitTester.hitWall(model, pointOnOpening, 20.0, result)
        assertEquals(wallId, wallHit?.id)
    }

    @Test
    fun huecosCercanosSeDesempatanPorDistanciaYIdDeFormaDeterminista() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val first = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 200.0, 300.0, 1200.0, WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val second = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 900.0, 300.0, 1200.0, WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val result = WallJoinResolver.resolve(model.snapshot())
        assertTrue(result is WallJoinResult.Success)
        val nearFirst = Point2D(320.0, 0.0)
        val nearSecond = Point2D(980.0, 0.0)
        assertEquals(first, (HitTester.hit(model, nearFirst, 100.0, result) as GeometryHit.Opening).id)
        assertEquals(second, (HitTester.hit(model, nearSecond, 100.0, result) as GeometryHit.Opening).id)
        val firstHitAgain = HitTester.hit(model, nearFirst, 100.0, result)
        assertEquals(GeometryHit.Opening(first), firstHitAgain)
    }

    @Test
    fun puntoEnHuecoInteriorDeHabitacionNoGolpeaParedes() {
        val model = GeometryModel()
        val walls = listOf(
            FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0),
            FloorPlan.createWallAt(model, Point2D(1000.0, 0.0), Point2D(1000.0, 1000.0), 200.0),
            FloorPlan.createWallAt(model, Point2D(1000.0, 1000.0), Point2D(0.0, 1000.0), 200.0),
            FloorPlan.createWallAt(model, Point2D(0.0, 1000.0), Point2D(0.0, 0.0), 200.0)
        )
        val roomId = FloorPlan.createRoom(model, walls, "Sala")
        val snapshot = model.snapshot()
        val result = WallJoinResolver.resolve(snapshot)
        assertTrue(result is WallJoinResult.Success)
        val center = Point2D(500.0, 500.0)
        assertNull(HitTester.hitWall(model, center, 10.0, result))
        val roomHit = HitTester.hit(model, center, 10.0, result)
        assertTrue(roomHit is GeometryHit.Room)
        assertEquals(roomId, roomHit.id)

        // Un punto dentro del espesor de la pared sí golpea la pared, no la habitación.
        val wallPoint = Point2D(500.0, 50.0)
        val wallHit = HitTester.hit(model, wallPoint, 10.0, result)
        assertTrue(wallHit is GeometryHit.Wall)
        assertTrue((snapshot[wallHit.id] as WallElement).id == wallHit.id)
        assertNotNull((snapshot[roomId] as RoomElement).outline)
    }

    @Test
    fun fallbackDeterministaSeUsaEnHitTesterSinOcultarDiagnostico() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branchId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        FloorPlan.addOpening(model, branchId, OpeningType.DOOR, 20.0, 300.0, 2100.0, WallFace.LEFT)
        val snapshot = model.snapshot()
        val failResult = WallJoinResolver.resolve(
            snapshot,
            com.personal.laserplan.geometry.WallJoinOptions(
                openingJoinPolicy = com.personal.laserplan.geometry.OpeningJoinPolicy.FAIL
            )
        )
        assertTrue(failResult is WallJoinResult.Failure)
        val failure = failResult as WallJoinResult.Failure
        assertTrue(failure.fallback.isFallback)
        assertTrue(failure.diagnostics.isNotEmpty())
        val point = Point2D(1500.0, 500.0)
        val hit = HitTester.hitWall(model, point, 10.0, failure)
        assertNotNull(hit)
        assertTrue(failure.fallback.outlineFor(hit.id)?.contains(point) == true)
        val hitWithoutSupplied = HitTester.hitWall(model, point, 10.0)
        assertNotNull(hitWithoutSupplied)
    }

    @Test
    fun falloDeOverlayPorOpcionInvalidaDevuelveFallbackEIdentidadDeParedes() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val result = WallJoinResolver.resolve(
            model.snapshot(),
            com.personal.laserplan.geometry.WallJoinOptions(precisionGridMm = -1.0)
        )
        assertTrue(result is WallJoinResult.Failure)
        val failure = result as WallJoinResult.Failure
        assertTrue(failure.fallback.outlines.any { it.wallId == wallId })
        val hit = HitTester.hitWall(model, Point2D(500.0, 0.0), 10.0, failure)
        assertEquals(wallId, hit?.id)
    }
}
