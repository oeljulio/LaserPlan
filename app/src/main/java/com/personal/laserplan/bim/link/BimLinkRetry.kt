package com.personal.laserplan.bim.link

import java.io.IOException

/**
 * Mantiene la conexión: comprueba el servidor y atiende consultas mientras [alive]. Un fallo de red
 * no la apaga (hay operadores que bloquean el servidor a ratos): se avisa y se reintenta cada vez
 * más despacio, hasta un minuto. Una clave rechazada sí termina.
 */
internal fun bimLinkServe(
    alive: () -> Boolean,
    ping: () -> Unit,
    poll: () -> Unit,
    reached: () -> Unit,
    lost: (IOException) -> Unit,
    sleep: (Long) -> Unit = { Thread.sleep(it) }
) {
    var pause = FIRST_PAUSE_MS
    var checked = false
    while (alive()) {
        try {
            if (!checked) {
                ping()
                checked = true
            }
            reached()
            poll()
            pause = FIRST_PAUSE_MS
        } catch (rejected: BimLinkRejected) {
            throw rejected
        } catch (failure: IOException) {
            // Tras un corte se vuelve a comprobar antes de darlo por conectado.
            checked = false
            lost(failure)
            sleep(pause)
            pause = minOf(pause * 2, LONGEST_PAUSE_MS)
        }
    }
}

private const val FIRST_PAUSE_MS = 2_000L
private const val LONGEST_PAUSE_MS = 60_000L
