package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimLayerBand
import com.personal.laserplan.geometry.jts.BimLayerGeometry
import com.personal.laserplan.geometry.jts.BimPlanUnion
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import java.util.stream.Collectors
import kotlin.math.abs

/** Punto del espacio en milímetros: x e y son la planta, z la altura. */
data class BimPoint3(val xMm: Double, val yMm: Double, val zMm: Double)

/** Qué representa una malla. */
enum class BimMeshKind { WALL, DOOR, WINDOW, PASSAGE, SLAB, COLUMN, ROOF, STAIR, RING_BEAM, LINTEL, PARAPET, FOOTING, UPSTAND, RAILING, BEAM, DRAINAGE, SHUTTER, CEILING, TILING, OBJECT }

/**
 * Malla de un muro, o de la hoja o el vidrio de un hueco. [triangles] va de tres
 * en tres, en sentido antihorario visto desde fuera.
 */
data class BimMesh(
    val elementId: String,
    val kind: BimMeshKind,
    val triangles: List<BimPoint3>,
    /** Material de la capa; nulo si la pieza no se reparte en capas. */
    val materialId: BimMaterialId? = null,
    /** Cara por la que la caja de recorte ha cortado la pieza. */
    val cut: Boolean = false,
    /** Acabado de la pieza de un objeto. */
    val finish: BimPartFinish? = null
)

/** Escena 3D derivada del modelo: no se guarda. [edges] va de dos en dos. */
data class BimScene(
    val meshes: List<BimMesh>,
    val edges: List<BimPoint3>,
    val minimum: BimPoint3,
    val maximum: BimPoint3,
    /**
     * Volumen completo de cada hueco. No se dibuja (salvo un paso seleccionado):
     * sirve para que tocar dentro del hueco lo elija.
     */
    val openingVolumes: List<BimMesh> = emptyList(),
    /**
     * Superficie del terreno, triángulos de tres en tres. Va aparte de [meshes]: no se
     * corta en planta, no se selecciona y no cuenta para encuadrar el edificio.
     */
    val terrain: List<BimPoint3> = emptyList(),
    /** Superficie de la parcela sobre el terreno. */
    val parcel: List<BimPoint3> = emptyList(),
    /** Contorno de la parcela y curvas de nivel, como cintas. */
    val siteLines: List<BimPoint3> = emptyList()
) {
    val isEmpty: Boolean get() = meshes.isEmpty()
}

/**
 * Convierte muros y huecos en volúmenes. Usa los mismos contornos recortados
 * que la planta, así que las uniones coinciden. Las puertas y ventanas se
 * representan como un panel liso, sin marco.
 */
object BimSceneBuilder {
    const val DOOR_PANEL_MM = 40.0
    const val GLASS_MM = 24.0
    const val LINTEL_MM = 200.0
    const val LINTEL_BEARING_MM = 200.0
    const val PARAPET_THICKNESS_MM = 150.0

    /** Hueco medido sobre el eje y en altura absoluta. */
    private data class Hole(val from: Double, val to: Double, val bottom: Double, val top: Double)

    /** Volumen que un pilar cede al cerramiento que pasa sobre él. */
    private data class Band(val footprint: List<BimPoint2>, val base: Double, val top: Double)

    /** Cara inferior, en cota absoluta, de una escalera o de una viga sobre su planta [ring]. */
    private class Soffit(val stair: BimBuildingId, val ring: List<BimPoint2>, val height: (BimPoint2) -> Double)

    /** Aristas que dibujó cada elemento y bandas de muros, para poder ocultar sin recalcular. */
    private class EdgeOwners {
        val ranges = ArrayList<Pair<String, IntRange>>()
        /** Aristas del conjunto de muros: no son de uno solo y se rehacen al ocultar alguno. */
        val outlines = ArrayList<IntRange>()
        val bands = ArrayList<Pair<Pair<Double, Double>, List<BimPlanRegion>>>()
        /** Juntas entre un muro y su recrecido: no son aristas del edificio. */
        val seams = ArrayList<Seam>()
        /** Piezas que se hormigonan juntas y las aristas de su conjunto. */
        val cast = ArrayList<Cast>()
        var castEdges = IntRange.EMPTY

        fun take(owner: String, edges: List<BimPoint3>, from: Int) {
            if (edges.size > from) ranges += owner to (from until edges.size)
        }
    }

    /** Escena calculada; las variantes con elementos ocultos se derivan de ella, no se recalculan. */
    private class Built(val document: BimDocument, val full: BimScene, private val owners: EdgeOwners) {
        private var lastHidden: Set<String> = emptySet()
        var shown: BimScene = full
            private set

        @Synchronized
        fun without(hidden: Set<String>): BimScene {
            if (hidden.isEmpty()) return full
            if (hidden != lastHidden) {
                shown = filtered(document, full, owners, hidden)
                lastHidden = hidden
            }
            return shown
        }
    }

    @Volatile private var last: Built? = null
    private var lastMillis = 0L
    private var lastParts: List<Pair<String, Long>> = emptyList()

    /** Reparte el tiempo del cálculo entre las partes del edificio. */
    private class Clock {
        private val nanos = LinkedHashMap<String, Long>()
        private var from = System.nanoTime()

        /** Apunta a [part] lo transcurrido desde la marca anterior. */
        fun mark(part: String) {
            val now = System.nanoTime()
            nanos[part] = (nanos[part] ?: 0L) + now - from
            from = now
        }

        /** Partes de mayor a menor, en milisegundos. */
        fun parts(): List<Pair<String, Long>> =
            nanos.entries.sortedByDescending { it.value }.map { it.key to it.value / 1_000_000 }
    }

    /**
     * Escena del documento. Se conserva la última: cambiar de planta o de altura
     * de corte, abrir la vista 3D u ocultar elementos no la vuelve a calcular.
     */
    @Synchronized
    fun build(document: BimDocument, hidden: Set<String> = emptySet()): BimScene {
        ready(document, hidden)?.let { return it }
        val started = System.nanoTime()
        val clock = Clock()
        val owners = EdgeOwners()
        val built = Built(document, compute(document, owners, clock), owners)
        lastParts = clock.parts()
        lastMillis = (System.nanoTime() - started) / 1_000_000
        last = built
        return built.without(hidden)
    }

    /** La escena ya calculada de [document], sin esperar; nulo si hay que calcularla. */
    fun ready(document: BimDocument, hidden: Set<String> = emptySet()): BimScene? =
        last?.takeIf { it.document === document }?.without(hidden)

    /** Lo que costó calcular [scene]; nulo si ya no es la última calculada. */
    @Synchronized
    fun millisOf(scene: BimScene): Long? = lastMillis.takeIf { isLast(scene) }

    /** Reparto de [millisOf] por partes; vacío si [scene] ya no es la última calculada. */
    @Synchronized
    fun partsOf(scene: BimScene): List<Pair<String, Long>> = if (isLast(scene)) lastParts else emptyList()

    private fun isLast(scene: BimScene) = last?.let { it.full === scene || it.shown === scene } == true

    /** [scene] sin los elementos de [hidden], con su caja ajustada a lo que queda. */
    private fun filtered(document: BimDocument, scene: BimScene, owners: EdgeOwners, hidden: Set<String>): BimScene {
        val meshes = scene.meshes.filter { it.elementId !in hidden }
        val wallHidden = document.walls().any { it.id.value in hidden }
        val skip = BooleanArray(scene.edges.size)
        owners.ranges.forEach { (owner, range) -> if (owner in hidden) range.forEach { skip[it] = true } }
        if (wallHidden) owners.outlines.forEach { range -> range.forEach { skip[it] = true } }
        val castHidden = owners.cast.any { it.id in hidden }
        if (castHidden) owners.castEdges.forEach { skip[it] = true }
        val edges = ArrayList<BimPoint3>(scene.edges.size)
        scene.edges.forEachIndexed { index, point -> if (!skip[index]) edges += point }
        val rebuilt = edges.size
        if (wallHidden) {
            owners.bands.forEach { (band, regions) ->
                wallOutlineEdges(band, regions.filter { region -> region.contributingWallIds.none { it.value in hidden } }, edges)
            }
        }
        owners.seams.hide(edges, rebuilt, null)
        if (castHidden) castOutlines(owners.cast.filter { it.id !in hidden }, edges)
        val (minimum, maximum) = bounds(meshes)
        val volumes = scene.openingVolumes.filter { it.elementId !in hidden }
        return if (BimVisibility.TERRAIN_ID in hidden) BimScene(meshes, edges, minimum, maximum, volumes)
        else BimScene(meshes, edges, minimum, maximum, volumes, scene.terrain, scene.parcel, scene.siteLines)
    }

    /** Pieza de cimentación entre dos cotas que se dibuja fundida con sus vecinas. */
    private class Cast(val id: String, val band: Pair<Double, Double>, val region: BimPlanRegion)

