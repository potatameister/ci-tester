package android.graphics

/** Stub for android.graphics.PathEffect. */
open class PathEffect

/** Stub for android.graphics.DashPathEffect. */
class DashPathEffect(intervals: FloatArray, phase: Float) : PathEffect() {
    val intervals: FloatArray = intervals.copyOf()
    val phase: Float = phase
}
