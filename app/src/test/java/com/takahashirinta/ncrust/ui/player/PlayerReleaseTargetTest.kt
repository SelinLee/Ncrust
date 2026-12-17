package com.takahashirinta.ncrust.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerReleaseTargetTest {
    @Test
    fun releaseUsesTheFinalFingerPositionRatherThanAnOlderFrame() {
        assertEquals(1f, PlayerReleaseTarget.forGesture(0f, 0.2f), 0f)
        assertEquals(0f, PlayerReleaseTarget.forGesture(0f, 0.19999f), 0f)
        assertEquals(1f, PlayerReleaseTarget.forGesture(1f, 0.75f), 0f)
        assertEquals(0f, PlayerReleaseTarget.forGesture(1f, 0.74999f), 0f)
    }
}
