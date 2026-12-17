package com.yondaramadani.myscanner.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.max
import kotlin.math.roundToInt

object PerspectiveCorrector {
    fun warp(source: Bitmap, quad: Quad, maxSide: Int = 2000): Bitmap {
        val ordered = quad.ordered().clamped(source.width.toFloat(), source.height.toFloat())
        val widthTop = ordered.tl.distanceTo(ordered.tr)
        val widthBottom = ordered.bl.distanceTo(ordered.br)
        val heightLeft = ordered.tl.distanceTo(ordered.bl)
        val heightRight = ordered.tr.distanceTo(ordered.br)
        var outW = max(widthTop, widthBottom).roundToInt().coerceAtLeast(32)
        var outH = max(heightLeft, heightRight).roundToInt().coerceAtLeast(32)
        val longest = max(outW, outH)
        if (longest > maxSide) {
            val scale = maxSide.toFloat() / longest.toFloat()
            outW = max(32, (outW * scale).roundToInt())
            outH = max(32, (outH * scale).roundToInt())
        }

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val matrix = Matrix()
        val src = floatArrayOf(
            ordered.tl.x, ordered.tl.y,
            ordered.tr.x, ordered.tr.y,
            ordered.br.x, ordered.br.y,
            ordered.bl.x, ordered.bl.y,
        )
        val dst = floatArrayOf(
            0f, 0f,
            outW.toFloat(), 0f,
            outW.toFloat(), outH.toFloat(),
            0f, outH.toFloat(),
        )
        if (matrix.setPolyToPoly(src, 0, dst, 0, 4)) {
            canvas.drawBitmap(source, matrix, paint)
        } else {
            canvas.drawBitmap(source, null, Rect(0, 0, outW, outH), paint)
        }
        return output
    }
}
