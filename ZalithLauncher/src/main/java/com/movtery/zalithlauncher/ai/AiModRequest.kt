/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ai.actions.ModrinthPlanCandidate
import com.movtery.zalithlauncher.ai.actions.ModrinthPlanning
import com.movtery.zalithlauncher.ai.actions.ModrinthPlanningCatalog
import com.movtery.zalithlauncher.ai.actions.ModrinthSearchHit
import com.movtery.zalithlauncher.game.version.installed.Version
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** The paths stay on device and are used only to detect a changed target. */
internal data class AiModTarget(val versionName: String, val versionPath: String, val gameDir: String, val game: String, val loader: String) {
    companion object {
        fun from(version: Version?, refreshing: Boolean): AiModTarget? {
            if (refreshing || version == null || !version.isValid()) return null
            val info = version.getVersionInfo() ?: return null
            val loader = info.primaryLoader?.loader?.name?.lowercase() ?: return null
            if (loader !in setOf("fabric", "forge", "quilt", "neoforge")) return null
            return AiModTarget(version.getVersionName(), version.getVersionPath().absolutePath, version.getGameDir().absolutePath, info.minecraftVersion, loader)
        }
    }
}

private enum class ModLookupStep { CONSENT, RESULTS, PREVIEW }

/** Read-only Modrinth lookup. No model output, URL or local path is authorized for execution. */
@Composable
internal fun AiModRequestDialog(
    initialQuery: String,
    target: AiModTarget,
    currentTarget: AiModTarget?,
    onSearchAccepted: (String) -> Unit,
    onClose: (searched: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var searched by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf(ModLookupStep.CONSENT) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<ModrinthSearchHit>>(emptyList()) }
    var preview by remember { mutableStateOf<Pair<ModrinthSearchHit, ModrinthPlanCandidate>?>(null) }
    val changed = currentTarget != target

    AlertDialog(
        onDismissRequest = { onClose(searched) },
        title = { Text(when (step) {
            ModLookupStep.CONSENT -> "Tra cứu mod trên Modrinth?"
            ModLookupStep.RESULTS -> "Chọn một mod"
            ModLookupStep.PREVIEW -> "Chi tiết mod · chưa cài"
        }) },
        text = {
            Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (step) {
                    ModLookupStep.CONSENT -> {
                        Text("Phiên bản đích: ${target.versionName}\nMinecraft ${target.game} · ${target.loader}")
                        Text("Khi bạn bấm Tra cứu, tên tìm kiếm sẽ gửi tới Modrinth. Khi chọn một kết quả, phiên bản Minecraft và loader cũng được gửi. Không gửi đường dẫn hay tài khoản. Chưa tải hoặc cài mod.")
                        OutlinedTextField(value = query, onValueChange = { if (it.length <= 100) query = it }, label = { Text("Tên mod") }, singleLine = true, enabled = !busy)
                    }
                    ModLookupStep.RESULTS -> {
                        Text("Chọn đúng một dự án để xem phiên bản phù hợp. Chưa tải hoặc cài mod.")
                        if (hits.isEmpty() && !busy) Text("Không tìm thấy mod.")
                        hits.forEach { hit ->
                            TextButton(enabled = !busy && !changed, onClick = {
                                busy = true; error = ""
                                scope.launch {
                                    try {
                                        val candidate = ModrinthPlanningCatalog.inspect(hit.id, target.game, target.loader)
                                        if (candidate == null) error = "Không tìm thấy bản ổn định khớp Minecraft/loader và có đủ metadata."
                                        else { preview = hit to candidate; step = ModLookupStep.PREVIEW }
                                    } catch (e: CancellationException) { throw e }
                                    catch (_: Exception) { error = "Không thể đọc metadata Modrinth. Hãy thử lại." }
                                    finally { busy = false }
                                }
                            }) { Column {
                                Text("${hit.title} · ${hit.author}", maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (hit.description.isNotBlank()) Text(hit.description, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            } }
                        }
                    }
                    ModLookupStep.PREVIEW -> preview?.let { (hit, candidate) ->
                        Text("${hit.title} · ${hit.author}\nPhiên bản đích: ${target.versionName}\nMinecraft ${target.game} · ${target.loader}\nBản mod: ${candidate.versionName} (${candidate.versionId})\nFile: ${candidate.fileName}\nDung lượng: ${candidate.size} byte\nSHA-512: ${candidate.sha512}")
                        Text("Phụ thuộc do Modrinth khai báo:")
                        if (candidate.dependencies.isEmpty()) Text("Không có khai báo.")
                        candidate.dependencies.forEach { d -> Text("${d.kind}: project=${d.projectId ?: "?"}, version=${d.versionId ?: "?"}, file=${d.fileName ?: "?"}", style = MaterialTheme.typography.bodySmall) }
                        Text("Chưa giải các phụ thuộc, kiểm tra xung đột hay cài đặt. Đây không phải xác nhận cài.")
                    }
                }
                if (changed) Text("Phiên bản đích đã thay đổi. Đóng và gửi lại yêu cầu.", color = MaterialTheme.colorScheme.error)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            when (step) {
                ModLookupStep.CONSENT -> TextButton(enabled = !busy && !changed && ModrinthPlanning.validQuery(query), onClick = {
                    val submitted = query.trim()
                    if (!searched) onSearchAccepted(submitted)
                    searched = true; busy = true; error = ""
                    scope.launch {
                        try { hits = ModrinthPlanningCatalog.search(submitted); step = ModLookupStep.RESULTS }
                        catch (e: CancellationException) { throw e }
                        catch (_: Exception) { error = "Không thể tìm trên Modrinth. Kiểm tra mạng và thử lại." }
                        finally { busy = false }
                    }
                }) { Text("Tra cứu") }
                ModLookupStep.RESULTS -> TextButton(onClick = { onClose(searched) }) { Text("Đóng") }
                ModLookupStep.PREVIEW -> TextButton(onClick = { step = ModLookupStep.RESULTS; preview = null }) { Text("Quay lại") }
            }
        },
        dismissButton = { TextButton(onClick = { onClose(searched) }) { Text(if (searched) "Đóng" else "Hủy") } }
    )
}
