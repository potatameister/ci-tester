package android.graphics

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Desktop-JVM stand-in for android.graphics.Region (bounds approximation). */
class Region {
    private var left: Int = 0
    private var top: Int = 0
    private var right: Int = 0
    private var bottom: Int = 0

    constructor()

    constructor(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    constructor(rect: Rect) {
        this.left = rect.left
        this.top = rect.top
        this.right = rect.right
        this.bottom = rect.bottom
    }

    constructor(src: Region) {
        this.left = src.left
        this.top = src.top
        this.right = src.right
        this.bottom = src.bottom
    }

    fun isEmpty(): Boolean = left >= right || top >= bottom

    val bounds: Rect
        get() = Rect(left, top, right, bottom)

    fun getBounds(out: Rect): Boolean {
        out.set(left, top, right, bottom)
        return !isEmpty()
    }

    fun set(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    fun set(rect: Rect) {
        set(rect.left, rect.top, rect.right, rect.bottom)
    }

    fun set(region: Region) {
        set(region.left, region.top, region.right, region.bottom)
    }

    fun setPath(path: Path, clip: Region?): Boolean {
        val pathBounds = RectF()
        path.computeBounds(pathBounds, true)
        if (pathBounds.width() <= 0f || pathBounds.height() <= 0f) {
            set(0, 0, 0, 0)
            return false
        }
        var l = floor(pathBounds.left.toDouble()).toInt()
        var t = floor(pathBounds.top.toDouble()).toInt()
        var r = ceil(pathBounds.right.toDouble()).toInt()
        var b = ceil(pathBounds.bottom.toDouble()).toInt()
        if (clip != null && !clip.isEmpty()) {
            l = max(l, clip.left)
            t = max(t, clip.top)
            r = min(r, clip.right)
            b = min(b, clip.bottom)
        }
        set(l, t, r, b)
        return !isEmpty()
    }

    fun getBoundaryPath(): Path {
        val path = Path()
        if (!isEmpty()) {
            path.setRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
        }
        return path
    }

    fun op(rect: Rect, op: Op): Boolean {
        val other = Region(rect)
        return op(other, op)
    }

    fun op(other: Region, op: Op): Boolean {
        val l: Int
        val t: Int
        val r: Int
        val b: Int
        when (op) {
            Op.INTERSECT -> {
                l = max(left, other.left)
                t = max(top, other.top)
                r = min(right, other.right)
                b = min(bottom, other.bottom)
            }
            Op.UNION, Op.XOR -> {
                l = min(left, other.left)
                t = min(top, other.top)
                r = max(right, other.right)
                b = max(bottom, other.bottom)
            }
            Op.DIFFERENCE, Op.REVERSE_DIFFERENCE -> {
                l = left
                t = top
                r = right
                b = bottom
            }
        }
        set(l, t, r, b)
        return !isEmpty()
    }

    enum class Op { DIFFERENCE, INTERSECT, UNION, XOR, REVERSE_DIFFERENCE }
}
