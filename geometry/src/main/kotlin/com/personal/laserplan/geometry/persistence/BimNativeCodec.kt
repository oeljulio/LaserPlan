package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.bim.BimProfilePoint
import com.personal.laserplan.geometry.bim.BimParameter
import com.personal.laserplan.geometry.bim.BimSpan
import com.personal.laserplan.geometry.bim.BimObjectType
import com.personal.laserplan.geometry.bim.BimObjectPart
import com.personal.laserplan.geometry.bim.BimObjectDefinition
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimRoofDetails
import com.personal.laserplan.geometry.bim.BimStructureData
import com.personal.laserplan.geometry.bim.BimFootingType
import com.personal.laserplan.geometry.bim.BimRoomSeparator
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimGeoReference
import com.personal.laserplan.geometry.bim.BimSite
import com.personal.laserplan.geometry.bim.BimTerrainPoint
import com.personal.laserplan.geometry.bim.BimDocumentId
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimWallType
import com.personal.laserplan.geometry.bim.BimWallTypeId
import com.personal.laserplan.geometry.bim.BimWallFunction
import com.personal.laserplan.geometry.bim.BimWallLayer
import com.personal.laserplan.geometry.bim.BimLayerFunction
import com.personal.laserplan.geometry.bim.BimMaterial
import com.personal.laserplan.geometry.bim.BimMaterialProperty
import com.personal.laserplan.geometry.bim.BimPropertyValue
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimOpeningOperation
import com.personal.laserplan.geometry.bim.BimOpeningStyle
import com.personal.laserplan.geometry.bim.BimParapetFinish
import com.personal.laserplan.geometry.bim.BimShutter
import com.personal.laserplan.geometry.bim.BimFrameMaterial
import com.personal.laserplan.geometry.bim.BimGlazing
import com.personal.laserplan.geometry.bim.BimOpeningStyleId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimSlab
import com.personal.laserplan.geometry.bim.BimSlabId
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimStairShape
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimTopLink
import com.personal.laserplan.geometry.bim.BimRingBeam
import com.personal.laserplan.geometry.bim.BimRoofForm
import com.personal.laserplan.geometry.bim.BimRoofHole
import com.personal.laserplan.geometry.bim.BimFoundation
import com.personal.laserplan.geometry.bim.BimSanitaryFloor
import com.personal.laserplan.geometry.bim.BimVent
import com.personal.laserplan.geometry.bim.BimPad
import com.personal.laserplan.geometry.bim.BimTieBeam
import com.personal.laserplan.geometry.bim.BimStripFooting
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimRoofFalls
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.bim.BimCeilingFinish
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimDrainPart
import com.personal.laserplan.geometry.bim.BimDrainage
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimGateInfill
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimRailingKind
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimSlabType
import com.personal.laserplan.geometry.bim.BimSectionKind
import com.personal.laserplan.geometry.bim.BimPartKind
import com.personal.laserplan.geometry.bim.BimPartType
import com.personal.laserplan.geometry.bim.BimPartTypeId
import com.personal.laserplan.geometry.bim.BimStairType
import com.personal.laserplan.geometry.bim.BimRailingType
import com.personal.laserplan.geometry.bim.BimGateType
import com.personal.laserplan.geometry.bim.BimCeilingType
import com.personal.laserplan.geometry.bim.BimTilingType
import com.personal.laserplan.geometry.bim.BimSectionType
import com.personal.laserplan.geometry.bim.BimSectionTypeId
import com.personal.laserplan.geometry.bim.BimSlabTypeId
import com.personal.laserplan.geometry.bim.BimSlabUse
import com.personal.laserplan.geometry.bim.BimSpace
import com.personal.laserplan.geometry.bim.BimSpaceId
import com.personal.laserplan.geometry.bim.BimSpaceVerticalExtent
import com.personal.laserplan.geometry.bim.BimDocumentationId
import com.personal.laserplan.geometry.bim.BimDocumentationItem
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimDraftingLine
import com.personal.laserplan.geometry.bim.BimGridLine
import com.personal.laserplan.geometry.bim.BimOutlines
import com.personal.laserplan.geometry.bim.BimDraftingPolyline
import com.personal.laserplan.geometry.bim.BimDraftingCircle
import com.personal.laserplan.geometry.bim.BimDraftingPoint
import com.personal.laserplan.geometry.bim.BimDraftingRectangle
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimAnchorKind
import com.personal.laserplan.geometry.bim.BimDimensionAnchor
import com.personal.laserplan.geometry.bim.BimTag
import com.personal.laserplan.geometry.bim.BimTagTarget
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDimensionOrientation
import com.personal.laserplan.geometry.bim.BimModelException
import com.personal.laserplan.geometry.bim.BimParameterProvenance
import com.personal.laserplan.geometry.bim.BimNumericOrigin
import com.personal.laserplan.geometry.bim.BimNumericParameterIds
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/** Error fail-closed del formato nativo BIM. */
class BimNativeFormatException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

/**
 * Codec determinista del formato nativo laserplan-bim, con lectura compatible v1.
 * Escribe v2; usa v3 si el documento necesita identidad de muro entero y v4 si
 * tiene tipos de muro; v5 si tiene materiales, capas o muros volteados; v6 con datos físicos; v7 con hojas volteadas; v8 con tipos de puerta o ventana.
 *
 * Persiste entidades, parámetros, relaciones e identidades. Nunca serializa
 * escenas, huellas, sólidos, mallas ni otras geometrías derivadas.
 * No acepta ni migra el formato legacy laserplan-plan.
 */
object BimNativeCodec {
    const val FORMAT_ID = "laserplan-bim"
    const val SCHEMA_VERSION = 2
    /** Versión necesaria solo cuando hay muros de varios tramos o encuentros elegidos. */
    const val RUNS_SCHEMA_VERSION = 3
    /** Versión necesaria solo cuando el documento tiene tipos de muro. */
    const val TYPES_SCHEMA_VERSION = 4
    /** Versión necesaria solo con materiales, capas o muros volteados. */
    const val LAYERS_SCHEMA_VERSION = 5
    /** Versión necesaria solo con propiedades físicas. */
    const val PHYSICS_SCHEMA_VERSION = 6
    /** Versión necesaria solo si algún hueco cambia la bisagra o el lado de apertura. */
    const val SWING_SCHEMA_VERSION = 7
    /** Versión necesaria solo con tipos de puerta o ventana. */
    const val STYLES_SCHEMA_VERSION = 8
    /** Prestaciones de carpinterías y marcas de accesibilidad y evacuación. */
    const val PERFORMANCE_SCHEMA_VERSION = 9
    /** Recintos definidos por un punto. */
    const val ROOMS_SCHEMA_VERSION = 10
    /** Líneas divisorias de recintos. */
    const val SEPARATORS_SCHEMA_VERSION = 11
    /** Cotas permanentes. */
    const val DIMENSIONS_SCHEMA_VERSION = 12

    /** Forjados. */
    const val SLABS_SCHEMA_VERSION = 13

    /** Tipos de forjado con capas. */
    const val SLAB_TYPES_SCHEMA_VERSION = 14

    /** Pilares, cubiertas, escaleras y huecos de forjado. */
    const val BUILDING_SCHEMA_VERSION = 15

    /** Muros y pilares de altura fija, que no siguen a la planta superior. */
    const val FIXED_HEIGHT_SCHEMA_VERSION = 16
    /** Altura libre o hueco a medida en escaleras. */
    const val STAIR_OPENING_SCHEMA_VERSION = 17
    /** Remates de muros y pilares unidos a un nivel. */
    const val TOP_LINKS_SCHEMA_VERSION = 18
    /** Escaleras unidas a un nivel o con peldaños según norma. */
    const val STAIR_RULES_SCHEMA_VERSION = 19
    /** Ejes de replanteo. */
    const val GRID_SCHEMA_VERSION = 20
    /** Contorno propio de forjados y cubiertas. */
    const val OUTLINE_SCHEMA_VERSION = 21
    /** Cerramientos de muro. */
    const val RING_BEAM_SCHEMA_VERSION = 22
    /** Cimentación de planta y petos de cubierta. */
    const val FOUNDATION_SCHEMA_VERSION = 23
    /** Tipos de zapata, datos estructurales, remates de azotea y umbrales. */
    const val SITE_SCHEMA_VERSION = 24
    /** Cotas sujetas a pilares, escaleras, huecos, contornos y ejes. */
    const val OBJECT_DIMENSIONS_SCHEMA_VERSION = 25
    /** Muros que arrancan de la estructura del forjado. */
    const val WALL_BASE_SCHEMA_VERSION = 26
    /** Emplazamiento: ubicación, norte, parcela y terreno. */
    const val LOCATION_SCHEMA_VERSION = 27

    /** Zapatas y riostras colocadas a mano, cota de cimentación y vigas inclinadas. */
    const val FOUNDATION_DETAIL_SCHEMA_VERSION = 28

    /** Meseta de arranque de las escaleras. */
    const val STAIR_LANDING_SCHEMA_VERSION = 29

    /** Desvío lateral de las vigas. */
    const val BEAM_OFFSET_SCHEMA_VERSION = 30

    /** Sumideros, canalones y bajantes. */
    const val DRAINAGE_SCHEMA_VERSION = 31

    /** Hormigón de limpieza y zapatas corridas. */
    const val STRIP_FOOTING_SCHEMA_VERSION = 32

    /** Barandillas, pasamanos y puertas de cerrajería. */
    const val METALWORK_SCHEMA_VERSION = 33

    /** Forjado sanitario de la cimentación. */
    const val SANITARY_SCHEMA_VERSION = 34

    /** Contraventanas, hojas de lamas y remates y rebosaderos de peto. */
    const val LOUVRE_SCHEMA_VERSION = 35
    /** Falsos techos, alicatados y canaletas. */
    const val FINISHES_SCHEMA_VERSION = 36
    /** Tipos de pilar y viga. */
    const val SECTION_TYPES_SCHEMA_VERSION = 37
    /** Tipos de escalera, barandilla y puerta de cerrajería. */
    const val PART_TYPES_SCHEMA_VERSION = 38
    /** Tipos de falso techo y alicatado. */
    const val FINISH_TYPES_SCHEMA_VERSION = 39
    /** Peto rematado con el propio enfoscado, sin albardilla. */
    const val PARAPET_TOP_SCHEMA_VERSION = 40
    /** Versión 41: pendientes automáticas de las cubiertas planas. */
    const val FALLS_SCHEMA_VERSION = 41
    /** Versión 42: etiquetas de puertas, ventanas, pilares y recintos. */
    const val TAGS_SCHEMA_VERSION = 42

    /** Versión 43: objetos paramétricos y sus definiciones. */
    const val OBJECTS_SCHEMA_VERSION = 43

