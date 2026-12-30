package com.personal.laserplan.geometry.bim

import kotlin.math.abs

/** Reglas que debe cumplir el emplazamiento para guardarse en el modelo. */
object BimSiteRules {
    /** La parcela y el terreno pueden quedar lejos del origen; mismo límite que el resto del modelo. */
    private const val REACH_MM = 2_000_000.0

    /** Explicación de cada dato no admisible; vacío si el emplazamiento es válido. */
    fun problems(site: BimSite): List<String> = buildList {
        fun bad(value: Double?, range: ClosedFloatingPointRange<Double>) =
            value != null && (!value.isFinite() || value !in range)
        if (site.municipality.length > BimSite.MAX_TEXT || site.cadastralReference.length > BimSite.MAX_TEXT) {
            add("El texto del emplazamiento es demasiado largo.")
        }
        if (bad(site.latitude, -90.0..90.0)) add("La latitud va de -90 a 90 grados.")
        if (bad(site.longitude, -180.0..180.0)) add("La longitud va de -180 a 180 grados.")
        if (bad(site.zeroAltitudeM, -500.0..9000.0)) add("La altitud de la cota 0,00 va de -500 a 9000 m.")
        if (bad(site.northDegrees, -360.0..360.0)) add("El norte va de -360 a 360 grados.")
        site.georeference?.let {
            if (it.epsg !in 1024..999_999 || bad(it.eastingM, -10_000_000.0..10_000_000.0) ||
                bad(it.northingM, -20_000_000.0..20_000_000.0)
            ) add("Las coordenadas reales del origen no son válidas.")
        }
        fun inside(x: Double, y: Double) = x.isFinite() && y.isFinite() && abs(x) <= REACH_MM && abs(y) <= REACH_MM
        if (site.parcel.isNotEmpty()) {
            when {
                site.parcel.size < 3 -> add("La parcela necesita al menos 3 vértices.")
                site.parcel.size > BimSite.MAX_PARCEL_POINTS ->
                    add("La parcela admite como máximo ${BimSite.MAX_PARCEL_POINTS} vértices.")
                site.parcel.any { !inside(it.xMm, it.yMm) } -> add("La parcela queda a más de 2 km del origen.")
                !isSimple(site.parcel) -> add("El lindero de la parcela se cruza o repite vértices.")
                site.parcelAreaM2() < 1.0 -> add("La parcela mide menos de 1 m².")
            }
        }
        if (site.terrain.size > BimSite.MAX_TERRAIN_POINTS) {
            add("El terreno admite como máximo ${BimSite.MAX_TERRAIN_POINTS} puntos.")
        } else if (site.terrain.any { !inside(it.xMm, it.yMm) || !it.zMm.isFinite() || it.zMm !in -500_000.0..500_000.0 }) {
            add("Hay puntos del terreno a más de 2 km del origen o a más de 500 m de la cota 0,00.")
        } else if (site.terrain.map { it.xMm to it.yMm }.toSet().size != site.terrain.size) {
            add("Hay dos puntos del terreno en el mismo sitio.")
        }
    }

    /** Sin vértices repetidos y sin lados que se toquen salvo en los vértices consecutivos. */
    fun isSimple(ring: List<BimPoint2>): Boolean {
        val n = ring.size
        if (n < 3 || ring.map { it.xMm to it.yMm }.toSet().size != n) return false
        fun turn(a: BimPoint2, b: BimPoint2, c: BimPoint2) =
            (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
        fun within(a: BimPoint2, b: BimPoint2, p: BimPoint2) =
            p.xMm in minOf(a.xMm, b.xMm)..maxOf(a.xMm, b.xMm) && p.yMm in minOf(a.yMm, b.yMm)..maxOf(a.yMm, b.yMm)
        fun touch(a: BimPoint2, b: BimPoint2, c: BimPoint2, d: BimPoint2): Boolean {
            val d1 = turn(a, b, c)
            val d2 = turn(a, b, d)
            val d3 = turn(c, d, a)
            val d4 = turn(c, d, b)
            if (d1 * d2 < 0.0 && d3 * d4 < 0.0) return true
            return (d1 == 0.0 && within(a, b, c)) || (d2 == 0.0 && within(a, b, d)) ||
                (d3 == 0.0 && within(c, d, a)) || (d4 == 0.0 && within(c, d, b))
        }
        for (i in 0 until n) {
            // Dos lados seguidos no pueden volver sobre sí mismos.
            val a = ring[i]
            val b = ring[(i + 1) % n]
            val c = ring[(i + 2) % n]
            if (turn(a, b, c) == 0.0 && (within(a, b, c) || within(b, c, a))) return false
            for (j in i + 2 until n) {
                if (i == 0 && j == n - 1) continue
                if (touch(a, b, ring[j], ring[(j + 1) % n])) return false
            }
        }
        return true
    }
}
