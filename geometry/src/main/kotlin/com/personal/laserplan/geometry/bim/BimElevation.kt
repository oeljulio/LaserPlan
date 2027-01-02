package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimDepthOrder
import com.personal.laserplan.geometry.jts.BimSectionGeometry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Línea de una sección dibujada en planta. Mira a la izquierda del recorrido de [from] a
 * [to], o a la derecha si [flipped], hasta [depthMm] de distancia.
 */
data class BimSectionLine(
    val from: BimPoint2,
    val to: BimPoint2,
    val depthMm: Double = 8000.0,
    val flipped: Boolean = false
) {
    val lengthMm: Double get() = from.distanceTo(to)

    init {
        require(lengthMm >= 1.0) { "La línea de sección es demasiado corta." }
        require(depthMm >= 1.0 && depthMm.isFinite()) { "La profundidad debe ser positiva." }
    }

    /** Hacia dónde se mira, unitario. */
    fun look(): BimPoint2 {
        val x = (to.xMm - from.xMm) / lengthMm
        val y = (to.yMm - from.yMm) / lengthMm
        return if (flipped) BimPoint2(y, -x) else BimPoint2(-y, x)
    }
}

/** Pieza de un alzado: [rings] en mm de dibujo, x hacia la derecha e y hacia arriba. */
data class BimElevationPiece(
    val elementId: String,
    val kind: BimMeshKind,
    val materialId: BimMaterialId?,
    val rings: List<List<BimPoint2>>
)

/** Alzado o sección derivados del volumen 3D: no se guardan. */
data class BimElevationDrawing(
    /** Caras vistas, en orden de pintado: lo posterior tapa a lo anterior. */
    val seen: List<BimElevationPiece>,
    /** Lo atravesado por el plano de corte. */
    val cut: List<BimElevationPiece>,
    /** Perfil del terreno, tramos en mm de dibujo; vacío sin terreno. */
    val ground: List<Pair<BimPoint2, BimPoint2>> = emptyList(),
    /** En un alzado, lo que queda bajo la cota 0,00; se dibuja en discontinua. */
    val buried: List<BimElevationPiece> = emptyList()
)

/** Corta y proyecta la escena 3D sobre un plano vertical. */
object BimElevationBuilder {
    /** Lados desde los que se mira el edificio: giro de la mirada, 0 es hacia arriba de la planta. */
    val SIDES: List<Pair<String, Double>> =
        listOf("frontal" to 0.0, "derecho" to 90.0, "posterior" to 180.0, "izquierdo" to 270.0)

    private val MASONRY = setOf(BimMeshKind.WALL, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL)

    /** Un pelo más allá, para no cortar justo por una cara. */
    private const val NUDGE_MM = 0.013
    private const val GROUND_REACH_MM = 2000.0
    private const val STEP_MM = 10.0
    /** Por debajo, el muro se ve casi de canto y no se puede situar nada en él. */
    private const val MIN_FACING = 0.3

    /** Sistema del dibujo: origen en planta y dirección de la mirada. */
    private class Frame(val origin: BimPoint2, val look: BimPoint2) {
        fun to(p: BimPoint3): BimPoint3 {
            val x = p.xMm - origin.xMm
            val y = p.yMm - origin.yMm
            return BimPoint3(x * look.yMm - y * look.xMm, p.zMm, -(x * look.xMm + y * look.yMm) - NUDGE_MM)
        }
    }

    fun section(scene: BimScene, line: BimSectionLine, hidden: Set<String> = emptySet()): BimElevationDrawing {
        val drawing = draw(
            scene.meshes.filter { it.elementId !in hidden },
            // El origen es el extremo que queda a la izquierda de quien mira.
            Frame(if (line.flipped) line.to else line.from, line.look()),
            listOf(
                { p: BimPoint3 -> p.xMm }, { p: BimPoint3 -> line.lengthMm - p.xMm },
                { p: BimPoint3 -> -p.zMm }, { p: BimPoint3 -> p.zMm + line.depthMm }
            ),
            line.lengthMm
        )
        // El origen del dibujo es el extremo que queda a la izquierda de quien mira.
        val (from, to) = if (line.flipped) line.to to line.from else line.from to line.to
        return drawing.copy(ground = ground(scene, hidden, from, to))
    }

    private fun ground(
        scene: BimScene, hidden: Set<String>, from: BimPoint2, to: BimPoint2
    ): List<Pair<BimPoint2, BimPoint2>> =
        if (scene.terrain.isEmpty() || BimVisibility.TERRAIN_ID in hidden) emptyList()
        else BimTerrainSurface.profile(scene.terrain, from, to)

