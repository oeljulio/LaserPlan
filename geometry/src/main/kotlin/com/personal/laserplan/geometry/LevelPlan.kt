package com.personal.laserplan.geometry

/**
 * Error al consultar o modificar un nivel inexistente.
 */
class LevelNotFoundException(id: LevelId) :
    GeometryModelException("No existe un nivel con el identificador $id")

/**
 * Operaciones de dominio y validación de niveles del proyecto.
 *
 * Los niveles se guardan en [GeometryModel] como catálogo propio, separado de
 * los elementos geométricos, y participan en la misma revisión y transacción.
 * Toda mutación es atómica, validada y reversible mediante el delta del
 * historial.
 */
object LevelPlan {

    /**
     * Niveles implícitos para proyectos/llamadas sin catálogo explícito:
     * devuelve solo el nivel por defecto si todas las entidades pertenecen a
     * él; si alguna referencia otro nivel devuelve un mapa vacío para que la
     * validación exija el catálogo real.
     */
    fun implicitDefaultLevels(
        elements: Map<GeometryId, GeometryElement>
    ): Map<LevelId, LevelElement> =
        if (elements.values.all { it.levelId == LevelId.DEFAULT }) {
            mapOf(LevelId.DEFAULT to LevelElement.DEFAULT)
        } else {
            emptyMap()
        }

    /**
     * Niveles ordenados de forma determinista por [LevelElement.order] y luego
     * por identificador.
     */
    fun sorted(levels: Map<LevelId, LevelElement>): List<LevelElement> =
        levels.values.sortedWith(
            compareBy<LevelElement>({ it.order }, { it.id.value })
        )

    /**
     * Crea un nivel nuevo al final del orden actual con identidad estable
     * generada y nombre no vacío. Elevación finita (admite negativos); altura
     * positiva y finita.
     */
    fun createLevel(
        model: GeometryModel,
        name: String,
        elevationMm: Double,
        heightMm: Double = LevelElement.DEFAULT_LEVEL_HEIGHT_MM
    ): LevelId {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            throw InvalidGeometryException("El nombre del nivel no puede estar vacío")
        }
        if (!elevationMm.isFinite()) {
            throw InvalidGeometryException("La elevación del nivel debe ser finita: $elevationMm mm")
        }
        if (heightMm <= 0.0 || !heightMm.isFinite()) {
            throw InvalidGeometryException("La altura del nivel debe ser positiva y finita: $heightMm mm")
        }
        val snapshotLevels = model.snapshotLevels()
        val maxOrder = snapshotLevels.values.maxOfOrNull { it.order } ?: -1
        val newId = LevelId.generate()
        val level = LevelElement(
            id = newId,
            name = trimmedName,
            elevationMm = elevationMm,
            heightMm = heightMm,
            order = maxOrder + 1
        )
        val tx = model.beginTransaction()
        try {
            tx.applyLevelChange(level)
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
        return newId
    }

    /**
     * Actualiza nombre, elevación y altura de un nivel conservando identidad,
     * orden y todas las referencias existentes.
     */
    fun updateLevel(
        model: GeometryModel,
        levelId: LevelId,
        name: String,
        elevationMm: Double,
        heightMm: Double
    ): LevelElement {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            throw InvalidGeometryException("El nombre del nivel no puede estar vacío")
        }
        if (!elevationMm.isFinite()) {
            throw InvalidGeometryException("La elevación del nivel debe ser finita: $elevationMm mm")
        }
        if (heightMm <= 0.0 || !heightMm.isFinite()) {
            throw InvalidGeometryException("La altura del nivel debe ser positiva y finita: $heightMm mm")
        }
        val current = model.getLevel(levelId)
        val updated = current.copy(
            name = trimmedName,
            elevationMm = elevationMm,
            heightMm = heightMm
        )
        if (updated == current) return current
        val tx = model.beginTransaction()
        try {
            tx.applyLevelChange(updated)
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
        return updated
    }

