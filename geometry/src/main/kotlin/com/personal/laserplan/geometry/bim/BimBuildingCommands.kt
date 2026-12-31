package com.personal.laserplan.geometry.bim

import kotlin.math.ceil

/** Valores con los que nace cada elemento; se conservan hasta que se cambien. */
data class BimBuildingDefaults(
    val columnCircular: Boolean = false,
    val columnWidthMm: Double = 300.0,
    val columnDepthMm: Double = 300.0,
    val columnRotationDeg: Double = 0.0,
    val columnMaterial: String = "hormigon-armado",
    val roofForm: BimRoofForm = BimRoofForm.FLAT,
    val roofSlopePercent: Double = 30.0,
    val roofDirectionDeg: Double = 0.0,
    val roofOverhangMm: Double = 0.0,
    val stairShape: BimStairShape = BimStairShape.STRAIGHT,
    val stairWidthMm: Double = 900.0,
    val stairTreadMm: Double = 280.0,
    val stairDirectionDeg: Double = 90.0,
    val holeWidthMm: Double = 1000.0,
    val holeDepthMm: Double = 1000.0,
    /** Tipo de los pilares nuevos; nulo usa las medidas de arriba. */
    val columnTypeId: String? = null,
    /** Tipo de las vigas nuevas; nulo repite la sección de la última. */
    val beamTypeId: String? = null,
    /** Tipo de las escaleras nuevas. */
    val stairTypeId: String? = null,
    /** Tipo de las barandillas nuevas. */
    val railingTypeId: String? = null,
    /** Tipo de los pasamanos nuevos. */
    val handrailTypeId: String? = null,
    /** Tipo de las puertas de cerrajería nuevas. */
    val gateTypeId: String? = null,
    /** Tipo de los falsos techos interiores nuevos. */
    val ceilingTypeId: String? = null,
    /** Tipo de los alicatados nuevos. */
    val tilingTypeId: String? = null
)

/** Creación de elementos de planta y de plantas nuevas. */
object BimBuildingCommands {
    private const val WALL_HEIGHT_MM = 2600.0
    private const val FLOOR_MM = 300.0

    private fun freeName(document: BimDocument, base: String): String {
        val used = document.elements().map { it.name }.toSet()
        return generateSequence(1) { it + 1 }.map { "$base $it" }.first { it !in used }
    }

    /** Altura de los muros de la planta, o la habitual si no tiene. */
    fun wallHeight(document: BimDocument, levelId: BimLevelId): Double =
        document.walls().filter { it.levelId == levelId }.maxOfOrNull { it.baseOffsetMm + it.heightMm }
            ?: WALL_HEIGHT_MM

    /** Desnivel hasta la planta superior; sin ella, muros más forjado. */
    fun rise(document: BimDocument, levelId: BimLevelId): Double {
        val here = document.level(levelId)?.elevationMm ?: 0.0
        return document.levels().map { it.elevationMm }.filter { it > here + 1.0 }.minOrNull()?.minus(here)
            ?: (wallHeight(document, levelId) + FLOOR_MM)
    }

    fun column(document: BimDocument, levelId: BimLevelId, at: BimPoint2, defaults: BimBuildingDefaults): BimColumn {
        val column = BimColumn(
            BimBuildingId.generate(), freeName(document, "Pilar"), levelId, at, defaults.columnCircular,
            defaults.columnWidthMm, defaults.columnDepthMm, defaults.columnRotationDeg,
            wallHeight(document, levelId), BimMaterialId(defaults.columnMaterial)
        )
        val type = BimSectionTypeCommands.find(document, defaults.columnTypeId, BimSectionKind.COLUMN)
        return type?.let { BimSectionTypeCommands.applied(column, it) } ?: column
    }

    fun roof(
        document: BimDocument, levelId: BimLevelId, at: BimPoint2, defaults: BimBuildingDefaults,
        type: BimSlabType?
    ): BimRoof = BimRoof(
        BimBuildingId.generate(), freeName(document, "Cubierta"), levelId, at, defaults.roofForm,
        defaults.roofSlopePercent, defaults.roofDirectionDeg, defaults.roofOverhangMm,
        wallHeight(document, levelId), type?.thicknessMm ?: FLOOR_MM, type?.id
    )

    fun stair(document: BimDocument, levelId: BimLevelId, at: BimPoint2, defaults: BimBuildingDefaults): BimStair {
        val rise = rise(document, levelId)
        // Llega a la planta de encima, si la hay, y la sigue.
        val above = document.level(levelId)?.let { BimStoreys.next(document, it) }
        val stair = BimStair(
            BimBuildingId.generate(), freeName(document, "Escalera"), levelId, at, defaults.stairShape,
            defaults.stairDirectionDeg, defaults.stairWidthMm, rise,
            ceil(rise / 185.0).toInt().coerceAtLeast(3), defaults.stairTreadMm,
            topLink = above?.let { BimTopLink(it.id) }, autoSteps = true
        ).adapted()
        val type = BimPartTypeCommands.find(document, defaults.stairTypeId, BimPartKind.STAIR)
        return type?.let { BimPartTypeCommands.applied(stair, it) as BimStair } ?: stair
    }

