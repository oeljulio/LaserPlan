package com.personal.laserplan.geometry.bim

/**
 * Materiales y soluciones habituales en España para empezar. Son puntos de
 * partida editables; todavía sin propiedades físicas.
 */
object BimWallCatalog {
    private fun m(id: String, name: String, color: String) = BimMaterial(BimMaterialId(id), name, color)

    private val hollowBrick = m("ladrillo-hueco", "Ladrillo hueco", "#D98C6C")
    private val perforatedBrick = m("ladrillo-perforado", "Ladrillo perforado", "#B9644A")
    private val lightClayBlock = m("bloque-ceramico", "Bloque cerámico aligerado", "#C9785A")
    private val concreteBlock = m("bloque-hormigon", "Bloque de hormigón", "#A7A7A7")
    private val reinforcedConcrete = m("hormigon-armado", "Hormigón armado", "#7F858C")
    private val mortar = m("mortero", "Mortero", "#D6CFC0")
    private val plaster = m("yeso", "Enlucido de yeso", "#F2EBDD")
    private val plasterboard = m("placa-yeso", "Placa de yeso laminado", "#DCD6CA")
    private val mineralWool = m("lana-mineral", "Lana mineral", "#F2C94C")
    private val eps = m("eps", "Poliestireno expandido (EPS)", "#BFE3F2")
    private val xps = m("xps", "Poliestireno extruido (XPS)", "#8FC3E8")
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
