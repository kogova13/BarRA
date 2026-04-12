package com.barra.core.math

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MedianFilterTest {

    @Test
    fun median3_function() {
        assertEquals(2.0, median3(3.0, 1.0, 2.0), absoluteTolerance = 0.0)
        assertEquals(0.0, median3(-1.0, 0.0, 5.0), absoluteTolerance = 0.0)
    }

    @Test
    fun slidingMedian_window3() {
        val m = MedianFilter(3)
        assertNull(m.push(1.0))
        assertNull(m.push(10.0))
        assertEquals(10.0, m.push(100.0)!!, absoluteTolerance = 0.0)
        assertEquals(10.0, m.push(10.0)!!, absoluteTolerance = 0.0)
    }

    @Test
    fun slidingMedian_window5_outlierSuppressed() {
        val m = MedianFilter(5)
        listOf(1.0, 1.0, 100.0, 1.0, 1.0).forEach { m.push(it) }
        assertEquals(1.0, m.push(1.0)!!, absoluteTolerance = 0.0)
    }
}
