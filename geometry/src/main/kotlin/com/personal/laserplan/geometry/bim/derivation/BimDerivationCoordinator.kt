package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.BimChangeSet
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandResult
import com.personal.laserplan.geometry.bim.BimCorrespondence
import com.personal.laserplan.geometry.bim.BimDiagnostic
import com.personal.laserplan.geometry.bim.BimDiagnosticSeverity
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDocumentId
import com.personal.laserplan.geometry.bim.BimHistory
import com.personal.laserplan.geometry.bim.BimHistoryStep
import com.personal.laserplan.geometry.bim.BimWallId
import java.util.Collections
import java.util.concurrent.CancellationException

/** Consulta de cancelación cooperativa. */
fun interface BimCancellation {
    fun isCancelled(): Boolean

    companion object {
        val NONE = BimCancellation { false }
    }
}

/** Un comando no se publicó; documento, historial y derivaciones siguen intactos. */
sealed class BimPublicationException(message: String) : RuntimeException(message) {
    /** La revisión base ya no es la vigente. El llamador decide si repetirlo. */
    class Conflict(val expectedRevision: Long, val actualRevision: Long) : BimPublicationException(
        "La operación partió de la revisión $expectedRevision y la vigente es $actualRevision."
    )

    /** Una derivación obligatoria no es consumible. */
    class Rejected(
        val requirement: BimDerivationRequirement,
        val reason: BimDerivationUnavailability,
        val diagnostics: List<BimDiagnostic>
    ) : BimPublicationException(
        "La derivación obligatoria ${requirement.kind} no es válida ($reason). " +
            diagnostics.joinToString("; ") { it.code + ": " + it.message }
    )

    class Cancelled : BimPublicationException("Operación cancelada antes de publicarse.")
}

/** Cálculo pendiente de una identidad concreta sobre un snapshot inmutable. */
class BimDerivationJob internal constructor(val id: BimDerivationId, internal val document: BimDocument) {
    @Volatile
    internal var cancelled = false
}

/**
 * Agregado publicado, inmutable: un lector ve siempre una sola revisión
 * coherente. [generation] crece con cada publicación, también las derivadas, que
 * no cambian documento, ChangeSet ni historial.
 */
class BimPublishedState internal constructor(
    val generation: Long,
    internal val history: BimHistory,
    /** Cambio que produjo la revisión vigente; null al abrir. */
    val changeSet: BimChangeSet?,
    internal val derivations: Map<BimDerivationKey, BimDerivationState<BimDerivationValue>>,
    /** Respuestas contradictorias detectadas; las más recientes. */
    val conflicts: List<BimDiagnostic>
) {
    val document: BimDocument get() = history.document
    val canUndo: Boolean get() = history.canUndo
    val canRedo: Boolean get() = history.canRedo

    fun derivation(target: BimDerivationTarget): BimDerivationState<BimDerivationValue> {
        val key = BimDerivationKey(document.id, target.kind, target.scope, target.purpose)
        return derivations[key] ?: BimDerivationState.NotRequested(key, document.revision)
    }

    /** Consumo del resultado completo en esta revisión. */
    fun usability(target: BimDerivationTarget): BimDerivationUsability<BimDerivationValue> =
        derivation(target).usability(identity(target))

    /** Consumo del grupo de un muro en esta revisión. */
    fun groupUsability(target: BimDerivationTarget, wallId: BimWallId): BimDerivationUsability<BimWallGroupView> =
        derivation(target).groupUsability(identity(target), wallId)

    private fun identity(target: BimDerivationTarget) =
        BimDerivationId.of(document, target.kind, target.scope, target.purpose)
}

/**
 * Único propietario del estado publicado de un documento: historial y
 * derivaciones. Es seguro entre hilos; ningún cálculo se ejecuta dentro de su
 * bloqueo. No crea hilos: el llamador decide dónde llamar a [run].
 *
 * Al recargar, migrar o recuperar un documento se crea un coordinador nuevo, que
 * no conserva estados ni caché.
 */
