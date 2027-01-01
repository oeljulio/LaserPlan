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
    private const val FLANGE_MM = 8.0
    private const val GUARD_MM = 60.0
    private const val BAR_MM = 10.0
    private const val BAR_GAP_MM = 20.0
    private const val CAGE_BARS = 8
    internal const val BOWL_MM = 60.0
    internal const val CAGE_GAP_MM = 10.0

    /** Cara superior absoluta de la cubierta que hay en un punto. */
    class Surface(
        val roof: BimRoof, val topAt: (BimPoint2) -> Double, val verticalMm: Double, val ring: List<BimPoint2>,
        /** Cubrición sobre el forjado; nulo si no se conoce. */
        val coveringMm: Double? = null,
        /** Profundidad de la lámina impermeable bajo la cara superior de una cubierta plana. */
        val membraneMm: Double? = null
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
            val falls = BimRoofSlopes.plan(document, roof)
            val covering = BimRoofBuildUp.coveringMm(document, roof)
            return Surface(
                roof, { base + face.heightAt(it) + falls.shiftAt(it) }, vertical, ring,
                covering?.let { it + if (falls.active) falls.shiftMm else 0.0 }, membrane(document, roof)
            )
        }
        return null
    }

    private fun membrane(document: BimDocument, roof: BimRoof): Double? {
        if (roof.form != BimRoofForm.FLAT) return null
        val layers = roof.typeId?.let(document::slabType)?.layers ?: return null
        val first = layers.indexOfFirst { it.function == BimLayerFunction.WATERPROOFING }
        return if (first < 0) null else layers.take(first).sumOf { it.thicknessMm }.takeIf { it >= 1.0 }
    }

    /**
     * Cota de la lámina donde se empotra la cazoleta que está en [at]; nulo si la cubierta
     * no declara una lámina cubierta por otras capas o si la cazoleta va en un canalón.
     */
    fun recess(surface: Surface, gutters: List<BimDrainage>, at: BimPoint2): Double? {
        val depth = surface.membraneMm ?: return null
        val inGutter = gutters.any {
            it.part == BimDrainPart.GUTTER && BimRoomGeometry.shellAt(listOf(gutterRing(it)), at) != null
        }
        return if (inGutter) null else surface.topAt(at) - depth
    }

    /** Cota de la que cuelga el manguito de la cazoleta: su vaso si va empotrada. */
    fun outletAt(surface: Surface, gutters: List<BimDrainage>, at: BimPoint2): Double =
        recess(surface, gutters, at)?.let { it - BOWL_MM } ?: seatAt(surface, gutters, at)

    /** Polígono de una pieza redonda en planta. */
    fun circle(c: BimPoint2, radius: Double): List<BimPoint2> = (0 until SIDES).map {
        val a = 2.0 * PI * it / SIDES
        BimPoint2(c.xMm + radius * cos(a), c.yMm + radius * sin(a))
    }

    /** Centro de una pieza; los extremos de una canaleta suelen caer en el borde de la solera. */
    fun middle(piece: BimDrainage) = BimPoint2(
        (piece.location.xMm + piece.end.xMm) / 2.0, (piece.location.yMm + piece.end.yMm) / 2.0
    )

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
                val seat = surface?.let { recess(it, gutters, element.location) }
                if (surface != null && seat != null) {
                    bowl(element, seat, surface.topAt(element.location), triangles, edges)
                    return
                }
                val top = surface?.let { seatAt(it, gutters, element.location) } ?: floorMm ?: elevationMm
                val c = element.location
                tube(BimPoint3(c.xMm, c.yMm, top), BimPoint3(c.xMm, c.yMm, top + GRATE_MM),
                    element.widthMm / 2.0, triangles, edges)
                tube(BimPoint3(c.xMm, c.yMm, top - STUB_MM), BimPoint3(c.xMm, c.yMm, top),
                    element.diameterMm / 2.0, triangles, edges)
            }
            BimDrainPart.CHANNEL -> channel(element, floorMm ?: elevationMm, triangles, edges)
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

    /**
     * Cazoleta sifónica empotrada: ala soldada a la lámina en [seat], vaso y manguito
     * por debajo y paragravillas que asoma [GUARD_MM] sobre el acabado [top].
     */
    private fun bowl(
        element: BimDrainage, seat: Double, top: Double,
        triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        val c = element.location
        fun at(z: Double, dx: Double = 0.0, dy: Double = 0.0) = BimPoint3(c.xMm + dx, c.yMm + dy, z)
        tube(at(seat - FLANGE_MM), at(seat), element.widthMm / 2.0, triangles, edges)
        tube(at(seat - BOWL_MM), at(seat - FLANGE_MM), element.diameterMm.coerceAtMost(element.widthMm / 2.0),
            triangles, edges)
        tube(at(seat - BOWL_MM - STUB_MM), at(seat - BOWL_MM), element.diameterMm / 2.0, triangles, edges)
        val cage = element.diameterMm
        for (bar in 0 until CAGE_BARS) {
            val a = 2.0 * PI * bar / CAGE_BARS
            tube(at(seat, cage * cos(a), cage * sin(a)), at(top + GUARD_MM, cage * cos(a), cage * sin(a)),
                BAR_MM / 2.0, triangles, edges)
        }
        tube(at(top + GUARD_MM), at(top + GUARD_MM + BAR_MM), cage + BAR_MM / 2.0, triangles, edges)
    }

    /** Canal en U enrasado con el suelo [top], rejilla de barras y salida en su extremo. */
    private fun channel(
        element: BimDrainage, top: Double, triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        val a = element.location
        val length = element.lengthMm
        if (length < 1.0) return
        val ux = (element.end.xMm - a.xMm) / length
        val uy = (element.end.yMm - a.yMm) / length
        val half = element.widthMm / 2.0
        fun p(s: Double, side: Double) = BimPoint2(a.xMm + ux * s - uy * side, a.yMm + uy * s + ux * side)
        fun box(s0: Double, s1: Double, v0: Double, v1: Double, low: Double, high: Double) =
            BimSceneBuilder.solid(
                listOf(listOf(p(s0, v0), p(s1, v0), p(s1, v1), p(s0, v1))), { low }, { high }, triangles, edges
            )
        val bottom = top - element.depthMm
        box(0.0, length, -half, half, bottom, bottom + LINING_MM)
        box(0.0, length, -half, -half + LINING_MM, bottom + LINING_MM, top)
        box(0.0, length, half - LINING_MM, half, bottom + LINING_MM, top)
        box(0.0, LINING_MM, -half + LINING_MM, half - LINING_MM, bottom + LINING_MM, top)
        box(length - LINING_MM, length, -half + LINING_MM, half - LINING_MM, bottom + LINING_MM, top)
        var s = LINING_MM + BAR_GAP_MM
        while (s + BAR_MM <= length - LINING_MM) {
            box(s, s + BAR_MM, -half + LINING_MM, half - LINING_MM, top - LINING_MM, top)
            s += BAR_MM + BAR_GAP_MM
        }
        val out = p(length - element.diameterMm / 2.0 - LINING_MM, 0.0)
        tube(BimPoint3(out.xMm, out.yMm, bottom - STUB_MM), BimPoint3(out.xMm, out.yMm, bottom),
            element.diameterMm / 2.0, triangles, edges)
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
