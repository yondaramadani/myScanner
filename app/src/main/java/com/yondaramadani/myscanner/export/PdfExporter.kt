package com.yondaramadani.myscanner.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import com.yondaramadani.myscanner.scan.BitmapIO
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

object PdfExporter {
    fun write(pages: List<File>, output: File) {
        require(pages.isNotEmpty())
        output.parentFile?.mkdirs()
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, file ->
                val bitmap = BitmapIO.decode(file.absolutePath, 1800)
                val pageWidth = 595
                val pageHeight = (pageWidth.toFloat() * bitmap.height / bitmap.width.toFloat())
                    .toInt()
                    .coerceIn(200, 2400)
                val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
                val page = document.startPage(info)
                drawFitted(page.canvas, bitmap, pageWidth, pageHeight)
                document.finishPage(page)
                bitmap.recycle()
            }
            FileOutputStream(output).use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }

    private fun drawFitted(canvas: Canvas, bitmap: Bitmap, pageWidth: Int, pageHeight: Int) {
        canvas.drawColor(Color.WHITE)
        val scale = min(
            pageWidth.toFloat() / bitmap.width.toFloat(),
            pageHeight.toFloat() / bitmap.height.toFloat(),
        )
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = (pageWidth - drawW) / 2f
        val top = (pageHeight - drawH) / 2f
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)
    }
}
