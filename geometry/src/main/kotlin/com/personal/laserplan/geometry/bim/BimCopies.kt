package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Copiar en fila y mover varios. Cada operación es un solo comando: o entra entera
 * o no cambia nada, y se deshace de una vez.
 */
object BimCopies {
    const val MAX_COPIES = 50

    /** Las cubiertas y los acabados de estancia salen de los muros; la barandilla alojada, de su escalera. */
    fun copyable(element: BimBuildingElement): Boolean = when (element) {
        is BimRoof, is BimCeiling, is BimTiling -> false
        is BimRailing -> element.stairId == null
        else -> true
    }

    private fun check(times: Int, dxMm: Double, dyMm: Double) {
        if (times !in 1..MAX_COPIES) throw BimModelException("Indica entre 1 y $MAX_COPIES copias.")
        if (!dxMm.isFinite() || !dyMm.isFinite() || hypot(dxMm, dyMm) < 1.0) {
            throw BimModelException("Indica una separación de al menos 1 mm.")
        }
    }

    private fun chosen(document: BimDocument, ids: Collection<BimBuildingId>): List<BimBuildingElement> {
        val elements = ids.distinct().mapNotNull(document::element).filter(::copyable)
        if (elements.isEmpty()) throw BimModelException("No hay nada que se pueda copiar o mover.")
        return elements
    }

    private fun renamed(element: BimBuildingElement, id: BimBuildingId, name: String): BimBuildingElement =
        when (element) {
            is BimColumn -> element.copy(id = id, name = name)
            is BimStair -> element.copy(id = id, name = name)
            is BimSlabHole -> element.copy(id = id, name = name)
            is BimBeam -> element.copy(id = id, name = name)
            is BimDrainage -> element.copy(id = id, name = name)
            is BimRailing -> element.copy(id = id, name = name)
            is BimGate -> element.copy(id = id, name = name)
            is BimObject -> element.copy(id = id, name = name)
            is BimRoof, is BimCeiling, is BimTiling -> element
        }

    /** [times] copias de [ids], cada una desplazada ([dxMm], [dyMm]) de la anterior. */
    fun elements(
        document: BimDocument, ids: Collection<BimBuildingId>, times: Int, dxMm: Double, dyMm: Double
    ): BimCommand {
        check(times, dxMm, dyMm)
        val originals = chosen(document, ids)
        val used = document.elements().mapTo(HashSet()) { it.name }
        val commands = (1..times).flatMap { copy ->
            originals.map { original ->
                val base = original.name.replace(Regex(" \\d+$"), "")
                val name = generateSequence(1) { it + 1 }.map { "$base $it" }.first { it !in used }
                used += name
                val moved = BimElementPlacement.moved(original, dxMm * copy, dyMm * copy)
                BimCommand.PutElement(renamed(moved, BimBuildingId.generate(), name))
            }
        }
        return BimCommand.Batch(commands)
    }

    /** Desplaza juntos [ids]; los pilares arrastran a los alineados con ellos en otras plantas. */
    fun move(document: BimDocument, ids: Collection<BimBuildingId>, dxMm: Double, dyMm: Double): BimCommand {
        check(1, dxMm, dyMm)
        val originals = chosen(document, ids)
        val columns = originals.filterIsInstance<BimColumn>()
        val stacked = document.elements().filterIsInstance<BimColumn>().filter { other ->
            originals.none { it.id == other.id } && columns.any { it.location.distanceTo(other.location) < 1.0 }
        }
        return BimCommand.Batch(
            (originals + stacked).map { BimCommand.PutElement(BimElementPlacement.moved(it, dxMm, dyMm)) }
        )
    }

    /** [times] copias del hueco [id] a lo largo de su muro, separadas [stepMm] (negativo: hacia el inicio). */
    fun openings(document: BimDocument, id: BimOpeningId, times: Int, stepMm: Double): BimCommand {
        check(times, stepMm, 0.0)
        val original = document.opening(id) ?: throw BimModelException("El hueco ya no existe.")
        val others = document.openings().filter { it.hostWallId == original.hostWallId }
        if (others.any { abs(stepMm) < it.widthMm && abs(stepMm) < original.widthMm }) {
            throw BimModelException("La separación es menor que el hueco: las copias se pisarían.")
        }
        val placed = ArrayList(others)
        val commands = (1..times).map { copy ->
            val next = original.copy(
                id = BimOpeningId.generate(), offsetFromStartMm = original.offsetFromStartMm + stepMm * copy
            )
            if (placed.any {
                    next.offsetFromStartMm < it.offsetFromStartMm + it.widthMm - 0.001 &&
                        it.offsetFromStartMm < next.offsetFromStartMm + next.widthMm - 0.001
                }) throw BimModelException("Una copia pisaría otro hueco.")
            placed += next
            BimOpeningPlacement.put(document, next)
        }
        return BimCommand.Batch(commands)
    }
}
