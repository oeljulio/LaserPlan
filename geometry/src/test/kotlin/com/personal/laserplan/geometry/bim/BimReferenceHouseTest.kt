package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.Locale
import java.util.zip.GZIPOutputStream
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Caso resuelto: vivienda entre medianeras de dos plantas en El Sauzal (proyecto
 * de ejecución publicado por la Universidad de La Laguna, repositorio RIULL,
 * 915/36969). Se modela con los mismos comandos que usa la aplicación y se
 * comparan sus cifras con las de la memoria. Coordenadas en mm: X a lo ancho de
 * la parcela (la medianera en X=8000), Y desde la calle hacia el fondo.
 */
class BimReferenceHouseTest {
    private var document = BimDocument.empty()

    private fun run(command: BimCommand) {
        document = BimCommandProcessor.execute(document, command).document
    }

    private fun p(x: Number, y: Number) = BimPoint2(x.toDouble(), y.toDouble())

    private fun rect(x0: Number, y0: Number, x1: Number, y1: Number) =
        listOf(p(x0, y0), p(x1, y0), p(x1, y1), p(x0, y1))

    private fun material(id: String): BimMaterialId {
        val materialId = BimMaterialId(id)
        if (document.material(materialId) == null) run(BimCommand.PutMaterial(BimSlabCatalog.material(materialId)!!))
        return materialId
    }

    private fun wallType(id: String, name: String, function: BimWallFunction, vararg layers: Pair<String, Double>) =
        BimWallTypeId(id).also { typeId ->
            val built = layers.map { (material, thickness) ->
                val role = when (material) {
                    "lana-mineral" -> BimLayerFunction.INSULATION
                    "bloque-hormigon" -> BimLayerFunction.STRUCTURE
                    else -> BimLayerFunction.FINISH
                }
                BimWallLayer(material(material), thickness, role)
            }
            run(BimCommand.PutWallType(BimWallType(typeId, name, function, layers.sumOf { it.second }, built)))
        }

    private val nodes = HashMap<Pair<BimLevelId, BimPoint2>, BimNodeId>()

    private fun node(level: BimLevelId, at: BimPoint2) = nodes.getOrPut(level to at) {
        BimNodeId("n" + (nodes.size + 1)).also { run(BimCommand.PutNode(BimNode(it, level, at))) }
    }

    private fun wall(
        id: String, level: BimLevelId, type: BimWallTypeId, a: BimPoint2, b: BimPoint2,
        height: Double, fixed: Boolean = true
    ) {
        run(
            BimCommand.PutWall(
                BimWall(
                    BimWallId(id), node(level, a), node(level, b), level, 0.0,
                    document.wallType(type)!!.thicknessMm, height, typeId = type, fixedHeight = fixed,
                    // Como al dibujar en la app: el muro apoya en el forjado, no en el solado.
                    onStructure = true,
                    // Las capas y los huecos se ordenan desde la cara exterior: en estas va a la derecha.
                    flipped = id == "pb-calle" || id == "pb-cocina" || id.startsWith("pb-medianera") ||
                        id.startsWith("pa-calle") || id.startsWith("pa-este")
                )
            )
        )
    }

    private fun style(
        id: String, name: String, type: BimOpeningType, operation: BimOpeningOperation,
        holeWidth: Double, holeHeight: Double, sill: Double, leaves: Int = 1, frame: Double = 30.0,
        shutter: BimShutter? = null, louvred: Boolean = false
    ): BimOpeningStyleId {
        val door = type == BimOpeningType.DOOR
        val style = if (door) {
            BimOpeningStyle(
                BimOpeningStyleId(id), name, type, operation, 1, holeWidth - 2 * frame, holeHeight - frame, 0.0,
                frame, null, 0.0, 40.0, 1.0, 1.0
            )
        } else {
            BimOpeningStyle(
                BimOpeningStyleId(id), name, type, operation, leaves, holeWidth, holeHeight, sill,
                60.0, 70.0, 50.0, 60.0, 60.0, 24.0
            )
        }
        run(BimCommand.PutOpeningStyle(style.copy(shutter = shutter, louvred = louvred)))
        return style.id
    }

    /** Hueco que empieza a [from] mm del nodo inicial de [wall]. */
    private fun opening(id: String, wall: String, style: BimOpeningStyleId, from: Double, sill: Double = 0.0) {
        val kind = document.openingStyle(style)!!
        val range = BimOpeningPlacement.freeRange(document, BimWallId(wall))
        check(from >= range.fromMm - 0.001 && from + kind.holeWidthMm <= range.toMm + 0.001) {
            "Hueco $id en $wall: ${from}+${kind.holeWidthMm} fuera de ${range.fromMm}..${range.toMm}"
        }
        run(
            BimOpeningPlacement.put(
                document,
                BimOpening(
                    BimOpeningId(id), BimWallId(wall), kind.category, from, kind.holeWidthMm,
                    BimSillHeight.Defined(sill), kind.holeHeightMm, styleId = style
                )
            )
        )
    }

    private fun column(id: String, name: String, level: BimLevelId, x: Int, y: Int, depth: Int, height: Double,
                       fixed: Boolean = false) = run(
        BimCommand.PutElement(
            BimColumn(
                BimBuildingId(id), name, level, p(x, y), false, 250.0, depth.toDouble(), 0.0, height,
                material("hormigon-armado"), fixedHeight = fixed
            )
        )
    )

    private fun beam(id: String, level: BimLevelId, a: BimPoint2, b: BimPoint2, width: Int, depth: Int,
                     startTop: Double? = null, endTop: Double? = null,
                     offset: Int = 0) = run(
        BimCommand.PutElement(
            BimBeam(
                BimBuildingId(id), id, level, a, b, width.toDouble(), depth.toDouble(),
                material("hormigon-armado"), startTop, endTop, offset.toDouble()
            )
        )
    )

    /**
     * Cerramiento del solar (PC-10): 13 + 8 + 3 m de bloque de 20 con pilaretes cada 3 m, correa de 10
     * y zapata corrida de 50×50 enrasada con el lindero. El lado del vial baja escalonado; la altura de
     * 1,60 m en las medianeras es un supuesto, el proyecto no la acota.
     */
    private fun boundary(pb: BimLevelId): List<BimStripFooting> {
        val block = wallType("cerca", "Bloque 20 de cerramiento", BimWallFunction.FACADE, "bloque-hormigon" to 200.0)
        fun segment(id: String, a: BimPoint2, b: BimPoint2, top: Double, offset: Double): BimStripFooting {
            run(
                BimCommand.PutWall(
                    BimWall(
                        BimWallId(id), node(pb, a), node(pb, b), pb, -630.0, 200.0, 630.0 + top,
                        typeId = block, fixedHeight = true, ringBeam = BimRingBeam(heightMm = 100.0)
                    )
                )
            )
            return BimStripFooting("ZC " + id, BimWallId(id), 500.0, 500.0, 630.0, offset)
        }
        fun post(id: String, x: Int, y: Int, top: Double) = run(
            BimCommand.PutElement(
                BimColumn(
                    BimBuildingId(id), id, pb, p(x, y), false, 200.0, 200.0, 0.0, top,
                    material("hormigon-armado"), fixedHeight = true
                )
            )
        )
        val strips = listOf(
            segment("cerca-vial1", p(100, 100), p(100, 3300), 1000.0, -150.0),
            segment("cerca-vial2", p(100, 3300), p(100, 6500), 1070.0, -150.0),
            segment("cerca-vial3", p(100, 6500), p(100, 9700), 1150.0, -150.0),
            segment("cerca-vial4", p(100, 9700), p(100, 12900), 1230.0, -150.0),
            segment("cerca-norte1", p(100, 12900), p(2700, 12900), 1600.0, -150.0),
            segment("cerca-norte2", p(2700, 12900), p(5300, 12900), 1600.0, -150.0),
            segment("cerca-norte3", p(5300, 12900), p(7900, 12900), 1600.0, -150.0),
            segment("cerca-este", p(7900, 10120), p(7900, 12900), 1600.0, 150.0)
        )
        listOf(
            Triple(100, 100, 1000.0), Triple(100, 3300, 1070.0), Triple(100, 6500, 1150.0),
            Triple(100, 9700, 1230.0), Triple(100, 12900, 1600.0), Triple(2700, 12900, 1600.0),
            Triple(5300, 12900, 1600.0), Triple(7900, 12900, 1600.0), Triple(7900, 10120, 1600.0)
        ).forEachIndexed { i, (x, y, top) -> post("cerca-p${i + 1}", x, y, top) }
        return strips
    }

