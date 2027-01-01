package com.personal.laserplan.geometry.bim

/** Aviso de obra, con lo que hay que tocar para resolverlo. */
data class BimSiteIssue(
    val message: String,
    val levelId: BimLevelId,
    val elementId: BimBuildingId? = null,
    val openingId: BimOpeningId? = null,
    val slabId: BimSlabId? = null
)

/** Comprobaciones constructivas sencillas; no sustituyen al proyecto ni al cálculo. */
object BimSiteReview {
    private const val LOW_BARRIER_MM = 900.0
    private const val HIGH_BARRIER_MM = 1100.0
    private const val HIGH_DROP_MM = 6000.0
    private const val CLIMB_FROM_MM = 300.0
    private const val CLIMB_TO_MM = 500.0

    fun issues(document: BimDocument): List<BimSiteIssue> {
        val result = ArrayList<BimSiteIssue>()
        val lowest = document.levels().minByOrNull { it.elevationMm } ?: return result
        // La caída se mide desde la primera planta que no está bajo rasante.
        val ground = document.levels().map { it.elevationMm }.filter { it >= -1.0 }.minOrNull() ?: lowest.elevationMm
        for (roof in document.elements().filterIsInstance<BimRoof>()) {
            val level = document.level(roof.levelId) ?: continue
            if (roof.typeId == null) {
                result += BimSiteIssue("${roof.name}: sin tipo, no tiene capas.", level.id, elementId = roof.id)
            }
            if (roof.form != BimRoofForm.FLAT) continue
            val falls = BimRoofSlopes.plan(document, roof)
            falls.problem?.let {
                result += BimSiteIssue("${roof.name}: sin pendientes, $it", level.id, elementId = roof.id)
            }
            for (warning in falls.warnings) {
                result += BimSiteIssue("${roof.name}: $warning", level.id, elementId = roof.id)
            }
            val drop = level.elevationMm + roof.baseOffsetMm + roof.thicknessMm - ground
            val needed = if (drop > HIGH_DROP_MM) HIGH_BARRIER_MM else LOW_BARRIER_MM
            val protection = maxOf(roof.parapetMm, roof.railingMm)
            if (!roof.maintenanceOnly && protection < needed) {
                result += BimSiteIssue(
                    "${roof.name}: peto o barandilla de ${protection.toInt()} mm. Si se pisa, " +
                        "necesita ${needed.toInt()} mm.",
                    level.id, elementId = roof.id
                )
            }
            if (!roof.maintenanceOnly && roof.parapetMm in CLIMB_FROM_MM..CLIMB_TO_MM) {
                result += BimSiteIssue(
                    "${roof.name}: un peto de ${roof.parapetMm.toInt()} mm sirve de apoyo para trepar " +
                        "(entre 300 y 500 mm, CTE DB-SUA). Súbelo o bájalo.",
                    level.id, elementId = roof.id
                )
            }
            val upstand = if (BimRoofDetails.waterproofed(document, roof)) roof.upstandMm else 0.0
            val required = if (upstand > 0.0) upstand else BimRoof.DEFAULT_UPSTAND_MM
            for (door in BimRoofDetails.exits(document, level, roof)) {
                // El umbral se mide desde el pavimento, que con pendientes sube en el borde.
                val sill = BimRoofDetails.sill(door) - if (falls.active) falls.edgeShiftMm else 0.0
                if (sill >= required) continue
                val wall = document.wall(door.hostWallId) ?: continue
                result += BimSiteIssue(
                    "Salida a ${roof.name}: umbral de ${sill.toInt()} mm; " +
                        "la impermeabilización pide ${required.toInt()} mm.",
                    wall.levelId, openingId = door.id
                )
            }
        }
        for (slab in document.slabs().filter { it.typeId == null }) {
            result += BimSiteIssue("${slab.name}: sin tipo, no tiene capas.", slab.levelId, slabId = slab.id)
        }
        for (beam in document.elements().filterIsInstance<BimBeam>()) {
            if (!BimBeams.supported(document, beam, beam.location) || !BimBeams.supported(document, beam, beam.end)) {
                result += BimSiteIssue(
                    "${beam.name}: un extremo no apoya en pilar, muro ni viga.", beam.levelId, elementId = beam.id
                )
            }
        }
        for (stack in BimColumnSchedule.stacks(document)) {
            val foot = stack.first()
            val level = document.level(foot.levelId) ?: continue
            if (level.id != lowest.id) {
                result += BimSiteIssue("${foot.name}: no tiene pilar debajo.", level.id, elementId = foot.id)
            } else if (level.foundation == null) {
                result += BimSiteIssue("${foot.name}: sin zapata.", level.id, elementId = foot.id)
            }
        }
        return result
    }
}

/** Una línea del cuadro de pilares. */
data class BimColumnRow(
    val names: String,
    val section: String,
    val fromLevel: String,
    val toLevel: String,
    val footing: String,
    val first: BimColumn
)

/** Cuadro de pilares: los que están uno encima de otro forman una sola línea. */
object BimColumnSchedule {
    /** Pilares apilados, de abajo arriba. */
    fun stacks(document: BimDocument): List<List<BimColumn>> {
        val elevation = document.levels().associate { it.id to it.elevationMm }
        val stacks = ArrayList<ArrayList<BimColumn>>()
        document.elements().filterIsInstance<BimColumn>()
            .sortedWith(compareBy({ elevation[it.levelId] ?: 0.0 }, { it.name.length }, { it.name }))
            .forEach { column ->
                val below = stacks.firstOrNull { stack ->
                    val top = stack.last()
                    top.levelId != column.levelId &&
                        top.location.distanceTo(column.location) <= maxOf(column.widthMm, column.depthMm) / 2.0
                }
                if (below != null) below += column else stacks += arrayListOf(column)
            }
        return stacks
    }

    fun rows(document: BimDocument): List<BimColumnRow> = stacks(document).map { stack ->
        val foot = stack.first()
        fun level(column: BimColumn) = document.level(column.levelId)?.name.orEmpty()
        fun section(column: BimColumn) =
            if (column.circular) "Ø${column.widthMm.toInt()}"
            else "${column.widthMm.toInt()}×${column.depthMm.toInt()}"
        val data = document.level(foot.levelId)?.foundation
        BimColumnRow(
            stack.joinToString(", ") { it.name },
            stack.map(::section).distinct().joinToString(" / "),
            level(foot), level(stack.last()),
            data?.padOf(foot.id)?.let {
                "${it.name} ${it.widthMm.toInt()}×${it.lengthMm.toInt()}×${it.depthMm.toInt()}"
            } ?: data?.footing(foot.footing)?.let { "${it.name} ${it.sideMm.toInt()}×${it.sideMm.toInt()}×${it.depthMm.toInt()}" }
                ?: "Sin zapata",
            foot
        )
    }
}
