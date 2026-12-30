package android.graphics.pdf

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect

/**
 * Compile-only stub for android.graphics.pdf.PdfRenderer.
 * The harness supplies page bitmaps from pypdfium2 PNGs instead of using
 * Android's native PdfRenderer.
 */
class PdfRenderer {
    val pageCount: Int
        get() = 0

    fun openPage(index: Int): Page {
        throw UnsupportedOperationException("PdfRenderer is not available on desktop JVM")
    }

    fun close() {
    }

    class Page {
        val width: Int
            get() = 0

        val height: Int
            get() = 0

        fun render(bitmap: Bitmap, destClip: Rect?, transform: Matrix?, renderMode: Int) {
            throw UnsupportedOperationException("PdfRenderer.Page is not available on desktop JVM")
        }

        fun close() {
        }

        companion object {
            const val RENDER_MODE_FOR_DISPLAY: Int = 0
            const val RENDER_MODE_FOR_PRINT: Int = 1
        }
    }
}
