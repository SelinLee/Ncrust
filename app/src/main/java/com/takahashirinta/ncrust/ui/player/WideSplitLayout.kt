package com.takahashirinta.ncrust.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

internal object WidePlayerGeometry {
    const val RIGHT_FRACTION = 0.56f

    fun rightWidth(totalWidthPx: Int, progress: Float): Int =
        (totalWidthPx * RIGHT_FRACTION * progress.coerceIn(0f, 1f))
            .roundToInt()
            .coerceIn(0, totalWidthPx.coerceAtLeast(0))
}

/**
 * 宽屏左封面 / 右歌词·队列。只在这里的 layout phase 读取 progress，避免
 * animateFloatAsState + Modifier.weight 让整个 PlayerCard 每帧重组。
 * 测量是必要的一对栏宽更新；封面锚点沿用原区域的 onGloballyPositioned。
 */
@Composable
internal fun WideSplitLayout(
    progress: Animatable<Float, AnimationVector1D>,
    content: @Composable (leftPane: Modifier, rightPane: Modifier) -> Unit
) {
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = { content(Modifier.fillMaxWidth(), Modifier.fillMaxWidth()) }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val rightWidth = WidePlayerGeometry.rightWidth(width, progress.value)
        val leftWidth = width - rightWidth
        fun paneConstraints(paneWidth: Int) = Constraints.fixed(
            width = paneWidth,
            height = height
        )
        val left = measurables[0].measure(paneConstraints(leftWidth))
        val right = measurables[1].measure(paneConstraints(rightWidth))
        layout(width, height) {
            left.placeRelative(0, 0)
            right.placeRelative(leftWidth, 0)
        }
    }
}
