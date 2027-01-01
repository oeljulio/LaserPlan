package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimLayerGeometry
import com.personal.laserplan.geometry.jts.BimPlanUnion
import com.personal.laserplan.geometry.jts.BimRoomFace
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2

/** Formatos de papel ISO 216, en mm y en vertical. */
enum class BimPaper(val widthMm: Double, val heightMm: Double) {
    A4(210.0, 297.0), A3(297.0, 420.0), A2(420.0, 594.0), A1(594.0, 841.0)
}

/** Ajustes de la lámina; no forman parte del modelo. */
data class BimPlanSettings(
    val paper: BimPaper = BimPaper.A4,
    val scale: Int = 100,
    /** Muros cortados con trama por capas; si no, con relleno sólido. */
    val hatched: Boolean = true,
    /** Etiquetas de puertas y ventanas. */
    val tags: Boolean = true,
    /** Cuadro de carpinterías en la lámina. */
    val schedule: Boolean = false,
    /** Nivel de detalle de una vista; nulo deja que mande [hatched]. */
    val detail: BimViewDetail? = null,
    /** Dibuja también cotas y textos en cimentación y estructura. */
    val structuralNotes: Boolean = false,
    /** Escala con la que se escribió cada texto; el que no está usa la de la lámina. */
    val textScales: Map<String, Int> = emptyMap()
) {
    companion object {
        val SCALES: List<Int> = listOf(20, 50, 100, 200)
    }
}

/** Qué dibuja la lámina. */
enum class BimPlanKind(val label: String) {
    ARCHITECTURE("Arquitectura"), FOUNDATION("Cimentación"), STRUCTURE("Estructura")
}

/** Cuadro de una lámina: anchos en mm de papel y filas, la primera de encabezado. */
private data class SheetTable(val widths: List<Double>, val rows: List<List<String>>) {
    val width: Double get() = widths.sum()
}

/** Orden de dibujo en coordenadas de papel: mm desde la esquina superior izquierda. */
sealed interface BimSheetItem

/** Trazado; [rings] comparten relleno (par-impar), de modo que los interiores quedan huecos. */
data class BimSheetPath(
    val rings: List<List<BimPoint2>>,
    val closed: Boolean,
    /** Color ARGB de relleno; nulo no rellena. */
    val fill: Int? = null,
    /** Grosor de pluma en mm de papel; nulo no traza. */
    val penMm: Double? = null,
    val dashed: Boolean = false
) : BimSheetItem

/** Rayado a 45° recortado por [rings]; [cross] añade el rayado perpendicular. */
data class BimSheetHatch(
    val rings: List<List<BimPoint2>>,
    val spacingMm: Double,
    val cross: Boolean,
    val penMm: Double
) : BimSheetItem

/** Arco con ángulos en grados, en sentido horario sobre el papel. */
data class BimSheetArc(
    val center: BimPoint2,
    val radiusMm: Double,
    val startDegrees: Double,
    val sweepDegrees: Double,
    val penMm: Double
) : BimSheetItem

/** Texto; [anchor] es su línea base y [sizeMm] el cuerpo en el papel. */
data class BimSheetText(
    val anchor: BimPoint2,
    val text: String,
    val sizeMm: Double,
    val centered: Boolean,
    /** Bajada en mm de papel, ya en la lámina: centra un texto en su etiqueta. */
    val dropMm: Double = 0.0
) : BimSheetItem

/**
 * Lámina de una planta. [items] se recortan al recuadro [drawing]; [frame] lleva
 * el marco y el rótulo. Es derivada: no se guarda.
 */
data class BimPlanSheet(
    val widthMm: Double,
    val heightMm: Double,
    val drawing: Pair<BimPoint2, BimPoint2>,
    val items: List<BimSheetItem>,
    val frame: List<BimSheetItem>,
    /** Falso si la planta no cabe entera a la escala y formato elegidos. */
    val fits: Boolean,
    val warnings: List<String>,
    /** Relación entre papel y modelo, para saber qué se toca en la lámina. */
    val scale: Double = 100.0,
    val paperCenter: BimPoint2 = BimPoint2(0.0, 0.0),
    val modelCenter: BimPoint2 = BimPoint2(0.0, 0.0),
    /** Ángulo del modelo que sale horizontal en el papel. */
    val rotationDegrees: Double = 0.0,
    /** Posiciones de [items] que son cotas o textos pedidos como libres: no se recortan a una zona. */
    val loose: Set<Int> = emptySet()
) {
    /** Punto del modelo que se dibuja en [paper], en mm desde la esquina superior izquierda. */
    fun toModel(paper: BimPoint2): BimPoint2 = BimPrintView.turned(toView(paper), rotationDegrees)

    /** Lo mismo en el sistema girado de la vista, en el que se mide su zona. */
    fun toView(paper: BimPoint2): BimPoint2 = BimPoint2(
        modelCenter.xMm + (paper.xMm - paperCenter.xMm) * scale,
        modelCenter.yMm - (paper.yMm - paperCenter.yMm) * scale
    )
}

/**
 * Dibuja la planta según convenciones de dibujo (símbolos, plumas y tramas) a
 * partir de la misma proyección que la vista de modelo.
 */
object BimPlanSheetBuilder {
    /** Plumas en mm de papel. */
    private const val PEN_CUT = 0.5
    private const val PEN_CARPENTRY = 0.25
    private const val PEN_PROJECTION = 0.18
    private const val PEN_FINE = 0.13
    private const val PEN_HATCH = 0.09

    private const val WHITE = -0x1
    private const val SOLID = -0x666667
    private const val MARGIN_BINDING = 20.0
    private const val MARGIN = 10.0
    private const val CAPTION = 14.0
    private const val TITLE_CAPTION = 24.0
    private const val TAG_RADIUS_MM = 3.2
    private const val TABLE_ROW_MM = 5.0
    /** Ancho holgado de una letra de cuadro, de 2,2 mm de cuerpo. */
    private const val TABLE_CHAR_MM = 1.35

    /** Dibuja en mm de modelo; las plumas y los textos ya van en mm de papel. */
    private class Drawing(val free: Set<String>) {
        val items = ArrayList<BimSheetItem>()
        val loose = HashSet<Int>()

        fun add(item: BimSheetItem) {
            items.add(item)
        }

        fun path(
            rings: List<List<BimPoint2>>, closed: Boolean, fill: Int? = null,
            pen: Double? = null, dashed: Boolean = false
        ) {
            items += BimSheetPath(rings, closed, fill, pen, dashed)
        }

        fun line(a: BimPoint2, b: BimPoint2, pen: Double, dashed: Boolean = false) =
            path(listOf(listOf(a, b)), false, pen = pen, dashed = dashed)
    }

