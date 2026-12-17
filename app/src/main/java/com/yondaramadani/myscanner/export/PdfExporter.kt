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
import kotlin.math.ceil
import kotlin.math.min

data class PdfWriteOptions(
    val pageSize: PdfPageSize = PdfPageSize.A4,
    val compress: Boolean = false,
    val collage: Boolean = false,
    val pageTexts: List<String> = emptyList(),
)

object PdfExporter {
    fun write(pages: List<File>, output: File, options: PdfWriteOptions = PdfWriteOptions()) {
        require(pages.isNotEmpty())
        output.parentFile?.mkdirs()
        val document = PdfDocument()
        try {
            if (options.collage) {
                writeCollage(document, pages, options)
            } else {
                pages.forEachIndexed { index, file ->
                    val maxSide = if (options.compress) 1100 else 1800
                    val bitmap = BitmapIO.decode(file.absolutePath, maxSide)
                    val (pageWidth, pageHeight) = options.pageSize.oriented(bitmap.width, bitmap.height)
                    val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
                    val page = document.startPage(info)
                    drawFitted(page.canvas, bitmap, pageWidth, pageHeight, margin = 18f)
                    drawHiddenText(page.canvas, options.pageTexts.getOrNull(index).orEmpty(), pageWidth)
                    document.finishPage(page)
                    bitmap.recycle()
                }
            }
            FileOutputStream(output).use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }

    private fun writeCollage(document: PdfDocument, pages: List<File>, options: PdfWriteOptions) {
        val size = if (options.pageSize == PdfPageSize.FIT) PdfPageSize.A4 else options.pageSize
        val pageWidth = size.widthPt
        val pageHeight = size.heightPt
        val columns = 2
        val rows = 3
        val perPage = columns * rows
        val chunks = pages.chunked(perPage)
        chunks.forEachIndexed { chunkIndex, chunk ->
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, chunkIndex + 1).create()
            val page = document.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            val margin = 16f
            val gap = 10f
            val cellW = (pageWidth - margin * 2 - gap * (columns - 1)) / columns
            val cellH = (pageHeight - margin * 2 - gap * (rows - 1)) / rows
            chunk.forEachIndexed { index, file ->
                val col = index % columns
                val row = index / columns
                val left = margin + col * (cellW + gap)
                val top = margin + row * (cellH + gap)
                val maxSide = if (options.compress) 700 else 1000
                val bitmap = BitmapIO.decode(file.absolutePath, maxSide)
                drawInCell(canvas, bitmap, left, top, cellW, cellH)
                bitmap.recycle()
            }
            document.finishPage(page)
        }
    }

    private fun drawFitted(canvas: Canvas, bitmap: Bitmap, pageWidth: Int, pageHeight: Int, margin: Float) {
        canvas.drawColor(Color.WHITE)
        val usableW = pageWidth - margin * 2
        val usableH = pageHeight - margin * 2
        val scale = min(usableW / bitmap.width.toFloat(), usableH / bitmap.height.toFloat())
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = (pageWidth - drawW) / 2f
        val top = (pageHeight - drawH) / 2f
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)
    }

    private fun drawInCell(canvas: Canvas, bitmap: Bitmap, left: Float, top: Float, width: Float, height: Float) {
        val scale = min(width / bitmap.width.toFloat(), height / bitmap.height.toFloat())
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val x = left + (width - drawW) / 2f
        val y = top + (height - drawH) / 2f
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(bitmap, null, RectF(x, y, x + drawW, y + drawH), paint)
    }

    private fun drawHiddenText(canvas: Canvas, text: String, pageWidth: Int) {
        if (text.isBlank()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.TRANSPARENT
            textSize = 8f
        }
        val lines = text.lines().take(80)
        var y = 12f
        lines.forEach { line ->
            canvas.drawText(line.take(120), 8f, y, paint)
            y += 10f
            if (y > 40f && pageWidth > 0) {
                // Keep a compact invisible text run; visual scan stays unmarked.
            }
        }
    }

    fun estimatedShareBytes(file: File): Long = if (file.isFile) file.length() else 0L

    fun collagePageCount(pageCount: Int): Int = ceil(pageCount / 6.0).toInt().coerceAtLeast(1)
}
