package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.floor

/** Remates de una cubierta plana: impermeabilización, barandilla y peldaño de salida. */
object BimRoofDetails {
    private const val UPSTAND_THICKNESS_MM = 15.0
    private const val POST_MM = 40.0
    private const val RAIL_MM = 50.0
    private const val POST_SPACING_MM = 1000.0
    private const val STEP_DEPTH_MM = 300.0

    /** Umbral a partir del cual se dibuja el peldaño exterior. */
    const val STEP_FROM_SILL_MM = 150.0

    fun waterproofed(document: BimDocument, roof: BimRoof): Boolean =
        roof.typeId?.let(document::slabType)?.layers
            ?.any { it.function == BimLayerFunction.WATERPROOFING } == true

    /** Puertas de la planta superior que abren a la cubierta [roof]. */
    fun exits(document: BimDocument, level: BimLevel, roof: BimRoof): List<BimOpening> {
        val next = BimStoreys.next(document, level) ?: return emptyList()
        val roofTop = level.elevationMm + roof.baseOffsetMm + roof.thicknessMm
        return document.openings().filter { opening ->
            if (opening.type != BimOpeningType.DOOR) return@filter false
            val wall = document.wall(opening.hostWallId)?.takeIf { it.levelId == next.id } ?: return@filter false
            kotlin.math.abs(BimStoreys.wallBase(document, wall) - roofTop) < 1.0
        }
    }

