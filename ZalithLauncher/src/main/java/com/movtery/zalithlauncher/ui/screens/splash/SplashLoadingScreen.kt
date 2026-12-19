/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.splash

import android.provider.Settings
import com.movtery.zalithlauncher.ui.theme.motionTween

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.components.ScalingActionButton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Trạng thái của màn hình chờ lúc khởi động.
 * [progress] null nghĩa là chưa xác định được tiến độ (hiển thị thanh chạy vô định).
 * [error] khác null nghĩa là khởi tạo thất bại và người dùng có thể thử lại.
 */
data class SplashLoadingState(
    val progress: Float? = null,
    val message: String? = null,
    val error: String? = null,
)

/** Bảng màu của intro mới: nền đen lạnh, phát sáng lavender tối giản. */
private val VoidBg = Color(0xFF020206)
private val VoidCore = Color(0xFF0A0C1C)
private val GlowColor = Color(0xFFF1F2FF)
private val RingColor = Color(0xFFA9B4EC)
private val TextDimColor = Color(0xFF7B82B8)
private val TextFaintColor = Color(0xFF4C5178)
private val ParticleColor = Color(0xFFC7CEFF)
private val ErrorTintColor = Color(0xFFFF8F7A)
private val ErrorBodyColor = Color(0xFFAEB6DE)

/**
 * Mốc thời gian (ms) của chuỗi intro, mô phỏng bản HTML tham chiếu (~9,2 giây,
 * lặp lại liền mạch: hai đầu chu kỳ đều là màu đen).
 */
private object IntroTimeline {
    const val Total = 9200f
    const val BlackEnd = 550f
    const val PointStart = 550f
    const val PointEnd = 1550f
    const val StarStart = 1550f
    const val StarEnd = 2850f
    const val RingStart = 2600f
    const val RingEnd = 4100f
    const val PartStart = 2600f
    const val PartEnd = 4500f
    const val SettleStart = 3900f
    const val SettleEnd = 4700f
    const val BrandStart = 4700f
    const val BrandEnd = 5500f
    const val SubStart = 5500f
    const val SubEnd = 6300f
    const val TagStart = 7800f
    const val TagEnd = 8500f
    const val FadeStart = 8500f
    const val FadeEnd = 9200f
}

private fun seg(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)

private fun outCubic(t: Float): Float {
    val u = 1f - t
    return 1f - u * u * u
}

private fun outBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val u = t - 1f
    return 1f + c3 * u * u + c1 * u * u
}

private fun inOutSine(t: Float): Float =
    (-(cos(PI * t.toDouble()) - 1.0) / 2.0).toFloat()

/** Hạt bụi sao: tọa độ/độ trôi được lưu dạng tương đối để co giãn theo kích thước màn hình. */
private data class StarDust(
    val cluster: Boolean,
    val angle: Float,
    val radFrac: Float,
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val phase: Float,
    val twinkleSpeed: Float,
    val fallDpPerSec: Float
)

private fun seedStarDust(count: Int = 130): List<StarDust> {
    val twoPi = (PI * 2).toFloat()
    return List(count) {
        StarDust(
            cluster = Random.nextFloat() < 0.7f,
            angle = Random.nextFloat() * twoPi,
            radFrac = sqrt(Random.nextFloat()) * 0.46f,
            xFrac = Random.nextFloat(),
            yFrac = Random.nextFloat(),
            radiusDp = 0.5f + Random.nextFloat() * 1.6f,
            baseAlpha = 0.12f + Random.nextFloat() * 0.73f,
            phase = Random.nextFloat() * twoPi,
            twinkleSpeed = 0.6f + Random.nextFloat() * 1.0f,
            fallDpPerSec = 6f + Random.nextFloat() * 10f
        )
    }
}

