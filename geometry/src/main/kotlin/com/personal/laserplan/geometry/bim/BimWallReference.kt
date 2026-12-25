package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.sqrt

/** Línea del muro que marca el usuario al dibujar; los lados se miran desde el inicio. */
enum class BimWallReference { AXIS, LEFT_FACE, RIGHT_FACE }

/**
 * Crea un muro a partir de su línea de referencia. El modelo guarda el eje: la
 * cara marcada solo decide dónde queda. Con [connect], una cara que toca otro
 * muro lo une por los ejes: en esquina ajusta el extremo libre del existente y
 * en T lo divide.
 */
object BimWallReferenceBuilder {
    private const val TOUCH_MM = 0.5
    private const val PARALLEL_SINE = 1e-6

    /** Eje que corresponde a la línea de referencia [start]-[end]. */
    fun axis(
        start: BimPoint2,
        end: BimPoint2,
        reference: BimWallReference,
        thicknessMm: Double
    ): Pair<BimPoint2, BimPoint2> {
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val length = sqrt(dx * dx + dy * dy)
        if (length <= 0.0 || reference == BimWallReference.AXIS) return start to end
        val side = if (reference == BimWallReference.LEFT_FACE) -1.0 else 1.0
        // Normal izquierda del sentido de dibujo.
        val ox = side * -dy / length * thicknessMm / 2.0
        val oy = side * dx / length * thicknessMm / 2.0
        fun shift(p: BimPoint2) = BimPoint2(
            BimExactGeometry.capture(p.xMm + ox), BimExactGeometry.capture(p.yMm + oy)
        )
        return shift(start) to shift(end)
    }

    /** Comando único con los ajustes de unión y el muro nuevo. */
    fun create(
        document: BimDocument,
        levelId: BimLevelId,
        start: BimPoint2,
        end: BimPoint2,
        reference: BimWallReference,
        thicknessMm: Double,
        connect: Boolean,
        heightMm: Double = 2500.0,
        typeId: BimWallTypeId? = null
    ): BimWallCreationCommand {
        if (document.level(levelId) == null) throw BimModelException("El nivel activo no existe.")
        if (start.distanceTo(end) <= TOUCH_MM) {
            throw BimModelException("El inicio y el final no pueden ser el mismo punto.")
        }
        val (a, b) = axis(start, end, reference, thicknessMm)
        val draft = BimWallDraft(document)

        fun node(touch: BimPoint2, onAxis: BimPoint2): BimNodeId {
            if (connect) {
                draft.document.nodes()
                    .firstOrNull { it.levelId == levelId && it.position.distanceTo(onAxis) <= TOUCH_MM }
                    ?.let { return it.id }
                join(draft.document, levelId, touch, onAxis, a, b, thicknessMm, draft::apply)?.let { return it }
            }
            val created = BimNode(BimNodeId.generate(), levelId, onAxis)
            draft.apply(BimCommand.PutNode(created))
            return created.id
        }

        val first = node(start, a)
        val second = node(end, b)
        if (first == second) throw BimModelException("El inicio y el final no pueden ser el mismo nodo.")
        val wallId = draft.placeWall(first, second, levelId, thicknessMm, heightMm, typeId)
        return BimWallCreationCommand(wallId, BimCommand.Batch(draft.commands))
    }

    private class Host(
        val wall: BimWall,
        val start: BimNode,
        val end: BimNode,
        val station: Double,
        val offset: Double,
        val length: Double
    )

