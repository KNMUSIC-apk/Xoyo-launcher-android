/* XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md) */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitPointerEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * XOYO: các lớp hiệu ứng nền cho thẻ phiên bản ở sảnh. Mỗi chủ đề nền
 * ([com.movtery.zalithlauncher.setting.enums.VersionCardTheme]) có một
 * animation riêng; khi bật giảm chuyển động (`MotionPrefs.spec.loops` tắt)
 * hiệu ứng đứng yên ở một khung hình tĩnh.
 */

/**
 * Vệt sáng quét ngang chậm trên nền gradient tĩnh, tạo cảm giác bề mặt
 * "sống" thay vì phẳng lì.
 */
@Composable
fun GradientSheen(modifier: Modifier = Modifier) {
    val phase = if (MotionPrefs.spec.loops) {
        val transition = rememberInfiniteTransition(label = "versionCardSheen")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        )
        value
    } else {
        0.35f
    }
    Canvas(modifier) {
        val band = size.width * 0.5f
        val centerX = -band + phase * (size.width + 2f * band)
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.10f),
                    Color.Transparent,
                ),
                startX = centerX - band / 2f,
                endX = centerX + band / 2f,
            ),
        )
    }
}

/**
 * Cực quang: hai dải gradient chéo chuyển màu vòng tròn (tím → hồng → lam →
 * ngọc bích) phủ mờ lên nền tối, pha chuyển màu chạy vô hạn.
 */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    val phase = if (MotionPrefs.spec.loops) {
        val transition = rememberInfiniteTransition(label = "versionCardAurora")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        )
        value
    } else {
        0f
    }
    val palette = listOf(
        Color(0xFF2DD4BF),
        Color(0xFF3B82F6),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
    )
    Canvas(modifier) {
        val seg = phase * palette.size
        val index = floor(seg).toInt() % palette.size
        val frac = seg - floor(seg)
        val c1 = lerp(palette[index], palette[(index + 1) % palette.size], frac)
        val c2 = lerp(palette[(index + 2) % palette.size], palette[(index + 3) % palette.size], frac)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(c1.copy(alpha = 0.55f), c2.copy(alpha = 0.30f), Color.Transparent),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height * 0.75f),
            ),
        )
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, c2.copy(alpha = 0.28f), c1.copy(alpha = 0.45f)),
                start = Offset(0f, size.height * 0.35f),
                end = Offset(size.width, size.height),
            ),
        )
    }
}

/**
 * Cầu vồng xoay: vòng gradient cầu vồng quay chậm sau lưng nội dung thẻ,
 * phủ mờ trên nền tối để chữ vẫn đọc rõ.
 */
@Composable
fun RainbowBackground(modifier: Modifier = Modifier) {
    val rotation = if (MotionPrefs.spec.loops) {
        val transition = rememberInfiniteTransition(label = "versionCardRainbow")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing)),
        )
        value
    } else {
        24f
    }
    val colors = listOf(
        0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047,
        0xFF00ACC1, 0xFF3949AB, 0xFF8E24AA, 0xFFE53935,
    ).map { Color(it).copy(alpha = 0.55f) }
    BoxWithConstraints(modifier) {
        Box(
            Modifier
                .size(maxWidth * 1.6f)
                .align(Alignment.Center)
                .rotate(rotation)
                .background(Brush.sweepGradient(colors)),
        )
    }
}

private data class EmberParticle(
    /** Vị trí ngang tương đối 0..1 trong khung. */
    val xFrac: Float,
    /** Tốc độ bay lên (vòng đời mỗi giây). */
    val speed: Float,
    val sizeDp: Float,
    val phase: Float,
    /** Tần số lắc ngang (rad/s). */
    val swayFreq: Float,
    val swayAmpDp: Float,
)

/**
 * Than hồng: các hạt lửa cam/vàng bay lên từ đáy thẻ, nhấp nháy và tắt dần
 * theo vòng đời, trên nền nâu đen.
 */
