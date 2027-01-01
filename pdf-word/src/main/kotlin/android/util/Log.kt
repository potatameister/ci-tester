package android.util

/** Desktop-JVM stand-in for android.util.Log. */
object Log {
    @JvmStatic
    fun v(tag: String, msg: String): Int = 0

    @JvmStatic
    fun v(tag: String, msg: String, tr: Throwable?): Int = 0

    @JvmStatic
    fun d(tag: String, msg: String): Int = 0

    @JvmStatic
    fun d(tag: String, msg: String, tr: Throwable?): Int = 0

    @JvmStatic
    fun i(tag: String, msg: String): Int = 0

    @JvmStatic
    fun i(tag: String, msg: String, tr: Throwable?): Int = 0

    @JvmStatic
    fun w(tag: String, msg: String): Int {
        System.err.println("W/$tag: $msg")
        return 0
    }

    @JvmStatic
    fun w(tag: String, msg: String, tr: Throwable?): Int {
        System.err.println("W/$tag: $msg")
        tr?.printStackTrace()
        return 0
    }

    @JvmStatic
    fun e(tag: String, msg: String): Int {
        System.err.println("E/$tag: $msg")
        return 0
    }

    @JvmStatic
    fun e(tag: String, msg: String, tr: Throwable?): Int {
        System.err.println("E/$tag: $msg")
        tr?.printStackTrace()
        return 0
    }
}
