package android.graphics

import kotlin.math.max
import kotlin.math.min

/**
 * Desktop-JVM stand-in for android.graphics.Path.
 * Geometry is approximated by its points/bounds, which is sufficient for
 * PDFBox clipping and figure-box extraction.
 */
class Path {
    enum class FillType { WINDING, EVEN_ODD, INVERSE_WINDING, INVERSE_EVEN_ODD }

    enum class Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE }

    private val points = ArrayList<PointF>()

    var fillType: FillType = FillType.WINDING

    constructor()

    constructor(src: Path) {
        fillType = src.fillType
        for (p in src.points) points.add(PointF(p))
    }

    fun reset() {
        points.clear()
    }

    fun rewind() {
        points.clear()
    }

    fun isEmpty(): Boolean = points.isEmpty()

    fun moveTo(x: Float, y: Float) {
        if (x.isFinite() && y.isFinite()) points.add(PointF(x, y))
    }

    fun lineTo(x: Float, y: Float) {
        if (x.isFinite() && y.isFinite()) points.add(PointF(x, y))
    }

    fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) {
        if (x1.isFinite() && y1.isFinite()) points.add(PointF(x1, y1))
        if (x2.isFinite() && y2.isFinite()) points.add(PointF(x2, y2))
    }

    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        if (x1.isFinite() && y1.isFinite()) points.add(PointF(x1, y1))
        if (x2.isFinite() && y2.isFinite()) points.add(PointF(x2, y2))
        if (x3.isFinite() && y3.isFinite()) points.add(PointF(x3, y3))
    }

    fun close() {
        // Bounds-based approximation does not need explicit contour closing.
    }

    fun addPath(path: Path) {
        for (p in path.points) points.add(PointF(p))
    }

    fun transform(matrix: Matrix) {
        for (p in points) {
            val mapped = matrix.mapPoint(p.x, p.y)
            p.x = mapped.x
            p.y = mapped.y
        }
    }

    fun computeBounds(bounds: RectF, exact: Boolean) {
        if (points.isEmpty()) {
            bounds.setEmpty()
            return
        }
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (p in points) {
            if (!p.x.isFinite() || !p.y.isFinite()) continue
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        if (minX == Float.POSITIVE_INFINITY) {
            bounds.setEmpty()
        } else {
            bounds.set(minX, minY, maxX, maxY)
        }
    }

    fun isRect(rect: RectF): Boolean {
        if (points.isEmpty()) return false
        val b = RectF()
        computeBounds(b, true)
        rect.set(b)
        if (b.width() <= 0f || b.height() <= 0f) return false
        // A path built from a rectangle consists of exactly its four corners.
        if (points.size != 4) return false
        val eps = 0.01f
        val corners = booleanArrayOf(false, false, false, false)
        for (p in points) {
            if (kotlin.math.abs(p.x - b.left) <= eps && kotlin.math.abs(p.y - b.top) <= eps) corners[0] = true
            if (kotlin.math.abs(p.x - b.right) <= eps && kotlin.math.abs(p.y - b.top) <= eps) corners[1] = true
            if (kotlin.math.abs(p.x - b.right) <= eps && kotlin.math.abs(p.y - b.bottom) <= eps) corners[2] = true
            if (kotlin.math.abs(p.x - b.left) <= eps && kotlin.math.abs(p.y - b.bottom) <= eps) corners[3] = true
        }
        return corners.all { it }
    }

    fun op(path: Path, op: Op): Boolean {
        val a = RectF()
        val b = RectF()
        computeBounds(a, true)
        path.computeBounds(b, true)
        val result = when (op) {
            Op.INTERSECT -> RectF(
                max(a.left, b.left),
                max(a.top, b.top),
                min(a.right, b.right),
                min(a.bottom, b.bottom)
            )
            Op.UNION, Op.XOR -> RectF(
                min(a.left, b.left),
                min(a.top, b.top),
                max(a.right, b.right),
                max(a.bottom, b.bottom)
            )
            Op.DIFFERENCE, Op.REVERSE_DIFFERENCE -> RectF(a)
        }
        reset()
        if (result.width() <= 0f || result.height() <= 0f) return false
        setRect(result.left, result.top, result.right, result.bottom)
        return true
    }

    internal fun setRect(left: Float, top: Float, right: Float, bottom: Float) {
        points.clear()
        moveTo(left, top)
        lineTo(right, top)
        lineTo(right, bottom)
        lineTo(left, bottom)
        close()
    }

    internal fun pointList(): List<PointF> = points
}
