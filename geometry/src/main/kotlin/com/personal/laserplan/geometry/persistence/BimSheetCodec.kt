package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.BimClipBox
import com.personal.laserplan.geometry.bim.BimCrop
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimSpatialSetup
import com.personal.laserplan.geometry.bim.BimPaper
import com.personal.laserplan.geometry.bim.BimPlacement
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSectionLine
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimPrintZone
import com.personal.laserplan.geometry.bim.BimSheet
import com.personal.laserplan.geometry.bim.BimSheetSet
import com.personal.laserplan.geometry.bim.BimViewDetail
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimWallDrawing
import com.personal.laserplan.geometry.bim.BimVisibilityCategory

/**
 * Archivo de vistas y láminas del proyecto, aparte del documento del edificio: su
 * formato no cambia el del modelo.
 */
object BimSheetCodec {
    const val FILE_NAME = "laminas.json"
    private const val FORMAT = "laserplan-sheets"
    /** 2: cotas propias y detalle. 3: cuadros como vistas. 4: escala de cada texto. */
    private const val VERSION = 4L
    /** Con secciones o alzados. */
    private const val VERTICAL_VERSION = 5L
    /** Vistas de emplazamiento. */
    private const val SITE_VERSION = 6L
    /** Vistas 3D guardadas. */
    private const val SPATIAL_VERSION = 7L
    /** Altura de corte por vista, plantas ocultas, y ejes o niveles en 3D. */
    private const val VIEW_OPTIONS_VERSION = 8L
    /** Nivel de detalle aparte del dibujo de muros. Antes «detail» decía cómo eran los muros. */
    private const val DETAIL_VERSION = 9L
    /** «Desde» y «Hasta» propios de una vista. */
    private const val RANGE_VERSION = 10L

    fun encode(set: BimSheetSet): String {
        val ranged = set.views.any { it.topMm != null || it.bottomMm != null }
        // La versión 10 se lee como la 9: escribe siempre el detalle y el dibujo de muros.
        val detailed = ranged || set.views.any { it.detail != BimViewDetail.LOW }
        return JsonWriter().write(
        linkedMapOf(
            "format" to FORMAT,
            "version" to if (ranged) RANGE_VERSION
            else if (detailed) DETAIL_VERSION
            else if (set.views.any {
                    it.cutHeightMm != null || it.hiddenLevels.isNotEmpty() || it.axes3d || it.levels3d
                }) VIEW_OPTIONS_VERSION
            else if (set.views.any { it.kind == BimViewKind.SPATIAL }) SPATIAL_VERSION
            else if (set.views.any { it.kind == BimViewKind.SITE }) SITE_VERSION
            else if (set.views.any { it.kind.isVertical }) VERTICAL_VERSION else VERSION,
            "textScales" to set.textScales.toSortedMap().mapValues { it.value.toLong() },
            "views" to set.views.map { view ->
                linkedMapOf(
                    "id" to view.id, "name" to view.name, "kind" to view.kind.name, "levelId" to view.levelId,
                    "scale" to view.scale.toLong(),
                    "zone" to view.zone?.let { listOf(it.minXmm, it.minYmm, it.maxXmm, it.maxYmm) },
                    "rotation" to view.rotationDegrees,
                    "hiddenCategories" to view.hiddenCategories.map { it.name }.sorted(),
                    "hiddenIds" to view.hiddenIds.sorted(),
                    // Sin niveles de detalle se escribe como antes, para quien no los conoce.
                    "detail" to if (detailed) view.detail.name
                    else oldDetail(view.walls).name,
                    "tags" to view.tags,
                    "draftingIds" to view.draftingIds.sorted(), "levelNotes" to view.levelNotes,
                    "hiddenTypes" to view.hiddenTypes.sorted(),
                    "hiddenModel" to view.hiddenModel.map { it.name }.sorted()
                ).apply {
                    if (detailed) put("walls", view.walls.name)
                    view.topMm?.let { put("top", it) }
                    view.bottomMm?.let { put("bottom", it) }
                    view.cutHeightMm?.let { put("cutHeight", it) }
                    if (view.hiddenLevels.isNotEmpty()) put("hiddenLevels", view.hiddenLevels.sorted())
                    if (view.axes3d) put("axes3d", true)
                    if (view.levels3d) put("levels3d", true)
                    view.section?.let {
                        put("section", listOf(it.from.xMm, it.from.yMm, it.to.xMm, it.to.yMm, it.depthMm))
                        put("flipped", it.flipped)
                    }
                    view.spatial?.let {
                        val c = it.camera
                        put(
                            "camera", listOf(
                                c.target.xMm, c.target.yMm, c.target.zMm, c.yawDegrees, c.pitchDegrees,
                                c.distanceMm, c.fovDegrees
                            )
                        )
                        put("parallel", c.parallel)
                        put("terrainInParcel", it.crop.terrainInParcel)
                        it.crop.box?.let { box ->
                            put(
                                "clip", listOf(
                                    box.min.xMm, box.min.yMm, box.min.zMm, box.max.xMm, box.max.yMm, box.max.zMm
                                )
                            )
                        }
                    }
                }
            },
            "sheets" to set.sheets.map { sheet ->
                linkedMapOf(
                    "id" to sheet.id, "name" to sheet.name, "paper" to sheet.paper.name,
                    "landscape" to sheet.landscape,
                    "placements" to sheet.placements.map {
                        linkedMapOf("viewId" to it.viewId, "x" to it.xMm, "y" to it.yMm)
                    }
                )
            }
        )
        )
    }

