package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.roundToLong

/** Caras de la caja de recorte; [axis] es 0 (x), 1 (y) o 2 (z). */
enum class BimClipFace(val axis: Int, val isMax: Boolean) {
    LEFT(0, false), RIGHT(0, true), FRONT(1, false), BACK(1, true), BOTTOM(2, false), TOP(2, true)
}

/**
 * Caja de recorte de la vista 3D, alineada con los ejes del modelo y en milímetros.
 * Es una forma de mirar: no cambia el edificio ni sus medidas.
 */
data class BimClipBox(val min: BimPoint3, val max: BimPoint3) {
    init {
        require(max.xMm > min.xMm && max.yMm > min.yMm && max.zMm > min.zMm) { "La caja está vacía." }
    }

    /** Centro de la cara [face]. */
    fun centre(face: BimClipFace): BimPoint3 {
        val middle = doubleArrayOf((min.xMm + max.xMm) / 2.0, (min.yMm + max.yMm) / 2.0, (min.zMm + max.zMm) / 2.0)
        middle[face.axis] = coordinate(if (face.isMax) max else min, face.axis)
        return BimPoint3(middle[0], middle[1], middle[2])
    }

    /** La caja con [face] desplazada [deltaMm] sobre su eje, sin cruzar la cara opuesta. */
    fun moved(face: BimClipFace, deltaMm: Double): BimClipBox {
        val low = doubleArrayOf(min.xMm, min.yMm, min.zMm)
        val high = doubleArrayOf(max.xMm, max.yMm, max.zMm)
        val a = face.axis
        if (face.isMax) high[a] = maxOf(low[a] + MIN_SIDE_MM, high[a] + deltaMm)
        else low[a] = minOf(high[a] - MIN_SIDE_MM, low[a] + deltaMm)
        return BimClipBox(BimPoint3(low[0], low[1], low[2]), BimPoint3(high[0], high[1], high[2]))
    }

    /** Las doce aristas, de dos en dos, para dibujar la caja. */
    fun edges(): List<BimPoint3> {
        fun corner(i: Int) = BimPoint3(
            if (i and 1 == 0) min.xMm else max.xMm,
            if (i and 2 == 0) min.yMm else max.yMm,
            if (i and 4 == 0) min.zMm else max.zMm
        )
        return (0 until 8).flatMap { i ->
            listOf(1, 2, 4).filter { i and it == 0 }.flatMap { listOf(corner(i), corner(i or it)) }
        }
    }

    companion object {
        const val MIN_SIDE_MM = 200.0
        private const val MARGIN_MM = 500.0
        private const val BELOW_FLOOR_MM = 400.0
        private const val STOREY_MM = 3000.0

        fun coordinate(p: BimPoint3, axis: Int): Double = when (axis) {
            0 -> p.xMm
            1 -> p.yMm
            else -> p.zMm
        }

        /** Caja que envuelve [points] con un margen; nula si no hay puntos. */
        fun around(points: List<BimPoint3>): BimClipBox? {
            if (points.isEmpty()) return null
            return BimClipBox(
                BimPoint3(
                    points.minOf { it.xMm } - MARGIN_MM, points.minOf { it.yMm } - MARGIN_MM,
                    points.minOf { it.zMm } - MARGIN_MM
                ),
                BimPoint3(
                    points.maxOf { it.xMm } + MARGIN_MM, points.maxOf { it.yMm } + MARGIN_MM,
                    points.maxOf { it.zMm } + MARGIN_MM
                )
            )
        }

        /**
         * Caja de una planta: todo el edificio en planta y, en altura, desde bajo su forjado
         * hasta bajo el de la planta siguiente, para ver su interior desde arriba.
         */
        fun level(document: BimDocument, levelId: BimLevelId, scene: BimScene): BimClipBox? {
            val level = document.level(levelId) ?: return null
            val whole = around(scene.meshes.flatMap { it.triangles }) ?: return null
            val next = document.levels().map { it.elevationMm }.filter { it > level.elevationMm }.minOrNull()
            val bottom = level.elevationMm - BELOW_FLOOR_MM
            val top = (next ?: (level.elevationMm + STOREY_MM)) - BELOW_FLOOR_MM
            return BimClipBox(
                whole.min.copy(zMm = bottom), whole.max.copy(zMm = maxOf(top, bottom + MIN_SIDE_MM))
            )
        }
    }
}

