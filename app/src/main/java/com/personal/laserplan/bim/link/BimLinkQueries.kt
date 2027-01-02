package com.personal.laserplan.bim.link

import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimSiteReview
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimRailing
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Base64
import com.personal.laserplan.bim.plan.BimSheetRenderer
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDrainage
import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimElevationBuilder
import com.personal.laserplan.geometry.bim.BimFoundationIds
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimMesh
import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimObjectCatalog
import com.personal.laserplan.geometry.bim.BimObjectMount
import com.personal.laserplan.geometry.bim.BimOpeningCatalog
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimPlanProjection
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPlanSheetBuilder
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimPrintView
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimRoomReport
import com.personal.laserplan.geometry.bim.BimRoomSeparator
import com.personal.laserplan.geometry.bim.BimSceneBuilder
import com.personal.laserplan.geometry.bim.BimSectionKind
import com.personal.laserplan.geometry.bim.BimSectionLine
import com.personal.laserplan.geometry.bim.BimSectionTypeCatalog
import com.personal.laserplan.geometry.bim.BimSheetArc
import com.personal.laserplan.geometry.bim.BimSheetComposer
import com.personal.laserplan.geometry.bim.BimSheetHatch
import com.personal.laserplan.geometry.bim.BimSheetItem
import com.personal.laserplan.geometry.bim.BimSheetPath
import com.personal.laserplan.geometry.bim.BimSheetText
import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimSlabCatalog
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimWallCatalog
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import java.io.ByteArrayOutputStream
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

/** Lo que la app enseña a Claude: el proyecto abierto, sin rótulo ni situación. */
data class BimLinkProject(
    val name: String,
    val document: BimDocument,
    val cutHeightMm: Double,
    val id: String = ""
)

/** Respuestas a las consultas de Claude. Solo lee el modelo. Medidas en milímetros. */
object BimLinkQueries {
    /** Tope de caracteres de una respuesta de texto, por debajo del límite de Claude. */
    private const val MAX_TEXT = 60_000
    private const val IMAGE_PX = 1600.0
    private const val TEXT_PROBE = 100f

    /** Devuelve el contenido de la respuesta MCP a [tool]. */
    fun answer(project: BimLinkProject, tool: String, args: JSONObject): JSONObject = try {
        when (tool) {
            "estado" -> text(state(project).put("puedeModificar", BimLink.canModify))
            "revisar" -> text(review(project.document))
            "tipos" -> text(types(project.document))
            "listar" -> text(list(project, level(project.document, args), args.optString("que", "todo")))
            "ver" -> view(project, args)
            else -> error("LaserPlan no conoce «$tool». Actualiza la app.")
        }
    } catch (failure: Exception) {
        error(failure.message ?: "No se pudo responder.")
    }

    /** Respuesta de error con su motivo. */
    fun error(message: String): JSONObject = content(
        JSONObject().put("type", "text").put("text", message)
    ).put("isError", true)

    private fun content(item: JSONObject) = JSONObject().put("content", JSONArray().put(item))

    private fun text(value: JSONObject): JSONObject {
        val written = value.toString()
        require(written.length <= MAX_TEXT) { "La respuesta es demasiado larga; pide una sola clase con «que»." }
        return content(JSONObject().put("type", "text").put("text", written))
    }

    private fun level(document: BimDocument, args: JSONObject): BimLevel {
        val asked = args.optString("nivel").trim()
        return document.levels().firstOrNull { it.id.value == asked }
            ?: document.levels().firstOrNull { it.name.equals(asked, ignoreCase = true) }
            ?: throw IllegalArgumentException(
                "No existe el nivel «$asked». Niveles: " + document.levels().joinToString { it.name }
            )
    }

    /** Milímetros con una décima, suficiente para leer sin ruido de coma flotante. */
    private fun mm(value: Double): Any = (value * 10).roundToLong() / 10.0

    private fun point(p: BimPoint2) = JSONArray().put(mm(p.xMm)).put(mm(p.yMm))

    private fun <T> array(values: Iterable<T>, build: (T) -> Any) =
        JSONArray().also { out -> values.forEach { out.put(build(it)) } }

