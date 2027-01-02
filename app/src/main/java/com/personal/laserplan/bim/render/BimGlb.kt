package com.personal.laserplan.bim.render

import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimScene
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/** Cámara en coordenadas del dibujo; [back] es cuánto se retrasó el ojo. */
class BimRenderPose(val eye: DoubleArray, val target: DoubleArray, val up: DoubleArray, val back: Double)

/**
 * Convierte cada pieza de la escena en un glTF binario en memoria, en metros,
 * con Y hacia arriba y respecto a un origen común. El sombreado va en el color de cada vértice,
 * así que no hacen falta luces y los colores son siempre los mismos.
 */
object BimGlb {
    /** Color RGBA de cada grupo; el orden es el de dibujo. */
    private enum class Group(val red: Float, val green: Float, val blue: Float, val alpha: Float) {
        WALL(0.86f, 0.87f, 0.89f, 1f),
        SLAB(0.76f, 0.73f, 0.68f, 1f),
        DOOR(0.66f, 0.49f, 0.33f, 1f),
        ROOF(0.73f, 0.42f, 0.30f, 1f),
        STRUCTURE(0.62f, 0.64f, 0.68f, 1f),
        TERRAIN(0.56f, 0.66f, 0.42f, 1f),
        PARCEL(0.82f, 0.74f, 0.50f, 1f),
        SITE_LINES(0.16f, 0.36f, 0.18f, 1f),
        CUT(0.36f, 0.34f, 0.33f, 1f),
        SELECTED(0.25f, 0.52f, 0.96f, 1f),
        EDGES(0.20f, 0.24f, 0.32f, 1f),
        WINDOW(0.45f, 0.70f, 0.90f, 0.45f),
        OBJECT_WHITE(0.93f, 0.93f, 0.91f, 1f),
        OBJECT_CERAMIC(0.97f, 0.97f, 0.96f, 1f),
        OBJECT_WOOD(0.71f, 0.54f, 0.36f, 1f),
        OBJECT_DARK(0.27f, 0.28f, 0.30f, 1f),
        OBJECT_METAL(0.66f, 0.69f, 0.71f, 1f),
        OBJECT_FABRIC(0.49f, 0.58f, 0.66f, 1f),
        OBJECT_GLASS(0.66f, 0.81f, 0.88f, 0.55f),
        OBJECT_WATER(0.79f, 0.84f, 0.87f, 1f)
    }

    private class Buffers(val group: Group) {
        val positions = ArrayList<Float>()
        val colors = ArrayList<Float>()
        val count get() = positions.size / 3
    }

    /** Distancia a partir de la cual el origen se vuelve a centrar, por precisión. */
    private const val ORIGIN_REACH_MM = 500_000.0

    /**
     * Origen del dibujo. Se conserva entre cambios: si siguiera siempre al
     * centro, al crecer el modelo habría que rehacer todas las piezas.
     */
    fun origin(previous: BimPoint3?, scene: BimScene): BimPoint3 {
        val centre = centre(scene)
        if (previous == null) return centre
        val far = maxOf(
            abs(centre.xMm - previous.xMm), abs(centre.yMm - previous.yMm), abs(centre.zMm - previous.zMm)
        )
        return if (far > ORIGIN_REACH_MM) centre else previous
    }

    /** Centro de la escena. */
    fun centre(scene: BimScene) = BimPoint3(
        (scene.minimum.xMm + scene.maximum.xMm) / 2.0,
        (scene.minimum.yMm + scene.maximum.yMm) / 2.0,
        (scene.minimum.zMm + scene.maximum.zMm) / 2.0
    )

    /**
     * Punto del modelo en las coordenadas del dibujo. Es la única conversión de
     * ejes: la usan tanto la geometría como la cámara.
     */
    fun point(centre: BimPoint3, p: BimPoint3) = doubleArrayOf(
        (p.xMm - centre.xMm) / 1000.0,
        (p.zMm - centre.zMm) / 1000.0,
        -(p.yMm - centre.yMm) / 1000.0
    )

    /** Dirección del modelo en los ejes del dibujo. */
    fun direction(d: BimPoint3) = doubleArrayOf(d.xMm, d.zMm, -d.yMm)

    /** Dónde poner la cámara del dibujo para ver lo mismo que [camera]. */
    fun pose(camera: BimOrbitCamera, scene: BimScene, origin: BimPoint3 = centre(scene)): BimRenderPose {
        val eye = point(origin, camera.eye())
        // En paralela el ojo se aleja para que nada quede detrás de la cámara.
        val dx = scene.maximum.xMm - scene.minimum.xMm
        val dy = scene.maximum.yMm - scene.minimum.yMm
        val dz = scene.maximum.zMm - scene.minimum.zMm
        val back = if (camera.parallel) {
            sqrt(dx * dx + dy * dy + dz * dz) / 1000.0 + terrainReach(scene, camera.target) + 10.0
        } else 0.0
        val towards = direction(camera.basis().third)
        return BimRenderPose(
            DoubleArray(3) { eye[it] + towards[it] * back },
            point(origin, camera.target),
            direction(camera.upDirection()),
            back
        )
    }

