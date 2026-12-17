package com.yondaramadani.myscanner.scan

object IdCardGuide {
    const val ASPECT = 85.6f / 53.98f

    fun overlayQuad(width: Int, height: Int): Quad {
        val maxW = width * 0.82f
        val maxH = height * 0.42f
        var cardW = maxW
        var cardH = cardW / ASPECT
        if (cardH > maxH) {
            cardH = maxH
            cardW = cardH * ASPECT
        }
        val left = (width - cardW) / 2f
        val top = (height - cardH) / 2f
        return Quad(
            tl = ScanPoint(left, top),
            tr = ScanPoint(left + cardW, top),
            br = ScanPoint(left + cardW, top + cardH),
            bl = ScanPoint(left, top + cardH),
        )
    }

    fun prefer(detected: Quad?, width: Int, height: Int): Quad {
        val guide = overlayQuad(width, height)
        if (detected == null || !detected.isUsable(width, height)) return guide
        val w = (detected.tl.distanceTo(detected.tr) + detected.bl.distanceTo(detected.br)) / 2f
        val h = (detected.tl.distanceTo(detected.bl) + detected.tr.distanceTo(detected.br)) / 2f
        val aspect = maxOf(w, h) / minOf(w, h).coerceAtLeast(1f)
        return if (aspect in 1.25f..1.95f) detected.ordered() else guide
    }
}
