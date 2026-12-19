package com.personal.laserplan.geometry.persistence

/**
 * DTO para una habitación del plano.
 *
 * Una habitación está definida por un nombre, una lista ordenada de paredes
 * que forman su contorno, y el contorno derivado (outline) como lista de puntos.
 */
data class RoomDto(
    val id: String,
    val name: String,
    val wallIds: List<String>,
    val outline: List<PointDto>,
    val number: String,
    val layerId: String? = null,
    val visible: Boolean = true,
    val levelId: String = "default"
)