package com.personal.laserplan.geometry

/**
 * Excepción base para errores del modelo geométrico.
 */
abstract class GeometryModelException(message: String) : IllegalArgumentException(message)

/**
 * Se intenta agregar un elemento con un identificador ya existente.
 */
class DuplicateElementIdException(id: GeometryId) :
    GeometryModelException("Ya existe un elemento con el identificador $id")

/**
 * Se consulta, modifica o elimina un elemento que no existe en el modelo.
 */
class ElementNotFoundException(id: GeometryId) :
    GeometryModelException("No existe un elemento con el identificador $id")

/**
 * Se intenta crear o modificar un elemento con datos geométricos inválidos.
 */
class InvalidGeometryException(message: String) : GeometryModelException(message)

/**
 * Error en la gestión de transacciones (estado inválido, confirmación fallida, etc.).
 */
class TransactionException(message: String) : GeometryModelException(message)
