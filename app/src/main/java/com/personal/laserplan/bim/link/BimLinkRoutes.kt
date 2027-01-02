package com.personal.laserplan.bim.link

/**
 * Camino por el que la app llega al buzón: directo y, si falla, por el puente (hay operadores que
 * bloquean la dirección del buzón a ratos). En el puente se vuelve a probar el directo cada diez
 * minutos, para gastarlo solo mientras haga falta. El puente solo sirve para nuestro buzón: la clave
 * de otro servidor nunca se le envía.
 */
class BimLinkRoutes(
    private val direct: String,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val bridge: String? = BRIDGE.takeIf { direct.equals(MAILBOX, ignoreCase = true) }
    private var bridged = false
    private var retryAt = 0L

    /** Verdadero si se está usando el puente. */
    val usingBridge: Boolean get() = bridged

    /** Dirección para la siguiente petición. */
    fun next(): String {
        if (bridged && clock() >= retryAt) bridged = false
        return current()
    }

    /** Dirección en uso; la respuesta de una consulta sale por donde llegó. */
    fun current(): String = if (bridged) bridge ?: direct else direct

    /** La petición falló por la red: se prueba el otro camino. */
    fun failed() {
        if (bridge == null) return
        bridged = !bridged
        if (bridged) retryAt = clock() + RETRY_DIRECT_MS
    }

    companion object {
        /** El buzón publicado desde `server/`. */
        const val MAILBOX = "https://laserplan-buzon.oeljulio.workers.dev"
        /** El puente publicado desde `puente/` (Google Cloud Run, proyecto `laserplan`). */
        const val BRIDGE = "https://laserplan-puente-427296986117.us-central1.run.app"
        private const val RETRY_DIRECT_MS = 10 * 60_000L
    }
}