    /** Metros hasta el punto del terreno más alejado de [from], para que no lo recorte la cámara. */
    fun terrainReach(scene: BimScene, from: BimPoint3): Double = ((scene.terrain + scene.siteLines).maxOfOrNull {
        val x = it.xMm - from.xMm
        val y = it.yMm - from.yMm
        val z = it.zMm - from.zMm
        sqrt(x * x + y * y + z * z)
    } ?: 0.0) / 1000.0

    /** Nombre del nodo de las aristas. */
    const val EDGES_NODE = "aristas"

    /** Nulo si no hay nada que dibujar. */
    fun write(piece: BimScenePiece, origin: BimPoint3): ByteArray? {
        val groups = Group.values().associateWith { Buffers(it) }

        fun add(buffers: Buffers, p: BimPoint3, shade: Float) {
            point(origin, p).forEach { buffers.positions += it.toFloat() }
            buffers.colors += linear(buffers.group.red * shade)
            buffers.colors += linear(buffers.group.green * shade)
            buffers.colors += linear(buffers.group.blue * shade)
            buffers.colors += buffers.group.alpha
        }

        piece.meshes.forEach { mesh ->
            val buffers = groups.getValue(
                when {
                    piece.selected -> Group.SELECTED
                    mesh.cut -> Group.CUT
                    mesh.finish != null -> Group.valueOf("OBJECT_" + mesh.finish!!.name)
                    mesh.kind == BimMeshKind.SLAB -> Group.SLAB
                    mesh.kind == BimMeshKind.ROOF || mesh.kind == BimMeshKind.UPSTAND -> Group.ROOF
                    mesh.kind == BimMeshKind.COLUMN || mesh.kind == BimMeshKind.STAIR ||
                        mesh.kind == BimMeshKind.RING_BEAM || mesh.kind == BimMeshKind.LINTEL ||
                        mesh.kind == BimMeshKind.FOOTING || mesh.kind == BimMeshKind.RAILING ||
                        mesh.kind == BimMeshKind.BEAM -> Group.STRUCTURE
                    mesh.kind == BimMeshKind.DRAINAGE -> Group.DOOR
                    mesh.kind == BimMeshKind.TILING -> Group.WINDOW
                    mesh.kind == BimMeshKind.DOOR || mesh.kind == BimMeshKind.SHUTTER -> Group.DOOR
                    mesh.kind == BimMeshKind.WINDOW -> Group.WINDOW
                    else -> Group.WALL
                }
            )
            mesh.triangles.chunked(3).forEach { triangle ->
                // La cara de corte va de un color uniforme, mire a donde mire.
                val shade = if (mesh.cut) 1f else shade(triangle[0], triangle[1], triangle[2])
                triangle.forEach { add(buffers, it, shade) }
            }
        }
        // Lo alto, más claro: el desnivel se aprecia aunque sea suave.
        val low = piece.terrain.minOfOrNull { it.zMm } ?: 0.0
        val range = (piece.terrain.maxOfOrNull { it.zMm } ?: 0.0) - low
        fun relief(p: BimPoint3): Float =
            if (range < 1.0) 1f else (0.75 + 0.4 * ((p.zMm - low) / range).coerceIn(0.0, 1.0)).toFloat()
        listOf(piece.terrain to Group.TERRAIN, piece.parcel to Group.PARCEL).forEach { (points, group) ->
            points.chunked(3).forEach { triangle ->
                val shade = shade(triangle[0], triangle[1], triangle[2])
                triangle.forEach { add(groups.getValue(group), it, shade * relief(it)) }
            }
        }
        piece.siteLines.forEach { add(groups.getValue(Group.SITE_LINES), it, 1f) }
        piece.edges.forEach { add(groups.getValue(Group.EDGES), it, 1f) }
        val drawn = groups.values.filter { it.count > 0 }
        return if (drawn.isEmpty()) null else pack(drawn)
    }

    /** El motor trabaja en color lineal; aquí los colores se definen como se ven. */
    fun linear(value: Float): Float = Math.pow(value.toDouble(), 2.2).toFloat()

