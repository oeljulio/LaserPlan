package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Contorno rectangular dibujado por dos esquinas, para porches, balcones y voladizos sin muros. */
object BimFreeContour {
    private const val MIN_SIDE_MM = 100.0

    /** Giro del edificio: el del muro más largo de la planta o de las de abajo. */
    fun angle(document: BimDocument, levelId: BimLevelId): Double {
        val level = document.level(levelId) ?: return 0.0
        val ids = document.levels().filter { it.elevationMm <= level.elevationMm + 1.0 }.map { it.id }.toSet()
        val longest = document.walls().filter { it.levelId in ids }.mapNotNull { wall ->
            val a = document.node(wall.startNodeId)?.position ?: return@mapNotNull null
            val b = document.node(wall.endNodeId)?.position ?: return@mapNotNull null
            a to b
        }.maxByOrNull { (a, b) -> a.distanceTo(b) } ?: return 0.0
        val degrees = Math.toDegrees(
            atan2(longest.second.yMm - longest.first.yMm, longest.second.xMm - longest.first.xMm)
        )
        return ((degrees % 90.0) + 90.0) % 90.0
    }

    /** Rectángulo antihorario de [a] a [b] girado [degrees]; nulo si no tiene tamaño. */
    fun rectangle(a: BimPoint2, b: BimPoint2, degrees: Double): List<BimPoint2>? {
        val turn = Math.toRadians(degrees)
        val c = cos(turn)
        val s = sin(turn)
        val dx = b.xMm - a.xMm
        val dy = b.yMm - a.yMm
        val along = dx * c + dy * s
        val across = -dx * s + dy * c
        if (abs(along) < MIN_SIDE_MM || abs(across) < MIN_SIDE_MM) return null
        val second = BimPoint2(a.xMm + along * c, a.yMm + along * s)
        val fourth = BimPoint2(a.xMm - across * s, a.yMm + across * c)
        val ring = listOf(a, second, b, fourth)
        return if (BimRoomGeometry.signedArea(ring) > 0.0) ring else ring.reversed()
    }

    /** Lo que queda de [ring] fuera de [taken]; debe ser una sola pieza sin huecos. */
    fun without(ring: List<BimPoint2>, taken: List<List<BimPoint2>>): List<BimPoint2> {
        val pieces = BimRoomGeometry.minus(ring, taken)
            .filter { abs(BimRoomGeometry.signedArea(it.first())) > MIN_SIDE_MM * MIN_SIDE_MM }
        if (pieces.isEmpty()) throw BimModelException("Ahí ya está todo cubierto.")
        if (pieces.size > 1 || pieces.single().size > 1) {
            throw BimModelException("Rodea o parte lo que ya hay: dibújalo en dos trozos.")
        }
        return BimOutlines.clean(pieces.single().first())
    }
}
