package com.personal.laserplan.geometry.bim

import kotlin.math.cos
import kotlin.math.sin

/** Punto del terreno: planta en mm del modelo y altura en mm respecto a la cota 0,00. */
data class BimTerrainPoint(val xMm: Double, val yMm: Double, val zMm: Double)

/**
 * Coordenadas reales (UTM, en metros) que corresponden al origen del modelo.
 * [epsg] identifica el sistema (32628 en Canarias; 25829 a 25831 en la Península).
 */
data class BimGeoReference(val epsg: Int, val eastingM: Double, val northingM: Double)

/**
 * Emplazamiento del proyecto. Es parte del modelo: se guarda, se exporta y tiene deshacer.
 *
 * [northDegrees] es el norte real, en grados en sentido horario desde arriba de la planta
 * (+Y); nulo si no se ha declarado. [zeroAltitudeM] es la altitud sobre el mar de la cota
 * 0,00. [parcel] es el lindero cerrado, sin repetir el primer punto. El terreno son puntos
 * sueltos; su superficie se deriva y no se guarda.
 */
data class BimSite(
    val municipality: String = "",
    val cadastralReference: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val zeroAltitudeM: Double? = null,
    val northDegrees: Double? = null,
    val georeference: BimGeoReference? = null,
    val parcel: List<BimPoint2> = emptyList(),
    val terrain: List<BimTerrainPoint> = emptyList()
) {
    val isDefault: Boolean get() = this == BimSite()

    /** Superficie de la parcela en m²; cero sin parcela. */
    fun parcelAreaM2(): Double = if (parcel.size < 3) 0.0 else kotlin.math.abs(
        parcel.indices.sumOf {
            val a = parcel[it]
            val b = parcel[(it + 1) % parcel.size]
            a.xMm * b.yMm - b.xMm * a.yMm
        }
    ) / 2.0 / 1_000_000.0

    /** Lados de la parcela como pares de extremos, en orden. */
    fun parcelSides(): List<Pair<BimPoint2, BimPoint2>> =
        if (parcel.size < 3) emptyList() else parcel.indices.map { parcel[it] to parcel[(it + 1) % parcel.size] }

    companion object {
        const val MAX_PARCEL_POINTS = 500
        const val MAX_TERRAIN_POINTS = 3000
        const val MAX_TEXT = 120

        /**
         * Pasa un desplazamiento este/norte real a ejes del modelo, con el norte real a
         * [northDegrees] en sentido horario desde +Y.
         */
        fun toModel(east: Double, north: Double, northDegrees: Double): BimPoint2 {
            val a = Math.toRadians(northDegrees)
            return BimPoint2(east * cos(a) + north * sin(a), -east * sin(a) + north * cos(a))
        }

        /** Inverso de [toModel]: eje X del resultado es el este y eje Y el norte. */
        fun toWorld(point: BimPoint2, northDegrees: Double): BimPoint2 = toModel(point.xMm, point.yMm, -northDegrees)
    }
}

/** Cambios de emplazamiento como órdenes del modelo. */
object BimSiteCommands {
    fun put(site: BimSite): BimCommand = BimCommand.PutSite(site)

    /**
     * Cambia el norte. Una parcela o un terreno con coordenadas reales giran con él
     * alrededor del origen, para seguir en su orientación real; lo dibujado a mano no.
     */
    fun setNorth(site: BimSite, northDegrees: Double?): BimSite {
        val turn = (northDegrees ?: 0.0) - (site.northDegrees ?: 0.0)
        if (site.georeference == null || turn == 0.0) return site.copy(northDegrees = northDegrees)
        fun turned(x: Double, y: Double) = BimSite.toModel(x, y, turn)
        return site.copy(
            northDegrees = northDegrees,
            parcel = site.parcel.map { turned(it.xMm, it.yMm) },
            terrain = site.terrain.map {
                val p = turned(it.xMm, it.yMm)
                BimTerrainPoint(p.xMm, p.yMm, it.zMm)
            }
        )
    }

    /**
     * Desplaza parcela y terreno respecto al edificio, en ejes del dibujo (mm). Las
     * coordenadas reales del origen se corrigen en sentido contrario.
     */
    fun move(site: BimSite, dxMm: Double, dyMm: Double): BimSite {
        val world = BimSite.toWorld(BimPoint2(dxMm, dyMm), site.northDegrees ?: 0.0)
        return site.copy(
            parcel = site.parcel.map { BimPoint2(it.xMm + dxMm, it.yMm + dyMm) },
            terrain = site.terrain.map { BimTerrainPoint(it.xMm + dxMm, it.yMm + dyMm, it.zMm) },
            georeference = site.georeference?.let {
                it.copy(eastingM = it.eastingM - world.xMm / 1000.0, northingM = it.northingM - world.yMm / 1000.0)
            }
        )
    }
}