    /** Serializa un snapshot completo en JSON canónico, ordenado y con digest SHA-256. */
    fun encode(document: BimDocument): String {
        val fixed = document.walls().filter { it.fixedHeight }.map { it.id.value } +
            document.elements().filter { it is BimColumn && it.fixedHeight }.map { it.id.value }
        val customStairs = document.elements().any { it is BimStair && customOpening(it) }
        val links = (document.walls().mapNotNull { wall -> wall.topLink?.let { wall.id.value to it } } +
            document.elements().filterIsInstance<BimColumn>().mapNotNull { c -> c.topLink?.let { c.id.value to it } })
            .plus(document.elements().filterIsInstance<BimStair>()
                .mapNotNull { s -> s.topLink?.let { s.id.value to it } })
            .sortedBy { it.first }
        val ruledStairs = document.elements().any { it is BimStair && ruled(it) }
        val anchored = document.draftingItems().any {
            it is BimDimensionLine && (it.from.kind.isObject || it.to.kind.isObject)
        }
        // El emplazamiento usa la versión más alta: se escriben todos los campos anteriores.
        // Como las anteriores, escribe todas las secciones de las versiones previas.
        val landed = document.elements().any { it is BimStair && it.startLandingMm > 0.0 }
        val shifted = document.elements().any { it is BimBeam && it.offsetMm != 0.0 }
        val drained = document.elements().any { it is BimDrainage }
        val stripped = document.levels().any { level ->
            level.foundation?.let { it.blindingMm > 0.0 || it.strips.isNotEmpty() } == true
        }
        val metal = document.elements().any { it is BimRailing || it is BimGate }
        val suspended = document.levels().any { it.foundation?.sanitary != null }
        // Los formatos más altos escriben también todo lo anterior.
        val finishTyped = document.partTypes().any { it is BimCeilingType || it is BimTilingType }
        val furnished = document.objectDefinitions().isNotEmpty()
        val tagged = furnished || document.draftingItems().any { it is BimTag } ||
            document.spaces().any { it.number.isNotEmpty() }
        val sloped = tagged || document.elements().any { it is BimRoof && it.falls != null }
        val renderedTop = sloped || document.elements().any { it is BimRoof && it.parapetFinish?.rendered == true }
        // La versión 40 escribe también las listas de tipos, aunque estén vacías.
        val parted = renderedTop || document.partTypes().isNotEmpty()
        val sectioned = parted || document.sectionTypes().isNotEmpty()
        val louvred = sectioned || document.openingStyles().any { it.louvred || it.shutter != null } ||
            document.elements().any {
                it is BimRoof && it.parapetFinish != null || it is BimDrainage && it.part == BimDrainPart.OVERFLOW
            }
        val finished = document.elements().any {
            it is BimCeiling || it is BimTiling || it is BimDrainage && it.part == BimDrainPart.CHANNEL
        }
        val detailed = finished || louvred || suspended || metal || stripped || drained || shifted || landed || document.levels().any { level ->
            level.foundation?.let {
                it.footingTopMm != null || !it.automaticBeams || it.pads.isNotEmpty() || it.ties.isNotEmpty()
            } == true
        } || document.elements().any { it is BimBeam && it.inclined }
        // La versión más alta escribe también el emplazamiento, aunque sea el de partida.
        val located = detailed || !document.site.isDefault
        val based = located || document.walls().any { it.onStructure }
        val site = based || anchored || document.levels().any { it.structure != null || it.foundation?.types?.isNotEmpty() == true } ||
            document.elements().any {
                it is BimBeam || (it is BimColumn && it.footing != null) ||
                    (it is BimRoof && (it.maintenanceOnly || it.railingMm > 0.0 || it.upstandMm != BimRoof.DEFAULT_UPSTAND_MM))
            } ||
            document.openings().any {
                it.type == BimOpeningType.DOOR && BimRoofDetails.sill(it) > 0.0
            }
        val founded = site || document.levels().any { it.foundation != null } ||
            document.elements().any { it is BimRoof && it.parapetMm > 0.0 }
        val ringed = founded || document.walls().any { it.ringBeam != null }
        // Los cerramientos exigen las mismas secciones que los contornos propios.
        val outlined = ringed || document.slabs().any { it.outline.isNotEmpty() } ||
            document.elements().any {
                (it is BimRoof && (it.outline.isNotEmpty() || it.holes.isNotEmpty())) ||
                    (it is BimStair && (it.holeOutline.isNotEmpty() || it.waistMm != BimStair.DEFAULT_WAIST_MM)) ||
                    (it is BimSlabHole && it.outline.isNotEmpty())
            }
        // Un contorno propio exige las mismas secciones que los ejes.
        val grids = outlined || document.draftingItems().any { it is BimGridLine }
        val building = grids || links.isNotEmpty() || fixed.isNotEmpty() || document.elements().isNotEmpty() ||
            document.slabTypes().any { it.use == BimSlabUse.ROOF }
        val slabTyped = building || document.slabTypes().isNotEmpty()
        val slabbed = slabTyped || document.slabs().isNotEmpty()
        val dimensioned = slabbed || document.draftingItems().any { it is BimDimensionLine }
        val separators = dimensioned || document.draftingItems().any { it is BimRoomSeparator }
        val rooms = separators || document.spaces().any { it.location != null }
        val performance = rooms || document.openings().any { it.accessible || it.evacuation } ||
            document.openingStyles().any {
                it.frameMaterial != null || it.glazing != null || it.declaredUValue != null ||
                    it.acousticRaDba != null || it.fireResistance != null
            }
        val styled = performance || document.openingStyles().isNotEmpty()
        val swing = styled || document.openings().any { it.hingeAtEnd || it.opensRight }
        val physics = swing || document.materials().any { it.properties.isNotEmpty() || it.fireClass != null } ||
            document.wallTypes().any { it.acousticRaDba != null || it.fireResistance != null }
        val layered = physics || document.materials().isNotEmpty() || document.walls().any { it.flipped }
        val typed = layered || document.wallTypes().isNotEmpty()
        val runs = typed || document.walls().any { it.runId != it.id.value } ||
            document.nodes().any { it.throughRunId != null }
        val payload = linkedMapOf<String, Any?>(
            "documentId" to document.id.value,
            "name" to document.name,
            "revision" to document.revision,
            "levels" to document.levels().sortedBy { it.id.value }.map {
                linkedMapOf<String, Any?>(
                    "id" to it.id.value,
                    "name" to it.name,
                    "elevationMm" to it.elevationMm,
                    "heightMm" to it.heightMm
                ).apply {
                    it.foundation?.let { f ->
                        put("foundation", linkedMapOf<String, Any?>(
                            "footingSideMm" to f.footingSideMm, "footingDepthMm" to f.footingDepthMm,
                            "beamWidthMm" to f.beamWidthMm, "beamHeightMm" to f.beamHeightMm,
                            "slabMm" to f.slabMm, "gravelMm" to f.gravelMm
                        ).apply {
                            if (f.types.isNotEmpty()) put("types", f.types.map { t ->
                                linkedMapOf<String, Any?>("name" to t.name, "sideMm" to t.sideMm, "depthMm" to t.depthMm)
                            })
                            f.footingTopMm?.let { top -> put("footingTopMm", top) }
                            if (!f.automaticBeams) put("automaticBeams", false)
                            if (f.pads.isNotEmpty()) put("pads", f.pads.map { p ->
                                linkedMapOf<String, Any?>(
                                    "name" to p.name, "columns" to p.columns.map { id -> id.value },
                                    "widthMm" to p.widthMm, "lengthMm" to p.lengthMm, "depthMm" to p.depthMm,
                                    "offsetXMm" to p.offsetXMm, "offsetYMm" to p.offsetYMm,
                                    "rotationDeg" to p.rotationDeg
                                )
                            })
                            if (f.blindingMm > 0.0) put("blindingMm", f.blindingMm)
                            if (f.strips.isNotEmpty()) put("strips", f.strips.map { s ->
                                linkedMapOf<String, Any?>(
                                    "name" to s.name, "wallId" to s.wallId.value, "widthMm" to s.widthMm,
                                    "depthMm" to s.depthMm, "topMm" to s.topMm, "offsetMm" to s.offsetMm
                                )
                            })
                            f.sanitary?.let { s -> put("sanitary", encodeSanitary(s)) }
                            if (f.ties.isNotEmpty()) put("ties", f.ties.map { t ->
                                linkedMapOf<String, Any?>(
                                    "name" to t.name, "from" to t.from.value, "to" to t.to.value,
                                    "widthMm" to t.widthMm, "depthMm" to t.depthMm
                                ).apply {
                                    t.topMm?.let { top -> put("topMm", top) }
                                    if (t.offsetMm != 0.0) put("offsetMm", t.offsetMm)
                                }
                            })
                        })
                    }
                    it.structure?.let { d ->
                        put("structure", linkedMapOf<String, Any?>().apply {
                            d.concreteFck?.let { v -> put("concreteFck", v.toDouble()) }
                            d.steelFyk?.let { v -> put("steelFyk", v.toDouble()) }
                            d.coverMm?.let { v -> put("coverMm", v) }
                            d.exposure?.let { v -> put("exposure", v) }
                            d.liveLoadKnM2?.let { v -> put("liveLoadKnM2", v) }
                            d.soilPressureKpa?.let { v -> put("soilPressureKpa", v) }
                        })
                    }
                }
            },
            "nodes" to document.nodes().sortedBy { it.id.value }.map {
                linkedMapOf<String, Any?>(
                    "id" to it.id.value,
                    "levelId" to it.levelId.value,
                    "xMm" to it.position.xMm,
                    "yMm" to it.position.yMm
                ).apply { if (runs) put("throughRunId", it.throughRunId) }
            },
            "walls" to document.walls().sortedBy { it.id.value }.map {
                linkedMapOf<String, Any?>(
                    "id" to it.id.value,
                    "startNodeId" to it.startNodeId.value,
                    "endNodeId" to it.endNodeId.value,
                    "levelId" to it.levelId.value,
                    "baseOffsetMm" to it.baseOffsetMm,
                    "thicknessMm" to it.thicknessMm,
                    "heightMm" to it.heightMm
                ).apply {
                    if (runs) put("runId", it.runId)
                    if (typed) put("typeId", it.typeId?.value)
                    if (layered) put("flipped", it.flipped)
                    if (it.onStructure) put("onStructure", true)
                    it.ringBeam?.let { beam ->
                        put("ringBeam", linkedMapOf<String, Any?>(
                            "heightMm" to beam.heightMm, "barCount" to beam.barCount.toDouble(),
                            "barMm" to beam.barMm, "stirrupMm" to beam.stirrupMm,
                            "stirrupSpacingMm" to beam.stirrupSpacingMm
                        ))
                    }
                }
            },
            "openings" to document.openings().sortedBy { it.id.value }.map {
                val sill = when (val value = it.sillHeightMm) {
                    BimSillHeight.Unset -> mapOf("kind" to "unset")
                    is BimSillHeight.Defined -> mapOf("kind" to "defined", "valueMm" to value.valueMm)
                }
                linkedMapOf<String, Any?>(
                    "id" to it.id.value,
                    "hostWallId" to it.hostWallId.value,
                    "type" to it.type.name,
                    "offsetFromStartMm" to it.offsetFromStartMm,
                    "widthMm" to it.widthMm,
                    "sillHeight" to sill,
                    "heightMm" to it.heightMm
                ).apply {
                    if (swing) {
                        put("hingeAtEnd", it.hingeAtEnd)
                        put("opensRight", it.opensRight)
                    }
                    if (styled) put("styleId", it.styleId?.value)
                    if (performance) {
                        put("accessible", it.accessible)
                        put("evacuation", it.evacuation)
                    }
                }
            },
            "spaces" to document.spaces().sortedBy { it.id.value }.map {
                val extent = when (val value = it.verticalExtent) {
                    BimSpaceVerticalExtent.LevelHeight -> mapOf("kind" to "level-height")
                    is BimSpaceVerticalExtent.Unconnected -> mapOf("kind" to "unconnected", "heightMm" to value.heightMm)
                }
                linkedMapOf<String, Any?>(
                    "id" to it.id.value,
                    "name" to it.name,
                    "levelId" to it.levelId.value,
                    "boundaryNodeIds" to it.boundaryNodeIds.map { id -> id.value },
                    "boundaryWallIds" to it.boundaryWallIds.map { id -> id.value },
                    "verticalExtent" to extent
                ).apply {
                    if (rooms) put("location", it.location?.let { p -> linkedMapOf("xMm" to p.xMm, "yMm" to p.yMm) })
                    if (it.number.isNotEmpty()) put("number", it.number)
                }
            },
            "documentation" to document.documentation().sortedBy { it.id.value }.map {
                linkedMapOf<String, Any?>(
                    "id" to it.id.value,
                    "levelId" to it.levelId.value,
                    "xMm" to it.anchor.xMm,
                    "yMm" to it.anchor.yMm,
                    "text" to it.text,
                    "textHeightMm" to it.textHeightMm
                )
            },
            "drafting" to document.draftingItems().sortedBy { it.id.value }.map { item ->
                when (item) {
                    is BimRoomSeparator -> linkedMapOf<String, Any?>(
                        "kind" to "separator", "id" to item.id.value, "levelId" to item.levelId.value,
                        "startXmm" to item.start.xMm, "startYmm" to item.start.yMm,
                        "endXmm" to item.end.xMm, "endYmm" to item.end.yMm
                    )
                    is BimGridLine -> linkedMapOf<String, Any?>(
                        "kind" to "grid", "id" to item.id.value, "levelId" to item.levelId.value,
                        "startXmm" to item.start.xMm, "startYmm" to item.start.yMm,
                        "endXmm" to item.end.xMm, "endYmm" to item.end.yMm, "label" to item.label
                    )
                    is BimDraftingLine -> linkedMapOf<String, Any?>(
                        "kind" to "line", "id" to item.id.value, "levelId" to item.levelId.value,
                        "startXmm" to item.start.xMm, "startYmm" to item.start.yMm,
                        "endXmm" to item.end.xMm, "endYmm" to item.end.yMm
                    )
                    is BimDraftingPolyline -> linkedMapOf<String, Any?>(
                        "kind" to "polyline", "id" to item.id.value, "levelId" to item.levelId.value,
                        "points" to item.points.map { point -> listOf(point.xMm, point.yMm) }
                    )
                    is BimDraftingCircle -> linkedMapOf<String, Any?>(
                        "kind" to "circle", "id" to item.id.value, "levelId" to item.levelId.value,
                        "centerXmm" to item.center.xMm, "centerYmm" to item.center.yMm,
                        "radiusMm" to item.radiusMm
                    )
                    is BimDraftingPoint -> linkedMapOf<String, Any?>(
                        "kind" to "point", "id" to item.id.value, "levelId" to item.levelId.value,
                        "xMm" to item.position.xMm, "yMm" to item.position.yMm
                    )
                    is BimDraftingRectangle -> linkedMapOf<String, Any?>(
                        "kind" to "rectangle", "id" to item.id.value, "levelId" to item.levelId.value,
                        "xMm" to item.origin.xMm, "yMm" to item.origin.yMm,
                        "widthMm" to item.widthMm, "heightMm" to item.heightMm
                    )
                    is BimDimensionLine -> linkedMapOf<String, Any?>(
                        "kind" to "dimension", "id" to item.id.value, "levelId" to item.levelId.value,
                        "from" to anchorMap(item.from), "to" to anchorMap(item.to),
                        "offsetMm" to item.offsetMm, "orientation" to item.orientation.name,
                        "locked" to item.locked
                    )
                    is BimTag -> linkedMapOf<String, Any?>(
                        "kind" to "tag", "id" to item.id.value, "levelId" to item.levelId.value,
                        "target" to item.target.name, "targetId" to item.targetId,
                        "dxMm" to item.dxMm, "dyMm" to item.dyMm,
                        "code" to item.code, "leader" to item.leader
                    )
                    is BimDraftingText -> linkedMapOf<String, Any?>(
                        "kind" to "text", "id" to item.id.value, "levelId" to item.levelId.value,
                        "xMm" to item.anchor.xMm, "yMm" to item.anchor.yMm,
                        "text" to item.text, "heightMm" to item.heightMm
                    )
                }
            },
            "parameterProvenance" to document.parameterProvenance().map {
                linkedMapOf<String, Any?>(
                    "elementId" to it.elementId,
                    "parameterId" to it.parameterId,
                    "origin" to it.origin.name,
                    "sourceDecimal" to it.sourceDecimal,
                    "resolutionMm" to it.resolutionMm,
                    "accuracyMm" to it.accuracyMm
                )
            }
        )
        if (slabbed) payload["slabs"] = document.slabs().map {
            linkedMapOf<String, Any?>(
                "id" to it.id.value, "name" to it.name, "levelId" to it.levelId.value,
                "xMm" to it.location.xMm, "yMm" to it.location.yMm,
                "thicknessMm" to it.thicknessMm, "topOffsetMm" to it.topOffsetMm
            ).apply {
                if (slabTyped) put("typeId", it.typeId?.value)
                if (it.outline.isNotEmpty()) put("outline", encodeRing(it.outline))
            }
        }
        if (building) payload["elements"] = document.elements().map(::encodeElement)
        // Desde la versión 16 la lista es obligatoria, aunque esté vacía.
        if (fixed.isNotEmpty() || customStairs || links.isNotEmpty() || ruledStairs || grids) {
            payload["fixedHeights"] = fixed.sorted()
        }
        if (links.isNotEmpty() || ruledStairs || grids) {
            payload["topLinks"] = links.map { (id, link) ->
                linkedMapOf<String, Any?>("id" to id, "levelId" to link.levelId.value, "offsetMm" to link.offsetMm)
            }
        }
        if (slabTyped) payload["slabTypes"] = document.slabTypes().map {
            linkedMapOf<String, Any?>(
                "id" to it.id.value, "name" to it.name, "use" to it.use.name,
                "layers" to it.layers.map { layer ->
                    linkedMapOf<String, Any?>(
                        "materialId" to layer.materialId.value, "thicknessMm" to layer.thicknessMm,
                        "function" to layer.function.name
                    )
                }
            )
        }
        if (styled) payload["openingStyles"] = document.openingStyles().map {
            linkedMapOf<String, Any?>(
                "id" to it.id.value, "name" to it.name, "category" to it.category.name,
                "operation" to it.operation.name, "leaves" to it.leaves,
                "widthMm" to it.widthMm, "heightMm" to it.heightMm, "sillMm" to it.sillMm,
                "frameWidthMm" to it.frameWidthMm, "frameDepthMm" to it.frameDepthMm,
                "setbackMm" to it.setbackMm, "leafThicknessMm" to it.leafThicknessMm,
                "sashWidthMm" to it.sashWidthMm, "glassThicknessMm" to it.glassThicknessMm
            ).apply {
                if (performance) {
                    put("frameMaterial", it.frameMaterial?.name)
                    put("glazing", it.glazing?.name)
                    put("declaredUValue", it.declaredUValue)
                    put("acousticRaDba", it.acousticRaDba)
                    put("fireResistance", it.fireResistance)
                }
                if (louvred) {
                    put("louvred", it.louvred)
                    put("shutterLeaves", it.shutter?.leaves)
                    put("shutterOpen", it.shutter?.open)
                    put("shutterLeafWidthMm", it.shutter?.leafWidthMm)
                }
            }
        }
        if (typed) payload["wallTypes"] = document.wallTypes().map {
            linkedMapOf<String, Any?>(
                "id" to it.id.value, "name" to it.name,
                "function" to it.function.name, "thicknessMm" to it.thicknessMm
            ).apply {
                if (layered) put("layers", it.layers.map { layer ->
                    linkedMapOf<String, Any?>(
                        "materialId" to layer.materialId.value, "thicknessMm" to layer.thicknessMm,
                        "function" to layer.function.name
                    )
                })
                if (physics) {
                    put("acousticRaDba", it.acousticRaDba)
                    put("fireResistance", it.fireResistance)
                }
            }
        }
        if (layered) payload["materials"] = document.materials().map {
            linkedMapOf<String, Any?>("id" to it.id.value, "name" to it.name, "color" to it.color).apply {
                if (physics) {
                    put("fireClass", it.fireClass)
                    put("properties", it.properties.entries.sortedBy { entry -> entry.key.ordinal }.map { entry ->
                        linkedMapOf<String, Any?>(
                            "key" to entry.key.name, "value" to entry.value.value, "source" to entry.value.source
                        )
                    })
                }
            }
        }
        if (located) payload["site"] = encodeSite(document.site)
        if (sectioned) payload["sectionTypes"] = document.sectionTypes().map {
            linkedMapOf<String, Any?>(
                "id" to it.id.value, "name" to it.name, "kind" to it.kind.name, "widthMm" to it.widthMm,
                "depthMm" to it.depthMm, "materialId" to it.materialId.value, "circular" to it.circular
            )
        }
        if (parted) payload["partTypes"] = document.partTypes().map(::encodePartType)
        if (furnished) payload["objectDefinitions"] = document.objectDefinitions().map(::encodeDefinition)
        val canonicalPayload = JsonWriter().write(payload)
        val root = linkedMapOf<String, Any?>(
            "format" to FORMAT_ID,
            "schemaVersion" to if (furnished) OBJECTS_SCHEMA_VERSION else if (tagged) TAGS_SCHEMA_VERSION else if (sloped) FALLS_SCHEMA_VERSION else if (renderedTop) PARAPET_TOP_SCHEMA_VERSION else if (finishTyped) FINISH_TYPES_SCHEMA_VERSION else if (parted) PART_TYPES_SCHEMA_VERSION else if (sectioned) SECTION_TYPES_SCHEMA_VERSION else if (finished) FINISHES_SCHEMA_VERSION else if (louvred) LOUVRE_SCHEMA_VERSION else if (suspended) SANITARY_SCHEMA_VERSION else if (metal) METALWORK_SCHEMA_VERSION else if (stripped) STRIP_FOOTING_SCHEMA_VERSION else if (drained) DRAINAGE_SCHEMA_VERSION else if (shifted) BEAM_OFFSET_SCHEMA_VERSION else if (landed) STAIR_LANDING_SCHEMA_VERSION else if (detailed) FOUNDATION_DETAIL_SCHEMA_VERSION else if (located) LOCATION_SCHEMA_VERSION else if (based) WALL_BASE_SCHEMA_VERSION else if (anchored) OBJECT_DIMENSIONS_SCHEMA_VERSION else if (site) SITE_SCHEMA_VERSION else if (founded) FOUNDATION_SCHEMA_VERSION else if (ringed) RING_BEAM_SCHEMA_VERSION else if (outlined) OUTLINE_SCHEMA_VERSION else if (grids) GRID_SCHEMA_VERSION else if (ruledStairs) STAIR_RULES_SCHEMA_VERSION else if (links.isNotEmpty()) TOP_LINKS_SCHEMA_VERSION else if (customStairs) STAIR_OPENING_SCHEMA_VERSION else if (fixed.isNotEmpty()) FIXED_HEIGHT_SCHEMA_VERSION else if (building) BUILDING_SCHEMA_VERSION else if (slabTyped) SLAB_TYPES_SCHEMA_VERSION else if (slabbed) SLABS_SCHEMA_VERSION else if (dimensioned) DIMENSIONS_SCHEMA_VERSION else if (separators) SEPARATORS_SCHEMA_VERSION else if (rooms) ROOMS_SCHEMA_VERSION else if (performance) PERFORMANCE_SCHEMA_VERSION else if (styled) STYLES_SCHEMA_VERSION else if (swing) SWING_SCHEMA_VERSION else if (physics) PHYSICS_SCHEMA_VERSION else if (layered) LAYERS_SCHEMA_VERSION else if (typed) TYPES_SCHEMA_VERSION else if (runs) RUNS_SCHEMA_VERSION else SCHEMA_VERSION,
            "payload" to payload,
            "integrity" to sha256(canonicalPayload)
        )
        return JsonWriter().write(root)
    }

