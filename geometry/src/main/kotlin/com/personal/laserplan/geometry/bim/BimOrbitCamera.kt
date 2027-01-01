package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Resultado de tocar la escena. */
data class BimPickHit(
    val elementId: String,
    val isOpening: Boolean,
    val distanceMm: Double,
    val point: BimPoint3
)

/**
 * Cámara en perspectiva que gira alrededor de [target]. Independiente del motor
 * de dibujo: la misma sirve para pintar y para saber qué se ha tocado.
 */
data class BimOrbitCamera(
    val target: BimPoint3 = BimPoint3(0.0, 0.0, 0.0),
    val yawDegrees: Double = -60.0,
    val pitchDegrees: Double = 35.0,
    val distanceMm: Double = 12_000.0,
    val fovDegrees: Double = 45.0,
    /** Proyección paralela (isométrica y alzados reales) en vez de perspectiva. */
    val parallel: Boolean = false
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

    /** Definido también mirando justo desde arriba. */
    private fun right(): V {
        val yaw = Math.toRadians(yawDegrees)
        return V(-sin(yaw), cos(yaw), 0.0)
    }

    /** Ejes de la pantalla en el modelo: derecha, arriba y hacia el observador. */
    fun basis(): Triple<BimPoint3, BimPoint3, BimPoint3> = Triple(right().point(), up().point(), back().point())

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

    /**
     * Gira como [orbit] pero alrededor de [pivot], que no se mueve en la
     * pantalla: lo que se toca se queda bajo el dedo.
     */
    fun orbitAround(pivot: BimPoint3, yawChange: Double, pitchChange: Double): BimOrbitCamera {
        val offset = v(target) - v(pivot)
        val a = offset dot right()
        val b = offset dot up()
        val c = offset dot back()
        val turned = orbit(yawChange, pitchChange)
        return turned.copy(
            target = (v(pivot) + turned.right() * a + turned.up() * b + turned.back() * c).point()
        )
    }

    /** Acerca o aleja manteniendo quieto lo que hay en el punto de pantalla indicado. */
    fun zoomAt(factor: Double, xPx: Double, yPx: Double, widthPx: Double, heightPx: Double): BimOrbitCamera {
        val zoomed = zoom(factor)
        val applied = distanceMm / zoomed.distanceMm
        return zoomed.pan(
            (xPx - widthPx / 2.0) * (1.0 - applied), (yPx - heightPx / 2.0) * (1.0 - applied), heightPx
        )
    }

    /** Posición en pantalla de un punto, o nulo si queda detrás. */
    fun project(point: BimPoint3, widthPx: Double, heightPx: Double): Pair<Double, Double>? {
        val relative = v(point) - v(eye())
        val depth = if (parallel) distanceMm else relative dot (back() * -1.0)
        if (depth <= 0.0 || widthPx <= 0.0 || heightPx <= 0.0) return null
        val t = tan(Math.toRadians(fovDegrees) / 2.0)
        val x = (relative dot right()) / depth / (t * widthPx / heightPx)
        val y = (relative dot up()) / depth / t
        return (x + 1.0) * widthPx / 2.0 to (1.0 - y) * heightPx / 2.0
    }

    /**
     * Punto del suelo a la cota [zMm] bajo el punto de pantalla. Nulo si la vista mira ese
     * plano casi de canto o si queda detrás: ahí no se puede situar nada con precisión.
     */
    fun ground(xPx: Double, yPx: Double, widthPx: Double, heightPx: Double, zMm: Double): BimPoint2? {
        if (widthPx <= 0.0 || heightPx <= 0.0) return null
        val (origin, direction) = ray(xPx, yPx, widthPx, heightPx)
        if (abs(direction.z) < GRAZING) return null
        val distance = (zMm - origin.z) / direction.z
        if (distance <= 0.0) return null
        val point = origin + direction * distance
        return BimPoint2(point.x, point.y)
    }

    /** Origen y sentido unitario de lo que se ve por el punto de pantalla. */
    private fun ray(xPx: Double, yPx: Double, widthPx: Double, heightPx: Double): Pair<V, V> {
        val t = tan(Math.toRadians(fovDegrees) / 2.0)
        val ndcX = (2.0 * xPx / widthPx - 1.0) * t * widthPx / heightPx
        val ndcY = (1.0 - 2.0 * yPx / heightPx) * t
        // En paralela todos los rayos son paralelos y salen de muy atrás.
        return if (parallel) {
            v(eye()) + (right() * ndcX + up() * ndcY) * distanceMm + back() * MAX_DISTANCE_MM to back() * -1.0
        } else v(eye()) to (back() * -1.0 + right() * ndcX + up() * ndcY).unit()
    }

    /** Lo más cercano bajo el punto de pantalla, o nulo. */
    fun hit(scene: BimScene, xPx: Double, yPx: Double, widthPx: Double, heightPx: Double): BimPickHit? {
        if (widthPx <= 0.0 || heightPx <= 0.0) return null
        val (origin, direction) = ray(xPx, yPx, widthPx, heightPx)
        var best: String? = null
        var opening = false
        var nearest = Double.MAX_VALUE
        fun test(mesh: BimMesh, isOpening: Boolean) {
            var i = 0
            while (i + 2 < mesh.triangles.size) {
                val distance = intersect(
                    origin, direction, v(mesh.triangles[i]), v(mesh.triangles[i + 1]), v(mesh.triangles[i + 2])
                )
                if (distance != null && distance < nearest) {
                    nearest = distance
                    best = mesh.elementId
                    opening = isOpening
                }
                i += 3
            }
        }
        scene.openingVolumes.forEach { test(it, true) }
        scene.meshes.forEach { test(it, it.kind == BimMeshKind.DOOR || it.kind == BimMeshKind.WINDOW ||
            it.kind == BimMeshKind.SHUTTER) }
        return best?.let { BimPickHit(it, opening, nearest, (origin + direction * nearest).point()) }
    }

    /** Elemento exactamente bajo el punto de pantalla, o nulo. */
    fun pick(scene: BimScene, xPx: Double, yPx: Double, widthPx: Double, heightPx: Double): String? =
        hit(scene, xPx, yPx, widthPx, heightPx)?.elementId

    /**
     * Elige como lo haría un dedo: primero el punto exacto y, si ahí no hay
     * nada, en anillos cada vez mayores hasta [tolerancePx], con preferencia
     * por puertas, ventanas y pasos, que son los objetivos pequeños.
     */
    fun pickNear(
        scene: BimScene, xPx: Double, yPx: Double, widthPx: Double, heightPx: Double, tolerancePx: Double
    ): String? {
        pick(scene, xPx, yPx, widthPx, heightPx)?.let { return it }
        for (ring in 1..3) {
            val radius = tolerancePx * ring / 3.0
            val hits = (0 until 12).mapNotNull { step ->
                val angle = Math.PI * step / 6.0
                hit(scene, xPx + radius * cos(angle), yPx + radius * sin(angle), widthPx, heightPx)
            }
            hits.minWithOrNull(compareBy<BimPickHit>({ !it.isOpening }, { it.distanceMm }))
                ?.let { return it.elementId }
        }
        return null
    }

    /**
     * Si el dedo está sobre alguno de [ids], o a [tolerancePx] de él. Solo mira sus triángulos,
     * así que sirve para decidir al empezar un gesto sin recorrer todo el modelo.
     */
    fun touches(
        scene: BimScene, ids: Set<String>, xPx: Double, yPx: Double, widthPx: Double, heightPx: Double,
        tolerancePx: Double
    ): Boolean {
        if (ids.isEmpty() || widthPx <= 0.0 || heightPx <= 0.0) return false
        val own = scene.copy(
            meshes = scene.meshes.filter { it.elementId in ids },
            openingVolumes = scene.openingVolumes.filter { it.elementId in ids }
        )
        if (own.meshes.isEmpty() && own.openingVolumes.isEmpty()) return false
        if (hit(own, xPx, yPx, widthPx, heightPx) != null) return true
        return (1..3).any { ring ->
            val radius = tolerancePx * ring / 3.0
            (0 until 12).any { step ->
                val angle = Math.PI * step / 6.0
                hit(own, xPx + radius * cos(angle), yPx + radius * sin(angle), widthPx, heightPx) != null
            }
        }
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
        const val MAX_PITCH = 90.0
        /** Seno del ángulo mínimo entre la mirada y el suelo: unos 4 grados. */
        private const val GRAZING = 0.07
    }
}
