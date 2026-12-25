package com.personal.laserplan.geometry.bim

/**
 * Referencia temporal y tipada a la que puede conectarse un muro (contratos
 * BIM-3 §4). Está ligada a documento, revisión y nivel. Detectarla no muta nada.
 */
sealed interface BimConnectionCandidate {
    val documentId: BimDocumentId
    val revision: Long
    val levelId: BimLevelId
    /** Posición exacta a la que se conectaría. */
    val point: BimPoint2
    /** Distancia al puntero; solo sirve para ofrecer el candidato. */
    val distanceMm: Double

    data class ExistingNode(
        override val documentId: BimDocumentId, override val revision: Long, override val levelId: BimLevelId,
        override val point: BimPoint2, override val distanceMm: Double,
        val nodeId: BimNodeId
    ) : BimConnectionCandidate

    /** [point] está exactamente sobre el eje; [stationMm] es informativa. */
    data class WallAxisPoint(
        override val documentId: BimDocumentId, override val revision: Long, override val levelId: BimLevelId,
        override val point: BimPoint2, override val distanceMm: Double,
        val wallId: BimWallId, val stationMm: Double
    ) : BimConnectionCandidate

    data class WallAxisIntersection(
        override val documentId: BimDocumentId, override val revision: Long, override val levelId: BimLevelId,
        override val point: BimPoint2, override val distanceMm: Double,
        val hostWallIds: List<BimWallId>, val stationsMm: List<Double>
    ) : BimConnectionCandidate

    /** Varios nodos con las mismas coordenadas: exige elegir superviviente. */
    data class AmbiguousCoincidentNodes(
        override val documentId: BimDocumentId, override val revision: Long, override val levelId: BimLevelId,
        override val point: BimPoint2, override val distanceMm: Double,
        val nodeIds: List<BimNodeId>
    ) : BimConnectionCandidate

    /** Ejes superpuestos: no hay un punto único y no se divide nada. */
    data class CollinearOverlap(
        override val documentId: BimDocumentId, override val revision: Long, override val levelId: BimLevelId,
        override val point: BimPoint2, override val distanceMm: Double,
        val wallIds: List<BimWallId>
    ) : BimConnectionCandidate

    /** Hay un encuentro, pero sin coordenadas exactas: no se puede confirmar. */
    data class NotRepresentable(
        override val documentId: BimDocumentId, override val revision: Long, override val levelId: BimLevelId,
        override val point: BimPoint2, override val distanceMm: Double,
        val wallIds: List<BimWallId>
    ) : BimConnectionCandidate
}

/** Extremo del muro que se va a crear. */
sealed interface BimWallEnd {
    val point: BimPoint2

    /** Extremo libre: crea un nodo nuevo. */
    data class Free(override val point: BimPoint2) : BimWallEnd

    /**
     * Extremo conectado a un candidato aceptado. [survivorId] es obligatorio con
     * nodos coincidentes; [hostWallIds] debe contener todos los anfitriones del cruce.
     */
    data class Connected(
        val candidate: BimConnectionCandidate,
        val survivorId: BimNodeId? = null,
        val hostWallIds: List<BimWallId>? = null
    ) : BimWallEnd {
        override val point: BimPoint2 get() = candidate.point
    }
}

/** Detección de candidatos y composición de la creación conectada. */
object BimWallConnection {
    /**
     * Candidato del nivel dentro de [captureRadiusMm] (el radio de captura de
     * pantalla convertido a mm), o null. Un nodo prevalece sobre un eje.
     */
    fun detect(
        document: BimDocument,
        levelId: BimLevelId,
        cursor: BimPoint2,
        captureRadiusMm: Double
    ): BimConnectionCandidate? {
        require(captureRadiusMm.isFinite() && captureRadiusMm > 0.0)
        val nodes = document.nodes().filter { it.levelId == levelId }
        val nearest = nodes.filter { it.position.distanceTo(cursor) <= captureRadiusMm }
            .minWithOrNull(compareBy<BimNode>({ it.position.distanceTo(cursor) }, { it.id.value }))
        if (nearest != null) {
            val coincident = nodes.filter {
                it.position.xMm == nearest.position.xMm && it.position.yMm == nearest.position.yMm
            }.map { it.id }.sortedBy { it.value }
            val distance = nearest.position.distanceTo(cursor)
            return if (coincident.size == 1) {
                BimConnectionCandidate.ExistingNode(
                    document.id, document.revision, levelId, nearest.position, distance, nearest.id
                )
            } else BimConnectionCandidate.AmbiguousCoincidentNodes(
                document.id, document.revision, levelId, nearest.position, distance, coincident
            )
        }

        class Axis(val id: BimWallId, val start: BimPoint2, val end: BimPoint2, val distance: Double)
        val near = document.walls().filter { it.levelId == levelId }.mapNotNull { wall ->
            val start = document.node(wall.startNodeId)!!.position
            val end = document.node(wall.endNodeId)!!.position
            val distance = distanceToSegment(cursor, start, end)
            if (distance <= captureRadiusMm) Axis(wall.id, start, end, distance) else null
        }.sortedWith(compareBy<Axis>({ it.distance }, { it.id.value }))
        if (near.isEmpty()) return null

        fun station(axis: Axis, point: BimPoint2) = axis.start.distanceTo(point)
        for (i in near.indices) {
            for (j in i + 1 until near.size) {
                val a = near[i]
                val b = near[j]
                val pair = listOf(a.id, b.id).sortedBy { it.value }
                when (val meet = BimExactGeometry.intersection(a.start, a.end, b.start, b.end)) {
                    BimExactGeometry.Intersection.None -> Unit
                    BimExactGeometry.Intersection.Overlap -> return BimConnectionCandidate.CollinearOverlap(
                        document.id, document.revision, levelId, cursor, a.distance, pair
                    )
                    is BimExactGeometry.Intersection.NotRepresentable -> {
                        if (meet.approximate.distanceTo(cursor) <= captureRadiusMm) {
                            return BimConnectionCandidate.NotRepresentable(
                                document.id, document.revision, levelId, meet.approximate,
                                meet.approximate.distanceTo(cursor), pair
                            )
                        }
                    }
                    is BimExactGeometry.Intersection.Point -> {
                        val point = meet.point
                        if (point.distanceTo(cursor) > captureRadiusMm) continue
                        val hosts = near.filter { BimExactGeometry.isStrictlyInside(it.start, it.end, point) }
                            .sortedBy { it.id.value }
                        if (hosts.size < 2) continue
                        return BimConnectionCandidate.WallAxisIntersection(
                            document.id, document.revision, levelId, point, point.distanceTo(cursor),
                            hosts.map { it.id }, hosts.map { station(it, point) }
                        )
                    }
                }
            }
        }

        val axis = near.first()
        val point = BimExactGeometry.pointOnAxis(axis.start, axis.end, cursor)
        return if (point != null && point.distanceTo(cursor) <= captureRadiusMm) {
            BimConnectionCandidate.WallAxisPoint(
                document.id, document.revision, levelId, point, point.distanceTo(cursor),
                axis.id, station(axis, point)
            )
        } else BimConnectionCandidate.NotRepresentable(
            document.id, document.revision, levelId, cursor, axis.distance, listOf(axis.id)
        )
    }

