package com.personal.laserplan.geometry.bim

/**
 * Comando de creación de muro y su identidad, construido sin mutar el documento.
 * Los nodos existentes solo se reutilizan cuando la interacción los seleccionó
 * explícitamente; la igualdad o proximidad de coordenadas no crea conectividad.
 */
data class BimWallCreationCommand(
    val wallId: BimWallId,
    val command: BimCommand
)

/**
 * Fábrica de operaciones de edición 2D que delega toda validación y publicación
 * al procesador BIM. No mantiene geometría ni topología paralelas.
 */
object BimWallEditorCommands {
    /**
     * Construye un comando atómico para crear un muro vertical en un nivel.
     * Los IDs de nodo opcionales deben proceder de una selección explícita.
     */
    fun create(
        document: BimDocument,
        levelId: BimLevelId,
        start: BimPoint2,
        end: BimPoint2,
        startNodeId: BimNodeId? = null,
        endNodeId: BimNodeId? = null,
        thicknessMm: Double = 150.0,
        heightMm: Double = 2500.0
    ): BimWallCreationCommand {
        if (document.level(levelId) == null) throw BimModelException("El nivel activo no existe.")
        fun resolveNode(id: BimNodeId?, point: BimPoint2, label: String): BimNode {
            if (id == null) return BimNode(BimNodeId.generate(), levelId, point)
            val node = document.node(id) ?: throw BimModelException("El nodo $label ya no existe.")
            if (node.levelId != levelId) throw BimModelException("El nodo $label pertenece a otro nivel.")
            return node
        }
        val first = resolveNode(startNodeId, start, "inicial")
        val second = resolveNode(endNodeId, end, "final")
        if (first.id == second.id) throw BimModelException("El inicio y el final no pueden ser el mismo nodo.")
        if (first.position.distanceTo(second.position) < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("El eje del muro BIM debe medir al menos 1 mm.")
        }
        val wallId = BimWallId.generate()
        val commands = ArrayList<BimCommand>()
        if (startNodeId == null) commands += BimCommand.PutNode(first)
        if (endNodeId == null) commands += BimCommand.PutNode(second)
        commands += BimCommand.PutWall(
            BimWall(
                id = wallId,
                startNodeId = first.id,
                endNodeId = second.id,
                levelId = levelId,
                baseOffsetMm = 0.0,
                thicknessMm = thicknessMm,
                heightMm = heightMm
            )
        )
        return BimWallCreationCommand(wallId, BimCommand.Batch(commands))
    }

    /**
     * Construye un comando para editar longitud, espesor y altura del muro entero
     * ([BimWallRuns]). La longitud mueve un extremo libre del muro entero sin
     * pasar de su último encuentro; si ambos están compartidos, se rechaza.
     */
    fun updateProperties(
        document: BimDocument,
        wallId: BimWallId,
        lengthMm: Double,
        thicknessMm: Double,
        heightMm: Double
    ): BimCommand {
        val run = BimWallRuns.of(document, wallId)
        if (!lengthMm.isFinite() || lengthMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("La longitud debe ser finita y de al menos 1 mm.")
        }
        if (!thicknessMm.isFinite() || thicknessMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("El espesor debe ser finito y de al menos 1 mm.")
        }
        if (!heightMm.isFinite() || heightMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("La altura debe ser finita y de al menos 1 mm.")
        }
        val walls = run.wallIds.map { document.wall(it)!! }
        val commands = ArrayList<BimCommand>()
        if (lengthMm != run.lengthMm) {
            fun isShared(nodeId: BimNodeId): Boolean =
                document.walls().any {
                    it.id !in run.wallIds && (it.startNodeId == nodeId || it.endNodeId == nodeId)
                } || document.spaces().any { nodeId in it.boundaryNodeIds }

            /** Mueve el nodo terminal [nodeId] a lo largo de su tramo. */
            fun move(wall: BimWall, nodeId: BimNodeId) {
                val node = document.node(nodeId) ?: throw BimModelException("Falta un nodo del muro.")
                val anchor = document.node(if (wall.startNodeId == nodeId) wall.endNodeId else wall.startNodeId)
                    ?: throw BimModelException("Falta un nodo del muro.")
                val segment = anchor.position.distanceTo(node.position)
                val length = if (walls.size == 1) lengthMm else segment + (lengthMm - run.lengthMm)
                if (length < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                    throw BimModelException("La longitud no puede pasar del último encuentro del muro.")
                }
                val ux = (node.position.xMm - anchor.position.xMm) / segment
                val uy = (node.position.yMm - anchor.position.yMm) / segment
                commands += BimCommand.PutNode(
                    node.copy(
                        position = BimPoint2(
                            anchor.position.xMm + ux * length, anchor.position.yMm + uy * length
                        )
                    )
                )
            }
            when {
                !isShared(run.endNodeId) -> move(walls.last(), run.endNodeId)
                !isShared(run.startNodeId) -> move(walls.first(), run.startNodeId)
                else -> throw BimModelException(
                    "No se puede cambiar la longitud: ambos extremos están compartidos. " +
                        "La topología requiere una operación BIM específica."
                )
            }
        }
        walls.forEach {
            commands += BimCommand.PutWall(it.copy(thicknessMm = thicknessMm, heightMm = heightMm))
        }
        return BimCommand.Batch(commands)
    }
}
