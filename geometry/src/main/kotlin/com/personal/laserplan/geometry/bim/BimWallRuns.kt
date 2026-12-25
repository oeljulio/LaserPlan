package com.personal.laserplan.geometry.bim

import kotlin.math.hypot

/**
 * Muro entero tal como lo ve el usuario: tramos encadenados que comparten
 * [BimWall.runId], nivel, espesor, altura y base. Los tramos existen porque la
 * topología necesita un nodo en cada encuentro.
 *
 * @property wallIds tramos ordenados desde [startNodeId] hasta [endNodeId].
 * @property lengthMm suma de las longitudes de los tramos (mm).
 */
data class BimWallRun(
    val wallIds: List<BimWallId>,
    val startNodeId: BimNodeId,
    val endNodeId: BimNodeId,
    val lengthMm: Double
)

/** Consultas y comandos sobre muros enteros. No mantiene estado ni modifica nada. */
object BimWallRuns {
    private const val STRAIGHT_COSINE = -0.999999999

    /** Muro entero al que pertenece [wallId]; si el tramo no tiene continuación, solo él. */
    fun of(document: BimDocument, wallId: BimWallId): BimWallRun {
        val seed = document.wall(wallId) ?: throw BimModelException("El muro seleccionado ya no existe.")
        val members = document.walls().filter {
            it.runId == seed.runId && it.levelId == seed.levelId && it.thicknessMm == seed.thicknessMm &&
                it.heightMm == seed.heightMm && it.baseOffsetMm == seed.baseOffsetMm
        }.sortedBy { it.id.value }
        val visited = hashSetOf(seed.id)
        fun walk(from: BimNodeId): Pair<List<BimWallId>, BimNodeId> {
            val ids = ArrayList<BimWallId>()
            var node = from
            while (true) {
                val next = members.filter {
                    it.id !in visited && (it.startNodeId == node || it.endNodeId == node)
                }.singleOrNull() ?: return ids to node
                visited += next.id
                ids += next.id
                node = if (next.startNodeId == node) next.endNodeId else next.startNodeId
            }
        }
        val (before, start) = walk(seed.startNodeId)
        val (after, end) = walk(seed.endNodeId)
        val ids = before.reversed() + seed.id + after
        val length = ids.sumOf { id ->
            val wall = document.wall(id)!!
            document.node(wall.startNodeId)!!.position.distanceTo(document.node(wall.endNodeId)!!.position)
        }
        return BimWallRun(ids, start, end, length)
    }

    /**
     * Comando que convierte en un solo muro los tramos alineados de un nivel que
     * comparten nodo, espesor, altura y base; nulo si no hay ninguno. Solo cambia
     * la identidad de muro, nunca la geometría.
     */
    fun mergeAlignedCommand(document: BimDocument, levelId: BimLevelId): BimCommand? {
        val walls = document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }
        val parent = HashMap<String, String>()
        fun root(id: String): String = parent[id]?.let(::root) ?: id
        val atNode = HashMap<BimNodeId, MutableList<BimWall>>()
        walls.forEach {
            atNode.getOrPut(it.startNodeId) { ArrayList() } += it
            atNode.getOrPut(it.endNodeId) { ArrayList() } += it
        }
        atNode.forEach { (node, incident) ->
            for (i in incident.indices) for (j in i + 1 until incident.size) {
                val a = incident[i]
                val b = incident[j]
                if (a.thicknessMm != b.thicknessMm || a.heightMm != b.heightMm ||
                    a.baseOffsetMm != b.baseOffsetMm || cosine(document, node, a, b) > STRAIGHT_COSINE
                ) continue
                val first = root(a.runId)
                val second = root(b.runId)
                if (first != second) parent[maxOf(first, second)] = minOf(first, second)
            }
        }
        val changed = walls.filter { root(it.runId) != it.runId }
        return if (changed.isEmpty()) null
        else BimCommand.Batch(changed.map { BimCommand.PutWall(it.copy(runId = root(it.runId))) })
    }

    /**
     * Nodos del muro entero en los que puede elegirse quién manda: esquinas de
     * dos muros y cruces de dos muros continuos.
     */
    fun dominanceNodes(document: BimDocument, wallId: BimWallId): List<BimNodeId> {
        val run = of(document, wallId)
        val nodes = run.wallIds.flatMap { id ->
            document.wall(id)!!.let { listOf(it.startNodeId, it.endNodeId) }
        }.distinct()
        return nodes.filter { node ->
            val incident = document.walls()
                .filter { it.startNodeId == node || it.endNodeId == node }.sortedBy { it.id.value }
            val opposite = incident.indices.flatMap { i ->
                (i + 1 until incident.size).map { incident[i] to incident[it] }
            }.count { cosine(document, node, it.first, it.second) <= STRAIGHT_COSINE }
            if (incident.size == 2) opposite == 0 else opposite >= 2
        }
    }

    /** Verdadero si el muro entero ya manda en todos los nodos donde puede elegirse. */
    fun dominates(document: BimDocument, wallId: BimWallId): Boolean {
        val runId = document.wall(wallId)?.runId ?: return false
        val nodes = dominanceNodes(document, wallId)
        return nodes.isNotEmpty() && nodes.all { document.node(it)!!.throughRunId == runId }
    }

    /** Hace que el muro entero mande en sus encuentros, o quita la elección si ya manda. */
    fun toggleDominanceCommand(document: BimDocument, wallId: BimWallId): BimCommand {
        val runId = document.wall(wallId)?.runId ?: throw BimModelException("El muro seleccionado ya no existe.")
        val nodes = dominanceNodes(document, wallId)
        if (nodes.isEmpty()) throw BimModelException("Este muro no tiene encuentros donde elegir.")
        val value = if (dominates(document, wallId)) null else runId
        return BimCommand.Batch(nodes.map { BimCommand.PutNode(document.node(it)!!.copy(throughRunId = value)) })
    }

    private fun cosine(document: BimDocument, node: BimNodeId, a: BimWall, b: BimWall): Double {
        val origin = document.node(node)!!.position
        fun direction(wall: BimWall): Pair<Double, Double> {
            val other = document.node(if (wall.startNodeId == node) wall.endNodeId else wall.startNodeId)!!.position
            val x = other.xMm - origin.xMm
            val y = other.yMm - origin.yMm
            val length = hypot(x, y)
            return x / length to y / length
        }
        val first = direction(a)
        val second = direction(b)
        return first.first * second.first + first.second * second.second
    }
}
