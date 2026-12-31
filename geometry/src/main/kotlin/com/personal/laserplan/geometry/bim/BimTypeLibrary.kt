package com.personal.laserplan.geometry.bim

/** Clase de tipo que puede guardarse en la biblioteca. */
enum class BimLibraryKind(val label: String) {
    WALL("Muros"), SLAB("Forjados y cubiertas"), OPENING("Puertas y ventanas"), SECTION("Pilares y vigas"), PART("Escaleras, cerrajería y acabados")
}

/** Referencia a un tipo de un documento: su clase, su ID y su nombre visible. */
data class BimLibraryItem(val kind: BimLibraryKind, val id: String, val name: String)

/** Qué hacer cuando el destino ya tiene algo con la misma identidad o nombre pero distinto. */
enum class BimLibraryResolution { KEEP_EXISTING, REPLACE, KEEP_BOTH }

/**
 * Resultado de preparar la copia de un tipo.
 *
 * [command] es nulo cuando no hay nada que cambiar. [conflicts] describe, para
 * el usuario, lo que choca; si no está vacío y no se indicó resolución, no hay
 * comando y hay que preguntar.
 */
data class BimLibraryTransfer(
    val command: BimCommand?,
    val conflicts: List<String>,
    /** ID con el que el tipo queda en el destino. */
    val targetId: String
)

/**
 * Copia tipos de muro, forjado, puerta, ventana, pilar, viga, escalera, cerrajería, falso techo y alicatado entre un proyecto y la
 * biblioteca. La biblioteca es un [BimDocument] que solo contiene materiales y
 * tipos, así que comparte formato, validación y migraciones con los proyectos.
 *
 * Lo que ya está con los mismos datos, aunque sea con un nombre numerado por una
 * copia anterior («Tabique 2»), se reutiliza y no se duplica.
 *
 * El destino guarda su propia copia: nada queda enlazado. No modifica ningún
 * documento; devuelve comandos para [BimCommandProcessor], que los aplica o los
 * rechaza enteros.
 */
object BimTypeLibrary {
    /** Tipos de [document], ordenados por clase y nombre. */
    fun items(document: BimDocument): List<BimLibraryItem> =
        (document.wallTypes().map { BimLibraryItem(BimLibraryKind.WALL, it.id.value, it.name) } +
            document.slabTypes().map { BimLibraryItem(BimLibraryKind.SLAB, it.id.value, it.name) } +
            document.openingStyles().map { BimLibraryItem(BimLibraryKind.OPENING, it.id.value, it.name) } +
            document.sectionTypes().map { BimLibraryItem(BimLibraryKind.SECTION, it.id.value, it.name) } +
            document.partTypes().map { BimLibraryItem(BimLibraryKind.PART, it.id.value, it.name) })
            .sortedWith(compareBy({ it.kind }, { it.name.lowercase() }, { it.id }))

    /**
     * Prepara la copia de [item] desde [source] a [target].
     *
     * Con [KEEP_EXISTING][BimLibraryResolution.KEEP_EXISTING] se conserva lo que
     * ya hay (un tipo nuevo usa los materiales del destino); con
     * [REPLACE][BimLibraryResolution.REPLACE] se sustituye el contenido sin
     * cambiar el ID del destino, y las piezas que lo usan se actualizan; con
     * [KEEP_BOTH][BimLibraryResolution.KEEP_BOTH] lo que llega recibe otro
     * nombre y otro ID.
     */
    fun transfer(
        source: BimDocument,
        target: BimDocument,
        item: BimLibraryItem,
        resolution: BimLibraryResolution? = null
    ): BimLibraryTransfer = when (item.kind) {
        BimLibraryKind.WALL -> wall(source, target, item, resolution)
        BimLibraryKind.SLAB -> slab(source, target, item, resolution)
        BimLibraryKind.OPENING -> opening(source, target, item, resolution)
        BimLibraryKind.SECTION -> section(source, target, item, resolution)
        BimLibraryKind.PART -> part(source, target, item, resolution)
    }

