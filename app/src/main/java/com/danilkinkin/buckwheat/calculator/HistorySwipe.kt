package com.danilkinkin.buckwheat.calculator

/** Direction-specific distance in pixels, threshold provided in density-scaled units. */
class HistorySwipe(private val showingHistory: Boolean, private val threshold: Float) {
    private var distance = 0f
    fun reset() { distance = 0f }
    fun add(deltaY: Float): Boolean {
        distance = (distance + if (showingHistory) -deltaY else deltaY).coerceAtLeast(0f)
        return distance >= threshold
    }
}
