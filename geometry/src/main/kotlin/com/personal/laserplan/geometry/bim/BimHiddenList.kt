package com.personal.laserplan.geometry.bim

/**
 * Una fila de lo ocultado a mano: un grupo de elementos iguales o un elemento suelto.
 * Al recuperarla se quitan [types] y [elements] de lo oculto.
 */
data class BimHiddenEntry(
    val label: String,
    val types: Set<String> = emptySet(),
    val elements: Set<String> = emptySet()
)

/** Pone nombre a lo ocultado uno a uno o por tipo, para poder recuperarlo por separado. */
object BimHiddenList {
    fun of(document: BimDocument, visibility: BimVisibility): List<BimHiddenEntry> {
        val ids = document.walls().map { it.id.value } + document.openings().map { it.id.value } +
            document.slabs().map { it.id.value } + document.elements().map { it.id.value } +
            document.levels().flatMap { level ->
                BimFoundationGeometry.solids(document, level).mapIndexed { index, part ->
                    BimFoundationIds.of(level.id, part.part, part.columnId?.value ?: index.toString())
                }
            }
        val keys = ids.associateWith { BimVisibility.typeKey(document, it) }
        val byType = visibility.types.mapNotNull { type ->
            val alike = keys.filterValues { it == type }.keys
            val first = alike.firstOrNull() ?: return@mapNotNull null
            BimHiddenEntry(name(document, first) + " · todos (" + alike.size + ")", types = setOf(type))
        }
        // Los tramos de un muro se ocultan juntos: salen en una sola fila.
        val single = visibility.elements.filter { it in keys }
            .groupBy { id -> document.walls().firstOrNull { it.id.value == id }?.runId ?: id }
            .values.map { group ->
                val level = levelOf(document, group.first())?.let { document.level(it)?.name }
                BimHiddenEntry(
                    name(document, group.first()) + (level?.let { " · $it" } ?: ""), elements = group.toSet()
                )
            }
        return (byType + single).sortedBy { it.label }
    }

    private fun levelOf(document: BimDocument, id: String): BimLevelId? =
        BimFoundationIds.parse(id)?.first
            ?: document.walls().firstOrNull { it.id.value == id }?.levelId
            ?: document.openings().firstOrNull { it.id.value == id }?.let { document.wall(it.hostWallId)?.levelId }
            ?: document.slabs().firstOrNull { it.id.value == id }?.levelId
            ?: document.elements().firstOrNull { it.id.value == id }?.levelId

    private fun mm(value: Double) = Math.round(value).toString()

    private fun name(document: BimDocument, id: String): String {
        BimFoundationIds.parse(id)?.let { return it.second.label }
        document.walls().firstOrNull { it.id.value == id }?.let { wall ->
            return wall.typeId?.let { document.wallType(it)?.name }?.let { "Muro «$it»" }
                ?: ("Muro de " + mm(wall.thicknessMm) + " mm")
        }
        document.openings().firstOrNull { it.id.value == id }?.let { opening ->
            val kind = when (opening.type) {
                BimOpeningType.DOOR -> "Puerta"
                BimOpeningType.WINDOW -> "Ventana"
                BimOpeningType.PASSAGE -> "Paso"
            }
            return opening.styleId?.let { document.openingStyle(it)?.name }?.let { "$kind «$it»" }
                ?: (kind + " de " + mm(opening.widthMm) + " × " + mm(opening.heightMm))
        }
        document.slabs().firstOrNull { it.id.value == id }?.let { slab ->
            return slab.typeId?.let { document.slabType(it)?.name }?.let { "Forjado «$it»" }
                ?: ("Forjado de " + mm(slab.thicknessMm) + " mm")
        }
        return document.elements().firstOrNull { it.id.value == id }?.name ?: "Elemento"
    }
}
