package com.personal.laserplan.geometry.bim

import java.util.Collections
import java.util.UUID
import kotlin.math.hypot

/**
 * Punto XY del documento BIM. Todas las coordenadas se expresan en milímetros
 * respecto al marco local del documento y deben ser finitas.
 */
data class BimPoint2(val xMm: Double, val yMm: Double) {
    init {
        require(xMm.isFinite() && yMm.isFinite()) {
            "Las coordenadas BIM deben ser finitas."
        }
    }

    fun distanceTo(other: BimPoint2): Double = hypot(xMm - other.xMm, yMm - other.yMm)
}

@JvmInline
value class BimVertexId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimVertexId(UUID.randomUUID().toString()) }
}

@JvmInline
value class BimWallId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { fun generate() = BimWallId(UUID.randomUUID().toString()) }
}

@JvmInline
value class BimLevelId(val value: String) {
    init { require(value.isNotBlank()) }
    companion object { val DEFAULT = BimLevelId("level-0") }
}

/** Nivel BIM con elevación absoluta respecto al origen vertical del documento. */
data class BimLevel(
    val id: BimLevelId,
    val name: String,
    val elevationMm: Double
) {
    init {
        require(name.isNotBlank()) { "El nombre del nivel no puede estar vacío." }
        require(elevationMm.isFinite()) { "La elevación del nivel debe ser finita." }
    }
}

/**
 * Vértice topológico del documento. La conectividad se expresa por identidad;
 * dos coordenadas próximas no se fusionan automáticamente.
 */
data class BimVertex(val id: BimVertexId, val position: BimPoint2)

/**
 * Muro vertical nativo del modelo BIM.
 *
 * El eje XY se define mediante referencias a vértices compartibles. El espesor
 * se mide perpendicularmente al eje; la altura y el desfase son verticales.
 * zBase se deriva de la elevación del nivel más baseOffsetMm.
 */
data class BimWall(
    val id: BimWallId,
    val startVertexId: BimVertexId,
    val endVertexId: BimVertexId,
    val levelId: BimLevelId,
    val baseOffsetMm: Double,
    val thicknessMm: Double,
    val heightMm: Double
) {
    init {
        require(startVertexId != endVertexId) { "Un muro necesita dos vértices distintos." }
        require(baseOffsetMm.isFinite()) { "El desfase de base debe ser finito." }
        require(thicknessMm.isFinite() && thicknessMm > 0.0) {
            "El espesor debe ser positivo y finito."
        }
        require(heightMm.isFinite() && heightMm > 0.0) {
            "La altura debe ser positiva y finita."
        }
    }
}

/** Parámetros editables del muro en la primera entrega del editor BIM. */
data class BimWallProperties(
    val lengthMm: Double,
    val thicknessMm: Double,
    val heightMm: Double
)

/** Resultado de creación que devuelve el nuevo documento y la identidad creada. */
data class BimWallCreation(val document: BimDocument, val wallId: BimWallId)

/**
 * Documento BIM inmutable de una revisión.
 *
 * Esta primera rebanada soporta niveles, vértices y muros verticales. No
 * implementa todavía persistencia nativa, huecos, encuentros ni derivaciones
 * 3D. Cada comando crea y valida un documento nuevo; el original no se muta.
 */
