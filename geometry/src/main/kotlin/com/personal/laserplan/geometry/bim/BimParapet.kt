package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.tan

/**
 * Peto de obra completo: fábrica con pilaretes cada [postSpacingMm] (0 sin ellos),
 * correa de [bandMm] en coronación, enfoscado de [renderMm] a las dos caras y
 * albardilla de [copingWidthMm] × [copingMm] con goterones, o, con [rendered], el
 * propio enfoscado como remate. La coronación cae [SLOPE_DEGREES] hacia la cubierta
 * y la altura del peto se mide hasta el borde alto, el exterior. Su grosor total no
 * cambia: el enfoscado sale de él.
 */
data class BimParapetFinish(
    val copingWidthMm: Double = 240.0,
    val copingMm: Double = 25.0,
    val renderMm: Double = 15.0,
    val postSpacingMm: Double = 2000.0,
    val postMm: Double = 150.0,
    val bandMm: Double = 100.0,
    val rendered: Boolean = false
) {
    /** Lo que sobresale la albardilla por cada cara. */
    val overhangMm: Double get() = maxOf(0.0, (copingWidthMm - BimSceneBuilder.PARAPET_THICKNESS_MM) / 2.0)

    companion object {
        /** Inclinación mínima de la coronación (CTE DB-HS 1, 2.3.3.7). */
        const val SLOPE_DEGREES = 10.0
        /** Separación entre el goterón y el paramento, su ancho y su hondo. */
        const val DRIP_GAP_MM = 20.0
        const val DRIP_WIDTH_MM = 10.0
        const val DRIP_DEPTH_MM = 6.0
    }
}

/** Volumen del peto de una cubierta, repartido por materiales. */
internal object BimParapetGeometry {
    private val BLOCK = BimMaterialId("bloque-hormigon")
    private val CONCRETE = BimMaterialId("hormigon-armado")
    private val RENDER = BimMaterialId("mortero")
    private val COPING = BimMaterialId("gres")

    /** Esquinas de los pilaretes: una en cada vértice y el resto repartidos en cada lado. */
    private fun posts(ring: List<BimPoint2>, finish: BimParapetFinish): List<List<BimPoint2>> {
        if (finish.postSpacingMm <= 0.0 || finish.postMm <= 0.0) return emptyList()
        val half = finish.postMm / 2.0
        return BimRoomGeometry.inset(ring, BimSceneBuilder.PARAPET_THICKNESS_MM / 2.0).flatMap { path ->
            path.indices.flatMap { i ->
                val a = path[i]
                val b = path[(i + 1) % path.size]
                val spans = maxOf(1, floor(a.distanceTo(b) / finish.postSpacingMm + 0.999).toInt())
                (0 until spans).map { k ->
                    val t = k.toDouble() / spans
                    val x = a.xMm + (b.xMm - a.xMm) * t
                    val y = a.yMm + (b.yMm - a.yMm) * t
                    listOf(
                        BimPoint2(x - half, y - half), BimPoint2(x + half, y - half),
                        BimPoint2(x + half, y + half), BimPoint2(x - half, y + half)
                    )
                }
            }
        }
    }

    /**
     * Franja de cada lado del [ring] entre [from] y [to] mm medidos desde él hacia
     * dentro (negativos hacia fuera), a inglete en las esquinas. Cada franja lleva
     * la distancia de un punto a su lado, que es lineal y permite inclinarla.
     */
    private fun sides(ring: List<BimPoint2>, from: Double, to: Double): List<Pair<List<BimPoint2>, (BimPoint2) -> Double>> {
        val turn = if (BimRoomGeometry.signedArea(ring) >= 0.0) 1.0 else -1.0
        val normals = ring.indices.map { i ->
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            val length = a.distanceTo(b).coerceAtLeast(1e-9)
            BimPoint2(-(b.yMm - a.yMm) / length * turn, (b.xMm - a.xMm) / length * turn)
        }
        fun corner(i: Int, offset: Double): BimPoint2 {
            val a = normals[(i + ring.size - 1) % ring.size]
            val b = normals[i]
            val dot = a.xMm * b.xMm + a.yMm * b.yMm
            val scale = offset / (1.0 + dot).coerceAtLeast(0.1)
            return BimPoint2(ring[i].xMm + (a.xMm + b.xMm) * scale, ring[i].yMm + (a.yMm + b.yMm) * scale)
        }
        return ring.indices.mapNotNull { i ->
            val j = (i + 1) % ring.size
            if (hypot(ring[j].xMm - ring[i].xMm, ring[j].yMm - ring[i].yMm) < 1.0) return@mapNotNull null
            val quad = listOf(corner(i, from), corner(j, from), corner(j, to), corner(i, to))
            val normal = normals[i]
            val origin = ring[i]
            val distance: (BimPoint2) -> Double = {
                (it.xMm - origin.xMm) * normal.xMm + (it.yMm - origin.yMm) * normal.yMm
            }
            (if (turn > 0) quad else quad.asReversed()) to distance
        }
    }

