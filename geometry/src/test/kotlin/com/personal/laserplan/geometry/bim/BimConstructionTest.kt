package com.personal.laserplan.geometry.bim

import kotlin.test.assertSame
import com.personal.laserplan.geometry.persistence.BimNativeCodec
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimConstructionTest {
    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    private fun wall(document: BimDocument, level: BimLevelId, from: BimPoint2, to: BimPoint2) = run(
        document,
        BimWallEditorCommands.create(document, level, from, to, thicknessMm = 200.0, heightMm = 2600.0).command
    )

    private val concrete =
        BimCommand.PutMaterial(BimSlabCatalog.material(BimMaterialId("hormigon-armado"))!!)

    private fun column(id: String, level: BimLevelId, x: Double) = BimColumn(
        BimBuildingId(id), id, level, BimPoint2(x, 0.0), false, 300.0, 300.0, 0.0, 2600.0,
        BimMaterialId("hormigon-armado")
    )

    @Test
    fun theRingBeamRunsOverTheColumnAndOpeningsGetALintel() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        document = wall(document, level, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0))
        val built = document.walls().single().copy(ringBeam = BimRingBeam())
        document = run(document, BimCommand.PutWall(built))
        document = run(document, concrete)
        document = run(document, BimCommand.PutElement(column("p", level, 0.0)))
        document = run(document, BimCommand.PutOpening(
            BimOpening(
                BimOpeningId("v"), built.id, BimOpeningType.WINDOW, 1500.0, 1000.0,
                BimSillHeight.Defined(900.0), 1000.0
            )
        ))
        val meshes = BimSceneBuilder.build(document).meshes
        val beam = meshes.single { it.kind == BimMeshKind.RING_BEAM }
        assertTrue(beam.triangles.minOf { it.xMm } <= 0.0)
        val lintel = meshes.single { it.kind == BimMeshKind.LINTEL }
        assertEquals(1900.0, lintel.triangles.minOf { it.zMm }, 1e-6)
        assertEquals(2100.0, lintel.triangles.maxOf { it.zMm }, 1e-6)
        assertEquals(1300.0, lintel.triangles.minOf { it.xMm }, 1e-6)
        assertEquals(2700.0, lintel.triangles.maxOf { it.xMm }, 1e-6)
    }

    @Test
    fun foundationsGoUnderTheLowestLevelAndAreSaved() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        document = run(document, concrete)
        document = run(document, BimCommand.PutElement(column("a", level.id, 0.0)))
        document = run(document, BimCommand.PutElement(column("b", level.id, 4000.0)))
        // Cuatro pilares: sus riostras cierran la zona que cubre la solera.
        listOf("c" to 4000.0, "d" to 0.0).forEach { (id, x) ->
            document = run(
                document, BimCommand.PutElement(column(id, level.id, x).copy(location = BimPoint2(x, 3000.0)))
            )
        }
        document = run(document, BimCommand.PutLevel(level.copy(foundation = BimFoundation())))
        val solids = BimFoundationGeometry.solids(document, document.levels().single())
        assertEquals(4, solids.count { it.part == BimFoundationPart.FOOTING })
        assertTrue(solids.any { it.part == BimFoundationPart.BEAM })
        assertTrue(solids.any { it.part == BimFoundationPart.SLAB })
        val footing = solids.first { it.part == BimFoundationPart.FOOTING }
        assertEquals(level.elevationMm - 150.0, footing.topMm, 1e-6)
        assertEquals(level.elevationMm - 650.0, footing.bottomMm, 1e-6)
        // El pilar apoya en la zapata.
        assertEquals(footing.topMm, BimStoreys.columns(document).first().base, 1e-6)
        val encoded = BimNativeCodec.encode(document)
        assertEquals(23, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(BimFoundation(), BimNativeCodec.decode(encoded).levels().single().foundation)
    }

    @Test
    fun aFinishedParapetHasCopingBandPostsAndRenderWithinItsHeight() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        val ring = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 6000.0), BimPoint2(0.0, 6000.0)
        )
        val roof = BimRoof(
            BimBuildingId("c"), "Cubierta 1", level, BimPoint2(2000.0, 3000.0), BimRoofForm.FLAT, 0.0, 0.0,
            0.0, 2600.0, 300.0, outline = ring, parapetMm = 500.0, parapetFinish = BimParapetFinish()
        )
        document = run(document, BimCommand.PutElement(roof))
        val pieces = BimSceneBuilder.build(document).meshes.filter { it.kind == BimMeshKind.PARAPET }
        fun of(material: String) = pieces.filter { it.materialId == BimMaterialId(material) }
            .flatMap { it.triangles }
        // La albardilla de 240 vuela 45 mm sobre un peto de 150. Cae 10° hacia la cubierta
        // y su borde exterior, el alto, corona a la altura del peto.
        val fall = kotlin.math.tan(Math.toRadians(10.0))
        assertEquals(-45.0, of("gres").minOf { it.xMm }, 1e-6)
        assertEquals(3400.0, of("gres").maxOf { it.zMm }, 1e-6)
        assertEquals(3400.0 - 240.0 * fall, of("gres").filter { abs(it.xMm - 195.0) < 1e-6 }.maxOf { it.zMm }, 1e-6)
        assertEquals(3375.0 - 45.0 * fall, of("mortero").maxOf { it.zMm }, 1e-6)
        // La correa de 100 queda bajo el punto más bajo de la coronación.
        val band = 3375.0 - 180.0 * fall - 100.0
        assertEquals(band, of("bloque-hormigon").maxOf { it.zMm }, 1e-6)
        assertEquals(15.0, of("bloque-hormigon").minOf { it.xMm }, 1e-6)
        assertTrue(of("hormigon-armado").isNotEmpty())
        // Nada de dentro dibuja líneas sobre el enfoscado: ni caras interiores ni la correa.
        val lines = BimSceneBuilder.build(document).edges
        assertTrue(lines.none { kotlin.math.abs(it.xMm - 15.0) < 1e-6 || kotlin.math.abs(it.xMm - 135.0) < 1e-6 })
        assertTrue(lines.none { kotlin.math.abs(it.zMm - band) < 1e-6 })
        val encoded = BimNativeCodec.encode(document)
        assertEquals(35, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(roof, BimNativeCodec.decode(encoded).elements().single())
    }

    @Test
    fun aRenderedParapetHasNoCopingAndIsSavedAsSuch() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        val ring = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 6000.0), BimPoint2(0.0, 6000.0)
        )
        val roof = BimRoof(
            BimBuildingId("c"), "Cubierta 1", level, BimPoint2(2000.0, 3000.0), BimRoofForm.FLAT, 0.0, 0.0,
            0.0, 2600.0, 300.0, outline = ring, parapetMm = 500.0,
            parapetFinish = BimParapetFinish(rendered = true)
        )
        document = run(document, BimCommand.PutElement(roof))
        val pieces = BimSceneBuilder.build(document).meshes.filter { it.kind == BimMeshKind.PARAPET }
        assertTrue(pieces.none { it.materialId == BimMaterialId("gres") })
        val points = pieces.flatMap { it.triangles }
        // Sin vuelo: el enfoscado llega arriba por fuera y baja 10° hacia dentro.
        assertEquals(0.0, points.minOf { it.xMm }, 1e-6)
        assertEquals(3400.0, points.maxOf { it.zMm }, 1e-6)
        val inner = 3400.0 - 150.0 * kotlin.math.tan(Math.toRadians(10.0))
        assertEquals(inner, points.filter { abs(it.xMm - 150.0) < 1e-6 }.maxOf { it.zMm }, 1e-6)
        val encoded = BimNativeCodec.encode(document)
        assertEquals(40, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(roof, BimNativeCodec.decode(encoded).elements().single())
    }

    @Test
    fun aFlatRoofCanHaveAParapet() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        val ring = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 6000.0), BimPoint2(0.0, 6000.0)
        )
        val roof = BimRoof(
            BimBuildingId("c"), "Cubierta 1", level, BimPoint2(2000.0, 3000.0), BimRoofForm.FLAT, 0.0, 0.0,
            0.0, 2600.0, 300.0, outline = ring, parapetMm = 900.0
        )
        document = run(document, BimCommand.PutElement(roof))
        val full = BimSceneBuilder.build(document)
        val parapet = full.meshes.single { it.kind == BimMeshKind.PARAPET }
        // Ocultar la cubierta sale de la misma escena, sin recalcularla.
        val roofs = BimVisibility(categories = setOf(BimVisibilityCategory.ROOFS)).hiddenIds(document)
        val roofless = BimSceneBuilder.build(document, roofs)
        assertTrue(roofless.meshes.none { it.kind == BimMeshKind.PARAPET || it.kind == BimMeshKind.ROOF })
        assertTrue(roofless.edges.isEmpty())
        assertEquals(0.0, roofless.maximum.zMm, 1e-6)
        assertSame(roofless, BimSceneBuilder.build(document, roofs))
        assertSame(full, BimSceneBuilder.build(document))
        assertEquals(2900.0, parapet.triangles.minOf { it.zMm }, 1e-6)
        assertEquals(3800.0, parapet.triangles.maxOf { it.zMm }, 1e-6)
        val encoded = BimNativeCodec.encode(document)
        assertEquals(23, BimNativeCodec.schemaVersionOf(encoded))
        assertEquals(roof, BimNativeCodec.decode(encoded).elements().single())
    }

    @Test
    fun aColumnEndsInTheStructuralLayerAndNeverInTheFinishes() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val template = BimSlabCatalog.templates.first { it.name == "Azotea transitable" }
        val type = BimSlabType(BimSlabTypeId("t"), template.name, BimSlabUse.ROOF, template.layers)
        val ring = listOf(
            BimPoint2(-500.0, -500.0), BimPoint2(4000.0, -500.0), BimPoint2(4000.0, 4000.0),
            BimPoint2(-500.0, 4000.0)
        )
        val roof = BimRoof(
            BimBuildingId("c"), "Cubierta 1", level.id, BimPoint2(2000.0, 2000.0), BimRoofForm.FLAT, 0.0, 0.0,
            0.0, 2600.0, type.thicknessMm, type.id, outline = ring
        )
        document = run(document, BimCommand.Batch(
            type.layers.map { it.materialId }.distinct().map {
                BimCommand.PutMaterial(BimSlabCatalog.material(it)!!)
            } + BimCommand.PutSlabType(type) + BimCommand.PutElement(roof)
        ))
        document = run(document, concrete)
        document = run(document, BimCommand.PutElement(column("p", level.id, 0.0)))
        // Yeso (15) y forjado (300): el resto de capas pasa por encima.
        val span = BimStoreys.columns(document).single()
        assertEquals(level.elevationMm + 2915.0, span.top, 1e-6)
        val mesh = BimSceneBuilder.build(document).meshes.single { it.kind == BimMeshKind.COLUMN }
        // Se ve hasta la cara inferior del forjado, a través del yeso, sin solaparlo.
        assertEquals(level.elevationMm + 2615.0, mesh.triangles.maxOf { it.zMm }, 1e-6)
    }

    /** Muro con zuncho, pilar en su extremo y cubierta plana de varias capas apoyada en [support]. */
    private fun cornerWithRingBeam(support: Double): BimDocument {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        document = wall(document, level, BimPoint2(0.0, 0.0), BimPoint2(3000.0, 0.0))
        document = run(document, BimCommand.PutWall(document.walls().single().copy(ringBeam = BimRingBeam())))
        val template = BimSlabCatalog.templates.first { it.name == "Azotea transitable" }
        val type = BimSlabType(BimSlabTypeId("t"), template.name, BimSlabUse.ROOF, template.layers)
        val ring = listOf(
            BimPoint2(-500.0, -500.0), BimPoint2(4000.0, -500.0), BimPoint2(4000.0, 4000.0),
            BimPoint2(-500.0, 4000.0)
        )
        document = run(document, BimCommand.Batch(
            type.layers.map { it.materialId }.distinct().map {
                BimCommand.PutMaterial(BimSlabCatalog.material(it)!!)
            } + BimCommand.PutSlabType(type) + BimCommand.PutElement(BimRoof(
                BimBuildingId("c"), "Cubierta 1", level, BimPoint2(2000.0, 2000.0), BimRoofForm.FLAT, 0.0, 0.0,
                0.0, support, type.thicknessMm, type.id, outline = ring
            ))
        ))
        document = run(document, concrete)
        return run(document, BimCommand.PutElement(column("p", level, 0.0)))
    }

    @Test
    fun theRingBeamUnderAMultiLayerRoofRunsOverItsColumn() {
        val document = cornerWithRingBeam(2600.0)
        val level = document.levels().single()
        val meshes = BimSceneBuilder.build(document).meshes
        val drawn = meshes.single { it.kind == BimMeshKind.COLUMN }
        val beam = meshes.single { it.kind == BimMeshKind.RING_BEAM }
        // El pilar se ve hasta la cara inferior del zuncho, que llega entero a la esquina.
        assertEquals(beam.triangles.minOf { it.zMm }, drawn.triangles.maxOf { it.zMm }, 1e-6)
        assertTrue(beam.triangles.any { kotlin.math.abs(it.xMm) < 1.0 })
        // Solo cambia el dibujo: el pilar sigue midiendo hasta la parte resistente.
        assertEquals(level.elevationMm + 2915.0, BimStoreys.columns(document).single().top, 1e-6)
    }

    @Test
    fun aLowRingBeamStillDiesAgainstATallerColumn() {
        // La cubierta queda un metro por encima del muro: el pilar sigue y el zuncho muere en él.
        val document = cornerWithRingBeam(3600.0)
        val level = document.levels().single()
        val meshes = BimSceneBuilder.build(document).meshes
        val drawn = meshes.single { it.kind == BimMeshKind.COLUMN }
        val beam = meshes.single { it.kind == BimMeshKind.RING_BEAM }
        assertTrue(drawn.triangles.maxOf { it.zMm } > beam.triangles.maxOf { it.zMm } + 500.0)
        assertTrue(beam.triangles.none { it.xMm < 150.0 - 1e-6 })
        assertTrue(level.elevationMm + 2600.0 >= beam.triangles.maxOf { it.zMm } - 1e-6)
    }

    @Test
    fun footingTypesStructureDataAndRoofRematesSurviveSaving() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val foundation = BimFoundation(types = listOf(BimFootingType("Z2", 1500.0, 600.0)))
        val data = BimStructureData(25, 500, 35.0, "XS1", 2.0, 200.0)
        document = run(document, concrete)
        document = run(document, BimCommand.PutLevel(level.copy(foundation = foundation, structure = data)))
        document = run(document, BimCommand.PutElement(column("p", level.id, 0.0).copy(footing = "Z2")))
        document = run(document, BimCommand.PutElement(BimRoof(
            BimBuildingId("c"), "Cubierta 1", level.id, BimPoint2(0.0, 0.0), BimRoofForm.FLAT, 0.0, 0.0,
            0.0, 2600.0, 300.0, upstandMm = 250.0, railingMm = 1000.0,
            outline = listOf(
                BimPoint2(-500.0, -500.0), BimPoint2(4000.0, -500.0), BimPoint2(4000.0, 4000.0),
                BimPoint2(-500.0, 4000.0)
            )
        )))
        val text = BimNativeCodec.encode(document)
        assertEquals(BimNativeCodec.SITE_SCHEMA_VERSION, BimNativeCodec.schemaVersionOf(text))
        val read = BimNativeCodec.decode(text)
        assertEquals(foundation, read.levels().single().foundation)
        assertEquals(data, read.levels().single().structure)
        assertEquals("Z2", read.elements().filterIsInstance<BimColumn>().single().footing)
        val roof = read.elements().filterIsInstance<BimRoof>().single()
        assertEquals(250.0, roof.upstandMm, 0.0)
        assertEquals(1000.0, roof.railingMm, 0.0)

        val footing = BimFoundationGeometry.solids(read, read.levels().single())
            .single { it.part == BimFoundationPart.FOOTING }
        assertEquals(600.0, footing.topMm - footing.bottomMm, 1e-6)
        assertEquals("Z2 1500×1500×600", BimColumnSchedule.rows(read).single().footing)
        assertTrue(BimSceneBuilder.build(read).meshes.any { it.kind == BimMeshKind.RAILING })
        // Barandilla suficiente y pilar con zapata: solo queda la cubierta sin tipo.
        assertEquals(1, BimSiteReview.issues(read).size)
    }

    @Test
    fun aRoofAroundAColumnThatGoesOnDoesNotOverlapIt() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        val upper = BimLevel(BimLevelId("p1"), "Planta 1", level.elevationMm + 3000.0)
        val template = BimSlabCatalog.templates.first { it.name == "Azotea transitable" }
        val type = BimSlabType(BimSlabTypeId("t"), template.name, BimSlabUse.ROOF, template.layers)
        val ring = listOf(
            BimPoint2(-500.0, -500.0), BimPoint2(4000.0, -500.0), BimPoint2(4000.0, 4000.0),
            BimPoint2(-500.0, 4000.0)
        )
        document = run(document, BimCommand.Batch(
            type.layers.map { it.materialId }.distinct().map {
                BimCommand.PutMaterial(BimSlabCatalog.material(it)!!)
            } + BimCommand.PutSlabType(type) + BimCommand.PutLevel(upper) + BimCommand.PutElement(BimRoof(
                BimBuildingId("c"), "Cubierta 1", level.id, BimPoint2(2000.0, 2000.0), BimRoofForm.FLAT,
                0.0, 0.0, 0.0, 2600.0, type.thicknessMm, type.id, outline = ring
            ))
        ))
        document = run(document, concrete)
        document = run(document, BimCommand.PutElement(column("abajo", level.id, 0.0)))
        document = run(document, BimCommand.PutElement(column("arriba", upper.id, 0.0)))
        val meshes = BimSceneBuilder.build(document).meshes
        val lower = meshes.single { it.kind == BimMeshKind.COLUMN && it.elementId == "abajo" }
        // La capa resistente la ocupa la cubierta, que pasa continua: el pilar se interrumpe
        // en ella y sigue encima hasta el arranque del superior.
        val heights = lower.triangles.map { it.zMm - level.elevationMm }
        assertTrue(heights.none { it > 2615.001 && it < 2914.999 })
        assertEquals(3000.0, heights.max(), 1e-6)
        // En el resto de capas la cubierta se abre alrededor del pilar de arriba.
        val roof = meshes.single { it.kind == BimMeshKind.ROOF }
        val inside = roof.triangles.filter { kotlin.math.hypot(it.xMm, it.yMm) < 1.0 }
        assertTrue(inside.all { it.zMm <= level.elevationMm + 2915.0 })
    }

    @Test
    fun aBeamRunsOverItsColumnsWithoutOverlapAndIsSaved() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        document = run(document, concrete)
        document = run(document, BimCommand.PutElement(column("a", level.id, 0.0)))
        document = run(document, BimCommand.PutElement(column("b", level.id, 4000.0)))
        val beam = BimBeam(
            BimBuildingId("v"), "Viga 1", level.id, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0),
            300.0, 400.0, BimMaterialId("hormigon-armado")
        )
        document = run(document, BimCommand.PutElement(beam))
        // Sobre los pilares la viga se alarga hasta su cara exterior.
        val ring = BimBeams.footprint(document, beam)
        assertEquals(-150.0, ring.minOf { it.xMm }, 1e-6)
        assertEquals(4150.0, ring.maxOf { it.xMm }, 1e-6)
        val top = BimBeams.top(document, beam)
        val meshes = BimSceneBuilder.build(document).meshes
        val drawn = meshes.single { it.kind == BimMeshKind.BEAM }
        assertEquals(top - 400.0, drawn.triangles.minOf { it.zMm }, 1e-6)
        meshes.filter { it.kind == BimMeshKind.COLUMN }.forEach { mesh ->
            assertTrue(mesh.triangles.maxOf { it.zMm } <= top - 400.0 + 1e-6)
        }
        assertTrue(BimSiteReview.issues(document).none { it.message.contains("Viga") })
        val read = BimNativeCodec.decode(BimNativeCodec.encode(document))
        assertEquals(beam, read.elements().filterIsInstance<BimBeam>().single())
    }

    @Test
    fun aFreeContourIsTrimmedSoItNeverOverlaps() {
        val ring = BimFreeContour.rectangle(BimPoint2(0.0, 0.0), BimPoint2(4000.0, 2000.0), 0.0)!!
        val taken = BimFreeContour.rectangle(BimPoint2(-1000.0, -1000.0), BimPoint2(1000.0, 3000.0), 0.0)!!
        val rest = BimFreeContour.without(ring, listOf(taken))
        assertEquals(1000.0, rest.minOf { it.xMm }, 1e-6)
        assertEquals(4000.0, rest.maxOf { it.xMm }, 1e-6)
    }

    @Test
    fun foundationAndStructureSheetsAreDrawn() {
        var document = BimDocument.empty()
        val level = document.levels().single()
        document = run(document, concrete)
        document = run(document, BimCommand.PutLevel(level.copy(foundation = BimFoundation())))
        document = run(document, BimCommand.PutElement(column("P1", level.id, 0.0)))
        val outcome = BimPlanProjector.project(document, level.id)
        val projection = (outcome as BimProjectionOutcome.Success).projection
        for (kind in listOf(BimPlanKind.FOUNDATION, BimPlanKind.STRUCTURE)) {
            val sheet = BimPlanSheetBuilder.build(
                document, projection, BimPlanSettings(schedule = true), 1200.0, "Obra", kind = kind
            )
            val texts = (sheet.items + sheet.frame).filterIsInstance<BimSheetText>().map { it.text }
            assertTrue(texts.any { it == "P1" })
            assertTrue(texts.any { it == "Pilares" })
            assertTrue(texts.any { it.startsWith(kind.label) })
        }
    }

    @Test
    fun axesMoveAddAndRemoveKeepingTheirNames() {
        var document = BimDocument.empty()
        val level = document.levels().single().id
        document = run(
            document, BimGridCommands.replace(document, BimGridSpec(listOf(4000.0, 4000.0), listOf(3000.0)))
        )
        document = run(document, concrete)
        document = run(document, BimCommand.PutElement(column("p", level, 4000.0)))
        fun axis(label: String) = BimGridCommands.lines(document).single { it.label == label }

        document = run(document, BimGridCommands.move(document, axis("2").id, 500.0, true))
        assertEquals(listOf(4500.0, 3500.0), BimGridCommands.spec(document)!!.numbered)
        assertEquals(4500.0, (document.elements().single() as BimColumn).location.xMm, 1e-6)

        document = run(document, BimGridCommands.add(document, axis("1").id, 2000.0))
        assertEquals(listOf(2000.0, 2500.0, 3500.0), BimGridCommands.spec(document)!!.numbered)
        assertEquals("3", BimGridCommands.lines(document).single { it.start.xMm == 4500.0 }.label)

        document = run(document, BimGridCommands.remove(document, axis("2").id))
        assertEquals(listOf(4500.0, 3500.0), BimGridCommands.spec(document)!!.numbered)
        assertEquals(listOf(3000.0), BimGridCommands.spec(document)!!.lettered)
    }

    @Test
    fun aStairBoxSitsOnTheRoofAndTheWallsBelowStopUnderIt() {
        var document = BimDocument.empty()
        val ground = document.levels().single()
        val top = BimLevel(BimLevelId("azotea"), "Azotea", ground.elevationMm + 2900.0)
        document = run(document, BimCommand.PutLevel(top))
        val corners = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 4000.0), BimPoint2(0.0, 4000.0)
        )
        for (level in listOf(ground.id, top.id)) {
            val nodes = corners.map { BimNode(BimNodeId.generate(), level, it) }
            val walls = nodes.indices.map {
                BimWall(
                    BimWallId.generate(), nodes[it].id, nodes[(it + 1) % nodes.size].id, level, 0.0, 200.0, 2600.0
                )
            }
            document = run(document, BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) }
            ))
        }
        document = run(document, BimCommand.PutElement(
            BimRoof(
                BimBuildingId("c"), "Cubierta 1", ground.id, BimPoint2(2000.0, 2000.0), BimRoofForm.FLAT,
                0.0, 0.0, 0.0, 2600.0, 300.0
            )
        ))
        val upper = BimStoreys.shellsAbove(document, ground)
        val below = document.walls().first { it.levelId == ground.id }
        val above = document.walls().first { it.levelId == top.id }
        assertEquals(ground.elevationMm + 2600.0, BimStoreys.wallTop(document, below, upper), 1e-6)
        assertEquals(ground.elevationMm + 2900.0, BimStoreys.wallBase(document, above), 1e-6)
        val roof = BimSceneBuilder.build(document).meshes.single { it.kind == BimMeshKind.ROOF }
        assertTrue(roof.triangles.isNotEmpty())
    }
}