    /** Añade las aristas de [pieces] unidas por cotas y devuelve el tramo que ocupan. */
    private fun castOutlines(pieces: List<Cast>, edges: MutableList<BimPoint3>): IntRange {
        val from = edges.size
        pieces.groupBy { it.band }.forEach { (band, same) -> wallOutlineEdges(band, same.map { it.region }, edges) }
        return from until edges.size
    }

    /** Aristas del conjunto de muros de igual altura, sin líneas en las uniones. */
    private fun wallOutlineEdges(band: Pair<Double, Double>, regions: List<BimPlanRegion>, edges: MutableList<BimPoint3>) {
        for (ring in BimPlanUnion.outlines(regions).flatten()) {
            for (i in ring.indices) {
                val a = ring[i]
                val b = ring[(i + 1) % ring.size]
                listOf(band.first, band.second).forEach { z ->
                    edges += BimPoint3(a.xMm, a.yMm, z)
                    edges += BimPoint3(b.xMm, b.yMm, z)
                }
                val previous = ring[(i + ring.size - 1) % ring.size]
                if (isCorner(previous, a, b)) {
                    edges += BimPoint3(a.xMm, a.yMm, band.first)
                    edges += BimPoint3(a.xMm, a.yMm, band.second)
                }
            }
        }
    }

    /** Lado [a]-[b] de un recrecido, a la cota [z] del remate original del muro. */
    private class Seam(val a: BimPoint2, val b: BimPoint2, val z: Double)

    /** Vértice de un recrecido entre las cotas [low] y [high], con las direcciones de sus dos lados. */
    private class Joint(val at: BimPoint2, val sides: List<BimPoint2>, val low: Double, val high: Double)

    /**
     * Anula las aristas verticales donde un recrecido continúa a otro en línea
     * recta: es la misma cara del muro, no una esquina.
     */
    private fun List<Joint>.hideFlush(edges: MutableList<BimPoint3>) {
        fun dot(a: BimPoint2, b: BimPoint2) = a.xMm * b.xMm + a.yMm * b.yMm
        fun near(a: BimPoint2, x: Double, y: Double) = abs(a.xMm - x) < 1.0 && abs(a.yMm - y) < 1.0
        fun continues(a: Joint, b: Joint) = (0..1).any { i ->
            (0..1).any { j ->
                dot(a.sides[i], b.sides[j]) < -0.999 && dot(a.sides[1 - i], b.sides[1 - j]) > 0.999
            }
        }
        val flush = filterIndexed { i, a ->
            withIndex().any { (j, b) ->
                i != j && near(a.at, b.at.xMm, b.at.yMm) && abs(a.low - b.low) < 0.5 &&
                    abs(a.high - b.high) < 0.5 && continues(a, b)
            }
        }
        if (flush.isEmpty()) return
        for (index in 0 until edges.size - 1 step 2) {
            val p = edges[index]
            val q = edges[index + 1]
            if (abs(p.xMm - q.xMm) > 0.5 || abs(p.yMm - q.yMm) > 0.5) continue
            val joined = flush.any {
                near(it.at, p.xMm, p.yMm) && abs(minOf(p.zMm, q.zMm) - it.low) < 0.5 &&
                    abs(maxOf(p.zMm, q.zMm) - it.high) < 0.5
            }
            // Longitud 0 en su sitio: no se desplazan los índices de [EdgeOwners].
            if (joined) edges[index + 1] = p
        }
    }

    /**
     * Anula desde [from] las aristas horizontales que caen en una junta, dejando
     * los tramos que sobresalen de ella. Una arista anulada queda con longitud 0 en
     * su sitio, así no se desplazan los índices de [EdgeOwners].
     */
    private fun List<Seam>.hide(edges: MutableList<BimPoint3>, from: Int, owners: EdgeOwners?) {
        if (isEmpty()) return
        var index = from
        val end = edges.size
        while (index + 1 < end) {
            val p = edges[index]
            val q = edges[index + 1]
            val dx = q.xMm - p.xMm
            val dy = q.yMm - p.yMm
            val length = kotlin.math.hypot(dx, dy)
            if (length > 1.0 && abs(p.zMm - q.zMm) < 0.5) {
                var left = listOf(0.0 to length)
                for (seam in this) {
                    if (abs(seam.z - p.zMm) > 0.5) continue
                    fun off(s: BimPoint2) = abs((s.xMm - p.xMm) * dy - (s.yMm - p.yMm) * dx) / length
                    if (off(seam.a) > 1.0 || off(seam.b) > 1.0) continue
                    fun along(s: BimPoint2) = ((s.xMm - p.xMm) * dx + (s.yMm - p.yMm) * dy) / length
                    val low = minOf(along(seam.a), along(seam.b)) - 1.0
                    val high = maxOf(along(seam.a), along(seam.b)) + 1.0
                    left = left.flatMap { (a, b) ->
                        listOf(a to minOf(b, low), maxOf(a, high) to b).filter { it.second - it.first > 1.0 }
                    }
                }
                if (left != listOf(0.0 to length)) {
                    fun at(t: Double) = BimPoint3(p.xMm + dx * t / length, p.yMm + dy * t / length, p.zMm)
                    edges[index] = p
                    edges[index + 1] = p
                    // Los restos van al final, con el mismo dueño para poder ocultarlos.
                    val rest = edges.size
                    left.forEach { (a, b) -> edges += at(a); edges += at(b) }
                    if (owners != null && edges.size > rest) {
                        owners.ranges.firstOrNull { index in it.second }
                            ?.let { owners.ranges += it.first to (rest until edges.size) }
                        if (owners.outlines.any { index in it }) owners.outlines += rest until edges.size
                    }
                }
            }
            index += 2
        }
    }

    /** Caja envolvente en una sola pasada. */
    private fun bounds(meshes: List<BimMesh>): Pair<BimPoint3, BimPoint3> {
        var minX = 0.0
        var minY = 0.0
        var minZ = 0.0
        var maxX = 0.0
        var maxY = 0.0
        var maxZ = 0.0
        var first = true
        meshes.forEach { mesh ->
            mesh.triangles.forEach { p ->
                if (first || p.xMm < minX) minX = p.xMm
                if (first || p.yMm < minY) minY = p.yMm
                if (first || p.zMm < minZ) minZ = p.zMm
                if (first || p.xMm > maxX) maxX = p.xMm
                if (first || p.yMm > maxY) maxY = p.yMm
                if (first || p.zMm > maxZ) maxZ = p.zMm
                first = false
            }
        }
        return BimPoint3(minX, minY, minZ) to BimPoint3(maxX, maxY, maxZ)
    }

