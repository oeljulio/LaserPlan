package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimSectionGeometry
import kotlin.math.sqrt

/** Pieza de la planta; [rings] es un contorno y sus huecos. [id] es nulo si reúne varios muros. */
data class BimPlanPiece(
    val id: String?,
    val kind: BimMeshKind,
    val rings: List<List<BimPoint2>>,
    val heightMm: Double = 0.0
)

/** Planta derivada del volumen 3D: no se guarda. */
data class BimPlanView(
    /** Lo que se ve bajo el plano de corte, de más bajo a más alto: se pinta en ese orden. */
    val below: List<BimPlanPiece>,
    /** Sección conjunta de los muros, sin rayas en los encuentros. */
    val walls: List<BimPlanPiece>,
    /** Sección de cada elemento atravesado por el plano. */
    val cut: List<BimPlanPiece>,
    /** Lo que queda entero por encima y se indica a rayas. */
    val above: List<BimPlanPiece>
)

/** Corta y proyecta la escena 3D de una planta. */
object BimPlanViewBuilder {
    private val MASONRY = setOf(BimMeshKind.WALL, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL)
    private val DASHED_ABOVE = setOf(BimMeshKind.BEAM, BimMeshKind.STAIR, BimMeshKind.WINDOW, BimMeshKind.WALL)

    fun of(
        document: BimDocument, levelId: BimLevelId, cutHeightMm: Double,
        scene: BimScene = BimSceneBuilder.build(document)
    ): BimPlanView {
        val level = document.level(levelId) ?: return BimPlanView(emptyList(), emptyList(), emptyList(), emptyList())
        val floor = level.elevationMm
        // Un pelo más arriba, para no cortar justo por una cara.
        val plane = floor + cutHeightMm + 0.013
        val owners = HashMap<String, BimLevelId>()
        document.walls().forEach { owners[it.id.value] = it.levelId }
        document.openings().forEach { opening ->
            document.wall(opening.hostWallId)?.let { owners[opening.id.value] = it.levelId }
        }
        document.slabs().forEach { owners[it.id.value] = it.levelId }
        document.elements().forEach { owners[it.id.value] = it.levelId }

        val below = ArrayList<BimPlanPiece>()
        val cut = ArrayList<BimPlanPiece>()
        val above = ArrayList<BimPlanPiece>()
        val masonrySegments = ArrayList<Pair<BimPoint2, BimPoint2>>()
        val lowWalls = HashMap<Long, MutableList<List<BimPoint2>>>()
        for (mesh in scene.meshes) {
            // La cimentación tiene su propio dibujo y su propio plano.
            if (mesh.kind == BimMeshKind.FOOTING || BimFoundationIds.parse(mesh.elementId) != null) continue
            if (mesh.triangles.isEmpty()) continue
            val own = owners[mesh.elementId] == levelId
            val bottom = mesh.triangles.minOf { it.zMm }
            val top = mesh.triangles.maxOf { it.zMm }
            if (!own && top < floor - 1.0) continue
            val triangles = mesh.triangles.chunked(3)

            if (bottom < plane && top > plane) {
                val segments = triangles.mapNotNull { slice(it, plane) }
                if (mesh.kind in MASONRY) masonrySegments += segments
                BimSectionGeometry.section(segments).forEach {
                    cut += BimPlanPiece(mesh.elementId, mesh.kind, it, plane)
                }
            }

            // Caras que miran arriba: horizontales por cota, inclinadas juntas.
            val faces = HashMap<Long, MutableList<List<BimPoint2>>>()
            val heights = HashMap<Long, Double>()
            val hidden = ArrayList<List<BimPoint2>>()
            for (triangle in triangles) {
                val (a, b, c) = triangle
                val nx = (b.yMm - a.yMm) * (c.zMm - a.zMm) - (b.zMm - a.zMm) * (c.yMm - a.yMm)
                val ny = (b.zMm - a.zMm) * (c.xMm - a.xMm) - (b.xMm - a.xMm) * (c.zMm - a.zMm)
                val nz = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                val length = sqrt(nx * nx + ny * ny + nz * nz)
                if (length <= 0.0 || nz / length < 0.1) continue
                val low = under(triangle, plane)
                if (low.size >= 3) {
                    val height = low.maxOf { it.zMm }
                    if (own || height >= floor - 1.0) {
                        val flat = nz / length > 0.9999
                        val key = if (flat) Math.round(height) else
                            Math.round(nx / length * 100.0) * 1_000_003L + Math.round(ny / length * 100.0)
                        faces.getOrPut(key) { ArrayList() } += low.map { BimPoint2(it.xMm, it.yMm) }
                        heights[key] = maxOf(heights[key] ?: height, height)
                    }
                }
                // La parte de una escalera que pasa por encima del corte.
                if (mesh.kind == BimMeshKind.STAIR && own && top > plane && bottom < plane) {
                    if (triangle.maxOf { it.zMm } > plane) hidden += triangle.map { BimPoint2(it.xMm, it.yMm) }
                }
            }
            faces.forEach { (key, rings) ->
                if (mesh.kind in MASONRY) lowWalls.getOrPut(key) { ArrayList() } += rings
                else BimSectionGeometry.union(rings).forEach {
                    below += BimPlanPiece(mesh.elementId, mesh.kind, it, heights.getValue(key))
                }
            }
            if (own && bottom >= plane && mesh.kind in DASHED_ABOVE) {
                hidden += triangles.map { t -> t.map { BimPoint2(it.xMm, it.yMm) } }
            }
            BimSectionGeometry.union(hidden.map(::counter)).forEach {
                above += BimPlanPiece(mesh.elementId, mesh.kind, it, top)
            }
        }
        lowWalls.forEach { (key, rings) ->
            BimSectionGeometry.union(rings).forEach {
                below += BimPlanPiece(null, BimMeshKind.WALL, it, key.toDouble())
            }
        }
        val walls = BimSectionGeometry.section(masonrySegments).map { BimPlanPiece(null, BimMeshKind.WALL, it, plane) }
        return BimPlanView(below.sortedBy { it.heightMm }, walls, cut, above)
    }

