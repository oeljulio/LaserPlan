package com.personal.laserplan.project

/**
 * Puerta de confirmación atómica para una escritura en disco.
 *
 * [commit] debe ejecutar [commitAction] solo si la operación sigue autorizada.
 * La comprobación y la acción de confirmación (por ejemplo, el rename atómico)
 * son atómicas respecto a [ProjectWriteGuard.invalidate], de modo que una
 * cancelación concurrente no puede colarse entre la comprobación y el commit.
 */
interface AtomicCommitGate {
    fun commit(commitAction: () -> Unit): Boolean

    /** Indica si la operación sigue autorizada antes de preparar la escritura. */
    fun isCurrent(): Boolean = true
}

/**
 * Generación lógica de escritura de un proyecto.
 *
 * Se usa para cancelar autoguardados pendientes o en curso cuando se solicita
 * una carga/sustitución de proyecto. [invalidate] espera únicamente a que
 * termine una confirmación atómica ya iniciada, nunca a la preparación lenta
 * del fichero temporal.
 */
class ProjectWriteGuard(initialGeneration: Long = 0L) {
    private val lock = Any()
    private var generation: Long = initialGeneration

    fun current(): Long = synchronized(lock) { generation }

    fun invalidate(): Long = synchronized(lock) {
        generation += 1L
        generation
    }

    fun gate(expectedGeneration: Long): AtomicCommitGate = object : AtomicCommitGate {
        override fun commit(commitAction: () -> Unit): Boolean = synchronized(lock) {
            if (generation != expectedGeneration) {
                false
            } else {
                commitAction()
                true
            }
        }

        override fun isCurrent(): Boolean = synchronized(lock) {
            generation == expectedGeneration
        }
    }
}
