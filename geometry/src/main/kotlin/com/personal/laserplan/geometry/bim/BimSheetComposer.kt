package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimSectionGeometry
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToLong
import kotlin.math.sqrt

/** Dibujo de una vista a su escala, en mm de papel desde su esquina superior izquierda. */
data class BimViewContent(
    val items: List<BimSheetItem>,
    val widthMm: Double,
    val heightMm: Double,
    val warnings: List<String> = emptyList(),
    /** Punto de la vista, en mm de modelo ya girados, que cae en la esquina superior izquierda. */
    val origin: BimPoint2 = BimPoint2(0.0, 0.0),
    /** Cotas y textos de una vista de zona: se dibujan aunque salgan de ella. */
    val loose: List<BimSheetItem> = emptyList(),
    /** Parte del dibujo a la que se recorta [items]; nulo si no se recorta. */
    val clip: BimPaperBox? = null
)

/** Rectángulo en el papel. */
data class BimPaperBox(val xMm: Double, val yMm: Double, val widthMm: Double, val heightMm: Double) {
    val rightMm: Double get() = xMm + widthMm
    val bottomMm: Double get() = yMm + heightMm

    fun contains(point: BimPoint2): Boolean = point.xMm in xMm..rightMm && point.yMm in yMm..bottomMm

    fun overlaps(other: BimPaperBox): Boolean =
        xMm < other.rightMm && other.xMm < rightMm && yMm < other.bottomMm && other.yMm < bottomMm
}

/**
 * Monta las láminas: genera el dibujo de cada vista a su escala y lo coloca. Mover
 * una vista solo vuelve a colocar el dibujo ya hecho.
 */
object BimSheetComposer {
    const val MARGIN_BINDING_MM = 20.0
    const val MARGIN_MM = 10.0
    /** Sitio bajo cada vista para su título, la escala gráfica y el norte. */
    const val TITLE_MM = 13.0
    /** Ancho que ocupa como poco ese rótulo en una vista dibujada a escala. */
    const val STRIP_MM = 66.0
    const val BLOCK_WIDTH_MM = 110.0
    const val BLOCK_HEIGHT_MM = 30.0
    private const val PADDING_MM = 6.0
    private const val LINE_MM = 6.5
    private const val PEN_ROOF = 0.3
    private const val PEN_ARROW = 0.13
    private const val PEN_SEEN = 0.18
    private const val PEN_CUT_MARK = 0.5
    private const val PEN_GROUND = 0.7
    private const val CUT_FILL = -0x666667
    private const val SITE_BUILDING = -0x222223
    private const val WHITE = -0x1