    /**
     * Pluviales (PC-03 y memoria): cazoleta Ø80 en cada cubierta, canalón oculto al 1 % en la inclinada
     * y bajantes Ø63 que se desvían por el falso techo. Parrilla y fondo del canalón son supuestos.
     */
    private fun rainwater(pa: BimLevelId, top: BimLevelId) {
        fun put(piece: BimDrainage) = run(BimCommand.PutElement(piece))
        put(BimDrainage(
            BimBuildingId("canalon"), "Canalón 1", pa, p(7830, 345), BimDrainPart.GUTTER, 80.0,
            390.0, 190.0, p(2150, 345), 1.0
        ))
        fun drain(n: Int, level: BimLevelId, at: BimPoint2, turn: BimPoint2, ceiling: Double) {
            put(BimDrainage(BimBuildingId("sumidero$n"), "Sumidero $n", level, at, BimDrainPart.DRAIN, 80.0, 200.0))
            val elevation = document.level(level)!!.elevationMm
            val gutters = document.elements().filterIsInstance<BimDrainage>()
            val surface = BimDrainageGeometry.surface(document, level, at)!!
            val start = BimDrainageGeometry.outletAt(surface, gutters, at) - 150.0 - elevation
            put(BimDrainage(
                BimBuildingId("bajante$n"), "Bajante $n", level, at, BimDrainPart.DOWNPIPE, 63.0,
                route = listOf(BimPoint3(at.xMm, at.yMm, start), BimPoint3(at.xMm, at.yMm, -elevation))
            ).diverted(turn, ceiling - elevation))
        }
        drain(1, pa, p(2360, 345), p(2850, 4750), 5350.0)
        drain(2, top, p(2360, 6420), p(2850, 6420), 2600.0)
    }

    /**
     * Cerrajería (PC-15, PA-04 y memoria 3.8.5): barandilla B-1 de 2,80 × 0,85 a 5 cm del suelo del
     * acceso (-0,15), portón P-E de 2,30 × 1,40 a 15 cm del patio (-0,20) con hojas de 1,30 y 1,00, y
     * pasamanos Ø40 a 1,00 m a la derecha de la escalera. El relleno ciego del portón es un supuesto.
     */
    private fun metalwork(pb: BimLevelId) {
        run(BimCommand.PutElement(BimRailing(
            BimBuildingId("barandilla-b1"), "Barandilla B-1", pb, p(2750, 50), BimRailingKind.BARS,
            p(5550, 50), 900.0, -150.0, 50.0
        )))
        run(BimCommand.PutElement(BimGate(
            BimBuildingId("porton-pe"), "Portón P-E", pb, p(200, 100), p(2500, 100), 1400.0, -200.0, 150.0,
            firstLeafMm = 1300.0
        )))
        run(BimCommand.PutElement(BimRailing(
            BimBuildingId("pasamanos"), "Pasamanos", pb, p(7315, 250), BimRailingKind.HANDRAIL,
            heightMm = BimRailing.HANDRAIL_HEIGHT_MM, stairId = BimBuildingId("escalera")
        )))
    }

