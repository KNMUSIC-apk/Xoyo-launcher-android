/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

/** Untrusted catalog data. This preview is not an installation authorization. */
data class ModrinthDependency(val kind: String, val projectId: String?, val versionId: String?, val fileName: String?)
data class ModrinthPlanCandidate(
    val projectId: String,
    val versionId: String,
    val versionName: String,
    val gameVersions: List<String>,
    val loaders: List<String>,
    val status: String,
    val stable: Boolean,
    val published: String,
    val fileName: String,
    val size: Long,
    val sha512: String,
    val dependencies: List<ModrinthDependency>,
    val downloadUrl: String = ""
)

object ModrinthPlanning {
    private val id = Regex("[A-Za-z0-9]{8}")
    private val hash = Regex("[0-9a-fA-F]{128}")
    fun validId(value: String) = id.matches(value)
    fun validQuery(query: String) = query.isNotBlank() && query.length <= 100 && query.none { it.isISOControl() }
    fun select(project: String, game: String, loader: String, candidates: List<ModrinthPlanCandidate>): ModrinthPlanCandidate? {
        if (!validId(project) || game.isBlank() || loader !in setOf("fabric", "quilt", "forge", "neoforge")) return null
        return candidates.asSequence().filter {
            it.projectId == project && validId(it.versionId) && it.status == "listed" && it.stable &&
                game in it.gameVersions && loader in it.loaders &&
                it.size in 1..(512L * 1024 * 1024) && hash.matches(it.sha512) &&
                it.fileName.length in 1..200 && it.fileName.endsWith(".jar", ignoreCase = true) &&
                it.fileName.none { c -> c == '/' || c == '\\' || c.isISOControl() } && it.fileName != "." && it.fileName != ".."
        }.maxByOrNull { it.published }
    }
}
