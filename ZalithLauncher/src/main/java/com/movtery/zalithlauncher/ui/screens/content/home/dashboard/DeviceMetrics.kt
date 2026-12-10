/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.home.dashboard

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.util.concurrent.Executors

/**
 * Đo hiệu năng thật của thiết bị, không dùng số liệu mô phỏng.
 *
 * - FPS: số khung hình Choreographer trả về trong mỗi giây trên luồng UI.
 * - RAM: ActivityManager.MemoryInfo (RAM đã dùng trên tổng RAM).
 * - CPU: mức sử dụng toàn thiết bị tính từ hiệu số của /proc/stat.
 * - GPU: Android không có API tải GPU công khai, nên chỉ số này luôn bị ẩn.
 */
class DeviceMetricsSampler(context: Context) {

    data class Sample(
        val fps: Int?,
        val ramPercent: Int?,
        val ramUsedMb: Int?,
        val ramTotalMb: Int?,
        val cpuPercent: Int?,
    )

    companion object {
        val EMPTY = Sample(null, null, null, null, null)
        private const val INTERVAL_MS = 1000L
    }

    var onSample: ((Sample) -> Unit)? = null

    private val activityManager =
        context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "xoyo-metrics").apply { isDaemon = true }
    }

    private var running = false
    private var framesThisSecond = 0
    private var previousCpu: CpuTick? = null

    @Volatile
    private var cpuPercent: Int? = null

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            framesThisSecond++
            if (running) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            val fps = framesThisSecond.takeIf { it > 0 }
            framesThisSecond = 0
            val memory = readMemory()
            onSample?.invoke(
                Sample(
                    fps = fps,
                    ramPercent = memory?.first,
                    ramUsedMb = memory?.second,
                    ramTotalMb = memory?.third,
                    cpuPercent = cpuPercent,
                )
            )
            io.execute { refreshCpu() }
            main.postDelayed(this, INTERVAL_MS)
        }
    }

    fun start() {
        if (running) return
        running = true
        framesThisSecond = 0
        previousCpu = null
        Choreographer.getInstance().postFrameCallback(frameCallback)
        main.post(ticker)
    }

    fun stop() {
        running = false
        main.removeCallbacks(ticker)
    }

    private fun readMemory(): Triple<Int, Int, Int>? {
        val info = ActivityManager.MemoryInfo()
        return try {
            activityManager.getMemoryInfo(info)
            if (info.totalMem <= 0L) return null
            val usedMb = ((info.totalMem - info.availMem) / (1024 * 1024)).toInt()
            val totalMb = (info.totalMem / (1024 * 1024)).toInt()
            val percent = ((info.totalMem - info.availMem) * 100 / info.totalMem).toInt()
            Triple(percent.coerceIn(0, 100), usedMb, totalMb)
        } catch (e: Exception) {
            null
        }
    }

    private class CpuTick(val total: Long, val idle: Long)

    private fun readCpuTick(): CpuTick? {
        val line = try {
            File("/proc/stat").useLines { lines ->
                lines.firstOrNull { it.startsWith("cpu ") }
            }
        } catch (e: Exception) {
            null
        } ?: return null
        val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (parts.size < 4) return null
        val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
        return CpuTick(total = parts.sum(), idle = idle)
    }

    private fun refreshCpu() {
        val current = readCpuTick() ?: return
        val previous = previousCpu
        previousCpu = current
        if (previous == null) return
        val totalDelta = current.total - previous.total
        val idleDelta = current.idle - previous.idle
        if (totalDelta <= 0L) return
        cpuPercent = (((totalDelta - idleDelta) * 100) / totalDelta).toInt().coerceIn(0, 100)
    }
}

/**
 * Theo dõi hiệu năng thiết bị khi trang tổng quan đang hiển thị.
 * Trả về mẫu mới nhất mỗi giây; các chỉ số chưa đo được là null.
 */
@Composable
fun rememberDeviceMetrics(): DeviceMetricsSampler.Sample {
    val context = LocalContext.current
    val sampler = remember { DeviceMetricsSampler(context) }
    var sample by remember { mutableStateOf(DeviceMetricsSampler.EMPTY) }

    DisposableEffect(sampler) {
        sampler.onSample = { sample = it }
        sampler.start()
        onDispose {
            sampler.stop()
            sampler.onSample = null
        }
    }
    return sample
}
