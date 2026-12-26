package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimPlanUnion
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs

/** Punto del espacio en milímetros: x e y son la planta, z la altura. */
data class BimPoint3(val xMm: Double, val yMm: Double, val zMm: Double)

/** Qué representa una malla. */
enum class BimMeshKind { WALL, DOOR, WINDOW, PASSAGE, SLAB }

/**
 * Malla de un muro, o de la hoja o el vidrio de un hueco. [triangles] va de tres
 * en tres, en sentido antihorario visto desde fuera.
 */
data class BimMesh(
    val elementId: String,
    val kind: BimMeshKind,
    val triangles: List<BimPoint3>
)

/** Escena 3D derivada del modelo: no se guarda. [edges] va de dos en dos. */
data class BimScene(
    val meshes: List<BimMesh>,
    val edges: List<BimPoint3>,
    val minimum: BimPoint3,
    val maximum: BimPoint3,
    /**
     * Volumen completo de cada hueco. No se dibuja (salvo un paso seleccionado):
     * sirve para que tocar dentro del hueco lo elija.
     */
    val openingVolumes: List<BimMesh> = emptyList()
) {
    val isEmpty: Boolean get() = meshes.isEmpty()
}

/**
 * Convierte muros y huecos en volúmenes. Usa los mismos contornos recortados
 * que la planta, así que las uniones coinciden. Las puertas y ventanas se
 * representan como un panel liso, sin marco.
 */
object BimSceneBuilder {
    const val DOOR_PANEL_MM = 40.0
    const val GLASS_MM = 24.0

    /** Hueco medido sobre el eje y en altura absoluta. */
    private data class Hole(val from: Double, val to: Double, val bottom: Double, val top: Double)

