package com.personal.laserplan.geometry.bim

import kotlin.math.hypot

/**
 * Inglete de las esquinas: en un nodo con exactamente dos muros no colineales,
 * ambos terminan en la diagonal que une el corte de sus caras exteriores con el
 * de las interiores (mm, coordenadas del modelo, intersecciones exactas). La
 * diagonal pasa por el nodo y los dos muros no se solapan. Ejes, IDs y huecos no
 * cambian; los nodos con tres o más muros conservan el testero perpendicular.
 *
 * El nodo completo conserva el testero perpendicular si los muros no tienen la
 * misma extensión vertical, forman menos de 30 o más de 175 grados, el inglete se aleja más
 * de [MITER_LIMIT] veces el mayor espesor, consume media longitud de un muro o
 * recortaría la jamba de un hueco.
 */
internal object Bim3WallJoins {
    private const val MITER_LIMIT = 2.0
    /** Cosenos entre brazos admitidos: entre 30 y 175 grados. */
    private const val MAX_COSINE = 0.8660254037844387
    private const val MIN_COSINE = -0.9961946980917455

    /**
     * Extremo de un muro visto desde su nodo. [footprint] está en orden inicio
     * derecha, fin derecha, fin izquierda, inicio izquierda.
     */
    class Arm(
        val wall: Bim3PlanarWall,
        val atStart: Boolean,
        val footprint: Array<Bim3ExactPoint>
    ) {
        val nodeId = if (atStart) wall.startNodeId else wall.endNodeId
        val node = if (atStart) wall.start else wall.end
        private val opposite = if (atStart) wall.end else wall.start
        val length = node.distanceTo(opposite)
        val ux = (opposite.xMm - node.xMm) / length
        val uy = (opposite.yMm - node.yMm) / length
        /** Esquina y esquina opuesta de la cara izquierda, según la dirección de salida. */
        val left = if (atStart) 3 else 1
        val leftFar = if (atStart) 2 else 0
        val right = if (atStart) 0 else 2
        val rightFar = if (atStart) 1 else 3

        /** El punto queda dentro del margen que este extremo puede moverse. */
        fun admits(point: BimPoint2): Boolean {
            val along = (point.xMm - node.xMm) * ux + (point.yMm - node.yMm) * uy
            if (kotlin.math.abs(along) >= length / 2.0) return false
            return wall.openingExtents.all { (from, to) ->
                along <= 0.0 || (if (atStart) from >= along else length - to >= along)
            }
        }
    }

    /** Sustituye en las huellas las esquinas de cada nodo de dos muros. */
    fun miter(arms: List<Arm>) {
        arms.groupBy { it.nodeId }.values.forEach { incident ->
            if (incident.size != 2) return@forEach
            val (a, b) = incident.sortedBy { it.wall.wallId.value }
            if (a.wall.bottomMm != b.wall.bottomMm || a.wall.topMm != b.wall.topMm) return@forEach
            val cosine = (a.ux * b.ux + a.uy * b.uy) / (hypot(a.ux, a.uy) * hypot(b.ux, b.uy))
            // Fuera del rango las caras son casi paralelas o el pico es desmesurado.
            if (cosine !in MIN_COSINE..MAX_COSINE) return@forEach
            // La cara izquierda de un brazo se encuentra con la derecha del otro.
            val first = intersection(
                a.footprint[a.left], a.footprint[a.leftFar], b.footprint[b.right], b.footprint[b.rightFar]
            )
            val second = intersection(
                a.footprint[a.right], a.footprint[a.rightFar], b.footprint[b.left], b.footprint[b.leftFar]
            )
            val limit = MITER_LIMIT * maxOf(a.wall.thicknessMm, b.wall.thicknessMm)
            val fits = listOf(first, second).all { corner ->
                val point = corner.rounded()
                point.distanceTo(a.node) <= limit && a.admits(point) && b.admits(point)
            }
            if (!fits) return@forEach
            a.footprint[a.left] = first
            b.footprint[b.right] = first
            a.footprint[a.right] = second
            b.footprint[b.left] = second
        }
    }

    private fun intersection(
        a: Bim3ExactPoint, b: Bim3ExactPoint, c: Bim3ExactPoint, d: Bim3ExactPoint
    ): Bim3ExactPoint {
        val first = Bim3ExactPoint.line(a, b)
        val second = Bim3ExactPoint.line(c, d)
        return Bim3ExactPoint.reduced(
            first.second * second.third - first.third * second.second,
            first.third * second.first - first.first * second.third,
            first.first * second.second - first.second * second.first
        )
    }
}
