package com.personal.laserplan.geometry.persistence

/**
 * Excepción base para errores de persistencia de planos.
 *
 * Cualquier fallo de codificación, decodificación, migración o validación
 * se expone mediante una subclase de esta jerarquía.
 */
sealed class PlanPersistenceException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

/**
 * Error de formato JSON, esquema o estructura corrupta/truncada.
 */
class PlanFormatException(message: String, cause: Throwable? = null) :
    PlanPersistenceException(message, cause)

/**
 * Versión de esquema no soportada (futura o no válida).
 *
 * @param foundVersion Versión encontrada en el documento.
 * @param supportedVersion Versión máxima soportada por el codec.
 */
class PlanUnsupportedVersionException(
    val foundVersion: Int,
    val supportedVersion: Int
) : PlanPersistenceException(
    "Versión de esquema no soportada: encontrada $foundVersion, " +
        "soportada hasta $supportedVersion"
)

/**
 * Falta una migración o falla durante la migración de versión.
 */
class PlanMigrationException(message: String, cause: Throwable? = null) :
    PlanPersistenceException(message, cause)

/**
 * Falla de validación semántica o de dominio al cargar o codificar un plano.
 */
class PlanValidationException(message: String, cause: Throwable? = null) :
    PlanPersistenceException(message, cause)
