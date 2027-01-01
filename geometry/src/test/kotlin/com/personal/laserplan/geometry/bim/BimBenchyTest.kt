package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Maqueta de uniones: como el «Benchy» de impresión 3D, una pieza pequeña que
 * reúne los casos difíciles para mirarlos en el móvil después de cada cambio.
 * Se construye con los mismos comandos que la aplicación; el archivo sale por la
 * salida de la prueba, en la línea que empieza por «MAQUETA».
 * Coordenadas en mm, X a la derecha e Y hacia el fondo.
 */
class BimBenchyTest {
    private var document = BimDocument.empty()
    private val nodes = HashMap<Pair<BimLevelId, BimPoint2>, BimNodeId>()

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

    private fun node(level: BimLevelId, at: BimPoint2) = nodes.getOrPut(level to at) {
        BimNodeId("n" + (nodes.size + 1)).also { run(BimCommand.PutNode(BimNode(it, level, at))) }
    }

    private fun wall(
        id: String, level: BimLevelId, type: BimWallTypeId, a: BimPoint2, b: BimPoint2,
        height: Double = 2700.0, fixed: Boolean = false, ringBeam: Boolean = false
    ) = run(
        BimCommand.PutWall(
            BimWall(
                BimWallId(id), node(level, a), node(level, b), level, 0.0,
                document.wallType(type)!!.thicknessMm, height, typeId = type, fixedHeight = fixed,
                onStructure = true, ringBeam = if (ringBeam) BimRingBeam() else null
            )
        )
    )

    private fun column(id: String, level: BimLevelId, at: BimPoint2, side: Double, height: Double = 2700.0,
                       fixed: Boolean = false) = run(
        BimCommand.PutElement(
            BimColumn(
                BimBuildingId(id), id, level, at, false, side, side, 0.0, height,
                material("hormigon-armado"), fixedHeight = fixed
            )
        )
    )

    private fun beam(id: String, level: BimLevelId, a: BimPoint2, b: BimPoint2) = run(
        BimCommand.PutElement(
            BimBeam(BimBuildingId(id), id, level, a, b, 250.0, 300.0, material("hormigon-armado"))
        )
    )

    private fun door(id: String, name: String, width: Double): BimOpeningStyleId {
        run(BimCommand.PutOpeningStyle(BimOpeningStyle(
            BimOpeningStyleId(id), name, BimOpeningType.DOOR, BimOpeningOperation.SWING, 1, width - 60.0,
            2070.0, 0.0, 30.0, null, 0.0, 40.0, 1.0, 1.0
        )))
        return BimOpeningStyleId(id)
    }

    private fun window(id: String, name: String, width: Double, height: Double, sill: Double): BimOpeningStyleId {
        run(BimCommand.PutOpeningStyle(BimOpeningStyle(
            BimOpeningStyleId(id), name, BimOpeningType.WINDOW, BimOpeningOperation.SLIDING, 2, width,
            height, sill, 60.0, 70.0, 50.0, 60.0, 60.0, 24.0
        )))
        return BimOpeningStyleId(id)
    }

    /** Hueco que empieza a [from] mm del nodo inicial de [wall]. */
    private fun opening(id: String, wall: String, style: BimOpeningStyleId, from: Double, sill: Double = 0.0) {
        val kind = document.openingStyle(style)!!
        run(BimOpeningPlacement.put(
            document,
            BimOpening(
                BimOpeningId(id), BimWallId(wall), kind.category, from, kind.holeWidthMm,
                BimSillHeight.Defined(sill), kind.holeHeightMm, styleId = style
            )
        ))
    }

    private fun slabType(id: String, name: String, use: BimSlabUse, vararg layers: Pair<String, Double>) =
        BimSlabTypeId(id).also { typeId ->
            val built = layers.map { (material, thickness) ->
                val role = if (material == "forjado-uni-hormigon") BimLayerFunction.STRUCTURE
                else BimLayerFunction.FINISH
                BimWallLayer(material(material), thickness, role)
            }
            run(BimCommand.PutSlabType(BimSlabType(typeId, name, use, built)))
        }

    private fun room(level: BimLevelId, name: String, at: BimPoint2) {
        val faces = BimRoomGeometry.faces(BimLevelGeometry.of(document, level).regions, emptyList())
        val face = faces.firstOrNull { BimRoomGeometry.shellAt(listOf(it.outerRing), at) != null }
        assertTrue("sin zona cerrada: $name", face != null)
        run(BimCommand.PutSpace(BimRoomCommands.create(document, level, face!!, name)))
    }