    /** Quita [item] de la biblioteca junto con los materiales que ya no use ningún tipo. */
    fun remove(library: BimDocument, item: BimLibraryItem): BimCommand {
        val removal = when (item.kind) {
            BimLibraryKind.WALL -> BimCommand.RemoveWallType(BimWallTypeId(item.id))
            BimLibraryKind.SLAB -> BimCommand.RemoveSlabType(BimSlabTypeId(item.id))
            BimLibraryKind.OPENING -> BimCommand.RemoveOpeningStyle(BimOpeningStyleId(item.id))
            BimLibraryKind.SECTION -> BimCommand.RemoveSectionType(BimSectionTypeId(item.id))
            BimLibraryKind.PART -> BimCommand.RemovePartType(BimPartTypeId(item.id))
        }
        val used = library.wallTypes().filter { it.id.value != item.id }.flatMap { it.layers } +
            library.slabTypes().filter { it.id.value != item.id }.flatMap { it.layers }
        val kept = used.map { it.materialId }.toSet() +
            library.sectionTypes().filter { it.id.value != item.id }.map { it.materialId }
        return BimCommand.Batch(
            listOf<BimCommand>(removal) +
                library.materials().filter { it.id !in kept }.map { BimCommand.RemoveMaterial(it.id) }
        )
    }

    /** Cómo entran en el destino los materiales de las capas de un tipo. */
    private class Materials(
        val ids: Map<BimMaterialId, BimMaterialId>,
        val commands: List<BimCommand>,
        val conflicts: List<String>
    ) {
        fun map(layers: List<BimWallLayer>) = layers.map { it.copy(materialId = ids.getValue(it.materialId)) }
    }

    private fun materials(
        source: BimDocument,
        target: BimDocument,
        wanted: List<BimMaterialId>,
        resolution: BimLibraryResolution?
    ): Materials {
        val ids = LinkedHashMap<BimMaterialId, BimMaterialId>()
        val commands = ArrayList<BimCommand>()
        val conflicts = ArrayList<String>()
        val names = target.materials().map { it.name.trim().lowercase() }.toMutableSet()
        for (id in wanted.distinct()) {
            val incoming = source.material(id) ?: BimSlabCatalog.material(id) ?: BimWallCatalog.material(id)
                ?: throw BimModelException("Falta un material del tipo.")
            val own = target.material(id)
            val twin = own?.takeIf { it == incoming } ?: target.materials().firstOrNull {
                variant(it.name, incoming.name) && it.copy(id = id, name = incoming.name) == incoming
            }
            val existing = twin ?: own
                ?: target.materials().firstOrNull { it.name.trim().equals(incoming.name.trim(), true) }
            when {
                existing == null -> {
                    ids[id] = id
                    commands += BimCommand.PutMaterial(incoming)
                    names += incoming.name.trim().lowercase()
                }
                twin != null -> ids[id] = twin.id
                else -> {
                    conflicts += "El material «" + incoming.name + "» es distinto."
                    when (resolution) {
                        BimLibraryResolution.REPLACE -> {
                            ids[id] = existing.id
                            commands += BimCommand.PutMaterial(incoming.copy(id = existing.id))
                        }
                        BimLibraryResolution.KEEP_BOTH -> {
                            val copyId = if (target.material(id) == null) id
                                else BimMaterialId(id.value + "-" + BimWallTypeId.generate().value)
                            val name = free(incoming.name, names)
                            names += name.lowercase()
                            ids[id] = copyId
                            commands += BimCommand.PutMaterial(incoming.copy(id = copyId, name = name))
                        }
                        else -> ids[id] = existing.id
                    }
                }
            }
        }
        return Materials(ids, commands, conflicts)
    }

