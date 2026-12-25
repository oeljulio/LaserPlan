package com.personal.laserplan.geometry.bim

import java.util.Collections

/**
 * Identidad topológica derivada, separada de la posición geométrica.
 *
 * Las claves se construyen exclusivamente desde procedencia semántica estable;
 * nunca desde coordenadas, redondeos, tolerancias ni hashes espaciales.
 */
@JvmInline
value class Bim3VertexId(val value: String)

/** Identidad derivada de una arista, ligada a [Bim3TopologyScope]. */
@JvmInline
value class Bim3EdgeId(val value: String)

/** Identidad derivada de una cara, ligada a [Bim3TopologyScope]. */
@JvmInline
value class Bim3FaceId(val value: String)

/** Ámbito que impide reutilizar identidades entre documentos/revisiones/algoritmos. */
data class Bim3TopologyScope(
    val documentId: BimDocumentId,
    val sourceRevision: Long,
    val algorithmVersion: Int,
    /** Distingue cuerpos de una misma derivación: cuerpos distintos no comparten IDs. */
    val bodyKey: String = ""
) {
    init {
        require(sourceRevision >= 0)
        require(algorithmVersion > 0)
    }

    internal fun identity(provenanceKey: String): String =
        "bim3:${documentId.value.length}:${documentId.value}:$sourceRevision:$algorithmVersion:" +
            "${bodyKey.length}:$bodyKey:${provenanceKey.length}:$provenanceKey"
}

private fun topologyKey(kind: String, vararg parts: String): String = buildString {
    append(kind)
    parts.forEach { part -> append('|').append(part.length).append(':').append(part) }
}

/** Procedencia semántica de un vértice; ninguna variante contiene coordenadas. */
sealed interface Bim3VertexProvenance {
    val stableKey: String

    /** Vértice originado en un nodo BIM, por lado de perfil y frontera Z. */
    data class SourceNode(
        val nodeId: String,
        val zBoundaryKey: String,
        val profileSideKey: String
    ) : Bim3VertexProvenance {
        override val stableKey = topologyKey("node", nodeId, zBoundaryKey, profileSideKey)
    }

    /** Intersección de dos features en orden canónico en una frontera Z. */
    data class SourceFeatureIntersection(
        val firstFeatureKey: String,
        val secondFeatureKey: String,
        val zBoundaryKey: String
    ) : Bim3VertexProvenance {
        init { require(firstFeatureKey < secondFeatureKey) }
        override val stableKey = topologyKey("intersection", firstFeatureKey, secondFeatureKey, zBoundaryKey)
    }

    /**
     * Intersección planar de dos o más features fuente en una frontera Z.
     * Las claves deben ser únicas y estar ordenadas para que un mismo cruce
     * multiway produzca una identidad determinista sin depender del orden JTS.
     */
    class PlanarJunction(
        featureKeys: List<String>,
        val zBoundaryKey: String
    ) : Bim3VertexProvenance {
        /** Copia defensiva no modificable: stableKey y datos públicos nunca divergen. */
        val featureKeys: List<String> = Collections.unmodifiableList(ArrayList(featureKeys))

        init {
            require(this.featureKeys.size >= 2)
            require(this.featureKeys.all { it.isNotBlank() })
            require(this.featureKeys == this.featureKeys.distinct().sorted())
            require(zBoundaryKey.isNotBlank())
        }

        override val stableKey = topologyKey(
            "planar-junction",
            *(this.featureKeys + zBoundaryKey).toTypedArray()
        )

        override fun equals(other: Any?): Boolean =
            other is PlanarJunction &&
                featureKeys == other.featureKeys &&
                zBoundaryKey == other.zBoundaryKey

        override fun hashCode(): Int = 31 * featureKeys.hashCode() + zBoundaryKey.hashCode()

        override fun toString(): String =
            "PlanarJunction(featureKeys=$featureKeys, zBoundaryKey=$zBoundaryKey)"
    }

    /** Vértice de una sola feature en una frontera Z. */
    data class BandBoundary(
        val featureKey: String,
        val zBoundaryKey: String
    ) : Bim3VertexProvenance {
        override val stableKey = topologyKey("band", featureKey, zBoundaryKey)
    }

    /** Vértice creado por una operación explícita identificada. */
    data class Operation(
        val operationId: String,
        val localOrdinal: Int
    ) : Bim3VertexProvenance {
        init { require(localOrdinal >= 0) }
        override val stableKey = topologyKey("operation-vertex", operationId, localOrdinal.toString())
    }
}

/** Procedencia semántica de una arista derivada. */
sealed interface Bim3EdgeProvenance {
    val stableKey: String