/** Qué parte de la escena 3D se dibuja. */
data class BimCrop(val box: BimClipBox? = null, val terrainInParcel: Boolean = false) {
    val isEmpty: Boolean get() = box == null && !terrainInParcel

    /** [scene] recortada; [scene] mismo si no hay nada que recortar. */
    fun apply(document: BimDocument, scene: BimScene): BimScene {
        val site = if (terrainInParcel) BimSiteScene.insideParcel(document.site, scene) else scene
        return box?.let { BimSceneClip.clip(site, it) } ?: site
    }
}

/** Cómo se ve una vista 3D guardada: cámara y recorte. */
data class BimSpatialSetup(val camera: BimOrbitCamera, val crop: BimCrop = BimCrop())

/**
 * Recorta una escena a una caja. Lo que queda fuera se quita, lo que la cruza se corta y
 * cada corte se cierra con una cara marcada como [BimMesh.cut].
 */
object BimSceneClip {
    /** Distancia a la que un vértice se considera sobre la cara. */
    private const val EPS = 0.5

    /** Cara de la caja como plano: se conserva lo que cumple `sign * (coordenada - value) <= 0`. */
    private class Plane(val axis: Int, val value: Double, val sign: Double) {
        fun distance(p: BimPoint3) = sign * (BimClipBox.coordinate(p, axis) - value)
    }

    private fun planes(box: BimClipBox) = BimClipFace.values().map {
        Plane(it.axis, BimClipBox.coordinate(if (it.isMax) box.max else box.min, it.axis), if (it.isMax) 1.0 else -1.0)
    }

    private fun inside(points: List<BimPoint3>, box: BimClipBox) = points.all {
        it.xMm >= box.min.xMm - EPS && it.xMm <= box.max.xMm + EPS &&
            it.yMm >= box.min.yMm - EPS && it.yMm <= box.max.yMm + EPS &&
            it.zMm >= box.min.zMm - EPS && it.zMm <= box.max.zMm + EPS
    }

    /** Si todos los puntos quedan más allá de una misma cara (o solo la tocan). */
    private fun outside(points: List<BimPoint3>, planes: List<Plane>) =
        planes.any { plane -> points.all { plane.distance(it) >= -EPS } }

    fun clip(scene: BimScene, box: BimClipBox): BimScene {
        val planes = planes(box)
        val meshes = ArrayList<BimMesh>()
        val cutEdges = ArrayList<BimPoint3>()
        for (mesh in scene.meshes) {
            when {
                inside(mesh.triangles, box) -> meshes += mesh
                outside(mesh.triangles, planes) -> Unit
                else -> solid(mesh, planes, meshes, cutEdges)
            }
        }
        val edges = ArrayList<BimPoint3>()
        for (i in 0 until scene.edges.size - 1 step 2) segment(scene.edges[i], scene.edges[i + 1], planes, edges)
        edges += cutEdges
        val volumes = scene.openingVolumes.mapNotNull { volume ->
            val kept = surface(volume.triangles, planes)
            if (kept.isEmpty()) null else volume.copy(triangles = kept)
        }
        val points = meshes.flatMap { it.triangles }
        val minimum = if (points.isEmpty()) box.min
        else BimPoint3(points.minOf { it.xMm }, points.minOf { it.yMm }, points.minOf { it.zMm })
        val maximum = if (points.isEmpty()) box.max
        else BimPoint3(points.maxOf { it.xMm }, points.maxOf { it.yMm }, points.maxOf { it.zMm })
        return BimScene(
            meshes, edges, minimum, maximum, volumes, surface(scene.terrain, planes),
            surface(scene.parcel, planes), surface(scene.siteLines, planes)
        )
    }

    /** Triángulos sueltos (terreno, parcela, cintas): se recortan sin cerrar nada. */
    private fun surface(triangles: List<BimPoint3>, planes: List<Plane>): List<BimPoint3> {
        var current = triangles
        for (plane in planes) {
            if (current.all { plane.distance(it) <= EPS }) continue
            val next = ArrayList<BimPoint3>()
            for (i in 0 until current.size - 2 step 3) {
                half(current[i], current[i + 1], current[i + 2], plane, next, null)
            }
            current = next
        }
        return current
    }

