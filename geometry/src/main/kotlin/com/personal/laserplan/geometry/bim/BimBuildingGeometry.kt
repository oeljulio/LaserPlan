package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Peldaño o meseta: su planta y la cota de su cara superior sobre el arranque. */
data class BimStairStep(
    val ring: List<BimPoint2>,
    val topMm: Double,
    /** Puntos medios del borde bajo y alto, en el sentido de subida; nulos en la meseta. */
    val climbFrom: BimPoint2? = null,
    val climbTo: BimPoint2? = null
)

/** Parte maciza bajo un peldaño: su planta y las cotas inferior y superior sobre el arranque. */
class BimStairSolid(val ring: List<BimPoint2>, val topMm: Double, val bottomAt: (BimPoint2) -> Double)

/** Faldón: su planta y la cota de su cara inferior sobre el apoyo. */
data class BimRoofFace(val ring: List<BimPoint2>, val heightAt: (BimPoint2) -> Double)

/** Planta y volumen de los elementos que no son muros. */
object BimBuildingGeometry {
    private const val CIRCLE_SIDES = 32
    private const val U_GAP_MM = 100.0

    /** Rectángulo antihorario centrado en [centre] y girado [degrees]. */
    fun rectangle(centre: BimPoint2, widthMm: Double, depthMm: Double, degrees: Double): List<BimPoint2> {
        val w = widthMm / 2.0
        val d = depthMm / 2.0
        return listOf(-w to -d, w to -d, w to d, -w to d).map { (u, v) -> turned(centre, degrees, u, v) }
    }

    private fun turned(origin: BimPoint2, degrees: Double, u: Double, v: Double): BimPoint2 {
        val a = Math.toRadians(degrees)
        return BimPoint2(origin.xMm + u * cos(a) - v * sin(a), origin.yMm + u * sin(a) + v * cos(a))
    }

    /** Sección del pilar; el círculo se dibuja como polígono, el modelo lo guarda exacto. */
    fun footprint(column: BimColumn): List<BimPoint2> =
        if (!column.circular) rectangle(column.location, column.widthMm, column.depthMm, column.rotationDeg)
        else (0 until CIRCLE_SIDES).map {
            turned(column.location, it * 360.0 / CIRCLE_SIDES, column.widthMm / 2.0, 0.0)
        }

    fun footprint(hole: BimSlabHole): List<BimPoint2> =
        if (hole.outline.isEmpty()) rectangle(hole.location, hole.widthMm, hole.depthMm, hole.rotationDeg)
        else hole.outline.map { BimOutlines.toModel(hole.location, hole.rotationDeg, it) }

    /** Peldaños y mesetas en orden de subida. La última contrahuella llega al forjado. */
    fun steps(stair: BimStair): List<BimStairStep> {
        val w = stair.widthMm
        val t = stair.treadMm
        val r = stair.riserMm
        val s = if (stair.turnsLeft) 1.0 else -1.0
        val result = ArrayList<BimStairStep>()
        fun add(
            u0: Double, u1: Double, v0: Double, v1: Double, riser: Int,
            from: Pair<Double, Double>? = null, to: Pair<Double, Double>? = null
        ) {
            fun at(p: Pair<Double, Double>) = turned(stair.location, stair.directionDeg, p.first, p.second * s)
            var ring = listOf(u0 to v0, u1 to v0, u1 to v1, u0 to v1).map { (u, v) ->
                turned(stair.location, stair.directionDeg, u, v * s)
            }
            if (BimRoomGeometry.signedArea(ring) < 0.0) ring = ring.reversed()
            result += BimStairStep(ring, riser * r, from?.let(::at), to?.let(::at))
        }
        val treads = stair.riserCount - 1
        val extra = stair.landingExtraMm
        /** Primer tramo: con meseta de arranque, el primer peldaño es macizo y más hondo. */
        fun flight(count: Int) {
            for (i in 0 until count) {
                if (i == 0 && stair.startLandingMm > 0.0) {
                    add(0.0, stair.startLandingMm, -w / 2, w / 2, 1)
                } else {
                    val low = i * t + extra
                    add(low, low + t, -w / 2, w / 2, i + 1, low to 0.0, low + t to 0.0)
                }
            }
        }
        if (stair.shape == BimStairShape.STRAIGHT) {
            flight(treads)
            return result
        }
        val first = treads / 2
        flight(first)
        val turn = first * t + extra
        val second = treads - first - 1
        if (stair.shape == BimStairShape.L) {
            add(turn, turn + w, -w / 2, w / 2, first + 1)
            for (j in 0 until second) {
                val low = w / 2 + j * t
                add(turn, turn + w, low, low + t, first + 2 + j, turn + w / 2 to low, turn + w / 2 to low + t)
            }
        } else {
            add(turn, turn + w, -w / 2, 1.5 * w + U_GAP_MM, first + 1)
            for (j in 0 until second) {
                val low = turn - j * t
                add(
                    low - t, low, w / 2 + U_GAP_MM, 1.5 * w + U_GAP_MM, first + 2 + j,
                    low to w + U_GAP_MM, low - t to w + U_GAP_MM
                )
            }
        }
        return result
    }

