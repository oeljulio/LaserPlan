package com.personal.laserplan.geometry.bim

/** Edición de plantas: nombre, cota y borrado con todo su contenido. */
object BimLevelCommands {
    /** Cambia nombre y cota; la cota no puede alcanzar ni saltar a las plantas vecinas. */
    fun update(document: BimDocument, id: BimLevelId, name: String, elevationMm: Double): BimCommand {
        val level = document.level(id) ?: throw BimModelException("La planta no existe.")
        if (name.isBlank()) throw BimModelException("La planta necesita un nombre.")
        if (!elevationMm.isFinite()) throw BimModelException("La cota no es válida.")
        if (elevationMm != level.elevationMm) {
            val others = document.levels().filter { it.id != id }
            val below = others.filter { it.elevationMm < level.elevationMm }.maxOfOrNull { it.elevationMm }
            val above = others.filter { it.elevationMm > level.elevationMm }.minOfOrNull { it.elevationMm }
            if ((below != null && elevationMm < below + MIN_STOREY_MM) ||
                (above != null && elevationMm > above - MIN_STOREY_MM)
            ) throw BimModelException("La cota debe quedar a 100 mm o más de las plantas vecinas.")
        }
        return BimCommand.PutLevel(level.copy(name = name.trim(), elevationMm = elevationMm))
    }

    /** Elementos que desaparecen al borrar la planta, sin contar nodos ni anotaciones. */
    fun contentCount(document: BimDocument, id: BimLevelId): Int {
        val walls = document.walls().filter { it.levelId == id }.map { it.id }.toSet()
        return walls.size + document.openings().count { it.hostWallId in walls } +
            document.spaces().count { it.levelId == id } + document.slabs().count { it.levelId == id } +
            document.elements().count { it.levelId == id }
    }

    /** Borra la planta y todo lo que contiene en un solo paso reversible. */
    fun delete(document: BimDocument, id: BimLevelId): BimCommand {
        document.level(id) ?: throw BimModelException("La planta no existe.")
        if (document.levels().size < 2) throw BimModelException("No se puede borrar la única planta.")
        val walls = document.walls().filter { it.levelId == id }
        val wallIds = walls.map { it.id }.toSet()
        val openings = document.openings().filter { it.hostWallId in wallIds }
        val ids = (walls.map { it.id.value } + openings.map { it.id.value }).toSet()
        val commands = ArrayList<BimCommand>()
        document.parameterProvenance().filter { it.elementId in ids }.forEach {
            commands += BimCommand.RemoveParameterProvenance(it.elementId, it.parameterId)
        }
        openings.forEach { commands += BimCommand.RemoveOpening(it.id) }
        document.spaces().filter { it.levelId == id }.forEach { commands += BimCommand.RemoveSpace(it.id) }
        document.slabs().filter { it.levelId == id }.forEach { commands += BimCommand.RemoveSlab(it.id) }
        document.elements().filter { it.levelId == id }.forEach { commands += BimCommand.RemoveElement(it.id) }
        document.documentation().filter { it.levelId == id }
            .forEach { commands += BimCommand.RemoveDocumentation(it.id) }
        document.draftingItems().filter { it.levelId == id }
            .forEach { commands += BimCommand.RemoveDrafting(it.id) }
        walls.forEach { commands += BimCommand.RemoveWall(it.id) }
        document.nodes().filter { it.levelId == id }.forEach { commands += BimCommand.RemoveNode(it.id) }
        commands += BimCommand.RemoveLevel(id)
        return BimCommand.Batch(commands)
    }

    private const val MIN_STOREY_MM = 100.0
}