    fun build(
        document: BimDocument,
        projection: BimPlanProjection,
        settings: BimPlanSettings,
        cutHeightMm: Double,
        title: String,
        view: BimPrintView? = null,
        titleBlock: BimTitleBlock = BimTitleBlock(),
        kind: BimPlanKind = BimPlanKind.ARCHITECTURE,
        /** Cotas y textos cuyo dibujo se señala en [BimPlanSheet.loose]. */
        free: Set<String> = emptySet(),
        /** Dibuja el modelo proyectado en vez de los símbolos de plano. */
        projected: Boolean = false,
        scene: BimScene? = null
    ): BimPlanSheet {
        require(settings.scale > 0) { "La escala debe ser positiva." }
        val drawing = Drawing(free)
        val warnings = ArrayList<String>()
        val hidden = view?.hiddenIds.orEmpty()
        fun shows(category: BimPrintCategory) = view == null || category !in view.hiddenCategories
        val level = projection.levelId
        if (kind != BimPlanKind.ARCHITECTURE) {
            return structural(drawing, document, projection, settings, title, view, titleBlock, kind, warnings)
        }
        if (projected) {
            val floor = document.level(level)?.elevationMm ?: 0.0
            val plan = BimPlanViewBuilder.of(document, level, cutHeightMm, scene, hidden)
            BimProjectedDrawing.items(document, plan, floor).forEach(drawing::add)
        } else {
            if (shows(BimPrintCategory.WALLS)) {
                val (shownDocument, shownProjection) = withoutWalls(document, projection, hidden)
                drawWalls(drawing, shownDocument, shownProjection, settings, cutHeightMm)
            }
            if (shows(BimPrintCategory.OPENINGS)) {
                document.openings().filter { document.wall(it.hostWallId)?.levelId == level }
                    .filter { it.id.value !in hidden && it.hostWallId.value !in hidden }
                    .sortedBy { it.id.value }
                    .forEach { drawOpening(drawing, document, it, cutHeightMm, settings.scale) }
            }
            // Porches y balcones: forjados con contorno propio.
            if (shows(BimPrintCategory.WALLS)) {
                document.slabs().filter { it.levelId == level && it.outline.isNotEmpty() && it.id.value !in hidden }.forEach {
                    drawing.path(listOf(it.outline), true, pen = PEN_PROJECTION)
                }
            }
            val roofed = drawRoofs(drawing, document, level, settings.scale, cutHeightMm, hidden)
            BimPlanShapes.of(document, level)
                .filter { it.id.value !in hidden && it.id !in roofed && shows(BimPrintCategory.WALLS) }
                .forEach { shape ->
                    shape.outlines.forEach {
                        drawing.path(listOf(it), true, fill = if (shape.filled) SOLID else null, pen = PEN_CARPENTRY)
                    }
                    shape.lines.forEach { (a, b) -> drawing.line(a, b, PEN_FINE) }
                }
        }
        drawDrafting(
            drawing, document, projection, settings.scale, settings.textScales, warnings,
            if (shows(BimPrintCategory.TEXTS)) hidden else hidden + document.draftingItems()
                .filter { it is BimDraftingText || it is BimTag }.map { it.id.value },
            shows(BimPrintCategory.DIMENSIONS)
        )
        val rows = BimCarpentrySchedule.rows(document, level)
        if (shows(BimPrintCategory.OPENINGS) && settings.tags) {
            drawTags(drawing, document, rows, hidden + tagged(projection, BimTagTarget.OPENING), settings.scale)
        }
        if (shows(BimPrintCategory.ROOMS)) drawRooms(drawing, document, projection, warnings, hidden)
        if (projection.wallRegions.isEmpty()) warnings += "No hay muros que dibujar."
        val rotation = view?.rotationDegrees ?: 0.0
        val items = drawing.items.map { turn(it, rotation) }
        val table = if (settings.schedule && rows.isNotEmpty()) carpentryTable(rows) else null
        return layOut(
            document, level, items, settings, title, warnings, view?.zone, titleBlock, table, rotation,
            "Planta"
        ).copy(rotationDegrees = rotation, loose = drawing.loose)
    }

    /** Cubiertas vistas desde arriba y bajantes que cruzan la planta; devuelve lo ya dibujado. */
    private fun drawRoofs(
        drawing: Drawing, document: BimDocument, levelId: BimLevelId, scale: Int, cutHeightMm: Double,
        hidden: Set<String>
    ): Set<BimBuildingId> {
        val level = document.level(levelId) ?: return emptySet()
        val plan = BimRoofPlan.of(document, level, scale.toDouble())
        val shown = plan.drawn.filter { it.value !in hidden }.toSet()
        fun put(line: BimRoofPlan.Line) = drawing.path(
            listOf(line.points), line.closed, fill = if (line.filled) SOLID else null,
            pen = if (line.heavy) PEN_PROJECTION else PEN_FINE
        )
        if (shown.isNotEmpty()) {
            plan.lines.forEach(::put)
            plan.labels.forEach { drawing.add(BimSheetText(it.at, it.text, 2.2, true)) }
        }
        // En las plantas inferiores la bajante aparece cortada.
        val pipes = document.elements().filterIsInstance<BimDrainage>().filter {
            it.part == BimDrainPart.DOWNPIPE && it.id !in shown && it.id.value !in hidden
        }
        for (pipe in pipes) {
            val at = BimRoofPlan.pipe(document, pipe, level.elevationMm + cutHeightMm) ?: continue
            drawing.add(BimSheetArc(at, maxOf(pipe.diameterMm / 2.0, 1.0 * scale), 0.0, 360.0, PEN_CARPENTRY))
        }
        return shown + pipes.map { it.id }
    }

