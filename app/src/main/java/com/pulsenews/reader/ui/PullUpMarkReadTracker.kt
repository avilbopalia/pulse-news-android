package com.pulsenews.reader.ui

/**
 * Tracks how far the user has pulled past the bottom of the feed.
 *
 * Only movement while already at the bottom counts; moving back down cancels progress, and
 * leaving the bottom resets it. The pull is capped slightly past the trigger distance so the
 * indicator can stay fully revealed without growing forever.
 */
internal class PullUpMarkReadTracker(private val threshold: Float) {
    private var distance = 0f

    val progress: Float
        get() = (distance / threshold).coerceIn(0f, 1f)

    val ready: Boolean
        get() = distance >= threshold

    /** [deltaY] is positive when the finger moves up, past the end of the list. */
    fun move(deltaY: Float, atBottom: Boolean): Float {
        if (!atBottom) {
            distance = 0f
            return 0f
        }
        distance = (distance + deltaY).coerceIn(0f, threshold * 1.2f)
        return progress
    }

    fun shouldTrigger(atBottom: Boolean): Boolean = atBottom && ready

    fun reset() {
        distance = 0f
    }
}
