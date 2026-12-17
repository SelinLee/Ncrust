package com.takahashirinta.ncrust

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.takahashirinta.ncrust.ui.player.WideSplitLayout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 实际测量分栏动画的中间帧与终点，不只验证另一份纯算式。 */
@RunWith(AndroidJUnit4::class)
class WideSplitRenderingTest {
    @Test
    fun middleAndSettledPanesCoverTheViewportExactly() {
        val activity = ActivityScenario.launch(MainActivity::class.java)
        activity.use {
            it.onActivity { host ->
                host.setContent {
                    val progress = remember { mutableFloatStateOf(0.5f) }
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.width(300.dp).height(400.dp)) {
                            WideSplitLayout(progress) { leftPane, rightPane ->
                                Box(
                                    leftPane.fillMaxHeight().background(Color.Red)
                                        .semantics { contentDescription = "wide-left" }
                                )
                                Box(
                                    rightPane.fillMaxHeight().background(Color.Blue)
                                        .semantics { contentDescription = "wide-right" }
                                )
                            }
                        }
                    }
                    // 用真实 State 驱动 layout phase，期间不替换整棵组件树。
                    host.window.decorView.postDelayed({ progress.floatValue = 1f }, 250)
                }
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            val scale = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            val width = (300f * scale).toInt()
            val halfLeft = bounds("wide-left")
            val halfRight = bounds("wide-right")
            assertEquals((width - (width * 0.56f).toInt()).toFloat(), halfLeft.width().toFloat(), 1f)
            assertEquals((width * 0.56f).toInt().toFloat(), halfRight.width().toFloat(), 1f)
            assertEquals(halfLeft.right, halfRight.left)

            val finalLeft = eventualBounds("wide-left") { rect -> rect.width() < halfLeft.width() }
            val finalRight = bounds("wide-right")
            assertEquals((width * 44 / 100).toFloat(), finalLeft.width().toFloat(), 1f)
            assertEquals((width * 56 / 100).toFloat(), finalRight.width().toFloat(), 1f)
            assertEquals(finalLeft.right, finalRight.left)
        }
    }

    private fun bounds(description: String): Rect {
        val node = nodes().first { it.contentDescription?.toString() == description }
        return Rect().also { node.getBoundsInScreen(it) }
    }

    private fun eventualBounds(description: String, predicate: (Rect) -> Boolean): Rect {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.waitForIdle(1_000, 10_000)
        val rect = bounds(description)
        check(predicate(rect)) { "分栏没有进入最后的 44:56 状态：$rect" }
        return rect
    }

    private fun nodes(): List<AccessibilityNodeInfo> {
        fun walk(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> =
            listOf(node) + (0 until node.childCount).flatMap { node.getChild(it)?.let(::walk).orEmpty() }
        return InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow
            ?.let(::walk).orEmpty()
    }
}
