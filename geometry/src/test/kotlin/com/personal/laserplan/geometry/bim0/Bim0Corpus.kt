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
            expectedDisposition = ExpectedDisposition.REQUIRES_CATEGORY_CONTRACT,
            rationale = "Coordinates are individually inside the local envelope; the combined span is deliberately evaluated separately from coordinate validity."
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