    /**
     * Volumen macizo de la escalera: losa inclinada de [BimStair.waistMm] bajo los tramos y
     * meseta maciza hasta donde llega el tramo que la alcanza. Nada baja del arranque.
     */
    fun solids(stair: BimStair): List<BimStairSolid> {
        val r = stair.riserMm
        // Espesor perpendicular pasado a altura vertical bajo la línea de narices.
        val drop = stair.waistMm * sqrt(1.0 + (r / stair.treadMm).let { it * it })
        return steps(stair).flatMap { step ->
            val from = step.climbFrom
            val to = step.climbTo
            if (from == null || to == null) {
                val bottom = maxOf(0.0, step.topMm - r - drop)
                return@flatMap listOf(BimStairSolid(step.ring, step.topMm) { bottom })
            }
            val dx = to.xMm - from.xMm
            val dy = to.yMm - from.yMm
            fun line(p: BimPoint2): Double {
                val along = ((p.xMm - from.xMm) * dx + (p.yMm - from.yMm) * dy) / (dx * dx + dy * dy)
                return step.topMm - r + along * r - drop
            }
            // En el arranque la losa toca el suelo: se parte donde la línea lo cruza.
            listOf(clip(step.ring) { line(it) }, clip(step.ring) { -line(it) })
                .filter { it.size >= 3 && abs(BimRoomGeometry.signedArea(it)) > 100.0 }
                .map { ring -> BimStairSolid(ring, step.topMm) { maxOf(0.0, line(it)) } }
        }
    }

    /** Huecos de la cubierta [roof], apoyada en [base]: los propios y los de escaleras si es plana. */
    fun roofHoles(document: BimDocument, roof: BimRoof, base: Double): List<Pair<BimBuildingId, List<BimPoint2>>> {
        val stairs = if (roof.form != BimRoofForm.FLAT) emptyList()
        else document.elements().filterIsInstance<BimStair>().filter { it.cutsSlab }.mapNotNull { stair ->
            val rings = roofCuts(document, stair, base, base + roof.thicknessMm)
            if (rings.isEmpty()) null else stair.id to BimOutlines.clean(BimRoomGeometry.merged(rings))
        }
        return stairs + roof.holes.map { it.id to it.ring }
    }

    /** Cumplimiento de CTE DB-SUA 1 (tramos rectos), para informar sin bloquear. */
    fun stairNotes(stair: BimStair): String {
        val r = stair.riserMm
        val t = stair.treadMm
        val restricted = stair.widthMm >= 800 && r <= 200 && t >= 220
        val general = t >= 280 && r in 130.0..185.0 && (2 * r + t) in 540.0..700.0
        return "Contrahuella ${r.toInt()} · huella ${t.toInt()} · 2C+H ${(2 * r + t).toInt()} mm. " +
            "Uso restringido (vivienda): " + (if (restricted) "cumple" else "no cumple") +
            ". Uso general: " + (if (general) "cumple medidas de peldaño" else "no cumple") + "." +
            flightNote(stair)
    }