class BimDocument private constructor(
    val revision: Long,
    levels: Map<BimLevelId, BimLevel>,
    vertices: Map<BimVertexId, BimVertex>,
    walls: Map<BimWallId, BimWall>
) {
    private val levelStore: Map<BimLevelId, BimLevel> =
        Collections.unmodifiableMap(LinkedHashMap(levels))
    private val vertexStore: Map<BimVertexId, BimVertex> =
        Collections.unmodifiableMap(LinkedHashMap(vertices))
    private val wallStore: Map<BimWallId, BimWall> =
        Collections.unmodifiableMap(LinkedHashMap(walls))

    init {
        require(revision >= 0L)
        validateDocument()
    }

    fun levels(): List<BimLevel> = levelStore.values.toList()
    fun vertices(): List<BimVertex> = vertexStore.values.toList()
    fun walls(): List<BimWall> = wallStore.values.toList()
    fun wall(id: BimWallId): BimWall? = wallStore[id]
    fun vertex(id: BimVertexId): BimVertex? = vertexStore[id]
    fun level(id: BimLevelId): BimLevel? = levelStore[id]

    fun wallLengthMm(id: BimWallId): Double {
        val wall = wallStore[id] ?: throw BimModelException("No existe el muro ${id.value}.")
        return endpoints(wall).let { (start, end) -> start.distanceTo(end) }
    }

    /**
     * Devuelve el contorno rectangular planimétrico derivado del eje y espesor.
     * Es una proyección de lectura; no se almacena como geometría independiente.
     */
    fun wallFootprint(id: BimWallId): List<BimPoint2> {
        val wall = wallStore[id] ?: throw BimModelException("No existe el muro ${id.value}.")
        val (start, end) = endpoints(wall)
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val length = hypot(dx, dy)
        if (!length.isFinite() || length <= 0.0) {
            throw BimModelException("El eje del muro no tiene longitud válida.")
        }
        val nx = -dy / length * wall.thicknessMm / 2.0
        val ny = dx / length * wall.thicknessMm / 2.0
        return listOf(
            BimPoint2(start.xMm + nx, start.yMm + ny),
            BimPoint2(end.xMm + nx, end.yMm + ny),
            BimPoint2(end.xMm - nx, end.yMm - ny),
            BimPoint2(start.xMm - nx, start.yMm - ny)
        )
    }

    /**
     * Crea un muro aislado sin inferir uniones por proximidad. Los dos vértices
     * reciben identidades nuevas; una unión futura debe compartir IDs explícitos.
     */
    fun createWall(
        start: BimPoint2,
        end: BimPoint2,
        thicknessMm: Double = DEFAULT_WALL_THICKNESS_MM,
        heightMm: Double = DEFAULT_WALL_HEIGHT_MM,
        baseOffsetMm: Double = 0.0,
        levelId: BimLevelId = BimLevelId.DEFAULT
    ): BimWallCreation = createWallInternal(
        startVertex = BimVertex(BimVertexId.generate(), start),
        end = end,
        thicknessMm = thicknessMm,
        heightMm = heightMm,
        baseOffsetMm = baseOffsetMm,
        levelId = levelId
    )

    /**
     * Crea un muro reutilizando exactamente un vértice existente. No aplica
     * tolerancia ni busca coincidencias geométricas por proximidad.
     */
    fun createWallFromVertex(
        startVertexId: BimVertexId,
        end: BimPoint2,
        thicknessMm: Double = DEFAULT_WALL_THICKNESS_MM,
        heightMm: Double = DEFAULT_WALL_HEIGHT_MM,
        baseOffsetMm: Double = 0.0,
        levelId: BimLevelId = BimLevelId.DEFAULT
    ): BimWallCreation {
        val existing = vertexStore[startVertexId]
            ?: throw BimModelException("No existe el vértice indicado.")
        return createWallInternal(
            startVertex = existing,
            end = end,
            thicknessMm = thicknessMm,
            heightMm = heightMm,
            baseOffsetMm = baseOffsetMm,
            levelId = levelId
        )
    }

    private fun createWallInternal(
        startVertex: BimVertex,
        end: BimPoint2,
        thicknessMm: Double,
        heightMm: Double,
        baseOffsetMm: Double,
        levelId: BimLevelId
    ): BimWallCreation {
        if (levelId !in levelStore) throw BimModelException("El nivel indicado no existe.")
        validatePositive(thicknessMm, "El espesor")
        validatePositive(heightMm, "La altura")
        if (!baseOffsetMm.isFinite()) throw BimModelException("El desfase de base debe ser finito.")
        val length = startVertex.position.distanceTo(end)
        if (!length.isFinite() || length <= 0.0) {
            throw BimModelException("La longitud del muro debe ser positiva y finita.")
        }

        val endVertex = BimVertex(BimVertexId.generate(), end)
        val wall = BimWall(
            id = BimWallId.generate(),
            startVertexId = startVertex.id,
            endVertexId = endVertex.id,
            levelId = levelId,
            baseOffsetMm = baseOffsetMm,
            thicknessMm = thicknessMm,
            heightMm = heightMm
        )
        val next = BimDocument(
            revision = nextRevision(),
            levels = levelStore,
            vertices = vertexStore + (startVertex.id to startVertex) + (endVertex.id to endVertex),
            walls = wallStore + (wall.id to wall)
        )
        return BimWallCreation(next, wall.id)
    }

    /**
     * Cambia longitud, espesor y altura de un muro como una única revisión.
     * La longitud conserva la dirección del eje desde el vértice inicial.
     * Si el vértice final está compartido, el cambio de longitud se rechaza para
     * no desplazar silenciosamente otros elementos conectados.
     */
    fun updateWall(id: BimWallId, properties: BimWallProperties): BimDocument {
        val wall = wallStore[id] ?: throw BimModelException("No existe el muro ${id.value}.")
        validatePositive(properties.lengthMm, "La longitud")
        validatePositive(properties.thicknessMm, "El espesor")
        validatePositive(properties.heightMm, "La altura")

        val start = vertexStore[wall.startVertexId]?.position
            ?: throw BimModelException("Falta el vértice inicial del muro.")
        val currentEnd = vertexStore[wall.endVertexId]?.position
            ?: throw BimModelException("Falta el vértice final del muro.")
        val currentLength = start.distanceTo(currentEnd)
        if (!currentLength.isFinite() || currentLength <= 0.0) {
            throw BimModelException("El eje actual del muro no es válido.")
        }

        val newEnd = if (properties.lengthMm == currentLength) {
            currentEnd
        } else {
            val shared = wallStore.values.any {
                it.id != wall.id &&
                    (it.startVertexId == wall.endVertexId || it.endVertexId == wall.endVertexId)
            }
            if (shared) {
                throw BimModelException(
                    "No se puede cambiar la longitud: el vértice final está compartido."
                )
            }
            val ratio = properties.lengthMm / currentLength
            val newX = start.xMm + (currentEnd.xMm - start.xMm) * ratio
            val newY = start.yMm + (currentEnd.yMm - start.yMm) * ratio
            if (!newX.isFinite() || !newY.isFinite()) {
                throw BimModelException("La nueva posición del extremo excede el dominio numérico.")
            }
            BimPoint2(newX, newY)
        }

        val updatedWall = wall.copy(
            thicknessMm = properties.thicknessMm,
            heightMm = properties.heightMm
        )
        val updatedVertices = if (newEnd == currentEnd) {
            vertexStore
        } else {
            vertexStore + (wall.endVertexId to BimVertex(wall.endVertexId, newEnd))
        }
        return BimDocument(
            revision = nextRevision(),
            levels = levelStore,
            vertices = updatedVertices,
            walls = wallStore + (wall.id to updatedWall)
        )
    }

    private fun endpoints(wall: BimWall): Pair<BimPoint2, BimPoint2> {
        val start = vertexStore[wall.startVertexId]?.position
            ?: throw BimModelException("Falta el vértice inicial del muro.")
        val end = vertexStore[wall.endVertexId]?.position
            ?: throw BimModelException("Falta el vértice final del muro.")
        return start to end
    }

    private fun nextRevision(): Long {
        if (revision == Long.MAX_VALUE) throw BimModelException("Se agotó el contador de revisiones.")
        return revision + 1L
    }

    private fun validateDocument() {
        for (wall in wallStore.values) {
            if (wall.levelId !in levelStore) throw BimModelException("Un muro referencia un nivel inexistente.")
            val (start, end) = endpoints(wall)
            val length = start.distanceTo(end)
            if (!length.isFinite() || length <= 0.0) {
                throw BimModelException("Un muro tiene un eje degenerado.")
            }
        }

        if (wallStore.isEmpty()) return
        val footprints = wallStore.keys.flatMap(::wallFootprint)
        val minX = footprints.minOf { it.xMm }
        val maxX = footprints.maxOf { it.xMm }
        val minY = footprints.minOf { it.yMm }
        val maxY = footprints.maxOf { it.yMm }
        if (minX < MIN_LOCAL_XY_MM || maxX > MAX_LOCAL_XY_MM ||
            minY < MIN_LOCAL_XY_MM || maxY > MAX_LOCAL_XY_MM
        ) {
            throw BimModelException("La geometría excede el dominio local X/Y aprobado.")
        }
        if (maxX - minX > MAX_HORIZONTAL_SPAN_MM ||
            maxY - minY > MAX_HORIZONTAL_SPAN_MM
        ) {
            throw BimModelException("La extensión horizontal excede el dominio aprobado.")
        }

        val verticalRanges = wallStore.values.map { wall ->
            val level = levelStore.getValue(wall.levelId)
            val zBase = level.elevationMm + wall.baseOffsetMm
            val zTop = zBase + wall.heightMm
            if (!zBase.isFinite() || !zTop.isFinite() ||
                zBase < MIN_Z_MM || zBase > MAX_Z_MM ||
                zTop < MIN_Z_MM || zTop > MAX_Z_MM
            ) {
                throw BimModelException("Un muro excede el dominio vertical Z aprobado.")
            }
            zBase to zTop
        }
        val minZ = verticalRanges.minOf { it.first }
        val maxZ = verticalRanges.maxOf { it.second }
        if (maxZ - minZ > MAX_VERTICAL_SPAN_MM) {
            throw BimModelException("La extensión vertical excede el dominio aprobado.")
        }
    }

    private fun validatePositive(value: Double, label: String) {
        if (!value.isFinite() || value <= 0.0) {
            throw BimModelException("$label debe ser positivo y finito.")
        }
    }

    companion object {
        const val MIN_LOCAL_XY_MM = -2_000_000.0
        const val MAX_LOCAL_XY_MM = 2_000_000.0
        const val MAX_HORIZONTAL_SPAN_MM = 2_000_000.0
        const val MIN_Z_MM = -100_000.0
        const val MAX_Z_MM = 500_000.0
        const val MAX_VERTICAL_SPAN_MM = 600_000.0
        const val DEFAULT_WALL_THICKNESS_MM = 150.0
        const val DEFAULT_WALL_HEIGHT_MM = 2_700.0

        /**
         * Reconstruye un documento desde sus datos persistidos.
         *
         * Valida todas las referencias e invariantes mediante el mismo constructor
         * que utilizan los comandos; nunca acepta geometría derivada persistida.
         */
        fun restore(
            revision: Long,
            levels: List<BimLevel>,
            vertices: List<BimVertex>,
            walls: List<BimWall>
        ): BimDocument {
            fun <K, V> uniqueMap(items: List<V>, key: (V) -> K, label: String): Map<K, V> {
                val result = LinkedHashMap<K, V>()
                items.forEach { item ->
                    val id = key(item)
                    if (result.put(id, item) != null) {
                        throw BimModelException("Identificador duplicado en $label: $id.")
                    }
                }
                return result
            }
            return try {
                BimDocument(
                    revision = revision,
                    levels = uniqueMap(levels, BimLevel::id, "niveles"),
                    vertices = uniqueMap(vertices, BimVertex::id, "vértices"),
                    walls = uniqueMap(walls, BimWall::id, "muros")
                )
            } catch (error: BimModelException) {
                throw error
            } catch (error: IllegalArgumentException) {
                throw BimModelException(error.message ?: "Documento BIM inválido.")
            }
        }

        /** Documento nuevo con un nivel base vacío. */
        fun empty(): BimDocument {
            val level = BimLevel(BimLevelId.DEFAULT, "Nivel 0", 0.0)
            return BimDocument(
                revision = 0L,
                levels = mapOf(level.id to level),
                vertices = emptyMap(),
                walls = emptyMap()
            )
        }
    }
}

/** Error de dominio para comandos BIM rechazados sin modificar la revisión origen. */
class BimModelException(message: String) : IllegalArgumentException(message)
