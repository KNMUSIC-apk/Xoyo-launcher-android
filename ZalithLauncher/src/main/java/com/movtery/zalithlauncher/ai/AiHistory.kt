/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID

data class AiConversation(val id: String, val updatedAt: Long, val messages: List<AiMessage>) {
    val title: String get() = messages.firstOrNull { it.user }?.text?.replace('\n', ' ')?.take(70) ?: "Chat"
}

/** Private local storage, not included in Android backup. Never stores provider keys. */
class AiHistory(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("xoyo_ai_history", Context.MODE_PRIVATE)
    private val gson = Gson()
    fun load(): List<AiConversation> = runCatching {
        val type = object : TypeToken<List<AiConversation>>() {}.type
        val json = prefs.getString("conversations", "[]") ?: "[]"
        if (json.length > 600_000) return emptyList()
        (gson.fromJson<List<AiConversation>>(json, type) ?: emptyList()).take(20)
            .filter { it.id.isNotBlank() && it.messages.size <= 100 && it.messages.sumOf { m -> m.text.length } <= 24_000 }
    }.getOrDefault(emptyList())
    fun newId(): String = UUID.randomUUID().toString()
    fun save(id: String, messages: List<AiMessage>): Boolean {
        if (messages.isEmpty() || messages.size > 100 || messages.sumOf { it.text.length } > 24_000) return false
        val entry = AiConversation(id, System.currentTimeMillis(), messages.toList())
        return prefs.edit().putString("conversations", gson.toJson((listOf(entry) + load().filter { it.id != id }).take(20))).commit()
    }
    fun delete(id: String): Boolean = prefs.edit().putString("conversations", gson.toJson(load().filter { it.id != id })).commit()
}