    /** Planos de cimentación y de estructura, con sus cuadros. */
    private fun structural(
        drawing: Drawing, document: BimDocument, projection: BimPlanProjection, settings: BimPlanSettings,
        title: String, view: BimPrintView?, titleBlock: BimTitleBlock, kind: BimPlanKind,
        warnings: MutableList<String>
    ): BimPlanSheet {
        val scale = settings.scale
        val foundation = kind == BimPlanKind.FOUNDATION
        // La cimentación es la de la planta más baja, se esté en la que se esté.
        val levelId = if (foundation) document.levels().minByOrNull { it.elevationMm }!!.id else projection.levelId
        val level = document.level(levelId)!!
        fun label(at: BimPoint2, text: String) = drawing.add(BimSheetText(at, text, 2.2, true))
        fun centre(ring: List<BimPoint2>) =
            BimPoint2(ring.sumOf { it.xMm } / ring.size, ring.sumOf { it.yMm } / ring.size)

        if (foundation) {
            val founded = document.levels().filter { it.foundation != null }.sortedBy { it.elevationMm }
            if (founded.all { BimFoundationGeometry.solids(document, it).isEmpty() }) warnings += "No hay cimentación."
            for (level in founded) {
            val solids = BimFoundationGeometry.solids(document, level)
            solids.filter { it.part == BimFoundationPart.BEAM }
                .forEach { drawing.path(it.rings, true, pen = PEN_CARPENTRY) }
            // Cámara ventilada: muro que la cierra, tabiques palomeros y rejillas.
            solids.filter { it.part == BimFoundationPart.PALOMERO }
                .forEach { drawing.path(it.rings, true, pen = PEN_FINE) }
            solids.filter { it.part == BimFoundationPart.CHAMBER_WALL }.distinctBy { it.rings }
                .forEach { drawing.path(it.rings, true, pen = PEN_FINE) }
            level.foundation?.sanitary?.let { floor ->
                val shells = BimFoundationGeometry.shells(document, level)
                floor.vents.forEach { vent ->
                    val spot = shells.mapNotNull { BimSanitaryGeometry.spot(it, vent) }
                        .minByOrNull { it.distanceMm } ?: return@forEach
                    drawing.path(listOf(spot.ring(vent.sizeMm, 0.0, floor.perimeterMm)), true, pen = PEN_CUT)
                    label(spot.ring(vent.sizeMm, -3.0 * scale, -3.0 * scale).first(), vent.name)
                }
            }
            solids.filter { it.part == BimFoundationPart.FOOTING }.forEach { solid ->
                drawing.path(solid.rings, true, pen = PEN_CUT)
                val column = solid.columnId?.let(document::element) as? BimColumn
                val data = level.foundation!!
                val name = solid.strip ?: column?.id?.let(data::padOf)?.name ?: data.footing(column?.footing).name
                val ring = solid.rings.first()
                label(BimPoint2(ring.minOf { it.xMm } + 3.0 * scale, ring.minOf { it.yMm } - 2.5 * scale), name)
                label(
                    BimPoint2(ring.minOf { it.xMm } + 3.0 * scale, ring.minOf { it.yMm } - 5.5 * scale),
                    BimRoofPlan.height(solid.bottomMm)
                )
            }
            }
        } else {
            projection.wallRegions.forEach { region ->
                drawing.path(listOf(region.outerRing) + region.holes, true, pen = PEN_FINE)
            }
            // El forjado o la cubierta que hay sobre esta planta, a rayas.
            val next = BimStoreys.next(document, level)
            val covers = next?.let { upper ->
                val shells = BimStoreys.shells(document, upper.id)
                document.slabs().filter { it.levelId == upper.id }.map { slab ->
                    slab.outline.ifEmpty { BimRoomGeometry.shellAt(shells, slab.location).orEmpty() } to
                        "${slab.name} e=${slab.thicknessMm.toInt()}"
                }
            }.orEmpty() + document.elements().filterIsInstance<BimRoof>().filter { it.levelId == levelId }.map { roof ->
                roof.outline.ifEmpty {
                    BimRoomGeometry.shellAt(BimRoomGeometry.shells(projection.wallRegions), roof.location).orEmpty()
                } to "${roof.name} e=${roof.thicknessMm.toInt()}"
            }
            covers.filter { it.first.isNotEmpty() }.forEach { (ring, text) ->
                drawing.path(listOf(ring), true, pen = PEN_PROJECTION, dashed = true)
                label(centre(ring), text)
            }
            document.elements().filterIsInstance<BimBeam>().filter { it.levelId == levelId }.forEach { beam ->
                val ring = BimBeams.footprint(document, beam)
                drawing.path(listOf(ring), true, pen = PEN_CARPENTRY)
                label(centre(ring), "${beam.name} ${beam.widthMm.toInt()}×${beam.depthMm.toInt()}")
            }
        }
        val columns = BimStoreys.columnsOn(document, levelId)
        columns.forEach { span ->
            drawing.path(listOf(span.footprint), true, fill = SOLID, pen = PEN_CARPENTRY)
            val ring = span.footprint
            label(BimPoint2(ring.maxOf { it.xMm } + 4.0 * scale, ring.maxOf { it.yMm } + 1.0 * scale), span.column.name)
        }
        val notes = if (!settings.structuralNotes || levelId != projection.levelId) emptyList()
        else projection.drafting.filter { it is BimDimensionLine || it is BimDraftingText }
        drawDrafting(
            drawing, document, projection.copy(levelId = levelId, drafting = notes), scale, settings.textScales,
            warnings,
            view?.hiddenIds.orEmpty(), settings.structuralNotes
        )
        val rows = BimColumnSchedule.rows(document)
        val table = if (!settings.schedule || rows.isEmpty()) null else columnTable(rows)
        val rotation = view?.rotationDegrees ?: 0.0
        return layOut(
            document, levelId, drawing.items.map { turn(it, rotation) }, settings, title, warnings, view?.zone,
            titleBlock, table, rotation, kind.label
        ).copy(rotationDegrees = rotation, loose = drawing.loose)
    }

    /** Marca en un círculo, al lado del hueco contrario a la apertura. */
    private fun drawTags(
        drawing: Drawing, document: BimDocument, rows: List<BimCarpentryRow>, hidden: Set<String>, scale: Int
    ) {
        val marks = rows.flatMap { row -> row.openings.map { it to row.mark } }.toMap()
        document.openings().sortedBy { it.id.value }.forEach { opening ->
            val mark = marks[opening.id] ?: return@forEach
            if (opening.id.value in hidden || opening.hostWallId.value in hidden) return@forEach
            val wall = document.wall(opening.hostWallId) ?: return@forEach
            val a = document.node(wall.startNodeId)?.position ?: return@forEach
            val b = document.node(wall.endNodeId)?.position ?: return@forEach
            val length = a.distanceTo(b)
            val ux = (b.xMm - a.xMm) / length
            val uy = (b.yMm - a.yMm) / length
            val along = opening.offsetFromStartMm + opening.widthMm / 2.0
            val side = if (opening.opensRight) 1.0 else -1.0
            val out = side * (wall.thicknessMm / 2.0 + 5.0 * scale)
            val centre = BimPoint2(a.xMm + ux * along - uy * out, a.yMm + uy * along + ux * out)
            drawing.add(BimSheetArc(centre, TAG_RADIUS_MM * scale, 0.0, 360.0, PEN_FINE))
            drawing.add(BimSheetText(centre, mark, 2.5, true, dropMm = 0.9))
        }
    }

