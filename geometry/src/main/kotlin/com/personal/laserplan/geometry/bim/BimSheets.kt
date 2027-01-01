package com.personal.laserplan.geometry.bim

import java.util.UUID

/** Qué dibuja una vista colocable en una lámina. */
enum class BimViewKind(val label: String) {
    ARCHITECTURE("Planta"), ROOF("Cubiertas"), FOUNDATION("Cimentación"), STRUCTURE("Estructura"),
    CARPENTRY("Carpintería"), COLUMNS("Cuadro de pilares"), SECTION("Sección"), ELEVATION("Alzado"), SITE("Emplazamiento"), SPATIAL("Vista 3D");

    /** Un cuadro no tiene escala, norte ni nada que abrir. */
    val isTable: Boolean get() = this == CARPENTRY || this == COLUMNS

    /** Secciones y alzados: se ven de frente y no tienen planta propia. */
    val isVertical: Boolean get() = this == SECTION || this == ELEVATION
}

/** Nivel de detalle: [LOW] es el plano con símbolos; [MEDIUM] y [HIGH], el modelo proyectado. */
enum class BimViewDetail(val label: String) {
    LOW("Bajo"), MEDIUM("Medio"), HIGH("Alto")
}

/** Cómo se dibujan los muros cortados en detalle bajo. */
enum class BimWallDrawing(val label: String) {
    SOLID("Macizo"), LAYERS("Capas"), HATCHED("Trama")
}

/** Vista guardada: qué se dibuja y cómo. No cambia el edificio. */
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
    val detail: BimViewDetail = BimViewDetail.LOW,
    val tags: Boolean = true,
    /** Cotas y textos propios de esta vista. */
    val draftingIds: Set<String> = emptySet(),
    /** Muestra además las cotas y textos de la planta, los que no son de ninguna vista. */
    val levelNotes: Boolean = zone == null && kind == BimViewKind.ARCHITECTURE,
    /** Grupos de elementos iguales ocultos; ver [BimVisibility.typeKey]. */
    val hiddenTypes: Set<String> = emptySet(),
    val hiddenModel: Set<BimVisibilityCategory> = emptySet(),
    /** Línea de corte; solo en las secciones. En los alzados manda [rotationDegrees]. */
    val section: BimSectionLine? = null,
    /** Cámara y recorte; solo en las vistas 3D, que no se colocan en láminas. */
    val spatial: BimSpatialSetup? = null,
    /** Altura de corte propia de esta vista; nula es la general del proyecto. */
    val cutHeightMm: Double? = null,
    /** Plantas enteras ocultas en esta vista. */
    val hiddenLevels: Set<String> = emptySet(),
    /** Ejes y niveles dibujados; solo en las vistas 3D. */
    val axes3d: Boolean = false,
    val levels3d: Boolean = false,
    val walls: BimWallDrawing = BimWallDrawing.HATCHED,
    /** «Desde» y «Hasta» propios sobre el suelo de su planta; nulos son automáticos. */
    val topMm: Double? = null,
    val bottomMm: Double? = null
) {
    init {
        require(scale > 0) { "La escala debe ser positiva." }
        require(kind != BimViewKind.SECTION || section != null) { "La sección necesita su línea." }
        require(kind != BimViewKind.SPATIAL || spatial != null) { "La vista 3D necesita su cámara." }
    }

    /** Todo lo que esta vista no dibuja de [document]. */
    fun hidden(document: BimDocument): Set<String> =
        hiddenIds + BimVisibility(hiddenModel, hiddenTypes, levels = hiddenLevels).hiddenIds(document)

    /**
     * Lo oculto a mano y, además, lo que queda fuera de «Desde» y «Hasta». La escena solo se
     * pide si la vista tiene alturas propias.
     */
    fun unseen(document: BimDocument, scene: () -> BimScene): Set<String> {
        if (topMm == null && bottomMm == null) return hidden(document)
        // Las cubiertas miden desde la planta más baja.
        val reference = if (kind == BimViewKind.ROOF) document.levels().minByOrNull { it.elevationMm }?.id
        else BimLevelId(levelId)
        return hidden(document) + reference?.let {
            BimViewRanges.outside(document, it, topMm, bottomMm, BimViewRanges.extents(scene()))
        }.orEmpty()
    }

    /** Si la cota o el texto [id] sale en esta vista; [owned] son los que son de alguna vista. */
    fun showsNote(id: String, owned: Set<String>): Boolean =
        id in draftingIds || (levelNotes && id !in owned)

    /** Vuelve a mostrar todo lo oculto. */
    fun showingAll(): BimDrawingView = copy(
        hiddenIds = emptySet(), hiddenTypes = emptySet(), hiddenModel = emptySet(), hiddenCategories = emptySet(),
        hiddenLevels = emptySet()
    )

    val hidesSomething: Boolean
        get() = hiddenIds.isNotEmpty() || hiddenTypes.isNotEmpty() || hiddenModel.isNotEmpty() ||
            hiddenCategories.isNotEmpty() || hiddenLevels.isNotEmpty()
}

