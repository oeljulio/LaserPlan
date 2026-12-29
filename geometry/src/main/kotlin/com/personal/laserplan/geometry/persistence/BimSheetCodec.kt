package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimPaper
import com.personal.laserplan.geometry.bim.BimPlacement
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimPrintZone
import com.personal.laserplan.geometry.bim.BimSheet
import com.personal.laserplan.geometry.bim.BimSheetSet
import com.personal.laserplan.geometry.bim.BimViewKind

/**
 * Archivo de vistas y láminas del proyecto, aparte del documento del edificio: su
 * formato no cambia el del modelo.
 */
object BimSheetCodec {
    const val FILE_NAME = "laminas.json"
    private const val FORMAT = "laserplan-sheets"
    private const val VERSION = 1L

    fun encode(set: BimSheetSet): String = JsonWriter().write(
        linkedMapOf(
            "format" to FORMAT,
            "version" to VERSION,
            "views" to set.views.map { view ->
                linkedMapOf(
                    "id" to view.id, "name" to view.name, "kind" to view.kind.name, "levelId" to view.levelId,
                    "scale" to view.scale.toLong(),
                    "zone" to view.zone?.let { listOf(it.minXmm, it.minYmm, it.maxXmm, it.maxYmm) },
                    "rotation" to view.rotationDegrees,
                    "hiddenCategories" to view.hiddenCategories.map { it.name }.sorted(),
                    "hiddenIds" to view.hiddenIds.sorted(),
                    "hatched" to view.hatched, "tags" to view.tags
                )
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

    /** Falla si el texto no es un archivo de láminas completo: nunca devuelve una parte. */
    fun decode(text: String): BimSheetSet = runCatching {
        val root = JsonParser(JsonLexer(text).tokenize()).parse() as Map<*, *>
        require(root["format"] == FORMAT && (root["version"] as Number).toLong() == VERSION) {
            "Versión de láminas no soportada."
        }
        fun maps(value: Any?) = (value as List<*>).map { it as Map<*, *> }
        fun number(value: Any?) = (value as Number).toDouble()
        val views = maps(root["views"]).map { item ->
            BimDrawingView(
                item["id"] as String, item["name"] as String, BimViewKind.valueOf(item["kind"] as String),
                item["levelId"] as String, (item["scale"] as Number).toInt(),
                (item["zone"] as List<*>?)?.map(::number)?.let { BimPrintZone(it[0], it[1], it[2], it[3]) },
                number(item["rotation"]),
                (item["hiddenCategories"] as List<*>).map { BimPrintCategory.valueOf(it as String) }.toSet(),
                (item["hiddenIds"] as List<*>).map { it as String }.toSet(),
                item["hatched"] as Boolean, item["tags"] as Boolean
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
        BimSheetSet(views, sheets)
    }.getOrElse { throw BimNativeFormatException("El archivo de láminas no se puede leer.", it) }
}
