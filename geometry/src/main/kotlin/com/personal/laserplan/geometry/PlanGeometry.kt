package com.personal.laserplan.geometry

/**
 * Utilidades geométricas puras para planos de vivienda 2D.
 *
 * Este objeto contiene funciones de cálculo sin estado que operan sobre
 * elementos geométricos existentes. No modifica ningún modelo.
 *
 * Todas las longitudes y coordenadas se expresan en milímetros.
 */
object PlanGeometry {

    private const val EPSILON = GeometryTolerances.GEOMETRIC_EPSILON
    private const val EPSILON_SQ = EPSILON * EPSILON

    /**
     * Vector unitario que apunta de start a end en la pared.
     *
     * Lanza IllegalArgumentException si la pared tiene longitud cero.
     */
    fun direction(wall: WallElement): Point2D {
        val len = wall.axis.length
        require(len > 0) { "No se puede calcular dirección de pared de longitud cero" }
        return Point2D(
            (wall.axis.end.x - wall.axis.start.x) / len,
            (wall.axis.end.y - wall.axis.start.y) / len
        )
    }

    /**
     * Normal izquierda (perpendicular a la izquierda) del eje de la pared.
     *
     * La normal apunta hacia la cara LEFT de la pared.
     * Derivada roteando 90° en sentido antihorario: (-u.y, u.x).
     */
    fun leftNormal(wall: WallElement): Point2D {
        val dir = direction(wall)
        return Point2D(-dir.y, dir.x)
    }

    /**
     * Offset en milímetros desde el eje de la pared hacia la cara especificada.
     *
     * LEFT: +thickness/2 (hacia la normal izquierda).
     * RIGHT: -thickness/2 (hacia la normal derecha).
     */
    fun faceOffsetMm(wall: WallElement, face: WallFace): Double =
        when (face) {
            WallFace.LEFT -> wall.thicknessMm / 2.0
            WallFace.RIGHT -> -wall.thicknessMm / 2.0
        }

    /**
     * Punto en la cara especificada de la pared, en un punto del eje.
     *
     * Dado un punto 'at' sobre el eje de la pared, devuelve el punto correspondiente
     * en la cara especificada (a offset de espesor/2).
     */
    fun facePoint(wall: WallElement, at: Point2D, face: WallFace): Point2D {
        val normal = leftNormal(wall)
        val offset = faceOffsetMm(wall, face)
        return Point2D(at.x + normal.x * offset, at.y + normal.y * offset)
    }

    /**
     * Cuatro esquinas de la pared en orden: [startLEFT, endLEFT, endRIGHT, startRIGHT].
     *
     * LEFT está en la posición +normal del eje, RIGHT en -normal.
     */
    fun corners(wall: WallElement): List<Point2D> {
        val normal = leftNormal(wall)
        val halfThickness = wall.thicknessMm / 2.0

        val startLeft = Point2D(
            wall.axis.start.x + normal.x * halfThickness,
            wall.axis.start.y + normal.y * halfThickness
        )
        val endLeft = Point2D(
            wall.axis.end.x + normal.x * halfThickness,
            wall.axis.end.y + normal.y * halfThickness
        )
        val endRight = Point2D(
            wall.axis.end.x - normal.x * halfThickness,
            wall.axis.end.y - normal.y * halfThickness
        )
        val startRight = Point2D(
            wall.axis.start.x - normal.x * halfThickness,
            wall.axis.start.y - normal.y * halfThickness
        )

        return listOf(startLeft, endLeft, endRight, startRight)
    }

    /**
     * Centro del hueco a lo largo del eje de la pared.
     *
     * Calcula la posición medida desde el inicio del eje hasta el centro
     * del hueco (offset + width/2).
     */
    fun openingCenter(wall: WallElement, opening: WallOpeningElement): Point2D {
        val dir = direction(wall)
        val t = opening.offsetFromStartMm + opening.widthMm / 2.0
        return Point2D(
            wall.axis.start.x + dir.x * t,
            wall.axis.start.y + dir.y * t
        )
    }

    /**
     * Segmento que representa el tramo del eje ocupado por el hueco.
     *
     * El span va desde offset hasta offset + width a lo largo del eje.
     */
    fun openingSpan(wall: WallElement, opening: WallOpeningElement): Segment {
        return openingSpan(wall, opening.offsetFromStartMm, opening.widthMm)
    }

