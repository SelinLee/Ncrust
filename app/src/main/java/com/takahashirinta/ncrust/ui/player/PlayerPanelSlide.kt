package com.takahashirinta.ncrust.ui.player

/**
 * 歌词与队列共用同一条相邻接缝。这里只计算位移；可见性由绘制阶段的
 * lyricAnimProgress 控制，不能在轮转过程中把仍在屏上的页面瞬间透明掉。
 */
internal object PlayerPanelSlide {
    fun outgoingOffset(progress: Float, viewportWidthPx: Float): Float =
        -progress.coerceIn(0f, 1f) * viewportWidthPx

    fun incomingOffset(progress: Float, viewportWidthPx: Float): Float =
        outgoingOffset(progress, viewportWidthPx) + viewportWidthPx
}
