package com.danilkinkin.buckwheat.calculator

import java.math.BigDecimal
import java.math.MathContext

/** Decimal arithmetic, standard precedence; postfix percent means divide by 100. */
object Calculator {
    private val mc = MathContext.DECIMAL128
    fun insertAnswer(draft: String, answer: String): String {
        if (answer.isBlank()) return draft
        val operand = if (answer.startsWith('-')) "($answer)" else answer
        val multiply = draft.lastOrNull()?.let { it.isDigit() || it in ".)%" } == true
        return draft + (if (multiply) "×" else "") + operand
    }
    fun evaluate(expression: String): String {
        require(expression.length <= 512) { "Expression too long" }
        val parser = Parser(expression.replace('×', '*').replace('÷', '/').replace('−', '-').filterNot { it.isWhitespace() })
        val result = parser.sum()
        require(parser.end()) { "Unexpected input" }
        return result.stripTrailingZeros().toPlainString().also { require(it.length <= 512) { "Result too long" } }
    }
    /** AC clears the live display, without modifying the saved tape or ANS. */
    fun display(draft: String, lastResult: String, afterEquals: Boolean): String =
        if (draft.isNotBlank()) preview(draft) ?: "…"
        else if (afterEquals) lastResult.ifBlank { "0" } else "0"

    fun preview(expression: String): String? = if (expression.isBlank()) null else runCatching { evaluate(expression) }.getOrNull()
    private class Parser(val s: String) {
        var i = 0
        fun end() = i == s.length
        fun eat(c: Char): Boolean = if (i < s.length && s[i] == c) { i++; true } else false
        fun sum(): BigDecimal {
            var v = product()
            while (true) v = when {
                eat('+') -> v.add(product(), mc)
                eat('-') -> v.subtract(product(), mc)
                else -> return v
            }
        }
        fun product(): BigDecimal {
            var v = unary()
            while (true) v = when {
                eat('*') -> v.multiply(unary(), mc)
                eat('/') -> v.divide(unary(), mc)
                else -> return v
            }
        }
        fun unary(): BigDecimal = when {
            eat('+') -> unary()
            eat('-') -> unary().negate(mc)
            else -> {
                var v = atom()
                while (eat('%')) v = v.movePointLeft(2)
                v
            }
        }
        fun atom(): BigDecimal {
            if (eat('(')) { val v = sum(); require(eat(')')) { "Missing closing bracket" }; return v }
            val start = i
            while (i < s.length && (s[i] in '0'..'9' || s[i] == '.')) i++
            require(i > start) { "Number expected" }
            return BigDecimal(s.substring(start, i), mc)
        }
    }
}
