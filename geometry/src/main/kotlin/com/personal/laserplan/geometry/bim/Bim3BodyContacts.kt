package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.bim.Bim3ExactGeometry.V2

/**
 * Contactos entre cuerpos distintos, calculados en exacto sobre su material
 * (triángulos de planta extruidos por banda). No suelda ni crea topología.
 */
internal object Bim3BodyContacts {
    /** De menor a mayor gravedad. */
    enum class Kind { LINE_OR_POINT, FACE, VOLUME }

    /** Material de una banda de un cuerpo: intervalo Z en mm y triángulos en planta. */
    class Prism(val bottomMm: Double, val topMm: Double, val triangles: List<List<Bim3Point3>>)

    private enum class Plan { NONE, POINT, LENGTH, AREA }

    /** Contacto más grave entre dos cuerpos, o null si sus cerrados no se tocan. */
    fun classify(first: List<Prism>, second: List<Prism>): Kind? {
        var worst: Kind? = null
        for (a in first) {
            for (b in second) {
                val low = maxOf(a.bottomMm, b.bottomMm)
                val high = minOf(a.topMm, b.topMm)
                if (low > high) continue
                val plan = planContact(a.triangles, b.triangles)
                val kind = when {
                    plan == Plan.NONE -> continue
                    low < high && plan == Plan.AREA -> Kind.VOLUME
                    low < high && plan == Plan.LENGTH -> Kind.FACE
                    low == high && plan == Plan.AREA -> Kind.FACE
                    else -> Kind.LINE_OR_POINT
                }
                if (worst == null || kind > worst) worst = kind
            }
        }
        return worst
    }

    private fun planContact(first: List<List<Bim3Point3>>, second: List<List<Bim3Point3>>): Plan {
        var worst = Plan.NONE
        for (a in first) {
            for (b in second) {
                // Filtro conservador: el redondeo a Double es monótono.
                if (separated(a, b) { it.xMm } || separated(a, b) { it.yMm }) continue
                val points = Bim3ExactGeometry.scaled(a + b).map { V2(it.x, it.y) }
                val left = points.take(3)
                val right = points.drop(3)
                if (Bim3ExactGeometry.hasPositiveAreaOverlap(left, right)) return Plan.AREA
                for (i in 0 until 3) {
                    for (j in 0 until 3) {
                        val contact = segmentContact(left[i], left[(i + 1) % 3], right[j], right[(j + 1) % 3])
                        if (contact > worst) worst = contact
                    }
                }
            }
        }
        return worst
    }

    private fun separated(a: List<Bim3Point3>, b: List<Bim3Point3>, axis: (Bim3Point3) -> Double): Boolean =
        a.maxOf(axis) < b.minOf(axis) || b.maxOf(axis) < a.minOf(axis)

    private fun segmentContact(a: V2, b: V2, c: V2, d: V2): Plan {
        if (!Bim3ExactGeometry.segmentsIntersect(a, b, c, d)) return Plan.NONE
        if (Bim3ExactGeometry.orientation(a, b, c) != 0 || Bim3ExactGeometry.orientation(a, b, d) != 0) {
            return Plan.POINT
        }
        // Colineales: comparten longitud si sus proyecciones se solapan estrictamente.
        val direction = b - a
        val own = listOf(a.dot(direction), b.dot(direction))
        val other = listOf(c.dot(direction), d.dot(direction))
        return if (own.min().max(other.min()) < own.max().min(other.max())) Plan.LENGTH else Plan.POINT
    }
}