    /**
     * Alzado desde fuera, mirando según [facingDegrees]. Lo que queda bajo la cota 0,00,
     * cimentación incluida, va aparte en [BimElevationDrawing.buried].
     */
    fun elevation(scene: BimScene, facingDegrees: Double, hidden: Set<String> = emptySet()): BimElevationDrawing {
        val shown = scene.meshes.filter { it.elementId !in hidden }
        // El encuadre lo da el edificio; la cimentación sola, si no hay otra cosa.
        val building = shown.filter { BimFoundationIds.parse(it.elementId) == null }
        val meshes = if (building.all { it.triangles.isEmpty() }) shown else building
        if (meshes.all { it.triangles.isEmpty() }) return BimElevationDrawing(emptyList(), emptyList())
        val frame = facing(meshes, facingDegrees)
        val origin = frame.origin
        val look = frame.look
        val points = meshes.flatMap { it.triangles }
        val left = points.minOf { it.xMm * look.yMm - it.yMm * look.xMm }
        val drawing = draw(meshes, Frame(origin, look), listOf({ p: BimPoint3 -> p.yMm }), null)
        val buried = draw(shown, Frame(origin, look), listOf({ p: BimPoint3 -> -p.yMm }), null).seen
        // Perfil a lo largo de la fachada más cercana, un poco más allá de sus extremos.
        val width = points.maxOf { it.xMm * look.yMm - it.yMm * look.xMm } - left
        fun along(s: Double) = BimPoint2(origin.xMm + look.yMm * s, origin.yMm - look.xMm * s)
        val profile = ground(scene, hidden, along(-GROUND_REACH_MM), along(width + GROUND_REACH_MM))
        return drawing.copy(buried = buried, ground = profile.map { (a, b) ->
            BimPoint2(a.xMm - GROUND_REACH_MM, a.yMm) to BimPoint2(b.xMm - GROUND_REACH_MM, b.yMm)
        })
    }

    /** Sistema de un alzado: el origen queda delante del edificio y en su borde izquierdo. */
    private fun facing(meshes: List<BimMesh>, facingDegrees: Double): Frame {
        val a = Math.toRadians(facingDegrees)
        val look = BimPoint2(-sin(a), cos(a))
        val points = meshes.flatMap { it.triangles }
        val front = points.minOf { it.xMm * look.xMm + it.yMm * look.yMm } - 1.0
        val left = points.minOf { it.xMm * look.yMm - it.yMm * look.xMm }
        return Frame(BimPoint2(look.xMm * front + look.yMm * left, look.yMm * front - look.xMm * left), look)
    }

    /** Lo que ve una vista vertical: su sistema y lo que alcanza. */
    private class Sight(val frame: Frame, val lengthMm: Double?, val depthMm: Double?) {
        fun reaches(s: Double) = lengthMm == null || s in 0.0..lengthMm
        fun within(depth: Double) = depthMm == null || (depth <= 0.0 && depth >= -depthMm)
    }

    private fun sight(scene: BimScene, view: BimDrawingView, hidden: Set<String>): Sight? {
        val line = view.section
        if (view.kind == BimViewKind.SECTION && line != null) {
            return Sight(Frame(if (line.flipped) line.to else line.from, line.look()), line.lengthMm, line.depthMm)
        }
        val shown = scene.meshes.filter { it.elementId !in hidden }
        val building = shown.filter { BimFoundationIds.parse(it.elementId) == null }
        val meshes = if (building.all { it.triangles.isEmpty() }) shown else building
        if (meshes.all { it.triangles.isEmpty() }) return null
        return Sight(facing(meshes, view.rotationDegrees), null, null)
    }

    /**
     * Elemento que se ve en el punto del dibujo ([s] en horizontal, [z] en altura), o nulo.
     * Manda lo cortado; después, lo más cercano a quien mira. Dentro de un hueco, el hueco.
     */
    fun pick(scene: BimScene, view: BimDrawingView, s: Double, z: Double, hidden: Set<String> = emptySet()): String? {
        val sight = sight(scene, view, hidden) ?: return null
        if (!sight.reaches(s)) return null
        val at = BimPoint2(s, z)
        val meshes = (scene.meshes + scene.openingVolumes).filter { it.elementId !in hidden }
        if (sight.lengthMm != null) {
            meshes.forEach { mesh ->
                val segments = mesh.triangles.chunked(3).mapNotNull {
                    BimPlanViewBuilder.slice(it.map(sight.frame::to), 0.0)
                }
                if (segments.isEmpty()) return@forEach
                val inside = BimSectionGeometry.section(segments).any { rings ->
                    contains(rings.first(), at) && rings.drop(1).none { contains(it, at) }
                }
                if (inside) return mesh.elementId
            }
        }
        var best: String? = null
        var nearest = -Double.MAX_VALUE
        meshes.forEach { mesh ->
            mesh.triangles.chunked(3).forEach triangle@{ source ->
                val (a, b, c) = source.map(sight.frame::to)
                val area = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                // Solo las caras que miran hacia quien observa.
                if (area <= 1.0) return@triangle
                val u = ((s - a.xMm) * (c.yMm - a.yMm) - (z - a.yMm) * (c.xMm - a.xMm)) / area
                val v = ((b.xMm - a.xMm) * (z - a.yMm) - (b.yMm - a.yMm) * (s - a.xMm)) / area
                if (u < 0.0 || v < 0.0 || u + v > 1.0) return@triangle
                val depth = a.zMm + u * (b.zMm - a.zMm) + v * (c.zMm - a.zMm)
                if (depth > nearest && sight.within(depth)) {
                    nearest = depth
                    best = mesh.elementId
                }
            }
        }
        return best
    }