    /** Devuelve la versión declarada del envelope tras validar su estructura básica. */
    fun schemaVersionOf(text: String): Int {
        val root = objectValue(JsonParser(JsonLexer(text).tokenize()).parse(), "raíz")
        exactKeys(root, setOf("format", "schemaVersion", "payload", "integrity"), "raíz")
        if (string(root, "format", "raíz") != FORMAT_ID) {
            throw BimNativeFormatException("El identificador no corresponde al formato nativo BIM.")
        }
        return integer(root, "schemaVersion", "raíz").toInt()
    }

    /**
     * Convierte explícitamente un documento v1 a v2. Los parámetros históricos
     * reciben origen MIGRATED_UNKNOWN; nunca se reconstruye el decimal desde Double.
     */
    fun migrateV1ToV2(text: String): String {
        val root = objectValue(JsonParser(JsonLexer(text).tokenize()).parse(), "raíz")
        exactKeys(root, setOf("format", "schemaVersion", "payload", "integrity"), "raíz")
        if (string(root, "format", "raíz") != FORMAT_ID ||
            integer(root, "schemaVersion", "raíz") != 1L
        ) throw BimNativeFormatException("La migración explícita requiere un documento laserplan-bim v1.")
        val document = decode(text)
        val migrated = document.evolve(
            revision = document.revision,
            parameterProvenance = BimNumericParameterIds.migratedUnknown(document)
                .associateBy { it.elementId to it.parameterId }
        )
        return encode(migrated)
    }

