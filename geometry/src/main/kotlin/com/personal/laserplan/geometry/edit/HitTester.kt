package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionResolver
import com.personal.laserplan.geometry.DimensionResolutionStatus
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallCutGeometry
import com.personal.laserplan.geometry.WallJoinGeometry
import com.personal.laserplan.geometry.WallJoinResolver
import com.personal.laserplan.geometry.WallJoinResult
import com.personal.laserplan.geometry.WallOpeningElement

/**
 * Probador de golpes puro para selección de elementos.
 *
 * Devuelve [GeometryHit] para no depender de los tipos de presentación.
 * Todas las distancias y tolerancias se expresan en milímetros.
 */
object HitTester {

    /**
     * Comprueba si un punto está cerca de un vértice.
     */
    fun hitVertex(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Vertex? = hitVertex(model.snapshot(), point, toleranceMm)

    /**
     * Variante sobre un snapshot ya capturado; evita copias repetidas del modelo.
     */
    fun hitVertex(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Vertex? {
        var bestId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is VertexElement) continue
            val distance = element.position.distanceTo(point)
            if (distance <= toleranceMm &&
                (distance < bestDistance ||
                    (distance == bestDistance && bestId != null && element.id.value < bestId.value))
            ) {
                bestDistance = distance
                bestId = element.id
            }
        }
        return bestId?.let { GeometryHit.Vertex(it) }
    }

    /**
     * Comprueba si un punto está dentro o cerca de una pared usando la misma
     * geometría derivada RAW_UNION que consume el renderizado.
     *
     * Si [joinResult] se proporciona, se usa exactamente ese resultado; si no,
     * se resuelve la unión del snapshot actual. En caso de fallo se usa el
     * fallback determinista incluido en [WallJoinResult.Failure].
     *
     * En fronteras o regiones ambiguas se prefiere coincidencia exacta y, si
     * varias paredes cumplen, se desempata por ID estable. Para proximidad se
     * elige la distancia mínima al contorno y, a igualdad, el ID menor.
     */
    fun hitWall(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double,
        joinResult: WallJoinResult? = null
    ): GeometryHit.Wall? = hitWall(model.snapshot(), point, toleranceMm, joinResult)