    /** Silueta de [ids] en el dibujo, para señalar lo elegido aunque algo lo tape. */
    fun outline(
        scene: BimScene, view: BimDrawingView, ids: Set<String>, hidden: Set<String> = emptySet()
    ): List<List<BimPoint2>> {
        if (ids.isEmpty()) return emptyList()
        val sight = sight(scene, view, hidden) ?: return emptyList()
        val faces = (scene.meshes + scene.openingVolumes).filter { it.elementId in ids }.flatMap { mesh ->
            mesh.triangles.chunked(3).mapNotNull { source ->
                val triangle = source.map(sight.frame::to)
                val flat = triangle.map { BimPoint2(it.xMm, it.yMm) }
                val (a, b, c) = flat
                val area = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                flat.takeIf { area > 1.0 }
            }
        }
        return BimSectionGeometry.union(faces).flatten()
    }

    /** Posición horizontal en el dibujo del punto de planta [at]; nulo si la vista no dibuja nada. */
    fun station(scene: BimScene, view: BimDrawingView, at: BimPoint2, hidden: Set<String> = emptySet()): Double? =
        sight(scene, view, hidden)?.frame?.to(BimPoint3(at.xMm, at.yMm, 0.0))?.xMm

    /** Punto del eje del muro [wallId] que se ve en [s]; nulo si el muro se mira de canto. */
    fun onWall(
        document: BimDocument, scene: BimScene, view: BimDrawingView, wallId: BimWallId, s: Double,
        hidden: Set<String> = emptySet()
    ): BimPoint2? {
        val (from, to) = axis(document, wallId) ?: return null
        val start = station(scene, view, from, hidden) ?: return null
        val end = station(scene, view, to, hidden) ?: return null
        val length = from.distanceTo(to)
        if (length <= 0.0 || abs(end - start) < length * MIN_FACING) return null
        val t = (s - start) / (end - start)
        return BimPoint2(from.xMm + (to.xMm - from.xMm) * t, from.yMm + (to.yMm - from.yMm) * t)
    }

    /**
     * El hueco [openingId] arrastrado [ds] en horizontal y [dz] en altura sobre el dibujo, en
     * pasos de [STEP_MM]. Solo las ventanas cambian de alféizar (D4). No comprueba si cabe.
     */
    fun dragged(
        document: BimDocument, scene: BimScene, view: BimDrawingView, openingId: BimOpeningId,
        ds: Double, dz: Double, hidden: Set<String> = emptySet()
    ): BimOpening? {
        val opening = document.openings().firstOrNull { it.id == openingId } ?: return null
        val (from, to) = axis(document, opening.hostWallId) ?: return null
        val start = station(scene, view, from, hidden) ?: return null
        val end = station(scene, view, to, hidden) ?: return null
        val facing = (end - start) / from.distanceTo(to)
        fun stepped(value: Double) = Math.round(value / STEP_MM) * STEP_MM
        val along = if (abs(facing) < MIN_FACING) 0.0 else stepped(ds / facing)
        val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm
        val raise = if (opening.type == BimOpeningType.WINDOW && sill != null) {
            maxOf(stepped(dz), -sill)
        } else 0.0
        return opening.copy(
            offsetFromStartMm = opening.offsetFromStartMm + along,
            sillHeightMm = if (raise != 0.0) BimSillHeight.Defined(sill!! + raise) else opening.sillHeightMm
        )
    }

    private fun axis(document: BimDocument, wallId: BimWallId): Pair<BimPoint2, BimPoint2>? {
        val wall = document.wall(wallId) ?: return null
        val from = document.node(wall.startNodeId)?.position ?: return null
        val to = document.node(wall.endNodeId)?.position ?: return null
        return from to to
    }

    private fun contains(ring: List<BimPoint2>, p: BimPoint2): Boolean {
        var inside = false
        ring.indices.forEach {
            val a = ring[it]
            val b = ring[(it + 1) % ring.size]
            if ((a.yMm > p.yMm) != (b.yMm > p.yMm) &&
                p.xMm < a.xMm + (p.yMm - a.yMm) / (b.yMm - a.yMm) * (b.xMm - a.xMm)
            ) inside = !inside
        }
        return inside
    }

