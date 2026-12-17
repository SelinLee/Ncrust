package com.takahashirinta.ncrust.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class WidePlayerGeometryTest {
    @Test
    fun splitStaysWithinActualWidthAndMatchesOriginalEndpoints() {
        listOf(600, 1000, 2000).forEach { width ->
            for (step in 0..280) {
                val progress = step / 280f
                val right = WidePlayerGeometry.rightWidth(width, progress)
                val left = width - right
                assertEquals(left + right, width)
                assert(left >= 0 && right >= 0)
            }
            assertEquals(0, WidePlayerGeometry.rightWidth(width, 0f))
            assertEquals((width * 56) / 100, WidePlayerGeometry.rightWidth(width, 1f))
        }
    }
}