    private fun columnTable(rows: List<BimColumnRow>) = fitted(
        listOf(24.0, 16.0, 16.0, 16.0, 28.0),
        listOf(listOf("Pilares", "Sección", "Desde", "Hasta", "Zapata")) + rows.map {
            listOf(it.names, it.section, it.fromLevel, it.toLevel, it.footing)
        }
    )

    /** Cuadro que no corta ningún dato: cada columna se ensancha hasta su texto más largo. */
    private fun fitted(minimum: List<Double>, rows: List<List<String>>) = SheetTable(
        minimum.mapIndexed { column, width ->
            maxOf(width, rows.maxOf { it[column].length } * TABLE_CHAR_MM + 2.0)
        },
        rows
    )

    /**
     * Cuadro suelto para una lámina, desde su esquina superior izquierda: el de carpinterías
     * de la planta [levelId] o el de pilares del edificio. Nulo si no tiene filas.
     */
    internal fun schedule(document: BimDocument, columns: Boolean, levelId: BimLevelId): BimViewContent? {
        val data = if (columns) {
            BimColumnSchedule.rows(document).takeIf { it.isNotEmpty() }?.let(::columnTable)
        } else {
            BimCarpentrySchedule.rows(document, levelId).takeIf { it.isNotEmpty() }?.let(::carpentryTable)
        } ?: return null
        return BimViewContent(
            tableItems(data, data.width + 0.5, 0.5), data.width + 1.0, data.rows.size * TABLE_ROW_MM + 1.0
        )
    }

    private fun carpentryTable(rows: List<BimCarpentryRow>) = fitted(
        listOf(12.0, 38.0, 22.0, 10.0, 8.0),
        listOf(listOf("Marca", "Tipo", "Ancho×Alto", "Alf.", "Ud.")) + rows.map { row ->
            val kind = if (row.type == BimOpeningType.DOOR) "Puerta" else "Ventana"
            listOf(
                row.mark, (kind + " " + row.styleName).trim(),
                "${Math.round(row.widthMm)}×${Math.round(row.heightMm)}",
                if (row.type == BimOpeningType.WINDOW) Math.round(row.sillMm).toString() else "—",
                row.openings.size.toString()
            )
        }
    )

    /** Cuadro con su esquina superior derecha en ([right], [top]). */
    private fun tableItems(data: SheetTable, right: Double, top: Double): List<BimSheetItem> {
        val widths = data.widths
        val left = right - data.width
        val table = data.rows
        val result = ArrayList<BimSheetItem>()
        fun line(a: BimPoint2, b: BimPoint2) {
            result += BimSheetPath(listOf(listOf(a, b)), false, penMm = 0.18)
        }
        val bottom = top + table.size * TABLE_ROW_MM
        table.forEachIndexed { index, cells ->
            var x = left
            cells.forEachIndexed { column, cell ->
                result += BimSheetText(BimPoint2(x + 1.0, top + index * TABLE_ROW_MM + 3.5), cell, 2.2, false)
                x += widths[column]
            }
        }
        (0..table.size).forEach {
            line(BimPoint2(left, top + it * TABLE_ROW_MM), BimPoint2(right, top + it * TABLE_ROW_MM))
        }
        widths.runningFold(left) { x, width -> x + width }.forEach {
            line(BimPoint2(it, top), BimPoint2(it, bottom))
        }
        return result
    }

    /** Escala gráfica con su esquina superior izquierda en ([left], [top]): cinco tramos de medida real redonda. */
    internal fun scaleBar(scale: Int, left: Double, top: Double): List<BimSheetItem> {
        val segment = when {
            scale <= 20 -> 200.0
            scale <= 50 -> 500.0
            scale <= 100 -> 1000.0
            else -> 2000.0
        }
        val step = segment / scale
        val result = ArrayList<BimSheetItem>()
        repeat(5) { index ->
            val from = left + index * step
            val ring = listOf(
                BimPoint2(from, top), BimPoint2(from + step, top), BimPoint2(from + step, top + 1.8),
                BimPoint2(from, top + 1.8)
            )
            result += BimSheetPath(listOf(ring), true, fill = if (index % 2 == 0) -0x1000000 else WHITE, penMm = 0.13)
        }
        val total = String.format(Locale.US, "%.1f", segment * 5 / 1000.0).removeSuffix(".0").replace('.', ',')
        result += BimSheetText(BimPoint2(left, top - 1.2), "0", 2.5, true)
        result += BimSheetText(BimPoint2(left + 5 * step, top - 1.2), "$total m", 2.5, true)
        return result
    }

    /** Largo de la escala gráfica en el papel a cualquiera de las escalas ofrecidas. */
    internal const val SCALE_BAR_MM = 50.0

    /** Flecha de norte centrada en [centre], girada [degrees] en sentido horario en el papel. */
    internal fun northArrow(centre: BimPoint2, degrees: Double, radiusMm: Double = 6.0): List<BimSheetItem> {
        val angle = Math.toRadians(degrees)
        fun at(right: Double, up: Double) = BimPoint2(
            centre.xMm + (right * kotlin.math.cos(angle) + up * kotlin.math.sin(angle)) * radiusMm / 6.0,
            centre.yMm + (right * kotlin.math.sin(angle) - up * kotlin.math.cos(angle)) * radiusMm / 6.0
        )
        return listOf(
            BimSheetArc(centre, radiusMm, 0.0, 360.0, PEN_FINE),
            BimSheetPath(listOf(listOf(at(0.0, 6.0), at(2.5, -3.0), at(0.0, -1.0), at(-2.5, -3.0))), true,
                fill = -0x1000000, penMm = PEN_FINE),
            BimSheetText(at(0.0, 9.0), "N", 3.0, true, dropMm = 1.0)
        )
    }

    /** Gira el dibujo para que [degrees] quede horizontal; los textos siguen derechos. */
    private fun turn(item: BimSheetItem, degrees: Double): BimSheetItem {
        if (degrees == 0.0) return item
        fun point(p: BimPoint2) = BimPrintView.turned(p, -degrees)
        fun rings(source: List<List<BimPoint2>>) = source.map { ring -> ring.map(::point) }
        return when (item) {
            is BimSheetPath -> item.copy(rings = rings(item.rings))
            is BimSheetHatch -> item.copy(rings = rings(item.rings))
            // Los ángulos de arco son los del papel, con el eje vertical hacia abajo.
            is BimSheetArc -> item.copy(center = point(item.center), startDegrees = item.startDegrees + degrees)
            is BimSheetText -> item.copy(anchor = point(item.anchor))
        }
    }

