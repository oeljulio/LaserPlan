package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimShutterTest {
    private val level = BimLevelId("level-0")

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Ventana de 1000×1200 centrada en un muro de 4 m y 200 mm, con exterior en +y. */
    private fun placed(shutter: BimShutter?, louvred: Boolean = false): BimDocument {
        val style = BimOpeningCatalog.templates.first { it.name == "Ventana fija 600×600" }.copy(
            id = BimOpeningStyleId("v"), widthMm = 1000.0, heightMm = 1200.0, sillMm = 900.0,
            shutter = shutter, louvred = louvred
        )
        var document = BimDocument.empty()
        val wall = BimWallEditorCommands.create(
            document, level, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), thicknessMm = 200.0
        )
        document = document.run(wall.command).run(BimCommand.PutOpeningStyle(style))
        val opening = BimOpeningPlacement.place(
            document, wall.wallId, BimPoint2(2000.0, 50.0), style.category,
            style.holeWidthMm, style.holeHeightMm, style.sillMm
        ).copy(styleId = style.id)
        return document.run(BimOpeningPlacement.put(document, opening)).onFloor()
    }

    private fun BimDocument.shutterPoints() =
        BimSceneBuilder.build(this).meshes.filter { it.kind == BimMeshKind.SHUTTER }.flatMap { it.triangles }

    @Test
    fun anOpenLeafLiesFlatOnTheOutsideBesideTheHole() {
        val document = placed(BimShutter(1))
        val opening = document.openings().single()
        val points = document.shutterPoints()
        // Bisagra en el inicio del hueco: la hoja abierta queda un ancho antes.
        assertEquals(opening.offsetFromStartMm - 1000.0, points.minOf { it.xMm }, 1e-6)
        assertEquals(opening.offsetFromStartMm, points.maxOf { it.xMm }, 1e-6)
        assertEquals(100.0, points.minOf { it.yMm }, 1e-6)
        assertEquals(140.0, points.maxOf { it.yMm }, 1e-6)
        assertEquals(900.0, points.minOf { it.zMm }, 1e-6)
        assertEquals(2100.0, points.maxOf { it.zMm }, 1e-6)
    }

    @Test
    fun theHingeSideAndTheClosedPositionMoveTheLeaf() {
        val open = placed(BimShutter(1))
        val flipped = open.run(BimCommand.PutOpening(open.openings().single().copy(hingeAtEnd = true)))
        val opening = flipped.openings().single()
        assertEquals(opening.offsetFromStartMm + 2000.0, flipped.shutterPoints().maxOf { it.xMm }, 1e-6)

        val closed = placed(BimShutter(2, open = false))
        val points = closed.shutterPoints()
        val from = closed.openings().single().offsetFromStartMm
        assertEquals(from, points.minOf { it.xMm }, 1e-6)
        assertEquals(from + 1000.0, points.maxOf { it.xMm }, 1e-6)
    }

    @Test
    fun aWiderLeafOverlapsTheFacadeAndThePlanShowsIt() {
        val document = placed(BimShutter(1, open = false, leafWidthMm = 1050.0))
        val opening = document.openings().single()
        val pieces = BimOpeningCarpentry.pieces(
            opening, document.openingStyles().single(), document.walls().single()
        )
        val leaf = pieces.single { it.part == BimCarpentryPart.SHUTTER }
        assertEquals(-25.0, leaf.fromMm, 1e-9)
        assertEquals(1025.0, leaf.toMm, 1e-9)
    }

    @Test
    fun aLouvredPanelReplacesTheGlass() {
        val document = placed(null, louvred = true)
        val scene = BimSceneBuilder.build(document)
        assertTrue(scene.meshes.none { it.kind == BimMeshKind.WINDOW })
        assertTrue(scene.meshes.any { it.kind == BimMeshKind.SHUTTER })
        val pieces = BimOpeningCarpentry.pieces(
            document.openings().single(), document.openingStyles().single(), document.walls().single()
        )
        assertTrue(pieces.none { it.part == BimCarpentryPart.GLASS })
    }

    @Test
    fun shuttersSurviveSavingAsVersion35() {
        val document = placed(BimShutter(2, open = false, leafWidthMm = 525.0), louvred = true)
        val json = BimNativeCodec.encode(document)
        assertTrue(json.contains("\"schemaVersion\":35"))
        assertEquals(document.openingStyles(), BimNativeCodec.decode(json).openingStyles())
        // Sin lamas ni contraventana el archivo no cambia de versión.
        assertTrue(BimNativeCodec.encode(placed(null)).contains("\"schemaVersion\":8"))
    }
}
