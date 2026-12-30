package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Puntos de cota sujetos a pilares, escaleras, huecos, contornos de forjado y
 * cubierta y ejes de replanteo.
 *
 * El índice de un [BimAnchorKind.OBJECT] es: 0 el centro, 1 a 4 las esquinas y 5 a 8
 * los puntos medios del rectángulo que lo envuelve, en sus ejes. Un vértice de un
 * contorno escrito a mano se guarda como `vértices * 1000 + posición`, de modo que
 * si el contorno cambia de número de vértices la cota queda rota y no salta a otro.
 */
object BimObjectAnchors {
    private const val RING = 1000
    private const val SAME_MM = 0.5

    /** Posición actual de [anchor]; nulo si su elemento ya no existe o ha cambiado de forma. */
    fun resolve(document: BimDocument, anchor: BimDimensionAnchor): BimPoint2? {
        val target = anchor.target ?: return null
        return when (anchor.kind) {
            BimAnchorKind.OBJECT -> document.element(BimBuildingId(target))?.let { element ->
                if (anchor.index >= RING) vertex(outline(element), anchor.index) else box(element, anchor.index)
            }
            BimAnchorKind.SLAB -> document.slabs().firstOrNull { it.id.value == target }
                ?.let { vertex(it.outline, anchor.index) }
            BimAnchorKind.AXIS -> axis(document, target)?.let { project(it, anchor.point) }
            BimAnchorKind.AXIS_CROSS -> target.split('|').takeIf { it.size == 2 }?.let { (a, b) ->
                val first = axis(document, a)
                val second = axis(document, b)
                if (first == null || second == null) null else cross(first, second)
            }
            else -> null
        }
    }

    /** Puntos sujetables de la planta. Por eje solo valen los centros de pilar y los cruces. */
    fun candidates(
        document: BimDocument, levelId: BimLevelId, reference: BimDimensionReference?
    ): List<BimDimensionAnchor> {
        if (reference != null && reference != BimDimensionReference.AXIS) return emptyList()
        val all = reference == null
        val result = ArrayList<BimDimensionAnchor>()
        fun add(kind: BimAnchorKind, target: String, index: Int) {
            val draft = BimDimensionAnchor(kind, target, 0, BimPoint2(0.0, 0.0), index)
            resolve(document, draft)?.let { result += draft.copy(point = it) }
        }
        fun vertices(kind: BimAnchorKind, target: String, ring: List<BimPoint2>) =
            ring.indices.forEach { add(kind, target, ring.size * RING + it) }
        BimStoreys.columnsOn(document, levelId).map { it.column }.forEach { column ->
            val indices = when {
                !all -> listOf(0)
                // Las esquinas de la caja de un pilar redondo caen en el aire.
                column.circular -> listOf(0) + (5..8)
                else -> (0..8).toList()
            }
            indices.forEach { add(BimAnchorKind.OBJECT, column.id.value, it) }
        }
        if (all) {
            document.elements().forEach { element ->
                when (element) {
                    // La escalera se ve en la planta de la que sale y en la que llega.
                    is BimStair -> if (element.levelId == levelId || element.topLink?.levelId == levelId) {
                        (0..8).forEach { add(BimAnchorKind.OBJECT, element.id.value, it) }
                    }
                    is BimSlabHole -> if (element.levelId == levelId) {
                        if (element.outline.isEmpty()) (0..8).forEach { add(BimAnchorKind.OBJECT, element.id.value, it) }
                        else vertices(BimAnchorKind.OBJECT, element.id.value, outline(element))
                    }
                    is BimRoof -> if (element.levelId == levelId) {
                        vertices(BimAnchorKind.OBJECT, element.id.value, element.outline)
                    }
                    is BimColumn, is BimBeam -> Unit
                }
            }
            document.slabs().filter { it.levelId == levelId }.forEach {
                vertices(BimAnchorKind.SLAB, it.id.value, it.outline)
            }
        }
        val lines = BimGridCommands.lines(document)
        lines.forEachIndexed { index, first ->
            lines.drop(index + 1).forEach { second ->
                if (cross(first, second) != null) add(BimAnchorKind.AXIS_CROSS, first.id.value + "|" + second.id.value, 0)
            }
        }
        return result
    }

    /** Punto del eje de replanteo más cercano a [point], a no más de [reach]. */
    fun onAxis(document: BimDocument, point: BimPoint2, reach: Double): BimDimensionAnchor? =
        BimGridCommands.lines(document)
            .filter { BimViewPick.distance(point, it.start, it.end) <= reach }
            .minByOrNull { BimViewPick.distance(point, it.start, it.end) }
            ?.let { BimDimensionAnchor(BimAnchorKind.AXIS, it.id.value, 0, project(it, point)) }