    /** Copia solo para dibujar, sin los muros ocultos: así sus encuentros cierran bien. */
    private fun withoutWalls(
        document: BimDocument, projection: BimPlanProjection, hidden: Set<String>
    ): Pair<BimDocument, BimPlanProjection> {
        var shown = document
        document.walls().filter { it.id.value in hidden }.forEach { wall ->
            if (shown.wall(wall.id) != null) {
                runCatching {
                    BimCommandProcessor.execute(shown, BimWallEditorCommands.delete(shown, wall.id)).document
                }.onSuccess { shown = it }
            }
        }
        if (shown === document) return document to projection
        val outcome = BimPlanProjector.project(shown, projection.levelId)
        return if (outcome is BimProjectionOutcome.Success) shown to outcome.projection else document to projection
    }

    private fun drawWalls(
        drawing: Drawing, document: BimDocument, projection: BimPlanProjection,
        settings: BimPlanSettings, cutHeightMm: Double
    ) {
        val upper = HashMap<BimLevelId, List<List<BimPoint2>>>()
        // El corte usa la altura con la que el muro llega a la planta superior.
        fun relation(id: BimWallId) = document.wall(id)?.let { wall ->
            val level = document.level(wall.levelId) ?: return@let BimCutPlane.of(wall, cutHeightMm)
            val shells = upper.getOrPut(level.id) { BimStoreys.shellsAbove(document, level) }
            val height = BimStoreys.wallTop(document, wall, shells) - level.elevationMm - wall.baseOffsetMm
            BimCutPlane.of(wall.copy(heightMm = height), cutHeightMm)
        }
        val (cut, uncut) = projection.wallRegions.partition { region ->
            region.contributingWallIds.any { relation(it) == BimCutRelation.CUT }
        }
        uncut.forEach { region ->
            val above = region.contributingWallIds.all { relation(it) == BimCutRelation.ABOVE }
            drawing.path(listOf(region.outerRing) + region.holes, true, pen = PEN_PROJECTION, dashed = above)
        }
        if (cut.isEmpty()) return
        val outlines = BimPlanUnion.outlines(cut)
        val hollow = settings.hatched || settings.detail == BimViewDetail.MEDIUM
        outlines.forEach { rings -> drawing.path(rings, true, fill = if (hollow) WHITE else SOLID) }
        // Con detalle bajo el muro es un solo macizo.
        val bands = if (settings.detail == BimViewDetail.LOW) emptyList() else BimLayerGeometry.bands(document, cut)
        val layered = bands.map { it.wallId }.toSet()
        if (settings.hatched) {
            // Muro de una sola pieza: trama simple en toda su sección.
            cut.filter { region -> region.contributingWallIds.none { it in layered } }.forEach {
                drawing.add(BimSheetHatch(listOf(it.outerRing) + it.holes, 1.2, false, PEN_HATCH))
            }
        }
        bands.forEach { band ->
            val rings = listOf(band.outerRing) + band.holes
            val layer = document.wall(band.wallId)?.typeId?.let(document::wallType)
                ?.layers?.firstOrNull { it.materialId == band.materialId }
            if (settings.hatched) {
                when (layer?.function) {
                    BimLayerFunction.STRUCTURE ->
                        drawing.add(BimSheetHatch(rings, 1.2, false, PEN_HATCH))
                    BimLayerFunction.INSULATION ->
                        drawing.add(BimSheetHatch(rings, 1.0, true, PEN_HATCH))
                    else -> Unit
                }
            }
            drawing.path(rings, true, pen = PEN_HATCH)
        }
        outlines.forEach { rings -> drawing.path(rings, true, pen = PEN_CUT) }
    }

    private fun drawOpening(
        drawing: Drawing, document: BimDocument, opening: BimOpening, cutHeightMm: Double, scale: Int
    ) {
        val wall = document.wall(opening.hostWallId) ?: return
        val start = document.node(wall.startNodeId)?.position ?: return
        val end = document.node(wall.endNodeId)?.position ?: return
        val length = start.distanceTo(end)
        if (length <= 0.0) return
        val ux = (end.xMm - start.xMm) / length
        val uy = (end.yMm - start.yMm) / length
        val from = opening.offsetFromStartMm
        val to = from + opening.widthMm
        val half = wall.thicknessMm / 2.0

        /** Punto a [station] mm del inicio y [side] mm a la izquierda del eje. */
        fun at(station: Double, side: Double) =
            BimPoint2(start.xMm + ux * station - uy * side, start.yMm + uy * station + ux * side)
        fun rectangle(a: Double, b: Double, near: Double, far: Double) =
            listOf(at(a, far), at(b, far), at(b, near), at(a, near))

        when (BimCutPlane.of(opening, wall, cutHeightMm)) {
            BimCutRelation.ABOVE -> {
                drawing.path(listOf(rectangle(from, to, -half, half)), true, pen = PEN_PROJECTION, dashed = true)
                return
            }
            BimCutRelation.BELOW -> return
            BimCutRelation.CUT -> Unit
        }
        // El borrado sobrepasa las caras para llevarse también su contorno.
        val over = 0.4 * scale
        drawing.path(listOf(rectangle(from, to, -half - over, half + over)), true, fill = WHITE)
        listOf(from, to).forEach { drawing.line(at(it, half), at(it, -half), PEN_CUT) }
        val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0
        if (sill > 0.0) listOf(half, -half).forEach { drawing.line(at(from, it), at(to, it), PEN_PROJECTION) }

        val style = opening.styleId?.let(document::openingStyle)
        if (style == null) {
            // Paso sin carpintería: el dintel queda por encima del corte.
            if (sill <= 0.0) listOf(half, -half).forEach {
                drawing.line(at(from, it), at(to, it), PEN_FINE, dashed = true)
            }
            return
        }
        val door = style.category == BimOpeningType.DOOR
        val swinging = door &&
            (style.operation == BimOpeningOperation.SWING || style.operation == BimOpeningOperation.TILT_TURN)
        val sliding = door && (style.operation == BimOpeningOperation.SLIDING ||
            style.operation == BimOpeningOperation.SLIDING_POCKET)
        var leafIndex = 0
        BimOpeningCarpentry.pieces(opening, style, wall).forEach { piece ->
            var a = from + piece.fromMm
            var b = from + piece.toMm
            if (piece.part == BimCarpentryPart.GLASS) {
                val middle = (piece.nearMm + piece.farMm) / 2.0
                drawing.line(at(a, middle), at(b, middle), PEN_CARPENTRY)
                return@forEach
            }
            var dashed = false
            if (piece.part == BimCarpentryPart.LEAF) {
                if (swinging) return@forEach
                if (sliding) {
                    // Corredera dibujada a medio abrir, con su sentido.
                    val towardEnd = if (style.leaves == 2) leafIndex == 1 else opening.hingeAtEnd
                    val shift = (b - a) / 2.0 * if (towardEnd) 1.0 else -1.0
                    val y = if (opening.opensRight) piece.nearMm else piece.farMm
                    val arrowFrom = (a + b) / 2.0
                    val side = y + (if (opening.opensRight) -1.0 else 1.0) * 80.0
                    drawing.line(at(arrowFrom, side), at(arrowFrom + shift, side), PEN_FINE)
                    val back = if (towardEnd) -80.0 else 80.0
                    listOf(40.0, -40.0).forEach {
                        drawing.line(at(arrowFrom + shift, side), at(arrowFrom + shift + back, side + it), PEN_FINE)
                    }
                    a += shift
                    b += shift
                    dashed = style.operation == BimOpeningOperation.SLIDING_POCKET
                    leafIndex++
                }
            }
            drawing.path(
                listOf(rectangle(a, b, piece.nearMm, piece.farMm)), true,
                fill = if (dashed) null else WHITE, pen = PEN_CARPENTRY, dashed = dashed
            )
        }
        if (swinging) swing(document, opening).forEach(drawing::add)
    }

