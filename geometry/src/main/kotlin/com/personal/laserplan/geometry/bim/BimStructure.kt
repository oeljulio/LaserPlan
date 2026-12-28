package com.personal.laserplan.geometry.bim

import kotlin.math.pow

/**
 * Datos de partida para el futuro cálculo de estructuras de una planta. No se
 * calcula nada con ellos; lo que no se sabe queda nulo.
 */
data class BimStructureData(
    /** Resistencia característica del hormigón, en MPa (HA-25 = 25). */
    val concreteFck: Int? = null,
    /** Límite elástico del acero de armar, en MPa (B500S = 500). */
    val steelFyk: Int? = null,
    val coverMm: Double? = null,
    /** Clase de exposición del Código Estructural. */
    val exposure: String? = null,
    /** Sobrecarga de uso, en kN/m². */
    val liveLoadKnM2: Double? = null,
    /** Tensión admisible del terreno según el estudio geotécnico, en kPa. */
    val soilPressureKpa: Double? = null
) {
    init {
        require(concreteFck == null || concreteFck in CONCRETE) { "Hormigón no reconocido." }
        require(steelFyk == null || steelFyk in STEEL) { "Acero no reconocido." }
        require(exposure == null || exposure in EXPOSURES) { "Clase de exposición no reconocida." }
        require(listOf(coverMm, liveLoadKnM2, soilPressureKpa).all { it == null || (it.isFinite() && it >= 0.0) }) {
            "Los datos estructurales no pueden ser negativos."
        }
    }

    val isEmpty: Boolean get() = this == BimStructureData()

    companion object {
        val CONCRETE = listOf(25, 30, 35, 40)
        val STEEL = listOf(400, 500)
        val EXPOSURES = listOf("X0", "XC1", "XC2", "XC3", "XC4", "XS1", "XS2", "XS3", "XD1", "XA1")

        /** Sobrecargas de la tabla 3.1 del DB SE-AE habituales en vivienda. */
        val LIVE_LOADS = listOf("Vivienda" to 2.0, "Azotea privada" to 1.0, "Solo mantenimiento" to 1.0)

        /**
         * Módulo de elasticidad secante en MPa con la expresión del Eurocódigo 2
         * (anejo 19 del Código Estructural) para árido cuarcítico.
         */
        fun ecmMpa(fck: Int): Double = 22000.0 * ((fck + 8) / 10.0).pow(0.3)

        /** Peso propio en kN/m² de las capas; nulo si falta alguna densidad. */
        fun selfWeightKnM2(document: BimDocument, type: BimSlabType): Double? =
            type.layers.sumOf { layer ->
                val density = document.material(layer.materialId)?.properties
                    ?.get(BimMaterialProperty.DENSITY)?.value ?: return null
                density * layer.thicknessMm / 1000.0 * 9.81 / 1000.0
            }
    }
}