    /** Tramo de contorno de una feature fuente. */
    data class SourceBoundary(
        val featureKey: String,
        val boundaryKey: String,
        val segmentOrdinal: Int
    ) : Bim3EdgeProvenance {
        init { require(segmentOrdinal >= 0) }
        override val stableKey = topologyKey("boundary", featureKey, boundaryKey, segmentOrdinal.toString())
    }

    /** Hija ordinal de una arista subdividida explícitamente. */
    data class Subdivision(
        val parentEdgeId: Bim3EdgeId,
        val childOrdinal: Int
    ) : Bim3EdgeProvenance {
        init { require(childOrdinal >= 0) }
        override val stableKey = topologyKey("subedge", parentEdgeId.value, childOrdinal.toString())
    }

    /** Arista del arreglo, por features, frontera Z y par canónico de vértices. */
    class DerivedBoundary(
        featureKeys: List<String>,
        val boundaryKey: String,
        val firstVertexId: String,
        val secondVertexId: String
    ) : Bim3EdgeProvenance {
        val featureKeys: List<String> = Collections.unmodifiableList(ArrayList(featureKeys))

        init {
            require(this.featureKeys.isNotEmpty() && this.featureKeys.all { it.isNotBlank() })
            require(this.featureKeys == this.featureKeys.distinct().sorted())
            require(boundaryKey.isNotBlank())
            require(firstVertexId.isNotBlank() && secondVertexId.isNotBlank())
            require(firstVertexId < secondVertexId)
        }

        override val stableKey = topologyKey(
            "derived-boundary",
            *(this.featureKeys + boundaryKey + firstVertexId + secondVertexId).toTypedArray()
        )

        override fun equals(other: Any?): Boolean =
            other is DerivedBoundary && featureKeys == other.featureKeys &&
                boundaryKey == other.boundaryKey && firstVertexId == other.firstVertexId &&
                secondVertexId == other.secondVertexId

        override fun hashCode(): Int =
            (((featureKeys.hashCode() * 31 + boundaryKey.hashCode()) * 31 +
                firstVertexId.hashCode()) * 31 + secondVertexId.hashCode())
    }

    /** Arista creada por una operación explícita identificada. */
    data class Operation(
        val operationId: String,
        val localOrdinal: Int
    ) : Bim3EdgeProvenance {
        init { require(localOrdinal >= 0) }
        override val stableKey = topologyKey("operation-edge", operationId, localOrdinal.toString())
    }
}

/** Vértice registrado: identidad, posición y procedencia. */
data class Bim3VertexRecord(
    val id: Bim3VertexId,
    val point: Bim3Point3,
    val provenance: Bim3VertexProvenance
)

/** Arista registrada entre dos vértices distintos. */
data class Bim3EdgeRecord(
    val id: Bim3EdgeId,
    val startVertexId: Bim3VertexId,
    val endVertexId: Bim3VertexId,
    val provenance: Bim3EdgeProvenance
) {
    init { require(startVertexId != endVertexId) }
}

/** Uso orientado de una arista: true sigue start→end; false sigue end→start. */
data class Bim3OrientedEdgeUse(
    val edgeId: Bim3EdgeId,
    val forward: Boolean
)

/** Bucle cerrado de al menos tres usos orientados. */
data class Bim3TopologicalLoop(val uses: List<Bim3OrientedEdgeUse>) {
    init { require(uses.size >= 3) }
}

/** Cara registrada: bucle exterior y anillos interiores. */
data class Bim3TopologicalFace(
    val id: Bim3FaceId,
    val kind: Bim3SolidFaceKind,
    val loops: List<Bim3TopologicalLoop>
) {
    init { require(loops.isNotEmpty()) }
}

/**
 * Registro canónico de identidades de una derivación.
 *
 * La igualdad de coordenadas nunca busca ni fusiona registros. Compartir un
 * vértice/arista exige reutilizar explícitamente su identidad/procedencia.
 */
class Bim3TopologyRegistry(val scope: Bim3TopologyScope) {
    private val vertices = LinkedHashMap<Bim3VertexId, Bim3VertexRecord>()
    private val edges = LinkedHashMap<Bim3EdgeId, Bim3EdgeRecord>()
    private val faces = LinkedHashMap<Bim3FaceId, Bim3TopologicalFace>()

    /** Registra o reutiliza un vértice por procedencia; rechaza reutilizarla con otra posición. */
    fun registerVertex(
        provenance: Bim3VertexProvenance,
        point: Bim3Point3
    ): Bim3VertexRecord {
        val id = Bim3VertexId(scope.identity("vertex:${provenance.stableKey}"))
        val candidate = Bim3VertexRecord(id, point, provenance)
        val previous = vertices[id]
        require(previous == null || previous == candidate) {
            "La identidad de vértice $id se reutilizó con otra posición o procedencia."
        }
        vertices.putIfAbsent(id, candidate)
        return candidate
    }

