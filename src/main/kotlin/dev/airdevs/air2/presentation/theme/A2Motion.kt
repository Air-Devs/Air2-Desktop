package dev.airdevs.air2.presentation.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Air2 动效 token（参考 emilkowalski/skill 的 emil-design-eng 原则）：
 * - 入场/退场用强 ease-out；屏幕内位移用 ease-in-out；抽屉用 iOS 风格曲线
 * - 微交互 120–200ms；弹窗/抽屉/Toast 200–320ms；只动 transform / alpha / 颜色
 * - 不滥用弹簧，仅在按压反馈等可中断场景使用轻微 spring
 */
object A2Motion {
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val EaseDrawer = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    const val FAST_MS = 120
    const val NORMAL_MS = 180
    const val SLOW_MS = 260
    const val DRAWER_MS = 320

    fun <T> enterTween(duration: Int = SLOW_MS, delayMillis: Int = 0) =
        tween<T>(durationMillis = duration, delayMillis = delayMillis, easing = EaseOut)

    fun <T> moveTween(duration: Int = SLOW_MS) =
        tween<T>(durationMillis = duration, easing = EaseInOut)

    fun <T> drawerTween(duration: Int = DRAWER_MS) =
        tween<T>(durationMillis = duration, easing = EaseDrawer)

    fun <T> pressSpring() = spring<T>(
        dampingRatio = 0.75f,
        stiffness = 520f,
    )
}
