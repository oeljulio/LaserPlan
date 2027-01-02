package com.personal.laserplan.bim.link

import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimScene
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Imagen como píxeles ARGB por filas. */
class BimLinkPicture(val width: Int, val height: Int, val pixels: IntArray)

/**
 * Dibuja la escena 3D en paralelo, sin tarjeta gráfica: cada píxel guarda la cara más
 * cercana, así que lo tapado no se ve. Sirve para inspeccionar, no sustituye a la vista 3D.
 */
object BimLinkImage3d {
    private const val SIDE_PX = 1400
    private const val MARGIN_PX = 24
    private const val WHITE = -0x1
    private const val INK = -0xdddddd

    /**
     * [azimuthDegrees] es desde dónde se mira en planta (-90 de frente, 0 desde la derecha) y
     * [elevationDegrees] la altura del ojo (90 desde arriba, negativo desde abajo). Con
     * [focus] se encuadra solo un cubo de [reachMm] alrededor de ese punto.
     */
    fun draw(
        scene: BimScene, azimuthDegrees: Double, elevationDegrees: Double,
        focus: BimPoint3? = null, reachMm: Double = 0.0
    ): BimLinkPicture {
        require(!scene.isEmpty) { "No hay nada que ver en 3D." }
        val (right, up, back) = BimOrbitCamera(
            yawDegrees = azimuthDegrees, pitchDegrees = elevationDegrees, parallel = true
        ).basis()
        val origin = focus ?: scene.minimum
        fun along(p: BimPoint3, axis: BimPoint3) = (p.xMm - origin.xMm) * axis.xMm +
            (p.yMm - origin.yMm) * axis.yMm + (p.zMm - origin.zMm) * axis.zMm

        var minX = Double.MAX_VALUE
        var maxX = -Double.MAX_VALUE
        var minY = Double.MAX_VALUE
        var maxY = -Double.MAX_VALUE
        if (focus != null) {
            require(reachMm > 0.0) { "«radioMm» debe ser positivo." }
            minX = -reachMm; maxX = reachMm; minY = -reachMm; maxY = reachMm
        } else {
            for (mesh in scene.meshes) for (p in mesh.triangles) {
                val x = along(p, right)
                val y = along(p, up)
                minX = min(minX, x); maxX = max(maxX, x); minY = min(minY, y); maxY = max(maxY, y)
            }
        }
        val scale = (SIDE_PX - 2 * MARGIN_PX) / max(max(maxX - minX, maxY - minY), 1.0)
        val width = ceil((maxX - minX) * scale).toInt() + 2 * MARGIN_PX
        val height = ceil((maxY - minY) * scale).toInt() + 2 * MARGIN_PX
        val pixels = IntArray(width * height) { WHITE }
        val nearest = FloatArray(width * height) { -Float.MAX_VALUE }
        fun screen(p: BimPoint3) = Triple(
            (along(p, right) - minX) * scale + MARGIN_PX,
            (maxY - along(p, up)) * scale + MARGIN_PX,
            along(p, back)
        )

        for (mesh in scene.meshes) {
            val colour = colour(mesh.kind)
            var i = 0
            while (i + 2 < mesh.triangles.size) {
                val p = mesh.triangles[i]
                val q = mesh.triangles[i + 1]
                val r = mesh.triangles[i + 2]
                i += 3
                val a = screen(p)
                val b = screen(q)
                val c = screen(r)
                val area = (b.first - a.first) * (c.second - a.second) - (b.second - a.second) * (c.first - a.first)
                if (abs(area) < 1e-9) continue
                val shaded = shade(colour, p, q, r, back, up, right)
                val fromX = max(0, floor(minOf(a.first, b.first, c.first)).toInt())
                val toX = min(width - 1, ceil(maxOf(a.first, b.first, c.first)).toInt())
                val fromY = max(0, floor(minOf(a.second, b.second, c.second)).toInt())
                val toY = min(height - 1, ceil(maxOf(a.second, b.second, c.second)).toInt())
                for (y in fromY..toY) for (x in fromX..toX) {
                    val px = x + 0.5
                    val py = y + 0.5
                    val wb = ((px - a.first) * (c.second - a.second) - (py - a.second) * (c.first - a.first)) / area
                    val wc = ((b.first - a.first) * (py - a.second) - (b.second - a.second) * (px - a.first)) / area
                    if (wb < -1e-6 || wc < -1e-6 || wb + wc > 1.000001) continue
                    val depth = (a.third + wb * (b.third - a.third) + wc * (c.third - a.third)).toFloat()
                    val at = y * width + x
                    if (depth > nearest[at]) {
                        nearest[at] = depth
                        pixels[at] = shaded
                    }
                }
            }
        }

        // Aristas: solo donde no queda nada delante.
        val slack = max(10.0, 2.5 / scale).toFloat()
        var i = 0
        while (i + 1 < scene.edges.size) {
            val a = screen(scene.edges[i])
            val b = screen(scene.edges[i + 1])
            i += 2
            val steps = ceil(max(abs(b.first - a.first), abs(b.second - a.second))).toInt().coerceIn(1, 20_000)
            for (step in 0..steps) {
                val t = step.toDouble() / steps
                val x = floor(a.first + (b.first - a.first) * t).toInt()
                val y = floor(a.second + (b.second - a.second) * t).toInt()
                if (x !in 0 until width || y !in 0 until height) continue
                val at = y * width + x
                if (a.third + (b.third - a.third) * t + slack >= nearest[at]) pixels[at] = INK
            }
        }
        return BimLinkPicture(width, height, pixels)
    }

