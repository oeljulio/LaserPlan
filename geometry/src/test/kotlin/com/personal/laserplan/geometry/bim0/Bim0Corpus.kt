package com.personal.laserplan.geometry.bim0

/**
 * Versioned, test-only BIM-0 corpus descriptors.
 *
 * These fixtures are inputs and independent expectations, not production
 * geometry APIs and not evidence that the current geometry engine conforms.
 * All dimensional values are decimal strings in millimetres so fixture
 * boundaries are not rounded while being declared.
 */
internal object Bim0Corpus {
    const val SCHEMA_VERSION: Int = 1

    val fixtures: List<Bim0Fixture> = listOf(
        Bim0Fixture(
            id = "NUM-01",
            family = FixtureFamily.NUMERIC,
            operation = "input-validation",
            scalarInputs = listOf("NaN", "+Infinity", "-Infinity"),
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "Non-finite input must be rejected explicitly."
        ),
        Bim0Fixture(
            id = "NUM-02",
            family = FixtureFamily.NUMERIC,
            operation = "derived-value-validation",
            scalarInputs = listOf("1.0E308", "1.0E308"),
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "A non-finite derived result must not be accepted."
        ),
        Bim0Fixture(
            id = "NUM-03",
            family = FixtureFamily.NUMERIC,
            operation = "large-coordinate-small-detail",
            points = listOf(
                FixturePoint3Mm("1999998", "0", "0"),
                FixturePoint3Mm("1999999", "0", "0"),
                FixturePoint3Mm("1999999", "1", "0"),
                FixturePoint3Mm("1999998", "1", "0")
            ),
            expectedSpanXmm = "1",
            expectedSpanYmm = "1",
            expectedSpanZmm = "0",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "A 1 mm detail close to the positive local-coordinate boundary."
        ),
        Bim0Fixture(
            id = "NUM-04",
            family = FixtureFamily.NUMERIC,
            operation = "scale-sweep",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("10", "0", "0"),
                FixturePoint3Mm("10", "5", "0"),
                FixturePoint3Mm("0", "5", "0")
            ),
            scaleFactors = listOf("0.1", "1", "1000"),
            expectedSpanXmm = "10",
            expectedSpanYmm = "5",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Analytically equivalent rectangles at small, unit and large scales."
        ),
        Bim0Fixture(
            id = "NUM-05",
            family = FixtureFamily.NUMERIC,
            operation = "minimum-feature-threshold-sweep",
            scalarInputs = listOf("0.999999", "1", "1.000001"),
            expectedDisposition = ExpectedDisposition.REQUIRES_CATEGORY_CONTRACT,
            rationale = "Values around the 1 mm target require an explicit operation/category support contract."
        ),
        Bim0Fixture(
            id = "NUM-06",
            family = FixtureFamily.NUMERIC,
            operation = "input-permutation",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("10", "0", "0"),
                FixturePoint3Mm("10", "5", "0"),
                FixturePoint3Mm("0", "5", "0")
            ),
            expectedSpanXmm = "10",
            expectedSpanYmm = "5",
            expectedSpanZmm = "0",
            pointOrderVariants = listOf(
                listOf(0, 1, 2, 3),
                listOf(2, 1, 0, 3),
                listOf(3, 2, 1, 0)
            ),
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Explicit vertex-order permutations must preserve the analytical bounds."
        ),
        Bim0Fixture(
            id = "NUM-07",
            family = FixtureFamily.NUMERIC,
            operation = "presentation-rounding",
            scalarInputs = listOf("0.1", "0.14", "0.15"),
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Presentation rounding must not rewrite stored decimal input."
        ),
        Bim0Fixture(
            id = "DOM-01",
            family = FixtureFamily.DOMAIN,
            operation = "horizontal-project-extent",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("2000000", "2000000", "0")
            ),
            expectedSpanXmm = "2000000",
            expectedSpanYmm = "2000000",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive maximum horizontal extent on both axes."
        ),
        Bim0Fixture(
            id = "DOM-02A",
            family = FixtureFamily.DOMAIN,
            operation = "negative-local-coordinate-boundary",
            points = listOf(FixturePoint3Mm("-2000000", "-2000000", "0")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive negative local X/Y coordinate boundaries; does not imply a 4 km project extent."
        ),
        Bim0Fixture(
            id = "DOM-02B",
            family = FixtureFamily.DOMAIN,
            operation = "positive-local-coordinate-boundary",
            points = listOf(FixturePoint3Mm("2000000", "2000000", "0")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive positive local X/Y coordinate boundaries; project extent is tested independently."
        ),
        Bim0Fixture(
            id = "DOM-03",
            family = FixtureFamily.DOMAIN,
            operation = "elevation-boundary",
            points = listOf(
                FixturePoint3Mm("0", "0", "-100000"),
                FixturePoint3Mm("0", "0", "500000")
            ),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "600000",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive lower and upper Z boundaries."
        ),
        Bim0Fixture(
            id = "DOM-04",
            family = FixtureFamily.DOMAIN,
            operation = "vertical-project-extent",
            points = listOf(
                FixturePoint3Mm("0", "0", "-100000"),
                FixturePoint3Mm("0", "0", "500000")
            ),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "600000",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive maximum vertical project extent."
        ),
        Bim0Fixture(
            id = "DOM-05",
            family = FixtureFamily.DOMAIN,
            operation = "minimum-positive-dimension",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.REQUIRES_OPERATION_SUPPORT,
            rationale = "A 1 mm feature is accepted only by operations/categories declaring support."
        ),
        Bim0Fixture(
            id = "DOM-06",
            family = FixtureFamily.DOMAIN,
            operation = "sub-minimum-dimension",
            minimumFeatureMm = "0.9",
            expectedDisposition = ExpectedDisposition.DIAGNOSTIC_REQUIRED,
            rationale = "A feature below the 1 mm product target must not collapse silently."
        ),
        Bim0Fixture(
            id = "DOM-07",
            family = FixtureFamily.DOMAIN,
            operation = "minimum-feature-at-coordinate-boundary",
            points = listOf(
                FixturePoint3Mm("1999999", "1999999", "0"),
                FixturePoint3Mm("2000000", "1999999", "0"),
                FixturePoint3Mm("2000000", "2000000", "0"),
                FixturePoint3Mm("1999999", "2000000", "0")
            ),
            expectedSpanXmm = "1",
            expectedSpanYmm = "1",
            expectedSpanZmm = "0",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.REQUIRES_OPERATION_SUPPORT,
            rationale = "A 1 mm feature at the positive X/Y coordinate boundary."
        ),
        Bim0Fixture(
            id = "DOM-08",
            family = FixtureFamily.DOMAIN,
            operation = "manual-input-resolution",
            scalarInputs = listOf("1", "0.1"),
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "The normal 1 mm increment does not round an explicit 0.1 mm value."
        ),
        Bim0Fixture(
            id = "DOM-09",
            family = FixtureFamily.DOMAIN,
            operation = "imported-or-ble-resolution-known",
            scalarInputs = listOf("12.34", "0.1"),
            sourceResolutionMm = "0.1",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Preserve the supplied value and declared source resolution."
        ),
        Bim0Fixture(
            id = "DOM-10",
            family = FixtureFamily.DOMAIN,
            operation = "imported-or-ble-resolution-unknown",
            scalarInputs = listOf("12.34"),
            sourceResolutionMm = null,
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Preserve the value without inventing unknown source resolution or accuracy."
        ),
        Bim0Fixture(
            id = "DOM-11",
            family = FixtureFamily.DOMAIN,
            operation = "outside-approved-domain",
            points = listOf(FixturePoint3Mm("2000000.1", "0", "0")),
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "Out-of-domain coordinates are rejected without clipping."
        ),
        Bim0Fixture(
            id = "DOM-14",
            family = FixtureFamily.DOMAIN,
            operation = "negative-local-coordinate-outside-domain",
            points = listOf(FixturePoint3Mm("-2000000.1", "0", "0")),
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "A negative local coordinate immediately outside the approved boundary is rejected without clipping."
        ),
        Bim0Fixture(
            id = "DOM-15",
            family = FixtureFamily.DOMAIN,
            operation = "horizontal-project-extent-outside-domain",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("2000000.1", "0", "0")
            ),
            expectedSpanXmm = "2000000.1",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "Project extent is tested independently from local coordinate position."
        ),
        Bim0Fixture(
            id = "DOM-16A",
            family = FixtureFamily.DOMAIN,
            operation = "lower-elevation-outside-domain",
            points = listOf(FixturePoint3Mm("0", "0", "-100000.1")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "A Z coordinate immediately below the approved lower boundary is rejected."
        ),
        Bim0Fixture(
            id = "DOM-16B",
            family = FixtureFamily.DOMAIN,
            operation = "upper-elevation-outside-domain",
            points = listOf(FixturePoint3Mm("0", "0", "500000.1")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "A Z coordinate immediately above the approved upper boundary is rejected."
        ),
        Bim0Fixture(
            id = "DOM-17",
            family = FixtureFamily.DOMAIN,
            operation = "positive-and-negative-local-coordinate-inside-boundary",
            points = listOf(
                FixturePoint3Mm("1999999.9", "0", "0"),
                FixturePoint3Mm("-1999999.9", "0", "0")
            ),
            expectedSpanXmm = "3999999.8",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "Both coordinates are individually inside the local envelope, but their combined project span exceeds the approved 2,000,000 mm extent and must be rejected."
        ),
        Bim0Fixture(
            id = "DOM-18",
            family = FixtureFamily.DOMAIN,
            operation = "negative-local-y-coordinate-outside-boundary",
            points = listOf(FixturePoint3Mm("0", "-2000000.1", "0")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "The negative Y coordinate immediately outside the approved local envelope is rejected without clipping."
        ),
        Bim0Fixture(
            id = "DOM-19",
            family = FixtureFamily.DOMAIN,
            operation = "horizontal-y-project-extent-outside-domain",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("0", "2000000.1", "0")
            ),
            expectedSpanXmm = "0",
            expectedSpanYmm = "2000000.1",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "The Y project extent is rejected independently of X extent and local coordinate bounds."
        ),
        Bim0Fixture(
            id = "DOM-20",
            family = FixtureFamily.DOMAIN,
            operation = "translated-horizontal-project-extent-at-boundary",
            points = listOf(
                FixturePoint3Mm("-2000000", "-1000000", "0"),
                FixturePoint3Mm("0", "1000000", "0")
            ),
            expectedSpanXmm = "2000000",
            expectedSpanYmm = "2000000",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "A maximum-size project may be translated within the local coordinate envelope; position and project extent are separate constraints."
        ),
        Bim0Fixture(
            id = "DOM-12",
            family = FixtureFamily.DOMAIN,
            operation = "boundary-coordinate-and-minimum-feature",
            points = listOf(
                FixturePoint3Mm("-2000000", "0", "-100000"),
                FixturePoint3Mm("-1999999", "0", "-100000"),
                FixturePoint3Mm("-1999999", "1", "-100000"),
                FixturePoint3Mm("-2000000", "1", "-100000")
            ),
            expectedSpanXmm = "1",
            expectedSpanYmm = "1",
            expectedSpanZmm = "0",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.REQUIRES_OPERATION_SUPPORT,
            rationale = "Combines an extreme coordinate with a 1 mm feature."
        ),
        Bim0Fixture(
            id = "DOM-13",
            family = FixtureFamily.DOMAIN,
            operation = "category-specific-dimension-range",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.REQUIRES_CATEGORY_CONTRACT,
            rationale = "Category maxima and support declarations must not be inferred from the global envelope."
        ),
        Bim0Fixture(
            id = "META-01",
            family = FixtureFamily.METAMORPHIC,
            operation = "global-translation",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("10", "0", "0"),
                FixturePoint3Mm("10", "5", "2"),
                FixturePoint3Mm("0", "5", "2")
            ),
            expectedSpanXmm = "10",
            expectedSpanYmm = "5",
            expectedSpanZmm = "2",
            translationMm = FixtureTranslationMm("1000000", "-1000000", "100000"),
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Translation preserves local dimensions and relative geometry."
        )
    )

    /**
     * Coverage inventory for scenarios whose production oracle is not yet approved.
     * These entries describe required future acceptance cases; they are not executable
     * geometry expectations and must not be interpreted as engine conformance.
     */
    val pendingCoverage: List<PendingCoverageCase> = listOf(
        PendingCoverageCase("JOIN-01", PendingCoverageFamily.JOIN, "L-shaped wall intersection", "Resolve the shared physical junction without duplicate coincident wall volume.", "G0.2 banded encounter construction and validation sequence.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-02", PendingCoverageFamily.JOIN, "T-shaped wall intersection", "Preserve the actual junction connectivity and participating wall identities.", "G0.2 encounter semantics and junction ownership.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-03", PendingCoverageFamily.JOIN, "Cross-shaped wall intersection", "Represent one physical junction while retaining exact contributor attribution.", "G0.2 region construction and G0.3 boundary attribution representation.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-04", PendingCoverageFamily.JOIN, "Oblique wall intersection", "Resolve non-orthogonal connected walls without silently changing their input geometry.", "G0.2 oblique profile and intersection rules.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-05", PendingCoverageFamily.JOIN, "Three or more walls at one junction", "Retain the exact set of walls contributing to each resulting region.", "G0.2 multiway junction semantics; G0.3 representation of contributor sets.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-06", PendingCoverageFamily.JOIN, "Different wall heights and thicknesses", "Resolve only the geometrically active portions in each vertical band.", "G0.2 band partitioning and active-profile rules.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-07", PendingCoverageFamily.JOIN, "Different wall base elevations and offsets", "Use actual wall bases and crowns, including elevation and baseOffsetMm.", "G0.2 vertical-band inputs and boundary semantics.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-08", PendingCoverageFamily.JOIN, "Nearby walls without a shared topological vertex", "Do not infer a connected junction from proximity alone.", "G0.2 connectivity preconditions and diagnostic policy.", CoverageReadiness.PENDING_CONTRACT),

        PendingCoverageCase("SRC-01", PendingCoverageFamily.SOURCE, "Single-wall contribution to a derived region", "Record the exact wallId contributor set for the region.", "G0.3 approved attribution invariant; representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("SRC-02", PendingCoverageFamily.SOURCE, "Region contributed by multiple walls", "Record all and only the wallIds that physically contribute.", "G0.3 approved attribution invariant; representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("SRC-03", PendingCoverageFamily.SOURCE, "One wall contributing to multiple derived regions", "Preserve the wall identity across its derived regions without duplicating the BIM element.", "G0.3 approved attribution invariant; representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("SRC-04", PendingCoverageFamily.SOURCE, "Shared region boundary between contributors", "Keep physical partitioning single while defining boundary attribution explicitly.", "G0.3 shared-boundary attribution policy is pending.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("SRC-05", PendingCoverageFamily.SOURCE, "Contributor attribution after input reordering", "Contributor identity and membership must not depend on input iteration order.", "G0.3 representation and determinism contract.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),

        PendingCoverageCase("OPN-01", PendingCoverageFamily.OPENING, "Door and passage vertical placement", "Measure sill height from the actual host base zBase; door and passage sill is Defined(0).", "D4 vertical anchor is approved; encounter clipping and partition rules remain pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("OPN-02", PendingCoverageFamily.OPENING, "Window with explicit sill height", "Measure the explicit sill height from the actual host base zBase.", "D4 vertical anchor is approved; encounter clipping and partition rules remain pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("OPN-03", PendingCoverageFamily.OPENING, "Opening hosted by an elevated or offset wall", "Include host elevation and baseOffsetMm when deriving the real host base.", "D4 vertical anchor is approved; boundary and band interaction rules remain pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("OPN-04", PendingCoverageFamily.OPENING, "Opening near or coincident with a wall junction", "Preserve explicit opening dimensions and report unresolved conflicts without silent geometry changes.", "G0.2 encounter semantics and G0.4 diagnostic/transaction contracts.", CoverageReadiness.PENDING_CONTRACT),

        PendingCoverageCase("VAL-01", PendingCoverageFamily.VALIDATION, "Closed and connected derived boundary", "Validate closure and connectivity where required by the derived geometry type.", "G0.4 validation scope and type-specific preconditions.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-02", PendingCoverageFamily.VALIDATION, "Degenerate edge or face", "Detect and classify non-degenerate geometry violations.", "G0.4 geometric validity predicates and diagnostics.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-03", PendingCoverageFamily.VALIDATION, "Self-intersection and boundary orientation", "Detect invalid intersections and inconsistent boundary orientation where applicable.", "G0.4 validation predicates and diagnostic taxonomy.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-04", PendingCoverageFamily.VALIDATION, "Finite positive solid volume", "Reject non-finite or non-positive volume when a solid is required.", "G0.4 solid validity scope and numerical policy.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-05", PendingCoverageFamily.VALIDATION, "Invalid interface or contributor provenance", "Detect inconsistent interfaces and provenance without rewriting source BIM elements.", "G0.3 attribution representation and G0.4 validation rules.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-06", PendingCoverageFamily.VALIDATION, "Failure during derived-geometry publication", "A failed operation must not publish partial derived state or mutate source geometry.", "G0.4 transaction boundary and command precondition policy.", CoverageReadiness.PENDING_CONTRACT),

        PendingCoverageCase("META-02", PendingCoverageFamily.METAMORPHIC, "Input point permutation", "Equivalent point orderings should preserve the same geometric result and diagnostics.", "Specification only; production equivalence oracle awaits G0.2/G0.4 contracts.", CoverageReadiness.SPECIFICATION_ONLY),
        PendingCoverageCase("META-03", PendingCoverageFamily.METAMORPHIC, "Equivalent wall input ordering", "Permuting independent wall inputs should not alter derived geometry or contributor sets.", "Specification only; G0.2/G0.3 determinism contracts remain incomplete.", CoverageReadiness.SPECIFICATION_ONLY),
        PendingCoverageCase("META-04", PendingCoverageFamily.METAMORPHIC, "Rigid translation within the approved envelope", "Translation should preserve relative geometry and contributor identity while remaining in-domain.", "Specification only; requires geometric and provenance oracles beyond META-01 span checks.", CoverageReadiness.SPECIFICATION_ONLY),
        PendingCoverageCase("META-05", PendingCoverageFamily.METAMORPHIC, "Vertical translation of host and hosted opening", "Translating host and opening together should preserve their relative vertical placement.", "Specification only; D4 anchor is approved but full derived-geometry oracle is pending.", CoverageReadiness.SPECIFICATION_ONLY),
        PendingCoverageCase("META-06", PendingCoverageFamily.METAMORPHIC, "Uniform scale where category support is declared", "Supported scaling should preserve the declared geometric relationships without assuming universal 1 mm support.", "Specification only; requires category-specific support and tolerance contracts.", CoverageReadiness.SPECIFICATION_ONLY)
    )
}

/** A stable, versioned test case from the BIM-0 acceptance corpus. */
internal data class Bim0Fixture(
    val id: String,
    val family: FixtureFamily,
    val operation: String,
    val points: List<FixturePoint3Mm> = emptyList(),
    val scalarInputs: List<String> = emptyList(),
    val scaleFactors: List<String> = emptyList(),
    val pointOrderVariants: List<List<Int>> = emptyList(),
    val expectedSpanXmm: String? = null,
    val expectedSpanYmm: String? = null,
    val expectedSpanZmm: String? = null,
    val minimumFeatureMm: String? = null,
    val sourceResolutionMm: String? = null,
    val translationMm: FixtureTranslationMm? = null,
    val expectedDisposition: ExpectedDisposition,
    val rationale: String,
    val schemaVersion: Int = Bim0Corpus.SCHEMA_VERSION
)

/** Decimal coordinates are strings to preserve exact fixture declarations. */
internal data class FixturePoint3Mm(
    val xMm: String,
    val yMm: String,
    val zMm: String
)

/** A metamorphic translation in millimetres. */
internal data class FixtureTranslationMm(
    val xMm: String,
    val yMm: String,
    val zMm: String
)

/** Broad acceptance-corpus family used to organize test fixtures. */
internal enum class FixtureFamily {
    NUMERIC,
    DOMAIN,
    METAMORPHIC
}

/** Expected classification declared by the fixture specification. */
internal enum class ExpectedDisposition {
    ACCEPT,
    REJECT,
    DIAGNOSTIC_REQUIRED,
    REQUIRES_OPERATION_SUPPORT,
    REQUIRES_CATEGORY_CONTRACT
}

/** Declarative coverage entry awaiting its production oracle or representation contract. */
internal data class PendingCoverageCase(
    val id: String,
    val family: PendingCoverageFamily,
    val scenario: String,
    val requiredInvariant: String,
    val blockingContract: String,
    val readiness: CoverageReadiness
)

/** Pending BIM-0 coverage families, kept separate from executable fixture families. */
internal enum class PendingCoverageFamily {
    JOIN,
    SOURCE,
    OPENING,
    VALIDATION,
    METAMORPHIC
}

/** Explicitly distinguishes approved requirements from unresolved specifications. */
internal enum class CoverageReadiness {
    PENDING_CONTRACT,
    APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
    SPECIFICATION_ONLY
}
