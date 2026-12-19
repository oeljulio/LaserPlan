package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId

/**
 * API pública para persistencia de planos.
 *
 * Este objeto es la única entrada point para codificar y decodificar planos.
 * Ofrece una API simple y segura sin dependencias externas.
 *
 * ### Uso básico
 *
 * ```kotlin
 * // Codificar un plano
 * val json = PlanPersistence.encode(metadata, elements)
 *
 * // Decodificar un plano
 * val plan = PlanPersistence.decode(json)
 * println(plan.projectName)
 * println(plan.elements.size)
 * ```
 *
 * ### Formato
 *
 * El formato es un JSON con versión de esquema y metadatos:
 * - format: "laserplan-plan" (identificador fijo)
 * - schemaVersion: 1 (versión actual)
 * - project: metadatos del proyecto
 * - elements: todos los elementos geométricos
 */
object PlanPersistence {
    
    /**
     * Versión actual del esquema de persistencia.
     */
    const val CURRENT_SCHEMA_VERSION: Int = 1
    
    /**
     * Identificador del formato.
     */
    const val FORMAT_ID: String = "laserplan-plan"
    
    private val codec = PlanCodec()
    
    /**
     * Codifica un plano a una cadena JSON.
     *
     * @param metadata Metadatos del proyecto.
     * @param elements Mapa de elementos del dominio.
     * @return Cadena JSON determinista que representa el plano.
     * @throws PlanPersistenceException Si algún elemento no es persistible
     *     o hay valores inválidos.
     */
    @Throws(PlanPersistenceException::class)
    fun encode(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>
    ): String {
        return try {
            codec.encode(metadata, elements)
        } catch (e: PlanPersistenceException) {
            throw e
        } catch (e: Exception) {
            throw PlanFormatException(
                "Error inesperado durante la codificación: ${e.message}",
                e
            )
        }
    }
    
    /**
     * Decodifica una cadena JSON a un plano.
     *
     * @param text Cadena JSON del plano.
     * @return Plano cargado con metadatos y elementos.
     * @throws PlanPersistenceException PlanFormatException si el JSON está corrupto,
     *     PlanUnsupportedVersionException si la versión no es soportada,
     *     PlanValidationException si hay errores de validación.
     */
    @Throws(PlanPersistenceException::class)
    fun decode(text: String): LoadedPlan {
        return try {
            codec.decode(text)
        } catch (e: PlanPersistenceException) {
            throw e
        } catch (e: Exception) {
            throw PlanFormatException(
                "Error inesperado durante la decodificación: ${e.message}",
                e
            )
        }
    }
}