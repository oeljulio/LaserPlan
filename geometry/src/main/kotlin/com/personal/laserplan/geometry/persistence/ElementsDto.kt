package com.personal.laserplan.geometry.persistence

/**
 * Contenedor de todos los elementos del plano.
 *
 * Los arrays están ordenados por ID para garantizar determinismo en la serialización.
 */
data class ElementsDto(
    val vertices: List<VertexDto> = emptyList(),
    val walls: List<WallDto> = emptyList(),
    val openings: List<OpeningDto> = emptyList(),
    val rooms: List<RoomDto> = emptyList(),
    val circles: List<CircleDto> = emptyList(),
    val rectangles: List<RectangleDto> = emptyList(),
    val points: List<PointElementDto> = emptyList(),
    val segments: List<SegmentElementDto> = emptyList(),
    val dimensions: List<DimensionDto> = emptyList()
)