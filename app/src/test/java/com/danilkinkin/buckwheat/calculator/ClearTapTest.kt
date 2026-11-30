package com.danilkinkin.buckwheat.calculator

import org.junit.Test

class ClearTapTest {
@Test fun tapTiming() {
    val tracker = ImmediateClearTap<String>()
    var checks = 0
    fun test(ok: Boolean, label: String) { check(ok) { label }; checks++ }
    test(tracker.tap(1000, 300, "12+3") == null, "first tap clears immediately")
    test(tracker.tap(1100, 300, "") == "12+3", "second tap restores the original draft")
    test(tracker.tap(1200, 300, "") == null, "third tap starts a new sequence")
    test(tracker.tap(1600, 300, "45") == null, "expired sequence starts fresh")
    test(tracker.tap(1900, 300, "") == "45", "inclusive system timeout")
    test(tracker.tap(2000, 300, "9") == null, "independent new sequence")
    tracker.reset()
    test(tracker.tap(2100, 300, "7") == null, "intervening action cancels double tap")
    test(tracker.tap(2200, 300, "") == "7", "second tap retains latest snapshot")
    test(tracker.tap(2300, 300, "8") == null, "first tap after consumed pair")
    test(tracker.tap(2290, 300, "6") == null, "non-monotonic timestamp cannot trigger new block")
    println("Passed $checks immediate AC and double-tap checks")
}
}
