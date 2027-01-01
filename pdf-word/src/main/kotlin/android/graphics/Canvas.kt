package android.graphics

import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Desktop-JVM stand-in for android.graphics.Canvas.
 * Implements the subset of drawing operations used by PaperKnife's DOCX
 * exporter and PDFBox-Android's image decoding/fallback renderer.
 */
class Canvas(private val target: Bitmap) {
    private class State(val matrix: Matrix, val clip: Rect)

    private var matrix: Matrix = Matrix()
    private var clip: Rect = Rect(0, 0, target.width, target.height)
    private val stack = ArrayDeque<State>()

    fun save(): Int {
        stack.addLast(State(matrix.copy(), Rect(clip)))
        return stack.size
    }

    fun restore() {
        if (stack.isNotEmpty()) {
            val state = stack.removeLast()
            matrix = state.matrix
            clip = state.clip
        }
    }

    fun restoreToCount(saveCount: Int) {
        while (stack.isNotEmpty() && stack.size >= saveCount) {
            val state = stack.removeLast()
            matrix = state.matrix
            clip = state.clip
        }
    }

    fun translate(dx: Float, dy: Float) {
        matrix = matrix.multiply(Matrix.translation(dx, dy))
    }

    fun scale(sx: Float, sy: Float) {
        matrix = matrix.multiply(Matrix.scaling(sx, sy))
    }

    fun rotate(degrees: Float) {
        matrix = matrix.multiply(Matrix.rotation(degrees))
    }

    fun rotate(degrees: Float, px: Float, py: Float) {
        matrix = matrix
            .multiply(Matrix.translation(px, py))
            .multiply(Matrix.rotation(degrees))
            .multiply(Matrix.translation(-px, -py))
    }

    fun setMatrix(matrix: Matrix?) {
        this.matrix = matrix?.copy() ?: Matrix()
    }

    fun getMatrix(): Matrix = matrix.copy()

    fun drawColor(color: Int) {
        val pixels = target.pixelArray()
        val width = target.width
        val left = clip.left.coerceIn(0, width)
        val right = clip.right.coerceIn(0, width)
        val top = clip.top.coerceIn(0, target.height)
        val bottom = clip.bottom.coerceIn(0, target.height)
        val a = (color ushr 24) and 0xFF
        for (y in top until bottom) {
            val row = y * width
            for (x in left until right) {
                val idx = row + x
                pixels[idx] = if (a == 255) color else blendOver(pixels[idx], color, 255)
            }
        }
    }

    fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) {
        if (bitmap.isRecycled) return
        val total = matrix.multiply(Matrix.translation(left, top))
        drawBitmapInternal(bitmap, total, paint)
    }

    fun drawBitmap(bitmap: Bitmap, matrix: Matrix, paint: Paint?) {
        if (bitmap.isRecycled) return
        drawBitmapInternal(bitmap, this.matrix.multiply(matrix), paint)
    }

    private fun drawBitmapInternal(bitmap: Bitmap, total: Matrix, paint: Paint?) {
        if (bitmap.isRecycled) return
        val alphaMul = paint?.getAlpha() ?: 255
        if (alphaMul <= 0) return
        val sw = bitmap.width
        val sh = bitmap.height
        if (sw <= 0 || sh <= 0) return
        val inverse = total.copy()
        if (!inverse.invert()) return
        val corners = floatArrayOf(
            0f, 0f,
            sw.toFloat(), 0f,
            sw.toFloat(), sh.toFloat(),
            0f, sh.toFloat()
        )
        total.mapPoints(corners)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var i = 0
        while (i < 8) {
            val x = corners[i]
            val y = corners[i + 1]
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            i += 2
        }
        var startX = floor(minX).toInt().coerceAtLeast(clip.left).coerceAtLeast(0)
        var startY = floor(minY).toInt().coerceAtLeast(clip.top).coerceAtLeast(0)
        val endX = ceil(maxX).toInt().coerceAtMost(clip.right).coerceAtMost(target.width)
        val endY = ceil(maxY).toInt().coerceAtMost(clip.bottom).coerceAtMost(target.height)
        if (startX >= endX || startY >= endY) return
        val dstPixels = target.pixelArray()
        val dw = target.width
        val srcPixels = bitmap.pixelArray()
        for (y in startY until endY) {
            val row = y * dw
            for (x in startX until endX) {
                val source = inverse.mapPoint(x + 0.5f, y + 0.5f)
                val sx = floor(source.x).toInt()
                val sy = floor(source.y).toInt()
                if (sx < 0 || sy < 0 || sx >= sw || sy >= sh) continue
                val src = srcPixels[sy * sw + sx]
                val idx = row + x
                dstPixels[idx] = blendOver(dstPixels[idx], src, alphaMul)
            }
        }
    }

    fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?) {
        val color = effectivePaintColor(paint)
        val style = paint?.getStyle() ?: Paint.Style.FILL
        val points = floatArrayOf(left, top, right, top, right, bottom, left, bottom)
        matrix.mapPoints(points)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var i = 0
        while (i < 8) {
            minX = min(minX, points[i])
            maxX = max(maxX, points[i])
            minY = min(minY, points[i + 1])
            maxY = max(maxY, points[i + 1])
            i += 2
        }
        val x0 = floor(minX).toInt().coerceAtLeast(max(clip.left, 0)).coerceAtLeast(0)
        val y0 = floor(minY).toInt().coerceAtLeast(max(clip.top, 0)).coerceAtLeast(0)
        val x1 = ceil(maxX).toInt().coerceAtMost(min(clip.right, target.width))
        val y1 = ceil(maxY).toInt().coerceAtMost(min(clip.bottom, target.height))
        if (x0 >= x1 || y0 >= y1) return
        if (style == Paint.Style.FILL || style == Paint.Style.FILL_AND_STROKE) {
            fillRect(x0, y0, x1, y1, color)
        }
        if (style == Paint.Style.STROKE || style == Paint.Style.FILL_AND_STROKE) {
            val thickness = ((paint?.getStrokeWidth() ?: 0f).let { if (it <= 0f) 1f else it }).roundToInt().coerceAtLeast(1)
            fillRect(x0, y0, x1, min(y0 + thickness, y1), color)
            fillRect(x0, max(y1 - thickness, y0), x1, y1, color)
            fillRect(x0, y0, min(x0 + thickness, x1), y1, color)
            fillRect(max(x1 - thickness, x0), y0, x1, y1, color)
        }
    }

    fun drawPath(path: Path, paint: Paint?) {
        val pts = path.pointList()
        if (pts.isEmpty()) return
        val mapped = FloatArray(pts.size * 2)
        for ((index, p) in pts.withIndex()) {
            mapped[index * 2] = p.x
            mapped[index * 2 + 1] = p.y
        }
        matrix.mapPoints(mapped)
        val color = effectivePaintColor(paint)
        val style = paint?.getStyle() ?: Paint.Style.FILL
        if (style == Paint.Style.FILL || style == Paint.Style.FILL_AND_STROKE) {
            fillPolygon(mapped, color)
        }
        if (style == Paint.Style.STROKE || style == Paint.Style.FILL_AND_STROKE) {
            var i = 0
            while (i + 3 < mapped.size) {
                drawLine(
                    mapped[i], mapped[i + 1],
                    mapped[i + 2], mapped[i + 3],
                    color,
                    (paint?.getStrokeWidth() ?: 1f).roundToInt().coerceAtLeast(1)
                )
                i += 2
            }
        }
    }

    fun clipPath(path: Path): Boolean {
        val bounds = RectF()
        path.computeBounds(bounds, true)
        if (bounds.width() <= 0f || bounds.height() <= 0f) {
            clip.set(0, 0, 0, 0)
            return false
        }
        val pts = floatArrayOf(
            bounds.left, bounds.top,
            bounds.right, bounds.top,
            bounds.right, bounds.bottom,
            bounds.left, bounds.bottom
        )
        matrix.mapPoints(pts)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var i = 0
        while (i < 8) {
            minX = min(minX, pts[i])
            maxX = max(maxX, pts[i])
            minY = min(minY, pts[i + 1])
            maxY = max(maxY, pts[i + 1])
            i += 2
        }
        val newLeft = max(clip.left, floor(minX).toInt())
        val newTop = max(clip.top, floor(minY).toInt())
        val newRight = min(clip.right, ceil(maxX).toInt())
        val newBottom = min(clip.bottom, ceil(maxY).toInt())
        clip = Rect(newLeft, newTop, newRight, newBottom)
        return !clip.isEmpty()
    }

    private fun effectivePaintColor(paint: Paint?): Int {
        if (paint == null) return Color.BLACK
        return (paint.getColor() and 0x00FFFFFF) or (paint.getAlpha() shl 24)
    }

    private fun fillRect(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
        val pixels = target.pixelArray()
        val width = target.width
        for (y in y0 until y1) {
            val row = y * width
            for (x in x0 until x1) {
                val idx = row + x
                pixels[idx] = blendOver(pixels[idx], color, 255)
            }
        }
    }

    private fun drawLine(x0: Float, y0: Float, x1: Float, y1: Float, color: Int, thickness: Int) {
        val dx = x1 - x0
        val dy = y1 - y0
        val steps = max(abs(dx), abs(dy)).roundToInt().coerceAtLeast(1)
        val half = (thickness - 1) / 2
        val pixels = target.pixelArray()
        val width = target.width
        for (step in 0..steps) {
            val t = step.toFloat() / steps.toFloat()
            val cx = (x0 + dx * t).roundToInt()
            val cy = (y0 + dy * t).roundToInt()
            for (oy in -half..half) {
                val y = cy + oy
                if (y < clip.top || y >= clip.bottom || y < 0 || y >= target.height) continue
                for (ox in -half..half) {
                    val x = cx + ox
                    if (x < clip.left || x >= clip.right || x < 0 || x >= width) continue
                    val idx = y * width + x
                    pixels[idx] = blendOver(pixels[idx], color, 255)
                }
            }
            if (thickness == 0) break
        }
    }

    private fun fillPolygon(points: FloatArray, color: Int) {
        if (points.size < 6) return
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 1 < points.size) {
            minY = min(minY, points[i + 1])
            maxY = max(maxY, points[i + 1])
            i += 2
        }
        val yStart = max(clip.top, floor(minY).toInt())
        val yEnd = min(clip.bottom - 1, ceil(maxY).toInt())
        if (yStart > yEnd) return
        val intersections = ArrayList<Float>()
        val pixels = target.pixelArray()
        val width = target.width
        for (y in yStart..yEnd) {
            val scanY = y + 0.5f
            intersections.clear()
            val count = points.size / 2
            for (index in 0 until count) {
                val next = (index + 1) % count
                val ax = points[index * 2]
                val ay = points[index * 2 + 1]
                val bx = points[next * 2]
                val by = points[next * 2 + 1]
                if ((ay <= scanY && by > scanY) || (by <= scanY && ay > scanY)) {
                    val t = (scanY - ay) / (by - ay)
                    intersections.add(ax + (bx - ax) * t)
                }
            }
            if (intersections.isEmpty()) continue
            intersections.sort()
            var pair = 0
            while (pair + 1 < intersections.size) {
                val xStart = max(clip.left, ceil(intersections[pair].toDouble()).toInt())
                val xEnd = min(clip.right, ceil(intersections[pair + 1].toDouble()).toInt())
                if (xStart < xEnd) {
                    val row = y * width
                    for (x in xStart until xEnd) {
                        if (x < 0 || x >= width) continue
                        val idx = row + x
                        pixels[idx] = blendOver(pixels[idx], color, 255)
                    }
                }
                pair += 2
            }
        }
    }
}

