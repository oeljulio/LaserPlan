package com.personal.laserplan.geometry.bim

import kotlin.math.abs

/** Comandos de una creación en curso y el documento que resulta de ellos. */
internal class BimWallDraft(var document: BimDocument) {
    val commands = ArrayList<BimCommand>()

    fun apply(command: BimCommand) {
        document = BimCommandProcessor.execute(document, command).document
        commands += command
    }

    private fun position(nodeId: BimNodeId): BimPoint2 = document.node(nodeId)!!.position

    /**
     * Coloca el muro [from]-[to] sin que cruce a ningún otro: en cada cruce el
     * muro existente sigue entero y el nuevo queda en muros independientes. En
     * los nodos por los que no pasa otro muro, el nuevo continúa entero.
     * Devuelve el primer tramo.
     */
    fun placeWall(
        from: BimNodeId,
        to: BimNodeId,
        levelId: BimLevelId,
        thicknessMm: Double,
        heightMm: Double,
        typeId: BimWallTypeId? = null
    ): BimWallId {
        val a = position(from)
        val b = position(to)
        val length = a.distanceTo(b)
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        fun station(p: BimPoint2) = (p.xMm - a.xMm) * ux + (p.yMm - a.yMm) * uy
        fun offset(p: BimPoint2) = abs((p.xMm - a.xMm) * uy - (p.yMm - a.yMm) * ux)
        fun inner(s: Double) = s > TOUCH_MM && s < length - TOUCH_MM

        // Solo se cruzan los muros que comparten altura con el nuevo.
        val walls = document.walls().filter {
            it.levelId == levelId && it.baseOffsetMm < heightMm && it.baseOffsetMm + it.heightMm > 0.0
        }
        val cuts = LinkedHashMap<BimNodeId, Double>()
        walls.flatMap { listOf(it.startNodeId, it.endNodeId) }.distinct()
            .filter { it != from && it != to }.forEach { nodeId ->
                val p = position(nodeId)
                if (offset(p) <= TOUCH_MM && inner(station(p))) cuts[nodeId] = station(p)
            }
        walls.forEach { wall ->
            val c = position(wall.startNodeId)
            val d = position(wall.endNodeId)
            val meet = when (val found = BimExactGeometry.intersection(a, b, c, d)) {
                is BimExactGeometry.Intersection.Point -> found.point
                is BimExactGeometry.Intersection.NotRepresentable -> BimPoint2(
                    BimExactGeometry.capture(found.approximate.xMm),
                    BimExactGeometry.capture(found.approximate.yMm)
                )
                else -> return@forEach
            }
            val s = station(meet)
            if (!inner(s) || meet.distanceTo(c) <= TOUCH_MM || meet.distanceTo(d) <= TOUCH_MM) return@forEach
            val shared = cuts.entries.firstOrNull { abs(it.value - s) <= TOUCH_MM }?.key
            val nodeId = shared ?: BimNodeId.generate()
            apply(BimCommand.SplitWall(wall.id, shared?.let(::position) ?: meet, nodeId, BimWallId.generate()))
            cuts[nodeId] = s
        }

        val crossed = cuts.keys.filter { nodeId ->
            document.walls()
                .filter { it.startNodeId == nodeId || it.endNodeId == nodeId }
                .groupBy { it.runId }.any { it.value.size >= 2 }
        }.toSet()
        var first: BimWallId? = null
        var runId: String? = null
        var previous = from
        for (nodeId in cuts.entries.sortedBy { it.value }.map { it.key } + to) {
            val id = BimWallId.generate()
            val run = runId ?: id.value
            apply(
                BimCommand.PutWall(
                    BimWall(id, previous, nodeId, levelId, 0.0, thicknessMm, heightMm, runId = run, typeId = typeId,
                        onStructure = true)
                )
            )
            if (first == null) first = id
            runId = run.takeUnless { nodeId in crossed }
            previous = nodeId
        }
        return first!!
    }

    private companion object {
        const val TOUCH_MM = 0.5
    }
}