    /**
     * Cambia la medida entre dos puntos de un mismo pilar o hueco: su ancho o su
     * fondo. El centro no se mueve. [fromCentre] indica que se mide desde él.
     */
    fun resize(element: BimBuildingElement, ux: Double, uy: Double, delta: Double, fromCentre: Boolean): BimCommand {
        val angle = Math.toRadians(BimElementPlacement.angle(element))
        val along = abs(ux * cos(angle) + uy * sin(angle))
        val across = abs(-ux * sin(angle) + uy * cos(angle))
        val grow = if (fromCentre) 2 * delta else delta
        val isWidth = abs(along - 1.0) < 1.0e-4
        if (!isWidth && abs(across - 1.0) >= 1.0e-4) {
            throw BimModelException("La cota no sigue un lado del objeto: cambia sus medidas en la ficha.")
        }
        val resized = when {
            element is BimColumn && element.circular -> element.copy(widthMm = element.widthMm + grow)
            element is BimColumn ->
                if (isWidth) element.copy(widthMm = element.widthMm + grow)
                else element.copy(depthMm = element.depthMm + grow)
            element is BimSlabHole && element.outline.isEmpty() ->
                if (isWidth) element.copy(widthMm = element.widthMm + grow)
                else element.copy(depthMm = element.depthMm + grow)
            else -> throw BimModelException("Esta medida se cambia en la ficha del objeto.")
        }
        return BimCommand.PutElement(resized)
    }

    /**
     * Desplaza [delta] mm, en la dirección de la medida, el lado del contorno que
     * pasa por el vértice [index]: ese vértice y los contiguos a la misma altura.
     */
    fun movedEdge(ring: List<BimPoint2>, index: Int, ux: Double, uy: Double, delta: Double): List<BimPoint2> {
        val at = index % RING
        fun station(p: BimPoint2) = p.xMm * ux + p.yMm * uy
        val level = station(ring[at])
        val moving = hashSetOf(at)
        listOf(1, ring.size - 1).forEach { step ->
            var next = (at + step) % ring.size
            while (next !in moving && abs(station(ring[next]) - level) <= SAME_MM) {
                moving += next
                next = (next + step) % ring.size
            }
        }
        return ring.mapIndexed { i, p ->
            if (i in moving) BimPoint2(p.xMm + ux * delta, p.yMm + uy * delta) else p
        }
    }

    /** Contorno escrito a mano de un elemento, en coordenadas del modelo. */
    fun outline(element: BimBuildingElement): List<BimPoint2> = when (element) {
        is BimSlabHole -> if (element.outline.isEmpty()) emptyList() else BimBuildingGeometry.footprint(element)
        is BimRoof -> element.outline
        is BimColumn, is BimStair, is BimBeam -> emptyList()
    }

    private fun vertex(ring: List<BimPoint2>, index: Int): BimPoint2? =
        if (index / RING == ring.size) ring.getOrNull(index % RING) else null

    private fun box(element: BimBuildingElement, index: Int): BimPoint2? {
        val points = BimElementPlacement.rings(element).flatten()
        if (points.isEmpty() || index !in 0..8) return null
        val angle = Math.toRadians(BimElementPlacement.angle(element))
        val c = cos(angle)
        val s = sin(angle)
        val us = points.map { it.xMm * c + it.yMm * s }
        val vs = points.map { -it.xMm * s + it.yMm * c }
        val u0 = us.minOrNull()!!
        val u1 = us.maxOrNull()!!
        val v0 = vs.minOrNull()!!
        val v1 = vs.maxOrNull()!!
        val um = (u0 + u1) / 2.0
        val vm = (v0 + v1) / 2.0
        val (u, v) = listOf(
            um to vm, u0 to v0, u1 to v0, u1 to v1, u0 to v1, um to v0, u1 to vm, um to v1, u0 to vm
        )[index]
        // Sin ruido de coma flotante en los objetos girados en ángulo recto.
        fun clean(value: Double) = Math.round(value * 1.0e6) / 1.0e6
        return BimPoint2(clean(u * c - v * s), clean(u * s + v * c))
    }

    private fun axis(document: BimDocument, id: String): BimGridLine? =
        BimGridCommands.lines(document).firstOrNull { it.id.value == id }

    private fun project(line: BimGridLine, point: BimPoint2): BimPoint2 {
        val dx = line.end.xMm - line.start.xMm
        val dy = line.end.yMm - line.start.yMm
        val t = ((point.xMm - line.start.xMm) * dx + (point.yMm - line.start.yMm) * dy) / (dx * dx + dy * dy)
        return BimPoint2(line.start.xMm + dx * t, line.start.yMm + dy * t)
    }

    /** Cruce de dos ejes; nulo si son paralelos. */
    private fun cross(a: BimGridLine, b: BimGridLine): BimPoint2? {
        val ax = a.end.xMm - a.start.xMm
        val ay = a.end.yMm - a.start.yMm
        val bx = b.end.xMm - b.start.xMm
        val by = b.end.yMm - b.start.yMm
        val det = ax * by - ay * bx
        if (abs(det) <= 1.0e-6 * kotlin.math.hypot(ax, ay) * kotlin.math.hypot(bx, by)) return null
        val t = ((b.start.xMm - a.start.xMm) * by - (b.start.yMm - a.start.yMm) * bx) / det
        return BimPoint2(a.start.xMm + ax * t, a.start.yMm + ay * t)
    }
}
