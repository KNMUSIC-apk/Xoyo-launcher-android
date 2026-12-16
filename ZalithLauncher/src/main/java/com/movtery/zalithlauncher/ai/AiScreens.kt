/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val panel = Color(0xFF1A0E22)
private val ink = Color(0xFFEFEFEF)
private const val MODEL = "openrouter/auto"

@Composable
fun AiChatScreen() {
    val context = LocalContext.current
    val store = remember(context) { AiStore(context) }
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<AiMessage>() }
    var draft by remember { mutableStateOf("") }
    var keyInput by remember { mutableStateOf("") }
    var keyDialog by remember { mutableStateOf(false) }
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
        val apiKey = try { store.readKey(AiProvider.OPENROUTER) } catch (_: Exception) { null }
        if (apiKey == null) { keyDialog = true; return }
        if (!store.chatConsent) { consentDialog = true; return }
        val contextMessages = messages.toList() + AiMessage(true, request)
        if (contextMessages.sumOf { it.text.length } > 24000) {
            error = "Hội thoại quá dài. Mở lại màn hình để bắt đầu phiên mới."
            return
        }
        draft = ""; error = ""; messages.add(AiMessage(true, request)); busy = true
        job = scope.launch {
            try { messages.add(AiMessage(false, AiClient.reply(AiProvider.OPENROUTER, MODEL, apiKey, contextMessages))) }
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
                TextButton(onClick = { keyDialog = true }) { Text("Khóa") }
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
                    else { Text("✦  XOYO AI", color = ink.copy(alpha = .65f), style = MaterialTheme.typography.labelSmall); Text(message.text, color = ink, lineHeight = 22.sp) }
                }
                if (busy) Text("✦  Đang chờ phản hồi…", color = ink.copy(alpha = .65f))
                if (error.isNotEmpty()) Text(error, color = Color(0xFFFFB4AB))
            }
            Column(Modifier.fillMaxWidth().border(1.dp, ink.copy(alpha = .15f), RoundedCornerShape(24.dp)).background(panel, RoundedCornerShape(24.dp)).padding(16.dp)) {
                Box(Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                    if (draft.isEmpty()) Text("Hỏi XOYO AI…", color = ink.copy(alpha = .45f))
                    BasicTextField(value = draft, onValueChange = { if (it.length <= 8000) draft = it }, modifier = Modifier.fillMaxWidth(),
                        enabled = !busy, maxLines = 4, textStyle = MaterialTheme.typography.bodyLarge.copy(color = ink), cursorBrush = SolidColor(ink))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("✦  Trợ lý", color = ink.copy(alpha = .6f), style = MaterialTheme.typography.labelSmall)
                    if (busy) TextButton(onClick = { job?.cancel() }) { Text("Dừng") }
                    else FilledIconButton(onClick = { send() }, enabled = draft.isNotBlank()) {
                        Icon(painterResource(R.drawable.ic_arrow_upward), contentDescription = "Gửi")
                    }
                }
            }
            Text("Chat gửi tới OpenRouter · Hội thoại chỉ lưu tạm.", color = ink.copy(alpha = .5f), style = MaterialTheme.typography.labelSmall)
        }
    }
    if (keyDialog) AlertDialog(onDismissRequest = { keyInput = ""; keyDialog = false }, title = { Text("Khóa OpenRouter") },
        text = { Column {
            Text("Nhập khóa riêng. Khóa được mã hóa trên thiết bị, không đi kèm APK. Model: $MODEL.")
            OutlinedTextField(value = keyInput, onValueChange = { keyInput = it }, label = { Text("API key") },
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), singleLine = true)
        } },
        confirmButton = { TextButton(onClick = {
            try { store.saveKey(AiProvider.OPENROUTER, keyInput.trim()); keyInput = ""; keyDialog = false; error = "Đã lưu khóa." }
            catch (_: Exception) { error = "Không thể lưu khóa."; keyInput = ""; keyDialog = false }
        }, enabled = keyInput.isNotBlank()) { Text("Lưu") } },
        dismissButton = { Row {
            TextButton(onClick = { store.deleteKey(AiProvider.OPENROUTER); keyInput = ""; keyDialog = false }) { Text("Xóa khóa") }
            TextButton(onClick = { keyInput = ""; keyDialog = false }) { Text("Hủy") }
        } })
    if (consentDialog) AlertDialog(onDismissRequest = { consentDialog = false }, title = { Text("Cho phép chat qua OpenRouter?") },
        text = { Text("Các tin nhắn bạn gửi và lịch sử phiên chat sẽ được gửi tới OpenRouter và nhà cung cấp model, có thể phát sinh phí. Không nhập khóa, mật khẩu hoặc log nhạy cảm. Launcher không tự gửi dữ liệu game. Đồng ý một lần để gửi các tin chat sau bằng nút Gửi.") },
        confirmButton = { TextButton(onClick = { store.chatConsent = true; consentDialog = false; send() }) { Text("Đồng ý") } },
        dismissButton = { TextButton(onClick = { consentDialog = false }) { Text("Hủy") } })
}
