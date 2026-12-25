package com.personal.laserplan.geometry.bim

import java.math.BigDecimal
import java.math.BigInteger

/**
 * Punto racional exacto del plano XY (mm), en coordenadas homogéneas enteras
 * `(x/w, y/w)` con `w > 0` y sin factor común.
 *
 * Dos puntos son iguales solo si son matemáticamente el mismo. No hay
 * tolerancias, cotas ULP ni redondeo en la igualdad ni en los predicados.
 * Fuera del módulo es un valor opaco.
 */
class Bim3ExactPoint private constructor(
    internal val x: BigInteger,
    internal val y: BigInteger,
    internal val w: BigInteger
) {
    override fun equals(other: Any?): Boolean =
        other is Bim3ExactPoint && x == other.x && y == other.y && w == other.w

    override fun hashCode(): Int = 31 * (31 * x.hashCode() + y.hashCode()) + w.hashCode()

    override fun toString(): String = rounded().let { "(${it.xMm}, ${it.yMm})" }

    /** Representación Double publicada; nunca se usa para decidir identidad. */
    internal fun rounded(): BimPoint2 {
        fun ratio(value: BigInteger) =
            BigDecimal(value).divide(BigDecimal(w), java.math.MathContext.DECIMAL128).toDouble()
        return BimPoint2(ratio(x), ratio(y))
    }

    internal companion object {
        fun of(x: BigDecimal, y: BigDecimal): Bim3ExactPoint {
            val scale = maxOf(x.scale(), y.scale(), 0)
            return reduced(
                x.setScale(scale).unscaledValue(), y.setScale(scale).unscaledValue(),
                BigInteger.TEN.pow(scale)
            )
        }

        fun reduced(x: BigInteger, y: BigInteger, w: BigInteger): Bim3ExactPoint {
            require(w.signum() != 0) { "Un punto del infinito no es una intersección." }
            var divisor = x.gcd(y).gcd(w)
            if (w.signum() < 0) divisor = divisor.negate()
            return Bim3ExactPoint(x / divisor, y / divisor, w / divisor)
        }

        /** Coeficientes (a, b, c) de la recta que pasa por dos puntos. */
        fun line(a: Bim3ExactPoint, b: Bim3ExactPoint): Triple<BigInteger, BigInteger, BigInteger> =
            Triple(a.y * b.w - a.w * b.y, a.w * b.x - a.x * b.w, a.x * b.y - a.y * b.x)

        /** Signo del giro a→b→c: positivo a la izquierda, cero si son colineales. */
        fun orientation(a: Bim3ExactPoint, b: Bim3ExactPoint, c: Bim3ExactPoint): Int =
            (a.x * (b.y * c.w - b.w * c.y) - a.y * (b.x * c.w - b.w * c.x) +
                a.w * (b.x * c.y - b.y * c.x)).signum()
    }
}

/** Segmento fuente con la identidad semántica de la que procede. */
internal data class Bim3SourceSegment(
    val start: Bim3ExactPoint,
    val end: Bim3ExactPoint,
    val featureKey: String
) {
    init { require(start != end) { "Segmento fuente de longitud nula." } }
}

/** Contorno de una región: bucle exterior antihorario y huecos horarios, por índice de vértice. */
internal data class Bim3PlanarPolygon(
    val outer: List<Int>,
    val holes: List<List<Int>>,
    val faces: Set<Int>
)

/** Caja alineada en Double; filtro conservador previo a los predicados exactos. */
internal class Box(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double) {
    /** Las cajas cerradas se tocan; un falso descarta cualquier intersección exacta. */
    fun touches(other: Box): Boolean =
        minX <= other.maxX && other.minX <= maxX && minY <= other.maxY && other.minY <= maxY

    companion object {
        fun of(points: List<Bim3ExactPoint>): Box {
            val rounded = points.map { it.rounded() }
            return Box(
                rounded.minOf { it.xMm }, rounded.minOf { it.yMm },
                rounded.maxOf { it.xMm }, rounded.maxOf { it.yMm }
            )
        }
    }
}