    /**
     * Hojas abiertas y arcos de una puerta batiente, en mm de modelo; vacío en los demás
     * huecos. Es el símbolo que se enseña también al colocarla o elegirla.
     */
    fun swing(document: BimDocument, opening: BimOpening): List<BimSheetItem> {
        val wall = document.wall(opening.hostWallId) ?: return emptyList()
        val start = document.node(wall.startNodeId)?.position ?: return emptyList()
        val end = document.node(wall.endNodeId)?.position ?: return emptyList()
        val style = opening.styleId?.let(document::openingStyle) ?: return emptyList()
        val length = start.distanceTo(end)
        if (length <= 0.0 || style.category != BimOpeningType.DOOR ||
            (style.operation != BimOpeningOperation.SWING && style.operation != BimOpeningOperation.TILT_TURN)
        ) return emptyList()
        val ux = (end.xMm - start.xMm) / length
        val uy = (end.yMm - start.yMm) / length
        val from = opening.offsetFromStartMm
        val to = from + opening.widthMm
        fun at(station: Double, side: Double) =
            BimPoint2(start.xMm + ux * station - uy * side, start.yMm + uy * station + ux * side)
        fun rectangle(a: Double, b: Double, near: Double, far: Double) =
            listOf(at(a, far), at(b, far), at(b, near), at(a, near))
        val items = ArrayList<BimSheetItem>()
        val (outer, inner) = BimOpeningCarpentry.frameSides(style, wall)
        val side = if (opening.opensRight) minOf(outer, inner) else maxOf(outer, inner)
        val direction = if (opening.opensRight) -1.0 else 1.0
        repeat(style.leaves) { index ->
            val atEnd = if (style.leaves == 2) index == 1 else opening.hingeAtEnd
            val hinge = if (atEnd) to - style.frameWidthMm else from + style.frameWidthMm
            val along = if (atEnd) -1.0 else 1.0
            val radius = style.widthMm
            items += BimSheetPath(
                listOf(rectangle(hinge, hinge + along * style.leafThicknessMm, side, side + direction * radius)),
                true, WHITE, PEN_CARPENTRY
            )
            val pivot = at(hinge, side)
            val closed = at(hinge + along * radius, side)
            val open = at(hinge, side + direction * radius)
            // Ángulos ya con el eje vertical del papel, que crece hacia abajo.
            fun angle(point: BimPoint2) =
                Math.toDegrees(atan2(pivot.yMm - point.yMm, point.xMm - pivot.xMm))
            var sweep = angle(open) - angle(closed)
            if (sweep > 180.0) sweep -= 360.0
            if (sweep < -180.0) sweep += 360.0
            items += BimSheetArc(pivot, radius, angle(closed), sweep, PEN_FINE)
        }
        return items
    }

    /** Las líneas divisorias de recintos no se imprimen. */
    private fun drawDrafting(
        drawing: Drawing, document: BimDocument, projection: BimPlanProjection, scale: Int,
        textScales: Map<String, Int>, warnings: MutableList<String>, hidden: Set<String>, dimensioned: Boolean
    ) {
        // Los ejes son de todo el edificio: salen en el plano de cualquier planta.
        BimGridCommands.lines(document).forEach { axis ->
            drawing.line(axis.start, axis.end, PEN_FINE, dashed = true)
            val length = axis.start.distanceTo(axis.end)
            val radius = 4.0 * scale
            listOf(axis.start to -1.0, axis.end to 1.0).forEach { (end, side) ->
                val centre = BimPoint2(
                    end.xMm + side * (axis.end.xMm - axis.start.xMm) / length * radius,
                    end.yMm + side * (axis.end.yMm - axis.start.yMm) / length * radius
                )
                drawing.add(BimSheetArc(centre, radius, 0.0, 360.0, PEN_FINE))
                drawing.add(BimSheetText(centre, axis.label, 3.0, false))
            }
        }
        projection.drafting.filter { it.id.value !in hidden && (dimensioned || it !is BimDimensionLine) }.forEach { item ->
            val first = drawing.items.size
            when (item) {
                is BimDraftingLine -> drawing.line(item.start, item.end, PEN_FINE)
                is BimDraftingPolyline -> drawing.path(listOf(item.points), false, pen = PEN_FINE)
                is BimDraftingCircle ->
                    drawing.add(BimSheetArc(item.center, item.radiusMm, 0.0, 360.0, PEN_FINE))
                is BimDraftingRectangle -> drawing.path(
                    listOf(
                        listOf(
                            item.origin,
                            BimPoint2(item.origin.xMm + item.widthMm, item.origin.yMm),
                            BimPoint2(item.origin.xMm + item.widthMm, item.origin.yMm + item.heightMm),
                            BimPoint2(item.origin.xMm, item.origin.yMm + item.heightMm)
                        )
                    ),
                    true, pen = PEN_FINE
                )
                is BimDraftingText ->
                    drawing.add(
                        BimSheetText(
                            item.anchor, item.text,
                            maxOf(2.5, item.heightMm / (textScales[item.id.value] ?: scale)), false
                        )
                    )
                is BimDraftingPoint, is BimRoomSeparator, is BimGridLine -> Unit
                is BimTag -> if (item.targetId !in hidden) drawTag(drawing, document, projection, item, scale.toDouble())
                is BimDimensionLine -> drawDimension(drawing, document, item, scale.toDouble(), warnings)
            }
            if (item.id.value in drawing.free) drawing.loose.addAll(first until drawing.items.size)
        }
    }

