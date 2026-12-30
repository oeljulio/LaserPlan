package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs

/**
 * Nudos de las vigas con cotas propias, como en obra: cada viga llega a la cara
 * exterior del pilar, las vigas que se cruzan forman un solo volumen y el pilar
 * muere contra su cara inferior. No cambia ejes ni cotas del modelo.
 */
internal class BimBeamNodes private constructor(
    private val footprints: Map<BimBuildingId, List<BimPoint2>>, val pieces: List<Piece>
) {
    /** Trozo de planta con una sola cara superior y una sola cara inferior, ambas planas. */
    class Piece(
        val rings: List<List<BimPoint2>>, val owner: BimBuildingId,
        val top: (BimPoint2) -> Double, val bottom: (BimPoint2) -> Double
    )

    /** Parte de la cabeza de un pilar y la cota a la que termina en cada punto. */
    class Head(val rings: List<List<BimPoint2>>, val top: (BimPoint2) -> Double)

    /** Cabeza de un pilar: a partir de [from] (o por debajo) sube cada parte hasta su remate. */
    class Cap(val from: Double, val heads: List<Head>)

    fun footprint(id: BimBuildingId): List<BimPoint2>? = footprints[id]

    /** Cómo termina [span] si llega a un nudo; null si no lo toca o lo atraviesa. */
    fun cap(span: BimStoreys.ColumnSpan): Cap? {
        val touched = pieces.flatMap { piece ->
            BimRoomGeometry.common(span.footprint, piece.rings.first())
                .filter { abs(BimRoomGeometry.signedArea(it)) > MIN_AREA_MM2 }
                .map { piece to it }
        }.filter { (piece, ring) ->
            val low = ring.minOf { piece.bottom(it) }
            span.base < low - 1.0 && span.top >= low - REACH_MM && span.top <= ring.maxOf { piece.top(it) } + REACH_MM
        }
        if (touched.isEmpty()) return null
        val from = minOf(span.top, touched.minOf { (piece, ring) -> ring.minOf { piece.bottom(it) } })
        val heads = touched.map { (piece, ring) -> Head(listOf(ring), piece.bottom) }
        // Lo que sobresale de las vigas no pasa por encima de su cara superior.
        val rest = BimRoomGeometry.minus(span.footprint, touched.map { it.second })
            .filter { abs(BimRoomGeometry.signedArea(it.first())) > MIN_AREA_MM2 }
            .map { rings -> Head(rings) { p -> minOf(span.top, touched.maxOf { it.first.top(p) }) } }
        return Cap(from, heads + rest)
    }

    /** Volumen de los trozos y las aristas vistas, sin rayas entre trozos enrasados. */
    fun mesh(triangles: MutableMap<BimBuildingId, MutableList<BimPoint3>>,
             edges: MutableMap<BimBuildingId, MutableList<BimPoint3>>) {
        val corners = HashMap<Pair<Long, Long>, MutableList<Triple<BimPoint2, BimPoint2, Piece>>>()
        for (piece in pieces) {
            val mine = triangles.getOrPut(piece.owner) { ArrayList() }
            val lines = edges.getOrPut(piece.owner) { ArrayList() }
            BimSceneBuilder.solid(piece.rings, piece.bottom, piece.top, mine, ArrayList())
            for (ring in piece.rings) for (i in ring.indices) {
                for ((a, b) in split(ring[i], ring[(i + 1) % ring.size])) {
                    val length = a.distanceTo(b)
                    if (length < 0.5) continue
                    // El anillo exterior es antihorario y los huecos horarios: fuera queda a la derecha.
                    val outside = BimPoint2(
                        (a.xMm + b.xMm) / 2.0 + (b.yMm - a.yMm) / length * PROBE_MM,
                        (a.yMm + b.yMm) / 2.0 - (b.xMm - a.xMm) / length * PROBE_MM
                    )
                    val other = pieces.firstOrNull { it !== piece && contains(it, outside) }
                    val middle = BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0)
                    fun line(z: (BimPoint2) -> Double) {
                        lines += BimPoint3(a.xMm, a.yMm, z(a))
                        lines += BimPoint3(b.xMm, b.yMm, z(b))
                    }
                    if (other == null) {
                        line(piece.top)
                        line(piece.bottom)
                        corners.getOrPut(key(a)) { ArrayList() } += Triple(a, b, piece)
                        corners.getOrPut(key(b)) { ArrayList() } += Triple(b, a, piece)
                    } else {
                        // Solo el escalón entre dos trozos se ve, y lo dibuja el que sobresale.
                        if (piece.top(middle) > other.top(middle) + 1.0) line(piece.top)
                        if (piece.bottom(middle) < other.bottom(middle) - 1.0) line(piece.bottom)
                    }
                }
            }
        }
        for (sides in corners.values) {
            val (at, far, piece) = sides.first()
            val corner = sides.any { (_, to, _) ->
                abs((far.xMm - at.xMm) * (to.yMm - at.yMm) - (far.yMm - at.yMm) * (to.xMm - at.xMm)) >
                    0.01 * at.distanceTo(far) * at.distanceTo(to)
            }
            if (!corner) continue
            val lines = edges.getOrPut(piece.owner) { ArrayList() }
            lines += BimPoint3(at.xMm, at.yMm, sides.minOf { it.third.bottom(at) })
            lines += BimPoint3(at.xMm, at.yMm, sides.maxOf { it.third.top(at) })
        }
    }

    /** Parte un lado en los vértices de otros trozos que caen sobre él. */
    private fun split(a: BimPoint2, b: BimPoint2): List<Pair<BimPoint2, BimPoint2>> {
        val length = a.distanceTo(b)
        if (length < 0.5) return emptyList()
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        val cuts = pieces.flatMap { piece -> piece.rings.flatten() }.filter {
            val along = (it.xMm - a.xMm) * ux + (it.yMm - a.yMm) * uy
            along > 0.5 && along < length - 0.5 && abs((it.xMm - a.xMm) * uy - (it.yMm - a.yMm) * ux) < 0.1
        }.sortedBy { (it.xMm - a.xMm) * ux + (it.yMm - a.yMm) * uy }
        return (listOf(a) + cuts + b).zipWithNext()
    }

    companion object {
        /** Holgura con la que un pilar se considera parte del nudo. */
        private const val REACH_MM = 60.0
        private const val MIN_AREA_MM2 = 100.0
        private const val PROBE_MM = 0.5

        private fun key(p: BimPoint2) = Math.round(p.xMm * 10.0) to Math.round(p.yMm * 10.0)

        private fun contains(piece: Piece, p: BimPoint2) =
            BimRoomGeometry.shellAt(listOf(piece.rings.first()), p) != null &&
                piece.rings.drop(1).none { BimRoomGeometry.shellAt(listOf(it.reversed()), p) != null }

        private class Member(
            val beam: BimBeam, val ring: List<BimPoint2>, val top: (BimPoint2) -> Double, val sloped: Boolean
        ) {
            val bottom: (BimPoint2) -> Double = { top(it) - beam.depthMm }
        }

        private class Atom(val rings: List<List<BimPoint2>>, val members: List<Member>)

        fun of(document: BimDocument, columns: List<BimStoreys.ColumnSpan>): BimBeamNodes {
            val beams = document.elements().filterIsInstance<BimBeam>().filter { it.inclined }
            // Las inclinadas pasan enteras: van primero y dan nombre al nudo.
            val members = beams.map { beam ->
                Member(
                    beam, extended(document, beam, beams, columns), BimBeams.surface(document, beam),
                    abs(beam.startTopMm!! - beam.endTopMm!!) > 0.5
                )
            }.sortedWith(compareBy<Member>({ !it.sloped }, { it.beam.id.value }))
            var atoms = emptyList<Atom>()
            for (member in members) {
                // Solo se funden vigas que además se cruzan en altura.
                val next = ArrayList<Atom>()
                val taken = ArrayList<List<BimPoint2>>()
                for (atom in atoms) {
                    val shared = BimRoomGeometry.common(atom.rings.first(), member.ring).filter { ring ->
                        abs(BimRoomGeometry.signedArea(ring)) > MIN_AREA_MM2 && atom.members.any { other ->
                            ring.any { other.bottom(it) < member.top(it) && member.bottom(it) < other.top(it) }
                        }
                    }
                    if (shared.isEmpty()) {
                        next += atom
                        continue
                    }
                    shared.forEach { next += Atom(listOf(it), atom.members + member) }
                    BimRoomGeometry.minus(atom.rings.first(), atom.rings.drop(1).map { it.reversed() } + shared)
                        .forEach { next += Atom(it, atom.members) }
                    taken += shared
                }
                BimRoomGeometry.minus(member.ring, taken).forEach { next += Atom(it, listOf(member)) }
                atoms = next.filter { abs(BimRoomGeometry.signedArea(it.rings.first())) > MIN_AREA_MM2 }
            }
            return BimBeamNodes(members.associate { it.beam.id to it.ring }, atoms.flatMap(::pieces))
        }

        /** Una cara superior (la inclinada manda) y la inferior más baja, partiendo donde se cruzan. */
        private fun pieces(atom: Atom): List<Piece> {
            val leading = atom.members.filter { it.sloped }.ifEmpty { atom.members }
            var parts = listOf(atom.rings)
            for (group in listOf(leading.map { it.top }, atom.members.map { it.bottom })) {
                for (i in group.indices) for (j in i + 1 until group.size) {
                    parts = parts.flatMap { rings ->
                        val values = rings.first().map { group[i](it) - group[j](it) }
                        if (values.all { it >= -0.5 } || values.all { it <= 0.5 }) listOf(rings)
                        else listOf(1.0, -1.0).map { sign ->
                            rings.map { BimBuildingGeometry.clip(it) { p -> sign * (group[i](p) - group[j](p)) } }
                                .filter { it.size >= 3 }
                        }.filter { it.isNotEmpty() }
                    }
                }
            }
            return parts.map { rings ->
                val x = rings.first().sumOf { it.xMm } / rings.first().size
                val y = rings.first().sumOf { it.yMm } / rings.first().size
                val middle = BimPoint2(x, y)
                Piece(
                    rings, atom.members.first().beam.id,
                    leading.maxByOrNull { it.top(middle) }!!.top,
                    atom.members.minByOrNull { it.bottom(middle) }!!.bottom
                )
            }
        }

        /** Planta de la viga, alargada hasta la cara exterior del pilar o de la viga que la remata. */
        private fun extended(
            document: BimDocument, beam: BimBeam, beams: List<BimBeam>, columns: List<BimStoreys.ColumnSpan>
        ): List<BimPoint2> {
            val length = beam.location.distanceTo(beam.end)
            val ux = (beam.end.xMm - beam.location.xMm) / length
            val uy = (beam.end.yMm - beam.location.yMm) / length
            val half = beam.widthMm / 2.0
            val surface = BimBeams.surface(document, beam)
            val plain = BimBeams.footprint(document, beam)
            fun extra(at: BimPoint2, ix: Double, iy: Double, already: Double): Double {
                val top = surface(at)
                val faces = columns.filter {
                    it.column.location.distanceTo(at) < 1.0 && it.base < top - beam.depthMm &&
                        it.top >= top - beam.depthMm - REACH_MM
                }.flatMap { span -> span.footprint.map { (it.xMm - at.xMm) * ix + (it.yMm - at.yMm) * iy } }
                val others = beams.filter { other ->
                    other.id != beam.id && other.levelId == beam.levelId &&
                        (other.location.distanceTo(at) < 1.0 || other.end.distanceTo(at) < 1.0)
                }.map { other ->
                    val l = other.location.distanceTo(other.end)
                    // Cuánto ocupa la otra viga, con su desvío, a lo largo de este eje.
                    val across = (other.end.xMm - other.location.xMm) / l * iy -
                        (other.end.yMm - other.location.yMm) / l * ix
                    abs(across) * other.widthMm / 2.0 + across * other.offsetMm
                }
                return (faces + others + already).maxOrNull() ?: already
            }
            fun joinedBy(at: BimPoint2, ix: Double, iy: Double) =
                plain.maxOf { (it.xMm - at.xMm) * ix + (it.yMm - at.yMm) * iy }.coerceAtLeast(0.0)
            val from = -extra(beam.location, -ux, -uy, joinedBy(beam.location, -ux, -uy))
            val to = length + extra(beam.end, ux, uy, joinedBy(beam.end, ux, uy))
            fun point(along: Double, side: Double) = BimPoint2(
                beam.location.xMm + ux * along - uy * (side + beam.offsetMm),
                beam.location.yMm + uy * along + ux * (side + beam.offsetMm)
            )
            return listOf(point(from, -half), point(to, -half), point(to, half), point(from, half))
        }
    }
}