    private fun counter(ring: List<BimPoint2>): List<BimPoint2> {
        val (a, b, c) = ring
        val area = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
        return if (area >= 0.0) ring else ring.reversed()
    }

    /** Arista del corte de un triángulo, con el macizo a su izquierda. */
    private fun slice(triangle: List<BimPoint3>, z: Double): Pair<BimPoint2, BimPoint2>? {
        val points = ArrayList<BimPoint2>(2)
        for (i in 0 until 3) {
            val a = triangle[i]
            val b = triangle[(i + 1) % 3]
            if ((a.zMm > z) == (b.zMm > z)) continue
            val t = (z - a.zMm) / (b.zMm - a.zMm)
            points += BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
        }
        if (points.size != 2) return null
        val (a, b, c) = triangle
        val nx = (b.yMm - a.yMm) * (c.zMm - a.zMm) - (b.zMm - a.zMm) * (c.yMm - a.yMm)
        val ny = (b.zMm - a.zMm) * (c.xMm - a.xMm) - (b.xMm - a.xMm) * (c.zMm - a.zMm)
        val forward = (points[1].xMm - points[0].xMm) * -ny + (points[1].yMm - points[0].yMm) * nx
        return if (forward >= 0.0) points[0] to points[1] else points[1] to points[0]
    }

    /** Parte del triángulo que queda por debajo de [z]. */
    private fun under(triangle: List<BimPoint3>, z: Double): List<BimPoint3> {
        val result = ArrayList<BimPoint3>()
        for (i in 0 until 3) {
            val a = triangle[i]
            val b = triangle[(i + 1) % 3]
            if (a.zMm <= z) result += a
            if ((a.zMm <= z) != (b.zMm <= z)) {
                val t = (z - a.zMm) / (b.zMm - a.zMm)
                result += BimPoint3(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t, z)
            }
        }
        return result
    }
}