    fun content(
        document: BimDocument, view: BimDrawingView, projection: BimPlanProjection?, cutHeightMm: Double,
        scene: BimScene? = null,
        /** Cotas y textos que son de alguna vista. */
        owned: Set<String> = emptySet(),
        /** Ver [BimSheetSet.textScales]. */
        textScales: Map<String, Int> = emptyMap(),
        /** Secciones que se marcan en las plantas. */
        sections: List<BimDrawingView> = emptyList()
    ): BimViewContent {
        if (view.kind == BimViewKind.SPATIAL) return placeholder("Las vistas 3D no se colocan en láminas.")
        if (view.kind.isVertical) return vertical(document, view, scene ?: BimSceneBuilder.build(document))
        if (view.kind == BimViewKind.SITE) return site(document, view, scene ?: BimSceneBuilder.build(document))
        if (document.level(BimLevelId(view.levelId)) == null) {
            return placeholder("La planta de esta vista ya no existe.")
        }
        if (view.kind.isTable) {
            return BimPlanSheetBuilder.schedule(
                document, view.kind == BimViewKind.COLUMNS, BimLevelId(view.levelId)
            ) ?: placeholder(
                if (view.kind == BimViewKind.COLUMNS) "No hay pilares." else "No hay puertas ni ventanas."
            )
        }
        if (view.kind == BimViewKind.ROOF) return roof(document, view, scene ?: BimSceneBuilder.build(document))
        if (projection == null) return placeholder("No se ha podido calcular la planta.")
        val kind = when (view.kind) {
            BimViewKind.FOUNDATION -> BimPlanKind.FOUNDATION
            BimViewKind.STRUCTURE -> BimPlanKind.STRUCTURE
            else -> BimPlanKind.ARCHITECTURE
        }
        val settings = BimPlanSettings(
            BimPaper.A1, view.scale, view.detail == BimViewDetail.HIGH, view.tags, false, view.detail, true, textScales
        )
        val hidden = view.hidden(document)
        val shown = projection.copy(drafting = projection.drafting.filter {
            (it !is BimDimensionLine && it !is BimDraftingText) || (view.showsNote(it.id.value, owned) &&
                // La cota de algo oculto se oculta con ello.
                (it !is BimDimensionLine || listOf(it.from, it.to).none { anchor ->
                    BimViewPick.anchorHidden(document, anchor, hidden)
                }))
        })
        val sheet = BimPlanSheetBuilder.build(
            document, shown, settings, cutHeightMm, view.name,
            BimPrintView(view.name, settings, view.hiddenCategories, view.zone, hidden, view.rotationDegrees),
            BimTitleBlock(), kind, if (view.zone == null) emptySet() else view.draftingIds
        )
        // Una planta sin muros (un sótano solo con pilares, la cimentación) no es un fallo.
        val withWalls = view.kind != BimViewKind.FOUNDATION &&
            document.walls().any { it.levelId.value == view.levelId }
        val warnings = sheet.warnings.filterNot {
            it.startsWith("La planta no cabe") || (!withWalls && it.startsWith("No hay muros"))
        }
        fun paper(p: BimPoint2) = BimPoint2(
            sheet.paperCenter.xMm + (p.xMm - sheet.modelCenter.xMm) / sheet.scale,
            sheet.paperCenter.yMm - (p.yMm - sheet.modelCenter.yMm) / sheet.scale
        )
        val marks = if (view.kind != BimViewKind.ARCHITECTURE) emptyList() else
            sections.mapNotNull { other -> other.section?.let { other.name to it } }.flatMap { (name, line) ->
                sectionMark(name, line, view) { p -> paper(BimPrintView.turned(p, -view.rotationDegrees)) }
            }
        val zone = view.zone
            ?: return framed(sheet.items + marks, warnings) { x, y -> sheet.toView(BimPoint2(x, y)) }
        val from = paper(BimPoint2(zone.minXmm, zone.maxYmm))
        val to = paper(BimPoint2(zone.maxXmm, zone.minYmm))
        // La vista ocupa su zona y lo que las cotas y textos propios sobresalgan de ella.
        val loose = sheet.items.filterIndexed { index, _ -> index in sheet.loose }
        val items = sheet.items.filterIndexed { index, _ -> index !in sheet.loose } + marks
        val out = bounds(loose)
        val left = minOf(from.xMm, out.minOfOrNull { it.xMm - PADDING_MM } ?: from.xMm)
        val top = minOf(from.yMm, out.minOfOrNull { it.yMm - PADDING_MM } ?: from.yMm)
        val right = maxOf(to.xMm, out.maxOfOrNull { it.xMm + PADDING_MM } ?: to.xMm)
        val bottom = maxOf(to.yMm, out.maxOfOrNull { it.yMm + PADDING_MM } ?: to.yMm)
        return BimViewContent(
            items.map { shifted(it, -left, -top) }, right - left, bottom - top, warnings,
            BimPoint2(
                zone.minXmm + (left - from.xMm) * view.scale, zone.maxYmm - (top - from.yMm) * view.scale
            ),
            loose.map { shifted(it, -left, -top) },
            BimPaperBox(from.xMm - left, from.yMm - top, to.xMm - from.xMm, to.yMm - from.yMm)
        )
    }

