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