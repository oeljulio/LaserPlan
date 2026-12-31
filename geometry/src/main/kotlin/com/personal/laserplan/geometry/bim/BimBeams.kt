package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry

/** Forma y altura de las vigas. */
object BimBeams {
    /**
     * Contorno antihorario. En un extremo sobre pilar llega hasta la cara exterior
     * del pilar; sobre otra viga se alarga medio ancho para cerrar la esquina.
     */
    fun footprint(document: BimDocument, beam: BimBeam): List<BimPoint2> {
        val length = beam.location.distanceTo(beam.end)
        val ux = (beam.end.xMm - beam.location.xMm) / length
        val uy = (beam.end.yMm - beam.location.yMm) / length
        val half = beam.widthMm / 2.0
        fun extra(at: BimPoint2, direction: Double): Double {
            val columns = document.elements().filterIsInstance<BimColumn>()
                .filter { it.levelId == beam.levelId && it.location.distanceTo(at) < 1.0 }
            if (columns.isNotEmpty()) {
                return columns.maxOf { column ->
                    BimBuildingGeometry.footprint(column)
                        .maxOf { ((it.xMm - at.xMm) * ux + (it.yMm - at.yMm) * uy) * direction }
                }
            }
            return if (joined(document, beam, at)) half else 0.0
        }
        val from = -extra(beam.location, -1.0)
        val to = length + extra(beam.end, 1.0)
        fun point(along: Double, side: Double) = BimPoint2(
            beam.location.xMm + ux * along - uy * (side + beam.offsetMm),
            beam.location.yMm + uy * along + ux * (side + beam.offsetMm)
        )
        return listOf(point(from, -half), point(to, -half), point(to, half), point(from, half))
    }

    private fun joined(document: BimDocument, beam: BimBeam, at: BimPoint2) = document.elements().any {
        it.levelId == beam.levelId && it.id != beam.id && when (it) {
            is BimBeam -> it.location.distanceTo(at) < 1.0 || it.end.distanceTo(at) < 1.0
            else -> false
        }
    }

    /**
     * Cota absoluta de la cara superior de una viga inclinada en cada punto de
     * planta: interpola entre sus extremos según la distancia a lo largo del eje.
     */
    fun surface(document: BimDocument, beam: BimBeam): (BimPoint2) -> Double {
        val base = document.level(beam.levelId)?.elevationMm ?: 0.0
        val start = base + (beam.startTopMm ?: 0.0)
        val end = base + (beam.endTopMm ?: 0.0)
        val dx = beam.end.xMm - beam.location.xMm
        val dy = beam.end.yMm - beam.location.yMm
        val square = dx * dx + dy * dy
        return { at ->
            val t = ((at.xMm - beam.location.xMm) * dx + (at.yMm - beam.location.yMm) * dy) / square
            start + (end - start) * t
        }
    }

    /** Cara superior: la de la capa resistente que la cubre o, sin nada encima, la planta siguiente. */
    fun top(document: BimDocument, beam: BimBeam): Double {
        val level = document.level(beam.levelId) ?: return 0.0
        val middle = BimPoint2((beam.location.xMm + beam.end.xMm) / 2.0, (beam.location.yMm + beam.end.yMm) / 2.0)
        return BimStoreys.structureTopAt(document, level, middle)
            ?: BimStoreys.next(document, level)?.elevationMm
            ?: (level.elevationMm + 2600.0 + BimBeam.DEFAULT_DEPTH_MM)
    }

    /** Si algún pilar, muro u otra viga de la planta recibe el extremo [at]. */
    fun supported(document: BimDocument, beam: BimBeam, at: BimPoint2): Boolean {
        fun inside(ring: List<BimPoint2>) = BimRoomGeometry.shellAt(listOf(ring), at) != null
        if (BimStoreys.columnsOn(document, beam.levelId).any { inside(it.footprint) }) return true
        if (document.elements().any {
                it is BimBeam && it.id != beam.id && it.levelId == beam.levelId && inside(footprint(document, it))
            }
        ) return true
        return document.walls().filter { it.levelId == beam.levelId }.any { wall ->
            val a = document.node(wall.startNodeId)?.position ?: return@any false
            val b = document.node(wall.endNodeId)?.position ?: return@any false
            val dx = b.xMm - a.xMm
            val dy = b.yMm - a.yMm
            val t = (((at.xMm - a.xMm) * dx + (at.yMm - a.yMm) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
            at.distanceTo(BimPoint2(a.xMm + dx * t, a.yMm + dy * t)) <= wall.thicknessMm / 2.0 + 1.0
        }
    }
}
