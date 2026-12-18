package com.yondaramadani.myscanner.scan

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.min

object BookSplitter {
    fun splitQuad(quad: Quad): Pair<Quad, Quad> {
        val ordered = quad.ordered()
        val midTop = midpoint(ordered.tl, ordered.tr)
        val midBottom = midpoint(ordered.bl, ordered.br)
        val left = Quad(ordered.tl, midTop, midBottom, ordered.bl).ordered()
        val right = Quad(midTop, ordered.tr, ordered.br, midBottom).ordered()
        return left to right
    }

    fun spineX(bitmap: Bitmap, quad: Quad): Float {
        val ordered = quad.ordered()
        val left = min(ordered.tl.x, ordered.bl.x)
        val right = max(ordered.tr.x, ordered.br.x)
        val top = min(ordered.tl.y, ordered.tr.y).toInt().coerceIn(0, bitmap.height - 1)
        val bottom = max(ordered.bl.y, ordered.br.y).toInt().coerceIn(0, bitmap.height - 1)
        val start = (left + (right - left) * 0.35f).toInt().coerceIn(0, bitmap.width - 1)
        val end = (left + (right - left) * 0.65f).toInt().coerceIn(start + 1, bitmap.width - 1)
        var bestX = ((left + right) / 2f)
        var bestScore = Float.MAX_VALUE
        val stepY = max(1, (bottom - top) / 48)
        for (x in start..end) {
            var sum = 0f
            var count = 0
            var y = top
            while (y <= bottom) {
                val c = bitmap.getPixel(x, y)
                val r = (c shr 16) and 0xff
                val g = (c shr 8) and 0xff
                val b = c and 0xff
                sum += (r * 30 + g * 59 + b * 11) / 100f
                count++
                y += stepY
            }
            val score = sum / count.coerceAtLeast(1)
            if (score < bestScore) {
                bestScore = score
                bestX = x.toFloat()
            }
        }
        return bestX
    }

    fun splitBySpine(quad: Quad, spineX: Float): Pair<Quad, Quad> {
        val ordered = quad.ordered()
        val tTop = ((spineX - ordered.tl.x) / (ordered.tr.x - ordered.tl.x).coerceAtLeast(1f)).coerceIn(0.28f, 0.72f)
        val tBot = ((spineX - ordered.bl.x) / (ordered.br.x - ordered.bl.x).coerceAtLeast(1f)).coerceIn(0.28f, 0.72f)
        val midTop = lerp(ordered.tl, ordered.tr, tTop)
        val midBottom = lerp(ordered.bl, ordered.br, tBot)
        return Quad(ordered.tl, midTop, midBottom, ordered.bl).ordered() to
            Quad(midTop, ordered.tr, ordered.br, midBottom).ordered()
    }

    private fun midpoint(a: ScanPoint, b: ScanPoint) = ScanPoint((a.x + b.x) / 2f, (a.y + b.y) / 2f)

    private fun lerp(a: ScanPoint, b: ScanPoint, t: Float) = ScanPoint(
        a.x + (b.x - a.x) * t,
        a.y + (b.y - a.y) * t,
    )
}
