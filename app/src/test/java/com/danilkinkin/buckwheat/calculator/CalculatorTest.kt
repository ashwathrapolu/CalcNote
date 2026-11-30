package com.danilkinkin.buckwheat.calculator
import org.junit.Assert.*
import org.junit.Test
class CalculatorTest {
    @Test fun arithmetic() {
        mapOf("2+3×4" to "14", "(2+3)×4" to "20", "0.1+0.2" to "0.3", "−(2+3)" to "-5", "12000+850" to "12850", "12850+1999" to "14849", "200×10%" to "20", "1÷8" to "0.125", "1−−2" to "3", ".5+1." to "1.5", "1÷3" to "0.3333333333333333333333333333333333").forEach { (e,r) -> assertEquals(e, r, Calculator.evaluate(e)) }
    }
    @Test fun invalidExpressions() {
        listOf("1÷0", "2+", "(2+3", "2..3", "2 3a", "", "2(3)").forEach { assertNull(it, Calculator.preview(it)) }
    }
    @Test fun answerInsertion() {
        assertEquals("42", Calculator.insertAnswer("", "42"))
        assertEquals("2+42", Calculator.insertAnswer("2+", "42"))
        assertEquals("2×42", Calculator.insertAnswer("2", "42"))
        assertEquals("2×(-5)", Calculator.insertAnswer("2×", "-5"))
        assertEquals("(2+3)×4", Calculator.insertAnswer("(2+3)", "4"))
        assertEquals("2+", Calculator.insertAnswer("2+", ""))
    }
    @Test fun displayAndClear() {
        assertEquals("42", Calculator.display("", "42", true))
        assertEquals("0", Calculator.display("", "42", false))
        assertEquals("0", Calculator.display("", "", false))
        assertEquals("5", Calculator.display("2+3", "42", false))
        assertEquals("…", Calculator.display("2+", "42", false))
        assertEquals("0", Calculator.display("", "-7", false))
        assertEquals("42", Calculator.display("42", "42", false))
    }
    @Test fun oldTagsBecomeNoteText() {
        assertEquals("Rent · Monthly, Bills", migrateLegacyNote("Rent", listOf("Monthly", "#Bills")))
        assertEquals("Travel", migrateLegacyNote("", listOf("#Travel")))
        assertEquals("Original", migrateLegacyNote("Original", emptyList()))
        assertEquals("", migrateLegacyNote("", listOf("", "#")))
        assertEquals("Note · A", migrateLegacyNote("Note", listOf("A", "#A")))
    }
    @Test fun swipeDirections() {
        val down = HistorySwipe(false, 64f)
        assertFalse(down.add(-100f)); assertFalse(down.add(30f)); assertTrue(down.add(34f)); down.reset(); assertFalse(down.add(63f))
        val up = HistorySwipe(true, 64f)
        assertFalse(up.add(100f)); assertFalse(up.add(-30f)); assertTrue(up.add(-34f)); up.reset(); assertFalse(up.add(-63f))
    }
}