    private fun shade(
        colour: Int, p: BimPoint3, q: BimPoint3, r: BimPoint3, back: BimPoint3, up: BimPoint3, right: BimPoint3
    ): Int {
        val ux = q.xMm - p.xMm
        val uy = q.yMm - p.yMm
        val uz = q.zMm - p.zMm
        val vx = r.xMm - p.xMm
        val vy = r.yMm - p.yMm
        val vz = r.zMm - p.zMm
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val length = sqrt(nx * nx + ny * ny + nz * nz).takeIf { it > 0.0 } ?: return colour
        // Luz desde arriba a la izquierda del observador: distingue las tres caras de una esquina.
        val lx = back.xMm + 0.6 * up.xMm - 0.4 * right.xMm
        val ly = back.yMm + 0.6 * up.yMm - 0.4 * right.yMm
        val lz = back.zMm + 0.6 * up.zMm - 0.4 * right.zMm
        val light = abs(nx * lx + ny * ly + nz * lz) / (length * sqrt(lx * lx + ly * ly + lz * lz))
        val k = 0.55 + 0.45 * light
        fun channel(shift: Int) = (((colour shr shift) and 0xff) * k).toInt().coerceIn(0, 255) shl shift
        return (0xff shl 24) or channel(16) or channel(8) or channel(0)
    }

    private fun colour(kind: BimMeshKind): Int = when (kind) {
        BimMeshKind.WALL -> 0xFFE8D9C0
        BimMeshKind.SLAB -> 0xFFC9C9C9
        BimMeshKind.COLUMN -> 0xFF8E9AA6
        BimMeshKind.BEAM, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL -> 0xFF9FB4C7
        BimMeshKind.ROOF -> 0xFFD98B6A
        BimMeshKind.PARAPET, BimMeshKind.UPSTAND -> 0xFFD7B98E
        BimMeshKind.FOOTING -> 0xFFA9907A
        BimMeshKind.WINDOW -> 0xFFA8D8EA
        BimMeshKind.DOOR, BimMeshKind.SHUTTER -> 0xFFB5835A
        BimMeshKind.OBJECT -> 0xFF9DC08B
        else -> 0xFFBDB5C9
    }.toInt()
}
