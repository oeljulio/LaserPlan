package com.personal.laserplan.geometry.persistence

/**
 * Escritor JSON estricto sin dependencias.
 *
 * Acepta el DOM genérico producido por el parser/migraciones: Map, List,
 * String, Long, Int, Double, Boolean y null. Los campos de los objetos se
 * emiten en orden alfabético y los números se escriben sin comillas,
 * preservando la representación exacta de Double.
 */
internal class JsonWriter {

    private val sb = StringBuilder()

    fun write(value: Any?): String {
        writeValue(value)
        return sb.toString()
    }

    private fun writeValue(value: Any?) {
        when (value) {
            null -> sb.append("null")
            is String -> writeString(value)
            is Boolean -> sb.append(if (value) "true" else "false")
            is Int -> sb.append(value.toString())
            is Long -> sb.append(value.toString())
            is Double -> writeDouble(value)
            is List<*> -> {
                sb.append('[')
                for (i in value.indices) {
                    if (i > 0) sb.append(',')
                    writeValue(value[i])
                }
                sb.append(']')
            }
            is Map<*, *> -> {
                sb.append('{')
                val keys = value.keys.map {
                    it as? String ?: throw PlanFormatException(
                        "Clave de objeto JSON no textual: ${it?.let { k -> k::class.simpleName }}"
                    )
                }.sorted()
                for (i in keys.indices) {
                    if (i > 0) sb.append(',')
                    val key = keys[i]
                    writeString(key)
                    sb.append(':')
                    writeValue(value[key])
                }
                sb.append('}')
            }
            else -> throw PlanFormatException(
                "Tipo no soportado para serialización JSON: ${value::class}"
            )
        }
    }

    private fun writeDouble(value: Double) {
        if (!value.isFinite()) {
            throw PlanFormatException("Valor no finito no permitido: $value")
        }
        sb.append(value.toString())
    }

    private fun writeString(value: String) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
    }
}
