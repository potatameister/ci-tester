package android.graphics

import kotlin.math.sqrt

/** Desktop-JVM stand-in for android.graphics.PointF. */
class PointF {
    @JvmField
    var x: Float = 0f

    @JvmField
    var y: Float = 0f

    constructor()

    constructor(x: Float, y: Float) {
        this.x = x
        this.y = y
    }

    constructor(src: PointF) {
        this.x = src.x
        this.y = src.y
    }

    fun set(x: Float, y: Float) {
        this.x = x
        this.y = y
    }

    fun set(src: PointF) {
        this.x = src.x
        this.y = src.y
    }

    fun length(): Float = sqrt(x * x + y * y)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PointF) return false
        return x == other.x && y == other.y
    }

    override fun hashCode(): Int {
        var result = x.hashCode()
        result = 31 * result + y.hashCode()
        return result
    }

    override fun toString(): String = "PointF($x, $y)"
}
