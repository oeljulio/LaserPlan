package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomFace
import com.personal.laserplan.geometry.jts.BimRoomGeometry

/**
 * Recintos definidos por un punto: su contorno se deduce de los muros, así que
 * los sigue al editarlos y, si deja de estar cerrado, el recinto se conserva.
 */
object BimRoomCommands {
    /** Nombres habituales que se ofrecen al crear un recinto. */
    val names: List<String> =
        listOf("Salón", "Cocina", "Dormitorio", "Baño", "Aseo", "Pasillo", "Trastero", "Terraza", "Recinto")

    fun freeName(document: BimDocument, base: String): String {
        val used = document.spaces().map { it.name.lowercase() }.toSet()
        if (base.lowercase() !in used) return base
        return generateSequence(2) { it + 1 }.map { "$base $it" }.first { it.lowercase() !in used }
    }

    /** Recinto existente cuyo punto está dentro de [face]. */
    fun roomIn(document: BimDocument, levelId: BimLevelId, face: BimRoomFace): BimSpace? =
        document.spaces().firstOrNull { space ->
            val location = space.location
            space.levelId == levelId && location != null &&
                BimRoomGeometry.faceAt(listOf(face), location) != null
        }

    /** Crea un recinto en la zona cerrada [face]. */
    fun create(document: BimDocument, levelId: BimLevelId, face: BimRoomFace, name: String): BimSpace {
        roomIn(document, levelId, face)?.let { throw BimModelException("Ahí ya está «" + it.name + "».") }
        val height = document.walls().filter { it.levelId == levelId }.maxOfOrNull { it.heightMm }
            ?: throw BimModelException("No hay muros en este nivel.")
        return BimSpace(
            BimSpaceId.generate(), freeName(document, name), levelId, emptyList(), emptyList(),
            BimSpaceVerticalExtent.Unconnected(height), face.interiorPoint
        )
    }
}
