package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Pendientes automáticas de una cubierta plana: la losa sigue horizontal y el
 * hormigón de pendientes mide [drainMm] donde se recoge el agua y crece hasta un
 * borde a nivel. El paño más largo lleva [slopePercent]; los más cortos, más.
 */
data class BimRoofFalls(
    val slopePercent: Double = DEFAULT_SLOPE_PERCENT,
    val drainMm: Double = DEFAULT_DRAIN_MM
) {
    init {
        require(slopePercent.isFinite() && slopePercent in 0.5..15.0) { "La pendiente debe ser de 0,5 a 15 %." }
        require(drainMm.isFinite() && drainMm in 10.0..200.0) {
            "El espesor en el sumidero debe ser de 10 a 200 mm."
        }
    }

    companion object {
        const val DEFAULT_SLOPE_PERCENT = 2.0
        const val DEFAULT_DRAIN_MM = 30.0
    }
}

/** Paño plano; [heightAt] es lo que sube sobre el punto de recogida. */
class BimFallFace(val ring: List<BimPoint2>, val slopePercent: Double, val heightAt: (BimPoint2) -> Double)

/**
 * Pendientes resueltas de una cubierta. Con [problem] no hay paños y la cubierta
 * se queda plana, como estaba.
 */
class BimFallPlan(
    val faces: List<BimFallFace>,
    /** Lo que el borde sube sobre los sumideros. */
    val riseMm: Double,
    /** Lo que cambia la cara de arriba en el sumidero respecto a la capa de grosor fijo. */
    val shiftMm: Double,
    val problem: String?,
    val warnings: List<String>
) {
    val active: Boolean get() = problem == null && faces.isNotEmpty()

    /** Lo que sube el borde respecto a la cubierta sin pendientes. */
    val edgeShiftMm: Double get() = shiftMm + riseMm

    /** Lo que sube la cara de arriba en [point]; fuera de los paños, como el borde. */
    fun shiftAt(point: BimPoint2): Double {
        if (!active) return 0.0
        val face = faces.firstOrNull { BimRoofSlopes.contains(it.ring, point) }
        return shiftMm + (face?.heightAt?.invoke(point) ?: riseMm)
    }
}

/** Cálculo de los paños de [BimRoofFalls]. */
object BimRoofSlopes {
    /** Material de la capa que forma las pendientes. */
    const val SLOPE_MATERIAL = "hormigon-pendientes"
    private const val ON_LINE_MM = 1.0
    private const val MAX_SLOPE_PERCENT = 5.0

    /** Distancia del sumidero a un paramento que pide el CTE DB-HS 1, 2.4.4.1.4. */
    private const val DRAIN_CLEAR_MM = 500.0
    private val NONE = BimFallPlan(emptyList(), 0.0, 0.0, null, emptyList())

    /** Punto o tramo que recoge el agua. */
    private class Sink(val a: BimPoint2, val b: BimPoint2, val gutter: Boolean) {
        val line: Boolean get() = a.distanceTo(b) > ON_LINE_MM
    }

    /** Grosor nominal del hormigón de pendientes que hay sobre la capa resistente. */
    fun slopeLayerMm(document: BimDocument, roof: BimRoof): Double {
        val layers = roof.typeId?.let(document::slabType)?.layers ?: return 0.0
        val resistant = layers.indexOfFirst { it.isResistant }.let { if (it < 0) layers.size else it }
        return layers.take(resistant).filter { it.materialId.value == SLOPE_MATERIAL }.sumOf { it.thicknessMm }
    }

