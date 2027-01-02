/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

/** Read-only metadata, never an authorization to download or write files. */
data class SodiumCandidate(
    val id: String,
    val name: String,
    val gameVersions: List<String>,
    val loaders: List<String>,
    val status: String,
    val release: Boolean,
    val published: String,
    val fileName: String,
    val fileSize: Long,
    val sha512: String,
    val dependencies: List<String>
)

object SodiumPreview {
    /** Stable versions only; rejects absent checksum/invalid size rather than guessing. */
    fun select(gameVersion: String, loader: String, candidates: List<SodiumCandidate>): SodiumCandidate? {
        if (gameVersion.isBlank() || loader !in setOf("fabric", "neoforge")) return null
        return candidates.asSequence().filter {
            it.status == "listed" && it.release && gameVersion in it.gameVersions && loader in it.loaders &&
                it.id.isNotBlank() && it.fileName.isNotBlank() && it.fileSize > 0 &&
                it.sha512.matches(Regex("[0-9a-fA-F]{128}"))
        }.maxByOrNull { it.published }
    }
}
