package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.Bim3DerivationQuality
import com.personal.laserplan.geometry.bim.BimDiagnostic

/**
 * Salida de un cálculo. Un fallo no tiene calidad: no hay resultado publicable.
 * El valor debe ser inmutable.
 */
sealed interface BimDerivationOutcome<out T> {
    data class Computed<out T>(
        val value: T,
        val quality: Bim3DerivationQuality,
        val diagnostics: List<BimDiagnostic> = emptyList()
    ) : BimDerivationOutcome<T>

    data class Failed(val diagnostic: BimDiagnostic) : BimDerivationOutcome<Nothing>
}

/** Respuesta de un cálculo, etiquetada con la identidad que se le pidió. */
data class BimDerivationResult<out T>(val id: BimDerivationId, val outcome: BimDerivationOutcome<T>)

/**
 * Ciclo de vida de una derivación en su hueco ([BimDerivationKey]). Es un eje
 * distinto de la calidad geométrica: solo [Current] tiene
 * [Bim3DerivationQuality].
 */
sealed interface BimDerivationState<out T> {
    val key: BimDerivationKey

    /** Revisión del documento más reciente que este hueco ha observado. */
    val revision: Long

    /** NOT_REQUESTED. */
    data class NotRequested(
        override val key: BimDerivationKey,
        override val revision: Long
    ) : BimDerivationState<Nothing>

    /** PENDING: se espera el resultado de [id]; nada consumible. */
    data class Pending(val id: BimDerivationId) : BimDerivationState<Nothing> {
        override val key get() = id.key
        override val revision get() = id.sourceRevision
    }

    /**
     * CURRENT. [id] es la identidad vigente y [computedId] la del cálculo que
     * produjo el valor. Difieren solo en la revisión cuando el resultado se ha
     * reutilizado: el valor conserva la procedencia de [computedId], incluidos sus
     * campos de revisión y sus IDs topológicos.
     */
    data class Current<out T>(
        val id: BimDerivationId,
        val computedId: BimDerivationId,
        val computed: BimDerivationOutcome.Computed<T>
    ) : BimDerivationState<T> {
        init { require(id.hasSameInputs(computedId)) { "Un resultado solo se reutiliza con entradas idénticas." } }
        override val key get() = id.key
        override val revision get() = id.sourceRevision
    }

    /** STALE: lo último pedido corresponde a otras entradas o revisión; no expone valor. */
    data class Stale(
        override val key: BimDerivationKey,
        override val revision: Long,
        val previousId: BimDerivationId
    ) : BimDerivationState<Nothing>

    /** FAILED: el cálculo de [id] terminó sin resultado. */
    data class Failed(val id: BimDerivationId, val diagnostic: BimDiagnostic) : BimDerivationState<Nothing> {
        override val key get() = id.key
        override val revision get() = id.sourceRevision
    }
}

/** Qué se hizo con una respuesta asíncrona. Salvo [ACCEPTED], el estado no cambia. */
enum class BimDerivationDisposition {
    ACCEPTED,
    /** Repetición de una respuesta ya incorporada. */
    DUPLICATE,
    /**
     * Misma identidad con otro desenlace, calidad o códigos de diagnóstico: el
     * cálculo no es determinista o la identidad está incompleta. Se conserva la
     * primera respuesta y el llamador debe diagnosticarlo.
     */
    CONFLICT,
    /** Corresponde a otra revisión, fingerprint o versión. */
    DISCARDED_OBSOLETE,
    DISCARDED_NOT_REQUESTED,
    /** Pertenece a otra derivación. */
    DISCARDED_OTHER_SLOT,
    /** El cálculo se canceló; nada se incorpora. */
    CANCELLED
}

/** Estado resultante de ofrecer una respuesta. */
data class BimDerivationTransition<out T>(
    val state: BimDerivationState<T>,
    val disposition: BimDerivationDisposition
)

/**
 * Transiciones puras del ciclo de vida. No guardan estado, no lanzan cálculos ni
 * publican nada: quien coordine debe aplicarlas sobre el estado vigente con una
 * comparación atómica.
 */
