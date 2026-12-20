/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.components.ScalingActionButton
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import com.movtery.zalithlauncher.ui.theme.isLowRamDevice
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Trạng thái của màn hình chờ lúc khởi động.
 * [error] khác null nghĩa là khởi tạo thất bại và người dùng có thể thử lại.
 * [progress] vẫn được SplashActivity cập nhật theo các mốc thật nhưng intro mới
 * không hiển thị phần trăm/thanh tiến trình — chỉ dùng [message] thật.
 */
data class SplashLoadingState(
    val progress: Float? = null,
    val message: String? = null,
    val error: String? = null,
)

/** Bảng màu của intro: nền đen lạnh, phát sáng lavender tối giản. */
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
 * Mốc thời gian (ms) của chuỗi hình thành XOYO CORE. Sau khi hình thành xong
 * (~3,4 giây) mọi lớp chuyển sang trạng thái sống động liên tục (vòng quay,
 * hạt bay quanh, quầng sáng thở) cho tới khi khởi tạo thật hoàn tất.
 */
private object IntroClock {
    const val RingsStart = 400f
    const val RingsEnd = 1400f
    const val ParticlesFadeEnd = 600f
    const val XStart = 650f
    const val XEnd = 1550f
    const val NodeStart = 1050f
    const val NodeEnd = 1850f
    const val BrandStart = 1450f
    const val BrandEnd = 2250f
    const val SubStart = 1850f
    const val SubEnd = 2550f
    const val StatusStart = 700f
    const val StatusEnd = 1500f
    const val ReleaseStart = 2500f
    const val ReleaseEnd = 3400f

    /** Khung hình đã ổn định hoàn toàn, dùng khi giảm chuyển động. */
    const val SettledMs = 4200L
}

private fun seg(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)

private fun outCubic(t: Float): Float {
    val u = 1f - t
    return 1f - u * u * u
}

/** Hệ số hội tụ của hạt thứ [index] tại thời điểm [t]: bay vào khung chữ X rồi thả về quỹ đạo. */
private fun convergeFactor(t: Float, index: Int): Float {
    val riseStart = 120f + (index % 12) * 45f
    val rise = outCubic(seg(t, riseStart, riseStart + 1150f))
    val releaseStart = IntroClock.ReleaseStart + (index % 8) * 60f
    val release = outCubic(seg(t, releaseStart, releaseStart + 900f))
    return rise * (1f - release)
}

/** Một hạt năng lượng: bay quanh lõi (hoặc là bụi trôi khắp màn hình) và có điểm đích trên khung chữ X khi hội tụ. */
private data class EnergyParticle(
    val isDust: Boolean,
    val seedAngle: Float,
    val orbitRadiusFrac: Float,
    val orbitSpeed: Float,
    val targetT: Float,
    val targetDiag: Int,
    val targetJitterDp: Float,
    val baseAlpha: Float,
    val radiusDp: Float,
    val phase: Float,
    val twinkleSpeed: Float,
    val dustX: Float,
    val dustY: Float,
    val fallDpPerSec: Float
)

private fun seedParticles(count: Int): List<EnergyParticle> {
    val twoPi = (PI * 2).toFloat()
    return List(count) {
        val speedMagnitude = 0.05f + Random.nextFloat() * 0.17f
        EnergyParticle(
            isDust = Random.nextFloat() < 0.3f,
            seedAngle = Random.nextFloat() * twoPi,
            orbitRadiusFrac = 0.5f + Random.nextFloat() * 1.05f,
            orbitSpeed = if (Random.nextBoolean()) speedMagnitude else -speedMagnitude,
            targetT = Random.nextFloat(),
            targetDiag = Random.nextInt(2),
            targetJitterDp = (Random.nextFloat() - 0.5f) * 5f,
            baseAlpha = 0.25f + Random.nextFloat() * 0.6f,
            radiusDp = 0.7f + Random.nextFloat() * 1.5f,
            phase = Random.nextFloat() * twoPi,
            twinkleSpeed = 0.6f + Random.nextFloat() * 1.2f,
            dustX = Random.nextFloat(),
            dustY = Random.nextFloat(),
            fallDpPerSec = 5f + Random.nextFloat() * 9f
        )
    }
}