    /** Pendientes de [roof]; sin activar, un plan vacío que no cambia nada. */
    fun plan(document: BimDocument, roof: BimRoof): BimFallPlan {
        val falls = roof.falls ?: return NONE
        if (roof.form != BimRoofForm.FLAT) return NONE
        val level = document.level(roof.levelId) ?: return NONE
        val ring = roof.outline.ifEmpty {
            BimRoomGeometry.shellAt(BimStoreys.shells(document, level.id), roof.location).orEmpty()
        }
        if (ring.isEmpty()) return NONE
        val nominal = slopeLayerMm(document, roof)
        if (nominal <= 0.0) return failed("el tipo de cubierta no tiene capa de hormigón de pendientes.")
        val next = BimStoreys.next(document, level)
        val covered = if (next == null) emptyList() else BimStoreys.shellsAbove(document, level).filter {
            BimSlabCommands.slabIn(document, next.id, it) != null
        }
        val shells = BimBuildingGeometry.faces(roof, ring).map { it.ring }
        val open = shells.flatMap { shell ->
            if (roof.parapetMm > 0.0) BimRoomGeometry.inset(shell, BimSceneBuilder.PARAPET_THICKNESS_MM)
            else listOf(shell)
        }.flatMap { BimRoomGeometry.minus(it, covered) }
        if (open.any { it.size > 1 }) return failed("la planta de arriba queda en medio de la cubierta.")
        val regions = open.map { counterClockwise(it.first()) }
        val pieces = document.elements().filterIsInstance<BimDrainage>().filter { it.levelId == level.id }
        val sinks = pieces.mapNotNull { piece ->
            when (piece.part) {
                BimDrainPart.DRAIN -> Sink(piece.location, piece.location, false)
                BimDrainPart.GUTTER -> Sink(piece.location, piece.end, true)
                else -> null
            }
        }.filter { sink -> BimRoomGeometry.shellAt(shells, middle(sink)) != null }
        val faces = ArrayList<BimFallFace>()
        val warnings = ArrayList<String>()
        val drafts = ArrayList<Pair<List<BimPoint2>, Sink>>()
        for (region in regions) {
            val own = sinks.filter { contains(region, middle(it)) || (it.gutter && distance(region, middle(it)) < 400.0) }
                .map { Sink(inside(region, it.a), inside(region, it.b), it.gutter) }
            if (own.isEmpty()) return failed("no hay sumidero ni canalón en la cubierta.")
            if (own.size > 1 && own.any { it.gutter }) {
                return failed("con canalón solo se calcula uno y sin sumideros.")
            }
            if ((own.size > 1 || own.first().line) && !convex(region)) {
                return failed("con entrantes solo se calcula con un sumidero que vea todos los lados.")
            }
            if (own.size == 1) {
                drafts += region to own.first()
            } else {
                for (sink in own) {
                    var cell = region
                    for (other in own) {
                        if (other === sink) continue
                        val dx = other.a.xMm - sink.a.xMm
                        val dy = other.a.yMm - sink.a.yMm
                        if (hypot(dx, dy) < 10.0) return failed("hay dos sumideros en el mismo sitio.")
                        val mx = (other.a.xMm + sink.a.xMm) / 2.0
                        val my = (other.a.yMm + sink.a.yMm) / 2.0
                        cell = clip(cell) { -((it.xMm - mx) * dx + (it.yMm - my) * dy) }
                    }
                    if (cell.size < 3) return failed("un sumidero no recoge ninguna zona.")
                    drafts += cell to sink
                }
            }
        }
        var reach = 0.0
        for ((cell, sink) in drafts) {
            for (i in cell.indices) {
                val a = cell[i]
                val b = cell[(i + 1) % cell.size]
                if (a.distanceTo(b) < ON_LINE_MM) continue
                val d = minOf(left(a, b, sink.a), left(a, b, sink.b))
                if (d < -ON_LINE_MM) return failed("desde el sumidero no se ven todos los lados.")
                reach = maxOf(reach, d)
            }
        }
        val rise = falls.slopePercent / 100.0 * reach
        if (rise <= 0.0) return failed("la zona de recogida no tiene fondo.")
        for ((cell, sink) in drafts) faces += panes(cell, sink, rise)
        for (region in regions) {
            val near = sinks.any { !it.gutter && contains(region, it.a) && distance(region, it.a) < DRAIN_CLEAR_MM - 1.0 }
            if (near) {
                warnings += "hay un sumidero a menos de 500 mm de un paramento (CTE DB-HS 1)."
                break
            }
        }
        val steepest = faces.maxOfOrNull { it.slopePercent } ?: 0.0
        if (steepest > MAX_SLOPE_PERCENT + 0.005) {
            warnings += "un paño queda al " + "%.1f".format(java.util.Locale.ROOT, steepest).replace('.', ',') +
                " %; lo habitual es un máximo de 5 % (CTE DB-HS 1, tabla 2.9)."
        }
        return BimFallPlan(faces, rise, falls.drainMm - nominal, null, warnings)
    }

