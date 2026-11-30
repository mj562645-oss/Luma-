package com.luma.core.common.time

/**
 * Injectable clock.
 *
 * Anything that stamps a record, measures an animation budget or decides whether a
 * cached value is still fresh reads the time from here, which keeps the logic
 * deterministic under test.
 */
fun interface TimeProvider {
    fun nowMillis(): Long
}

object SystemTimeProvider : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
