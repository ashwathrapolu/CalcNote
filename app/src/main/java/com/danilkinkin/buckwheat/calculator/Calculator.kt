package com.danilkinkin.buckwheat.calculator

import java.math.BigDecimal
import java.math.MathContext

/** Decimal arithmetic, standard precedence; contextual additive percentages. */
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
        val result = parser.sum().value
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
        // A bare postfix percentage on the right of + or − is relative to
        // the accumulated left value. Multiplication/division use the fraction.
        data class Term(val value: BigDecimal, val percent: Boolean = false)
        fun sum(): Term {
            var v = product()
            while (true) {
                val op = when { eat('+') -> '+'; eat('-') -> '-'; else -> return v }
                val rhs = product()
                val amount = if (rhs.percent) v.value.multiply(rhs.value, mc) else rhs.value
                v = Term(if (op == '+') v.value.add(amount, mc) else v.value.subtract(amount, mc))
            }
        }
        fun product(): Term {
            var v = unary()
            while (true) v = when {
                eat('*') -> Term(v.value.multiply(unary().value, mc))
                eat('/') -> Term(v.value.divide(unary().value, mc))
                else -> return v
            }
        }
        fun unary(): Term = when {
            eat('+') -> unary()
            eat('-') -> unary().let { it.copy(value = it.value.negate(mc)) }
            else -> {
                var v = atom()
                var percent = false
                while (eat('%')) { v = v.movePointLeft(2); percent = true }
                Term(v, percent)
            }
        }
        fun atom(): BigDecimal {
            if (eat('(')) { val v = sum().value; require(eat(')')) { "Missing closing bracket" }; return v }
            val start = i
            while (i < s.length && (s[i] in '0'..'9' || s[i] == '.')) i++
            require(i > start) { "Number expected" }
            return BigDecimal(s.substring(start, i), mc)
        }
    }
}
