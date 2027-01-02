package com.personal.laserplan.geometry.bim

/**
 * Cuentas con nombres de medidas, como «ancho / 2 - 30». Solo sumas, restas, productos,
 * divisiones, paréntesis, `min` y `max` (separados por punto y coma). No es un lenguaje de
 * programación: no hay bucles, condiciones ni acceso a nada más.
 */
object BimFormula {
    const val MAX_LENGTH = 120

    fun evaluate(text: String, names: Map<String, Double>): Double {
        if (text.isBlank()) throw BimModelException("La fórmula está vacía.")
        if (text.length > MAX_LENGTH) throw BimModelException("La fórmula es demasiado larga.")
        val reader = Reader(text, names.mapKeys { it.key.lowercase() })
        val value = reader.sum()
        reader.end()
        if (!value.isFinite()) throw BimModelException("La fórmula «$text» no da un número.")
        return value
    }

    private class Reader(val text: String, val names: Map<String, Double>) {
        private var at = 0

        private fun fail(): Nothing = throw BimModelException("No entiendo la fórmula «$text».")

        private fun peek(): Char {
            while (at < text.length && text[at].isWhitespace()) at++
            return if (at < text.length) text[at] else '\u0000'
        }

        private fun eat(c: Char): Boolean = (peek() == c).also { if (it) at++ }

        fun end() {
            if (peek() != '\u0000') fail()
        }

        fun sum(): Double {
            var value = product()
            while (true) {
                value = when {
                    eat('+') -> value + product()
                    eat('-') || eat('−') -> value - product()
                    else -> return value
                }
            }
        }

        private fun product(): Double {
            var value = factor()
            while (true) {
                value = when {
                    eat('*') || eat('×') -> value * factor()
                    eat('/') || eat('÷') -> value / factor()
                    else -> return value
                }
            }
        }

        private fun factor(): Double {
            if (eat('-') || eat('−')) return -factor()
            if (eat('(')) return sum().also { if (!eat(')')) fail() }
            val first = peek()
            val start = at
            if (first.isDigit()) {
                while (at < text.length && (text[at].isDigit() || text[at] == '.' || text[at] == ',')) at++
                return text.substring(start, at).replace(',', '.').toDoubleOrNull() ?: fail()
            }
            if (!first.isLetter()) fail()
            while (at < text.length && (text[at].isLetterOrDigit() || text[at] == '_')) at++
            val name = text.substring(start, at).lowercase()
            if (name == "min" || name == "max") {
                if (!eat('(')) fail()
                var value = sum()
                while (eat(';')) {
                    val other = sum()
                    value = if (name == "min") minOf(value, other) else maxOf(value, other)
                }
                if (!eat(')')) fail()
                return value
            }
            return names[name] ?: throw BimModelException("No hay ninguna medida llamada «$name».")
        }
    }
}