class BimDerivationCoordinator(
    initialDocument: BimDocument,
    private val evaluator: BimDerivationEvaluator = BimKernelDerivationEvaluator(),
    private val cacheCapacity: Int = 8,
    maxHistoryDepth: Int = 100
) {
    private val lock = Any()

    @Volatile
    private var published = BimPublishedState(
        0L, BimHistory.of(initialDocument, maxHistoryDepth), null, emptyMap(), emptyList()
    )

    /** Resultados reutilizables por contenido de entrada, en orden de uso. */
    private val cache = LinkedHashMap<CacheKey, CacheEntry>(16, 0.75f, true)
    private val inFlight = HashMap<BimDerivationKey, BimDerivationJob>()
    private val attempts = HashMap<BimDerivationKey, Pair<BimDerivationId, Int>>()

    init {
        require(cacheCapacity >= 0) { "La capacidad de caché no puede ser negativa." }
    }

    val state: BimPublishedState get() = published

    /**
     * Prepara el comando, calcula y valida sus derivaciones obligatorias
     * ([consumed] más las de [BimCommandDerivationPolicy]) y publica todo en un
     * único intercambio. Si algo falla, lanza y no cambia nada.
     */
    fun execute(
        command: BimCommand,
        consumed: List<BimDerivationRequirement> = emptyList(),
        expectedRevision: Long? = null,
        cancellation: BimCancellation = BimCancellation.NONE
    ): BimCommandResult =
        publish(expectedRevision, cancellation) { it.execute(command, consumed) }!!

    /** Como [execute] para deshacer; null si no hay nada que deshacer. */
    fun undo(
        consumed: List<BimDerivationRequirement> = emptyList(),
        expectedRevision: Long? = null,
        cancellation: BimCancellation = BimCancellation.NONE
    ): BimCommandResult? = publish(expectedRevision, cancellation) { it.undo(consumed) }

    /** Como [execute] para rehacer; null si no hay nada que rehacer. */
    fun redo(
        consumed: List<BimDerivationRequirement> = emptyList(),
        expectedRevision: Long? = null,
        cancellation: BimCancellation = BimCancellation.NONE
    ): BimCommandResult? = publish(expectedRevision, cancellation) { it.redo(consumed) }

    /**
     * Solicita una derivación de la revisión vigente. Devuelve el trabajo que hay
     * que ejecutar, o null si no hace falta: ya es CURRENT (calculada o
     * reutilizada), ya está en curso o agotó sus [MAX_ATTEMPTS] intentos.
     * Volver a pedir tras FAILED es el reintento.
     */
    fun request(target: BimDerivationTarget): BimDerivationJob? = synchronized(lock) {
        val document = published.document
        val id = BimDerivationId.of(document, target.kind, target.scope, target.purpose)
        val slot = published.derivation(target)
        val tried = attempts[id.key]?.takeIf { it.first == id }?.second ?: 0
        when {
            slot is BimDerivationState.Current && slot.id == id -> null
            slot is BimDerivationState.Pending && slot.id == id && id.key in inFlight -> null
            slot is BimDerivationState.Failed && slot.id == id && tried >= MAX_ATTEMPTS -> null
            else -> {
                val cached = cache[CacheKey.of(id)]
                if (cached != null) {
                    put(BimDerivationState.Current(id, cached.computedId(id), cached.computed))
                    null
                } else {
                    put(BimDerivationRules.request(slot, id))
                    attempts[id.key] = id to tried + 1
                    BimDerivationJob(id, document).also { inFlight[id.key] = it }
                }
            }
        }
    }

    /**
     * Ejecuta un trabajo en el hilo llamador e incorpora su respuesta solo si el
     * hueco sigue esperando esa identidad. Un [Error] se registra como FAILED y
     * se propaga.
     */
    fun run(job: BimDerivationJob, cancellation: BimCancellation = BimCancellation.NONE): BimDerivationDisposition {
        synchronized(lock) {
            if (job.cancelled) return BimDerivationDisposition.CANCELLED
            val slot = published.derivations[job.id.key]
                ?: return BimDerivationDisposition.DISCARDED_NOT_REQUESTED
            if (slot !is BimDerivationState.Pending || slot.id != job.id) {
                return BimDerivationDisposition.DISCARDED_OBSOLETE
            }
        }
        if (cancellation.isCancelled()) {
            cancel(job)
            return BimDerivationDisposition.CANCELLED
        }
        val outcome = try {
            evaluate(job.document, job.id)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            cancel(job)
            return BimDerivationDisposition.CANCELLED
        } catch (cancelled: CancellationException) {
            cancel(job)
            return BimDerivationDisposition.CANCELLED
        } catch (error: Error) {
            complete(job, failure(error))
            throw error
        }
        synchronized(lock) {
            if (job.cancelled || cancellation.isCancelled()) {
                cancel(job)
                return BimDerivationDisposition.CANCELLED
            }
            return complete(job, outcome)
        }
    }

    /**
     * Cancela un trabajo: su respuesta no se incorporará y el hueco vuelve a
     * NOT_REQUESTED. El cálculo en curso no se interrumpe.
     */
    fun cancel(job: BimDerivationJob) = synchronized(lock) {
        job.cancelled = true
        val key = job.id.key
        if (inFlight[key] !== job) return@synchronized
        inFlight.remove(key)
        attempts.computeIfPresent(key) { _, (id, count) -> id to count - 1 }
        val slot = published.derivations[key]
        if (slot is BimDerivationState.Pending && slot.id == job.id) {
            put(BimDerivationState.NotRequested(key, slot.revision))
        }
    }

    private fun publish(
        expectedRevision: Long?,
        cancellation: BimCancellation,
        prepare: (BimHistory) -> BimHistoryStep?
    ): BimCommandResult? {
        val base = published
        if (expectedRevision != null && base.document.revision != expectedRevision) {
            throw BimPublicationException.Conflict(expectedRevision, base.document.revision)
        }
        val step = prepare(base.history) ?: return null
        val document = step.result.document
        fun checkCancelled() {
            if (cancellation.isCancelled()) throw BimPublicationException.Cancelled()
        }

        // El ChangeSet ya reúne las exigencias del comando, las declaradas y, en
        // Undo/Redo, las de la operación compensada.
        val required = step.result.changeSet.requirements.mapNotNull {
            applicable(it, document, step.result.changeSet.correspondences)
        }
        val computed = LinkedHashMap<BimDerivationKey, BimDerivationState.Current<BimDerivationValue>>()
        for (requirement in required) {
            checkCancelled()
            val target = requirement.target
            val id = BimDerivationId.of(document, target.kind, target.scope, target.purpose)
            val current = computed[id.key] ?: currentFor(requirement, document, id)
            verify(requirement, current, id)
            computed[id.key] = current
        }

        synchronized(lock) {
            checkCancelled()
            val latest = published
            // Las publicaciones derivadas conservan el historial: solo otra revisión es conflicto.
            if (latest.history !== base.history) {
                throw BimPublicationException.Conflict(base.document.revision, latest.document.revision)
            }
            val derivations = advance(latest.derivations, document)
            for ((key, current) in computed) {
                derivations[key] = current
                inFlight.remove(key)
                remember(current.computedId, current.computed)
            }
            published = BimPublishedState(
                latest.generation + 1, step.history, step.result.changeSet, frozen(derivations), latest.conflicts
            )
        }
        return step.result
    }

    /**
     * Adapta una exigencia al candidato: un muro que la compensación fusionó se
     * sustituye por el que lo absorbe; lo que deja de existir no se comprueba.
     */
    private fun applicable(
        requirement: BimDerivationRequirement,
        document: BimDocument,
        correspondences: List<BimCorrespondence>
    ): BimDerivationRequirement? {
        val scope = requirement.scope
        if (scope is BimDerivationScope.Level && document.level(scope.levelId) == null) return null
        if (requirement.walls.isEmpty()) return requirement
        val walls = requirement.walls.mapNotNull { id ->
            val merged = correspondences.filterIsInstance<BimCorrespondence.WallMerge>()
                .firstOrNull { it.removedWallId == id }?.wallId ?: id
            merged.takeIf { document.wall(it) != null }
        }.toSet()
        return if (walls.isEmpty()) null else requirement.copy(walls = walls)
    }

    private fun currentFor(
        requirement: BimDerivationRequirement,
        document: BimDocument,
        id: BimDerivationId
    ): BimDerivationState.Current<BimDerivationValue> {
        synchronized(lock) { cache[CacheKey.of(id)] }?.let {
            return BimDerivationState.Current(id, it.computedId(id), it.computed)
        }
        return when (val outcome = evaluate(document, id)) {
            is BimDerivationOutcome.Computed -> BimDerivationState.Current(id, id, outcome)
            is BimDerivationOutcome.Failed -> throw BimPublicationException.Rejected(
                requirement, BimDerivationUnavailability.Lifecycle.FAILED, listOf(outcome.diagnostic)
            )
        }
    }

    private fun verify(
        requirement: BimDerivationRequirement,
        current: BimDerivationState.Current<BimDerivationValue>,
        expected: BimDerivationId
    ) {
        val usabilities: List<BimDerivationUsability<Any>> =
            if (requirement.walls.isEmpty()) listOf(current.usability(expected))
            else requirement.walls.sortedBy { it.value }.map { current.groupUsability(expected, it) }
        val failed = usabilities.filterIsInstance<BimDerivationUsability.Unavailable>().firstOrNull()
            ?: return
        throw BimPublicationException.Rejected(requirement, failed.reason, current.computed.diagnostics)
    }

    /** Ningún fallo del cálculo escapa como resultado: se convierte en FAILED. */
    private fun evaluate(document: BimDocument, id: BimDerivationId): BimDerivationOutcome<BimDerivationValue> =
        try {
            evaluator.evaluate(document, id.key.kind, id.key.scope)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (cause: RuntimeException) {
            failure(cause)
        }

    private fun failure(cause: Throwable) = BimDerivationOutcome.Failed(
        BimDiagnostic(
            "DERIVATION_EXCEPTION", BimDiagnosticSeverity.ERROR,
            cause.message ?: cause.javaClass.simpleName
        )
    )

    /** Incorpora una respuesta; toma [lock]. */
    private fun complete(
        job: BimDerivationJob,
        outcome: BimDerivationOutcome<BimDerivationValue>
    ): BimDerivationDisposition {
        synchronized(lock) {
            val key = job.id.key
            val slot = published.derivations[key] ?: return BimDerivationDisposition.DISCARDED_NOT_REQUESTED
            val transition = BimDerivationRules.complete(slot, BimDerivationResult(job.id, outcome))
            when (transition.disposition) {
                BimDerivationDisposition.ACCEPTED -> {
                    inFlight.remove(key)
                    if (outcome is BimDerivationOutcome.Computed) remember(job.id, outcome)
                    put(transition.state)
                }
                BimDerivationDisposition.CONFLICT -> {
                    val conflict = BimDiagnostic(
                        "DERIVATION_CONFLICT", BimDiagnosticSeverity.ERROR,
                        "Respuestas contradictorias de ${key.kind} en la revisión ${job.id.sourceRevision}; " +
                            "se conserva la primera."
                    )
                    val latest = published
                    published = BimPublishedState(
                        latest.generation + 1, latest.history, latest.changeSet, latest.derivations,
                        Collections.unmodifiableList((latest.conflicts + conflict).takeLast(MAX_CONFLICTS))
                    )
                }
                else -> Unit
            }
            return transition.disposition
        }
    }

    /** Publica un hueco sin cambiar revisión, ChangeSet ni historial. Dentro de [lock]. */
    private fun put(slot: BimDerivationState<BimDerivationValue>) {
        val latest = published
        published = BimPublishedState(
            latest.generation + 1, latest.history, latest.changeSet,
            frozen(LinkedHashMap(latest.derivations).apply { this[slot.key] = slot }), latest.conflicts
        )
    }

    /** Lleva los huecos a la revisión nueva; descarta los de niveles eliminados. Dentro de [lock]. */
    private fun advance(
        derivations: Map<BimDerivationKey, BimDerivationState<BimDerivationValue>>,
        document: BimDocument
    ): LinkedHashMap<BimDerivationKey, BimDerivationState<BimDerivationValue>> {
        val result = LinkedHashMap<BimDerivationKey, BimDerivationState<BimDerivationValue>>()
        for ((key, slot) in derivations) {
            val scope = key.scope
            if (scope !is BimDerivationScope.Level || document.level(scope.levelId) != null) {
                val id = BimDerivationId.of(document, key.kind, key.scope, key.purpose)
                result[key] = BimDerivationRules.published(slot, id)
            }
            if (result[key] !is BimDerivationState.Pending) inFlight.remove(key)
        }
        return result
    }

    /** Dentro de [lock]. Conserva la primera respuesta de unas mismas entradas. */
    private fun remember(id: BimDerivationId, computed: BimDerivationOutcome.Computed<BimDerivationValue>) {
        cache.putIfAbsent(CacheKey.of(id), CacheEntry(id.sourceRevision, computed))
        while (cache.size > cacheCapacity) cache.remove(cache.keys.first())
    }

    private fun frozen(
        derivations: Map<BimDerivationKey, BimDerivationState<BimDerivationValue>>
    ) = Collections.unmodifiableMap(derivations)

    /** Entradas de un cálculo sin finalidad ni revisión: lo que determina su valor. */
    private data class CacheKey(
        val documentId: BimDocumentId,
        val kind: BimDerivationKind,
        val scope: BimDerivationScope,
        val algorithmVersions: List<BimComponentVersion>,
        val dependencies: List<BimElementRef>,
        val fingerprint: BimFingerprint
    ) {
        companion object {
            fun of(id: BimDerivationId) = CacheKey(
                id.key.documentId, id.key.kind, id.key.scope, id.algorithmVersions, id.dependencies, id.fingerprint
            )
        }
    }

    private class CacheEntry(
        private val sourceRevision: Long,
        val computed: BimDerivationOutcome.Computed<BimDerivationValue>
    ) {
        /** Identidad con la que se calculó, para conservar la procedencia del valor. */
        fun computedId(id: BimDerivationId) = id.copy(sourceRevision = sourceRevision)
    }

    companion object {
        /** Intentos de una misma identidad antes de dejar de ofrecer trabajo. */
        const val MAX_ATTEMPTS = 3
        private const val MAX_CONFLICTS = 16
    }
}
