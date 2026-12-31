package com.personal.laserplan.geometry.bim

/** Reparto de una cubierta con tipo entre su forjado y la cubrición que lleva encima. */
object BimRoofBuildUp {
    /**
     * Altura en vertical de las capas sobre la última resistente: teja, rastreles,
     * aislamiento, lámina. Nulo si la cubierta no tiene tipo o no declara estructura,
     * porque entonces no se sabe dónde acaba el forjado.
     */
    fun coveringMm(document: BimDocument, roof: BimRoof): Double? {
        val layers = roof.typeId?.let(document::slabType)?.layers ?: return null
        val first = layers.indexOfFirst { it.isResistant }
        if (first < 0) return null
        return layers.take(first).sumOf { it.thicknessMm } * BimBuildingGeometry.verticalFactor(roof)
    }
}
