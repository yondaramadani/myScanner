package com.yondaramadani.myscanner.scan

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoCaptureTrackerTest {
    private val page = Quad.inset(400, 600, 0.12f)

    @Test
    fun firesAfterThePageStaysStill() {
        val tracker = AutoCaptureTracker(stableMs = 800L, maxCornerMove = 12f)
        assertFalse(tracker.onFrame(page, 400, 600, 0L))
        assertFalse(tracker.onFrame(page, 400, 600, 400L))
        assertTrue(tracker.onFrame(page, 400, 600, 900L))
        assertFalse(tracker.onFrame(page, 400, 600, 1800L))
    }

    @Test
    fun movingPageRestartsTheWait() {
        val tracker = AutoCaptureTracker(stableMs = 800L, maxCornerMove = 8f)
        val moved = page.copy(tl = page.tl.copy(x = page.tl.x + 30f))
        assertFalse(tracker.onFrame(page, 400, 600, 0L))
        assertFalse(tracker.onFrame(moved, 400, 600, 500L))
        assertFalse(tracker.onFrame(moved, 400, 600, 900L))
        assertTrue(tracker.onFrame(moved, 400, 600, 1400L))
    }
}
