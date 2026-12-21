package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LayerPlan
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId

/**
 * API pública para persistencia de planos.
 *
 * Este objeto es la única entrada point para codificar y decodificar planos.
 * Ofrece una API simple y segura sin dependencias externas.
 *
 * ### Formato
 *
 * JSON estricto con versión de esquema 5:
 * - format: "laserplan-plan" (identificador fijo)
 * - schemaVersion: 5
 * - project: metadatos del proyecto
 * - levels: catálogo de niveles (identidad, nombre, elevación, altura, orden)
 * - layers: catálogo de capas (identidad, nombre, visibilidad, bloqueo, color, grosor, impresión)
 * - materials: catálogo de materiales (identidad, nombre, categoría, color, trama)
 * - elements: todos los elementos geométricos con su `levelId`, `layerId` y `materialId` cuando aplica
 *
 * Los documentos v1 se migran explícitamente a v2 creando el nivel por
 * defecto; los documentos v2 se migran a v3 creando la capa predeterminada y
 * sintetizando capas para los `layerId` existentes sin reasignar `null`; los
 * documentos v3 se migran a v4 añadiendo `frameDepthMm: null` a los huecos
 * existentes (las ventanas existentes conservan el símbolo simplificado); los
 * documentos v4 se migran a v5 añadiendo `doorHinge`/`doorSwing` con
 * `START`/`LEFT` a las puertas existentes y `null` a ventanas y pasos.
 */
object PlanPersistence {

    /**
     * Versión actual del esquema de persistencia.
     */
    const val CURRENT_SCHEMA_VERSION: Int = 5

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
    ): String = encode(
        metadata,
        elements,
        levels,
        LayerPlan.implicitLayers(elements),
        emptyMap()
    )

    /**
     * Codifica un plano con sus catálogos completos (esquema v3).
     */
    @Throws(PlanPersistenceException::class)
    fun encode(
        metadata: PlanMetadata,
        elements: Map<GeometryId, GeometryElement>,
        levels: Map<LevelId, LevelElement>,
        layers: Map<LayerId, LayerElement>,
        materials: Map<MaterialId, MaterialElement>
    ): String {
        return try {
            codec.encode(metadata, elements, levels, layers, materials)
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
