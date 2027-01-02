package com.personal.laserplan.geometry.bim

/**
 * Crea una pieza de desagüe donde se indica, con las medidas habituales. Lo usan el
 * toque en la planta y las órdenes del chat, para que salga lo mismo. Mm de modelo.
 */
object BimDrainagePlacement {
    private const val MIN_RUN_MM = 100.0
    private const val MIN_PIPE_MM = 500.0

    /** Verdadero si la pieza necesita principio y final. */
    fun linear(part: BimDrainPart): Boolean = part == BimDrainPart.GUTTER || part == BimDrainPart.CHANNEL

    /** Motivo por el que [part] no puede empezar en [at]; nulo si puede. */
    fun refusal(document: BimDocument, levelId: BimLevelId, part: BimDrainPart, at: BimPoint2): String? = when (part) {
        BimDrainPart.DRAIN, BimDrainPart.GUTTER ->
            "Aquí no hay cubierta.".takeIf { BimDrainageGeometry.surface(document, levelId, at) == null }
        BimDrainPart.CHANNEL -> "Aquí no hay forjado ni solera dibujada."
            .takeIf { BimDrainageGeometry.floorTop(document, levelId, at) == null }
        BimDrainPart.OVERFLOW -> {
            val surface = BimDrainageGeometry.surface(document, levelId, at)
            when {
                surface == null -> "Aquí no hay cubierta."
                surface.roof.parapetMm <= 0.0 -> "Esa cubierta no tiene peto."
                BimDrainageGeometry.overflowAt(surface.ring, at) == null -> "Toca junto al peto."
                else -> null
            }
        }
        BimDrainPart.DOWNPIPE -> null
    }

    /**
     * Pieza en [at]; el canalón y la canaleta desaguan en [end]. La bajante busca un sumidero
     * a menos de [reachMm]. Falla con el motivo si no cabe.
     */
    fun piece(
        document: BimDocument, levelId: BimLevelId, part: BimDrainPart, at: BimPoint2,
        end: BimPoint2? = null, reachMm: Double = 400.0
    ): BimDrainage {
        val level = requireNotNull(document.level(levelId)) { "La planta no existe." }
        refusal(document, levelId, part, at)?.let { throw IllegalArgumentException(it) }
        val pieces = document.elements().filterIsInstance<BimDrainage>()
        val used = pieces.map { it.name }.toSet()
        val name = generateSequence(1) { it + 1 }.map { part.label + " " + it }.first { it !in used }
        val id = BimBuildingId.generate()
        if (linear(part)) {
            val to = requireNotNull(end) { "Falta dónde desagua." }
            require(at.distanceTo(to) >= MIN_RUN_MM) { "Demasiado corto." }
        }
        return when (part) {
            BimDrainPart.DRAIN -> BimDrainage(
                id, name, levelId, at, part, BimDrainage.DRAIN_OUTLET_MM, BimDrainage.DRAIN_GRATE_MM
            )
            BimDrainPart.GUTTER -> BimDrainage(
                id, name, levelId, at, part, BimDrainage.DRAIN_OUTLET_MM, BimDrainage.GUTTER_WIDTH_MM,
                BimDrainage.GUTTER_DEPTH_MM, end!!, BimDrainage.GUTTER_SLOPE_PERCENT
            )
            BimDrainPart.CHANNEL -> BimDrainage(
                id, name, levelId, at, part, BimDrainage.CHANNEL_OUTLET_MM, BimDrainage.CHANNEL_WIDTH_MM,
                BimDrainage.CHANNEL_DEPTH_MM, end!!
            )
            BimDrainPart.OVERFLOW -> {
                val surface = BimDrainageGeometry.surface(document, levelId, at)!!
                val (from, to) = BimDrainageGeometry.overflowAt(surface.ring, at)!!
                BimDrainage(
                    id, name, levelId, from, part, BimDrainage.OVERFLOW_MM,
                    depthMm = BimDrainage.OVERFLOW_HEIGHT_MM, end = to, slopePercent = 1.0
                )
            }
            BimDrainPart.DOWNPIPE -> {
                val drain = pieces.filter { it.part == BimDrainPart.DRAIN && it.location.distanceTo(at) <= reachMm }
                    .minByOrNull { it.location.distanceTo(at) }
                val top = drain?.location ?: at
                val height = BimDrainageGeometry.surface(document, levelId, top)
                    ?.let { BimDrainageGeometry.outletAt(it, pieces, top) }
                    ?: (level.elevationMm + (level.heightMm ?: 2600.0))
                // Baja hasta la planta más baja que tenga muros.
                val walls = document.walls()
                val ground = document.levels().filter { floor -> walls.any { it.levelId == floor.id } }
                    .minOfOrNull { it.elevationMm } ?: level.elevationMm
                require(height - ground >= MIN_PIPE_MM) { "No hay altura para una bajante aquí." }
                BimDrainage(
                    id, name, levelId, top, part, BimDrainage.PIPE_MM,
                    route = listOf(
                        BimPoint3(top.xMm, top.yMm, height - 150.0 - level.elevationMm),
                        BimPoint3(top.xMm, top.yMm, ground - level.elevationMm)
                    )
                )
            }
        }
    }
}
