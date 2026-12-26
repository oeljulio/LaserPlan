package com.personal.laserplan.geometry.bim

/**
 * Valores de un tipo de forjado. [massKgM2] suma solo las capas con densidad y
 * [withoutDensity] dice cuáles faltan. Las transmitancias son nulas si falta
 * alguna λ o si el forjado apoya en el terreno o una cámara.
 */
data class BimSlabAnalysis(
    val massKgM2: Double,
    val withoutDensity: List<String>,
    val transmittanceUpWM2K: Double?,
    val transmittanceDownWM2K: Double?
)

/** U = 1 / (Rsi + Σ e/λ + Rse), con las resistencias superficiales del DA DB-HE/1. */
object BimSlabPhysics {
    private const val RSI_UP = 0.10
    private const val RSI_DOWN = 0.17
    private const val RSE = 0.04

    fun analyze(type: BimSlabType, material: (BimMaterialId) -> BimMaterial?): BimSlabAnalysis {
        var mass = 0.0
        val missing = LinkedHashSet<String>()
        var layers: Double? = 0.0
        type.layers.forEach { layer ->
            val item = material(layer.materialId)
            val density = item?.properties?.get(BimMaterialProperty.DENSITY)?.value
            val lambda = item?.properties?.get(BimMaterialProperty.THERMAL_CONDUCTIVITY)?.value
            if (density == null) missing += item?.name ?: layer.materialId.value
            else mass += density * layer.thicknessMm / 1000.0
            layers = layers?.let { sum -> lambda?.let { sum + layer.thicknessMm / 1000.0 / it } }
        }
        fun u(rsi: Double): Double? {
            if (type.use == BimSlabUse.GROUND) return null
            val outer = if (type.use == BimSlabUse.EXTERIOR || type.use == BimSlabUse.ROOF) RSE else rsi
            return layers?.let { 1.0 / (rsi + it + outer) }
        }
        return BimSlabAnalysis(mass, missing.toList(), u(RSI_UP), u(RSI_DOWN))
    }
}
