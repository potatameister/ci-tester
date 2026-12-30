package android.graphics

/** Desktop-JVM stand-in for android.graphics.Paint. */
class Paint {
    enum class Style { FILL, STROKE, FILL_AND_STROKE }
    enum class Cap { BUTT, ROUND, SQUARE }
    enum class Join { MITER, ROUND, BEVEL }

    private var colorValue: Int = Color.BLACK
    private var alphaValue: Int = 0xFF
    private var antiAliasValue: Boolean = false
    private var filterBitmapValue: Boolean = false
    private var styleValue: Style = Style.FILL
    private var strokeWidthValue: Float = 0f
    private var strokeMiterValue: Float = 4f
    private var strokeCapValue: Cap = Cap.BUTT
    private var strokeJoinValue: Join = Join.MITER
    private var pathEffectValue: PathEffect? = null

    constructor()

    constructor(flags: Int) {
        applyFlags(flags)
    }

    constructor(src: Paint) {
        colorValue = src.colorValue
        alphaValue = src.alphaValue
        antiAliasValue = src.antiAliasValue
        filterBitmapValue = src.filterBitmapValue
        styleValue = src.styleValue
        strokeWidthValue = src.strokeWidthValue
        strokeMiterValue = src.strokeMiterValue
        strokeCapValue = src.strokeCapValue
        strokeJoinValue = src.strokeJoinValue
        pathEffectValue = src.pathEffectValue
    }

    private fun applyFlags(flags: Int) {
        antiAliasValue = (flags and ANTI_ALIAS_FLAG) != 0
        filterBitmapValue = (flags and FILTER_BITMAP_FLAG) != 0
    }

    fun reset() {
        colorValue = Color.BLACK
        alphaValue = 0xFF
        antiAliasValue = false
        filterBitmapValue = false
        styleValue = Style.FILL
        strokeWidthValue = 0f
        strokeMiterValue = 4f
        strokeCapValue = Cap.BUTT
        strokeJoinValue = Join.MITER
        pathEffectValue = null
    }

    fun setColor(color: Int) {
        colorValue = color
        alphaValue = (color ushr 24) and 0xFF
    }

    fun getColor(): Int = (colorValue and 0x00FFFFFF) or (alphaValue shl 24)

    fun setAlpha(alpha: Int) {
        alphaValue = alpha.coerceIn(0, 255)
    }

    fun getAlpha(): Int = alphaValue

    fun setAntiAlias(antiAlias: Boolean) {
        antiAliasValue = antiAlias
    }

    fun isAntiAlias(): Boolean = antiAliasValue

    fun setFilterBitmap(filter: Boolean) {
        filterBitmapValue = filter
    }

    fun isFilterBitmap(): Boolean = filterBitmapValue

    fun setStyle(style: Style) {
        styleValue = style
    }

    fun getStyle(): Style = styleValue

    fun setStrokeWidth(width: Float) {
        strokeWidthValue = width
    }

    fun getStrokeWidth(): Float = strokeWidthValue

    fun setStrokeMiter(miter: Float) {
        strokeMiterValue = miter
    }

    fun getStrokeMiter(): Float = strokeMiterValue

    fun setStrokeCap(cap: Cap) {
        strokeCapValue = cap
    }

    fun getStrokeCap(): Cap = strokeCapValue

    fun setStrokeJoin(join: Join) {
        strokeJoinValue = join
    }

    fun getStrokeJoin(): Join = strokeJoinValue

    fun setPathEffect(effect: PathEffect?): PathEffect? {
        pathEffectValue = effect
        return effect
    }

    fun getPathEffect(): PathEffect? = pathEffectValue

    companion object {
        const val ANTI_ALIAS_FLAG: Int = 0x01
        const val FILTER_BITMAP_FLAG: Int = 0x02
        const val DITHER_FLAG: Int = 0x04
        const val UNDERLINE_TEXT_FLAG: Int = 0x08
        const val STRIKE_THRU_TEXT_FLAG: Int = 0x10
        const val FAKE_BOLD_TEXT_FLAG: Int = 0x20
        const val LINEAR_TEXT_FLAG: Int = 0x40
        const val SUBPIXEL_TEXT_FLAG: Int = 0x80
        const val EMBEDDED_BITMAP_TEXT_FLAG: Int = 0x100
    }
}