@Composable
fun EmberBackground(modifier: Modifier = Modifier) {
    val particles = remember {
        val random = Random(20261223)
        List(26) {
            EmberParticle(
                xFrac = random.nextFloat(),
                speed = 0.05f + random.nextFloat() * 0.08f,
                sizeDp = 1f + random.nextFloat() * 2.2f,
                phase = random.nextFloat(),
                swayFreq = 0.6f + random.nextFloat() * 1.4f,
                swayAmpDp = 4f + random.nextFloat() * 9f,
            )
        }
    }
    var timeSec by remember { mutableFloatStateOf(0f) }
    if (MotionPrefs.spec.loops) {
        LaunchedEffect(Unit) {
            var last = 0L
            while (true) {
                withFrameMillis { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1000f).coerceIn(0f, 0.05f)
                    last = now
                    timeSec += dt
                }
            }
        }
    }
    val t = timeSec
    Canvas(modifier) {
        for (p in particles) {
            val life = ((t * p.speed + p.phase) % 1f + 1f) % 1f
            val y = size.height * (1f - life)
            val x = p.xFrac * size.width +
                sin(t * p.swayFreq + p.phase * 2f * PI.toFloat()) * p.swayAmpDp.dp.toPx()
            val flicker = 0.72f + 0.28f * sin(t * 11f + p.phase * 40f)
            val alpha = (sin(PI.toFloat() * life) * flicker).coerceIn(0f, 1f)
            val color = lerp(Color(0xFFFFD54F), Color(0xFFE64A19), life)
            val radius = p.sizeDp.dp.toPx() * (1f - life * 0.4f)
            drawCircle(color = color.copy(alpha = alpha * 0.16f), radius = radius * 3f, center = Offset(x, y))
            drawCircle(color = color.copy(alpha = alpha), radius = radius, center = Offset(x, y))
        }
    }
}

/**
 * Mô phỏng lưới pixel "PixelRipple" (bản gốc viết bằng Rust): lưới chấm
 * xanh phát sáng theo ba lớp — quầng sáng đáy thẻ, sóng lan tỏa từ tâm
 * (mỗi 3 giây một vòng, tối đa 4 vòng) và vùng sáng bám theo con trỏ/ngón
 * tay lướt qua thẻ. Chạm vào thẻ không bị chặn: con trỏ chỉ được quan sát
 * ở lượt Initial.
 */
@Composable
fun PixelRippleBackground(modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val sim = remember { PixelRippleSim() }
    var tick by remember { mutableIntStateOf(0) }
    val reducedMotion = !MotionPrefs.spec.loops
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameMillis { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1000f).coerceIn(0f, 0.05f)
                last = now
                sim.update(dt, reducedMotion)
                tick++
            }
        }
    }
    Canvas(
        modifier
            .onSizeChanged { size ->
                sim.resize(
                    widthPx = size.width.toFloat(),
                    heightPx = size.height.toFloat(),
                    cellPx = with(density) { 18.dp.toPx() },
                    waveSigmaPx = with(density) { 48.dp.toPx() },
                    pointerRadiusPx = with(density) { 170.dp.toPx() },
                )
            }
            .pointerInput(sim) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        sim.setPointer(change.position.x, change.position.y, change.pressed)
                    }
                }
            },
    ) {
        // Đọc tick trong pha vẽ để mỗi khung hình mô phỏng buộc vẽ lại.
        @Suppress("UNUSED_EXPRESSION")
        tick
        for (pixel in sim.pixels) {
            if (pixel.a == 0) continue
            drawCircle(
                color = Color(pixel.r, pixel.g, pixel.b, pixel.a),
                radius = pixel.size * 0.5f,
                center = Offset(pixel.x, pixel.y),
            )
        }
    }
}

/**
 * Lõi mô phỏng của [PixelRippleBackground] — chuyển thể trực tiếp từ bản
 * Rust: mỗi ô lưới là một pixel có vị trí/cỡ/màu riêng, cường độ phát sáng
 * tổng hợp từ quầng đáy + sóng lan tỏa + ánh con trỏ rồi nội suy bảng màu
 * xanh dương (31,74,142) → (101,181,255).
 */
private class PixelRippleSim {
    class Px(
        var x: Float = 0f,
        var y: Float = 0f,
        var size: Float = 0f,
        var r: Int = 0,
        var g: Int = 0,
        var b: Int = 0,
        var a: Int = 0,
    )

    private data class Ripple(var age: Float = 0f, val id: Int = 0)

    var pixels: List<Px> = emptyList()
        private set

