package com.personal.laserplan.geometry.bim

/** Comandos sobre tipos de muro. No mantienen estado ni modifican el documento. */
object BimWallTypeCommands {
    /** Nombre libre a partir de [base]: el mismo, o con un número detrás. */
    fun freeName(document: BimDocument, base: String): String {
        val used = document.wallTypes().map { it.name.trim().lowercase() }.toSet()
        if (base.trim().lowercase() !in used) return base.trim()
        var number = 2
        while ("${base.trim()} $number".lowercase() in used) number++
        return "${base.trim()} $number"
    }

    /**
     * Cambia un tipo y, en el mismo paso, el grosor de todos sus muros. La
     * procedencia del grosor anterior de esos muros deja de ser válida y se retira.
     */
    fun update(document: BimDocument, type: BimWallType): BimCommand {
        if (document.wallType(type.id) == null) throw BimModelException("El tipo de muro ya no existe.")
        val changed = document.walls().filter { it.typeId == type.id && it.thicknessMm != type.thicknessMm }
        return BimCommand.Batch(
            listOf(BimCommand.PutWallType(type)) + retype(document, changed, type.id, type.thicknessMm)
        )
    }

    /**
     * Asigna [typeId] al muro entero de [wallId]. Con nulo pasa a genérico y
     * conserva su grosor. [newType] es un tipo que se crea en el mismo paso.
     */
    fun assign(
        document: BimDocument,
        wallId: BimWallId,
        typeId: BimWallTypeId?,
        newType: BimWallType? = null
    ): BimCommand {
        val walls = BimWallRuns.of(document, wallId).wallIds.map { document.wall(it)!! }
        val type = typeId?.let {
            newType?.takeIf { created -> created.id == it } ?: document.wallType(it)
                ?: throw BimModelException("El tipo de muro ya no existe.")
        }
        return BimCommand.Batch(
            listOfNotNull(newType?.let { BimCommand.PutWallType(it) }) +
                retype(document, walls, typeId, type?.thicknessMm)
        )
    }

    private fun retype(
        document: BimDocument,
        walls: List<BimWall>,
        typeId: BimWallTypeId?,
        thicknessMm: Double?
    ): List<BimCommand> = walls.flatMap { wall ->
        val thickness = thicknessMm ?: wall.thicknessMm
        val stale = if (thickness == wall.thicknessMm) emptyList() else document.parameterProvenance()
            .filter { it.elementId == wall.id.value && it.parameterId == BimNumericParameterIds.WALL_THICKNESS }
            .map { BimCommand.RemoveParameterProvenance(it.elementId, it.parameterId) }
        stale + BimCommand.PutWall(wall.copy(typeId = typeId, thicknessMm = thickness))
    }
}
