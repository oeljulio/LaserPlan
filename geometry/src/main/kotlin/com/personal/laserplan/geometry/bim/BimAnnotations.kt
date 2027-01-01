package com.personal.laserplan.geometry.bim

import java.net.URLDecoder
import java.net.URLEncoder

/** Puertas o ventanas iguales, con la marca que las etiqueta. */
data class BimCarpentryRow(
    val mark: String,
    val type: BimOpeningType,
    val styleName: String,
    val widthMm: Double,
    val heightMm: Double,
    val sillMm: Double,
    val openings: List<BimOpeningId>
)

/**
 * Marcas de carpintería derivadas del modelo: las piezas iguales comparten marca
 * (PT1, V1); la P es de los pilares. No se guardan; al añadir una medida nueva pueden renumerarse.
 */
object BimCarpentrySchedule {
    fun rows(document: BimDocument, levelId: BimLevelId): List<BimCarpentryRow> {
        data class Key(
            val type: BimOpeningType, val style: String, val styleName: String,
            val width: Double, val height: Double, val sill: Double
        )
        val groups = document.openings()
            .filter { it.type != BimOpeningType.PASSAGE && document.wall(it.hostWallId)?.levelId == levelId }
            .groupBy { opening ->
                val style = opening.styleId?.let(document::openingStyle)
                Key(
                    opening.type, style?.id?.value.orEmpty(), style?.name.orEmpty(),
                    opening.widthMm, opening.heightMm,
                    if (opening.type == BimOpeningType.WINDOW)
                        (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0 else 0.0
                )
            }
        val order = compareBy<Key>({ it.type.ordinal }, { it.styleName }, { it.width }, { it.height }, { it.sill }, { it.style })
        val counters = HashMap<BimOpeningType, Int>()
        return groups.keys.sortedWith(order).map { key ->
            val number = (counters[key.type] ?: 0) + 1
            counters[key.type] = number
            BimCarpentryRow(
                (if (key.type == BimOpeningType.DOOR) "PT" else "V") + number,
                key.type, key.styleName, key.width, key.height, key.sill,
                groups.getValue(key).map { it.id }.sortedBy { it.value }
            )
        }
    }
}

/** Datos del cajetín y orientación del norte de un proyecto. */
data class BimTitleBlock(
    val project: String = "",
    val location: String = "",
    val client: String = "",
    val author: String = "",
    val number: String = "",
    val date: String = "",
    /** Grados en sentido horario desde la parte superior del dibujo; nulo no dibuja norte. */
    val northDegrees: Double? = null,
    /** Altitud real del 0,00 del proyecto, en metros sobre el mar. */
    val zeroAltitudeM: Double? = null
) {
    val hasText: Boolean get() = listOf(project, location, client, author, number, date).any { it.isNotBlank() }

    fun encode(): String = (listOf(project, location, client, author, number, date, northDegrees?.toString().orEmpty()) +
        listOfNotNull(zeroAltitudeM?.toString()))
        .joinToString("|") { URLEncoder.encode(it, "UTF-8") }

    companion object {
        /** Un texto que no se entiende da un cajetín vacío. */
        fun decode(text: String?): BimTitleBlock {
            val parts = text?.split('|')?.takeIf { it.size == 7 || it.size == 8 } ?: return BimTitleBlock()
            return runCatching {
                val v = parts.map { URLDecoder.decode(it, "UTF-8") }
                fun number(text: String?) = text?.toDoubleOrNull()?.takeIf { it.isFinite() }
                BimTitleBlock(v[0], v[1], v[2], v[3], v[4], v[5], number(v[6]), number(v.getOrNull(7)))
            }.getOrDefault(BimTitleBlock())
        }
    }
}
