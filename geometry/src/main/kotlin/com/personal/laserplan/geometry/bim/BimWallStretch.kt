package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Cambio de longitud de un muro sin deformar lo que tiene unido. Los muros
 * transversales del extremo que se mueve se desplazan en paralelo (y con ellos
 * los transversales unidos a sus otros nodos); los longitudinales, a 45° o menos
 * del muro editado, conservan su línea y se estiran. Ningún muro cambia de ángulo.
 */
object BimWallStretch {
    private data class Vector(val x: Double, val y: Double) {
        fun cross(other: Vector) = x * other.y - y * other.x
        fun dot(other: Vector) = x * other.x + y * other.y
        val length get() = hypot(x, y)
        fun unit() = Vector(x / length, y / length)
    }

    private fun BimDocument.position(id: BimNodeId) =
        node(id)?.position ?: throw BimModelException("Falta un nodo del muro.")

    private fun between(from: BimPoint2, to: BimPoint2) = Vector(to.xMm - from.xMm, to.yMm - from.yMm)

    /** Extremo que se mueve si no se elige: uno libre y, si no lo hay, el final. */
    fun movesStartByDefault(document: BimDocument, wallId: BimWallId): Boolean {
        val run = BimWallRuns.of(document, wallId)
        fun shared(nodeId: BimNodeId) = document.walls().any {
            it.id !in run.wallIds && (it.startNodeId == nodeId || it.endNodeId == nodeId)
        }
        return shared(run.endNodeId) && !shared(run.startNodeId)
    }

    /**
     * Comandos de nodos y huecos para que el muro entero mida [lengthMm] moviendo
     * su extremo inicial o final. Se rechaza si no puede hacerse sin deformar.
     */
    fun commands(document: BimDocument, wallId: BimWallId, lengthMm: Double, moveStart: Boolean): List<BimCommand> {
        val run = BimWallRuns.of(document, wallId)
        val movingId = if (moveStart) run.startNodeId else run.endNodeId
        val fixedId = if (moveStart) run.endNodeId else run.startNodeId
        val axis = between(document.position(fixedId), document.position(movingId)).unit()
        val growth = lengthMm - run.lengthMm
        val delta = Vector(axis.x * growth, axis.y * growth)

        fun direction(wall: BimWall) =
            between(document.position(wall.startNodeId), document.position(wall.endNodeId)).unit()
        fun transversal(wall: BimWall) = wall.id !in run.wallIds && abs(direction(wall).cross(axis)) > DIAGONAL_SINE
        fun wallsAt(nodeId: BimNodeId) =
            document.walls().filter { it.startNodeId == nodeId || it.endNodeId == nodeId }

        val moved = linkedSetOf(movingId)
        val pending = ArrayDeque(listOf(movingId))
        while (pending.isNotEmpty()) {
            val nodeId = pending.removeFirst()
            wallsAt(nodeId).filter(::transversal).forEach { wall ->
                val other = if (wall.startNodeId == nodeId) wall.endNodeId else wall.startNodeId
                if (moved.add(other)) pending.add(other)
            }
        }
        if (fixedId in moved) throw BimModelException(
            "No se puede cambiar la longitud sin deformar: los dos extremos se moverían a la vez."
        )

        val positions = moved.associateWith { nodeId ->
            val origin = document.position(nodeId)
            val shifted = Vector(delta.x, delta.y)
            val walls = wallsAt(nodeId)
            val across = walls.filter(::transversal).map(::direction)
            val along = walls.filterNot(::transversal).map(::direction)
            // Desplazamiento desde el nodo: sobre las líneas fijas y las desplazadas.
            val offset = if (across.isEmpty() || along.isEmpty()) shifted else {
                val line = along.first()
                val scale = shifted.cross(across.first()) / line.cross(across.first())
                Vector(line.x * scale, line.y * scale)
            }
            val rest = Vector(offset.x - shifted.x, offset.y - shifted.y)
            if (along.any { abs(offset.cross(it)) > TOLERANCE_MM } ||
                across.any { abs(rest.cross(it)) > TOLERANCE_MM }
            ) throw BimModelException("No se puede cambiar la longitud sin deformar los muros unidos.")
            BimPoint2(origin.xMm + offset.x, origin.yMm + offset.y)
        }

        val result = ArrayList<BimCommand>()
        positions.forEach { (nodeId, position) ->
            result += BimCommand.PutNode(document.node(nodeId)!!.copy(position = position))
        }
        document.walls().filter { it.startNodeId in moved || it.endNodeId in moved }.forEach { wall ->
            fun target(id: BimNodeId) = positions[id] ?: document.position(id)
            val before = direction(wall)
            val after = between(target(wall.startNodeId), target(wall.endNodeId))
            if (after.dot(before) < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                throw BimModelException("No se puede cambiar tanto: un muro unido desaparecería.")
            }
            // Si solo se mueve su inicio, sus huecos conservan el sitio en la obra.
            if (wall.startNodeId in moved && wall.endNodeId !in moved) {
                val change = after.length -
                    between(document.position(wall.startNodeId), document.position(wall.endNodeId)).length
                document.openings().filter { it.hostWallId == wall.id }.forEach {
                    result += BimCommand.PutOpening(it.copy(offsetFromStartMm = it.offsetFromStartMm + change))
                }
            }
        }
        return result
    }

    private const val DIAGONAL_SINE = 0.7072
    private const val TOLERANCE_MM = 0.001
}
