package com.yondaramadani.myscanner.export

enum class PdfPageSize(val widthPt: Int, val heightPt: Int) {
    FIT(0, 0),
    A4(595, 842),
    A5(420, 595),
    LETTER(612, 792),
    ;

    fun oriented(bitmapWidth: Int, bitmapHeight: Int): Pair<Int, Int> {
        if (this == FIT) {
            val width = 595
            val height = (width.toFloat() * bitmapHeight / bitmapWidth.toFloat())
                .toInt()
                .coerceIn(200, 2400)
            return width to height
        }
        return if (bitmapWidth > bitmapHeight) heightPt to widthPt else widthPt to heightPt
    }
}