    /** Línea de cota con referencias, marcas a 45° y su medida en mm. */
    private fun drawDimension(
        drawing: Drawing, document: BimDocument, line: BimDimensionLine, scale: Double,
        warnings: MutableList<String>
    ) {
        val layout = BimDimensions.layout(document, line)
        if (layout.broken) {
            warnings += "Hay una cota sin su elemento; no se imprime."
            return
        }
        val (ux, uy) = BimDimensions.direction(line, layout.from, layout.to)
        drawing.line(layout.lineFrom, layout.lineTo, PEN_FINE)
        drawing.line(layout.from, layout.lineFrom, PEN_HATCH)
        drawing.line(layout.to, layout.lineTo, PEN_HATCH)
        val tick = 1.2 * scale
        listOf(layout.lineFrom, layout.lineTo).forEach { p ->
            drawing.line(
                BimPoint2(p.xMm - (ux - uy) * tick / 2, p.yMm - (uy + ux) * tick / 2),
                BimPoint2(p.xMm + (ux - uy) * tick / 2, p.yMm + (uy + ux) * tick / 2), PEN_CARPENTRY
            )
        }
        val away = 1.8 * scale
        drawing.add(
            BimSheetText(
                BimPoint2(
                    (layout.lineFrom.xMm + layout.lineTo.xMm) / 2 - uy * away,
                    (layout.lineFrom.yMm + layout.lineTo.yMm) / 2 + ux * away
                ),
                Math.round(layout.valueMm).toString(), 2.5, true
            )
        )
    }

    /** Elementos de la planta que ya llevan etiqueta de la clase [target]. */
    private fun tagged(projection: BimPlanProjection, target: BimTagTarget): Set<String> =
        projection.drafting.filterIsInstance<BimTag>()
            .filter { it.target == target && it.levelId == projection.levelId }.map { it.targetId }.toSet()

    /** Una etiqueta con su recuadro y, si la lleva, la línea hasta el elemento. */
    private fun drawTag(
        drawing: Drawing, document: BimDocument, projection: BimPlanProjection, tag: BimTag, scale: Double
    ) {
        val anchor = BimTags.anchor(document, tag.target, tag.targetId) ?: return
        val at = BimTags.position(document, tag) ?: return
        val faces = if (tag.target != BimTagTarget.ROOM) emptyList() else BimRoomGeometry.faces(
            projection.wallRegions, projection.drafting.filterIsInstance<BimRoomSeparator>()
        )
        val lines = BimTags.lines(document, tag, faces)
        if (tag.leader && anchor.distanceTo(at) > TAG_RADIUS_MM * scale) {
            val cut = 1.0 - TAG_RADIUS_MM * scale / anchor.distanceTo(at)
            drawing.line(
                anchor,
                BimPoint2(anchor.xMm + (at.xMm - anchor.xMm) * cut, anchor.yMm + (at.yMm - anchor.yMm) * cut),
                PEN_FINE
            )
            drawing.add(BimSheetArc(anchor, 0.5 * scale, 0.0, 360.0, PEN_FINE))
        }
        val r = TAG_RADIUS_MM * scale
        val wide = maxOf(r, (lines.first().length + 1) * 0.9 * scale)
        when (BimTags.shape(document, tag)) {
            BimTagShape.CIRCLE -> drawing.add(BimSheetArc(at, wide, 0.0, 360.0, PEN_FINE))
            BimTagShape.HEXAGON -> drawing.path(
                listOf(listOf(
                    BimPoint2(at.xMm - wide, at.yMm + r), BimPoint2(at.xMm + wide, at.yMm + r),
                    BimPoint2(at.xMm + wide + r / 2, at.yMm), BimPoint2(at.xMm + wide, at.yMm - r),
                    BimPoint2(at.xMm - wide, at.yMm - r), BimPoint2(at.xMm - wide - r / 2, at.yMm)
                )),
                true, pen = PEN_FINE
            )
            BimTagShape.BOX -> drawing.path(
                listOf(listOf(
                    BimPoint2(at.xMm - wide, at.yMm - r), BimPoint2(at.xMm + wide, at.yMm - r),
                    BimPoint2(at.xMm + wide, at.yMm + r), BimPoint2(at.xMm - wide, at.yMm + r)
                )),
                true, pen = PEN_FINE
            )
            BimTagShape.NONE -> Unit
        }
        if (tag.target == BimTagTarget.ROOM) {
            drawing.add(BimSheetText(at, lines.first(), 3.5, true))
            lines.getOrNull(1)?.let { drawing.add(BimSheetText(at, "\n$it", 2.8, true)) }
        } else drawing.add(BimSheetText(at, lines.first(), 2.5, true, dropMm = 0.9))
    }

    private fun drawRooms(
        drawing: Drawing, document: BimDocument, projection: BimPlanProjection, warnings: MutableList<String>,
        hidden: Set<String>
    ) {
        val moved = tagged(projection, BimTagTarget.ROOM)
        val rooms = document.spaces().filter {
            it.levelId == projection.levelId && it.location != null && it.id.value !in hidden && it.id.value !in moved
        }
        if (rooms.isEmpty()) return
        val faces = BimRoomGeometry.faces(
            projection.wallRegions, projection.drafting.filterIsInstance<BimRoomSeparator>()
        )
        val labelled = HashSet<BimRoomFace>()
        rooms.sortedBy { it.name.lowercase() }.forEach { room ->
            val face = BimRoomGeometry.faceAt(faces, room.location!!)
            if (face == null) {
                warnings += "«" + room.name + "» está sin cerrar y no se imprime."
            } else if (!labelled.add(face)) {
                warnings += "«" + room.name + "» comparte zona con otro recinto y no se imprime."
            } else {
                val area = String.format(Locale.US, "%.2f", face.areaMm2 / 1e6).replace('.', ',') + " m²"
                drawing.add(BimSheetText(face.interiorPoint, room.name, 3.5, true))
                // La segunda línea se separa en papel al maquetar.
                drawing.add(BimSheetText(face.interiorPoint, "\n$area", 2.8, true))
            }
        }
    }

