/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.splash

import android.annotation.SuppressLint
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.movtery.zalithlauncher.ui.theme.motionTween

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.components.ScalingActionButton
import kotlin.math.roundToInt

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

/** Bảng màu của intro: nền đen lạnh, phát sáng lavender tối giản. */
private val VoidBg = Color(0xFF020206)
private val GlowColor = Color(0xFFF1F2FF)
private val RingColor = Color(0xFFA9B4EC)
private val TextDimColor = Color(0xFF7B82B8)
private val ErrorTintColor = Color(0xFFFF8F7A)
private val ErrorBodyColor = Color(0xFFAEB6DE)

/** Đường dẫn asset của intro HTML - nguồn animation duy nhất (xem assets/intro/xoyo_intro.html). */
private const val INTRO_ASSET_URL = "file:///android_asset/intro/xoyo_intro.html"

/**
 * Màn hình chờ XOYO: intro (điểm sáng → sao → vòng lavender → XOYO/LAUNCHER/
 * "beyond the interface", lặp lại) chạy thẳng từ file HTML gốc trong một WebView,
 * thay vì một bản Compose viết lại song song - một nguồn animation duy nhất, không
 * lệch nhau theo thời gian. Thanh tiến trình và thông báo lỗi thật vẫn là Compose,
 * nằm đè lên trên để không che mất trạng thái khởi động thật.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SplashLoadingScreen(
    state: SplashLoadingState,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
) {
    val context = LocalContext.current

    val rawProgress = state.progress
    val animatedProgress by animateFloatAsState(
        targetValue = (rawProgress ?: 0f).coerceIn(0f, 1f),
        animationSpec = motionTween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "SplashProgress"
    )
    val percent = (animatedProgress * 100).roundToInt()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBg) // nền tĩnh phía sau WebView: luôn có màu đúng ngay cả trước khi trang kịp vẽ
    ) {
        val webView = remember {
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.parseColor("#020206"))
                settings.javaScriptEnabled = true
                isHorizontalScrollBarEnabled = false
                isVerticalScrollBarEnabled = false
                isLongClickable = false
                overScrollMode = View.OVER_SCROLL_NEVER
                // Intro không có liên kết nào cả; chặn mọi điều hướng cho chắc.
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = true
                }
                loadUrl(INTRO_ASSET_URL)
            }
        }
        DisposableEffect(Unit) {
            onDispose { webView.destroy() }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { webView }
        )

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
