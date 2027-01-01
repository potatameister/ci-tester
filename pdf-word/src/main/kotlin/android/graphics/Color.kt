package android.graphics

/**
 * Desktop-JVM stand-in for android.graphics.Color.
 * Colors are standard Android ARGB ints (0xAARRGGBB).
 */
object Color {
    const val BLACK: Int = -0x1000000
    const val DKGRAY: Int = -0xbbbbbc
    const val GRAY: Int = -0x777778
    const val LTGRAY: Int = -0x333334
    const val WHITE: Int = -1
    const val RED: Int = -0x10000
    const val GREEN: Int = -0xff0100
    const val BLUE: Int = -0xffff01
    const val YELLOW: Int = -0x100
    const val CYAN: Int = -0xff0001
    const val MAGENTA: Int = -0xff01
    const val TRANSPARENT: Int = 0

    @JvmStatic
    fun alpha(color: Int): Int = (color ushr 24) and 0xFF

    @JvmStatic
    fun red(color: Int): Int = (color shr 16) and 0xFF

    @JvmStatic
    fun green(color: Int): Int = (color shr 8) and 0xFF

    @JvmStatic
    fun blue(color: Int): Int = color and 0xFF

    @JvmStatic
    fun rgb(red: Int, green: Int, blue: Int): Int =
        argb(0xFF, red, green, blue)

    @JvmStatic
    fun argb(alpha: Int, red: Int, green: Int, blue: Int): Int =
        ((alpha and 0xFF) shl 24) or
            ((red and 0xFF) shl 16) or
            ((green and 0xFF) shl 8) or
            (blue and 0xFF)
}