    private fun segment(from: BimPoint3, to: BimPoint3, planes: List<Plane>, out: MutableList<BimPoint3>) {
        var a = from
        var b = to
        for (plane in planes) {
            val da = plane.distance(a)
            val db = plane.distance(b)
            if (da > EPS && db > EPS) return
            if (da > EPS) a = between(a, b, da, db) else if (db > EPS) b = between(a, b, da, db)
        }
        out += a
        out += b
    }

    private fun between(a: BimPoint3, b: BimPoint3, da: Double, db: Double): BimPoint3 {
        val t = (da / (da - db)).coerceIn(0.0, 1.0)
        return BimPoint3(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t, a.zMm + (b.zMm - a.zMm) * t)
    }

    /**
     * Parte de un triángulo del lado que se conserva. Si [section] no es nulo recibe además
     * el segmento donde el plano lo corta, orientado igual en todo el volumen.
     */
    private fun half(
        a: BimPoint3, b: BimPoint3, c: BimPoint3, plane: Plane,
        out: MutableList<BimPoint3>, section: MutableList<Pair<BimPoint3, BimPoint3>>?
    ) {
        val points = listOf(a, b, c)
        val distance = points.map(plane::distance)
        if (distance.all { it <= EPS }) {
            out += points
            return
        }
        if (distance.all { it > EPS }) return
        val polygon = ArrayList<BimPoint3>(4)
        val crossing = ArrayList<BimPoint3>(2)
        for (i in 0 until 3) {
            val j = (i + 1) % 3
            val here = distance[i] <= EPS
            if (here) polygon += points[i]
            if (here != (distance[j] <= EPS)) {
                val p = between(points[i], points[j], distance[i], distance[j])
                polygon += p
                crossing += p
            }
        }
        for (i in 1 until polygon.size - 1) {
            out += polygon[0]
            out += polygon[i]
            out += polygon[i + 1]
        }
        if (section == null || crossing.size != 2) return
        val (p, q) = crossing
        if (abs(p.xMm - q.xMm) < 0.01 && abs(p.yMm - q.yMm) < 0.01 && abs(p.zMm - q.zMm) < 0.01) return
        // Dirección de avance: normal del corte × normal del triángulo.
        val ux = b.xMm - a.xMm
        val uy = b.yMm - a.yMm
        val uz = b.zMm - a.zMm
        val vx = c.xMm - a.xMm
        val vy = c.yMm - a.yMm
        val vz = c.zMm - a.zMm
        val n = doubleArrayOf(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx)
        val cap = DoubleArray(3).also { it[plane.axis] = plane.sign }
        val along = (cap[1] * n[2] - cap[2] * n[1]) * (q.xMm - p.xMm) +
            (cap[2] * n[0] - cap[0] * n[2]) * (q.yMm - p.yMm) +
            (cap[0] * n[1] - cap[1] * n[0]) * (q.zMm - p.zMm)
        section += if (along >= 0.0) p to q else q to p
    }

    /** Corta una malla cerrada plano a plano, cerrándola después de cada uno. */
    private fun solid(mesh: BimMesh, planes: List<Plane>, meshes: MutableList<BimMesh>, edges: MutableList<BimPoint3>) {
        var body = mesh.triangles
        var caps: List<BimPoint3> = emptyList()
        var outline = ArrayList<BimPoint3>()
        for (plane in planes) {
            if (body.all { plane.distance(it) <= EPS } && caps.all { plane.distance(it) <= EPS }) continue
            val section = ArrayList<Pair<BimPoint3, BimPoint3>>()
            val nextBody = ArrayList<BimPoint3>()
            val nextCaps = ArrayList<BimPoint3>()
            for (i in 0 until body.size - 2 step 3) half(body[i], body[i + 1], body[i + 2], plane, nextBody, section)
            for (i in 0 until caps.size - 2 step 3) half(caps[i], caps[i + 1], caps[i + 2], plane, nextCaps, section)
            val kept = ArrayList<BimPoint3>()
            for (i in 0 until outline.size - 1 step 2) segment(outline[i], outline[i + 1], listOf(plane), kept)
            val boundary = withoutShared(section)
            boundary.forEach { kept += it.first; kept += it.second }
            fill(boundary, plane, nextCaps)
            body = nextBody
            caps = nextCaps
            outline = kept
        }
        if (body.isNotEmpty()) meshes += mesh.copy(triangles = body)
        if (caps.isNotEmpty()) meshes += mesh.copy(triangles = caps, cut = true)
        edges += outline
    }

