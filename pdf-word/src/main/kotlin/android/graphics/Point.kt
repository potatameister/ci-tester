package android.graphics

/** Desktop-JVM stand-in for android.graphics.Point. */
class Point {
    @JvmField
    var x: Int = 0

    @JvmField
    var y: Int = 0

    constructor()

    constructor(x: Int, y: Int) {
        this.x = x
        this.y = y
    }

    constructor(src: Point) {
        this.x = src.x
        this.y = src.y
    }

    fun set(x: Int, y: Int) {
        this.x = x
        this.y = y
    }

    fun set(src: Point) {
        this.x = src.x
        this.y = src.y
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Point) return false
        return x == other.x && y == other.y
    }

    override fun hashCode(): Int = 31 * x + y

    override fun toString(): String = "Point($x, $y)"
}
