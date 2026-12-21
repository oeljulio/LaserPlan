package com.personal.laserplan.geometry

import kotlin.math.PI
import kotlin.math.atan2

/**
 * Arco geométrico exacto de un símbolo de puerta.
 * [startPoint] y [endPoint] son los extremos exactos del arco.
 */
data class OpeningArc(
    val center: Point2D,
    val radiusMm: Double,
    val startPoint: Point2D,
    val endPoint: Point2D,
    val counterClockwise: Boolean = true
) {
    init {
        require(radiusMm > 0 && radiusMm.isFinite()) {
            "Radio de arco inválido: $radiusMm mm"
        }
    }

    /**
     * Puntos deterministas del arco para renderizado, con [segments] tramos.
     * El primer y último punto son exactamente [startPoint] y [endPoint].
     */
    fun samplePoints(segments: Int = 32): List<Point2D> {
        val count = segments.coerceAtLeast(1)
        val sx = startPoint.x - center.x
        val sy = startPoint.y - center.y
        val ex = endPoint.x - center.x
        val ey = endPoint.y - center.y
        val startAngle = atan2(sy, sx)
        var sweep = atan2(sx * ey - sy * ex, sx * ex + sy * ey)
        if (counterClockwise) {
            if (sweep <= 0.0) sweep += 2.0 * PI
        } else {
            if (sweep >= 0.0) sweep -= 2.0 * PI
        }
        val points = ArrayList<Point2D>(count + 1)
        for (i in 0..count) {
            if (i == 0) {
                points.add(startPoint)
            } else if (i == count) {
                points.add(endPoint)
            } else {
                val angle = startAngle + sweep * (i.toDouble() / count.toDouble())
                points.add(
                    Point2D(
                        center.x + radiusMm * kotlin.math.cos(angle),
                        center.y + radiusMm * kotlin.math.sin(angle)
                    )
                )
            }
        }
        return points
    }
}

sealed interface OpeningSymbolGeometry {
    val openingId: GeometryId
    val wallId: GeometryId
}

/**
 * Símbolo de puerta D-B1: una hoja, bisagra START y giro LEFT, derivado del
 * marco local de la pared e independiente de `referenceFace`.
 */
data class DoorSymbolGeometry(
    override val openingId: GeometryId,
    override val wallId: GeometryId,
    val pivot: Point2D,
    val closedLeaf: Segment,
    val openLeaf: Segment,
    val arc: OpeningArc
) : OpeningSymbolGeometry

/**
 * Símbolo de ventana D-V1: línea de vidrio centrada en el eje y, solo si
 * `frameDepthMm != null`, dos líneas de marco paralelas al eje.
 */
data class WindowSymbolGeometry(
    override val openingId: GeometryId,
    override val wallId: GeometryId,
    val hasFrame: Boolean,
    val frameLines: List<Segment>,
    val glassLine: Segment
) : OpeningSymbolGeometry

/** Paso: sin hoja, arco ni marco; solo hueco recortado con jambas. */
data class PassageSymbolGeometry(
    override val openingId: GeometryId,
    override val wallId: GeometryId
) : OpeningSymbolGeometry

/**
 * Resolutor geométrico puro de símbolos de hueco en mm reales.
 */
object OpeningSymbolResolver {

    fun resolve(wall: WallElement, opening: WallOpeningElement): OpeningSymbolGeometry {
        val u = PlanGeometry.direction(wall)
        val n = PlanGeometry.leftNormal(wall)
        return when (opening.type) {
            OpeningType.DOOR -> {
                val config = requireNotNull(opening.doorConfig) {
                    "La puerta ${opening.id} no tiene DoorConfig"
                }
                val width = opening.widthMm
                val hingeAtStart = config.hinge == DoorHinge.START
                val swingSign = if (config.swing == DoorSwing.LEFT) 1.0 else -1.0
                val hingePoint = if (hingeAtStart) {
                    opening.placement.start
                } else {
                    opening.placement.end
                }
                // Pivote en la cara de la pared del lado de giro, sobre la
                // jamba de la bisagra (marco local u inicio→fin, n izquierda).
                val pivot = Point2D(
                    hingePoint.x + n.x * (wall.thicknessMm / 2.0) * swingSign,
                    hingePoint.y + n.y * (wall.thicknessMm / 2.0) * swingSign
                )
                // La hoja cerrada recorre la cara hacia la jamba opuesta; la
                // hoja abierta es perpendicular hacia el lado de giro.
                val closedDir = if (hingeAtStart) u else Point2D(-u.x, -u.y)
                val sideDir = Point2D(n.x * swingSign, n.y * swingSign)
                val closedEnd = Point2D(
                    pivot.x + closedDir.x * width,
                    pivot.y + closedDir.y * width
                )
                val openEnd = Point2D(
                    pivot.x + sideDir.x * width,
                    pivot.y + sideDir.y * width
                )
                val cross = closedDir.x * sideDir.y - closedDir.y * sideDir.x
                DoorSymbolGeometry(
                    openingId = opening.id,
                    wallId = wall.id,
                    pivot = pivot,
                    closedLeaf = Segment(pivot, closedEnd),
                    openLeaf = Segment(pivot, openEnd),
                    arc = OpeningArc(
                        center = pivot,
                        radiusMm = width,
                        startPoint = closedEnd,
                        endPoint = openEnd,
                        counterClockwise = cross > 0.0
                    )
                )
            }

            OpeningType.WINDOW -> {
                val start = opening.placement.start
                val end = opening.placement.end
                val glassLine = Segment(start, end)
                val frame = opening.frameDepthMm
                val frameLines = if (frame == null) {
                    emptyList()
                } else {
                    val distanceFromAxis = wall.thicknessMm / 2.0 - frame
                    val offset = Point2D(
                        n.x * distanceFromAxis,
                        n.y * distanceFromAxis
                    )
                    listOf(
                        Segment(
                            Point2D(start.x + offset.x, start.y + offset.y),
                            Point2D(end.x + offset.x, end.y + offset.y)
                        ),
                        Segment(
                            Point2D(start.x - offset.x, start.y - offset.y),
                            Point2D(end.x - offset.x, end.y - offset.y)
                        )
                    )
                }
                WindowSymbolGeometry(
                    openingId = opening.id,
                    wallId = wall.id,
                    hasFrame = frame != null,
                    frameLines = frameLines,
                    glassLine = glassLine
                )
            }

            OpeningType.PASSAGE -> PassageSymbolGeometry(
                openingId = opening.id,
                wallId = wall.id
            )
        }
    }
}
