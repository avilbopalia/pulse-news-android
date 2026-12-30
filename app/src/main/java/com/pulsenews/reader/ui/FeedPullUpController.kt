package com.pulsenews.reader.ui

import android.view.MotionEvent

/**
 * Handles the pull-up-at-the-bottom gesture without binding UI widgets directly.
 * Reports progress so the activity can show the hint and invokes [onMarkRemaining] when released
 * past the threshold.
 */
class FeedPullUpController(
    thresholdPx: Float,
    private val onProgress: (progress: Float, ready: Boolean) -> Unit,
    private val onMarkRemaining: () -> Unit,
) {
    private val tracker = PullUpMarkReadTracker(thresholdPx)
    private var tracking = false
    private var lastY = 0f

    fun onTouch(event: MotionEvent, atBottom: Boolean, canMark: Boolean) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracking = canMark
                lastY = event.y
                tracker.reset()
                onProgress(0f, false)
            }
            MotionEvent.ACTION_POINTER_DOWN -> cancel()
            MotionEvent.ACTION_MOVE -> {
                if (!tracking) return
                if (event.pointerCount > 1) {
                    cancel()
                    return
                }
                val delta = lastY - event.y
                lastY = event.y
                tracker.move(delta, atBottom && canMark)
                onProgress(tracker.progress, tracker.ready)
            }
            MotionEvent.ACTION_UP -> {
                val trigger = tracking && tracker.shouldTrigger(atBottom && canMark)
                cancel()
                if (trigger) onMarkRemaining()
            }
            MotionEvent.ACTION_CANCEL -> cancel()
        }
    }

    fun cancel() {
        tracking = false
        tracker.reset()
        onProgress(0f, false)
    }
}
