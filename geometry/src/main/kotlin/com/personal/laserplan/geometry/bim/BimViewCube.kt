package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Orientación elegida en el cubo de vistas. */
data class BimViewDirection(val yawDegrees: Double, val pitchDegrees: Double)

/**
 * Cubo de orientación, como el ViewCube de Revit: caras para planta y alzados,
 * aristas para vistas a 45° y esquinas para isométricas.
 */
object BimViewCube {
    /** A partir de aquí, sobre una cara, el toque cuenta para la arista o esquina. */
    private const val EDGE = 0.55

    /**
     * Orientación bajo el punto ([x], [y]) medido desde el centro del cubo, con
     * y hacia arriba y en unidades de media arista; nulo si cae fuera.
     */
    fun hit(camera: BimOrbitCamera, x: Double, y: Double): BimViewDirection? {
        val (right, up, back) = camera.basis()
        val origin = doubleArrayOf(
            right.xMm * x + up.xMm * y + back.xMm * 10.0,
            right.yMm * x + up.yMm * y + back.yMm * 10.0,
            right.zMm * x + up.zMm * y + back.zMm * 10.0
        )
        val direction = doubleArrayOf(-back.xMm, -back.yMm, -back.zMm)
        var enter = -Double.MAX_VALUE
        var leave = Double.MAX_VALUE
        for (axis in 0..2) {
            if (abs(direction[axis]) < 1e-9) {
                if (abs(origin[axis]) > 1.0) return null
                continue
            }
            val a = (-1.0 - origin[axis]) / direction[axis]
            val b = (1.0 - origin[axis]) / direction[axis]
            enter = maxOf(enter, minOf(a, b))
            leave = minOf(leave, maxOf(a, b))
        }
        if (enter > leave) return null
        val signs = IntArray(3) { axis ->
            val value = origin[axis] + direction[axis] * enter
            if (value > EDGE) 1 else if (value < -EDGE) -1 else 0
        }
        return of(signs[0], signs[1], signs[2])
    }

    /** Vista desde el lado indicado: cada componente vale -1, 0 o 1. */
    fun of(x: Int, y: Int, z: Int): BimViewDirection? {
        if (x == 0 && y == 0 && z == 0) return null
        // Desde arriba o abajo el norte del dibujo queda arriba, como en la planta.
        val yaw = if (x == 0 && y == 0) -90.0 else Math.toDegrees(atan2(y.toDouble(), x.toDouble()))
        return BimViewDirection(yaw, Math.toDegrees(atan2(z.toDouble(), hypot(x.toDouble(), y.toDouble()))))
    }
}