    private fun state(project: BimLinkProject): JSONObject {
        val document = project.document
        val walls = document.walls()
        val onWall = walls.associate { it.id to it.levelId }
        return JSONObject()
            .put("proyecto", project.name)
            .put("revision", document.revision)
            .put("unidades", "mm")
            .put("ejes", array(BimGridCommands.lines(document)) {
                JSONObject().put("nombre", it.label).put("inicio", point(it.start)).put("fin", point(it.end))
            })
            .put("niveles", array(document.levels().sortedBy { it.elevationMm }) { level ->
                JSONObject()
                    .put("id", level.id.value)
                    .put("nombre", level.name)
                    .put("cotaMm", mm(level.elevationMm))
                    .put("alturaMm", level.heightMm?.let(::mm) ?: JSONObject.NULL)
                    .put("muros", walls.count { it.levelId == level.id })
                    .put("huecos", document.openings().count { onWall[it.hostWallId] == level.id })
                    .put("recintos", document.spaces().count { it.levelId == level.id })
                    .put("forjados", document.slabs().count { it.levelId == level.id })
                    .put("elementos", document.elements().count { it.levelId == level.id })
                    .put("cimentacion", level.foundation != null)
            })
    }

    /** Tipos de muro, puerta y ventana del proyecto y del catálogo. */
    private fun types(document: BimDocument): JSONObject {
        fun wall(name: String, thickness: Double, source: String) =
            JSONObject().put("nombre", name).put("grosorMm", mm(thickness)).put("origen", source)
        val walls = JSONArray()
        document.wallTypes().forEach { walls.put(wall(it.name, it.thicknessMm, "proyecto")) }
        BimWallCatalog.templates.forEach { template ->
            walls.put(wall(template.name, template.layers.sumOf { it.thicknessMm }, "catálogo"))
        }
        val openings = JSONArray()
        (document.openingStyles().map { it to "proyecto" } + BimOpeningCatalog.templates.map { it to "catálogo" })
            .forEach { (style, source) ->
                openings.put(
                    JSONObject()
                        .put("nombre", style.name)
                        .put("clase", if (style.category == BimOpeningType.DOOR) "puerta" else "ventana")
                        .put("anchoDeObraMm", mm(style.holeWidthMm))
                        .put("altoDeObraMm", mm(style.holeHeightMm))
                        .put("alfeizarMm", mm(style.sillMm))
                        .put("origen", source)
                )
            }
        val sections = JSONArray()
        (document.sectionTypes().map { it to "proyecto" } + BimSectionTypeCatalog.templates.map { it to "catálogo" })
            .forEach { (type, source) ->
                sections.put(
                    JSONObject().put("nombre", type.name)
                        .put("clase", if (type.kind == BimSectionKind.COLUMN) "pilar" else "viga")
                        .put("anchoMm", mm(type.widthMm)).put("fondoOCantoMm", mm(type.depthMm))
                        .put("origen", source)
                )
            }
        val slabs = JSONArray()
        document.slabTypes().forEach {
            slabs.put(JSONObject().put("nombre", it.name).put("espesorMm", mm(it.thicknessMm)).put("origen", "proyecto"))
        }
        BimSlabCatalog.templates.forEach { template ->
            slabs.put(
                JSONObject().put("nombre", template.name)
                    .put("espesorMm", mm(template.layers.sumOf { it.thicknessMm })).put("origen", "catálogo")
            )
        }
        val objects = JSONArray()
        (document.objectDefinitions() + BimObjectCatalog.all).distinctBy { it.id }.forEach {
            objects.put(
                JSONObject().put("nombre", it.name).put("anchoMm", mm(it.widthMm)).put("fondoMm", mm(it.depthMm))
                    .put("altoMm", mm(it.heightMm)).put("contraPared", it.mount == BimObjectMount.WALL)
            )
        }
        return JSONObject().put("muros", walls).put("puertasYVentanas", openings)
            .put("pilaresYVigas", sections).put("forjadosYCubiertas", slabs).put("objetos", objects)
    }

