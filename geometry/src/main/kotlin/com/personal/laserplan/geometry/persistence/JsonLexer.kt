package com.personal.laserplan.geometry.persistence

/**
 * Lexer estricto y sin dependencias para JSON.
 *
 * Convierte una cadena en una secuencia de tokens. Rechaza:
 * - Caracteres fuera del rango Unicode válido
 * - Tokens incompletos (EOF inesperado)
 * - Números con notación científica no estándar
 */
internal class JsonLexer(private val input: String) {
    
    private var pos = 0
    private val tokens = mutableListOf<Token>()
    
    /** Representación numérica exacta de un token number. */
    sealed class Token {
        data class StringValue(val value: String, val escapes: List<Pair<Int, Char>>) : Token()
        data class NumberValue(val value: String) : Token()
        object True : Token()
        object False : Token()
        object Null : Token()
        data class Key(val value: String) : Token()
        object LeftBrace : Token()
        object RightBrace : Token()
        object LeftBracket : Token()
        object RightBracket : Token()
        object Colon : Token()
        object Comma : Token()
    }
    
    /** Tokens resultantes en orden. */
    fun tokenize(): List<Token> {
        while (pos < input.length) {
            val ch = input[pos]
            
            when {
                ch.isWhitespace() -> {
                    pos++
                }
                ch == '{' -> {
                    tokens.add(Token.LeftBrace)
                    pos++
                }
                ch == '}' -> {
                    tokens.add(Token.RightBrace)
                    pos++
                }
                ch == '[' -> {
                    tokens.add(Token.LeftBracket)
                    pos++
                }
                ch == ']' -> {
                    tokens.add(Token.RightBracket)
                    pos++
                }
                ch == ':' -> {
                    tokens.add(Token.Colon)
                    pos++
                }
                ch == ',' -> {
                    tokens.add(Token.Comma)
                    pos++
                }
                ch == '"' -> {
                    tokens.add(parseString())
                }
                ch == 't' || ch == 'f' -> {
                    tokens.add(parseBoolean())
                }
                ch == 'n' -> {
                    tokens.add(parseNull())
                }
                ch == '-' || ch.isDigit() -> {
                    tokens.add(parseNumber())
                }
                else -> {
                    throw PlanFormatException(
                        "Carácter inesperado en posición $pos: '$ch' (código ${ch.code})"
                    )
                }
            }
        }
        return tokens
    }
    
    private fun parseString(): Token.StringValue {
        val start = pos
        pos++ // consumir apertura
        
        val sb = StringBuilder()
        val escapes = mutableListOf<Pair<Int, Char>>()
        
        while (pos < input.length) {
            val ch = input[pos]
            when {
                ch == '"' -> {
                    pos++ // consumir cierre
                    return Token.StringValue(sb.toString(), escapes)
                }
                ch == '\\' -> {
                    pos++
                    if (pos >= input.length) {
                        throw PlanFormatException(
                            "Cadena truncada: escape al final en posición $pos"
                        )
                    }
                    val escaped = input[pos]
                    val unicodeEscape = when (escaped) {
                        'u' -> {
                            if (pos + 4 >= input.length) {
                                throw PlanFormatException(
                                    "Secuencia Unicode incompleta en posición $pos"
                                )
                            }
                            val hex = input.substring(pos + 1, pos + 5)
                            val codePoint = try {
                                Integer.parseInt(hex, 16)
                            } catch (e: NumberFormatException) {
                                throw PlanFormatException(
                                    "Unicode inválido: \\u$hex", e
                                )
                            }
                            if (!Character.isValidCodePoint(codePoint)) {
                                throw PlanFormatException(
                                    "Punto de código Unicode inválido: $codePoint"
                                )
                            }
                            pos += 4
                            val char = Character.toString(codePoint)
                            sb.append(char)
                            Pair(sb.length - 1, 'u')
                        }
                        '"', '\\', '/', 'b', 'f', 'n', 'r', 't' -> {
                            val unescaped = when (escaped) {
                                '"' -> '"'
                                '\\' -> '\\'
                                '/' -> '/'
                                'b' -> '\u0008'
                                'f' -> '\u000C'
                                'n' -> '\n'
                                'r' -> '\r'
                                't' -> '\t'
                                else -> escaped
                            }
                            sb.append(unescaped)
                            Pair(sb.length - 1, unescaped)
                        }
                        else -> {
                            throw PlanFormatException(
                                "Escape inválido '\\$escaped' en posición $pos"
                            )
                        }
                    }
                    escapes.add(unicodeEscape)
                    pos++
                }
                else -> {
                    // Verificar caracteres de control
                    if (ch.code < 0x20) {
                        throw PlanFormatException(
                            "Carácter de control no permitido en cadena: U+${ch.code.toString(16)}"
                        )
                    }
                    sb.append(ch)
                    pos++
                }
            }
        }
        
        throw PlanFormatException(
            "Cadena truncada (EOF inesperado) después de posición $start"
        )
    }
    
    private fun parseNumber(): Token.NumberValue {
        val start = pos
        
        // Signo negativo
        if (input[pos] == '-') {
            pos++
        }
        
        // Parte entera
        if (pos >= input.length) {
            throw PlanFormatException(
                "Número incompleto en posición $start"
            )
        }
        
        if (input[pos] == '0') {
            pos++
            if (pos < input.length && input[pos] in '0'..'9') {
                throw PlanFormatException(
                    "Número con ceros iniciales no permitidos en posición $start"
                )
            }
        } else if (input[pos].isDigit()) {
            while (pos < input.length && input[pos] in '0'..'9') {
                pos++
            }
        } else {
            throw PlanFormatException(
                "Número inválido en posición $start"
            )
        }
        
        // Parte decimal
        if (pos < input.length && input[pos] == '.') {
            pos++
            if (pos >= input.length || !input[pos].isDigit()) {
                throw PlanFormatException(
                    "Parte decimal incompleta en posición $start"
                )
            }
            while (pos < input.length && input[pos] in '0'..'9') {
                pos++
            }
        }
        
        // Parte exponencial
        if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
            pos++
            if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) {
                pos++
            }
            if (pos >= input.length || !input[pos].isDigit()) {
                throw PlanFormatException(
                    "Exponente incompleto en posición $start"
                )
            }
            while (pos < input.length && input[pos] in '0'..'9') {
                pos++
            }
        }
        
        return Token.NumberValue(input.substring(start, pos))
    }
    
    private fun parseBoolean(): Token {
        if (input.startsWith("true", pos)) {
            pos += 4
            return Token.True
        }
        if (input.startsWith("false", pos)) {
            pos += 5
            return Token.False
        }
        throw PlanFormatException(
            "Palabra clave booleana inválida en posición $pos"
        )
    }
    
    private fun parseNull(): Token {
        if (input.startsWith("null", pos)) {
            pos += 4
            return Token.Null
        }
        throw PlanFormatException(
            "Palabra clave null inválida en posición $pos"
        )
    }
    
    private fun Char.isWhitespace(): Boolean = when (this) {
        ' ', '\t', '\n', '\r', '\u000C', '\u000B' -> true
        else -> false
    }
}
