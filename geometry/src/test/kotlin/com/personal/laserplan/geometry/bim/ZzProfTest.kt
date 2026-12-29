package com.personal.laserplan.geometry.bim

import kotlin.system.measureTimeMillis
import kotlin.test.Test

class ZzProfTest {
    private fun house(): BimDocument {
        val xs = listOf(0.0, 4000.0, 8000.0)
        val ys = listOf(0.0, 3500.0, 6500.0, 10000.0)
        val walls = ArrayList<TestWall>()
        for (y in ys) for (i in 0 until 2) walls += TestWall(xs[i], y, xs[i + 1], y, 200.0)
        for (x in xs) for (j in 0 until 3) walls += TestWall(x, ys[j], x, ys[j + 1], 200.0)
        var document = testDocument(walls, (0 until 10).map { TestOpening(it, 1200.0, 1000.0, 900.0, 1000.0) })
        fun run(command: BimCommand) {
            try { document = BimCommandProcessor.execute(document, command).document }
            catch (e: Exception) { println("PROF error ${e.message} en ${command.toString().take(300)}"); throw e }
        }
        val ground = document.levels().single().id
        run(BimCommand.PutLevel(document.level(ground)!!.copy(foundation = BimFoundation())))
        val template = BimWallCatalog.templates.first { it.name == "Fachada de bloque de hormigón" }
        val type = BimWallType(
            BimWallTypeId("fachada"), template.name, template.function, layersThicknessMm(template.layers), template.layers
        )
        run(BimWallTypeCommands.create(document, type))
        document.walls().forEach {
            run(BimCommand.PutWall(it.copy(ringBeam = BimRingBeam(), typeId = type.id, thicknessMm = type.thicknessMm)))
        }
        run(BimCommand.PutMaterial(BimSlabCatalog.material(BimMaterialId("hormigon-armado"))!!))
        var n = 0
        for (x in xs) for (y in ys) run(BimCommand.PutElement(BimColumn(
            BimBuildingId("p${n++}"), "Pilar $n", ground, BimPoint2(x, y), false, 300.0, 300.0, 0.0, 2600.0,
            BimMaterialId("hormigon-armado")
        )))
        repeat(2) { run(BimBuildingCommands.addLevel(document, document.levels().last().id).second) }
        val levels = document.levels().sortedBy { it.elevationMm }
        levels.forEachIndexed { i, level ->
            run(BimCommand.PutSlab(BimSlab(BimSlabId("f$i"), "Forjado $i", level.id, BimPoint2(2000.0, 2000.0), 300.0)))
        }
        run(BimCommand.PutElement(BimRoof(
            BimBuildingId("c"), "Cubierta", levels.last().id, BimPoint2(2000.0, 2000.0), BimRoofForm.FLAT,
            0.0, 0.0, 0.0, 2600.0, 300.0, parapetMm = 400.0, railingMm = 1100.0
        )))
        return document
    }

    @Test
    fun profile() {
        var document = house()
        repeat(12) { turn ->
            val wall = document.walls()[turn]
            document = BimCommandProcessor.execute(
                document, BimCommand.PutWall(wall.copy(heightMm = wall.heightMm - 50.0 - turn))
            ).document
            lateinit var scene: BimScene
            val ms = measureTimeMillis { scene = BimSceneBuilder.build(document) }
            println("PROF vuelta=$turn total=${ms}ms piezas=${scene.meshes.size} puntos=${scene.meshes.sumOf { it.triangles.size }} ${BimSceneBuilder.partsOf(scene)}")
        }
    }
}
