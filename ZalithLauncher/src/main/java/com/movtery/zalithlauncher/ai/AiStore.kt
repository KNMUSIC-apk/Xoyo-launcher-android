/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class AiProvider { GEMINI, OPENROUTER }

/** Keys are encrypted using a non-exportable Android Keystore key; ciphertext is excluded from backup. */
class AiStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("xoyo_ai_secrets", Context.MODE_PRIVATE)
    var chatConsent: Boolean
        get() = prefs.getBoolean("chat_consent_openrouter", false)
        set(value) { prefs.edit().putBoolean("chat_consent_openrouter", value).apply() }
    var provider: AiProvider
        get() = runCatching { AiProvider.valueOf(prefs.getString("provider", "GEMINI")!!) }.getOrDefault(AiProvider.GEMINI)
        set(value) { prefs.edit().putString("provider", value.name).apply() }

    fun model(provider: AiProvider): String = prefs.getString("model_${provider.name}", null)
        ?: if (provider == AiProvider.GEMINI) "gemini-2.5-flash" else "openai/gpt-4o-mini"
    fun setModel(provider: AiProvider, value: String) { prefs.edit().putString("model_${provider.name}", value).apply() }
    fun hasKey(provider: AiProvider): Boolean = prefs.contains("key_${provider.name}")
    fun deleteKey(provider: AiProvider) { prefs.edit().remove("key_${provider.name}").apply() }

    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("xoyo_ai_key_v1", null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("xoyo_ai_key_v1", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    fun saveKey(provider: AiProvider, value: String) {
        require(value.isNotBlank() && value.length <= 4096)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secret()) }
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        prefs.edit().putString("key_${provider.name}", Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)).commit().also { check(it) }
    }

    fun readKey(provider: AiProvider): String? {
        val stored = prefs.getString("key_${provider.name}", null) ?: return null
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        require(bytes.size > 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        }
        return cipher.doFinal(bytes.copyOfRange(12, bytes.size)).toString(Charsets.UTF_8)
    }
}
