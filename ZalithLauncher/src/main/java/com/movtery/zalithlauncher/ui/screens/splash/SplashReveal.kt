/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.splash

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

/**
 * Thông số của chuỗi thoát vòng tròn lan tỏa dùng chung cho hai phía chuyển cảnh:
 * SplashActivity phát vòng tròn từ logo tới mốc bàn giao, MainActivity tiếp tục
 * lan vòng tròn và để lộ sảnh bên trong nó. Bán kính tính theo thời gian tuyệt đối
 * (uptime ở phía MainActivity, đồng hồ animation ở phía intro) nên hai phía khớp
 * nhau dù MainActivity vẽ frame đầu chậm hơn.
 */
object SplashRevealSpec {
    /** Mốc (ms) vòng tròn bắt đầu lan ra từ vòng quanh logo. */
    const val ExpandStartMs = 160f

    /** Mốc (ms) SplashActivity bàn giao sang MainActivity. */
    const val HandoffMs = 480f

    /** Mốc (ms) vòng tròn phủ kín màn hình. */
    const val FullCoverMs = 900f

    /** Hệ số bán kính 0..1 của vòng tròn thoát tại thời điểm [tMs] (smoothstep). */
    fun radiusFrac(tMs: Float): Float {
        val p = ((tMs - ExpandStartMs) / (FullCoverMs - ExpandStartMs)).coerceIn(0f, 1f)
        return p * p * (3f - 2f * p)
    }

    fun seg(t: Float, start: Float, end: Float): Float =
        ((t - start) / (end - start)).coerceIn(0f, 1f)
}

private val RevealBg = Color(0xFF020206)
private val RevealCore = Color(0xFF0A0C1C)
private val RevealGlow = Color(0xFFF1F2FF)
private val RevealRing = Color(0xFFA9B4EC)

/**
 * Lớp phủ tiếp nối vòng tròn thoát ở phía sảnh (MainActivity): phần ngoài vòng tròn
 * được che bằng nền tối của intro, sảnh hiện dần bên trong vòng tròn đang lan ra
 * từ tâm logo cho tới khi phủ kín màn hình thì lớp phủ biến mất.
 *
 * @param startUptimeMs mốc [SystemClock.uptimeMillis] lúc chuỗi thoát bắt đầu ở SplashActivity
 */
@Composable
fun SplashRevealOverlay(startUptimeMs: Long) {
    var elapsedMs by remember(startUptimeMs) {
        mutableLongStateOf((SystemClock.uptimeMillis() - startUptimeMs).coerceAtLeast(0L))
    }
    var done by remember(startUptimeMs) { mutableStateOf(false) }

    LaunchedEffect(startUptimeMs) {
        while (!done) {
            withFrameMillis {
                val elapsed = (SystemClock.uptimeMillis() - startUptimeMs).coerceAtLeast(0L)
                elapsedMs = elapsed
                if (elapsed >= SplashRevealSpec.FullCoverMs.toLong()) {
                    done = true
                }
            }
        }
    }
    if (done) return

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        if (w <= 0f || h <= 0f) return@BoxWithConstraints

        val pxPerDp = LocalDensity.current.density
        val minDp = minOf(maxWidth, maxHeight).value
        val compact = maxHeight < 500.dp
        val coreCenterFracY = if (compact) 0.34f else 0.38f
        val cx = w / 2f
        val cy = h * coreCenterFracY
        val cover = sqrt(cx * cx + maxOf(cy, h - cy) * maxOf(cy, h - cy))
        // Bán kính vòng quanh logo: khớp với SplashLoadingScreen để vòng tròn liền mạch.
        val outerRDp = if (compact) {
            (minDp * 0.30f).coerceIn(84f, 120f)
        } else {
            (minDp * 0.30f).coerceIn(120f, 168f)
        }
        val ringR = outerRDp * 0.64f * pxPerDp

        // XOYO: cache brush/path theo kích thước thay vì tạo mới mỗi frame, và
        // chỉ đọc thời gian trong pha vẽ (bên dưới) để overlay không recompose
        // mỗi frame đúng lúc MainActivity đang vẽ frame đầu tiên.
        val revealBrush = remember(w, h) {
            Brush.radialGradient(
                colors = listOf(RevealCore, RevealBg),
                center = Offset(cx, cy),
                radius = cover * 0.85f
            )
        }
        val holePath = remember { Path() }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = elapsedMs.toFloat()
            val r = ringR + (cover - ringR) * SplashRevealSpec.radiusFrac(t)
            val edgeFade = 1f - SplashRevealSpec.seg(t, 780f, SplashRevealSpec.FullCoverMs)

            holePath.reset()
            holePath.fillType = PathFillType.EvenOdd
            holePath.addRect(Rect(0f, 0f, size.width, size.height))
            if (r > 0f) {
                holePath.addOval(Rect(cx - r, cy - r, cx + r, cy + r))
            }
            drawPath(path = holePath, brush = revealBrush)
            if (r > 0f && edgeFade > 0f) {
                val center = Offset(cx, cy)
                drawCircle(
                    color = RevealGlow.copy(alpha = 0.16f * edgeFade),
                    radius = r,
                    center = center,
                    style = Stroke(width = 11f * pxPerDp)
                )
                drawCircle(
                    color = RevealGlow.copy(alpha = 0.95f * edgeFade),
                    radius = r,
                    center = center,
                    style = Stroke(width = 2.5f * pxPerDp)
                )
                drawCircle(
                    color = RevealRing.copy(alpha = 0.35f * edgeFade),
                    radius = r * 0.93f,
                    center = center,
                    style = Stroke(width = 1f * pxPerDp)
                )
            }
        }
    }
}
