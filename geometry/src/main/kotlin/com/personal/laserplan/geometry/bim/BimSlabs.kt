package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.jts.BimSectionGeometry

/** Forjados definidos por un punto: su contorno se deduce de los muros. */
object BimSlabCommands {
    const val DEFAULT_THICKNESS_MM = 300.0

    /** Forjado existente cuyo punto está dentro de [ring]. */
    fun slabIn(document: BimDocument, levelId: BimLevelId, ring: List<BimPoint2>): BimSlab? =
        document.slabs().firstOrNull {
            it.levelId == levelId && BimRoomGeometry.shellAt(
                listOf(ring),
                // En un contorno propio en L el punto guardado puede caer fuera de él.
                if (it.outline.isEmpty()) it.location else BimSectionGeometry.interiorPoint(it.outline)
            ) != null
        }

    /** Nombre de tipo libre a partir de [base]. */
    fun freeTypeName(document: BimDocument, base: String): String {
        val used = document.slabTypes().map { it.name.trim().lowercase() }.toSet()
        if (base.trim().lowercase() !in used) return base.trim()
        return generateSequence(2) { it + 1 }.map { "${base.trim()} $it" }.first { it.lowercase() !in used }
    }

    private fun missingMaterials(document: BimDocument, type: BimSlabType): List<BimCommand> =
        type.layers.map { it.materialId }.distinct().filter { document.material(it) == null }
            .mapNotNull(BimSlabCatalog::material).map { BimCommand.PutMaterial(it) }

    /** Crea un tipo junto con los materiales de catálogo que aún no estén. */
    fun createType(document: BimDocument, type: BimSlabType): BimCommand =
        BimCommand.Batch(missingMaterials(document, type) + BimCommand.PutSlabType(type))

    /** Cambia un tipo y, en el mismo paso, el espesor de todos sus forjados. */
    fun updateType(document: BimDocument, type: BimSlabType): BimCommand = BimCommand.Batch(
        missingMaterials(document, type) + BimCommand.PutSlabType(type) +
            document.slabs().filter { it.typeId == type.id }
                .map { BimCommand.PutSlab(it.copy(thicknessMm = type.thicknessMm)) } +
            document.elements().filterIsInstance<BimRoof>().filter { it.typeId == type.id }
                .map { BimCommand.PutElement(it.copy(thicknessMm = type.thicknessMm)) }
    )

    /** Asigna un tipo; con nulo pasa a genérico y conserva su espesor. */
    fun assign(slab: BimSlab, type: BimSlabType?): BimCommand = BimCommand.PutSlab(
        slab.copy(typeId = type?.id, thicknessMm = type?.thicknessMm ?: slab.thicknessMm)
    )

    /** Crea un forjado bajo el edificio que contiene [point]. */
    fun create(
        document: BimDocument, levelId: BimLevelId, shells: List<List<BimPoint2>>, point: BimPoint2,
        thicknessMm: Double, type: BimSlabType? = null
    ): BimSlab {
        val ring = BimRoomGeometry.shellAt(shells, point)
            ?: throw BimModelException("Toca dentro de un espacio cerrado por muros.")
        slabIn(document, levelId, ring)?.let { throw BimModelException("Ahí ya está «" + it.name + "».") }
        val used = document.slabs().map { it.name }.toSet()
        val name = generateSequence(1) { it + 1 }.map { "Forjado $it" }.first { it !in used }
        return BimSlab(
            BimSlabId.generate(), name, levelId, point, type?.thicknessMm ?: thicknessMm, typeId = type?.id
        )
    }
}
