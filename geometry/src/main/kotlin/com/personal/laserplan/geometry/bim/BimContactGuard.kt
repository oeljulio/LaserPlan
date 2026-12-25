package com.personal.laserplan.geometry.bim

/**
 * Precondición geométrica de los comandos que cambian la conectividad: no pueden
 * dejar material de un muro dentro de otro con el que no comparta nodo (p. ej.
 * cortar a menos de un espesor de una esquina). Es el mismo criterio exacto con
 * el que el kernel de muros invalida un grupo; no ajusta geometría.
 */
internal object BimContactGuard {
    fun requireNoNewPenetration(before: BimDocument, after: BimDocument) {
        val changed = after.walls().filter { before.wall(it.id) != it }
        if (changed.isEmpty()) return
        val all = after.walls()
        for (wall in changed) {
            for (other in all) {
                if (other.id == wall.id || !penetrates(after, wall.id, other.id)) continue
                val existed = before.wall(wall.id) != null && before.wall(other.id) != null
                if (existed && penetrates(before, wall.id, other.id)) continue
                throw BimModelException(
                    "TOPOLOGY_CONTACT_WITHOUT_SHARED_IDENTITY: los muros " + wall.id.value + " y " +
                        other.id.value + " quedarían solapados sin compartir nodo."
                )
            }
        }
    }

    private fun penetrates(document: BimDocument, first: BimWallId, second: BimWallId): Boolean {
        val walls = listOf(planar(document, first), planar(document, second))
        if (walls[0].bottomMm >= walls[1].topMm || walls[1].bottomMm >= walls[0].topMm) return false
        if (separated(document, first, second)) return false
        return Bim3PlanarGroup(walls)
            .unsharedPenetration(walls.associate { it.wallId to emptyList() }) != null
    }

    /** Filtro conservador por cajas, ampliado en el medio espesor de ambos. */
    private fun separated(document: BimDocument, first: BimWallId, second: BimWallId): Boolean {
        val a = document.wallFootprint(first)
        val b = document.wallFootprint(second)
        fun apart(axis: (BimPoint2) -> Double) =
            a.maxOf(axis) + 1.0 < b.minOf(axis) || b.maxOf(axis) + 1.0 < a.minOf(axis)
        return apart { it.xMm } || apart { it.yMm }
    }

    private fun planar(document: BimDocument, id: BimWallId): Bim3PlanarWall {
        val wall = document.wall(id)!!
        val bottom = document.wallBaseZMm(id)
        return Bim3PlanarWall(
            id, document.node(wall.startNodeId)!!.position, document.node(wall.endNodeId)!!.position,
            wall.thicknessMm, wall.startNodeId.value, wall.endNodeId.value,
            bottom, bottom + wall.heightMm, emptyList()
        )
    }
}
