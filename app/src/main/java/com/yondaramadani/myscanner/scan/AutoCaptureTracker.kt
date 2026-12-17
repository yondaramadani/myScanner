package com.yondaramadani.myscanner.scan

/**
 * Fires when a detected page stays still long enough for auto-capture.
 * Manual shutter remains independent of this tracker.
 */
class AutoCaptureTracker(
    private val stableMs: Long = 900L,
    private val maxCornerMove: Float = 12f,
    private val minAreaRatio: Float = 0.12f,
) {
    private var last: Quad? = null
    private var stableSince: Long? = null
    private var armed: Boolean = true

    fun reset() {
        last = null
        stableSince = null
        armed = true
    }

    fun onMissing() {
        last = null
        stableSince = null
    }

    fun onFrame(quad: Quad, imageWidth: Int, imageHeight: Int, now: Long): Boolean {
        if (!armed) return false
        val imageArea = (imageWidth * imageHeight).toFloat().coerceAtLeast(1f)
        if (quad.area() / imageArea < minAreaRatio) {
            onMissing()
            return false
        }
        val previous = last
        last = quad
        if (previous == null || cornerShift(previous, quad) > maxCornerMove) {
            stableSince = now
            return false
        }
        val since = stableSince ?: now.also { stableSince = it }
        if (now - since >= stableMs) {
            armed = false
            return true
        }
        return false
    }

    private fun cornerShift(a: Quad, b: Quad): Float {
        val pairs = a.points().zip(b.points())
        return pairs.maxOf { (p, q) -> p.distanceTo(q) }
    }
}
