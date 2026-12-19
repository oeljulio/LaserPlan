package com.personal.laserplan.geometry

/**
 * Orientación de una cota: horizontal, vertical o alineada con la geometría.
 */
enum class DimensionOrientation {
    HORIZONTAL, VERTICAL, ALIGNED
}

/**
 * Borde de hueco usado como ancla de cota.
 */
enum class DimensionOpeningEdge {
    START, END
}

/**
 * Ancla de una cota: referencia a un punto en el modelo.
 *
 * Las anclas resuelven a puntos 2D en el modelo y pueden volverse huérfanas
 * si el elemento referenciado se elimina.
 */
sealed interface DimensionAnchor {
    /**
     * Identificador del elemento anclado (para resolución y diagnóstico).
     */
    val elementId: GeometryId
}

/**
 * Ancla basada en un vértice existente.
 */
data class VertexRef(
    override val elementId: GeometryId
) : DimensionAnchor

/**
 * Ancla basada en un punto sobre el eje de una pared (a offset mm del inicio).
 *
 * El offset debe estar en el rango [0, wallLength+GEOMETRIC_EPSILON].
 */
data class WallPointRef(
    override val elementId: GeometryId,
    val offsetFromStartMm: Double
) : DimensionAnchor {
    init {
        require(offsetFromStartMm.isFinite() && offsetFromStartMm >= 0.0) {
            "El offset del ancla debe ser finito y no negativo: $offsetFromStartMm mm"
        }
    }
}

/**
 * Ancla basada en una cara de pared (LEFT o RIGHT) a una distancia del eje.
 *
 * Se calcula usando [PlanGeometry.facePoint] sobre el punto del eje correspondiente.
 */
data class WallFaceRef(
    override val elementId: GeometryId,
    val face: WallFace,
    val offsetFromStartMm: Double
) : DimensionAnchor {
    init {
        require(offsetFromStartMm.isFinite() && offsetFromStartMm >= 0.0) {
            "El offset del ancla debe ser finito y no negativo: $offsetFromStartMm mm"
        }
    }
}

/**
 * Ancla basada en un borde de hueco (START o END del placement).
 */
data class OpeningEdgeRef(
    override val elementId: GeometryId,
    val edge: DimensionOpeningEdge
) : DimensionAnchor

/**
 * Elemento de cota: referencia visual a una medida entre dos puntos.
 *
 * Las cotas son entidades derivadas de la geometría subyacente. No almacenan
 * el valor de medición; este se calcula resolviendo
 * las anclas. Esto garantiza coherencia cuando la geometría cambia.
 *
 * @param id Identificador único de la cota.
 * @param anchorA Primera ancla (punto A).
 * @param anchorB Segunda ancla (punto B).
 * @param orientation Orientación de la cota (HORIZONTAL, VERTICAL, ALIGNED).
 * @param offsetMm Desplazamiento firmado de la línea de cota respecto a la
 *   línea media de las anclas, a lo largo de la normal canónica de la
 *   orientación (mm).
 * @param tier Nivel de la cota (1 = más cerca, 3 = más lejos). Debe ser >= 1;
 *   el planificador exterior usa hasta 3 niveles.
 * @param chainId Identificador de cadena para cotas agrupadas. Null para cotas individuales.
 * @param generated True si la cota fue generada automáticamente (ej. cotas exteriores).
 * @param layerId Capa opcional para organización.
 * @param visible Estado de visibilidad.
 */
data class DimensionElement(
    override val id: GeometryId,
    val anchorA: DimensionAnchor,
    val anchorB: DimensionAnchor,
    val orientation: DimensionOrientation,
    val offsetMm: Double,
    val tier: Int,
    val chainId: String? = null,
    val generated: Boolean = false,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true,
    override val levelId: LevelId = LevelId.DEFAULT
) : GeometryElement(id, layerId, visible, levelId) {

    init {
        require(offsetMm.isFinite()) {
            "offsetMm debe ser finito: $offsetMm mm"
        }
        require(tier >= 1) {
            "tier debe ser >= 1: $tier"
        }
        require(anchorA != anchorB) {
            "anchorA y anchorB no pueden ser la misma ancla: $anchorA"
        }
    }

    /**
     * Caja delimitadora degenerada.
     *
     * Los bounds reales dependen del modelo geométrico y se obtienen mediante
     * [DimensionResolver.bounds]. Este método devuelve un bounds vacío para
     * evitar almacenar coordenadas derivadas.
     */
    override fun bounds(): BoundingBox = BoundingBox(Point2D(0.0, 0.0), Point2D(0.0, 0.0))
}