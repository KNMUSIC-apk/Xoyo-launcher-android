/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.components

import android.content.Context
import com.movtery.zalithlauncher.BuildConfig
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.game.download.engine.DownloadEngine
import com.movtery.zalithlauncher.game.download.engine.DownloadRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.io.FileUtils
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

private const val TAG = "RuntimePack"

/**
 * XOYO: gói runtime tải riêng cho bản lite (kiểu Millida).
 *
 * Bản lite không đóng sẵn `runtimes/` và `app_runtime/` trong APK; thay vào đó
 * lần giải nén đầu tiên sẽ tải zip runtime từ GitHub Release (URL + SHA-1 được
 * đóng vào BuildConfig khi build), xác minh toàn vẹn rồi giải nén vào
 * [packDir]. Mọi điểm đọc assets runtime đều qua [openAsset]/[listAssets] ở
 * đây nên bản đầy đủ (runtime đóng trong APK) không đổi hành vi.
 */
object RuntimePack {
    private const val PACK_DIR_NAME = "runtime_pack"
    private const val PACK_VERSION_FILE = "pack_version"
    private const val PACK_ZIP_FILE = "xoyo-runtime.zip"

    /** Thư mục chứa cây thư mục runtime đã tải về, mô phỏng cấu trúc assets. */
    fun packDir(context: Context): File = File(context.filesDir, PACK_DIR_NAME)

    /** true khi bản build này không đóng runtime trong APK mà tải riêng. */
    fun isLiteBuild(): Boolean = BuildConfig.XOYO_RUNTIME_PACK_URL.isNotBlank()

    fun isDownloaded(context: Context): Boolean {
        val marker = File(packDir(context), PACK_VERSION_FILE)
        if (!marker.isFile) return false
        return runCatching { marker.readText().trim() }.getOrNull() ==
                BuildConfig.XOYO_RUNTIME_PACK_VERSION
    }

    /** true khi đang ở bản lite mà gói runtime chưa có mặt để dùng. */
    fun needsDownload(context: Context): Boolean =
        isLiteBuild() && !isDownloaded(context)

    /**
     * Mở một file runtime: ưu tiên assets đóng trong APK, thiếu thì lấy từ
     * thư mục gói đã tải. Ném [IOException] nếu không có ở cả hai nơi.
     */
    fun openAsset(context: Context, path: String): InputStream {
        try {
            return context.assets.open(path)
        } catch (e: IOException) {
            val packFile = File(packDir(context), path)
            if (packFile.isFile) return packFile.inputStream()
            throw e
        }
    }

    /** Liệt kê thư mục con của một đường dẫn runtime, từ assets hoặc gói đã tải. */
    fun listAssets(context: Context, path: String): Array<String>? {
        val fromAssets = try {
            context.assets.list(path)
        } catch (e: Exception) {
            null
        }
        if (!fromAssets.isNullOrEmpty()) return fromAssets
        val dir = File(packDir(context), path)
        return if (dir.isDirectory) dir.list() else null
    }

    /**
     * Tải và cài gói runtime nếu đang ở bản lite và chưa có. Không làm gì khi
     * bản đầy đủ (runtime đóng trong APK) hoặc gói đã có đúng phiên bản.
     * Toàn bộ gồm tải (kiểm SHA-1 bằng hạ tầng tải sẵn có) + giải nén vào thư
     * mục tạm rồi đổi tên nguyên tử sang thư mục đích.
     */
    suspend fun ensureDownloaded(
        context: Context,
        updateMessage: (String?) -> Unit = {}
    ) {
        if (!isLiteBuild() || isDownloaded(context)) return
        withContext(Dispatchers.IO) {
            val destDir = packDir(context)
            val staging = File(context.filesDir, "$PACK_DIR_NAME.installing")
            val zipFile = File(context.cacheDir, PACK_ZIP_FILE)
            try {
                updateMessage(context.getString(R.string.unpack_screen_runtime_pack_downloading, 0L))
                // Dùng thẳng DownloadEngine (bỏ lớp withTimeout 3 phút của
                // downloadFile vốn dành cho file game nhỏ) vì gói runtime
                // ~120MB cần thời gian tùy thuộc tốc độ mạng của người dùng.
                DownloadEngine.download(
                    DownloadRequest(
                        urls = listOf(BuildConfig.XOYO_RUNTIME_PACK_URL),
                        targetFile = zipFile,
                        sha1 = BuildConfig.XOYO_RUNTIME_PACK_SHA1.takeIf { it.isNotBlank() }
                    )
                ) { downloaded ->
                    updateMessage(
                        context.getString(
                            R.string.unpack_screen_runtime_pack_downloading,
                            downloaded / (1024L * 1024L)
                        )
                    )
                }
                updateMessage(null)
                if (staging.exists()) FileUtils.deleteDirectory(staging)
                staging.mkdirs()
                extractZip(zipFile, staging)
                if (destDir.exists()) FileUtils.deleteDirectory(destDir)
                if (!staging.renameTo(destDir)) {
                    destDir.mkdirs()
                    FileUtils.copyDirectory(staging, destDir)
                    FileUtils.deleteDirectory(staging)
                }
                File(destDir, PACK_VERSION_FILE).writeText(BuildConfig.XOYO_RUNTIME_PACK_VERSION)
                Logger.info(
                    TAG,
                    "Runtime pack ${BuildConfig.XOYO_RUNTIME_PACK_VERSION} installed (${zipFile.length()} bytes)"
                )
            } catch (e: Exception) {
                runCatching {
                    if (staging.exists()) FileUtils.deleteDirectory(staging)
                }
                throw e
            }
        }
    }

    /** Giải nén zip kèm chốt chặn zip-slip: entry phải nằm gọn trong thư mục đích. */
    private fun extractZip(zipFile: File, destDir: File) {
        val destCanonical = destDir.canonicalPath
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                if (!outFile.canonicalPath.startsWith(destCanonical + File.separator)) {
                    throw IOException("Zip entry escapes destination: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { output -> zis.copyTo(output) }
                }
                entry = zis.nextEntry
            }
        }
    }
}
