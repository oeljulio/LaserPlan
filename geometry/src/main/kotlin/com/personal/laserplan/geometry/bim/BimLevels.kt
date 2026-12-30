package com.personal.laserplan.geometry.bim

/** Cambia de dónde arrancan los muros de [ids]; nulo si ya estaban así. */
fun BimDocument.wallBaseCommand(ids: Collection<BimWallId>, onStructure: Boolean): BimCommand? {
    val changed = ids.mapNotNull { wall(it) }.filter { it.onStructure != onStructure }
        .map { BimCommand.PutWall(it.copy(onStructure = onStructure)) }
    return if (changed.isEmpty()) null else BimCommand.Batch(changed)
}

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
        val moved = BimCommand.PutLevel(level.copy(name = name.trim(), elevationMm = elevationMm))
        val follow = if (elevationMm == level.elevationMm) emptyList() else follow(document, id, elevationMm)
        return if (follow.isEmpty()) moved else BimCommand.Batch(listOf(moved) + follow)
    }

    /** Muros y pilares unidos a [id], o con base en él, con la altura que les corresponde. */
    private fun follow(document: BimDocument, id: BimLevelId, elevationMm: Double): List<BimCommand> {
        fun elevation(level: BimLevelId) = if (level == id) elevationMm else document.level(level)!!.elevationMm
        fun height(top: BimTopLink, base: Double): Double {
            val value = elevation(top.levelId) + top.offsetMm - base
            if (value < MIN_STOREY_MM) {
                throw BimModelException("Un muro o pilar unido a ese nivel se quedaría sin altura.")
            }
            return value
        }
        val walls = document.walls().mapNotNull { wall ->
            val top = wall.topLink?.takeIf { it.levelId == id || wall.levelId == id } ?: return@mapNotNull null
            BimCommand.PutWall(wall.copy(heightMm = height(top, elevation(wall.levelId) + wall.baseOffsetMm)))
        }
        val columns = document.elements().filterIsInstance<BimColumn>().mapNotNull { column ->
            val top = column.topLink?.takeIf { it.levelId == id || column.levelId == id }
                ?: return@mapNotNull null
            BimCommand.PutElement(column.copy(heightMm = height(top, elevation(column.levelId))))
        }
        val stairs = document.elements().filterIsInstance<BimStair>().mapNotNull { stair ->
            val top = stair.topLink?.takeIf { it.levelId == id || stair.levelId == id } ?: return@mapNotNull null
            BimCommand.PutElement(stair.copy(riseMm = height(top, elevation(stair.levelId))).adapted())
        }
        return walls + columns + stairs
    }

    /** La escalera que llega a [link]; nulo conserva el desnivel actual. */
    fun linked(document: BimDocument, stair: BimStair, link: BimTopLink?): BimStair {
        if (link == null) return stair.copy(topLink = null)
        val base = document.level(stair.levelId)!!.elevationMm
        return stair.copy(topLink = link, riseMm = linkedHeight(document, link, base)).adapted()
    }

    /** El muro unido a [link], con la altura que resulta; nulo lo suelta del nivel. */
    fun linked(document: BimDocument, wall: BimWall, link: BimTopLink?): BimWall {
        if (link == null) return wall.copy(topLink = null)
        val base = document.level(wall.levelId)!!.elevationMm + wall.baseOffsetMm
        return wall.copy(topLink = link, fixedHeight = false, heightMm = linkedHeight(document, link, base))
    }

    /** El pilar unido a [link], con la altura que resulta; nulo lo suelta del nivel. */
    fun linked(document: BimDocument, column: BimColumn, link: BimTopLink?): BimColumn {
        if (link == null) return column.copy(topLink = null)
        val base = document.level(column.levelId)!!.elevationMm
        return column.copy(topLink = link, fixedHeight = false, heightMm = linkedHeight(document, link, base))
    }

    private fun linkedHeight(document: BimDocument, link: BimTopLink, baseMm: Double): Double {
        val top = document.level(link.levelId) ?: throw BimModelException("El nivel de remate no existe.")
        val height = top.elevationMm + link.offsetMm - baseMm
        if (height < MIN_STOREY_MM) throw BimModelException("El remate debe quedar 100 mm o más sobre la base.")
        return height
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
        val other = document.levels().first { it.id != id }.id
        document.draftingItems().filter { it.levelId == id }.forEach {
            // Los ejes son de todo el edificio: pasan a otra planta.
            commands += if (it is BimGridLine) BimCommand.PutDrafting(it.copy(levelId = other))
            else BimCommand.RemoveDrafting(it.id)
        }
        walls.forEach { commands += BimCommand.RemoveWall(it.id) }
        document.nodes().filter { it.levelId == id }.forEach { commands += BimCommand.RemoveNode(it.id) }
        // Lo que de otras plantas llegaba hasta aquí conserva su altura.
        document.walls().filter { it.levelId != id && it.topLink?.levelId == id }
            .forEach { commands += BimCommand.PutWall(it.copy(topLink = null, fixedHeight = true)) }
        document.elements().filterIsInstance<BimColumn>().filter { it.levelId != id && it.topLink?.levelId == id }
            .forEach { commands += BimCommand.PutElement(it.copy(topLink = null, fixedHeight = true)) }
        document.elements().filterIsInstance<BimStair>().filter { it.levelId != id && it.topLink?.levelId == id }
            .forEach { commands += BimCommand.PutElement(it.copy(topLink = null)) }
        commands += BimCommand.RemoveLevel(id)
        return BimCommand.Batch(commands)
    }

    private const val MIN_STOREY_MM = 100.0
}
