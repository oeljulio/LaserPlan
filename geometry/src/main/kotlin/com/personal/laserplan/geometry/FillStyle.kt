package com.personal.laserplan.geometry

/**
 * Estilo de relleno opcional para primitivas geométricas independientes.
 *
 * Es un tipo puro de `:geometry`, sin dependencias de Android ni Compose.
 * El color se expresa como ARGB de 32 bits (`0xAARRGGBB`); la ausencia de
 * relleno se representa con `null` en la propiedad `fill` del elemento.
 */
data class FillStyle(
    val colorArgb: Long = DEFAULT_COLOR_ARGB
) {
    init {
        require(colorArgb in 0L..0xFFFF_FFFFL) {
            "El color de relleno debe ser ARGB de 32 bits: $colorArgb"
        }
    }

    companion object {
        const val DEFAULT_COLOR_ARGB: Long = 0x66795548L
    }
}