    /**
     * Reordena el nivel [levelId] a la posición [newIndex] (0 = inferior) y
     * recompacta el orden 0..n-1 de todos los niveles en la misma transacción.
     */
    fun reorderLevel(
        model: GeometryModel,
        levelId: LevelId,
        newIndex: Int
    ): List<LevelElement> {
        val ordered = sorted(model.snapshotLevels())
        val currentIndex = ordered.indexOfFirst { it.id == levelId }
        if (currentIndex < 0) throw LevelNotFoundException(levelId)
        if (newIndex !in ordered.indices) {
            throw InvalidGeometryException(
                "Índice de orden de nivel fuera de rango: $newIndex (niveles: ${ordered.size})"
            )
        }
        if (currentIndex == newIndex) return ordered
        val reordered = ordered.toMutableList()
        val moved = reordered.removeAt(currentIndex)
        reordered.add(newIndex, moved)
        val updatedLevels = reordered.mapIndexed { index, level ->
            level.copy(order = index)
        }
        val tx = model.beginTransaction()
        try {
            for (level in updatedLevels) {
                tx.applyLevelChange(level)
            }
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
        return updatedLevels
    }

    /**
     * Elimina un nivel vacío y recompacta el orden restante. Rechaza eliminar
     * el último nivel o un nivel que contenga cualquier entidad geométrica.
     */
    fun deleteLevel(model: GeometryModel, levelId: LevelId) {
        val snapshotLevels = model.snapshotLevels()
        val target = snapshotLevels[levelId] ?: throw LevelNotFoundException(levelId)
        if (snapshotLevels.size <= 1) {
            throw InvalidGeometryException("No se puede eliminar el único nivel del proyecto")
        }
        val usedBy = model.snapshot().values.count { it.levelId == levelId }
        if (usedBy > 0) {
            throw InvalidGeometryException(
                "No se puede eliminar el nivel '${target.name}': contiene $usedBy elementos"
            )
        }
        val remaining = sorted(snapshotLevels).filter { it.id != levelId }
            .mapIndexed { index, level -> level.copy(order = index) }
        val tx = model.beginTransaction()
        try {
            tx.applyLevelRemoval(levelId)
            for (level in remaining) {
                if (level != model.getLevel(level.id)) {
                    tx.applyLevelChange(level)
                }
            }
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
    }

    /**
     * Valida el catálogo de niveles: no vacío, claves coherentes con IDs,
     * nombres no vacíos, elevaciones finitas, alturas positivas/finitas y
     * orden único y contiguo 0..n-1.
     */
    fun validateLevels(levels: Map<LevelId, LevelElement>) {
        if (levels.isEmpty()) {
            throw TransactionException("El proyecto debe tener al menos un nivel")
        }
        for ((key, level) in levels) {
            if (key != level.id) {
                throw TransactionException(
                    "Nivel con clave $key incoherente con su id ${level.id}"
                )
            }
            try {
                // El constructor valida las invariantes individuales.
                LevelElement(
                    id = level.id,
                    name = level.name,
                    elevationMm = level.elevationMm,
                    heightMm = level.heightMm,
                    order = level.order
                )
            } catch (e: IllegalArgumentException) {
                throw TransactionException("Nivel ${level.id}: ${e.message}")
            }
        }
        val orders = levels.values.map { it.order }.sorted()
        if (orders != (0 until levels.size).toList()) {
            throw TransactionException(
                "El orden de los niveles debe ser único y contiguo 0..${levels.size - 1}: $orders"
            )
        }
    }

    /**
     * Valida que toda entidad referencie un nivel existente y que las
     * referencias internas obligatorias permanezcan dentro del mismo nivel.
     */
    fun validateElementLevelReferences(
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>
    ) {
        for ((id, element) in elements) {
            if (!levels.containsKey(element.levelId)) {
                throw TransactionException(
                    "Elemento $id: referencia a nivel inexistente ${element.levelId}"
                )
            }
        }
        validateCrossLevelReferences(elements)
    }

    /**
     * Verifica que paredes, huecos, habitaciones y cotas no mezclen niveles en
     * referencias topológicas o de anclaje. Las referencias a elementos
     * inexistentes de cotas se toleran (estado ORPHANED), pero si el elemento
     * existe debe pertenecer al mismo nivel.
     */
    fun validateCrossLevelReferences(elements: Map<GeometryId, GeometryElement>) {
        for ((id, element) in elements) {
            when (element) {
                is WallElement -> {
                    val start = elements[element.startVertexId] as? VertexElement
                        ?: continue
                    val end = elements[element.endVertexId] as? VertexElement
                        ?: continue
                    if (start.levelId != element.levelId || end.levelId != element.levelId) {
                        throw TransactionException(
                            "Pared $id: los vértices deben pertenecer al mismo nivel (${element.levelId})"
                        )
                    }
                }
                is WallOpeningElement -> {
                    val wall = elements[element.wallId] as? WallElement ?: continue
                    if (wall.levelId != element.levelId) {
                        throw TransactionException(
                            "Hueco $id: la pared ${element.wallId} pertenece a otro nivel " +
                                "(${wall.levelId} frente a ${element.levelId})"
                        )
                    }
                }
                is RoomElement -> {
                    for (wallId in element.wallIds) {
                        val wall = elements[wallId] as? WallElement ?: continue
                        if (wall.levelId != element.levelId) {
                            throw TransactionException(
                                "Habitación $id: la pared $wallId pertenece a otro nivel " +
                                    "(${wall.levelId} frente a ${element.levelId})"
                            )
                        }
                    }
                }
                is DimensionElement -> {
                    val anchors = listOf(element.anchorA, element.anchorB)
                    for (anchor in anchors) {
                        val referenced = elements[anchor.elementId] ?: continue
                        if (referenced.levelId != element.levelId) {
                            throw TransactionException(
                                "Cota $id: el ancla ${anchor.elementId} pertenece a otro nivel " +
                                    "(${referenced.levelId} frente a ${element.levelId})"
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}
