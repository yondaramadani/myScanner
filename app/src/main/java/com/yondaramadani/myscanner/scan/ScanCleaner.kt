package com.yondaramadani.myscanner.scan

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Extra cleanup after the default enhance: leftover shadows, fingers, and stains.
 * Optional, so stamps and colored ink can stay when the user leaves it off.
 */
object ScanCleaner {
    fun clean(source: Bitmap): Bitmap {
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
            red[i] = (c shr 16) and 0xff
            green[i] = (c shr 8) and 0xff
            blue[i] = c and 0xff
            lum[i] = (red[i] * 30 + green[i] * 59 + blue[i] * 11) / 100
        }

        flattenShadows(red, green, blue, lum, w, h)
        val paper = estimatePaper(lum)
        removeFingers(red, green, blue, lum, w, h, paper)
        removeStains(red, green, blue, lum, w, h, paper)

        val outPixels = IntArray(pixels.size) { i ->
            (0xff shl 24) or (red[i] shl 16) or (green[i] shl 8) or blue[i]
        }
        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        output.setPixels(outPixels, 0, w, 0, 0, w, h)
        return output
    }

    private fun flattenShadows(r: IntArray, g: IntArray, b: IntArray, lum: IntArray, w: Int, h: Int) {
        val illumination = localMax(boxBlur(lum, w, h, max(6, min(w, h) / 28)), w, h, 3)
        for (i in lum.indices) {
            val gain = 236f / max(illumination[i], 20).toFloat()
            if (gain <= 1.02f) continue
            r[i] = (r[i] * gain).roundToInt().coerceIn(0, 255)
            g[i] = (g[i] * gain).roundToInt().coerceIn(0, 255)
            b[i] = (b[i] * gain).roundToInt().coerceIn(0, 255)
            lum[i] = (lum[i] * gain).roundToInt().coerceIn(0, 255)
        }
    }

    private fun estimatePaper(lum: IntArray): Int {
        val hist = IntArray(256)
        for (v in lum) hist[v.coerceIn(0, 255)]++
        var seen = 0
        val target = (lum.size * 0.72f).toInt()
        for (i in 0..255) {
            seen += hist[i]
            if (seen >= target) return i.coerceAtLeast(180)
        }
        return 220
    }

    private fun removeFingers(
        r: IntArray,
        g: IntArray,
        b: IntArray,
        lum: IntArray,
        w: Int,
        h: Int,
        paper: Int,
    ) {
        val skin = BooleanArray(lum.size)
        for (i in lum.indices) {
            skin[i] = isSkin(r[i], g[i], b[i])
        }
        val grown = dilate(skin, w, h, 2)
        inpaintMask(r, g, b, lum, grown, w, h, paper)
    }

    private fun removeStains(
        r: IntArray,
        g: IntArray,
        b: IntArray,
        lum: IntArray,
        w: Int,
        h: Int,
        paper: Int,
    ) {
        val stain = BooleanArray(lum.size)
        val radius = max(4, min(w, h) / 40)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (lum[i] > paper - 28) continue
                val chroma = max(r[i], max(g[i], b[i])) - min(r[i], min(g[i], b[i]))
                val local = neighborhoodMean(lum, w, h, x, y, radius)
                val darkBlob = lum[i] < local - 22 && chroma < 48
                val colorSpot = chroma > 55 && lum[i] < paper - 18 && local > paper - 30
                stain[i] = darkBlob || colorSpot
            }
        }
        val opened = erode(dilate(stain, w, h, 1), w, h, 1)
        val blobs = compactBlobs(opened, w, h)
        inpaintMask(r, g, b, lum, blobs, w, h, paper)
    }

    private fun compactBlobs(mask: BooleanArray, w: Int, h: Int): BooleanArray {
        val seen = BooleanArray(mask.size)
        val keep = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        val maxArea = (w * h * 0.035f).toInt().coerceAtLeast(40)
        val minArea = 18
        for (start in mask.indices) {
            if (!mask[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            val cells = ArrayList<Int>()
            var minX = w
            var maxX = 0
            var minY = h
            var maxY = 0
            while (head < tail) {
                val i = queue[head++]
                cells.add(i)
                val x = i % w
                val y = i / w
                minX = min(minX, x)
                maxX = max(maxX, x)
                minY = min(minY, y)
                maxY = max(maxY, y)
                fun visit(nx: Int, ny: Int) {
                    if (nx !in 0 until w || ny !in 0 until h) return
                    val ni = ny * w + nx
                    if (seen[ni] || !mask[ni]) return
                    seen[ni] = true
                    queue[tail++] = ni
                }
                visit(x + 1, y)
                visit(x - 1, y)
                visit(x, y + 1)
                visit(x, y - 1)
            }
            val bw = (maxX - minX + 1).coerceAtLeast(1)
            val bh = (maxY - minY + 1).coerceAtLeast(1)
            val aspect = max(bw, bh).toFloat() / min(bw, bh).toFloat()
            val fill = cells.size.toFloat() / (bw * bh).toFloat()
            val compact = aspect < 3.4f && fill > 0.28f
            if (cells.size in minArea..maxArea && compact) {
                for (i in cells) keep[i] = true
            }
        }
        return keep
    }

    private fun inpaintMask(
        r: IntArray,
        g: IntArray,
        b: IntArray,
        lum: IntArray,
        mask: BooleanArray,
        w: Int,
        h: Int,
        paper: Int,
    ) {
        val srcR = r.copyOf()
        val srcG = g.copyOf()
        val srcB = b.copyOf()
        val srcL = lum.copyOf()
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                if (!mask[i]) continue
                var sumR = 0
                var sumG = 0
                var sumB = 0
                var sumL = 0
                var count = 0
                val radius = 7
                for (dy in -radius..radius) {
                    val yy = y + dy
                    if (yy !in 0 until h) continue
                    for (dx in -radius..radius) {
                        val xx = x + dx
                        if (xx !in 0 until w) continue
                        val ni = yy * w + xx
                        if (mask[ni]) continue
                        if (srcL[ni] < paper - 50) continue
                        sumR += srcR[ni]
                        sumG += srcG[ni]
                        sumB += srcB[ni]
                        sumL += srcL[ni]
                        count++
                    }
                }
                if (count >= 6) {
                    r[i] = sumR / count
                    g[i] = sumG / count
                    b[i] = sumB / count
                    lum[i] = sumL / count
                } else {
                    r[i] = paper
                    g[i] = paper
                    b[i] = paper
                    lum[i] = paper
                }
            }
        }
    }

    private fun isSkin(r: Int, g: Int, b: Int): Boolean {
        if (r < 95 || g < 40 || b < 20) return false
        if (r <= g || r <= b) return false
        if (abs(r - g) < 15) return false
        val maxc = max(r, max(g, b))
        val minc = min(r, min(g, b))
        return maxc - minc > 15 && r > 110
    }

    private fun neighborhoodMean(lum: IntArray, w: Int, h: Int, x: Int, y: Int, radius: Int): Int {
        var sum = 0
        var count = 0
        for (dy in -radius..radius) {
            val yy = (y + dy).coerceIn(0, h - 1)
            for (dx in -radius..radius) {
                val xx = (x + dx).coerceIn(0, w - 1)
                sum += lum[yy * w + xx]
                count++
            }
        }
        return sum / count.coerceAtLeast(1)
    }

    private fun localMax(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val out = IntArray(src.size)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var peak = 0
                for (dy in -radius..radius) {
                    val yy = (y + dy).coerceIn(0, h - 1)
                    for (dx in -radius..radius) {
                        val xx = (x + dx).coerceIn(0, w - 1)
                        peak = max(peak, src[yy * w + xx])
                    }
                }
                out[y * w + x] = peak
            }
        }
        return out
    }

    private fun dilate(src: BooleanArray, w: Int, h: Int, iterations: Int): BooleanArray {
        var current = src
        repeat(iterations) {
            val next = BooleanArray(current.size)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var on = false
                    loop@ for (dy in -1..1) {
                        val yy = y + dy
                        if (yy !in 0 until h) continue
                        for (dx in -1..1) {
                            val xx = x + dx
                            if (xx !in 0 until w) continue
                            if (current[yy * w + xx]) {
                                on = true
                                break@loop
                            }
                        }
                    }
                    next[y * w + x] = on
                }
            }
            current = next
        }
        return current
    }

    private fun erode(src: BooleanArray, w: Int, h: Int, iterations: Int): BooleanArray {
        var current = src
        repeat(iterations) {
            val next = BooleanArray(current.size)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var on = true
                    loop@ for (dy in -1..1) {
                        val yy = y + dy
                        if (yy !in 0 until h) {
                            on = false
                            break
                        }
                        for (dx in -1..1) {
                            val xx = x + dx
                            if (xx !in 0 until w || !current[yy * w + xx]) {
                                on = false
                                break@loop
                            }
                        }
                    }
                    next[y * w + x] = on
                }
            }
            current = next
        }
        return current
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
