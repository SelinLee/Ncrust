package com.takahashirinta.ncrust.ui.player

/** 所有原始 MOVE 都已计入 requestedProgress，收尾只使用这一位置计算阈值。 */
internal object PlayerReleaseTarget {
    fun forGesture(startProgress: Float, requestedProgress: Float): Float =
        if (startProgress < 0.5f) {
            if (requestedProgress >= 0.2f) 1f else 0f
        } else {
            if (requestedProgress >= 0.75f) 1f else 0f
        }
}
