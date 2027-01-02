/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 *
 * Hộp thoại thông tin lúc vào game: thẻ tối đen/xám/trắng, tên lửa trong vòng
 * ngắm có cung quay, thông tin phiên bản/loader/renderer/XMX thật và tiến
 * trình tổng tính từ stage + progress thật của từng bước khởi động (không
 * bịa số %: bước chưa báo tiến độ xác định thì chỉ tính phần đã hoàn thành).
 */

package com.movtery.zalithlauncher.ui.screens.content.elements

import android.os.Debug
import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.coroutine.TaskStage
import com.movtery.zalithlauncher.coroutine.TitledTask
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.components.rememberDialogMaxHeight
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import com.movtery.zalithlauncher.viewmodel.LaunchInfoSnapshot
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

// Bảng màu đen/xám/trắng cố định (không ăn theo theme): điểm nhấn mint rất nhỏ
// chỉ dùng cho chấm trạng thái, cung quay của vòng ngắm, đầu thanh tiến trình
// và nhãn PLUGIN — tránh neon loè.
internal val LaunchCardBg = Color(0xFF0D1013)
internal val LaunchPrimaryText = Color(0xFFF2F4F6)
internal val LaunchSecondaryText = Color(0xFF9AA3AD)
internal val LaunchFaintText = Color(0xFF6B747E)
internal val LaunchAccent = Color(0xFF5FBF9B)

private class LaunchTaskSnapshot(
    val stage: TaskStage,
    val progress: Float,
    val message: AndroidStringText?,
)

@Composable
private fun rememberLaunchTaskSnapshot(task: Task): LaunchTaskSnapshot {
    var stage by remember(task) { mutableStateOf(task.stage.value) }
    var progress by remember(task) { mutableFloatStateOf(task.progress.value) }
    var message by remember(task) { mutableStateOf(task.message.value) }
    LaunchedEffect(task) {
        coroutineScope {
            launch { task.stage.collect { stage = it } }
            launch { task.progress.collect { progress = it } }
            launch { task.message.collect { message = it } }
        }
    }
    return LaunchTaskSnapshot(stage, progress, message)
}

private fun formatXmx(mb: Int): String =
    if (mb >= 1024 && mb % 1024 == 0) "${mb / 1024} GB" else "$mb MB"

internal fun formatElapsed(totalSec: Long): String =
    String.format(Locale.ROOT, "%02d:%02d", totalSec / 60, totalSec % 60)

internal fun currentPssMb(): Long {
    val info = Debug.MemoryInfo()
    Debug.getMemoryInfo(info)
    return (info.totalPss / 1024).toLong().coerceAtLeast(0)
}