object BimDerivationRules {
    /**
     * Solicita el cálculo de [id]. No hace nada si la petición es de una revisión
     * anterior, si ya está pendiente o si el resultado vigente tiene las mismas
     * entradas (en ese caso, a lo sumo lo lleva a la revisión nueva).
     */
    fun <T> request(state: BimDerivationState<T>, id: BimDerivationId): BimDerivationState<T> {
        require(state.key == id.key) { "La identidad pertenece a otra derivación." }
        if (id.sourceRevision < state.revision) return state
        return when (state) {
            is BimDerivationState.Current ->
                if (state.id.hasSameInputs(id)) state.copy(id = id) else BimDerivationState.Pending(id)
            else -> BimDerivationState.Pending(id)
        }
    }

    /**
     * Observa la publicación de una revisión; [published] es la identidad de este
     * hueco en el documento nuevo. Un resultado vigente se conserva solo con
     * entradas idénticas. Lo pendiente o fallido pasa a STALE aunque las entradas
     * coincidan, porque una respuesta solo se admite con la revisión exacta.
     *
     * Una revisión anterior a la observada se ignora. Si el documento se recarga o
     * sustituye, los estados se descartan y se crean de nuevo.
     */
    fun <T> published(state: BimDerivationState<T>, published: BimDerivationId): BimDerivationState<T> {
        require(state.key == published.key) { "La identidad pertenece a otra derivación." }
        val revision = published.sourceRevision
        if (revision < state.revision) return state
        return when (state) {
            is BimDerivationState.NotRequested -> state.copy(revision = revision)
            is BimDerivationState.Stale -> state.copy(revision = revision)
            is BimDerivationState.Current ->
                if (state.id.hasSameInputs(published)) state.copy(id = published)
                else BimDerivationState.Stale(state.key, revision, state.id)
            is BimDerivationState.Pending ->
                if (state.id == published) state else BimDerivationState.Stale(state.key, revision, state.id)
            is BimDerivationState.Failed ->
                if (state.id == published) state else BimDerivationState.Stale(state.key, revision, state.id)
        }
    }

    /**
     * Ofrece una respuesta. Solo se incorpora si el hueco espera exactamente esa
     * identidad. Reintentar tras un fallo exige volver a llamar a [request].
     */
    fun <T> complete(
        state: BimDerivationState<T>,
        result: BimDerivationResult<T>
    ): BimDerivationTransition<T> {
        fun unchanged(disposition: BimDerivationDisposition) = BimDerivationTransition(state, disposition)
        if (result.id.key != state.key) return unchanged(BimDerivationDisposition.DISCARDED_OTHER_SLOT)
        val outcome = result.outcome
        return when (state) {
            is BimDerivationState.NotRequested -> unchanged(BimDerivationDisposition.DISCARDED_NOT_REQUESTED)
            is BimDerivationState.Stale -> unchanged(BimDerivationDisposition.DISCARDED_OBSOLETE)
            is BimDerivationState.Pending ->
                if (result.id != state.id) unchanged(BimDerivationDisposition.DISCARDED_OBSOLETE)
                else BimDerivationTransition(
                    when (outcome) {
                        is BimDerivationOutcome.Computed -> BimDerivationState.Current(state.id, state.id, outcome)
                        is BimDerivationOutcome.Failed -> BimDerivationState.Failed(state.id, outcome.diagnostic)
                    },
                    BimDerivationDisposition.ACCEPTED
                )
            is BimDerivationState.Current -> when {
                result.id != state.computedId && result.id != state.id ->
                    unchanged(BimDerivationDisposition.DISCARDED_OBSOLETE)
                outcome is BimDerivationOutcome.Computed && outcome.quality == state.computed.quality &&
                    codes(outcome.diagnostics) == codes(state.computed.diagnostics) ->
                    unchanged(BimDerivationDisposition.DUPLICATE)
                else -> unchanged(BimDerivationDisposition.CONFLICT)
            }
            is BimDerivationState.Failed -> when {
                result.id != state.id -> unchanged(BimDerivationDisposition.DISCARDED_OBSOLETE)
                outcome is BimDerivationOutcome.Failed && outcome.diagnostic.code == state.diagnostic.code ->
                    unchanged(BimDerivationDisposition.DUPLICATE)
                else -> unchanged(BimDerivationDisposition.CONFLICT)
            }
        }
    }

