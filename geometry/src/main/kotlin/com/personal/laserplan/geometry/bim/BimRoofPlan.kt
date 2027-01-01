package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import java.util.Locale

/**
 * Qué se dibuja de las cubiertas en la planta que se ve desde arriba de ellas: contorno,
 * peto, pendientes, limas hacia los sumideros, canalones, bajantes, cotas y medidas totales.
 * Todo sale del modelo; no se guarda nada.
 */
object BimRoofPlan {
    /** Cuánto puede quedar el apoyo de una cubierta bajo la planta que la enseña. */
    private const val BELOW_MM = 600.0
    private const val ABOVE_MM = 100.0

    /** Trazo del plano: [heavy] para contornos; [dashed] para lo que no se ve. */
    data class Line(val points: List<BimPoint2>, val closed: Boolean, val heavy: Boolean = false, val filled: Boolean = false)

    data class Label(val at: BimPoint2, val text: String)

    data class Plan(val lines: List<Line>, val labels: List<Label>, val drawn: Set<BimBuildingId>)

    /** Cubiertas que se ven desde la planta [level]: las que apoyan a su altura. */
    fun roofs(document: BimDocument, level: BimLevel): List<BimRoof> =
        document.elements().filterIsInstance<BimRoof>().filter { roof ->
            val base = (document.level(roof.levelId)?.elevationMm ?: return@filter false) + roof.baseOffsetMm
            base >= level.elevationMm - BELOW_MM && base <= level.elevationMm + ABOVE_MM
        }.sortedBy { it.id.value }

    /** [unit] es lo que mide en el modelo un milímetro de papel. */
    fun of(document: BimDocument, level: BimLevel, unit: Double): Plan =
        of(document, roofs(document, level), level.elevationMm - BELOW_MM, unit, outlines = true)