    private var width = 0f
    private var height = 0f
    private var cell = 18f
    private var waveSigma = 48f
    private var pointerRadius = 170f
    private val ripples = mutableListOf<Ripple>()
    private var pointerX = 0f
    private var pointerY = 0f
    private var pointerTargetX = 0f
    private var pointerTargetY = 0f
    private var pointerAlpha = 0f
    private var pointerAlphaTarget = 0f
    private var time = 0f
    private var nextRipple = 0f
    private var ringId = 0

    fun resize(widthPx: Float, heightPx: Float, cellPx: Float, waveSigmaPx: Float, pointerRadiusPx: Float) {
        val w = widthPx.coerceAtLeast(1f)
        val h = heightPx.coerceAtLeast(1f)
        if (pixels.isNotEmpty() && kotlin.math.abs(width - w) < 1f && kotlin.math.abs(height - h) < 1f && cell == cellPx) {
            return
        }
        width = w
        height = h
        cell = cellPx
        waveSigma = waveSigmaPx
        pointerRadius = pointerRadiusPx
        val columns = (w / cell).toInt() + 2
        val rows = (h / cell).toInt() + 2
        val list = ArrayList<Px>(columns * rows)
        for (row in 0 until rows) {
            for (col in 0 until columns) {
                list.add(
                    Px(
                        x = col * cell,
                        y = row * cell,
                        size = cell * 0.26f,
                    ),
                )
            }
        }
        pixels = list
    }

    fun setPointer(x: Float, y: Float, active: Boolean) {
        pointerTargetX = x
        pointerTargetY = y
        pointerAlphaTarget = if (active) 1f else 0f
    }

    fun update(delta: Float, reducedMotion: Boolean) {
        val dt = delta.coerceIn(0f, MAX_DT)

        if (!reducedMotion) {
            time += dt
            nextRipple += dt
            if (nextRipple >= 3f) {
                nextRipple = 0f
                if (ripples.size < MAX_RIPPLES) {
                    ripples.add(Ripple(age = 0f, id = ringId))
                    ringId++
                }
            }
        }

        for (ripple in ripples) ripple.age += dt
        ripples.removeAll { it.age >= 8f }

        val follow = 1f - exp(-dt * 12f)
        pointerX += (pointerTargetX - pointerX) * follow
        pointerY += (pointerTargetY - pointerY) * follow
        pointerAlpha += (pointerAlphaTarget - pointerAlpha) * (1f - exp(-dt / 0.2f))

        renderPixels()
    }

    private fun renderPixels() {
        val w = width
        val h = height
        val t = time
        val reach = hypot(w, h)
        val originX = w * 0.5f
        val originY = h * 0.48f

        for (pixel in pixels) {
            val x = pixel.x
            val y = pixel.y
            var intensity = 0f

            // Quầng sáng đáy thẻ.
            val gx = (x - w * 0.5f) / (w * 1.05f)
            val gy = (h - y) / (h * 0.6f)
            val glow = (1f - (hypot(gx, gy) / 0.8f).coerceIn(0f, 1f)).coerceAtLeast(0f)
            intensity += glow * 0.45f

            // Sóng lan tỏa từ tâm.
            val distance = hypot(x - originX, y - originY)
            for (ripple in ripples) {
                val radius = ripple.age * (reach / 6.2f)
                val diff = (distance - radius) / waveSigma
                val wave = exp(-diff * diff)
                val fade = (1f - (radius / reach) * (radius / reach)).coerceIn(0f, 1f)
                intensity += wave * fade * 0.85f
            }

            // Ánh bám con trỏ/ngón tay.
            if (pointerAlpha > 0.01f) {
                val d = hypot(x - pointerX, y - pointerY)
                if (d < pointerRadius) {
                    val falloff = 1f - d / pointerRadius
                    val pulse = 0.6f + 0.4f * sin(t * PI.toFloat() / 1.6f)
                    intensity += falloff * falloff * pointerAlpha * pulse * 0.5f
                }
            }

            val v = intensity.coerceIn(0f, 1f)

            // Bảng màu xanh dương: (31,74,142,a=100) → (101,181,255,a=255).
            pixel.r = (31f + 70f * v).toInt()
            pixel.g = (74f + 107f * v).toInt()
            pixel.b = (142f + 113f * v).toInt()
            pixel.a = (100f + 155f * v).toInt()
            pixel.size = cell * (0.26f + 0.35f * v)
        }
    }

    private companion object {
        const val MAX_DT = 0.05f
        const val MAX_RIPPLES = 4
    }
}