    /** Lee v1/v2 con validación estricta; la escritura nueva siempre produce v2. */
    fun decode(text: String): BimDocument {
        try {
            if (text.isBlank()) throw BimNativeFormatException("El documento nativo está vacío.")
            val root = objectValue(JsonParser(JsonLexer(text).tokenize()).parse(), "raíz")
            exactKeys(root, setOf("format", "schemaVersion", "payload", "integrity"), "raíz")
            if (string(root, "format", "raíz") != FORMAT_ID) {
                throw BimNativeFormatException("El identificador no corresponde al formato nativo BIM.")
            }
            val version = integer(root, "schemaVersion", "raíz")
            if (version !in 1L..OBJECTS_SCHEMA_VERSION.toLong()) {
                throw BimNativeFormatException("Versión nativa no soportada: " + version + ".")
            }
            val payload = objectValue(root["payload"], "payload")
            val integrity = string(root, "integrity", "raíz")
            if (!integrity.matches(Regex("[0-9a-f]{64}"))) {
                throw BimNativeFormatException("El campo de integridad no tiene formato SHA-256.")
            }
            val canonicalPayload = JsonWriter().write(payload)
            if (!MessageDigest.isEqual(
                    integrity.toByteArray(StandardCharsets.US_ASCII),
                    sha256(canonicalPayload).toByteArray(StandardCharsets.US_ASCII)
                )
            ) throw BimNativeFormatException("La integridad SHA-256 del payload no coincide.")

            val expectedPayloadKeys = setOf("documentId", "name", "revision", "levels", "nodes", "walls",
                "openings", "spaces", "documentation", "drafting") +
                (if (version >= 2L) setOf("parameterProvenance") else emptySet()) +
                (if (version >= LOCATION_SCHEMA_VERSION) setOf("site") else emptySet()) +
                (if (version >= SECTION_TYPES_SCHEMA_VERSION) setOf("sectionTypes") else emptySet()) +
                (if (version >= PART_TYPES_SCHEMA_VERSION) setOf("partTypes") else emptySet()) +
                (if (version >= OBJECTS_SCHEMA_VERSION) setOf("objectDefinitions") else emptySet()) +
                (if (version >= TYPES_SCHEMA_VERSION) setOf("wallTypes") else emptySet()) +
                (if (version >= STYLES_SCHEMA_VERSION) setOf("openingStyles") else emptySet()) +
                (if (version >= SLABS_SCHEMA_VERSION) setOf("slabs") else emptySet()) +
                (if (version >= SLAB_TYPES_SCHEMA_VERSION) setOf("slabTypes") else emptySet()) +
                (if (version >= BUILDING_SCHEMA_VERSION) setOf("elements") else emptySet()) +
                (if (version >= FIXED_HEIGHT_SCHEMA_VERSION) setOf("fixedHeights") else emptySet()) +
                (if (version >= TOP_LINKS_SCHEMA_VERSION) setOf("topLinks") else emptySet()) +
                if (version >= LAYERS_SCHEMA_VERSION) setOf("materials") else emptySet()
            exactKeys(payload, expectedPayloadKeys, "payload")
            val id = BimDocumentId(string(payload, "documentId", "payload"))
            val name = string(payload, "name", "payload")
            val revision = integer(payload, "revision", "payload")
            if (revision < 0L) throw BimNativeFormatException("La revisión no puede ser negativa.")

            val levels = array(payload, "levels", "payload").mapIndexed { index, raw ->
                val path = "payload.levels[" + index + "]"
                val item = objectValue(raw, path)
                val founding = if ("foundation" in item) setOf("foundation") else emptySet()
                val structural = if ("structure" in item) setOf("structure") else emptySet()
                exactKeys(item, setOf("id", "name", "elevationMm", "heightMm") + founding + structural, path)
                BimLevel(
                    BimLevelId(string(item, "id", path)),
                    string(item, "name", path),
                    number(item, "elevationMm", path),
                    nullableNumber(item["heightMm"], path + ".heightMm"),
                    item["foundation"]?.let { decodeFoundation(it, path + ".foundation") },
                    item["structure"]?.let { decodeStructure(it, path + ".structure") }
                )
            }
            val nodes = array(payload, "nodes", "payload").mapIndexed { index, raw ->
                val path = "payload.nodes[" + index + "]"
                val item = objectValue(raw, path)
                val runKeys = if (version >= RUNS_SCHEMA_VERSION) setOf("throughRunId") else emptySet()
                exactKeys(item, setOf("id", "levelId", "xMm", "yMm") + runKeys, path)
                BimNode(
                    BimNodeId(string(item, "id", path)),
                    BimLevelId(string(item, "levelId", path)),
                    BimPoint2(number(item, "xMm", path), number(item, "yMm", path)),
                    nullableString(item["throughRunId"], path + ".throughRunId")
                )
            }
            val walls = array(payload, "walls", "payload").mapIndexed { index, raw ->
                val path = "payload.walls[" + index + "]"
                val item = objectValue(raw, path)
                val runKeys = if (version >= RUNS_SCHEMA_VERSION) setOf("runId") else emptySet()
                val typeKeys = if (version >= TYPES_SCHEMA_VERSION) setOf("typeId") else emptySet()
                exactKeys(item, setOf("id", "startNodeId", "endNodeId", "levelId",
                    "baseOffsetMm", "thicknessMm", "heightMm") + runKeys + typeKeys +
                    (if (version >= LAYERS_SCHEMA_VERSION) setOf("flipped") else emptySet()) +
                    (if ("ringBeam" in item) setOf("ringBeam") else emptySet()) +
                    (if ("onStructure" in item) setOf("onStructure") else emptySet()), path)
                BimWall(
                    BimWallId(string(item, "id", path)),
                    BimNodeId(string(item, "startNodeId", path)),
                    BimNodeId(string(item, "endNodeId", path)),
                    BimLevelId(string(item, "levelId", path)),
                    number(item, "baseOffsetMm", path),
                    number(item, "thicknessMm", path),
                    number(item, "heightMm", path),
                    if (version >= RUNS_SCHEMA_VERSION) string(item, "runId", path) else string(item, "id", path),
                    nullableString(item["typeId"], path + ".typeId")?.let(::BimWallTypeId),
                    version >= LAYERS_SCHEMA_VERSION && (item["flipped"] as? Boolean
                        ?: throw BimNativeFormatException(path + ".flipped debe ser verdadero o falso.")),
                    ringBeam = if ("ringBeam" in item) decodeRingBeam(item["ringBeam"], path + ".ringBeam") else null,
                    onStructure = item["onStructure"] == true
                )
            }
            val openings = array(payload, "openings", "payload").mapIndexed { index, raw ->
                val path = "payload.openings[" + index + "]"
                val item = objectValue(raw, path)
                exactKeys(item, setOf("id", "hostWallId", "type", "offsetFromStartMm",
                    "widthMm", "sillHeight", "heightMm") +
                    (if (version >= SWING_SCHEMA_VERSION) setOf("hingeAtEnd", "opensRight") else emptySet()) +
                    (if (version >= STYLES_SCHEMA_VERSION) setOf("styleId") else emptySet()) +
                    if (version >= PERFORMANCE_SCHEMA_VERSION) setOf("accessible", "evacuation") else emptySet(), path)
                fun flag(key: String) = version >= SWING_SCHEMA_VERSION && (item[key] as? Boolean
                    ?: throw BimNativeFormatException(path + "." + key + " debe ser verdadero o falso."))
                fun mark(key: String) = version >= PERFORMANCE_SCHEMA_VERSION && (item[key] as? Boolean
                    ?: throw BimNativeFormatException(path + "." + key + " debe ser verdadero o falso."))
                val sillObject = objectValue(item["sillHeight"], path + ".sillHeight")
                val sillKind = string(sillObject, "kind", path + ".sillHeight")
                val sill = when (sillKind) {
                    "unset" -> {
                        exactKeys(sillObject, setOf("kind"), path + ".sillHeight")
                        BimSillHeight.Unset
                    }
                    "defined" -> {
                        exactKeys(sillObject, setOf("kind", "valueMm"), path + ".sillHeight")
                        BimSillHeight.Defined(number(sillObject, "valueMm", path + ".sillHeight"))
                    }
                    else -> throw BimNativeFormatException(path + ".sillHeight.kind no reconocido.")
                }
                BimOpening(
                    BimOpeningId(string(item, "id", path)),
                    BimWallId(string(item, "hostWallId", path)),
                    enumValue(string(item, "type", path), BimOpeningType.values(), path + ".type"),
                    number(item, "offsetFromStartMm", path),
                    number(item, "widthMm", path),
                    sill,
                    number(item, "heightMm", path),
                    flag("hingeAtEnd"),
                    flag("opensRight"),
                    nullableString(item["styleId"], path + ".styleId")?.let(::BimOpeningStyleId),
                    mark("accessible"),
                    mark("evacuation")
                )
            }
            val spaces = array(payload, "spaces", "payload").mapIndexed { index, raw ->
                val path = "payload.spaces[" + index + "]"
                val item = objectValue(raw, path)
                exactKeys(item, setOf("id", "name", "levelId", "boundaryNodeIds",
                    "boundaryWallIds", "verticalExtent") +
                    (if (version >= ROOMS_SCHEMA_VERSION) setOf("location") else emptySet()) +
                    (if (version >= TAGS_SCHEMA_VERSION && "number" in item) setOf("number") else emptySet()), path)
                val location = if (version >= ROOMS_SCHEMA_VERSION) item["location"]?.let { raw ->
                    val point = objectValue(raw, path + ".location")
                    exactKeys(point, setOf("xMm", "yMm"), path + ".location")
                    BimPoint2(number(point, "xMm", path + ".location"), number(point, "yMm", path + ".location"))
                } else null
                val extentObject = objectValue(item["verticalExtent"], path + ".verticalExtent")
                val extentKind = string(extentObject, "kind", path + ".verticalExtent")
                val extent = when (extentKind) {
                    "level-height" -> {
                        exactKeys(extentObject, setOf("kind"), path + ".verticalExtent")
                        BimSpaceVerticalExtent.LevelHeight
                    }
                    "unconnected" -> {
                        exactKeys(extentObject, setOf("kind", "heightMm"), path + ".verticalExtent")
                        BimSpaceVerticalExtent.Unconnected(number(extentObject, "heightMm", path + ".verticalExtent"))
                    }
                    else -> throw BimNativeFormatException(path + ".verticalExtent.kind no reconocido.")
                }
                BimSpace(
                    BimSpaceId(string(item, "id", path)),
                    string(item, "name", path),
                    BimLevelId(string(item, "levelId", path)),
                    stringArray(item["boundaryNodeIds"], path + ".boundaryNodeIds").map(::BimNodeId),
                    stringArray(item["boundaryWallIds"], path + ".boundaryWallIds").map(::BimWallId),
                    extent,
                    location,
                    if ("number" in item) string(item, "number", path) else ""
                )
            }
            val documentation = array(payload, "documentation", "payload").mapIndexed { index, raw ->
                val path = "payload.documentation[" + index + "]"
                val item = objectValue(raw, path)
                exactKeys(item, setOf("id", "levelId", "xMm", "yMm", "text", "textHeightMm"), path)
                BimDocumentationItem(
                    BimDocumentationId(string(item, "id", path)),
                    BimLevelId(string(item, "levelId", path)),
                    BimPoint2(number(item, "xMm", path), number(item, "yMm", path)),
                    string(item, "text", path),
                    number(item, "textHeightMm", path)
                )
            }
            val drafting = array(payload, "drafting", "payload").mapIndexed { index, raw ->
                val path = "payload.drafting[" + index + "]"
                val item = objectValue(raw, path)
                val kind = string(item, "kind", path)
                val draftId = BimDraftingId(string(item, "id", path))
                val levelId = BimLevelId(string(item, "levelId", path))
                when (kind) {
                    "line" -> {
                        exactKeys(item, setOf("kind", "id", "levelId", "startXmm", "startYmm", "endXmm", "endYmm"), path)
                        BimDraftingLine(draftId, levelId,
                            BimPoint2(number(item, "startXmm", path), number(item, "startYmm", path)),
                            BimPoint2(number(item, "endXmm", path), number(item, "endYmm", path)))
                    }
                    "dimension" -> {
                        if (version < DIMENSIONS_SCHEMA_VERSION) {
                            throw BimNativeFormatException(path + ".kind no reconocido.")
                        }
                        exactKeys(item, setOf("kind", "id", "levelId", "from", "to", "offsetMm", "orientation", "locked"), path)
                        BimDimensionLine(
                            draftId, levelId,
                            anchor(item["from"], path + ".from"), anchor(item["to"], path + ".to"),
                            number(item, "offsetMm", path),
                            BimDimensionOrientation.values().firstOrNull { it.name == string(item, "orientation", path) }
                                ?: throw BimNativeFormatException(path + ".orientation no reconocida."),
                            item["locked"] as? Boolean
                                ?: throw BimNativeFormatException(path + ".locked debe ser lógico.")
                        )
                    }
                    "tag" -> {
                        if (version < TAGS_SCHEMA_VERSION) {
                            throw BimNativeFormatException(path + ".kind no reconocido.")
                        }
                        exactKeys(item, setOf(
                            "kind", "id", "levelId", "target", "targetId", "dxMm", "dyMm", "code", "leader"
                        ), path)
                        BimTag(
                            draftId, levelId,
                            BimTagTarget.values().firstOrNull { it.name == string(item, "target", path) }
                                ?: throw BimNativeFormatException(path + ".target no reconocido."),
                            string(item, "targetId", path),
                            number(item, "dxMm", path), number(item, "dyMm", path),
                            item["code"] as? String ?: throw BimNativeFormatException(path + ".code debe ser texto."),
                            item["leader"] as? Boolean
                                ?: throw BimNativeFormatException(path + ".leader debe ser lógico.")
                        )
                    }
                    "separator" -> {
                        if (version < SEPARATORS_SCHEMA_VERSION) {
                            throw BimNativeFormatException(path + ".kind no reconocido.")
                        }
                        exactKeys(item, setOf("kind", "id", "levelId", "startXmm", "startYmm", "endXmm", "endYmm"), path)
                        BimRoomSeparator(draftId, levelId,
                            BimPoint2(number(item, "startXmm", path), number(item, "startYmm", path)),
                            BimPoint2(number(item, "endXmm", path), number(item, "endYmm", path)))
                    }
                    "grid" -> {
                        exactKeys(item, setOf("kind", "id", "levelId", "startXmm", "startYmm", "endXmm", "endYmm", "label"), path)
                        BimGridLine(draftId, levelId,
                            BimPoint2(number(item, "startXmm", path), number(item, "startYmm", path)),
                            BimPoint2(number(item, "endXmm", path), number(item, "endYmm", path)),
                            string(item, "label", path))
                    }
                    "polyline" -> {
                        exactKeys(item, setOf("kind", "id", "levelId", "points"), path)
                        val points = array(item, "points", path).mapIndexed { pointIndex, pointRaw ->
                            val pair = pointRaw as? List<*> ?: throw BimNativeFormatException(path + ".points[" + pointIndex + "] debe ser una pareja.")
                            if (pair.size != 2) throw BimNativeFormatException(path + ".points[" + pointIndex + "] debe tener dos valores.")
                            BimPoint2(numberValue(pair[0], path), numberValue(pair[1], path))
                        }
                        BimDraftingPolyline(draftId, levelId, points)
                    }
                    "circle" -> {
                        exactKeys(item, setOf("kind", "id", "levelId", "centerXmm", "centerYmm", "radiusMm"), path)
                        BimDraftingCircle(draftId, levelId,
                            BimPoint2(number(item, "centerXmm", path), number(item, "centerYmm", path)),
                            number(item, "radiusMm", path))
                    }
                    "point" -> {
                        exactKeys(item, setOf("kind", "id", "levelId", "xMm", "yMm"), path)
                        BimDraftingPoint(draftId, levelId,
                            BimPoint2(number(item, "xMm", path), number(item, "yMm", path)))
                    }
                    "rectangle" -> {
                        exactKeys(item, setOf("kind", "id", "levelId", "xMm", "yMm", "widthMm", "heightMm"), path)
                        BimDraftingRectangle(draftId, levelId,
                            BimPoint2(number(item, "xMm", path), number(item, "yMm", path)),
                            number(item, "widthMm", path), number(item, "heightMm", path))
                    }
                    "text" -> {
                        exactKeys(item, setOf("kind", "id", "levelId", "xMm", "yMm", "text", "heightMm"), path)
                        BimDraftingText(draftId, levelId,
                            BimPoint2(number(item, "xMm", path), number(item, "yMm", path)),
                            string(item, "text", path), number(item, "heightMm", path))
                    }
                    else -> throw BimNativeFormatException(path + ".kind no reconocido.")
                }
            }
            val provenance = if (version >= 2L) {
                array(payload, "parameterProvenance", "payload").mapIndexed { index, raw ->
                    val path = "payload.parameterProvenance[" + index + "]"
                    val item = objectValue(raw, path)
                    exactKeys(item, setOf("elementId", "parameterId", "origin", "sourceDecimal",
                        "resolutionMm", "accuracyMm"), path)
                    BimParameterProvenance(
                        string(item, "elementId", path),
                        string(item, "parameterId", path),
                        enumValue(string(item, "origin", path), BimNumericOrigin.values(), path + ".origin"),
                        nullableString(item["sourceDecimal"], path + ".sourceDecimal"),
                        nullableNumber(item["resolutionMm"], path + ".resolutionMm"),
                        nullableNumber(item["accuracyMm"], path + ".accuracyMm")
                    )
                }
            } else emptyList()
            val openingStyles = if (version >= STYLES_SCHEMA_VERSION) {
                array(payload, "openingStyles", "payload").mapIndexed { index, raw ->
                    val path = "payload.openingStyles[" + index + "]"
                    val item = objectValue(raw, path)
                    val performance = version >= PERFORMANCE_SCHEMA_VERSION
                    exactKeys(item, setOf("id", "name", "category", "operation", "leaves", "widthMm",
                        "heightMm", "sillMm", "frameWidthMm", "frameDepthMm", "setbackMm",
                        "leafThicknessMm", "sashWidthMm", "glassThicknessMm") +
                        (if (performance) setOf("frameMaterial", "glazing", "declaredUValue", "acousticRaDba",
                            "fireResistance") else emptySet<String>()) +
                        (if (version >= LOUVRE_SCHEMA_VERSION) setOf("louvred", "shutterLeaves", "shutterOpen",
                            "shutterLeafWidthMm") else emptySet<String>()), path)
                    val louvres = version >= LOUVRE_SCHEMA_VERSION
                    BimOpeningStyle(
                        BimOpeningStyleId(string(item, "id", path)), string(item, "name", path),
                        enumValue(string(item, "category", path), BimOpeningType.values(), path + ".category"),
                        enumValue(string(item, "operation", path), BimOpeningOperation.values(), path + ".operation"),
                        integer(item, "leaves", path).toInt(),
                        number(item, "widthMm", path), number(item, "heightMm", path), number(item, "sillMm", path),
                        number(item, "frameWidthMm", path),
                        nullableNumber(item["frameDepthMm"], path + ".frameDepthMm"),
                        number(item, "setbackMm", path), number(item, "leafThicknessMm", path),
                        number(item, "sashWidthMm", path), number(item, "glassThicknessMm", path),
                        nullableString(item["frameMaterial"], path + ".frameMaterial")
                            ?.let { enumValue(it, BimFrameMaterial.values(), path + ".frameMaterial") },
                        nullableString(item["glazing"], path + ".glazing")
                            ?.let { enumValue(it, BimGlazing.values(), path + ".glazing") },
                        nullableNumber(item["declaredUValue"], path + ".declaredUValue"),
                        nullableNumber(item["acousticRaDba"], path + ".acousticRaDba"),
                        nullableString(item["fireResistance"], path + ".fireResistance"),
                        louvres && (item["louvred"] as? Boolean
                            ?: throw BimNativeFormatException("Se esperaba verdadero o falso en " + path + ".louvred")),
                        if (!louvres || item["shutterLeaves"] == null) null else BimShutter(
                            integer(item, "shutterLeaves", path).toInt(),
                            item["shutterOpen"] as? Boolean
                                ?: throw BimNativeFormatException("Se esperaba verdadero o falso en " + path + ".shutterOpen"),
                            nullableNumber(item["shutterLeafWidthMm"], path + ".shutterLeafWidthMm")
                        )
                    )
                }
            } else emptyList()
            val wallTypes = if (version >= TYPES_SCHEMA_VERSION) {
                array(payload, "wallTypes", "payload").mapIndexed { index, raw ->
                    val path = "payload.wallTypes[" + index + "]"
                    val item = objectValue(raw, path)
                    exactKeys(item, setOf("id", "name", "function", "thicknessMm") +
                        (if (version >= LAYERS_SCHEMA_VERSION) setOf("layers") else emptySet()) +
                        if (version >= PHYSICS_SCHEMA_VERSION) setOf("acousticRaDba", "fireResistance")
                        else emptySet(), path)
                    val layers = if (version >= LAYERS_SCHEMA_VERSION) {
                        array(item, "layers", path).mapIndexed { layerIndex, layerRaw ->
                            val layerPath = path + ".layers[" + layerIndex + "]"
                            val layer = objectValue(layerRaw, layerPath)
                            exactKeys(layer, setOf("materialId", "thicknessMm", "function"), layerPath)
                            BimWallLayer(
                                BimMaterialId(string(layer, "materialId", layerPath)),
                                number(layer, "thicknessMm", layerPath),
                                enumValue(string(layer, "function", layerPath), BimLayerFunction.values(),
                                    layerPath + ".function")
                            )
                        }
                    } else emptyList()
                    BimWallType(
                        BimWallTypeId(string(item, "id", path)),
                        string(item, "name", path),
                        enumValue(string(item, "function", path), BimWallFunction.values(), path + ".function"),
                        number(item, "thicknessMm", path),
                        layers,
                        nullableNumber(item["acousticRaDba"], path + ".acousticRaDba"),
                        nullableString(item["fireResistance"], path + ".fireResistance")
                    )
                }
            } else emptyList()
            val materials = if (version >= LAYERS_SCHEMA_VERSION) {
                array(payload, "materials", "payload").mapIndexed { index, raw ->
                    val path = "payload.materials[" + index + "]"
                    val item = objectValue(raw, path)
                    exactKeys(item, setOf("id", "name", "color") +
                        if (version >= PHYSICS_SCHEMA_VERSION) setOf("fireClass", "properties") else emptySet(), path)
                    val properties = LinkedHashMap<BimMaterialProperty, BimPropertyValue>()
                    if (version >= PHYSICS_SCHEMA_VERSION) {
                        array(item, "properties", path).forEachIndexed { propertyIndex, propertyRaw ->
                            val propertyPath = path + ".properties[" + propertyIndex + "]"
                            val property = objectValue(propertyRaw, propertyPath)
                            exactKeys(property, setOf("key", "value", "source"), propertyPath)
                            val key = enumValue(string(property, "key", propertyPath),
                                BimMaterialProperty.values(), propertyPath + ".key")
                            val previous = properties.put(key, BimPropertyValue(
                                number(property, "value", propertyPath), string(property, "source", propertyPath)
                            ))
                            if (previous != null) throw BimNativeFormatException(propertyPath + " está repetida.")
                        }
                    }
                    BimMaterial(
                        BimMaterialId(string(item, "id", path)), string(item, "name", path),
                        string(item, "color", path), properties,
                        nullableString(item["fireClass"], path + ".fireClass")
                    )
                }
            } else emptyList()
            val slabs = if (version >= SLABS_SCHEMA_VERSION) {
                array(payload, "slabs", "payload").mapIndexed { index, raw ->
                    val path = "payload.slabs[" + index + "]"
                    val item = objectValue(raw, path)
                    exactKeys(item, setOf("id", "name", "levelId", "xMm", "yMm", "thicknessMm", "topOffsetMm") +
                        (if (version >= SLAB_TYPES_SCHEMA_VERSION) setOf("typeId") else emptySet()) +
                        if ("outline" in item) setOf("outline") else emptySet(), path)
                    BimSlab(
                        BimSlabId(string(item, "id", path)), string(item, "name", path),
                        BimLevelId(string(item, "levelId", path)),
                        BimPoint2(number(item, "xMm", path), number(item, "yMm", path)),
                        number(item, "thicknessMm", path), number(item, "topOffsetMm", path),
                        if (version >= SLAB_TYPES_SCHEMA_VERSION) {
                            nullableString(item["typeId"], path + ".typeId")?.let(::BimSlabTypeId)
                        } else null,
                        if ("outline" in item) decodeRing(item["outline"], path + ".outline") else emptyList()
                    )
                }
            } else emptyList()
            val slabTypes = if (version >= SLAB_TYPES_SCHEMA_VERSION) {
                array(payload, "slabTypes", "payload").mapIndexed { index, raw ->
                    val path = "payload.slabTypes[" + index + "]"
                    val item = objectValue(raw, path)
                    exactKeys(item, setOf("id", "name", "use", "layers"), path)
                    BimSlabType(
                        BimSlabTypeId(string(item, "id", path)), string(item, "name", path),
                        enumValue(string(item, "use", path), BimSlabUse.values(), path + ".use"),
                        array(item, "layers", path).mapIndexed { layerIndex, layerRaw ->
                            val layerPath = path + ".layers[" + layerIndex + "]"
                            val layer = objectValue(layerRaw, layerPath)
                            exactKeys(layer, setOf("materialId", "thicknessMm", "function"), layerPath)
                            BimWallLayer(
                                BimMaterialId(string(layer, "materialId", layerPath)),
                                number(layer, "thicknessMm", layerPath),
                                enumValue(string(layer, "function", layerPath), BimLayerFunction.values(),
                                    layerPath + ".function")
                            )
                        }
                    )
                }
            } else emptyList()
            val definitions = if (version >= OBJECTS_SCHEMA_VERSION) {
                array(payload, "objectDefinitions", "payload").mapIndexed { index, raw ->
                    decodeDefinition(raw, "payload.objectDefinitions[" + index + "]")
                }
            } else emptyList()
            val library = definitions.associateBy { it.id }
            val elements = if (version >= BUILDING_SCHEMA_VERSION) {
                array(payload, "elements", "payload").mapIndexed { index, raw ->
                    decodeElement(raw, "payload.elements[" + index + "]", library)
                }
            } else emptyList()
            val sectionTypes = if (version >= SECTION_TYPES_SCHEMA_VERSION) {
                array(payload, "sectionTypes", "payload").mapIndexed { index, raw ->
                    val path = "payload.sectionTypes[" + index + "]"
                    val item = objectValue(raw, path)
                    exactKeys(item, setOf("id", "name", "kind", "widthMm", "depthMm", "materialId", "circular"), path)
                    BimSectionType(
                        BimSectionTypeId(string(item, "id", path)), string(item, "name", path),
                        enumValue(string(item, "kind", path), BimSectionKind.values(), path + ".kind"),
                        number(item, "widthMm", path), number(item, "depthMm", path),
                        BimMaterialId(string(item, "materialId", path)),
                        item["circular"] as? Boolean
                            ?: throw BimNativeFormatException(path + ".circular debe ser verdadero o falso.")
                    )
                }
            } else emptyList()
            val partTypes = if (version >= PART_TYPES_SCHEMA_VERSION) {
                array(payload, "partTypes", "payload").mapIndexed { index, raw ->
                    decodePartType(raw, "payload.partTypes[" + index + "]")
                }
            } else emptyList()
            val fixed = if (version >= FIXED_HEIGHT_SCHEMA_VERSION) {
                array(payload, "fixedHeights", "payload").map { it.toString() }.toSet()
            } else emptySet()
            val links = if (version >= TOP_LINKS_SCHEMA_VERSION) {
                array(payload, "topLinks", "payload").mapIndexed { index, raw ->
                    val path = "payload.topLinks[" + index + "]"
                    val item = objectValue(raw, path)
                    exactKeys(item, setOf("id", "levelId", "offsetMm"), path)
                    string(item, "id", path) to
                        BimTopLink(BimLevelId(string(item, "levelId", path)), number(item, "offsetMm", path))
                }.toMap()
            } else emptyMap()
            return BimDocument.restore(id, name, revision, levels, nodes, walls.map { if (it.id.value in fixed) it.copy(fixedHeight = true) else it }.map { it.copy(topLink = links[it.id.value]) }, openings,
                spaces, documentation, drafting, provenance, wallTypes, materials, openingStyles, slabs, slabTypes, elements.map {
                if (it is BimStair) it.copy(topLink = links[it.id.value])
                else if (it !is BimColumn) it
                else it.copy(fixedHeight = it.id.value in fixed, topLink = links[it.id.value])
            }, sectionTypes, partTypes, if (version >= LOCATION_SCHEMA_VERSION) decodeSite(payload["site"], "payload.site") else BimSite(),
                definitions)
        } catch (error: BimNativeFormatException) {
            throw error
        } catch (error: BimModelException) {
            throw BimNativeFormatException("El documento BIM no supera la validación del modelo: " + error.message, error)
        } catch (error: Exception) {
            throw BimNativeFormatException("No se pudo decodificar el documento BIM: " + error.message, error)
        }
    }