    /**
     * Guarda [updated] y, en el mismo paso, sube o baja el arranque de las bajantes
     * que cuelgan de sus sumideros para que sigan unidas a la cazoleta.
     */
    fun commands(document: BimDocument, updated: BimRoof): BimCommand {
        val put = BimCommand.PutElement(updated)
        val old = document.element(updated.id) as? BimRoof ?: return put
        val changed = BimCommandProcessor.execute(document, put).document
        val delta = plan(changed, updated).let { if (it.active) it.shiftMm else 0.0 } -
            plan(document, old).let { if (it.active) it.shiftMm else 0.0 }
        if (abs(delta) < 0.5) return put
        val pieces = document.elements().filterIsInstance<BimDrainage>().filter { it.levelId == updated.levelId }
        val drains = pieces.filter { drain ->
            drain.part == BimDrainPart.DRAIN &&
                BimDrainageGeometry.surface(document, drain.levelId, drain.location)?.roof?.id == updated.id
        }
        val pipes = pieces.filter { it.part == BimDrainPart.DOWNPIPE && it.route.size >= 2 }.mapNotNull { pipe ->
            val top = pipe.route.first()
            val hangs = drains.any { it.location.distanceTo(BimPoint2(top.xMm, top.yMm)) < 1.0 }
            if (!hangs || top.zMm + delta <= pipe.route[1].zMm) return@mapNotNull null
            BimCommand.PutElement(
                pipe.copy(route = listOf(BimPoint3(top.xMm, top.yMm, top.zMm + delta)) + pipe.route.drop(1))
            )
        }
        return if (pipes.isEmpty()) put else BimCommand.Batch(listOf(put) + pipes)
    }