    /** Pasa los dibujos de mm de modelo a mm de papel, centrados, y añade marco y rótulo. */
    private fun layOut(
        document: BimDocument, levelId: BimLevelId, model: List<BimSheetItem>,
        settings: BimPlanSettings, title: String, warnings: MutableList<String>, zone: BimPrintZone?,
        titleBlock: BimTitleBlock, table: SheetTable?, rotation: Double, heading: String
    ): BimPlanSheet {
        val caption = if (titleBlock.hasText) TITLE_CAPTION else CAPTION
        val reserved = if (table == null) 0.0 else table.width + 2.0
        val scale = settings.scale.toDouble()
        val points = model.flatMap { item ->
            when (item) {
                is BimSheetPath -> if (item.penMm == null) emptyList() else item.rings.flatten()
                is BimSheetArc -> listOf(
                    BimPoint2(item.center.xMm - item.radiusMm, item.center.yMm),
                    BimPoint2(item.center.xMm + item.radiusMm, item.center.yMm),
                    BimPoint2(item.center.xMm, item.center.yMm - item.radiusMm),
                    BimPoint2(item.center.xMm, item.center.yMm + item.radiusMm)
                ).takeIf { abs(item.sweepDegrees) >= 360.0 }.orEmpty()
                is BimSheetText -> listOf(item.anchor)
                is BimSheetHatch -> emptyList()
            }
        }
        val minX = zone?.minXmm ?: points.minOfOrNull { it.xMm } ?: 0.0
        val maxX = zone?.maxXmm ?: points.maxOfOrNull { it.xMm } ?: 0.0
        val minY = zone?.minYmm ?: points.minOfOrNull { it.yMm } ?: 0.0
        val maxY = zone?.maxYmm ?: points.maxOfOrNull { it.yMm } ?: 0.0
        val wide = (maxX - minX) / scale
        val high = (maxY - minY) / scale

        fun fitsIn(width: Double, height: Double) =
            wide <= width - MARGIN_BINDING - MARGIN - reserved - 4.0 && high <= height - 2 * MARGIN - caption - 4.0
        val paper = settings.paper
        val preferred = if (wide > high) paper.heightMm to paper.widthMm else paper.widthMm to paper.heightMm
        val turned = preferred.second to preferred.first
        val (width, height) =
            if (!fitsIn(preferred.first, preferred.second) && fitsIn(turned.first, turned.second)) turned
            else preferred
        val fits = fitsIn(width, height)
        if (!fits) warnings += "La planta no cabe en " + paper.name + " a 1:" + settings.scale +
            ". Elige un papel mayor o una escala más pequeña."

        val left = MARGIN_BINDING
        val top = MARGIN
        val right = width - MARGIN
        val bottom = height - MARGIN
        val drawingRight = right - reserved
        val centerX = (left + drawingRight) / 2.0
        val centerY = (top + bottom - caption) / 2.0
        fun paperPoint(p: BimPoint2) = BimPoint2(
            centerX + (p.xMm - (minX + maxX) / 2.0) / scale,
            centerY - (p.yMm - (minY + maxY) / 2.0) / scale
        )
        fun rings(source: List<List<BimPoint2>>) = source.map { ring -> ring.map(::paperPoint) }
        val items = model.map { item ->
            when (item) {
                is BimSheetPath -> item.copy(rings = rings(item.rings))
                is BimSheetHatch -> item.copy(rings = rings(item.rings))
                is BimSheetArc -> item.copy(center = paperPoint(item.center), radiusMm = item.radiusMm / scale)
                is BimSheetText -> {
                    val anchor = paperPoint(item.anchor)
                    if (item.text.startsWith("\n")) {
                        item.copy(anchor = BimPoint2(anchor.xMm, anchor.yMm + 4.0), text = item.text.drop(1))
                    } else item.copy(anchor = BimPoint2(anchor.xMm, anchor.yMm + item.dropMm))
                }
            }
        }

        fun box(x0: Double, y0: Double, x1: Double, y1: Double) =
            listOf(listOf(BimPoint2(x0, y0), BimPoint2(x1, y0), BimPoint2(x1, y1), BimPoint2(x0, y1)))
        val frame = ArrayList<BimSheetItem>()
        frame += BimSheetPath(box(left, top, right, bottom), true, penMm = 0.35)
        frame += BimSheetPath(
            listOf(listOf(BimPoint2(left, bottom - caption), BimPoint2(right, bottom - caption))), false,
            penMm = 0.35
        )
        val levelName = document.level(levelId)?.name.orEmpty()
        val description = "$heading · $levelName · Escala 1:${settings.scale} · ${paper.name}"
        if (!titleBlock.hasText) {
            frame += BimSheetText(BimPoint2(left + 3.0, bottom - 8.0), title, 3.5, false)
            frame += BimSheetText(BimPoint2(left + 3.0, bottom - 3.0), description, 2.8, false)
        } else {
            fun joined(vararg parts: Pair<String, String>) = parts.filter { it.second.isNotBlank() }
                .joinToString(" · ") { (label, value) -> if (label.isEmpty()) value else "$label: $value" }
            listOf(
                titleBlock.project.ifBlank { title } to 3.5,
                joined("Situación" to titleBlock.location, "Promotor" to titleBlock.client) to 2.5,
                "$title · $description" to 2.5,
                joined("Autor" to titleBlock.author, "Plano" to titleBlock.number, "Fecha" to titleBlock.date) to 2.5
            ).filter { it.first.isNotEmpty() }.forEachIndexed { index, (text, size) ->
                // Un texto largo se reduce hasta caber junto a la escala gráfica; no se corta.
                val room = right - left - SCALE_BAR_MM - 18.0
                frame += BimSheetText(
                    BimPoint2(left + 3.0, bottom - caption + 6.0 + index * 5.0), text,
                    minOf(size, room / (text.length * 0.6)), false
                )
            }
        }
        titleBlock.northDegrees?.let {
            // El giro de la vista también gira el norte.
            frame += northArrow(BimPoint2(left + 14.0, top + 16.0), it + rotation)
        }
        if (table != null) frame += tableItems(table, right, top)
        frame += scaleBar(settings.scale, right - 6.0 - SCALE_BAR_MM, bottom - 7.0)
        val area = BimPoint2(left, top) to BimPoint2(drawingRight, bottom - caption)
        // Con zona, fuera de su rectángulo no se dibuja nada.
        val clip = if (zone == null) area else {
            val corner = paperPoint(BimPoint2(zone.minXmm, zone.maxYmm))
            val opposite = paperPoint(BimPoint2(zone.maxXmm, zone.minYmm))
            BimPoint2(maxOf(left, corner.xMm), maxOf(top, corner.yMm)) to
                BimPoint2(minOf(drawingRight, opposite.xMm), minOf(bottom - caption, opposite.yMm))
        }
        return BimPlanSheet(
            width, height, clip, items, frame, fits, warnings, scale,
            BimPoint2(centerX, centerY), BimPoint2((minX + maxX) / 2.0, (minY + maxY) / 2.0)
        )
    }
}
