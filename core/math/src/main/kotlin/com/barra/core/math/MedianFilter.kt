package com.barra.core.math

/**
 * Sliding median over an odd window (MED3, MED5, MED7, …).
 * [push] returns `null` until the window is full, then the median of the last [windowSize] samples.
 */
class MedianFilter(
    val windowSize: Int,
) {
    init {
        require(windowSize >= 3 && windowSize % 2 == 1) {
            "windowSize must be odd and >= 3, was $windowSize"
        }
    }

    private val buffer = ArrayDeque<Double>(windowSize)

    fun push(value: Double): Double? {
        buffer.addLast(value)
        while (buffer.size > windowSize) {
            buffer.removeFirst()
        }
        if (buffer.size < windowSize) return null
        return buffer.sorted()[windowSize / 2]
    }

    fun reset() {
        buffer.clear()
    }
}

/** Convenience for fixed triple (first output after 3 pushes). */
fun median3(a: Double, b: Double, c: Double): Double =
    listOf(a, b, c).sorted()[1]