    private fun objectValue(value: Any?, path: String): Map<String, Any?> =
        value as? Map<String, Any?> ?: throw BimNativeFormatException(path + " debe ser un objeto JSON.")

    private fun exactKeys(value: Map<String, Any?>, expected: Set<String>, path: String) {
        if (value.keys != expected) {
            throw BimNativeFormatException(path + " contiene campos ausentes o desconocidos.")
        }
    }

    private fun anchorMap(anchor: BimDimensionAnchor) = linkedMapOf<String, Any?>(
        "kind" to anchor.kind.name, "target" to anchor.target, "side" to anchor.side,
        "xMm" to anchor.point.xMm, "yMm" to anchor.point.yMm
    ).apply { if (anchor.kind.isObject) put("index", anchor.index) }

    private fun anchor(raw: Any?, path: String): BimDimensionAnchor {
        val item = objectValue(raw, path)
        val kind = BimAnchorKind.values().firstOrNull { it.name == string(item, "kind", path) }
            ?: throw BimNativeFormatException(path + ".kind no reconocido.")
        exactKeys(item, setOf("kind", "target", "side", "xMm", "yMm") +
            if (kind.isObject) setOf("index") else emptySet(), path)
        val index = if (kind.isObject) integer(item, "index", path) else 0L
        if (index !in 0L..Int.MAX_VALUE.toLong()) throw BimNativeFormatException(path + ".index no válido.")
        val side = integer(item, "side", path)
        if (side !in -1L..1L) throw BimNativeFormatException(path + ".side no válido.")
        return BimDimensionAnchor(
            kind,
            item["target"]?.let { string(item, "target", path) },
            side.toInt(),
            BimPoint2(number(item, "xMm", path), number(item, "yMm", path)),
            index.toInt()
        )
    }