    /**
     * Segmento que representa el tramo del eje ocupado por un hueco,
     * usando offset y ancho directamente.
     */
    fun openingSpan(wall: WallElement, offsetFromStartMm: Double, widthMm: Double): Segment {
        val dir = direction(wall)
        val startT = offsetFromStartMm
        val endT = offsetFromStartMm + widthMm

        val start = Point2D(
            wall.axis.start.x + dir.x * startT,
            wall.axis.start.y + dir.y * startT
        )
        val end = Point2D(
            wall.axis.start.x + dir.x * endT,
            wall.axis.start.y + dir.y * endT
        )

        return Segment(start, end)
    }

    /**
     * Huella rectangular de un hueco en la pared: `placement` a lo largo del
     * eje por todo el espesor (`±thickness/2`), orientada CCW.
     *
     * Función compartida por RAW_UNION (cobertura de huecos) y la vista
     * derivada de recorte (`WallCutGeometry`) para no duplicar fórmulas.
     */
    fun openingFootprint(
        wall: WallElement,
        opening: WallOpeningElement
    ): List<Point2D> {
        val dir = direction(wall)
        val normal = Point2D(-dir.y, dir.x)
        val half = wall.thicknessMm / 2.0
        val start = opening.placement.start
        val end = opening.placement.end
        val points = listOf(
            Point2D(start.x - normal.x * half, start.y - normal.y * half),
            Point2D(end.x - normal.x * half, end.y - normal.y * half),
            Point2D(end.x + normal.x * half, end.y + normal.y * half),
            Point2D(start.x + normal.x * half, start.y + normal.y * half)
        )
        return normalizeFootprintRing(points, wantCounterClockwise = true) ?: points
    }

    private fun normalizeFootprintRing(
        rawPoints: List<Point2D>,
        wantCounterClockwise: Boolean
    ): List<Point2D>? {
        if (rawPoints.size < 3) return null
        val points = ArrayList<Point2D>(rawPoints.size)
        for (p in rawPoints) {
            if (points.isEmpty() ||
                points.last().distanceTo(p) > GeometryTolerances.OUTLINE_EPSILON
            ) {
                points.add(p)
            }
        }
        if (points.size >= 2 &&
            points.first().distanceTo(points.last()) <= GeometryTolerances.OUTLINE_EPSILON
        ) {
            points.removeAt(points.lastIndex)
        }
        if (points.size < 3) return null
        val signed = footprintSignedDoubleArea(points)
        if (kotlin.math.abs(signed) <= GeometryTolerances.OUTLINE_EPSILON) return null
        val isCounterClockwise = signed > 0.0
        return if (isCounterClockwise == wantCounterClockwise) {
            points.toList()
        } else {
            points.reversed()
        }
    }

    private fun footprintSignedDoubleArea(points: List<Point2D>): Double {
        var sum = 0.0
        for (i in points.indices) {
            val j = (i + 1) % points.size
            sum += points[i].x * points[j].y - points[j].x * points[i].y
        }
        return sum
    }

    /**
     * Área de un polígono simple (sin autointersecciones), en mm².
     *
     * Usa la fórmula del "shoelace" (fórmula de la vara).
     * El valor es positivo para polígonos orientados en sentido antihorario,
     * negativo para horario; se devuelve el valor absoluto.
     *
     * Requiere al menos 3 puntos.
     */
    fun polygonAreaMm2(points: List<Point2D>): Double {
        require(points.size >= 3) { "Se necesitan al menos 3 puntos para un polígono" }

        var sum = 0.0
        val n = points.size
        for (i in 0 until n) {
            val j = (i + 1) % n
            sum += points[i].x * points[j].y
            sum -= points[j].x * points[i].y
        }
        return kotlin.math.abs(sum) / 2.0
    }

    /**
     * Caja delimitadora alineada a los ejes de un polígono.
     */
    fun polygonBounds(points: List<Point2D>): BoundingBox {
        require(points.isNotEmpty()) { "No se puede calcular bounds de polígono vacío" }

        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }

