/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.game.elements

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.performance.OverlayDeviceMetrics
import com.movtery.zalithlauncher.setting.enums.FpsDisplayMode
import com.movtery.zalithlauncher.ui.components.FloatingBall
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DraggableGameBall(
    position: Offset,
    onPositionChanged: (Offset) -> Unit,
    onSavePos: () -> Unit,
    gameFps: () -> Int?,
    fpsDisplayMode: FpsDisplayMode,
    fpsHistory: () -> List<Int>,
    fpsMax: () -> Int,
    fpsMin: () -> Int,
    showFps: Boolean,
    metrics: () -> OverlayDeviceMetrics,
    showMemory: Boolean,
    showCpu: Boolean,
    showGpu: Boolean,
    vertical: Boolean,
    scale: Float,
    opened: Boolean,
    alpha: Float = 1f,
    onClick: () -> Unit = {}
) {
    FloatingBall(
        modifier = Modifier.focusProperties {
            canFocus = false
        },
        position = position,
        onPositionChanged = onPositionChanged,
        onSavePos = onSavePos,
        onClick = onClick,
        alpha = alpha,
        //nền do GameBallContent tự vẽ, để khung ngoài không bị kẹt khi đổi kích thước
        color = Color.Transparent
    ) {
        GameBallContent(
            fps = if (showFps) gameFps() else null,
            fpsDisplayMode = fpsDisplayMode,
            fpsHistory = fpsHistory,
            fpsMax = fpsMax,
            fpsMin = fpsMin,
            metrics = metrics(),
            showMemory = showMemory,
            showCpu = showCpu,
            showGpu = showGpu,
            vertical = vertical,
            scale = scale,
            opened = opened,
        )
    }
}

/**
 * Lớp phủ trong game. Mỗi mục chỉ hiện khi được bật VÀ đã có số đo thật.
 * Mục không đo được (máy chặn quyền đọc cảm biến, GPU không có bộ đếm) sẽ bị ẩn, không hiện số giả.
 */
@Composable
private fun GameBallContent(
    fps: Int?,
    fpsDisplayMode: FpsDisplayMode,
    fpsHistory: () -> List<Int>,
    fpsMax: () -> Int,
    fpsMin: () -> Int,
    metrics: OverlayDeviceMetrics,
    showMemory: Boolean,
    showCpu: Boolean,
    showGpu: Boolean,
    vertical: Boolean,
    scale: Float,
    opened: Boolean,
) {
    val showRam = showMemory && metrics.ramUsedBytes != null && (metrics.ramTotalBytes ?: 0L) > 0L
    val showCpuItem = showCpu && (metrics.cpuPercent != null || metrics.cpuTempC != null)
    val showGpuItem = showGpu && (metrics.gpuPercent != null || metrics.gpuTempC != null)
    val hasOverlay = fps != null || showRam || showCpuItem || showGpuItem

    Row(
        modifier = Modifier.padding(all = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(visible = !hasOverlay) {
            Surface(
                modifier = Modifier.size(32.dp),
                shape = MaterialTheme.shapes.medium,
                color = Color.Black.copy(alpha = 0.25f),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Crossfade(opened) { state ->
                        Icon(
                            modifier = Modifier.size(24.dp),
                            painter = painterResource(
                                if (state) R.drawable.ic_menu_open else R.drawable.ic_menu_zap
                            ),
                            contentDescription = null
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = hasOverlay) {
            Surface(
                modifier = Modifier.scaledLayout(scale),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xB3101012),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            ) {
                if (vertical) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (fps != null) FpsItem(fps, fpsDisplayMode, fpsHistory(), fpsMax(), fpsMin())
                        if (showCpuItem) CpuItem(metrics)
                        if (showGpuItem) GpuItem(metrics)
                        if (showRam) RamItem(metrics)
                    }
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (fps != null) FpsItem(fps, fpsDisplayMode, fpsHistory(), fpsMax(), fpsMin())
                        if (showCpuItem) CpuItem(metrics)
                        if (showGpuItem) GpuItem(metrics)
                        if (showRam) RamItem(metrics)
                    }
                }
            }
        }
    }
}