    /** Si [name] es [base] o [base] seguido del número de una copia. */
    private fun variant(name: String, base: String): Boolean {
        val clean = base.trim()
        val value = name.trim()
        if (value.equals(clean, true)) return true
        return value.startsWith("$clean ", true) && value.substring(clean.length + 1).toIntOrNull() != null
    }

    private fun free(base: String, used: Set<String>): String {
        val clean = base.trim()
        if (clean.lowercase() !in used) return clean
        return generateSequence(2) { it + 1 }.map { "$clean $it" }.first { it.lowercase() !in used }
    }

    private fun wall(
        source: BimDocument, target: BimDocument, item: BimLibraryItem, resolution: BimLibraryResolution?
    ): BimLibraryTransfer {
        val incoming = source.wallType(BimWallTypeId(item.id)) ?: throw BimModelException("El tipo ya no existe.")
        val used = materials(source, target, incoming.layers.map { it.materialId }, resolution)
        val mapped = incoming.copy(layers = used.map(incoming.layers))
        val own = target.wallType(incoming.id)
        val twin = own?.takeIf { it == mapped } ?: target.wallTypes().firstOrNull {
            variant(it.name, mapped.name) && mapped.copy(id = it.id, name = it.name) == it
        }
        val existing = twin ?: own
            ?: target.wallTypes().firstOrNull { it.name.trim().equals(incoming.name.trim(), true) }
        val same = twin != null
        val conflicts = used.conflicts + listOfNotNull(
            "El tipo «${existing?.name}» ya existe y es distinto.".takeIf { existing != null && !same }
        )
        if (conflicts.isNotEmpty() && resolution == null) {
            return BimLibraryTransfer(null, conflicts, existing?.id?.value ?: incoming.id.value)
        }
        var targetId = existing?.id ?: incoming.id
        // Si se conserva el tipo que ya había, tampoco entra ningún material suyo.
        if (existing != null && !same && resolution == BimLibraryResolution.KEEP_EXISTING) {
            return result(emptyList(), conflicts, existing.id.value)
        }
        val commands = ArrayList<BimCommand>(used.commands)
        when {
            existing == null -> commands += BimCommand.PutWallType(mapped)
            same -> Unit
            resolution == BimLibraryResolution.REPLACE ->
                commands += withoutMaterials(BimWallTypeCommands.update(target, mapped.copy(id = existing.id)))
            resolution == BimLibraryResolution.KEEP_BOTH -> {
                targetId = if (target.wallType(incoming.id) == null) incoming.id else BimWallTypeId.generate()
                val name = BimWallTypeCommands.freeName(target, incoming.name)
                commands += BimCommand.PutWallType(mapped.copy(id = targetId, name = name))
            }
        }
        return result(commands, conflicts, targetId.value)
    }

    private fun slab(
        source: BimDocument, target: BimDocument, item: BimLibraryItem, resolution: BimLibraryResolution?
    ): BimLibraryTransfer {
        val incoming = source.slabType(BimSlabTypeId(item.id)) ?: throw BimModelException("El tipo ya no existe.")
        val used = materials(source, target, incoming.layers.map { it.materialId }, resolution)
        val mapped = incoming.copy(layers = used.map(incoming.layers))
        val own = target.slabType(incoming.id)
        val twin = own?.takeIf { it == mapped } ?: target.slabTypes().firstOrNull {
            variant(it.name, mapped.name) && mapped.copy(id = it.id, name = it.name) == it
        }
        val existing = twin ?: own
            ?: target.slabTypes().firstOrNull { it.name.trim().equals(incoming.name.trim(), true) }
        val same = twin != null
        val conflicts = used.conflicts + listOfNotNull(
            "El tipo «${existing?.name}» ya existe y es distinto.".takeIf { existing != null && !same }
        )
        if (conflicts.isNotEmpty() && resolution == null) {
            return BimLibraryTransfer(null, conflicts, existing?.id?.value ?: incoming.id.value)
        }
        var targetId = existing?.id ?: incoming.id
        // Si se conserva el tipo que ya había, tampoco entra ningún material suyo.
        if (existing != null && !same && resolution == BimLibraryResolution.KEEP_EXISTING) {
            return result(emptyList(), conflicts, existing.id.value)
        }
        val commands = ArrayList<BimCommand>(used.commands)
        when {
            existing == null -> commands += BimCommand.PutSlabType(mapped)
            same -> Unit
            resolution == BimLibraryResolution.REPLACE ->
                commands += withoutMaterials(BimSlabCommands.updateType(target, mapped.copy(id = existing.id)))
            resolution == BimLibraryResolution.KEEP_BOTH -> {
                targetId = if (target.slabType(incoming.id) == null) incoming.id else BimSlabTypeId.generate()
                val name = BimSlabCommands.freeTypeName(target, incoming.name)
                commands += BimCommand.PutSlabType(mapped.copy(id = targetId, name = name))
            }
        }
        return result(commands, conflicts, targetId.value)
    }

