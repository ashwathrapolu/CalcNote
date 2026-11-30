package com.danilkinkin.buckwheat.calculator

/** First tap is handled immediately; a second tap returns the pre-clear snapshot. */
class ImmediateClearTap<T : Any> {
    private var previous: T? = null
    private var time: Long = 0L
    fun tap(now: Long, timeout: Long, snapshot: T): T? {
        val prior = previous
        if (prior != null && now >= time && now - time <= timeout) {
            reset()
            return prior
        }
        previous = snapshot
        time = now
        return null
    }
    fun reset() { previous = null }
}
