package com.danilkinkin.buckwheat.calculator

/** Pure editing model. Selection offsets refer to unformatted text. */
data class ExpressionInput(val text: String, val start: Int = text.length, val end: Int = start) {
    val low get() = minOf(start, end).coerceIn(0, text.length)
    val high get() = maxOf(start, end).coerceIn(0, text.length)
    fun replace(value: String): ExpressionInput {
        val result = text.replaceRange(low, high, value)
        return if (result.length <= 512) ExpressionInput(result, low + value.length) else this
    }
    fun backspace(): ExpressionInput = when {
        low != high -> replace("")
        low > 0 -> ExpressionInput(text, low - 1, low).replace("")
        else -> this
    }
    fun recall(answer: String): ExpressionInput {
        if (answer.isBlank()) return this
        val left = text.getOrNull(low - 1)
        val right = text.getOrNull(high)
        val operand = if (answer.startsWith('-') || answer.startsWith('−')) "($answer)" else answer
        val before = if (left != null && (left.isDigit() || left in ".)%")) "×" else ""
        val after = if (right != null && (right.isDigit() || right in ".(")) "×" else ""
        return replace(before + operand + after)
    }
    fun key(key: String): ExpressionInput = if (key == "⌫") backspace() else replace(key)
    companion object {
        fun normalize(raw: String): String = raw.filterNot { it == ',' || it.isWhitespace() }
            .replace('*', '×').replace('/', '÷').replace('-', '−')
        fun allowed(text: String) = text.length <= 512 && text.all { it in "0123456789.+−×÷%()" }
        fun fromText(raw: String, start: Int, end: Int): ExpressionInput? {
            val normalized = normalize(raw)
            if (!allowed(normalized)) return null
            return ExpressionInput(normalized, normalize(raw.take(start.coerceIn(0, raw.length))).length,
                normalize(raw.take(end.coerceIn(0, raw.length))).length)
        }
    }
}

/** Indian grouping, with reversible cursor mapping; no separators in stored expressions. */
data class FormattedExpression(val text: String, val forward: IntArray, val backward: IntArray)
fun formatExpression(raw: String, indian: Boolean = true): FormattedExpression {
    val breaks = mutableSetOf<Int>()
    Regex("[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+").findAll(raw).forEach { match ->
        val n = match.value.substringBefore('.').length
        var cut = n - 3
        while (cut > 0) { breaks.add(match.range.first + cut); cut -= if (indian) 2 else 3 }
    }
    val out = StringBuilder()
    val forward = IntArray(raw.length + 1)
    val backward = mutableListOf(0)
    raw.forEachIndexed { i, ch ->
        if (i in breaks) { out.append(','); backward.add(i) }
        forward[i] = out.length
        out.append(ch); backward.add(i + 1)
    }
    forward[raw.length] = out.length
    return FormattedExpression(out.toString(), forward, backward.toIntArray())
}