    private fun build() {
        val ground = document.levels().single()
        val pb = ground.id
        val p1 = BimLevelId("planta-1")
        run(BimCommand.PutLevel(ground.copy(name = "Planta baja", heightMm = 3000.0)))
        run(BimCommand.PutLevel(BimLevel(p1, "Planta 1", ground.elevationMm + 3000.0, 3000.0)))
        material("hormigon-armado")
        val facade = wallType(
            "fachada", "Fachada 25", BimWallFunction.FACADE,
            "mortero" to 15.0, "bloque-hormigon" to 200.0, "placa-yeso" to 35.0
        )
        val partition = wallType(
            "tabique", "Tabique 10", BimWallFunction.PARTITION,
            "placa-yeso" to 25.0, "lana-mineral" to 50.0, "placa-yeso" to 25.0
        )

        // Planta baja: esquinas en L y en ángulo, encuentros en T, X y un extremo libre.
        fun outer(id: String, a: BimPoint2, b: BimPoint2) = wall(id, pb, facade, a, b, ringBeam = true)
        outer("sur1", p(0, 0), p(3000, 0))
        outer("sur2", p(3000, 0), p(6000, 0))
        outer("sur3", p(6000, 0), p(9000, 0))
        outer("este1", p(9000, 0), p(9000, 5200))
        outer("este2", p(9000, 5200), p(9000, 7000))
        outer("norte1", p(9000, 7000), p(3000, 7000))
        outer("chaflan", p(3000, 7000), p(0, 5000))
        outer("oeste1", p(0, 5000), p(0, 3500))
        outer("oeste2", p(0, 3500), p(0, 0))
        wall("t1", pb, partition, p(3000, 0), p(3000, 3500))
        wall("t2", pb, partition, p(3000, 3500), p(3000, 7000))
        wall("t3", pb, partition, p(0, 3500), p(3000, 3500))
        wall("t4", pb, partition, p(3000, 3500), p(6000, 3500))
        wall("t5", pb, partition, p(6000, 0), p(6000, 3500))
        wall("libre", pb, partition, p(6000, 3500), p(7500, 3500))

        // Pilares: igual que el muro, más anchos que el muro, a media pared y exentos.
        column("P1 igual", pb, p(0, 0), 250.0)
        column("P2 ancho", pb, p(9000, 0), 350.0)
        column("P3 esquina", pb, p(9000, 7000), 250.0)
        column("P4 media pared", pb, p(3000, 7000), 250.0)
        column("P5 media pared", pb, p(6000, 0), 250.0)
        column("P6 chaflan", pb, p(0, 5000), 250.0)
        column("P7 exento", pb, p(6000, 5200), 250.0)
        column("P8 exento", pb, p(7500, 5200), 300.0)
        column("P9 en muro", pb, p(9000, 5200), 250.0)
        column("P10 tercio", pb, p(3000, 0), 250.0)

        // Vigas: sobre pilares y una que muere en otra.
        beam("V1", pb, p(6000, 5200), p(7500, 5200))
        beam("V2", pb, p(7500, 5200), p(9000, 5200))
        beam("V3", pb, p(7500, 5200), p(7500, 7000))

        // Huecos.
        val d80 = door("p80", "Puerta 0,80×2,10", 800.0)
        val v12 = window("v12", "Ventana 1,20×1,10", 1200.0, 1100.0, 900.0)
        val tall = window("alta", "Ventana alta 1,20×1,50", 1200.0, 1500.0, 900.0)
        opening("o-entrada", "sur2", d80, 700.0)
        opening("o-junto-esquina", "oeste2", v12, 3500.0 - 200.0 - 1200.0, 900.0)
        opening("o-bajo-zuncho", "norte1", tall, 3400.0, 900.0)
        opening("o-chaflan", "chaflan", v12, 1100.0, 900.0)
        opening("o-junto-t", "t1", d80, 2500.0)
        opening("o-tabique", "t4", d80, 300.0)
        run(BimCommand.PutOpening(BimOpening(
            BimOpeningId("o-paso"), BimWallId("t3"), BimOpeningType.PASSAGE, 900.0, 900.0,
            BimSillHeight.Defined(0.0), 2100.0
        )))

        // Planta 1: la mitad izquierda es terraza con peto bajo; la derecha, cerrada.
        fun high(id: String, a: BimPoint2, b: BimPoint2) = wall(id, p1, facade, a, b, ringBeam = true)
        high("a-sur1", p(3000, 0), p(6000, 0))
        high("a-sur2", p(6000, 0), p(9000, 0))
        high("a-este1", p(9000, 0), p(9000, 3500))
        high("a-este2", p(9000, 3500), p(9000, 7000))
        high("a-norte", p(9000, 7000), p(3000, 7000))
        high("a-oeste1", p(3000, 7000), p(3000, 3500))
        high("a-oeste2", p(3000, 3500), p(3000, 0))
        wall("a-medio", p1, partition, p(3000, 3500), p(6000, 3500))
        fun parapet(id: String, a: BimPoint2, b: BimPoint2) =
            wall(id, p1, facade, a, b, 1000.0, fixed = true, ringBeam = true)
        parapet("peto-sur", p(0, 0), p(3000, 0))
        parapet("peto-oeste1", p(0, 0), p(0, 5000))
        parapet("peto-chaflan", p(0, 5000), p(3000, 7000))

        column("P2 alto", p1, p(9000, 0), 350.0)
        column("P3 alto", p1, p(9000, 7000), 250.0)
        column("P10 alto", p1, p(3000, 0), 250.0)
        column("P4 alto", p1, p(3000, 7000), 250.0)
        // Pilarete del peto, más alto que él: el zuncho del peto muere contra sus caras.
        column("P11 peto", p1, p(0, 0), 250.0, 1500.0, fixed = true)

        opening("o-terraza", "a-oeste2", d80, 1200.0)
        opening("o-alta-sur", "a-sur2", v12, 900.0, 900.0)
        opening("o-alta-medio", "a-medio", d80, 1000.0)

        // Cimentación automática bajo los pilares.
        run(BimCommand.PutLevel(document.level(pb)!!.copy(foundation = BimFoundation())))

        // Forjado, escalera con su hueco y cubiertas.
        val floor = slabType(
            "forjado", "Forjado con pavimento", BimSlabUse.INTERMEDIATE,
            "gres" to 15.0, "mortero" to 40.0, "forjado-uni-hormigon" to 250.0
        )
        run(BimCommand.PutSlab(BimSlab(BimSlabId("f1"), "Forjado 1", p1, p(5000, 2000), 305.0, 0.0, floor)))
        run(BimCommand.PutElement(BimStair(
            BimBuildingId("escalera"), "Escalera", pb, p(8350, 300), BimStairShape.STRAIGHT, 90.0, 900.0,
            3000.0, 17, 270.0, restrictedUse = true
        )))
        val flat = slabType(
            "plana", "Azotea plana", BimSlabUse.ROOF,
            "grava" to 60.0, "xps" to 40.0, "hormigon-pendientes" to 60.0, "forjado-uni-hormigon" to 250.0
        )
        val tiled = slabType(
            "teja", "Cubierta de teja", BimSlabUse.ROOF,
            "teja-ceramica" to 75.0, "xps" to 60.0, "forjado-uni-hormigon" to 250.0
        )
        run(BimCommand.PutElement(BimRoof(
            BimBuildingId("plana"), "Azotea", p1, p(5000, 1700), BimRoofForm.FLAT, 0.0, 0.0, 0.0, 2700.0, 410.0,
            flat, outline = rect(2875, -125, 9125, 3500), parapetMm = 500.0, parapetFinish = BimParapetFinish()
        )))
        run(BimCommand.PutElement(BimRoof(
            BimBuildingId("teja"), "Tejado", p1, p(5000, 5000), BimRoofForm.SHED, 20.0, 90.0, 0.0, 2700.0, 385.0,
            tiled, outline = rect(2875, 3500, 9125, 7125)
        )))

        // Cerrajería, pluviales y contraventanas.
        run(BimCommand.PutElement(BimRailing(
            BimBuildingId("pasamanos"), "Pasamanos", pb, p(8350, 300), BimRailingKind.HANDRAIL,
            heightMm = BimRailing.HANDRAIL_HEIGHT_MM, stairId = BimBuildingId("escalera")
        )))
        run(BimCommand.PutElement(BimRailing(
            BimBuildingId("barandilla"), "Barandilla", pb, p(3200, -900), BimRailingKind.BARS, p(5800, -900), 900.0
        )))
        run(BimCommand.PutElement(BimGate(
            BimBuildingId("porton"), "Portón", pb, p(6200, -900), p(8600, -900), 1400.0
        )))
        val drain = p(8300, 700)
        run(BimCommand.PutElement(BimDrainage(
            BimBuildingId("sumidero"), "Sumidero", p1, drain, BimDrainPart.DRAIN, 80.0, 200.0
        )))
        val elevation = document.level(p1)!!.elevationMm
        val surface = BimDrainageGeometry.surface(document, p1, drain)!!
        val start = BimDrainageGeometry.outletAt(surface, emptyList(), drain) - 150.0 - elevation
        run(BimCommand.PutElement(BimDrainage(
            BimBuildingId("bajante"), "Bajante", p1, drain, BimDrainPart.DOWNPIPE, 63.0,
            route = listOf(BimPoint3(drain.xMm, drain.yMm, start), BimPoint3(drain.xMm, drain.yMm, -elevation))
        )))
        run(BimCommand.PutOpeningStyle(
            document.openingStyle(v12)!!.copy(id = BimOpeningStyleId("v12c"), name = "Ventana con contraventana",
                shutter = BimShutter(1))
        ))
        opening("o-contraventana", "este1", BimOpeningStyleId("v12c"), 1500.0, 900.0)

        // Acabados de un recinto y rótulos que dicen qué mirar en cada zona.
        room(pb, "Cruce en X", p(1500, 1700))
        room(pb, "Chaflán", p(1500, 4500))
        room(pb, "Tabiques en T", p(4500, 1700))
        room(pb, "Extremo libre y vigas", p(5000, 5500))
        room(p1, "Planta 1 interior", p(4500, 1700))
        run(BimCommand.PutElement(BimCeiling(BimBuildingId("techo"), "Falso techo", pb, p(1500, 1700), 2500.0)))
        run(BimCommand.PutElement(BimTiling(BimBuildingId("alicatado"), "Alicatado", pb, p(1500, 1700))))
    }

