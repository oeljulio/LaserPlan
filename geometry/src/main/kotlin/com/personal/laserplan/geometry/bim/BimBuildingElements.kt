package com.personal.laserplan.geometry.bim

import java.util.UUID

/** Identidad de un pilar, cubierta, escalera o hueco de forjado. */
@JvmInline
value class BimBuildingId(val value: String) {
    init { require(value.isNotBlank()) { "El ID del elemento no puede estar vacío." } }
    companion object { fun generate() = BimBuildingId(UUID.randomUUID().toString()) }
}

/** Forma de una cubierta. */
enum class BimRoofForm(val label: String) {
    FLAT("Plana"), SHED("A un agua"), GABLE("A dos aguas"), HIP("A cuatro aguas")
}

/** Trazado de una escalera. */
enum class BimStairShape(val label: String) { STRAIGHT("Recta"), L("En L"), U("En U") }

/** Elemento de una planta situado por un punto. */
sealed interface BimBuildingElement {
    val id: BimBuildingId
    val name: String
    val levelId: BimLevelId
    val location: BimPoint2
}

/** Pilar vertical. En los circulares [widthMm] es el diámetro y [depthMm] no se usa. */
data class BimColumn(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val circular: Boolean,
    val widthMm: Double,
    val depthMm: Double,
    val rotationDeg: Double,
    val heightMm: Double,
    val materialId: BimMaterialId,
    /** Si no, su remate sigue a la planta superior cuando hay una encima. */
    val fixedHeight: Boolean = false
) : BimBuildingElement

/**
 * Cubierta sobre el edificio que contiene [location]. [baseOffsetMm] es la
 * altura de apoyo sobre la planta, a la cara de los muros. [directionDeg] es
 * hacia dónde sube (un agua) o la dirección de la cumbrera (dos aguas).
 * [thicknessMm] se mide perpendicular al faldón.
 */
data class BimRoof(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val form: BimRoofForm,
    val slopePercent: Double,
    val directionDeg: Double,
    val overhangMm: Double,
    val baseOffsetMm: Double,
    val thicknessMm: Double,
    val typeId: BimSlabTypeId? = null
) : BimBuildingElement

/**
 * Escalera que arranca en [location] (centro del primer peldaño) y sube
 * [riseMm] con [riserCount] contrahuellas iguales.
 */
data class BimStair(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val shape: BimStairShape,
    val directionDeg: Double,
    val widthMm: Double,
    val riseMm: Double,
    val riserCount: Int,
    val treadMm: Double,
    val turnsLeft: Boolean = true,
    /** Abre su hueco en el forjado de la planta a la que llega. */
    val cutsSlab: Boolean = true
) : BimBuildingElement {
    val riserMm: Double get() = riseMm / riserCount
}

/** Hueco rectangular en los forjados de su planta. */
data class BimSlabHole(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val widthMm: Double,
    val depthMm: Double,
    val rotationDeg: Double
) : BimBuildingElement
