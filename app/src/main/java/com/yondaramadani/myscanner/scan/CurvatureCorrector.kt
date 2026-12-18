package com.yondaramadani.myscanner.scan

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Straightens a curled receipt or a folded invoice by mapping the paper's
 * top and bottom edges onto straight lines.
 */
object CurvatureCorrector {
    fun straighten(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w < 32 || h < 32) return source
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        val lum = IntArray(pixels.size) { i ->
            val c = pixels[i]
            val r = (c shr 16) and 0xff
            val g = (c shr 8) and 0xff
            val b = c and 0xff
            (r * 30 + g * 59 + b * 11) / 100
        }
        val threshold = paperThreshold(lum)
        val top = FloatArray(w) { h.toFloat() }
        val bottom = FloatArray(w) { 0f }
        var columns = 0
        for (x in 0 until w) {
            var first = -1
            var last = -1
            for (y in 0 until h) {
                if (lum[y * w + x] >= threshold) {
                    if (first < 0) first = y
                    last = y
                }
            }
            if (first >= 0 && last - first > h * 0.25f) {
                top[x] = first.toFloat()
                bottom[x] = last.toFloat()
                columns++
            }
        }
        if (columns < w * 0.45f) return source
        fillGaps(top, h.toFloat())
        fillGaps(bottom, 0f)
        val smoothTop = smooth(top, max(6, w / 28))
        val smoothBottom = smooth(bottom, max(6, w / 28))
        val bend = curveAmount(smoothTop, smoothBottom, h)
        if (bend < 3.5f) return source

        val outH = medianHeight(smoothTop, smoothBottom).roundToInt().coerceIn(32, h)
        val output = Bitmap.createBitmap(w, outH, Bitmap.Config.ARGB_8888)
        val out = IntArray(w * outH)
        for (x in 0 until w) {
            val y0 = smoothTop[x]
            val y1 = max(y0 + 8f, smoothBottom[x])
            for (y in 0 until outH) {
                val srcY = y0 + (y1 - y0) * (y / (outH - 1f).coerceAtLeast(1f))
                out[y * w + x] = sample(pixels, w, h, x.toFloat(), srcY)
            }
        }
        output.setPixels(out, 0, w, 0, 0, w, outH)
        return output
    }

    private fun paperThreshold(lum: IntArray): Int {
        val hist = IntArray(256)
        for (v in lum) hist[v.coerceIn(0, 255)]++
        var seen = 0
        val target = (lum.size * 0.38f).toInt()
        for (i in 0..255) {
            seen += hist[i]
            if (seen >= target) return i.coerceIn(90, 190)
        }
        return 140
    }

    private fun fillGaps(values: FloatArray, fallback: Float) {
        var last = fallback
        for (i in values.indices) {
            if (values[i] == fallback && last != fallback) values[i] = last else last = values[i]
        }
        last = fallback
        for (i in values.indices.reversed()) {
            if (values[i] == fallback && last != fallback) values[i] = last else last = values[i]
        }
    }

    private fun smooth(values: FloatArray, radius: Int): FloatArray {
        val out = FloatArray(values.size)
        for (i in values.indices) {
            var sum = 0f
            var count = 0
            for (k in -radius..radius) {
                val idx = (i + k).coerceIn(0, values.lastIndex)
                sum += values[idx]
                count++
            }
            out[i] = sum / count
        }
        return out
    }

    private fun curveAmount(top: FloatArray, bottom: FloatArray, height: Int): Float {
        fun deviation(edge: FloatArray): Float {
            val first = edge.first()
            val last = edge.last()
            var maxDev = 0f
            for (i in edge.indices) {
                val t = i / (edge.lastIndex.coerceAtLeast(1).toFloat())
                val line = first + (last - first) * t
                maxDev = max(maxDev, abs(edge[i] - line))
            }
            return maxDev
        }
        return max(deviation(top), deviation(bottom)).coerceAtMost(height / 3f)
    }

    private fun medianHeight(top: FloatArray, bottom: FloatArray): Float {
        val heights = FloatArray(top.size) { (bottom[it] - top[it]).coerceAtLeast(8f) }
        heights.sort()
        return heights[heights.size / 2]
    }

    private fun sample(pixels: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
        val x0 = x.toInt().coerceIn(0, w - 1)
        val y0 = y.toInt().coerceIn(0, h - 1)
        val x1 = min(w - 1, x0 + 1)
        val y1 = min(h - 1, y0 + 1)
        val wx = (x - x0).coerceIn(0f, 1f)
        val wy = (y - y0).coerceIn(0f, 1f)
        val c00 = pixels[y0 * w + x0]
        val c10 = pixels[y0 * w + x1]
        val c01 = pixels[y1 * w + x0]
        val c11 = pixels[y1 * w + x1]
        fun ch(shift: Int): Int {
            val v00 = (c00 shr shift) and 0xff
            val v10 = (c10 shr shift) and 0xff
            val v01 = (c01 shr shift) and 0xff
            val v11 = (c11 shr shift) and 0xff
            val top = v00 + (v10 - v00) * wx
            val bot = v01 + (v11 - v01) * wx
            return (top + (bot - top) * wy).roundToInt().coerceIn(0, 255)
        }
        return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