/**
 * Intro XOYO CORE: các hạt năng lượng hội tụ thành dấu X phát sáng ở trung tâm,
 * bao quanh bởi nhiều lớp vòng hình học quay ngược chiều và vệt sáng quét,
 * trên nền lưới chấm mờ có chiều sâu. Wordmark hiện ra khi lõi hình thành;
 * dòng trạng thái ở dưới là thông báo khởi tạo thật từ SplashActivity
 * (không phần trăm, không thanh tải giả). Chạm vào màn hình tạo một gợn sóng năng lượng.
 *
 * Một Canvas duy nhất cho toàn bộ hiệu ứng, không blur/shadow lớp; số hạt giảm
 * theo RAM và mức hiệu năng (MotionPrefs); đồng hồ animation chỉ chạy khi màn
 * hình đang hiển thị (theo lifecycle) và đứng yên khi giảm chuyển động.
 */
@Composable
fun SplashLoadingScreen(
    state: SplashLoadingState,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
) {
    val context = LocalContext.current
    val motionSpec = MotionPrefs.spec
    val reducedMotion = motionSpec.reduced

    val particleCount = remember {
        val base = if (isLowRamDevice(context)) 56 else 96
        (base * motionSpec.durationScale.coerceIn(0.4f, 1f))
            .toInt()
            .coerceAtLeast(36)
    }
    val particles = remember(particleCount) { seedParticles(particleCount) }

    // Đồng hồ animation tự chạy: chỉ tích lũy thời gian khi màn hình đang hiển thị.
    var animTimeMsState = remember {
        mutableLongStateOf(if (reducedMotion) IntroClock.SettledMs else 0L)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) animTimeMsState.longValue = IntroClock.SettledMs
    }
    LaunchedEffect(lifecycleState, reducedMotion) {
        if (!reducedMotion &&
            (lifecycleState == Lifecycle.State.STARTED || lifecycleState == Lifecycle.State.RESUMED)
        ) {
            var lastFrameMs = -1L
            while (true) {
                withFrameMillis { frameTimeMs ->
                    if (lastFrameMs >= 0L) {
                        val dt = (frameTimeMs - lastFrameMs).coerceIn(0L, 50L)
                        animTimeMsState.longValue += dt
                    }
                    lastFrameMs = frameTimeMs
                }
            }
        }
    }

    // Gợn sóng lan ra mỗi khi bước khởi tạo thật chuyển sang việc mới (có giãn lượt).
    val effectiveMessage = state.message ?: stringResource(R.string.splash_loading_preparing)
    var pulseStartMs by remember { mutableLongStateOf(-1L) }
    var lastPulseMs by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(effectiveMessage) {
        val now = animTimeMsState.longValue
        if (now - lastPulseMs >= 800L) {
            pulseStartMs = now
            lastPulseMs = now
        }
    }

    var rippleStartMs by remember { mutableLongStateOf(-1L) }
    var rippleCenter by remember { mutableLongStateOf(0L) } // đóng gói Offset trong Long, xem bên dưới

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBg)
            .then(
                if (!reducedMotion && state.error == null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { offset ->
                            rippleCenter = packOffset(offset)
                            rippleStartMs = animTimeMsState.longValue
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        val localDensity = LocalDensity.current
        val vminDp = minOf(maxWidth, maxHeight).value
        val compact = maxHeight < 500.dp
        val coreCenterFracY = if (compact) 0.34f else 0.38f
        val outerRDp = if (compact) {
            (vminDp * 0.30f).coerceIn(84f, 120f)
        } else {
            (vminDp * 0.30f).coerceIn(120f, 168f)
        }
        val coreCenterYDp = maxHeight.value * coreCenterFracY
        val wordmarkTopDp = coreCenterYDp + outerRDp + if (compact) 16f else 24f

        val bgBrush = remember(maxWidth, maxHeight) {
            with(localDensity) {
                Brush.radialGradient(
                    colors = listOf(VoidCore, VoidBg, VoidBg),
                    center = Offset(maxWidth.toPx() / 2f, maxHeight.toPx() * coreCenterFracY),
                    radius = minOf(maxWidth, maxHeight).toPx() * 0.8f
                )
            }
        }

        val coreCxPx = with(localDensity) { maxWidth.toPx() / 2f }
        val coreCyPx = with(localDensity) { maxHeight.toPx() * coreCenterFracY }
        val halfPx = with(localDensity) { (outerRDp * 0.36f).dp.toPx() }
        val halfYPx = halfPx * 0.95f

        // Bút vẽ cho hai nét chữ X (gradient + bóng sáng thật của Android) và vệt sáng quét.
        val xPaintA = remember {
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
            }
        }
        val xPaintB = remember {
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
            }
        }
        val argbGlow = android.graphics.Color.argb(255, 241, 242, 255)
        val argbRing = android.graphics.Color.argb(255, 169, 180, 236)
        val gradA = remember(coreCxPx, coreCyPx, halfPx, halfYPx) {
            android.graphics.LinearGradient(
                coreCxPx - halfPx, coreCyPx - halfYPx,
                coreCxPx + halfPx, coreCyPx + halfYPx,
                intArrayOf(argbGlow, argbRing), null,
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        val gradB = remember(coreCxPx, coreCyPx, halfPx, halfYPx) {
            android.graphics.LinearGradient(
                coreCxPx + halfPx, coreCyPx - halfYPx,
                coreCxPx - halfPx, coreCyPx + halfYPx,
                intArrayOf(argbRing, argbGlow), null,
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        val sweepShader = remember(coreCxPx, coreCyPx) {
            android.graphics.SweepGradient(
                coreCxPx, coreCyPx,
                intArrayOf(
                    android.graphics.Color.argb(0, 169, 180, 236),
                    android.graphics.Color.argb(110, 199, 206, 255),
                    android.graphics.Color.argb(0, 169, 180, 236),
                    android.graphics.Color.argb(0, 169, 180, 236)
                ),
                floatArrayOf(0f, 0.3f, 0.55f, 1f)
            )
        }
        val sweepPaint = remember {
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
            }
        }
        val sweepMatrix = remember { android.graphics.Matrix() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
        ) {
            val speedScale = motionSpec.durationScale

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h * coreCenterFracY
                val pxPerDp = density
                val t = animTimeMsState.longValue.toFloat()
                val ts = t / 1000f
                val center = Offset(cx, cy)
                val outerR = outerRDp * pxPerDp
                val ringsAlpha = outCubic(seg(t, IntroClock.RingsStart, IntroClock.RingsEnd))

                // Nền: lưới chấm mờ tạo chiều sâu, tĩnh.
                val gridStep = 34f * pxPerDp
                var gy = gridStep * 0.5f
                while (gy < h) {
                    var gx = gridStep * 0.5f
                    while (gx < w) {
                        drawCircle(
                            color = ParticleColor.copy(alpha = 0.05f),
                            radius = 1f * pxPerDp,
                            center = Offset(gx, gy)
                        )
                        gx += gridStep
                    }
                    gy += gridStep
                }
                drawCircle(
                    color = RingColor.copy(alpha = 0.045f),
                    radius = outerR * 1.45f,
                    center = center,
                    style = Stroke(width = 1f * pxPerDp)
                )
                drawCircle(
                    color = RingColor.copy(alpha = 0.07f),
                    radius = outerR * 1.9f,
                    center = center,
                    style = Stroke(width = 1f * pxPerDp)
                )

                // Vòng vệt sáng quét quanh lõi trong như luồng năng lượng chạy vòng.
                if (ringsAlpha > 0f) {
                    val sweepRadius = outerR * 0.60f
                    sweepPaint.shader = sweepShader
                    sweepPaint.strokeWidth = 9f * pxPerDp
                    sweepPaint.alpha = (255 * ringsAlpha).toInt()
                    sweepMatrix.setRotate((ts * 20f * speedScale) % 360f, cx, cy)
                    sweepShader.setLocalMatrix(sweepMatrix)
                    drawContext.canvas.nativeCanvas.drawCircle(cx, cy, sweepRadius, sweepPaint)

                    // Vòng ngoài cùng: vòng mờ toàn cảnh + vòng tick quay ngược chiều.
                    drawCircle(
                        color = RingColor.copy(alpha = 0.10f * ringsAlpha),
                        radius = outerR,
                        center = center,
                        style = Stroke(width = 1f * pxPerDp)
                    )
                    val tickRot = -(ts * 12f * speedScale) % 360f
                    val tickCount = 60
                    for (i in 0 until tickCount) {
                        val ang = Math.toRadians((tickRot + i * (360f / tickCount)).toDouble())
                        val cosA = cos(ang.toFloat())
                        val sinA = sin(ang.toFloat())
                        val long = i % 5 == 0
                        val tickHalf = (if (long) 4.5f else 2.5f) * pxPerDp
                        val r1 = outerR - tickHalf
                        val r2 = outerR + tickHalf
                        drawLine(
                            color = RingColor.copy(alpha = (if (long) 0.5f else 0.28f) * ringsAlpha),
                            start = Offset(cx + cosA * r1, cy + sinA * r1),
                            end = Offset(cx + cosA * r2, cy + sinA * r2),
                            strokeWidth = 1f * pxPerDp
                        )
                    }

                    // Vòng giữa: hai cung sáng đối nhau quay cùng chiều kim đồng hồ.
                    val midR = outerR * 0.78f
                    val midRot = (ts * 28f * speedScale) % 360f
                    drawCircle(
                        color = RingColor.copy(alpha = 0.12f * ringsAlpha),
                        radius = midR,
                        center = center,
                        style = Stroke(width = 1f * pxPerDp)
                    )
                    for (k in 0..1) {
                        drawArc(
                            color = RingColor,
                            startAngle = -90f + midRot + k * 180f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(cx - midR, cy - midR),
                            size = Size(midR * 2f, midR * 2f),
                            alpha = 0.65f * ringsAlpha,
                            style = Stroke(width = 1.5f * pxPerDp)
                        )
                    }

                    // Vòng trong: một cung sáng ngắn quay nhanh hơn, tạo lớp chuyển động chồng lớp.
                    val innerR = outerR * 0.60f
                    drawArc(
                        color = GlowColor,
                        startAngle = -90f - (ts * 65f * speedScale) % 360f,
                        sweepAngle = 60f,
                        useCenter = false,
                        topLeft = Offset(cx - innerR, cy - innerR),
                        size = Size(innerR * 2f, innerR * 2f),
                        alpha = 0.8f * ringsAlpha,
                        style = Stroke(width = 1.5f * pxPerDp)
                    )
                }

                // Gợn sóng khi chuyển bước khởi tạo thật.
                if (!reducedMotion && pulseStartMs >= 0L) {
                    val p = (t - pulseStartMs) / 900f
                    if (p in 0f..1f) {
                        val ease = outCubic(p)
                        drawCircle(
                            color = RingColor,
                            radius = outerR * (1f + 0.38f * ease),
                            center = center,
                            alpha = (1f - p) * 0.45f,
                            style = Stroke(width = 1.5f * pxPerDp)
                        )
                    }
                }

                // Gợn sóng khi chạm vào màn hình.
                if (!reducedMotion && rippleStartMs >= 0L) {
                    val p = (t - rippleStartMs) / 750f
                    if (p in 0f..1f) {
                        val rp = unpackOffset(rippleCenter)
                        val radius = 170f * pxPerDp * outCubic(p)
                        if (radius > 0f) {
                            drawCircle(
                                color = RingColor,
                                radius = radius,
                                center = rp,
                                alpha = (1f - p) * 0.5f,
                                style = Stroke(width = 1.5f * pxPerDp)
                            )
                        }
                    }
                }

                // Các hạt năng lượng: bay quanh/trôi, hội tụ thành khung chữ X rồi thả về.
                val particleFade = outCubic(seg(t, 0f, IntroClock.ParticlesFadeEnd))
                if (particleFade > 0f) {
                    for ((index, p) in particles.withIndex()) {
                        val ambient: Offset = if (p.isDust) {
                            var dy = p.dustY * h - p.fallDpPerSec * pxPerDp * ts * speedScale
                            dy = ((dy % h) + h) % h
                            val dx = p.dustX * w +
                                    sin(ts * 0.6f * p.twinkleSpeed + p.phase) * 3f * pxPerDp
                            Offset(dx, dy)
                        } else {
                            val ang = p.seedAngle + p.orbitSpeed * speedScale * ts
                            val r = p.orbitRadiusFrac * outerR *
                                    (1f + 0.05f * sin(ts * 0.4f + p.phase))
                            Offset(
                                cx + cos(ang) * r,
                                cy + sin(ang) * r * 0.94f
                            )
                        }

                        val c = convergeFactor(t, index)
                        val along = p.targetT * 2f - 1f
                        val tx = if (p.targetDiag == 0) along * halfPx else -along * halfPx
                        val ty = along * halfYPx
                        // Chếch vuông góc với nét chéo để hạt không xếp hàng thẳng tắp.
                        val perpLen = hypot(halfPx, halfYPx).coerceAtLeast(1f)
                        val perp = Offset(-ty / perpLen, tx / perpLen)
                        val jitterPx = p.targetJitterDp * pxPerDp
                        val target = Offset(
                            cx + tx + perp.x * jitterPx,
                            cy + ty + perp.y * jitterPx
                        )
                        val pos = Offset(
                            ambient.x + (target.x - ambient.x) * c,
                            ambient.y + (target.y - ambient.y) * c
                        )

                        val twinkle = 0.6f + 0.4f * sin(ts * p.twinkleSpeed + p.phase)
                        // Vệt năng lượng hướng ra ngoài theo phương tâm khi đang hội tụ.
                        if (!p.isDust) {
                            val dirx = pos.x - cx
                            val diry = pos.y - cy
                            val len = hypot(dirx, diry)
                            if (len > 1f) {
                                val trailLen = (8f + 10f * c) * pxPerDp
                                drawLine(
                                    color = RingColor.copy(
                                        alpha = (0.05f + 0.22f * c) * twinkle * particleFade
                                    ),
                                    start = pos,
                                    end = Offset(
                                        pos.x + dirx / len * trailLen,
                                        pos.y + diry / len * trailLen
                                    ),
                                    strokeWidth = 1f * pxPerDp
                                )
                            }
                        }

                        val alpha = (p.baseAlpha * twinkle * (0.55f + 0.7f * c) * particleFade)
                            .coerceIn(0f, 1f)
                        if (alpha > 0.015f) {
                            drawCircle(
                                color = ParticleColor.copy(alpha = alpha),
                                radius = p.radiusDp * pxPerDp * (1f + 0.6f * c),
                                center = pos
                            )
                        }
                    }
                }

                // Dấu X: quầng mờ phía dưới + hai nét gradient phát sáng phía trên.
                val strokeAlpha = outCubic(seg(t, IntroClock.XStart, IntroClock.XEnd))
                if (strokeAlpha > 0f) {
                    val strokeW = (outerRDp * 0.085f).coerceAtLeast(7f) * pxPerDp
                    val cap = StrokeCap.Round
                    drawLine(
                        color = RingColor,
                        start = Offset(cx - halfPx, cy - halfYPx),
                        end = Offset(cx + halfPx, cy + halfYPx),
                        strokeWidth = strokeW * 2.1f,
                        alpha = 0.14f * strokeAlpha,
                        cap = cap
                    )
                    drawLine(
                        color = RingColor,
                        start = Offset(cx + halfPx, cy - halfYPx),
                        end = Offset(cx - halfPx, cy + halfYPx),
                        strokeWidth = strokeW * 2.1f,
                        alpha = 0.14f * strokeAlpha,
                        cap = cap
                    )

                    val shadowRgb = android.graphics.Color.argb(
                        (150 * strokeAlpha).toInt(), 169, 180, 236
                    )
                    val shadowRadius = 16f * pxPerDp * (0.9f + 0.1f * sin(ts * 1.9f))
                    xPaintA.shader = gradA
                    xPaintA.strokeWidth = strokeW
                    xPaintA.alpha = (255 * strokeAlpha).toInt()
                    xPaintA.setShadowLayer(shadowRadius, 0f, 0f, shadowRgb)
                    xPaintB.shader = gradB
                    xPaintB.strokeWidth = strokeW
                    xPaintB.alpha = (255 * strokeAlpha).toInt()
                    xPaintB.setShadowLayer(shadowRadius, 0f, 0f, shadowRgb)
                    val nc = drawContext.canvas.nativeCanvas
                    nc.drawLine(cx - halfPx, cy - halfYPx, cx + halfPx, cy + halfYPx, xPaintA)
                    nc.drawLine(cx + halfPx, cy - halfYPx, cx - halfPx, cy + halfYPx, xPaintB)

                    // Điểm giao nhau: hạt nhân sáng thở nhẹ.
                    val nodeAlpha = outCubic(seg(t, IntroClock.NodeStart, IntroClock.NodeEnd))
                    if (nodeAlpha > 0f) {
                        val breathe = 1f + 0.12f * sin(ts * 1.9f)
                        val nodeR = strokeW * 0.34f * breathe
                        drawCircle(
                            color = RingColor.copy(alpha = 0.12f * nodeAlpha),
                            radius = nodeR * 3.4f,
                            center = center
                        )
                        drawCircle(
                            color = GlowColor.copy(alpha = 0.18f * nodeAlpha),
                            radius = nodeR * 1.9f,
                            center = center
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, GlowColor, Color.Transparent),
                                center = center,
                                radius = nodeR * 1.5f
                            ),
                            radius = nodeR * 1.5f,
                            center = center,
                            alpha = nodeAlpha
                        )
                    }
                }
            }

            if (state.error != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.padding(horizontal = 32.dp)) {
                        LoadingError(error = state.error, onRetry = onRetry)
                    }
                }
            } else {
                IntroWordmark(
                    animTimeMsState = animTimeMsState,
                    topPaddingDp = wordmarkTopDp
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = if (compact) 20.dp else 44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IntroStatus(
                        message = effectiveMessage,
                        animTimeMsState = animTimeMsState
                    )
                }
            }
        }
    }
}

