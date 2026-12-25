package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.Bim3DerivationQuality
import com.personal.laserplan.geometry.bim.Bim3DiagnosticPrism
import com.personal.laserplan.geometry.bim.Bim3KernelDiagnostic
import com.personal.laserplan.geometry.bim.Bim3WallCell
import com.personal.laserplan.geometry.bim.Bim3WallKernel
import com.personal.laserplan.geometry.bim.Bim3WallKernelResult
import com.personal.laserplan.geometry.bim.Bim3WallSolidBody
import com.personal.laserplan.geometry.bim.Bim3WallSolidKernel
import com.personal.laserplan.geometry.bim.Bim3WallSolidKernelResult
import com.personal.laserplan.geometry.bim.Bim3ZBand
import com.personal.laserplan.geometry.bim.BimDiagnostic
import com.personal.laserplan.geometry.bim.BimDiagnosticSeverity
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimPlanProjection
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter

/** Calidad de un grupo topológico, independiente de la de los demás grupos. */
data class BimGroupQuality(
    val topologyGroupId: String,
    val wallIds: List<BimWallId>,
    val quality: Bim3DerivationQuality,
    val diagnosticCodes: List<String>
)

/** Resultado de una derivación. Es inmutable y nunca se persiste. */
sealed interface BimDerivationValue {
    data class Plan(val projection: BimPlanProjection) : BimDerivationValue

    /** Derivaciones de muros: además de la calidad agregada, la de cada grupo. */
    sealed interface Walls : BimDerivationValue {
        val groups: List<BimGroupQuality>
    }

    data class WallBands(val result: Bim3WallKernelResult, override val groups: List<BimGroupQuality>) : Walls

    data class WallSolids(
        val result: Bim3WallSolidKernelResult,
        override val groups: List<BimGroupQuality>
    ) : Walls
}

/**
 * Parte de un resultado de muros que pertenece a un solo grupo. No contiene
 * medidas agregadas: las cantidades están deshabilitadas.
 */
data class BimWallGroupView(
    val group: BimGroupQuality,
    val cells: List<Pair<Bim3ZBand, Bim3WallCell>>,
    val bodies: List<Bim3WallSolidBody>,
    /** Solo en un grupo DEGRADED de bandas; capa diagnóstica. */
    val diagnosticPrisms: List<Bim3DiagnosticPrism>
)

/**
 * Consume el grupo de [wallId] según su propia calidad: el fallo de un grupo
 * independiente no lo restringe (contratos BIM-3 §6.3). Ciclo de vida, identidad
 * y finalidad se exigen igual que en [usability].
 */
fun BimDerivationState<BimDerivationValue>.groupUsability(
    expected: BimDerivationId,
    wallId: BimWallId
): BimDerivationUsability<BimWallGroupView> {
    blockedFor(expected)?.let { return BimDerivationUsability.Unavailable(it) }
    val computed = (this as BimDerivationState.Current<BimDerivationValue>).computed
    val value = computed.value
    val walls = value as? BimDerivationValue.Walls
    val group = walls?.groups?.firstOrNull { wallId in it.wallIds }
        ?: return BimDerivationUsability.Unavailable(BimDerivationUnavailability.Policy.UNKNOWN_GROUP)
    val id = group.topologyGroupId
    val view = when (walls) {
        is BimDerivationValue.WallBands -> BimWallGroupView(
            group,
            walls.result.bands.flatMap { band ->
                band.cells.filter { it.topologyGroupId == id }.map { band.interval to it }
            },
            emptyList(),
            walls.result.diagnosticPrisms.filter { it.topologyGroupId == id }
        )
        is BimDerivationValue.WallSolids -> BimWallGroupView(
            group, emptyList(), walls.result.bodies.filter { it.topologyGroupId == id }, emptyList()
        )
    }
    return consume(
        view, group.quality, key.purpose,
        computed.diagnostics.filter { diagnostic -> diagnostic.elementIds.any { BimWallId(it) in group.wallIds } }
    )
}