    private fun build() {
        val ground = document.levels().single()
        val pb = ground.id
        val pa = BimLevelId("planta-alta")
        val top = BimLevelId("cubierta")
        run(BimCommand.PutLevel(ground.copy(name = "Planta baja", heightMm = 2980.0)))
        run(BimCommand.PutLevel(BimLevel(pa, "Planta alta", 2980.0, 2870.0)))
        run(BimCommand.PutLevel(BimLevel(top, "Cubierta", 5850.0, 1800.0)))
        material("hormigon-armado")

        val facade = wallType(
            "fachada", "Fachada picón 25", BimWallFunction.FACADE,
            "mortero" to 15.0, "bloque-hormigon" to 150.0, "lana-mineral" to 60.0, "placa-yeso" to 25.0
        )
        val partition = wallType(
            "tabique", "Tabique PYL 10", BimWallFunction.PARTITION,
            "placa-yeso" to 25.0, "lana-mineral" to 50.0, "placa-yeso" to 25.0
        )
        val bathPartition = wallType(
            "tabique-banos", "Tabique PYL 12 entre baños", BimWallFunction.PARTITION,
            "placa-yeso" to 25.0, "lana-mineral" to 70.0, "placa-yeso" to 25.0
        )

        // Muros de planta baja, partidos en cada encuentro.
        val xa = 2625; val xr = 5675; val xt = 6860; val xc = 7855
        val y0 = 125; val yf = 1375; val yl = 4560; val ye = 6150; val yb = 9875
        fun low(id: String, type: BimWallTypeId, a: BimPoint2, b: BimPoint2) = wall(id, pb, type, a, b, 2600.0)
        low("pb-calle", facade, p(xr, y0), p(xc, y0))
        low("pb-acceso", facade, p(xr, y0), p(xr, yf))
        low("pb-cocina", facade, p(xa, yf), p(xr, yf))
        low("pb-oeste1", facade, p(xa, yf), p(xa, yl))
        low("pb-oeste2", facade, p(xa, yl), p(xa, ye))
        low("pb-oeste3", facade, p(xa, ye), p(xa, yb))
        low("pb-fondo", facade, p(xa, yb), p(xc, yb))
        low("pb-medianera1", facade, p(xc, y0), p(xc, 2350))
        low("pb-medianera2", facade, p(xc, 2350), p(xc, ye))
        low("pb-medianera3", facade, p(xc, ye), p(xc, yb))
        low("pb-lav-cocina1", partition, p(xa, yl), p(4550, yl))
        low("pb-lav-cocina2", partition, p(4550, yl), p(xr, yl))
        low("pb-cocina-pasillo", partition, p(xr, yf), p(xr, yl))
        low("pb-aseo-pasillo", partition, p(xr, yl), p(xr, ye))
        low("pb-aseo-lav", partition, p(4550, yl), p(4550, ye))
        low("pb-estar1", partition, p(xa, ye), p(4550, ye))
        low("pb-estar2", partition, p(4550, ye), p(xr, ye))
        low("pb-trastero-fondo", partition, p(xt, ye), p(xc, ye))
        low("pb-trastero-frente", partition, p(xt, 2350), p(xc, 2350))
        low("pb-trastero", partition, p(xt, 2350), p(xt, ye))

        // Planta alta.
        val xw = 2125; val xp = 3650; val xq = 4030; val xm = 4980
        val xa3 = 5930; val xa1 = 5890; val yc = 6500; val yr = 4400
        val y1 = 3040; val ym = 4950; val yd = 5940
        fun high(id: String, type: BimWallTypeId, a: BimPoint2, b: BimPoint2, height: Double = 2500.0,
                 fixed: Boolean = true) = wall(id, pa, type, a, b, height, fixed)
        // Bajo la cubierta inclinada las fachadas suben hasta ella; tras ella, hasta el forjado.
        high("pa-calle1", facade, p(xw, y0), p(xp, y0), height = 2470.0, fixed = false)
        high("pa-calle2", facade, p(xp, y0), p(xt, y0), height = 2470.0, fixed = false)
        high("pa-calle3", facade, p(xt, y0), p(xc, y0), height = 2470.0, fixed = false)
        high("pa-este1", facade, p(xc, y0), p(xc, yd), height = 2470.0, fixed = false)
        high("pa-este2", facade, p(xc, yd), p(xc, yc), height = 2570.0)
        high("pa-este3", facade, p(xc, yc), p(xc, yb), height = 2570.0)
        high("pa-oeste1", facade, p(xw, y0), p(xw, y1), height = 2470.0, fixed = false)
        high("pa-oeste2", facade, p(xw, y1), p(xw, yd), height = 2470.0, fixed = false)
        high("pa-oeste3", facade, p(xw, yd), p(xw, yc), height = 2570.0)
        high("pa-oeste4", facade, p(xw, yc), p(xw, yb), height = 2570.0)
        high("pa-fondo1", facade, p(xw, yb), p(xm, yb), height = 2570.0)
        high("pa-fondo2", facade, p(xm, yb), p(xc, yb), height = 2570.0)
        high("pa-dorms", partition, p(xm, yd), p(xm, yb))
        high("pa-pasillo1", partition, p(xw, yd), p(xq, yd))
        high("pa-pasillo2", partition, p(xq, yd), p(xm, yd))
        high("pa-pasillo3", partition, p(xm, yd), p(xa3, yd))
        high("pa-pasillo4", partition, p(xa3, yd), p(xc, yd))
        high("pa-principal1", partition, p(xp, ym), p(xq, ym))
        high("pa-principal2", partition, p(xq, ym), p(xa1, ym))
        high("pa-principal3", partition, p(xa1, ym), p(xt, ym))
        high("pa-escalera", partition, p(xt, y0), p(xt, ym))
        high("pa-banos1", partition, p(xp, y0), p(xp, y1))
        high("pa-banos2", partition, p(xp, y1), p(xp, yr))
        high("pa-banos3", partition, p(xp, yr), p(xp, ym))
        high("pa-entre-banos", bathPartition, p(xw, y1), p(xp, y1))
        high("pa-bano2", partition, p(xq, ym), p(xq, yd))
        // Armarios empotrados: frente de tabique y costado.
        high("arm2-costado", partition, p(xq, yd), p(xq, yc))
        high("arm2-frente", partition, p(xw, yc), p(xq, yc))
        high("arm3-costado", partition, p(xa3, yd), p(xa3, yc))
        high("arm3-frente", partition, p(xa3, yc), p(xc, yc))
        high("arm1-costado", partition, p(xa1, yr), p(xa1, ym))
        high("arm1-frente", partition, p(xp, yr), p(xa1, yr))
        // Antepecho sobre la azotea, bajo el extremo alto de la cubierta inclinada.
        wall("cub-luz", top, facade, p(xw, 6025), p(xc, 6025), 850.0)

        // Carpintería según las mediciones del caso.
        val d85 = style("p2", "P-2 0,85×2,10", BimOpeningType.DOOR, BimOpeningOperation.SWING, 850.0, 2100.0, 0.0)
        val d75 = style("p3", "P-3 0,75×2,10", BimOpeningType.DOOR, BimOpeningOperation.SWING, 750.0, 2100.0, 0.0)
        val entry = style("p1", "P-1 entrada 1,00×2,10", BimOpeningType.DOOR, BimOpeningOperation.SWING,
            1000.0, 2100.0, 0.0, frame = 50.0)
        val laundry = style("ps3", "PS-3 lamas 1,00×2,10", BimOpeningType.DOOR, BimOpeningOperation.SWING,
            1000.0, 2100.0, 0.0, louvred = true)
        // Memoria 3.8 y PC-15: contraventanas abatibles de lamas fijas, dibujadas abiertas.
        fun window(id: String, name: String, operation: BimOpeningOperation, w: Double, h: Double, sill: Double,
                   leaves: Int = 1, shutter: BimShutter? = null, louvred: Boolean = false) =
            style(id, name, BimOpeningType.WINDOW, operation, w, h, sill, leaves,
                shutter = shutter, louvred = louvred)
        val v1 = window("v1", "V-1 1,20×1,15", BimOpeningOperation.SLIDING, 1200.0, 1150.0, 1000.0, 2,
            BimShutter(1))
        val v2 = window("v2", "V-2 1,20×2,05", BimOpeningOperation.SWING, 1200.0, 2050.0, 50.0, 2,
            BimShutter(1))
        val v3 = window("v3", "V-3 1,00×2,05", BimOpeningOperation.SWING, 1000.0, 2050.0, 50.0,
            shutter = BimShutter(1, leafWidthMm = 1050.0))
        // V-4 (PA-03 y PC-05): tres huecos bajo la viga alta; el pilar P5 queda entre fijo y abatible.
        val v4Lamas = window("v4-lamas", "V-4 lamas 1,10×0,60", BimOpeningOperation.FIXED, 1100.0, 600.0, 208.0,
            louvred = true)
        val v4Fijo = window("v4-fijo", "V-4 fijo 2,50×0,60", BimOpeningOperation.FIXED, 2500.0, 600.0, 208.0)
        val v4Abatible =
            window("v4-abatible", "V-4 abatible 0,70×0,60", BimOpeningOperation.SWING, 700.0, 600.0, 208.0)
        val v5 = window("v5", "V-5 1,00×0,60", BimOpeningOperation.TILT_TURN, 1000.0, 600.0, 1500.0)
        val v6 = window("v6", "V-6 0,50×0,60", BimOpeningOperation.TILT_TURN, 500.0, 600.0, 1500.0)
        val pv1 = window("pv1", "PV-1 corredera 2,10×2,10", BimOpeningOperation.SLIDING, 2100.0, 2100.0, 0.0, 2,
            BimShutter(2))

        opening("o-entrada", "pb-acceso", entry, 125.0)
        opening("o-cocina", "pb-cocina", v1, 3800.0 - xa, 1000.0)
        opening("o-lavadero", "pb-oeste2", laundry, 60.0)
        opening("o-salon", "pb-fondo", pv1, 3950.0 - xa)
        opening("o-aseo", "pb-aseo-pasillo", d75, 4620.0 - yl)
        opening("o-v6", "pb-aseo-lav", v6, 5570.0 - yl, 1500.0)
        opening("o-trastero", "pb-trastero", d75, 5150.0 - 2350)
        run(BimCommand.PutOpening(BimOpening(BimOpeningId("o-paso-cocina"), BimWallId("pb-cocina-pasillo"),
            BimOpeningType.PASSAGE, 1500.0 - yf, 850.0, BimSillHeight.Defined(0.0), 2100.0)))
        run(BimCommand.PutOpening(BimOpening(BimOpeningId("o-paso-lavadero"), BimWallId("pb-lav-cocina1"),
            BimOpeningType.PASSAGE, 3500.0 - xa, 950.0, BimSillHeight.Defined(0.0), 2100.0)))

        opening("o-v2", "pa-calle2", v2, 4950.0 - xp, 50.0)
        opening("o-v5a", "pa-oeste1", v5, 1300.0 - y0, 1500.0)
        opening("o-v5b", "pa-oeste2", v5, 3800.0 - y1, 1500.0)
        opening("o-v3a", "pa-fondo1", v3, 3930.0 - xw, 50.0)
        opening("o-v3b", "pa-fondo2", v3, 5030.0 - xm, 50.0)
        // Cada hoja del par de V-3 abate hacia fuera: la segunda lleva la bisagra al otro lado.
        run(BimCommand.PutOpening(document.opening(BimOpeningId("o-v3b"))!!.copy(hingeAtEnd = true)))
        opening("o-d2", "pa-pasillo2", d85, 4080.0 - xq)
        opening("o-d3", "pa-pasillo3", d85, 5030.0 - xm)
        opening("o-dp", "pa-principal3", d85, 5940.0 - xa1)
        opening("o-bano1", "pa-banos1", d85, 260.0 - y0)
        opening("o-bano2", "pa-bano2", d85, 5020.0 - ym)
        fun wardrobe(id: String, name: String, width: Double) = style(
            id, name, BimOpeningType.DOOR, BimOpeningOperation.SLIDING, width, 2440.0, 0.0
        )
        opening("o-arm1", "arm1-frente", wardrobe("fa1", "FA-1 armario 2,14×2,44", 2140.0), 3700.0 - xp)
        opening("o-arm2", "arm2-frente", wardrobe("fa2b", "FA-2 armario 1,73×2,44", 1730.0), 2250.0 - xw)
        opening("o-arm3", "arm3-frente", wardrobe("fa2", "FA-2 armario 1,75×2,44", 1750.0), 5980.0 - xa3)
        opening("o-v4-lamas", "cub-luz", v4Lamas, 2900.0 - xw, 208.0)
        opening("o-v4-fijo", "cub-luz", v4Fijo, 4100.0 - xw, 208.0)
        opening("o-v4-abatible", "cub-luz", v4Abatible, 6900.0 - xw, 208.0)

        // Pilares: P4 y P5 son de 25×30.
        val places = listOf(
            Triple(2625, 125, 250), Triple(6775, 125, 250), Triple(7855, 125, 250),
            Triple(2625, 6050, 300), Triple(6775, 6050, 300), Triple(7855, 6025, 250),
            Triple(2625, 9875, 250), Triple(6775, 9875, 250), Triple(7855, 9875, 250)
        )
        places.forEachIndexed { i, (x, y, depth) ->
            val n = i + 1
            column("pb$n", "P$n", pb, x, y, depth, 2600.0)
            // De planta alta: P1-P3 hasta la cubierta inclinada; el resto hasta lo que tienen encima.
            column("pa$n", "P$n alta", pa, x, y, depth, 2496.0, fixed = n <= 3)
        }
        (4..6).forEach {
            val (x, y, depth) = places[it - 1]
            // PE-01 y PE-06: del forjado 2 al 3 todos son de 25×25 y P4 a P6 van en el eje 6025.
            column("cub$it", "P$it cubierta", top, x, 6025, 250, 850.0, fixed = true)
        }

        // Cimentación de la planta baja.
        fun id(n: Int) = BimBuildingId("pb$n")
        val pads = listOf(
            BimPad("Z1", listOf(id(1)), 1400.0, 800.0, 500.0, -5.0, 275.0),
            BimPad("Z2-3", listOf(id(2), id(3)), 2000.0, 1200.0, 500.0, 205.0, 475.0),
            BimPad("Z4", listOf(id(4)), 1400.0, 1400.0, 500.0, -5.0, 0.0),
            BimPad("Z5-6", listOf(id(5), id(6)), 2000.0, 1400.0, 500.0, 205.0, 0.0),
            BimPad("Z7", listOf(id(7)), 1400.0, 1400.0, 500.0, -5.0, 5.0),
            BimPad("Z8-9", listOf(id(8), id(9)), 2000.0, 1400.0, 500.0, 205.0, 5.0)
        )
        // En la medianera (pilares 3, 6 y 9) se desvían para no invadir la parcela vecina.
        // La riostra de la calle va enrasada con la parcela (PE-01).
        fun flush(a: Int, b: Int) = if (a == 1 && b == 2 || a % 3 == 0 && b % 3 == 0) 75.0 else 0.0
        fun va(a: Int, b: Int) = BimTieBeam("VA $a-$b", id(a), id(b), 400.0, 400.0, 1300.0, flush(a, b))
        fun vc(a: Int, b: Int) = BimTieBeam("VC $a-$b", id(a), id(b), 400.0, 500.0, 1200.0, flush(a, b))
        val ties = listOf(va(1, 2), va(4, 5), va(7, 8), va(4, 7), va(5, 8), va(6, 9), vc(1, 4), vc(2, 5), vc(3, 6))
        val strips = boundary(pb)
        run(
            BimCommand.PutLevel(
                document.level(pb)!!.copy(
                    foundation = BimFoundation(
                        slabMm = 150.0, gravelMm = 200.0, footingTopMm = 1200.0, automaticBeams = false,
                        // Memoria 3.3.1 y PIV-03: forjado sanitario con cuatro rejillas, dos al fondo y dos al oeste.
                        sanitary = BimSanitaryFloor(
                            vents = listOf(
                                BimVent("V1", p(3000, 10000)), BimVent("V2", p(7300, 10000)),
                                BimVent("V3", p(2500, 7000)), BimVent("V4", p(2500, 2260))
                            )
                        ),
                        pads = pads, ties = ties, blindingMm = 100.0, strips = strips
                    )
                )
            )
        )

        // Forjados.
        val joist = BimSlabTypeId("forjado-25-5")
        run(BimCommand.PutSlabType(BimSlabType(
            joist, "Forjado unidireccional 25+5", BimSlabUse.INTERMEDIATE,
            listOf(BimWallLayer(material("forjado-uni-hormigon"), 300.0, BimLayerFunction.STRUCTURE))
        )))
        // Memoria 3.5.2, planta alta: lana mineral 25, mortero autonivelante y baldosa con su adhesivo.
        val paved = BimSlabTypeId("forjado-25-5-pavimento")
        run(BimCommand.PutSlabType(BimSlabType(
            paved, "Forjado 25+5 con pavimento", BimSlabUse.INTERMEDIATE,
            listOf(
                BimWallLayer(material("gres"), 15.0, BimLayerFunction.FINISH),
                BimWallLayer(material("mortero"), 40.0, BimLayerFunction.FINISH),
                BimWallLayer(material("lana-mineral"), 25.0, BimLayerFunction.INSULATION),
                BimWallLayer(material("forjado-uni-hormigon"), 300.0, BimLayerFunction.STRUCTURE)
            )
        )))
        // Memoria 3.4.2 y PIS-01: solera del patio en L a -0,20, sobre 20 de grava.
        val yard = BimSlabTypeId("solera-patio")
        run(BimCommand.PutSlabType(BimSlabType(
            yard, "Solera de patio con gres", BimSlabUse.GROUND,
            listOf(
                BimWallLayer(material("gres"), 10.0, BimLayerFunction.FINISH),
                BimWallLayer(material("mortero"), 30.0, BimLayerFunction.FINISH),
                BimWallLayer(material("hormigon-masa"), 150.0, BimLayerFunction.STRUCTURE),
                BimWallLayer(material("grava"), 200.0, BimLayerFunction.FINISH)
            )
        )))
        run(BimCommand.PutSlab(BimSlab(
            BimSlabId("patio"), "Solera de patio", pb, p(1350, 5000), 390.0, -200.0, yard,
            outline = listOf(
                p(200, 200), p(2500, 200), p(2500, 10000), p(7800, 10000), p(7800, 12800), p(200, 12800)
            )
        )))
        run(BimCommand.PutElement(BimDrainage(
            BimBuildingId("sumidero-patio"), "Sumidero del patio", pb, p(4000, 11400), BimDrainPart.DRAIN,
            75.0, 200.0
        )))
        run(BimCommand.PutSlab(BimSlab(
            BimSlabId("f1"), "Forjado 1 (25+5)", pa, p(5000, 5000), 380.0, 0.0, paved,
            outline = rect(2000, 0, 7980, 10000)
        )))
        run(BimCommand.PutSlab(BimSlab(
            BimSlabId("f2"), "Forjado 2 (25+5)", top, p(5000, 8000), 300.0, 0.0, joist,
            outline = rect(2000, 5900, 7980, 10000)
        )))
        run(BimCommand.PutElement(BimSlabHole(
            BimBuildingId("hueco-escalera"), "Hueco de escalera", pa, p(7315, 2625), 830.0, 4750.0, 0.0
        )))
        run(BimCommand.PutElement(BimStair(
            BimBuildingId("escalera"), "Escalera", pb, p(7315, 250), BimStairShape.STRAIGHT, 90.0, 830.0,
            2980.0, 16, 280.0, cutsSlab = false, restrictedUse = true, startLandingMm = 830.0
        )))

        // Cubiertas: faldón hacia la calle (forjado 3) y azotea de grava sobre el forjado 2.
        // PC-04: forjado de 30 de +5,45 a +5,75 y, encima, teja, rastreles, placa y panel (18,5 cm).
        // El peto del alero corona en +6,40.
        val tiled = BimSlabTypeId("cubierta-teja")
        run(BimCommand.PutSlabType(BimSlabType(
            tiled, "Cubierta de teja sobre forjado 25+5", BimSlabUse.ROOF,
            listOf(
                BimWallLayer(material("teja-ceramica"), 75.0, BimLayerFunction.FINISH),
                BimWallLayer(material("camara-aire"), 20.0, BimLayerFunction.CAVITY),
                BimWallLayer(material("lamina-bituminosa"), 24.0, BimLayerFunction.WATERPROOFING),
                BimWallLayer(material("xps"), 66.0, BimLayerFunction.INSULATION),
                BimWallLayer(material("hormigon-armado"), 294.0, BimLayerFunction.STRUCTURE)
            )
        )))
        run(BimCommand.PutElement(BimRoof(
            BimBuildingId("cubierta-inclinada"), "Cubierta de teja", pa, p(5000, 3000), BimRoofForm.SHED,
            20.8, 90.0, 0.0, 5450.0 - 2980.0, 479.0, tiled, outline = rect(2000, 0, 7980, 6150),
            parapetMm = 650.0, parapetFinish = BimParapetFinish()
        )))
        // PC-12: grava 10 cm, aislamiento 4, dos láminas y formación de pendiente. El forjado 2 va aparte
        // y los geotextiles, sin grueso apreciable, no se modelan.
        val gravelled = BimSlabTypeId("azotea-grava")
        run(BimCommand.PutSlabType(BimSlabType(
            gravelled, "Azotea invertida con grava", BimSlabUse.ROOF,
            listOf(
                BimWallLayer(material("grava"), 100.0, BimLayerFunction.FINISH),
                BimWallLayer(material("xps"), 40.0, BimLayerFunction.INSULATION),
                BimWallLayer(material("lamina-bituminosa"), 8.0, BimLayerFunction.WATERPROOFING),
                BimWallLayer(material("hormigon-pendientes"), 102.0, BimLayerFunction.FINISH)
            )
        )))
        run(BimCommand.PutElement(BimRoof(
            BimBuildingId("azotea"), "Azotea de grava", top, p(5000, 8000), BimRoofForm.FLAT, 0.0, 0.0,
            0.0, 0.0, 250.0, gravelled, outline = rect(2000, 6150, 7980, 10000), parapetMm = 300.0,
            maintenanceOnly = true, parapetFinish = BimParapetFinish()
        )))
        // PIS-01: rebosadero Ø50 en el peto trasero, a 12,5 cm sobre la grava.
        val overflow = BimDrainageGeometry.overflowAt(rect(2000, 6150, 7980, 10000), p(5000, 9900))!!
        run(BimCommand.PutElement(BimDrainage(
            BimBuildingId("rebosadero"), "Rebosadero", top, overflow.first, BimDrainPart.OVERFLOW,
            BimDrainage.OVERFLOW_MM, depthMm = BimDrainage.OVERFLOW_HEIGHT_MM, end = overflow.second,
            slopePercent = 1.0
        )))

        // Vigas planas del forjado 1 (desde planta baja) y del forjado 2 (desde planta alta).
        fun grid(prefix: String, level: BimLevelId, rows: List<Int>) {
            // PE-04: las vigas de 40 van enrasadas con la cara exterior de sus pilares (A y C) y
            // la B con la cara del hueco de escalera; las de 30 de fachada, igual.
            listOf(Triple("A", 2625, -75), Triple("B", 6775, 75)).forEach { (name, x, offset) ->
                rows.zipWithNext().forEach { (a, b) ->
                    beam("$prefix-$name-$a", level, p(x, a), p(x, b), 400, 300, offset = offset)
                }
            }
            rows.zipWithNext().forEach { (a, b) ->
                val width = if (a == 125) 250 else 400
                beam("$prefix-C-$a", level, p(7855, a), p(7855, b), width, 300, offset = if (a == 125) 0 else 75)
            }
            rows.forEach { y ->
                val offset = if (y == 125) 25 else if (y == 9875) -25 else 0
                beam("$prefix-fila$y-1", level, p(2625, y), p(6775, y), 300, 300, offset = offset)
                beam("$prefix-fila$y-2", level, p(6775, y), p(7855, y), 250, 300)
            }
        }
        grid("f1", pb, listOf(125, 6050, 9875))
        grid("f2", pa, listOf(6050, 9875))

        // Vigas del forjado 3, inclinadas de la calle hacia atrás (cara superior sobre la planta alta).
        // 5 cm por debajo de la teja para que no asomen.
        fun roofTop(y: Int) = 5700.0 + 0.208 * y - 2980.0
        listOf(Triple("A", 2625, -75), Triple("B", 6775, 75), Triple("C", 7855, 75)).forEach { (name, x, offset) ->
            beam("f3-$name", pa, p(x, 125), p(x, 6025), 400, 250, roofTop(125), roofTop(6025), offset)
        }
        // El zuncho alto conserva su cota (la V-4 queda justo debajo) y va en el eje de sus pilares.
        listOf(125 to 125, 6025 to 6050).forEach { (y, level) ->
            beam("f3-fila$y-1", pa, p(2625, y), p(6775, y), 250, 300, roofTop(level), roofTop(level))
            beam("f3-fila$y-2", pa, p(6775, y), p(7855, y), 250, 300, roofTop(level), roofTop(level))
        }

        // Parcela; su cerramiento va con la cimentación.
        run(BimCommand.PutSite(BimSite(municipality = "El Sauzal", parcel = rect(0, 0, 8000, 13000))))

        // El estar y el pasillo no tienen pared entre ellos: una línea separa los recintos.
        run(BimCommand.PutDrafting(BimRoomSeparator(
            BimDraftingId("sep-estar"), pb, p(xr, ye), p(xt, ye)
        )))

        // Recintos: se colocan en la zona de muros que contiene cada punto.
        listOf(
            pb to listOf("Estar-comedor" to p(4000, 8000), "Cocina" to p(4200, 3000), "Lavadero" to p(3600, 5400),
                "Aseo" to p(5100, 5500), "Trastero" to p(7300, 4000), "Pasillo planta baja" to p(6300, 4000)),
            pa to listOf("Dormitorio 2" to p(3200, 8000), "Dormitorio 3" to p(6400, 8000),
                "Dormitorio principal" to p(5200, 2500), "Baño 1" to p(2900, 1500), "Baño 2" to p(2900, 4000),
                "Pasillo" to p(6000, 5400))
        ).forEach { (level, rooms) ->
            val faces = BimRoomGeometry.faces(
                BimLevelGeometry.of(document, level).regions,
                document.draftingItems().filterIsInstance<BimRoomSeparator>().filter { it.levelId == level }
            )
            rooms.forEach { (name, at) ->
                val face = faces.firstOrNull { BimRoomGeometry.shellAt(listOf(it.outerRing), at) != null }
                if (face == null) println("CIFRA recinto $name: SIN ZONA CERRADA")
                else {
                    println(line("recinto $name (m2)", face.areaMm2 / 1e6))
                    run(BimCommand.PutSpace(BimRoomCommands.create(document, level, face, name)))
                }
            }
        }
        rainwater(pa, top)
        metalwork(pb)
        finishes(pb, pa)
    }