    /** La L y la U parten la subida en dos tramos con su meseta. */
    private fun flightNote(stair: BimStair): String {
        val treads = stair.riserCount - 1
        val risers = if (stair.shape == BimStairShape.STRAIGHT) stair.riserCount
        else maxOf(treads / 2 + 1, stair.riserCount - treads / 2 - 1)
        val flight = risers * stair.riserMm
        return if (stair.restrictedUse || flight <= 3200.0) ""
        else " Un tramo salva ${flight.toInt()} mm y el máximo son 3200: usa otra forma o añade una planta intermedia."
    }

    private fun isConvex(ring: List<BimPoint2>): Boolean = ring.indices.all { i ->
        val a = ring[i]
        val b = ring[(i + 1) % ring.size]
        val c = ring[(i + 2) % ring.size]
        (b.xMm - a.xMm) * (c.yMm - b.yMm) - (b.yMm - a.yMm) * (c.xMm - b.xMm) >=
            -1e-3 * a.distanceTo(b) * b.distanceTo(c)
    }

    /**
     * Faldones de [roof] sobre el contorno [shell] (antihorario). El alero sigue
     * la pendiente, así que queda por debajo del apoyo.
     */
    fun faces(roof: BimRoof, shell: List<BimPoint2>): List<BimRoofFace> {
        val outline = BimRoomGeometry.expanded(shell, roof.overhangMm)
        val m = roof.slopePercent / 100.0
        val a = Math.toRadians(roof.directionDeg)
        return when (roof.form) {
            BimRoofForm.FLAT -> listOf(BimRoofFace(outline) { 0.0 })
            BimRoofForm.SHED -> {
                fun along(p: BimPoint2) = p.xMm * cos(a) + p.yMm * sin(a)
                val low = shell.minOf(::along)
                listOf(BimRoofFace(outline) { m * (along(it) - low) })
            }
            BimRoofForm.GABLE -> {
                fun across(p: BimPoint2) = -p.xMm * sin(a) + p.yMm * cos(a)
                val low = shell.minOf(::across)
                val high = shell.maxOf(::across)
                val middle = (low + high) / 2.0
                val half = (high - low) / 2.0
                listOf(
                    clip(outline) { middle - across(it) }, clip(outline) { across(it) - middle }
                ).filter { it.size >= 3 }.map { ring -> BimRoofFace(ring) { m * (half - abs(across(it) - middle)) } }
            }
            BimRoofForm.HIP -> {
                if (!isConvex(shell)) {
                    throw BimModelException("A cuatro aguas solo admite plantas sin entrantes.")
                }
                val distances = shell.indices.mapNotNull { i ->
                    val p = shell[i]
                    val q = shell[(i + 1) % shell.size]
                    val length = p.distanceTo(q)
                    if (length < 1.0) return@mapNotNull null
                    val nx = -(q.yMm - p.yMm) / length
                    val ny = (q.xMm - p.xMm) / length
                    val distance: (BimPoint2) -> Double = { (it.xMm - p.xMm) * nx + (it.yMm - p.yMm) * ny }
                    distance
                }
                distances.mapNotNull { own ->
                    var ring = outline
                    for (other in distances) {
                        if (other !== own && ring.size >= 3) ring = clip(ring) { other(it) - own(it) }
                    }
                    if (ring.size < 3 || abs(BimRoomGeometry.signedArea(ring)) < 100.0) null
                    else BimRoofFace(ring) { m * own(it) }
                }
            }
        }
    }

