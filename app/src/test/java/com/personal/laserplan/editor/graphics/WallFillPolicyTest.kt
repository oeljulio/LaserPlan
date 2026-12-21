package com.personal.laserplan.editor.graphics

import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallCutResolver
import com.personal.laserplan.geometry.WallJoinOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresión I-1: en fallback los perfiles crudos de paredes adyacentes se
 * solapan en uniones L/T; con `EVEN_ODD` el solape quedaría sin relleno. La
 * política debe usar `NON_ZERO` y la geometría de respaldo debe conservar
 * ambos perfiles solapados para que el relleno de diagnóstico no tenga huecos.
 */
class WallFillPolicyTest {

    private fun fallbackCut(model: GeometryModel) = WallCutResolver.resolve(
        model.snapshot(),
        WallJoinOptions(precisionGridMm = -1.0)
    )

    private fun assertOverlapPoint(
        model: GeometryModel,
        point: Point2D,
        firstWall: GeometryId,
        secondWall: GeometryId,
        label: String
    ) {
        val cut = fallbackCut(model)
        assertTrue("$label: debe ser fallback", cut.isFallback)
        assertTrue("$label: debe conservar al menos dos perfiles", cut.outlines.size >= 2)
        assertEquals(
            "$label fallback debe rellenar solapes con NON_ZERO",
            WallFillRule.NON_ZERO,
            WallFillPolicy.ruleFor(cut)
        )
        val first = requireNotNull(cut.cutOutlineFor(firstWall))
        val second = requireNotNull(cut.cutOutlineFor(secondWall))
        assertTrue("$label: el punto debe estar dentro de la primera pared", first.contains(point))
        assertTrue("$label: el punto debe estar dentro de la segunda pared", second.contains(point))
        assertFalse(
            "$label: el solape no puede ser vacío (EVEN_ODD dejaría un hueco)",
            first.polygons.sumOf { it.areaMm2() } <= 0.0 ||
                second.polygons.sumOf { it.areaMm2() } <= 0.0
        )
    }

    @Test
    fun fallbackEnUnionLParedSolapadaUsaNonZero() {
        val model = GeometryModel()
        val horizontal = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0
        )
        val vertical = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(0.0, 1200.0), 100.0
        )
        // Solape de perfiles crudos en la esquina: x∈[0,50], y∈[0,100].
        assertOverlapPoint(
            model = model,
            point = Point2D(25.0, 50.0),
            firstWall = horizontal,
            secondWall = vertical,
            label = "L"
        )
    }

    @Test
    fun fallbackEnUnionTRamaSolapadaUsaNonZero() {
        val model = GeometryModel()
        val left = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0
        )
        val right = FloorPlan.createWallAt(
            model, Point2D(1500.0, 0.0), Point2D(3000.0, 0.0), 200.0
        )
        val branch = FloorPlan.createWallAt(
            model, Point2D(1500.0, 0.0), Point2D(1500.0, 1200.0), 100.0
        )
        requireNotNull(right)
        // Solape de perfiles crudos en la unión T: x∈[1450,1500], y∈[0,100].
        assertOverlapPoint(
            model = model,
            point = Point2D(1490.0, 50.0),
            firstWall = left,
            secondWall = branch,
            label = "T"
        )
    }

    @Test
    fun vistaRecortadaNormalConservaEvenOdd() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val cut = WallCutResolver.resolve(model.snapshot())
        assertFalse(cut.isFallback)
        assertEquals(WallFillRule.EVEN_ODD, WallFillPolicy.ruleFor(cut))
    }
}
