package android.graphics

/** Minimal stub for android.graphics.ColorSpace referenced by PDFBox Bitmap APIs. */
open class ColorSpace {
    open fun getComponentCount(): Int = 1

    open fun getMinValue(component: Int): Float = 0f

    open fun getMaxValue(component: Int): Float = 255f
}
