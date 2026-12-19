package com.personal.laserplan.geometry

/**
 * Snapshot, revisión y resultado RAW_UNION capturados de una misma versión
 * coherente del modelo. Es un valor inmutable de solo lectura.
 */
data class WallJoinSnapshot(
    val snapshot: Map<GeometryId, GeometryElement>,
    val revision: Long,
    val result: WallJoinResult
)

/**
 * Caché de la geometría derivada RAW_UNION invalidada por revisión geométrica.
 *
 * Una instancia debe pertenecer a un único modelo lógico (por ejemplo, el
 * ViewModel del editor). La clave de caché es la revisión de [GeometryModel];
 * cualquier mutación efectiva del modelo incrementa la revisión y provoca un
 * recálculo completo en la siguiente consulta. No modifica el modelo.
 */
class WallJoinCache private constructor(
    private val options: WallJoinOptions,
    private val resolver: ((Map<GeometryId, GeometryElement>, WallJoinOptions) -> WallJoinResult)?
) {
    constructor(options: WallJoinOptions = WallJoinOptions()) : this(options, null)

    private var cachedRevision: Long = Long.MIN_VALUE
    private var cachedScopeKey: String = ""
    private var cachedResult: WallJoinResult? = null
    private var hitCount: Long = 0L
    private var missCount: Long = 0L

    /**
     * Resuelve la unión para la revisión actual del modelo, reutilizando el
     * resultado si la revisión no ha cambiado. Captura snapshot y revisión de
     * forma consistente; si detecta una mutación concurrente, reintenta.
     */
    @Synchronized
    fun resolve(model: GeometryModel): WallJoinResult {
        repeat(MAX_CONSISTENCY_ATTEMPTS) {
            val revisionBefore = model.currentRevision()
            val snapshot = model.snapshot()
            val revisionAfter = model.currentRevision()
            if (revisionBefore == revisionAfter) {
                return resolve(snapshot, revisionAfter)
            }
        }
        // Mutación concurrente sostenida: devolver un cálculo fresco sin
        // asociarlo a una clave de revisión potencialmente desincronizada.
        synchronized(this) { missCount++ }
        return resolveFresh(model.snapshot())
    }

    /**
     * Captura snapshot, revisión y resultado RAW_UNION de una misma versión
     * coherente del modelo para publicarlos juntos en la UI.
     *
     * Reintenta la captura si el modelo cambia entre las lecturas y reintenta
     * el cálculo si cambia mientras se calcula la unión. Solo devuelve un
     * resultado cuando la revisión capturada sigue siendo la actual; nunca
     * publica un resultado asociado a una revisión ya superada.
     *
     * @return estado coherente o null si el modelo sigue mutando tras agotar
     *         los reintentos.
     */
    @Synchronized
    fun resolveConsistent(model: GeometryModel): WallJoinSnapshot? =
        resolveConsistentWithProviders(
            snapshotProvider = { model.snapshot() },
            revisionProvider = { model.currentRevision() }
        )

    /**
     * Núcleo verificable de [resolveConsistent]. Separado como `internal` para
     * poder simular de forma determinista cambios de revisión durante la
     * captura en pruebas del módulo; no forma parte de la API pública de la app.
     */
    @Synchronized
    internal fun resolveConsistentWithProviders(
        snapshotProvider: () -> Map<GeometryId, GeometryElement>,
        revisionProvider: () -> Long
    ): WallJoinSnapshot? {
        repeat(MAX_CONSISTENCY_ATTEMPTS) {
            val revisionBefore = revisionProvider()
            val snapshot = snapshotProvider()
            val revisionAfter = revisionProvider()
            if (revisionBefore != revisionAfter) {
                return@repeat
            }
            val result = resolve(snapshot, revisionAfter)
            if (revisionProvider() == revisionAfter) {
                return WallJoinSnapshot(
                    snapshot = snapshot,
                    revision = revisionAfter,
                    result = result
                )
            }
            // El modelo cambió durante el cálculo: el resultado queda asociado
            // a `revisionAfter` en la caché (nunca a una clave nueva) y no se
            // publica; el siguiente intento captura y calcula la revisión actual.
        }
        return null
    }

    /**
     * Resuelve la unión para un snapshot y una revisión explícitos. La caché
     * solo es válida para el modelo con el que se creó la instancia.
     */
    @Synchronized
    fun resolve(
        snapshot: Map<GeometryId, GeometryElement>,
        revision: Long
    ): WallJoinResult = resolve(snapshot, revision, "")

    /**
     * Resuelve la unión para un snapshot y revisión explícitos delimitado por
     * una clave de ámbito (p. ej. el nivel activo). La caché distingue tanto
     * la revisión como el ámbito para no reutilizar geometría de otro nivel
     * cuando la revisión del modelo no cambia.
     */
    @Synchronized
    fun resolve(
        snapshot: Map<GeometryId, GeometryElement>,
        revision: Long,
        scopeKey: String
    ): WallJoinResult {
        val cached = cachedResult
        if (cached != null && cachedRevision == revision && cachedScopeKey == scopeKey) {
            hitCount++
            return cached
        }
        val result = resolveFresh(snapshot)
        cachedRevision = revision
        cachedScopeKey = scopeKey
        cachedResult = result
        missCount++
        return result
    }

    @Synchronized
    fun invalidate() {
        cachedRevision = Long.MIN_VALUE
        cachedScopeKey = ""
        cachedResult = null
    }

    @Synchronized
    fun cacheHits(): Long = hitCount

    @Synchronized
    fun cacheMisses(): Long = missCount

    private fun resolveFresh(snapshot: Map<GeometryId, GeometryElement>): WallJoinResult =
        resolver?.invoke(snapshot, options) ?: WallJoinResolver.resolve(snapshot, options)

    companion object {
        private const val MAX_CONSISTENCY_ATTEMPTS = 4

        /**
         * Constructor de apoyo para pruebas de concurrencia controladas del
         * módulo. No forma parte de la API pública de la aplicación.
         */
        internal fun createForTest(
            options: WallJoinOptions = WallJoinOptions(),
            resolver: (Map<GeometryId, GeometryElement>, WallJoinOptions) -> WallJoinResult
        ): WallJoinCache = WallJoinCache(options, resolver)
    }
}
