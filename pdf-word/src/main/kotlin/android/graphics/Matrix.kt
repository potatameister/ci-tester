package android.graphics

/** Minimal 3x3 affine matrix shim matching Android's value layout. */
class Matrix {
    private val values = floatArrayOf(
        1f, 0f, 0f,
        0f, 1f, 0f,
        0f, 0f, 1f
    )

    fun setValues(values: FloatArray) {
        require(values.size >= 9) { "Matrix values need 9 elements" }
        for (i in 0 until 9) this.values[i] = values[i]
    }

    fun getValues(values: FloatArray) {
        require(values.size >= 9) { "Matrix values need 9 elements" }
        for (i in 0 until 9) values[i] = this.values[i]
    }

    fun reset() {
        values[0] = 1f; values[1] = 0f; values[2] = 0f
        values[3] = 0f; values[4] = 1f; values[5] = 0f
        values[6] = 0f; values[7] = 0f; values[8] = 1f
    }

    fun set(src: Matrix) {
        for (i in 0 until 9) values[i] = src.values[i]
    }

    fun mapPoint(x: Float, y: Float): PointF {
        val xp = values[0] * x + values[1] * y + values[2]
        val yp = values[3] * x + values[4] * y + values[5]
        val wp = values[6] * x + values[7] * y + values[8]
        return if (wp != 0f && wp != 1f) PointF(xp / wp, yp / wp) else PointF(xp, yp)
    }

    fun mapPoints(pts: FloatArray) {
        var i = 0
        while (i + 1 < pts.size) {
            val x = pts[i]
            val y = pts[i + 1]
            val xp = values[0] * x + values[1] * y + values[2]
            val yp = values[3] * x + values[4] * y + values[5]
            val wp = values[6] * x + values[7] * y + values[8]
            if (wp != 0f && wp != 1f) {
                pts[i] = xp / wp
                pts[i + 1] = yp / wp
            } else {
                pts[i] = xp
                pts[i + 1] = yp
            }
            i += 2
        }
    }

    fun isIdentity(): Boolean {
        for (i in 0 until 9) {
            val expected = if (i == 0 || i == 4 || i == 8) 1f else 0f
            if (values[i] != expected) return false
        }
        return true
    }

    internal fun multiply(right: Matrix): Matrix {
        val result = Matrix()
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                var sum = 0f
                for (k in 0 until 3) {
                    sum += values[row * 3 + k] * right.values[k * 3 + col]
                }
                result.values[row * 3 + col] = sum
            }
        }
        return result
    }

    internal fun invert(): Boolean {
        val a = values[0]; val b = values[1]; val c = values[2]
        val d = values[3]; val e = values[4]; val f = values[5]
        val g = values[6]; val h = values[7]; val i = values[8]
        val det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
        if (det == 0f || !det.isFinite()) return false
        val inv = 1f / det
        values[0] = (e * i - f * h) * inv
        values[1] = (c * h - b * i) * inv
        values[2] = (b * f - c * e) * inv
        values[3] = (f * g - d * i) * inv
        values[4] = (a * i - c * g) * inv
        values[5] = (c * d - a * f) * inv
        values[6] = (d * h - e * g) * inv
        values[7] = (b * g - a * h) * inv
        values[8] = (a * e - b * d) * inv
        return true
    }

    internal fun copy(): Matrix {
        val m = Matrix()
        m.set(this)
        return m
    }

    companion object {
        internal fun translation(dx: Float, dy: Float): Matrix {
            val m = Matrix()
            m.values[2] = dx
            m.values[5] = dy
            return m
        }

        internal fun scaling(sx: Float, sy: Float): Matrix {
            val m = Matrix()
            m.values[0] = sx
            m.values[4] = sy
            return m
        }

        internal fun rotation(degrees: Float): Matrix {
            val rad = Math.toRadians(degrees.toDouble())
            val cos = kotlin.math.cos(rad).toFloat()
            val sin = kotlin.math.sin(rad).toFloat()
            val m = Matrix()
            m.values[0] = cos
            m.values[1] = -sin
            m.values[3] = sin
            m.values[4] = cos
            return m
        }
    }
}
