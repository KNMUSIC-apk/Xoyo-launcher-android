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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.ai.actions.ModInstallIntent
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.components.MarkdownView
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
    var historyExpanded by remember { mutableStateOf(true) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var savedChats by remember { mutableStateOf(history.load()) }
    var deletingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val activity = remember(context) { context.findActivity() }
    val portrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    DisposableEffect(activity) {
        val previousOrientation = activity?.requestedOrientation
        onDispose { if (activity != null && previousOrientation != null) activity.requestedOrientation = previousOrientation }
    }
    val messages = remember { mutableStateListOf<AiMessage>() }
    var draft by remember { mutableStateOf("") }
    var consentDialog by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val currentVersion by VersionsManager.currentVersion.collectAsState()
    val refreshing by VersionsManager.isRefreshing.collectAsState()
    val currentTarget = AiModTarget.from(currentVersion, refreshing)
    var pendingMod by remember { mutableStateOf<Pair<String, AiModTarget>?>(null) }
    val scroll = rememberScrollState()
    LaunchedEffect(messages.size, busy) { scroll.animateScrollTo(scroll.maxValue) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }

    fun send() {
        val request = draft.trim()
        if (request.isEmpty() || busy) return
        when (val intent = ModInstallIntent.parse(request)) {
            is ModInstallIntent.Result.Search -> {
                val target = currentTarget
                if (target == null) error = "Chọn phiên bản Minecraft hợp lệ có Fabric, Forge, Quilt hoặc NeoForge trước khi tìm mod."
                else { error = ""; pendingMod = intent.query to target }
                return
            }
            ModInstallIntent.Result.AskName -> {
                draft = ""; error = ""
                messages.add(AiMessage(true, request))
                messages.add(AiMessage(false, "Bạn muốn cài mod nào? Hãy gửi tên mod, ví dụ: cài mod Sodium."))
                if (!history.save(sessionId, messages.toList())) error = "Không thể lưu lịch sử trò chuyện này."
                savedChats = history.load()
                return
            }
            ModInstallIntent.Result.NotInstall -> Unit
        }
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
            catch (e: Exception) { messages.removeAt(messages.lastIndex); draft = request; val detail = e.message?.trim()?.trimEnd('.')?.takeIf { it.isNotBlank() }; error = "Không nhận được phản hồi${if (detail != null) " ($detail)" else ""}. Kiểm tra khóa, mạng và hạn mức OpenRouter." }
            finally { busy = false }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AiChatSidebar(
                chats = savedChats,
                currentId = sessionId,
                enabled = !busy,
                historyExpanded = historyExpanded,
                onHistoryClick = { savedChats = history.load(); historyExpanded = !historyExpanded },
                onNewChat = {
                    messages.clear(); sessionId = history.newId(); draft = ""; error = ""
                    scope.launch { drawerState.close() }
                },
                onSelect = { chat ->
                    messages.clear(); messages.addAll(chat.messages); sessionId = chat.id
                    draft = ""; error = ""
                    scope.launch { drawerState.close() }
                },
                onDelete = { deletingId = it.id }
            )
        }
    ) {
        Column(Modifier.fillMaxSize().background(Color(0xFF06000A)).padding(horizontal = 18.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.fillMaxWidth().widthIn(max = 760.dp).weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { savedChats = history.load(); scope.launch { drawerState.open() } }) {
                            Icon(painterResource(R.drawable.ic_menu), contentDescription = stringResource(R.string.ai_open_sidebar), tint = ink)
                        }
                        Column {
                            Text("✦  XOYO AI", color = ink, style = MaterialTheme.typography.titleLarge)
                            Text("Trợ lý Minecraft · OpenRouter", color = ink.copy(alpha = .6f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    IconButton(onClick = {
                        activity?.requestedOrientation = if (portrait) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }, enabled = activity != null) {
                        Icon(painterResource(R.drawable.ic_mobile_rotate_filled), contentDescription = if (portrait) "Xoay ngang" else "Xoay dọc", tint = ink)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (messages.isEmpty()) {
                        Spacer(Modifier.height(30.dp))
                        Text("Cùng tìm câu trả lời tốt hơn.", color = ink, style = MaterialTheme.typography.headlineSmall)
                        Text("Hỏi về Minecraft, mod hoặc lỗi bạn cung cấp. Có thể tra cứu mod sau khi bạn đồng ý; chưa hỗ trợ cài đặt.", color = ink.copy(alpha = .65f))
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
                    onSend = { send() },
                    onStop = { job?.cancel() }
                )
                Text("Chat gửi tới OpenRouter · Lịch sử lưu riêng trên thiết bị.", color = ink.copy(alpha = .5f), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    pendingMod?.let { (query, target) ->
        AiModRequestDialog(
            initialQuery = query,
            target = target,
            currentTarget = currentTarget,
            onSearchAccepted = {
                val request = draft.trim()
                if (request.isNotBlank()) messages.add(AiMessage(true, request))
                draft = ""; error = ""
            },
            onClose = { searched ->
                if (searched) {
                    messages.add(AiMessage(false, "Đây là bước tra cứu Modrinth và xem metadata. Chưa tải hoặc cài mod; cài đặt an toàn chưa sẵn sàng."))
                    if (!history.save(sessionId, messages.toList())) error = "Không thể lưu lịch sử trò chuyện này."
                    savedChats = history.load()
                }
                pendingMod = null
            }
        )
    }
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
    if (consentDialog) AlertDialog(onDismissRequest = { consentDialog = false }, title = { Text("Cho phép chat qua OpenRouter?") },
        text = { Text("Các tin nhắn bạn gửi và lịch sử của cuộc trò chuyện đang mở sẽ được gửi tới OpenRouter và nhà cung cấp model, có thể phát sinh phí. Không nhập khóa, mật khẩu hoặc log nhạy cảm. Launcher chỉ gửi thông tin game nếu bạn tự nhập vào tin nhắn. Lịch sử được lưu riêng trên thiết bị, không mã hóa; bạn có thể xóa trong mục Lịch sử. Đồng ý một lần để gửi các tin chat sau bằng nút Gửi.") },
        confirmButton = { TextButton(onClick = { store.chatConsent = true; consentDialog = false; send() }) { Text("Đồng ý") } },
        dismissButton = { TextButton(onClick = { consentDialog = false }) { Text("Hủy") } })
}
