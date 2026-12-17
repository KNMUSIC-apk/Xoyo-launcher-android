/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** Download to app-private staging only, never into the game's mod folder. */
internal object ModrinthVerifiedDownload {
    /** Catalog URLs are untrusted. Bind the CDN path to exactly the approved file. */
    fun validatedUrl(item: ModrinthPlanCandidate): URL? {
        if (!ModrinthPlanning.validId(item.projectId) || !ModrinthPlanning.validId(item.versionId)) return null
        val name = item.fileName
        if (name.length !in 1..200 || !name.endsWith(".jar", ignoreCase = true) ||
            name.any { it == '/' || it == '\\' || it.isISOControl() }) return null
        return try {
            val uri = URI(item.downloadUrl)
            if (!uri.scheme.equals("https", ignoreCase = true) || uri.host != "cdn.modrinth.com" ||
                uri.port != -1 || uri.userInfo != null || uri.rawQuery != null || uri.rawFragment != null ||
                uri.path != "/data/${item.projectId}/versions/${item.versionId}/$name") null
            else uri.toURL()
        } catch (_: Exception) { null }
    }

    /** Caller must explicitly authorize the approved plan and run this on an IO dispatcher. */
    fun download(
        item: ModrinthPlanCandidate,
        stagingDir: File,
        checkCancelled: () -> Unit,
        openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    ): File {
        val url = validatedUrl(item) ?: throw IllegalArgumentException("Untrusted Modrinth download URL")
        checkCancelled()
        val connection = openConnection(url)
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept-Encoding", "identity")
            connection.setRequestProperty("User-Agent", "XOYO-Launcher/1.0 (Modrinth mod download)")
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw java.io.IOException("Download failed: HTTP $status")
            val length = connection.contentLengthLong
            if (length >= 0 && length != item.size) throw java.io.IOException("Content length does not match plan")
            return VerifiedModStager.stage(stagingDir, item.size, item.sha512, { connection.inputStream }, checkCancelled)
        } finally {
            connection.disconnect()
        }
    }
}
