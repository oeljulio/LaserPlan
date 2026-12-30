package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import com.personal.laserplan.geometry.persistence.BimSheetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BimSiteTest {
    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Caja de 6 × 4 m a ejes. */
    private fun house(): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single()
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(6000.0, 0.0), BimPoint2(6000.0, 4000.0), BimPoint2(0.0, 4000.0)
        ).map { BimNode(BimNodeId.generate(), level.id, it) }
        val walls = nodes.indices.map {
            BimWall(BimWallId.generate(), nodes[it].id, nodes[(it + 1) % 4].id, level.id, 0.0, 200.0, 2600.0)
        }
        return empty.run(BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) }))
    }

    private val square = listOf(
        BimPoint2(-2000.0, -2000.0), BimPoint2(8000.0, -2000.0), BimPoint2(8000.0, 6000.0), BimPoint2(-2000.0, 6000.0)
    )

    /** Plano inclinado: sube 1 m cada 10 m hacia +X. */
    private val slope = listOf(
        BimTerrainPoint(-5000.0, -5000.0, -500.0), BimTerrainPoint(15000.0, -5000.0, 1500.0),
        BimTerrainPoint(15000.0, 9000.0, 1500.0), BimTerrainPoint(-5000.0, 9000.0, -500.0)
    )

    private fun gml(coordinates: String, srs: String = "urn:ogc:def:crs:EPSG::32628") = """<?xml version="1.0" encoding="utf-8"?>
<FeatureCollection xmlns="http://www.opengis.net/wfs/2.0" xmlns:gml="http://www.opengis.net/gml/3.2" xmlns:cp="http://inspire.ec.europa.eu/schemas/cp/4.0">
 <member><cp:CadastralParcel gml:id="ES.SDGC.CP.1">
  <cp:areaValue uom="m2">200</cp:areaValue>
  <cp:geometry><gml:MultiSurface gml:id="m" srsName="$srs"><gml:surfaceMember><gml:Surface gml:id="s">
   <gml:patches><gml:PolygonPatch><gml:exterior><gml:LinearRing>
    <gml:posList srsDimension="2" count="5">$coordinates</gml:posList>
   </gml:LinearRing></gml:exterior></gml:PolygonPatch></gml:patches>
  </gml:Surface></gml:surfaceMember></gml:MultiSurface></cp:geometry>
  <cp:nationalCadastralReference>1234567AB1234C</cp:nationalCadastralReference>
 </cp:CadastralParcel></member>
</FeatureCollection>"""

    private val ring = "500000.00 3100000.00 500020.00 3100000.00 500020.00 3100010.00 500000.00 3100010.00 500000.00 3100000.00"

    @Test
    fun northTurnsEastAndNorthIntoDrawingAxes() {
        // Norte a 90° a la derecha de arriba: el norte real apunta a +X y el este a -Y.
        val north = BimSite.toModel(0.0, 10.0, 90.0)
        assertEquals(10.0, north.xMm, 1e-9)
        assertEquals(0.0, north.yMm, 1e-9)
        val east = BimSite.toModel(10.0, 0.0, 90.0)
        assertEquals(0.0, east.xMm, 1e-9)
        assertEquals(-10.0, east.yMm, 1e-9)
        val back = BimSite.toWorld(BimSite.toModel(3.0, 7.0, 33.0), 33.0)
        assertEquals(3.0, back.xMm, 1e-9)
        assertEquals(7.0, back.yMm, 1e-9)
    }

    @Test
    fun theSiteIsSavedWithTheModelOnlyWhenItExists() {
        val plain = house()
        assertTrue(BimNativeCodec.schemaVersionOf(BimNativeCodec.encode(plain)) < 27)
        val site = BimSite(
            "Arona", "REF", 28.1, -16.7, 45.5, 12.0, BimGeoReference(32628, 500000.0, 3100000.0), square, slope
        )
        val located = plain.run(BimCommand.PutSite(site))
        val text = BimNativeCodec.encode(located)
        assertEquals(27, BimNativeCodec.schemaVersionOf(text))
        val read = BimNativeCodec.decode(text)
        assertEquals(site, read.site)
        assertEquals(text, BimNativeCodec.encode(read))
    }

    @Test
    fun anEmptyProjectWithOnlyASiteCanBeReopened() {
        val located = BimDocument.empty().run(BimCommand.PutSite(BimSite(municipality = "Arona")))
        assertEquals("Arona", BimNativeCodec.decode(BimNativeCodec.encode(located)).site.municipality)
    }

    @Test
    fun undoAndRedoRestoreTheSite() {
        val history = BimHistory.of(house())
        val changed = history.execute(BimCommand.PutSite(BimSite(municipality = "Adeje", parcel = square))).history
        assertEquals("Adeje", changed.document.site.municipality)
        val undone = changed.undo()!!.history
        assertTrue(undone.document.site.isDefault)
        assertEquals(square, undone.redo()!!.history.document.site.parcel)
    }

    @Test
    fun aCrossedOrTinyParcelIsRejected() {
        val bow = listOf(square[0], square[2], square[1], square[3])
        assertThrows(Exception::class.java) { house().run(BimCommand.PutSite(BimSite(parcel = bow))) }
        assertThrows(Exception::class.java) { house().run(BimCommand.PutSite(BimSite(parcel = square.take(2)))) }
        assertThrows(Exception::class.java) { house().run(BimCommand.PutSite(BimSite(latitude = 120.0))) }
        assertEquals(80.0, BimSite(parcel = square).parcelAreaM2(), 1e-9)
    }

    @Test
    fun aCadastreParcelKeepsItsSizeAndLandsOnTheBuilding() {
        val parcel = BimSiteImport.cadastreGml(gml(ring))
        assertEquals("1234567AB1234C", parcel.reference)
        assertEquals(32628, parcel.epsg)
        assertEquals(4, parcel.ring.size)
        val result = BimSiteImport.withCadastre(house(), parcel)
        assertEquals(200.0, result.site.parcelAreaM2(), 1e-6)
        // Centrada en la casa (3 m, 2 m).
        assertEquals(3000.0, result.site.parcel.map { it.xMm }.average(), 0.01)
        assertEquals(2000.0, result.site.parcel.map { it.yMm }.average(), 0.01)
        // El origen del modelo queda 3 m al oeste y 2 m al sur del centro real.
        assertEquals(500007.0, result.site.georeference!!.eastingM, 1e-6)
        assertEquals(3100003.0, result.site.georeference!!.northingM, 1e-6)
    }

    @Test
    fun turningTheNorthTurnsOnlyWhatHasRealCoordinates() {
        val house = house()
        val located = BimSiteImport.withCadastre(house, BimSiteImport.cadastreGml(gml(ring))).site
        val turned = BimSiteCommands.setNorth(located, 90.0)
        assertEquals(200.0, turned.parcelAreaM2(), 1e-6)
        // El lado de 20 m iba hacia el este; ahora va hacia abajo en el dibujo.
        val side = turned.parcelSides().first()
        assertEquals(0.0, side.second.xMm - side.first.xMm, 1e-6)
        assertEquals(-20000.0, side.second.yMm - side.first.yMm, 1e-6)
        val drawn = BimSite(parcel = square)
        assertEquals(square, BimSiteCommands.setNorth(drawn, 90.0).parcel)
    }

    @Test
    fun movingTheParcelKeepsItsRealCoordinates() {
        val site = BimSiteImport.withCadastre(house(), BimSiteImport.cadastreGml(gml(ring))).site
        val moved = BimSiteCommands.move(site, 1500.0, -500.0)
        fun easting(s: BimSite) = s.georeference!!.eastingM + s.parcel.first().xMm / 1000.0
        fun northing(s: BimSite) = s.georeference!!.northingM + s.parcel.first().yMm / 1000.0
        assertEquals(easting(site), easting(moved), 1e-6)
        assertEquals(northing(site), northing(moved), 1e-6)
    }

    @Test
    fun unreadableOrUnsupportedFilesAreRefused() {
        assertThrows(BimSiteImportException::class.java) { BimSiteImport.cadastreGml("hola") }
        assertThrows(BimSiteImportException::class.java) {
            BimSiteImport.cadastreGml(gml(ring, "urn:ogc:def:crs:EPSG::4326"))
        }
        assertThrows(BimSiteImportException::class.java) {
            BimSiteImport.cadastreGml("<!DOCTYPE x [<!ENTITY a SYSTEM \"file:///etc/passwd\">]><x>&a;</x>")
        }
        val located = house().run(
            BimCommand.PutSite(BimSiteImport.withCadastre(house(), BimSiteImport.cadastreGml(gml(ring))).site)
        )
        val other = BimSiteImport.cadastreGml(gml(ring, "urn:ogc:def:crs:EPSG::25830"))
        assertThrows(BimSiteImportException::class.java) { BimSiteImport.withCadastre(located, other) }
    }

    @Test
    fun aRealCadastreParcelIsImportedSavedAndReopened() {
        // Parcela real del Catastro; su superficie oficial (913 m²) es la comprobación independiente.
        val text = javaClass.getResource("/catastro/7589316CS7478N.gml")!!.readText(Charsets.UTF_8)
        val parcel = BimSiteImport.cadastreGml(text)
        assertEquals("7589316CS7478N", parcel.reference)
        assertEquals(32628, parcel.epsg)
        // 44 coordenadas en el archivo; la última repite la primera.
        assertEquals(43, parcel.ring.size)
        val result = BimSiteImport.withCadastre(house(), parcel)
        assertEquals(913.0, result.site.parcelAreaM2(), 1.0)
        val located = house().run(BimCommand.PutSite(result.site))
        val reopened = BimNativeCodec.decode(BimNativeCodec.encode(located))
        assertEquals(result.site, reopened.site)
        // Los vértices vuelven a sus coordenadas UTM.
        val geo = reopened.site.georeference!!
        assertEquals(377366.51, geo.eastingM + reopened.site.parcel.first().xMm / 1000.0, 0.001)
        assertEquals(3149067.89, geo.northingM + reopened.site.parcel.first().yMm / 1000.0, 0.001)
    }

    @Test
    fun pointsAreReadWithDotsOrCommas() {
        val semicolon = BimSiteImport.pointList("x;y;z\n0;0;1,5\n10;0;2\n0;10;3", true)
        val comma = BimSiteImport.pointList("0,0,1.5\n10, 0, 2\n0,10,3", true)
        val spaces = BimSiteImport.pointList("0 0 1,5\n10 0 2\n0 10 3\n0 10 3", true)
        assertEquals(semicolon.points, comma.points)
        assertEquals(semicolon.points, spaces.points)
        assertEquals(1.5, semicolon.points.first().zMm, 0.0)
        assertEquals(1, spaces.repeated)
        assertThrows(BimSiteImportException::class.java) { BimSiteImport.pointList("0 0 1\n10 0\n0 10 3", true) }
        assertThrows(BimSiteImportException::class.java) { BimSiteImport.pointList("0 0 1\n0 0 2\n0 10 3", true) }
    }

    @Test
    fun sidesBuildTheParcelAndSayHowItCloses() {
        val closed = BimSiteImport.traverse("20 90\n10 0\n20 270\n10 180")
        assertEquals(4, closed.ring.size)
        assertEquals(0.0, closed.closureMm, 0.001)
        val open = BimSiteImport.traverse("20 90\n10 0\n15 270")
        assertEquals(4, open.ring.size)
        assertTrue(open.message.contains("no cierra"))
        assertEquals(200.0, BimSiteImport.withParcel(house(), closed.ring, "").site.parcelAreaM2(), 1e-6)
    }

    @Test
    fun altitudesNeedTheZeroOfTheProject() {
        val list = BimSiteImport.pointList("0 0 101\n10 0 102\n0 10 103", true)
        assertThrows(BimSiteImportException::class.java) { BimSiteImport.withTerrain(house(), list, 32628, true) }
        val known = house().run(BimCommand.PutSite(BimSite(zeroAltitudeM = 100.0)))
        val site = BimSiteImport.withTerrain(known, list, 32628, true).site
        assertEquals(listOf(1000.0, 2000.0, 3000.0), site.terrain.map { it.zMm })
        assertNull(site.georeference)
    }

    @Test
    fun theTerrainGivesHeightsContoursAndProfiles() {
        val surface = BimTerrainSurface.of(slope)
        assertEquals(500.0, surface.heightAt(BimPoint2(5000.0, 2000.0))!!, 1e-6)
        assertNull(surface.heightAt(BimPoint2(20000.0, 0.0)))
        val contour = surface.contours(1000.0).filter { it.zMm == 1000.0 }
        assertTrue(contour.isNotEmpty())
        contour.forEach {
            assertEquals(10000.0, it.from.xMm, 1e-6)
            assertEquals(10000.0, it.to.xMm, 1e-6)
        }
        val profile = surface.profile(BimPoint2(-10000.0, 1000.0), BimPoint2(20000.0, 1000.0))
        assertEquals(5000.0, profile.first().first.xMm, 1e-6)
        assertEquals(25000.0, profile.last().second.xMm, 1e-6)
        assertEquals(-500.0, profile.first().first.yMm, 1e-6)
        assertEquals(1500.0, profile.last().second.yMm, 1e-6)
        assertTrue(BimTerrainSurface.of(slope.take(2)).isEmpty)
    }

    @Test
    fun theTerrainShowsInSectionsAndElevationsAndCanBeHidden() {
        val document = house().run(BimCommand.PutSite(BimSite(terrain = slope)))
        val scene = BimSceneBuilder.build(document)
        assertTrue(scene.terrain.isNotEmpty())
        // No agranda el encuadre del edificio.
        assertEquals(BimSceneBuilder.build(house()).maximum.xMm, scene.maximum.xMm, 1e-6)
        val line = BimSectionLine(BimPoint2(-1000.0, 2000.0), BimPoint2(7000.0, 2000.0))
        val section = BimElevationBuilder.section(scene, line)
        assertEquals(-100.0, section.ground.first().first.yMm, 1e-6)
        assertEquals(700.0, section.ground.last().second.yMm, 1e-6)
        assertTrue(BimElevationBuilder.elevation(scene, 0.0).ground.isNotEmpty())
        val hidden = BimVisibility(setOf(BimVisibilityCategory.TERRAIN)).hiddenIds(document)
        assertTrue(BimSceneBuilder.build(document, hidden).terrain.isEmpty())
        assertTrue(BimElevationBuilder.section(scene, line, hidden).ground.isEmpty())
    }

    @Test
    fun theSiteViewDrawsTheParcelAndIsSaved() {
        val document = house().run(BimCommand.PutSite(BimSite(parcel = square, terrain = slope)))
        val view = BimDrawingView(
            "e", "Emplazamiento", BimViewKind.SITE, document.levels().single().id.value, scale = 200
        )
        val content = BimSheetComposer.content(document, view, null, 1200.0)
        val texts = content.items.filterIsInstance<BimSheetText>().map { it.text }
        assertTrue(texts.contains("10.00") || texts.contains("10,00"))
        assertTrue(texts.any { it.startsWith("Parcela 80") })
        // 10 m a 1:200 son 50 mm de papel, más márgenes.
        assertTrue(content.widthMm > 50.0)
        val set = BimSheetSet(listOf(view))
        val text = BimSheetCodec.encode(set)
        assertTrue(text.contains("\"version\":6"))
        assertEquals(set, BimSheetCodec.decode(text))
    }

    @Test
    fun theParcelAndTheReliefReachThe3dSceneAndCanBeHidden() {
        val inner = listOf(
            BimPoint2(-3000.0, -3000.0), BimPoint2(9000.0, -3000.0), BimPoint2(9000.0, 7000.0),
            BimPoint2(-3000.0, 7000.0)
        )
        val scene = BimSceneBuilder.build(house().run(BimCommand.PutSite(BimSite(parcel = inner, terrain = slope))))
        // La superficie dibujada tiene exactamente la planta de la parcela (12 × 10 m).
        val area = scene.parcel.chunked(3).sumOf { (a, b, c) ->
            ((b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)) / 2.0
        }
        assertEquals(120e6, area, 1.0)
        // Y sigue la pendiente del terreno, 4 cm por encima.
        scene.parcel.forEach { assertEquals(it.xMm / 10.0 + 40.0, it.zMm, 0.01) }
        assertTrue(scene.siteLines.isNotEmpty())
        val hidden = BimSceneBuilder.build(
            house().run(BimCommand.PutSite(BimSite(parcel = inner, terrain = slope))), setOf(BimVisibility.TERRAIN_ID)
        )
        assertTrue(hidden.parcel.isEmpty() && hidden.siteLines.isEmpty() && hidden.terrain.isEmpty())
    }

    @Test
    fun aParcelWithoutTerrainIsStillSeenIn3d() {
        val scene = BimSceneBuilder.build(house().run(BimCommand.PutSite(BimSite(parcel = square))))
        assertTrue(scene.terrain.isEmpty())
        assertTrue(scene.parcel.isNotEmpty() && scene.parcel.all { it.zMm == -40.0 })
        assertTrue(scene.siteLines.isNotEmpty())
    }
}
