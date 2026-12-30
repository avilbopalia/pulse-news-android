package com.pulsenews.reader.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PullUpMarkReadTrackerTest {
    @Test
    fun triggersOnlyAfterCrossingThresholdAtBottom() {
        val tracker = PullUpMarkReadTracker(threshold = 100f)

        assertEquals(0.5f, tracker.move(50f, atBottom = true), 0.001f)
        assertFalse(tracker.ready)
        assertFalse(tracker.shouldTrigger(atBottom = true))

        assertEquals(1f, tracker.move(50f, atBottom = true), 0.001f)
        assertTrue(tracker.ready)
        assertTrue(tracker.shouldTrigger(atBottom = true))
        assertFalse(tracker.shouldTrigger(atBottom = false))
    }

    @Test
    fun leavingBottomResetsProgress() {
        val tracker = PullUpMarkReadTracker(threshold = 100f)
        tracker.move(80f, atBottom = true)

        assertEquals(0f, tracker.move(20f, atBottom = false), 0.001f)
        assertFalse(tracker.ready)
        tracker.move(50f, atBottom = true)
        assertEquals(0.5f, tracker.progress, 0.001f)
    }

    @Test
    fun pullingBackDownCancelsProgress() {
        val tracker = PullUpMarkReadTracker(threshold = 100f)
        tracker.move(90f, atBottom = true)
        tracker.move(-60f, atBottom = true)

        assertEquals(0.3f, tracker.progress, 0.001f)
        tracker.move(-100f, atBottom = true)
        assertEquals(0f, tracker.progress, 0.001f)
        assertFalse(tracker.ready)
    }

    @Test
    fun resetClearsReadyState() {
        val tracker = PullUpMarkReadTracker(threshold = 100f)
        tracker.move(150f, atBottom = true)
        assertTrue(tracker.ready)

        tracker.reset()
        assertEquals(0f, tracker.progress, 0.001f)
        assertFalse(tracker.ready)
    }
}
