package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Volumen de las piezas de pluviales, derivado del modelo y de la cubierta que las sostiene. */
object BimDrainageGeometry {
    private const val SIDES = 12
    private const val LINING_MM = 10.0
    private const val GRATE_MM = 40.0
    private const val STUB_MM = 150.0

    /** Cara superior absoluta de la cubierta que hay en un punto. */
    class Surface(
        val roof: BimRoof, val topAt: (BimPoint2) -> Double, val verticalMm: Double, val ring: List<BimPoint2>,
        /** Cubrición sobre el forjado; nulo si no se conoce. */
        val coveringMm: Double? = null
    )

    /** La cubierta bajo [point]: primero las de la planta [levelId]; nulo si no hay ninguna. */
    fun surface(
        document: BimDocument, levelId: BimLevelId, point: BimPoint2,
        shells: (BimLevelId) -> List<List<BimPoint2>> = { BimStoreys.shells(document, it) }
    ): Surface? {
        val roofs = document.elements().filterIsInstance<BimRoof>().sortedBy { it.levelId != levelId }
        for (roof in roofs) {
            val level = document.level(roof.levelId) ?: continue
            val ring = roof.outline.ifEmpty { BimRoomGeometry.shellAt(shells(roof.levelId), roof.location).orEmpty() }
            if (ring.isEmpty()) continue
            val faces = runCatching { BimBuildingGeometry.faces(roof, ring) }.getOrNull() ?: continue
            val face = faces.firstOrNull { BimRoomGeometry.shellAt(listOf(it.ring), point) != null } ?: continue
            val vertical = roof.thicknessMm * BimBuildingGeometry.verticalFactor(roof)
            val base = level.elevationMm + roof.baseOffsetMm + vertical
            return Surface(
                roof, { base + face.heightAt(it) }, vertical, ring, BimRoofBuildUp.coveringMm(document, roof)
            )
        }
        return null
    }

    /** Cara superior del forjado de [levelId] que hay en [point], para un sumidero de patio. */
    fun floorTop(document: BimDocument, levelId: BimLevelId, point: BimPoint2): Double? {
        val level = document.level(levelId) ?: return null
        return document.slabs().filter { it.levelId == levelId && it.outline.isNotEmpty() }
            .filter { BimRoomGeometry.shellAt(listOf(it.outline), point) != null }
            .maxOfOrNull { level.elevationMm + it.topOffsetMm }
    }

    /**
     * Extremos de un rebosadero en el lado de [ring] más próximo a [point]: desde la cara
     * interior del peto hasta lo que vuela por fuera.
     */
    fun overflowAt(ring: List<BimPoint2>, point: BimPoint2): Pair<BimPoint2, BimPoint2>? {
        if (ring.size < 3) return null
        // La normal hacia fuera depende del sentido del contorno.
        val twice = ring.indices.sumOf {
            val a = ring[it]
            val b = ring[(it + 1) % ring.size]
            a.xMm * b.yMm - b.xMm * a.yMm
        }
        val sign = if (twice > 0.0) 1.0 else -1.0
        val sides = ring.indices.mapNotNull { i ->
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            val length = a.distanceTo(b)
            if (length < 1.0) return@mapNotNull null
            val ux = (b.xMm - a.xMm) / length
            val uy = (b.yMm - a.yMm) / length
            val t = ((point.xMm - a.xMm) * ux + (point.yMm - a.yMm) * uy).coerceIn(0.0, length)
            Triple(BimPoint2(a.xMm + ux * t, a.yMm + uy * t), sign * uy, -sign * ux)
        }
        val (foot, nx, ny) = sides.minByOrNull { it.first.distanceTo(point) } ?: return null
        val inside = BimSceneBuilder.PARAPET_THICKNESS_MM
        val outside = BimDrainage.OVERFLOW_PROJECTION_MM
        return BimPoint2(foot.xMm - nx * inside, foot.yMm - ny * inside) to
            BimPoint2(foot.xMm + nx * outside, foot.yMm + ny * outside)
    }

    /** Contorno antihorario del canalón en planta. */
    fun gutterRing(gutter: BimDrainage): List<BimPoint2> {
        val length = gutter.location.distanceTo(gutter.end).coerceAtLeast(1e-9)
        val nx = -(gutter.end.yMm - gutter.location.yMm) / length * gutter.widthMm / 2.0
        val ny = (gutter.end.xMm - gutter.location.xMm) / length * gutter.widthMm / 2.0
        val a = gutter.location
        val b = gutter.end
        return listOf(
            BimPoint2(a.xMm - nx, a.yMm - ny), BimPoint2(b.xMm - nx, b.yMm - ny),
            BimPoint2(b.xMm + nx, b.yMm + ny), BimPoint2(a.xMm + nx, a.yMm + ny)
        )
    }

    /**
     * Fondo absoluto del canalón en cada punto: horizontal de lado a lado, bajo el borde
     * más bajo, y con la pendiente hacia el desagüe. Nunca atraviesa la cubierta, y con
     * capas declaradas nunca entra en el forjado: donde este sube, el fondo lo sigue.
     */
    fun gutterBottom(gutter: BimDrainage, surface: Surface): (BimPoint2) -> Double {
        val a = gutter.location
        val length = a.distanceTo(gutter.end).coerceAtLeast(1e-9)
        val ux = (gutter.end.xMm - a.xMm) / length
        val uy = (gutter.end.yMm - a.yMm) / length
        val half = gutter.widthMm / 2.0
        return { p ->
            val station = ((p.xMm - a.xMm) * ux + (p.yMm - a.yMm) * uy).coerceIn(0.0, length)
            val low = listOf(-half, half).minOf { side ->
                surface.topAt(BimPoint2(a.xMm + ux * station - uy * side, a.yMm + uy * station + ux * side))
            }
            val fall = gutter.slopePercent / 100.0 * (length - station)
            val covering = surface.coveringMm
            if (covering == null) {
                val depth = gutter.depthMm - fall
                low - depth.coerceIn(2 * LINING_MM, maxOf(2 * LINING_MM, surface.verticalMm - 2 * LINING_MM))
            } else {
                // Sobre el forjado, siguiéndolo de lado a lado: un solo plano que nunca entra en él.
                val raise = maxOf(0.0, covering - gutter.depthMm)
                surface.topAt(p) - maxOf(2 * LINING_MM, covering - raise - fall)
            }
        }
    }