    private fun oldDetail(walls: BimWallDrawing) = when (walls) {
        BimWallDrawing.SOLID -> BimViewDetail.LOW
        BimWallDrawing.LAYERS -> BimViewDetail.MEDIUM
        BimWallDrawing.HATCHED -> BimViewDetail.HIGH
    }

    private fun oldWalls(detail: BimViewDetail) = when (detail) {
        BimViewDetail.LOW -> BimWallDrawing.SOLID
        BimViewDetail.MEDIUM -> BimWallDrawing.LAYERS
        BimViewDetail.HIGH -> BimWallDrawing.HATCHED
    }

    /** Falla si el texto no es un archivo de láminas completo: nunca devuelve una parte. */
    fun decode(text: String): BimSheetSet = runCatching {
        val root = JsonParser(JsonLexer(text).tokenize()).parse() as Map<*, *>
        val version = (root["version"] as Number).toLong()
        require(root["format"] == FORMAT && version in 1L..RANGE_VERSION) {
            "Versión de láminas no soportada."
        }
        fun maps(value: Any?) = (value as List<*>).map { it as Map<*, *> }
        fun number(value: Any?) = (value as Number).toDouble()
        val views = maps(root["views"]).map { item ->
            fun strings(key: String) = (item[key] as List<*>).map { it as String }.toSet()
            val kind = BimViewKind.valueOf(item["kind"] as String)
            val zone = (item["zone"] as List<*>?)?.map(::number)?.let { BimPrintZone(it[0], it[1], it[2], it[3]) }
            val view = BimDrawingView(
                item["id"] as String, item["name"] as String, kind,
                item["levelId"] as String, (item["scale"] as Number).toInt(), zone,
                number(item["rotation"]),
                strings("hiddenCategories").map(BimPrintCategory::valueOf).toSet(),
                strings("hiddenIds"),
                tags = item["tags"] as Boolean,
                section = (item["section"] as List<*>?)?.map(::number)?.let {
                    BimSectionLine(
                        BimPoint2(it[0], it[1]), BimPoint2(it[2], it[3]), it[4], item["flipped"] as Boolean
                    )
                },
                spatial = (item["camera"] as List<*>?)?.map(::number)?.let {
                    val box = (item["clip"] as List<*>?)?.map(::number)?.let { b ->
                        BimClipBox(BimPoint3(b[0], b[1], b[2]), BimPoint3(b[3], b[4], b[5]))
                    }
                    BimSpatialSetup(
                        BimOrbitCamera(
                            BimPoint3(it[0], it[1], it[2]), it[3], it[4], it[5], it[6], item["parallel"] as Boolean
                        ),
                        BimCrop(box, item["terrainInParcel"] as Boolean)
                    )
                }
            )
            // Lo añadido en la versión 8 es opcional: sin ello la vista queda como estaba.
            val options = view.copy(
                cutHeightMm = item["cutHeight"]?.let(::number),
                hiddenLevels = (item["hiddenLevels"] as List<*>?)?.map { it as String }?.toSet().orEmpty(),
                axes3d = item["axes3d"] as Boolean? ?: false,
                levels3d = item["levels3d"] as Boolean? ?: false,
                topMm = item["top"]?.let(::number),
                bottomMm = item["bottom"]?.let(::number)
            )
            // La primera versión solo sabía si había trama y no tenía cotas propias.
            // Hasta la versión 8 todas las vistas eran planos con símbolos.
            if (version == 1L) options.copy(
                walls = if (item["hatched"] as Boolean) BimWallDrawing.HATCHED else BimWallDrawing.SOLID
            ) else options.copy(
                detail = if (version < DETAIL_VERSION) BimViewDetail.LOW
                else BimViewDetail.valueOf(item["detail"] as String),
                walls = if (version < DETAIL_VERSION) oldWalls(BimViewDetail.valueOf(item["detail"] as String))
                else BimWallDrawing.valueOf(item["walls"] as String),
                draftingIds = strings("draftingIds"), levelNotes = item["levelNotes"] as Boolean,
                hiddenTypes = strings("hiddenTypes"),
                hiddenModel = strings("hiddenModel").map(BimVisibilityCategory::valueOf).toSet()
            )
        }
        val sheets = maps(root["sheets"]).map { item ->
            BimSheet(
                item["id"] as String, item["name"] as String, BimPaper.valueOf(item["paper"] as String),
                item["landscape"] as Boolean,
                maps(item["placements"]).map {
                    BimPlacement(it["viewId"] as String, number(it["x"]), number(it["y"]))
                }
            )
        }
        require(sheets.all { sheet -> sheet.placements.all { p -> views.any { it.id == p.viewId } } }) {
            "Una lámina usa una vista que no está."
        }
        val textScales = (root["textScales"] as Map<*, *>?).orEmpty()
            .map { (id, scale) -> (id as String) to (scale as Number).toInt() }.toMap()
        BimSheetSet(views, sheets, textScales)
    }.getOrElse { throw BimNativeFormatException("El archivo de láminas no se puede leer.", it) }
}
