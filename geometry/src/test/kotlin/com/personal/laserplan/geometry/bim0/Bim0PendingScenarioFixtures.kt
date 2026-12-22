package com.personal.laserplan.geometry.bim0

/**
 * Input-only fixtures for BIM-0 cases whose result contracts are not yet approved.
 *
 * Coordinates and dimensions are decimal strings in millimetres. Shared vertex
 * IDs express declared connectivity; equal or nearby coordinates do not.
 * Every fixture deliberately has no expected geometry/result. These records
 * prepare repeatable inputs without inventing acceptance semantics.
 */
internal object Bim0PendingScenarioFixtures {
    val all: List<PendingScenarioFixture> = listOf(
        PendingScenarioFixture(
            id = "JOIN-01",
            family = PendingCoverageFamily.JOIN,
            readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(
                variant("L", wall("W1", "V", "A", "0", "0", "1000", "0", "100", "3000"), wall("W2", "V", "B", "0", "0", "0", "1000", "100", "3000")),
                variant("T", wall("W1", "V", "A", "0", "0", "1000", "0", "100", "3000"), wall("W2", "V", "B", "0", "0", "0", "1000", "100", "3000"), wall("W3", "V", "C", "0", "0", "-1000", "0", "100", "3000")),
                variant("CROSS", wall("W1", "V", "A", "0", "0", "1000", "0", "100", "3000"), wall("W2", "V", "B", "0", "0", "-1000", "0", "100", "3000"), wall("W3", "V", "C", "0", "0", "0", "1000", "100", "3000"), wall("W4", "V", "D", "0", "0", "0", "-1000", "100", "3000")),
                variant("OBLIQUE", wall("W1", "V", "A", "0", "0", "1000", "0", "100", "3000"), wall("W2", "V", "B", "0", "0", "707.106781", "707.106781", "100", "3000"))
            ),
            unresolvedQuestion = "Reglas geométricas y diagnósticos admitidos para encuentros L/T/cruzados/oblicuos."
        ),
        PendingScenarioFixture(
            id = "JOIN-02", family = PendingCoverageFamily.JOIN, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("FOUR_WALLS", wall("W1","V","A","0","0","1000","0","100","3000"), wall("W2","V","B","0","0","0","1000","100","3000"), wall("W3","V","C","0","0","-1000","0","100","3000"), wall("W4","V","D","0","0","0","-1000","100","3000"))),
            unresolvedQuestion = "Política para tres o más muros concurrentes y atribución de regiones."
        ),
        PendingScenarioFixture(
            id = "JOIN-03", family = PendingCoverageFamily.JOIN, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("DIFFERENT_Z", wall("W1","V","A","0","0","1000","0","100","3000", height="3000"), wall("W2","V","B","0","0","0","1000","100","2500", height="2500"))),
            unresolvedQuestion = "Límites de bandas, caras de contacto y continuidad con bases/coronaciones distintas."
        ),
        PendingScenarioFixture(
            id = "JOIN-04", family = PendingCoverageFamily.JOIN, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("LEVEL_AND_OFFSET", wall("W1","V","A","0","0","1000","0","100","3300", level="3000", offset="150", height="150"), wall("W2","V","B","0","0","0","1000","100","3150", level="3000", offset="0", height="150"))),
            unresolvedQuestion = "Composición y precedencia de elevación de nivel, baseOffset y alturas."
        ),
        PendingScenarioFixture(
            id = "JOIN-05", family = PendingCoverageFamily.JOIN, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("FREE_END", wall("W1","V1","V2","0","0","1000","0","100","3000"))),
            unresolvedQuestion = "Geometría y diagnóstico de terminaciones/extremos libres."
        ),
        PendingScenarioFixture(
            id = "JOIN-06", family = PendingCoverageFamily.JOIN, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("NEAR_BUT_DISCONNECTED", wall("W1","V1","V2","0","0","1000","0","100","3000"), wall("W2","V3","V4","1000.1","0","2000","0","100","3000"))),
            unresolvedQuestion = "Comportamiento geométrico ante proximidad sin relación topológica compartida."
        ),
        PendingScenarioFixture(
            id = "JOIN-07", family = PendingCoverageFamily.JOIN, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("ORDER_A", wall("W1","V","A","0","0","1000","0","100","3000"), wall("W2","V","B","0","0","0","1000","100","3000"), wall("W3","V","C","0","0","-1000","0","100","3000"))),
            transformations = listOf("PERMUTE_INPUT_ORDER"),
            unresolvedQuestion = "Equivalencia geométrica/semántica y estabilidad de IDs derivados bajo permutación."
        ),
        PendingScenarioFixture(
            id = "JOIN-08", family = PendingCoverageFamily.JOIN, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("ADJACENT_VERTICAL_BANDS", wall("W1","V","A","0","0","1000","0","100","1500", height="1500"), wall("W2","V","B","0","0","0","1000","100","3000", level="1500", height="1500"))),
            unresolvedQuestion = "Convención de límites Z y tratamiento de interfaces entre bandas adyacentes."
        ),
        PendingScenarioFixture(
            id = "OPN-01", family = PendingCoverageFamily.OPENING, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("OPENING_AWAY_FROM_JOIN", wall("W1","V","A","0","0","4000","0","150","3000"), wall("W2","V","B","0","0","0","4000","150","3000"))),
            openings = listOf(opening("O1","W1","2000","900","0","2100")),
            unresolvedQuestion = "Precondiciones y geometría esperada para hueco válido fuera del encuentro."
        ),
        PendingScenarioFixture(
            id = "OPN-02", family = PendingCoverageFamily.OPENING, readiness = CoverageReadiness.PENDING_CONTRACT,
            variants = listOf(variant("OPENING_AT_JOIN", wall("W1","V","A","0","0","4000","0","150","3000"), wall("W2","V","B","0","0","0","4000","150","3000"))),
            openings = listOf(opening("O1","W1","100","900","0","2100")),
            unresolvedQuestion = "Política para huecos próximos/coincidentes con el encuentro y sus contribuciones."
        ),
        PendingScenarioFixture(
            id = "OPN-03", family = PendingCoverageFamily.OPENING, readiness = CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            variants = listOf(variant("DOOR_ZERO_SILL", wall("W1","V1","V2","0","0","4000","0","150","6150", level="3000", offset="150", height="3000"))),
            openings = listOf(opening("D1","W1","1000","900","0","2100")),
            unresolvedQuestion = "Representación productiva de puerta/paso Defined(0) anclado a zBase."
        ),
        PendingScenarioFixture(
            id = "OPN-04", family = PendingCoverageFamily.OPENING, readiness = CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            variants = listOf(variant("LEGACY_WINDOW_UNSET", wall("W1","V1","V2","0","0","4000","0","150","6150", level="3000", offset="150", height="3000"))),
            openings = listOf(opening("W1-LEGACY","W1","2000","1200",null,"1200", sillState="UNSET")),
            unresolvedQuestion = "Representación/diagnóstico de ventana antigua sin alféizar; no inventar posición 3D."
        ),
        PendingScenarioFixture(
            id = "VAL-01", family = PendingCoverageFamily.VALIDATION, readiness = CoverageReadiness.PENDING_CONTRACT,
            solidInput = SolidInput("CLOSED_PRISM", "0", "0", "0", "1000", "1000", "1000"),
            unresolvedQuestion = "Predicados exactos y alcance de validez para sólido cerrado."
        ),
        PendingScenarioFixture(
            id = "VAL-02", family = PendingCoverageFamily.VALIDATION, readiness = CoverageReadiness.PENDING_CONTRACT,
            solidInput = SolidInput("OPEN_PRISM_MISSING_FACE", "0", "0", "0", "1000", "1000", "1000"),
            unresolvedQuestion = "Clasificación de sólido abierto/degenerado y diagnóstico."
        ),
        PendingScenarioFixture(
            id = "VAL-03", family = PendingCoverageFamily.VALIDATION, readiness = CoverageReadiness.PENDING_CONTRACT,
            solidInput = SolidInput("SELF_INTERSECTING_SHELL", "0", "0", "0", "1000", "1000", "1000"),
            unresolvedQuestion = "Autointersecciones admitidas, rechazo/degradación y criterios de validez."
        ),
        PendingScenarioFixture(
            id = "VAL-04", family = PendingCoverageFamily.VALIDATION, readiness = CoverageReadiness.PENDING_CONTRACT,
            solidInput = SolidInput("ZERO_OR_NON_FINITE_VOLUME", "0", "0", "0", "1000", "1000", "0"),
            unresolvedQuestion = "Volumen aplicable, finitud, positividad y magnitudes derivadas."
        ),
        PendingScenarioFixture(
            id = "VAL-05", family = PendingCoverageFamily.VALIDATION, readiness = CoverageReadiness.PENDING_CONTRACT,
            solidInput = SolidInput("DIAGNOSTIC_FALLBACK", "0", "0", "0", "1000", "1000", "1000"),
            unresolvedQuestion = "Estados del fallback y elegibilidad para cantidades/mediciones."
        ),
        PendingScenarioFixture(
            id = "VAL-06", family = PendingCoverageFamily.VALIDATION, readiness = CoverageReadiness.PENDING_CONTRACT,
            transformations = listOf("FORCE_REQUIRED_DERIVATION_FAILURE"),
            unresolvedQuestion = "Frontera transaccional, resultado parcial, retry y política de fallo."
        ),
        PendingScenarioFixture(
            id = "META-02", family = PendingCoverageFamily.METAMORPHIC, readiness = CoverageReadiness.SPECIFICATION_ONLY,
            variants = listOf(variant("ORIGIN_A", wall("W1","V1","V2","0","0","1000","0","100","3000"))),
            transformations = listOf("CHANGE_TEMPORARY_CALCULATION_ORIGIN"),
            unresolvedQuestion = "Contrato de marco local y equivalencia geométrica cuantitativa."
        ),
        PendingScenarioFixture(
            id = "META-03", family = PendingCoverageFamily.METAMORPHIC, readiness = CoverageReadiness.SPECIFICATION_ONLY,
            variants = listOf(variant("ONE_BAND", wall("W1","V1","V2","0","0","1000","0","100","3000"))),
            transformations = listOf("SUBDIVIDE_Z_BAND_EQUIVALENTLY"),
            unresolvedQuestion = "Composición de bandas y equivalencia de geometría/cantidades."
        ),
        PendingScenarioFixture(
            id = "META-04", family = PendingCoverageFamily.METAMORPHIC, readiness = CoverageReadiness.SPECIFICATION_ONLY,
            variants = listOf(variant("UNCHANGED_MODEL", wall("W1","V1","V2","0","0","1000","0","100","3000"))),
            transformations = listOf("REGENERATE_UNCHANGED_MODEL"),
            unresolvedQuestion = "Determinismo e identidad estable de derivaciones repetidas."
        ),
        PendingScenarioFixture(
            id = "META-05", family = PendingCoverageFamily.METAMORPHIC, readiness = CoverageReadiness.SPECIFICATION_ONLY,
            variants = listOf(variant("BASE_MODEL", wall("W1","V1","V2","0","0","1000","0","100","3000"))),
            transformations = listOf("ADD_DISCONNECTED_WALL"),
            unresolvedQuestion = "Límites de dependencia e invalidación ante elemento desconectado."
        ),
        PendingScenarioFixture(
            id = "META-06", family = PendingCoverageFamily.METAMORPHIC, readiness = CoverageReadiness.SPECIFICATION_ONLY,
            variants = listOf(variant("BASE_MODEL", wall("W1","V1","V2","0","0","1000","0","100","3000"))),
            transformations = listOf("CHANGE_ONE_WALL_THICKNESS"),
            unresolvedQuestion = "Grafo de dependencias y alcance de invalidación por parámetro."
        )
    )

    private fun variant(name: String, vararg walls: WallInput) =
        ScenarioVariant(name, walls.toList())

    private fun wall(
        id: String, startVertex: String, endVertex: String,
        x1: String, y1: String, x2: String, y2: String,
        thickness: String, zTop: String,
        level: String = "0", offset: String = "0", height: String = zTop
    ) = WallInput(id, startVertex, endVertex, Point2Input(x1, y1), Point2Input(x2, y2),
        thickness, level, offset, height, zTop)

    private fun opening(id: String, host: String, along: String, width: String, sill: String?, height: String, sillState: String = "DEFINED") =
        OpeningInput(id, host, along, width, sill, height, sillState)
}

