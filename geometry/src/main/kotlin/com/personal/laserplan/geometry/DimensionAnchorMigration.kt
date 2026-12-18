package com.personal.laserplan.geometry

/**
 * Migración determinista de anclas de cota cuando cambia la topología de una
 * pared.
 *
 * El objetivo es conservar el punto físico de cada ancla cuando la operación
 * permite resolverlo de forma inequívoca. Nunca se reasigna un ancla a un
 * elemento ajeno ni se adivina un tramo: si no hay una correspondencia exacta,
 * el ancla se devuelve sin cambios y quedará `ORPHANED`/`INVALID` según el
 * estado real del modelo.
 */
object DimensionAnchorMigration {

    private const val EPS = GeometryTolerances.GEOMETRIC_EPSILON

    /**
     * Migra un ancla tras dividir la pared [originalWallId] en [firstWallId]
     * y [secondWallId] en el offset [splitOffsetMm].
     *
     * Un ancla de pared (`WallPointRef`/`WallFaceRef`) se migra al tramo que
     * contiene su punto físico. Si el offset coincide exactamente con el corte
     * (dentro de epsilon) la pertenencia a un tramo sería ambigua, por lo que
     * no se migra: al desaparecer la pared original el ancla queda `ORPHANED`.
     * Los huecos y vértices conservan identidad, por lo que sus anclas no
     * necesitan cambios.
     */
    fun migrateAcrossSplit(
        anchor: DimensionAnchor,
        originalWallId: GeometryId,
        wallLengthMm: Double,
        splitOffsetMm: Double,
        firstWallId: GeometryId,
        secondWallId: GeometryId
    ): DimensionAnchor {
        return when (anchor) {
            is WallPointRef -> {
                if (anchor.elementId != originalWallId) {
                    anchor
                } else {
                    val migrated = migrateOffsetAcrossSplit(
                        anchor.offsetFromStartMm,
                        wallLengthMm,
                        splitOffsetMm,
                        firstWallId,
                        secondWallId
                    )
                    if (migrated == null) {
                        anchor
                    } else {
                        anchor.copy(
                            elementId = migrated.first,
                            offsetFromStartMm = migrated.second
                        )
                    }
                }
            }

            is WallFaceRef -> {
                if (anchor.elementId != originalWallId) {
                    anchor
                } else {
                    val migrated = migrateOffsetAcrossSplit(
                        anchor.offsetFromStartMm,
                        wallLengthMm,
                        splitOffsetMm,
                        firstWallId,
                        secondWallId
                    )
                    if (migrated == null) {
                        anchor
                    } else {
                        anchor.copy(
                            elementId = migrated.first,
                            offsetFromStartMm = migrated.second
                        )
                    }
                }
            }

            is OpeningEdgeRef, is VertexRef -> anchor
        }
    }

    /**
     * Migra un ancla tras invertir el eje de la pared [wallId].
     *
     * La pared conserva su identidad pero cambia el sentido del eje:
     * - `WallPointRef`: el offset se invierte (`L - offset`).
     * - `WallFaceRef`: el offset se invierte y la cara LEFT/RIGHT se
     *   intercambia.
     * - `OpeningEdgeRef`: si el hueco pertenece a la pared, el borde físico
     *   START/END se intercambia (el hueco conserva id y posición física, pero
     *   el sentido del eje se invierte).
     * - `VertexRef`: sin cambios.
     *
     * Un offset fuera del rango válido de la pared no se reasigna.
     */
    fun migrateAcrossReverse(
        anchor: DimensionAnchor,
        wallId: GeometryId,
        wallLengthMm: Double,
        openingIdsOnWall: Set<GeometryId>
    ): DimensionAnchor {
        return when (anchor) {
            is WallPointRef -> {
                if (anchor.elementId != wallId) {
                    anchor
                } else {
                    val newOffset = reverseOffset(anchor.offsetFromStartMm, wallLengthMm)
                    if (newOffset == null) {
                        anchor
                    } else {
                        anchor.copy(offsetFromStartMm = newOffset)
                    }
                }
            }

            is WallFaceRef -> {
                if (anchor.elementId != wallId) {
                    anchor
                } else {
                    val newOffset = reverseOffset(anchor.offsetFromStartMm, wallLengthMm)
                    if (newOffset == null) {
                        anchor
                    } else {
                        anchor.copy(
                            offsetFromStartMm = newOffset,
                            face = anchor.face.opposite()
                        )
                    }
                }
            }

            is OpeningEdgeRef -> {
                if (anchor.elementId in openingIdsOnWall) {
                    val newEdge = when (anchor.edge) {
                        DimensionOpeningEdge.START -> DimensionOpeningEdge.END
                        DimensionOpeningEdge.END -> DimensionOpeningEdge.START
                    }
                    anchor.copy(edge = newEdge)
                } else {
                    anchor
                }
            }

            is VertexRef -> anchor
        }
    }

    private fun migrateOffsetAcrossSplit(
        offsetFromStartMm: Double,
        wallLengthMm: Double,
        splitOffsetMm: Double,
        firstWallId: GeometryId,
        secondWallId: GeometryId
    ): Pair<GeometryId, Double>? {
        if (!offsetFromStartMm.isFinite() ||
            offsetFromStartMm < -EPS ||
            offsetFromStartMm > wallLengthMm + EPS
        ) {
            return null
        }
        val normalized = when {
            offsetFromStartMm < 0.0 -> 0.0
            offsetFromStartMm > wallLengthMm -> wallLengthMm
            else -> offsetFromStartMm
        }
        return when {
            normalized < splitOffsetMm - EPS -> firstWallId to normalized
            normalized > splitOffsetMm + EPS -> {
                val relative = normalized - splitOffsetMm
                val newOffset = if (relative <= EPS) 0.0 else relative
                secondWallId to newOffset
            }
            // Corte exacto: pertenencia ambigua al primer o segundo tramo.
            else -> null
        }
    }

    private fun reverseOffset(
        offsetFromStartMm: Double,
        wallLengthMm: Double
    ): Double? {
        if (!offsetFromStartMm.isFinite() ||
            offsetFromStartMm < -EPS ||
            offsetFromStartMm > wallLengthMm + EPS
        ) {
            return null
        }
        val clamped = when {
            offsetFromStartMm < 0.0 -> 0.0
            offsetFromStartMm > wallLengthMm -> wallLengthMm
            else -> offsetFromStartMm
        }
        val raw = wallLengthMm - clamped
        return when {
            raw < -EPS || raw > wallLengthMm + EPS -> null
            raw <= EPS -> 0.0
            wallLengthMm - raw <= EPS -> wallLengthMm
            else -> raw
        }
    }
}
