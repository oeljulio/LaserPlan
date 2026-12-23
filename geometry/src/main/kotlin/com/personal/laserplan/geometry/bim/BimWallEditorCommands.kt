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
     * Construye un comando para editar longitud, espesor y altura.
     * La longitud mueve un extremo libre, conservando cualquier extremo
     * compartido; si ambos están compartidos, se rechaza para preservar topología.
     */
    fun updateProperties(
        document: BimDocument,
        wallId: BimWallId,
        lengthMm: Double,
        thicknessMm: Double,
        heightMm: Double
    ): BimCommand {
        val wall = document.wall(wallId) ?: throw BimModelException("El muro seleccionado ya no existe.")
        if (!lengthMm.isFinite() || lengthMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("La longitud debe ser finita y de al menos 1 mm.")
        }
        if (!thicknessMm.isFinite() || thicknessMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("El espesor debe ser finito y de al menos 1 mm.")
        }
        if (!heightMm.isFinite() || heightMm < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("La altura debe ser finita y de al menos 1 mm.")
        }
        val start = document.node(wall.startNodeId)
            ?: throw BimModelException("Falta el nodo inicial del muro.")
        val end = document.node(wall.endNodeId)
            ?: throw BimModelException("Falta el nodo final del muro.")
        val currentLength = start.position.distanceTo(end.position)
        val commands = ArrayList<BimCommand>()
        if (lengthMm != currentLength) {
            fun isShared(nodeId: BimNodeId): Boolean =
                document.walls().any {
                    it.id != wallId && (it.startNodeId == nodeId || it.endNodeId == nodeId)
                } || document.spaces().any { nodeId in it.boundaryNodeIds }

            val startIsShared = isShared(start.id)
            val endIsShared = isShared(end.id)
            val ux = (end.position.xMm - start.position.xMm) / currentLength
            val uy = (end.position.yMm - start.position.yMm) / currentLength
            when {
                !endIsShared -> commands += BimCommand.PutNode(
                    end.copy(
                        position = BimPoint2(
                            start.position.xMm + ux * lengthMm,
                            start.position.yMm + uy * lengthMm
                        )
                    )
                )
                !startIsShared -> commands += BimCommand.PutNode(
                    start.copy(
                        position = BimPoint2(
                            end.position.xMm - ux * lengthMm,
                            end.position.yMm - uy * lengthMm
                        )
                    )
                )
                else -> throw BimModelException(
                    "No se puede cambiar la longitud: ambos extremos están compartidos. " +
                        "La topología requiere una operación BIM específica."
                )
            }
        }
        commands += BimCommand.PutWall(
            wall.copy(thicknessMm = thicknessMm, heightMm = heightMm)
        )
        return BimCommand.Batch(commands)
    }
}
