package com.personal.laserplan.geometry.bim

/**
 * Deja los muros arrancando del piso terminado, para las pruebas que comprueban
 * las versiones de formato anteriores al arranque desde el forjado.
 */
internal fun BimDocument.onFloor(): BimDocument =
    wallBaseCommand(walls().map { it.id }, false)?.let { BimCommandProcessor.execute(this, it).document } ?: this