/**
 * Arreglo planar exacto de un conjunto de segmentos fuente.
 *
 * Cada par de segmentos se interseca una sola vez y todas las caras reutilizan
 * el mismo vértice, con su posición y las features que pasan por él. Las
 * aristas heredan las features de sus segmentos. Es inmutable y determinista:
 * no depende del orden de entrada.
 *
 * Sustituye al overlay JTS en el kernel de muros (contratos BIM-3 §7.1.1):
 * conserva la procedencia por arista y decide en enteros de precisión
 * arbitraria, sin tolerancias. La exactitud se refiere a los segmentos
 * recibidos, no a cómo se construyeron. Unidades: mm.
 *
 * El grafo debe ser conexo y sin aristas colgantes (contornos cerrados); en
 * otro caso lanza [IllegalArgumentException].
 */
internal class Bim3PlanarArrangement(source: List<Bim3SourceSegment>) {
    private val exact: List<Bim3ExactPoint>
    /** Posición publicada de cada vértice, en mm. */
    val points: List<BimPoint2> by lazy { exact.map { it.rounded() } }
    /** Features ordenadas que pasan por cada vértice. */
    val vertexFeatures: List<List<String>>
    private val edgeFeatureSets: Map<Pair<Int, Int>, List<String>>
    /** Caras acotadas como bucles antihorarios de vértices. */
    val faces: List<List<Int>>
    private val faceByDirectedEdge: Map<Pair<Int, Int>, Int>
    private val order: List<List<Int>>

    init {
        val segments = source.sortedBy { it.featureKey }
        val incident = segments.map { linkedSetOf(it.start, it.end) }
        // Cajas redondeadas: el redondeo es monótono, así que nunca descartan un cruce real.
        val boxes = segments.map { Box.of(listOf(it.start, it.end)) }
        for (i in segments.indices) {
            for (j in i + 1 until segments.size) {
                if (!boxes[i].touches(boxes[j])) continue
                val first = segments[i]
                val second = segments[j]
                val lineA = Bim3ExactPoint.line(first.start, first.end)
                val lineB = Bim3ExactPoint.line(second.start, second.end)
                val x = lineA.second * lineB.third - lineA.third * lineB.second
                val y = lineA.third * lineB.first - lineA.first * lineB.third
                val w = lineA.first * lineB.second - lineA.second * lineB.first
                if (w.signum() != 0) {
                    val point = Bim3ExactPoint.reduced(x, y, w)
                    if (contains(first, point) && contains(second, point)) {
                        incident[i].add(point)
                        incident[j].add(point)
                    }
                } else {
                    // Paralelos: solo los colineales comparten puntos, sus extremos.
                    listOf(second.start, second.end).filter { contains(first, it) }
                        .forEach { incident[i].add(it) }
                    listOf(first.start, first.end).filter { contains(second, it) }
                        .forEach { incident[j].add(it) }
                }
            }
        }

        val featuresByPoint = LinkedHashMap<Bim3ExactPoint, MutableSet<String>>()
        segments.forEachIndexed { index, segment ->
            incident[index].forEach {
                featuresByPoint.getOrPut(it) { sortedSetOf() }.add(segment.featureKey)
            }
        }
        exact = featuresByPoint.keys.toList()
        vertexFeatures = featuresByPoint.values.map { it.toList() }
        val index = exact.withIndex().associate { it.value to it.index }

        val edges = LinkedHashMap<Pair<Int, Int>, MutableSet<String>>()
        segments.forEachIndexed { segmentIndex, segment ->
            val dx = segment.end.x * segment.start.w - segment.start.x * segment.end.w
            val dy = segment.end.y * segment.start.w - segment.start.y * segment.end.w
            val chain = incident[segmentIndex].sortedWith { a, b ->
                ((a.x * dx + a.y * dy) * b.w).compareTo((b.x * dx + b.y * dy) * a.w)
            }.map { index.getValue(it) }
            chain.zipWithNext().forEach { (u, v) ->
                edges.getOrPut(key(u, v)) { sortedSetOf() }.add(segment.featureKey)
            }
        }
        edgeFeatureSets = edges.mapValues { it.value.toList() }

        val neighbours = List(exact.size) { ArrayList<Int>() }
        edges.keys.forEach { (u, v) -> neighbours[u] += v; neighbours[v] += u }
        order = neighbours.mapIndexed { vertex, list ->
            list.sortedWith { a, b -> compareAngle(vertex, a, b) }
        }

        val found = ArrayList<List<Int>>()
        val owner = HashMap<Pair<Int, Int>, Int>()
        val visited = HashSet<Pair<Int, Int>>()
        var outerFaces = 0
        for (start in edges.keys.flatMap { listOf(it, it.second to it.first) }) {
            if (start in visited) continue
            val loop = ArrayList<Int>()
            var current = start
            while (visited.add(current)) {
                loop += current.first
                current = current.second to nextClockwise(current.second, current.first, order[current.second])
            }
            require(current == start && loop.distinct().size == loop.size) {
                "El arreglo planar tiene una cara no simple."
            }
            if (isCounterClockwise(loop)) {
                loop.indices.forEach { owner[loop[it] to loop[(it + 1) % loop.size]] = found.size }
                found += loop
            } else {
                outerFaces++
            }
        }
        require(outerFaces == 1) { "El arreglo planar no es conexo." }
        faces = found
        faceByDirectedEdge = owner
    }