    private class Face(
        val elementId: String, val kind: BimMeshKind, val materialId: BimMaterialId?,
        val nx: Double, val ny: Double, val nz: Double, val offset: Double
    ) {
        val rings = ArrayList<List<BimPoint2>>()
    }

    private fun draw(
        meshes: List<BimMesh>, frame: Frame, limits: List<(BimPoint3) -> Double>, cutLengthMm: Double?
    ): BimElevationDrawing {
        val faces = LinkedHashMap<List<Any?>, Face>()
        val cut = ArrayList<BimElevationPiece>()
        meshes.forEach { mesh ->
            val segments = ArrayList<Pair<BimPoint2, BimPoint2>>()
            mesh.triangles.chunked(3).forEach triangle@{ source ->
                val triangle = source.map(frame::to)
                if (cutLengthMm != null) BimPlanViewBuilder.slice(triangle, 0.0)?.let { segments += it }
                val (a, b, c) = triangle
                val nx = (b.yMm - a.yMm) * (c.zMm - a.zMm) - (b.zMm - a.zMm) * (c.yMm - a.yMm)
                val ny = (b.zMm - a.zMm) * (c.xMm - a.xMm) - (b.xMm - a.xMm) * (c.zMm - a.zMm)
                val nz = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                val length = sqrt(nx * nx + ny * ny + nz * nz)
                if (length <= 0.0 || nz / length < 0.001) return@triangle
                var shown = triangle
                limits.forEach { shown = clip(shown, it) }
                val flat = shown.map { BimPoint2(it.xMm, it.yMm) }
                if (flat.size < 3 || area(flat) < 0.5) return@triangle
                val ux = nx / length
                val uy = ny / length
                val uz = nz / length
                val offset = ux * a.xMm + uy * a.yMm + uz * a.zMm
                // Los muros de un mismo plano se funden, para no rayar sus encuentros.
                val owner = if (mesh.kind in MASONRY) null else mesh.elementId
                val key = listOf(
                    owner, if (owner == null) BimMeshKind.WALL else mesh.kind,
                    Math.round(ux * 1000), Math.round(uy * 1000), Math.round(uz * 1000), Math.round(offset)
                )
                faces.getOrPut(key) {
                    Face(mesh.elementId, mesh.kind, if (owner == null) null else mesh.materialId, ux, uy, uz, offset)
                }.rings += flat
            }
            if (cutLengthMm != null && segments.isNotEmpty()) {
                BimSectionGeometry.section(segments).forEach { rings ->
                    val inside = rings.map { ring -> clipFlat(clipFlat(ring) { it.xMm }) { cutLengthMm - it.xMm } }
                    if (inside.first().size >= 3 && area(inside.first()) >= 0.5) {
                        cut += BimElevationPiece(
                            mesh.elementId, mesh.kind, mesh.materialId,
                            inside.filter { it.size >= 3 }
                        )
                    }
                }
            }
        }
        val pieces = ArrayList<BimElevationPiece>()
        val depths = ArrayList<BimDepthOrder.Face>()
        faces.values.forEach { face ->
            BimSectionGeometry.union(face.rings).forEach { rings ->
                pieces += BimElevationPiece(face.elementId, face.kind, face.materialId, rings)
                depths += BimDepthOrder.Face(rings) { p ->
                    (face.offset - face.nx * p.xMm - face.ny * p.yMm) / face.nz
                }
            }
        }
        return BimElevationDrawing(BimDepthOrder.backToFront(depths).map { pieces[it] }, cut)
    }

    private fun area(ring: List<BimPoint2>): Double = abs(
        ring.indices.sumOf {
            val a = ring[it]
            val b = ring[(it + 1) % ring.size]
            a.xMm * b.yMm - b.xMm * a.yMm
        }
    ) / 2.0

    /** Parte del polígono donde [inside] no es negativo. */
    private fun clip(polygon: List<BimPoint3>, inside: (BimPoint3) -> Double): List<BimPoint3> {
        val result = ArrayList<BimPoint3>()
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            val da = inside(a)
            val db = inside(b)
            if (da >= 0.0) result += a
            if ((da >= 0.0) != (db >= 0.0)) {
                val t = da / (da - db)
                result += BimPoint3(
                    a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t, a.zMm + (b.zMm - a.zMm) * t
                )
            }
        }
        return result
    }

    private fun clipFlat(ring: List<BimPoint2>, inside: (BimPoint2) -> Double): List<BimPoint2> =
        clip(ring.map { BimPoint3(it.xMm, it.yMm, 0.0) }) { inside(BimPoint2(it.xMm, it.yMm)) }
            .map { BimPoint2(it.xMm, it.yMm) }
}