@Composable
private fun FpsItem(
    fps: Int,
    fpsDisplayMode: FpsDisplayMode,
    history: List<Int>,
    fpsMaxValue: Int,
    fpsMinValue: Int,
) {
    Column {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Label("FPS")
            Text(
                text = fps.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1
            )
            // Thời gian khung hình = 1000 / FPS trung bình trong giây, là giá trị suy ra chứ không đo trực tiếp
            if (fps > 0) {
                Text(
                    text = String.format(Locale.US, "%.1f ms", 1000f / fps),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }
        }
        if (fpsDisplayMode == FpsDisplayMode.CHART) {
            FpsChart(
                modifier = Modifier.width(120.dp).height(36.dp),
                history = history,
                fpsMax = fpsMaxValue,
                fpsMin = fpsMinValue
            )
        }
    }
}

@Composable
private fun CpuItem(metrics: OverlayDeviceMetrics) {
    MetricRow("CPU") {
        metrics.cpuTempC?.let { Value(it, "°C", tempColor(it), it / 100f) }
        metrics.cpuPercent?.let { Value(it, "%", usageColor(it), it / 100f) }
    }
}

@Composable
private fun GpuItem(metrics: OverlayDeviceMetrics) {
    MetricRow("GPU") {
        metrics.gpuTempC?.let { Value(it, "°C", tempColor(it), it / 100f) }
        metrics.gpuPercent?.let { Value(it, "%", usageColor(it), it / 100f) }
    }
}

@Composable
private fun RamItem(metrics: OverlayDeviceMetrics) {
    val used = metrics.ramUsedBytes ?: return
    val total = metrics.ramTotalBytes ?: return
    MetricRow("RAM") {
        val gb = used / (1024.0 * 1024.0 * 1024.0)
        Value(
            value = gb.toFloat(),
            unit = "GB",
            color = usageColor(used.toFloat() * 100f / total.toFloat()),
            fraction = used.toFloat() / total.toFloat(),
            decimals = 1
        )
    }
}

@Composable
private fun MetricRow(title: String, content: @Composable RowScope.() -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Label(title)
        content()
    }
}

/** Một số liệu: vòng tiến trình cùng giá trị. Vòng chạy mượt khi giá trị đổi. */
@Composable
private fun Value(
    value: Float,
    unit: String,
    color: Color,
    fraction: Float,
    decimals: Int = 0,
) {
    val animated by animateFloatAsState(targetValue = fraction.coerceIn(0f, 1f), label = "overlayRing")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val stroke = 3.dp.toPx()
            drawArc(
                color = Color.White.copy(alpha = 0.15f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        val text = if (decimals > 0) {
            String.format(Locale.US, "%.${decimals}f", value)
        } else {
            value.toInt().toString()
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f),
            maxLines = 1
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
        color = Color.White.copy(alpha = 0.6f),
        maxLines = 1
    )
}

/**
 * Thu phóng cả kích thước layout, không chỉ nét vẽ (graphicsLayer).
 * Nếu chỉ vẽ phóng to/thu nhỏ, khung cha vẫn giữ kích thước cũ và bị lộ nền.
 */
private fun Modifier.scaledLayout(scale: Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout((placeable.width * scale).roundToInt(), (placeable.height * scale).roundToInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

/** Dưới 60 °C xanh, dưới 80 °C vàng, còn lại đỏ */
private fun tempColor(celsius: Float): Color = when {
    celsius < 60f -> Color(0xFF22C55E)
    celsius < 80f -> Color(0xFFEAB308)
    else -> Color(0xFFEF4444)
}

/** Dưới 70% xanh, dưới 90% vàng, còn lại đỏ */
private fun usageColor(percent: Float): Color = when {
    percent < 70f -> Color(0xFF22C55E)
    percent < 90f -> Color(0xFFEAB308)
    else -> Color(0xFFEF4444)
}
