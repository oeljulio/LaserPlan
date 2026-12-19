package com.personal.laserplan.geometry.persistence

/**
 * Parser estricto que convierte tokens en un árbol DOM JSON sin dependencias.
 *
 * Tipos del DOM:
 * - Objeto -> MutableMap<String, Any?>
 * - Array -> MutableList<Any?>
 * - Cadena -> String
 * - Número -> Long (si es entero representable) o Double (si no)
 * - Booleano -> Boolean
 * - null -> null
 *
 * Rechaza claves duplicadas, contenido adicional tras el documento y
 * profundidad excesiva (protección ante entradas maliciosas/corruptas).
 */
internal class JsonParser(
    private val tokens: List<JsonLexer.Token>,
    private val maxDepth: Int = 64
) {

    private var pos = 0

    /** Parsea el documento completo. */
    fun parse(): Any? {
        val result = parseValue(0)
        if (pos < tokens.size) {
            throw PlanFormatException(
                "Contenido adicional después del documento JSON en token $pos"
            )
        }
        return result
    }

    private fun parseValue(depth: Int): Any? {
        if (depth > maxDepth) {
            throw PlanFormatException("Profundidad JSON excesiva (máximo $maxDepth)")
        }
        if (pos >= tokens.size) {
            throw PlanFormatException("Token esperado pero se alcanzó el final del input")
        }
        return when (val token = tokens[pos]) {
            is JsonLexer.Token.StringValue -> {
                pos++
                token.value
            }
            is JsonLexer.Token.NumberValue -> {
                pos++
                parseNumber(token.value)
            }
            JsonLexer.Token.True -> {
                pos++
                true
            }
            JsonLexer.Token.False -> {
                pos++
                false
            }
            JsonLexer.Token.Null -> {
                pos++
                null
            }
            JsonLexer.Token.LeftBracket -> {
                pos++
                parseArray(depth + 1)
            }
            JsonLexer.Token.LeftBrace -> {
                pos++
                parseObject(depth + 1)
            }
            else -> throw PlanFormatException(
                "Token inesperado: $token en posición $pos"
            )
        }
    }

    private fun parseNumber(raw: String): Any {
        val isIntegerLiteral = raw.indexOf('.') < 0 && raw.indexOf('e') < 0 && raw.indexOf('E') < 0
        if (isIntegerLiteral) {
            raw.toLongOrNull()?.let { return it }
        }
        val value = raw.toDoubleOrNull()
            ?: throw PlanFormatException("Número JSON inválido: $raw")
        if (!value.isFinite()) {
            throw PlanFormatException("Número JSON fuera de rango finito: $raw")
        }
        return value
    }

    private fun parseArray(depth: Int): MutableList<Any?> {
        val result = mutableListOf<Any?>()
        if (tokens.getOrNull(pos) == JsonLexer.Token.RightBracket) {
            pos++
            return result
        }
        while (true) {
            result.add(parseValue(depth))
            when (tokens.getOrNull(pos)) {
                JsonLexer.Token.Comma -> pos++
                JsonLexer.Token.RightBracket -> {
                    pos++
                    break
                }
                else -> throw PlanFormatException(
                    "Se esperaba ',' o ']' en posición $pos"
                )
            }
        }
        return result
    }

    private fun parseObject(depth: Int): MutableMap<String, Any?> {
        val result = linkedMapOf<String, Any?>()
        if (tokens.getOrNull(pos) == JsonLexer.Token.RightBrace) {
            pos++
            return result
        }
        while (true) {
            val keyToken = tokens.getOrNull(pos) as? JsonLexer.Token.StringValue
                ?: throw PlanFormatException("Se esperaba clave de objeto en posición $pos")
            val key = keyToken.value
            if (key in result) {
                throw PlanFormatException("Clave duplicada: '$key' en posición $pos")
            }
            pos++
            if (tokens.getOrNull(pos) != JsonLexer.Token.Colon) {
                throw PlanFormatException("Se esperaba ':' después de la clave '$key' en posición $pos")
            }
            pos++
            result[key] = parseValue(depth)
            when (tokens.getOrNull(pos)) {
                JsonLexer.Token.Comma -> pos++
                JsonLexer.Token.RightBrace -> {
                    pos++
                    break
                }
                else -> throw PlanFormatException(
                    "Se esperaba ',' o '}' en posición $pos"
                )
            }
        }
        return result
    }
}
