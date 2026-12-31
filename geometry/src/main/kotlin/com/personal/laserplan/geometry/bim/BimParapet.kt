package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.floor

/**
 * Peto de obra completo: fábrica con pilaretes cada [postSpacingMm] (0 sin ellos),
 * correa de [bandMm] en coronación, enfoscado de [renderMm] a las dos caras y
 * albardilla de [copingWidthMm] × [copingMm]. La altura del peto incluye la
 * albardilla y su grosor total no cambia: el enfoscado sale de él.
 */
data class BimParapetFinish(
    val copingWidthMm: Double = 240.0,
    val copingMm: Double = 25.0,
    val renderMm: Double = 15.0,
    val postSpacingMm: Double = 2000.0,
    val postMm: Double = 150.0,
    val bandMm: Double = 100.0
) {
    /** Lo que sobresale la albardilla por cada cara. */
    val overhangMm: Double get() = maxOf(0.0, (copingWidthMm - BimSceneBuilder.PARAPET_THICKNESS_MM) / 2.0)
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
     * Mallas del peto sobre el contorno [ring], limitado a [area] y sin [cuts].
     * [bottom] es su apoyo y [heightMm] la altura total sobre él. La albardilla solo se corta
     * con [copingCuts]: lo que no sube hasta ella, como un canalón, no la recorta.
     */
    fun meshes(
        roof: BimRoof, finish: BimParapetFinish, ring: List<BimPoint2>, area: List<BimPoint2>,
        cuts: List<List<BimPoint2>>, bottom: (BimPoint2) -> Double, heightMm: Double,
        edges: MutableList<BimPoint3>, copingCuts: List<List<BimPoint2>> = cuts
    ): List<BimMesh> {
        val thickness = BimSceneBuilder.PARAPET_THICKNESS_MM
        val render = finish.renderMm.coerceIn(0.0, thickness / 3.0)
        val coping = finish.copingMm.coerceIn(0.0, heightMm)
        val band = finish.bandMm.coerceIn(0.0, heightMm - coping)
        val top: (BimPoint2) -> Double = { bottom(it) + heightMm - coping }
        val bandBottom: (BimPoint2) -> Double = { top(it) - band }

        fun strip(from: Double, to: Double): List<List<List<BimPoint2>>> {
            val outer = if (from == 0.0) listOf(ring) else BimRoomGeometry.inset(ring, from)
            val inner = BimRoomGeometry.inset(ring, to)
            return outer.flatMap { BimRoomGeometry.common(it, area) }
                .flatMap { BimRoomGeometry.minus(it, inner + cuts) }
        }

        val result = ArrayList<BimMesh>()
        fun add(
            material: BimMaterialId, rings: List<List<List<BimPoint2>>>, low: (BimPoint2) -> Double,
            high: (BimPoint2) -> Double, lines: MutableList<BimPoint3> = ArrayList()
        ) {
            val triangles = ArrayList<BimPoint3>()
            rings.forEach { BimSceneBuilder.solid(it, low, high, triangles, lines) }
            if (triangles.isNotEmpty()) {
                result += BimMesh(roof.id.value, BimMeshKind.PARAPET, triangles, material)
            }
        }

        // Se ve un solo paño enfoscado: las aristas son las del peto entero, no las de
        // los pilaretes y la correa que quedan dentro.
        strip(0.0, thickness).forEach { BimSceneBuilder.solid(it, bottom, top, ArrayList(), edges) }
        if (render > 0.0) add(RENDER, strip(0.0, render) + strip(thickness - render, thickness), bottom, top)
        val core = strip(render, thickness - render)
        val posts = posts(ring, finish)
        add(BLOCK, core.flatMap { BimRoomGeometry.minus(it.first(), it.drop(1) + posts) }, bottom, bandBottom)
        add(
            CONCRETE,
            core.flatMap { region -> posts.flatMap { BimRoomGeometry.common(region.first(), it) } }.map { listOf(it) },
            bottom, bandBottom
        )
        if (band > 0.0) add(CONCRETE, core, bandBottom, top)
        if (coping > 0.0) {
            // La albardilla vuela por las dos caras.
            val over = finish.overhangMm
            val outer = if (over > 0.0) BimRoomGeometry.inset(ring, -over) else listOf(ring)
            val inner = BimRoomGeometry.inset(ring, thickness + over)
            val wide = if (over > 0.0) BimRoomGeometry.inset(area, -over) else listOf(area)
            val rings = outer.flatMap { o -> wide.flatMap { BimRoomGeometry.common(o, it) } }
                .flatMap { BimRoomGeometry.minus(it, inner + copingCuts) }
            add(COPING, rings, top, { bottom(it) + heightMm }, edges)
        }
        return result
    }
}
