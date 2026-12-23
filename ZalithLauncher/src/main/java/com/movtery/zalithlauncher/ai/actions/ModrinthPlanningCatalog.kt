/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

import com.google.gson.Gson
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformReleaseType
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.MODRINTH_API
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.ModrinthSearchResult
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models.ModrinthVersion
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models.getPrimary
import com.movtery.zalithlauncher.utils.network.httpGetJson
import io.ktor.http.Parameters

data class ModrinthSearchHit(val id: String, val title: String, val author: String, val description: String)

/** Explicit user-initiated metadata queries to the fixed official API; no download or file writes. */
object ModrinthPlanningCatalog {
    suspend fun search(query: String): List<ModrinthSearchHit> {
        require(ModrinthPlanning.validQuery(query))
        val result: ModrinthSearchResult = httpGetJson("$MODRINTH_API/search", parameters = Parameters.build {
            append("query", query.trim())
            append("limit", "10")
            append("facets", Gson().toJson(listOf(listOf("project_type:mod"))))
        })
        return result.hits.filter { it.projectType == "mod" && ModrinthPlanning.validId(it.projectId) }.take(10).map {
            ModrinthSearchHit(it.projectId, safe(it.title ?: it.projectId, 100), safe(it.author, 80), safe(it.description ?: "", 200))
        }
    }

    suspend fun inspect(projectId: String, game: String, loader: String): ModrinthPlanCandidate? {
        require(ModrinthPlanning.validId(projectId))
        require(game.matches(Regex("[0-9A-Za-z._-]{1,64}")))
        require(loader in setOf("fabric", "quilt", "forge", "neoforge"))
        val versions: List<ModrinthVersion> = httpGetJson("$MODRINTH_API/project/$projectId/version", parameters = Parameters.build {
            append("game_versions", Gson().toJson(listOf(game)))
            append("loaders", Gson().toJson(listOf(loader)))
            append("include_changelog", "false")
        })
        return ModrinthPlanning.select(projectId, game, loader, versions.mapNotNull(::candidate))
    }

    suspend fun inspectVersion(versionId: String, game: String, loader: String): ModrinthPlanCandidate? {
        require(ModrinthPlanning.validId(versionId))
        val version: ModrinthVersion = httpGetJson("$MODRINTH_API/version/$versionId")
        if (version.id != versionId) return null
        val item = candidate(version) ?: return null
        return ModrinthPlanning.select(item.projectId, game, loader, listOf(item))
    }

    private fun candidate(v: ModrinthVersion): ModrinthPlanCandidate? {
        if (v.dependencies.size > 50) return null
        val file = v.files.getPrimary() ?: return null
        return ModrinthPlanCandidate(v.projectId, v.id, safe(v.versionNumber, 100), v.gameVersions.toList(), v.loaders.toList(),
            v.status, v.versionType == PlatformReleaseType.RELEASE, v.datePublished, file.fileName, file.size, file.hashes.sha512,
            v.dependencies.map { ModrinthDependency(it.dependencyType.name, it.projectId?.let { s -> safe(s, 80) }, it.versionId?.let { s -> safe(s, 80) }, it.fileName?.let { s -> safe(s, 120) }) }, file.url)
    }

    private fun safe(text: String, limit: Int) = text.replace(Regex("[\\p{Cntrl}\\p{Zl}\\p{Zp}]"), " ").take(limit)
}
