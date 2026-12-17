/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.crashlogs.diagnostics

/** Best-effort only: the user must review the exact text before allowing upload. */
object CrashLogPrivacy {
    private val assignments = Regex("""(?i)((?:--?|\b)(?:access[_-]?token|refresh[_-]?token|client[_-]?token|authorization|password|passwd|api[_-]?key|secret)["']?\s*(?:[:=]\s*|\s+))["']?[^\s,;"']+""")
    private val bearer = Regex("(?i)\\bBearer\\s+[^\\s,;\\\"']+")
    private val openRouterKey = Regex("\\bsk-or-v1-[A-Za-z0-9_-]+")
    private val emails = Regex("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b")
    private val ipv4 = Regex("\\b(?:[0-9]{1,3}\\.){3}[0-9]{1,3}(?::[0-9]{1,5})?\\b")

    fun redact(text: String): String = text
        .replace(bearer, "Bearer [ẩn]")
        .replace(openRouterKey, "[ẩn khóa]")
        .replace(assignments) { match -> match.groupValues[1] + "[ẩn]" }
        .replace(emails, "[ẩn email]")
        .replace(ipv4, "[ẩn IP]")
}