    private fun list(project: BimLinkProject, level: BimLevel, what: String): JSONObject {
        val document = project.document
        val known = listOf("muros", "huecos", "recintos", "forjados", "elementos", "todo")
        require(what in known) { "«que» debe ser uno de: " + known.joinToString() }
        fun wants(kind: String) = what == "todo" || what == kind
        val out = JSONObject().put("nivel", level.name).put("revision", document.revision)
        val walls = document.walls().filter { it.levelId == level.id }
        if (wants("muros")) out.put("muros", array(walls) { wall ->
            val start = document.node(wall.startNodeId)!!.position
            val end = document.node(wall.endNodeId)!!.position
            JSONObject()
                .put("id", wall.id.value)
                .put("tipo", wall.typeId?.let { document.wallType(it)?.name } ?: "Genérico")
                .put("inicio", point(start))
                .put("fin", point(end))
                .put("longitudEjeMm", mm(start.distanceTo(end)))
                .put("grosorMm", mm(wall.thicknessMm))
                .put("alturaMm", mm(wall.heightMm))
                .put("baseMm", mm(wall.baseOffsetMm))
        })
        if (wants("huecos")) {
            val ids = walls.map { it.id }.toSet()
            out.put("huecos", array(document.openings().filter { it.hostWallId in ids }) { opening ->
                JSONObject()
                    .put("id", opening.id.value)
                    .put("clase", when (opening.type.name) { "DOOR" -> "puerta"; "WINDOW" -> "ventana"; else -> "paso" })
                    .put("tipo", opening.styleId?.let { document.openingStyle(it)?.name } ?: JSONObject.NULL)
                    .put("muro", opening.hostWallId.value)
                    .put("desdeInicioDelMuroMm", mm(opening.offsetFromStartMm))
                    .put("anchoMm", mm(opening.widthMm))
                    .put("altoMm", mm(opening.heightMm))
                    .put("alfeizarMm", (opening.sillHeightMm as? BimSillHeight.Defined)?.let { mm(it.valueMm) }
                        ?: JSONObject.NULL)
                    .put("bisagraAlFinal", opening.hingeAtEnd)
                    .put("abreDerecha", opening.opensRight)
            })
        }
        if (wants("recintos")) {
            val faces = projection(document, level)?.let { projected ->
                BimRoomGeometry.faces(
                    projected.wallRegions,
                    document.draftingItems().filterIsInstance<BimRoomSeparator>().filter { it.levelId == level.id }
                )
            }.orEmpty()
            out.put("recintos", array(BimRoomReport.rows(document, level.id, faces)) { row ->
                JSONObject()
                    .put("numero", row.room.number)
                    .put("nombre", row.room.name)
                    .put("superficieM2", row.areaMm2?.let { (it / 10_000.0).roundToLong() / 100.0 } ?: JSONObject.NULL)
                    .put("punto", row.room.location?.let(::point) ?: JSONObject.NULL)
            })
        }
        if (wants("forjados")) out.put("forjados", array(document.slabs().filter { it.levelId == level.id }) { slab ->
            JSONObject()
                .put("id", slab.id.value)
                .put("nombre", slab.name)
                .put("tipo", slab.typeId?.let { document.slabType(it)?.name } ?: "Genérico")
                .put("espesorMm", mm(slab.thicknessMm))
                .put("caraSuperiorMm", mm(slab.topOffsetMm))
                .put("punto", point(slab.location))
                .put("contornoPropio", array(slab.outline, ::point))
        })
        if (wants("elementos")) out.put("elementos", array(document.elements().filter { it.levelId == level.id }) { element ->
            val item = JSONObject()
                .put("id", element.id.value)
                .put("nombre", element.name)
                .put("punto", point(element.location))
            when (element) {
                is BimColumn -> item.put("clase", "pilar")
                    .put("circular", element.circular)
                    .put("anchoMm", mm(element.widthMm))
                    .put("fondoMm", mm(element.depthMm))
                    .put("alturaMm", mm(element.heightMm))
                    .put("giroGrados", element.rotationDeg)
                is BimBeam -> item.put("clase", "viga")
                    .put("fin", point(element.end))
                    .put("anchoMm", mm(element.widthMm))
                    .put("cantoMm", mm(element.depthMm))
                is BimRoof -> item.put("clase", "cubierta")
                    .put("forma", element.form.label)
                    .put("pendientePorCiento", element.slopePercent)
                    .put("espesorMm", mm(element.thicknessMm))
                    .put("petoMm", mm(element.parapetMm))
                    .put("albardilla", element.parapetFinish != null)
                is BimStair -> item.put("clase", "escalera")
                    .put("trazado", element.shape.label)
                    .put("anchoMm", mm(element.widthMm))
                    .put("alturaSalvadaMm", mm(element.riseMm))
                    .put("contrahuellas", element.riserCount)
                    .put("huellaMm", mm(element.treadMm))
                    .put("direccionGrados", element.directionDeg)
                is BimObject -> item.put("clase", "objeto")
                    .put("anchoMm", mm(element.widthMm))
                    .put("fondoMm", mm(element.depthMm))
                    .put("alturaMm", mm(element.heightMm))
                    .put("elevacionMm", mm(element.elevationMm))
                    .put("giroGrados", element.rotationDeg)
                is BimDrainage -> item.put("clase", element.part.label.lowercase())
                    .put("diametroMm", mm(element.diameterMm))
                    .put("anchoMm", mm(element.widthMm))
                    .put("profundidadMm", mm(element.depthMm))
                    .put("fin", point(element.end))
                    .put("longitudMm", mm(element.lengthMm))
                is BimRailing -> item.put("clase", if (element.stairId == null) "barandilla" else "pasamanos")
                    .put("fin", point(element.end))
                    .put("alturaMm", mm(element.heightMm))
                    .put("escalera", element.stairId?.value ?: JSONObject.NULL)
                is BimGate -> item.put("clase", "cancela")
                    .put("fin", point(element.end))
                    .put("alturaMm", mm(element.heightMm))
                    .put("hojas", element.leaves)
                is BimCeiling -> item.put("clase", "falso techo")
                    .put("alturaMm", element.heightMm?.let(::mm) ?: "inclinado")
                    .put("exterior", element.outline.isNotEmpty())
                is BimTiling -> item.put("clase", "alicatado").put("alturaMm", mm(element.heightMm))
                else -> item.put("clase", "otro")
            }
        })
        level.foundation?.takeIf { what == "todo" || what == "elementos" }?.let {
            out.put(
                "cimentacion",
                JSONObject().put("zapataLadoMm", mm(it.footingSideMm)).put("zapataCantoMm", mm(it.footingDepthMm))
                    .put("riostraAnchoMm", mm(it.beamWidthMm)).put("riostraAltoMm", mm(it.beamHeightMm))
                    .put("soleraMm", mm(it.slabMm)).put("encachadoMm", mm(it.gravelMm))
            )
        }
        return out
    }

