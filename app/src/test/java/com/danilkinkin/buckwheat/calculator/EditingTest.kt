package com.danilkinkin.buckwheat.calculator

import org.junit.Test

class EditingTest {
@Test fun editingAndPanel() {
    var count = 0
    fun test(ok: Boolean, label: String) { check(ok) { label }; count++ }
    val percentCases = mapOf("1000−10%" to "900", "1000+18%" to "1180", "200×10%" to "20", "200÷10%" to "2000", "100+10%+10%" to "121", "10%" to "0.1", "100+2×10%" to "100.2", "100−−10%" to "110", "(100+10%)×2" to "220", "100+10+10%" to "121")
    percentCases.forEach { (e,r) -> test(Calculator.evaluate(e) == r, e) }
    test(ExpressionInput("1250+350",2).key("9") == ExpressionInput("12950+350",3), "insert middle")
    test(ExpressionInput("1250+350",1,4).key("9") == ExpressionInput("19+350",2), "replace range")
    test(ExpressionInput("1250",3,1).backspace() == ExpressionInput("10",1), "reverse selection deletion")
    test(ExpressionInput("1250",2).backspace() == ExpressionInput("150",1), "backspace middle")
    test(ExpressionInput("1250",0).backspace() == ExpressionInput("1250",0), "start backspace")
    test(ExpressionInput("2+",2).recall("42").text == "2+42", "recall")
    test(ExpressionInput("2+5",2,3).recall("-42").text == "2+(-42)", "replace with negative answer")
    test(ExpressionInput("25",1).recall("3").text == "2×3×5", "implicit multiplication")
    test(ExpressionInput.fromText("12,50,000 + 5",13,13)?.text == "1250000+5", "paste grouping")
    test(ExpressionInput.fromText("abc",3,3) == null, "reject invalid text")
    test(ExpressionInput("1".repeat(512)).key("2").text.length == 512, "limit")
    mapOf("1250000+3500.25" to "12,50,000+3,500.25", "-100000" to "-1,00,000", "0.1234567" to "0.1234567", "" to "", "1234." to "1,234.").forEach { (raw,expected) ->
        val f = formatExpression(raw)
        test(f.text == expected, raw)
        test(f.forward.indices.all { f.backward[f.forward[it]] == it }, "round trip $raw")
        test(f.backward.asList().zipWithNext().all { it.first <= it.second }, "monotonic $raw")
    }
    test(formatExpression("1234567", false).text == "1,234,567", "western optional formatting helper")
    test(HistoryPanel.move(0f, 50f, 500f) == .1f, "follows drag")
    test(HistoryPanel.move(.9f, 200f, 500f) == 1f, "clamp open")
    test(HistoryPanel.move(.1f, -200f, 500f) == 0f, "clamp closed")
    test(!HistoryPanel.settle(.1f, false, 500f, 48f), "short swipe returns")
    test(HistoryPanel.settle(.3f, false, 500f, 48f), "open")
    test(HistoryPanel.settle(.95f, true, 500f, 48f), "short upward stays open")
    test(!HistoryPanel.settle(.7f, true, 500f, 48f), "close")
    println("Passed $count editing, formatting, percentage and panel tests")
}
}
