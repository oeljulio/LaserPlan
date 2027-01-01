package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomFace
import com.personal.laserplan.geometry.jts.BimRoomGeometry

/** Fila del cuadro de superficies; los datos de zona son nulos si no está cerrado. */
data class BimRoomRow(
    val room: BimSpace,
    val areaMm2: Double?,
    val perimeterMm: Double?,
    val heightMm: Double?,
    val openings: List<BimOpening>,
    /** Otro recinto ya cuenta esta misma zona. */
    val shared: Boolean
) {
    val volumeMm3: Double?
        get() = if (areaMm2 != null && heightMm != null) areaMm2 * heightMm else null

    /** Superficie de los huecos de obra de una clase, en mm². */
    fun openingAreaMm2(type: BimOpeningType): Double =
        openings.filter { it.type == type }.sumOf { it.widthMm * it.heightMm }
}

/** Datos derivados de los recintos de un nivel. No se guarda. */
object BimRoomReport {
    /** Distancia tras la cara del muro a la que se mira a qué zona da un hueco. */
    private const val PROBE_MM = 5.0

    fun rows(document: BimDocument, levelId: BimLevelId, faces: List<BimRoomFace>): List<BimRoomRow> {
        val counted = HashSet<BimRoomFace>()
        return document.spaces().filter { it.levelId == levelId && it.location != null }
            .sortedWith(compareBy<BimSpace>({ it.number.toIntOrNull() ?: Int.MAX_VALUE }, { it.name.lowercase() }))
            .map { room ->
                val face = BimRoomGeometry.faceAt(faces, room.location!!)
                val shared = face != null && !counted.add(face)
                val height = when (val extent = room.verticalExtent) {
                    BimSpaceVerticalExtent.LevelHeight -> document.level(levelId)?.heightMm
                    is BimSpaceVerticalExtent.Unconnected -> extent.heightMm
                }
                BimRoomRow(
                    room, face?.areaMm2, face?.perimeterMm, height,
                    face?.let { openingsOf(document, it) }.orEmpty(), shared
                )
            }
    }

    /** Superficie útil total; cada zona cuenta una sola vez. */
    fun totalAreaMm2(rows: List<BimRoomRow>): Double = rows.filterNot { it.shared }.sumOf { it.areaMm2 ?: 0.0 }

    /** Huecos que dan a la zona por cualquiera de las dos caras de su muro. */
    private fun openingsOf(document: BimDocument, face: BimRoomFace): List<BimOpening> =
        document.openings().filter { opening ->
            val wall = document.wall(opening.hostWallId) ?: return@filter false
            val start = document.node(wall.startNodeId)?.position ?: return@filter false
            val end = document.node(wall.endNodeId)?.position ?: return@filter false
            val length = start.distanceTo(end)
            if (length <= 0.0) return@filter false
            val ux = (end.xMm - start.xMm) / length
            val uy = (end.yMm - start.yMm) / length
            val station = opening.offsetFromStartMm + opening.widthMm / 2.0
            listOf(1.0, -1.0).any { side ->
                val away = side * (wall.thicknessMm / 2.0 + PROBE_MM)
                val probe = BimPoint2(start.xMm + ux * station - uy * away, start.yMm + uy * station + ux * away)
                BimRoomGeometry.faceAt(listOf(face), probe) != null
            }
        }
}
