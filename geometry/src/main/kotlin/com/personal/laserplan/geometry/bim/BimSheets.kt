package com.personal.laserplan.geometry.bim

import java.util.UUID

/** Qué dibuja una vista colocable en una lámina. */
enum class BimViewKind(val label: String) {
    ARCHITECTURE("Planta"), ROOF("Cubiertas"), FOUNDATION("Cimentación"), STRUCTURE("Estructura")
}

/** Vista guardada: qué se dibuja y cómo. No cambia el modelo. */
data class BimDrawingView(
    val id: String,
    val name: String,
    val kind: BimViewKind,
    /** Planta dibujada; la de cubiertas las muestra todas. */
    val levelId: String,
    val scale: Int = 100,
    val zone: BimPrintZone? = null,
    val rotationDegrees: Double = 0.0,
    val hiddenCategories: Set<BimPrintCategory> = emptySet(),
    val hiddenIds: Set<String> = emptySet(),
    val hatched: Boolean = true,
    val tags: Boolean = true
) {
    init {
        require(scale > 0) { "La escala debe ser positiva." }
    }
}

/** Sitio de una vista en el papel: esquina superior izquierda del dibujo, en mm. */
data class BimPlacement(val viewId: String, val xMm: Double, val yMm: Double)

/** Lámina de papel con las vistas colocadas. */
data class BimSheet(
    val id: String,
    val name: String,
    val paper: BimPaper = BimPaper.A3,
    val landscape: Boolean = true,
    val placements: List<BimPlacement> = emptyList()
) {
    val widthMm: Double get() = if (landscape) paper.heightMm else paper.widthMm
    val heightMm: Double get() = if (landscape) paper.widthMm else paper.heightMm
}

/**
 * Vistas y láminas de un proyecto. Varias láminas comparten una vista mientras sea
 * la misma; al cambiarla se decide si cambia en todas o se duplica.
 */
data class BimSheetSet(
    val views: List<BimDrawingView> = emptyList(),
    val sheets: List<BimSheet> = emptyList()
) {
    fun view(id: String): BimDrawingView? = views.firstOrNull { it.id == id }

    fun sheet(id: String): BimSheet? = sheets.firstOrNull { it.id == id }

    /** Cuántas veces está colocada la vista en todas las láminas. */
    fun usage(viewId: String): Int = sheets.sumOf { sheet -> sheet.placements.count { it.viewId == viewId } }

    /** Añade una lámina vacía con nombre correlativo. */
    fun withNewSheet(id: String = newId()): BimSheetSet {
        val used = sheets.map { it.name }.toSet()
        val name = generateSequence(1) { it + 1 }.map { "Lámina $it" }.first { it !in used }
        val last = sheets.lastOrNull()
        return copy(
            sheets = sheets + BimSheet(id, name, last?.paper ?: BimPaper.A3, last?.landscape ?: true)
        )
    }

    fun withoutSheet(sheetId: String): BimSheetSet = copy(sheets = sheets.filter { it.id != sheetId }).pruned()

    fun changed(sheet: BimSheet): BimSheetSet = copy(sheets = sheets.map { if (it.id == sheet.id) sheet else it })

    /** Coloca [view] en la lámina; si la vista ya existe se comparte. */
    fun placed(sheetId: String, view: BimDrawingView, xMm: Double, yMm: Double): BimSheetSet {
        val sheet = sheet(sheetId) ?: return this
        val known = if (view(view.id) == null) copy(views = views + view) else this
        return known.changed(sheet.copy(placements = sheet.placements + BimPlacement(view.id, xMm, yMm)))
    }

    fun moved(sheetId: String, index: Int, xMm: Double, yMm: Double): BimSheetSet {
        val sheet = sheet(sheetId) ?: return this
        return changed(
            sheet.copy(placements = sheet.placements.mapIndexed { i, item ->
                if (i == index) item.copy(xMm = xMm, yMm = yMm) else item
            })
        )
    }

    fun removed(sheetId: String, index: Int): BimSheetSet {
        val sheet = sheet(sheetId) ?: return this
        return changed(sheet.copy(placements = sheet.placements.filterIndexed { i, _ -> i != index })).pruned()
    }

    /**
     * Aplica [changed] a la vista colocada en [index]. Si la vista está en más sitios y
     * no es [everywhere], se duplica y solo cambia esta colocación.
     */
    fun edited(
        sheetId: String, index: Int, changed: BimDrawingView, everywhere: Boolean,
        newViewId: String = newId()
    ): BimSheetSet {
        val sheet = sheet(sheetId) ?: return this
        val placement = sheet.placements.getOrNull(index) ?: return this
        if (everywhere || usage(placement.viewId) <= 1) {
            return copy(views = views.map { if (it.id == placement.viewId) changed.copy(id = it.id) else it })
        }
        val used = views.map { it.name }.toSet()
        val name = generateSequence(2) { it + 1 }.map { "${changed.name} ($it)" }.first { it !in used }
        val copyView = changed.copy(id = newViewId, name = name)
        return copy(views = views + copyView).changed(
            sheet.copy(placements = sheet.placements.mapIndexed { i, item ->
                if (i == index) item.copy(viewId = newViewId) else item
            })
        )
    }

    /** Sin las vistas que ya no están en ninguna lámina. */
    private fun pruned(): BimSheetSet = copy(views = views.filter { usage(it.id) > 0 })

    companion object {
        fun newId(): String = UUID.randomUUID().toString()
    }
}