    /** Los avisos de «Revisar obra» y los recintos que no están cerrados. */
    private fun review(document: BimDocument): JSONObject {
        fun name(id: BimLevelId) = document.level(id)?.name.orEmpty()
        val issues = JSONArray()
        BimSiteReview.issues(document).forEach {
            issues.put(
                JSONObject().put("nivel", name(it.levelId)).put("aviso", it.message)
                    .put("id", it.elementId?.value ?: it.openingId?.value ?: it.slabId?.value ?: JSONObject.NULL)
            )
        }
        document.levels().forEach { level ->
            val projected = projection(document, level) ?: run {
                issues.put(JSONObject().put("nivel", level.name).put("aviso", "La planta no se puede calcular."))
                return@forEach
            }
            val faces = BimRoomGeometry.faces(
                projected.wallRegions,
                document.draftingItems().filterIsInstance<BimRoomSeparator>().filter { it.levelId == level.id }
            )
            BimRoomReport.rows(document, level.id, faces).filter { it.areaMm2 == null }.forEach {
                issues.put(
                    JSONObject().put("nivel", level.name).put("id", it.room.id.value)
                        .put("aviso", "Recinto «" + it.room.name + "» sin cerrar.")
                )
            }
        }
        return JSONObject().put("revision", document.revision).put("avisos", issues).put(
            "comprueba",
            "Peto y barandilla, umbral de azotea, apoyo de pilares y vigas, capas, pendientes y recintos " +
                "abiertos. No sustituye al proyecto."
        )
    }

    private fun projection(document: BimDocument, level: BimLevel): BimPlanProjection? =
        (BimPlanProjector.project(document, level.id) as? BimProjectionOutcome.Success)?.projection