    /** Si [point] está en el polígono convexo o simple [ring], bordes incluidos. */
    fun contains(ring: List<BimPoint2>, point: BimPoint2): Boolean {
        var inside = false
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            if (segment(a, b, point) < ON_LINE_MM) return true
            if ((a.yMm > point.yMm) != (b.yMm > point.yMm) &&
                point.xMm < a.xMm + (b.xMm - a.xMm) * (point.yMm - a.yMm) / (b.yMm - a.yMm)
            ) inside = !inside
        }
        return inside
    }

    private fun failed(reason: String) = BimFallPlan(emptyList(), 0.0, 0.0, reason, emptyList())

    /**
     * Paños de una zona: uno por cada lado hacia el punto del sumidero más cercano
     * a ese lado y, entre dos lados que eligen extremos distintos, un triángulo.
     */
    private fun panes(cell: List<BimPoint2>, sink: Sink, rise: Double): List<BimFallFace> {
        val result = ArrayList<BimFallFace>()
        val sides = cell.indices.mapNotNull { i ->
            val a = cell[i]
            val b = cell[(i + 1) % cell.size]
            if (a.distanceTo(b) < ON_LINE_MM) null else a to b
        }
        // Extremo del sumidero al principio y al final de cada lado; nulo si el lado pasa por él.
        val ends = sides.map { (a, b) ->
            val da = left(a, b, sink.a)
            val db = left(a, b, sink.b)
            val d = minOf(da, db)
            if (d < ON_LINE_MM) return@map null
            val ux = b.xMm - a.xMm
            val uy = b.yMm - a.yMm
            fun along(p: BimPoint2) = p.xMm * ux + p.yMm * uy
            val both = sink.line && abs(da - db) < ON_LINE_MM
            val first = if (both) listOf(sink.a, sink.b).minByOrNull(::along)!! else if (da <= db) sink.a else sink.b
            val last = if (both) listOf(sink.a, sink.b).maxByOrNull(::along)!! else first
            val ring = if (first == last) listOf(a, b, first) else listOf(a, b, last, first)
            result += BimFallFace(ring, 100.0 * rise / d) { p -> rise * (1.0 - left(a, b, p) / d).coerceIn(0.0, 1.0) }
            first to last
        }
        if (!sink.line) return result
        for (i in sides.indices) {
            val here = ends[i] ?: continue
            val following = ends[(i + 1) % sides.size] ?: continue
            if (here.second == following.first) continue
            val corner = sides[i].second
            val from = sink.a
            val to = sink.b
            val full = left(from, to, corner)
            if (abs(full) < ON_LINE_MM) continue
            val ring = counterClockwise(listOf(from, to, corner))
            result += BimFallFace(ring, 100.0 * rise / abs(full)) { p ->
                rise * (left(from, to, p) / full).coerceIn(0.0, 1.0)
            }
        }
        return result
    }

    private fun middle(sink: Sink) =
        BimPoint2((sink.a.xMm + sink.b.xMm) / 2.0, (sink.a.yMm + sink.b.yMm) / 2.0)

    /** Distancia de [p] a la recta a-b, positiva a su izquierda. */
    private fun left(a: BimPoint2, b: BimPoint2, p: BimPoint2): Double =
        ((b.xMm - a.xMm) * (p.yMm - a.yMm) - (b.yMm - a.yMm) * (p.xMm - a.xMm)) / a.distanceTo(b)

    private fun nearest(a: BimPoint2, b: BimPoint2, p: BimPoint2): BimPoint2 {
        val ux = b.xMm - a.xMm
        val uy = b.yMm - a.yMm
        val squared = ux * ux + uy * uy
        val t = if (squared <= 0.0) 0.0 else (((p.xMm - a.xMm) * ux + (p.yMm - a.yMm) * uy) / squared).coerceIn(0.0, 1.0)
        return BimPoint2(a.xMm + ux * t, a.yMm + uy * t)
    }

    private fun segment(a: BimPoint2, b: BimPoint2, p: BimPoint2) = nearest(a, b, p).distanceTo(p)

    private fun distance(ring: List<BimPoint2>, p: BimPoint2): Double =
        ring.indices.minOf { segment(ring[it], ring[(it + 1) % ring.size], p) }

    /** [p] si cae en la zona; si no, el punto del borde más cercano. */
    private fun inside(ring: List<BimPoint2>, p: BimPoint2): BimPoint2 =
        if (contains(ring, p)) p
        else ring.indices.map { nearest(ring[it], ring[(it + 1) % ring.size], p) }.minByOrNull { it.distanceTo(p) }!!

    private fun counterClockwise(ring: List<BimPoint2>): List<BimPoint2> {
        val twice = ring.indices.sumOf {
            val a = ring[it]
            val b = ring[(it + 1) % ring.size]
            a.xMm * b.yMm - b.xMm * a.yMm
        }
        return if (twice < 0.0) ring.reversed() else ring
    }

    private fun convex(ring: List<BimPoint2>): Boolean = ring.indices.all {
        val a = ring[it]
        val b = ring[(it + 1) % ring.size]
        val c = ring[(it + 2) % ring.size]
        a.distanceTo(b) < ON_LINE_MM || left(a, b, c) >= -ON_LINE_MM
    }

    /** Recorta un polígono al semiplano donde [inside] no es negativo. */
    private fun clip(polygon: List<BimPoint2>, inside: (BimPoint2) -> Double): List<BimPoint2> {
        val result = ArrayList<BimPoint2>()
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            val da = inside(a)
            val db = inside(b)
            if (da >= 0.0) result += a
            if ((da > 0.0 && db < 0.0) || (da < 0.0 && db > 0.0)) {
                val t = da / (da - db)
                result += BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
            }
        }
        return result
    }
}