    /** Quita los segmentos que dos piezas contiguas recorren en sentidos opuestos. */
    private fun withoutShared(section: List<Pair<BimPoint3, BimPoint3>>): List<Pair<BimPoint3, BimPoint3>> {
        fun key(p: BimPoint3) = Triple((p.xMm * 10).roundToLong(), (p.yMm * 10).roundToLong(), (p.zMm * 10).roundToLong())
        val pending = HashMap<Pair<Any, Any>, ArrayList<Int>>()
        val dropped = BooleanArray(section.size)
        section.forEachIndexed { index, (from, to) ->
            val twin = pending[key(to) to key(from)]
            if (!twin.isNullOrEmpty()) {
                dropped[twin.removeAt(twin.size - 1)] = true
                dropped[index] = true
            } else pending.getOrPut(key(from) to key(to)) { ArrayList() } += index
        }
        return section.filterIndexed { index, _ -> !dropped[index] }
    }

    /**
     * Rellena el interior de [section] por franjas: admite huecos y contornos de varias
     * piezas sin tener que encadenarlos.
     */
    private fun fill(section: List<Pair<BimPoint3, BimPoint3>>, plane: Plane, out: MutableList<BimPoint3>) {
        if (section.isEmpty()) return
        val first = if (plane.axis == 0) 1 else 0
        val second = if (plane.axis == 2) 1 else 2
        fun u(p: BimPoint3) = BimClipBox.coordinate(p, first)
        fun v(p: BimPoint3) = BimClipBox.coordinate(p, second)
        fun point(pu: Double, pv: Double): BimPoint3 {
            val c = DoubleArray(3)
            c[plane.axis] = plane.value
            c[first] = pu
            c[second] = pv
            return BimPoint3(c[0], c[1], c[2])
        }
        fun triangle(a: BimPoint3, b: BimPoint3, c: BimPoint3) {
            val i = first
            val j = second
            fun at(p: BimPoint3, axis: Int) = BimClipBox.coordinate(p, axis)
            val area = (at(b, i) - at(a, i)) * (at(c, j) - at(a, j)) - (at(b, j) - at(a, j)) * (at(c, i) - at(a, i))
            if (abs(area) < 1.0) return
            // En el plano xz el giro va al revés que en xy y en yz.
            val facing = if (plane.axis == 1) -area else area
            out += a
            if (facing * plane.sign > 0.0) { out += b; out += c } else { out += c; out += b }
        }
        val levels = section.flatMap { listOf(v(it.first), v(it.second)) }.sorted()
        val cuts = ArrayList<Double>()
        levels.forEach { if (cuts.isEmpty() || it - cuts.last() > 0.01) cuts += it }
        for ((low, high) in cuts.zipWithNext()) {
            val middle = (low + high) / 2.0
            fun at(s: Pair<BimPoint3, BimPoint3>, level: Double): Double {
                val (a, b) = s
                return u(a) + (u(b) - u(a)) * ((level - v(a)) / (v(b) - v(a)))
            }
            val active = section.filter { (a, b) -> minOf(v(a), v(b)) < middle && maxOf(v(a), v(b)) > middle }
                .sortedBy { at(it, middle) }
            var winding = 0
            var left: Pair<BimPoint3, BimPoint3>? = null
            for (s in active) {
                val before = winding
                winding += if (v(s.second) > v(s.first)) 1 else -1
                if (before == 0) left = s
                else if (winding == 0) {
                    val l = left ?: continue
                    val a = point(at(l, low), low)
                    val b = point(at(s, low), low)
                    val c = point(at(s, high), high)
                    val d = point(at(l, high), high)
                    triangle(a, b, c)
                    triangle(a, c, d)
                }
            }
        }
    }
}