    /**
     * Compone un único comando: divisiones, uniones pedidas y muro nuevo. No crea
     * nada si el candidato es de otra revisión o no se puede confirmar.
     */
    fun create(
        document: BimDocument,
        levelId: BimLevelId,
        start: BimWallEnd,
        end: BimWallEnd,
        thicknessMm: Double = 150.0,
        heightMm: Double = 2500.0
    ): BimWallCreationCommand {
        if (document.level(levelId) == null) throw BimModelException("El nivel activo no existe.")
        val commands = ArrayList<BimCommand>()
        val first = resolve(document, levelId, start, commands)
        val second = resolve(document, levelId, end, commands)
        if (first == second) throw BimModelException("El inicio y el final no pueden ser el mismo nodo.")
        val wallId = BimWallId.generate()
        commands += BimCommand.PutWall(
            BimWall(wallId, first, second, levelId, 0.0, thicknessMm, heightMm)
        )
        return BimWallCreationCommand(wallId, BimCommand.Batch(commands))
    }

    private fun resolve(
        document: BimDocument,
        levelId: BimLevelId,
        end: BimWallEnd,
        commands: MutableList<BimCommand>
    ): BimNodeId {
        if (end is BimWallEnd.Free) {
            val node = BimNode(BimNodeId.generate(), levelId, end.point)
            commands += BimCommand.PutNode(node)
            return node.id
        }
        val connected = end as BimWallEnd.Connected
        val candidate = connected.candidate
        if (candidate.documentId != document.id || candidate.revision != document.revision ||
            candidate.levelId != levelId
        ) throw BimModelException(
            "CONNECTION_CANDIDATE_STALE: el documento cambió; vuelve a elegir la conexión."
        )
        return when (candidate) {
            is BimConnectionCandidate.ExistingNode -> candidate.nodeId
            is BimConnectionCandidate.WallAxisPoint -> {
                val nodeId = BimNodeId.generate()
                commands += BimCommand.SplitWall(candidate.wallId, candidate.point, nodeId, BimWallId.generate())
                nodeId
            }
            is BimConnectionCandidate.WallAxisIntersection -> {
                val hosts = connected.hostWallIds.orEmpty()
                if (hosts.size != candidate.hostWallIds.size ||
                    hosts.toSet() != candidate.hostWallIds.toSet()
                ) {
                    throw BimModelException(
                        "Selecciona todos los muros que concurren en el cruce; no se admiten uniones parciales."
                    )
                }
                val nodeId = BimNodeId.generate()
                candidate.hostWallIds.sortedBy { it.value }.forEach {
                    commands += BimCommand.SplitWall(it, candidate.point, nodeId, BimWallId.generate())
                }
                nodeId
            }
            is BimConnectionCandidate.AmbiguousCoincidentNodes -> {
                val survivor = connected.survivorId?.takeIf { it in candidate.nodeIds }
                    ?: throw BimModelException("Hay varios nodos en ese punto: elige cuál se conserva.")
                candidate.nodeIds.filter { it != survivor }.forEach {
                    commands += BimCommand.JoinNodes(survivor, it)
                }
                survivor
            }
            is BimConnectionCandidate.CollinearOverlap ->
                throw BimModelException("Hay muros superpuestos: no existe un punto de conexión único.")
            is BimConnectionCandidate.NotRepresentable -> throw BimModelException(
                "CONNECTION_POINT_NOT_REPRESENTABLE: no existe un punto exacto sobre el muro en ese lugar."
            )
        }
    }

    private fun distanceToSegment(point: BimPoint2, start: BimPoint2, end: BimPoint2): Double {
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val squared = dx * dx + dy * dy
        if (squared <= 0.0) return point.distanceTo(start)
        val t = (((point.xMm - start.xMm) * dx + (point.yMm - start.yMm) * dy) / squared).coerceIn(0.0, 1.0)
        return point.distanceTo(BimPoint2(start.xMm + t * dx, start.yMm + t * dy))
    }
}