    /** Posición exacta del vértice del arreglo. */
    fun exactPoint(vertex: Int): Bim3ExactPoint = exact[vertex]

    /**
     * Área orientada exacta (mm²) de un conjunto de bucles, redondeada solo al
     * publicarse: los contornos antihorarios suman y los huecos restan.
     */
    fun areaMm2(loops: List<List<Int>>): Double {
        val twice = doubleArea(loops)
        return BigDecimal(twice.numerator)
            .divide(BigDecimal(twice.denominator * BigInteger.TWO), java.math.MathContext.DECIMAL128)
            .toDouble()
    }

    /** Dos veces el área orientada exacta (mm²) de los bucles; los huecos restan. */
    fun doubleArea(loops: List<List<Int>>): Bim3ExactGeometry.Rational =
        loops.fold(Bim3ExactGeometry.Rational.ZERO) { sum, loop ->
            sum + Bim3ExactGeometry.doubleArea(loop.map { exact[it] })
        }

    /** Hay alguna arista común entre dos conjuntos disjuntos de caras. */
    fun shareEdge(first: Set<Int>, second: Set<Int>): Boolean = first.any { face ->
        val loop = faces[face]
        loop.indices.any { faceByDirectedEdge[loop[(it + 1) % loop.size] to loop[it]] in second }
    }

    /** Features de la arista, en cualquiera de sus sentidos. */
    fun edgeFeatures(u: Int, v: Int): List<String> =
        requireNotNull(edgeFeatureSets[key(u, v)]) { "Arista ajena al arreglo planar." }

    /** Indica si toda la cara está en el cerrado de un polígono convexo antihorario. */
    fun isInside(face: Int, convex: List<Bim3ExactPoint>): Boolean = faces[face].all { vertex ->
        convex.indices.all {
            Bim3ExactPoint.orientation(convex[it], convex[(it + 1) % convex.size], exact[vertex]) >= 0
        }
    }

    /**
     * Contornos de la unión de [selected], una entrada por componente conectada
     * por aristas. Las aristas entre dos caras seleccionadas se cancelan.
     */
    fun polygons(selected: Set<Int>): List<Bim3PlanarPolygon> {
        val remaining = selected.sorted().toMutableSet()
        val result = ArrayList<Bim3PlanarPolygon>()
        while (remaining.isNotEmpty()) {
            val component = LinkedHashSet<Int>()
            val queue = ArrayDeque(listOf(remaining.first()))
            while (queue.isNotEmpty()) {
                val face = queue.removeFirst()
                if (!remaining.remove(face)) continue
                component += face
                val loop = faces[face]
                loop.indices.forEach {
                    val twin = faceByDirectedEdge[loop[(it + 1) % loop.size] to loop[it]]
                    if (twin != null && twin in remaining) queue.add(twin)
                }
            }
            result += polygon(component)
        }
        return result
    }