/**
 * Calcula una derivación sobre un snapshot. Debe ser determinista, sin efectos y
 * segura para llamarse desde varios hilos a la vez.
 */
fun interface BimDerivationEvaluator {
    fun evaluate(
        document: BimDocument,
        kind: BimDerivationKind,
        scope: BimDerivationScope
    ): BimDerivationOutcome<BimDerivationValue>
}

/** Evaluador productivo: proyector de planta y kernel de muros. */
class BimKernelDerivationEvaluator internal constructor(
    private val overlay: Bim3PlanarOverlayOperations
) : BimDerivationEvaluator {
    constructor() : this(BimPlanarOverlayAdapter)

    override fun evaluate(
        document: BimDocument,
        kind: BimDerivationKind,
        scope: BimDerivationScope
    ): BimDerivationOutcome<BimDerivationValue> = when (kind) {
        BimDerivationKind.PLAN_PROJECTION -> plan(document, scope as BimDerivationScope.Level)
        BimDerivationKind.WALL_BANDS -> bands(document)
        BimDerivationKind.WALL_SOLIDS -> solids(document)
    }

    private fun plan(
        document: BimDocument,
        scope: BimDerivationScope.Level
    ): BimDerivationOutcome<BimDerivationValue> =
        when (val outcome = BimPlanProjector.project(document, scope.levelId)) {
            is BimProjectionOutcome.Success -> BimDerivationOutcome.Computed(
                BimDerivationValue.Plan(outcome.projection), Bim3DerivationQuality.VALID
            )
            is BimProjectionOutcome.Failure -> BimDerivationOutcome.Failed(
                BimDiagnostic(
                    outcome.diagnostic.code, BimDiagnosticSeverity.ERROR,
                    outcome.diagnostic.message, outcome.diagnostic.elementIds
                )
            )
        }

    private fun bands(document: BimDocument): BimDerivationOutcome<BimDerivationValue> {
        val result = Bim3WallKernel.derive(document, overlay)
        return BimDerivationOutcome.Computed(
            BimDerivationValue.WallBands(result, planarGroups(document, result)),
            result.quality,
            result.diagnostics.map(::diagnostic)
        )
    }

    private fun solids(document: BimDocument): BimDerivationOutcome<BimDerivationValue> {
        val planar = Bim3WallKernel.derive(document, overlay)
        val result = Bim3WallSolidKernel.derive(planar)
        val bodies = result.bodies.groupBy { it.topologyGroupId }
        val groups = planarGroups(document, planar).map { group ->
            val walls = group.wallIds.map { it.value }.toSet()
            val qualities = bodies[group.topologyGroupId].orEmpty().map { it.quality } + group.quality
            val codes = group.diagnosticCodes + result.diagnostics
                .filter { diagnostic -> diagnostic.elementIds.any { it in walls } }
                .map { it.code }
            group.copy(quality = qualities.maxBy { it.ordinal }, diagnosticCodes = codes.distinct().sorted())
        }
        // Un fallo no atribuible a ningún grupo restringe a todos.
        val attributed = groups.maxOfOrNull { it.quality.ordinal } ?: 0
        return BimDerivationOutcome.Computed(
            BimDerivationValue.WallSolids(
                result,
                if (result.quality.ordinal > attributed) groups.map { it.copy(quality = result.quality) }
                else groups
            ),
            result.quality,
            (planar.diagnostics + result.diagnostics).map(::diagnostic)
        )
    }

    private fun planarGroups(document: BimDocument, result: Bim3WallKernelResult): List<BimGroupQuality> {
        val walls = Bim3WallKernel.topologyGroups(document.walls()).entries.groupBy({ it.value }, { it.key })
        return result.groupQualities.map { group ->
            BimGroupQuality(
                group.topologyGroupId,
                walls.getValue(group.topologyGroupId).sortedBy { it.value },
                group.quality,
                group.diagnosticCodes
            )
        }
    }

    private fun diagnostic(source: Bim3KernelDiagnostic) =
        BimDiagnostic(source.code, BimDiagnosticSeverity.WARNING, source.message, source.elementIds)
}
