package com.personal.laserplan.bim.render

import com.personal.laserplan.geometry.bim.BimMesh
import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimScene

/** Lo que el motor dibuja como una unidad: todo lo de un elemento, o las aristas. */
data class BimScenePiece(
    val meshes: List<BimMesh>,
    val edges: List<BimPoint3>,
    val selected: Boolean,
    /** Triángulos del terreno, de tres en tres. */
    val terrain: List<BimPoint3> = emptyList(),
    val parcel: List<BimPoint3> = emptyList(),
    val siteLines: List<BimPoint3> = emptyList()
)

/** Piezas que hay que quitar y piezas que hay que (volver a) cargar. */
class BimPieceChanges(val removed: Set<String>, val loaded: Map<String, BimScenePiece>)

/** Reparte la escena en piezas y compara dos repartos para rehacer solo lo que cambia. */
object BimScenePieces {
    /** Clave de las aristas; ningún elemento puede llamarse así. */
    const val EDGES = "#aristas"
    const val TERRAIN = "#terreno"

    fun of(scene: BimScene, selected: Set<String>): Map<String, BimScenePiece> {
        // Un paso no tiene hoja: seleccionado se marca su volumen.
        val passages = scene.openingVolumes.filter { it.kind == BimMeshKind.PASSAGE && it.elementId in selected }
        val pieces = LinkedHashMap<String, BimScenePiece>()
        (scene.meshes + passages).groupBy { it.elementId }.forEach { (id, meshes) ->
            pieces[id] = BimScenePiece(meshes, emptyList(), id in selected)
        }
        if (scene.terrain.isNotEmpty() || scene.parcel.isNotEmpty()) {
            pieces[TERRAIN] = BimScenePiece(
                emptyList(), emptyList(), false, scene.terrain, scene.parcel, scene.siteLines
            )
        }
        if (scene.edges.isNotEmpty()) pieces[EDGES] = BimScenePiece(emptyList(), scene.edges, false)
        return pieces
    }

    fun changes(shown: Map<String, BimScenePiece>, next: Map<String, BimScenePiece>) = BimPieceChanges(
        shown.keys.filterTo(HashSet()) { it !in next },
        next.filter { (id, piece) -> shown[id] != piece }
    )
}
