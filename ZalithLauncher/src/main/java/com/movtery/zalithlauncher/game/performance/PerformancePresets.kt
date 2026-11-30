/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.performance

import com.google.gson.Gson

/**
 * Bộ tham số G1 để giảm khựng hình (drop FPS), dùng cho các preset từ Cân bằng trở lên.
 *
 * Không dùng nguyên bộ "Aikar" của máy chủ: bộ đó giả định heap lớn trên desktop, và ba tham số
 * của nó lại có hại trên điện thoại. `InitiatingHeapOccupancyPercent=15` bắt G1 đánh dấu đồng
 * thời gần như liên tục, lấy CPU của luồng render; `MaxTenuringThreshold=1` đẩy gần hết vật thể
 * lên vùng già sau hai lần thu gom, nên vùng già đầy nhanh và phải thu gom hỗn hợp liên tục;
 * vùng trẻ ép 30–40% khiến mỗi lần thu gom vùng trẻ phải quét hàng trăm MB. Ở đây để G1 tự co
 * giãn vùng trẻ theo mục tiêu dừng ([MaxGCPauseMillis]), ngưỡng đánh dấu đồng thời giữ mặc định
 * (45%) và ngưỡng tenuring giữ mặc định. `PerfDisableSharedMem` bỏ ghi hsperfdata vào bộ nhớ tạm.
 * Đây vẫn là điểm khởi đầu: cần đo FPS trên máy thật trước khi chốt.
 */
private const val G1_SMOOTH =
    "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:+DisableExplicitGC -XX:+PerfDisableSharedMem " +
        "-XX:G1NewSizePercent=20 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M " +
        "-XX:G1ReservePercent=15 -XX:G1MixedGCCountTarget=8"

/** Mức preset có sẵn. RAM đề xuất được tính theo tổng RAM thiết bị. */
enum class PerformancePreset(
    /** Tỷ lệ RAM thiết bị dành cho game */
    val ramFraction: Float,
    /** Trần RAM (MB) để không cấp quá nhiều cho máy có RAM lớn */
    val maxRamMb: Int,
    /** Tham số JVM gợi ý. Đây là cấu hình khởi đầu, nên thử và điều chỉnh trên máy thực. */
    val jvmArgs: String
) {
    LOW(ramFraction = 0.25f, maxRamMb = 2048, jvmArgs = "-XX:+UseSerialGC"),
    BALANCED(ramFraction = 0.35f, maxRamMb = 4096, jvmArgs = "$G1_SMOOTH -XX:MaxGCPauseMillis=50"),
    HIGH(ramFraction = 0.5f, maxRamMb = 6144, jvmArgs = "$G1_SMOOTH -XX:MaxGCPauseMillis=40"),
    EXTREME(ramFraction = 0.6f, maxRamMb = 8192, jvmArgs = "$G1_SMOOTH -XX:MaxGCPauseMillis=40");
}

const val MIN_RAM_MB = 512
const val RAM_STEP_MB = 256

/**
 * RAM đề xuất (MB) cho [preset] trên thiết bị có [deviceTotalMb] MB.
 * Làm tròn xuống bội số của 256 MB và không thấp hơn 512 MB.
 */
fun recommendedRamMb(preset: PerformancePreset, deviceTotalMb: Long): Int {
    val raw = (deviceTotalMb * preset.ramFraction).toLong().coerceAtMost(preset.maxRamMb.toLong())
    val stepped = (raw / RAM_STEP_MB) * RAM_STEP_MB
    return stepped.coerceAtLeast(MIN_RAM_MB.toLong()).toInt()
}

/**
 * Gợi ý preset theo tổng RAM thiết bị.
 * Đây là ước tính từ dung lượng RAM, không phải kết quả đo hiệu năng.
 */
fun suggestPreset(deviceTotalMb: Long): PerformancePreset = when {
    deviceTotalMb < 6_000 -> PerformancePreset.LOW
    deviceTotalMb < 10_000 -> PerformancePreset.BALANCED
    deviceTotalMb < 14_000 -> PerformancePreset.HIGH
    else -> PerformancePreset.EXTREME
}

/** Bộ cấu hình tối ưu do người dùng lưu lại */
data class CustomPreset(
    val name: String,
    val ramMb: Int,
    val jvmArgs: String
)

private val presetGson = Gson()

/** Đọc danh sách preset đã lưu. JSON hỏng thì trả về danh sách rỗng, không ném lỗi. */
fun parseCustomPresets(json: String): List<CustomPreset> {
    if (json.isBlank()) return emptyList()
    return runCatching {
        presetGson.fromJson(json, Array<CustomPreset>::class.java)?.toList().orEmpty()
    }.getOrDefault(emptyList())
}

fun encodeCustomPresets(presets: List<CustomPreset>): String = presetGson.toJson(presets)
