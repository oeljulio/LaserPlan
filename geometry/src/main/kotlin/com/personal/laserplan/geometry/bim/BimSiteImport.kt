package com.personal.laserplan.geometry.bim

import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.w3c.dom.Element

/** Error de importación, con una explicación para el usuario. */
class BimSiteImportException(message: String) : Exception(message)

/** Parcela leída de un GML del Catastro: vértices (este, norte) en metros. */
data class BimCadastreParcel(
    val reference: String,
    val epsg: Int,
    val ring: List<BimPoint2>,
    val warnings: List<String>
)

/**
 * Puntos leídos de un texto, en metros: (x = este, y = norte, z). [projected] indica que
 * son coordenadas UTM y no medidas propias.
 */
data class BimPointList(val points: List<BimTerrainPoint>, val projected: Boolean, val repeated: Int)

/** Resultado de construir una parcela por lados. */
data class BimTraverse(val ring: List<BimPoint2>, val closureMm: Double, val message: String)

/** Nuevo emplazamiento y lo que conviene avisar de la importación. */
data class BimSiteImportResult(val site: BimSite, val message: String)

/** Lectura de parcelas y puntos del terreno. No usa red. */
object BimSiteImport {
    /** Sistemas UTM admitidos: ETRS89 (25828-25831), REGCAN95 (4082, 4083) y WGS84 (32627-32631). */
    val UTM_SYSTEMS: Set<Int> = (25828..25831).toSet() + setOf(4082, 4083) + (32627..32631).toSet()
    private const val MAX_CHARACTERS = 2_000_000
    private const val CLOSURE_TOLERANCE_MM = 100.0

