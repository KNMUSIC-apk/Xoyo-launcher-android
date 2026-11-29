/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */
package com.movtery.zalithlauncher.rust

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Tiến trình cài Rust Edition, kiểu Hyper: không đóng được khi đang chạy (Starling đang tải
 * và chuẩn bị). [onClose] nhận true khi cài xong, false khi lỗi (người dùng bấm Đóng).
 */
@Composable
fun RustInstallDialog(onClose: (installed: Boolean) -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf("") }
    var failure by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val started = withContext(Dispatchers.IO) { RustInstaller.start(context) }
        if (!started && RustInstaller.status().isEmpty()) {
            failure = ""
            return@LaunchedEffect
        }
        while (true) {
            val now = withContext(Dispatchers.IO) { RustInstaller.status() }
            status = now
            if (now == "done") {
                onClose(true)
                return@LaunchedEffect
            }
            if (now.startsWith("error|")) {
                failure = now.removePrefix("error|")
                return@LaunchedEffect
            }
            delay(250)
        }
    }

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.rust_install_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val reason = failure
                if (reason != null) {
                    Text(
                        text = if (reason.isEmpty()) {
                            stringResource(R.string.rust_install_start_failed)
                        } else {
                            stringResource(R.string.rust_install_failed, reason)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    val (label, fraction) = installLabel(status)
                    Text(text = label, style = MaterialTheme.typography.bodyMedium)
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        text = stringResource(R.string.rust_install_keep_open),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (failure != null) {
                TextButton(onClick = { onClose(false) }) {
                    Text(stringResource(R.string.rust_install_close))
                }
            }
        }
    )
}

/** Dòng chữ và tỉ lệ (null: chưa biết) của trạng thái từ [RustInstaller.status]. */
@Composable
private fun installLabel(status: String): Pair<String, Float?> {
    val parts = status.split('|')
    val first = parts.getOrElse(0) { "" }
    val done = parts.getOrElse(1) { "" }
    val total = parts.getOrElse(2) { "" }
    return when (first) {
        "files" -> stringResource(R.string.rust_install_files, done, total) to fraction(done, total)
        "java" -> stringResource(R.string.rust_install_java, megabytes(done), megabytes(total)) to
            fraction(done, total)
        "unpack" -> stringResource(R.string.rust_install_unpack) to null
        "prepare" -> stringResource(
            R.string.rust_install_prepare,
            parts.drop(1).joinToString("|")
        ) to null
        "done" -> stringResource(R.string.rust_install_done) to 1f
        else -> stringResource(R.string.rust_install_preparing) to null
    }
}

private fun fraction(done: String, total: String): Float? {
    val d = done.toLongOrNull() ?: return null
    val t = total.toLongOrNull() ?: return null
    return if (t > 0) (d.toFloat() / t).coerceIn(0f, 1f) else null
}

private fun megabytes(bytes: String): String =
    (bytes.toLongOrNull()?.div(1_000_000) ?: 0L).toString()
