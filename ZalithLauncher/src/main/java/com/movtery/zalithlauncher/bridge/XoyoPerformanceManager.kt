package com.movtery.zalithlauncher.bridge

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.utils.logging.Logger

/**
 * Vòng đời phía Kotlin của XACS (Xoyo Adaptive Performance).
 *
 * - Chỉ load libpojavexec (đã có sẵn trong APK, load lại là no-op an toàn) và
 *   gọi nativeInit khi người dùng bật công tắc trong cài đặt.
 * - Đăng ký PowerManager thermal listener trên API 29+ và chuyển trạng thái
 *   nhiệt xuống native; dưới API 29 nhiệt độ là "unknown" theo hướng bảo thủ
 *   (native sẽ không tự áp affinity, ADPF vẫn dùng được nhờ framework tự quản).
 * - Gắn với vòng đời VMActivity: init ở onCreate, pause/resume theo onPause/
 *   onResume, shutdown ở onDestroy.
 *
 * Chính sách affinity lấy từ XacsAffinityPolicy (mặc định AUTO = hành vi
 * cũ: ADPF là chính, affinity thử có cổng bằng chứng chỉ trên backend
 * legacy không có ADPF như Android 10/API 29-30).
 */
object XoyoPerformanceManager {
    private const val TAG = "XoyoPerf"

    @Volatile
    private var initialized = false

    // Giữ tham chiếu listener để gỡ đăng ký; kiểu thật chỉ tồn tại từ API 29 nên
    // lưu dạng Any và chỉ tạo/gỡ trong các hàm @RequiresApi bên dưới.
    private var thermalPowerManager: PowerManager? = null
    private var thermalListener: Any? = null

    fun isInitialized(): Boolean = initialized

    fun init(context: Context) {
        if (initialized) return
        if (!RendererSettings.xoyoAdaptivePerformance.getValue()) {
            Logger.info(TAG, "Xoyo Adaptive Performance disabled by user setting")
            return
        }
        val loaded = runCatching { NativeLibraryLoader.loadPojavLib() }
            .onFailure { Logger.warning(TAG, "Failed to load libpojavexec for XACS", it) }
            .isSuccess
        if (!loaded) return
        val rc = runCatching {
            XoyoPerformanceNative.nativeInit(
                enabled = true,
                affinityExperimental = false,
                debugLog = false
            )
        }.onFailure { Logger.warning(TAG, "XACS nativeInit failed", it) }.getOrDefault(-1)
        if (rc != 0) return
        initialized = true
        runCatching {
            XoyoPerformanceNative.nativeSetAffinityPolicy(
                RendererSettings.xacsAffinityPolicy.getValue().nativeId
            )
            Logger.info(TAG, "XACS lifecycle=${XoyoPerformanceNative.nativeGetLifecycleState()}")
        }
        registerThermalListener(context)
        Logger.info(TAG, "XoyoPerformanceManager initialized")
    }

    fun onPause() {
        if (!initialized) return
        runCatching { XoyoPerformanceNative.nativeSetPaused(true) }
    }

    fun onResume() {
        if (!initialized) return
        runCatching { XoyoPerformanceNative.nativeSetPaused(false) }
    }

    fun shutdown() {
        if (!initialized) return
        unregisterThermalListener()
        // Dump frame stats for on-device benchmarking (one line, logcat tag XoyoPerfStats).
        runCatching { XoyoPerformanceNative.nativeDumpStats() }
        runCatching { XoyoPerformanceNative.nativeShutdown() }
        initialized = false
        Logger.info(TAG, "XoyoPerformanceManager shut down")
    }

    /** Ghi frame-stats hiện tại ra logcat (tag XoyoPerfStats) để benchmark trên thiết bị thật. */
    fun dumpStats() {
        if (!initialized) return
        runCatching { XoyoPerformanceNative.nativeDumpStats() }
    }

    private fun registerThermalListener(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val pm = context.getSystemService(PowerManager::class.java) ?: return
            thermalPowerManager = pm
            thermalListener = registerThermalApi29(pm)
        }.onFailure { Logger.warning(TAG, "Thermal listener registration failed", it) }
    }

    private fun unregisterThermalListener() {
        val pm = thermalPowerManager ?: return
        val listener = thermalListener ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { unregisterThermalApi29(pm, listener) }
        }
        thermalPowerManager = null
        thermalListener = null
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun registerThermalApi29(pm: PowerManager): Any {
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            if (initialized) {
                XoyoPerformanceNative.nativeSetThermalStatus(status)
            }
        }
        pm.addThermalStatusListener(listener)
        // Báo cáo trạng thái hiện tại ngay để native không phải đoán lúc khởi động.
        XoyoPerformanceNative.nativeSetThermalStatus(pm.currentThermalStatus)
        return listener
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun unregisterThermalApi29(pm: PowerManager, listener: Any) {
        pm.removeThermalStatusListener(listener as PowerManager.OnThermalStatusChangedListener)
    }
}
