package com.personal.laserplan.geometry

/**
 * Capa organizativa del proyecto.
 *
 * Datos persistibles y fuente de verdad:
 * - [id]: identidad estable e inmutable.
 * - [name]: nombre visible no vacío.
 * - [visible]: si es false, los elementos de la capa no participan en
 *   renderizado, hit-test, selección, snapping ni RAW_UNION.
 * - [locked]: si es true, los elementos de la capa se dibujan pero no pueden
 *   seleccionarse ni modificarse mediante transacciones.
 * - [colorArgb]: color básico ARGB de 32 bits (`0xAARRGGBB`).
 * - [lineWidthMm]: grosor básico de dibujo/impresión en milímetros (> 0).
 * - [printEnabled]: si la capa se incluye en impresión/exportación futura.
 *
 * No almacena geometría. Los elementos referencian la capa por [LayerId].
 */
data class LayerElement(
    val id: LayerId,
    val name: String,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val colorArgb: Long = DEFAULT_COLOR_ARGB,
    val lineWidthMm: Double = DEFAULT_LINE_WIDTH_MM,
    val printEnabled: Boolean = true
) {
    init {
        require(id.value.isNotBlank()) {
            "El identificador de la capa no puede estar vacío"
        }
        require(name.isNotBlank()) {
            "El nombre de la capa no puede estar vacío"
        }
        require(colorArgb in 0L..0xFFFF_FFFFL) {
            "El color de la capa debe ser ARGB de 32 bits: $colorArgb"
        }
        require(lineWidthMm > 0.0 && lineWidthMm.isFinite()) {
            "El grosor de la capa debe ser positivo y finito: $lineWidthMm mm"
        }
    }

    companion object {
        const val DEFAULT_COLOR_ARGB: Long = 0xFF455A64L
        const val DEFAULT_LINE_WIDTH_MM: Double = 0.25
        const val DEFAULT_LAYER_NAME: String = "Capa 0"

        /** Capa predeterminada determinista (mismo resultado en migración v2→v3). */
        val DEFAULT: LayerElement = LayerElement(
            id = LayerId.DEFAULT,
            name = DEFAULT_LAYER_NAME,
            visible = true,
            locked = false,
            colorArgb = DEFAULT_COLOR_ARGB,
            lineWidthMm = DEFAULT_LINE_WIDTH_MM,
            printEnabled = true
        )
    }
}
