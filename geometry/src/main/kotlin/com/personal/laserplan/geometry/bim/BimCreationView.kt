package com.personal.laserplan.geometry.bim

/** Qué se aparta de la vista 3D mientras se crea en una planta. No cambia el modelo. */
object BimCreationView {
    /** Identificadores de lo que está por encima de [levelId] y taparía el sitio donde se apunta. */
    fun covering(document: BimDocument, levelId: BimLevelId): Set<String> {
        val elevation = document.level(levelId)?.elevationMm ?: return emptySet()
        val above = document.levels().filter { it.elevationMm > elevation + 1.0 }.mapTo(HashSet()) { it.id }
        val walls = document.walls().filter { it.levelId in above }.mapTo(HashSet()) { it.id }
        val covering = HashSet<String>()
        walls.forEach { covering += it.value }
        document.openings().filter { it.hostWallId in walls }.forEach { covering += it.id.value }
        document.slabs().filter { it.levelId in above }.forEach { covering += it.id.value }
        document.elements().filter { it.levelId in above || it is BimRoof || it is BimCeiling }
            .forEach { covering += it.id.value }
        return covering
    }
}
