/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.performance.DeviceMetricSampler
import com.movtery.zalithlauncher.game.performance.OverlayDeviceMetrics
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.Button
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/** Số mẫu CPU giữ cho biểu đồ nhỏ */
private const val CPU_HISTORY_SIZE = 30

/** Chu kỳ lấy mẫu số liệu khi trang chủ đang hiện. Không lấy mẫu khi launcher ở nền. */
private const val PERF_INTERVAL_MS = 2000L

/**
 * Banner thương hiệu trang chủ.
 * Hai nút đều có chức năng thật: khởi chạy phiên bản đang chọn và mở trang tải về trò chơi.
 */
@Composable
fun HomeBanner(
    modifier: Modifier = Modifier,
    onStart: () -> Unit,
    onExplore: () -> Unit,
) {
    BackgroundCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.home_banner_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.home_banner_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    shape = MaterialTheme.shapes.extraLarge,
                    onClick = onStart
                ) {
                    Text(
                        text = stringResource(R.string.home_banner_start),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
                Button(
                    shape = MaterialTheme.shapes.extraLarge,
                    onClick = onExplore
                ) {
                    Text(
                        text = stringResource(R.string.home_banner_explore),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Bảng hiệu năng: RAM, CPU, GPU bằng vòng tròn và biểu đồ CPU nhỏ.
 * Chỉ số nào máy không đo được thì ẩn. Không có số giả.
 * FPS không hiện ở đây vì chỉ đo được khi đang trong game.
 */
@Composable
fun HomePerformanceCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val sampler = remember(context) { DeviceMetricSampler(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var metrics by remember { mutableStateOf(OverlayDeviceMetrics()) }
    val cpuHistory = remember { mutableStateListOf<Float>() }

    // Lấy mẫu chỉ khi màn hình đang hiện, dừng khi launcher ra nền
    LaunchedEffect(sampler, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val sample = withContext(Dispatchers.IO) {
                    sampler.sample(ram = true, cpu = true, gpu = true)
                }
                metrics = sample
                sample.cpuPercent?.let { value ->
                    cpuHistory.add(value)
                    if (cpuHistory.size > CPU_HISTORY_SIZE) cpuHistory.removeAt(0)
                }
                delay(PERF_INTERVAL_MS)
            }
        }
    }

    val ramPercent = metrics.ramUsedBytes?.let { used ->
        metrics.ramTotalBytes?.takeIf { it > 0L }?.let { total -> used * 100f / total }
    }
    val ramDetail = metrics.ramUsedBytes?.let { used ->
        metrics.ramTotalBytes?.let { total ->
            String.format(
                Locale.US, "%.1f / %.1f GB",
                used / 1_073_741_824.0,
                total / 1_073_741_824.0
            )
        }
    }

    val hasAnyMetric = ramPercent != null || metrics.cpuPercent != null || metrics.gpuPercent != null

    BackgroundCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.home_perf_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!hasAnyMetric) {
                Text(
                    text = stringResource(R.string.home_perf_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ramPercent?.let {
                        MetricRing(
                            label = stringResource(R.string.home_perf_ram),
                            percent = it,
                            detail = ramDetail,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    metrics.cpuPercent?.let {
                        MetricRing(
                            label = stringResource(R.string.home_perf_cpu),
                            percent = it,
                            detail = null,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    metrics.gpuPercent?.let {
                        MetricRing(
                            label = stringResource(R.string.home_perf_gpu),
                            percent = it,
                            detail = null,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                if (cpuHistory.size >= 2) {
                    CpuSparkline(
                        history = cpuHistory,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                    )
                }
            }
        }
    }
}

/** Một vòng tròn phần trăm kèm nhãn. [percent] đã được giới hạn trong 0..100. */
@Composable
private fun MetricRing(
    label: String,
    percent: Float,
    detail: String?,
    color: Color,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val clamped = percent.coerceIn(0f, 100f)

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val strokePx = 7.dp.toPx()
                drawArc(
                    color = track,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokePx)
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * clamped / 100f,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
            Text(
                text = "${clamped.roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
        detail?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Đường CPU theo thời gian. Vẽ lại chỉ khi có mẫu mới. */
@Composable
private fun CpuSparkline(
    history: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (history.size < 2) return@Canvas
        val stepX = size.width / (CPU_HISTORY_SIZE - 1).toFloat()
        val path = Path()
        history.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height * (1f - value.coerceIn(0f, 100f) / 100f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Một thẻ thao tác nhanh. Mỗi thẻ gọi một hành động thật đã có trong launcher. */
data class HomeQuickAction(
    val iconRes: Int,
    val titleRes: Int,
    val descRes: Int,
    val onClick: () -> Unit,
)

/** Lưới thẻ thao tác nhanh, 3 cột mỗi hàng. */
@Composable
fun HomeQuickActions(
    actions: List<HomeQuickAction>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        actions.chunked(3).forEach { rowActions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowActions.forEach { action ->
                    QuickActionCard(action = action, modifier = Modifier.weight(1f))
                }
                // Giữ đúng cột khi hàng cuối thiếu thẻ
                repeat(3 - rowActions.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    action: HomeQuickAction,
    modifier: Modifier = Modifier,
) {
    BackgroundCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        onClick = action.onClick
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier.size(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(action.iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = stringResource(action.titleRes),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(action.descRes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