    /** Factor para pasar el espesor perpendicular a altura vertical. */
    fun verticalFactor(roof: BimRoof): Double =
        if (roof.form == BimRoofForm.FLAT) 1.0 else sqrt(1.0 + (roof.slopePercent / 100.0).let { it * it })

    /** Recorta un polígono al semiplano donde [inside] no es negativo. */
    fun clip(polygon: List<BimPoint2>, inside: (BimPoint2) -> Double): List<BimPoint2> {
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

    /**
     * Hueco que la escalera abre en lo que tiene encima, cuya cara inferior está a
     * [undersideMm] sobre el arranque. Según norma abarca los peldaños que no
     * dejarían [BimStair.headroomMm] libres; a medida es un rectángulo que conserva
     * el borde de desembarco.
     */
    fun stairOpening(stair: BimStair, undersideMm: Double): List<List<BimPoint2>> {
        if (stair.holeOutline.isNotEmpty()) {
            return listOf(stair.holeOutline.map { BimOutlines.toModel(stair.location, stair.directionDeg, it) })
        }
        val length = stair.holeLengthMm
        val width = stair.holeWidthMm
        if (length == null || width == null) {
            val rings = steps(stair).filter { it.topMm + stair.headroomMm > undersideMm + 0.5 }.map { it.ring }
            return rings + listOfNotNull(well(stair, undersideMm))
        }
        val box = openingBox(stair, undersideMm) ?: return emptyList()
        val side = if (stair.turnsLeft) 1.0 else -1.0
        var u0 = (box.u0 + box.u1 - length) / 2.0
        var v0 = (box.v0 + box.v1 - width) / 2.0
        when (stair.shape) {
            BimStairShape.STRAIGHT -> u0 = box.u1 - length
            BimStairShape.U -> u0 = box.u0
            BimStairShape.L -> v0 = if (side > 0.0) box.v1 - width else box.v0
        }
        return listOf(
            listOf(u0 to v0, u0 + length to v0, u0 + length to v0 + width, u0 to v0 + width)
                .map { (u, v) -> turned(stair.location, stair.directionDeg, u, v) }
        )
    }

    /** El ojo entre los dos tramos de una U: en obra no queda una tira de forjado sobre él. */
    private fun well(stair: BimStair, undersideMm: Double): List<BimPoint2>? {
        if (stair.shape != BimStairShape.U) return null
        val box = openingBox(stair, undersideMm) ?: return null
        val turn = (stair.riserCount - 1) / 2 * stair.treadMm + stair.landingExtraMm
        if (box.v1 - box.v0 <= stair.widthMm + U_GAP_MM || turn - box.u0 < 1.0) return null
        val s = if (stair.turnsLeft) 1.0 else -1.0
        val near = stair.widthMm / 2.0
        val ring = listOf(box.u0 to near, turn to near, turn to near + U_GAP_MM, box.u0 to near + U_GAP_MM)
            .map { (u, v) -> turned(stair.location, stair.directionDeg, u, v * s) }
        return if (BimRoomGeometry.signedArea(ring) < 0.0) ring.reversed() else ring
    }

    /** Largo y ancho del hueco que pide la norma, en los ejes de la escalera. */
    fun openingSize(stair: BimStair, undersideMm: Double): Pair<Double, Double>? =
        openingBox(stair.copy(holeLengthMm = null, holeWidthMm = null), undersideMm)
            ?.let { (it.u1 - it.u0) to (it.v1 - it.v0) }

    /** Cara inferior de lo que la escalera encuentra al llegar, medida desde su arranque. */
    fun stairUnderside(document: BimDocument, stair: BimStair): Double {
        val from = document.level(stair.levelId)?.elevationMm ?: 0.0
        val arrival = from + stair.riseMm
        val level = document.levels().filter { it.elevationMm > from + 1.0 }
            .minByOrNull { abs(it.elevationMm - arrival) }?.takeIf { abs(it.elevationMm - arrival) <= 500.0 }
        return (level?.let { underside(document, it) } ?: (arrival - DEFAULT_SLAB_MM)) - from
    }

    /** Cota de la cara inferior de los forjados de [level]. */
    private fun underside(document: BimDocument, level: BimLevel): Double =
        level.elevationMm + (
            document.slabs().filter { it.levelId == level.id }.minOfOrNull { it.topOffsetMm - it.thicknessMm }
                ?: -DEFAULT_SLAB_MM
            )

    private class Box(val u0: Double, val u1: Double, val v0: Double, val v1: Double)

    /** Rectángulo, en los ejes de la escalera, que envuelve el hueco según norma. */
    private fun openingBox(stair: BimStair, undersideMm: Double): Box? {
        val points = steps(stair).filter { it.topMm + stair.headroomMm > undersideMm + 0.5 }.flatMap { it.ring }
        if (points.isEmpty()) return null
        val a = Math.toRadians(stair.directionDeg)
        val u = points.map { (it.xMm - stair.location.xMm) * cos(a) + (it.yMm - stair.location.yMm) * sin(a) }
        val v = points.map { -(it.xMm - stair.location.xMm) * sin(a) + (it.yMm - stair.location.yMm) * cos(a) }
        return Box(u.min(), u.max(), v.min(), v.max())
    }

    private const val DEFAULT_SLAB_MM = 300.0

    /** Escaleras que atraviesan o alcanzan una cubierta plana entre [bottom] y [top]. */
    fun roofCuts(document: BimDocument, bottom: Double, top: Double): List<List<BimPoint2>> =
        document.elements().filterIsInstance<BimStair>().filter { it.cutsSlab }
            .flatMap { roofCuts(document, it, bottom, top) }

    private fun roofCuts(document: BimDocument, stair: BimStair, bottom: Double, top: Double): List<List<BimPoint2>> {
        val from = document.level(stair.levelId)?.elevationMm ?: return emptyList()
        return if (from < top - 1.0 && from + stair.riseMm >= bottom - 500.0) stairOpening(stair, bottom - from)
        else emptyList()
    }

    /** Huecos que recortan los forjados de [level]: los propios y los de escaleras que llegan. */
    fun slabCuts(document: BimDocument, level: BimLevel): List<List<BimPoint2>> =
        document.elements().flatMap { element -> cutsOf(document, element, level) }

    /** Los mismos huecos, cada uno como un único contorno editable junto al elemento que lo abre. */
    fun editableHoles(document: BimDocument, level: BimLevel): List<Pair<BimBuildingId, List<BimPoint2>>> =
        document.elements().mapNotNull { element ->
            val rings = cutsOf(document, element, level)
            if (rings.isEmpty()) null
            else element.id to BimOutlines.clean(BimRoomGeometry.merged(rings))
        }

    /** Superficie que la norma pide abrir y el hueco dibujado de [stair] deja tapada, en mm². */
    fun holeShortfall(document: BimDocument, stair: BimStair): Double {
        val underside = stairUnderside(document, stair)
        val norm = stairOpening(
            stair.copy(holeOutline = emptyList(), holeLengthMm = null, holeWidthMm = null), underside
        )
        val own = stairOpening(stair, underside).singleOrNull() ?: return 0.0
        return if (norm.isEmpty()) 0.0 else BimRoomGeometry.uncoveredArea(norm, own)
    }

    private fun cutsOf(document: BimDocument, element: BimBuildingElement, level: BimLevel): List<List<BimPoint2>> =
        when {
            element is BimSlabHole && element.levelId == level.id -> listOf(footprint(element))
            element is BimStair && element.cutsSlab -> {
                val from = document.level(element.levelId)?.elevationMm
                // También abre los forjados intermedios si salta varias plantas.
                if (from != null && from < level.elevationMm - 1.0 &&
                    from + element.riseMm >= level.elevationMm - 500.0
                ) stairOpening(element, underside(document, level) - from)
                else emptyList()
            }
            else -> emptyList()
        }
}
