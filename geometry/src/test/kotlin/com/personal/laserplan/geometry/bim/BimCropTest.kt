package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimSheetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BimCropTest {
    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Caja de 6 × 4 m a ejes, muros de 200 × 2600, con una ventana de 1200 × 1200 a 900. */
    private fun house(window: Boolean = false): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(6000.0, 0.0), BimPoint2(6000.0, 4000.0), BimPoint2(0.0, 4000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        val walls = nodes.indices.map {
            BimWall(BimWallId.generate(), nodes[it].id, nodes[(it + 1) % 4].id, level.id, 0.0, 200.0, 2600.0)
        }
        val opening = BimOpening(
            BimOpeningId.generate(), walls[0].id, BimOpeningType.WINDOW, 1000.0, 1200.0,
            BimSillHeight.Defined(900.0), 1200.0
        )
        return empty.run(
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) } +
                    if (window) listOf(BimCommand.PutOpening(opening)) else emptyList()
            )
        )
    }

    /** Volumen encerrado: solo es correcto si cuerpo y tapas cierran el sólido. */
    private fun volume(meshes: List<BimMesh>): Double = meshes.sumOf { mesh ->
        mesh.triangles.chunked(3).sumOf { (a, b, c) ->
            (a.xMm * (b.yMm * c.zMm - b.zMm * c.yMm) - a.yMm * (b.xMm * c.zMm - b.zMm * c.xMm) +
                a.zMm * (b.xMm * c.yMm - b.yMm * c.xMm)) / 6.0
        }
    }

    private fun area(meshes: List<BimMesh>): Double = meshes.sumOf { mesh ->
        mesh.triangles.chunked(3).sumOf { (a, b, c) ->
            abs((b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)) / 2.0
        }
    }

    private fun solids(scene: BimScene) =
        scene.meshes.filter { it.kind == BimMeshKind.WALL || it.kind == BimMeshKind.LINTEL }

    private val wide = BimClipBox(BimPoint3(-1000.0, -1000.0, -1000.0), BimPoint3(7000.0, 5000.0, 4000.0))

    /** Planta del anillo de muros: 6,2 × 4,2 menos 5,8 × 3,8. */
    private val ringArea = 6200.0 * 4200.0 - 5800.0 * 3800.0

    @Test
    fun aHorizontalCutClosesTheWallsWithAFlatCap() {
        val scene = BimSceneBuilder.build(house())
        val clipped = BimSceneClip.clip(scene, wide.copy(max = wide.max.copy(zMm = 1000.0)))
        assertEquals(ringArea * 1000.0, volume(solids(clipped)), 10.0)
        val caps = clipped.meshes.filter { it.cut }
        assertEquals(ringArea, area(caps), 10.0)
        assertTrue(caps.flatMap { it.triangles }.all { it.zMm == 1000.0 })
        assertEquals(1000.0, clipped.maximum.zMm, 1e-6)
        assertTrue(clipped.edges.all { it.zMm <= 1000.5 } && clipped.edges.size % 2 == 0)
    }

    @Test
    fun aVerticalCutAndACornerCutKeepTheExactVolume() {
        val scene = BimSceneBuilder.build(house())
        val half = BimSceneClip.clip(scene, wide.copy(max = wide.max.copy(xMm = 3000.0)))
        assertEquals(ringArea / 2.0 * 2600.0, volume(solids(half)), 10.0)
        val corner = BimSceneClip.clip(
            scene, BimClipBox(wide.min, BimPoint3(3000.0, 2000.0, 1300.0))
        )
        assertEquals(ringArea / 4.0 * 1300.0, volume(solids(corner)), 10.0)
    }

    @Test
    fun theCutThroughAWindowLeavesItsGap() {
        val scene = BimSceneBuilder.build(house(window = true))
        val clipped = BimSceneClip.clip(scene, wide.copy(max = wide.max.copy(zMm = 1500.0)))
        assertEquals(ringArea * 1500.0 - 1200.0 * 200.0 * 600.0, volume(solids(clipped)), 10.0)
        assertEquals(ringArea - 1200.0 * 200.0, area(solids(clipped).filter { it.cut }), 10.0)
    }

    @Test
    fun whatIsOutsideIsNotDrawnAndWhatIsInsideIsNotRebuilt() {
        val scene = BimSceneBuilder.build(house())
        val all = BimSceneClip.clip(scene, wide)
        assertEquals(scene.meshes.size, all.meshes.size)
        scene.meshes.zip(all.meshes).forEach { (before, after) -> assertSame(before, after) }
        val away = BimSceneClip.clip(
            scene, BimClipBox(BimPoint3(20_000.0, 0.0, 0.0), BimPoint3(21_000.0, 1000.0, 1000.0))
        )
        assertTrue(away.meshes.isEmpty() && away.edges.isEmpty() && away.openingVolumes.isEmpty())
        assertSame(scene, BimCrop().apply(house(), scene))
    }

    @Test
    fun aFaceNeverCrossesTheOppositeOne() {
        val moved = wide.moved(BimClipFace.TOP, -100_000.0)
        assertEquals(wide.min.zMm + BimClipBox.MIN_SIDE_MM, moved.max.zMm, 1e-9)
        assertEquals(wide.min.xMm + 250.0, wide.moved(BimClipFace.LEFT, 250.0).min.xMm, 1e-9)
        assertEquals(24, wide.edges().size)
    }

    @Test
    fun theTerrainCanStayInsideTheParcelWithoutLosingPoints() {
        val parcel = listOf(
            BimPoint2(-2000.0, -2000.0), BimPoint2(8000.0, -2000.0), BimPoint2(8000.0, 6000.0), BimPoint2(-2000.0, 6000.0)
        )
        val terrain = listOf(
            BimTerrainPoint(-9000.0, -9000.0, -900.0), BimTerrainPoint(19000.0, -9000.0, 1900.0),
            BimTerrainPoint(19000.0, 13000.0, 1900.0), BimTerrainPoint(-9000.0, 13000.0, -900.0)
        )
        val base = house()
        val document = base.run(BimCommand.PutSite(base.site.copy(parcel = parcel, terrain = terrain)))
        val scene = BimSceneBuilder.build(document)
        val inside = BimCrop(terrainInParcel = true).apply(document, scene)
        fun within(p: BimPoint3, slack: Double) =
            p.xMm >= -2000.0 - slack && p.xMm <= 8000.0 + slack && p.yMm >= -2000.0 - slack && p.yMm <= 6000.0 + slack
        assertTrue(scene.terrain.any { !within(it, 1.0) })
        assertTrue(inside.terrain.isNotEmpty() && inside.terrain.all { within(it, 1.0) })
        // Las cintas tienen ancho: pueden asomar la mitad del contorno.
        assertTrue(inside.siteLines.isNotEmpty() && inside.siteLines.all { within(it, 200.0) })
        assertEquals(4, document.site.terrain.size)
    }

    @Test
    fun aSavedSpatialViewKeepsItsCameraAndCrop() {
        val camera = BimOrbitCamera(BimPoint3(1.0, 2.0, 3.0), -30.0, 40.0, 9000.0, 45.0, true)
        val view = BimDrawingView(
            "v", "Vista 3D 1", BimViewKind.SPATIAL, "planta",
            hiddenModel = setOf(BimVisibilityCategory.ROOFS),
            spatial = BimSpatialSetup(camera, BimCrop(wide, true))
        )
        val text = BimSheetCodec.encode(BimSheetSet(listOf(view)))
        assertTrue("\"version\":7" in text.replace(" ", ""))
        assertEquals(view, BimSheetCodec.decode(text).views.single().copy(detail = view.detail))
    }
}
