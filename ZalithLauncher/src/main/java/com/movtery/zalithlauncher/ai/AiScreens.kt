/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

@Composable
fun AiSettingsScreen() {
    val context = LocalContext.current
    val store = remember(context) { AiStore(context) }
    var provider by remember { mutableStateOf(store.provider) }
    var model by remember(provider) { mutableStateOf(store.model(provider)) }
    var key by remember(provider) { mutableStateOf("") }
    var hasKey by remember(provider) { mutableStateOf(store.hasKey(provider)) }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Cài đặt AI", style = MaterialTheme.typography.headlineSmall)
        Text("Chọn dịch vụ và nhập khóa riêng. Không chia sẻ khóa trong hội thoại. Khóa được mã hóa bằng Android Keystore và không sao lưu cùng ứng dụng.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AiProvider.entries.forEach { option ->
                FilterChip(selected = provider == option, onClick = { provider = option; store.provider = option; message = "" },
                    label = { Text(if (option == AiProvider.GEMINI) "Gemini" else "OpenRouter") })
            }
        }
        OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text(if (hasKey) "Khóa mới (đã lưu khóa)" else "Dán API key") },
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                try {
                    require(model.matches(Regex(if (provider == AiProvider.GEMINI) "[A-Za-z0-9._-]{1,100}" else "[A-Za-z0-9._:/-]{1,100}")))
                    if (key.isNotBlank()) store.saveKey(provider, key.trim())
                    store.setModel(provider, model.trim()); key = ""; hasKey = store.hasKey(provider); message = "Đã lưu cài đặt."
                } catch (_: Exception) { message = "Không thể lưu. Kiểm tra model, khóa hoặc Android Keystore." }
            }) { Text("Lưu") }
            OutlinedButton(onClick = { store.deleteKey(provider); key = ""; hasKey = false; message = "Đã xóa khóa." }) { Text("Xóa khóa") }
        }
        Text(message)
        Text("Gửi tin nhắn có thể phát sinh phí. OpenRouter chuyển dữ liệu tới nhà cung cấp model đã chọn. Không tự gửi log, tài khoản hoặc dữ liệu game.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun AiChatScreen() {
    val context = LocalContext.current
    val store = remember(context) { AiStore(context) }
    val scope = rememberCoroutineScope()
    val messages = remember { mutableStateListOf<AiMessage>() }
    var draft by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    LaunchedEffect(messages.size, busy) { scroll.animateScrollTo(scroll.maxValue) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }
    val currentProvider = store.provider
    Column(Modifier.fillMaxSize().background(Color(0xFF06000A)).padding(horizontal = 18.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().widthIn(max = 760.dp).weight(1f)) {
            Text("✦  XOYO AI", color = ink, style = MaterialTheme.typography.titleLarge)
            Text("Trợ lý Minecraft · ${if (currentProvider == AiProvider.GEMINI) "Gemini" else "OpenRouter"}", color = ink.copy(alpha = .6f), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (messages.isEmpty()) {
                    Spacer(Modifier.height(30.dp))
                    Text("Bạn cần hỗ trợ gì?", color = ink, style = MaterialTheme.typography.headlineSmall)
                    Text("Hỏi về Minecraft, mod hoặc lỗi bạn tự cung cấp. AI chưa có quyền đọc hay thay đổi launcher.", color = ink.copy(alpha = .65f))
                }
                messages.forEach { message ->
                    if (message.user) {
                        Box(Modifier.align(Alignment.End).widthIn(max = 540.dp).background(panel, RoundedCornerShape(18.dp)).padding(14.dp)) { Text(message.text, color = ink) }
                    } else {
                        Text("✦  XOYO AI", color = ink.copy(alpha = .65f), style = MaterialTheme.typography.labelSmall)
                        Text(message.text, color = ink, lineHeight = 22.sp)
                    }
                }
                if (busy) Text("✦  Đang chờ phản hồi…", color = ink.copy(alpha = .65f))
                if (error.isNotEmpty()) Text(error, color = Color(0xFFFFB4AB))
            }
            Column(Modifier.fillMaxWidth().border(1.dp, ink.copy(alpha = .15f), RoundedCornerShape(24.dp)).background(panel, RoundedCornerShape(24.dp)).padding(12.dp)) {
                OutlinedTextField(value = draft, onValueChange = { if (it.length <= 8000) draft = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Hỏi XOYO AI…") }, maxLines = 4, enabled = !busy)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Chỉ tư vấn · Không tự sửa", color = ink.copy(alpha = .6f), style = MaterialTheme.typography.labelSmall)
                    if (busy) TextButton(onClick = { job?.cancel() }) { Text("Dừng") }
                    else IconButton(onClick = { pending = draft.trim() }, enabled = draft.isNotBlank()) {
                        Icon(painterResource(R.drawable.ic_arrow_upward), contentDescription = "Gửi", tint = ink)
                    }
                }
            }
            Text("Hội thoại chỉ lưu tạm trong màn hình này.", color = ink.copy(alpha = .5f), style = MaterialTheme.typography.labelSmall)
        }
    }
    pending?.let { request ->
        val provider = store.provider
        val model = store.model(provider)
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("Xác nhận gửi tới AI") },
            text = { Text("Gửi câu hỏi và các tin nhắn trước trong phiên này tới ${if (provider == AiProvider.GEMINI) "Google Gemini" else "OpenRouter và nhà cung cấp model"} ($model). Nội dung có thể được xử lý theo chính sách của dịch vụ và phát sinh phí. Không gửi mật khẩu, API key hay log nhạy cảm. Không có dữ liệu game nào được tự động đính kèm.") },
            confirmButton = { TextButton(onClick = {
                pending = null
                val apiKey = try { store.readKey(provider) } catch (_: Exception) { null }
                if (apiKey == null) { error = "Chưa có khóa hợp lệ. Hãy vào Cài đặt → AI." }
                else {
                    val contextMessages = messages.toList() + AiMessage(true, request)
                    if (contextMessages.sumOf { it.text.length } > 24000) { error = "Hội thoại quá dài. Hãy mở lại màn hình để bắt đầu phiên mới." }
                    else {
                        draft = ""; error = ""; messages.add(AiMessage(true, request)); busy = true
                        job = scope.launch {
                            try { messages.add(AiMessage(false, AiClient.reply(provider, model, apiKey, contextMessages))) }
                            catch (_: CancellationException) { messages.removeAt(messages.lastIndex); draft = request; error = "Đã dừng yêu cầu." }
                            catch (_: Exception) { messages.removeAt(messages.lastIndex); draft = request; error = "Không nhận được phản hồi. Kiểm tra khóa, model, mạng và hạn mức." }
                            finally { busy = false }
                        }
                    }
                }
            }) { Text("Đồng ý gửi") } }, dismissButton = { TextButton(onClick = { pending = null }) { Text("Hủy") } })
    }
}