    fun build(document: BimDocument): BimScene {
        val meshes = ArrayList<BimMesh>()
        val edges = ArrayList<BimPoint3>()
        val volumes = ArrayList<BimMesh>()
        for (level in document.levels()) {
            val profiles = Bim3WallKernel.planProfiles(document, level.id)
            val outlines = profiles.associate { it.wallId to it.planarGroup!!.outline(it.wallId) }
            val bands = HashMap<Pair<Double, Double>, MutableList<BimPlanRegion>>()
            for (profile in profiles) {
                val wall = document.wall(profile.wallId) ?: continue
                val start = document.node(wall.startNodeId)?.position ?: continue
                val end = document.node(wall.endNodeId)?.position ?: continue
                val length = start.distanceTo(end)
                val ux = (end.xMm - start.xMm) / length
                val uy = (end.yMm - start.yMm) / length
                val base = level.elevationMm + wall.baseOffsetMm
                val top = base + wall.heightMm
                val outline = outlines.getValue(wall.id)
                bands.getOrPut(base to top) { ArrayList() } +=
                    BimPlanRegion(outline, emptyList(), listOf(wall.id), 0.0)

                fun at(station: Double, side: Double) =
                    BimPoint2(start.xMm + ux * station - uy * side, start.yMm + uy * station + ux * side)
                fun station(p: BimPoint2) = (p.xMm - start.xMm) * ux + (p.yMm - start.yMm) * uy

                val openings = document.openings().filter { it.hostWallId == wall.id }.sortedBy { it.id.value }
                val holes = openings.mapNotNull { opening ->
                    val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0
                    val bottom = maxOf(base, base + sill)
                    val head = minOf(top, base + sill + opening.heightMm)
                    if (head <= bottom) return@mapNotNull null
                    val hole = Hole(opening.offsetFromStartMm, opening.offsetFromStartMm + opening.widthMm, bottom, head)

                    val whole = wall.thicknessMm / 2.0
                    volumes += BimMesh(
                        opening.id.value,
                        when (opening.type) {
                            BimOpeningType.DOOR -> BimMeshKind.DOOR
                            BimOpeningType.WINDOW -> BimMeshKind.WINDOW
                            BimOpeningType.PASSAGE -> BimMeshKind.PASSAGE
                        },
                        prism(
                            listOf(
                                at(hole.from, -whole), at(hole.to, -whole), at(hole.to, whole), at(hole.from, whole)
                            ),
                            hole.bottom, hole.top
                        )
                    )

                    if (opening.type != BimOpeningType.PASSAGE) {
                        val door = opening.type == BimOpeningType.DOOR
                        val half = (if (door) DOOR_PANEL_MM else GLASS_MM) / 2.0
                        val panel = listOf(
                            at(hole.from, -half), at(hole.to, -half), at(hole.to, half), at(hole.from, half)
                        )
                        meshes += BimMesh(
                            opening.id.value, if (door) BimMeshKind.DOOR else BimMeshKind.WINDOW,
                            prism(panel, hole.bottom, hole.top)
                        )
                    }
                    // Contorno del hueco en las dos caras y el derrame que las une.
                    val faces = listOf(-wall.thicknessMm / 2.0, wall.thicknessMm / 2.0).map { side ->
                        val a = at(hole.from, side)
                        val b = at(hole.to, side)
                        listOf(
                            BimPoint3(a.xMm, a.yMm, hole.bottom), BimPoint3(b.xMm, b.yMm, hole.bottom),
                            BimPoint3(b.xMm, b.yMm, hole.top), BimPoint3(a.xMm, a.yMm, hole.top)
                        )
                    }
                    for (i in 0 until 4) {
                        // La base de una puerta ya la traza el contorno del suelo del muro.
                        faces.forEach { face -> edges += face[i]; edges += face[(i + 1) % 4] }
                        edges += faces[0][i]; edges += faces[1][i]
                    }
                    hole
                }

                val cuts = holes.flatMap { listOf(it.from, it.to) }.distinct().sorted()
                val triangles = ArrayList<BimPoint3>()
                val limits = listOf(Double.NEGATIVE_INFINITY) + cuts + Double.POSITIVE_INFINITY
                for (i in 0 until limits.size - 1) {
                    var piece = outline
                    if (limits[i].isFinite()) piece = clip(piece) { station(it) - limits[i] }
                    if (limits[i + 1].isFinite()) piece = clip(piece) { limits[i + 1] - station(it) }
                    if (piece.size < 3) continue
                    val covering = holes.filter { it.from <= limits[i] && it.to >= limits[i + 1] }
                        .sortedBy { it.bottom }
                    var floor = base
                    for (hole in covering) {
                        if (hole.bottom > floor) triangles += prism(piece, floor, hole.bottom)
                        floor = maxOf(floor, hole.top)
                    }
                    if (top > floor) triangles += prism(piece, floor, top)
                }
                meshes += BimMesh(wall.id.value, BimMeshKind.WALL, triangles)
            }
            val shells = BimRoomGeometry.shells(
                profiles.map { BimPlanRegion(outlines.getValue(it.wallId), emptyList(), listOf(it.wallId), 0.0) }
            )
            for (slab in document.slabs().filter { it.levelId == level.id }) {
                // Sin muros que lo cierren se conserva en el modelo, pero no se dibuja.
                val ring = BimRoomGeometry.shellAt(shells, slab.location) ?: continue
                val top = level.elevationMm + slab.topOffsetMm
                val bottom = top - slab.thicknessMm
                val triangles = ArrayList<BimPoint3>()
                BimRoomGeometry.triangles(ring).forEach { (a, b, c) ->
                    listOf(a, b, c).forEach { triangles += BimPoint3(it.xMm, it.yMm, top) }
                    listOf(a, c, b).forEach { triangles += BimPoint3(it.xMm, it.yMm, bottom) }
                }
                for (i in ring.indices) {
                    val a = ring[i]
                    val b = ring[(i + 1) % ring.size]
                    val low = BimPoint3(a.xMm, a.yMm, bottom)
                    val next = BimPoint3(b.xMm, b.yMm, bottom)
                    val high = BimPoint3(a.xMm, a.yMm, top)
                    val opposite = BimPoint3(b.xMm, b.yMm, top)
                    triangles += listOf(low, next, opposite, low, opposite, high)
                    edges += listOf(high, opposite, low, next)
                    if (isCorner(ring[(i + ring.size - 1) % ring.size], a, b)) edges += listOf(low, high)
                }
                meshes += BimMesh(slab.id.value, BimMeshKind.SLAB, triangles)
            }
            // Aristas del conjunto de muros de igual altura, sin líneas en las uniones.
            for ((band, regions) in bands) {
                for (ring in BimPlanUnion.outlines(regions).flatten()) {
                    for (i in ring.indices) {
                        val a = ring[i]
                        val b = ring[(i + 1) % ring.size]
                        listOf(band.first, band.second).forEach { z ->
                            edges += BimPoint3(a.xMm, a.yMm, z)
                            edges += BimPoint3(b.xMm, b.yMm, z)
                        }
                        val previous = ring[(i + ring.size - 1) % ring.size]
                        if (isCorner(previous, a, b)) {
                            edges += BimPoint3(a.xMm, a.yMm, band.first)
                            edges += BimPoint3(a.xMm, a.yMm, band.second)
                        }
                    }
                }
            }
        }
        val points = meshes.flatMap { it.triangles }
        val zero = BimPoint3(0.0, 0.0, 0.0)
        val minimum = if (points.isEmpty()) zero else
            BimPoint3(points.minOf { it.xMm }, points.minOf { it.yMm }, points.minOf { it.zMm })
        val maximum = if (points.isEmpty()) zero else
            BimPoint3(points.maxOf { it.xMm }, points.maxOf { it.yMm }, points.maxOf { it.zMm })
        return BimScene(meshes, edges, minimum, maximum, volumes)
    }

    private fun isCorner(a: BimPoint2, b: BimPoint2, c: BimPoint2): Boolean {
        val cross = (b.xMm - a.xMm) * (c.yMm - b.yMm) - (b.yMm - a.yMm) * (c.xMm - b.xMm)
        return abs(cross) > 1e-3 * a.distanceTo(b) * b.distanceTo(c)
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

    /** Prisma entre dos alturas sobre un polígono convexo en sentido antihorario. */
    private fun prism(polygon: List<BimPoint2>, bottom: Double, top: Double): List<BimPoint3> {
        fun low(p: BimPoint2) = BimPoint3(p.xMm, p.yMm, bottom)
        fun high(p: BimPoint2) = BimPoint3(p.xMm, p.yMm, top)
        val result = ArrayList<BimPoint3>()
        for (i in 1 until polygon.size - 1) {
            result += listOf(high(polygon[0]), high(polygon[i]), high(polygon[i + 1]))
            result += listOf(low(polygon[0]), low(polygon[i + 1]), low(polygon[i]))
        }
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            result += listOf(low(a), low(b), high(b), low(a), high(b), high(a))
        }
        return result
    }
}
