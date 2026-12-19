package com.personal.laserplan.geometry

import java.util.Locale

/**
 * Reglas puras de identificación visible de habitaciones.
 *
 * El identificador interno estable sigue siendo [GeometryId]. El número
 * visible es un texto editable con formato preferente de tres dígitos
 * ("001", "002", ...) y debe ser único en el plano. Los nombres
 * automáticos usan la serie "Área 1", "Área 2", ... evitando duplicados.
 */
object RoomNaming {

    /**
     * Normaliza un número visible: recorta espacios y, si es numérico no
     * negativo, lo representa con al menos tres dígitos ("1" -> "001").
     * Un texto no numérico se conserva recortado.
     */
    fun normalizeNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.all { it.isDigit() }) {
            val value = trimmed.toLongOrNull()
            if (value != null && value >= 0L) {
                return value.toString().padStart(3, '0')
            }
        }
        return trimmed
    }

    private fun numberKey(number: String): String =
        normalizeNumber(number).lowercase(Locale.ROOT)

    /**
     * Indica si [number] ya está usado por alguna habitación de [elements].
     */
    fun isNumberUsed(
        elements: Map<GeometryId, GeometryElement>,
        number: String,
        excludingRoomId: GeometryId? = null,
        levelId: LevelId? = null
    ): Boolean {
        val key = numberKey(number)
        if (key.isEmpty()) return false
        return elements.values
            .filterIsInstance<RoomElement>()
            .filter { levelId == null || it.levelId == levelId }
            .any { room ->
                room.id != excludingRoomId && numberKey(room.number) == key
            }
    }

    /**
     * Siguiente número visible disponible.
     *
     * Se toma el mayor número numérico existente y se incrementa, de modo que
     * eliminar habitaciones no provoca renumeración ni reutilización
     * inmediata de huecos intermedios. Si hay números no numéricos, se
     * comprueba igualmente que el candidato no colisione con ellos.
     */
    fun nextAvailableNumber(
        elements: Map<GeometryId, GeometryElement>,
        levelId: LevelId? = null
    ): String {
        val rooms = elements.values.filterIsInstance<RoomElement>()
            .filter { levelId == null || it.levelId == levelId }
        val occupied = rooms
            .map { numberKey(it.number) }
            .filter { it.isNotEmpty() }
            .toSet()
        val maxNumeric = rooms
            .mapNotNull { room -> normalizeNumber(room.number).takeIf { it.isNotEmpty() }?.toLongOrNull() }
            .filter { it >= 0L }
            .maxOrNull() ?: 0L
        var candidate = maxNumeric + 1L
        while (true) {
            val formatted = candidate.toString().padStart(3, '0')
            if (formatted.lowercase(Locale.ROOT) !in occupied) return formatted
            candidate++
        }
    }

    /**
     * Siguiente nombre automático "Área N" libre.
     */
    fun nextAvailableName(
        elements: Map<GeometryId, GeometryElement>,
        levelId: LevelId? = null
    ): String {
        val usedNames = elements.values
            .filterIsInstance<RoomElement>()
            .filter { levelId == null || it.levelId == levelId }
            .map { it.name.trim().lowercase(Locale.ROOT) }
            .toSet()
        var index = 1
        while (true) {
            val candidate = "Área $index"
            if (candidate.lowercase(Locale.ROOT) !in usedNames) return candidate
            index++
        }
    }

    /**
     * Nombre automático para una habitación creada con el número indicado.
     *
     * Si el número es numérico y "Área N" está libre se usa ese nombre para
     * mantener correspondencia con el número; en caso contrario se recurre al
     * siguiente "Área N" disponible.
     */
    fun defaultNameForNumber(
        elements: Map<GeometryId, GeometryElement>,
        number: String,
        levelId: LevelId? = null
    ): String {
        val numeric = normalizeNumber(number).toLongOrNull()
        if (numeric != null && numeric >= 0L) {
            val candidate = "Área $numeric"
            val used = elements.values
                .filterIsInstance<RoomElement>()
                .filter { levelId == null || it.levelId == levelId }
                .any { it.name.trim().equals(candidate, ignoreCase = true) }
            if (!used) return candidate
        }
        return nextAvailableName(elements, levelId)
    }
}
