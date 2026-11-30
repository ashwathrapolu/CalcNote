import com.danilkinkin.buckwheat.calculator.Calculator
import com.danilkinkin.buckwheat.calculator.HistorySwipe
import com.danilkinkin.buckwheat.calculator.migrateLegacyNote
fun main() {
    val cases = mapOf("2+3×4" to "14", "(2+3)×4" to "20", "0.1+0.2" to "0.3", "−(2+3)" to "-5", "12000+850" to "12850", "12850+1999" to "14849", "200×10%" to "20", "1÷8" to "0.125", "1−−2" to "3", ".5+1." to "1.5", "1÷3" to "0.3333333333333333333333333333333333")
    cases.forEach { (e, r) -> check(Calculator.evaluate(e) == r) { e } }
    listOf("1÷0", "2+", "(2+3", "2..3", "2 3a", "", "2(3)").forEach { check(Calculator.preview(it) == null) { it } }
    val ansCases = listOf(Triple("", "42", "42"), Triple("2+", "42", "2+42"), Triple("2", "42", "2×42"), Triple("2×", "-5", "2×(-5)"), Triple("(2+3)", "4", "(2+3)×4"), Triple("2+", "", "2+"))
    ansCases.forEach { (draft, answer, expected) -> check(Calculator.insertAnswer(draft, answer) == expected) }
    val down = HistorySwipe(false, 64f)
    check(!down.add(-100f)); check(!down.add(30f)); check(down.add(34f)); down.reset(); check(!down.add(63f))
    val up = HistorySwipe(true, 64f)
    check(!up.add(100f)); check(!up.add(-30f)); check(up.add(-34f)); up.reset(); check(!up.add(-63f))
    val displays = listOf(
        Triple("", "42", true) to "42",
        Triple("", "42", false) to "0",
        Triple("", "", false) to "0",
        Triple("2+3", "42", false) to "5",
        Triple("2+", "42", false) to "…",
        Triple("", "-7", false) to "0",
        Triple("42", "42", false) to "42"
    )
    displays.forEach { (args, expected) -> check(Calculator.display(args.first, args.second, args.third) == expected) }
    check(migrateLegacyNote("Rent", listOf("Monthly", "#Bills")) == "Rent · Monthly, Bills")
    check(migrateLegacyNote("", listOf("#Travel")) == "Travel")
    check(migrateLegacyNote("Original", emptyList()) == "Original")
    check(migrateLegacyNote("", listOf("", "#")) == "")
    check(migrateLegacyNote("Note", listOf("A", "#A")) == "Note · A")
    println("Passed 5 legacy tag migration checks")
    println("Passed ${displays.size} display/AC checks")
    println("Passed ${cases.size + 7} calculator, ${ansCases.size} ANS and 8 swipe-direction checks")
}
