/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

/** Conservative local routing: this is not a model instruction or permission to write files. */
object ModInstallIntent {
    sealed interface Result {
        data class Search(val query: String) : Result
        data object AskName : Result
        data object NotInstall : Result
    }

    private val question = Regex("^(?:cho (?:mình|tôi) biết |giải thích )?(?:tại sao|vì sao|làm sao|làm thế nào|cách|hướng dẫn|how (?:do|can|to)|why|what)\\b", RegexOption.IGNORE_CASE)
    private val request = Regex("^(?:(?:hãy|xin|nhờ|bạn|giúp mình|giúp tôi)\\s+)*(?:cài(?:\\s+đặt)?|tải|install|download)(?:\\s+|$)(?:mod(?:\\s+|$))?(.*)$", RegexOption.IGNORE_CASE)
    private val trailing = Regex("\\s+(?:(?:cho|giúp)\\s+(?:mình|tôi|tớ|me)|for me|please|nhé|đi)[\\s.!]*$", RegexOption.IGNORE_CASE)
    private val emptyWords = setOf("mod", "cho tôi", "cho mình", "giúp tôi", "giúp mình", "nhé", "đi", "please", "a mod")

    fun parse(text: String): Result {
        val normalized = text.trim().replace(Regex("\\s+"), " ")
        if (normalized.length > 150 || question.containsMatchIn(normalized)) return Result.NotInstall
        val match = request.matchEntire(normalized) ?: return Result.NotInstall
        var query = match.groupValues[1].trim().trimEnd('.', '!', '?').trim()
        query = trailing.replace(query, "").trim()
        if (query.isBlank() || query.lowercase() in emptyWords) return Result.AskName
        if (!ModrinthPlanning.validQuery(query)) return Result.NotInstall
        return Result.Search(query)
    }
}
