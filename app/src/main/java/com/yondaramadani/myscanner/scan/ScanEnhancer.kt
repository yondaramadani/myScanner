package com.yondaramadani.myscanner.scan

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ScanEnhancer {
    fun enhance(source: Bitmap, mode: ScanMode): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val red = IntArray(pixels.size)
        val green = IntArray(pixels.size)
        val blue = IntArray(pixels.size)
        val lum = IntArray(pixels.size)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xff
            val g = (c shr 8) and 0xff
            val b = c and 0xff
            red[i] = r
            green[i] = g
            blue[i] = b
            lum[i] = (r * 30 + g * 59 + b * 11) / 100
        }

        val illumination = estimateIllumination(lum, w, h)
        val flatLum = IntArray(lum.size)
        val flatR = IntArray(lum.size)
        val flatG = IntArray(lum.size)
        val flatB = IntArray(lum.size)
        for (i in lum.indices) {
            val gain = 228f / max(illumination[i], 18).toFloat()
            flatLum[i] = (lum[i] * gain).roundToInt().coerceIn(0, 255)
            flatR[i] = (red[i] * gain).roundToInt().coerceIn(0, 255)
            flatG[i] = (green[i] * gain).roundToInt().coerceIn(0, 255)
            flatB[i] = (blue[i] * gain).roundToInt().coerceIn(0, 255)
        }

        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        when (mode) {
            ScanMode.BLACK_WHITE -> {
                val binary = adaptiveThreshold(flatLum, w, h)
                val cleaned = despeckle(binary, w, h)
                val out = IntArray(cleaned.size) { i ->
                    if (cleaned[i]) 0xff111111.toInt() else 0xffffffff.toInt()
                }
                output.setPixels(out, 0, w, 0, 0, w, h)
            }
            ScanMode.GRAY -> {
                val stretched = contrastStretch(flatLum)
                val sharp = unsharp(stretched, w, h, 0.35f)
                val out = IntArray(sharp.size) { i ->
                    val v = sharp[i]
                    (0xff shl 24) or (v shl 16) or (v shl 8) or v
                }
                output.setPixels(out, 0, w, 0, 0, w, h)
            }
            ScanMode.COLOR -> {
                neutralizePaper(flatR, flatG, flatB, flatLum)
                val stretchedR = contrastStretch(flatR)
                val stretchedG = contrastStretch(flatG)
                val stretchedB = contrastStretch(flatB)
                val sharpR = unsharp(stretchedR, w, h, 0.28f)
                val sharpG = unsharp(stretchedG, w, h, 0.28f)
                val sharpB = unsharp(stretchedB, w, h, 0.28f)
                val out = IntArray(sharpR.size) { i ->
                    (0xff shl 24) or (sharpR[i] shl 16) or (sharpG[i] shl 8) or sharpB[i]
                }
                output.setPixels(out, 0, w, 0, 0, w, h)
            }
            ScanMode.WHITEBOARD -> {
                neutralizePaper(flatR, flatG, flatB, flatLum)
                val boostedR = whiteboardChannel(flatR)
                val boostedG = whiteboardChannel(flatG)
                val boostedB = whiteboardChannel(flatB)
                val sharpR = unsharp(boostedR, w, h, 0.42f)
                val sharpG = unsharp(boostedG, w, h, 0.42f)
                val sharpB = unsharp(boostedB, w, h, 0.42f)
                val out = IntArray(sharpR.size) { i ->
                    (0xff shl 24) or (sharpR[i] shl 16) or (sharpG[i] shl 8) or sharpB[i]
                }
                output.setPixels(out, 0, w, 0, 0, w, h)
            }
            ScanMode.FAINT -> {
                // Softer cleanup for faint thermal receipts: lift the paper,
                // keep light strokes, and avoid crushing them to black and white.
                val soft = gentleStretch(flatLum)
                val lifted = IntArray(soft.size) { i ->
                    val v = soft[i]
                    if (v > 168) {
                        (v + (255 - v) * 0.55f).roundToInt().coerceIn(0, 255)
                    } else {
                        (v * 0.92f).roundToInt().coerceIn(0, 255)
                    }
                }
                val sharp = unsharp(lifted, w, h, 0.18f)
                val out = IntArray(sharp.size) { i ->
                    val v = sharp[i]
                    (0xff shl 24) or (v shl 16) or (v shl 8) or v
                }
                output.setPixels(out, 0, w, 0, 0, w, h)
            }
        }
        return output
    }

    private fun estimateIllumination(lum: IntArray, w: Int, h: Int): IntArray {
        val factor = max(4, max(w, h) / 56)
        val sw = max(8, w / factor)
        val sh = max(8, h / factor)
        val small = IntArray(sw * sh)
        for (y in 0 until sh) {
            val srcY = ((y + 0.5f) * h / sh).toInt().coerceIn(0, h - 1)
            for (x in 0 until sw) {
                val srcX = ((x + 0.5f) * w / sw).toInt().coerceIn(0, w - 1)
                small[y * sw + x] = lum[srcY * w + srcX]
            }
        }
        var blurred = small
        repeat(4) { blurred = boxBlur(blurred, sw, sh, 2) }
        // Lift local minima so shadows become a smooth background estimate.
        val lifted = IntArray(blurred.size)
        val radius = 2
        for (y in 0 until sh) {
            for (x in 0 until sw) {
                var peak = 0
                for (dy in -radius..radius) {
                    val yy = (y + dy).coerceIn(0, sh - 1)
                    for (dx in -radius..radius) {
                        val xx = (x + dx).coerceIn(0, sw - 1)
                        peak = max(peak, blurred[yy * sw + xx])
                    }
                }
                lifted[y * sw + x] = ((blurred[y * sw + x] * 2) + peak) / 3
            }
        }
        val full = IntArray(w * h)
        for (y in 0 until h) {
            val fy = (y + 0.5f) * sh / h - 0.5f
            val y0 = fy.toInt().coerceIn(0, sh - 1)
            val y1 = (y0 + 1).coerceAtMost(sh - 1)
            val wy = (fy - y0).coerceIn(0f, 1f)
            for (x in 0 until w) {
                val fx = (x + 0.5f) * sw / w - 0.5f
                val x0 = fx.toInt().coerceIn(0, sw - 1)
                val x1 = (x0 + 1).coerceAtMost(sw - 1)
                val wx = (fx - x0).coerceIn(0f, 1f)
                val v00 = lifted[y0 * sw + x0]
                val v10 = lifted[y0 * sw + x1]
                val v01 = lifted[y1 * sw + x0]
                val v11 = lifted[y1 * sw + x1]
                val top = v00 + (v10 - v00) * wx
                val bottom = v01 + (v11 - v01) * wx
                full[y * w + x] = (top + (bottom - top) * wy).roundToInt().coerceIn(1, 255)
            }
        }
        return full
    }

    private fun neutralizePaper(r: IntArray, g: IntArray, b: IntArray, lum: IntArray) {
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0
        for (i in lum.indices) {
            if (lum[i] < 190) continue
            sumR += r[i]
            sumG += g[i]
            sumB += b[i]
            count++
        }
        if (count < 32) return
        val meanR = (sumR / count).toFloat().coerceAtLeast(1f)
        val meanG = (sumG / count).toFloat().coerceAtLeast(1f)
        val meanB = (sumB / count).toFloat().coerceAtLeast(1f)
        val target = ((meanR + meanG + meanB) / 3f).coerceIn(200f, 245f)
        val scaleR = target / meanR
        val scaleG = target / meanG
        val scaleB = target / meanB
        for (i in r.indices) {
            r[i] = (r[i] * scaleR).roundToInt().coerceIn(0, 255)
            g[i] = (g[i] * scaleG).roundToInt().coerceIn(0, 255)
            b[i] = (b[i] * scaleB).roundToInt().coerceIn(0, 255)
        }
    }

    private fun whiteboardChannel(channel: IntArray): IntArray {
        val stretched = contrastStretch(channel)
        return IntArray(stretched.size) { i ->
            val v = stretched[i]
            if (v > 150) {
                (v + (255 - v) * 0.72f).roundToInt().coerceIn(0, 255)
            } else {
                (v * 0.78f).roundToInt().coerceIn(0, 255)
            }
        }
    }

    private fun gentleStretch(channel: IntArray): IntArray {
        val hist = IntArray(256)
        for (v in channel) hist[v.coerceIn(0, 255)]++
        val total = channel.size
        val lowTarget = (total * 0.04f).toInt()
        val highTarget = (total * 0.96f).toInt()
        var seen = 0
        var low = 0
        var high = 255
        for (i in 0..255) {
            seen += hist[i]
            if (seen >= lowTarget) {
                low = i
                break
            }
        }
        seen = 0
        for (i in 0..255) {
            seen += hist[i]
            if (seen >= highTarget) {
                high = i
                break
            }
        }
        if (high - low < 18) return channel.copyOf()
        val scale = 235f / (high - low).toFloat()
        return IntArray(channel.size) { i ->
            (12 + (channel[i] - low) * scale).roundToInt().coerceIn(0, 255)
        }
    }

    private fun contrastStretch(channel: IntArray): IntArray {
        val hist = IntArray(256)
        for (v in channel) hist[v.coerceIn(0, 255)]++
        val total = channel.size
        val lowTarget = (total * 0.02f).toInt()
        val highTarget = (total * 0.98f).toInt()
        var seen = 0
        var low = 0
        var high = 255
        for (i in 0..255) {
            seen += hist[i]
            if (seen >= lowTarget) {
                low = i
                break
            }
        }
        seen = 0
        for (i in 0..255) {
            seen += hist[i]
            if (seen >= highTarget) {
                high = i
                break
            }
        }
        if (high - low < 24) return channel.copyOf()
        val scale = 255f / (high - low).toFloat()
        return IntArray(channel.size) { i ->
            ((channel[i] - low) * scale).roundToInt().coerceIn(0, 255)
        }
    }

    private fun unsharp(channel: IntArray, w: Int, h: Int, amount: Float): IntArray {
        val blur = boxBlur(boxBlur(channel, w, h, 1), w, h, 1)
        return IntArray(channel.size) { i ->
            val value = channel[i] + amount * (channel[i] - blur[i])
            value.roundToInt().coerceIn(0, 255)
        }
    }

    private fun adaptiveThreshold(lum: IntArray, w: Int, h: Int): BooleanArray {
        val integral = LongArray((w + 1) * (h + 1))
        for (y in 1..h) {
            var row = 0L
            for (x in 1..w) {
                row += lum[(y - 1) * w + (x - 1)]
                integral[y * (w + 1) + x] = integral[(y - 1) * (w + 1) + x] + row
            }
        }
        val radius = max(8, min(w, h) / 18)
        val out = BooleanArray(lum.size)
        for (y in 0 until h) {
            val y0 = (y - radius).coerceAtLeast(0)
            val y1 = (y + radius).coerceAtMost(h - 1)
            for (x in 0 until w) {
                val x0 = (x - radius).coerceAtLeast(0)
                val x1 = (x + radius).coerceAtMost(w - 1)
                val area = (x1 - x0 + 1) * (y1 - y0 + 1)
                val sum = rectSum(integral, w, x0, y0, x1, y1)
                val mean = sum.toFloat() / area.toFloat()
                out[y * w + x] = lum[y * w + x] < mean * 0.90f - 6f
            }
        }
        return out
    }

    private fun rectSum(integral: LongArray, w: Int, x0: Int, y0: Int, x1: Int, y1: Int): Long {
        val stride = w + 1
        val a = integral[y0 * stride + x0]
        val b = integral[y0 * stride + (x1 + 1)]
        val c = integral[(y1 + 1) * stride + x0]
        val d = integral[(y1 + 1) * stride + (x1 + 1)]
        return d - b - c + a
    }

    private fun despeckle(mask: BooleanArray, w: Int, h: Int): BooleanArray {
        val out = mask.copyOf()
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                var dark = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        if (mask[(y + dy) * w + (x + dx)]) dark++
                    }
                }
                val i = y * w + x
                if (mask[i] && dark <= 2) out[i] = false
                if (!mask[i] && dark >= 7) out[i] = true
            }
        }
        return out
    }

    private fun boxBlur(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val tmp = IntArray(src.size)
        val out = IntArray(src.size)
        val span = radius * 2 + 1
        for (y in 0 until h) {
            var sum = 0
            for (x in -radius..radius) sum += src[y * w + x.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[y * w + x] = sum / span
                val remove = src[y * w + (x - radius).coerceIn(0, w - 1)]
                val add = src[y * w + (x + radius + 1).coerceIn(0, w - 1)]
                sum += add - remove
            }
        }
        for (x in 0 until w) {
            var sum = 0
            for (y in -radius..radius) sum += tmp[y.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum / span
                val remove = tmp[(y - radius).coerceIn(0, h - 1) * w + x]
                val add = tmp[(y + radius + 1).coerceIn(0, h - 1) * w + x]
                sum += add - remove
            }
        }
        return out
    }
}
