package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.atan2

/**
 * Un objeto de pared que toca un muro va con él: si el muro se mueve o cambia de grosor,
 * el objeto sigue apoyado. No se guarda nada: el apoyo es el contacto que había antes.
 */
internal object BimObjectHosting {
    private const val CONTACT_MM = 2.0

    class Side(val wall: BimWall, val a: BimPoint2, val b: BimPoint2) {
        val length = a.distanceTo(b)
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        fun station(p: BimPoint2) = (p.xMm - a.xMm) * ux + (p.yMm - a.yMm) * uy
        fun offset(p: BimPoint2) = (p.yMm - a.yMm) * ux - (p.xMm - a.xMm) * uy
        fun same(o: Side) = a == o.a && b == o.b && wall.thicknessMm == o.wall.thicknessMm
    }

    private fun sides(walls: Collection<BimWall>, nodes: Map<BimNodeId, BimNode>, level: BimLevelId) =
        walls.filter { it.levelId == level }.mapNotNull {
            val a = nodes[it.startNodeId]?.position ?: return@mapNotNull null
            val b = nodes[it.endNodeId]?.position ?: return@mapNotNull null
            if (a.distanceTo(b) < 1.0) null else Side(it, a, b)
        }

    private fun facing(side: Side, at: BimPoint2): Double {
        val sign = if (side.offset(at) > 0) 1.0 else -1.0
        return (Math.toDegrees(atan2(-side.uy * sign, -(side.ux * sign))) + 360.0) % 360.0
    }

    private fun turn(a: Double, b: Double) = abs(((a - b) % 360.0 + 540.0) % 360.0 - 180.0)

    /** Si la trasera de [element] toca la cara de [side]. */
    private fun backs(side: Side, element: BimObject) =
        side.station(element.location) in -element.widthMm / 2.0..side.length + element.widthMm / 2.0 &&
            turn(element.rotationDeg, facing(side, element.location)) < 0.5 &&
            abs(abs(side.offset(element.location)) - side.wall.thicknessMm / 2.0 - element.depthMm / 2.0) <= CONTACT_MM

    /** Si un costado de [element], apoyado en [back], toca la cara de [side]. */
    private fun flanks(side: Side, back: Side, element: BimObject): Boolean =
        abs(back.ux * side.uy - back.uy * side.ux) > 0.99 &&
            abs(abs(side.offset(element.location)) - side.wall.thicknessMm / 2.0 - element.widthMm / 2.0) <= CONTACT_MM &&
            side.station(element.location) in -element.depthMm..side.length + element.depthMm

    fun follow(
        before: BimDocument, walls: Map<BimWallId, BimWall>, nodes: Map<BimNodeId, BimNode>,
        elements: MutableMap<BimBuildingId, BimBuildingElement>
    ) {
        if (walls == before.wallStore && nodes == before.nodeStore) return
        val placed = before.elementStore.values.filterIsInstance<BimObject>().filter {
            // Lo que la propia orden cambia se deja como lo pide.
            it.definition.mount == BimObjectMount.WALL && elements[it.id] === it
        }
        placed.groupBy { it.levelId }.forEach { (level, objects) ->
            val was = sides(before.wallStore.values, before.nodeStore, level)
            val now = sides(walls.values, nodes, level)
            val byId = now.associateBy { it.wall.id }
            objects.forEach { element ->
                val back = was.firstOrNull { backs(it, element) } ?: return@forEach
                var moved = element
                val after = byId[back.wall.id]
                // Partir o alargar el muro no mueve nada: el objeto sigue tocando alguno.
                if (after != null && !after.same(back) && now.none { backs(it, element) }) {
                    val station = back.station(element.location)
                    val along = if (after.a != back.a && after.b == back.b) after.length - (back.length - station)
                    else station
                    val sign = if (back.offset(element.location) > 0) 1.0 else -1.0
                    val nx = -after.uy * sign
                    val ny = after.ux * sign
                    val out = after.wall.thicknessMm / 2.0 + element.depthMm / 2.0
                    moved = element.copy(
                        location = BimPoint2(
                            after.a.xMm + after.ux * along + nx * out, after.a.yMm + after.uy * along + ny * out
                        ),
                        rotationDeg = (Math.toDegrees(atan2(nx, -ny)) + 360.0) % 360.0
                    )
                }
                val against = byId[back.wall.id]
                val flank = was.firstOrNull { it !== back && flanks(it, back, element) }
                val changed = flank?.let { byId[it.wall.id] }
                if (against != null && flank != null && changed != null && !changed.same(flank)) {
                    val sign = if (changed.offset(element.location) > 0) 1.0 else -1.0
                    // Punto de la cara nueva del costado, medido a lo largo del muro trasero.
                    val nx = -changed.uy * sign
                    val ny = changed.ux * sign
                    val reach = changed.wall.thicknessMm / 2.0 + element.widthMm / 2.0
                    val dot = against.ux * nx + against.uy * ny
                    if (abs(dot) > 0.9) {
                        val gap = (moved.location.xMm - changed.a.xMm) * nx + (moved.location.yMm - changed.a.yMm) * ny
                        val shift = (reach - gap) / dot
                        moved = moved.copy(location = BimPoint2(
                            moved.location.xMm + against.ux * shift, moved.location.yMm + against.uy * shift
                        ))
                    }
                }
                if (moved != element) elements[element.id] = moved
            }
        }
    }
}