    /** Falsos techos (memoria 3.5.3), alicatados (3.6.2) e imbornal del patio lateral (PIS-01). */
    private fun finishes(pb: BimLevelId, pa: BimLevelId) {
        fun put(element: BimBuildingElement) = run(BimCommand.PutElement(element))
        fun ceiling(
            id: String, level: BimLevelId, at: BimPoint2, height: Double?, wet: Boolean = false,
            trapdoors: List<BimPoint2> = emptyList()
        ) = put(BimCeiling(
            BimBuildingId("ft-$id"), "Falso techo $id", level, at, height,
            if (wet) BimCeilingFinish.MOISTURE else BimCeilingFinish.PLASTERBOARD, trapdoors = trapdoors
        ))
        ceiling("estar", pb, p(4000, 8000), 2500.0)
        ceiling("pasillo-pb", pb, p(6300, 4000), 2500.0)
        ceiling("aseo", pb, p(5100, 5500), 2500.0, wet = true)
        ceiling("cocina", pb, p(4200, 3000), 2400.0, wet = true)
        ceiling("lavadero", pb, p(3600, 5400), 2400.0, wet = true)
        ceiling("principal", pa, p(5200, 2500), null)
        ceiling("pasillo-pa", pa, p(6000, 5400), null)
        ceiling("bano1", pa, p(2900, 1500), 2300.0, wet = true, trapdoors = listOf(p(2900, 2300)))
        ceiling("bano2", pa, p(2900, 4000), 2300.0, wet = true, trapdoors = listOf(p(2900, 3600)))
        ceiling("dormitorio2", pa, p(3200, 8000), 2500.0)
        ceiling("dormitorio3", pa, p(6400, 8000), 2500.0)
        // Bajo el forjado 1: friso a 50 cm del forjado, cerrado con bloque en sus lados libres.
        put(BimCeiling(
            BimBuildingId("ft-exterior"), "Techo exterior", pb, p(2250, 3000), 2100.0, BimCeilingFinish.WOOD,
            outline = listOf(p(2000, 0), p(5550, 0), p(5550, 1250), p(2500, 1250), p(2500, 10000), p(2000, 10000)),
            fascia = true
        ))
        listOf(
            Triple("cocina", pb, p(4200, 3000)), Triple("lavadero", pb, p(3600, 5400)),
            Triple("aseo", pb, p(5100, 5500)), Triple("bano1", pa, p(2900, 1500)),
            Triple("bano2", pa, p(2900, 4000))
        ).forEach { (name, level, at) ->
            put(BimTiling(BimBuildingId("al-$name"), "Alicatado $name", level, at))
        }
        put(BimDrainage(
            BimBuildingId("imbornal"), "Imbornal del patio lateral", pb, p(200, 5000), BimDrainPart.CHANNEL,
            BimDrainage.CHANNEL_OUTLET_MM, BimDrainage.CHANNEL_WIDTH_MM, BimDrainage.CHANNEL_DEPTH_MM, p(2500, 5000)
        ))
    }

