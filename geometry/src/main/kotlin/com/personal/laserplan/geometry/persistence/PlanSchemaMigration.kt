package com.personal.laserplan.geometry.persistence

/**
 * Representación genérica de un nodo JSON.
 * Usado para transformaciones durante migraciones de esquema.
 */
internal typealias JsonNode = Any?

/**
 * Mapa mutable de claves a valores JSON genéricos.
 */
internal typealias JsonObject = MutableMap<String, JsonNode>

/**
 * Migración entre versiones de esquema.
 *
 * Cada migración transforma el árbol JSON genérico del formato anterior
 * al nuevo. La cadena de migración se aplica secuencialmente hasta
 * llegar a la versión actual.
 *
 * Para migraciones de la versión 1 a la 2 (o posteriores), se crean
 * instancias con un mapa de transformación que puede:
 * - Añadir campos con valores por defecto
 * - Renombrar campos
 * - Transformar estructuras
 */
internal class PlanSchemaMigration(
    val fromVersion: Int,
    val toVersion: Int,
    val transform: (JsonObject) -> JsonObject
) {
    init {
        require(fromVersion < toVersion) {
            "fromVersion ($fromVersion) debe ser menor que toVersion ($toVersion)"
        }
    }
}