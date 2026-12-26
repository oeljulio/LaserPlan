package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Familias que una vista de impresión puede ocultar enteras. */
enum class BimPrintCategory { WALLS, OPENINGS, ROOMS, DIMENSIONS, TEXTS }

/** Rectángulo del modelo que se imprime. */
data class BimPrintZone(val minXmm: Double, val minYmm: Double, val maxXmm: Double, val maxYmm: Double) {
    init {
        require(maxXmm > minXmm && maxYmm > minYmm) { "La zona no tiene superficie." }
    }
}

/** Qué se imprime, con nombre propio. No cambia el modelo. */
data class BimPrintView(
    val name: String,
    val settings: BimPlanSettings = BimPlanSettings(),
    val hiddenCategories: Set<BimPrintCategory> = emptySet(),
    val zone: BimPrintZone? = null,
    /** Identificadores de muros, huecos, recintos o cotas ocultos. */
    val hiddenIds: Set<String> = emptySet(),
    /**
     * Ángulo del modelo, antihorario, que sale horizontal en el papel. [zone] se
     * mide en el sistema ya girado.
     */
    val rotationDegrees: Double = 0.0
) {
    /** Esquinas del área en la obra: inferior izquierda y siguientes en sentido antihorario. */
    fun corners(): List<BimPoint2> = zone?.let {
        listOf(
            BimPoint2(it.minXmm, it.minYmm), BimPoint2(it.maxXmm, it.minYmm),
            BimPoint2(it.maxXmm, it.maxYmm), BimPoint2(it.minXmm, it.maxYmm)
        ).map { corner -> turned(corner, rotationDegrees) }
    }.orEmpty()

    /** Si [point], en la obra, cae dentro del área. */
    fun contains(point: BimPoint2): Boolean {
        val local = turned(point, -rotationDegrees)
        return zone != null && local.xMm in zone.minXmm..zone.maxXmm && local.yMm in zone.minYmm..zone.maxYmm
    }

    /** El área desplazada en la obra, sin cambiar tamaño ni giro. */
    fun moved(dxMm: Double, dyMm: Double): BimPrintView {
        val area = zone ?: return this
        val delta = turned(BimPoint2(dxMm, dyMm), -rotationDegrees)
        return copy(
            zone = BimPrintZone(
                area.minXmm + delta.xMm, area.minYmm + delta.yMm,
                area.maxXmm + delta.xMm, area.maxYmm + delta.yMm
            )
        )
    }

    /**
     * El área con la esquina [corner] de [corners] llevada a [point]; la opuesta
     * no se mueve. Si quedara sin superficie, no cambia.
     */
    fun resized(corner: Int, point: BimPoint2): BimPrintView {
        if (zone == null) return this
        val fixed = turned(corners()[(corner + 2) % 4], -rotationDegrees)
        return spanning(fixed, turned(point, -rotationDegrees))?.let { copy(zone = it) } ?: this
    }

    /** La misma vista girada a [degrees]; la zona sigue centrada en el mismo punto de la obra. */
    fun rotatedTo(degrees: Double): BimPrintView {
        val next = normalize(degrees)
        val moved = zone?.let {
            val centre = turned(
                BimPoint2((it.minXmm + it.maxXmm) / 2, (it.minYmm + it.maxYmm) / 2), rotationDegrees - next
            )
            val halfWidth = (it.maxXmm - it.minXmm) / 2
            val halfHeight = (it.maxYmm - it.minYmm) / 2
            BimPrintZone(
                centre.xMm - halfWidth, centre.yMm - halfHeight, centre.xMm + halfWidth, centre.yMm + halfHeight
            )
        }
        return copy(rotationDegrees = next, zone = moved)
    }

    companion object {
        /** [point] girado [degrees] en sentido antihorario alrededor del origen. */
        fun turned(point: BimPoint2, degrees: Double): BimPoint2 {
            if (degrees == 0.0) return point
            val angle = Math.toRadians(degrees)
            return BimPoint2(
                point.xMm * cos(angle) - point.yMm * sin(angle),
                point.xMm * sin(angle) + point.yMm * cos(angle)
            )
        }

        /** Lado mínimo de un área de impresión. */
        const val MINIMUM_SIDE_MM = 100.0

        /** Zona entre dos esquinas del sistema girado; nula si es demasiado pequeña. */
        fun spanning(a: BimPoint2, b: BimPoint2): BimPrintZone? =
            if (abs(a.xMm - b.xMm) < MINIMUM_SIDE_MM || abs(a.yMm - b.yMm) < MINIMUM_SIDE_MM) null
            else BimPrintZone(minOf(a.xMm, b.xMm), minOf(a.yMm, b.yMm), maxOf(a.xMm, b.xMm), maxOf(a.yMm, b.yMm))

        /**
         * [degrees] ajustado al ángulo de un muro, o a su perpendicular, si está
         * a menos de [toleranceDegrees].
         */
        fun snappedRotation(
            document: BimDocument, levelId: BimLevelId, degrees: Double, toleranceDegrees: Double = 3.0
        ): Double {
            val angles = document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }
                .mapNotNull { wall ->
                    val a = document.node(wall.startNodeId)?.position ?: return@mapNotNull null
                    val b = document.node(wall.endNodeId)?.position ?: return@mapNotNull null
                    Math.toDegrees(atan2(b.yMm - a.yMm, b.xMm - a.xMm))
                } + 0.0
            // Diferencia más corta hasta cada ángulo o sus giros de 90 en 90.
            return angles.map { angle -> normalize(degrees + ((angle - degrees) % 90.0 + 135.0) % 90.0 - 45.0) }
                .minByOrNull { abs(normalize(it - degrees)) }
                ?.takeIf { abs(normalize(it - degrees)) <= toleranceDegrees } ?: degrees
        }

        /** Entre -180 (excluido) y 180. */
        fun normalize(degrees: Double): Double {
            val wrapped = degrees % 360.0
            return if (wrapped > 180.0) wrapped - 360.0 else if (wrapped <= -180.0) wrapped + 360.0 else wrapped
        }

        /**
         * Giro que deja horizontal el muro que hay en [point], sin poner el plano
         * del revés; nulo si no se toca ningún muro.
         */
        fun wallRotation(document: BimDocument, levelId: BimLevelId, point: BimPoint2, toleranceMm: Double): Double? {
            var best: Double? = null
            var nearest = Double.MAX_VALUE
            document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }.forEach { wall ->
                val a = document.node(wall.startNodeId)?.position ?: return@forEach
                val b = document.node(wall.endNodeId)?.position ?: return@forEach
                val dx = b.xMm - a.xMm
                val dy = b.yMm - a.yMm
                val t = (((point.xMm - a.xMm) * dx + (point.yMm - a.yMm) * dy) / (dx * dx + dy * dy))
                    .coerceIn(0.0, 1.0)
                val distance = point.distanceTo(BimPoint2(a.xMm + dx * t, a.yMm + dy * t))
                if (distance <= wall.thicknessMm / 2.0 + toleranceMm && distance < nearest) {
                    nearest = distance
                    var angle = Math.toDegrees(atan2(dy, dx))
                    if (angle > 90.0) angle -= 180.0
                    if (angle <= -90.0) angle += 180.0
                    best = angle
                }
            }
            return best
        }

        /** Cota, hueco, muro o recinto que hay en [point], para ocultarlo al imprimir. */
        fun elementAt(
            document: BimDocument, levelId: BimLevelId, point: BimPoint2, toleranceMm: Double,
            projection: BimPlanProjection
        ): String? {
            fun distance(a: BimPoint2, b: BimPoint2): Double {
                val dx = b.xMm - a.xMm
                val dy = b.yMm - a.yMm
                val length = dx * dx + dy * dy
                val t = if (length <= 0.0) 0.0
                else (((point.xMm - a.xMm) * dx + (point.yMm - a.yMm) * dy) / length).coerceIn(0.0, 1.0)
                return point.distanceTo(BimPoint2(a.xMm + dx * t, a.yMm + dy * t))
            }
            document.draftingItems().filterIsInstance<BimDimensionLine>().filter { it.levelId == levelId }
                .map { it to BimDimensions.layout(document, it) }
                .filter { distance(it.second.lineFrom, it.second.lineTo) <= toleranceMm }
                .minByOrNull { distance(it.second.lineFrom, it.second.lineTo) }
                ?.let { return it.first.id.value }
            val walls = document.walls().filter { it.levelId == levelId }.mapNotNull { wall ->
                val a = document.node(wall.startNodeId)?.position ?: return@mapNotNull null
                val b = document.node(wall.endNodeId)?.position ?: return@mapNotNull null
                Triple(wall, a, b)
            }
            val hit = walls.filter { distance(it.second, it.third) <= it.first.thicknessMm / 2.0 + toleranceMm }
                .minByOrNull { distance(it.second, it.third) }
            if (hit != null) {
                val (wall, a, b) = hit
                val length = a.distanceTo(b)
                val along = ((point.xMm - a.xMm) * (b.xMm - a.xMm) + (point.yMm - a.yMm) * (b.yMm - a.yMm)) / length
                return document.openings().firstOrNull {
                    it.hostWallId == wall.id && along >= it.offsetFromStartMm &&
                        along <= it.offsetFromStartMm + it.widthMm
                }?.id?.value ?: wall.id.value
            }
            val faces = BimRoomGeometry.faces(projection.wallRegions)
            val face = BimRoomGeometry.faceAt(faces, point) ?: return null
            return document.spaces().firstOrNull { space ->
                space.levelId == levelId && space.location?.let { BimRoomGeometry.faceAt(faces, it) } == face
            }?.id?.value
        }

        /** Texto de una sola línea para guardar la lista con las preferencias. */
        fun encode(views: List<BimPrintView>): String = views.joinToString(";") { view ->
            listOf(
                URLEncoder.encode(view.name, "UTF-8"),
                view.settings.paper.name,
                view.settings.scale.toString(),
                view.settings.hatched.toString(),
                view.hiddenCategories.joinToString(",") { it.name },
                view.zone?.run { "$minXmm,$minYmm,$maxXmm,$maxYmm" }.orEmpty(),
                view.hiddenIds.joinToString(",") { URLEncoder.encode(it, "UTF-8") },
                view.rotationDegrees.toString(),
                view.settings.tags.toString(),
                view.settings.schedule.toString()
            ).joinToString("|")
        }

        /** Las entradas que no se entienden se descartan. */
        fun decode(text: String?): List<BimPrintView> = text.orEmpty().split(';').mapNotNull { entry ->
            val parts = entry.split('|')
            if (parts.size !in 7..10) return@mapNotNull null
            runCatching {
                val zone = parts[5].takeIf { it.isNotEmpty() }?.split(',')?.map(String::toDouble)
                BimPrintView(
                    URLDecoder.decode(parts[0], "UTF-8"),
                    BimPlanSettings(
                        BimPaper.valueOf(parts[1]), parts[2].toInt(), parts[3].toBoolean(),
                        parts.getOrNull(8)?.toBoolean() ?: true, parts.getOrNull(9)?.toBoolean() ?: false
                    ),
                    parts[4].split(',').filter { it.isNotEmpty() }.map(BimPrintCategory::valueOf).toSet(),
                    zone?.let { BimPrintZone(it[0], it[1], it[2], it[3]) },
                    parts[6].split(',').filter { it.isNotEmpty() }.map { URLDecoder.decode(it, "UTF-8") }.toSet(),
                    parts.getOrNull(7)?.toDouble() ?: 0.0
                )
            }.getOrNull()
        }
    }
}
