package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.geometry.bim.BimOpeningType

/** Siguiente paso de la herramienta activa, en una frase; `null` si no hace falta guía. */
internal fun toolGuide(state: BimEditorUiState): String? = when (state.activeTool) {
    BimEditorTool.SELECT, BimEditorTool.AREA -> null
    BimEditorTool.WALL -> if (state.pendingWallStart == null) "1 · Apoya el dedo donde empieza el muro"
    else "2 · Arrastra hasta el final y suelta"
    BimEditorTool.OPENING -> "Apunta a un muro y suelta: " + when (state.openingType) {
        BimOpeningType.DOOR -> "puerta"
        BimOpeningType.WINDOW -> "ventana"
        BimOpeningType.PASSAGE -> "paso"
    }
    BimEditorTool.COLUMN -> "Apunta y suelta para poner el pilar"
    BimEditorTool.OBJECT -> "Elige, apunta y suelta"
    BimEditorTool.BEAM -> if (state.beamStart == null) "1 · Inicio de la viga" else "2 · Final de la viga"
    BimEditorTool.DRAIN -> "Apunta a la cubierta y suelta"
    BimEditorTool.GUTTER -> if (state.beamStart == null) "1 · Principio del canalón" else "2 · Desagüe del canalón"
    BimEditorTool.OVERFLOW -> "Apunta junto al peto y suelta"
    BimEditorTool.DOWNPIPE -> if (state.divertPipe != null) "Punto de bajada tras el quiebro" else "Toca el sumidero"
    BimEditorTool.RAILING -> if (state.beamStart == null) "Toca una escalera o el principio" else "2 · Final"
    BimEditorTool.VENT -> "Apunta al muro exterior y suelta"
    BimEditorTool.CHANNEL -> if (state.beamStart == null) "1 · Principio de la canaleta" else "2 · Salida de la canaleta"
    BimEditorTool.TILING -> "Suelta dentro de la estancia"
    BimEditorTool.CEILING -> when {
        state.trapdoorCeiling != null -> "Centro de la trampilla"
        !state.freeContour -> "Suelta dentro de la estancia"
        state.beamStart == null -> "1 · Primera esquina"
        else -> "2 · Esquina opuesta"
    }
    BimEditorTool.GATE -> if (state.beamStart == null) "1 · Principio de la puerta" else "2 · Final de la puerta"
    BimEditorTool.SLAB, BimEditorTool.ROOF -> when {
        !state.freeContour -> "Suelta dentro de los muros"
        state.beamStart == null -> "1 · Primera esquina"
        else -> "2 · Esquina opuesta"
    }
    BimEditorTool.ROOM -> when {
        !state.dividingRooms -> "Suelta dentro de una zona cerrada"
        state.separatorStart == null -> "1 · Cara de un muro donde empieza la división"
        else -> "2 · Cara donde termina"
    }
    BimEditorTool.STAIR -> "Suelta dentro del recuadro de la escalera"
    BimEditorTool.HOLE -> "Suelta donde va el hueco del forjado"
    BimEditorTool.DIMENSION -> when {
        state.cotaElement.isNotEmpty() -> "2 · Arrastra la línea y suelta donde la quieras"
        !state.cotaByPoints -> "1 · Suelta sobre un muro, hueco o pilar"
        state.cotaPending != null -> "3 · Suelta donde va la línea de cota"
        state.cotaStart == null -> "1 · Primer punto de la cota"
        else -> "2 · Siguiente punto (repite uno para terminar)"
    }
    BimEditorTool.TAG -> if (state.tagPending != null) "2 · Arrastra la etiqueta y suelta donde la quieras"
        else "1 · Suelta sobre una puerta, ventana, pilar o recinto"
    BimEditorTool.TEXT -> if (state.textPoint == null) "Suelta donde va el texto" else "Escribe el texto abajo"
}
