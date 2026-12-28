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
