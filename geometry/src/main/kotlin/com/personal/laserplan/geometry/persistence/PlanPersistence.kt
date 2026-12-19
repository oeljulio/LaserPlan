package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId

/**
 * API pública para persistencia de planos.
 *
 * Este objeto es la única entrada point para codificar y decodificar planos.
 * Ofrece una API simple y segura sin dependencias externas.
 *
 * ### Formato
 *
 * JSON estricto con versión de esquema 2:
 * - format: "laserplan-plan" (identificador fijo)
 * - schemaVersion: 2
 * - project: metadatos del proyecto
 * - levels: catálogo de niveles (identidad, nombre, elevación, altura, orden)
 * - elements: todos los elementos geométricos con su `levelId`
 *
 * Los documentos v1 se migran explícitamente a v2 creando el nivel por
 * defecto y asignándolo a todas las entidades existentes.
 */
object PlanPersistence {

    /**
     * Versión actual del esquema de persistencia.
     */
    const val CURRENT_SCHEMA_VERSION: Int = 2

    /**
     * Identificador del formato.
     */
    const val FORMAT_ID: String = "laserplan-plan"

    private val codec = PlanCodec()

    /**
     * Codifica un plano con sus niveles a una cadena JSON (esquema vigente).
     */
    @Throws(PlanPersistenceException::class)
    fun encode(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>
    ): String {
        return try {
            codec.encode(metadata, elements, levels)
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
     * Compatibilidad: codifica con el nivel por defecto cuando todos los
     * elementos pertenecen a él sin niveles explícitos. Si los elementos
     * referencian otros niveles, exige usar la sobrecarga con [levels].
     */
    @Throws(PlanPersistenceException::class)
    fun encode(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>
    ): String = encode(metadata, elements, implicitDefaultLevels(elements))

    private fun implicitDefaultLevels(
        elements: Map<GeometryId, GeometryElement>
    ): Map<LevelId, LevelElement> {
        val allDefault = elements.values.all { it.levelId == LevelId.DEFAULT }
        return if (allDefault) {
            mapOf(LevelId.DEFAULT to LevelElement.DEFAULT)
        } else {
            emptyMap()
        }
    }

    /**
     * Decodifica una cadena JSON a un plano, aplicando la migración explícita
     * desde versiones anteriores (v1 → v2).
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
