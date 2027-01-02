package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimSectionGeometry
import java.util.concurrent.atomic.AtomicLong
import java.util.stream.Collectors
import kotlin.math.sqrt

/** Pieza de la planta; [rings] es un contorno y sus huecos. [id] es nulo si reúne varios muros. */
data class BimPlanPiece(
    val id: String?,
    val kind: BimMeshKind,
    val rings: List<List<BimPoint2>>,
    val heightMm: Double = 0.0,
    val materialId: BimMaterialId? = null,
    /** Luz sobre una cara vista desde arriba: 1 en horizontal, menos según hacia dónde caiga. */
    val tone: Float = 1f
)

/** Planta derivada del volumen 3D: no se guarda. */
class BimPlanView(
    /** Lo que se ve bajo el plano de corte, de más bajo a más alto: se pinta en ese orden. */
    val below: List<BimPlanPiece>,
    /** Sección de cada elemento atravesado por el plano; los muros por capas llevan su material. */
    val cut: List<BimPlanPiece>,
    /** Lo que queda entero por encima y se indica a rayas. */
    val above: List<BimPlanPiece>,
    /** Zapatas y riostras bajo esta planta. */
    val foundation: List<BimPlanPiece> = emptyList(),
    /** Huecos de forjado: los mismos contornos con los que se perfora en 3D. */
    val voids: List<BimPlanPiece> = emptyList(),
    /** Solo para señalar lo elegido: muros que no llegan al corte y volúmenes de los huecos de muro. */
    val marks: List<BimPlanPiece> = emptyList(),
    /** Milisegundos de cada fase al montar esta planta, para saber dónde se va el tiempo. */
    val millis: List<Pair<String, Long>> = emptyList(),
    /** Contornos de las capas de cada muro, con la junta escalonada de las esquinas. */
    val wallShapes: Map<String, List<List<List<BimPoint2>>>> = emptyMap(),
    /** Las capas no se han podido repartir: la vista debe avisarlo. */
    val layersFailed: Boolean = false,
    joinedWalls: () -> List<BimPlanPiece> = { emptyList() },
    joinedLayers: () -> List<BimPlanPiece> = { emptyList() }
) {
    /**
     * Sección conjunta de los muros, sin rayas en los encuentros. La pantalla no la usa porque
     * pinta [cut]; solo se funde si alguien la pide.
     */
    val walls: List<BimPlanPiece> by lazy(joinedWalls)

    /** Sección conjunta de las capas de los muros, por material; también bajo demanda. */
    val layers: List<BimPlanPiece> by lazy(joinedLayers)
}

/** Corta y proyecta la escena 3D de una planta. */
object BimPlanViewBuilder {
    private val MASONRY = setOf(BimMeshKind.WALL, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL)
    private val DASHED_ABOVE = setOf(BimMeshKind.BEAM, BimMeshKind.STAIR, BimMeshKind.WINDOW, BimMeshKind.WALL, BimMeshKind.OBJECT)