    /**
     * Mallas del peto sobre el contorno [ring], limitado a [area] y sin [cuts].
     * [bottom] es su apoyo y [heightMm] la altura total sobre él, en el borde exterior.
     * La albardilla solo se corta con [copingCuts]: lo que no sube hasta ella, como un
     * canalón, no la recorta.
     */
    fun meshes(
        roof: BimRoof, finish: BimParapetFinish, ring: List<BimPoint2>, area: List<BimPoint2>,
        cuts: List<List<BimPoint2>>, bottom: (BimPoint2) -> Double, heightMm: Double,
        edges: MutableList<BimPoint3>, copingCuts: List<List<BimPoint2>> = cuts
    ): List<BimMesh> {
        val thickness = BimSceneBuilder.PARAPET_THICKNESS_MM
        val render = finish.renderMm.coerceIn(0.0, thickness / 3.0)
        val coping = if (finish.rendered) 0.0 else finish.copingMm.coerceIn(0.0, heightMm)
        val over = if (coping > 0.0) finish.overhangMm else 0.0
        val fall = tan(Math.toRadians(BimParapetFinish.SLOPE_DEGREES))
        // Lo que baja la coronación a [d] mm de la cara exterior, desde el borde alto.
        fun drop(d: Double) = (d + over) * fall
        val cap = if (finish.rendered) render else 0.0
        val lowest = heightMm - coping - cap - drop(thickness - render)
        val band = finish.bandMm.coerceIn(0.0, maxOf(0.0, lowest))

        val result = LinkedHashMap<BimMaterialId, MutableList<BimPoint3>>()
        /** Volumen entre [from] y [to] de cada lado; las cotas dependen del punto y su distancia. */
        fun add(
            material: BimMaterialId?, from: Double, to: Double, region: List<BimPoint2>, holes: List<List<BimPoint2>>,
            low: (BimPoint2, Double) -> Double, high: (BimPoint2, Double) -> Double,
            only: List<List<BimPoint2>>? = null, lines: MutableList<BimPoint3> = ArrayList()
        ) {
            if (to - from < 0.01) return
            val triangles = if (material == null) ArrayList() else result.getOrPut(material) { ArrayList() }
            for ((quad, distance) in sides(ring, from, to)) {
                var parts = BimRoomGeometry.common(quad, region)
                if (only != null) parts = parts.flatMap { part -> only.flatMap { BimRoomGeometry.common(part, it) } }
                for (part in parts) {
                    for (rings in BimRoomGeometry.minus(part, holes)) {
                        BimSceneBuilder.solid(
                            rings, { low(it, distance(it)) }, { high(it, distance(it)) }, triangles, lines
                        )
                    }
                }
            }
        }

        val crown: (BimPoint2, Double) -> Double = { p, d -> bottom(p) + heightMm - coping - drop(d) }
        val body: (BimPoint2, Double) -> Double = { p, d -> crown(p, d) - cap }
        val floor: (BimPoint2, Double) -> Double = { p, _ -> bottom(p) }
        val bandBottom: (BimPoint2, Double) -> Double = { p, _ -> bottom(p) + lowest - band }

        // Se ve un solo paño enfoscado: las aristas son las del peto entero, no las de
        // los pilaretes y la correa que quedan dentro.
        add(null, 0.0, thickness, area, cuts, floor, crown, lines = edges)
        if (render > 0.0) {
            add(RENDER, 0.0, render, area, cuts, floor, crown)
            add(RENDER, thickness - render, thickness, area, cuts, floor, crown)
            if (cap > 0.0) add(RENDER, render, thickness - render, area, cuts, body, crown)
        }
        val posts = posts(ring, finish)
        add(BLOCK, render, thickness - render, area, cuts + posts, floor, bandBottom)
        add(CONCRETE, render, thickness - render, area, cuts, floor, bandBottom, only = posts)
        add(CONCRETE, render, thickness - render, area, cuts, bandBottom, body)
        if (coping > 0.0) {
            // La albardilla vuela por las dos caras, con un goterón bajo cada vuelo.
            val wide = if (over > 0.0) BimRoomGeometry.inset(area, -over).firstOrNull() ?: area else area
            val top: (BimPoint2, Double) -> Double = { p, d -> bottom(p) + heightMm - drop(d) }
            add(null, -over, thickness + over, wide, copingCuts, crown, top, lines = edges)
            val gap = BimParapetFinish.DRIP_GAP_MM
            val end = gap + BimParapetFinish.DRIP_WIDTH_MM
            val depth = minOf(BimParapetFinish.DRIP_DEPTH_MM, coping / 2.0)
            val grooved: (BimPoint2, Double) -> Double = { p, d -> crown(p, d) + depth }
            if (over >= end) {
                add(COPING, -over, -end, wide, copingCuts, crown, top)
                add(COPING, -end, -gap, wide, copingCuts, grooved, top)
                add(COPING, -gap, thickness + gap, wide, copingCuts, crown, top)
                add(COPING, thickness + gap, thickness + end, wide, copingCuts, grooved, top)
                add(COPING, thickness + end, thickness + over, wide, copingCuts, crown, top)
            } else {
                add(COPING, -over, thickness + over, wide, copingCuts, crown, top)
            }
        }
        return result.filterValues { it.isNotEmpty() }
            .map { (material, triangles) -> BimMesh(roof.id.value, BimMeshKind.PARAPET, triangles, material) }
    }
}
