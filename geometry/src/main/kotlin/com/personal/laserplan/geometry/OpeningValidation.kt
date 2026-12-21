package com.personal.laserplan.geometry

/**
 * Validaciones de integridad de huecos (D-H1 y D-V1/T3):
 * - ningún hueco puede solaparse ni ser contiguo a otro en la misma pared y
 *   nivel con separación menor o igual a
 *   [GeometryTolerances.JOIN_BOUNDARY_MATCH_MM];
 * - solo las ventanas admiten `frameDepthMm`, y cuando es no nulo debe ser
 *   finito y estrictamente mayor que 0 y menor que la mitad del espesor de la
 *   pared.
 *
 * Se aplica a todos los huecos del modelo con independencia de visibilidad o
 * bloqueo de capa. No modifica el modelo ni fusiona huecos.
 */
internal object OpeningValidation {

    fun validate(elements: Map<GeometryId, GeometryElement>) {
        val openingsByWall = elements.values
            .filterIsInstance<WallOpeningElement>()
            .groupBy { it.wallId }
        for ((wallId, openings) in openingsByWall.entries.sortedBy { it.key.value }) {
            val wall = elements[wallId] as? WallElement ?: continue
            for (opening in openings.sortedBy { it.id.value }) {
                validateDoorConfig(opening) { message -> throw TransactionException(message) }
                validateFrame(wall, opening) { message -> throw TransactionException(message) }
            }
            val conflict = findFirstConflict(openings)
            if (conflict != null) {
                val (first, second) = conflict
                throw TransactionException(conflictMessage(wallId, first, second))
            }
        }
    }

    /**
     * Comprobación temprana al crear un hueco para dar un error claro antes
     * de abrir la transacción. No sustituye a [validate].
     */
    fun validateNewOpening(
        wall: WallElement,
        existingOnWall: List<WallOpeningElement>,
        newOpening: WallOpeningElement
    ) {
        validateDoorConfig(newOpening) { message -> throw InvalidGeometryException(message) }
        validateFrame(wall, newOpening) { message -> throw InvalidGeometryException(message) }
        val all = existingOnWall
            .filter { it.wallId == newOpening.wallId && it.levelId == newOpening.levelId } +
            newOpening
        val conflict = findFirstConflict(all)
        if (conflict != null) {
            val (first, second) = conflict
            throw InvalidGeometryException(conflictMessage(wall.id, first, second))
        }
    }

    /**
     * F6.5.1.2: DoorConfig es obligatoria en DOOR y prohibida en WINDOW/PASSAGE.
     */
    fun validateDoorConfig(
        opening: WallOpeningElement,
        onError: (String) -> Nothing
    ) {
        if (opening.type == OpeningType.DOOR) {
            if (opening.doorConfig == null) {
                onError(
                    "Hueco ${opening.id.value}: la puerta requiere configuración " +
                        "de bisagra y giro (DoorConfig)"
                )
            }
        } else if (opening.doorConfig != null) {
            onError(
                "Hueco ${opening.id.value}: solo las puertas pueden tener " +
                    "configuración de bisagra y giro (DoorConfig=${opening.doorConfig})"
            )
        }
    }

    fun validateFrame(
        wall: WallElement,
        opening: WallOpeningElement,
        onError: (String) -> Nothing
    ) {
        val frame = opening.frameDepthMm ?: return
        if (opening.type != OpeningType.WINDOW) {
            onError(
                "Hueco ${opening.id.value}: solo las ventanas pueden tener marco " +
                    "(frameDepthMm=${frame} mm) en la pared ${wall.id.value}"
            )
        }
        val maxFrame = wall.thicknessMm / 2.0
        if (!frame.isFinite() || frame <= 0.0 || frame >= maxFrame) {
            onError(
                "Hueco ${opening.id.value}: profundidad de marco inválida (${frame} mm); " +
                    "debe cumplir 0 < frameDepthMm < espesor/2 (${maxFrame} mm) " +
                    "en la pared ${wall.id.value}"
            )
        }
    }

    /**
     * Detecta el primer par de huecos consecutivos (por offset y luego ID) con
     * solape o contigüidad irresoluble. Devuelve el par en orden determinista.
     */
    fun findFirstConflict(
        openings: List<WallOpeningElement>
    ): Pair<WallOpeningElement, WallOpeningElement>? {
        val sorted = openings.sortedWith(
            compareBy<WallOpeningElement>(
                { it.offsetFromStartMm },
                { it.id.value }
            )
        )
        for (i in 1 until sorted.size) {
            val previous = sorted[i - 1]
            val next = sorted[i]
            val gap = next.offsetFromStartMm - (previous.offsetFromStartMm + previous.widthMm)
            if (gap <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM) {
                return previous to next
            }
        }
        return null
    }

    private fun conflictMessage(
        wallId: GeometryId,
        first: WallOpeningElement,
        second: WallOpeningElement
    ): String {
        val gap = second.offsetFromStartMm - (first.offsetFromStartMm + first.widthMm)
        return "Huecos solapados o contiguos en la pared ${wallId.value}: " +
            "${first.id.value} [${first.offsetFromStartMm}, " +
            "${first.offsetFromStartMm + first.widthMm}] y " +
            "${second.id.value} [${second.offsetFromStartMm}, " +
            "${second.offsetFromStartMm + second.widthMm}], " +
            "separación=$gap mm <= " +
            "${GeometryTolerances.JOIN_BOUNDARY_MATCH_MM} mm"
    }
}
