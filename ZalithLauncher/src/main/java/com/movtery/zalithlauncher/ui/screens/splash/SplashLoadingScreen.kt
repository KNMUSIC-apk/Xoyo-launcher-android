/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.splash

import android.graphics.BitmapFactory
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.Path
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
import kotlin.math.roundToInt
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
    /** true khi khởi tạo xong: intro chuyển sang chuỗi thoát vòng tròn lan tỏa. */
    val finished: Boolean = false,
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
    const val RingsStart = 0f
    const val RingsEnd = 700f
    const val ParticlesFadeEnd = 300f
    const val LogoStart = 60f
    const val LogoEnd = 710f
    const val BrandStart = 450f
    const val BrandEnd = 1150f
    const val SubStart = 750f
    const val SubEnd = 1500f
    const val StatusStart = 250f
    const val StatusEnd = 800f
    const val ReleaseStart = 1300f
    const val ReleaseEnd = 2100f

    /** Khung hình đã ổn định hoàn toàn, dùng khi giảm chuyển động. */
    const val SettledMs = 2400L
}

private fun seg(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)

private fun outCubic(t: Float): Float {
    val u = 1f - t
    return 1f - u * u * u
}

/** Hệ số hội tụ của hạt thứ [index] tại thời điểm [t]: bay vào khung chữ X rồi thả về quỹ đạo. */
private fun convergeFactor(t: Float, index: Int): Float {
    // Bắt đầu đã gần như hội tụ sẵn (riseStart âm) nên khung hình đầu tiên
    // đã là vòng hạt ôm quanh logo, không còn cảnh nền đen chỉ có một chấm sáng.
    val riseStart = -650f + (index % 12) * 35f
    val rise = outCubic(seg(t, riseStart, riseStart + 850f))
    val releaseStart = IntroClock.ReleaseStart + (index % 8) * 50f
    val release = outCubic(seg(t, releaseStart, releaseStart + 800f))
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
    message: String?,
    error: String?,
    finished: Boolean,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    /** Gọi khi vòng tròn thoát lan tới mốc bàn giao sang MainActivity; Boolean = có phát hiệu ứng vòng tròn ở sảnh hay không. */
    onExitHandoff: (Boolean) -> Unit = {},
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
        // Vào thẳng trạng thái đã hình thành nếu màn này xuất hiện đúng lúc thoát
        // (ví dụ quay lại Loading sau màn Welcome khi khởi tạo đã xong).
        mutableLongStateOf(if (reducedMotion || finished) IntroClock.SettledMs else 0L)
    }
    val exitStartMsState = remember { mutableLongStateOf(-1L) }
    val exitFadeState = remember { mutableFloatStateOf(1f) }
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
                    val exitStart = exitStartMsState.longValue
                    exitFadeState.floatValue = if (exitStart < 0L) 1f else 1f - 0.88f * seg(
                        (animTimeMsState.longValue - exitStart).toFloat(),
                        SplashRevealSpec.ExpandStartMs,
                        SplashRevealSpec.HandoffMs
                    )
                }
            }
        }
    }

    // Gợn sóng lan ra mỗi khi bước khởi tạo thật chuyển sang việc mới (có giãn lượt).
    val effectiveMessage = message ?: stringResource(R.string.splash_loading_preparing)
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

    // Chuỗi thoát vòng tròn: khi khởi tạo xong, vòng lan ra từ logo rồi bàn giao
    // sang MainActivity ở mốc HandoffMs để sảnh hiện bên trong vòng tròn đó.
    LaunchedEffect(finished) {
        if (!finished) return@LaunchedEffect
        if (reducedMotion) {
            onExitHandoff(false)
            return@LaunchedEffect
        }
        if (exitStartMsState.longValue < 0L) {
            exitStartMsState.longValue = animTimeMsState.longValue
        }
        var handedOff = false
        while (!handedOff) {
            withFrameMillis {
                val elapsed = animTimeMsState.longValue - exitStartMsState.longValue
                if (elapsed >= SplashRevealSpec.HandoffMs.toLong()) {
                    handedOff = true
                    onExitHandoff(true)
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBg)
            .then(
                if (!reducedMotion && error == null) {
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
        val logoSizeDp = outerRDp * 1.24f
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
        val logoBitmap = remember {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_launcher).asImageBitmap()
        }
        val wipePath = remember { Path() }
        val shineBandPath = remember { Path() }
        // XOYO: bảng cos/sin tĩnh của 60 vạch; mỗi frame chỉ cộng một góc quay
        // chung (64 phép nhân) thay vì 60 lần gọi lượng giác.
        val tickCosSin = remember {
            val cosArr = FloatArray(60)
            val sinArr = FloatArray(60)
            for (i in 0 until 60) {
                val ang = Math.toRadians(i * 6.0).toFloat()
                cosArr[i] = cos(ang)
                sinArr[i] = sin(ang)
            }
            cosArr to sinArr
        }
        // XOYO: lưới chấm + hai vòng mờ ngoài là nền tĩnh — vẽ sẵn vào bitmap
        // theo kích thước màn hình một lần, mỗi frame chỉ blit 1 lệnh thay vì
        // phát lại hàng trăm drawCircle. Pixel giữ nguyên hệ số alpha cũ.
        val staticGridBitmap = remember(maxWidth, maxHeight, localDensity.density) {
            val gridPxPerDp = localDensity.density
            val gridWPx = with(localDensity) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
            val gridHPx = with(localDensity) { maxHeight.toPx() }.toInt().coerceAtLeast(1)
            val gridBmp = android.graphics.Bitmap.createBitmap(
                gridWPx, gridHPx, android.graphics.Bitmap.Config.ARGB_8888
            )
            val gridCanvas = android.graphics.Canvas(gridBmp)
            val dotPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(13, 199, 206, 255)
            }
            val gridStepPx = 34f * gridPxPerDp
            var gridY = gridStepPx * 0.5f
            while (gridY < gridHPx) {
                var gridX = gridStepPx * 0.5f
                while (gridX < gridWPx) {
                    gridCanvas.drawCircle(gridX, gridY, 1f * gridPxPerDp, dotPaint)
                    gridX += gridStepPx
                }
                gridY += gridStepPx
            }
            val faintRingPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 1f * gridPxPerDp
            }
            val gridOuterRPx = outerRDp * gridPxPerDp
            faintRingPaint.color = android.graphics.Color.argb(11, 169, 180, 236)
            gridCanvas.drawCircle(
                gridWPx / 2f, gridHPx * coreCenterFracY, gridOuterRPx * 1.45f, faintRingPaint
            )
            faintRingPaint.color = android.graphics.Color.argb(18, 169, 180, 236)
            gridCanvas.drawCircle(
                gridWPx / 2f, gridHPx * coreCenterFracY, gridOuterRPx * 1.9f, faintRingPaint
            )
            gridBmp.asImageBitmap()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
        ) {
            val speedScale = motionSpec.durationScale

            Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = exitFadeState.floatValue }) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h * coreCenterFracY
                val pxPerDp = density
                val t = animTimeMsState.longValue.toFloat()
                val ts = t / 1000f
                val exitT = if (exitStartMsState.longValue >= 0L) {
                    (t - exitStartMsState.longValue.toFloat()).coerceAtLeast(0f)
                } else {
                    -1f
                }
                val center = Offset(cx, cy)
                val outerR = outerRDp * pxPerDp
                val logoRingR = outerR * 0.64f
                val ringsAlpha = outCubic(seg(t, IntroClock.RingsStart, IntroClock.RingsEnd))

                // Nền: lưới chấm mờ + vòng mờ là lớp tĩnh, đã vẽ sẵn ở trên.
                drawImage(staticGridBitmap)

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
                    val tickRotRad = Math.toRadians(
                        (-(ts * 12f * speedScale) % 360f).toDouble()
                    ).toFloat()
                    val tickCosR = cos(tickRotRad)
                    val tickSinR = sin(tickRotRad)
                    val tickCount = 60
                    for (i in 0 until tickCount) {
                        val cosA = tickCosSin.first[i] * tickCosR - tickCosSin.second[i] * tickSinR
                        val sinA = tickCosSin.second[i] * tickCosR + tickCosSin.first[i] * tickSinR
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
                    for (index in particles.indices) {
                        val p = particles[index]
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
                        // Điểm đích khi hội tụ: vòng tròn ôm sát logo ở trung tâm.
                        val targetR = logoRingR + p.targetJitterDp * 2f * pxPerDp
                        val target = Offset(
                            cx + cos(p.seedAngle) * targetR,
                            cy + sin(p.seedAngle) * targetR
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

                // Logo trung tâm: "vẽ" dần theo vệt sáng chéo, bloom một nhịp khi xong,
                // rồi vệt sáng quét qua logo lặp lại như nhịp sống (kiểu CS Launcher).
                val floatYPx = sin(ts * 0.9f) * 1.5f * pxPerDp
                val logoCenter = Offset(cx, cy + floatYPx)
                val logoSizePx = outerR * 1.24f
                val logoLeftPx = cx - logoSizePx / 2f
                val logoTopPx = cy + floatYPx - logoSizePx / 2f
                val logoAlpha = outCubic(seg(t, IntroClock.LogoStart, IntroClock.LogoEnd))
                if (logoAlpha > 0f) {
                    val bloom = if (t < IntroClock.LogoEnd) 0f
                    else 1f - outCubic(seg(t, IntroClock.LogoEnd, IntroClock.LogoEnd + 420f))
                    val exitFlare = if (exitT < 0f) 0f else 1f - outCubic(
                        seg(exitT, SplashRevealSpec.ExpandStartMs, 460f)
                    )
                    val bloomAll = bloom + exitFlare
                    val breathe = 1f + 0.08f * sin(ts * 1.6f) + bloomAll * 0.18f
                    val haloR = logoRingR * 1.7f * breathe
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                RingColor.copy(alpha = (0.20f + bloomAll * 0.25f) * logoAlpha),
                                GlowColor.copy(alpha = 0.10f * logoAlpha),
                                Color.Transparent
                            ),
                            center = logoCenter,
                            radius = haloR
                        ),
                        radius = haloR,
                        center = logoCenter
                    )

                    val wipeP = seg(t, IntroClock.LogoStart, IntroClock.LogoEnd)
                    val slantPx = logoSizePx * 0.35f
                    wipePath.reset()
                    wipePath.moveTo(0f, 0f)
                    wipePath.lineTo(logoSizePx * wipeP + slantPx, 0f)
                    wipePath.lineTo(logoSizePx * wipeP, logoSizePx)
                    wipePath.lineTo(0f, logoSizePx)
                    wipePath.close()
                    withTransform({ translate(logoLeftPx, logoTopPx) }) {
                        clipPath(wipePath) {
                            drawImage(
                                image = logoBitmap,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(logoBitmap.width, logoBitmap.height),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(
                                    logoSizePx.roundToInt(),
                                    logoSizePx.roundToInt()
                                ),
                                alpha = logoAlpha
                            )
                        }
                        // Vệt sáng quét qua logo khi đã vẽ xong, chu kỳ 3,2 giây.
                        if (wipeP >= 1f && !reducedMotion) {
                            val shineCycle = ((t - IntroClock.LogoEnd) % 3200f) / 3200f
                            val edgeFade = sin(shineCycle * PI.toFloat())
                            if (edgeFade > 0f) {
                                val bandCx = logoSizePx * (-0.3f + shineCycle * 1.6f)
                                val halfBand = logoSizePx * 0.16f
                                val shear = logoSizePx * 0.30f
                                fun band(halfW: Float, alpha: Float) {
                                    val bandPath = shineBandPath.apply { reset() }
                                    bandPath.moveTo(bandCx - halfW, 0f)
                                    bandPath.lineTo(bandCx + halfW, 0f)
                                    bandPath.lineTo(bandCx + halfW + shear, logoSizePx)
                                    bandPath.lineTo(bandCx - halfW + shear, logoSizePx)
                                    bandPath.close()
                                    drawPath(
                                        bandPath,
                                        color = GlowColor.copy(
                                            alpha = alpha * edgeFade * logoAlpha
                                        )
                                    )
                                }
                                clipPath(wipePath) {
                                    band(halfBand, 0.07f)
                                    band(halfBand * 0.45f, 0.13f)
                                }
                            }
                        }
                        // Đầu bút phát sáng chạy theo mép đang vẽ.
                        if (wipeP < 1f) {
                            val tipX = logoSizePx * wipeP
                            drawLine(
                                color = GlowColor,
                                start = Offset(tipX + slantPx, 0f),
                                end = Offset(tipX, logoSizePx),
                                strokeWidth = 7f * pxPerDp,
                                alpha = (1f - wipeP) * 0.25f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = GlowColor,
                                start = Offset(tipX + slantPx, 0f),
                                end = Offset(tipX, logoSizePx),
                                strokeWidth = 2f * pxPerDp,
                                alpha = (1f - wipeP) * 0.9f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

            }

            // Wordmark dưới logo: dùng Text hệ thống để luôn hiển thị rõ ràng
            // trong lúc chờ (bản vector dễ bị chuỗi thoát làm mờ khi khởi tạo nhanh).
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = wordmarkTopDp.dp)
                    .graphicsLayer {
                        val tt = animTimeMsState.longValue.toFloat()
                        alpha = exitFadeState.floatValue *
                            outCubic(seg(tt, IntroClock.BrandStart, IntroClock.BrandEnd))
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "XOYO",
                    style = TextStyle(
                        color = GlowColor,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        fontSize = if (compact) 28.sp else 36.sp,
                        letterSpacing = 0.35.em,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "LAUNCHER",
                    style = TextStyle(
                        color = RingColor,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 13.sp else 16.sp,
                        letterSpacing = 0.55.em,
                        textAlign = TextAlign.Center
                    )
                )
            }

            // Vòng tròn thoát lan ra từ tâm logo; tới mốc bàn giao sẽ tiếp tục ở MainActivity.
            if (exitStartMsState.longValue >= 0L) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val exitNow = (animTimeMsState.longValue - exitStartMsState.longValue)
                        .toFloat().coerceAtLeast(0f)
                    val wE = size.width
                    val hE = size.height
                    val cxE = wE / 2f
                    val cyE = hE * coreCenterFracY
                    val coverE = hypot(maxOf(cxE, wE - cxE), maxOf(cyE, hE - cyE))
                    val ringRE = outerRDp * localDensity.density * 0.64f
                    val rExit = ringRE + (coverE - ringRE) * SplashRevealSpec.radiusFrac(exitNow)
                    val centerE = Offset(cxE, cyE)
                    drawCircle(
                        color = GlowColor.copy(alpha = 0.16f),
                        radius = rExit,
                        center = centerE,
                        style = Stroke(width = 11f * density)
                    )
                    drawCircle(
                        color = GlowColor.copy(alpha = 0.95f),
                        radius = rExit,
                        center = centerE,
                        style = Stroke(width = 2.5f * density)
                    )
                    drawCircle(
                        color = RingColor.copy(alpha = 0.35f),
                        radius = rExit * 0.93f,
                        center = centerE,
                        style = Stroke(width = 1f * density)
                    )
                }
            }

            if (error != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.padding(horizontal = 32.dp)) {
                        LoadingError(error = error, onRetry = onRetry)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = exitFadeState.floatValue }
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
 * Vẽ wordmark "XOYO" / "LAUNCHER" bằng nét vector của font đã chọn:
 * mỗi chữ là một [Path] đơn vị được phóng theo chiều cao của dòng rồi xếp
 * cách đều; từng chữ lần lượt hiện ra (mờ + trượt nhẹ) so le nhau như nhịp
 * vẽ logo của CS Launcher. Vệt sáng quét qua chữ dùng chung chu kỳ/pha với
 * vệt sáng trên logo ([shineCycle]) và mạnh hơn trong chuỗi thoát ([exitT]).
 */
private fun DrawScope.drawIntroWordmark(
    glyphPaths: Map<Char, Path>,
    centerX: Float,
    wordmarkTopPx: Float,
    brandHeightPx: Float,
    subHeightPx: Float,
    t: Float,
    pxPerDp: Float,
    exitT: Float = -1f,
    shineCycle: Float = -1f,
    bandScratch: Path? = null,
) {
    fun line(
        text: String,
        heightPx: Float,
        trackingFrac: Float,
        color: Color,
        start: Float,
        staggerMs: Float,
        letterDurationMs: Float,
        slideDp: Float,
        topYPx: Float,
    ) {
        if (t < start) return
        val trackingPx = heightPx * trackingFrac
        var totalPx = 0f
        for (ch in text) {
            val glyph = introGlyphs[ch] ?: continue
            totalPx += glyph.widthRatio * heightPx + trackingPx
        }
        totalPx -= trackingPx
        var x = centerX - totalPx / 2f
        var letterIndex = 0
        for (ch in text) {
            val glyph = introGlyphs[ch] ?: continue
            val path = glyphPaths[ch] ?: continue
            val letterStart = start + letterIndex * staggerMs
            val p = outCubic(seg(t, letterStart, letterStart + letterDurationMs))
            if (p > 0f) {
                val ly = topYPx + (1f - p) * slideDp * pxPerDp
                withTransform({
                    translate(x, ly)
                    scale(heightPx, heightPx)
                }) {
                    drawPath(path, color = color.copy(alpha = p))
                }
            }
            x += glyph.widthRatio * heightPx + trackingPx
            letterIndex++
        }

        // Vệt sáng quét qua chữ: trong chuỗi thoát chạy mạnh trái->phải;
        // lúc sống động chạy cùng chu kỳ 3,2 giây và cùng pha với vệt sáng
        // trên logo nên chữ và logo thở cùng một nhịp.
        val sweepP: Float
        val sweepStrength: Float
        if (exitT >= 0f) {
            sweepP = seg(exitT, 60f, 520f)
            sweepStrength = 0.85f
        } else if (shineCycle >= 0f) {
            sweepP = shineCycle
            sweepStrength = 0.35f
        } else {
            sweepP = -1f
            sweepStrength = 0f
        }
        if (sweepP > 0f && sweepP < 1f) {
            val bandHalf = heightPx * 0.85f
            val bandCx = (centerX - totalPx / 2f) + totalPx *
                    (if (exitT >= 0f) sweepP else -0.3f + sweepP * 1.6f)
            val shear = heightPx * 0.7f
            val bandAlpha = sin(sweepP * PI.toFloat())
            val bandPath = (bandScratch ?: Path()).apply {
                reset()
                moveTo(bandCx - bandHalf, topYPx - heightPx * 0.3f)
                lineTo(bandCx + bandHalf, topYPx - heightPx * 0.3f)
                lineTo(bandCx + bandHalf + shear, topYPx + heightPx * 1.3f)
                lineTo(bandCx - bandHalf + shear, topYPx + heightPx * 1.3f)
                close()
            }
                clipPath(bandPath) {
                    var bx = centerX - totalPx / 2f
                    var shineIndex = 0
                    for (ch in text) {
                        val glyph = introGlyphs[ch] ?: continue
                        val path = glyphPaths[ch] ?: continue
                        val letterStart = start + shineIndex * staggerMs
                        val p = outCubic(seg(t, letterStart, letterStart + letterDurationMs))
                        if (p > 0f) {
                            val ly = topYPx + (1f - p) * slideDp * pxPerDp
                            withTransform({
                                translate(bx, ly)
                                scale(heightPx, heightPx)
                            }) {
                                drawPath(path, color = GlowColor.copy(alpha = sweepStrength * bandAlpha * p))
                            }
                        }
                        bx += glyph.widthRatio * heightPx + trackingPx
                        shineIndex++
                    }
                }
            }
    }

    line(
        text = "XOYO",
        heightPx = brandHeightPx,
        trackingFrac = 0.22f,
        color = GlowColor,
        start = IntroClock.BrandStart,
        staggerMs = 70f,
        letterDurationMs = 360f,
        slideDp = 8f,
        topYPx = wordmarkTopPx
    )
    line(
        text = "LAUNCHER",
        heightPx = subHeightPx,
        trackingFrac = 0.34f,
        color = RingColor,
        start = IntroClock.SubStart,
        staggerMs = 45f,
        letterDurationMs = 320f,
        slideDp = 6f,
        topYPx = wordmarkTopPx + brandHeightPx + 12f * pxPerDp
    )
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