    /** Las capas que se pintan en una lámina: marco y cajetín, y después cada vista. */
    fun compose(
        set: BimSheetSet, sheet: BimSheet, contents: Map<String, BimViewContent>,
        titleBlock: BimTitleBlock, project: String
    ): List<BimPlanSheet> {
        val whole = BimPoint2(0.0, 0.0) to BimPoint2(sheet.widthMm, sheet.heightMm)
        val index = set.sheets.indexOfFirst { it.id == sheet.id }
        val layers = mutableListOf(
            BimPlanSheet(
                sheet.widthMm, sheet.heightMm, whole, emptyList(),
                frame(sheet, titleBlock, project, "${index + 1}/${set.sheets.size}"), true, emptyList()
            )
        )
        val blockHeight = blockHeight(sheet, titleBlock, project)
        val block = BimPaperBox(
            sheet.widthMm - MARGIN_MM - BLOCK_WIDTH_MM, sheet.heightMm - MARGIN_MM - blockHeight,
            BLOCK_WIDTH_MM, blockHeight
        )
        // Lo que ocupa cada vista ya puesta, sin el margen en blanco de su dibujo.
        val used = ArrayList<Pair<String, BimPaperBox>>()
        sheet.placements.forEach { placement ->
            val view = set.view(placement.viewId) ?: return@forEach
            val content = contents[view.id] ?: return@forEach
            val box = BimPaperBox(placement.xMm, placement.yMm, content.widthMm, content.heightMm)
            val name = if (view.kind.isTable) view.name else "${view.name} · E 1:${view.scale}"
            val title = ArrayList<BimSheetItem>()
            title += BimSheetText(BimPoint2(box.xMm, box.bottomMm + 4.5), name, 3.5, false)
            var strip = name.length * 3.5 * 0.55
            if (!view.kind.isTable) {
                title += BimPlanSheetBuilder.scaleBar(view.scale, box.xMm + 2.0, box.bottomMm + 9.5)
                strip = maxOf(strip, STRIP_MM)
                titleBlock.northDegrees?.let {
                    // A la derecha de la escala y del nombre; el giro de la vista también gira el norte.
                    title += BimPlanSheetBuilder.northArrow(
                        BimPoint2(box.xMm + strip + 4.0, box.bottomMm + 8.0), it + view.rotationDegrees, 3.5
                    )
                    strip += 10.0
                }
            }
            val fits = box.xMm >= MARGIN_BINDING_MM && box.yMm >= MARGIN_MM &&
                maxOf(box.rightMm, box.xMm + strip) <= sheet.widthMm - MARGIN_MM &&
                box.bottomMm + TITLE_MM <= sheet.heightMm - MARGIN_MM
            val inset = if (view.kind.isTable) 0.5 else PADDING_MM / 2
            val taken = BimPaperBox(
                box.xMm + inset, box.yMm + inset, maxOf(box.widthMm - 2 * inset, strip - inset),
                box.heightMm + TITLE_MM - inset
            )
            val overlaps = used.filter { it.second.overlaps(taken) }
                .map { "«${view.name}» se superpone con «${it.first}»." } +
                listOfNotNull(if (block.overlaps(taken)) "«${view.name}» tapa el cajetín." else null)
            used += view.name to taken
            val clip = content.clip ?: BimPaperBox(0.0, 0.0, content.widthMm, content.heightMm)
            layers += BimPlanSheet(
                sheet.widthMm, sheet.heightMm,
                BimPoint2(box.xMm + clip.xMm, box.yMm + clip.yMm) to
                    BimPoint2(box.xMm + clip.rightMm, box.yMm + clip.bottomMm),
                content.items.map { shifted(it, box.xMm, box.yMm) },
                title + content.loose.map { shifted(it, box.xMm, box.yMm) }, fits, content.warnings + overlaps,
                view.scale.toDouble()
            )
        }
        return layers
    }

    /** Lo que se vería mal al imprimir todas las láminas; vacío si no hay nada que avisar. */
    fun problems(
        set: BimSheetSet, contents: Map<String, BimViewContent>, titleBlock: BimTitleBlock
    ): List<String> = set.sheets.flatMap { sheet ->
        val placed = sheet.placements.mapNotNull { set.view(it.viewId) }.filter { it.id in contents }
        compose(set, sheet, contents, titleBlock, "").drop(1).zip(placed).flatMap { (layer, view) ->
            (layer.warnings + listOfNotNull(if (layer.fits) null else "se sale del papel."))
                .map {
                    if (it.startsWith("«${view.name}»")) "${sheet.name}: $it" else "${sheet.name}, «${view.name}»: $it"
                }
        }
    }.distinct()

    /** Primer hueco libre para un dibujo de ese tamaño; si no lo hay, arriba a la izquierda. */
    fun freeSpot(
        sheet: BimSheet, taken: List<BimPaperBox>, widthMm: Double, heightMm: Double,
        blockHeightMm: Double = BLOCK_HEIGHT_MM
    ): BimPoint2 {
        val left = MARGIN_BINDING_MM + 5.0
        val top = MARGIN_MM + 5.0
        val occupied = taken.map { it.copy(heightMm = it.heightMm + TITLE_MM) } + BimPaperBox(
            sheet.widthMm - MARGIN_MM - BLOCK_WIDTH_MM, sheet.heightMm - MARGIN_MM - blockHeightMm,
            BLOCK_WIDTH_MM, blockHeightMm
        )
        val xs = (listOf(left) + occupied.map { it.rightMm + 5.0 }).sorted()
        val ys = (listOf(top) + occupied.map { it.bottomMm + 5.0 }).sorted()
        ys.forEach { y ->
            xs.forEach { x ->
                val box = BimPaperBox(x, y, maxOf(widthMm, STRIP_MM), heightMm + TITLE_MM)
                if (box.rightMm <= sheet.widthMm - MARGIN_MM && box.bottomMm <= sheet.heightMm - MARGIN_MM &&
                    occupied.none(box::overlaps)
                ) return BimPoint2(x, y)
            }
        }
        return BimPoint2(left, top)
    }

