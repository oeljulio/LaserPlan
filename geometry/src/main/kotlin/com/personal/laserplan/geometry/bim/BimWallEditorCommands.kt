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
                heightMm = heightMm,
                onStructure = true
            )
        )
        return BimWallCreationCommand(wallId, BimCommand.Batch(commands))
    }

    /**
     * Construye un comando para editar longitud, espesor y altura del muro entero
     * ([BimWallRuns]). La longitud mueve el extremo indicado por [moveStart] (o
     * el que elija [BimWallStretch]) sin deformar los muros unidos.
     */
    fun updateProperties(
        document: BimDocument,
        wallId: BimWallId,
        lengthMm: Double,
        thicknessMm: Double,
        heightMm: Double,
        moveStart: Boolean? = null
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
            val preferred = moveStart ?: BimWallStretch.movesStartByDefault(document, wallId)
            commands += try {
                BimWallStretch.commands(document, wallId, lengthMm, preferred)
            } catch (error: BimModelException) {
                // Sin elección expresa se prueba también el otro extremo.
                if (moveStart != null) throw error
                BimWallStretch.commands(document, wallId, lengthMm, !preferred)
            }
        }
        walls.forEach {
            // Una altura escrita suelta el muro del nivel.
            val link = it.topLink.takeIf { _ -> heightMm == it.heightMm }
            commands += BimCommand.PutWall(it.copy(thicknessMm = thicknessMm, heightMm = heightMm, topLink = link))
        }
        return BimCommand.Batch(commands)
    }

    /**
     * Borra el muro entero con su procedencia numérica y los nodos que queden
     * sin uso y sus huecos, en un solo paso. Se rechaza si delimita espacios.
     */
    fun delete(document: BimDocument, wallId: BimWallId): BimCommand {
        val run = BimWallRuns.of(document, wallId)
        requireWithoutSpaces(document, run.wallIds.toSet())
        val hosted = document.openings().filter { it.hostWallId in run.wallIds }
        val ids = run.wallIds.map { it.value }.toSet() + hosted.map { it.id.value }
        val commands = ArrayList<BimCommand>()
        document.parameterProvenance().filter { it.elementId in ids }.forEach {
            commands += BimCommand.RemoveParameterProvenance(it.elementId, it.parameterId)
        }
        hosted.forEach { commands += BimCommand.RemoveOpening(it.id) }
        run.wallIds.forEach { commands += BimCommand.RemoveWall(it) }
        val remaining = document.walls().filter { it.id !in run.wallIds }
        runNodes(document, run).filter { node ->
            remaining.none { it.startNodeId == node || it.endNodeId == node } &&
                document.spaces().none { node in it.boundaryNodeIds }
        }.forEach { commands += BimCommand.RemoveNode(it) }
        return BimCommand.Batch(commands)
    }

    /**
     * Desplaza el muro entero [dxMm], [dyMm]. Los muros unidos se estiran o
     * acortan sin girar: cada uno debe ser paralelo al desplazamiento y conservar
     * su sentido; en otro caso se rechaza todo el movimiento.
     */
    fun move(document: BimDocument, wallId: BimWallId, dxMm: Double, dyMm: Double): BimCommand {
        val distance = kotlin.math.hypot(dxMm, dyMm)
        if (!distance.isFinite() || distance < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
            throw BimModelException("La distancia debe ser finita y de al menos 1 mm.")
        }
        val run = BimWallRuns.of(document, wallId)
        val moved = runNodes(document, run)
        val neighbours = document.walls().filter {
            it.id !in run.wallIds && (it.startNodeId in moved || it.endNodeId in moved)
        }
        requireWithoutSpaces(document, (run.wallIds + neighbours.map { it.id }).toSet())
        val shifts = ArrayList<BimCommand>()
        fun target(id: BimNodeId): BimPoint2 {
            val position = document.node(id)!!.position
            return if (id in moved) BimPoint2(position.xMm + dxMm, position.yMm + dyMm) else position
        }
        neighbours.forEach { wall ->
            val start = document.node(wall.startNodeId)!!.position
            val end = document.node(wall.endNodeId)!!.position
            val x = end.xMm - start.xMm
            val y = end.yMm - start.yMm
            val length = kotlin.math.hypot(x, y)
            if (kotlin.math.abs(x * dyMm - y * dxMm) > PARALLEL_SINE * length * distance) {
                throw BimModelException(
                    "No se puede mover así: deformaría un muro unido. Muévelo en la dirección de ese muro."
                )
            }
            val newStart = target(wall.startNodeId)
            val newEnd = target(wall.endNodeId)
            val kept = ((newEnd.xMm - newStart.xMm) * x + (newEnd.yMm - newStart.yMm) * y) / length
            if (kept < BimDomainLimits.MIN_LINEAR_FEATURE_MM) {
                throw BimModelException("No se puede mover tanto: un muro unido desaparecería.")
            }
            // Si se mueve su inicio, sus huecos conservan el sitio en la obra.
            if (wall.startNodeId in moved && wall.endNodeId !in moved) {
                shifts += shifted(document, wall.id, kept - length)
            }
        }
        return BimCommand.Batch(
            moved.map { BimCommand.PutNode(document.node(it)!!.copy(position = target(it))) } + shifts
        )
    }

    private fun runNodes(document: BimDocument, run: BimWallRun): Set<BimNodeId> =
        run.wallIds.flatMap { id -> document.wall(id)!!.let { listOf(it.startNodeId, it.endNodeId) } }.toSet()

    /** Huecos del muro desplazados [deltaMm] respecto a su nodo inicial. */
    private fun shifted(document: BimDocument, wallId: BimWallId, deltaMm: Double): List<BimCommand> =
        document.openings().filter { it.hostWallId == wallId }.map {
            BimCommand.PutOpening(it.copy(offsetFromStartMm = it.offsetFromStartMm + deltaMm))
        }

    private fun requireWithoutSpaces(document: BimDocument, walls: Set<BimWallId>) {
        if (document.spaces().any { space -> space.boundaryWallIds.any { it in walls } }) {
            throw BimModelException("El muro tiene habitaciones asociadas; todavía no puede cambiarse así.")
        }
    }

    private const val PARALLEL_SINE = 1e-9
}