@Composable
fun LaunchInfoDialog(
    info: LaunchInfoSnapshot?,
    tasks: List<TitledTask>,
    onCancel: () -> Unit,
) {
    val snapshots = mutableListOf<LaunchTaskSnapshot>()
    for (titled in tasks) {
        key(titled.task.id) {
            snapshots += rememberLaunchTaskSnapshot(titled.task)
        }
    }

    val total = snapshots.size
    val completed = snapshots.count { it.stage == TaskStage.COMPLETED }
    val runningIndex = snapshots.indexOfFirst { it.stage == TaskStage.RUNNING }
    val running = snapshots.getOrNull(runningIndex)
    // Tiến trình thật: bước đã xong + phần xác định của bước đang chạy.
    // Bước đang chạy mà chưa báo progress (>=0) thì không cộng khống.
    val runningProgress = if (running != null && running.progress >= 0f) {
        running.progress.coerceIn(0f, 1f)
    } else {
        0f
    }
    val overall = if (total == 0) 0f else (completed + runningProgress) / total
    val indeterminate = running != null && running.progress < 0f
    val currentIndex = when {
        runningIndex >= 0 -> runningIndex
        total == 0 -> -1
        completed >= total -> total - 1
        else -> snapshots.indexOfFirst { it.stage == TaskStage.PREPARING }
    }
    val currentTask = currentIndex.takeIf { it >= 0 }?.let { tasks.getOrNull(it) }
    val currentSnapshot = currentIndex.takeIf { it >= 0 }?.let { snapshots.getOrNull(it) }
    val stepNumber = when {
        total == 0 -> 0
        runningIndex >= 0 -> runningIndex + 1
        else -> completed
    }

    var elapsedSec by remember { mutableLongStateOf(0L) }
    var ramMb by remember { mutableLongStateOf(currentPssMb()) }
    LaunchedEffect(Unit) {
        val startedAt = SystemClock.elapsedRealtime()
        while (true) {
            elapsedSec = (SystemClock.elapsedRealtime() - startedAt) / 1000
            ramMb = currentPssMb()
            delay(500)
        }
    }

    // Tên renderer từ registry thật; renderer ngoài 7 built-in là plugin.
    val rendererObj = info?.let { snap ->
        Renderers.getRenderers().firstOrNull {
            it.getUniqueIdentifier() == snap.rendererId || it.getRendererId() == snap.rendererId
        }
    }
    val rendererName = rendererObj?.getRendererName() ?: info?.rendererId ?: "—"
    // Không dùng Class.getPackageName(): API đó chỉ có từ Android 13 nên
    // máy Android cũ hơn văng NoSuchMethodError. Class.getName() an toàn mọi bản.
    val isPluginRenderer = rendererObj?.let {
        !it.javaClass.name.startsWith(
            "com.movtery.zalithlauncher.game.renderer.renderers."
        )
    } ?: false

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .heightIn(max = rememberDialogMaxHeight()),
            shape = RoundedCornerShape(20.dp),
            color = LaunchCardBg,
            contentColor = LaunchPrimaryText,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hàng tiêu đề: chấm trạng thái + tên bước hiện tại + nút huỷ
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(LaunchAccent)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.launch_info_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = LaunchPrimaryText,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (currentTask != null) {
                            AndroidStringText(
                                text = currentTask.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = LaunchSecondaryText
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.launch_info_waiting),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = LaunchSecondaryText
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.size(40.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.generic_cancel),
                            tint = LaunchSecondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.07f))
                )

                // Tên lửa trong vòng ngắm + thông tin game thật
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RocketBadge(modifier = Modifier.size(96.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LaunchInfoChip(
                                text = stringResource(R.string.launch_info_game_info),
                                highlight = false
                            )
                            LaunchInfoChip(
                                text = "XMX ${formatXmx(info?.xmxMb ?: 0)}",
                                highlight = true
                            )
                        }
                        LaunchInfoRow(
                            iconRes = R.drawable.ic_box,
                            label = stringResource(R.string.launch_info_version),
                            value = info?.minecraftVersion ?: "—"
                        )
                        LaunchInfoRow(
                            iconRes = R.drawable.ic_extension_outlined,
                            label = stringResource(R.string.launch_info_loader),
                            value = info?.loader ?: "—"
                        )
                        LaunchInfoRow(
                            iconRes = R.drawable.ic_memory_filled,
                            label = stringResource(R.string.launch_info_renderer),
                            value = rendererName,
                            showPlugin = isPluginRenderer
                        )
                    }
                }

                // Tiến trình tổng
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.launch_info_preparing),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = LaunchSecondaryText,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        LaunchSegmentedBar(overall)
                        Text(
                            text = "${(overall * 100).roundToInt()}%",
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = LaunchPrimaryText,
                                fontWeight = FontWeight.Bold
                            ),
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .widthIn(min = 56.dp)
                                .padding(start = 10.dp)
                        )
                    }
                    LaunchProgressTrack(overall, indeterminate)
                }

                // Chân thẻ: thông điệp bước đang chạy | bước x/y | RAM tiến trình | thời gian chạy
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val footerMessage = currentSnapshot?.message
                    if (currentTask != null && footerMessage != null) {
                        AndroidStringText(
                            text = footerMessage,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = LaunchSecondaryText
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else if (currentTask != null) {
                        AndroidStringText(
                            text = currentTask.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = LaunchSecondaryText
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.launch_info_waiting),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = LaunchSecondaryText
                            ),
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val metrics = buildList {
                        if (total > 0) {
                            add(stringResource(R.string.launch_info_step, stepNumber, total))
                        }
                        add("RAM $ramMb MB")
                        add(formatElapsed(elapsedSec))
                    }.joinToString(" | ")
                    Text(
                        text = metrics,
                        style = MaterialTheme.typography.labelMedium.copy(color = LaunchFaintText),
                        maxLines = 1,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LaunchInfoChip(text: String, highlight: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (highlight) LaunchPrimaryText else LaunchSecondaryText,
                fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.8.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
internal fun LaunchInfoRow(
    iconRes: Int,
    label: String,
    value: String,
    showPlugin: Boolean = false,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = LaunchSecondaryText,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(color = LaunchSecondaryText),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .width(88.dp)
                .padding(start = 10.dp, end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                color = LaunchPrimaryText,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (showPlugin) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(LaunchAccent.copy(alpha = 0.10f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .padding(start = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.launch_info_plugin),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = LaunchAccent,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

/** Tên lửa trong vòng ngắm: 2 vòng xám, vạch căn 4 hướng, cung mint quay chậm. */
@Composable
internal fun RocketBadge(modifier: Modifier = Modifier) {
    val loops = MotionPrefs.spec.loops
    val transition = rememberInfiniteTransition(label = "launchRocket")
    val arcRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (loops) 360f else 0f,
        animationSpec = infiniteRepeatable(
            tween(if (loops) 7000 else 1, easing = LinearEasing)
        ),
        label = "rocketArc"
    )
    val bob by transition.animateFloat(
        initialValue = if (loops) -2.5f else 0f,
        targetValue = if (loops) 2.5f else 0f,
        animationSpec = infiniteRepeatable(
            tween(if (loops) 1800 else 1, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "rocketBob"
    )
    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = size.minDimension / 2f
            val outer = radius * 0.82f
            val tickStroke = 2.dp.toPx()
            // Vạch căn 4 hướng của vòng ngắm
            val tickIn = radius * 0.92f
            val tickOut = radius * 1.04f
            listOf(
                Offset(cx, cy - tickIn) to Offset(cx, cy - tickOut),
                Offset(cx, cy + tickIn) to Offset(cx, cy + tickOut),
                Offset(cx - tickIn, cy) to Offset(cx - tickOut, cy),
                Offset(cx + tickIn, cy) to Offset(cx + tickOut, cy),
            ).forEach { (start, end) ->
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = start,
                    end = end,
                    strokeWidth = tickStroke,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = outer,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = radius * 0.58f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
            val arcSize = Size(outer * 2f, outer * 2f)
            val arcTopLeft = Offset(cx - outer, cy - outer)
            drawArc(
                color = LaunchAccent,
                startAngle = arcRotation,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.20f),
                startAngle = arcRotation + 180f,
                sweepAngle = 36f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_rocket_launch_filled),
            contentDescription = null,
            tint = Color(0xFFE8EAED),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = bob.dp)
                .size(44.dp)
        )
    }
}

@Composable
private fun LaunchSegmentedBar(progress: Float) {
    val filled = (progress * 12).roundToInt().coerceIn(0, 12)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(12) { index ->
            Box(
                Modifier
                    .size(width = 3.dp, height = 12.dp)
                    .rotate(-18f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (index < filled) Color.White.copy(alpha = 0.85f)
                        else Color.White.copy(alpha = 0.12f)
                    )
            )
        }
    }
}

@Composable
internal fun LaunchProgressTrack(progress: Float, indeterminate: Boolean) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(350),
        label = "launchProgress"
    )
    val loops = MotionPrefs.spec.loops
    val slideTransition = rememberInfiniteTransition(label = "launchIndeterminate")
    val slide by slideTransition.animateFloat(
        initialValue = if (loops) -0.28f else 0f,
        targetValue = if (loops) 1f else 0f,
        animationSpec = infiniteRepeatable(
            tween(if (loops) 1300 else 1, easing = LinearEasing)
        ),
        label = "launchSlide"
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color.White.copy(alpha = 0.07f))
    ) {
        val trackWidth = maxWidth
        if (animated > 0.001f) {
            Box(
                Modifier
                    .width(trackWidth * animated)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.92f))
            )
        }
        if (indeterminate) {
            Box(
                Modifier
                    .offset(x = trackWidth * slide)
                    .width(trackWidth * 0.28f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.35f))
            )
        }
        if (animated > 0.02f) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = trackWidth * animated - 5.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(LaunchAccent.copy(alpha = 0.55f))
            )
        }
    }
}
