/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.ui.components.MarkdownView
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.ai.actions.SodiumCandidate
import com.movtery.zalithlauncher.ai.actions.SodiumCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val panel = Color(0xFF1A0E22)
private val ink = Color(0xFFEFEFEF)
private const val MODEL = "openrouter/auto"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> if (baseContext === this) null else baseContext.findActivity()
    else -> null
}

@Composable
fun AiChatScreen() {
    val context = LocalContext.current
    val store = remember(context) { AiStore(context) }
    val history = remember(context) { AiHistory(context) }
    var sessionId by remember { mutableStateOf(history.newId()) }
    var historyOpen by remember { mutableStateOf(false) }
    var savedChats by remember { mutableStateOf(history.load()) }
    var deletingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    DisposableEffect(activity) {
        val previousOrientation = activity?.requestedOrientation
        onDispose { if (activity != null && previousOrientation != null) activity.requestedOrientation = previousOrientation }
    }
    val versions by VersionsManager.versions.collectAsState()
    val currentVersion by VersionsManager.currentVersion.collectAsState()
    val refreshing by VersionsManager.isRefreshing.collectAsState()
    var contextPreview by remember { mutableStateOf<String?>(null) }
    var sodiumRequest by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var sodiumResult by remember { mutableStateOf<Pair<Triple<String, String, String>, SodiumCandidate>?>(null) }
    var sodiumLoading by remember { mutableStateOf(false) }
    var showModFinder by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<AiMessage>() }
    var draft by remember { mutableStateOf("") }
    var consentDialog by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    LaunchedEffect(messages.size, busy) { scroll.animateScrollTo(scroll.maxValue) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    fun send() {
        val request = draft.trim()
        if (request.isEmpty() || busy) return
        val apiKey = BuildKeys.OPENROUTER_API_KEY.trim()
        if (apiKey.isEmpty()) { error = "Bản build chưa có khóa OpenRouter. Kiểm tra cấu hình GitHub Actions Secret."; return }
        if (!store.chatConsent) { consentDialog = true; return }
        val contextMessages = messages.toList() + AiMessage(true, request)
        if (contextMessages.sumOf { it.text.length } > 24000) {
            error = "Hội thoại quá dài. Mở lại màn hình để bắt đầu phiên mới."
            return
        }
        draft = ""; error = ""; messages.add(AiMessage(true, request)); busy = true
        job = scope.launch {
            try {
                messages.add(AiMessage(false, AiClient.reply(AiProvider.OPENROUTER, MODEL, apiKey, contextMessages)))
                if (!history.save(sessionId, messages.toList())) error = "Không thể lưu lịch sử trò chuyện này."
                savedChats = history.load()
            }
            catch (_: CancellationException) { messages.removeAt(messages.lastIndex); draft = request; error = "Đã dừng yêu cầu." }
            catch (_: Exception) { messages.removeAt(messages.lastIndex); draft = request; error = "Không nhận được phản hồi. Kiểm tra khóa, mạng và hạn mức OpenRouter." }
            finally { busy = false }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF06000A)).padding(horizontal = 18.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().widthIn(max = 760.dp).weight(1f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("✦  XOYO AI", color = ink, style = MaterialTheme.typography.titleLarge)
                    Text("Trợ lý Minecraft · OpenRouter", color = ink.copy(alpha = .6f), style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = {
                    activity?.requestedOrientation = if (portrait) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }, enabled = activity != null) {
                    Icon(painterResource(R.drawable.ic_mobile_rotate_filled), contentDescription = if (portrait) "Xoay ngang" else "Xoay dọc", tint = ink)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { savedChats = history.load(); historyOpen = true }, enabled = !busy) { Text("Lịch sử") }
                TextButton(onClick = { messages.clear(); sessionId = history.newId(); draft = ""; error = "" }, enabled = !busy) { Text("Chat mới") }
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (messages.isEmpty()) {
                    Spacer(Modifier.height(30.dp))
                    Text("Cùng tìm câu trả lời tốt hơn.", color = ink, style = MaterialTheme.typography.headlineSmall)
                    Text("Hỏi về Minecraft, mod hoặc lỗi bạn cung cấp. Chat hiện chỉ tư vấn, chưa cài đặt hay thay đổi game.", color = ink.copy(alpha = .65f))
                }
                messages.forEach { message ->
                    if (message.user) Box(Modifier.align(Alignment.End).widthIn(max = 540.dp).background(panel, RoundedCornerShape(18.dp)).padding(14.dp)) { Text(message.text, color = ink) }
                    else { Text("✦  XOYO AI", color = ink.copy(alpha = .65f), style = MaterialTheme.typography.labelSmall); MarkdownView(content = message.text) }
                }
                if (busy) Text("✦  Đang chờ phản hồi…", color = ink.copy(alpha = .65f))
                if (error.isNotEmpty()) Text(error, color = Color(0xFFFFB4AB))
            }
            AiPromptComposer(
                value = draft,
                onValueChange = { if (it.length <= 8000) draft = it },
                busy = busy,
                sodiumLoading = sodiumLoading,
                onAddVersion = {
                    contextPreview = AiVersionContext.format(
                        currentVersion?.getVersionName(),
                        versions.map { AiVersionEntry(it.getVersionName(), it.getVersionInfo()?.getInfoString()) },
                        refreshing
                    )
                },
                onFindMod = { showModFinder = true },
                onSodium = {
                    val version = currentVersion
                    val info = version?.getVersionInfo()
                    val loader = when (info?.primaryLoader?.loader) {
                        ModLoader.FABRIC -> "fabric"
                        ModLoader.NEOFORGE -> "neoforge"
                        else -> null
                    }
                    if (refreshing || version == null || !version.isValid() || info == null || loader == null) {
                        error = "Chọn phiên bản đã cài có Fabric hoặc NeoForge và chờ danh sách tải xong."
                    } else {
                        sodiumRequest = Triple(version.getVersionName(), info.minecraftVersion, loader)
                    }
                },
                onSend = { send() },
                onStop = { job?.cancel() }
            )
            Text("Chat gửi tới OpenRouter · Lịch sử lưu riêng trên thiết bị.", color = ink.copy(alpha = .5f), style = MaterialTheme.typography.labelSmall)
        }
    }
    if (historyOpen) AlertDialog(
        onDismissRequest = { historyOpen = false },
        title = { Text("Lịch sử trò chuyện") },
        text = { Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
            Text("Lưu tối đa 20 cuộc trò chuyện trên thiết bị, không mã hóa và không sao lưu. Tránh nhập thông tin nhạy cảm.", style = MaterialTheme.typography.bodySmall)
            if (savedChats.isEmpty()) Text("Chưa có cuộc trò chuyện.")
            savedChats.forEach { chat ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(modifier = Modifier.weight(1f), onClick = {
                        messages.clear(); messages.addAll(chat.messages); sessionId = chat.id
                        historyOpen = false; draft = ""; error = ""
                    }) { Text(chat.title, maxLines = 2) }
                    TextButton(onClick = { deletingId = chat.id }) { Text("Xóa") }
                }
            }
        } },
        confirmButton = { TextButton(onClick = { historyOpen = false }) { Text("Đóng") } }
    )
    deletingId?.let { id ->
        AlertDialog(onDismissRequest = { deletingId = null }, title = { Text("Xóa cuộc trò chuyện?") },
            text = { Text("Lịch sử trên thiết bị sẽ bị xóa; không thể hoàn tác.") },
            confirmButton = { TextButton(onClick = {
                if (history.delete(id)) {
                    savedChats = history.load()
                    if (sessionId == id) { messages.clear(); sessionId = history.newId() }
                } else error = "Không thể xóa lịch sử."
                deletingId = null
            }) { Text("Xóa") } },
            dismissButton = { TextButton(onClick = { deletingId = null }) { Text("Hủy") } })
    }
    if (showModFinder) ModFinderDialog(currentVersion, refreshing) { showModFinder = false }
    contextPreview?.let { preview ->
        AlertDialog(onDismissRequest = { contextPreview = null }, title = { Text("Thêm thông tin phiên bản?") },
            text = { Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                Text("Thông tin dưới đây sẽ được thêm vào tin nhắn để bạn kiểm tra, sửa hoặc xóa trước khi gửi tới OpenRouter. Tên phiên bản có thể chứa thông tin cá nhân.")
                Spacer(Modifier.height(12.dp))
                Text(preview)
            } },
            confirmButton = { TextButton(onClick = {
                val next = listOf(draft.trimEnd(), preview).filter { it.isNotBlank() }.joinToString("\n\n")
                if (next.length <= 8000) { draft = next; error = "" } else error = "Không thể thêm: tin nhắn vượt 8.000 ký tự."
                contextPreview = null
            }) { Text("Thêm vào tin nhắn") } },
            dismissButton = { TextButton(onClick = { contextPreview = null }) { Text("Hủy") } })
    }
    sodiumRequest?.let { request ->
        AlertDialog(onDismissRequest = { sodiumRequest = null }, title = { Text("Kiểm tra Sodium trên Modrinth?") },
            text = { Text("Tra cứu thông tin công khai của Sodium cho Minecraft ${request.second} / ${request.third}. Yêu cầu sẽ được gửi đến Modrinth; chưa tải mod và không sửa file. Phiên bản launcher: ${request.first}.") },
            confirmButton = { TextButton(onClick = {
                sodiumRequest = null
                sodiumLoading = true; error = ""
                scope.launch {
                    try {
                        val result = SodiumCatalog.find(request.second, request.third)
                        if (result == null) error = "Không tìm thấy bản Sodium ổn định phù hợp có đủ checksum trên Modrinth."
                        else sodiumResult = request to result
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = "Không thể đọc dữ liệu Modrinth. Kiểm tra mạng và thử lại." }
                    finally { sodiumLoading = false }
                }
            }) { Text("Tra cứu") } },
            dismissButton = { TextButton(onClick = { sodiumRequest = null }) { Text("Hủy") } })
    }
    sodiumResult?.let { (request, candidate) ->
        val changed = currentVersion?.getVersionName() != request.first || refreshing ||
            currentVersion?.getVersionInfo()?.minecraftVersion != request.second ||
            currentVersion?.getVersionInfo()?.primaryLoader?.loader?.name?.lowercase() != request.third
        AlertDialog(onDismissRequest = { sodiumResult = null }, title = { Text("Đề xuất Sodium · chỉ xem") },
            text = { Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                Text("Phiên bản: ${request.first}\nMinecraft ${request.second} · ${request.third}\nNguồn: Modrinth / Sodium\nBản mod: ${candidate.name} (${candidate.id})\nFile: ${candidate.fileName}\nDung lượng: ${candidate.fileSize} byte\nSHA-512: ${candidate.sha512}")
                Spacer(Modifier.height(10.dp))
                Text("Dependencies theo Modrinth: ${if (candidate.dependencies.isEmpty()) "không liệt kê" else candidate.dependencies.joinToString()}.")
                Spacer(Modifier.height(10.dp))
                Text(if (changed) "Phiên bản đang chọn đã thay đổi; hãy kiểm tra lại." else "Đây chỉ là metadata, chưa xác minh tương thích với mod khác. Chưa tải hoặc cài gì; chức năng cài an toàn đang phát triển.")
            } },
            confirmButton = { TextButton(onClick = { sodiumResult = null }) { Text("Đóng") } })
    }
    if (consentDialog) AlertDialog(onDismissRequest = { consentDialog = false }, title = { Text("Cho phép chat qua OpenRouter?") },
        text = { Text("Các tin nhắn bạn gửi và lịch sử của cuộc trò chuyện đang mở sẽ được gửi tới OpenRouter và nhà cung cấp model, có thể phát sinh phí. Không nhập khóa, mật khẩu hoặc log nhạy cảm. Launcher chỉ gửi dữ liệu game khi bạn tự thêm vào tin nhắn. Lịch sử được lưu riêng trên thiết bị, không mã hóa; bạn có thể xóa trong mục Lịch sử. Đồng ý một lần để gửi các tin chat sau bằng nút Gửi.") },
        confirmButton = { TextButton(onClick = { store.chatConsent = true; consentDialog = false; send() }) { Text("Đồng ý") } },
        dismissButton = { TextButton(onClick = { consentDialog = false }) { Text("Hủy") } })
}