    private fun line(name: String, value: Double) = "CIFRA " + name + ": " + String.format(Locale.ROOT, "%.3f", value)

    private fun area(ring: List<BimPoint2>) = abs(BimRoomGeometry.signedArea(ring))

    private fun volumeM3(solid: BimFoundationSolid) = solid.rings.mapIndexed { index, ring ->
        if (index == 0) area(ring) else -area(ring)
    }.sum() * (solid.topMm - solid.bottomMm) / 1e9

    @Test
    fun finishesFollowTheRoomsAndTheDrainsSitInTheirLayers() {
        build()
        fun element(id: String) = document.element(BimBuildingId(id))!!
        val scene = BimSceneBuilder.build(document)
        fun points(id: String, kind: BimMeshKind) =
            scene.meshes.filter { it.elementId == id && it.kind == kind }.flatMap { it.triangles }

        // Cada techo queda a su altura sobre su planta.
        for ((id, height) in listOf("ft-estar" to 2500.0, "ft-cocina" to 2400.0, "ft-bano1" to 2980.0 + 2300.0,
            "ft-exterior" to 2100.0)) {
            assertEquals(id, height, points(id, BimMeshKind.CEILING).minOf { it.zMm }, 0.01)
        }
        // El inclinado sube con la cubierta, 7 cm bajo ella.
        val sloped = points("ft-principal", BimMeshKind.CEILING)
        assertTrue(sloped.maxOf { it.zMm } - sloped.minOf { it.zMm } > 300.0)
        val roof = element("cubierta-inclinada") as BimRoof
        val face = BimBuildingGeometry.faces(roof, roof.outline).single()
        val eave = 2980.0 + roof.baseOffsetMm
        val board = BimCeiling.BOARD_MM
        sloped.forEach {
            val under = eave + face.heightAt(BimPoint2(it.xMm, it.yMm)) - BimCeiling.DROP_MM
            assertTrue(abs(it.zMm - under) < 0.01 || abs(it.zMm - under - board) < 0.01)
        }
        // La trampilla resta su hueco y vuelve a taparlo con su tapa.
        val bath = element("ft-bano1") as BimCeiling
        val closed = BimFinishGeometry.ceilingAreaMm2(document, bath.copy(trapdoors = emptyList()))
        assertEquals(closed - 300.0 * 300.0, BimFinishGeometry.ceilingAreaMm2(document, bath), 1.0)
        assertTrue(points("ft-exterior", BimMeshKind.PARAPET).isNotEmpty())
        assertEquals(2600.0, points("ft-exterior", BimMeshKind.PARAPET).maxOf { it.zMm }, 0.01)

        // Alicatado: los paños siguen las paredes y descuentan puertas y ventanas.
        var total = 0.0
        for (name in listOf("cocina", "lavadero", "aseo", "bano1", "bano2")) {
            val tiling = element("al-$name") as BimTiling
            val area = BimFinishGeometry.tilingAreaMm2(document, tiling) / 1e6
            total += area
            println(line("alicatado $name m2", area))
            val panels = BimFinishGeometry.tilePanels(document, tiling)
            assertTrue(name, panels.isNotEmpty() && panels.all { it.topMm <= 2300.0 + 0.01 && it.bottomMm >= 0.0 })
            assertTrue(name, points("al-$name", BimMeshKind.TILING).isNotEmpty())
        }
        println(line("alicatado total m2 a 2,30 (proyecto 61,45 a 2,20)", total))
        val aseo = element("al-aseo") as BimTiling
        val room = BimFinishGeometry.room(document, aseo.levelId, aseo.location)!!
        val around = room.first.indices.sumOf { room.first[it].distanceTo(room.first[(it + 1) % room.first.size]) }
        // El aseo tiene su puerta de 0,75 × 2,10 y la ventana V-6 de 0,50 × 0,60 al lavadero.
        assertEquals((around * 2300.0 - 750.0 * 2100.0 - 500.0 * 600.0) / 1e6, BimFinishGeometry.tilingAreaMm2(document, aseo) / 1e6, 0.05)

        // La cazoleta apoya en la lámina, 140 mm bajo la grava, y su paragravillas asoma sobre ella.
        val drain = document.elements().filterIsInstance<BimDrainage>().first {
            it.part == BimDrainPart.DRAIN && it.levelId != BimLevelId("planta-alta") && it.id.value != "sumidero-patio"
        }
        val surface = BimDrainageGeometry.surface(document, drain.levelId, drain.location)!!
        val top = surface.topAt(drain.location)
        val seat = BimDrainageGeometry.recess(surface, emptyList(), drain.location)!!
        assertEquals(top - 140.0, seat, 0.01)
        val bowl = points(drain.id.value, BimMeshKind.DRAINAGE)
        assertEquals(top + 70.0, bowl.maxOf { it.zMm }, 0.01)
        assertEquals(seat - 210.0, bowl.minOf { it.zMm }, 0.01)

        // El imbornal queda enrasado con la solera y la corta para alojarse.
        val channel = points("imbornal", BimMeshKind.DRAINAGE)
        assertEquals(-200.0, channel.maxOf { it.zMm }, 0.01)
        assertTrue(points("patio", BimMeshKind.SLAB).any { abs(it.zMm + 300.0) < 0.01 })

        // Todo se guarda y se vuelve a leer igual.
        val text = BimNativeCodec.encode(document)
        assertEquals(36, BimNativeCodec.schemaVersionOf(text))
        assertEquals(document.elements().toSet(), BimNativeCodec.decode(text).elements().toSet())
    }