    /** Lee el GML de parcela que descarga la sede del Catastro. */
    fun cadastreGml(text: String): BimCadastreParcel {
        if (text.length > MAX_CHARACTERS) fail("El archivo es demasiado grande.")
        // Sin declaraciones de tipo no hay entidades externas que resolver.
        if (text.contains("<!DOCTYPE") || text.contains("<!ENTITY")) fail("El archivo no es un GML admitido.")
        val root = try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = true
            factory.newDocumentBuilder().parse(ByteArrayInputStream(text.trimStart('\uFEFF').toByteArray(Charsets.UTF_8)))
                .documentElement
        } catch (error: Exception) {
            throw BimSiteImportException("El archivo no se puede leer como GML.")
        }
        fun all(element: Element, name: String): List<Element> {
            val nodes = element.getElementsByTagNameNS("*", name)
            return (0 until nodes.length).map { nodes.item(it) as Element }
        }
        data class Surface(val epsg: Int, val ring: List<BimPoint2>, val holes: Int)
        val surfaces = all(root, "exterior").map { exterior ->
            val list = all(exterior, "posList").singleOrNull()
                ?: fail("El contorno de la parcela no está en el formato esperado.")
            var node: Element? = list
            var srs = ""
            while (node != null && srs.isEmpty()) {
                srs = node.getAttribute("srsName")
                node = node.parentNode as? Element
            }
            val epsg = Regex("(\\d+)$").find(srs)?.value?.toIntOrNull()
                ?: fail("El archivo no indica el sistema de coordenadas.")
            if (epsg !in UTM_SYSTEMS) fail("El sistema EPSG:$epsg no está admitido; hace falta UTM (ETRS89 o REGCAN95).")
            val values = list.textContent.trim().split(Regex("\\s+")).map {
                it.toDoubleOrNull()?.takeIf(Double::isFinite) ?: fail("Hay una coordenada que no es un número.")
            }
            if (values.size < 6 || values.size % 2 != 0) fail("El contorno no tiene vértices suficientes.")
            val ring = values.chunked(2).map { BimPoint2(it[0], it[1]) }
            val patch = exterior.parentNode as Element
            Surface(epsg, open(ring), all(patch, "interior").size)
        }
        if (surfaces.isEmpty()) fail("El archivo no contiene ninguna parcela.")
        val best = surfaces.maxByOrNull { area(it.ring) }!!
        val warnings = buildList {
            if (surfaces.size > 1) add("El archivo trae ${surfaces.size} contornos; se ha tomado el mayor.")
            if (best.holes > 0) add("Los huecos interiores de la parcela no se importan.")
        }
        val reference = all(root, "nationalCadastralReference").firstOrNull()?.textContent?.trim().orEmpty()
        return BimCadastreParcel(reference.take(BimSite.MAX_TEXT), best.epsg, best.ring, warnings)
    }

    /**
     * Lee «x y z» (o «x y» si no [withHeight]) en metros, una línea por punto. Admite
     * separar con punto y coma, tabulador, espacios o comas; con comas, el decimal es punto.
     */
    fun pointList(text: String, withHeight: Boolean): BimPointList {
        if (text.length > MAX_CHARACTERS) fail("El archivo es demasiado grande.")
        val size = if (withHeight) 3 else 2
        val points = LinkedHashMap<Pair<Double, Double>, Double>()
        var repeated = 0
        var first = true
        text.trimStart('\uFEFF').lineSequence().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEachIndexed
            val fields = when {
                ';' in line || '\t' in line -> line.split(';', '\t').map { it.trim().replace(',', '.') }
                line.split(Regex("\\s+")).size >= size && !line.contains(", ") ->
                    line.split(Regex("\\s+")).map { it.replace(',', '.') }
                else -> line.split(',').map { it.trim() }
            }.filter { it.isNotEmpty() }
            val values = fields.map { it.toDoubleOrNull()?.takeIf(Double::isFinite) }
            // La primera línea puede ser el encabezado de columnas.
            val header = first && values.all { it == null }
            first = false
            if (header) return@forEachIndexed
            if (values.size != size || values.any { it == null }) {
                fail("Línea ${index + 1}: se esperaban $size números y hay «${line.take(40)}».")
            }
            val key = values[0]!! to values[1]!!
            val z = if (withHeight) values[2]!! else 0.0
            val previous = points[key]
            when {
                previous == null -> points[key] = z
                previous == z -> repeated++
                else -> fail("Línea ${index + 1}: ese punto ya está con otra altura.")
            }
        }
        if (points.size < 3) fail("Hacen falta al menos 3 puntos.")
        val projected = points.keys.count { abs(it.first) > 10_000.0 || abs(it.second) > 10_000.0 }
        if (projected != 0 && projected != points.size) fail("Se mezclan coordenadas UTM y medidas locales.")
        return BimPointList(points.map { BimTerrainPoint(it.key.first, it.key.second, it.value) }, projected > 0, repeated)
    }

    /**
     * Parcela a partir de sus lados, uno por línea: «longitud acimut» (metros y grados desde
     * el norte en sentido horario). Devuelve vértices en (este, norte) en mm desde el primero.
     * Si el recorrido no cierra por más de 10 cm se añade el lado que falta; nunca se reparte
     * el error entre los demás lados.
     */
    fun traverse(text: String): BimTraverse {
        val ring = ArrayList<BimPoint2>()
        var at = BimPoint2(0.0, 0.0)
        ring += at
        var sides = 0
        text.lineSequence().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEachIndexed
            val fields = line.split(Regex("[;\\s]+")).filter { it.isNotEmpty() }.map { it.replace(',', '.') }
            val length = fields.getOrNull(0)?.toDoubleOrNull()
            val azimuth = fields.getOrNull(1)?.toDoubleOrNull()
            if (fields.size != 2 || length == null || azimuth == null || !length.isFinite() || length <= 0.0 ||
                length > 2000.0 || !azimuth.isFinite()
            ) fail("Línea ${index + 1}: escribe la longitud en metros y el acimut en grados, por ejemplo «12,50 90».")
            val a = Math.toRadians(azimuth)
            at = BimPoint2(at.xMm + length * 1000.0 * sin(a), at.yMm + length * 1000.0 * cos(a))
            ring += at
            sides++
            if (sides > BimSite.MAX_PARCEL_POINTS) fail("Demasiados lados.")
        }
        if (sides < 2) fail("Escribe al menos dos lados.")
        val closure = hypot(at.xMm, at.yMm)
        val message = if (closure <= CLOSURE_TOLERANCE_MM && sides >= 3) {
            ring.removeAt(ring.lastIndex)
            if (closure < 0.5) "El recorrido cierra exacto." else
                "El recorrido cierra con ${cm(closure)} cm de error: lo absorbe el último lado."
        } else {
            "El recorrido no cierra: se ha añadido un último lado de ${"%.2f".format(closure / 1000.0)} m."
        }
        return BimTraverse(ring, closure, message)
    }

    /** Coloca en el modelo una parcela del Catastro. */
    fun withCadastre(document: BimDocument, parcel: BimCadastreParcel): BimSiteImportResult {
        val site = document.site
        val geo = reference(document, parcel.epsg, parcel.ring)
        val ring = parcel.ring.map { model(site, geo, it.xMm, it.yMm) }
        val result = site.copy(
            georeference = geo, parcel = ring,
            cadastralReference = parcel.reference.ifEmpty { site.cadastralReference }
        )
        val message = buildList {
            add("Parcela de ${"%.0f".format(result.parcelAreaM2())} m² importada (EPSG:${parcel.epsg}).")
            if (site.northDegrees == null) add("Indica el norte si la planta no tiene el norte arriba.")
            addAll(parcel.warnings)
        }.joinToString(" ")
        return BimSiteImportResult(result, message)
    }

    /** Coloca una parcela dada por lados o por coordenadas locales, centrada en el edificio. */
    fun withParcel(document: BimDocument, worldMm: List<BimPoint2>, note: String): BimSiteImportResult {
        val site = document.site
        val north = site.northDegrees ?: 0.0
        val turned = worldMm.map { BimSite.toModel(it.xMm, it.yMm, north) }
        val centre = buildingCentre(document)
        val middle = centroid(turned)
        val ring = turned.map { BimPoint2(it.xMm - middle.xMm + centre.xMm, it.yMm - middle.yMm + centre.yMm) }
        val result = site.copy(parcel = ring)
        return BimSiteImportResult(result, "Parcela de ${"%.0f".format(result.parcelAreaM2())} m². $note".trim())
    }

    /** Parcela desde una lista de vértices UTM. */
    fun withUtmParcel(document: BimDocument, ring: List<BimPoint2>, epsg: Int): BimSiteImportResult =
        withCadastre(document, BimCadastreParcel("", epsg, open(ring), emptyList()))

    /**
     * Puntos del terreno. [absolute] indica que las alturas son altitudes sobre el mar y
     * hay que restarles la de la cota 0,00; si no, ya son relativas a ella.
     */
    fun withTerrain(document: BimDocument, list: BimPointList, epsg: Int, absolute: Boolean): BimSiteImportResult {
        val site = document.site
        val zero = if (!absolute) 0.0 else site.zeroAltitudeM
            ?: fail("Indica antes la altitud de la cota 0,00, o marca que las alturas ya son relativas a ella.")
        if (list.points.size > BimSite.MAX_TERRAIN_POINTS) {
            fail("Hay ${list.points.size} puntos; el máximo es ${BimSite.MAX_TERRAIN_POINTS}.")
        }
        val geo = if (list.projected) reference(document, epsg, list.points.map { BimPoint2(it.xMm, it.yMm) }) else null
        val terrain = list.points.map { point ->
            val p = if (geo != null) model(site, geo, point.xMm, point.yMm)
            else BimSite.toModel(point.xMm * 1000.0, point.yMm * 1000.0, site.northDegrees ?: 0.0)
            BimTerrainPoint(p.xMm, p.yMm, round((point.zMm - zero) * 1000.0))
        }
        val result = site.copy(terrain = terrain, georeference = geo ?: site.georeference)
        val message = buildList {
            add("${terrain.size} puntos de terreno, de ${BimFloors.label(terrain.minOf { it.zMm })} a ${BimFloors.label(terrain.maxOf { it.zMm })} m.")
            if (list.repeated > 0) add("Se han ignorado ${list.repeated} puntos repetidos.")
            if (BimTerrainSurface.of(terrain).isEmpty) add("Están todos alineados: no forman superficie.")
        }.joinToString(" ")
        return BimSiteImportResult(result, message)
    }

    /** Sin coordenadas reales aún, el centro de lo importado cae en el centro del edificio. */
    private fun reference(document: BimDocument, epsg: Int, world: List<BimPoint2>): BimGeoReference {
        if (epsg !in UTM_SYSTEMS) fail("El sistema EPSG:$epsg no está admitido.")
        document.site.georeference?.let {
            if (it.epsg != epsg) {
                fail("El proyecto usa EPSG:${it.epsg} y el archivo EPSG:$epsg. Borra la parcela y el terreno para cambiar.")
            }
            return it
        }
        val middle = centroid(world)
        val centre = BimSite.toWorld(buildingCentre(document), document.site.northDegrees ?: 0.0)
        return BimGeoReference(epsg, middle.xMm - centre.xMm / 1000.0, middle.yMm - centre.yMm / 1000.0)
    }

    private fun model(site: BimSite, geo: BimGeoReference, easting: Double, northing: Double): BimPoint2 {
        val p = BimSite.toModel(
            (easting - geo.eastingM) * 1000.0, (northing - geo.northingM) * 1000.0, site.northDegrees ?: 0.0
        )
        return BimPoint2(round(p.xMm), round(p.yMm))
    }

    /** A la milésima de milímetro, para no arrastrar el ruido de restar coordenadas grandes. */
    private fun round(value: Double): Double = Math.round(value * 1000.0) / 1000.0

    private fun buildingCentre(document: BimDocument): BimPoint2 {
        val points = document.walls().flatMap { wall ->
            listOfNotNull(document.node(wall.startNodeId)?.position, document.node(wall.endNodeId)?.position)
        }
        if (points.isEmpty()) return BimPoint2(0.0, 0.0)
        return BimPoint2(
            (points.minOf { it.xMm } + points.maxOf { it.xMm }) / 2.0,
            (points.minOf { it.yMm } + points.maxOf { it.yMm }) / 2.0
        )
    }

    /** Centro de la caja: basta para colocar y no depende de cómo se repartan los vértices. */
    private fun centroid(points: List<BimPoint2>) = BimPoint2(
        (points.minOf { it.xMm } + points.maxOf { it.xMm }) / 2.0,
        (points.minOf { it.yMm } + points.maxOf { it.yMm }) / 2.0
    )

    private fun open(ring: List<BimPoint2>): List<BimPoint2> =
        if (ring.size > 1 && ring.first().distanceTo(ring.last()) < 0.001) ring.dropLast(1) else ring

    private fun area(ring: List<BimPoint2>): Double {
        // Respecto al primer vértice: con coordenadas UTM se perdería precisión.
        val o = ring.first()
        return abs(
            ring.indices.sumOf {
                val a = ring[it]
                val b = ring[(it + 1) % ring.size]
                (a.xMm - o.xMm) * (b.yMm - o.yMm) - (b.xMm - o.xMm) * (a.yMm - o.yMm)
            }
        ) / 2.0
    }

    private fun cm(mm: Double) = "%.1f".format(mm / 10.0)

    private fun fail(message: String): Nothing = throw BimSiteImportException(message)
}
