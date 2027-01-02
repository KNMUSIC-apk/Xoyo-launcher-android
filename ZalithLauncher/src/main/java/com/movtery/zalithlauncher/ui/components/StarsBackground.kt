/* XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md) */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class TwinkleStar(
    /** Vị trí tương đối 0..1 trong khung. */
    val x: Float,
    val y: Float,
    /** Bán kính tính bằng dp. */
    val radiusDp: Float,
    val phase: Float,
    /** Chu kỳ nhấp nháy trong một vòng 6 giây, luôn là số nguyên để lặp liền mạch. */
    val speed: Int,
    val glow: Boolean
)

/**
 * Nền sao nhấp nháy (bản chuyển thể từ `StarsBackground` của Animate UI):
 * các sao có vị trí, kích thước và nhịp nhấp nháy khác nhau, một số sao lớn
 * có quầng sáng mờ bao quanh. Khi bật giảm chuyển động/performance mode
 * (`MotionPrefs.spec.loops` tắt) sao đứng yên, không chạy vòng lặp.
 * Lớp này trong suốt: nền phía sau (ảnh/gradient) do nơi đặt quyết định.
 *
 * @param starColor màu sao; bản web chọn trắng khi tối, đen khi sáng.
 */
@Composable
fun StarsBackground(
    modifier: Modifier = Modifier,
    starColor: Color = Color.White,
    starCount: Int = 90
) {
    val stars = remember(starCount) {
        val random = Random(20261218)
        List(starCount) {
            TwinkleStar(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radiusDp = 0.7f + random.nextFloat() * 1.4f,
                phase = random.nextFloat() * 2f * PI.toFloat(),
                speed = 1 + random.nextInt(3),
                glow = random.nextFloat() < 0.18f
            )
        }
    }
    val twinkle: Float = if (MotionPrefs.spec.loops) {
        val transition = rememberInfiniteTransition(label = "starsBackground")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "starsTwinkle"
        )
        value
    } else {
        0.35f
    }

    Canvas(modifier = modifier) {
        for (star in stars) {
            val wave = 0.5f + 0.5f * sin(twinkle * 2f * PI.toFloat() * star.speed + star.phase)
            val alpha = 0.25f + 0.75f * wave
            val center = Offset(star.x * size.width, star.y * size.height)
            val radius = star.radiusDp.dp.toPx()
            if (star.glow) {
                drawCircle(
                    color = starColor.copy(alpha = alpha * 0.25f),
                    radius = radius * 2.6f,
                    center = center
                )
            }
            drawCircle(
                color = starColor.copy(alpha = alpha),
                radius = radius,
                center = center
            )
        }
    }
}
