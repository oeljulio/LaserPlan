package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.Bim3WallKernel
import com.personal.laserplan.geometry.bim.Bim3WallSolidKernel
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDocumentId
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimPlanProjector

/** Versión de uno de los componentes de código que producen una derivación. */
data class BimComponentVersion(val component: String, val version: Int) {
    init {
        require(component.isNotBlank()) { "El componente no puede estar vacío." }
        require(version > 0) { "La versión debe ser positiva." }
    }
}

/**
 * Derivaciones que existen hoy en `:geometry`. Una derivación nueva añade una
 * entrada con su código estable, su ámbito, sus versiones y sus reglas de
 * entrada en [BimDerivationInputs].
 *
 * [code] forma parte del fingerprint: no se reutiliza ni se renombra.
 */
enum class BimDerivationKind(val code: String, val isLevelScoped: Boolean) {
    /** [BimPlanProjector]: planta de un nivel. */
    PLAN_PROJECTION("plan-projection", true),

    /** [Bim3WallKernel]: bandas y celdas de todos los muros. */
    WALL_BANDS("wall-bands", false),

    /** [Bim3WallSolidKernel] sobre el resultado de [WALL_BANDS]. */
    WALL_SOLIDS("wall-solids", false);

    /**
     * Versiones vigentes de todo el código que interviene. Un cambio de reglas,
     * tolerancias, configuración geométrica o versión de JTS que altere la salida
     * obliga a subir la versión del componente afectado.
     */
    fun algorithmVersions(): List<BimComponentVersion> = when (this) {
        PLAN_PROJECTION -> listOf(BimComponentVersion("plan-projector", BimPlanProjector.ALGORITHM_VERSION))
        WALL_BANDS -> listOf(BimComponentVersion("wall-kernel", Bim3WallKernel.ALGORITHM_VERSION))
        WALL_SOLIDS -> listOf(
            BimComponentVersion("wall-kernel", Bim3WallKernel.ALGORITHM_VERSION),
            BimComponentVersion("wall-solid", Bim3WallSolidKernel.ALGORITHM_VERSION)
        )
    }
}

/** Parte del documento que abarca una derivación. */
sealed interface BimDerivationScope {
    data object Document : BimDerivationScope
    data class Level(val levelId: BimLevelId) : BimDerivationScope
}

/**
 * Uso previsto del resultado. La calidad exigida para consumirlo depende de él
 * (véase [usability]).
 */
enum class BimDerivationPurpose {
    PRESENTATION,
    SPATIAL_QUERY,
    COMMAND_PRECONDITION,

    /** Declarada, no habilitada: ningún resultado es consumible para cantidades. */
    QUANTITIES
}

/**
 * Hueco estable que ocupa una derivación a lo largo de las revisiones. Dos claves
 * distintas son derivaciones independientes: ninguna transición de una afecta a
 * la otra.
 */
data class BimDerivationKey(
    val documentId: BimDocumentId,
    val kind: BimDerivationKind,
    val scope: BimDerivationScope,
    val purpose: BimDerivationPurpose
) {
    init {
        require(kind.isLevelScoped == (scope is BimDerivationScope.Level)) {
            "El ámbito $scope no corresponde a la derivación $kind."
        }
    }
}

/**
 * Identidad exacta de un cálculo: documento, finalidad, revisión de origen,
 * versiones de algoritmo, dependencias leídas y fingerprint de su contenido.
 *
 * La revisión sola no basta: recuperar una copia de seguridad puede repetir un
 * número de revisión con otro contenido.
 */
data class BimDerivationId(
    val key: BimDerivationKey,
    val sourceRevision: Long,
    val algorithmVersions: List<BimComponentVersion>,
    /** Elementos cuyo contenido lee el cálculo, en orden canónico. */
    val dependencies: List<BimElementRef>,
    val fingerprint: BimFingerprint
) {
    init {
        require(sourceRevision >= 0L) { "La revisión no puede ser negativa." }
        require(algorithmVersions.isNotEmpty()) { "Falta la versión del algoritmo." }
    }

    /**
     * Misma derivación, mismas versiones y mismas entradas, sea cual sea la
     * revisión. Es la única condición que permite reutilizar un resultado.
     */
    fun hasSameInputs(other: BimDerivationId): Boolean =
        key == other.key && algorithmVersions == other.algorithmVersions &&
            dependencies == other.dependencies && fingerprint == other.fingerprint

    companion object {
        /** Identidad de una derivación sobre un snapshot inmutable; función pura. */
        fun of(
            document: BimDocument,
            kind: BimDerivationKind,
            scope: BimDerivationScope,
            purpose: BimDerivationPurpose
        ): BimDerivationId {
            val key = BimDerivationKey(document.id, kind, scope, purpose)
            val inputs = BimDerivationInputs.of(document, kind, scope)
            return BimDerivationId(
                key, document.revision, kind.algorithmVersions(), inputs.dependencies, inputs.fingerprint
            )
        }
    }
}
