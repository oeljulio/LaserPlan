package com.personal.laserplan.geometry.bim

/**
 * Forjados habituales en España, editables. Valores del Catálogo de Elementos
 * Constructivos del CTE (v06, 2009-2010), que los da como orientativos. La λ
 * de cada forjado es la equivalente canto/R. Lo que el catálogo no da queda
 * sin dato.
 */
object BimSlabCatalog {
    private const val CEC = "Catálogo CTE"

    private fun m(
        id: String, name: String, color: String, lambda: Double?, density: Double?, cp: Double?, mu: Double?,
        note: String = CEC
    ) = BimMaterial(
        BimMaterialId(id), name, color,
        listOfNotNull(
            lambda?.let { BimMaterialProperty.THERMAL_CONDUCTIVITY to BimPropertyValue(it, note) },
            density?.let { BimMaterialProperty.DENSITY to BimPropertyValue(it, note) },
            cp?.let { BimMaterialProperty.SPECIFIC_HEAT to BimPropertyValue(it, CEC) },
            mu?.let { BimMaterialProperty.VAPOUR_FACTOR to BimPropertyValue(it, CEC) }
        ).toMap()
    )

    /** Forjado completo de [depthMm] de canto, con su resistencia [resistance] de catálogo. */
    private fun floor(id: String, name: String, depthMm: Double, density: Double, resistance: Double, mu: Double) =
        m(id, name, "#9AA0A6", depthMm / 1000.0 / resistance, density, 1000.0, mu,
            "Catálogo CTE 3.18, canto ${depthMm.toInt()} mm, λ = e/R")

    private val oneWayCeramic = floor(
        "forjado-uni-ceramico", "Unidireccional, bovedilla cerámica (canto 300)", 300.0, 1110.0, 0.32, 10.0)
    private val oneWayConcrete = floor(
        "forjado-uni-hormigon", "Unidireccional, bovedilla de hormigón (canto 300)", 300.0, 1240.0, 0.21, 80.0)
    private val waffle = floor(
        "forjado-reticular", "Reticular, hormigón aligerado (canto 300)", 300.0, 1231.0, 0.16, 6.0)
    private val solid = floor("losa-maciza", "Losa maciza de hormigón (canto 200)", 200.0, 2500.0, 0.08, 80.0)
    private val hollowCore = floor(
        "losa-alveolar", "Losa alveolar con compresión (canto 300)", 300.0, 1530.0, 0.19, 80.0)
    private val sanitary = floor(
        "forjado-sanitario", "Unidireccional con bovedilla de EPS descolgada (canto 300)", 300.0, 670.0, 1.50, 60.0)
    private val massConcrete = m("hormigon-masa", "Hormigón en masa", "#B0B4B8", 2.00, 2300.0, 1000.0, 80.0,
        "Catálogo CTE, ρ 2300-2600")
    private val stoneware = m("gres", "Baldosa de gres", "#C9B8A6", 2.30, 2500.0, 1000.0, 30.0)
    private val foam = m("espuma-pe", "Lámina de espuma de polietileno", "#F4F4F4", 0.072, null, null, null,
        "Catálogo CTE, λ 0,038-0,072")

    val materials: List<BimMaterial> = listOf(
        oneWayCeramic, oneWayConcrete, waffle, solid, hollowCore, sanitary, massConcrete, stoneware, foam
    )

    /** Material de este catálogo o del de muros. */
    fun material(id: BimMaterialId): BimMaterial? =
        materials.firstOrNull { it.id == id } ?: BimWallCatalog.material(id)

    /** Todos los materiales ofrecidos para un forjado. */
    val offered: List<BimMaterial> get() = materials + BimWallCatalog.materials

    data class Template(val name: String, val use: BimSlabUse, val layers: List<BimWallLayer>)

    private fun structure(m: BimMaterial, t: Double) = BimWallLayer(m.id, t, BimLayerFunction.STRUCTURE)
    private fun insulation(m: BimMaterial, t: Double) = BimWallLayer(m.id, t, BimLayerFunction.INSULATION)
    private fun finish(id: String, t: Double) = BimWallLayer(BimMaterialId(id), t, BimLayerFunction.FINISH)

    private fun between(core: BimMaterial, depth: Double) = listOf(
        finish("gres", 10.0), finish("mortero", 40.0), insulation(foam, 5.0), structure(core, depth),
        finish("yeso", 15.0)
    )

    private fun ground(core: BimMaterial, depth: Double) = listOf(
        finish("gres", 10.0), finish("mortero", 40.0),
        BimWallLayer(BimMaterialId("xps"), 40.0, BimLayerFunction.INSULATION), structure(core, depth)
    )

    val templates: List<Template> = listOf(
        Template("Unidireccional cerámico", BimSlabUse.INTERMEDIATE, between(oneWayCeramic, 300.0)),
        Template("Unidireccional de hormigón", BimSlabUse.INTERMEDIATE, between(oneWayConcrete, 300.0)),
        Template("Reticular", BimSlabUse.INTERMEDIATE, between(waffle, 300.0)),
        Template("Losa maciza", BimSlabUse.INTERMEDIATE, between(solid, 200.0)),
        Template("Losa alveolar", BimSlabUse.INTERMEDIATE, between(hollowCore, 300.0)),
        Template("Forjado sanitario", BimSlabUse.GROUND, ground(sanitary, 300.0)),
        Template("Solera", BimSlabUse.GROUND, ground(massConcrete, 150.0))
    )
}