    /** Planta, plano, alzado, sección o 3D, según «vista». */
    private fun view(project: BimLinkProject, args: JSONObject): JSONObject {
        val document = project.document
        val wanted = args.optString("vista").ifEmpty { "planta" }
        val lowest = document.levels().minByOrNull { it.elevationMm }!!
        fun sheet(name: String, kind: BimViewKind, at: BimLevel, turn: Double = 0.0, line: BimSectionLine? = null) =
            sheetImage(
                project,
                BimDrawingView(
                    "claude", name, kind, at.id.value, rotationDegrees = turn,
                    hiddenCategories = setOf(BimPrintCategory.TEXTS), section = line
                )
            )
        return when (wanted) {
            "planta" -> image(project, level(document, args))
            "estructura" -> level(document, args).let { sheet("Estructura " + it.name, BimViewKind.STRUCTURE, it) }
            "cimentacion" -> sheet("Cimentación", BimViewKind.FOUNDATION, lowest)
            "cubiertas" -> sheet("Cubiertas", BimViewKind.ROOF, document.levels().maxByOrNull { it.elevationMm }!!)
            "alzado" -> {
                val side = args.optString("lado")
                val turn = requireNotNull(BimElevationBuilder.SIDES.firstOrNull { it.first == side }?.second) {
                    "«lado» debe ser frontal, derecho, posterior o izquierdo."
                }
                sheet("Alzado $side", BimViewKind.ELEVATION, lowest, turn)
            }
            "seccion" -> {
                val line = BimSectionLine(
                    pair(args, "desde"), pair(args, "hasta"),
                    args.optDouble("profundidadMm", 8000.0), args.optBoolean("voltear")
                )
                sheet("Sección", BimViewKind.SECTION, lowest, line = line)
            }
            "3d" -> image3d(document, args)
            else -> throw IllegalArgumentException(
                "«vista» debe ser planta, estructura, cimentacion, cubiertas, alzado, seccion o 3d."
            )
        }
    }

    /**
     * La lista [name]. Acepta también el texto «[...]»: un cliente con una descripción
     * antigua de la herramienta la envía así, y no debe perderse en silencio.
     */
    private fun list(args: JSONObject, name: String): JSONArray? {
        val value = args.opt(name) ?: return null
        if (value is JSONArray) return value
        return requireNotNull((value as? String)?.let { runCatching { JSONArray(it) }.getOrNull() }) {
            "«$name» debe ser una lista."
        }
    }

    private fun pair(args: JSONObject, name: String): BimPoint2 {
        val pair = list(args, name)
        require(pair != null && pair.length() == 2) { "«$name» debe ser [x, y] en mm." }
        return BimPoint2(pair.getDouble(0), pair.getDouble(1))
    }

    private fun sheetImage(project: BimLinkProject, view: BimDrawingView): JSONObject {
        val projected = if (view.kind == BimViewKind.ROOF || view.kind.isVertical) null
        else projection(project.document, project.document.level(BimLevelId(view.levelId))!!)
        val content = BimSheetComposer.content(project.document, view, projected, project.cutHeightMm)
        return drawing(content.items, view.name)
    }

    private fun image3d(document: BimDocument, args: JSONObject): JSONObject {
        val full = BimSceneBuilder.build(document)
        val unwanted = list(args, "ocultar")?.let { list -> (0 until list.length()).map { list.getString(it) } }
            .orEmpty()
        val known = listOf(
            "cubierta", "forjados", "muros", "pilares", "vigas", "puertas_ventanas", "cimentacion", "objetos",
            "escaleras"
        )
        require(known.containsAll(unwanted)) { "«ocultar» admite: " + known.joinToString() }
        fun category(mesh: BimMesh): String? = if (BimFoundationIds.parse(mesh.elementId) != null) "cimentacion"
        else when (mesh.kind) {
            BimMeshKind.ROOF -> "cubierta"
            BimMeshKind.SLAB -> "forjados"
            BimMeshKind.WALL -> "muros"
            BimMeshKind.COLUMN -> "pilares"
            BimMeshKind.BEAM -> "vigas"
            BimMeshKind.DOOR, BimMeshKind.WINDOW -> "puertas_ventanas"
            BimMeshKind.OBJECT -> "objetos"
            BimMeshKind.STAIR -> "escaleras"
            else -> null
        }
        val hidden = full.meshes.filter { category(it) in unwanted }.mapTo(HashSet()) { it.elementId }
        val scene = if (hidden.isEmpty()) full else BimSceneBuilder.build(document, hidden)
        val from = args.optString("desde3d").ifEmpty { "frente" }
        val azimuth = if (args.has("azimutGrados")) args.getDouble("azimutGrados") else when (from) {
            "frente" -> -90.0
            "derecha" -> 0.0
            "detras" -> 90.0
            "izquierda" -> 180.0
            else -> throw IllegalArgumentException("«desde3d» debe ser frente, derecha, detras o izquierda.")
        }
        val focus = list(args, "centro")?.let {
            require(it.length() == 3) { "«centro» debe ser [x, y, z] en mm." }
            BimPoint3(it.getDouble(0), it.getDouble(1), it.getDouble(2))
        }
        val picture = BimLinkImage3d.draw(
            scene, azimuth, args.optDouble("elevacionGrados", 30.0), focus, args.optDouble("radioMm", 800.0)
        )
        return png(Bitmap.createBitmap(picture.pixels, picture.width, picture.height, Bitmap.Config.ARGB_8888))
    }

