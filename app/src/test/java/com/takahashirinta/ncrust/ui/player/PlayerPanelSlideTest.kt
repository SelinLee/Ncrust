package com.takahashirinta.ncrust.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerPanelSlideTest {
    @Test
    fun panelsShareOneContinuousSeamInBothPhoneAndWideLayouts() {
        listOf(400f, 1200f, 672f).forEach { width ->
            // 覆盖动画中点，不只检查 0/1 的静态截图。
            for (step in 0..260) {
                val progress = step / 260f
                assertEquals(
                    "接缝必须在 progress=$progress, width=$width 时连续",
                    PlayerPanelSlide.incomingOffset(progress, width),
                    PlayerPanelSlide.outgoingOffset(progress, width) + width,
                    0.0001f
                )
            }
        }
    }

    @Test
    fun panelsLeaveTheClippedViewportAtEitherEnd() {
        val width = 400f
        assertEquals(0f, PlayerPanelSlide.outgoingOffset(0f, width), 0f)
        assertEquals(-width, PlayerPanelSlide.outgoingOffset(1f, width), 0f)
        assertEquals(width, PlayerPanelSlide.incomingOffset(0f, width), 0f)
        assertEquals(0f, PlayerPanelSlide.incomingOffset(1f, width), 0f)
    }
}