    internal fun meshes(
        document: BimDocument, level: BimLevel, roof: BimRoof, faces: List<List<BimPoint2>>, roofTop: Double,
        upper: List<List<BimPoint2>>, edges: MutableList<BimPoint3>,
        falls: BimFallPlan
    ): List<BimMesh> {
        val result = ArrayList<BimMesh>()
        val doors = exits(document, level, roof)
        if (roof.upstandMm > 0.0 && waterproofed(document, roof)) {
            val triangles = ArrayList<BimPoint3>()
            // Bajo una salida sin umbral suficiente no hay paramento donde subir.
            val gaps = doors.filter { sill(it) < roof.upstandMm }.mapNotNull { box(document, it, 0.0, 400.0) }
            for (face in faces) {
                val strips = ArrayList<List<List<BimPoint2>>>()
                if (roof.parapetMm > 0.0) {
                    for (outer in BimRoomGeometry.inset(face, BimSceneBuilder.PARAPET_THICKNESS_MM)) {
                        val inner = BimRoomGeometry.inset(outer, UPSTAND_THICKNESS_MM)
                        strips += BimRoomGeometry.minus(outer, inner + upper + gaps)
                    }
                }
                for (shell in upper) {
                    for (outer in BimRoomGeometry.inset(shell, -UPSTAND_THICKNESS_MM)) {
                        BimRoomGeometry.common(outer, face).forEach {
                            strips += BimRoomGeometry.minus(it, listOf(shell) + gaps)
                        }
                    }
                }
                strips.forEach { rings ->
                    if (!falls.active) {
                        BimSceneBuilder.solid(rings, { roofTop }, { roofTop + roof.upstandMm }, triangles, edges)
                        return@forEach
                    }
                    // La lámina sube desde la superficie: se parte por paños para seguirlos.
                    for (pane in falls.faces) {
                        for (part in BimRoomGeometry.common(rings.first(), pane.ring)) {
                            for (piece in BimRoomGeometry.minus(part, rings.drop(1))) {
                                fun top(p: BimPoint2) = roofTop + falls.shiftMm + pane.heightAt(p)
                                BimSceneBuilder.solid(piece, ::top, { top(it) + roof.upstandMm }, triangles, edges)
                            }
                        }
                    }
                }
            }
            if (triangles.isNotEmpty()) result += BimMesh(roof.id.value, BimMeshKind.UPSTAND, triangles)
        }
        if (roof.railingMm > roof.parapetMm) {
            val triangles = ArrayList<BimPoint3>()
            val floor = roofTop + if (falls.active) falls.edgeShiftMm else 0.0
            val foot = floor + roof.parapetMm
            val rail = floor + roof.railingMm
            for (face in faces) {
                for (outer in BimRoomGeometry.inset(face, 50.0)) {
                    val inner = BimRoomGeometry.inset(outer, RAIL_MM)
                    BimRoomGeometry.minus(outer, inner + upper).forEach { rings ->
                        BimSceneBuilder.solid(rings, { maxOf(foot, rail - RAIL_MM) }, { rail }, triangles, edges)
                    }
                }
                for (path in BimRoomGeometry.inset(face, 75.0)) {
                    for (i in path.indices) {
                        val a = path[i]
                        val b = path[(i + 1) % path.size]
                        val length = a.distanceTo(b)
                        val spans = maxOf(1, floor(length / POST_SPACING_MM).toInt())
                        for (k in 0 until spans) {
                            val t = k.toDouble() / spans
                            val at = BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
                            if (BimRoomGeometry.shellAt(upper, at) != null) continue
                            if (rail - RAIL_MM <= foot) continue
                            val half = POST_MM / 2.0
                            val post = listOf(
                                BimPoint2(at.xMm - half, at.yMm - half), BimPoint2(at.xMm + half, at.yMm - half),
                                BimPoint2(at.xMm + half, at.yMm + half), BimPoint2(at.xMm - half, at.yMm + half)
                            )
                            BimSceneBuilder.solid(listOf(post), { foot }, { rail - RAIL_MM }, triangles, edges)
                        }
                    }
                }
            }
            if (triangles.isNotEmpty()) result += BimMesh(roof.id.value, BimMeshKind.RAILING, triangles)
        }
        for (door in doors.filter { sill(it) >= STEP_FROM_SILL_MM }) {
            val wall = document.wall(door.hostWallId) ?: continue
            val reach = wall.thicknessMm / 2.0 + STEP_DEPTH_MM / 2.0
            val side = listOf(1.0, -1.0).firstOrNull { side ->
                val middle = point(document, door, door.widthMm / 2.0, reach * side) ?: return@firstOrNull false
                BimRoomGeometry.shellAt(upper, middle) == null && BimRoomGeometry.shellAt(faces, middle) != null
            } ?: continue
            val step = box(document, door, side * wall.thicknessMm / 2.0, side * STEP_DEPTH_MM) ?: continue
            val triangles = ArrayList<BimPoint3>()
            BimSceneBuilder.solid(listOf(step), { roofTop }, { roofTop + sill(door) / 2.0 }, triangles, edges)
            result += BimMesh(door.id.value, BimMeshKind.STAIR, triangles)
        }
        return result
    }

    fun sill(opening: BimOpening): Double = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0

    private fun point(document: BimDocument, opening: BimOpening, along: Double, side: Double): BimPoint2? {
        val wall = document.wall(opening.hostWallId) ?: return null
        val a = document.node(wall.startNodeId)?.position ?: return null
        val b = document.node(wall.endNodeId)?.position ?: return null
        val length = a.distanceTo(b)
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        val station = opening.offsetFromStartMm + along
        return BimPoint2(a.xMm + ux * station - uy * side, a.yMm + uy * station + ux * side)
    }

    /** Rectángulo del ancho de la puerta, desde [from] y con fondo [depth] perpendicular al muro. */
    private fun box(document: BimDocument, door: BimOpening, from: Double, depth: Double): List<BimPoint2>? {
        val start = if (from == 0.0) -depth / 2.0 else from
        val ring = listOf(0.0 to start, door.widthMm to start, door.widthMm to start + depth, 0.0 to start + depth)
            .map { (along, side) -> point(document, door, along, side) ?: return null }
        return if (BimRoomGeometry.signedArea(ring) >= 0.0) ring else ring.reversed()
    }
}
