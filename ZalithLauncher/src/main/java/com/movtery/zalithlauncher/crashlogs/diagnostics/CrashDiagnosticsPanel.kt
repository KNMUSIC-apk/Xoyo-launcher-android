/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.crashlogs.diagnostics

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

/** On-device signals from the exact log passed by the crash screen; never uploads it. */
@Composable
fun CrashDiagnosticsPanel(logFile: File) {
    val scope = rememberCoroutineScope()
    var report by remember(logFile.path) { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    Button(enabled = !loading, onClick = {
        loading = true
        scope.launch {
            report = withContext(Dispatchers.IO) {
                try {
                    val (text, partial) = RandomAccessFile(logFile, "r").use { file ->
                        val length = file.length()
                        val count = minOf(length, 1_000_000L).toInt()
                        file.seek(length - count)
                        val bytes = ByteArray(count)
                        file.readFully(bytes)
                        bytes.toString(Charsets.UTF_8) to (length > count)
                    }
                    val analysis = CrashEvidenceAnalyzer.analyze(text)
                    buildString {
                        append("Phân tích cục bộ theo dấu hiệu, không phải kết luận chắc chắn. Không gửi log lên mạng.\n")
                        if (partial) append("Chỉ phân tích 1 MB cuối của log; có thể thiếu nguyên nhân.\n")
                        analysis.findings.forEach { finding ->
                            append("\n")
                            append(when (finding.category) {
                                CrashCategory.MEMORY -> "Có dấu hiệu thiếu bộ nhớ. Kiểm tra mức RAM và các mod; không tự tăng RAM quá khả năng thiết bị."
                                CrashCategory.JAVA_COMPATIBILITY -> "Có dấu hiệu Java không tương thích. Kiểm tra Java yêu cầu bởi phiên bản game và mod loader."
                                CrashCategory.MOD_DEPENDENCY -> "Có dấu hiệu mod hoặc dependency không tương thích. Kiểm tra phiên bản và dependency trong log."
                                CrashCategory.RENDERER -> "Có dấu hiệu lỗi GLFW. Kiểm tra renderer, driver và phần còn lại của log."
                                CrashCategory.UNKNOWN -> "Chưa đủ bằng chứng để xác định nguyên nhân. Hãy xem toàn bộ log và crash-report của phiên."
                            })
                            finding.evidence.forEach { append("\n• ").append(it.text) }
                        }
                    }
                } catch (_: Exception) { "Không đọc được log của phiên này. Hãy chia sẻ log để kiểm tra thủ công." }
            }
            loading = false
        }
    }) { Text(if (loading) "Đang phân tích…" else "Phân tích lỗi trên thiết bị") }
    report?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
}
