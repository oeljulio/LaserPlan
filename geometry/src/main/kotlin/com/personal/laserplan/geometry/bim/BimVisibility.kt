package com.personal.laserplan.geometry.bim

/** Categorías que se pueden ocultar en las vistas. */
enum class BimVisibilityCategory(val label: String) {
    WALLS("Muros"), OPENINGS("Puertas y ventanas"), COLUMNS("Pilares"), BEAMS("Vigas"),
    SLABS("Forjados"), ROOFS("Cubiertas"), STAIRS("Escaleras"), FOUNDATIONS("Cimientos"), TERRAIN("Terreno"),
    DRAINAGE("Instalaciones · Pluviales"),
    METALWORK("Cerrajería"), FINISHES("Acabados"),
    FURNITURE("Muebles y sanitarios")
}

/**
 * Lo que no se quiere ver. Solo afecta a las vistas: no forma parte del modelo, no se guarda
 * y no cambia medidas, recintos ni cuadros.
 */
data class BimVisibility(
    val categories: Set<BimVisibilityCategory> = emptySet(),
    /** Claves de [typeKey]: todos los elementos iguales, en todas las plantas. */
    val types: Set<String> = emptySet(),
    val elements: Set<String> = emptySet(),
    /** Plantas enteras ocultas, por su identificador. */
    val levels: Set<String> = emptySet(),
    /** Ejes dibujados en la vista 3D; no oculta nada. */
    val axes3d: Boolean = false,
    /** Contornos de nivel dibujados en la vista 3D. */
    val levelLines3d: Boolean = false
) {
    val isEmpty: Boolean
        get() = categories.isEmpty() && types.isEmpty() && elements.isEmpty() && levels.isEmpty()

    /**
     * Identificadores de [document] que no se deben mostrar. Los huecos siguen a su muro:
     * si el muro se oculta, sus puertas y ventanas también.
     */
    fun hiddenIds(document: BimDocument): Set<String> {
        if (isEmpty) return emptySet()
        val hidden = HashSet(elements)
        fun consider(id: String, category: BimVisibilityCategory, level: BimLevelId? = null) {
            if (category in categories || level?.value in levels ||
                typeKey(document, id)?.let { it in types } == true
            ) hidden += id
        }
        if (BimVisibilityCategory.TERRAIN in categories && (document.site.terrain.isNotEmpty() || document.site.parcel.isNotEmpty())) hidden += TERRAIN_ID
        document.walls().forEach { consider(it.id.value, BimVisibilityCategory.WALLS, it.levelId) }
        document.openings().forEach {
            consider(it.id.value, BimVisibilityCategory.OPENINGS)
            if (it.hostWallId.value in hidden) hidden += it.id.value
        }
        document.slabs().forEach { consider(it.id.value, BimVisibilityCategory.SLABS, it.levelId) }
        document.elements().forEach { element ->
            val category = when (element) {
                is BimColumn -> BimVisibilityCategory.COLUMNS
                is BimBeam -> BimVisibilityCategory.BEAMS
                is BimRoof -> BimVisibilityCategory.ROOFS
                is BimStair -> BimVisibilityCategory.STAIRS
                // El hueco de forjado se dibuja sobre el forjado.
                is BimSlabHole -> BimVisibilityCategory.SLABS
                is BimDrainage -> BimVisibilityCategory.DRAINAGE
                is BimRailing, is BimGate -> BimVisibilityCategory.METALWORK
                is BimCeiling, is BimTiling -> BimVisibilityCategory.FINISHES
                is BimObject -> BimVisibilityCategory.FURNITURE
            }
            consider(element.id.value, category, element.levelId)
        }
        document.levels().forEach { level ->
            BimFoundationGeometry.solids(document, level).forEachIndexed { index, part ->
                consider(
                    BimFoundationIds.of(level.id, part.part, part.columnId?.value ?: index.toString()),
                    BimVisibilityCategory.FOUNDATIONS, level.id
                )
            }
        }
        return hidden
    }

    companion object {
        /** El terreno no es un elemento; este nombre lo oculta. */
        const val TERRAIN_ID = "#terreno"

        /**
         * Qué elementos son «iguales» a [id]: mismo tipo en muros, forjados y cubiertas; mismo
         * tipo de carpintería o medidas en huecos; misma sección en pilares y vigas. Nulo si no existe.
         */
        fun typeKey(document: BimDocument, id: String): String? {
            BimFoundationIds.parse(id)?.let { return "foundation|" + it.second }
            document.walls().firstOrNull { it.id.value == id }?.let {
                return "wall|" + (it.typeId?.value ?: it.thicknessMm.toString())
            }
            document.openings().firstOrNull { it.id.value == id }?.let {
                return "opening|" + it.type + "|" + (it.styleId?.value ?: "${it.widthMm}x${it.heightMm}")
            }
            document.slabs().firstOrNull { it.id.value == id }?.let {
                return "slab|" + (it.typeId?.value ?: it.thicknessMm.toString())
            }
            return when (val element = document.elements().firstOrNull { it.id.value == id }) {
                null -> null
                is BimColumn -> "column|${element.circular}|${element.widthMm}x${element.depthMm}"
                is BimBeam -> "beam|${element.widthMm}x${element.depthMm}"
                is BimRoof -> "roof|${element.form}|${element.typeId?.value ?: element.thicknessMm.toString()}"
                is BimStair -> "stair"
                is BimSlabHole -> "hole"
                is BimDrainage -> "drainage|${element.part}|${element.diameterMm}"
                is BimRailing -> "railing|${element.kind}|${element.heightMm}"
                is BimCeiling -> "ceiling|${element.finish}|${element.heightMm}"
                is BimTiling -> "tiling|${element.heightMm}"
                is BimGate -> "gate|${element.leaves}|${element.infill}"
                is BimObject -> "object|${element.definition.id}|${element.widthMm}x${element.depthMm}"
            }
        }
    }
}