    private fun polygon(component: Set<Int>): Bim3PlanarPolygon {
        val boundary = LinkedHashSet<Pair<Int, Int>>()
        for (face in component) {
            val loop = faces[face]
            for (i in loop.indices) {
                val edge = loop[i] to loop[(i + 1) % loop.size]
                if (faceByDirectedEdge[edge.second to edge.first] !in component) boundary += edge
            }
        }
        val outgoing = boundary.groupBy({ it.first }, { it.second })
        val pending = boundary.toMutableSet()
        val loops = ArrayList<List<Int>>()
        while (pending.isNotEmpty()) {
            val start = pending.first()
            val loop = ArrayList<Int>()
            var current = start
            while (pending.remove(current)) {
                loop += current.first
                val available = outgoing.getValue(current.second).toSet()
                // Misma regla angular que las caras: en un contacto puntual no se cruzan bucles.
                val candidates = order[current.second].filter { it in available || it == current.first }
                current = current.second to nextClockwise(current.second, current.first, candidates)
            }
            require(current == start) { "El contorno de la unión no cierra." }
            loops += loop
        }
        val outer = loops.filter(::isCounterClockwise)
        require(outer.size == 1) { "Una región conectada debe tener un único contorno exterior." }
        return Bim3PlanarPolygon(outer.single(), loops.filter { it !== outer.single() }, component)
    }

    private fun nextClockwise(vertex: Int, from: Int, sorted: List<Int>): Int {
        val position = sorted.indexOf(from)
        check(position >= 0) { "Vecino ausente en el vértice $vertex." }
        return sorted[(position - 1 + sorted.size) % sorted.size]
    }

    private fun key(u: Int, v: Int): Pair<Int, Int> = if (u < v) u to v else v to u

    /** El punto ya está en la recta; comprueba que cae entre los extremos. */
    private fun contains(segment: Bim3SourceSegment, point: Bim3ExactPoint): Boolean {
        val (a, b, c) = Bim3ExactPoint.line(segment.start, segment.end)
        if ((a * point.x + b * point.y + c * point.w).signum() != 0) return false
        fun between(value: (Bim3ExactPoint) -> BigInteger): Boolean {
            val fromStart = (value(point) * segment.start.w - value(segment.start) * point.w).signum()
            val fromEnd = (value(point) * segment.end.w - value(segment.end) * point.w).signum()
            return fromStart * fromEnd <= 0
        }
        return between { it.x } && between { it.y }
    }

    /** Orden antihorario exacto de los vecinos alrededor de un vértice. */
    private fun compareAngle(vertex: Int, a: Int, b: Int): Int {
        fun upper(other: Int): Int {
            val origin = exact[vertex]
            val target = exact[other]
            val dy = (target.y * origin.w - origin.y * target.w).signum()
            val dx = (target.x * origin.w - origin.x * target.w).signum()
            return if (dy > 0 || (dy == 0 && dx > 0)) 0 else 1
        }
        val half = upper(a).compareTo(upper(b))
        return if (half != 0) half else -Bim3ExactPoint.orientation(exact[vertex], exact[a], exact[b])
    }

    private fun isCounterClockwise(loop: List<Int>): Boolean {
        // El signo se decide en el vértice lexicográficamente menor, que es convexo.
        val lowest = loop.indices.minWith { i, j ->
            val a = exact[loop[i]]
            val b = exact[loop[j]]
            val byX = (a.x * b.w).compareTo(b.x * a.w)
            if (byX != 0) byX else (a.y * b.w).compareTo(b.y * a.w)
        }
        val previous = exact[loop[(lowest - 1 + loop.size) % loop.size]]
        val next = exact[loop[(lowest + 1) % loop.size]]
        return Bim3ExactPoint.orientation(previous, exact[loop[lowest]], next) > 0
    }
}