    /** Planta dibujada como en las láminas, sin marco, rótulo ni textos libres del usuario. */
    private fun image(project: BimLinkProject, level: BimLevel): JSONObject {
        val projected = requireNotNull(projection(project.document, level)) { "La planta no se puede proyectar." }
        val settings = BimPlanSettings(scale = 100, hatched = true, tags = true)
        val items = BimPlanSheetBuilder.build(
            project.document, projected, settings, project.cutHeightMm, level.name,
            BimPrintView(level.name, settings, setOf(BimPrintCategory.TEXTS))
        ).items
        return drawing(items, level.name)
    }

    /** Pinta líneas de plano, en milímetros de papel, sobre fondo blanco. */
    private fun drawing(items: List<BimSheetItem>, what: String): JSONObject {
        val bounds = requireNotNull(bounds(items)) { "«$what» está vacío." }
        val (from, to) = bounds
        val margin = 5.0
        val width = to.xMm - from.xMm + 2 * margin
        val height = to.yMm - from.yMm + 2 * margin
        val unit = minOf(IMAGE_PX / maxOf(width, height), 16.0)
        val bitmap = Bitmap.createBitmap(
            maxOf(1, (width * unit).toInt()), maxOf(1, (height * unit).toInt()), Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.translate(((margin - from.xMm) * unit).toFloat(), ((margin - from.yMm) * unit).toFloat())
        BimSheetRenderer.drawItems(canvas, items, unit.toFloat(), 1f)
        return png(bitmap)
    }

    private fun png(bitmap: Bitmap): JSONObject {
        val png = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, png)
        bitmap.recycle()
        return content(
            JSONObject().put("type", "image").put("mimeType", "image/png")
                .put("data", Base64.encodeToString(png.toByteArray(), Base64.NO_WRAP))
        )
    }

    /** Rectángulo en mm de papel que ocupan los trazos. */
    private fun bounds(items: List<BimSheetItem>): Pair<BimPoint2, BimPoint2>? {
        val points = items.flatMap { item ->
            when (item) {
                is BimSheetPath -> item.rings.flatten()
                is BimSheetHatch -> item.rings.flatten()
                is BimSheetArc -> listOf(
                    BimPoint2(item.center.xMm - item.radiusMm, item.center.yMm - item.radiusMm),
                    BimPoint2(item.center.xMm + item.radiusMm, item.center.yMm + item.radiusMm)
                )
                is BimSheetText -> {
                    // El texto también ocupa sitio: sin contarlo, los rótulos salen cortados.
                    val paint = Paint().apply { textSize = TEXT_PROBE }
                    val width = paint.measureText(item.text) / TEXT_PROBE * item.sizeMm
                    val left = item.anchor.xMm - if (item.centered) width / 2.0 else 0.0
                    listOf(
                        BimPoint2(left, item.anchor.yMm - item.sizeMm),
                        BimPoint2(left + width, item.anchor.yMm + 0.3 * item.sizeMm)
                    )
                }
            }
        }
        if (points.isEmpty()) return null
        return BimPoint2(points.minOf { it.xMm }, points.minOf { it.yMm }) to
            BimPoint2(points.maxOf { it.xMm }, points.maxOf { it.yMm })
    }
}
