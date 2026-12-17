package com.yondaramadani.myscanner.scan

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object LiveFrame {
    fun uprightBitmap(image: ImageProxy, maxSide: Int = 480): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val width = image.width
        val height = image.height
        val pixels = IntArray(width * height)
        val row = ByteArray(rowStride)
        buffer.rewind()
        for (y in 0 until height) {
            val rowStart = y * rowStride
            if (rowStart >= buffer.capacity()) break
            buffer.position(rowStart)
            val toRead = min(rowStride, buffer.remaining())
            buffer.get(row, 0, toRead)
            for (x in 0 until width) {
                val value = row[(x * pixelStride).coerceAtMost(row.size - 1)].toInt() and 0xff
                pixels[y * width + x] = (0xff shl 24) or (value shl 16) or (value shl 8) or value
            }
        }
        val raw = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        raw.setPixels(pixels, 0, width, 0, 0, width, height)
        val rotated = BitmapIO.rotate(raw, image.imageInfo.rotationDegrees)
        if (rotated !== raw) raw.recycle()
        val longest = max(rotated.width, rotated.height).coerceAtLeast(1)
        if (longest <= maxSide) return rotated
        val scale = maxSide.toFloat() / longest.toFloat()
        val w = max(1, (rotated.width * scale).roundToInt())
        val h = max(1, (rotated.height * scale).roundToInt())
        val scaled = Bitmap.createScaledBitmap(rotated, w, h, true)
        if (scaled !== rotated) rotated.recycle()
        return scaled
    }
}