    /** Ajusta una vista que se arrastra a los bordes y centros de las demás, para alinearlas. */
    fun snapped(box: BimPaperBox, others: List<BimPaperBox>, toleranceMm: Double): BimPoint2 {
        fun offset(mine: List<Double>, theirs: List<Double>): Double =
            mine.flatMap { a -> theirs.map { it - a } }.filter { abs(it) <= toleranceMm }
                .minByOrNull { abs(it) } ?: 0.0
        val dx = offset(
            listOf(box.xMm, box.xMm + box.widthMm / 2, box.rightMm),
            others.flatMap { listOf(it.xMm, it.xMm + it.widthMm / 2, it.rightMm) }
        )
        val dy = offset(
            listOf(box.yMm, box.yMm + box.heightMm / 2, box.bottomMm),
            others.flatMap { listOf(it.yMm, it.yMm + it.heightMm / 2, it.bottomMm) }
        )
        return BimPoint2(box.xMm + dx, box.yMm + dy)
    }

    /** La línea de una sección en planta, con sus flechas y su letra. */
    private fun sectionMark(
        name: String, line: BimSectionLine, view: BimDrawingView, paper: (BimPoint2) -> BimPoint2
    ): List<BimSheetItem> {
        val from = paper(line.from)
        val to = paper(line.to)
        val look = line.look()
        val tip = paper(BimPoint2(line.from.xMm + look.xMm * view.scale, line.from.yMm + look.yMm * view.scale))
        val dx = tip.xMm - from.xMm
        val dy = tip.yMm - from.yMm
        val letter = name.removePrefix("Sección ")
        val items = arrayListOf<BimSheetItem>(
            BimSheetPath(listOf(listOf(from, to)), false, penMm = PEN_ROOF, dashed = true)
        )
        // El vector (dx, dy) mide 1 mm de papel hacia donde se mira.
        listOf(from, to).forEach { end ->
            val head = BimPoint2(end.xMm + dx * 4.0, end.yMm + dy * 4.0)
            items += BimSheetPath(listOf(listOf(end, head)), false, penMm = PEN_CUT_MARK)
            items += BimSheetPath(
                listOf(
                    listOf(
                        BimPoint2(head.xMm - dx * 1.6 - dy, head.yMm - dy * 1.6 + dx), head,
                        BimPoint2(head.xMm - dx * 1.6 + dy, head.yMm - dy * 1.6 - dx)
                    )
                ), false, penMm = PEN_CUT_MARK
            )
            items += BimSheetText(BimPoint2(head.xMm + dx * 3.0, head.yMm + dy * 3.0 + 1.2), letter, 3.5, true)
        }
        return items
    }

