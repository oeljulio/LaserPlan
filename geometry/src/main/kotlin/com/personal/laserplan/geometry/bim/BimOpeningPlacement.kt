package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToLong

/**
 * Tramo de un muro donde cabe un hueco: desde [fromMm] hasta [toMm], medidos
 * sobre el eje desde el nodo inicial. Los límites son las caras interiores de
 * las esquinas y encuentros.
 */
data class BimFreeRange(val fromMm: Double, val toMm: Double)

/** Colocación de huecos sobre un muro: cuánto sitio hay y dónde queda uno. */
object BimOpeningPlacement {
    /** Paso de la distancia a la esquina al colocar con el dedo. */
    const val STEP_MM = 10.0

    /** Sitio disponible en el muro, descontando lo que ocupan los muros unidos. */
    fun freeRange(document: BimDocument, wallId: BimWallId): BimFreeRange {
        val wall = document.wall(wallId) ?: throw BimModelException("El muro ya no existe.")
        val start = document.node(wall.startNodeId)!!.position
        val end = document.node(wall.endNodeId)!!.position
        val length = start.distanceTo(end)
        val ux = (end.xMm - start.xMm) / length
        val uy = (end.yMm - start.yMm) / length

        fun inset(nodeId: BimNodeId, dx: Double, dy: Double): Double =
            document.walls().filter { it.id != wallId && (it.startNodeId == nodeId || it.endNodeId == nodeId) }
                .maxOfOrNull { other ->
                    val here = document.node(nodeId)!!.position
                    val there = document.node(
                        if (other.startNodeId == nodeId) other.endNodeId else other.startNodeId
                    )!!.position
                    val size = hypot(there.xMm - here.xMm, there.yMm - here.yMm)
                    val vx = (there.xMm - here.xMm) / size
                    val vy = (there.yMm - here.yMm) / size
                    val sine = abs(dx * vy - dy * vx)
                    // Un muro alineado continúa este: no estorba.
                    if (sine < 1e-6) 0.0
                    else (other.thicknessMm / 2.0 + wall.thicknessMm / 2.0 * abs(dx * vx + dy * vy)) / sine
                } ?: 0.0

        return BimFreeRange(inset(wall.startNodeId, ux, uy), length - inset(wall.endNodeId, -ux, -uy))
    }

    /**
     * Hueco centrado donde se toca, sin salirse del sitio libre y con la
     * distancia a la esquina en pasos de [STEP_MM]. Abre hacia el lado tocado.
     */
    fun place(
        document: BimDocument,
        wallId: BimWallId,
        touch: BimPoint2,
        type: BimOpeningType,
        widthMm: Double,
        heightMm: Double,
        sillMm: Double,
        id: BimOpeningId = BimOpeningId.generate()
    ): BimOpening {
        val range = freeRange(document, wallId)
        val room = range.toMm - range.fromMm - widthMm
        if (room < -0.001) throw BimModelException("El hueco no cabe en este muro.")
        val wall = document.wall(wallId)!!
        val start = document.node(wall.startNodeId)!!.position
        val end = document.node(wall.endNodeId)!!.position
        val length = start.distanceTo(end)
        val ux = (end.xMm - start.xMm) / length
        val uy = (end.yMm - start.yMm) / length
        val station = (touch.xMm - start.xMm) * ux + (touch.yMm - start.yMm) * uy
        val wanted = station - widthMm / 2.0 - range.fromMm
        val distance = ((wanted / STEP_MM).roundToLong() * STEP_MM).coerceIn(0.0, maxOf(room, 0.0))
        val cross = ux * (touch.yMm - start.yMm) - uy * (touch.xMm - start.xMm)
        return BimOpening(
            id, wallId, type, range.fromMm + distance, widthMm,
            BimSillHeight.Defined(if (type == BimOpeningType.WINDOW) sillMm else 0.0), heightMm,
            opensRight = cross < 0.0
        )
    }

    /** Distancias libres desde el hueco hasta la esquina inicial y la final. */
    fun distances(document: BimDocument, opening: BimOpening): Pair<Double, Double> {
        val range = freeRange(document, opening.hostWallId)
        return opening.offsetFromStartMm - range.fromMm to
            range.toMm - opening.offsetFromStartMm - opening.widthMm
    }

    /** Guarda un hueco editado, que debe quedar dentro del sitio libre. */
    fun put(document: BimDocument, opening: BimOpening): BimCommand {
        val range = freeRange(document, opening.hostWallId)
        if (opening.offsetFromStartMm < range.fromMm - 0.001 ||
            opening.offsetFromStartMm + opening.widthMm > range.toMm + 0.001
        ) throw BimModelException("El hueco invadiría una esquina o un encuentro.")
        return BimCommand.PutOpening(opening)
    }

    /** Borra un hueco con su procedencia numérica. */
    fun delete(document: BimDocument, id: BimOpeningId): BimCommand = BimCommand.Batch(
        document.parameterProvenance().filter { it.elementId == id.value }
            .map { BimCommand.RemoveParameterProvenance(it.elementId, it.parameterId) } +
            BimCommand.RemoveOpening(id)
    )
}
