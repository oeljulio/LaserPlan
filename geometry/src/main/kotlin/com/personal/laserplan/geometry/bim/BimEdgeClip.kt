package com.personal.laserplan.geometry.bim

/** Quita de unas aristas los tramos que caen donde una franja no tiene material. */
internal object BimEdgeClip {
    private const val TOUCH_MM = 0.1

    /**
     * [edges] va en parejas de puntos, horizontales o verticales. Cada franja de
     * [gaps] es una cota baja, una alta y los contornos vacíos entre ellas; las
     * aristas sobre un contorno vacío o sobre su borde se recortan.
     */
    fun outside(
        edges: List<BimPoint3>, gaps: List<Triple<Double, Double, List<List<BimPoint2>>>>
    ): List<BimPoint3> {
        val result = ArrayList<BimPoint3>(edges.size)
        for (i in edges.indices step 2) {
            val a = edges[i]
            val b = edges[i + 1]
            val from = BimPoint2(a.xMm, a.yMm)
            val to = BimPoint2(b.xMm, b.yMm)
            if (from.distanceTo(to) < TOUCH_MM) {
                var spans = listOf(minOf(a.zMm, b.zMm) to maxOf(a.zMm, b.zMm))
                for ((low, high, rings) in gaps) {
                    if (rings.none { covers(it, from) }) continue
                    spans = spans.flatMap { (s, t) -> listOf(s to minOf(t, low), maxOf(s, high) to t) }
                        .filter { (s, t) -> t - s > TOUCH_MM }
                }
                spans.forEach { (s, t) ->
                    result += BimPoint3(a.xMm, a.yMm, s)
                    result += BimPoint3(a.xMm, a.yMm, t)
                }
                continue
            }
            val rings = gaps.filter { (low, high, _) -> a.zMm > low + TOUCH_MM && a.zMm <= high + TOUCH_MM }
                .flatMap { it.third }
            if (rings.isEmpty()) {
                result += a
                result += b
                continue
            }
            val dx = to.xMm - from.xMm
            val dy = to.yMm - from.yMm
            val squared = dx * dx + dy * dy
            // Se parte en cada vértice proyectado y en cada cruce, y se mira el medio de cada trozo.
            val cuts = sortedSetOf(0.0, 1.0)
            for (ring in rings) for (k in ring.indices) {
                val p = ring[k]
                val q = ring[(k + 1) % ring.size]
                cuts += (((p.xMm - from.xMm) * dx + (p.yMm - from.yMm) * dy) / squared).coerceIn(0.0, 1.0)
                val ex = q.xMm - p.xMm
                val ey = q.yMm - p.yMm
                val cross = dx * ey - dy * ex
                if (kotlin.math.abs(cross) > 1e-9) {
                    val along = ((p.xMm - from.xMm) * ey - (p.yMm - from.yMm) * ex) / cross
                    cuts += along.coerceIn(0.0, 1.0)
                }
            }
            fun at(t: Double) = BimPoint3(from.xMm + dx * t, from.yMm + dy * t, a.zMm)
            var start: Double? = null
            var end = 0.0
            fun flush() {
                start?.let { result += at(it); result += at(end) }
                start = null
            }
            for ((s, t) in cuts.toList().zipWithNext()) {
                val middle = at((s + t) / 2.0)
                if (rings.any { covers(it, BimPoint2(middle.xMm, middle.yMm)) }) flush()
                else {
                    if (start == null) start = s
                    end = t
                }
            }
            flush()
        }
        return result
    }

    /** Si [point] está dentro de [ring] o sobre su borde. */
    private fun covers(ring: List<BimPoint2>, point: BimPoint2): Boolean {
        var inside = false
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            val dx = b.xMm - a.xMm
            val dy = b.yMm - a.yMm
            val t = (((point.xMm - a.xMm) * dx + (point.yMm - a.yMm) * dy) / (dx * dx + dy * dy).coerceAtLeast(1e-12))
                .coerceIn(0.0, 1.0)
            if (point.distanceTo(BimPoint2(a.xMm + dx * t, a.yMm + dy * t)) <= TOUCH_MM) return true
            if ((a.yMm > point.yMm) != (b.yMm > point.yMm) &&
                point.xMm < a.xMm + dx * (point.yMm - a.yMm) / dy
            ) inside = !inside
        }
        return inside
    }
}
