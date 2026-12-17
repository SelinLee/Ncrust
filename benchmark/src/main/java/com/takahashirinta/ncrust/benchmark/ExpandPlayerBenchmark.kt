package com.takahashirinta.ncrust.benchmark

import android.os.SystemClock
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val PACKAGE = "com.takahashirinta.ncrust"

/**
 * 播放器「minibar 上拉展开 / 全屏下拉收起」的手感基准。
 *
 * 这是 Ncrust 的核心交互, 卡一下用户体感极差。用真实手势(swipe)驱动 progress,
 * 统计展开/收起动画期间的帧耗时。
 *
 * 前置条件：被测应用已安装并**保持登录态且队列非空**(miniBar 有歌可拉)。
 * 若队列为空, miniBar 显示"暂无播放", 手势仍可拉起(展开态), 但内容较少。
 */
@RunWith(AndroidJUnit4::class)
class ExpandPlayerBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun expandCollapse() = benchmarkRule.measureRepeated(
        packageName = PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        iterations = 6,
        // HOT: 进程与 Activity 都在前台, startActivityAndWait 只是把它拉到最前,
        // 不重新走冷启动/首次组合。否则 FrameTiming 的 P90+ 会被启动那 160ms 帧污染,
        // 测到的不是展开动画本身。
        startupMode = StartupMode.HOT,
    ) {
        startActivityAndWait()
        device.waitForIdle()
        // 等 splash 淡出 + miniBar 就位
        SystemClock.sleep(1_500)

        val w = device.displayWidth
        val h = device.displayHeight
        // 真实迷你条边界，不能用 h*.92：那可能落在导航栏而不是迷你条上。
        // 找不到时明确拒绝测量，避免把导航/歌词滚动误报为播放器展开帧。
        val miniBar = device.wait(
            Until.findObject(By.res(PACKAGE, "mini_player")), 5_000
        ) ?: error("请先开始一首歌，让 mini_player 可见，再测量 expandCollapse")
        require(miniBar.isEnabled) { "队列为空时拒绝测量展开；请先开始一首歌" }
        val miniBarX = miniBar.visibleBounds.centerX()
        val miniBarY = miniBar.visibleBounds.centerY()
        // 顶栏/封面拖拽区；0.1w 保证宽屏也避开右侧歌词/队列的滚动手势。
        val topX = (w * 0.10f).toInt()
        val topY = (h * 0.06f).toInt()

        // 从 miniBar 上滑到全屏（40 步模拟连续拖拽，让 progress 跟手）
        device.swipe(miniBarX, miniBarY, topX, topY, 40)
        device.waitForIdle()
        SystemClock.sleep(600)

        // 全屏下拉回 miniBar
        device.swipe(topX, topY, miniBarX, miniBarY, 40)
        device.waitForIdle()
        SystemClock.sleep(400)
    }
}
