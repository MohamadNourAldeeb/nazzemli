package com.nazzemli.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** توكنز الحركة: نفس الأرقام اللي بالتصميم */
object Motion {
    val emphasized: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    val decel: Easing = CubicBezierEasing(0.2f, 0.9f, 0.2f, 1f)
    val accel: Easing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    const val TAB = 320
    const val PUSH = 380
    const val POP = 300
    /** للاختبارات والتصوير: يعرض الحالة النهائية دون حركة */
    @Volatile var forceStill = false
    const val SHEET = 560
    const val LIST = 520
    const val STAGGER = 45
    const val PRESS = 140

    fun <T> tab() = tween<T>(TAB, easing = emphasized)
    fun <T> push() = tween<T>(PUSH, easing = decel)
    fun <T> pop() = tween<T>(POP, easing = emphasized)
}

/** إذا المستخدم مفعّل "إزالة الرسوم المتحركة" بإعدادات أندرويد */
@Composable
fun reducedMotion(): Boolean {
    if (Motion.forceStill) return true
    val ctx = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}