/**
 * Màn hình chờ XOYO theo intro mới: một điểm sáng lớn dần thành ngôi sao, vòng tròn
 * mỏng nảy ra xung quanh cùng bụi sao trôi, rồi lần lượt hiện XOYO / LAUNCHER /
 * "beyond the interface", tan vào màu đen và lặp lại. Thanh tiến trình và thông báo
 * lỗi thật vẫn nằm ở phía dưới để không che mất trạng thái khởi động.
 */
@Composable
fun SplashLoadingScreen(
    state: SplashLoadingState,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
) {
    val context = LocalContext.current
    // Hệ thống đã tắt hiệu ứng động (duration scale = 0): hiển thị khung hình đã ổn định, không chuyển động.
    val reducedMotion = remember {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val timeline by rememberInfiniteTransition(label = "IntroTimeline").animateFloat(
        initialValue = 0f,
        targetValue = IntroTimeline.Total,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = IntroTimeline.Total.toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "IntroTimelineValue"
    )
    val t = if (reducedMotion) IntroTimeline.FadeStart else timeline

    val globalAlpha = when {
        t < IntroTimeline.BlackEnd -> 0f
        t >= IntroTimeline.FadeStart ->
            1f - outCubic(seg(t, IntroTimeline.FadeStart, IntroTimeline.FadeEnd))

        else -> 1f
    }

    val dust = remember { seedStarDust() }

    val rawProgress = state.progress
    val animatedProgress by animateFloatAsState(
        targetValue = (rawProgress ?: 0f).coerceIn(0f, 1f),
        animationSpec = motionTween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "SplashProgress"
    )
    val percent = (animatedProgress * 100).roundToInt()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val localDensity = LocalDensity.current
        val minDimDp = minOf(maxWidth, maxHeight)
        val vminDp = minDimDp.value
        val bgBrush = remember(maxWidth, maxHeight) {
            with(localDensity) {
                Brush.radialGradient(
                    colors = listOf(VoidCore, VoidBg, VoidBg),
                    center = Offset(maxWidth.toPx() / 2f, maxHeight.toPx() / 2f),
                    radius = minDimDp.toPx() * 0.75f
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
        ) {
            // Lớp hoạt hình chính: mờ dần về đen ở cuối chu kỳ rồi lặp lại.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = globalAlpha }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f
                    val minDim = minOf(w, h)
                    val pxPerDp = this.density
                    val tSec = t / 1000f

                    // Bụi sao: nhấp nháy, trôi chậm lên trên và vòng lại từ dưới.
                    val partAlpha = outCubic(seg(t, IntroTimeline.PartStart, IntroTimeline.PartEnd))
                    if (partAlpha > 0f) {
                        for (p in dust) {
                            val x0: Float
                            val y0: Float
                            if (p.cluster) {
                                x0 = cx + cos(p.angle.toDouble()).toFloat() * p.radFrac * minDim
                                y0 = cy + sin(p.angle.toDouble()).toFloat() * p.radFrac * minDim * 0.82f
                            } else {
                                x0 = p.xFrac * w
                                y0 = p.yFrac * h
                            }
                            val twinkle =
                                0.5f + 0.5f * sin((tSec * p.twinkleSpeed + p.phase).toDouble()).toFloat()
                            var y = y0 - p.fallDpPerSec * pxPerDp * tSec
                            y = ((y % h) + h) % h
                            val x = x0 +
                                    sin((tSec * 0.6f * p.twinkleSpeed + p.phase).toDouble()).toFloat() *
                                    3f * pxPerDp
                            val a = p.baseAlpha * twinkle * partAlpha
                            if (a <= 0.015f) continue
                            drawCircle(
                                color = ParticleColor.copy(alpha = a),
                                radius = p.radiusDp * pxPerDp,
                                center = Offset(x, y)
                            )
                        }
                    }

                    // Lõi sáng: hiện thành một điểm, lớn thành ngôi sao, rồi mờ đi khi vòng hình thành.
                    val pointP = outCubic(seg(t, IntroTimeline.PointStart, IntroTimeline.PointEnd))
                    val starP = outCubic(seg(t, IntroTimeline.StarStart, IntroTimeline.StarEnd))
                    val settleP = inOutSine(seg(t, IntroTimeline.SettleStart, IntroTimeline.SettleEnd))
                    val coreAlpha = maxOf(pointP * 0.55f, starP) * (1f - settleP)
                    if (coreAlpha > 0f) {
                        val coreScale = 0.25f + pointP * 0.35f + starP * 0.9f
                        val coreDiameterDp = (vminDp * 0.03f).coerceIn(10f, 16f)
                        val coreRadius = coreDiameterDp * pxPerDp / 2f * coreScale
                        val center = Offset(cx, cy)
                        // Quầng sáng ngoài mô phỏng box-shadow của bản HTML.
                        drawCircle(
                            color = RingColor.copy(alpha = 0.10f * coreAlpha),
                            radius = coreRadius * 6f,
                            center = center
                        )
                        drawCircle(
                            color = GlowColor.copy(alpha = 0.16f * coreAlpha),
                            radius = coreRadius * 3f,
                            center = center
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, GlowColor, Color.Transparent),
                                center = center,
                                radius = coreRadius * 1.4f
                            ),
                            radius = coreRadius * 1.4f,
                            center = center,
                            alpha = coreAlpha
                        )
                    }

                    // Vòng tròn: nảy ra từ lõi rồi giữ nguyên, kèm quầng sáng hai lớp.
                    val ringP = seg(t, IntroTimeline.RingStart, IntroTimeline.RingEnd)
                    val ringScale = outBack(ringP).coerceAtLeast(0f)
                    val ringAlpha = outCubic(ringP)
                    if (ringAlpha > 0f && ringScale > 0f) {
                        val ringDiameterDp = (vminDp * 0.42f).coerceIn(180f, 280f)
                        val ringRadius = ringDiameterDp * pxPerDp / 2f * ringScale
                        val center = Offset(cx, cy)
                        drawCircle(
                            color = RingColor.copy(alpha = 0.08f * ringAlpha),
                            radius = ringRadius,
                            center = center,
                            style = Stroke(width = 7f * pxPerDp)
                        )
                        drawCircle(
                            color = RingColor.copy(alpha = 0.20f * ringAlpha),
                            radius = ringRadius,
                            center = center,
                            style = Stroke(width = 3.5f * pxPerDp)
                        )
                        drawCircle(
                            color = RingColor,
                            radius = ringRadius,
                            center = center,
                            alpha = ringAlpha,
                            style = Stroke(width = 1.5f * pxPerDp)
                        )
                    }
                }

                if (state.error == null) {
                    IntroWordmark(t = t, vminDp = vminDp)
                }
            }

            if (state.error != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp)
                ) {
                    LoadingError(error = state.error, onRetry = onRetry)
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 32.dp, end = 32.dp, bottom = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(modifier = Modifier.widthIn(max = 380.dp)) {
                        Row(
                            modifier = Modifier.padding(bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                modifier = Modifier.weight(1f),
                                text = state.message
                                    ?: stringResource(R.string.splash_loading_preparing),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextDimColor,
                                maxLines = 2
                            )
                            Text(
                                text = stringResource(R.string.splash_loading_percent, percent),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = GlowColor
                            )
                        }

                        val trackShape = CircleShape
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(trackShape)
                                .background(Color.White.copy(alpha = 0.12f))
                        ) {
                            if (rawProgress == null) {
                                // Chưa biết tiến độ: thanh chạy vô định, không giả lập phần trăm.
                                val indeterminate by rememberInfiniteTransition(label = "SplashIndeterminate")
                                    .animateFloat(
                                        initialValue = 0f,
                                        targetValue = 1f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(1100, easing = LinearEasing),
                                            repeatMode = RepeatMode.Restart
                                        ),
                                        label = "SplashIndeterminateOffset"
                                    )
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(0.32f)
                                        .graphicsLayer {
                                            translationX = (indeterminate * 3f - 1f) * size.width
                                        }
                                        .clip(trackShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(RingColor, GlowColor)
                                            )
                                        )
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animatedProgress)
                                        .clip(trackShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(RingColor, GlowColor)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Cụm chữ giữa màn hình: XOYO, LAUNCHER và tagline lần lượt hiện ra (mờ dần + trượt nhẹ).
 * Khoảng chữ (letter-spacing) của bản HTML cộng thêm một khoảng ở cuối dòng nên
 * phải bù lại một nửa ở phía trước để chữ đứng đúng tâm.
 */
@Composable
private fun IntroWordmark(t: Float, vminDp: Float) {
    val density = LocalDensity.current

    fun reveal(start: Float, end: Float, slideDp: Float): Pair<Float, Float> {
        val p = outCubic(seg(t, start, end))
        return p to (1f - p) * slideDp
    }

    val (brandAlpha, brandSlide) = reveal(IntroTimeline.BrandStart, IntroTimeline.BrandEnd, 8f)
    val (subAlpha, subSlide) = reveal(IntroTimeline.SubStart, IntroTimeline.SubEnd, 6f)
    val (tagAlpha, tagSlide) = reveal(IntroTimeline.TagStart, IntroTimeline.TagEnd, 6f)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(0.7f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val brandSizeDp = (vminDp * 0.062f).coerceIn(26f, 38f)
            Text(
                text = "XOYO",
                modifier = Modifier
                    .padding(start = (brandSizeDp * 0.25f).dp)
                    .graphicsLayer {
                        alpha = brandAlpha
                        translationY = brandSlide.dp.toPx()
                    },
                style = TextStyle(
                    color = GlowColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Light,
                    fontSize = with(density) { brandSizeDp.dp.toSp() },
                    letterSpacing = 0.5.em,
                    textAlign = TextAlign.Center
                )
            )

            Spacer(modifier = Modifier.height((vminDp * 0.016f).coerceIn(8f, 12f).dp))

            val subSizeDp = (vminDp * 0.017f).coerceIn(9f, 11f)
            Text(
                text = "LAUNCHER",
                modifier = Modifier
                    .padding(start = (subSizeDp * 0.2f).dp)
                    .graphicsLayer {
                        alpha = subAlpha
                        translationY = subSlide.dp.toPx()
                    },
                style = TextStyle(
                    color = TextDimColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = with(density) { subSizeDp.dp.toSp() },
                    letterSpacing = 0.4.em,
                    textAlign = TextAlign.Center
                )
            )

            Spacer(modifier = Modifier.height((vminDp * 0.013f).coerceIn(6f, 10f).dp))

            val tagSizeDp = (vminDp * 0.013f).coerceIn(8f, 9f)
            Text(
                text = "beyond the interface",
                modifier = Modifier
                    .padding(start = (tagSizeDp * 0.125f).dp)
                    .graphicsLayer {
                        alpha = tagAlpha
                        translationY = tagSlide.dp.toPx()
                    },
                style = TextStyle(
                    color = TextFaintColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Light,
                    fontSize = with(density) { tagSizeDp.dp.toSp() },
                    letterSpacing = 0.25.em,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}

@Composable
private fun LoadingError(
    error: String,
    onRetry: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            modifier = Modifier.size(30.dp),
            painter = painterResource(R.drawable.ic_warning_filled),
            contentDescription = null,
            tint = ErrorTintColor
        )
        Text(
            text = stringResource(R.string.splash_loading_error_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = ErrorTintColor
        )
        Text(
            text = error,
            style = MaterialTheme.typography.bodySmall,
            color = ErrorBodyColor,
            textAlign = TextAlign.Center,
            maxLines = 3
        )
        Spacer(modifier = Modifier.height(4.dp))
        ScalingActionButton(onClick = onRetry) {
            Text(text = stringResource(R.string.splash_loading_retry))
        }
    }
}