internal fun blendOver(dst: Int, src: Int, extraAlpha: Int = 255): Int {
    val srcAlpha0 = (src ushr 24) and 0xFF
    if (srcAlpha0 == 0) return dst
    val sa = if (extraAlpha >= 255) srcAlpha0 else (srcAlpha0 * extraAlpha + 127) / 255
    if (sa <= 0) return dst
    val sr = (src ushr 16) and 0xFF
    val sg = (src ushr 8) and 0xFF
    val sb = src and 0xFF
    if (sa >= 255) return (0xFF shl 24) or (sr shl 16) or (sg shl 8) or sb
    val da = (dst ushr 24) and 0xFF
    val dr = (dst ushr 16) and 0xFF
    val dg = (dst ushr 8) and 0xFF
    val db = dst and 0xFF
    val inv = 255 - sa
    val daScaled = (da * inv + 127) / 255
    val outA = sa + daScaled
    if (outA <= 0) return 0
    val r = ((sr * sa + dr * daScaled + outA / 2) / outA).coerceIn(0, 255)
    val g = ((sg * sa + dg * daScaled + outA / 2) / outA).coerceIn(0, 255)
    val b = ((sb * sa + db * daScaled + outA / 2) / outA).coerceIn(0, 255)
    return (outA.coerceIn(0, 255) shl 24) or (r shl 16) or (g shl 8) or b
}
