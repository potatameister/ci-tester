package android.graphics

import kotlin.math.max
import kotlin.math.min

/** Desktop-JVM stand-in for android.graphics.Rect. */
class Rect {
    @JvmField
    var left: Int = 0

    @JvmField
    var top: Int = 0

    @JvmField
    var right: Int = 0

    @JvmField
    var bottom: Int = 0

    constructor()

    constructor(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    constructor(src: Rect) {
        this.left = src.left
        this.top = src.top
        this.right = src.right
        this.bottom = src.bottom
    }

    fun width(): Int = right - left

    fun height(): Int = bottom - top

    fun isEmpty(): Boolean = left >= right || top >= bottom

    fun centerX(): Int = (left + right) shr 1

    fun centerY(): Int = (top + bottom) shr 1

    fun set(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }

    fun set(src: Rect) {
        this.left = src.left
        this.top = src.top
        this.right = src.right
        this.bottom = src.bottom
    }

    fun setEmpty() {
        left = 0
        top = 0
        right = 0
        bottom = 0
    }

    fun contains(x: Int, y: Int): Boolean = left < right && top < bottom && x >= left && x < right && y >= top && y < bottom

    fun contains(r: Rect): Boolean = left < r.left && top < r.top && right > r.right && bottom > r.bottom

    fun intersect(r: Rect): Boolean {
        if (left < r.right && r.left < right && top < r.bottom && r.top < bottom) {
            left = max(left, r.left)
            top = max(top, r.top)
            right = min(right, r.right)
            bottom = min(bottom, r.bottom)
            return true
        }
        return false
    }

    fun intersect(left: Int, top: Int, right: Int, bottom: Int): Boolean =
        intersect(Rect(left, top, right, bottom))

    fun union(r: Rect) {
        if (isEmpty()) {
            set(r)
        } else if (!r.isEmpty()) {
            left = min(left, r.left)
            top = min(top, r.top)
            right = max(right, r.right)
            bottom = max(bottom, r.bottom)
        }
    }

    fun union(left: Int, top: Int, right: Int, bottom: Int) {
        union(Rect(left, top, right, bottom))
    }

    fun offset(dx: Int, dy: Int) {
        left += dx
        top += dy
        right += dx
        bottom += dy
    }

    fun inset(dx: Int, dy: Int) {
        left += dx
        top += dy
        right -= dx
        bottom -= dy
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Rect) return false
        return left == other.left && top == other.top && right == other.right && bottom == other.bottom
    }

    override fun hashCode(): Int {
        var result = left
        result = 31 * result + top
        result = 31 * result + right
        result = 31 * result + bottom
        return result
    }

    override fun toString(): String = "Rect($left, $top - $right, $bottom)"
}
