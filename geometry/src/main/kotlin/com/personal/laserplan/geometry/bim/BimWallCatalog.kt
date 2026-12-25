package com.personal.laserplan.geometry.bim

/**
 * Materiales y soluciones habituales en España para empezar, editables. Datos
 * del Catálogo de Elementos Constructivos del CTE (v06, 2009-2010). Donde el
 * catálogo da un intervalo se toma el valor más desfavorable para el
 * aislamiento; lo que no da queda sin dato.
 */
object BimWallCatalog {
    private const val CEC = "Catálogo CTE"

    private fun m(
        id: String,
        name: String,
        color: String,
        lambda: Double? = null,
        density: Double? = null,
        cp: Double? = null,
        mu: Double? = null,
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

    // En las fábricas, λ es la equivalente de la fábrica con mortero (grosor / R del catálogo).
    private val hollowBrick = m("ladrillo-hueco", "Ladrillo hueco", "#D98C6C", 0.44, 930.0, 1000.0, 10.0,
        "Catálogo CTE, fábrica de 70 mm")
    private val perforatedBrick = m("ladrillo-perforado", "Ladrillo perforado", "#B9644A", 0.64, 1140.0,
        1000.0, 10.0, "Catálogo CTE, fábrica de ½ pie")
    private val lightClayBlock = m("bloque-ceramico", "Bloque cerámico aligerado", "#C9785A", 0.42, 1090.0,
        1000.0, 10.0, "Catálogo CTE, fábrica de 240 mm")
    private val concreteBlock = m("bloque-hormigon", "Bloque de hormigón", "#A7A7A7", 0.91, 1100.0,
        1000.0, 10.0, "Catálogo CTE, fábrica de 200 mm")
    private val reinforcedConcrete = m("hormigon-armado", "Hormigón armado", "#7F858C", 2.30, 2400.0,
        1000.0, 80.0, "Catálogo CTE, ρ 2300-2500")
    private val mortar = m("mortero", "Mortero", "#D6CFC0", 1.80, 2100.0, 1000.0, 10.0,
        "Catálogo CTE, ρ > 2000")
    private val plaster = m("yeso", "Enlucido de yeso", "#F2EBDD", 0.57, 1150.0, 1000.0, 6.0,
        "Catálogo CTE, ρ 1000-1300")
    private val plasterboard = m("placa-yeso", "Placa de yeso laminado", "#DCD6CA", 0.25, 825.0, 1000.0, 4.0,
        "Catálogo CTE, ρ 750-900")
    private val mineralWool = m("lana-mineral", "Lana mineral", "#F2C94C", 0.050, mu = 1.0,
        note = "Catálogo CTE, λ 0,031-0,050")
    private val eps = m("eps", "Poliestireno expandido (EPS)", "#BFE3F2", 0.039, mu = 20.0,
        note = "Catálogo CTE, λ 0,029-0,039")
    private val xps = m("xps", "Poliestireno extruido (XPS)", "#8FC3E8", 0.039, mu = 100.0,
        note = "Catálogo CTE, λ 0,029-0,039")
    private val air = m("camara-aire", "Cámara de aire", "#FFFFFF")

    val materials: List<BimMaterial> = listOf(
        hollowBrick, perforatedBrick, lightClayBlock, concreteBlock, reinforcedConcrete, mortar, plaster,
        plasterboard, mineralWool, eps, xps, air
    )

    fun material(id: BimMaterialId): BimMaterial? = materials.firstOrNull { it.id == id }

    /** Solución predefinida: nombre, función y capas de exterior a interior. */
    data class Template(val name: String, val function: BimWallFunction, val layers: List<BimWallLayer>)

    private fun structure(m: BimMaterial, t: Double) = BimWallLayer(m.id, t, BimLayerFunction.STRUCTURE)
    private fun insulation(m: BimMaterial, t: Double) = BimWallLayer(m.id, t, BimLayerFunction.INSULATION)
    private fun finish(m: BimMaterial, t: Double) = BimWallLayer(m.id, t, BimLayerFunction.FINISH)

    val templates: List<Template> = listOf(
        Template("Fachada de ladrillo cara vista", BimWallFunction.FACADE, listOf(
            finish(perforatedBrick, 115.0), finish(mortar, 10.0), insulation(mineralWool, 60.0),
            structure(hollowBrick, 70.0), finish(plaster, 15.0)
        )),
        Template("Fachada SATE", BimWallFunction.FACADE, listOf(
            finish(mortar, 10.0), insulation(eps, 80.0), structure(perforatedBrick, 115.0), finish(plaster, 15.0)
        )),
        Template("Fachada de Termoarcilla", BimWallFunction.FACADE, listOf(
            finish(mortar, 15.0), structure(lightClayBlock, 240.0), finish(plaster, 15.0)
        )),
        Template("Fachada de bloque de hormigón", BimWallFunction.FACADE, listOf(
            finish(mortar, 15.0), structure(concreteBlock, 200.0), insulation(xps, 40.0), finish(plasterboard, 15.0)
        )),
        Template("Tabique cerámico", BimWallFunction.PARTITION, listOf(
            finish(plaster, 15.0), structure(hollowBrick, 70.0), finish(plaster, 15.0)
        )),
        Template("Tabique de placa de yeso", BimWallFunction.PARTITION, listOf(
            finish(plasterboard, 15.0), structure(mineralWool, 48.0), finish(plasterboard, 15.0)
        )),
        Template("Muro de hormigón armado", BimWallFunction.LOADBEARING, listOf(
            structure(reinforcedConcrete, 200.0)
        ))
    )
}
