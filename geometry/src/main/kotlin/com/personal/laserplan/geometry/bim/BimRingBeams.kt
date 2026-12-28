package com.personal.laserplan.geometry.bim

/** Qué muros llevan cerramiento. */
object BimRingBeams {
    private const val MIN_BLOCK_MM = 150.0

    /** Muros de bloque de la planta: se dejan fuera tabiques y muros de contención. */
    fun eligible(document: BimDocument, levelId: BimLevelId): List<BimWall> =
        document.walls().filter { it.levelId == levelId }.filter { wall ->
            val function = wall.typeId?.let(document::wallType)?.function
            if (function == null) wall.thicknessMm >= MIN_BLOCK_MM
            else function != BimWallFunction.PARTITION && function != BimWallFunction.RETAINING
        }
}