    /**
     * Anotaciones de [roofs]. Las bajantes salen si cruzan la cota [pipesAt] o, sin ella,
     * todas por su arranque. Sin [outlines] no repite los contornos, que ya dibuja la proyección.
     */
    fun of(
        document: BimDocument, roofs: List<BimRoof>, pipesAt: Double?, unit: Double, outlines: Boolean
    ): Plan {
        val lines = ArrayList<Line>()
        val labels = ArrayList<Label>()
        val drawn = LinkedHashSet<BimBuildingId>()
        val pieces = document.elements().filterIsInstance<BimDrainage>().sortedBy { it.id.value }
        val all = ArrayList<BimPoint2>()
        for (roof in roofs) {
            val ring = roof.outline.ifEmpty {
                BimRoomGeometry.shellAt(BimStoreys.shells(document, roof.levelId), roof.location).orEmpty()
            }
            if (ring.isEmpty()) continue
            val faces = runCatching { BimBuildingGeometry.faces(roof, ring) }.getOrNull() ?: continue
            drawn += roof.id
            val own = pieces.filter {
                it.part != BimDrainPart.DOWNPIPE &&
                    BimDrainageGeometry.surface(document, roof.levelId, it.location)?.roof?.id == roof.id
            }
            val top = document.level(roof.levelId)!!.elevationMm + roof.baseOffsetMm +
                roof.thicknessMm * BimBuildingGeometry.verticalFactor(roof)
            for (face in faces) {
                if (outlines) lines += Line(face.ring, true, heavy = true)
                all += face.ring
            }
            if (outlines && roof.parapetMm > 0.0) {
                BimRoomGeometry.inset(ring, BimSceneBuilder.PARAPET_THICKNESS_MM)
                    .forEach { lines += Line(it, true) }
            }
            if (outlines) roof.holes.forEach { lines += Line(it.ring, true) }
            val centre = centre(ring)
            if (roof.form == BimRoofForm.FLAT) {
                val drains = own.filter { it.part == BimDrainPart.DRAIN }
                val falls = BimRoofSlopes.plan(document, roof)
                if (falls.active) {
                    // Las limas y limatesas son las aristas de los paños que se ven en 3D.
                    for (face in falls.faces) {
                        lines += Line(face.ring, true)
                        val middle = centre(face.ring)
                        val step = 10.0
                        val gx = face.heightAt(BimPoint2(middle.xMm + step, middle.yMm)) -
                            face.heightAt(BimPoint2(middle.xMm - step, middle.yMm))
                        val gy = face.heightAt(BimPoint2(middle.xMm, middle.yMm + step)) -
                            face.heightAt(BimPoint2(middle.xMm, middle.yMm - step))
                        val slope = kotlin.math.hypot(gx, gy)
                        if (slope > 1e-9) {
                            arrow(lines, middle, -gx / slope, -gy / slope, 8.0 * unit, unit)
                            val rounded = Math.round(face.slopePercent * 10.0) / 10.0
                            labels += Label(BimPoint2(middle.xMm, middle.yMm + 4.0 * unit), percent(rounded))
                        }
                    }
                } else if (drains.isNotEmpty()) ring.forEach { corner ->
                    // Sin pendientes automáticas, limas de cada esquina al sumidero más próximo.
                    lines += Line(listOf(corner, drains.minByOrNull { it.location.distanceTo(corner) }!!.location), false)
                }
                labels += Label(centre, roof.name + " · " + height(top))
            } else {
                for (face in faces) {
                    val middle = centre(face.ring)
                    val step = 100.0
                    val gx = face.heightAt(BimPoint2(middle.xMm + step, middle.yMm)) -
                        face.heightAt(BimPoint2(middle.xMm - step, middle.yMm))
                    val gy = face.heightAt(BimPoint2(middle.xMm, middle.yMm + step)) -
                        face.heightAt(BimPoint2(middle.xMm, middle.yMm - step))
                    val slope = kotlin.math.hypot(gx, gy)
                    if (slope > 1e-6) arrow(lines, middle, -gx / slope, -gy / slope, 12.0 * unit, unit)
                    labels += Label(
                        BimPoint2(middle.xMm, middle.yMm + 5.0 * unit), percent(roof.slopePercent)
                    )
                }
                // Con peto, las cotas son las de su coronación.
                val rise = if (roof.parapetMm > 0.0) {
                    roof.parapetMm - (BimRoofBuildUp.coveringMm(document, roof) ?: 0.0)
                } else 0.0
                val high = faces.flatMap { face -> face.ring.map { top + face.heightAt(it) + rise } }
                labels += Label(
                    BimPoint2(centre.xMm, centre.yMm - 6.0 * unit),
                    roof.name + " · " + height(high.minOf { it }) + " a " + height(high.maxOf { it })
                )
            }
            for (piece in own) {
                drawn += piece.id
                symbol(lines, piece, unit)
                if (piece.part == BimDrainPart.GUTTER) {
                    labels += Label(centre(BimDrainageGeometry.gutterRing(piece)), "Canalón " +
                        piece.widthMm.toInt() + " · " + percent(piece.slopePercent))
                }
                if (piece.part == BimDrainPart.OVERFLOW) {
                    labels += Label(
                        BimPoint2(piece.location.xMm, piece.location.yMm - 4.0 * unit),
                        "Rebosadero Ø" + piece.diameterMm.toInt()
                    )
                }
            }
        }
        for (pipe in pieces.filter { it.part == BimDrainPart.DOWNPIPE }) {
            val at = if (pipesAt != null) pipe(document, pipe, pipesAt) ?: continue
            else pipe.route.firstOrNull()?.let { BimPoint2(it.xMm, it.yMm) } ?: continue
            drawn += pipe.id
            lines += Line(circle(at, maxOf(pipe.diameterMm / 2.0, 1.0 * unit)), true, filled = true)
            labels += Label(BimPoint2(at.xMm, at.yMm - 4.0 * unit), "Bajante Ø" + pipe.diameterMm.toInt())
        }
        if (all.isNotEmpty()) totals(lines, labels, all, unit)
        return Plan(lines, labels, drawn)
    }

    /** Dónde atraviesa la bajante la cota absoluta [z]; nulo si no llega. */
    fun pipe(document: BimDocument, pipe: BimDrainage, z: Double): BimPoint2? {
        val floor = document.level(pipe.levelId)?.elevationMm ?: return null
        for ((a, b) in pipe.route.zipWithNext()) {
            val from = floor + a.zMm
            val to = floor + b.zMm
            if (from == to || z > maxOf(from, to) || z < minOf(from, to)) continue
            val t = (z - from) / (to - from)
            return BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
        }
        return null
    }