/** Resultado de separar una vista compartida: las láminas y las cotas y textos que hay que copiar. */
data class BimViewCopy(
    val set: BimSheetSet,
    val viewId: String,
    val notes: List<BimDraftingItem>,
    /** Identificador que tiene en la copia cada cota o texto de la original. */
    val ids: Map<BimDraftingId, BimDraftingId> = emptyMap()
)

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
    val sheets: List<BimSheet> = emptyList(),
    /**
     * Escala con la que se escribió cada texto. Su altura se guarda en mm del edificio: con
     * esta escala conserva su tamaño en el papel aunque la vista cambie de escala.
     */
    val textScales: Map<String, Int> = emptyMap()
) {
    fun view(id: String): BimDrawingView? = views.firstOrNull { it.id == id }

    fun sheet(id: String): BimSheet? = sheets.firstOrNull { it.id == id }

    /** Cuántas veces está colocada la vista en todas las láminas. */
    fun usage(viewId: String): Int = sheets.sumOf { sheet -> sheet.placements.count { it.viewId == viewId } }

    fun withTextScale(id: String, scale: Int): BimSheetSet = copy(textScales = textScales + (id to scale))

    /**
     * Anota la escala de los textos que aún no la tienen: la de su vista si son de una, y
     * [planScale], la de la planta, si son del edificio.
     */
    fun withTextScales(document: BimDocument, planScale: Int): BimSheetSet {
        val unknown = document.draftingItems().filterIsInstance<BimDraftingText>()
            .filter { it.id.value !in textScales }
        if (unknown.isEmpty()) return this
        return copy(textScales = textScales + unknown.associate { text ->
            text.id.value to (views.firstOrNull { text.id.value in it.draftingIds }?.scale ?: planScale)
        })
    }

    /** Añade una lámina vacía con nombre correlativo. */
    fun withNewSheet(id: String = newId()): BimSheetSet {
        val used = sheets.map { it.name }.toSet()
        val name = generateSequence(1) { it + 1 }.map { "Lámina $it" }.first { it !in used }
        val last = sheets.lastOrNull()
        return copy(
            sheets = sheets + BimSheet(id, name, last?.paper ?: BimPaper.A3, last?.landscape ?: true)
        )
    }

    /** Cotas y textos que son de alguna vista: la planta del modelo no los muestra. */
    val ownedIds: Set<String> get() = views.flatMapTo(HashSet()) { it.draftingIds }

    /** Quitar una lámina no borra sus vistas: se pueden volver a colocar. */
    fun withoutSheet(sheetId: String): BimSheetSet = copy(sheets = sheets.filter { it.id != sheetId })

    /** Sustituye la vista con el mismo identificador. */
    fun withView(view: BimDrawingView): BimSheetSet = copy(views = views.map { if (it.id == view.id) view else it })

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
        return changed(sheet.copy(placements = sheet.placements.filterIndexed { i, _ -> i != index }))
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

    /**
     * Copia la vista colocada en [index] para que cambie solo ahí. La copia recibe sus propias
     * cotas y textos, copias de los que mostraba, para que moverlos no afecte a la original.
     */
    fun detached(
        document: BimDocument, sheetId: String, index: Int, newViewId: String = newId(),
        newItemId: () -> String = ::newId
    ): BimViewCopy? {
        val view = sheet(sheetId)?.placements?.getOrNull(index)?.let { view(it.viewId) } ?: return null
        val owned = ownedIds
        val ids = LinkedHashMap<BimDraftingId, BimDraftingId>()
        val notes = document.draftingItems().filter { it.levelId.value == view.levelId }.mapNotNull { item ->
            if (!view.showsNote(item.id.value, owned)) return@mapNotNull null
            val copy = when (item) {
                is BimDimensionLine -> item.copy(id = BimDraftingId(newItemId()))
                is BimDraftingText -> item.copy(id = BimDraftingId(newItemId()))
                is BimTag -> item.copy(id = BimDraftingId(newItemId()))
                else -> null
            }
            copy?.also { ids[item.id] = it.id }
        }
        val own = view.copy(draftingIds = notes.map { it.id.value }.toSet(), levelNotes = false)
        val scales = ids.mapNotNull { (from, to) -> textScales[from.value]?.let { to.value to it } }
        val set = edited(sheetId, index, own, false, newViewId)
        return BimViewCopy(set.copy(textScales = set.textScales + scales), newViewId, notes, ids)
    }

    /**
     * Copia suelta de la vista, sin colocar en ninguna lámina, con sus propias copias de las
     * cotas y textos que muestra.
     */
    fun duplicated(
        document: BimDocument, viewId: String, newViewId: String = newId(),
        newItemId: () -> String = ::newId
    ): BimViewCopy? {
        val view = view(viewId) ?: return null
        val spot = BimSheet(newId(), "copia", placements = listOf(BimPlacement(viewId, 0.0, 0.0)))
        // La copia se hace en una lámina provisional compartida, que después se quita.
        val shared = copy(sheets = sheets + spot + spot.copy(id = newId()))
        val made = shared.detached(document, spot.id, 0, newViewId, newItemId) ?: return null
        val name = made.set.view(made.viewId)?.name ?: view.name
        return made.copy(
            set = made.set.copy(
                sheets = sheets, views = made.set.views.map { if (it.id == newViewId) it.copy(name = name) else it }
            )
        )
    }

    /** Quita la vista de la lista y de todas las láminas donde estuviera. */
    fun withoutView(viewId: String): BimSheetSet = copy(
        views = views.filter { it.id != viewId },
        sheets = sheets.map { sheet -> sheet.copy(placements = sheet.placements.filter { it.viewId != viewId }) }
    )

    companion object {
        fun newId(): String = UUID.randomUUID().toString()
    }
}