    /** Emplazamiento: parcela con sus lados, huella del edificio y curvas de nivel. */
    private fun site(document: BimDocument, view: BimDrawingView, scene: BimScene): BimViewContent {
        val site = document.site
        val hidden = view.hidden(document)
        val terrain = if (BimVisibility.TERRAIN_ID in hidden) emptyList() else site.terrain
        if (site.parcel.isEmpty() && terrain.isEmpty()) {
            return placeholder("Define la parcela o el terreno en «Emplazamiento».")
        }
        fun paper(p: BimPoint2): BimPoint2 {
            val turned = BimPrintView.turned(p, -view.rotationDegrees)
            return BimPoint2(turned.xMm / view.scale, -turned.yMm / view.scale)
        }
        val items = ArrayList<BimSheetItem>()
        if (terrain.isNotEmpty()) {
            val range = terrain.maxOf { it.zMm } - terrain.minOf { it.zMm }
            val interval = if (range > 30_000.0) 5_000.0 else if (range > 3_000.0) 1_000.0 else 500.0
            val contours = BimTerrainSurface.of(terrain).contours(interval)
            contours.forEach {
                items += BimSheetPath(listOf(listOf(paper(it.from), paper(it.to))), false, penMm = PEN_ARROW)
            }
            // Una etiqueta por altura, en su tramo más largo.
            contours.groupBy { it.zMm }.forEach { (z, segments) ->
                val longest = segments.maxByOrNull { it.from.distanceTo(it.to) }!!
                val a = paper(longest.from)
                val b = paper(longest.to)
                items += BimSheetText(
                    BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0), BimFloors.label(z), 2.0, true
                )
            }
        }
        val footprint = scene.meshes.filter {
            it.elementId !in hidden && BimFoundationIds.parse(it.elementId) == null
        }.flatMap { mesh ->
            mesh.triangles.chunked(3).mapNotNull { (a, b, c) ->
                val twice = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                if (twice <= 1.0) null else listOf(a, b, c).map { BimPoint2(it.xMm, it.yMm) }
            }
        }
        BimSectionGeometry.union(footprint).forEach { rings ->
            items += BimSheetPath(rings.map { ring -> ring.map(::paper) }, true, SITE_BUILDING, PEN_ROOF)
        }
        if (site.parcel.isNotEmpty()) {
            val ring = site.parcel.map(::paper)
            items += BimSheetPath(listOf(ring + ring.first()), false, penMm = PEN_CUT_MARK)
            val middle = BimPoint2(
                (ring.minOf { it.xMm } + ring.maxOf { it.xMm }) / 2.0,
                (ring.minOf { it.yMm } + ring.maxOf { it.yMm }) / 2.0
            )
            site.parcelSides().forEach { (from, to) ->
                val a = paper(from)
                val b = paper(to)
                // Los lados demasiado cortos en el papel se quedan sin rótulo.
                if (a.distanceTo(b) >= 8.0) {
                    var x = (a.xMm + b.xMm) / 2.0
                    var y = (a.yMm + b.yMm) / 2.0
                    val away = hypot(x - middle.xMm, y - middle.yMm)
                    if (away > 0.0) {
                        x += (x - middle.xMm) / away * 3.0
                        y += (y - middle.yMm) / away * 3.0
                    }
                    items += BimSheetText(BimPoint2(x, y), "%.2f".format(from.distanceTo(to) / 1000.0), 2.0, true)
                }
            }
            items += BimSheetText(
                BimPoint2(middle.xMm, ring.maxOf { it.yMm } + 9.0),
                "Parcela ${"%.2f".format(site.parcelAreaM2())} m²" +
                    if (site.cadastralReference.isBlank()) "" else " · ${site.cadastralReference}",
                3.0, true
            )
        }
        return framed(items, emptyList()) { fx, fy ->
            BimPrintView.turned(BimPoint2(fx * view.scale, -fy * view.scale), view.rotationDegrees)
        }
    }

    /** Sección o alzado, con las líneas de nivel y la cadena de cotas de altura. */
    private fun vertical(document: BimDocument, view: BimDrawingView, scene: BimScene): BimViewContent {
        val hidden = view.hidden(document)
        val drawing = if (view.kind == BimViewKind.SECTION) {
            BimElevationBuilder.section(scene, view.section!!, hidden)
        } else BimElevationBuilder.elevation(scene, view.rotationDegrees, hidden)
        if (drawing.seen.isEmpty() && drawing.cut.isEmpty() && drawing.buried.isEmpty()) return placeholder("No hay nada que dibujar.")
        fun paper(p: BimPoint2) = BimPoint2(p.xMm / view.scale, -p.yMm / view.scale)
        fun rings(piece: BimElevationPiece) = piece.rings.map { ring -> ring.map(::paper) }
        val items = ArrayList<BimSheetItem>()
        drawing.seen.forEach { items += BimSheetPath(rings(it), true, WHITE, PEN_SEEN) }
        drawing.buried.forEach { items += BimSheetPath(rings(it), true, penMm = PEN_ARROW, dashed = true) }
        drawing.cut.forEach { piece ->
            items += BimSheetPath(rings(piece), true, CUT_FILL, PEN_CUT_MARK)
            slabLayers(document, piece).forEach { (a, b) ->
                items += BimSheetPath(listOf(listOf(paper(a), paper(b))), false, penMm = PEN_ARROW)
            }
        }
        val points = (drawing.seen + drawing.cut + drawing.buried).flatMap { it.rings.first() }
        val left = points.minOf { it.xMm } / view.scale
        val right = points.maxOf { it.xMm } / view.scale
        drawing.ground.forEach { (a, b) ->
            items += BimSheetPath(listOf(listOf(paper(a), paper(b))), false, penMm = PEN_GROUND)
        }
        // Sin terreno, la línea de suelo de un alzado es la cota 0,00.
        if (view.kind == BimViewKind.ELEVATION && drawing.ground.isEmpty()) {
            items += BimSheetPath(
                listOf(listOf(BimPoint2(left - 4.0, 0.0), BimPoint2(right + 4.0, 0.0))), false, penMm = PEN_GROUND
            )
        }
        val levels = BimFloors.table(document).sortedBy { it.finishedMm }
        var lastText = Double.POSITIVE_INFINITY
        levels.forEach { row ->
            val y = -row.finishedMm / view.scale
            items += BimSheetPath(
                listOf(listOf(BimPoint2(left - 8.0, y), BimPoint2(right + 6.0, y))), false,
                penMm = PEN_ARROW, dashed = true
            )
            // Dos niveles muy juntos no escriben sus cotas uno encima de otro.
            val textY = minOf(y - 0.8, lastText - 6.0)
            lastText = textY
            items += BimSheetText(
                BimPoint2(right + 8.0, textY), "${BimFloors.label(row.finishedMm)} ${row.name}", 2.5, false
            )
            val structure = row.structureMm.filter { it != row.finishedMm }
            if (structure.isNotEmpty()) {
                items += BimSheetText(
                    BimPoint2(right + 8.0, textY + 3.0),
                    "estructura " + structure.joinToString(" / ", transform = BimFloors::label), 2.0, false
                )
            }
        }
        val x = left - 8.0
        levels.map { it.finishedMm }.distinct().zipWithNext().forEach { (low, high) ->
            val y0 = -low / view.scale
            val y1 = -high / view.scale
            items += BimSheetPath(listOf(listOf(BimPoint2(x, y0), BimPoint2(x, y1))), false, penMm = PEN_ARROW)
            listOf(y0, y1).forEach { y ->
                items += BimSheetPath(
                    listOf(listOf(BimPoint2(x - 1.0, y + 1.0), BimPoint2(x + 1.0, y - 1.0))), false, penMm = PEN_ROOF
                )
            }
            items += BimSheetText(
                BimPoint2(x - 5.0, (y0 + y1) / 2 + 0.9), BimFloors.label(high - low).drop(1), 2.5, true
            )
        }
        return framed(items, emptyList()) { fx, fy -> BimPoint2(fx * view.scale, -fy * view.scale) }
    }

    /** Separación entre las capas de un forjado cortado. */
    private fun slabLayers(document: BimDocument, piece: BimElevationPiece): List<Pair<BimPoint2, BimPoint2>> {
        val slab = document.slabs().firstOrNull { it.id.value == piece.elementId } ?: return emptyList()
        val layers = slab.typeId?.let(document::slabType)?.layers.orEmpty()
        var height = (document.level(slab.levelId)?.elevationMm ?: return emptyList()) + slab.topOffsetMm
        return layers.dropLast(1).flatMap { layer ->
            height -= layer.thicknessMm
            val crossings = piece.rings.flatMap { ring ->
                ring.indices.mapNotNull { i ->
                    val a = ring[i]
                    val b = ring[(i + 1) % ring.size]
                    if ((a.yMm > height) == (b.yMm > height)) null
                    else a.xMm + (b.xMm - a.xMm) * (height - a.yMm) / (b.yMm - a.yMm)
                }
            }.sorted()
            crossings.chunked(2).filter { it.size == 2 }
                .map { BimPoint2(it[0], height) to BimPoint2(it[1], height) }
        }
    }

    private fun placeholder(warning: String) = BimViewContent(
        listOf(BimSheetText(BimPoint2(30.0, 15.0), warning, 3.0, true)), 60.0, 30.0, listOf(warning)
    )

    /** Recorta al contenido, con un margen para textos y cotas del borde. */
    private fun framed(
        items: List<BimSheetItem>, warnings: List<String>, viewAt: (Double, Double) -> BimPoint2
    ): BimViewContent {
        val points = bounds(items)
        if (points.isEmpty()) return placeholder(warnings.firstOrNull() ?: "No hay nada que dibujar.")
        val left = points.minOf { it.xMm } - PADDING_MM
        val top = points.minOf { it.yMm } - PADDING_MM
        return BimViewContent(
            items.map { shifted(it, -left, -top) },
            points.maxOf { it.xMm } + PADDING_MM - left, points.maxOf { it.yMm } + PADDING_MM - top, warnings,
            viewAt(left, top)
        )
    }

    /** Puntos que ocupa el dibujo. */
    private fun bounds(items: List<BimSheetItem>): List<BimPoint2> = items.flatMap { item ->
        when (item) {
            is BimSheetPath -> item.rings.flatten()
            is BimSheetArc -> listOf(item.center)
            is BimSheetText -> {
                // Ancho aproximado, para no cortar los textos del borde.
                val wide = item.text.length * item.sizeMm * 0.55
                val from = if (item.centered) item.anchor.xMm - wide / 2 else item.anchor.xMm
                listOf(BimPoint2(from, item.anchor.yMm - item.sizeMm), BimPoint2(from + wide, item.anchor.yMm))
            }
            is BimSheetHatch -> item.rings.flatten()
        }
    }

    private fun shifted(item: BimSheetItem, dx: Double, dy: Double): BimSheetItem {
        fun move(p: BimPoint2) = BimPoint2(p.xMm + dx, p.yMm + dy)
        return when (item) {
            is BimSheetPath -> item.copy(rings = item.rings.map { ring -> ring.map(::move) })
            is BimSheetHatch -> item.copy(rings = item.rings.map { ring -> ring.map(::move) })
            is BimSheetArc -> item.copy(center = move(item.center))
            is BimSheetText -> item.copy(anchor = move(item.anchor))
        }
    }

    /** Las cubiertas vistas desde arriba, con la pendiente de cada faldón. */
    private fun roof(document: BimDocument, view: BimDrawingView, scene: BimScene): BimViewContent {
        val azoteas = document.slabs()
            .filter { slab -> slab.typeId?.let(document::slabType)?.use == BimSlabUse.ROOF }
            .map { it.id.value }.toSet()
        data class Face(val id: String, val nx: Long, val ny: Long, val offset: Long)
        val rings = LinkedHashMap<Face, MutableList<List<BimPoint2>>>()
        val heights = HashMap<Face, Double>()
        val slopes = HashMap<Face, Pair<Double, Double>>()
        val hidden = view.hidden(document)
        scene.meshes.filter {
            (it.kind == BimMeshKind.ROOF || it.elementId in azoteas) && it.elementId !in hidden
        }.forEach { mesh ->
            mesh.triangles.chunked(3).forEach { (a, b, c) ->
                val nx = (b.yMm - a.yMm) * (c.zMm - a.zMm) - (b.zMm - a.zMm) * (c.yMm - a.yMm)
                val ny = (b.zMm - a.zMm) * (c.xMm - a.xMm) - (b.xMm - a.xMm) * (c.zMm - a.zMm)
                val nz = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                val length = sqrt(nx * nx + ny * ny + nz * nz)
                if (length <= 0.0 || nz / length < 0.1) return@forEach
                val ux = nx / length
                val uy = ny / length
                val uz = nz / length
                val face = Face(
                    mesh.elementId, (ux * 1000).roundToLong(), (uy * 1000).roundToLong(),
                    ((ux * a.xMm + uy * a.yMm + uz * a.zMm) / 10.0).roundToLong()
                )
                rings.getOrPut(face) { ArrayList() } += listOf(a, b, c).map { BimPoint2(it.xMm, it.yMm) }
                heights[face] = maxOf(heights[face] ?: a.zMm, a.zMm, b.zMm, c.zMm)
                slopes[face] = ux / uz to uy / uz
            }
        }
        if (rings.isEmpty()) return placeholder("No hay cubiertas.")
        val items = ArrayList<BimSheetItem>()
        val labels = ArrayList<BimSheetItem>()
        fun paper(p: BimPoint2): BimPoint2 {
            val turned = BimPrintView.turned(p, -view.rotationDegrees)
            return BimPoint2(turned.xMm / view.scale, -turned.yMm / view.scale)
        }
        // De abajo arriba: lo alto tapa lo que queda debajo.
        rings.keys.sortedBy { heights.getValue(it) }.forEach { face ->
            BimSectionGeometry.union(rings.getValue(face)).forEach { piece ->
                items += BimSheetPath(piece.map { ring -> ring.map(::paper) }, true, WHITE, PEN_ROOF)
                val (sx, sy) = slopes.getValue(face)
                val percent = hypot(sx, sy) * 100.0
                val outer = piece.first().map(::paper)
                val wide = outer.maxOf { it.xMm } - outer.minOf { it.xMm }
                val high = outer.maxOf { it.yMm } - outer.minOf { it.yMm }
                if (percent >= 0.5 && minOf(wide, high) > 10.0) {
                    val centre = BimPoint2(outer.sumOf { it.xMm } / outer.size, outer.sumOf { it.yMm } / outer.size)
                    // La flecha apunta hacia donde corre el agua.
                    val down = paper(BimPoint2(sx, sy))
                    val size = hypot(down.xMm, down.yMm)
                    val dx = down.xMm / size
                    val dy = down.yMm / size
                    val tail = BimPoint2(centre.xMm - dx * 4.0, centre.yMm - dy * 4.0)
                    val tip = BimPoint2(centre.xMm + dx * 4.0, centre.yMm + dy * 4.0)
                    labels += BimSheetPath(listOf(listOf(tail, tip)), false, penMm = PEN_ARROW)
                    labels += BimSheetPath(
                        listOf(
                            listOf(
                                BimPoint2(tip.xMm - dx * 2.0 - dy, tip.yMm - dy * 2.0 + dx), tip,
                                BimPoint2(tip.xMm - dx * 2.0 + dy, tip.yMm - dy * 2.0 - dx)
                            )
                        ), false, penMm = PEN_ARROW
                    )
                    labels += BimSheetText(
                        BimPoint2(centre.xMm, centre.yMm - 3.0), "${percent.roundToLong()} %", 2.5, true
                    )
                }
            }
        }
        val all = items + labels
        val zone = view.zone ?: return framed(all, emptyList()) { x, y ->
            BimPoint2(x * view.scale, -y * view.scale)
        }
        val left = zone.minXmm / view.scale
        val top = -zone.maxYmm / view.scale
        return BimViewContent(
            all.map { shifted(it, -left, -top) },
            (zone.maxXmm - zone.minXmm) / view.scale, (zone.maxYmm - zone.minYmm) / view.scale,
            origin = BimPoint2(zone.minXmm, zone.maxYmm)
        )
    }

    private fun frame(sheet: BimSheet, block: BimTitleBlock, project: String, number: String): List<BimSheetItem> {
        val right = sheet.widthMm - MARGIN_MM
        val bottom = sheet.heightMm - MARGIN_MM
        fun box(x0: Double, y0: Double) = BimSheetPath(
            listOf(listOf(BimPoint2(x0, y0), BimPoint2(right, y0), BimPoint2(right, bottom), BimPoint2(x0, bottom))),
            true, penMm = 0.35
        )
        val x = right - BLOCK_WIDTH_MM
        val lines = blockLines(sheet, block, project, number)
        val y = bottom - height(lines.size)
        return listOf(box(MARGIN_BINDING_MM, MARGIN_MM), box(x, y)) + lines.mapIndexed { index, (text, size) ->
            BimSheetText(BimPoint2(x + 3.0, y + 7.0 + index * LINE_MM), text, size, false)
        }
    }

    /** Alto del cajetín: crece con los textos largos en vez de cortarlos. */
    fun blockHeight(sheet: BimSheet, block: BimTitleBlock, project: String): Double =
        height(blockLines(sheet, block, project, "00/00").size)

    private fun height(lines: Int) = maxOf(BLOCK_HEIGHT_MM, 10.0 + (lines - 1) * LINE_MM)

    private fun blockLines(
        sheet: BimSheet, block: BimTitleBlock, project: String, number: String
    ): List<Pair<String, Double>> {
        fun joined(vararg parts: Pair<String, String>) = parts.filter { it.second.isNotBlank() }
            .joinToString(" · ") { (label, value) -> if (label.isEmpty()) value else "$label: $value" }
        return listOf(
            block.project.ifBlank { project } to 3.5,
            joined("Situación" to block.location, "Promotor" to block.client) to 2.5,
            "${sheet.name} · ${sheet.paper.name}" to 3.0,
            joined("Autor" to block.author, "Fecha" to block.date, "Plano" to number) to 2.5
        ).filter { it.first.isNotEmpty() }.flatMap { (text, size) ->
            wrapped(text, ((BLOCK_WIDTH_MM - 6.0) / (size * 0.6)).toInt()).map { it to size }
        }
    }

    /** Reparte [text] en renglones de [width] letras como mucho, sin perder ninguna palabra. */
    private fun wrapped(text: String, width: Int): List<String> {
        val lines = ArrayList<String>()
        text.split(' ').flatMap { it.chunked(width) }.forEach { word ->
            val last = lines.lastOrNull()
            if (last != null && last.length + 1 + word.length <= width) lines[lines.lastIndex] = "$last $word"
            else lines += word
        }
        return lines
    }
}
