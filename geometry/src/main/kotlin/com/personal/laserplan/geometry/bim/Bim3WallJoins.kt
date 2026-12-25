package com.personal.laserplan.geometry.bim

import java.math.BigDecimal

/**
 * Inglete exterior de los encuentros con nodo compartido (mm, coordenadas del
 * modelo). Cuando dos brazos consecutivos de un nodo dejan un sector de más de
 * 180°, sus caras exteriores se prolongan hasta cortarse y cierran la muesca de
 * los extremos perpendiculares. Solo se prolonga, nunca se recorta: ejes, IDs,
 * huecos y uniones sin sector reflejo (T, cruz, Y) no cambian.
 *
 * No se aplica, y queda el extremo perpendicular, si los dos muros no tienen la
 * misma extensión vertical o si la esquina quedaría a más de
 * [MITER_LIMIT] veces el mayor espesor del nodo (ángulos muy agudos).
 */
internal object Bim3WallJoins {
    private const val MITER_LIMIT = 4.0

    /**
     * Extremo de un muro visto desde su nodo: dirección de salida y caras
     * izquierda y derecha según esa dirección. Cada cara va del testero del nodo
     * al opuesto; [leftIndex] y [rightIndex] señalan su esquina en la huella.
     */
    class Arm(
        val wall: Bim3PlanarWall,
        val nodeId: String,
        val node: BimPoint2,
        val dx: BigDecimal,
        val dy: BigDecimal,
        val footprint: Array<Bim3ExactPoint>,
        val leftIndex: Int,
        val leftFar: Int,
        val rightIndex: Int,
        val rightFar: Int
    ) {
        val half = if (dy.signum() > 0 || (dy.signum() == 0 && dx.signum() > 0)) 0 else 1
    }

    private fun cross(a: Arm, b: Arm): Int = (a.dx * b.dy - a.dy * b.dx).signum()

    /** Sustituye en las huellas las esquinas exteriores por su intersección exacta. */
    fun miter(arms: List<Arm>) {
        arms.groupBy { it.nodeId }.toSortedMap().values.forEach { incident ->
            if (incident.size < 2) return@forEach
            val ordered = incident.sortedWith(
                Comparator<Arm> { a, b -> if (a.half != b.half) a.half - b.half else -cross(a, b) }
                    .thenBy { it.wall.wallId.value }
            )
            val maxThickness = ordered.maxOf { it.wall.thicknessMm }
            for (index in ordered.indices) {
                val arm = ordered[index]
                val next = ordered[(index + 1) % ordered.size]
                // Sector antihorario de arm a next mayor de 180 grados.
                if (cross(arm, next) >= 0) continue
                if (arm.wall.bottomMm != next.wall.bottomMm || arm.wall.topMm != next.wall.topMm) continue
                val corner = intersection(
                    arm.footprint[arm.leftIndex], arm.footprint[arm.leftFar],
                    next.footprint[next.rightIndex], next.footprint[next.rightFar]
                )
                if (corner.rounded().distanceTo(arm.node) > MITER_LIMIT * maxThickness) continue
                arm.footprint[arm.leftIndex] = corner
                next.footprint[next.rightIndex] = corner
            }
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