    private fun opening(
        source: BimDocument, target: BimDocument, item: BimLibraryItem, resolution: BimLibraryResolution?
    ): BimLibraryTransfer {
        val incoming = source.openingStyle(BimOpeningStyleId(item.id))
            ?: throw BimModelException("El tipo ya no existe.")
        // Un tipo de puerta nunca sustituye a uno de ventana, aunque se llamen igual.
        val byId = target.openingStyle(incoming.id)?.takeIf { it.category == incoming.category }
        val twin = byId?.takeIf { it == incoming } ?: target.openingStyles().firstOrNull {
            variant(it.name, incoming.name) && incoming.copy(id = it.id, name = it.name) == it
        }
        val existing = twin ?: byId ?: target.openingStyles().firstOrNull {
            it.category == incoming.category && it.name.equals(incoming.name, true)
        }
        val same = twin != null
        val conflicts = listOfNotNull(
            "El tipo «${existing?.name}» ya existe y es distinto.".takeIf { existing != null && !same }
        )
        if (conflicts.isNotEmpty() && resolution == null) {
            return BimLibraryTransfer(null, conflicts, existing!!.id.value)
        }
        var targetId = existing?.id ?: incoming.id
        val commands = ArrayList<BimCommand>()
        when {
            existing == null || !same && resolution == BimLibraryResolution.KEEP_BOTH -> {
                targetId = if (target.openingStyle(incoming.id) == null) incoming.id
                    else BimOpeningStyleId.generate()
                val name = BimOpeningStyleCommands.freeName(target, incoming.name)
                commands += BimCommand.PutOpeningStyle(incoming.copy(id = targetId, name = name))
            }
            same -> Unit
            resolution == BimLibraryResolution.REPLACE ->
                commands += flat(BimOpeningStyleCommands.update(target, incoming.copy(id = existing.id)))
        }
        return result(commands, conflicts, targetId.value)
    }

