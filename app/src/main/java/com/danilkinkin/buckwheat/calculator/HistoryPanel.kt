package com.danilkinkin.buckwheat.calculator

/** Pixel-to-fraction conversion and release decision for the sliding panel. */
object HistoryPanel {
    fun move(position: Float, delta: Float, height: Float): Float = (position + delta / height.coerceAtLeast(1f)).coerceIn(0f, 1f)
    fun settle(position: Float, wasOpen: Boolean, height: Float, threshold: Float): Boolean {
        val distance = minOf(height * .22f, threshold * 2f)
        return if (wasOpen) (1f - position) * height < distance else position * height >= distance
    }
}