/** Đóng gói Offset vào Long để giữ trong snapshot state rẻ (đợt chạm tạo gợn sóng). */
private fun packOffset(offset: Offset): Long =
    (offset.x.toBits().toLong() shl 32) or (offset.y.toBits().toLong() and 0xFFFF_FFFFL)

private fun unpackOffset(packed: Long): Offset =
    Offset(Float.fromBits((packed shr 32).toInt()), Float.fromBits(packed.toInt()))

/**
 * Cụm chữ XOYO / LAUNCHER ngay dưới vòng sáng: lần lượt hiện ra (mờ + trượt nhẹ)
 * sau khi lõi bắt đầu hình thành. Khoảng chữ cộng thêm một khoảng ở cuối dòng
 * nên bù lại một nửa ở phía trước để chữ đứng đúng tâm.
 */
@Composable
private fun IntroWordmark(
    animTimeMsState: MutableLongState,
    topPaddingDp: Float,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = topPaddingDp.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "XOYO",
                modifier = Modifier
                    .padding(start = 14.dp)
                    .graphicsLayer {
                        val t = animTimeMsState.longValue.toFloat()
                        val p = outCubic(seg(t, IntroClock.BrandStart, IntroClock.BrandEnd))
                        alpha = p
                        translationY = (1f - p) * 10f * density
                    },
                style = TextStyle(
                    color = GlowColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Light,
                    fontSize = 30.sp,
                    letterSpacing = 0.5.em,
                    textAlign = TextAlign.Center
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "LAUNCHER",
                modifier = Modifier
                    .padding(start = 8.dp)
                    .graphicsLayer {
                        val t = animTimeMsState.longValue.toFloat()
                        val p = outCubic(seg(t, IntroClock.SubStart, IntroClock.SubEnd))
                        alpha = p
                        translationY = (1f - p) * 8f * density
                    },
                style = TextStyle(
                    color = TextDimColor,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    letterSpacing = 0.4.em,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}

/**
 * Dòng trạng thái khởi tạo thật ở cuối màn hình: chấm sáng nhịp đập + thông báo
 * thật từ SplashActivity (đã có bản địa hóa), hiện ra dần khi intro hình thành.
 */
@Composable
private fun IntroStatus(
    message: String,
    animTimeMsState: MutableLongState,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer {
            val t = animTimeMsState.longValue.toFloat()
            alpha = outCubic(seg(t, IntroClock.StatusStart, IntroClock.StatusEnd))
        }
    ) {
        Box(
            modifier = Modifier.size(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .graphicsLayer {
                        val t = animTimeMsState.longValue.toFloat()
                        alpha = 0.35f + 0.35f * sin(t / 1000f * 2.4f + 1f)
                    }
                    .background(RingColor.copy(alpha = 0.25f))
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(GlowColor)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 24.dp),
            style = TextStyle(
                color = TextDimColor,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                letterSpacing = 0.08.em,
                textAlign = TextAlign.Center
            ),
            maxLines = 2
        )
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