    private fun section(
        source: BimDocument, target: BimDocument, item: BimLibraryItem, resolution: BimLibraryResolution?
    ): BimLibraryTransfer {
        val incoming = source.sectionType(BimSectionTypeId(item.id))
            ?: throw BimModelException("El tipo ya no existe.")
        val used = materials(source, target, listOf(incoming.materialId), resolution)
        val mapped = incoming.copy(materialId = used.ids.getValue(incoming.materialId))
        // Un tipo de pilar nunca sustituye a uno de viga, aunque se llamen igual.
        val own = target.sectionType(incoming.id)?.takeIf { it.kind == incoming.kind }
        val twin = own?.takeIf { it == mapped } ?: target.sectionTypes().firstOrNull {
            variant(it.name, mapped.name) && mapped.copy(id = it.id, name = it.name) == it
        }
        val existing = twin ?: own ?: target.sectionTypes().firstOrNull {
            it.kind == incoming.kind && it.name.trim().equals(incoming.name.trim(), true)
        }
        val same = twin != null
        val conflicts = used.conflicts + listOfNotNull(
            "El tipo «${existing?.name}» ya existe y es distinto.".takeIf { existing != null && !same }
        )
        if (conflicts.isNotEmpty() && resolution == null) {
            return BimLibraryTransfer(null, conflicts, existing?.id?.value ?: incoming.id.value)
        }
        var targetId = existing?.id ?: incoming.id
        if (existing != null && !same && resolution == BimLibraryResolution.KEEP_EXISTING) {
            return result(emptyList(), conflicts, existing.id.value)
        }
        val commands = ArrayList<BimCommand>(used.commands)
        when {
            existing == null || !same && resolution == BimLibraryResolution.KEEP_BOTH -> {
                targetId = if (target.sectionType(incoming.id) == null) incoming.id
                    else BimSectionTypeId.generate()
                val name = BimSectionTypeCommands.freeName(target, mapped.kind, mapped.name)
                commands += BimCommand.PutSectionType(mapped.copy(id = targetId, name = name))
            }
            same -> Unit
            resolution == BimLibraryResolution.REPLACE ->
                commands += withoutMaterials(BimSectionTypeCommands.update(target, mapped.copy(id = existing.id)))
        }
        return result(commands, conflicts, targetId.value)
    }

    private fun part(
        source: BimDocument, target: BimDocument, item: BimLibraryItem, resolution: BimLibraryResolution?
    ): BimLibraryTransfer {
        val incoming = source.partType(BimPartTypeId(item.id))
            ?: throw BimModelException("El tipo ya no existe.")
        // Un tipo nunca sustituye al de otra clase, aunque se llamen igual.
        val own = target.partType(incoming.id)?.takeIf { it.kind == incoming.kind }
        val twin = own?.takeIf { it == incoming } ?: target.partTypes().firstOrNull {
            variant(it.name, incoming.name) && BimPartTypeCommands.renamed(incoming, it.id, it.name) == it
        }
        val existing = twin ?: own ?: target.partTypes().firstOrNull {
            it.kind == incoming.kind && it.name.trim().equals(incoming.name.trim(), true)
        }
        val same = twin != null
        val conflicts = listOfNotNull(
            "El tipo «${existing?.name}» ya existe y es distinto.".takeIf { existing != null && !same }
        )
        if (conflicts.isNotEmpty() && resolution == null) {
            return BimLibraryTransfer(null, conflicts, existing?.id?.value ?: incoming.id.value)
        }
        var targetId = existing?.id ?: incoming.id
        val commands = ArrayList<BimCommand>()
        when {
            existing == null || !same && resolution == BimLibraryResolution.KEEP_BOTH -> {
                targetId = if (target.partType(incoming.id) == null) incoming.id else BimPartTypeId.generate()
                val name = BimPartTypeCommands.freeName(target, incoming.kind, incoming.name)
                commands += BimCommand.PutPartType(BimPartTypeCommands.renamed(incoming, targetId, name))
            }
            same -> Unit
            resolution == BimLibraryResolution.REPLACE -> commands += withoutMaterials(
                BimPartTypeCommands.update(target, BimPartTypeCommands.renamed(incoming, existing.id))
            )
        }
        return result(commands, conflicts, targetId.value)
    }

    /** Los lotes no se anidan más de lo necesario y un material se escribe una sola vez. */
    private fun flat(command: BimCommand): List<BimCommand> =
        if (command is BimCommand.Batch) command.commands.flatMap(::flat) else listOf(command)

    /**
     * Actualización de un tipo sin sus materiales de catálogo: los materiales ya
     * los decide [materials] y el catálogo no debe pisar uno modificado.
     */
    private fun withoutMaterials(command: BimCommand) = flat(command).filterNot { it is BimCommand.PutMaterial }

    private fun result(commands: List<BimCommand>, conflicts: List<String>, targetId: String) =
        BimLibraryTransfer(
            commands.takeIf { it.isNotEmpty() }?.let { BimCommand.Batch(it) }, conflicts, targetId
        )
}