    /** Registra o reutiliza una arista entre vértices ya registrados. */
    fun registerEdge(
        provenance: Bim3EdgeProvenance,
        startVertexId: Bim3VertexId,
        endVertexId: Bim3VertexId
    ): Bim3EdgeRecord {
        require(startVertexId != endVertexId) { "Una arista no puede tener extremos idénticos." }
        require(startVertexId in vertices && endVertexId in vertices) {
            "Los extremos de una arista deben estar registrados."
        }
        val id = Bim3EdgeId(scope.identity("edge:${provenance.stableKey}"))
        val candidate = Bim3EdgeRecord(id, startVertexId, endVertexId, provenance)
        val previous = edges[id]
        require(previous == null || previous == candidate) {
            "La identidad de arista $id se reutilizó con extremos o procedencia diferentes."
        }
        edges.putIfAbsent(id, candidate)
        return candidate
    }

    /** Registra una cara solo si todos sus bucles cierran por identidad de vértice. */
    fun registerFace(face: Bim3TopologicalFace) {
        require(face.loops.all(::isClosedLoop)) {
            "Los usos orientados de la cara ${face.id.value} no forman bucles cerrados."
        }
        val previous = faces[face.id]
        require(previous == null || previous == face) {
            "La identidad de cara ${face.id.value} ya está asociada a otra definición."
        }
        faces.putIfAbsent(face.id, face)
    }

    /**
     * Subdivide explícitamente una arista y propaga la sustitución a todas las
     * caras incidentes. La lista interior ya debe venir ordenada geométricamente
     * por el constructor; este registro no ordena ni busca puntos por coordenadas.
     */
    fun subdivideEdge(
        edgeId: Bim3EdgeId,
        orderedInteriorVertexIds: List<Bim3VertexId>
    ): List<Bim3EdgeRecord> {
        val parent = requireNotNull(edges[edgeId]) { "Arista desconocida: ${edgeId.value}" }
        require(orderedInteriorVertexIds.distinct().size == orderedInteriorVertexIds.size)
        require(orderedInteriorVertexIds.all { it in vertices })
        require(orderedInteriorVertexIds.none {
            it == parent.startVertexId || it == parent.endVertexId
        })

        // Validación exacta sobre las posiciones; no altera identidad ni fusiona
        // vértices coincidentes.
        val chainIds = listOf(parent.startVertexId) + orderedInteriorVertexIds + parent.endVertexId
        val scaled = Bim3ExactGeometry.scaled(chainIds.map { vertices.getValue(it).point })
        val start = scaled.first()
        val direction = scaled.last() - start
        val lengthSquared = direction.dot(direction)
        require(lengthSquared.signum() > 0) { "La arista padre tiene longitud nula." }
        var previousProjection = java.math.BigInteger.ZERO
        for (point in scaled.drop(1).dropLast(1)) {
            val offset = point - start
            require(direction.cross(offset).isZero()) {
                "El vértice de subdivisión no pertenece exactamente a la arista padre."
            }
            val projection = offset.dot(direction)
            require(projection > previousProjection && projection < lengthSquared) {
                "Los vértices de subdivisión deben estar estrictamente ordenados dentro de la arista."
            }
            previousProjection = projection
        }

        // Preparar y validar toda la sustitución antes de modificar el registro.
        val chain = listOf(parent.startVertexId) + orderedInteriorVertexIds + parent.endVertexId
        val children = chain.zipWithNext().mapIndexed { index, (childStart, childEnd) ->
            val provenance = Bim3EdgeProvenance.Subdivision(edgeId, index)
            val id = Bim3EdgeId(scope.identity("edge:${provenance.stableKey}"))
            val candidate = Bim3EdgeRecord(id, childStart, childEnd, provenance)
            val previous = edges[id]
            require(previous == null || previous == candidate) {
                "La identidad de subarista ${id.value} ya tiene otra definición."
            }
            candidate
        }
        require(children.size >= 2)

        val rewritten = faces.mapValues { (_, face) ->
            face.copy(loops = face.loops.map { loop ->
                val uses = loop.uses.flatMap { use ->
                    if (use.edgeId != edgeId) listOf(use)
                    else if (use.forward) {
                        children.map { Bim3OrientedEdgeUse(it.id, true) }
                    } else {
                        children.asReversed().map { Bim3OrientedEdgeUse(it.id, false) }
                    }
                }
                Bim3TopologicalLoop(uses)
            })
        }
        val candidateEdges = edges.toMutableMap().apply {
            remove(edgeId)
            children.forEach { child ->
                val previous = putIfAbsent(child.id, child)
                require(previous == null || previous == child) {
                    "Conflicto al preparar la identidad de subarista ${child.id.value}."
                }
            }
        }
        require(rewritten.values.all { face ->
            face.loops.all { loop -> isClosedLoop(loop, candidateEdges) }
        }) {
            "La subdivisión no preservó el cierre de todas las caras incidentes."
        }

        // Commit interno atómico: no hay operaciones susceptibles de fallar después
        // de sustituir las tablas ya validadas.
        edges.clear()
        edges.putAll(candidateEdges)
        faces.clear()
        faces.putAll(rewritten)
        return children
    }

