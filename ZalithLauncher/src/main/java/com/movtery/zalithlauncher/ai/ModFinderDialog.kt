/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ai.actions.ModrinthPlanCandidate
import com.movtery.zalithlauncher.ai.actions.ModrinthPlanning
import com.movtery.zalithlauncher.ai.actions.ModrinthPlanningCatalog
import com.movtery.zalithlauncher.ai.actions.ModrinthSearchHit
import com.movtery.zalithlauncher.game.version.installed.Version
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Read-only, explicitly initiated lookup; deliberately has no install action. */
@Composable
fun ModFinderDialog(version: Version?, refreshing: Boolean, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<ModrinthSearchHit>?>(null) }
    var preview by remember { mutableStateOf<Pair<ModrinthSearchHit, ModrinthPlanCandidate>?>(null) }
    var requestContext by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val info = version?.getVersionInfo()
    val loader = info?.primaryLoader?.loader?.name?.lowercase()
    val target = if (!refreshing && version != null && version.isValid() && info != null &&
        loader in setOf("fabric", "quilt", "forge", "neoforge")) {
        Triple(version.getVersionPath().absolutePath, info.minecraftVersion, loader!!)
    } else null
    val changed = requestContext != null && requestContext != target

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (preview != null) "Thông tin mod · chỉ xem" else "Tìm mod trên Modrinth") },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (preview == null) {
                    Text("Tên mod sẽ được gửi tới Modrinth khi nhấn Tìm. Khi chọn kết quả, Minecraft và loader của phiên bản hiện tại cũng được gửi để kiểm tra. Không gửi đường dẫn hoặc tài khoản; không tải hay cài file.")
                    OutlinedTextField(value = query, onValueChange = { if (it.length <= 100) query = it }, label = { Text("Tên mod") }, singleLine = true, enabled = !busy)
                    if (target == null) Text("Chọn phiên bản hợp lệ có Fabric, Quilt, Forge hoặc NeoForge trước khi kiểm tra phiên bản mod.")
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    hits?.let { results ->
                        if (results.isEmpty()) Text("Không tìm thấy dự án mod.")
                        results.forEach { hit ->
                            TextButton(enabled = !busy && target != null, onClick = {
                                val selected = target ?: return@TextButton
                                requestContext = selected
                                busy = true; error = ""
                                scope.launch {
                                    try {
                                        val result = ModrinthPlanningCatalog.inspect(hit.id, selected.second, selected.third)
                                        if (result == null) error = "Không tìm thấy bản ổn định có metadata và checksum phù hợp."
                                        else preview = hit to result
                                    } catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { error = "Không thể kiểm tra metadata Modrinth." }
                                    finally { busy = false }
                                }
                            }) { Column { Text("${hit.title} · ${hit.author}"); Text(hit.description, style = MaterialTheme.typography.bodySmall) } }
                        }
                    }
                } else {
                    val (hit, candidate) = preview!!
                    Text("${hit.title} · ${hit.author}\nProject: ${candidate.projectId}\nBản mod: ${candidate.versionName} (${candidate.versionId})\nMinecraft ${requestContext?.second} · ${requestContext?.third}\nFile: ${candidate.fileName}\nDung lượng: ${candidate.size} byte\nSHA-512: ${candidate.sha512}")
                    Text("Phụ thuộc do Modrinth khai báo:")
                    if (candidate.dependencies.isEmpty()) Text("Không có khai báo.")
                    candidate.dependencies.forEach { dependency ->
                        Text("${dependency.kind}: project=${dependency.projectId ?: "?"}, version=${dependency.versionId ?: "?"}, file=${dependency.fileName ?: "?"}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(if (changed) "Phiên bản đang chọn đã thay đổi; hãy tra cứu lại." else "Chỉ đối chiếu metadata, chưa giải phụ thuộc hoặc kiểm tra xung đột với mod đã cài. Chưa tải hay cài mod.")
                }
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            if (preview != null) TextButton(onClick = { preview = null; requestContext = null }) { Text("Quay lại") }
            else TextButton(enabled = !busy && ModrinthPlanning.validQuery(query), onClick = {
                val submitted = query.trim()
                busy = true; error = ""; hits = null
                scope.launch {
                    try { hits = ModrinthPlanningCatalog.search(submitted) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = "Không thể tìm trên Modrinth. Kiểm tra mạng và thử lại." }
                    finally { busy = false }
                }
            }) { Text("Tìm") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}
