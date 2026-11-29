/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 *
 * Cài Rust Edition ngay trong app, không mở Starling: cùng các bước của màn cài của Starling
 * (file game từ Mojang, rồi tài nguyên). Engine là thư viện horizon_android (android_lib.rs).
 */
package com.movtery.zalithlauncher.rust

import android.content.Context
import java.io.File
import java.io.IOException

object RustInstaller {
    private const val KIT_ASSET = "prepare-kit.zip"
    private const val LIBRARY = "horizon_android"

    private val loaded: Boolean by lazy { runCatching { System.loadLibrary(LIBRARY) }.isSuccess }

    @JvmStatic
    private external fun nativeStart(privateDir: String, gameDir: String, kit: String, library: String): Boolean

    @JvmStatic
    private external fun nativeStatus(): String?

    /**
     * Bắt đầu cài trên luồng của engine. Chép bộ chuẩn bị từ assets ra filesDir trước.
     * Trả về false khi không nạp được engine, không chép được, hoặc đang có một lần cài.
     */
    fun start(context: Context): Boolean {
        if (!loaded) return false
        val kit = File(context.filesDir, "starling/$KIT_ASSET")
        try {
            kit.parentFile?.mkdirs()
            context.assets.open(KIT_ASSET).use { input ->
                kit.outputStream().use { input.copyTo(it) }
            }
        } catch (e: IOException) {
            return false
        }
        return nativeStart(
            context.filesDir.absolutePath,
            RustEdition.gameFolder(context).absolutePath,
            kit.absolutePath,
            context.applicationInfo.nativeLibraryDir
        )
    }

    /**
     * "" chưa bắt đầu; "files|xong|tổng"; "java|xong|tổng" (byte); "unpack"; "prepare|dòng";
     * "done"; "error|lý do".
     */
    fun status(): String = if (loaded) nativeStatus().orEmpty() else ""
}