    private fun compute(document: BimDocument, owners: EdgeOwners, clock: Clock): BimScene {
        val meshes = ArrayList<BimMesh>()
        val edges = ArrayList<BimPoint3>()
        val volumes = ArrayList<BimMesh>()
        // Las uniones de muros son independientes en cada planta: se calculan a la vez.
        document.levels().parallelStream().forEach { BimLevelGeometry.of(document, it.id).shells }
        clock.mark("uniones de muros")
        val allColumns = BimStoreys.columns(document)
        val ringBeams = ArrayList<Band>()
        // Capas resistentes: pasan continuas y el pilar se interrumpe en ellas.
        val resistant = ArrayList<Band>()
        // Vigas: pasan continuas; forjados, muros y pilares les ceden su sitio.
        val beams = ArrayList<Band>()
        // Vigas con cotas propias pero a nivel: solo recortan dinteles, con 1 mm de holgura.
        val levelled = ArrayList<Band>()
        val nodes = BimBeamNodes.of(document, allColumns)
        val nodeTriangles = LinkedHashMap<BimBuildingId, MutableList<BimPoint3>>()
        val nodeEdges = LinkedHashMap<BimBuildingId, MutableList<BimPoint3>>()
        nodes.mesh(nodeTriangles, nodeEdges)
        for ((id, triangles) in nodeTriangles) {
            val from = edges.size
            edges += nodeEdges[id].orEmpty()
            owners.take(id.value, edges, from)
            meshes += BimMesh(id.value, BimMeshKind.BEAM, triangles)
        }
        for (beam in document.elements().filterIsInstance<BimBeam>()) {
            val footprint = nodes.footprint(beam.id) ?: BimBeams.footprint(document, beam)
            if (beam.inclined) {
                // Con cotas propias: su volumen y sus nudos salen de [BimBeamNodes].
                val surface = BimBeams.surface(document, beam)
                val top = surface(footprint.first())
                if (footprint.all { abs(surface(it) - top) < 0.5 }) {
                    levelled += Band(footprint, top - beam.depthMm - 1.0, top + 1.0)
                }
                continue
            }
            val top = BimBeams.top(document, beam)
            val bottom = top - beam.depthMm
            // Donde dos vigas se cruzan, el nudo lo pone la primera.
            val crossed = beams.filter { it.base < top - 0.01 && it.top > bottom + 0.01 }.map { it.footprint }
            val triangles = ArrayList<BimPoint3>()
            val from = edges.size
            for (rings in BimRoomGeometry.minus(footprint, crossed)) {
                solid(rings, { bottom }, { top }, triangles, edges)
            }
            owners.take(beam.id.value, edges, from)
            beams += Band(footprint, bottom, top)
            meshes += BimMesh(beam.id.value, BimMeshKind.BEAM, triangles)
        }
        clock.mark("vigas y preparación")
        val nodeSoffits = nodes.pieces.map { Soffit(it.owner, it.rings.first(), it.bottom) }
        for (level in document.levels()) {
            val upper = BimStoreys.shellsAbove(document, level)
            // Solo la planta superior con forjado propio sustituye a la cubierta.
            val next = BimStoreys.next(document, level)
            val covered = if (next == null) emptyList() else upper.filter {
                BimSlabCommands.slabIn(document, next.id, it) != null
            }
            val masonry = BimRingBeams.eligible(document, level.id).map { it.id }.toSet()
            val soffits = document.elements().filterIsInstance<BimStair>().filter { it.levelId == level.id }
                .flatMap { stair ->
                    BimBuildingGeometry.solids(stair).map { solid ->
                        Soffit(stair.id, solid.ring) { level.elevationMm + solid.bottomAt(it) }
                    }
                }
            clock.mark("contornos")
            for ((index, part) in BimFoundationGeometry.solids(document, level).withIndex()) {
                val triangles = ArrayList<BimPoint3>()
                val from = edges.size
                val joined = part.strip != null || part.part == BimFoundationPart.BLINDING ||
                    part.part == BimFoundationPart.CHAMBER_WALL
                solid(part.rings, { part.bottomMm }, { part.topMm }, triangles, if (joined) ArrayList() else edges)
                val kind = if (part.part == BimFoundationPart.FOOTING || part.part == BimFoundationPart.BEAM ||
                    part.part == BimFoundationPart.GRAVEL || part.part == BimFoundationPart.BLINDING
                ) BimMeshKind.FOOTING else BimMeshKind.SLAB
                val id = BimFoundationIds.of(level.id, part.part, part.columnId?.value ?: part.tie?.let { BimFoundationIds.TIE_KEY + it }
                    ?: part.strip?.let { BimFoundationIds.STRIP_KEY + it } ?: index.toString())
                owners.take(id, edges, from)
                meshes += BimMesh(id, kind, triangles)
                // Se hormigonan de una vez: sus aristas salen del conjunto, sin juntas.
                if (joined) {
                    owners.cast += Cast(
                        id, part.bottomMm to part.topMm,
                        BimPlanRegion(part.rings.first(), part.rings.drop(1), emptyList(), 0.0)
                    )
                }
            }
            clock.mark("cimientos")
            val geometry = BimLevelGeometry.of(document, level.id)
            val profiles = geometry.profiles
            val bands = HashMap<Pair<Double, Double>, MutableList<BimPlanRegion>>()
            val ceiling = BimStoreys.next(document, level)?.elevationMm ?: Double.MAX_VALUE
            // Pilares propios y los que atraviesan esta planta.
            val columns = allColumns.filter {
                it.base < ceiling - 1.0 && it.top > level.elevationMm + 1.0 &&
                    // El de la planta de encima arranca bajo su cota, pero no es de esta.
                    (document.level(it.column.levelId)?.elevationMm ?: 0.0) < ceiling - 1.0
            }
            val wallTops = ArrayList<Triple<String, List<BimPoint2>, Double>>()
            // Capas de los muros con sus encuentros: las mismas en 3D, en planta y en el plano.
            val layers = geometry.layers
            clock.mark("uniones de muros")
            // Cada muro se calcula por separado y se recoge en orden: el resultado no depende del reparto.
            val wallShells = geometry.shells
            // Los pilares de abajo llegan al piso terminado y los muros arrancan antes, en el forjado.
            val stubs = allColumns.filter {
                it !in columns && it.top > level.elevationMm - STUB_MM && it.top <= level.elevationMm + 1.0
            }
            val built = profiles.parallelStream().map { profile ->
                wallPart(document, profile, columns, beams, levelled, soffits, nodeSoffits, stubs, masonry, layers, upper, wallShells)
            }.collect(Collectors.toList())
            for ((index, part) in built.withIndex()) {
                meshes += part.meshes
                val from = edges.size
                edges += part.edges
                owners.take(profiles[index].wallId.value, edges, from)
                volumes += part.volumes
                wallTops += part.wallTops
                ringBeams += part.ringBeams
                part.bands.forEach { (band, regions) -> bands.getOrPut(band) { ArrayList() } += regions }
            }
            clock.mark("muros")
            val seats = built.flatMap { it.seats }
            val shells = geometry.shells
            clock.mark("contornos")
            // Los muros suben hasta la cara inferior de su cubierta.
            val joints = ArrayList<Joint>(built.flatMap { it.joints })
            for (roof in document.elements().filterIsInstance<BimRoof>().filter { it.levelId == level.id }) {
                val ring = roof.outline.ifEmpty { BimRoomGeometry.shellAt(shells, roof.location).orEmpty() }
                if (ring.isEmpty()) continue
                val faces = runCatching { BimBuildingGeometry.faces(roof, ring) }.getOrNull() ?: continue
                val support = level.elevationMm + roof.baseOffsetMm
                val roofDepth = roof.thicknessMm * BimBuildingGeometry.verticalFactor(roof)
                for ((wallId, outline, top) in wallTops) {
                    // Una cubierta apoyada por debajo del muro no lo recrece. Un muro de altura
                    // automática que solo asoma dentro del espesor del faldón sí llega a ella.
                    val fixed = document.wall(BimWallId(wallId))?.fixedHeight != false
                    // Un muro de altura fija que se queda por debajo (un peto) no crece hasta ella.
                    if (fixed && support > top + 1.0) continue
                    if (support < top - 1.0 && (fixed || top > support + roofDepth + 1.0)) continue
                    val raised = ArrayList<BimPoint3>()
                    val from = edges.size
                    val joins = ArrayList<Seam>()
                    // Solo le quitan sitio los pilares que suben más que el muro: el que
                    // acaba bajo el zuncho deja el recrecido entero encima.
                    val rising = columns.filter {
                        nodes.cap(it) != null || (passing(it, ringBeams) ?: it.top) > top + 1.0
                    }.map { it.footprint }
                    for (face in faces) {
                        val open = BimRoomGeometry.common(outline, face.ring)
                            .flatMap { BimRoomGeometry.minus(it, covered + rising) }.map { it.first() }
                        for (piece in open) {
                            if (piece.all { support + face.heightAt(it) <= top + 1.0 }) continue
                            val beamsAbove = nodeSoffits.filter { soffit ->
                                soffit.ring.minOf { soffit.height(it) } > top - 500.0 &&
                                    BimRoomGeometry.common(piece, soffit.ring).isNotEmpty()
                            }
                            for (rings in BimRoomGeometry.minus(piece, beamsAbove.map { it.ring })) {
                                solid(rings, { top }, { maxOf(top, support + face.heightAt(it)) }, raised, edges)
                            }
                            for (soffit in beamsAbove) {
                                for (part in BimRoomGeometry.common(piece, soffit.ring)) {
                                    if (part.all { soffit.height(it) <= top + 1.0 }) continue
                                    solid(
                                        listOf(part), { top },
                                        { maxOf(top, minOf(soffit.height(it), support + face.heightAt(it))) },
                                        raised, edges
                                    )
                                }
                            }
                            for (i in piece.indices) {
                                val a = piece[i]
                                val b = piece[(i + 1) % piece.size]
                                val previous = piece[(i + piece.size - 1) % piece.size]
                                val sides = listOf(previous, b).map { to ->
                                    val length = kotlin.math.hypot(to.xMm - a.xMm, to.yMm - a.yMm)
                                        .coerceAtLeast(1e-9)
                                    BimPoint2((to.xMm - a.xMm) / length, (to.yMm - a.yMm) / length)
                                }
                                joints += Joint(a, sides, top, maxOf(top, support + face.heightAt(a)))
                                val middle = BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0)
                                if (support + face.heightAt(middle) > top + 1.0) joins += Seam(a, b, top)
                            }
                        }
                    }
                    owners.seams += joins
                    owners.take(wallId, edges, from)
                    if (raised.isNotEmpty()) meshes += BimMesh(wallId, BimMeshKind.WALL, raised)
                }
            }
            joints.hideFlush(edges)
            clock.mark("remates bajo cubierta")
            for (slab in document.slabs().filter { it.levelId == level.id }) {
                // Sin muros que lo cierren se conserva en el modelo, pero no se dibuja.
                val ring = slab.outline.ifEmpty { BimRoomGeometry.shellAt(shells, slab.location).orEmpty() }
                if (ring.isEmpty()) continue
                val top = level.elevationMm + slab.topOffsetMm
                val bottom = top - slab.thicknessMm
                val triangles = ArrayList<BimPoint3>()
                val range = BimStoreys.resistantRange(document, slab.typeId, slab.thicknessMm)
                val from = edges.size
                layered(
                    ring, BimBuildingGeometry.slabCuts(document, level), bottom, top,
                    bottom + range.first, bottom + range.second, allColumns,
                    beams + seats + channelRecesses(document, slab, ring), resistant, triangles, edges
                )
                owners.take(slab.id.value, edges, from)
                meshes += BimMesh(slab.id.value, BimMeshKind.SLAB, triangles)
            }
            clock.mark("forjados")
            for (element in document.elements().filter { it.levelId == level.id }) {
                val edgesFrom = edges.size
                val triangles = ArrayList<BimPoint3>()
                // Un objeto da una malla por acabado, para que cada pieza tenga su color.
                if (element is BimObject) {
                    val base = level.elevationMm
                    fun raised(p: BimPoint3) = BimPoint3(p.xMm, p.yMm, p.zMm + base)
                    BimObjects.solids(element).groupBy { it.finish }.forEach { (finish, parts) ->
                        val faces = parts.flatMap { it.triangles }.map(::raised)
                        parts.forEach { part -> edges += part.edges.map(::raised) }
                        if (faces.isNotEmpty()) {
                            meshes += BimMesh(element.id.value, BimMeshKind.OBJECT, faces, finish = finish)
                        }
                    }
                    owners.take(element.id.value, edges, edgesFrom)
                    continue
                }
                val kind = when (element) {
                    // Los pilares se dibujan al final, cuando ya se conocen los cerramientos.
                    is BimColumn, is BimObject -> continue
                    is BimStair -> {
                        val base = level.elevationMm
                        for (part in BimBuildingGeometry.solids(element)) {
                            solid(
                                listOf(part.ring), { base + part.bottomAt(it) }, { base + part.topMm },
                                triangles, edges
                            )
                        }
                        BimMeshKind.STAIR
                    }
                    is BimRoof -> {
                        val ring = element.outline.ifEmpty {
                            BimRoomGeometry.shellAt(shells, element.location).orEmpty()
                        }
                        if (ring.isEmpty()) continue
                        val base = level.elevationMm + element.baseOffsetMm
                        val vertical = element.thicknessMm * BimBuildingGeometry.verticalFactor(element)
                        val faces = runCatching { BimBuildingGeometry.faces(element, ring) }.getOrNull()
                            ?: continue
                        // Una escalera que llega a la azotea abre su hueco en la cubierta plana.
                        // Donde hay planta encima no hay cubierta: queda solo la terraza.
                        val flat = element.form == BimRoofForm.FLAT
                        // Con pendientes, la capa que las forma deja de tener grosor fijo.
                        val falls = BimRoofSlopes.plan(document, element)
                        // Los canalones ocultos se abren en la cubierta: debajo queda solo su fondo.
                        val gutters = document.elements().filterIsInstance<BimDrainage>().filter {
                            it.part == BimDrainPart.GUTTER &&
                                BimDrainageGeometry.surface(document, level.id, it.location)?.roof?.id == element.id
                        }
                        val cuts = covered + element.holes.map { it.ring } +
                            gutters.map { BimDrainageGeometry.gutterRing(it) } +
                            if (element.form != BimRoofForm.FLAT) emptyList()
                            else BimBuildingGeometry.roofCuts(document, base, base + vertical)
                        for (gutter in gutters) {
                            val surface = BimDrainageGeometry.surface(document, level.id, gutter.location) ?: continue
                            val bottom = BimDrainageGeometry.gutterBottom(gutter, surface)
                            val open = covered + element.holes.map { it.ring }
                            for (face in faces) {
                                for (part in BimRoomGeometry.common(face.ring, BimDrainageGeometry.gutterRing(gutter))) {
                                    for (rings in BimRoomGeometry.minus(part, open)) {
                                        solid(
                                            rings, { base + face.heightAt(it) },
                                            { maxOf(base + face.heightAt(it), bottom(it)) }, triangles, edges
                                        )
                                    }
                                }
                            }
                        }
                        for (face in faces) {
                            if (flat) {
                                val range = BimStoreys.resistantRange(document, element.typeId, vertical)
                                val recesses = beams + drainRecesses(document, level.id, element)
                                // El forjado llega al borde y se ve como hormigón; lo de encima
                                // es la cubierta, que con peto muere contra él.
                                val structural = structureTop(document, element) ?: 0.0
                                if (structural > 0.01) {
                                    val slab = ArrayList<BimPoint3>()
                                    layered(
                                        face.ring, cuts, base, base + structural, base + range.first,
                                        base + structural, allColumns, recesses, resistant, slab, edges
                                    )
                                    meshes += BimMesh(element.id.value, BimMeshKind.SLAB, slab)
                                }
                                val within = if (element.parapetMm > 0.0) {
                                    BimRoomGeometry.inset(face.ring, PARAPET_THICKNESS_MM)
                                } else listOf(face.ring)
                                // Hasta la cota del sumidero, capas a nivel; encima, los paños.
                                val covering = vertical + if (falls.active) falls.shiftMm else 0.0
                                if (covering - structural > 0.01) {
                                    // La resistente ya está anotada si se dibujó arriba.
                                    val from = if (structural > 0.01) base + structural else base + range.first
                                    val to = if (structural > 0.01) base + structural else base + range.second
                                    for (inside in within) {
                                        layered(
                                            inside, cuts, base + structural, base + covering,
                                            from, to, allColumns, recesses, resistant, triangles, edges
                                        )
                                    }
                                }
                                if (falls.active) {
                                    slopes(
                                        document, level, element, falls, within, cuts, base + covering,
                                        allColumns, triangles, edges
                                    )
                                }
                            } else {
                                // Como en obra: un pilar que acaba bajo la teja muere dentro del
                                // faldón; solo lo atraviesa el que asoma por encima donde está.
                                val through = allColumns.filter { column ->
                                    column.base < base - 1.0 && column.footprint.any {
                                        column.top >= base + face.heightAt(it) + vertical - 1.0
                                    }
                                }.map { it.footprint }
                                fun low(p: BimPoint2) = base + face.heightAt(p)
                                fun high(p: BimPoint2) = low(p) + vertical
                                // El peto del faldón apoya en el forjado y la cubrición muere contra él.
                                val inner = if (element.parapetMm > 0.0) {
                                    BimRoomGeometry.inset(ring, PARAPET_THICKNESS_MM)
                                } else emptyList()
                                val areas = if (element.parapetMm > 0.0) {
                                    inner.flatMap { BimRoomGeometry.common(face.ring, it) }
                                } else listOf(face.ring)
                                if (element.parapetMm > 0.0) {
                                    val covering = BimRoofBuildUp.coveringMm(document, element) ?: 0.0
                                    fun floor(p: BimPoint2) = high(p) - covering
                                    val finish = element.parapetFinish
                                    if (finish != null) {
                                        meshes += BimParapetGeometry.meshes(
                                            element, finish, ring, face.ring, cuts + through, ::floor,
                                            element.parapetMm, edges,
                                            covered + element.holes.map { it.ring } + through
                                        )
                                    } else {
                                        val wall = ArrayList<BimPoint3>()
                                        for (rings in BimRoomGeometry.minus(face.ring, inner + cuts + through)) {
                                            solid(rings, ::floor, { floor(it) + element.parapetMm }, wall, edges)
                                        }
                                        meshes += BimMesh(element.id.value, BimMeshKind.PARAPET, wall)
                                    }
                                }
                                // Las aristas salen del faldón entero, sin rayas sobre las vigas.
                                for (area in areas) {
                                    for (rings in BimRoomGeometry.minus(area, cuts + through)) {
                                        solid(rings, ::low, ::high, ArrayList(), edges)
                                    }
                                }
                                val inside = nodes.pieces.filter { piece ->
                                    piece.rings.first().any { piece.top(it) > low(it) && piece.bottom(it) < high(it) }
                                }
                                val over = inside.map { it.rings.first() }
                                if (element.parapetMm > 0.0) {
                                    // Canto del forjado bajo el peto: es hormigón y no pisa las vigas.
                                    val covering = BimRoofBuildUp.coveringMm(document, element)
                                    fun floor(p: BimPoint2) = high(p) - (covering ?: 0.0)
                                    val rim = ArrayList<BimPoint3>()
                                    for (rings in BimRoomGeometry.minus(face.ring, inner + cuts + through + over)) {
                                        solid(rings, ::low, ::floor, rim, edges)
                                    }
                                    for (piece in inside) {
                                        for (part in BimRoomGeometry.common(face.ring, piece.rings.first())) {
                                            for (rings in BimRoomGeometry.minus(part, inner + cuts + through)) {
                                                if (rings.first().all { piece.top(it) >= floor(it) - 1.0 }) continue
                                                solid(
                                                    rings, { minOf(floor(it), maxOf(low(it), piece.top(it))) },
                                                    ::floor, rim, ArrayList()
                                                )
                                            }
                                        }
                                    }
                                    val rimKind = if (covering == null) BimMeshKind.ROOF else BimMeshKind.SLAB
                                    meshes += BimMesh(element.id.value, rimKind, rim)
                                }
                                for (area in areas) {
                                    for (rings in BimRoomGeometry.minus(area, cuts + through + over)) {
                                        solid(rings, ::low, ::high, triangles, ArrayList())
                                    }
                                }
                                for (piece in inside) {
                                    for (part in areas.flatMap { BimRoomGeometry.common(it, piece.rings.first()) }) {
                                        for (rings in BimRoomGeometry.minus(part, cuts + through)) {
                                            if (rings.first().all { piece.top(it) >= high(it) - 1.0 }) continue
                                            solid(
                                                rings, { minOf(high(it), maxOf(low(it), piece.top(it))) }, ::high,
                                                triangles, ArrayList()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (flat) {
                            meshes += BimRoofDetails.meshes(
                                document, level, element, faces.map { it.ring }, base + vertical, upper, edges, falls
                            )
                        }
                        if (element.form == BimRoofForm.FLAT && element.parapetMm > 0.0) {
                            val parapet = ArrayList<BimPoint3>()
                            // Con pendientes, la altura del peto se mide desde el punto más alto.
                            val raised = if (falls.active) falls.edgeShiftMm else 0.0
                            val roofTop = base + vertical + raised
                            // El peto arranca del forjado y las capas mueren contra él; su
                            // altura se sigue midiendo desde la cara de arriba de la cubierta.
                            val structural = structureTop(document, element) ?: vertical
                            val support = base + structural
                            val height = element.parapetMm + vertical + raised - structural
                            for (face in faces) {
                                val finish = element.parapetFinish
                                if (finish != null) {
                                    meshes += BimParapetGeometry.meshes(
                                        element, finish, face.ring, face.ring, upper, { support },
                                        height, edges
                                    )
                                    continue
                                }
                                val inner = BimRoomGeometry.inset(face.ring, PARAPET_THICKNESS_MM)
                                for (rings in BimRoomGeometry.minus(face.ring, inner + upper)) {
                                    solid(rings, { support }, { roofTop + element.parapetMm }, parapet, edges)
                                }
                            }
                            if (parapet.isNotEmpty()) {
                                meshes += BimMesh(element.id.value, BimMeshKind.PARAPET, parapet)
                            }
                        }
                        BimMeshKind.ROOF
                    }
                    is BimCeiling -> {
                        val fascia = ArrayList<BimPoint3>()
                        BimFinishGeometry.ceiling(document, element, triangles, fascia, edges)
                        if (fascia.isNotEmpty()) meshes += BimMesh(element.id.value, BimMeshKind.PARAPET, fascia)
                        BimMeshKind.CEILING
                    }
                    is BimTiling -> {
                        BimFinishGeometry.tiling(document, element, triangles, edges)
                        BimMeshKind.TILING
                    }
                    // Las vigas ya están dibujadas.
                    is BimSlabHole, is BimBeam -> continue
                    is BimDrainage -> {
                        BimDrainageGeometry.solids(
                            element, level.elevationMm,
                            BimDrainageGeometry.surface(document, level.id, element.location), triangles, edges,
                            document.elements().filterIsInstance<BimDrainage>().filter { it.part == BimDrainPart.GUTTER },
                            BimDrainageGeometry.floorTop(document, level.id, BimDrainageGeometry.middle(element))
                        )
                        BimMeshKind.DRAINAGE
                    }
                    is BimRailing -> {
                        BimMetalwork.solids(
                            element, element.stairId?.let { document.element(it) as? BimStair },
                            level.elevationMm, triangles, edges
                        )
                        BimMeshKind.RAILING
                    }
                    is BimGate -> {
                        BimMetalwork.solids(element, level.elevationMm, triangles, edges)
                        BimMeshKind.RAILING
                    }
                }
                meshes += BimMesh(element.id.value, kind, triangles)
                owners.take(element.id.value, edges, edgesFrom)
                clock.mark(if (kind == BimMeshKind.STAIR) "escaleras" else "cubierta")
            }
            clock.mark("otros")
            for ((band, regions) in bands) {
                val from = edges.size
                wallOutlineEdges(band, regions, edges)
                owners.bands += band to regions
                if (edges.size > from) owners.outlines += from until edges.size
            }
            clock.mark("aristas de muros")
        }
        for (span in allColumns) {
            val triangles = ArrayList<BimPoint3>()
            val from = edges.size
            // Solo lo que ocupa su sitio: lo demás lo trocearía con rayas sin cortarlo.
            // Como en obra: el zuncho que llega bajo lo que cubre el pilar pasa continuo sobre
            // él; el que queda más bajo (un peto, un muro corto) muere contra sus caras.
            val cutting = (ringBeams.filter { span.under <= it.top + 1.0 } + resistant + beams)
                .filter { overlapsBox(it.footprint, span.footprint) }
            val cap = nodes.cap(span)
            // Bajo un zuncho que pasa por encima el pilar acaba entero, también lo que
            // sobresalga del muro: el zuncho no queda cortado por delante.
            val over = passing(span, ringBeams)
            val end = cap?.from ?: over ?: span.top
            val levels = (cutting.flatMap { listOf(it.base, it.top) }.filter { it > span.base && it < end - 0.01 } +
                span.base + end).distinct().sorted()
            for ((low, high) in levels.zipWithNext()) {
                val cuts = cutting.filter { it.base <= low + 0.01 && it.top >= high - 0.01 }.map { it.footprint }
                if (cap != null && high == end) {
                    // La cabeza sube de una pieza hasta la viga, siguiendo su pendiente.
                    for (head in cap.heads) {
                        for (rings in BimRoomGeometry.minus(head.rings.first(), head.rings.drop(1) + cuts)) {
                            solid(rings, { low }, { maxOf(low, head.top(it)) }, triangles, edges)
                        }
                    }
                    continue
                }
                for (rings in BimRoomGeometry.minus(span.footprint, cuts)) {
                    solid(rings, { low }, { high }, triangles, edges)
                }
            }
            owners.take(span.column.id.value, edges, from)
            meshes += BimMesh(span.column.id.value, BimMeshKind.COLUMN, triangles)
        }
        clock.mark("pilares")
        owners.castEdges = castOutlines(owners.cast, edges)
        owners.seams.hide(edges, 0, owners)
        val (minimum, maximum) = bounds(meshes)
        clock.mark("otros")
        val surface = BimTerrainSurface.of(document.site.terrain)
        return BimScene(
            meshes, edges, minimum, maximum, volumes, surface.triangles,
            BimSiteScene.parcel(document.site, surface.triangles), BimSiteScene.lines(document.site, surface)
        )
    }

    /** Si las cajas en planta de dos contornos se pisan; tocarse no cuenta. */
    private fun overlapsBox(first: List<BimPoint2>, second: List<BimPoint2>): Boolean =
        first.minOf { it.xMm } < second.maxOf { it.xMm } - 0.01 &&
            second.minOf { it.xMm } < first.maxOf { it.xMm } - 0.01 &&
            first.minOf { it.yMm } < second.maxOf { it.yMm } - 0.01 &&
            second.minOf { it.yMm } < first.maxOf { it.yMm } - 0.01

    /** Lo que aporta un muro a la escena. */
    private class WallPart {
        val meshes = ArrayList<BimMesh>()
        val edges = ArrayList<BimPoint3>()
        val volumes = ArrayList<BimMesh>()
        val bands = LinkedHashMap<Pair<Double, Double>, MutableList<BimPlanRegion>>()
        /** Sitio que el muro quita a los acabados del forjado al arrancar de su estructura. */
        val seats = ArrayList<Band>()
        val wallTops = ArrayList<Triple<String, List<BimPoint2>, Double>>()
        val ringBeams = ArrayList<Band>()
        val joints = ArrayList<Joint>()

        /** Vértices de [ring] para quitar la raya donde otro muro lo continúa en línea. */
        fun joints(ring: List<BimPoint2>, low: Double, high: (BimPoint2) -> Double) {
            for (i in ring.indices) {
                val a = ring[i]
                val sides = listOf(ring[(i + ring.size - 1) % ring.size], ring[(i + 1) % ring.size]).map { to ->
                    val length = a.distanceTo(to).coerceAtLeast(1e-9)
                    BimPoint2((to.xMm - a.xMm) / length, (to.yMm - a.yMm) / length)
                }
                this.joints += Joint(a, sides, low, high(a))
            }
        }
    }

    /** Volúmenes, aristas y remates de un muro; solo lee datos compartidos, así que admite hilos. */
    private fun wallPart(
        document: BimDocument, profile: BimWallOutline, columns: List<BimStoreys.ColumnSpan>,
        beams: List<Band>, levelled: List<Band>, soffits: List<Soffit>, nodeSoffits: List<Soffit>, stubs: List<BimStoreys.ColumnSpan>,
        masonry: Set<BimWallId>, layers: List<BimLayerBand>, upper: List<List<BimPoint2>>,
        shells: List<List<BimPoint2>>
    ): WallPart {
        val part = WallPart()
        val meshes = part.meshes
        val edges = part.edges
        val volumes = part.volumes
        val bands = part.bands
        val wallTops = part.wallTops
        val ringBeams = part.ringBeams
        val wall = document.wall(profile.wallId) ?: return part
        val start = document.node(wall.startNodeId)?.position ?: return part
        val end = document.node(wall.endNodeId)?.position ?: return part
        val length = start.distanceTo(end)
        val ux = (end.xMm - start.xMm) / length
        val uy = (end.yMm - start.yMm) / length
        // Los huecos se miden desde la base nominal; el muro puede arrancar más abajo.
        val nominal = BimStoreys.wallBase(document, wall)
        val base = nominal - BimFloors.wallDropMm(document, wall, shells)
        val top = BimStoreys.wallTop(document, wall, upper)
        val outline = profile.ring
        // Un muro cuyo eje pasa bajo una escalera muere contra su losa; el que solo la roza, no.
        val crossed = soffits.filter { soffit ->
            (1..19).any { BimRoomGeometry.shellAt(listOf(soffit.ring), BimPoint2(start.xMm + (end.xMm - start.xMm) * it / 20.0, start.yMm + (end.yMm - start.yMm) * it / 20.0)) != null }
        }.map { it.stair }.toSet()
        // Y las vigas con cotas propias que le pasan por encima: el muro llega a su cara inferior.
        val beamsOver = nodeSoffits.filter { soffit ->
            val lowest = soffit.ring.minOf { soffit.height(it) }
            // Solo la que corta su cabeza: una viga de más arriba no le toca.
            base < lowest - 500.0 && lowest < top - 1.0 &&
                BimRoomGeometry.common(outline, soffit.ring).any { abs(BimRoomGeometry.signedArea(it)) > 100.0 }
        }
        val under = soffits.filter { it.stair in crossed } + beamsOver
        val free = BimRoomGeometry.minus(outline, columns.map { it.footprint } + under.map { it.ring })
        val occupied = (columns + stubs).map { Band(it.footprint, it.base, it.top) } + beams
        free.forEach { rings ->
            bands.getOrPut(base to top) { ArrayList() } +=
                BimPlanRegion(rings.first(), rings.drop(1), listOf(wall.id), 0.0)
        }
        // El recrecido bajo cubierta cuenta con toda la planta: las vigas lo limitan allí y
        // los pilares, cuando ya se sabe hasta dónde llegan.
        wallTops += Triple(wall.id.value, outline, top)
        // Aristas propias de la parte que queda bajo una viga.
        for (soffit in beamsOver) {
            for (below in BimRoomGeometry.common(outline, soffit.ring)) {
                for (rings in BimRoomGeometry.minus(below, columns.map { it.footprint })) {
                    fun cap(p: BimPoint2) = maxOf(base, minOf(top, soffit.height(p)))
                    solid(rings, { base }, ::cap, ArrayList(), edges)
                    rings.forEach { part.joints(it, base, ::cap) }
                }
            }
        }

        fun at(station: Double, side: Double) =
            BimPoint2(start.xMm + ux * station - uy * side, start.yMm + uy * station + ux * side)
        fun station(p: BimPoint2) = (p.xMm - start.xMm) * ux + (p.yMm - start.yMm) * uy

        val openings = document.openings().filter { it.hostWallId == wall.id }.sortedBy { it.id.value }
        val holes = openings.mapNotNull { opening ->
            val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0
            val panelBottom = maxOf(base, nominal + sill)
            // Una puerta abre el muro hasta la estructura: el pavimento pasa por ella.
            val bottom = if (sill <= 0.0) base else panelBottom
            val head = minOf(top, nominal + sill + opening.heightMm)
            if (head <= bottom) return@mapNotNull null
            val hole = Hole(opening.offsetFromStartMm, opening.offsetFromStartMm + opening.widthMm, bottom, head)

            val whole = wall.thicknessMm / 2.0
            volumes += BimMesh(
                opening.id.value,
                when (opening.type) {
                    BimOpeningType.DOOR -> BimMeshKind.DOOR
                    BimOpeningType.WINDOW -> BimMeshKind.WINDOW
                    BimOpeningType.PASSAGE -> BimMeshKind.PASSAGE
                },
                prism(
                    listOf(
                        at(hole.from, -whole), at(hole.to, -whole), at(hole.to, whole), at(hole.from, whole)
                    ),
                    panelBottom, hole.top
                )
            )

            val style = opening.styleId?.let(document::openingStyle)
            if (style != null) {
                val height = hole.top - panelBottom
                val boxes = BimShutterGeometry.infill(opening, style, wall, height) +
                    BimShutterGeometry.shutter(opening, style, wall, height)
                if (boxes.isNotEmpty()) {
                    meshes += BimMesh(opening.id.value, BimMeshKind.SHUTTER, boxes.flatMap { box ->
                        val from = hole.from + box.fromMm
                        val to = hole.from + box.toMm
                        prism(
                            listOf(at(from, box.nearMm), at(to, box.nearMm), at(to, box.farMm), at(from, box.farMm)),
                            panelBottom + box.bottomMm, panelBottom + box.topMm
                        )
                    })
                }
            }
            if (opening.type != BimOpeningType.PASSAGE && style?.louvred != true) {
                val door = opening.type == BimOpeningType.DOOR
                val half = (if (door) DOOR_PANEL_MM else GLASS_MM) / 2.0
                val panel = listOf(
                    at(hole.from, -half), at(hole.to, -half), at(hole.to, half), at(hole.from, half)
                )
                meshes += BimMesh(
                    opening.id.value, if (door) BimMeshKind.DOOR else BimMeshKind.WINDOW,
                    prism(panel, panelBottom, hole.top)
                )
            }
            // Contorno del hueco en las dos caras y el derrame que las une.
            val faces = listOf(-wall.thicknessMm / 2.0, wall.thicknessMm / 2.0).map { side ->
                val a = at(hole.from, side)
                val b = at(hole.to, side)
                listOf(
                    BimPoint3(a.xMm, a.yMm, hole.bottom), BimPoint3(b.xMm, b.yMm, hole.bottom),
                    BimPoint3(b.xMm, b.yMm, hole.top), BimPoint3(a.xMm, a.yMm, hole.top)
                )
            }
            for (i in 0 until 4) {
                // La base de una puerta ya la traza el contorno del suelo del muro.
                faces.forEach { face -> edges += face[i]; edges += face[(i + 1) % 4] }
                edges += faces[0][i]; edges += faces[1][i]
            }
            hole
        }

        // El cerramiento ocupa lo alto del muro y pasa continuo sobre los pilares.
        val beamBottom = wall.ringBeam?.let { maxOf(base, top - it.heightMm) } ?: top
        val beam = ArrayList<BimPoint3>()
        if (beamBottom < top) {
            val taller = columns.filter { it.under > top + 1.0 }.map { it.footprint }
            for (rings in BimRoomGeometry.minus(outline, taller)) {
                bands.getOrPut(beamBottom to top) { ArrayList() } +=
                    BimPlanRegion(rings.first(), rings.drop(1), listOf(wall.id), 0.0)
            }
            ringBeams += Band(outline, beamBottom, top)
        }

        // Una viga que apoya en la cabeza del hueco (a 5 cm o menos) hace de dintel.
        fun underBeam(hole: Hole) = listOf(hole.from + 1.0, (hole.from + hole.to) / 2.0, hole.to - 1.0).all { s ->
            val point = at(s, 0.0)
            (beams + levelled).any {
                it.base >= hole.top - 1.0 && it.base <= hole.top + 50.0 &&
                    BimRoomGeometry.shellAt(listOf(it.footprint), point) != null
            }
        }

        // Dintel de cada hueco en muro de bloque; si casi toca el cerramiento, se funde con él.
        val lintels = if (wall.id !in masonry) emptyList() else holes.filterNot(::underBeam).mapNotNull { hole ->
            var head = hole.top + LINTEL_MM
            if (head >= beamBottom - 50.0) head = beamBottom
            if (head <= hole.top + 1.0) null
            else Hole(hole.from - LINTEL_BEARING_MM, hole.to + LINTEL_BEARING_MM, hole.top, head)
        }

        val cuts = (holes + lintels).flatMap { listOf(it.from, it.to) }.distinct().sorted()
        val triangles = ArrayList<BimPoint3>()
        val lintel = ArrayList<BimPoint3>()
        val layered = LinkedHashMap<BimMaterialId, MutableList<BimPoint3>>()
        val bandsHere = if (wall.typeId?.let(document::wallType)?.layers.isNullOrEmpty()) emptyList()
            else layers.filter { touches(it.outerRing, outline) }
        val limits = listOf(Double.NEGATIVE_INFINITY) + cuts + Double.POSITIVE_INFINITY
        for (i in 0 until limits.size - 1) {
            var piece = outline
            if (limits[i].isFinite()) piece = clip(piece) { station(it) - limits[i] }
            if (limits[i + 1].isFinite()) piece = clip(piece) { limits[i + 1] - station(it) }
            if (piece.size < 3) continue
            val covering = holes.filter { it.from <= limits[i] && it.to >= limits[i + 1] }
                .sortedBy { it.bottom }
            val above = lintels.filter { it.from <= limits[i] && it.to >= limits[i + 1] }
                .sortedBy { it.bottom }
            if (nominal - base > 0.01 && covering.none { it.bottom <= base + 0.01 }) {
                part.seats += Band(piece, base, nominal)
            }
            var floor = base
            // Fuera de la escalera el muro es el de siempre; debajo de ella llega hasta la losa.
            val open = if (under.isEmpty()) listOf(piece)
                else BimRoomGeometry.minus(piece, under.map { it.ring }).map { it.first() }
            fun plainBody(low: Double, high: Double) {
                open.forEach { addBody(triangles, layered, bandsHere, it, low, high, occupied) }
                for (soffit in under) {
                    for (part in BimRoomGeometry.common(piece, soffit.ring)) {
                        val lines = if (soffit in beamsOver) ArrayList() else edges
                        if (bandsHere.isEmpty()) {
                            addUnder(triangles, lines, part, low, high, soffit.height, occupied)
                        } else {
                            for (band in bandsHere) {
                                val target = layered.getOrPut(band.materialId) { ArrayList() }
                                for (shared in BimRoomGeometry.common(part, band.outerRing)) {
                                    for (rings in BimRoomGeometry.minus(shared, band.holes)) {
                                        addUnder(target, ArrayList(), rings.first(), low, high, soffit.height, occupied)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            fun body(low: Double, high: Double) {
                var from = low
                for (lintelPart in above) {
                    val start = maxOf(from, lintelPart.bottom)
                    val end = minOf(high, lintelPart.top)
                    if (end <= start) continue
                    if (start > from) plainBody(from, start)
                    addWall(lintel, piece, start, end, occupied + levelled)
                    from = end
                }
                if (high > from) plainBody(from, high)
            }
            fun span(low: Double, high: Double) {
                if (minOf(high, beamBottom) > low) body(low, minOf(high, beamBottom))
                if (high > maxOf(low, beamBottom)) {
                    val taller = columns.filter { it.under > top + 1.0 }.map { Band(it.footprint, it.base, it.top) }
                    addWall(beam, piece, maxOf(low, beamBottom), high, beams + taller)
                }
            }
            for (hole in covering) {
                if (hole.bottom > floor) span(floor, hole.bottom)
                floor = maxOf(floor, hole.top)
            }
            if (top > floor) span(floor, top)
        }
        if (lintel.isNotEmpty()) meshes += BimMesh(wall.id.value, BimMeshKind.LINTEL, lintel)
        if (triangles.isNotEmpty()) meshes += BimMesh(wall.id.value, BimMeshKind.WALL, triangles)
        layered.forEach { (material, body) ->
            meshes += BimMesh(wall.id.value, BimMeshKind.WALL, body, material)
        }
        if (beam.isNotEmpty()) meshes += BimMesh(wall.id.value, BimMeshKind.RING_BEAM, beam)
        return part
    }

    private fun touches(first: List<BimPoint2>, second: List<BimPoint2>): Boolean =
        first.minOf { it.xMm } <= second.maxOf { it.xMm } && second.minOf { it.xMm } <= first.maxOf { it.xMm } &&
            first.minOf { it.yMm } <= second.maxOf { it.yMm } && second.minOf { it.yMm } <= first.maxOf { it.yMm }

    /** Cuerpo de un muro entre dos cotas: repartido en sus capas o, si no tiene, de una pieza. */
    /** Tramo de muro bajo una escalera: entre [bottom] y lo que sea menor, [top] o la losa. */
    private fun addUnder(
        triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>, piece: List<BimPoint2>,
        bottom: Double, top: Double, soffit: (BimPoint2) -> Double, occupied: List<Band>
    ) {
        fun add(low: Double, high: Double, triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>) {
            // Cada pilar se descuenta en la altura que ocupa, aunque no cubra todo el tramo.
            val cuts = occupied.filter { it.base <= low + 0.01 && it.top >= high - 0.01 }.map { it.footprint }
            val parts = listOf(
                BimBuildingGeometry.clip(piece) { soffit(it) - high },
                BimBuildingGeometry.clip(BimBuildingGeometry.clip(piece) { high - soffit(it) }) { soffit(it) - low }
            )
            for (part in parts) {
                if (part.size < 3 || abs(BimRoomGeometry.signedArea(part)) < 100.0) continue
                for (rings in BimRoomGeometry.minus(part, cuts)) {
                    solid(rings, { low }, { minOf(high, soffit(it)) }, triangles, edges)
                }
            }
        }
        // Las aristas salen del tramo entero; el volumen, por alturas.
        add(bottom, top, ArrayList(), edges)
        val levels = (occupied.flatMap { listOf(it.base, it.top) }.filter { it > bottom && it < top } + bottom + top)
            .distinct().sorted()
        for ((low, high) in levels.zipWithNext()) add(low, high, triangles, ArrayList())
    }

    /** Cuánto por debajo del piso puede terminar un pilar que un muro de encima aún pisa. */
    private const val STUB_MM = 150.0

    private fun addBody(
        plain: MutableList<BimPoint3>, layered: MutableMap<BimMaterialId, MutableList<BimPoint3>>,
        bands: List<BimLayerBand>, piece: List<BimPoint2>, bottom: Double, top: Double, occupied: List<Band>
    ) {
        if (bands.isEmpty()) {
            addWall(plain, piece, bottom, top, occupied)
            return
        }
        if (abs(BimRoomGeometry.signedArea(piece)) < 1.0) return
        val levels = (occupied.flatMap { listOf(it.base, it.top) }.filter { it > bottom && it < top } + bottom + top)
            .distinct().sorted()
        for (band in bands) {
            for (part in BimRoomGeometry.common(piece, band.outerRing)) {
                val triangles = layered.getOrPut(band.materialId) { ArrayList() }
                for ((low, high) in levels.zipWithNext()) {
                    val cuts = band.holes + occupied.filter { it.base <= low && it.top >= high }.map { it.footprint }
                    for (rings in BimRoomGeometry.minus(part, cuts)) {
                        solid(rings, { low }, { high }, triangles, ArrayList())
                    }
                }
            }
        }
    }

    /**
     * Volumen entre dos superficies sobre una planta: [rings] es el contorno
     * antihorario seguido de sus huecos horarios.
     */
    internal fun solid(
        rings: List<List<BimPoint2>>, bottom: (BimPoint2) -> Double, top: (BimPoint2) -> Double,
        triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        fun low(p: BimPoint2) = BimPoint3(p.xMm, p.yMm, bottom(p))
        fun high(p: BimPoint2) = BimPoint3(p.xMm, p.yMm, top(p))
        BimRoomGeometry.triangles(rings.first(), rings.drop(1)).forEach { (a, b, c) ->
            triangles += listOf(high(a), high(b), high(c), low(a), low(c), low(b))
        }
        for (ring in rings) {
            for (i in ring.indices) {
                val a = ring[i]
                val b = ring[(i + 1) % ring.size]
                triangles += listOf(low(a), low(b), high(b), low(a), high(b), high(a))
                edges += listOf(high(a), high(b), low(a), low(b))
                if (isCorner(ring[(i + ring.size - 1) % ring.size], a, b)) edges += listOf(low(a), high(a))
            }
        }
    }

    /** Tramo de muro entre dos cotas, sin el volumen que ocupan los pilares. */
    private fun addWall(
        triangles: MutableList<BimPoint3>, piece: List<BimPoint2>, bottom: Double, top: Double,
        columns: List<Band>
    ) {
        if (columns.isEmpty()) {
            triangles += prism(piece, bottom, top)
            return
        }
        if (abs(BimRoomGeometry.signedArea(piece)) < 1.0) return
        val levels = (columns.flatMap { listOf(it.base, it.top) }.filter { it > bottom && it < top } + bottom + top)
            .distinct().sorted()
        for ((low, high) in levels.zipWithNext()) {
            val cuts = columns.filter { it.base <= low && it.top >= high }.map { it.footprint }
            for (rings in BimRoomGeometry.minus(piece, cuts)) {
                // Sin aristas propias: las del muro ya salen de su contorno.
                solid(rings, { low }, { high }, triangles, ArrayList())
            }
        }
    }

    /**
     * Forjado o cubierta plana por franjas: la resistente solo pierde sus huecos;
     * las demás rodean además a los pilares que las ocupan.
     */
    /** Sitio que las canaletas quitan al forjado que las aloja. */
    private fun channelRecesses(document: BimDocument, slab: BimSlab, ring: List<BimPoint2>): List<Band> =
        document.elements().filterIsInstance<BimDrainage>().filter {
            it.part == BimDrainPart.CHANNEL && it.levelId == slab.levelId &&
                BimRoomGeometry.shellAt(listOf(ring), BimDrainageGeometry.middle(it)) != null
        }.mapNotNull { channel ->
            val at = BimDrainageGeometry.middle(channel)
            val top = BimDrainageGeometry.floorTop(document, slab.levelId, at) ?: return@mapNotNull null
            Band(BimDrainageGeometry.gutterRing(channel), top - channel.depthMm, top + 1.0)
        }

    /** Sitio que las cazoletas empotradas quitan a las capas de su cubierta plana. */
    private fun drainRecesses(document: BimDocument, levelId: BimLevelId, roof: BimRoof): List<Band> {
        val gutters = document.elements().filterIsInstance<BimDrainage>().filter { it.part == BimDrainPart.GUTTER }
        return document.elements().filterIsInstance<BimDrainage>().filter { it.part == BimDrainPart.DRAIN }
            .flatMap { drain ->
                val surface = BimDrainageGeometry.surface(document, drain.levelId, drain.location)
                val seat = surface?.takeIf { it.roof.id == roof.id }
                    ?.let { BimDrainageGeometry.recess(it, gutters, drain.location) } ?: return@flatMap emptyList()
                val top = surface.topAt(drain.location)
                listOf(
                    Band(
                        BimDrainageGeometry.circle(drain.location, drain.widthMm / 2.0),
                        seat - BimDrainageGeometry.BOWL_MM, seat
                    ),
                    Band(
                        BimDrainageGeometry.circle(drain.location, drain.diameterMm + BimDrainageGeometry.CAGE_GAP_MM),
                        seat, top + 1.0
                    )
                )
            }
    }

    /** Altura sobre su base a la que acaba el forjado de una cubierta; nulo si no tiene. */
    private fun structureTop(document: BimDocument, roof: BimRoof): Double? {
        if (roof.typeId?.let(document::slabType)?.layers?.any { it.isResistant } != true) return null
        return BimStoreys.resistantRange(
            document, roof.typeId, roof.thicknessMm * BimBuildingGeometry.verticalFactor(roof)
        ).second
    }

    /** Cara inferior del zuncho que pasa continuo sobre el pilar [span]; nulo si ninguno. */
    private fun passing(span: BimStoreys.ColumnSpan, ringBeams: List<Band>): Double? = ringBeams.filter {
        span.under <= it.top + 1.0 && it.base > span.base + 1.0 && it.base < span.under - 1.0 &&
            BimRoomGeometry.common(span.footprint, it.footprint).isNotEmpty()
    }.minOfOrNull { it.base }

    private fun layered(
        ring: List<BimPoint2>, cuts: List<List<BimPoint2>>, bottom: Double, top: Double,
        low: Double, high: Double, columns: List<BimStoreys.ColumnSpan>, beams: List<Band>, resistant: MutableList<Band>,
        triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        val pieces = BimRoomGeometry.minus(ring, cuts)
        if (high > low + 0.01) pieces.forEach { resistant += Band(it.first(), low, high) }
        val crossing = columns.filter { it.base < top - 1.0 && it.top > bottom + 1.0 }
        val levels = (listOf(bottom, top, low, high) + crossing.flatMap { listOf(it.base, it.top) } +
            beams.flatMap { listOf(it.base, it.top) })
            .filter { it >= bottom && it <= top }.distinct().sorted()
        val bands = levels.zipWithNext().filter { (a, b) -> b - a > 0.01 }.map { (a, b) ->
            val solidBand = a >= low - 0.01 && b <= high + 0.01
            val around = if (solidBand) emptyList() else crossing
                .filter { it.base <= a + 0.01 && it.top >= b - 0.01 }.map { it.footprint }
            Triple(a, b, around + beams.filter { it.base <= a + 0.01 && it.top >= b - 0.01 }.map { it.footprint })
        }
        if (bands.all { it.third.isEmpty() }) {
            pieces.forEach { solid(it, { bottom }, { top }, triangles, edges) }
            return
        }
        // Las aristas salen del volumen entero, sin rayas entre franjas.
        val outline = ArrayList<BimPoint3>()
        pieces.forEach { solid(it, { bottom }, { top }, ArrayList(), outline) }
        // Sobre la capa resistente no hay borde donde el acabado rodea un pilar o un muro.
        edges += BimEdgeClip.outside(outline, bands.filter { it.first >= high - 0.01 })
        for ((a, b, around) in bands) {
            for (piece in BimRoomGeometry.minus(ring, cuts + around)) {
                solid(piece, { a }, { b }, triangles, ArrayList())
            }
        }
    }

    /**
     * Cuñas de hormigón de pendientes sobre la cota [from] del sumidero, paño a
     * paño; no pisan huecos, pilares que las cruzan ni las cazoletas.
     */
    private fun slopes(
        document: BimDocument, level: BimLevel, roof: BimRoof, falls: BimFallPlan,
        within: List<List<BimPoint2>>, cuts: List<List<BimPoint2>>, from: Double,
        columns: List<BimStoreys.ColumnSpan>, triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        val crossing = columns.filter { it.base < from - 1.0 && it.top > from + 1.0 }.map { it.footprint }
        val cages = document.elements().filterIsInstance<BimDrainage>()
            .filter { it.part == BimDrainPart.DRAIN && it.levelId == level.id }
            .map { BimDrainageGeometry.circle(it.location, it.diameterMm + BimDrainageGeometry.CAGE_GAP_MM) }
        for (face in falls.faces) {
            for (inside in within) {
                for (part in BimRoomGeometry.common(inside, face.ring)) {
                    for (rings in BimRoomGeometry.minus(part, cuts + crossing + cages)) {
                        solid(rings, { from }, { from + face.heightAt(it) }, triangles, edges)
                    }
                }
            }
        }
    }

    private fun isCorner(a: BimPoint2, b: BimPoint2, c: BimPoint2): Boolean {
        val cross = (b.xMm - a.xMm) * (c.yMm - b.yMm) - (b.yMm - a.yMm) * (c.xMm - b.xMm)
        return abs(cross) > 1e-3 * a.distanceTo(b) * b.distanceTo(c)
    }

    /** Recorta un polígono al semiplano donde [inside] no es negativo. */
    private fun clip(polygon: List<BimPoint2>, inside: (BimPoint2) -> Double): List<BimPoint2> {
        val result = ArrayList<BimPoint2>()
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            val da = inside(a)
            val db = inside(b)
            if (da >= 0.0) result += a
            if ((da > 0.0 && db < 0.0) || (da < 0.0 && db > 0.0)) {
                val t = da / (da - db)
                result += BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
            }
        }
        return result
    }

    /** Prisma entre dos alturas sobre un polígono convexo en sentido antihorario. */
    private fun prism(polygon: List<BimPoint2>, bottom: Double, top: Double): List<BimPoint3> {
        fun low(p: BimPoint2) = BimPoint3(p.xMm, p.yMm, bottom)
        fun high(p: BimPoint2) = BimPoint3(p.xMm, p.yMm, top)
        val result = ArrayList<BimPoint3>()
        for (i in 1 until polygon.size - 1) {
            result += listOf(high(polygon[0]), high(polygon[i]), high(polygon[i + 1]))
            result += listOf(low(polygon[0]), low(polygon[i + 1]), low(polygon[i]))
        }
        for (i in polygon.indices) {
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            result += listOf(low(a), low(b), high(b), low(a), high(b), high(a))
        }
        return result
    }
}
