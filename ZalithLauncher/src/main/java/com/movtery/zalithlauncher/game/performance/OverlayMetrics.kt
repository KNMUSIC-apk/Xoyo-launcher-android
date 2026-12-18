/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.performance

import android.content.Context

/**
 * Số liệu thiết bị hiện trên lớp phủ trong game.
 * Giá trị null nghĩa là chưa đo được (hoặc máy không cho đọc), lớp phủ sẽ ẩn mục đó thay vì hiện số giả.
 */
data class OverlayDeviceMetrics(
    val ramUsedBytes: Long? = null,
    val ramTotalBytes: Long? = null,
    val cpuPercent: Float? = null,
    val cpuTempC: Float? = null,
    val gpuPercent: Float? = null,
    val gpuTempC: Float? = null,
)

/**
 * Lấy mẫu số liệu thiết bị. Giữ số liệu lần trước để tính phần trăm CPU/GPU theo khoảng thời gian.
 * Chỉ đọc những chỉ số được yêu cầu, nên tắt hết thì gần như không tốn gì.
 */
class DeviceMetricSampler(private val context: Context) {
    private var previousCpu: DeviceStats.CpuTotals? = null
    private var previousGpu: DeviceStats.GpuBusyTotals? = null

    fun sample(ram: Boolean, cpu: Boolean, gpu: Boolean): OverlayDeviceMetrics {
        val snapshot = if (ram) DeviceStats.readRam(context) else null

        var cpuPercent: Float? = null
        var cpuTemp: Float? = null
        if (cpu) {
            val now = DeviceStats.readCpuTotals()
            val before = previousCpu
            cpuPercent = if (now != null && before != null) DeviceStats.cpuUsagePercent(before, now) else null
            previousCpu = now
            cpuTemp = DeviceStats.readThermalCelsius("cpu")
        }

        var gpuPercent: Float? = null
        var gpuTemp: Float? = null
        if (gpu) {
            val now = DeviceStats.readGpuBusyTotals()
            val before = previousGpu
            gpuPercent = if (now != null && before != null) DeviceStats.gpuBusyPercent(before, now) else null
            previousGpu = now
            gpuTemp = DeviceStats.readThermalCelsius("gpu")
        }

        return OverlayDeviceMetrics(
            ramUsedBytes = snapshot?.usedBytes,
            ramTotalBytes = snapshot?.totalBytes,
            cpuPercent = cpuPercent,
            cpuTempC = cpuTemp,
            gpuPercent = gpuPercent,
            gpuTempC = gpuTemp,
        )
    }
}