    fun hole(document: BimDocument, levelId: BimLevelId, at: BimPoint2, defaults: BimBuildingDefaults): BimSlabHole =
        BimSlabHole(
            BimBuildingId.generate(), freeName(document, "Hueco"), levelId, at,
            defaults.holeWidthMm, defaults.holeDepthMm, 0.0
        )

    /** Guarda el elemento junto con el material de catálogo que le falte. */
    fun put(document: BimDocument, element: BimBuildingElement): BimCommand {
        val wanted = (element as? BimColumn)?.materialId ?: (element as? BimBeam)?.materialId
        val material = wanted?.takeIf { document.material(it) == null }
            ?.let(BimSlabCatalog::material)
        val put = BimCommand.PutElement(element)
        return if (material == null) put else BimCommand.Batch(listOf(BimCommand.PutMaterial(material), put))
    }

    /**
     * Planta nueva encima de la más alta. Con [copyWallsFrom] copia sus muros y
     * huecos con identidades propias.
     */
    /** Planta vacía bajo la más baja: sótano o cimentación. */
    fun addLevelBelow(document: BimDocument): Pair<BimLevel, BimCommand> {
        val bottom = document.levels().minByOrNull { it.elevationMm }!!
        val used = document.levels().map { it.name }.toSet()
        val name = generateSequence(1) { it + 1 }.map { "Sótano $it" }.first { it !in used }
        val level = BimLevel(
            BimLevelId.generate(), name, bottom.elevationMm - (wallHeight(document, bottom.id) + FLOOR_MM),
            bottom.heightMm
        )
        return level to BimCommand.PutLevel(level)
    }

    fun addLevel(
        document: BimDocument, copyWallsFrom: BimLevelId?, floorMm: Double = FLOOR_MM
    ): Pair<BimLevel, BimCommand> {
        val top = document.levels().maxByOrNull { it.elevationMm }!!
        val used = document.levels().map { it.name }.toSet()
        val name = generateSequence(1) { it + 1 }.map { "Planta $it" }.first { it !in used }
        val level = BimLevel(
            BimLevelId.generate(), name, top.elevationMm + wallHeight(document, top.id) + floorMm, top.heightMm
        )
        val commands = ArrayList<BimCommand>()
        commands += BimCommand.PutLevel(level)
        if (copyWallsFrom != null) {
            val walls = document.walls().filter { it.levelId == copyWallsFrom }
            val nodes = document.nodes().filter { it.levelId == copyWallsFrom }
                .associate { it.id to BimNodeId.generate() }
            val runs = walls.map { it.runId }.distinct().associateWith { BimWallId.generate().value }
            val wallIds = walls.associate { it.id to BimWallId.generate() }
            document.nodes().filter { it.id in nodes }.forEach {
                commands += BimCommand.PutNode(
                    it.copy(id = nodes.getValue(it.id), levelId = level.id,
                        throughRunId = it.throughRunId?.let(runs::get))
                )
            }
            walls.forEach {
                commands += BimCommand.PutWall(
                    it.copy(
                        id = wallIds.getValue(it.id), levelId = level.id,
                        startNodeId = nodes.getValue(it.startNodeId), endNodeId = nodes.getValue(it.endNodeId),
                        runId = runs.getValue(it.runId), topLink = null
                    )
                )
            }
            document.openings().filter { it.hostWallId in wallIds }.forEach {
                commands += BimCommand.PutOpening(
                    it.copy(id = BimOpeningId.generate(), hostWallId = wallIds.getValue(it.hostWallId))
                )
            }
            // Los pilares y las vigas continúan y la cubierta pasa arriba.
            document.elements().filter { it.levelId == copyWallsFrom }.forEach {
                if (it is BimColumn) {
                    commands += BimCommand.PutElement(it.copy(id = BimBuildingId.generate(), levelId = level.id, topLink = null))
                } else if (it is BimBeam) {
                    commands += BimCommand.PutElement(it.copy(id = BimBuildingId.generate(), levelId = level.id))
                } else if (it is BimRoof) {
                    commands += BimCommand.PutElement(it.copy(levelId = level.id))
                } else if (it is BimDrainage) {
                    // Sigue a su cubierta; el pie de la bajante se queda donde estaba.
                    val rise = level.elevationMm - document.level(copyWallsFrom)!!.elevationMm
                    commands += BimCommand.PutElement(it.copy(
                        levelId = level.id,
                        route = it.route.mapIndexed { i, p ->
                            if (i == it.route.lastIndex) BimPoint3(p.xMm, p.yMm, p.zMm - rise) else p
                        }
                    ))
                }
            }
        }
        return level to BimCommand.Batch(commands)
    }
}
