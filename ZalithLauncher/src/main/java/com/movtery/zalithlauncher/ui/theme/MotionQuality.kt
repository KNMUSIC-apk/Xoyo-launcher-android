/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 *
 * Chất lượng chuyển động và giảm chuyển động. Mọi tween của launcher đi qua motionTween()
 * để cùng một hệ số áp dụng cho cả app. Lò xo chung (XoyoMotion) nằm ở Motion.kt.
 */
package com.movtery.zalithlauncher.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import com.movtery.zalithlauncher.R
import kotlin.math.roundToInt

/**
 * Chất lượng chuyển động người dùng chọn trong cài đặt.
 * AUTO: HIGH trên máy đủ RAM, BALANCED trên máy RAM thấp.
 */
enum class AnimationQuality(@StringRes val textRes: Int) {
    AUTO(R.string.animation_quality_auto),
    HIGH(R.string.animation_quality_high),
    BALANCED(R.string.animation_quality_balanced),
    PERFORMANCE(R.string.animation_quality_performance);
}

/**
 * Hệ số chuyển động đã chốt. [durationScale] nhân vào thời lượng gốc của mỗi chuyển động.
 * [reduced] là giảm chuyển động: mọi thời lượng bị kẹp về [REDUCED_MAX_MS] và không còn độ trễ,
 * nên chỉ còn chuyển mờ ngắn, không trượt hay co giãn.
 */
data class MotionSpec(val durationScale: Float, val reduced: Boolean) {

    /**
     * Vòng lặp vô hạn (skeleton nhấp nháy) chỉ chạy khi không giảm chuyển động và không ở PERFORMANCE:
     * mỗi vòng lặp vẽ lại một khung hình mỗi lần, nên đây là chỗ tiết kiệm lớn nhất.
     */
    val loops: Boolean get() = !reduced && durationScale > PERFORMANCE_SCALE

    fun durationOf(baseMs: Int): Int {
        if (baseMs <= 0) return 0
        return if (reduced) {
            minOf(baseMs, REDUCED_MAX_MS)
        } else {
            (baseMs * durationScale).roundToInt()
        }
    }

    companion object {
        const val REDUCED_MAX_MS = 120
        const val PERFORMANCE_SCALE = 0.4f
        val Default = MotionSpec(durationScale = 1f, reduced = false)

        /**
         * [reducedSetting]: công tắc "Giảm chuyển động" trong launcher.
         * [systemAnimationsOff]: hệ thống đã tắt hiệu ứng (ANIMATOR_DURATION_SCALE = 0).
         * [lowRam]: máy RAM thấp, theo ActivityManager.isLowRamDevice().
         */
        fun resolve(
            quality: AnimationQuality,
            reducedSetting: Boolean,
            systemAnimationsOff: Boolean,
            lowRam: Boolean,
        ): MotionSpec {
            val effective = when (quality) {
                AnimationQuality.AUTO -> if (lowRam) AnimationQuality.BALANCED else AnimationQuality.HIGH
                else -> quality
            }
            val scale = when (effective) {
                AnimationQuality.BALANCED -> 0.7f
                AnimationQuality.PERFORMANCE -> PERFORMANCE_SCALE
                else -> 1f
            }
            return MotionSpec(
                durationScale = scale,
                reduced = reducedSetting || systemAnimationsOff
            )
        }
    }
}

/**
 * Hệ số đang áp dụng. Chỉ [ZalithLauncherTheme] ghi vào đây (trong SideEffect), còn [motionTween] đọc.
 * Dùng biến toàn cục để tween gọi được ở mọi nơi: trong LaunchedEffect, remember hay composable.
 */
object MotionPrefs {
    @Volatile
    var spec: MotionSpec = MotionSpec.Default
}

/** Tween có áp dụng chất lượng chuyển động. Dùng thay cho tween() ở các chuyển động của launcher. */
fun <T> motionTween(
    durationMillis: Int = 300,
    delayMillis: Int = 0,
    easing: Easing = FastOutSlowInEasing,
): TweenSpec<T> {
    val spec = MotionPrefs.spec
    return tween(
        durationMillis = spec.durationOf(durationMillis),
        delayMillis = if (spec.reduced) 0 else delayMillis,
        easing = easing,
    )
}

/** Hệ thống có tắt hiệu ứng không (tỉ lệ hoạt ảnh trong tùy chọn nhà phát triển = 0). */
fun isSystemAnimationOff(context: Context): Boolean = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
} catch (e: Exception) {
    false
}

/** Máy RAM thấp theo hệ thống. */
fun isLowRamDevice(context: Context): Boolean =
    context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