    /**
     * Variante sobre un snapshot ya capturado y, opcionalmente, la unión
     * RAW_UNION cacheada de esa misma revisión.
     */
    fun hitWall(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double,
        joinResult: WallJoinResult? = null
    ): GeometryHit.Wall? {
        val result = joinResult ?: WallJoinResolver.resolve(elements)
        val joinGeometry: WallJoinGeometry = when (result) {
            is WallJoinResult.Success -> result.geometry
            is WallJoinResult.Failure -> result.fallback
        }

        // 1. Coincidencia exacta en la región propietaria (incluye borde).
        // El desempate histórico es por ID menor, independiente del orden del mapa.
        var exactId: GeometryId? = null
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is WallElement) continue
            val outline = joinGeometry.outlineFor(element.id)
            val matches = if (outline != null && outline.polygons.isNotEmpty()) {
                outline.contains(point)
            } else if (outline == null) {
                // Pared sin geometría derivada (p. ej. oculta): conservar el
                // criterio histórico de distancia al eje.
                PlanGeometry.distancePointToSegment(point, element.axis) <=
                    element.thicknessMm / 2.0
            } else {
                false
            }
            if (matches && (exactId == null || element.id.value < exactId.value)) {
                exactId = element.id
            }
        }
        exactId?.let { return GeometryHit.Wall(it) }

        // 2. Proximidad al contorno del propietario o al eje si no hay contorno.
        var bestWallId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is WallElement) continue
            val outline = joinGeometry.outlineFor(element.id)
            val distance = if (outline != null && outline.polygons.isNotEmpty()) {
                outline.distanceToBoundary(point)
            } else if (outline == null) {
                PlanGeometry.distancePointToSegment(point, element.axis) -
                    element.thicknessMm / 2.0
            } else {
                Double.POSITIVE_INFINITY
            }
            if (distance <= toleranceMm &&
                (distance < bestDistance ||
                    (distance == bestDistance && bestWallId != null &&
                        element.id.value < bestWallId.value))
            ) {
                bestDistance = distance
                bestWallId = element.id
            }
        }
        return bestWallId?.let { GeometryHit.Wall(it) }
    }

    /**
     * Variante sobre un snapshot que consume la vista derivada de recorte
     * (`WallCutGeometry`) para la región visible de pared. Misma prioridad y
     * desempate (exacto y por ID; proximidad mínima y por ID) que [hitWall].
     * Una pared sin región visible (`polygons=[]`) no es golpeable.
     */
    fun hitWall(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double,
        cutGeometry: WallCutGeometry
    ): GeometryHit.Wall? = hitWall(model.snapshot(), point, toleranceMm, cutGeometry)

    fun hitWall(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double,
        cutGeometry: WallCutGeometry
    ): GeometryHit.Wall? {
        var exactId: GeometryId? = null
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is WallElement) continue
            val outline = cutGeometry.cutOutlineFor(element.id)
            val matches = when {
                outline == null ->
                    PlanGeometry.distancePointToSegment(point, element.axis) <=
                        element.thicknessMm / 2.0
                outline.polygons.isEmpty() -> false
                else -> outline.contains(point)
            }
            if (matches && (exactId == null || element.id.value < exactId.value)) {
                exactId = element.id
            }
        }
        exactId?.let { return GeometryHit.Wall(it) }

        var bestWallId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is WallElement) continue
            val outline = cutGeometry.cutOutlineFor(element.id)
            val distance = when {
                outline == null ->
                    PlanGeometry.distancePointToSegment(point, element.axis) -
                        element.thicknessMm / 2.0
                outline.polygons.isEmpty() -> Double.POSITIVE_INFINITY
                else -> outline.distanceToBoundary(point)
            }
            if (distance <= toleranceMm &&
                (distance < bestDistance ||
                    (distance == bestDistance && bestWallId != null &&
                        element.id.value < bestWallId.value))
            ) {
                bestDistance = distance
                bestWallId = element.id
            }
        }
        return bestWallId?.let { GeometryHit.Wall(it) }
    }

    /**
     * Comprueba si un punto está dentro o cerca de un círculo no topológico.
     * Se devuelve el más cercano (menor distancia al borde) con desempate por
     * ID para mantener determinismo.
     */
    fun hitCircle(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Circle? = hitCircle(model.snapshot(), point, toleranceMm)

    /**
     * Variante sobre un snapshot ya capturado.
     */
    fun hitCircle(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Circle? {
        var bestId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is CircleElement) continue
            val centerDistance = element.center.distanceTo(point)
            if (centerDistance > element.radiusMm + toleranceMm) continue
            val distance = kotlin.math.abs(centerDistance - element.radiusMm)
            if (distance < bestDistance ||
                (distance == bestDistance && bestId != null && element.id.value < bestId.value)
            ) {
                bestDistance = distance
                bestId = element.id
            }
        }
        return bestId?.let { GeometryHit.Circle(it) }
    }

    /**
     * Comprueba si un punto está cerca de un segmento geométrico independiente.
     */
    fun hitSegment(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Segment? = hitSegment(model.snapshot(), point, toleranceMm)

    /**
     * Variante sobre un snapshot ya capturado.
     */
    fun hitSegment(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Segment? {
        var bestId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is SegmentElement) continue
            val distance = PlanGeometry.distancePointToSegment(point, element.segment)
            if (distance <= toleranceMm &&
                (distance < bestDistance ||
                    (distance == bestDistance && bestId != null && element.id.value < bestId.value))
            ) {
                bestDistance = distance
                bestId = element.id
            }
        }
        return bestId?.let { GeometryHit.Segment(it) }
    }

    /**
     * Comprueba si un punto está dentro o cerca de un rectángulo geométrico
     * independiente.
     */
    fun hitRectangle(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Rectangle? = hitRectangle(model.snapshot(), point, toleranceMm)

    /**
     * Variante sobre un snapshot ya capturado. En empate gana el ID menor.
     */
    fun hitRectangle(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Rectangle? {
        var bestId: GeometryId? = null
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is RectangleElement) continue
            val matches = point.x >= element.minX - toleranceMm &&
                point.x <= element.maxX + toleranceMm &&
                point.y >= element.minY - toleranceMm &&
                point.y <= element.maxY + toleranceMm
            if (matches && (bestId == null || element.id.value < bestId.value)) {
                bestId = element.id
            }
        }
        return bestId?.let { GeometryHit.Rectangle(it) }
    }

    /**
     * Comprueba si un punto está cerca de un hueco.
     * La distancia se mide al placement del hueco.
     */
    fun hitOpening(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Opening? = hitOpening(model.snapshot(), point, toleranceMm)

    /**
     * Variante sobre un snapshot ya capturado.
     */
    fun hitOpening(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Opening? {
        var bestId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is WallOpeningElement) continue
            val dist = PlanGeometry.distancePointToSegment(point, element.placement)
            if (dist <= toleranceMm &&
                (dist < bestDistance ||
                    (dist == bestDistance && bestId != null && element.id.value < bestId.value))
            ) {
                bestDistance = dist
                bestId = element.id
            }
        }
        return bestId?.let { GeometryHit.Opening(it) }
    }

    /**
     * Comprueba si un punto está cerca de una cota (línea de medición).
     *
     * La distancia se mide a la línea de cota (lineStart→lineEnd) o a sus
     * extensiones. Se elige la cota con menor distancia; en empate, el ID menor.
     */
    fun hitDimension(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Dimension? = hitDimension(model.snapshot(), point, toleranceMm)

    /**
     * Variante sobre un snapshot ya capturado.
     */
    fun hitDimension(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Dimension? {
        var bestId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY

        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is DimensionElement) continue
            val resolution = DimensionResolver.resolveDimension(element, elements)
            if (resolution.status != DimensionResolutionStatus.OK) continue

            val lineStart = resolution.lineStart ?: continue
            val lineEnd = resolution.lineEnd ?: continue

            // Distance to the dimension line
            val dist = PlanGeometry.distancePointToSegment(point, Segment(lineStart, lineEnd))

            if (dist <= toleranceMm &&
                (dist < bestDistance ||
                    (dist == bestDistance && bestId != null && element.id.value < bestId.value))
            ) {
                bestDistance = dist
                bestId = element.id
            }
        }

        return bestId?.let { GeometryHit.Dimension(it) }
    }

    /**
     * Comprueba si un punto está dentro de una habitación.
     */
    fun hitRoom(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Room? = hitRoom(model.snapshot(), point, toleranceMm)

    /**
     * Variante sobre un snapshot ya capturado.
     */
    fun hitRoom(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Room? {
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is RoomElement) continue
            if (isWithinPolygon(element.outline, point, toleranceMm)) {
                return GeometryHit.Room(element.id)
            }
        }
        return null
    }

    /**
     * Comprueba si un punto está dentro de un polígono (ray casting).
     * Incluye puntos en el borde con tolerancia.
     */
    private fun isWithinPolygon(polygon: List<Point2D>, point: Point2D, toleranceMm: Double): Boolean {
        val n = polygon.size
        // Primero verificar si está cerca del borde
        for (i in 0 until n) {
            val a = polygon[i]
            val b = polygon[(i + 1) % n]
            val dist = PlanGeometry.distancePointToSegment(point, Segment(a, b))
            if (dist <= toleranceMm) return true
        }

        // Ray casting para puntos interior
        var inside = false
        var j = n - 1
        for (i in 0 until n) {
            val pi = polygon[i]
            val pj = polygon[j]
            val intersects = (pi.y > point.y) != (pj.y > point.y) &&
                point.x < (pj.x - pi.x) * (point.y - pi.y) / (pj.y - pi.y) + pi.x
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * Prueba de golpe con prioridad: vértice > hueco > dimensión > pared > círculo > rectángulo > segmento > habitación.
     *
     * La tolerancia es obligatoria para que la capa de presentación decida
     * explícitamente su valor (mm derivados de la interacción).
     */
    fun hit(
        model: GeometryModel,
        world: Point2D,
        toleranceMm: Double,
        joinResult: WallJoinResult? = null,
        cutGeometry: WallCutGeometry? = null
    ): GeometryHit = hit(model.snapshot(), world, toleranceMm, joinResult, cutGeometry)

    /**
     * Variante sobre un snapshot ya capturado: una sola captura coherente por
     * golpe en lugar de una copia del modelo por cada tipo de elemento.
     */
    fun hit(
        elements: Map<GeometryId, GeometryElement>,
        world: Point2D,
        toleranceMm: Double,
        joinResult: WallJoinResult? = null,
        cutGeometry: WallCutGeometry? = null
    ): GeometryHit {
        // Prioridad vértice
        hitVertex(elements, world, toleranceMm)?.let { return it }

        // Prioridad hueco
        hitOpening(elements, world, toleranceMm)?.let { return it }

        // Prioridad dimensión
        hitDimension(elements, world, toleranceMm)?.let { return it }

        // Prioridad pared (vista recortada si está disponible)
        val wallHit = if (cutGeometry != null) {
            hitWall(elements, world, toleranceMm, cutGeometry)
        } else {
            hitWall(elements, world, toleranceMm, joinResult)
        }
        wallHit?.let { return it }

        // Prioridad círculo (elemento no topológico visible)
        hitCircle(elements, world, toleranceMm)?.let { return it }

        // Prioridad rectángulo y segmento geométricos independientes
        hitRectangle(elements, world, toleranceMm)?.let { return it }
        hitSegment(elements, world, toleranceMm)?.let { return it }

        // Prioridad habitación
        hitRoom(elements, world, toleranceMm)?.let { return it }

        return GeometryHit.None
    }
}