    /** Nodo al que se une el extremo que toca [touch], o null si no toca ningún muro. */
    private fun join(
        document: BimDocument,
        levelId: BimLevelId,
        touch: BimPoint2,
        onAxis: BimPoint2,
        a: BimPoint2,
        b: BimPoint2,
        thicknessMm: Double,
        apply: (BimCommand) -> Unit
    ): BimNodeId? {
        val length = a.distanceTo(b)
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        val host = document.walls().filter { it.levelId == levelId }.mapNotNull { wall ->
            val s = document.node(wall.startNodeId)!!
            val e = document.node(wall.endNodeId)!!
            val wallLength = s.position.distanceTo(e.position)
            val vx = (e.position.xMm - s.position.xMm) / wallLength
            val vy = (e.position.yMm - s.position.yMm) / wallLength
            // Los muros paralelos no tienen un punto de unión.
            if (abs(ux * vy - uy * vx) <= PARALLEL_SINE) return@mapNotNull null
            val px = touch.xMm - s.position.xMm
            val py = touch.yMm - s.position.yMm
            val station = px * vx + py * vy
            val offset = abs(px * vy - py * vx)
            val reach = wall.thicknessMm / 2.0 + TOUCH_MM
            if (offset > reach || station < -reach || station > wallLength + reach) null
            else Host(wall, s, e, station, offset, wallLength)
        }.minWithOrNull(compareBy<Host>({ it.offset }, { it.wall.id.value })) ?: return null

        val meet = meeting(a, b, host.start.position, host.end.position, onAxis)
        val endZone = host.wall.thicknessMm / 2.0 + TOUCH_MM
        val corner = when {
            host.station <= endZone && degree(document, host.start.id) == 1 -> host.start to host.end
            host.station >= host.length - endZone && degree(document, host.end.id) == 1 -> host.end to host.start
            else -> null
        }
        if (corner != null) {
            val (free, other) = corner
            if (free.position.distanceTo(meet) <= TOUCH_MM) return free.id
            val keepsSense = (meet.xMm - other.position.xMm) * (free.position.xMm - other.position.xMm) +
                (meet.yMm - other.position.yMm) * (free.position.yMm - other.position.yMm) > 0.0
            if (free.position.distanceTo(meet) <= 2.0 * (thicknessMm + host.wall.thicknessMm) && keepsSense) {
                if (document.openings().any { it.hostWallId == host.wall.id }) {
                    throw BimModelException("El muro tiene huecos: no se puede ajustar su esquina.")
                }
                apply(BimCommand.PutNode(BimNode(free.id, levelId, meet)))
                return free.id
            }
        }
        listOf(host.start, host.end).firstOrNull { it.position.distanceTo(meet) <= TOUCH_MM }
            ?.let { return it.id }
        val split = BimExactGeometry.pointOnAxis(host.start.position, host.end.position, meet)
            ?.takeIf { it.distanceTo(meet) <= TOUCH_MM }
            ?: throw BimModelException("No se puede unir por la cara en ese punto; une por el eje.")
        val nodeId = BimNodeId.generate()
        apply(BimCommand.SplitWall(host.wall.id, split, nodeId, BimWallId.generate()))
        return nodeId
    }

    private fun degree(document: BimDocument, nodeId: BimNodeId): Int =
        document.walls().count { it.startNodeId == nodeId || it.endNodeId == nodeId }

    /** Cruce de las rectas de ambos ejes; conserva exactas las coordenadas alineadas. */
    private fun meeting(
        a: BimPoint2,
        b: BimPoint2,
        c: BimPoint2,
        d: BimPoint2,
        fallback: BimPoint2
    ): BimPoint2 {
        val rx = b.xMm - a.xMm
        val ry = b.yMm - a.yMm
        val sx = d.xMm - c.xMm
        val sy = d.yMm - c.yMm
        val cross = rx * sy - ry * sx
        if (cross == 0.0) return fallback
        val t = ((c.xMm - a.xMm) * sy - (c.yMm - a.yMm) * sx) / cross
        val x = when {
            sx == 0.0 -> c.xMm
            rx == 0.0 -> a.xMm
            else -> BimExactGeometry.capture(a.xMm + t * rx)
        }
        val y = when {
            sy == 0.0 -> c.yMm
            ry == 0.0 -> a.yMm
            else -> BimExactGeometry.capture(a.yMm + t * ry)
        }
        return BimPoint2(x, y)
    }
}
