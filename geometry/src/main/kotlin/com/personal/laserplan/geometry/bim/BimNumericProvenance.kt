package com.personal.laserplan.geometry.bim

import java.math.BigDecimal
import java.util.Collections

/** Fuente declarada del valor numérico original. */
enum class BimNumericOrigin { MANUAL, IMPORT, BLE, MIGRATED_UNKNOWN }

/**
 * Metadatos de origen de un parámetro fuente. No almacena el valor BIM efectivo:
 * sourceDecimal conserva únicamente el literal decimal recibido en origen.
 */
data class BimParameterProvenance(
    val elementId: String,
    val parameterId: String,
    val origin: BimNumericOrigin,
    val sourceDecimal: String?,
    val resolutionMm: Double? = null,
    val accuracyMm: Double? = null
) {
    init {
        require(elementId.isNotBlank()) { "elementId no puede estar vacío." }
        require(parameterId.isNotBlank()) { "parameterId no puede estar vacío." }
        require(sourceDecimal == null || sourceDecimal.isNotBlank()) { "sourceDecimal no puede estar vacío." }
        require(resolutionMm == null || resolutionMm.isFinite() && resolutionMm > 0.0) {
            "La resolución debe ser positiva y finita."
        }
        require(accuracyMm == null || accuracyMm.isFinite() && accuracyMm > 0.0) {
            "La exactitud debe ser positiva y finita."
        }
        require(origin == BimNumericOrigin.MIGRATED_UNKNOWN || sourceDecimal != null) {
            "Un origen conocido requiere el decimal original."
        }
        require(origin != BimNumericOrigin.MIGRATED_UNKNOWN ||
            (sourceDecimal == null && resolutionMm == null && accuracyMm == null)) {
            "La procedencia histórica desconocida no puede inventar metadatos."
        }
        if (sourceDecimal != null) {
            val parsed = BigDecimal(sourceDecimal)
            require(parsed.toDouble().isFinite()) { "El decimal de origen debe ser finito." }
        }
    }
}

/** Identificadores estables de parámetros fuente nativos; no son etiquetas de UI. */
object BimNumericParameterIds {
    const val LEVEL_ELEVATION = "level.elevationMm"
    const val LEVEL_HEIGHT = "level.heightMm"
    const val NODE_X = "node.xMm"
    const val NODE_Y = "node.yMm"
    const val WALL_BASE_OFFSET = "wall.baseOffsetMm"
    const val WALL_THICKNESS = "wall.thicknessMm"
    const val WALL_HEIGHT = "wall.heightMm"
    const val OPENING_OFFSET = "opening.offsetFromStartMm"
    const val OPENING_WIDTH = "opening.widthMm"
    const val OPENING_SILL = "opening.sillHeightMm"
    const val OPENING_HEIGHT = "opening.heightMm"
    const val SPACE_HEIGHT = "space.unconnectedHeightMm"

    /** Valores fuente numéricos presentes en el documento, indexados por identidad y parámetro. */
    internal fun sourceValues(document: BimDocument): Map<Pair<String, String>, Double> {
        val result = LinkedHashMap<Pair<String, String>, Double>()
        fun add(id: String, parameter: String, value: Double?) {
            if (value != null) result[id to parameter] = value
        }
        document.levels().forEach {
            add(it.id.value, LEVEL_ELEVATION, it.elevationMm)
            add(it.id.value, LEVEL_HEIGHT, it.heightMm)
        }
        document.nodes().forEach {
            add(it.id.value, NODE_X, it.position.xMm)
            add(it.id.value, NODE_Y, it.position.yMm)
        }
        document.walls().forEach {
            add(it.id.value, WALL_BASE_OFFSET, it.baseOffsetMm)
            add(it.id.value, WALL_THICKNESS, it.thicknessMm)
            add(it.id.value, WALL_HEIGHT, it.heightMm)
        }
        document.openings().forEach {
            add(it.id.value, OPENING_OFFSET, it.offsetFromStartMm)
            add(it.id.value, OPENING_WIDTH, it.widthMm)
            add(it.id.value, OPENING_SILL, (it.sillHeightMm as? BimSillHeight.Defined)?.valueMm)
            add(it.id.value, OPENING_HEIGHT, it.heightMm)
        }
        document.spaces().forEach {
            add(it.id.value, SPACE_HEIGHT, (it.verticalExtent as? BimSpaceVerticalExtent.Unconnected)?.heightMm)
        }
        return result
    }

    /** Crea registros históricos explícitamente desconocidos, sin reconstruir decimales desde Double. */
    internal fun migratedUnknown(document: BimDocument): List<BimParameterProvenance> =
        sourceValues(document).keys.sortedWith(compareBy<Pair<String, String>>({ it.first }, { it.second }))
            .map { (elementId, parameterId) ->
                BimParameterProvenance(elementId, parameterId, BimNumericOrigin.MIGRATED_UNKNOWN, null)
            }
}
