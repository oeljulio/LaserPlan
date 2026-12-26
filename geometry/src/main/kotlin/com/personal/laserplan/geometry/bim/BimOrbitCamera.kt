package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Cámara en perspectiva que gira alrededor de [target]. Independiente del motor
 * de dibujo: la misma sirve para pintar y para saber qué se ha tocado.
 */
data class BimOrbitCamera(
    val target: BimPoint3 = BimPoint3(0.0, 0.0, 0.0),
    val yawDegrees: Double = -60.0,
    val pitchDegrees: Double = 35.0,
    val distanceMm: Double = 12_000.0,
    val fovDegrees: Double = 45.0
) {
    private data class V(val x: Double, val y: Double, val z: Double) {
        operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
        operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
        operator fun times(k: Double) = V(x * k, y * k, z * k)
        infix fun dot(o: V) = x * o.x + y * o.y + z * o.z
        infix fun cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
        fun unit() = this * (1.0 / sqrt(this dot this))
        fun point() = BimPoint3(x, y, z)
    }

    private fun v(p: BimPoint3) = V(p.xMm, p.yMm, p.zMm)

    /** Del objetivo hacia el ojo. */
    private fun back(): V {
        val yaw = Math.toRadians(yawDegrees)
        val pitch = Math.toRadians(pitchDegrees)
        return V(cos(pitch) * cos(yaw), cos(pitch) * sin(yaw), sin(pitch))
    }

    private fun right(): V = (back() * -1.0 cross V(0.0, 0.0, 1.0)).unit()

    private fun up(): V = (right() cross back() * -1.0).unit()

    fun eye(): BimPoint3 = (v(target) + back() * distanceMm).point()

    fun upDirection(): BimPoint3 = up().point()

    fun orbit(yawChange: Double, pitchChange: Double): BimOrbitCamera = copy(
        yawDegrees = (yawDegrees + yawChange) % 360.0,
        pitchDegrees = (pitchDegrees + pitchChange).coerceIn(-MAX_PITCH, MAX_PITCH)
    )

    /** Un [factor] mayor que uno acerca. */
    fun zoom(factor: Double): BimOrbitCamera =
        if (factor > 0.0 && factor.isFinite()) {
            copy(distanceMm = (distanceMm / factor).coerceIn(MIN_DISTANCE_MM, MAX_DISTANCE_MM))
        } else this

    /** Desplaza de forma que lo que está a la distancia del objetivo siga al dedo. */
    fun pan(dxPx: Double, dyPx: Double, heightPx: Double): BimOrbitCamera {
        if (heightPx <= 0.0) return this
        val perPixel = 2.0 * distanceMm * tan(Math.toRadians(fovDegrees) / 2.0) / heightPx
        return copy(target = (v(target) - right() * (dxPx * perPixel) + up() * (dyPx * perPixel)).point())
    }

    /** Centra la escena y se aleja lo justo para verla entera. */
    fun fit(scene: BimScene, aspect: Double): BimOrbitCamera {
        if (scene.isEmpty) return this
        val low = v(scene.minimum)
        val high = v(scene.maximum)
        val radius = sqrt((high - low) dot (high - low)) / 2.0
        val half = Math.toRadians(fovDegrees) / 2.0
        val narrow = minOf(tan(half), tan(half) * maxOf(0.1, aspect))
        val distance = radius / sin(kotlin.math.atan(narrow))
        return copy(
            target = ((low + high) * 0.5).point(),
            distanceMm = distance.coerceIn(MIN_DISTANCE_MM, MAX_DISTANCE_MM)
        )
    }

    /** Elemento más cercano bajo el punto de pantalla, o nulo. */
    fun pick(scene: BimScene, xPx: Double, yPx: Double, widthPx: Double, heightPx: Double): String? {
        if (widthPx <= 0.0 || heightPx <= 0.0) return null
        val t = tan(Math.toRadians(fovDegrees) / 2.0)
        val ndcX = (2.0 * xPx / widthPx - 1.0) * t * widthPx / heightPx
        val ndcY = (1.0 - 2.0 * yPx / heightPx) * t
        val origin = v(eye())
        val direction = (back() * -1.0 + right() * ndcX + up() * ndcY).unit()
        var best: String? = null
        var nearest = Double.MAX_VALUE
        for (mesh in scene.meshes) {
            var i = 0
            while (i + 2 < mesh.triangles.size) {
                val hit = intersect(
                    origin, direction, v(mesh.triangles[i]), v(mesh.triangles[i + 1]), v(mesh.triangles[i + 2])
                )
                if (hit != null && hit < nearest) {
                    nearest = hit
                    best = mesh.elementId
                }
                i += 3
            }
        }
        return best
    }

    private fun intersect(origin: V, direction: V, a: V, b: V, c: V): Double? {
        val e1 = b - a
        val e2 = c - a
        val p = direction cross e2
        val determinant = e1 dot p
        if (abs(determinant) < 1e-9) return null
        val s = origin - a
        val u = (s dot p) / determinant
        if (u < 0.0 || u > 1.0) return null
        val q = s cross e1
        val w = (direction dot q) / determinant
        if (w < 0.0 || u + w > 1.0) return null
        return ((e2 dot q) / determinant).takeIf { it > 0.0 }
    }

    companion object {
        const val MIN_DISTANCE_MM = 500.0
        const val MAX_DISTANCE_MM = 500_000.0
        /** Evita mirar justo desde arriba, donde el giro deja de estar definido. */
        const val MAX_PITCH = 89.0
    }
}
