package com.personal.laserplan.geometry.bim

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rejilla de replanteo: separaciones entre ejes numerados (1, 2…) y entre ejes con
 * letra (A, B…), su origen (cruce de 1 con A) y su giro.
 */
data class BimGridSpec(
    val numbered: List<Double>,
    val lettered: List<Double>,
    val origin: BimPoint2 = BimPoint2(0.0, 0.0),
    val angleDeg: Double = 0.0
)

/** Creación y lectura de los ejes de replanteo, comunes a todas las plantas. */
object BimGridCommands {
    private const val OVERHANG_MM = 1200.0
    private const val MIN_SPACING_MM = 100.0
    private const val MAX_AXES = 60

    fun lines(document: BimDocument): List<BimGridLine> = document.draftingItems().filterIsInstance<BimGridLine>()

    /** Sustituye los ejes por los de [spec]; sin separaciones ni rejilla previa no hay nada que hacer. */
    fun replace(document: BimDocument, spec: BimGridSpec): BimCommand {
        val spacings = spec.numbered + spec.lettered
        if (spacings.any { !it.isFinite() || it < MIN_SPACING_MM }) {
            throw BimModelException("Cada separación entre ejes debe ser de 100 mm o más.")
        }
        if (spacings.isEmpty()) throw BimModelException("Indica al menos una separación entre ejes.")
        if (spec.numbered.size >= MAX_AXES || spec.lettered.size >= MAX_AXES) {
            throw BimModelException("Demasiados ejes.")
        }
        val level = document.levels().minByOrNull { it.elevationMm }!!.id
        val a = Math.toRadians(spec.angleDeg)
        fun at(u: Double, v: Double) = BimPoint2(
            spec.origin.xMm + u * cos(a) - v * sin(a), spec.origin.yMm + u * sin(a) + v * cos(a)
        )
        val across = spec.numbered.runningFold(0.0) { sum, step -> sum + step }
        val up = spec.lettered.runningFold(0.0) { sum, step -> sum + step }
        val lines = across.mapIndexed { i, u ->
            BimGridLine(
                BimDraftingId.generate(), level, at(u, -OVERHANG_MM), at(u, up.last() + OVERHANG_MM),
                (i + 1).toString()
            )
        } + up.mapIndexed { i, v ->
            BimGridLine(
                BimDraftingId.generate(), level, at(-OVERHANG_MM, v), at(across.last() + OVERHANG_MM, v),
                letter(i)
            )
        }
        return BimCommand.Batch(
            lines(document).map { BimCommand.RemoveDrafting(it.id) } + lines.map { BimCommand.PutDrafting(it) }
        )
    }

    /** Quita todos los ejes. */
    fun clear(document: BimDocument): BimCommand =
        BimCommand.Batch(lines(document).map { BimCommand.RemoveDrafting(it.id) })

    /** La rejilla actual, para editarla; nulo si no hay ejes. */
    fun spec(document: BimDocument): BimGridSpec? {
        val all = lines(document)
        val numbered = all.filter { it.label.toIntOrNull() != null }
        val lettered = all.filter { it.label.toIntOrNull() == null }
        val first = lettered.firstOrNull { it.label == "A" } ?: return null
        val one = numbered.firstOrNull { it.label == "1" } ?: return null
        val angle = atan2(first.end.yMm - first.start.yMm, first.end.xMm - first.start.xMm)
        val c = cos(angle)
        val s = sin(angle)
        fun u(p: BimPoint2) = p.xMm * c + p.yMm * s
        fun v(p: BimPoint2) = -p.xMm * s + p.yMm * c
        fun gaps(values: List<Double>) =
            values.sorted().zipWithNext { low, high -> Math.round((high - low) * 1000.0) / 1000.0 }
        val cross = BimPoint2(u(one.start) * c - v(first.start) * s, u(one.start) * s + v(first.start) * c)
        return BimGridSpec(
            gaps(numbered.map { u(it.start) }), gaps(lettered.map { v(it.start) }), cross,
            Math.toDegrees(angle)
        )
    }

    /** Cruces entre ejes. */
    fun crossings(lines: List<BimGridLine>): List<BimPoint2> = lines.indices.flatMap { i ->
        (i + 1 until lines.size).mapNotNull { j -> crossing(lines[i], lines[j]) }
    }

    private fun crossing(a: BimGridLine, b: BimGridLine): BimPoint2? {
        val ax = a.end.xMm - a.start.xMm
        val ay = a.end.yMm - a.start.yMm
        val bx = b.end.xMm - b.start.xMm
        val by = b.end.yMm - b.start.yMm
        val det = ax * by - ay * bx
        if (kotlin.math.abs(det) < 1e-6) return null
        val t = ((b.start.xMm - a.start.xMm) * by - (b.start.yMm - a.start.yMm) * bx) / det
        val s = ((b.start.xMm - a.start.xMm) * ay - (b.start.yMm - a.start.yMm) * ax) / det
        if (t < 0.0 || t > 1.0 || s < 0.0 || s > 1.0) return null
        // Redondeo a la milésima: un eje girado no debe dejar restos de coma flotante.
        fun clean(value: Double) = Math.round(value * 1000.0) / 1000.0
        return BimPoint2(clean(a.start.xMm + ax * t), clean(a.start.yMm + ay * t))
    }

    private fun letter(index: Int): String =
        if (index < 26) ('A' + index).toString() else ('A' + index / 26 - 1).toString() + ('A' + index % 26)
}
