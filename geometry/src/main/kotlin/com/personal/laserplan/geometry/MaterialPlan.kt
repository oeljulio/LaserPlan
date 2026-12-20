package com.personal.laserplan.geometry

/**
 * Error al consultar o modificar un material inexistente.
 */
class MaterialNotFoundException(id: MaterialId) :
    GeometryModelException("No existe un material con el identificador $id")

/**
 * Operaciones de dominio y validación del catálogo de materiales.
 *
 * Los materiales se guardan en [GeometryModel] como catálogo propio, separado
 * de los elementos geométricos, y participan en la misma revisión y
 * transacción. Solo `WallElement` y `WallOpeningElement` pueden referenciar
 * un material en F6.3.
 */
object MaterialPlan {

    /**
     * Devuelve los materiales ordenados de forma determinista por
     * identificador.
     */
    fun sorted(materials: Map<MaterialId, MaterialElement>): List<MaterialElement> =
        materials.values.sortedBy { it.id.value }

    fun createMaterial(
        model: GeometryModel,
        name: String,
        category: String = MaterialElement.DEFAULT_CATEGORY,
        colorArgb: Long = MaterialElement.DEFAULT_COLOR_ARGB,
        pattern: MaterialPattern = MaterialPattern.NONE
    ): MaterialId {
        val trimmedName = name.trim()
        val trimmedCategory = category.trim()
        if (trimmedName.isEmpty()) {
            throw InvalidGeometryException("El nombre del material no puede estar vacío")
        }
        if (trimmedCategory.isEmpty()) {
            throw InvalidGeometryException("La categoría del material no puede estar vacía")
        }
        validateColor(colorArgb)
        val material = MaterialElement(
            id = MaterialId.generate(),
            name = trimmedName,
            category = trimmedCategory,
            colorArgb = colorArgb,
            pattern = pattern
        )
        val tx = model.beginTransaction()
        try {
            tx.applyMaterialChange(material)
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
        return material.id
    }

    fun updateMaterial(
        model: GeometryModel,
        materialId: MaterialId,
        name: String,
        category: String = MaterialElement.DEFAULT_CATEGORY,
        colorArgb: Long = MaterialElement.DEFAULT_COLOR_ARGB,
        pattern: MaterialPattern = MaterialPattern.NONE
    ): MaterialElement {
        val trimmedName = name.trim()
        val trimmedCategory = category.trim()
        if (trimmedName.isEmpty()) {
            throw InvalidGeometryException("El nombre del material no puede estar vacío")
        }
        if (trimmedCategory.isEmpty()) {
            throw InvalidGeometryException("La categoría del material no puede estar vacía")
        }
        validateColor(colorArgb)
        val current = model.getMaterial(materialId)
        val updated = current.copy(
            name = trimmedName,
            category = trimmedCategory,
            colorArgb = colorArgb,
            pattern = pattern
        )
        if (updated == current) return current
        val tx = model.beginTransaction()
        try {
            tx.applyMaterialChange(updated)
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
        return updated
    }

    /**
     * Elimina un material no referenciado por paredes ni huecos.
     */
    fun deleteMaterial(model: GeometryModel, materialId: MaterialId) {
        val target = model.snapshotMaterials()[materialId]
            ?: throw MaterialNotFoundException(materialId)
        val usedBy = model.snapshot().values.count { element ->
            when (element) {
                is WallElement -> element.materialId == materialId
                is WallOpeningElement -> element.materialId == materialId
                else -> false
            }
        }
        if (usedBy > 0) {
            throw InvalidGeometryException(
                "No se puede eliminar el material '${target.name}': está asignado a $usedBy elementos"
            )
        }
        val tx = model.beginTransaction()
        try {
            tx.applyMaterialRemoval(materialId)
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
    }

    /**
     * Valida el catálogo de materiales: claves coherentes con IDs, nombres y
     * categorías no vacíos y colores ARGB de 32 bits. El catálogo puede estar
     * vacío (ausencia explícita de materiales).
     */
    fun validateMaterials(materials: Map<MaterialId, MaterialElement>) {
        for ((key, material) in materials) {
            if (key != material.id) {
                throw TransactionException(
                    "Material con clave $key incoherente con su id ${material.id}"
                )
            }
            try {
                MaterialElement(
                    id = material.id,
                    name = material.name,
                    category = material.category,
                    colorArgb = material.colorArgb,
                    pattern = material.pattern
                )
            } catch (e: IllegalArgumentException) {
                throw TransactionException("Material ${material.id}: ${e.message}")
            }
        }
    }

    /**
     * Valida referencias de material únicamente en las entidades que lo
     * admiten y que apunten a un material existente.
     */
    fun validateElementMaterialReferences(
        elements: Map<GeometryId, GeometryElement>,
        materials: Map<MaterialId, MaterialElement>
    ) {
        for ((id, element) in elements) {
            val materialId = when (element) {
                is WallElement -> element.materialId
                is WallOpeningElement -> element.materialId
                else -> null
            } ?: continue
            if (!materials.containsKey(materialId)) {
                throw TransactionException(
                    "Elemento $id: referencia a material inexistente $materialId"
                )
            }
        }
    }

    private fun validateColor(colorArgb: Long) {
        if (colorArgb !in 0L..0xFFFF_FFFFL) {
            throw InvalidGeometryException(
                "El color del material debe ser ARGB de 32 bits: $colorArgb"
            )
        }
    }
}
