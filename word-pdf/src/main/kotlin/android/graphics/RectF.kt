package android.graphics

import kotlin.math.max
import kotlin.math.min

/** Desktop-JVM stand-in for android.graphics.RectF. */
class RectF {
    @JvmField
    var left: Float = 0f

    @JvmField
    var top: Float = 0f

    @JvmField
    var right: Float = 0f

    @JvmField
    var bottom: Float = 0f

    constructor()

    constructor(left: Float, top: Float, right: Float, bottom: Float) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    constructor(src: RectF) {
        this.left = src.left
        this.top = src.top
        this.right = src.right
        this.bottom = src.bottom
    }

    constructor(src: Rect) {
        this.left = src.left.toFloat()
        this.top = src.top.toFloat()
        this.right = src.right.toFloat()
        this.bottom = src.bottom.toFloat()
    }

    fun width(): Float = right - left

    fun height(): Float = bottom - top

    fun centerX(): Float = (left + right) * 0.5f

    fun centerY(): Float = (top + bottom) * 0.5f

    fun isEmpty(): Boolean = left >= right || top >= bottom

    fun set(left: Float, top: Float, right: Float, bottom: Float) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    fun set(src: RectF) {
        this.left = src.left
        this.top = src.top
        this.right = src.right
        this.bottom = src.bottom
    }

    fun set(src: Rect) {
        this.left = src.left.toFloat()
        this.top = src.top.toFloat()
        this.right = src.right.toFloat()
        this.bottom = src.bottom.toFloat()
    }

    fun setEmpty() {
        left = 0f
        top = 0f
        right = 0f
        bottom = 0f
    }

    fun contains(x: Float, y: Float): Boolean = left < right && top < bottom && x >= left && x < right && y >= top && y < bottom

    fun contains(r: RectF): Boolean = left < r.left && top < r.top && right > r.right && bottom > r.bottom

    fun contains(left: Float, top: Float, right: Float, bottom: Float): Boolean =
        this.left < right && left < this.right && this.top < bottom && top < this.bottom

    fun intersect(r: RectF): Boolean {
        if (left < r.right && r.left < right && top < r.bottom && r.top < bottom) {
            left = max(left, r.left)
            top = max(top, r.top)
            right = min(right, r.right)
            bottom = min(bottom, r.bottom)
            return true
        }
        return false
    }

    fun intersect(left: Float, top: Float, right: Float, bottom: Float): Boolean =
        intersect(RectF(left, top, right, bottom))

    fun union(r: RectF) {
        if (isEmpty()) {
            set(r)
        } else if (!r.isEmpty()) {
            left = min(left, r.left)
            top = min(top, r.top)
            right = max(right, r.right)
            bottom = max(bottom, r.bottom)
        }
    }

    fun union(left: Float, top: Float, right: Float, bottom: Float) {
        union(RectF(left, top, right, bottom))
    }

    /** Android RectF.union(float x, float y): expand to include the point. */
    fun union(x: Float, y: Float) {
        if (isEmpty()) {
            left = x
            top = y
            right = x
            bottom = y
        } else {
            left = min(left, x)
            top = min(top, y)
            right = max(right, x)
            bottom = max(bottom, y)
        }
    }

    fun offset(dx: Float, dy: Float) {
        left += dx
        top += dy
        right += dx
        bottom += dy
    }

    fun inset(dx: Float, dy: Float) {
        left += dx
        top += dy
        right -= dx
        bottom -= dy
    }

    fun round(out: Rect) {
        out.left = Math.round(left)
        out.top = Math.round(top)
        out.right = Math.round(right)
        out.bottom = Math.round(bottom)
    }

    fun roundOut(out: Rect) {
        out.left = kotlin.math.floor(left.toDouble()).toInt()
        out.top = kotlin.math.floor(top.toDouble()).toInt()
        out.right = kotlin.math.ceil(right.toDouble()).toInt()
        out.bottom = kotlin.math.ceil(bottom.toDouble()).toInt()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RectF) return false
        return left == other.left && top == other.top && right == other.right && bottom == other.bottom
    }

    override fun hashCode(): Int {
        var result = left.hashCode()
        result = 31 * result + top.hashCode()
        result = 31 * result + right.hashCode()
        result = 31 * result + bottom.hashCode()
        return result
    }

    override fun toString(): String = "RectF($left, $top, $right, $bottom)"
}
