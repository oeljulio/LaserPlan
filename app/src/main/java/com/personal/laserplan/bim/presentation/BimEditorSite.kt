package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimSite
import com.personal.laserplan.geometry.bim.BimTitleBlock

/** Guarda el emplazamiento en el modelo, con su deshacer. */
fun BimEditorViewModel.setSite(site: BimSite, message: String) {
    runWallCommand(BimCommand.PutSite(site), message)
}

/**
 * El documento actual con [site], sin guardarlo: las importaciones calculan sobre los datos
 * que se están escribiendo.
 */
fun BimEditorViewModel.documentWithSite(site: BimSite): BimDocument = state.document.withSite(site)

/** Cajetín que se dibuja: el norte y la altitud del emplazamiento mandan sobre los antiguos. */
val BimEditorUiState.effectiveTitleBlock: BimTitleBlock
    get() = titleBlock.copy(
        northDegrees = document.site.northDegrees ?: titleBlock.northDegrees,
        zeroAltitudeM = document.site.zeroAltitudeM ?: titleBlock.zeroAltitudeM
    )
