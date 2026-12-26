package com.personal.laserplan.geometry.bim

/**
 * Tipos de partida, editables. Las hojas de puerta son las habituales en madera
 * (UNE 56801); marcos, grosores y ventanas son propuestas, no datos de norma.
 */
object BimOpeningCatalog {
    private fun door(name: String, operation: BimOpeningOperation, leaf: Double, frame: Double = 30.0) =
        BimOpeningStyle(
            BimOpeningStyleId("plantilla"), name, BimOpeningType.DOOR, operation, 1, leaf, 2030.0, 0.0,
            frame, null, 0.0, 40.0, 1.0, 1.0
        )

    private fun window(
        name: String, operation: BimOpeningOperation, leaves: Int, width: Double, height: Double, sill: Double
    ) = BimOpeningStyle(
        BimOpeningStyleId("plantilla"), name, BimOpeningType.WINDOW, operation, leaves, width, height, sill,
        60.0, 70.0, 50.0, 60.0, 60.0, 24.0
    )

    val templates: List<BimOpeningStyle> = listOf(
        door("Puerta de paso 825", BimOpeningOperation.SWING, 825.0),
        door("Puerta de paso 725", BimOpeningOperation.SWING, 725.0),
        door("Puerta de paso 625", BimOpeningOperation.SWING, 625.0),
        door("Puerta de paso 925", BimOpeningOperation.SWING, 925.0),
        door("Puerta de entrada 925", BimOpeningOperation.SWING, 925.0, 50.0),
        door("Corredera 825", BimOpeningOperation.SLIDING, 825.0),
        door("Corredera empotrada 825", BimOpeningOperation.SLIDING_POCKET, 825.0),
        window("Ventana abatible 1200×1200", BimOpeningOperation.SWING, 2, 1200.0, 1200.0, 900.0),
        window("Ventana oscilobatiente 600×600", BimOpeningOperation.TILT_TURN, 1, 600.0, 600.0, 1500.0),
        window("Ventana corredera 1500×1200", BimOpeningOperation.SLIDING, 2, 1500.0, 1200.0, 900.0),
        window("Ventana fija 600×600", BimOpeningOperation.FIXED, 1, 600.0, 600.0, 1200.0),
        window("Balconera 1600×2200", BimOpeningOperation.SWING, 2, 1600.0, 2200.0, 0.0)
    )
}

/** Comandos de los tipos de puerta y ventana; un cambio afecta a todos sus huecos. */
object BimOpeningStyleCommands {
    /** Nombre libre a partir de [base]. */
    fun freeName(document: BimDocument, base: String): String {
        val used = document.openingStyles().map { it.name.lowercase() }.toSet()
        if (base.lowercase() !in used) return base
        return generateSequence(2) { it + 1 }.map { "$base $it" }.first { it.lowercase() !in used }
    }

    /** El hueco con las medidas de [style], sin mover su centro. */
    private fun resized(opening: BimOpening, style: BimOpeningStyle): BimOpening = opening.copy(
        styleId = style.id,
        offsetFromStartMm = opening.offsetFromStartMm - (style.holeWidthMm - opening.widthMm) / 2.0,
        widthMm = style.holeWidthMm,
        heightMm = style.holeHeightMm
    )

    /** Guarda el tipo y redimensiona sus huecos; se rechaza si alguno deja de caber. */
    fun update(document: BimDocument, style: BimOpeningStyle): BimCommand = BimCommand.Batch(
        listOf<BimCommand>(BimCommand.PutOpeningStyle(style)) +
            document.openings().filter { it.styleId == style.id }.map {
                val changed = resized(it, style)
                if (changed.widthMm == it.widthMm) BimCommand.PutOpening(changed)
                else BimOpeningPlacement.put(document, changed)
            }
    )

    /**
     * Cambia el tipo de un hueco; nulo quita la carpintería. [newStyle] se crea
     * en el mismo paso.
     */
    fun assign(
        document: BimDocument,
        openingId: BimOpeningId,
        styleId: BimOpeningStyleId?,
        newStyle: BimOpeningStyle? = null
    ): BimCommand {
        val opening = document.opening(openingId) ?: throw BimModelException("El hueco ya no existe.")
        if (styleId == null) return BimCommand.PutOpening(opening.copy(styleId = null))
        val style = newStyle ?: document.openingStyle(styleId) ?: throw BimModelException("El tipo ya no existe.")
        if (style.category != opening.type) throw BimModelException("Ese tipo es de otra clase de hueco.")
        val commands = ArrayList<BimCommand>()
        newStyle?.let { commands += BimCommand.PutOpeningStyle(it) }
        commands += BimOpeningPlacement.put(document, resized(opening, style))
        return BimCommand.Batch(commands)
    }
}
