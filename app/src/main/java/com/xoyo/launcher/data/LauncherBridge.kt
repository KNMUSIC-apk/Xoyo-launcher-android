package com.xoyo.launcher.data

import android.content.Context
import android.widget.Toast
import com.xoyo.launcher.R
import java.io.File

/**
 * Cầu nối tới phần khởi chạy game.
 *
 * Bản dựng hiện tại chưa có bộ khởi chạy JVM (xem docs/ARCHITECTURE.md), nên lớp này
 * chỉ kiểm tra trạng thái cài đặt thật trên thiết bị rồi báo đúng trạng thái đó.
 * Không hiển thị thông báo thành công giả.
 */
object LauncherBridge {

    /** Thư mục phiên bản thật của launcher: <filesDir>/versions/<id>/<id>.json */
    fun installedVersions(context: Context): List<String> {
        val dir = File(context.filesDir, "versions")
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles().orEmpty()
            .filter { it.isDirectory && File(it, "${it.name}.json").isFile }
            .map { it.name }
            .sorted()
    }

    fun play(context: Context, versionId: String? = null) {
        val installed = installedVersions(context)
        val message = when {
            installed.isEmpty() -> context.getString(R.string.play_no_versions)
            versionId != null && installed.none { it.equals(versionId, ignoreCase = true) } ->
                context.getString(R.string.play_version_missing, versionId)
            else -> context.getString(R.string.play_not_ready)
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}
