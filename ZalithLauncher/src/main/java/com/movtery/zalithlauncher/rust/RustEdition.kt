/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 *
 * Rust Edition: chạy Minecraft bằng engine Starling (MIT, xem NOTICE.md).
 * Java Edition không đi qua file này.
 *
 * XOYO cài trong app (RustInstaller, RustInstallDialog: file từ Mojang, rồi tài nguyên, cùng
 * đường đi với màn cài của Starling). Mở game là GameActivity của Starling.
 */
package com.movtery.zalithlauncher.rust

import android.app.Activity
import android.Manifest
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.movtery.zalithlauncher.R
import io.github.juanluci.starling.GameActivity
import io.github.juanluci.starling.StarlingActivity
import java.io.File

object RustEdition {
    /** Phiên bản Minecraft mà Starling ghim trong research-lock.json. Starling chỉ chạy đúng bản này. */
    const val VERSION = "26.3"

    const val EDITION_JAVA = "JAVA"
    const val EDITION_RUST = "RUST"

    /** Giá trị android.hardware.vulkan.version mà Starling yêu cầu: Vulkan 1.0.3. */
    private const val VULKAN_MIN = 0x400003
    private const val FREE_STORAGE_MIN = 2L * 1024 * 1024 * 1024
    private const val RAM_RECOMMENDED = 4L * 1024 * 1024 * 1024
    private const val NATIVE_LIB = "libhorizon_android.so"
    /** Tên file yêu cầu chơi của Starling (ha_launcher::PLAY), trong filesDir. */
    private const val PLAY_REQUEST = "launcher-play"

    /**
     * Một điều kiện trên trang Rust Edition.
     * [advisory] = chỉ khuyến nghị, không chặn việc cài.
     */
    data class Check(@StringRes val label: Int, val ok: Boolean, val advisory: Boolean = false)

    /** Thư viện native có trong bản build này không (CI chép libhorizon_android.so vào jniLibs). */
    fun isNativeLibPresent(context: Context): Boolean =
        File(context.applicationInfo.nativeLibraryDir, NATIVE_LIB).isFile

    /**
     * Đã cài khi Starling đã hoàn tất cả hai bước: tải file Mojang (starling-files.json, trong
     * filesDir) và chuẩn bị tài nguyên (.local/horizon-client/<VERSION> trong [gameFolder]).
     */
    fun isInstalled(context: Context): Boolean {
        return File(gameFolder(context), ".local/horizon-client/$VERSION/horizon-resources.json").isFile &&
            File(context.filesDir, "minecraft/starling-files.json").isFile
    }

    /**
     * Thư mục game mà Starling đọc tài nguyên (android.rs game_folder, StarlingActivity.sharedFolder):
     * bộ nhớ chung khi được cấp quyền và ghi được, không thì filesDir. Cài và kiểm tra phải cùng chỗ.
     */
    fun gameFolder(context: Context): File {
        val name = when {
            context.packageName.endsWith(".dev") -> "StarlingDev"
            context.packageName.endsWith(".preview") -> "StarlingPreview"
            else -> "Starling"
        }
        val allowed = if (Build.VERSION.SDK_INT >= 30) {
            Environment.isExternalStorageManager()
        } else {
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }
        val shared = File(Environment.getExternalStorageDirectory(), name)
        if (allowed && (shared.isDirectory || shared.mkdirs()) && shared.canWrite()) return shared
        return context.filesDir
    }

    /** Tăng sau mỗi lần cài xong trong app, để thẻ phiên bản đọc lại trạng thái. */
    val installTick = mutableIntStateOf(0)

    fun checks(context: Context): List<Check> {
        val pm = context.packageManager
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
        val freeBytes = StatFs(context.filesDir.path).availableBytes
        return listOf(
            Check(R.string.rust_edition_check_abi, Build.SUPPORTED_ABIS.contains("arm64-v8a")),
            Check(R.string.rust_edition_check_sdk, Build.VERSION.SDK_INT >= Build.VERSION_CODES.O),
            Check(
                R.string.rust_edition_check_vulkan,
                pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, VULKAN_MIN)
            ),
            Check(R.string.rust_edition_check_native, isNativeLibPresent(context)),
            Check(R.string.rust_edition_check_storage, freeBytes >= FREE_STORAGE_MIN),
            Check(R.string.rust_edition_check_ram, memory.totalMem >= RAM_RECOMMENDED, advisory = true),
        )
    }

    /** Có thể bắt đầu cài: mọi điều kiện bắt buộc đều đạt. */
    fun canInstall(checks: List<Check>): Boolean = checks.none { !it.advisory && !it.ok }

    /**
     * Mở Starling. Trả về false nếu không mở được (thiếu thư viện native hoặc không tìm thấy activity).
     * Lần đầu, Starling tự hiện màn đăng nhập và tải; XOYO không chờ kết quả.
     */
    fun launch(context: Context): Boolean {
        if (!isNativeLibPresent(context)) return false
        // Starling's "Play" request (ha_launcher PLAY): the game starts, not its launcher screen.
        runCatching { File(context.filesDir, PLAY_REQUEST).writeText("") }
        val intent = Intent(context, GameActivity::class.java)
        // Vào thẳng game, kể cả khi màn launcher của Starling đang chạy (StarlingActivity.onNewIntent).
        intent.putExtra(StarlingActivity.EXTRA_XOYO_DIRECT, true)
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}

/**
 * Trạng thái đã cài Rust Edition, tính lại mỗi khi màn hình quay lại foreground
 * (người dùng vừa thoát khỏi Starling sau khi cài xong).
 */
@Composable
fun rememberRustInstalled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeCount by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeCount++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val tick = RustEdition.installTick.intValue
    return remember(resumeCount, tick) { RustEdition.isInstalled(context) }
}