    /** Más claro arriba; los lados cambian según su orientación. */
    private fun shade(a: BimPoint3, b: BimPoint3, c: BimPoint3): Float {
        val ux = b.xMm - a.xMm
        val uy = b.yMm - a.yMm
        val uz = b.zMm - a.zMm
        val vx = c.xMm - a.xMm
        val vy = c.yMm - a.yMm
        val vz = c.zMm - a.zMm
        val nx = uy * vz - uz * vy
        val ny = uz * vx - ux * vz
        val nz = ux * vy - uy * vx
        val length = sqrt(nx * nx + ny * ny + nz * nz)
        if (length == 0.0) return 1f
        return when {
            nz / length > 0.7 -> 1f
            nz / length < -0.7 -> 0.5f
            else -> (0.66 + 0.24 * abs(nx * 0.8 + ny * 0.6) / length).toFloat()
        }
    }

    private fun pack(groups: List<Buffers>): ByteArray {
        val size = groups.sumOf { it.count * (3 + 4 + 1) * 4 }
        val binary = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        val views = ArrayList<String>()
        val accessors = ArrayList<String>()
        val primitives = ArrayList<String>()
        val materials = ArrayList<String>()

        fun view(length: Int, start: Int, target: Int): Int {
            views += """{"buffer":0,"byteOffset":$start,"byteLength":$length,"target":$target}"""
            return views.size - 1
        }

        groups.forEach { buffers ->
            val count = buffers.count
            var start = binary.position()
            buffers.positions.forEach { binary.putFloat(it) }
            val axis = (0..2).map { i -> (0 until count).map { buffers.positions[it * 3 + i] } }
            accessors += """{"bufferView":${view(count * 12, start, 34962)},"componentType":5126,""" +
                """"count":$count,"type":"VEC3","min":[${axis.joinToString(",") { it.minOf { v -> v }.toString() }}],""" +
                """"max":[${axis.joinToString(",") { it.maxOf { v -> v }.toString() }}]}"""
            val position = accessors.size - 1
            start = binary.position()
            buffers.colors.forEach { binary.putFloat(it) }
            accessors += """{"bufferView":${view(count * 16, start, 34962)},"componentType":5126,""" +
                """"count":$count,"type":"VEC4"}"""
            val color = accessors.size - 1
            start = binary.position()
            repeat(count) { binary.putInt(it) }
            accessors += """{"bufferView":${view(count * 4, start, 34963)},"componentType":5125,""" +
                """"count":$count,"type":"SCALAR"}"""
            val indices = accessors.size - 1
            val mode = if (buffers.group == Group.EDGES) 1 else 4
            primitives += """{"attributes":{"POSITION":$position,"COLOR_0":$color},"indices":$indices,""" +
                """"mode":$mode,"material":${materials.size}}"""
            val blend = if (buffers.group == Group.WINDOW) ""","alphaMode":"BLEND"""" else ""
            materials += """{"pbrMetallicRoughness":{"baseColorFactor":[1,1,1,1]},"doubleSided":true$blend,""" +
                """"extensions":{"KHR_materials_unlit":{}}}"""
        }

        // Las aristas van en su propio nodo para poder adelantarlas hacia la cámara.
        val lines = groups.indexOfFirst { it.group == Group.EDGES }
        val faces = primitives.filterIndexed { i, _ -> i != lines }
        val meshes = ArrayList<String>()
        val nodes = ArrayList<String>()
        if (faces.isNotEmpty()) {
            nodes += """{"mesh":${meshes.size}}"""
            meshes += """{"primitives":[${faces.joinToString(",")}]}"""
        }
        if (lines >= 0) {
            nodes += """{"mesh":${meshes.size},"name":"$EDGES_NODE"}"""
            meshes += """{"primitives":[${primitives[lines]}]}"""
        }

        val json = """{"asset":{"version":"2.0"},"extensionsUsed":["KHR_materials_unlit"],"scene":0,""" +
            """"scenes":[{"nodes":[${nodes.indices.joinToString(",")}]}],"nodes":[${nodes.joinToString(",")}],""" +
            """"meshes":[${meshes.joinToString(",")}],""" +
            """"materials":[${materials.joinToString(",")}],""" +
            """"accessors":[${accessors.joinToString(",")}],""" +
            """"bufferViews":[${views.joinToString(",")}],""" +
            """"buffers":[{"byteLength":$size}]}"""
        // Cada bloque del formato se alinea a cuatro bytes.
        var text = json.toByteArray(Charsets.UTF_8)
        if (text.size % 4 != 0) text += ByteArray(4 - text.size % 4) { ' '.code.toByte() }
        val total = 12 + 8 + text.size + 8 + size
        val result = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN)
        result.putInt(0x46546C67).putInt(2).putInt(total)
        result.putInt(text.size).putInt(0x4E4F534A).put(text)
        result.putInt(size).putInt(0x004E4942).put(binary.array())
        return result.array()
    }
}
