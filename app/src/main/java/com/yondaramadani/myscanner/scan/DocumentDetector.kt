package com.yondaramadani.myscanner.scan

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object DocumentDetector {
    private const val DETECT_MAX_SIDE = 480

    fun detect(source: Bitmap): Quad {
        return detectOrNull(source) ?: Quad.inset(source.width, source.height, 0.06f)
    }

    fun detectOrNull(source: Bitmap): Quad? {
        return detectAll(source, maxPages = 1).firstOrNull()
    }

    fun detectAll(source: Bitmap, maxPages: Int = 6): List<Quad> {
        val longest = max(source.width, source.height).coerceAtLeast(1)
        val scale = if (longest > DETECT_MAX_SIDE) DETECT_MAX_SIDE.toFloat() / longest else 1f
        val w = max(32, (source.width * scale).roundToInt())
        val h = max(32, (source.height * scale).roundToInt())
        val small = if (w == source.width && h == source.height) {
            source
        } else {
            Bitmap.createScaledBitmap(source, w, h, true)
        }
        val gray = toGray(small)
        if (small !== source) small.recycle()

        val blurred = boxBlur(gray, w, h, 2)
        val multi = detectPaperQuads(blurred, w, h)
            .filter { it.isUsable(w, h, minRatio = 0.025f, minSideFraction = 0.06f) && it.area() / (w * h).toFloat() in 0.025f..0.72f }
            .sortedByDescending { score(it, w, h) }
        val edgeQuad = detectFromClosedEdges(blurred, w, h)
        val paperQuad = detectFromPaper(blurred, w, h)
        val singles = listOfNotNull(edgeQuad, paperQuad)
            .filter { it.isUsable(w, h) }
            .sortedByDescending { score(it, w, h) }

        val chosen = if (maxPages > 1 && multi.size >= 2) {
            suppressOverlaps(multi).take(maxPages)
        } else {
            listOfNotNull(singles.firstOrNull() ?: multi.firstOrNull())
        }
        if (chosen.isEmpty()) return emptyList()

        val sx = source.width.toFloat() / w.toFloat()
        val sy = source.height.toFloat() / h.toFloat()
        return chosen.map { quad ->
            quad.scaled(sx, sy)
                .clamped(source.width.toFloat(), source.height.toFloat())
                .ordered()
        }.sortedWith(compareBy<Quad> { it.tl.y + it.bl.y }.thenBy { it.tl.x + it.bl.x })
    }

    private fun detectFromClosedEdges(gray: IntArray, w: Int, h: Int): Quad? {
        val mag = sobel(gray, w, h)
        val threshold = percentile(mag, 0.82f).coerceAtLeast(28)
        val edges = BooleanArray(w * h) { mag[it] >= threshold }
        val closed = dilate(edges, w, h, 3)
        val exterior = floodExterior(closed, w, h)
        val interior = BooleanArray(w * h) { !exterior[it] }
        val component = largestComponent(interior, w, h) ?: return null
        if (component.second < w * h * 0.08f) return null
        return quadFromMask(component.first, w, h)
    }

    private fun detectFromPaper(gray: IntArray, w: Int, h: Int): Quad? {
        return detectPaperQuads(gray, w, h).maxByOrNull { it.area() }
    }

    private fun detectPaperQuads(gray: IntArray, w: Int, h: Int): List<Quad> {
        val threshold = otsu(gray)
        var bright = BooleanArray(w * h) { gray[it] >= threshold }
        val brightCount = bright.count { it }
        if (brightCount > w * h * 0.72f) {
            bright = BooleanArray(w * h) { gray[it] < threshold }
        }
        val closed = erode(dilate(bright, w, h, 2), w, h, 1)
        return allComponents(closed, w, h)
            .filter { it.second >= w * h * 0.03f }
            .mapNotNull { quadFromMask(it.first, w, h) }
    }

    private fun suppressOverlaps(quads: List<Quad>): List<Quad> {
        val kept = ArrayList<Quad>()
        for (quad in quads) {
            val overlap = kept.any { other -> boxesOverlap(quad, other) > 0.35f }
            if (!overlap) kept.add(quad)
        }
        return kept
    }

    private fun boxesOverlap(a: Quad, b: Quad): Float {
        val aLeft = min(a.tl.x, a.bl.x)
        val aRight = max(a.tr.x, a.br.x)
        val aTop = min(a.tl.y, a.tr.y)
        val aBottom = max(a.bl.y, a.br.y)
        val bLeft = min(b.tl.x, b.bl.x)
        val bRight = max(b.tr.x, b.br.x)
        val bTop = min(b.tl.y, b.tr.y)
        val bBottom = max(b.bl.y, b.br.y)
        val left = max(aLeft, bLeft)
        val right = min(aRight, bRight)
        val top = max(aTop, bTop)
        val bottom = min(aBottom, bBottom)
        val inter = max(0f, right - left) * max(0f, bottom - top)
        val union = a.area() + b.area() - inter
        return if (union <= 0f) 0f else inter / union
    }

    private fun quadFromMask(mask: BooleanArray, w: Int, h: Int): Quad? {
        val boundary = ArrayList<ScanPoint>(256)
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                if (!mask[i]) continue
                if (!mask[i - 1] || !mask[i + 1] || !mask[i - w] || !mask[i + w]) {
                    boundary.add(ScanPoint(x.toFloat(), y.toFloat()))
                }
            }
        }
        if (boundary.size < 16) return null
        val hull = convexHull(boundary)
        if (hull.size < 4) return null
        val tl = hull.minBy { it.x + it.y }
        val br = hull.maxBy { it.x + it.y }
        val tr = hull.maxBy { it.x - it.y }
        val bl = hull.minBy { it.x - it.y }
        return Quad(tl, tr, br, bl).ordered()
    }

    private fun score(quad: Quad, w: Int, h: Int): Float {
        if (!quad.isUsable(w, h)) return 0f
        val areaRatio = quad.area() / (w * h).toFloat()
        val width = (quad.tl.distanceTo(quad.tr) + quad.bl.distanceTo(quad.br)) / 2f
        val height = (quad.tl.distanceTo(quad.bl) + quad.tr.distanceTo(quad.br)) / 2f
        val rectangularity = (min(width, height) / max(width, height).coerceAtLeast(1f))
        return areaRatio * 0.75f + rectangularity * 0.25f
    }

    private fun toGray(bitmap: Bitmap): IntArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return IntArray(w * h) { i ->
            val c = pixels[i]
            val r = (c shr 16) and 0xff
            val g = (c shr 8) and 0xff
            val b = c and 0xff
            (r * 30 + g * 59 + b * 11) / 100
        }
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

    private fun sobel(gray: IntArray, w: Int, h: Int): IntArray {
        val mag = IntArray(gray.size)
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val i = y * w + x
                val gx = -gray[i - w - 1] + gray[i - w + 1] +
                    -2 * gray[i - 1] + 2 * gray[i + 1] +
                    -gray[i + w - 1] + gray[i + w + 1]
                val gy = -gray[i - w - 1] - 2 * gray[i - w] - gray[i - w + 1] +
                    gray[i + w - 1] + 2 * gray[i + w] + gray[i + w + 1]
                mag[i] = abs(gx) + abs(gy)
            }
        }
        return mag
    }

    private fun percentile(values: IntArray, fraction: Float): Int {
        val hist = IntArray(256)
        var counted = 0
        for (v in values) {
            if (v <= 0) continue
            hist[v.coerceAtMost(255)]++
            counted++
        }
        if (counted == 0) return 32
        val target = (counted * fraction).toInt().coerceAtLeast(1)
        var seen = 0
        for (i in hist.indices) {
            seen += hist[i]
            if (seen >= target) return i
        }
        return 32
    }

    private fun otsu(gray: IntArray): Int {
        val hist = IntArray(256)
        for (v in gray) hist[v.coerceIn(0, 255)]++
        val total = gray.size
        var sum = 0.0
        for (i in 0..255) sum += i * hist[i]
        var sumB = 0.0
        var wB = 0
        var best = 0.0
        var threshold = 128
        for (t in 0..255) {
            wB += hist[t]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += t * hist[t]
            val mB = sumB / wB
            val mF = (sum - sumB) / wF
            val between = wB.toDouble() * wF.toDouble() * (mB - mF) * (mB - mF)
            if (between > best) {
                best = between
                threshold = t
            }
        }
        return threshold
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

    private fun floodExterior(edges: BooleanArray, w: Int, h: Int): BooleanArray {
        val exterior = BooleanArray(edges.size)
        val queue = IntArray(edges.size)
        var head = 0
        var tail = 0
        fun offer(x: Int, y: Int) {
            if (x !in 0 until w || y !in 0 until h) return
            val i = y * w + x
            if (exterior[i] || edges[i]) return
            exterior[i] = true
            queue[tail++] = i
        }
        for (x in 0 until w) {
            offer(x, 0)
            offer(x, h - 1)
        }
        for (y in 0 until h) {
            offer(0, y)
            offer(w - 1, y)
        }
        while (head < tail) {
            val i = queue[head++]
            val x = i % w
            val y = i / w
            offer(x + 1, y)
            offer(x - 1, y)
            offer(x, y + 1)
            offer(x, y - 1)
        }
        return exterior
    }

    private fun largestComponent(mask: BooleanArray, w: Int, h: Int): Pair<BooleanArray, Int>? {
        val seen = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        var bestMask: BooleanArray? = null
        var bestSize = 0
        for (start in mask.indices) {
            if (!mask[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            val cells = ArrayList<Int>()
            while (head < tail) {
                val i = queue[head++]
                cells.add(i)
                val x = i % w
                val y = i / w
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
            if (cells.size > bestSize) {
                bestSize = cells.size
                val component = BooleanArray(mask.size)
                for (i in cells) component[i] = true
                bestMask = component
            }
        }
        return bestMask?.let { it to bestSize }
    }

    private fun allComponents(mask: BooleanArray, w: Int, h: Int): List<Pair<BooleanArray, Int>> {
        val seen = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        val found = ArrayList<Pair<BooleanArray, Int>>()
        for (start in mask.indices) {
            if (!mask[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            val cells = ArrayList<Int>()
            while (head < tail) {
                val i = queue[head++]
                cells.add(i)
                val x = i % w
                val y = i / w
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
            val component = BooleanArray(mask.size)
            for (i in cells) component[i] = true
            found.add(component to cells.size)
        }
        return found.sortedByDescending { it.second }
    }

    private fun convexHull(points: List<ScanPoint>): List<ScanPoint> {
        val sorted = points.distinctBy { "${it.x.toInt()},${it.y.toInt()}" }
            .sortedWith(compareBy<ScanPoint> { it.x }.thenBy { it.y })
        if (sorted.size <= 3) return sorted
        fun cross(o: ScanPoint, a: ScanPoint, b: ScanPoint): Float {
            return (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
        }
        val lower = ArrayList<ScanPoint>()
        for (p in sorted) {
            while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0f) {
                lower.removeAt(lower.size - 1)
            }
            lower.add(p)
        }
        val upper = ArrayList<ScanPoint>()
        for (i in sorted.indices.reversed()) {
            val p = sorted[i]
            while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0f) {
                upper.removeAt(upper.size - 1)
            }
            upper.add(p)
        }
        lower.removeAt(lower.size - 1)
        upper.removeAt(upper.size - 1)
        return lower + upper
    }
}