    private fun string(value: Map<String, Any?>, key: String, path: String): String =
        value[key] as? String ?: throw BimNativeFormatException(path + "." + key + " debe ser texto.")

    private fun integer(value: Map<String, Any?>, key: String, path: String): Long =
        (value[key] as? Long) ?: (value[key] as? Int)?.toLong()
        ?: throw BimNativeFormatException(path + "." + key + " debe ser entero.")

    private fun number(value: Map<String, Any?>, key: String, path: String): Double =
        numberValue(value[key], path + "." + key)

    private fun numberValue(value: Any?, path: String): Double {
        val result = when (value) {
            is Double -> value
            is Long -> value.toDouble()
            is Int -> value.toDouble()
            else -> throw BimNativeFormatException(path + " debe ser numérico.")
        }
        if (!result.isFinite()) throw BimNativeFormatException(path + " debe ser finito.")
        return result
    }

    private fun nullableNumber(value: Any?, path: String): Double? =
        if (value == null) null else numberValue(value, path)

    private fun nullableString(value: Any?, path: String): String? =
        if (value == null) null else value as? String
            ?: throw BimNativeFormatException(path + " debe ser texto o null.")

    private fun array(value: Map<String, Any?>, key: String, path: String): List<Any?> =
        value[key] as? List<Any?> ?: throw BimNativeFormatException(path + "." + key + " debe ser una lista.")

    private fun stringArray(value: Any?, path: String): List<String> =
        (value as? List<*>)?.mapIndexed { index, item ->
            item as? String ?: throw BimNativeFormatException(path + "[" + index + "] debe ser texto.")
        } ?: throw BimNativeFormatException(path + " debe ser una lista.")