    private fun outline(level: BimLevelId, id: String) =
        BimLevelGeometry.of(document, level).profiles.single { it.wallId == BimWallId(id) }.ring

    private fun overlap(a: List<BimPoint2>, b: List<BimPoint2>) =
        BimRoomGeometry.common(a, b).sumOf { kotlin.math.abs(BimRoomGeometry.signedArea(it)) }

    @Test
    fun aPartitionDiesAgainstTheMitredFacadesAtTheChamfer() {
        build()
        val ground = document.levels().first().id
        val north = outline(ground, "norte1")
        val chamfer = outline(ground, "chaflan")
        val partition = outline(ground, "t2")
        assertEquals(0.0, overlap(north, chamfer), 100.0)
        assertEquals(0.0, overlap(partition, north), 100.0)
        assertEquals(0.0, overlap(partition, chamfer), 100.0)
        // Nada del tabique asoma por fuera de las fachadas.
        assertTrue(partition.all { it.yMm <= 7000.0 - 124.0 })
    }

    @Test
    fun theTallWallsCloseTheirCornerAndTheLowParapetStopsAtTheirFace() {
        build()
        val upper = BimLevelId("planta-1")
        val south = outline(upper, "a-sur1")
        val west = outline(upper, "a-oeste2")
        val parapet = outline(upper, "peto-sur")
        // La esquina exterior completa: antes faltaba el cuadrante junto al peto.
        val corner = rect(2880, -120, 2990, -10)
        assertEquals(110.0 * 110.0, overlap(corner, south) + overlap(corner, west), 100.0)
        assertEquals(2875.0, parapet.maxOf { it.xMm }, 1.0)
        assertEquals(0.0, overlap(south, west), 100.0)
    }

