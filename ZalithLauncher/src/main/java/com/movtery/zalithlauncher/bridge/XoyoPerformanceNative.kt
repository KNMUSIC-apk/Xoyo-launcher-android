package com.movtery.zalithlauncher.bridge

import androidx.annotation.Keep

/**
 * JNI bridge tới XACS (Xoyo Adaptive CPU Scheduler) trong libpojavexec.so.
 * Các hàm native được export bằng tên Java_* trong
 * jni/xoyo_performance/PerformanceJNI.cpp; giữ nguyên tên class/method bằng
 * @Keep và keep-rule trong proguard-rules.pro để R8 không đổi tên.
 *
 * Mọi hàm đều an toàn khi XACS chưa khởi tạo (no-op ở tầng native).
 */
object XoyoPerformanceNative {

    /**
     * Khởi tạo XACS. Idempotent.
     * @return 0 khi thành công (kể cả khi đã khởi tạo trước đó).
     */
    @Keep
    external fun nativeInit(enabled: Boolean, affinityExperimental: Boolean, debugLog: Boolean): Int

    /** Dừng XACS, khôi phục affinity gốc, đóng ADPF session. Idempotent. */
    @Keep
    external fun nativeShutdown()

    /** Tạm dừng/tiếp tục khi game vào nền/tiếp về phía trước. */
    @Keep
    external fun nativeSetPaused(paused: Boolean)

    /**
     * Cập nhật trạng thái nhiệt từ PowerManager (THERMAL_STATUS_*; -1 = unknown).
     * Chỉ gọi trên API 29+ ở tầng Kotlin.
     */
    @Keep
    external fun nativeSetThermalStatus(status: Int)

    /** Ordinal của SchedulerState hiện tại (xem AdaptiveScheduler.h). */
    @Keep
    external fun nativeGetState(): Int

    /**
     * Điền thống kê khung hình hiện tại vào [out]:
     * [0] avgFps [1] median ms [2] p95 ms [3] p99 ms [4] 1% low FPS
     * [5] avg work elapsed ms [6] avg work CPU ms [7] samples [8] stutter [9] state
     * @return số giá trị đã ghi (0 nếu chưa có dữ liệu).
     */
    @Keep
    external fun nativeGetFrameStats(out: FloatArray): Int

    /** Đặt chính sách affinity XACS (0 AUTO, 1 BALANCED, 2 PERFORMANCE, 3 THERMAL_AWARE). */
    @Keep
    external fun nativeSetAffinityPolicy(policy: Int)

    /** Ordinal lifecycle XACS (0 UNINITIALIZED ... 10 STOPPED, 11 ERROR). */
    @Keep
    external fun nativeGetLifecycleState(): Int

    /** Ghi một dòng frame-stats ra logcat (tag XoyoPerfStats) để benchmark trên thiết bị. */
    @Keep
    external fun nativeDumpStats()
}
