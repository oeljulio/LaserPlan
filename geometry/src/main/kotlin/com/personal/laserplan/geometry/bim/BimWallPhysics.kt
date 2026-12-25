package com.personal.laserplan.geometry.bim

/**
 * Valores calculados de un tipo de muro. Nulo significa que faltan datos; no se
 * completa con suposiciones.
 *
 * @property missing materiales sin algún dato necesario.
 */
data class BimWallAnalysis(
    val massKgM2: Double?,
    val resistanceM2KW: Double?,
    val transmittanceWM2K: Double?,
    val exterior: Boolean,
    val missing: List<String>
)

/**
 * Cálculo de la sección tipo, sin puentes térmicos: R = Rsi + Σ e/λ + Rcámara +
 * Rse (CTE DA DB-HE/1, muros verticales). Las fachadas se calculan contra el
 * aire exterior y el resto entre dos ambientes interiores.
 */
object BimWallPhysics {
    private const val RSI = 0.13
    private const val RSE = 0.04

    /** Límite de U para muros al aire exterior por zona de invierno (DB-HE1, tabla 3.1.1.a). */
    val wallLimits: Map<String, Double> = linkedMapOf(
        "α" to 0.80, "A" to 0.70, "B" to 0.56, "C" to 0.49, "D" to 0.41, "E" to 0.37
    )

    /** Cámara vertical sin ventilar (tabla 2), interpolada; por debajo de 10 mm no hay dato. */
    fun cavityResistance(thicknessMm: Double): Double? = when {
        thicknessMm < 10.0 -> null
        thicknessMm <= 20.0 -> 0.15 + (thicknessMm - 10.0) / 10.0 * 0.02
        thicknessMm <= 50.0 -> 0.17 + (thicknessMm - 20.0) / 30.0 * 0.01
        else -> 0.18
    }

    fun analyze(type: BimWallType, material: (BimMaterialId) -> BimMaterial?): BimWallAnalysis {
        val exterior = type.function == BimWallFunction.FACADE
        val missing = LinkedHashSet<String>()
        var mass: Double? = if (type.layers.isEmpty()) null else 0.0
        var resistance: Double? = if (type.layers.isEmpty()) null else RSI + if (exterior) RSE else RSI
        type.layers.forEach { layer ->
            val item = material(layer.materialId)
            val name = item?.name ?: layer.materialId.value
            val cavity = layer.function == BimLayerFunction.CAVITY
            val density = item?.properties?.get(BimMaterialProperty.DENSITY)?.value
            val lambda = item?.properties?.get(BimMaterialProperty.THERMAL_CONDUCTIVITY)?.value
            val layerResistance = if (cavity) cavityResistance(layer.thicknessMm)
                else lambda?.let { layer.thicknessMm / 1000.0 / it }
            // El aire de una cámara no cuenta en la masa.
            if (!cavity) {
                if (density == null) { mass = null; missing += name }
                mass = mass?.let { sum -> density?.let { sum + it * layer.thicknessMm / 1000.0 } }
            }
            if (layerResistance == null) { resistance = null; missing += name }
            resistance = resistance?.let { sum -> layerResistance?.let { sum + it } }
        }
        // Un muro contra el terreno no se calcula como un cerramiento al aire.
        if (type.function == BimWallFunction.RETAINING) resistance = null
        return BimWallAnalysis(mass, resistance, resistance?.let { 1.0 / it }, exterior, missing.toList())
    }
}