    @Test
    fun theGableClosesTheCornerAboveAColumnThatEndsUnderTheRingBeam() {
        build()
        val walls = BimSceneBuilder.build(document).meshes.filter { it.kind == BimMeshKind.WALL }
            .flatMap { it.triangles }
        // Por encima del zuncho de la planta 1, el muro llega a la esquina exterior.
        for (x in listOf(9125.0, 2875.0)) {
            val corner = walls.filter { kotlin.math.abs(it.xMm - x) < 1.0 && kotlin.math.abs(it.yMm - 7125.0) < 1.0 }
            assertTrue("sin muro en la esquina x=$x", corner.any { it.zMm > 5710.0 })
        }
    }

    @Test
    fun aLowParapetNeverClimbsToTheRoofBesideIt() {
        build()
        val upper = BimLevelId("planta-1")
        assertTrue(outline(upper, "peto-chaflan").all { it.xMm <= 2876.0 })
        val top = document.level(upper)!!.elevationMm + 1000.0
        val ids = setOf("peto-sur", "peto-oeste1", "peto-chaflan")
        val meshes = BimSceneBuilder.build(document).meshes.filter { it.elementId in ids }
        assertTrue(meshes.isNotEmpty())
        assertTrue(meshes.all { mesh -> mesh.triangles.all { it.zMm <= top + 1.0 } })
    }