    private fun codes(diagnostics: List<BimDiagnostic>): List<String> = diagnostics.map { it.code }.sorted()
}

/**
 * Por qué un resultado no puede consumirse. Cada eje tiene su enum: la falta de
 * un resultado vigente, su calidad geométrica y la política de consumo no son
 * equivalentes (G0.4).
 */
sealed interface BimDerivationUnavailability {
    /** No hay resultado vigente. */
    enum class Lifecycle : BimDerivationUnavailability { NOT_REQUESTED, PENDING, STALE, FAILED }

    /** Hay resultado CURRENT, pero su calidad no basta. */
    enum class Quality : BimDerivationUnavailability { INVALID, DEGRADED }

    /** Hay resultado CURRENT, pero este consumo no está permitido. */
    enum class Policy : BimDerivationUnavailability {
        /** Vigente para otra identidad que la que exige el consumidor. */
        IDENTITY_MISMATCH,
        PURPOSE_NOT_ENABLED,
        /** El muro pedido no pertenece a ningún grupo del resultado. */
        UNKNOWN_GROUP
    }
}

/** Lo que un consumidor puede hacer con un estado. */
sealed interface BimDerivationUsability<out T> {
    data class Usable<out T>(val value: T) : BimDerivationUsability<T>

    /** Geometría DEGRADED: solo se muestra, diferenciada como diagnóstico. */
    data class DiagnosticOnly<out T>(
        val value: T,
        val diagnostics: List<BimDiagnostic>
    ) : BimDerivationUsability<T>

    data class Unavailable(val reason: BimDerivationUnavailability) : BimDerivationUsability<Nothing>
}

/**
 * Motivo por el que un estado no puede consumirse antes de mirar la calidad:
 * ciclo de vida, identidad y finalidad, en ese orden; null si ninguno lo impide.
 */
internal fun BimDerivationState<*>.blockedFor(expected: BimDerivationId): BimDerivationUnavailability? =
    when (this) {
        is BimDerivationState.NotRequested -> BimDerivationUnavailability.Lifecycle.NOT_REQUESTED
        is BimDerivationState.Pending -> BimDerivationUnavailability.Lifecycle.PENDING
        is BimDerivationState.Stale -> BimDerivationUnavailability.Lifecycle.STALE
        is BimDerivationState.Failed -> BimDerivationUnavailability.Lifecycle.FAILED
        is BimDerivationState.Current -> when {
            id != expected -> BimDerivationUnavailability.Policy.IDENTITY_MISMATCH
            key.purpose == BimDerivationPurpose.QUANTITIES ->
                BimDerivationUnavailability.Policy.PURPOSE_NOT_ENABLED
            else -> null
        }
    }

/** Política de calidad por finalidad, común al resultado completo y a un grupo. */
internal fun <T> consume(
    value: T,
    quality: Bim3DerivationQuality,
    purpose: BimDerivationPurpose,
    diagnostics: List<BimDiagnostic>
): BimDerivationUsability<T> = when {
    quality == Bim3DerivationQuality.VALID -> BimDerivationUsability.Usable(value)
    quality == Bim3DerivationQuality.INVALID ->
        BimDerivationUsability.Unavailable(BimDerivationUnavailability.Quality.INVALID)
    purpose == BimDerivationPurpose.PRESENTATION -> BimDerivationUsability.DiagnosticOnly(value, diagnostics)
    else -> BimDerivationUsability.Unavailable(BimDerivationUnavailability.Quality.DEGRADED)
}

/**
 * Aplica ciclo de vida, identidad, finalidad y calidad. [expected] es la
 * identidad de esta derivación en el snapshot que se está consumiendo.
 *
 * La calidad es la agregada del resultado completo. Para consumir solo el grupo
 * de un muro, [groupUsability].
 */
fun <T> BimDerivationState<T>.usability(expected: BimDerivationId): BimDerivationUsability<T> {
    blockedFor(expected)?.let { return BimDerivationUsability.Unavailable(it) }
    val current = this as BimDerivationState.Current<T>
    return consume(current.computed.value, current.computed.quality, key.purpose, current.computed.diagnostics)
}