    /** Cota donde apoya una cazoleta: sobre la chapa del canalón si cae dentro, o sobre la cubierta. */
    fun seatAt(surface: Surface, gutters: List<BimDrainage>, at: BimPoint2): Double {
        val gutter = gutters.firstOrNull {
            it.part == BimDrainPart.GUTTER && BimRoomGeometry.shellAt(listOf(gutterRing(it)), at) != null
        } ?: return surface.topAt(at)
        return gutterBottom(gutter, surface)(at) + LINING_MM
    }

    /** Malla de la pieza; [elevationMm] es la cota de su planta. */
    internal fun solids(
        element: BimDrainage, elevationMm: Double, surface: Surface?,
        triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>,
        gutters: List<BimDrainage> = emptyList(),
        /** Forjado bajo un sumidero que no está en una cubierta. */
        floorMm: Double? = null
    ) {
        when (element.part) {
            BimDrainPart.DRAIN -> {
                val top = surface?.let { seatAt(it, gutters, element.location) } ?: floorMm ?: elevationMm
                val c = element.location
                tube(BimPoint3(c.xMm, c.yMm, top), BimPoint3(c.xMm, c.yMm, top + GRATE_MM),
                    element.widthMm / 2.0, triangles, edges)
                tube(BimPoint3(c.xMm, c.yMm, top - STUB_MM), BimPoint3(c.xMm, c.yMm, top),
                    element.diameterMm / 2.0, triangles, edges)
            }
            BimDrainPart.GUTTER -> {
                if (surface == null) return
                val bottom = gutterBottom(element, surface)
                val ring = gutterRing(element)
                BimSceneBuilder.solid(
                    listOf(ring), bottom, { bottom(it) + LINING_MM }, triangles, edges
                )
                val (a, b, c, d) = ring
                val width = a.distanceTo(d).coerceAtLeast(1e-9)
                val t = LINING_MM / width
                fun inner(from: BimPoint2, to: BimPoint2) =
                    BimPoint2(from.xMm + (to.xMm - from.xMm) * t, from.yMm + (to.yMm - from.yMm) * t)
                for (wall in listOf(listOf(a, b, inner(b, c), inner(a, d)), listOf(inner(d, a), inner(c, b), c, d))) {
                    BimSceneBuilder.solid(
                        listOf(wall), { bottom(it) + LINING_MM }, { surface.topAt(it) }, triangles, edges
                    )
                }
            }
            BimDrainPart.OVERFLOW -> {
                if (surface == null) return
                // Atraviesa el peto con la pendiente hacia fuera; la fábrica no se taladra en el modelo.
                val z = surface.topAt(element.location) + element.depthMm
                val fall = element.slopePercent / 100.0 * element.lengthMm
                tube(
                    BimPoint3(element.location.xMm, element.location.yMm, z),
                    BimPoint3(element.end.xMm, element.end.yMm, z - fall),
                    element.diameterMm / 2.0, triangles, edges
                )
            }
            BimDrainPart.DOWNPIPE -> element.route.zipWithNext().forEach { (from, to) ->
                tube(
                    BimPoint3(from.xMm, from.yMm, elevationMm + from.zMm),
                    BimPoint3(to.xMm, to.yMm, elevationMm + to.zMm),
                    element.diameterMm / 2.0, triangles, edges
                )
            }
        }
    }

    /** Cilindro cerrado de [from] a [to], con las caras hacia fuera. */
    internal fun tube(
        from: BimPoint3, to: BimPoint3, radius: Double,
        triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        var dx = to.xMm - from.xMm
        var dy = to.yMm - from.yMm
        var dz = to.zMm - from.zMm
        val length = sqrt(dx * dx + dy * dy + dz * dz)
        if (length < 1.0) return
        dx /= length
        dy /= length
        dz /= length
        // Un vector cualquiera perpendicular al eje, y el que completa la terna.
        val (ux, uy, uz) = if (kotlin.math.abs(dz) < 0.9) {
            val n = sqrt(dx * dx + dy * dy)
            Triple(-dy / n, dx / n, 0.0)
        } else {
            val n = sqrt(dy * dy + dz * dz)
            Triple(0.0, -dz / n, dy / n)
        }
        val vx = dy * uz - dz * uy
        val vy = dz * ux - dx * uz
        val vz = dx * uy - dy * ux
        fun ring(at: BimPoint3) = (0 until SIDES).map { i ->
            val angle = 2.0 * PI * i / SIDES
            val c = cos(angle) * radius
            val s = sin(angle) * radius
            BimPoint3(at.xMm + ux * c + vx * s, at.yMm + uy * c + vy * s, at.zMm + uz * c + vz * s)
        }
        val start = ring(from)
        val end = ring(to)
        for (i in 0 until SIDES) {
            val j = (i + 1) % SIDES
            triangles += listOf(start[i], start[j], end[j], start[i], end[j], end[i])
            triangles += listOf(from, start[j], start[i], to, end[i], end[j])
            edges += listOf(start[i], start[j], end[i], end[j])
        }
    }
}