    @Test
    fun noSheetOfFloorFinishCoversTheFootOfAnUpperColumn() {
        build()
        val scene = BimSceneBuilder.build(document)
        val finished = document.level(BimLevelId("planta-1"))!!.elevationMm
        fun onFoot(p: BimPoint3) = kotlin.math.abs(p.yMm - 7125.0) < 0.1 && p.xMm > 8876.0 && p.xMm < 9124.0
        // Delante del pilar, sobre la estructura, no queda ninguna cara de solado o mortero.
        val sheet = scene.meshes.filter { it.kind == BimMeshKind.SLAB }.flatMap { it.triangles.chunked(3) }
            .filter { face -> face.all { it.zMm > finished - 55.1 && it.zMm < finished + 0.1 } }
            .filter { face ->
                onFoot(
                    BimPoint3(
                        face.sumOf { it.xMm } / 3.0, face.sumOf { it.yMm } / 3.0, face.sumOf { it.zMm } / 3.0
                    )
                )
            }
        assertEquals(emptyList<List<BimPoint3>>(), sheet)
        // Ni una raya a la cota del piso terminado que lo cruce.
        val lines = scene.edges.chunked(2).filter { (a, b) ->
            kotlin.math.abs(a.zMm - finished) < 0.1 && kotlin.math.abs(b.zMm - finished) < 0.1 &&
                onFoot(BimPoint3((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0, finished)) ||
                kotlin.math.abs(a.zMm - finished) < 0.1 && kotlin.math.abs(b.zMm - finished) < 0.1 &&
                kotlin.math.abs(a.yMm - 7125.0) < 0.1 && kotlin.math.abs(b.yMm - 7125.0) < 0.1 &&
                minOf(a.xMm, b.xMm) < 9000.0 && maxOf(a.xMm, b.xMm) > 9000.0
        }
        assertEquals(emptyList<List<BimPoint3>>(), lines)
    }

    @Test
    fun theSlabOnGradeEndsCleanAtTheFacadesOfTheChamfer() {
        build()
        val ground = document.levels().first()
        val slab = BimSceneBuilder.build(document).meshes.filter { it.kind == BimMeshKind.SLAB }
            .flatMap { it.triangles }.filter { it.zMm <= ground.elevationMm + 0.1 }
        assertTrue(slab.isNotEmpty())
        assertTrue("la solera asoma de la fachada", slab.all { it.yMm <= 7125.1 })
    }

    @Test
    fun theBenchyIsBuiltDrawnAndSaved() {
        build()
        val scene = BimSceneBuilder.build(document)
        BimMeshKind.entries.forEach { kind ->
            println("PIEZAS $kind ${scene.meshes.count { it.kind == kind && it.triangles.isNotEmpty() }}")
        }
        BimDocumentValidator.validate(document).forEach { println("AVISO ${it.code} ${it.message}") }
        BimStoreys.columns(document).forEach { println("PILAR ${it.column.name} ${it.base} ${it.top} ${it.under}") }
        val encoded = BimNativeCodec.encode(document)
        assertEquals(document.walls().size, BimNativeCodec.decode(encoded).walls().size)
        val packed = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { it.write(encoded.toByteArray()) }
        }
        val dump = StringBuilder()
        scene.meshes.forEach { mesh ->
            dump.append(mesh.kind.name)
            mesh.triangles.forEach {
                dump.append(' ').append(Math.round(it.xMm)).append(',').append(Math.round(it.yMm))
                    .append(',').append(Math.round(it.zMm))
            }
            dump.append('\n')
        }
        val drawn = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { it.write(dump.toString().toByteArray()) }
        }
        println("MALLAS " + Base64.getEncoder().encodeToString(drawn.toByteArray()))
        println("MAQUETA " + Base64.getEncoder().encodeToString(packed.toByteArray()))
    }
}