internal data class PendingScenarioFixture(
    val id: String,
    val family: PendingCoverageFamily,
    val readiness: CoverageReadiness,
    val variants: List<ScenarioVariant> = emptyList(),
    val openings: List<OpeningInput> = emptyList(),
    val solidInput: SolidInput? = null,
    val transformations: List<String> = emptyList(),
    val unresolvedQuestion: String
)

internal data class ScenarioVariant(val name: String, val walls: List<WallInput>)

internal data class WallInput(
    val wallId: String,
    val startVertexId: String,
    val endVertexId: String,
    val start: Point2Input,
    val end: Point2Input,
    val thicknessMm: String,
    val levelElevationMm: String,
    val baseOffsetMm: String,
    val heightMm: String,
    val declaredZTopMm: String
)

internal data class Point2Input(val xMm: String, val yMm: String)

internal data class OpeningInput(
    val openingId: String,
    val hostWallId: String,
    val alongHostMm: String,
    val widthMm: String,
    val sillHeightMm: String?,
    val heightMm: String,
    val sillState: String
)

internal data class SolidInput(
    val shapeCase: String,
    val originXmm: String,
    val originYmm: String,
    val originZmm: String,
    val sizeXmm: String,
    val sizeYmm: String,
    val sizeZmm: String
)
