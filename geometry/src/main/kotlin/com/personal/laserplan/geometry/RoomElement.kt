package com.personal.laserplan.geometry

/**
 * Elemento habitación: región delimitada por un ciclo de paredes, en milímetros.
 *
 * Una habitación se define por:
 * - name: nombre legible de la habitación.
 * - wallIds: lista ordenada de IDs de paredes que forman el contorno.
 *   El último el primero deben formar un ciclo cerrado por vértices.
 * - outline: polígono que delimita la habitación (puntos consecutivos del
 *   contorno, sin repetir el primer punto al final).
 *
 * Las habitaciones son elementos topológicos: sus propiedades geométricas
 * solo pueden modificarse mediante operaciones de dominio (FloorPlan).
 */
data class RoomElement(
    override val id: GeometryId,
    val name: String,
    val wallIds: List<GeometryId>,
    val outline: List<Point2D>,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true
) : GeometryElement(id, layerId, visible) {

    init {
        require(name.isNotBlank()) { "El nombre de la habitación no puede estar vacío" }
        require(wallIds.size >= 3) { "Una habitación necesita al menos 3 paredes" }
        require(outline.size >= 3) { "El contorno necesita al menos 3 puntos" }
    }

    /**
     * Área de la habitación, en milímetros cuadrados.
     */
    fun areaMm2(): Double = kotlin.math.abs(PlanGeometry.polygonAreaMm2(outline))

    /**
     * Área de la habitación, en metros cuadrados.
     */
    fun areaM2(): Double = areaMm2() / 1_000_000.0

    /**
     * Perímetro del contorno de la habitación, en milímetros.
     *
     * Se deriva siempre del contorno validado `outline`; nunca se almacena
     * como una segunda fuente de verdad.
     */
    fun perimeterMm(): Double {
        var total = 0.0
        for (i in outline.indices) {
            val j = (i + 1) % outline.size
            total += outline[i].distanceTo(outline[j])
        }
        return total
    }

    /**
     * Perímetro del contorno de la habitación, en metros.
     */
    fun perimeterM(): Double = perimeterMm() / 1000.0

    /**
     * Caja delimitadora alineada a los ejes, en milímetros.
     */
    override fun bounds(): BoundingBox = PlanGeometry.polygonBounds(outline)
}