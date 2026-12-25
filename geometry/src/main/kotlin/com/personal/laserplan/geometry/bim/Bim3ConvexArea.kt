package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.bim.Bim3ExactGeometry.Rational

/**
 * Áreas exactas de uniones de polígonos convexos por recorte con semiplanos.
 *
 * No usa el arreglo planar ni sus caras: es la referencia independiente con la
 * que se comprueban cobertura, volumen y oclusión. Los polígonos son
 * antihorarios y los resultados no dependen de tolerancias.
 */
internal object Bim3ConvexArea {
    /** Polígono convexo antihorario con su caja. */
    class Convex(val corners: List<Bim3ExactPoint>) {
        val box = Box.of(corners)
        fun doubleArea(): Rational = Bim3ExactGeometry.doubleArea(corners)
    }

    /** Doble del área de un conjunto de piezas disjuntas. */
    fun doubleArea(pieces: List<Convex>): Rational =
        pieces.fold(Rational.ZERO) { sum, piece -> sum + piece.doubleArea() }

    /** [pieces] menos el cerrado de cada polígono de [cutters]; el resultado son piezas disjuntas. */
    fun subtract(pieces: List<Convex>, cutters: List<Convex>): List<Convex> {
        var remaining = pieces
        for (cutter in cutters) {
            remaining = remaining.flatMap { piece ->
                if (!piece.box.touches(cutter.box)) listOf(piece) else subtractOne(piece, cutter)
            }
        }
        return remaining
    }

    /** Doble del área de la unión de todas las piezas, cada punto contado una vez. */
    fun unionDoubleArea(pieces: List<Convex>): Rational {
        val covered = ArrayList<Convex>(pieces.size)
        var total = Rational.ZERO
        for (piece in pieces) {
            total += doubleArea(subtract(listOf(piece), covered.filter { it.box.touches(piece.box) }))
            covered += piece
        }
        return total
    }

    private fun subtractOne(piece: Convex, cutter: Convex): List<Convex> {
        val outside = ArrayList<Convex>()
        var inside = piece.corners
        for (index in cutter.corners.indices) {
            if (inside.isEmpty()) break
            val from = cutter.corners[index]
            val to = cutter.corners[(index + 1) % cutter.corners.size]
            clip(inside, from, to, keep = -1).let { if (it.isNotEmpty()) outside += Convex(it) }
            inside = clip(inside, from, to, keep = 1)
        }
        // Sin intersección de área positiva no se fragmenta la pieza.
        return if (inside.isEmpty()) listOf(piece) else outside
    }

    /** Parte de [polygon] en el semiplano cerrado [keep] de la recta [from]→[to]; vacía si no tiene área. */
    private fun clip(
        polygon: List<Bim3ExactPoint>, from: Bim3ExactPoint, to: Bim3ExactPoint, keep: Int
    ): List<Bim3ExactPoint> {
        val sides = polygon.map { Bim3ExactPoint.orientation(from, to, it) * keep }
        if (sides.none { it > 0 }) return emptyList()
        if (sides.none { it < 0 }) return polygon
        val result = ArrayList<Bim3ExactPoint>(polygon.size + 1)
        for (index in polygon.indices) {
            val next = (index + 1) % polygon.size
            if (sides[index] >= 0) result += polygon[index]
            if (sides[index] * sides[next] < 0) result += intersection(polygon[index], polygon[next], from, to)
        }
        return result
    }

    private fun intersection(
        a: Bim3ExactPoint, b: Bim3ExactPoint, c: Bim3ExactPoint, d: Bim3ExactPoint
    ): Bim3ExactPoint {
        val first = Bim3ExactPoint.line(a, b)
        val second = Bim3ExactPoint.line(c, d)
        return Bim3ExactPoint.reduced(
            first.second * second.third - first.third * second.second,
            first.third * second.first - first.first * second.third,
            first.first * second.second - first.second * second.first
        )
    }
}
