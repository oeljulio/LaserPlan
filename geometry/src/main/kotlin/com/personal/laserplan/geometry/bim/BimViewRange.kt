package com.personal.laserplan.geometry.bim

/**
 * Rango de una planta: alturas en mm respecto al suelo de su nivel. Nulo es automático,
 * y lo automático sigue al modelo cuando este cambia.
 */
data class BimViewRange(
    /** «Desde»: nada que empiece por encima se dibuja ni se toca. */
    val topMm: Double? = null,
    /** Plano de corte propio; solo lo usa la cimentación (la planta guarda el suyo aparte). */
    val cutMm: Double? = null,
    /** «Hasta»: nada que termine por debajo se dibuja ni se toca. */
    val bottomMm: Double? = null
) {
    val isAutomatic: Boolean get() = topMm == null && cutMm == null && bottomMm == null
}

/** De qué planta es el rango. */
enum class BimRangeKind { PLAN, FOUNDATION, ROOFS }

/** Las tres alturas ya resueltas, con «Desde» ≥ «Corte» ≥ «Hasta». */
data class BimRangeHeights(val topMm: Double, val cutMm: Double, val bottomMm: Double)

/** Qué abarca cada planta y qué queda fuera. No cambia el modelo. */
object BimViewRanges {
    private const val SLACK_MM = 0.5

    /** Corte de la cimentación bajo el suelo acabado. */
    const val FOUNDATION_CUT_MM = -50.0

    /** Altura de cada elemento: la menor y la mayor de sus caras, en cotas del edificio. */
    fun extents(scene: BimScene): Map<String, Pair<Double, Double>> {
        val result = HashMap<String, Pair<Double, Double>>()
        (scene.meshes + scene.openingVolumes).forEach { mesh ->
            mesh.triangles.forEach { point ->
                val known = result[mesh.elementId]
                result[mesh.elementId] = if (known == null) point.zMm to point.zMm
                else minOf(known.first, point.zMm) to maxOf(known.second, point.zMm)
            }
        }
        return result
    }

    /**
     * Corte automático de la cimentación: 5 cm bajo el arranque más hondo de los muros de esa
     * planta, para que un muro que apoya en el forjado no asome por tener el solado grueso.
     */
    fun foundationCutMm(document: BimDocument, levelId: BimLevelId): Double {
        val walls = document.walls().filter { it.levelId == levelId }
        if (walls.isEmpty()) return FOUNDATION_CUT_MM
        val shells = BimStoreys.shells(document, levelId)
        return FOUNDATION_CUT_MM - walls.maxOf { BimFloors.wallDropMm(document, it, shells) }
    }

    /** Alturas que resultan sin tocar nada; [levelCutMm] es el corte de la planta normal. */
    fun automatic(
        document: BimDocument, kind: BimRangeKind, levelId: BimLevelId, levelCutMm: Double,
        extents: Map<String, Pair<Double, Double>>
    ): BimRangeHeights {
        val level = document.level(levelId) ?: return BimRangeHeights(levelCutMm, levelCutMm, 0.0)
        val floor = level.elevationMm
        val highest = (extents.values.maxOfOrNull { it.second } ?: floor) - floor
        return when (kind) {
            BimRangeKind.PLAN -> {
                val next = document.levels().filter { it.elevationMm > floor + 1.0 }
                    .minOfOrNull { it.elevationMm - floor }
                BimRangeHeights(maxOf(next ?: highest, levelCutMm), levelCutMm, minOf(0.0, levelCutMm))
            }
            BimRangeKind.FOUNDATION -> {
                val cut = foundationCutMm(document, levelId)
                val deepest = extents.entries.filter { BimFoundationIds.parse(it.key)?.first == levelId }
                    .minOfOrNull { it.value.first - floor }
                BimRangeHeights(cut, cut, minOf(deepest ?: (cut - 500.0), cut))
            }
            BimRangeKind.ROOFS -> BimRangeHeights(
                highest, highest, (document.levels().minOf { it.elevationMm }) - floor
            )
        }
    }

    /** Lo automático con lo cambiado a mano encima, sin que las líneas se crucen. */
    fun resolved(automatic: BimRangeHeights, range: BimViewRange): BimRangeHeights {
        val cut = range.cutMm ?: automatic.cutMm
        return BimRangeHeights(
            maxOf(range.topMm ?: automatic.topMm, cut), cut, minOf(range.bottomMm ?: automatic.bottomMm, cut)
        )
    }

    /** Lo que queda entero fuera de [topMm] y [bottomMm]; nulo es sin límite por ese lado. */
    fun outside(
        document: BimDocument, levelId: BimLevelId, topMm: Double?, bottomMm: Double?,
        extents: Map<String, Pair<Double, Double>>
    ): Set<String> {
        val floor = document.level(levelId)?.elevationMm ?: return emptySet()
        if (topMm == null && bottomMm == null) return emptySet()
        return extents.filter { (id, span) ->
            id != BimVisibility.TERRAIN_ID &&
                ((topMm != null && span.first > floor + topMm + SLACK_MM) ||
                    (bottomMm != null && span.second < floor + bottomMm - SLACK_MM))
        }.keys
    }

    /**
     * Lo que no se dibuja ni se toca por el rango. La planta y las cubiertas, sin cambios, no
     * limitan nada; la cimentación nunca enseña lo que queda por encima de su corte.
     */
    fun hidden(
        document: BimDocument, kind: BimRangeKind, levelId: BimLevelId, range: BimViewRange,
        extents: Map<String, Pair<Double, Double>>
    ): Set<String> {
        val top = if (kind == BimRangeKind.FOUNDATION)
            range.topMm ?: range.cutMm ?: foundationCutMm(document, levelId) else range.topMm
        return outside(document, levelId, top, range.bottomMm, extents)
    }

    /** Lo que deja fuera un cambio hecho a mano y que lo automático sí enseñaría. */
    fun missing(
        document: BimDocument, kind: BimRangeKind, levelId: BimLevelId, range: BimViewRange,
        extents: Map<String, Pair<Double, Double>>
    ): Set<String> =
        if (range.isAutomatic) emptySet()
        else hidden(document, kind, levelId, range, extents) -
            hidden(document, kind, levelId, BimViewRange(), extents)

    /** [range] ampliado lo justo para que entre [missing]. */
    fun including(
        document: BimDocument, levelId: BimLevelId, range: BimViewRange, missing: Set<String>,
        extents: Map<String, Pair<Double, Double>>
    ): BimViewRange {
        val floor = document.level(levelId)?.elevationMm ?: return range
        val spans = missing.mapNotNull(extents::get)
        if (spans.isEmpty()) return range
        return range.copy(
            topMm = range.topMm?.let { maxOf(it, spans.maxOf { span -> span.first } - floor) },
            bottomMm = range.bottomMm?.let { minOf(it, spans.minOf { span -> span.second } - floor) }
        )
    }
}