    @Test
    fun theReferenceHouseIsBuiltAndItsFiguresCompared() {
        build()
        val level = document.levels().minBy { it.elevationMm }
        val solids = BimFoundationGeometry.solids(document, level)
        val footings = solids.filter { it.part == BimFoundationPart.FOOTING && it.strip == null }.sumOf(::volumeM3)
        val corridas = solids.filter { it.strip != null }.sumOf(::volumeM3)
        val limpieza = solids.filter { it.part == BimFoundationPart.BLINDING }.sumOf(::volumeM3)
        println(line("zapata corrida m3 (proyecto 6,00)", corridas))
        println(line("limpieza m3 (proyecto 2,46 + 1,20)", limpieza))
        println(line("zapatas m3 (proyecto 6,52)", footings))
        println(line("riostras m3 (proyecto 5,03)",
            solids.filter { it.part == BimFoundationPart.BEAM }.sumOf(::volumeM3)))
        println(line("solera m3", solids.filter { it.part == BimFoundationPart.SLAB }.sumOf(::volumeM3)))
        // Forjado sanitario: solera a -0,85, como en los planos.
        assertEquals(-850.0, solids.filter { it.part == BimFoundationPart.SLAB }.maxOf { it.topMm }, 1e-6)
        assertEquals(-95.0, solids.filter { it.part == BimFoundationPart.DECK }.maxOf { it.topMm }, 1e-6)
        // PE-13: la losa de la escalera baja por la cámara hasta la losa sanitaria desde la cimentación.
        val support = solids.filter { it.part == BimFoundationPart.STAIR_SUPPORT }
        assertEquals(-195.0, support.maxOf { it.topMm }, 1e-6)
        println("apoyo de escalera de " + support.minOf { it.bottomMm } + " a " + support.maxOf { it.topMm })
        assertTrue(support.minOf { it.bottomMm } <= -850.0)
        BimSanitaryGeometry.summary(document, level).forEach { println("CIFRA sanitario $it") }
        val columns = BimStoreys.columns(document)
        // Como en obra: el pilar de abajo acaba en el forjado y el de arriba arranca ahí, sin hueco.
        val lower = columns.single { it.column.name == "P9" }
        val upper = columns.single { it.column.name == "P9 alta" }
        assertEquals(2900.0, lower.top, 1.0)
        assertEquals(lower.top, upper.base, 1.0)
        println(line("pilares m3 desde zapata (proyecto 3,94)",
            columns.filterNot { it.column.id.value.startsWith("cerca") }.sumOf { area(it.footprint) * (it.top - it.base) } / 1e9))
        columns.sortedBy { it.column.id.value }.forEach {
            println(line("pilar ${it.column.id.value} base", it.base / 1000.0) + " remate " + it.top / 1000.0)
        }
        assertTrue(document.elements().filterIsInstance<BimRoof>().all { it.typeId != null })
        val scene = BimSceneBuilder.build(document)
        scene.meshes.groupBy { it.elementId }.toSortedMap().forEach { (id, meshes) ->
            val points = meshes.flatMap { it.triangles }
            if (points.isNotEmpty()) println(
                "CIFRA pieza $id " + meshes.map { it.kind }.distinct() + " z " +
                    points.minOf { it.zMm }.toInt() + ".." + points.maxOf { it.zMm }.toInt()
            )
        }
        BimDocumentValidator.validate(document).forEach { println("CIFRA aviso ${it.code} ${it.message}") }

        assertEquals(6.52, footings, 0.005)
        assertTrue("zapata corrida $corridas", corridas in 5.4..6.1)
        assertTrue("limpieza $limpieza", limpieza in 3.3..3.9)
        // El pilarete arranca de la zapata corrida y no tiene zapata propia.
        assertEquals(-630.0, columns.single { it.column.id.value == "cerca-p1" }.base, 1.0)
        assertEquals(2, scene.meshes.count { it.elementId.startsWith("bajante") })
        // El canalón apoya en el forjado: ni entra en él ni, por tanto, en sus vigas.
        val roof = BimDrainageGeometry.surface(document, BimLevelId("planta-alta"), p(5000, 345))!!
        val gutter = document.element(BimBuildingId("canalon")) as BimDrainage
        val bed = BimDrainageGeometry.gutterBottom(gutter, roof)
        BimDrainageGeometry.gutterRing(gutter).forEach { corner ->
            assertTrue("canalón en el forjado $corner", bed(corner) >= roof.topAt(corner) - roof.coveringMm!! - 0.5)
        }
        val beamTops = scene.meshes.filter { it.kind == BimMeshKind.BEAM && it.elementId.startsWith("f3-") }
            .flatMap { it.triangles }.filter { it.xMm in 2150.0..7830.0 && it.yMm in 150.0..540.0 }
        beamTops.forEach {
            val at = BimPoint2(it.xMm, it.yMm)
            assertTrue("viga dentro del canalón: ${it.zMm} > ${bed(at)}", it.zMm <= bed(at) + 0.5)
        }
        // Nada de la cubierta asoma por encima del fondo del canalón.
        val gutterArea = BimDrainageGeometry.gutterRing(gutter)
        scene.meshes.filter { it.elementId == "cubierta-inclinada" && it.kind == BimMeshKind.ROOF }
            .flatMap { it.triangles }.chunked(3).forEach { t ->
                val at = BimPoint2(t.sumOf { it.xMm } / 3.0, t.sumOf { it.yMm } / 3.0)
                if (BimRoomGeometry.shellAt(listOf(gutterArea), at) != null) {
                    val z = t.sumOf { it.zMm } / 3.0
                    assertTrue("cubierta dentro del canalón en $at: $z > ${bed(at)}", z <= bed(at) + 0.5)
                }
            }
        // El canto del forjado bajo el peto es hormigón, no teja.
        assertTrue(scene.meshes.any {
            it.elementId == "cubierta-inclinada" && it.kind == BimMeshKind.SLAB && it.triangles.isNotEmpty()
        })
        // En la esquina del solar el pilarete sube entero: el zuncho más bajo muere contra él.
        val corner = scene.meshes.single { it.elementId == "cerca-p5" }.triangles.map { Math.round(it.zMm) }
        assertTrue("pilarete troceado: ${corner.distinct().sorted()}", corner.none { it in 1100L..1400L })
        // PC-04: el peto del alero corona en +6,40.
        val eave = scene.meshes.filter { it.elementId == "cubierta-inclinada" && it.kind == BimMeshKind.PARAPET }
            .flatMap { it.triangles }.filter { it.yMm < 1.0 }.maxOf { it.zMm }
        assertEquals(6400.0, eave, 10.0)
        // La albardilla del alero vuela entera sobre el canalón, que no llega hasta ella.
        val coping = scene.meshes.filter {
            it.elementId == "cubierta-inclinada" && it.kind == BimMeshKind.PARAPET &&
                it.materialId == BimMaterialId("gres")
        }.flatMap { it.triangles }.filter { it.yMm < 300.0 }.maxOf { it.yMm }
        assertEquals(195.0, coping, 1.0)
        // Las correas escalonadas del solar no trocean los pilares de la casa.
        val cuts = scene.meshes.single { it.elementId == "pb3" }.triangles.map { Math.round(it.zMm) }
        assertTrue("pilar troceado: ${cuts.distinct().sorted()}", cuts.none { it in 850L..1650L })
        val encoded = BimNativeCodec.encode(document)
        assertEquals(document.walls().size, BimNativeCodec.decode(encoded).walls().size)
        assertTrue(scene.meshes.isNotEmpty())
        // PC-06: el tabique del trastero muere bajo la losa de la escalera, a unos 82 cm.
        val closing = scene.meshes.filter { it.elementId == "pb-trastero-frente" }.flatMap { it.triangles }
            .chunked(3).filter { t -> t.sumOf { it.xMm } / 3.0 in 6950.0..7700.0 }
            .flatten().maxOf { it.zMm }
        println("CIFRA tabique bajo escalera $closing")
        assertTrue("tabique bajo escalera: $closing", closing in 800.0..900.0)
        // PE-13: el último peldaño llega al borde del hueco, a 5,00 m.
        val stair = document.elements().filterIsInstance<BimStair>().single()
        assertEquals(5000.0, BimBuildingGeometry.steps(stair).maxOf { step -> step.ring.maxOf { it.yMm } }, 1e-6)
        // La viga alta hace de dintel de la V-4: no queda dintel dentro de ella.
        assertTrue(scene.meshes.none { it.elementId == "cub-luz" && it.kind == BimMeshKind.LINTEL })
        // Ninguna viga ni riostra sale de la parcela (x de 2,00 a 7,98; calle en y = 0).
        val structure = scene.meshes.filterNot { it.elementId.startsWith("cerca") }
            .filter { it.kind == BimMeshKind.BEAM || "tie:" in it.elementId }
            .flatMap { it.triangles }
        assertTrue("x ${structure.minOf { it.xMm }}", structure.minOf { it.xMm } >= 1999.0)
        assertTrue("x ${structure.maxOf { it.xMm }}", structure.maxOf { it.xMm } <= 7981.0)
        assertTrue("y ${structure.minOf { it.yMm }}", structure.minOf { it.yMm } >= -1.0)
        // La pared de la calle muere bajo su viga.
        // Fuera de la viga (voladizo, x < 2,50) sigue hasta la teja.
        val front = scene.meshes.filter { it.elementId.startsWith("pa-calle") && it.kind == BimMeshKind.WALL }
            .flatMap { it.triangles }.chunked(3).filter { t -> t.sumOf { it.xMm } / 3.0 in 2600.0..7900.0 }
            .flatten().maxOf { it.zMm }
        println("CIFRA pared de calle hasta $front")
        assertTrue("pared de calle bajo viga: $front", front <= 5427.0)
        // El pavimento de planta alta no sigue por debajo de la pared de la calle.
        val finish = scene.meshes.filter { it.kind == BimMeshKind.SLAB }.flatMap { it.triangles }.chunked(3)
            .filter { t ->
                t.all { it.zMm in 2900.5..2980.5 } && t.sumOf { it.yMm } / 3.0 in 1.0..249.0 &&
                    t.sumOf { it.xMm } / 3.0 in 2300.0..7600.0
            }
        assertTrue("pavimento bajo pared: ${finish.size}", finish.isEmpty())
        fun metal(id: String) = scene.meshes.single { it.elementId == id && it.kind == BimMeshKind.RAILING }
            .triangles
        // PC-15: B-1 de 2,80 m, corona a 0,90 del acceso y arranca a 0,05.
        val guard = metal("barandilla-b1")
        assertEquals(2800.0, guard.maxOf { it.xMm } - guard.minOf { it.xMm }, 1e-6)
        assertEquals(750.0, guard.maxOf { it.zMm }, 1e-6)
        assertEquals(-100.0, guard.minOf { it.zMm }, 1e-6)
        // P-E: 2,30 m con 10 mm de juego en los extremos, de -0,05 a +1,35.
        val gate = metal("porton-pe")
        assertEquals(2290.0, gate.maxOf { it.xMm } - gate.minOf { it.xMm }, 1e-6)
        assertEquals(-50.0, gate.minOf { it.zMm }, 1e-6)
        assertEquals(1350.0, gate.maxOf { it.zMm }, 1e-6)
        // El pasamanos sube con la escalera sin salir de ella y a 4 cm de su borde.
        val handrail = metal("pasamanos")
        assertEquals(7690.0, handrail.filter { it.xMm < 7700.0 }.maxOf { it.xMm }, 0.5)
        assertEquals(7730.0, handrail.maxOf { it.xMm }, 1e-6)
        assertEquals(3980.0, handrail.maxOf { it.zMm }, 25.0)
        // Las contraventanas quedan por fuera: delante de la fachada de calle y detrás de la del patio.
        fun shutter(id: String) = scene.meshes.single { it.elementId == id && it.kind == BimMeshKind.SHUTTER }.triangles
        fun axis(id: String) = document.node(
            document.wall(document.opening(BimOpeningId(id))!!.hostWallId)!!.startNodeId
        )!!.position.yMm
        listOf("o-v2", "o-cocina").forEach { id ->
            val y = shutter(id).maxOf { it.yMm }
            assertTrue("contraventana $id hacia dentro: $y", y < axis(id))
        }
        listOf("o-v3a", "o-v3b", "o-salon").forEach { id ->
            val y = shutter(id).minOf { it.yMm }
            assertTrue("contraventana $id hacia dentro: $y", y > axis(id))
        }
        overlaps(scene)
        val packed = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { it.write(encoded.toByteArray(Charsets.UTF_8)) }
        }
        Base64.getEncoder().encodeToString(packed.toByteArray()).chunked(400).forEach { println("VIVIENDA $it") }
    }

    /** Ninguna cara de un muro puede quedar encima de la de un pilar. */
    private fun overlaps(scene: BimScene) {
        class Face(val id: String, val points: List<Pair<Double, Double>>, val z: Double)
        val planes = HashMap<String, MutableList<Face>>()
        scene.meshes.forEach { mesh ->
            mesh.triangles.chunked(3).forEach { (a, b, c) ->
                var nx = (b.yMm - a.yMm) * (c.zMm - a.zMm) - (b.zMm - a.zMm) * (c.yMm - a.yMm)
                var ny = (b.zMm - a.zMm) * (c.xMm - a.xMm) - (b.xMm - a.xMm) * (c.zMm - a.zMm)
                var nz = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                val length = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
                if (length < 1.0) return@forEach
                nx /= length; ny /= length; nz /= length
                val d = nx * a.xMm + ny * a.yMm + nz * a.zMm
                val flat = kotlin.math.abs(nz) > 0.9
                val points = listOf(a, b, c).map {
                    if (flat) it.xMm to it.yMm else (-ny * it.xMm + nx * it.yMm) to it.zMm
                }
                val key = "n=${Math.round(nx * 100)},${Math.round(ny * 100)},${Math.round(nz * 100)} d=${Math.round(d)}"
                planes.getOrPut(key) { ArrayList() } += Face(mesh.elementId + "/" + mesh.kind, points, a.zMm)
            }
        }
        fun area(p: List<Pair<Double, Double>>) = p.indices.sumOf {
            val a = p[it]; val b = p[(it + 1) % p.size]; a.first * b.second - b.first * a.second
        } / 2.0
        fun common(a: List<Pair<Double, Double>>, b: List<Pair<Double, Double>>): Double {
            var result = if (area(a) < 0) a.reversed() else a
            val clip = if (area(b) < 0) b.reversed() else b
            for (i in clip.indices) {
                val p = clip[i]; val q = clip[(i + 1) % clip.size]
                fun side(v: Pair<Double, Double>) =
                    (q.first - p.first) * (v.second - p.second) - (q.second - p.second) * (v.first - p.first)
                val next = ArrayList<Pair<Double, Double>>()
                for (j in result.indices) {
                    val u = result[j]; val v = result[(j + 1) % result.size]
                    val su = side(u); val sv = side(v)
                    if (su >= 0) next += u
                    if (su > 0 && sv < 0 || su < 0 && sv > 0) {
                        val t = su / (su - sv)
                        next += (u.first + (v.first - u.first) * t) to (u.second + (v.second - u.second) * t)
                    }
                }
                result = next
                if (result.size < 3) return 0.0
            }
            return area(result)
        }
        // Solo las caras verticales de un muro y de un pilar que miran al mismo lado: es lo que se ve como mancha.
        val totals = HashMap<String, Double>()
        planes.forEach { (key, faces) ->
            for (i in faces.indices) for (j in i + 1 until faces.size) {
                val kinds = setOf(faces[i].id.substringAfterLast('/'), faces[j].id.substringAfterLast('/'))
                if (kinds != setOf("WALL", "COLUMN") || key.substringBefore(" d=").substringAfterLast(',') != "0") continue
                val shared = common(faces[i].points, faces[j].points)
                if (shared > 100.0) {
                    val name = listOf(faces[i].id, faces[j].id).sorted().joinToString(" ") + " " + key
                    totals[name] = (totals[name] ?: 0.0) + shared
                }
            }
        }
        val visible = totals.filterValues { it > 3000.0 }
        assertTrue("Caras de muro y pilar superpuestas: $visible", visible.isEmpty())
    }
}
