package com.personal.laserplan.geometry

import java.util.UUID

/**
 * Identificador estable y único de un elemento geométrico.
 *
 * La identidad se genera internamente por [GeometryModel] mediante UUID,
 * garantizando unicidad sin depender de coordenadas ni de otros datos geométricos.
 */
@JvmInline
value class GeometryId(val value: String) {
    companion object {
        fun generate(): GeometryId = GeometryId(UUID.randomUUID().toString())
    }
}