        return BoundingBox(Point2D(minX, minY), Point2D(maxX, maxY))
    }

    /**
     * Verifica si un hueco está dentro de los límites de una pared.
     *
     * Un hueco es válido si:
     * - offset >= 0
     * - offset + width <= wall.length
     *
     * Se usa una tolerancia epsilon para comparaciones de punto flotante.
     */
    fun isWithinWall(wall: WallElement, opening: WallOpeningElement): Boolean {
        val offset = opening.offsetFromStartMm
        val end = opening.offsetFromStartMm + opening.widthMm
        return offset >= -EPSILON && end <= wall.lengthMm + EPSILON
    }

    /**
     * Proyección de un punto sobre un segmento, medida en milímetros desde
     * el inicio del segmento y acotada al rango [0, longitud]. Útil para
     * colocar huecos o seleccionar un punto sobre una pared.
     */
    fun projectOnSegment(segment: Segment, point: Point2D): Double {
        val dx = segment.end.x - segment.start.x
        val dy = segment.end.y - segment.start.y
        val lenSq = dx * dx + dy * dy
        if (lenSq == 0.0) return 0.0
        val t = ((point.x - segment.start.x) * dx + (point.y - segment.start.y) * dy) / lenSq
        return (t.coerceIn(0.0, 1.0)) * segment.length
    }

    /**
     * Indica si un punto está dentro de un polígono simple, incluido su borde.
     *
     * Usa el algoritmo de ray casting (par-impar). Requiere al menos 3 puntos.
     */
    fun polygonContains(points: List<Point2D>, point: Point2D): Boolean {
        require(points.size >= 3) { "Se necesitan al menos 3 puntos para un polígono" }
        for (i in points.indices) {
            val j = (i + 1) % points.size
            if (distancePointToSegment(point, Segment(points[i], points[j])) <= EPSILON) {
                return true
            }
        }
        var inside = false
        var j = points.lastIndex
        for (i in points.indices) {
            val pi = points[i]
            val pj = points[j]
            val intersects = (pi.y > point.y) != (pj.y > point.y) &&
                point.x < (pj.x - pi.x) * (point.y - pi.y) / (pj.y - pi.y) + pi.x
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * Distancia perpendicular de un punto a un segmento, en milímetros.
     *
     * Si el pie proyectado del punto está dentro del segmento, devuelve la
     * distancia perpendicular. Si está fuera, devuelve la distancia al
     * extremo más cercano.
     */
    fun distancePointToSegment(point: Point2D, segment: Segment): Double {
        val dx = segment.end.x - segment.start.x
        val dy = segment.end.y - segment.start.y
        val lenSq = dx * dx + dy * dy

        if (lenSq == 0.0) {
            return point.distanceTo(segment.start)
        }

        val t = ((point.x - segment.start.x) * dx + (point.y - segment.start.y) * dy) / lenSq

        val closest = if (t < 0.0) {
            segment.start
        } else if (t > 1.0) {
            segment.end
        } else {
            Point2D(
                segment.start.x + t * dx,
                segment.start.y + t * dy
            )
        }

        return point.distanceTo(closest)
    }

    /**
     * Proyección ortogonal de un punto sobre la recta infinita que contiene
     * el segmento. Si el segmento es degenerado devuelve su inicio.
     */
    fun projectPointOnLine(segment: Segment, point: Point2D): Point2D {
        val dx = segment.end.x - segment.start.x
        val dy = segment.end.y - segment.start.y
        val lenSq = dx * dx + dy * dy
        if (lenSq <= EPSILON_SQ) return segment.start
        val t = ((point.x - segment.start.x) * dx + (point.y - segment.start.y) * dy) / lenSq
        return Point2D(segment.start.x + t * dx, segment.start.y + t * dy)
    }

    /**
     * Proyección ortogonal de un punto sobre el segmento (parámetro acotado
     * a [0, 1]). Si el segmento es degenerado devuelve su inicio.
     */
    fun projectPointOnSegment(segment: Segment, point: Point2D): Point2D {
        val dx = segment.end.x - segment.start.x
        val dy = segment.end.y - segment.start.y
        val lenSq = dx * dx + dy * dy
        if (lenSq <= EPSILON_SQ) return segment.start
        val t = ((point.x - segment.start.x) * dx + (point.y - segment.start.y) * dy) / lenSq
        val clamped = t.coerceIn(0.0, 1.0)
        return Point2D(segment.start.x + clamped * dx, segment.start.y + clamped * dy)
    }

    /**
     * Intersección de las rectas infinitas que contienen dos segmentos.
     *
     * Devuelve null si algún segmento es degenerado o si las rectas son
     * paralelas o coincidentes. No exige que el punto pertenezca a los
     * segmentos; para eso usar [segmentIntersection].
     */
    fun lineIntersection(a: Segment, b: Segment): Point2D? {
        val ax = a.end.x - a.start.x
        val ay = a.end.y - a.start.y
        val bx = b.end.x - b.start.x
        val by = b.end.y - b.start.y
        val lenA = kotlin.math.hypot(ax, ay)
        val lenB = kotlin.math.hypot(bx, by)
        if (lenA <= EPSILON_SQ || lenB <= EPSILON_SQ) return null

        // Direcciones normalizadas para que el criterio de paralelismo no
        // dependa de la longitud de los segmentos.
        val uax = ax / lenA
        val uay = ay / lenA
        val ubx = bx / lenB
        val uby = by / lenB
        val cross = uax * uby - uay * ubx
        if (kotlin.math.abs(cross) <= EPSILON) return null

        val qpx = b.start.x - a.start.x
        val qpy = b.start.y - a.start.y
        val t = (qpx * uby - qpy * ubx) / cross
        return Point2D(a.start.x + uax * t, a.start.y + uay * t)
    }

    /**
     * Intersección válida de dos segmentos (incluye extremos).
     *
     * Devuelve null si no se intersectan dentro de ambos segmentos o si son
     * paralelos/coincidentes/degenerados. Distinta de [lineIntersection], que
     * no acota a los segmentos.
     */
    fun segmentIntersection(a: Segment, b: Segment): Point2D? {
        val point = lineIntersection(a, b) ?: return null
        if (!pointOnSegment(a, point) || !pointOnSegment(b, point)) return null
        return point
    }

    /**
     * Indica si un punto pertenece a un segmento dentro de la tolerancia
     * geométrica (incluye los extremos).
     */
    fun pointOnSegment(segment: Segment, point: Point2D): Boolean {
        val dx = segment.end.x - segment.start.x
        val dy = segment.end.y - segment.start.y
        val len = kotlin.math.hypot(dx, dy)
        if (len <= EPSILON) {
            return point.distanceTo(segment.start) <= EPSILON
        }
        val distance = distancePointToSegment(point, segment)
        if (distance > EPSILON) return false
        val ux = dx / len
        val uy = dy / len
        val projection = (point.x - segment.start.x) * ux + (point.y - segment.start.y) * uy
        return projection >= -EPSILON && projection <= len + EPSILON
    }

    /**
     * Ángulo agudo (0..90 grados) entre las direcciones de dos segmentos.
     */
    fun acuteAngleDegrees(a: Segment, b: Segment): Double {
        val ax = a.end.x - a.start.x
        val ay = a.end.y - a.start.y
        val bx = b.end.x - b.start.x
        val by = b.end.y - b.start.y
        val lenA = kotlin.math.hypot(ax, ay)
        val lenB = kotlin.math.hypot(bx, by)
        if (lenA <= EPSILON_SQ || lenB <= EPSILON_SQ) return 0.0
        val dot = (ax / lenA) * (bx / lenB) + (ay / lenA) * (by / lenB)
        val clamped = kotlin.math.abs(dot).coerceIn(0.0, 1.0)
        return Math.toDegrees(kotlin.math.acos(clamped))
    }

    /**
     * Longitud de solape colineal positivo entre dos segmentos, en mm.
     *
     * Dos segmentos colineales que solo comparten un extremo tienen solape 0.
     * Segmentos no colineales devuelven 0.
     */
    fun collinearOverlapLength(a: Segment, b: Segment): Double {
        val lenA = a.length
        val lenB = b.length
        if (lenA <= EPSILON || lenB <= EPSILON) return 0.0

        val uax = (a.end.x - a.start.x) / lenA
        val uay = (a.end.y - a.start.y) / lenA
        val ubx = (b.end.x - b.start.x) / lenB
        val uby = (b.end.y - b.start.y) / lenB

        // Direcciones no paralelas.
        if (kotlin.math.abs(uax * uby - uay * ubx) > EPSILON) return 0.0

        // b.start debe estar sobre la recta de a.
        val dx = b.start.x - a.start.x
        val dy = b.start.y - a.start.y
        val perpendicular = kotlin.math.abs(dx * uay - dy * uax)
        if (perpendicular > EPSILON) return 0.0

        val t0 = dx * uax + dy * uay
        val t1 = (b.end.x - a.start.x) * uax + (b.end.y - a.start.y) * uay
        val bMin = minOf(t0, t1)
        val bMax = maxOf(t0, t1)
        val overlap = minOf(lenA, bMax) - maxOf(0.0, bMin)
        return if (overlap > 0.0) overlap else 0.0
    }

    /**
     * Comprueba que un polígono es simple (sin auto-intersecciones entre
     * aristas no adyacentes ni solapes colineales).
     */
    fun isSimplePolygon(points: List<Point2D>): Boolean {
        val n = points.size
        if (n < 3) return false
        for (i in 0 until n) {
            val a1 = points[i]
            val a2 = points[(i + 1) % n]
            if (a1.distanceTo(a2) <= EPSILON) return false
            for (j in i + 1 until n) {
                // Aristas adyacentes comparten un vértice; no se comprueban aquí.
                if (j == i + 1 || (i == 0 && j == n - 1)) continue
                val b1 = points[j]
                val b2 = points[(j + 1) % n]
                val edgeA = Segment(a1, a2)
                val edgeB = Segment(b1, b2)
                if (segmentIntersection(edgeA, edgeB) != null) return false
                if (collinearOverlapLength(edgeA, edgeB) > EPSILON) return false
            }
        }
        return true
    }

    /**
     * Trazador determinista para ciclos cerrados de paredes.
     *
     * Permite que cada pared pueda ser recorrida en sentido forward o invertido,
     * permitiendo que dos habitaciones adyacentes compartan la misma pared
     * (una la recorre en un sentido y la otra en el opuesto).
     *
     * El sentido global del recorrido puede ser horario o antihorario y se
     * deriva del orden en que se especifican las paredes.
     *
     * @param walls Lista de paredes que deben formar un ciclo cerrado.
     * @param vertexPosition Función que devuelve la posición de un vértice por su ID.
     * @return Lista de posiciones de los vértices iniciales orientados del recorrido,
     *         sin repetir el primer punto al final.
     * @throws InvalidGeometryException Si no se puede formar un ciclo cerrado válido.
     */
    fun traceClosedLoop(
        walls: List<WallElement>,
        vertexPosition: (GeometryId) -> Point2D
    ): List<Point2D> {
        require(walls.size >= 3) { "Se necesitan al menos 3 paredes para un ciclo cerrado" }

        // El recorrido respeta el orden de la lista; la primera pared decide el
        // sentido global. Se intenta primero forward y, si no cierra, invertida.
        return traceFrom(walls, vertexPosition, firstReversed = false)
            ?: traceFrom(walls, vertexPosition, firstReversed = true)
            ?: throw InvalidGeometryException(
                "No se pudo formar un ciclo cerrado: las paredes no encadenan por vértices en el orden indicado"
            )
    }

    /**
     * Intenta trazar el ciclo con la primera pared en el sentido indicado.
     *
     * Devuelve null si el encadenamiento no cierra. El resultado contiene una
     * posición por pared (el vértice inicial orientado de cada tramo).
     */
    private fun traceFrom(
        walls: List<WallElement>,
        vertexPosition: (GeometryId) -> Point2D,
        firstReversed: Boolean
    ): List<Point2D>? {
        val first = walls[0]
        val firstVertexId = if (firstReversed) first.endVertexId else first.startVertexId
        val outline = ArrayList<Point2D>(walls.size)
        val visitedVertices = mutableSetOf(firstVertexId)
        outline.add(vertexPosition(firstVertexId))

        var currentEndId = if (firstReversed) first.startVertexId else first.endVertexId

        for (i in 1 until walls.size) {
            val wall = walls[i]
            val nextEndId = when (currentEndId) {
                wall.startVertexId -> wall.endVertexId
                wall.endVertexId -> wall.startVertexId
                else -> return null
            }
            // Un ciclo de habitación no puede repetir vértices antes de cerrar.
            if (nextEndId == firstVertexId) {
                if (i != walls.lastIndex) return null
            } else if (!visitedVertices.add(currentEndId)) {
                return null
            }
            outline.add(vertexPosition(currentEndId))
            currentEndId = nextEndId
        }

        if (currentEndId != firstVertexId) return null
        return outline
    }
}