    fun of(
        document: BimDocument, levelId: BimLevelId, cutHeightMm: Double,
        scene: BimScene? = null,
        /** Elementos que no se muestran; ver [BimVisibility]. */
        hidden: Set<String> = emptySet()
    ): BimPlanView {
        var mark = System.nanoTime()
        val millis = ArrayList<Pair<String, Long>>()
        fun lap(phase: String) {
            val now = System.nanoTime()
            millis += phase to (now - mark) / 1_000_000L
            mark = now
        }
        val built = scene ?: BimSceneBuilder.build(document)
        lap("modelo")
        val level = document.level(levelId) ?: return BimPlanView(emptyList(), emptyList(), emptyList())
        val foundation = ArrayList<BimPlanPiece>()
        val marks = ArrayList<BimPlanPiece>()
        val layerSegments = LinkedHashMap<BimMaterialId, MutableList<Pair<BimPoint2, BimPoint2>>>()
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

        val jobs = ArrayList<Job>()
        for (mesh in built.meshes) {
            if (mesh.triangles.isEmpty() || mesh.elementId in hidden) continue
            val founded = BimFoundationIds.parse(mesh.elementId)
            if (founded != null) {
                // La solera queda bajo el suelo; zapatas y riostras se ven a rayas.
                if (founded.first == levelId && mesh.kind == BimMeshKind.FOOTING) {
                    jobs += Job(mesh, floor, plane, own = true, founded = true)
                }
                continue
            }
            jobs += Job(mesh, floor, plane, owners[mesh.elementId] == levelId, founded = false)
        }
        // Cada pieza es independiente: se reparten entre los núcleos y se recogen en orden.
        sectionNanos.set(0)
        belowNanos.set(0)
        val parts = jobs.parallelStream().map(::cached).collect(Collectors.toList())
        lap("corte")
        // Reparto de «corte», sumando lo que trabaja cada núcleo: puede superar al total.
        millis += "cortar (suma)" to sectionNanos.get() / 1_000_000
        millis += "ver debajo (suma)" to belowNanos.get() / 1_000_000

        val below = ArrayList<BimPlanPiece>()
        val cut = ArrayList<BimPlanPiece>()
        val above = ArrayList<BimPlanPiece>()
        val masonrySegments = ArrayList<Pair<BimPoint2, BimPoint2>>()
        val lowWalls = HashMap<Long, MutableList<List<BimPoint2>>>()
        jobs.indices.forEach { index ->
            val part = parts[index]
            val mesh = jobs[index].mesh
            if (jobs[index].founded) foundation += part.below else below += part.below
            cut += part.cut
            above += part.above
            marks += part.marks
            if (mesh.kind in MASONRY) masonrySegments += part.segments
            mesh.materialId?.let { layerSegments.getOrPut(it) { ArrayList() } += part.segments }
            part.lowWalls.forEach { (key, rings) -> lowWalls.getOrPut(key) { ArrayList() } += rings }
        }
        lowWalls.forEach { (key, rings) ->
            BimSectionGeometry.union(rings).forEach {
                below += BimPlanPiece(null, BimMeshKind.WALL, it, key.toDouble())
            }
        }
        lap("muros bajos")
        built.openingVolumes.filter { owners[it.elementId] == levelId && it.elementId !in hidden }.forEach { volume ->
            BimSectionGeometry.union(volume.triangles.chunked(3).map { t -> counter(t.map(::flat)) }).forEach {
                marks += BimPlanPiece(volume.elementId, volume.kind, it)
            }
        }
        val voids = document.elements().filterIsInstance<BimSlabHole>().filter { it.levelId == levelId && it.id.value !in hidden }.map {
            BimPlanPiece(it.id.value, BimMeshKind.SLAB, listOf(BimBuildingGeometry.footprint(it)))
        }
        lap("huecos")
        // Ya calculadas para la escena: aquí solo se reutilizan.
        val geometry = BimLevelGeometry.of(document, levelId)
        val wallShapes = geometry.layers.groupBy({ it.wallId.value }) { listOf(it.outerRing) + it.holes }
        return BimPlanView(
            below.sortedBy { it.heightMm }, cut, above, foundation, voids, marks, millis, wallShapes, geometry.layersFailed,
            joinedWalls = {
                section(masonrySegments).map { BimPlanPiece(null, BimMeshKind.WALL, it, plane) }
            },
            joinedLayers = {
                layerSegments.flatMap { (material, segments) ->
                    section(segments).map { BimPlanPiece(null, BimMeshKind.WALL, it, plane, material) }
                }
            }
        )
    }

    /** Una pieza de la escena vista desde una planta; si no cambia, su resultado se reutiliza. */
    private data class Job(
        val mesh: BimMesh, val floor: Double, val plane: Double, val own: Boolean, val founded: Boolean
    )

    private class Part(
        val below: List<BimPlanPiece> = emptyList(),
        val cut: List<BimPlanPiece> = emptyList(),
        val above: List<BimPlanPiece> = emptyList(),
        val marks: List<BimPlanPiece> = emptyList(),
        /** Aristas del corte, para la sección conjunta de muros y capas. */
        val segments: List<Pair<BimPoint2, BimPoint2>> = emptyList(),
        /** Caras superiores de muros bajo el corte, por cota. */
        val lowWalls: Map<Long, List<List<BimPoint2>>> = emptyMap()
    )

    private const val CACHED_PARTS = 3_000

    /** Tiempo de todos los núcleos en cortar y en mirar hacia abajo, para medir. */
    private val sectionNanos = AtomicLong()
    private val belowNanos = AtomicLong()