    /** Símbolo de un sumidero o un canalón. */
    fun symbol(lines: MutableList<Line>, piece: BimDrainage, unit: Double) {
        when (piece.part) {
            BimDrainPart.DRAIN -> {
                lines += Line(circle(piece.location, maxOf(piece.widthMm / 2.0, 1.5 * unit)), true, heavy = true)
                lines += Line(circle(piece.location, maxOf(piece.diameterMm / 2.0, 0.6 * unit)), true, filled = true)
            }
            BimDrainPart.GUTTER -> {
                lines += Line(BimDrainageGeometry.gutterRing(piece), true)
                val length = piece.location.distanceTo(piece.end)
                val ux = (piece.end.xMm - piece.location.xMm) / length
                val uy = (piece.end.yMm - piece.location.yMm) / length
                val at = BimPoint2(piece.location.xMm + ux * length * 0.75, piece.location.yMm + uy * length * 0.75)
                arrow(lines, at, ux, uy, 8.0 * unit, unit)
            }
            BimDrainPart.CHANNEL -> lines += Line(BimDrainageGeometry.gutterRing(piece), true)
            BimDrainPart.OVERFLOW -> lines += Line(
                BimDrainageGeometry.gutterRing(piece.copy(widthMm = piece.diameterMm)), true, filled = true
            )
            BimDrainPart.DOWNPIPE -> Unit
        }
    }

    private fun arrow(lines: MutableList<Line>, at: BimPoint2, ux: Double, uy: Double, length: Double, unit: Double) {
        fun point(along: Double, side: Double) =
            BimPoint2(at.xMm + ux * along - uy * side, at.yMm + uy * along + ux * side)
        val tip = point(length / 2.0, 0.0)
        lines += Line(listOf(point(-length / 2.0, 0.0), tip), false)
        lines += Line(listOf(tip, point(length / 2.0 - 2.5 * unit, unit), point(length / 2.0 - 2.5 * unit, -unit)), true, filled = true)
    }

    /** Ancho y fondo totales del conjunto de cubiertas, por fuera. */
    private fun totals(lines: MutableList<Line>, labels: MutableList<Label>, points: List<BimPoint2>, unit: Double) {
        val left = points.minOf { it.xMm }
        val right = points.maxOf { it.xMm }
        val low = points.minOf { it.yMm }
        val high = points.maxOf { it.yMm }
        val y = low - 6.0 * unit
        val x = left - 6.0 * unit
        lines += Line(listOf(BimPoint2(left, y), BimPoint2(right, y)), false)
        lines += Line(listOf(BimPoint2(x, low), BimPoint2(x, high)), false)
        for (end in listOf(left, right)) lines += Line(listOf(BimPoint2(end, y - unit), BimPoint2(end, y + unit)), false)
        for (end in listOf(low, high)) lines += Line(listOf(BimPoint2(x - unit, end), BimPoint2(x + unit, end)), false)
        labels += Label(BimPoint2((left + right) / 2.0, y - 2.0 * unit), metres(right - left))
        labels += Label(BimPoint2(x - 5.0 * unit, (low + high) / 2.0), metres(high - low))
    }

    private fun circle(at: BimPoint2, radius: Double): List<BimPoint2> = (0 until 16).map { i ->
        val a = 2.0 * Math.PI * i / 16
        BimPoint2(at.xMm + kotlin.math.cos(a) * radius, at.yMm + kotlin.math.sin(a) * radius)
    }

    private fun centre(ring: List<BimPoint2>) =
        BimPoint2(ring.sumOf { it.xMm } / ring.size, ring.sumOf { it.yMm } / ring.size)

    private fun metres(mm: Double) = String.format(Locale.US, "%.2f", mm / 1000.0).replace('.', ',')

    internal fun height(mm: Double) = (if (mm >= 0.0) "+" else "") + metres(mm)

    private fun percent(value: Double) = value.toString().removeSuffix(".0").replace('.', ',') + " %"
}
