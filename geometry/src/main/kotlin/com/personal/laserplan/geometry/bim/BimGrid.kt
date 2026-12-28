package com.personal.laserplan.geometry.bim

import kotlin.math.abs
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

    private fun numbered(line: BimGridLine) = line.label.toIntOrNull() != null

    /** Dirección en la que se mueve un eje: los números hacia la derecha, las letras hacia arriba. */
    fun normal(line: BimGridLine): Pair<Double, Double> {
        val length = line.start.distanceTo(line.end)
        val dx = (line.end.xMm - line.start.xMm) / length
        val dy = (line.end.yMm - line.start.yMm) / length
        return if (numbered(line)) dy to -dx else -dy to dx
    }

    private fun position(line: BimGridLine, normal: Pair<Double, Double>) =
        line.start.xMm * normal.first + line.start.yMm * normal.second

    private fun clean(point: BimPoint2) = BimPoint2(
        Math.round(point.xMm * 1000.0) / 1000.0, Math.round(point.yMm * 1000.0) / 1000.0
    )

    private fun shifted(point: BimPoint2, normal: Pair<Double, Double>, delta: Double) =
        clean(BimPoint2(point.xMm + normal.first * delta, point.yMm + normal.second * delta))

    /**
     * Desplaza [delta] mm el eje [id]. Con [withElements] se llevan también los
     * pilares y los nudos de muro situados sobre él, en todas las plantas.
     */
    fun move(document: BimDocument, id: BimDraftingId, delta: Double, withElements: Boolean): BimCommand {
        val line = find(document, id)
        val normal = normal(line)
        val moved = line.copy(start = shifted(line.start, normal, delta), end = shifted(line.end, normal, delta))
        val commands = ArrayList<BimCommand>()
        commands += arrange(document, lines(document).map { if (it.id == id) moved else it })
        if (withElements) {
            val at = position(line, normal)
            fun on(p: BimPoint2) = abs(p.xMm * normal.first + p.yMm * normal.second - at) <= 5.0
            document.nodes().filter { on(it.position) }.forEach {
                commands += BimCommand.PutNode(it.copy(position = shifted(it.position, normal, delta)))
            }
            document.elements().filterIsInstance<BimColumn>().filter { on(it.location) }.forEach {
                commands += BimCommand.PutElement(it.copy(location = shifted(it.location, normal, delta)))
            }
        }
        return BimCommand.Batch(commands)
    }

    /** Añade un eje paralelo a [reference], a [offset] mm (negativo: antes). */
    fun add(document: BimDocument, reference: BimDraftingId, offset: Double): BimCommand {
        val line = find(document, reference)
        if (abs(offset) < MIN_SPACING_MM) throw BimModelException("El eje nuevo debe quedar a 100 mm o más.")
        if (lines(document).count { numbered(it) == numbered(line) } >= MAX_AXES) {
            throw BimModelException("Demasiados ejes.")
        }
        val normal = normal(line)
        val added = line.copy(
            id = BimDraftingId.generate(),
            start = shifted(line.start, normal, offset), end = shifted(line.end, normal, offset)
        )
        return BimCommand.Batch(arrange(document, lines(document) + added))
    }

    /** Quita un eje y renumera el resto. */
    fun remove(document: BimDocument, id: BimDraftingId): BimCommand {
        find(document, id)
        return BimCommand.Batch(
            listOf<BimCommand>(BimCommand.RemoveDrafting(id)) + arrange(document, lines(document).filter { it.id != id })
        )
    }

    private fun find(document: BimDocument, id: BimDraftingId): BimGridLine =
        lines(document).firstOrNull { it.id == id } ?: throw BimModelException("Ese eje ya no existe.")

    /** Renumera cada familia por posición y ajusta el largo a la otra; solo devuelve lo que cambia. */
    private fun arrange(document: BimDocument, all: List<BimGridLine>): List<BimCommand> {
        val old = lines(document).associateBy { it.id }
        val families = all.groupBy { numbered(it) }.mapValues { (_, family) ->
            val normal = normal(family.first())
            val sorted = family.sortedBy { position(it, normal) }
            if (sorted.zipWithNext().any { (a, b) -> position(b, normal) - position(a, normal) < MIN_SPACING_MM }) {
                throw BimModelException("Dos ejes quedarían a menos de 100 mm.")
            }
            sorted.mapIndexed { i, line ->
                line.copy(label = if (numbered(line)) (i + 1).toString() else letter(i))
            }
        }
        return families.flatMap { (isNumbered, family) ->
            val other = families[!isNumbered]
            family.map { line ->
                if (other == null) return@map line
                // Posición de la otra familia medida a lo largo de este eje.
                val across = normal(other.first())
                val span = other.map { position(it, across) }
                val here = position(line, across)
                shiftedEnds(line, across, span.min() - OVERHANG_MM - here, span.max() + OVERHANG_MM - here)
            }
        }.filter { old[it.id] != it }.map { BimCommand.PutDrafting(it) }
    }

    private fun shiftedEnds(line: BimGridLine, along: Pair<Double, Double>, from: Double, to: Double) =
        line.copy(start = shifted(line.start, along, from), end = shifted(line.start, along, to))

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
        if (abs(det) < 1e-6) return null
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
