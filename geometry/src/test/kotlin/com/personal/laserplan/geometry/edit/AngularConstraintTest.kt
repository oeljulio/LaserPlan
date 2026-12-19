package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

class AngularConstraintTest {

    @Test
    fun losOchoAngulosConservanDireccionYLongitud() {
        val reference = Point2D(120.0, -40.0)
        val length = 800.0
        val expectedDirection = listOf(
            Pair(1.0, 0.0),
            Pair(1.0 / kotlin.math.sqrt(2.0), 1.0 / kotlin.math.sqrt(2.0)),
            Pair(0.0, 1.0),
            Pair(-1.0 / kotlin.math.sqrt(2.0), 1.0 / kotlin.math.sqrt(2.0)),
            Pair(-1.0, 0.0),
            Pair(-1.0 / kotlin.math.sqrt(2.0), -1.0 / kotlin.math.sqrt(2.0)),
            Pair(0.0, -1.0),
            Pair(1.0 / kotlin.math.sqrt(2.0), -1.0 / kotlin.math.sqrt(2.0))
        )
        AngularConstraint.ORTHO_45_DEGREES.forEachIndexed { index, angleDeg ->
            val radians = Math.toRadians(angleDeg)
            val target = Point2D(
                reference.x + length * cos(radians),
                reference.y + length * sin(radians)
            )
            val result = AngularConstraint.constrain(reference, target)
            val (ux, uy) = expectedDirection[index]
            assertEquals(
                "x en $angleDeg°",
                reference.x + length * ux,
                result.x,
                1e-9
            )
            assertEquals(
                "y en $angleDeg°",
                reference.y + length * uy,
                result.y,
                1e-9
            )
        }
    }

    @Test
    fun proyectaAlIncrementoDe45MasCercano() {
        val reference = Point2D(0.0, 0.0)

        val nearZero = AngularConstraint.constrain(reference, Point2D(100.0, 30.0))
        assertEquals(100.0, nearZero.x, 1e-9)
        assertEquals(0.0, nearZero.y, 1e-9)

        val nearFortyFive = AngularConstraint.constrain(reference, Point2D(100.0, 70.0))
        assertEquals(85.0, nearFortyFive.x, 1e-9)
        assertEquals(85.0, nearFortyFive.y, 1e-9)

        val nearNinety = AngularConstraint.constrain(reference, Point2D(10.0, 100.0))
        assertEquals(0.0, nearNinety.x, 1e-9)
        assertEquals(100.0, nearNinety.y, 1e-9)

        val nearOneEighty = AngularConstraint.constrain(reference, Point2D(-100.0, -20.0))
        assertEquals(-100.0, nearOneEighty.x, 1e-9)
        assertEquals(0.0, nearOneEighty.y, 1e-9)

        val nearTwoSeventy = AngularConstraint.constrain(reference, Point2D(20.0, -100.0))
        assertEquals(0.0, nearTwoSeventy.x, 1e-9)
        assertEquals(-100.0, nearTwoSeventy.y, 1e-9)
    }

    @Test
    fun empateExactoDe22_5RedondeaAlSiguienteAngulo() {
        val reference = Point2D(0.0, 0.0)
        val target = Point2D(100.0, 100.0 * tan(Math.toRadians(22.5)))
        val result = AngularConstraint.constrain(reference, target)
        assertEquals(result.x, result.y, 1e-9)
        assertEquals(45.0, Math.toDegrees(kotlin.math.atan2(result.y, result.x)), 1e-9)
    }

    @Test
    fun vectorNuloYDesactivadoNoAlteranElDestino() {
        val reference = Point2D(25.0, -15.0)
        assertEquals(reference, AngularConstraint.constrain(reference, reference))
        val target = Point2D(80.0, 40.0)
        assertEquals(target, AngularConstraint.apply(reference, target, enabled = false))
        assertEquals(target, AngularConstraint.apply(null, target, enabled = true))
    }

    @Test
    fun applyToSnapPreservaAjustesExplicitosAReferenciasGeometricas() {
        val reference = Point2D(0.0, 0.0)
        val snapPoint = Point2D(300.0, 100.0)
        listOf(
            SnapKind.VERTEX,
            SnapKind.WALL_ENDPOINT,
            SnapKind.MIDPOINT,
            SnapKind.INTERSECTION,
            SnapKind.WALL_AXIS,
            SnapKind.WALL_FACE,
            SnapKind.OPENING_EDGE,
            SnapKind.OPENING_CENTER,
            SnapKind.PERPENDICULAR,
            SnapKind.EXTENSION
        ).forEach { kind ->
            val candidate = SnapCandidate(snapPoint, kind, listOf(GeometryId("a")), 5.0, 50)
            val result = AngularConstraint.applyToSnap(
                reference,
                SnapResult(snapPoint, candidate),
                enabled = true
            )
            assertEquals("No debe proyectar $kind", snapPoint, result.point)
            assertSame(candidate, result.candidate)
        }
    }

    @Test
    fun applyToSnapProyectaFallbackDeRejillaYDescartaCandidatoSiCambiaElPunto() {
        val reference = Point2D(0.0, 0.0)
        val alignedGridPoint = Point2D(100.0, 0.0)
        val alignedCandidate = SnapCandidate(
            alignedGridPoint,
            SnapKind.GRID,
            emptyList(),
            3.0,
            20
        )
        val aligned = AngularConstraint.applyToSnap(
            reference,
            SnapResult(alignedGridPoint, alignedCandidate),
            enabled = true
        )
        assertEquals(alignedGridPoint, aligned.point)
        assertSame(alignedCandidate, aligned.candidate)

        val offAxisGridPoint = Point2D(100.0, 30.0)
        val offAxisCandidate = SnapCandidate(
            offAxisGridPoint,
            SnapKind.GRID,
            emptyList(),
            3.0,
            20
        )
        val constrained = AngularConstraint.applyToSnap(
            reference,
            SnapResult(offAxisGridPoint, offAxisCandidate),
            enabled = true
        )
        assertEquals(100.0, constrained.point.x, 1e-9)
        assertEquals(0.0, constrained.point.y, 1e-9)
        assertNull(constrained.candidate)
    }
}