    private val partsCache = object : LinkedHashMap<Job, Part>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Job, Part>?) = size > CACHED_PARTS
    }

    private fun cached(job: Job): Part {
        synchronized(partsCache) { partsCache[job] }?.let { return it }
        val part = partOf(job)
        synchronized(partsCache) { partsCache[job] = part }
        return part
    }

    private fun partOf(job: Job): Part {
        val (mesh, floor, cutPlane, own, founded) = job
        val triangles = mesh.triangles.chunked(3)
        if (founded) {
            return Part(below = BimSectionGeometry.union(triangles.map { t -> counter(t.map(::flat)) }).map {
                BimPlanPiece(mesh.elementId, mesh.kind, it)
            })
        }
        val bottom = mesh.triangles.minOf { it.zMm }
        val top = mesh.triangles.maxOf { it.zMm }
        if (!own && top < floor - 1.0) return Part()
        // Los muebles no se cortan: se ven enteros desde arriba si arrancan bajo el corte.
        val plane = if (mesh.kind == BimMeshKind.OBJECT && bottom < cutPlane) maxOf(cutPlane, top + 1.0)
        else cutPlane

        val below = ArrayList<BimPlanPiece>()
        val cut = ArrayList<BimPlanPiece>()
        val above = ArrayList<BimPlanPiece>()
        val marks = ArrayList<BimPlanPiece>()
        var segments = emptyList<Pair<BimPoint2, BimPoint2>>()
        val lowWalls = HashMap<Long, MutableList<List<BimPoint2>>>()
        val cutStart = System.nanoTime()
        if (bottom < plane && top > plane) {
            segments = triangles.mapNotNull { slice(it, plane) }
            BimSectionGeometry.section(segments).forEach {
                cut += BimPlanPiece(mesh.elementId, mesh.kind, it, plane, mesh.materialId)
            }
        } else if (own && mesh.kind == BimMeshKind.WALL) {
            BimSectionGeometry.union(triangles.map { t -> counter(t.map(::flat)) }).forEach {
                marks += BimPlanPiece(mesh.elementId, mesh.kind, it)
            }
        }

        val belowStart = System.nanoTime()
        sectionNanos.addAndGet(belowStart - cutStart)

        // Caras que miran arriba: horizontales por cota, inclinadas juntas.
        val faces = HashMap<Long, MutableList<List<BimPoint2>>>()
        val heights = HashMap<Long, Double>()
        val tones = HashMap<Long, Float>()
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
                    if (!flat) {
                        // Con la luz fija, cada caída sale con un tono distinto, también la de una azotea.
                        val across = sqrt(nx * nx + ny * ny)
                        if (across > 0.0) tones[key] = (0.92 + 0.08 * (nx * 0.8 + ny * 0.6) / across).toFloat()
                    }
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
                below += BimPlanPiece(mesh.elementId, mesh.kind, it, heights.getValue(key), tone = tones[key] ?: 1f)
            }
        }
        if (own && bottom >= plane && mesh.kind in DASHED_ABOVE) {
            hidden += triangles.map { t -> t.map { BimPoint2(it.xMm, it.yMm) } }
        }
        BimSectionGeometry.union(hidden.map(::counter)).forEach {
            above += BimPlanPiece(mesh.elementId, mesh.kind, it, top)
        }
        belowNanos.addAndGet(System.nanoTime() - belowStart)
        return Part(below, cut, above, marks, segments, lowWalls)
    }

    /** Últimas secciones conjuntas: si los muros no cambian, no se vuelven a unir. */
    private val sections =
        object : LinkedHashMap<List<Pair<BimPoint2, BimPoint2>>, List<List<List<BimPoint2>>>>(16, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<List<Pair<BimPoint2, BimPoint2>>, List<List<List<BimPoint2>>>>?
            ) = size > 24
        }

    private fun section(segments: List<Pair<BimPoint2, BimPoint2>>): List<List<List<BimPoint2>>> {
        synchronized(sections) { sections[segments] }?.let { return it }
        val result = BimSectionGeometry.section(segments)
        synchronized(sections) { sections[segments] = result }
        return result
    }

    private fun flat(point: BimPoint3) = BimPoint2(point.xMm, point.yMm)

    private fun counter(ring: List<BimPoint2>): List<BimPoint2> {
        val (a, b, c) = ring
        val area = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
        return if (area >= 0.0) ring else ring.reversed()
    }

    /** Arista del corte de un triángulo, con el macizo a su izquierda. */
    internal fun slice(triangle: List<BimPoint3>, z: Double): Pair<BimPoint2, BimPoint2>? {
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
