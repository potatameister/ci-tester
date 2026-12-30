package android.os

/** Minimal stub for android.os.Build used by PDFBox-Android configuration checks. */
object Build {
    object VERSION {
        @JvmField
        var SDK_INT: Int = 34
    }

    object VERSION_CODES {
        const val LOLLIPOP: Int = 21
        const val M: Int = 23
        const val N: Int = 24
        const val O: Int = 26
        const val P: Int = 28
        const val Q: Int = 29
        const val R: Int = 30
        const val S: Int = 31
        const val TIRAMISU: Int = 33
        const val UPSIDE_DOWN_CAKE: Int = 34
    }
}
