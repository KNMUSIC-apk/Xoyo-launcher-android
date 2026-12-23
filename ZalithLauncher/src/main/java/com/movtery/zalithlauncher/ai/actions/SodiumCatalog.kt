/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

import com.google.gson.Gson
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformReleaseType
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.MODRINTH_API
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models.ModrinthVersion
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.models.getPrimary
import com.movtery.zalithlauncher.utils.network.httpGetJson
import io.ktor.http.Parameters

/** User-initiated Modrinth metadata lookup; no model-provided URL and no file download. */
object SodiumCatalog {
    suspend fun find(gameVersion: String, loader: String): SodiumCandidate? {
        require(gameVersion.matches(Regex("[0-9A-Za-z._-]{1,64}")))
        require(loader == "fabric" || loader == "neoforge")
        val params = Parameters.build {
            append("game_versions", Gson().toJson(listOf(gameVersion)))
            append("loaders", Gson().toJson(listOf(loader)))
            append("include_changelog", "false")
        }
        val versions: List<ModrinthVersion> = httpGetJson("$MODRINTH_API/project/sodium/version", parameters = params)
        return SodiumPreview.select(gameVersion, loader, versions.mapNotNull { v ->
            val file = v.files.getPrimary() ?: return@mapNotNull null
            SodiumCandidate(
                id = v.id, name = v.versionNumber, gameVersions = v.gameVersions.toList(),
                loaders = v.loaders.toList(), status = v.status,
                release = v.versionType == PlatformReleaseType.RELEASE, published = v.datePublished,
                fileName = file.fileName, fileSize = file.size, sha512 = file.hashes.sha512,
                dependencies = v.dependencies.map { "${it.dependencyType.name}: ${it.projectId ?: "?"} / ${it.versionId ?: "?"}" }
            )
        })
    }
}
