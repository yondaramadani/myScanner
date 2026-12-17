package com.yondaramadani.myscanner.scan

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class ScanPoint(val x: Float, val y: Float) {
    fun distanceTo(other: ScanPoint): Float = hypot(x - other.x, y - other.y)
}

data class Quad(
    val tl: ScanPoint,
    val tr: ScanPoint,
    val br: ScanPoint,
    val bl: ScanPoint,
) {
    fun points(): List<ScanPoint> = listOf(tl, tr, br, bl)

    fun withPoint(index: Int, point: ScanPoint): Quad = when (index) {
        0 -> copy(tl = point)
        1 -> copy(tr = point)
        2 -> copy(br = point)
        else -> copy(bl = point)
    }

    fun scaled(sx: Float, sy: Float): Quad = Quad(
        tl = ScanPoint(tl.x * sx, tl.y * sy),
        tr = ScanPoint(tr.x * sx, tr.y * sy),
        br = ScanPoint(br.x * sx, br.y * sy),
        bl = ScanPoint(bl.x * sx, bl.y * sy),
    )

    fun clamped(width: Float, height: Float): Quad {
        fun clamp(p: ScanPoint) = ScanPoint(
            p.x.coerceIn(0f, width - 1f),
            p.y.coerceIn(0f, height - 1f),
        )
        return Quad(clamp(tl), clamp(tr), clamp(br), clamp(bl))
    }

    fun ordered(): Quad {
        val pts = points()
        val tl = pts.minBy { it.x + it.y }
        val br = pts.maxBy { it.x + it.y }
        val tr = pts.maxBy { it.x - it.y }
        val bl = pts.minBy { it.x - it.y }
        return Quad(tl, tr, br, bl)
    }

    fun area(): Float {
        val pts = points()
        var sum = 0f
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            sum += a.x * b.y - b.x * a.y
        }
        return kotlin.math.abs(sum) / 2f
    }

    fun isUsable(
        width: Int,
        height: Int,
        minRatio: Float = 0.08f,
        minSideFraction: Float = 0.12f,
    ): Boolean {
        val imageArea = width.toFloat() * height.toFloat()
        if (imageArea <= 0f) return false
        val ratio = area() / imageArea
        if (ratio < minRatio || ratio > 0.98f) return false
        val sides = listOf(
            tl.distanceTo(tr),
            tr.distanceTo(br),
            br.distanceTo(bl),
            bl.distanceTo(tl),
        )
        val minSide = min(width, height) * minSideFraction
        if (sides.any { it < minSide }) return false
        return true
    }

    companion object {
        fun inset(width: Int, height: Int, fraction: Float): Quad {
            val dx = width * fraction
            val dy = height * fraction
            return Quad(
                tl = ScanPoint(dx, dy),
                tr = ScanPoint(width - 1f - dx, dy),
                br = ScanPoint(width - 1f - dx, height - 1f - dy),
                bl = ScanPoint(dx, height - 1f - dy),
            )
        }

        fun fromCorners(corners: List<ScanPoint>): Quad {
            require(corners.size == 4)
            return Quad(corners[0], corners[1], corners[2], corners[3]).ordered()
        }
    }
}

internal fun maxSide(width: Int, height: Int): Int = max(width, height)