    private fun <T> enumValue(value: String, values: Array<T>, path: String): T =
        values.firstOrNull { it.toString() == value }
            ?: throw BimNativeFormatException(path + " contiene un valor no soportado.")

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }

    private fun encodeSite(site: BimSite) = linkedMapOf<String, Any?>(
        "municipality" to site.municipality, "cadastralReference" to site.cadastralReference,
        "latitude" to site.latitude, "longitude" to site.longitude,
        "zeroAltitudeM" to site.zeroAltitudeM, "northDegrees" to site.northDegrees,
        "georeference" to site.georeference?.let {
            linkedMapOf<String, Any?>("epsg" to it.epsg, "eastingM" to it.eastingM, "northingM" to it.northingM)
        },
        // Coordenadas seguidas (x, y) y (x, y, z), para que el archivo no crezca de más.
        "parcel" to site.parcel.flatMap { listOf(it.xMm, it.yMm) },
        "terrain" to site.terrain.flatMap { listOf(it.xMm, it.yMm, it.zMm) }
    )

    private fun decodeSite(raw: Any?, path: String): BimSite {
        val item = objectValue(raw, path)
        exactKeys(item, setOf("municipality", "cadastralReference", "latitude", "longitude", "zeroAltitudeM",
            "northDegrees", "georeference", "parcel", "terrain"), path)
        fun numbers(key: String, size: Int): List<List<Double>> {
            val values = array(item, key, path).mapIndexed { i, v -> numberValue(v, "$path.$key[$i]") }
            if (values.size % size != 0) throw BimNativeFormatException("$path.$key está incompleto.")
            return values.chunked(size)
        }
        val georeference = item["georeference"]?.let {
            val geo = objectValue(it, "$path.georeference")
            exactKeys(geo, setOf("epsg", "eastingM", "northingM"), "$path.georeference")
            BimGeoReference(
                integer(geo, "epsg", "$path.georeference").toInt(),
                number(geo, "eastingM", "$path.georeference"), number(geo, "northingM", "$path.georeference")
            )
        }
        return BimSite(
            string(item, "municipality", path), string(item, "cadastralReference", path),
            nullableNumber(item["latitude"], "$path.latitude"), nullableNumber(item["longitude"], "$path.longitude"),
            nullableNumber(item["zeroAltitudeM"], "$path.zeroAltitudeM"),
            nullableNumber(item["northDegrees"], "$path.northDegrees"), georeference,
            numbers("parcel", 2).map { BimPoint2(it[0], it[1]) },
            numbers("terrain", 3).map { BimTerrainPoint(it[0], it[1], it[2]) }
        )
    }

    private fun encodePartType(type: BimPartType): LinkedHashMap<String, Any?> {
        val map = linkedMapOf<String, Any?>("id" to type.id.value, "name" to type.name, "kind" to type.kind.name)
        map.putAll(when (type) {
            is BimStairType -> linkedMapOf<String, Any?>(
                "widthMm" to type.widthMm, "treadMm" to type.treadMm, "waistMm" to type.waistMm,
                "headroomMm" to type.headroomMm, "restrictedUse" to type.restrictedUse
            )
            is BimRailingType -> linkedMapOf<String, Any?>(
                "railingKind" to type.railingKind.name, "heightMm" to type.heightMm, "barMm" to type.barMm,
                "clearMm" to type.clearMm, "railMm" to type.railMm
            )
            is BimGateType -> linkedMapOf<String, Any?>(
                "heightMm" to type.heightMm, "leaves" to type.leaves, "infill" to type.infill.name
            )
            is BimCeilingType -> linkedMapOf<String, Any?>("finish" to type.finish.name, "boardMm" to type.boardMm)
            is BimTilingType -> linkedMapOf<String, Any?>("thicknessMm" to type.thicknessMm)
        })
        return map
    }

    private fun decodePartType(raw: Any?, path: String): BimPartType {
        val item = objectValue(raw, path)
        val kind = enumValue(string(item, "kind", path), BimPartKind.values(), path + ".kind")
        val own = when (kind) {
            BimPartKind.STAIR -> setOf("widthMm", "treadMm", "waistMm", "headroomMm", "restrictedUse")
            BimPartKind.RAILING -> setOf("railingKind", "heightMm", "barMm", "clearMm", "railMm")
            BimPartKind.GATE -> setOf("heightMm", "leaves", "infill")
            BimPartKind.CEILING -> setOf("finish", "boardMm")
            BimPartKind.TILING -> setOf("thicknessMm")
        }
        exactKeys(item, own + setOf("id", "name", "kind"), path)
        val id = BimPartTypeId(string(item, "id", path))
        val name = string(item, "name", path)
        fun value(key: String) = number(item, key, path)
        return when (kind) {
            BimPartKind.STAIR -> BimStairType(
                id, name, value("widthMm"), value("treadMm"), value("waistMm"), value("headroomMm"),
                item["restrictedUse"] as? Boolean
                    ?: throw BimNativeFormatException(path + ".restrictedUse debe ser verdadero o falso.")
            )
            BimPartKind.RAILING -> BimRailingType(
                id, name,
                enumValue(string(item, "railingKind", path), BimRailingKind.values(), path + ".railingKind"),
                value("heightMm"), value("barMm"), value("clearMm"), value("railMm")
            )
            BimPartKind.GATE -> BimGateType(
                id, name, value("heightMm"), value("leaves").toInt(),
                enumValue(string(item, "infill", path), BimGateInfill.values(), path + ".infill")
            )
            BimPartKind.CEILING -> BimCeilingType(
                id, name, enumValue(string(item, "finish", path), BimCeilingFinish.values(), path + ".finish"),
                value("boardMm")
            )
            BimPartKind.TILING -> BimTilingType(id, name, value("thicknessMm"))
        }
    }

    private fun encodeDefinition(value: BimObjectDefinition): LinkedHashMap<String, Any?> {
        fun span(span: BimSpan) = linkedMapOf<String, Any?>("anchor" to span.anchor.name, "a" to span.a, "b" to span.b).also {
            span.aFormula?.let { text -> it["aFormula"] = text }
            span.bFormula?.let { text -> it["bFormula"] = text }
        }
        fun named(values: Map<String, Double>) = values.entries.sortedBy { it.key }.map {
            linkedMapOf<String, Any?>("name" to it.key, "valueMm" to it.value)
        }
        return linkedMapOf<String, Any?>(
            "id" to value.id, "name" to value.name, "category" to value.category.name,
            "mount" to value.mount.name, "widthMm" to value.widthMm, "depthMm" to value.depthMm,
            "heightMm" to value.heightMm, "elevationMm" to value.elevationMm,
            "parts" to value.parts.map {
                linkedMapOf<String, Any?>(
                    "name" to it.name, "shape" to it.shape.name, "x" to span(it.x), "y" to span(it.y),
                    "z" to span(it.z), "finish" to it.finish.name
                ).also { map ->
                    if (it.void) map["void"] = true
                    if (it.profile.isNotEmpty()) map["profile"] = it.profile.map { p ->
                        linkedMapOf<String, Any?>("u" to p.u, "v" to p.v, "smooth" to p.smooth)
                    }
                }
            },
            "types" to value.types.map {
                linkedMapOf<String, Any?>(
                    "name" to it.name, "widthMm" to it.widthMm, "depthMm" to it.depthMm, "heightMm" to it.heightMm
                ).also { map -> if (it.values.isNotEmpty()) map["values"] = named(it.values) }
            }
        ).also { map ->
            if (value.parameters.isNotEmpty()) {
                map["parameters"] = value.parameters.map {
                    linkedMapOf<String, Any?>("name" to it.name, "valueMm" to it.valueMm)
                }
            }
        }
    }

    private fun decodeNamed(item: Map<String, Any?>, key: String, path: String): List<Pair<String, Double>> =
        if (key !in item) emptyList() else array(item, key, path).mapIndexed { index, raw ->
            val at = path + "." + key + "[" + index + "]"
            val map = objectValue(raw, at)
            exactKeys(map, setOf("name", "valueMm"), at)
            string(map, "name", at) to number(map, "valueMm", at)
        }

    private inline fun <reified T : Enum<T>> constant(item: Map<String, Any?>, key: String, path: String): T {
        val text = string(item, key, path)
        return enumValues<T>().firstOrNull { it.name == text }
            ?: throw BimNativeFormatException(path + "." + key + " no se reconoce.")
    }

    private fun decodeDefinition(raw: Any?, path: String): BimObjectDefinition {
        val item = objectValue(raw, path)
        exactKeys(item, setOf(
            "id", "name", "category", "mount", "widthMm", "depthMm", "heightMm", "elevationMm", "parts", "types"
        ) + setOf("parameters").filter { it in item }, path)
        val parts = array(item, "parts", path).mapIndexed { index, value ->
            val at = path + ".parts[" + index + "]"
            val part = objectValue(value, at)
            exactKeys(part, setOf("name", "shape", "x", "y", "z", "finish") +
                setOf("void", "profile").filter { it in part }, at)
            fun span(key: String): BimSpan {
                val map = objectValue(part[key], at + "." + key)
                exactKeys(map, setOf("anchor", "a", "b") + setOf("aFormula", "bFormula").filter { it in map }, at + "." + key)
                return BimSpan(
                    constant(map, "anchor", at), number(map, "a", at), number(map, "b", at),
                    nullableString(map["aFormula"], at + ".aFormula"), nullableString(map["bFormula"], at + ".bFormula")
                )
            }
            BimObjectPart(
                string(part, "name", at), constant(part, "shape", at), span("x"), span("y"), span("z"),
                constant(part, "finish", at), part["void"] == true,
                if ("profile" !in part) emptyList() else array(part, "profile", at).mapIndexed { i, raw2 ->
                    val where = at + ".profile[" + i + "]"
                    val map = objectValue(raw2, where)
                    exactKeys(map, setOf("u", "v", "smooth"), where)
                    BimProfilePoint(number(map, "u", where), number(map, "v", where), map["smooth"] == true)
                }
            )
        }
        val types = array(item, "types", path).mapIndexed { index, value ->
            val at = path + ".types[" + index + "]"
            val type = objectValue(value, at)
            exactKeys(type, setOf("name", "widthMm", "depthMm", "heightMm") + setOf("values").filter { it in type }, at)
            BimObjectType(
                string(type, "name", at), number(type, "widthMm", at), number(type, "depthMm", at),
                number(type, "heightMm", at), decodeNamed(type, "values", at).toMap()
            )
        }
        return BimObjectDefinition(
            string(item, "id", path), string(item, "name", path), constant(item, "category", path),
            constant(item, "mount", path), number(item, "widthMm", path), number(item, "depthMm", path),
            number(item, "heightMm", path), number(item, "elevationMm", path), parts, types,
            decodeNamed(item, "parameters", path).map { BimParameter(it.first, it.second) }
        )
    }

    private fun encodeElement(element: BimBuildingElement): LinkedHashMap<String, Any?> {
        val map = linkedMapOf<String, Any?>(
            "kind" to when (element) {
                is BimColumn -> "column"
                is BimRoof -> "roof"
                is BimStair -> "stair"
                is BimSlabHole -> "hole"
                is BimBeam -> "beam"
                is BimDrainage -> "drainage"
                is BimRailing -> "railing"
                is BimGate -> "gate"
                is BimObject -> "object"
                is BimCeiling -> "ceiling"
                is BimTiling -> "tiling"
            },
            "id" to element.id.value, "name" to element.name, "levelId" to element.levelId.value,
            "xMm" to element.location.xMm, "yMm" to element.location.yMm
        )
        when (element) {
            is BimColumn -> map.putAll(linkedMapOf<String, Any?>(
                "circular" to element.circular, "widthMm" to element.widthMm, "depthMm" to element.depthMm,
                "rotationDeg" to element.rotationDeg, "heightMm" to element.heightMm,
                "materialId" to element.materialId.value
            )).also {
                element.footing?.let { name -> map["footing"] = name }
                element.typeId?.let { type -> map["typeId"] = type.value }
            }
            is BimRoof -> {
                map.putAll(linkedMapOf<String, Any?>(
                "form" to element.form.name, "slopePercent" to element.slopePercent,
                "directionDeg" to element.directionDeg, "overhangMm" to element.overhangMm,
                "baseOffsetMm" to element.baseOffsetMm, "thicknessMm" to element.thicknessMm,
                "typeId" to element.typeId?.value
            ))
                if (element.outline.isNotEmpty()) map["outline"] = encodeRing(element.outline)
                if (element.holes.isNotEmpty()) map["holes"] = element.holes.map {
                    linkedMapOf<String, Any?>("id" to it.id.value, "ring" to encodeRing(it.ring))
                }
                if (element.parapetMm > 0.0) map["parapetMm"] = element.parapetMm
                if (element.upstandMm != BimRoof.DEFAULT_UPSTAND_MM) map["upstandMm"] = element.upstandMm
                if (element.railingMm > 0.0) map["railingMm"] = element.railingMm
                if (element.maintenanceOnly) map["maintenanceOnly"] = true
                element.falls?.let {
                    map["falls"] = linkedMapOf<String, Any?>("slopePercent" to it.slopePercent, "drainMm" to it.drainMm)
                }
                element.parapetFinish?.let {
                    map["parapetFinish"] = linkedMapOf<String, Any?>(
                        "copingWidthMm" to it.copingWidthMm, "copingMm" to it.copingMm, "renderMm" to it.renderMm,
                        "postSpacingMm" to it.postSpacingMm, "postMm" to it.postMm, "bandMm" to it.bandMm
                    ).also { values ->
                        // Solo se escribe si cambia, para que el resto de planos conserve su versión.
                        if (it.rendered) values["rendered"] = true
                    }
                }
            }
            is BimStair -> map.putAll(linkedMapOf<String, Any?>(
                "shape" to element.shape.name, "directionDeg" to element.directionDeg,
                "widthMm" to element.widthMm, "riseMm" to element.riseMm,
                "riserCount" to element.riserCount.toDouble(), "treadMm" to element.treadMm,
                "turnsLeft" to element.turnsLeft, "cutsSlab" to element.cutsSlab
            )).also {
                // Solo se escriben si cambian, para que el resto de planos conserve su versión.
                if (customOpening(element)) map.putAll(linkedMapOf<String, Any?>(
                    "headroomMm" to element.headroomMm, "holeLengthMm" to element.holeLengthMm,
                    "holeWidthMm" to element.holeWidthMm
                ))
                if (ruled(element)) {
                    map["autoSteps"] = element.autoSteps
                    map["restrictedUse"] = element.restrictedUse
                }
                if (element.holeOutline.isNotEmpty()) map["holeOutline"] = encodeRing(element.holeOutline)
                if (element.waistMm != BimStair.DEFAULT_WAIST_MM) map["waistMm"] = element.waistMm
                if (element.startLandingMm > 0.0) map["startLandingMm"] = element.startLandingMm
                element.typeId?.let { type -> map["typeId"] = type.value }
            }
            is BimSlabHole -> {
                map.putAll(linkedMapOf<String, Any?>(
                    "widthMm" to element.widthMm, "depthMm" to element.depthMm, "rotationDeg" to element.rotationDeg
                ))
                if (element.outline.isNotEmpty()) map["outline"] = encodeRing(element.outline)
            }
            is BimBeam -> map.putAll(linkedMapOf<String, Any?>(
                "endXMm" to element.end.xMm, "endYMm" to element.end.yMm, "widthMm" to element.widthMm,
                "depthMm" to element.depthMm, "materialId" to element.materialId.value
            )).also {
                element.startTopMm?.let { top -> map["startTopMm"] = top }
                element.endTopMm?.let { top -> map["endTopMm"] = top }
                if (element.offsetMm != 0.0) map["offsetMm"] = element.offsetMm
                element.typeId?.let { type -> map["typeId"] = type.value }
            }
            is BimDrainage -> map.putAll(linkedMapOf<String, Any?>(
                "part" to element.part.name, "diameterMm" to element.diameterMm, "widthMm" to element.widthMm,
                "depthMm" to element.depthMm, "endXMm" to element.end.xMm, "endYMm" to element.end.yMm,
                "slopePercent" to element.slopePercent,
                "route" to element.route.map { listOf(it.xMm, it.yMm, it.zMm) }
            ))
            is BimRailing -> map.putAll(linkedMapOf<String, Any?>(
                "type" to element.kind.name, "endXMm" to element.end.xMm, "endYMm" to element.end.yMm,
                "heightMm" to element.heightMm, "baseOffsetMm" to element.baseOffsetMm,
                "bottomGapMm" to element.bottomGapMm, "barMm" to element.barMm, "clearMm" to element.clearMm,
                "railMm" to element.railMm, "stairId" to element.stairId?.value,
                "rightSide" to element.rightSide, "wallGapMm" to element.wallGapMm
            )).also { element.typeId?.let { type -> map["typeId"] = type.value } }
            is BimObject -> map.putAll(linkedMapOf<String, Any?>(
                "definitionId" to element.definition.id, "rotationDeg" to element.rotationDeg,
                "widthMm" to element.widthMm, "depthMm" to element.depthMm, "heightMm" to element.heightMm,
                "elevationMm" to element.elevationMm
            )).also {
                if (element.values.isNotEmpty()) map["values"] = element.values.entries.sortedBy { it.key }.map {
                    linkedMapOf<String, Any?>("name" to it.key, "valueMm" to it.value)
                }
            }
            is BimGate -> map.putAll(linkedMapOf<String, Any?>(
                "endXMm" to element.end.xMm, "endYMm" to element.end.yMm, "heightMm" to element.heightMm,
                "baseOffsetMm" to element.baseOffsetMm, "bottomGapMm" to element.bottomGapMm,
                "leaves" to element.leaves.toDouble(), "firstLeafMm" to element.firstLeafMm,
                "infill" to element.infill.name, "opensLeft" to element.opensLeft
            )).also { element.typeId?.let { type -> map["typeId"] = type.value } }
            is BimCeiling -> map.putAll(linkedMapOf<String, Any?>(
                "heightMm" to element.heightMm, "finish" to element.finish.name, "boardMm" to element.boardMm,
                "outline" to encodeRing(element.outline), "trapdoors" to encodeRing(element.trapdoors),
                "fascia" to element.fascia
            )).also { element.typeId?.let { type -> map["typeId"] = type.value } }
            is BimTiling -> map.putAll(linkedMapOf<String, Any?>(
                "heightMm" to element.heightMm, "thicknessMm" to element.thicknessMm
            )).also { element.typeId?.let { type -> map["typeId"] = type.value } }
        }
        return map
    }

    private fun decodeFoundation(raw: Any?, path: String): BimFoundation {
        val item = objectValue(raw, path)
        val typed = if ("types" in item) setOf("types") else emptySet()
        exactKeys(item, setOf(
            "footingSideMm", "footingDepthMm", "beamWidthMm", "beamHeightMm", "slabMm", "gravelMm"
        ) + typed + setOf("footingTopMm", "automaticBeams", "pads", "ties", "blindingMm", "strips", "sanitary")
            .filter { it in item }, path)
        val pads = if ("pads" !in item) emptyList() else array(item, "pads", path).mapIndexed { index, entry ->
            val at = path + ".pads[" + index + "]"
            val pad = objectValue(entry, at)
            exactKeys(pad, setOf(
                "name", "columns", "widthMm", "lengthMm", "depthMm", "offsetXMm", "offsetYMm", "rotationDeg"
            ), at)
            BimPad(
                string(pad, "name", at),
                array(pad, "columns", at).map {
                    BimBuildingId(it as? String ?: throw BimNativeFormatException(at + ".columns debe tener textos."))
                },
                number(pad, "widthMm", at), number(pad, "lengthMm", at), number(pad, "depthMm", at),
                number(pad, "offsetXMm", at), number(pad, "offsetYMm", at), number(pad, "rotationDeg", at)
            )
        }
        val ties = if ("ties" !in item) emptyList() else array(item, "ties", path).mapIndexed { index, entry ->
            val at = path + ".ties[" + index + "]"
            val tie = objectValue(entry, at)
            exactKeys(tie, setOf("name", "from", "to", "widthMm", "depthMm") + setOf("topMm", "offsetMm").filter { it in tie }, at)
            BimTieBeam(
                string(tie, "name", at), BimBuildingId(string(tie, "from", at)), BimBuildingId(string(tie, "to", at)),
                number(tie, "widthMm", at), number(tie, "depthMm", at),
                if ("topMm" in tie) number(tie, "topMm", at) else null,
                if ("offsetMm" in tie) number(tie, "offsetMm", at) else 0.0
            )
        }
        val types = if (typed.isEmpty()) emptyList() else array(item, "types", path).mapIndexed { index, entry ->
            val at = path + ".types[" + index + "]"
            val type = objectValue(entry, at)
            exactKeys(type, setOf("name", "sideMm", "depthMm"), at)
            BimFootingType(string(type, "name", at), number(type, "sideMm", at), number(type, "depthMm", at))
        }
        fun value(key: String) = number(item, key, path)
        return BimFoundation(
            value("footingSideMm"), value("footingDepthMm"), value("beamWidthMm"), value("beamHeightMm"),
            value("slabMm"), value("gravelMm"), types,
            sanitary = item["sanitary"]?.let { decodeSanitary(it, path + ".sanitary") },
            footingTopMm = if ("footingTopMm" in item) value("footingTopMm") else null,
            automaticBeams = if ("automaticBeams" !in item) true else item["automaticBeams"] as? Boolean
                ?: throw BimNativeFormatException(path + ".automaticBeams debe ser verdadero o falso."),
            pads = pads, ties = ties,
            blindingMm = if ("blindingMm" in item) number(item, "blindingMm", path) else 0.0,
            strips = if ("strips" !in item) emptyList() else array(item, "strips", path).mapIndexed { index, entry ->
                val at = path + ".strips[" + index + "]"
                val strip = objectValue(entry, at)
                exactKeys(strip, setOf("name", "wallId", "widthMm", "depthMm", "topMm", "offsetMm"), at)
                BimStripFooting(
                    string(strip, "name", at), BimWallId(string(strip, "wallId", at)), number(strip, "widthMm", at),
                    number(strip, "depthMm", at), number(strip, "topMm", at), number(strip, "offsetMm", at)
                )
            }
        )
    }

    private val SANITARY_KEYS = listOf(
        "finishMm", "slabMm", "boardMm", "strapMm", "chamberMm", "wallMm", "spacingMm", "gapMm", "angleDeg",
        "perimeterMm"
    )

    private fun encodeSanitary(floor: BimSanitaryFloor): Map<String, Any?> = linkedMapOf<String, Any?>(
        "finishMm" to floor.finishMm, "slabMm" to floor.slabMm, "boardMm" to floor.boardMm,
        "strapMm" to floor.strapMm, "chamberMm" to floor.chamberMm, "wallMm" to floor.wallMm,
        "spacingMm" to floor.spacingMm, "gapMm" to floor.gapMm, "angleDeg" to floor.angleDeg,
        "perimeterMm" to floor.perimeterMm,
        "vents" to floor.vents.map { v ->
            linkedMapOf<String, Any?>(
                "name" to v.name, "xMm" to v.location.xMm, "yMm" to v.location.yMm, "sizeMm" to v.sizeMm,
                "outerMm" to v.outerMm, "innerMm" to v.innerMm
            )
        }
    )

    private fun decodeSanitary(raw: Any?, path: String): BimSanitaryFloor {
        val item = objectValue(raw, path)
        exactKeys(item, SANITARY_KEYS.toSet() + "vents", path)
        val v = SANITARY_KEYS.map { number(item, it, path) }
        val vents = array(item, "vents", path).mapIndexed { index, entry ->
            val at = path + ".vents[" + index + "]"
            val vent = objectValue(entry, at)
            exactKeys(vent, setOf("name", "xMm", "yMm", "sizeMm", "outerMm", "innerMm"), at)
            BimVent(
                string(vent, "name", at), BimPoint2(number(vent, "xMm", at), number(vent, "yMm", at)),
                number(vent, "sizeMm", at), number(vent, "outerMm", at), number(vent, "innerMm", at)
            )
        }
        return BimSanitaryFloor(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], vents)
    }

    private fun decodeStructure(raw: Any?, path: String): BimStructureData {
        val item = objectValue(raw, path)
        val known = setOf(
            "concreteFck", "steelFyk", "coverMm", "exposure", "liveLoadKnM2", "soilPressureKpa"
        )
        exactKeys(item, known.filter { it in item }.toSet(), path)
        fun value(key: String) = if (key in item) number(item, key, path) else null
        return BimStructureData(
            value("concreteFck")?.toInt(), value("steelFyk")?.toInt(), value("coverMm"),
            if ("exposure" in item) string(item, "exposure", path) else null,
            value("liveLoadKnM2"), value("soilPressureKpa")
        )
    }

    private val STAIR_OPENING_KEYS = setOf("headroomMm", "holeLengthMm", "holeWidthMm")

    private fun customOpening(stair: BimStair): Boolean =
        stair.headroomMm != BimStair.DEFAULT_HEADROOM_MM || stair.holeLengthMm != null

    private fun ruled(stair: BimStair): Boolean = stair.autoSteps || stair.restrictedUse

    private fun decodeElement(
        raw: Any?, path: String, library: Map<String, BimObjectDefinition>
    ): BimBuildingElement {
        val item = objectValue(raw, path)
        val kind = string(item, "kind", path)
        val own = when (kind) {
            "column" -> setOf("circular", "widthMm", "depthMm", "rotationDeg", "heightMm", "materialId")
            "roof" -> setOf(
                "form", "slopePercent", "directionDeg", "overhangMm", "baseOffsetMm", "thicknessMm", "typeId"
            )
            "stair" -> setOf(
                "shape", "directionDeg", "widthMm", "riseMm", "riserCount", "treadMm", "turnsLeft", "cutsSlab"
            )
            "hole" -> setOf("widthMm", "depthMm", "rotationDeg")
            "beam" -> setOf("endXMm", "endYMm", "widthMm", "depthMm", "materialId")
            "drainage" -> setOf(
                "part", "diameterMm", "widthMm", "depthMm", "endXMm", "endYMm", "slopePercent", "route"
            )
            "railing" -> setOf(
                "type", "endXMm", "endYMm", "heightMm", "baseOffsetMm", "bottomGapMm", "barMm", "clearMm",
                "railMm", "stairId", "rightSide", "wallGapMm"
            )
            "gate" -> setOf(
                "endXMm", "endYMm", "heightMm", "baseOffsetMm", "bottomGapMm", "leaves", "firstLeafMm",
                "infill", "opensLeft"
            )
            "ceiling" -> setOf("heightMm", "finish", "boardMm", "outline", "trapdoors", "fascia")
            "tiling" -> setOf("heightMm", "thicknessMm")
            "object" -> setOf("definitionId", "rotationDeg", "widthMm", "depthMm", "heightMm", "elevationMm")
            else -> throw BimModelException("Elemento desconocido en " + path + ".")
        }
        val named = if (kind == "object") setOf("values").filter { it in item }.toSet() else emptySet()
        val opening = if (kind == "stair" && "headroomMm" in item) STAIR_OPENING_KEYS else emptySet()
        val rules = if (kind == "stair" && "autoSteps" in item) setOf("autoSteps", "restrictedUse") else emptySet()
        val outline = when {
            kind == "hole" && "outline" in item -> setOf("outline")
            kind == "roof" -> setOf(
                "outline", "holes", "parapetMm", "upstandMm", "railingMm", "maintenanceOnly", "parapetFinish",
                "falls"
            )
                .filter { it in item }.toSet()
            kind in setOf("railing", "gate", "ceiling", "tiling") -> setOf("typeId").filter { it in item }.toSet()
            kind == "column" -> setOf("footing", "typeId").filter { it in item }.toSet()
            kind == "stair" -> setOf("holeOutline", "waistMm", "startLandingMm", "typeId").filter { it in item }.toSet()
            kind == "beam" -> setOf("startTopMm", "endTopMm", "offsetMm", "typeId").filter { it in item }.toSet()
            else -> emptySet()
        }
        exactKeys(item, own + opening + rules + outline + named + setOf("kind", "id", "name", "levelId", "xMm", "yMm"), path)
        val id = BimBuildingId(string(item, "id", path))
        val name = string(item, "name", path)
        val level = BimLevelId(string(item, "levelId", path))
        val at = BimPoint2(number(item, "xMm", path), number(item, "yMm", path))
        fun value(key: String) = number(item, key, path)
        fun flag(key: String) = item[key] as? Boolean
            ?: throw BimModelException("Valor no válido en " + path + "." + key + ".")
        if (kind == "object") {
            val definition = library[string(item, "definitionId", path)]
                ?: throw BimNativeFormatException(path + " usa un objeto que no está en el proyecto.")
            return BimObject(
                id, name, level, at, value("rotationDeg"), definition,
                value("widthMm"), value("depthMm"), value("heightMm"), value("elevationMm"),
                decodeNamed(item, "values", path).toMap()
            )
        }
        return when (kind) {
            "column" -> BimColumn(
                id, name, level, at, flag("circular"), value("widthMm"), value("depthMm"), value("rotationDeg"),
                value("heightMm"), BimMaterialId(string(item, "materialId", path)),
                footing = if ("footing" in outline) string(item, "footing", path) else null,
                typeId = if ("typeId" in outline) BimSectionTypeId(string(item, "typeId", path)) else null
            )
            "roof" -> BimRoof(
                id, name, level, at, enumValue(string(item, "form", path), BimRoofForm.values(), path + ".form"),
                value("slopePercent"), value("directionDeg"), value("overhangMm"), value("baseOffsetMm"),
                value("thicknessMm"), nullableString(item["typeId"], path + ".typeId")?.let(::BimSlabTypeId),
                if ("outline" in outline) decodeRing(item["outline"], path + ".outline") else emptyList(),
                if ("holes" in outline) decodeRoofHoles(item["holes"], path + ".holes") else emptyList(),
                if ("parapetMm" in outline) value("parapetMm") else 0.0,
                if ("upstandMm" in outline) value("upstandMm") else BimRoof.DEFAULT_UPSTAND_MM,
                if ("railingMm" in outline) value("railingMm") else 0.0,
                "maintenanceOnly" in outline && flag("maintenanceOnly"),
                if ("parapetFinish" !in outline) null else {
                    val where = path + ".parapetFinish"
                    val finish = objectValue(item["parapetFinish"], where)
                    val optional = setOf("rendered").filter { it in finish }.toSet()
                    exactKeys(finish, setOf("copingWidthMm", "copingMm", "renderMm", "postSpacingMm", "postMm",
                        "bandMm") + optional, where)
                    BimParapetFinish(
                        number(finish, "copingWidthMm", where), number(finish, "copingMm", where),
                        number(finish, "renderMm", where), number(finish, "postSpacingMm", where),
                        number(finish, "postMm", where), number(finish, "bandMm", where),
                        "rendered" in optional && (finish["rendered"] as? Boolean
                            ?: throw BimNativeFormatException(where + ".rendered debe ser verdadero o falso."))
                    )
                },
                if ("falls" !in outline) null else {
                    val where = path + ".falls"
                    val falls = objectValue(item["falls"], where)
                    exactKeys(falls, setOf("slopePercent", "drainMm"), where)
                    BimRoofFalls(number(falls, "slopePercent", where), number(falls, "drainMm", where))
                }
            )
            "stair" -> BimStair(
                id, name, level, at,
                enumValue(string(item, "shape", path), BimStairShape.values(), path + ".shape"),
                value("directionDeg"), value("widthMm"), value("riseMm"), value("riserCount").toInt(),
                value("treadMm"), flag("turnsLeft"), flag("cutsSlab"),
                if (opening.isEmpty()) BimStair.DEFAULT_HEADROOM_MM else value("headroomMm"),
                if (item["holeLengthMm"] == null) null else value("holeLengthMm"),
                if (item["holeWidthMm"] == null) null else value("holeWidthMm"),
                autoSteps = rules.isNotEmpty() && flag("autoSteps"),
                restrictedUse = rules.isNotEmpty() && flag("restrictedUse"),
                holeOutline = if ("holeOutline" in outline) {
                    decodeRing(item["holeOutline"], path + ".holeOutline")
                } else emptyList(),
                waistMm = if ("waistMm" in outline) value("waistMm") else BimStair.DEFAULT_WAIST_MM,
                startLandingMm = if ("startLandingMm" in outline) value("startLandingMm") else 0.0,
                typeId = if ("typeId" in outline) BimPartTypeId(string(item, "typeId", path)) else null
            )
            "beam" -> BimBeam(
                id, name, level, at, BimPoint2(value("endXMm"), value("endYMm")), value("widthMm"),
                value("depthMm"), BimMaterialId(string(item, "materialId", path)),
                if ("startTopMm" in item) value("startTopMm") else null,
                if ("endTopMm" in item) value("endTopMm") else null,
                offsetMm = if ("offsetMm" in outline) value("offsetMm") else 0.0,
                typeId = if ("typeId" in outline) BimSectionTypeId(string(item, "typeId", path)) else null
            )
            "drainage" -> BimDrainage(
                id, name, level, at, enumValue(string(item, "part", path), BimDrainPart.values(), path + ".part"),
                value("diameterMm"), value("widthMm"), value("depthMm"),
                BimPoint2(value("endXMm"), value("endYMm")), value("slopePercent"),
                decodeRoute(item["route"], path + ".route")
            )
            "railing" -> BimRailing(
                id, name, level, at, enumValue(string(item, "type", path), BimRailingKind.values(), path + ".type"),
                BimPoint2(value("endXMm"), value("endYMm")), value("heightMm"), value("baseOffsetMm"),
                value("bottomGapMm"), value("barMm"), value("clearMm"), value("railMm"),
                nullableString(item["stairId"], path + ".stairId")?.let(::BimBuildingId),
                flag("rightSide"), value("wallGapMm"),
                typeId = if ("typeId" in outline) BimPartTypeId(string(item, "typeId", path)) else null
            )
            "gate" -> BimGate(
                id, name, level, at, BimPoint2(value("endXMm"), value("endYMm")), value("heightMm"),
                value("baseOffsetMm"), value("bottomGapMm"), value("leaves").toInt(),
                nullableNumber(item["firstLeafMm"], path + ".firstLeafMm"),
                enumValue(string(item, "infill", path), BimGateInfill.values(), path + ".infill"),
                flag("opensLeft"),
                typeId = if ("typeId" in outline) BimPartTypeId(string(item, "typeId", path)) else null
            )
            "ceiling" -> BimCeiling(
                id, name, level, at, nullableNumber(item["heightMm"], path + ".heightMm"),
                enumValue(string(item, "finish", path), BimCeilingFinish.values(), path + ".finish"),
                value("boardMm"), decodePoints(item["outline"], path + ".outline"),
                decodePoints(item["trapdoors"], path + ".trapdoors"), flag("fascia"),
                typeId = if ("typeId" in outline) BimPartTypeId(string(item, "typeId", path)) else null
            )
            "tiling" -> BimTiling(
                id, name, level, at, value("heightMm"), value("thicknessMm"),
                typeId = if ("typeId" in outline) BimPartTypeId(string(item, "typeId", path)) else null
            )
            else -> BimSlabHole(
                id, name, level, at, value("widthMm"), value("depthMm"), value("rotationDeg"),
                if (outline.isEmpty()) emptyList() else decodeRing(item["outline"], path + ".outline")
            )
        }
    }

    private fun decodeRoute(raw: Any?, path: String): List<BimPoint3> {
        val list = raw as? List<*> ?: throw BimNativeFormatException(path + " debe ser una lista.")
        return list.map { entry ->
            val point = entry as? List<*>
            if (point == null || point.size != 3) throw BimNativeFormatException(path + " debe tener ternas.")
            BimPoint3(numberValue(point[0], path), numberValue(point[1], path), numberValue(point[2], path))
        }
    }

    private fun decodeRoofHoles(raw: Any?, path: String): List<BimRoofHole> {
        val list = raw as? List<*> ?: throw BimNativeFormatException(path + " debe ser una lista.")
        return list.map { entry ->
            val item = objectValue(entry, path)
            exactKeys(item, setOf("id", "ring"), path)
            BimRoofHole(BimBuildingId(string(item, "id", path)), decodeRing(item["ring"], path + ".ring"))
        }
    }

    private fun decodeRingBeam(raw: Any?, path: String): BimRingBeam {
        val item = objectValue(raw, path)
        exactKeys(item, setOf("heightMm", "barCount", "barMm", "stirrupMm", "stirrupSpacingMm"), path)
        return BimRingBeam(
            number(item, "heightMm", path), number(item, "barCount", path).toInt(),
            number(item, "barMm", path), number(item, "stirrupMm", path), number(item, "stirrupSpacingMm", path)
        )
    }

    private fun encodeRing(ring: List<BimPoint2>) = ring.map { listOf(it.xMm, it.yMm) }

    /** Lista de puntos que puede estar vacía y no tiene que cerrar un contorno. */
    private fun decodePoints(raw: Any?, path: String): List<BimPoint2> {
        val list = raw as? List<*> ?: throw BimNativeFormatException(path + " debe ser una lista.")
        return list.map { entry ->
            val point = entry as? List<*>
            if (point == null || point.size != 2) throw BimNativeFormatException(path + " debe tener parejas.")
            BimPoint2(numberValue(point[0], path), numberValue(point[1], path))
        }
    }

    private fun decodeRing(raw: Any?, path: String): List<BimPoint2> {
        val points = raw as? List<*> ?: throw BimNativeFormatException(path + " debe ser una lista.")
        val ring = points.map { entry ->
            val pair = entry as? List<*>
            if (pair == null || pair.size != 2) throw BimNativeFormatException(path + " debe tener parejas.")
            BimPoint2(numberValue(pair[0], path), numberValue(pair[1], path))
        }
        if (BimOutlines.problem(ring) != null) throw BimNativeFormatException(path + " no es un contorno válido.")
        return ring
    }
}
