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
}