    /** Incidencia manifold: cada arista tiene exactamente dos usos opuestos. */
    fun hasClosedOrientedEdgeIncidence(): Boolean {
        if (faces.isEmpty()) return false
        val uses = HashMap<Bim3EdgeId, MutableList<Boolean>>()
        for (face in faces.values) for (loop in face.loops) for (use in loop.uses) {
            if (use.edgeId !in edges) return false
            uses.getOrPut(use.edgeId) { ArrayList() } += use.forward
        }
        return uses.isNotEmpty() && uses.keys == edges.keys &&
            uses.values.all { directions ->
                directions.size == 2 && directions[0] != directions[1]
            }
    }

    /** Cada enlace de vértice debe ser un único ciclo conectado, usando IDs y multiplicidad. */
    fun hasSingleCycleVertexLinks(): Boolean {
        val links = HashMap<Bim3VertexId, MutableMap<Bim3VertexId, MutableList<Bim3VertexId>>>()
        for (face in faces.values) for (loop in face.loops) {
            val verticesInLoop = loop.uses.map { use ->
                val edge = edges[use.edgeId] ?: return false
                if (use.forward) edge.startVertexId else edge.endVertexId
            }
            if (verticesInLoop.distinct().size != verticesInLoop.size) return false
            for (index in verticesInLoop.indices) {
                val vertex = verticesInLoop[index]
                val previous = verticesInLoop[(index - 1 + verticesInLoop.size) % verticesInLoop.size]
                val next = verticesInLoop[(index + 1) % verticesInLoop.size]
                if (previous == next || previous == vertex || next == vertex) return false
                val graph = links.getOrPut(vertex) { HashMap() }
                graph.getOrPut(previous) { ArrayList() }.add(next)
                graph.getOrPut(next) { ArrayList() }.add(previous)
            }
        }
        if (links.isEmpty() || links.keys != vertices.keys) return false
        return links.values.all { graph ->
            if (graph.size < 3 || graph.values.any { it.size != 2 }) {
                false
            } else {
                val visited = HashSet<Bim3VertexId>()
                val queue = ArrayDeque<Bim3VertexId>()
                queue.add(graph.keys.first())
                while (queue.isNotEmpty()) {
                    val current = queue.removeFirst()
                    if (visited.add(current)) graph[current].orEmpty().forEach(queue::addLast)
                }
                visited.size == graph.size
            }
        }
    }

    /**
     * Indica si hay IDs distintos en una misma posición exacta. Es un contacto sin
     * relación topológica: se diagnostica y nunca se suelda (-0.0 equivale a 0.0).
     */
    fun hasUnsharedCoincidentVertices(): Boolean {
        fun canonical(value: Double) = if (value == 0.0) 0.0 else value
        val positions = HashSet<Pair<Bim3ExactPoint, Double>>()
        return vertices.values.any { !positions.add(it.point.exactXY to canonical(it.point.zMm)) }
    }

    /** Vértice por identidad, o null. */
    fun vertex(id: Bim3VertexId): Bim3VertexRecord? = vertices[id]
    /** Arista por identidad, o null. */
    fun edge(id: Bim3EdgeId): Bim3EdgeRecord? = edges[id]
    /** Copia de las caras en orden de registro. */
    fun faces(): List<Bim3TopologicalFace> = faces.values.toList()
    /** Copia de los vértices en orden de registro. */
    fun vertices(): List<Bim3VertexRecord> = vertices.values.toList()
    /** Copia de las aristas en orden de registro. */
    fun edges(): List<Bim3EdgeRecord> = edges.values.toList()

    private fun isClosedLoop(
        loop: Bim3TopologicalLoop,
        edgeTable: Map<Bim3EdgeId, Bim3EdgeRecord> = edges
    ): Boolean {
        if (loop.uses.size < 3) return false
        val directed = loop.uses.map { use ->
            val edge = edgeTable[use.edgeId] ?: return false
            if (use.forward) edge.startVertexId to edge.endVertexId
            else edge.endVertexId to edge.startVertexId
        }
        return directed.indices.all { index ->
            directed[index].second == directed[(index + 1) % directed.size].first
        }
    }
}
