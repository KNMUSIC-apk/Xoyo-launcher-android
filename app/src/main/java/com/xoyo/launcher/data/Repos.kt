package com.xoyo.launcher.data

import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Một phiên bản Minecraft do Mojang công bố. */
data class McVersion(
    val id: String,
    val type: String,
    val releaseTime: Long,
)

/** Dữ liệu từ version manifest chính thức của Mojang. */
data class McManifest(
    val latestRelease: String,
    val latestSnapshot: String,
    val versions: List<McVersion>,
) {
    fun version(id: String): McVersion? = versions.firstOrNull { it.id == id }
}

/** Dự án trên Modrinth. [downloads] là số thật từ API, null nếu API không trả về. */
data class ModProject(
    val slug: String,
    val title: String,
    val description: String,
    val downloads: Long?,
    val iconUrl: String?,
    val pageUrl: String,
)

/** Một tin trong feed tin tức chính thức của launcher Minecraft. */
data class NewsItem(
    val title: String,
    val date: Long,
    val imageUrl: String?,
    val link: String?,
)

object MinecraftRepo {

    private const val MANIFEST_URL = "https://launchermeta.mojang.com/mc/game/version_manifest_v2.json"
    private const val KEY = "mc_manifest_v2"

    fun load(onResult: (McManifest?, Throwable?) -> Unit) =
        Http.load(KEY, MANIFEST_URL, parse = ::parse, onResult = onResult)

    fun refresh(onResult: (McManifest?, Throwable?) -> Unit) {
        Http.invalidate(KEY)
        load(onResult)
    }

    private fun parse(body: String): McManifest {
        val json = JSONObject(body)
        val latest = json.getJSONObject("latest")
        val versionsJson = json.getJSONArray("versions")
        val versions = ArrayList<McVersion>(versionsJson.length())
        for (index in 0 until versionsJson.length()) {
            val item = versionsJson.getJSONObject(index)
            versions.add(
                McVersion(
                    id = item.optString("id"),
                    type = item.optString("type"),
                    releaseTime = parseInstant(item.optString("releaseTime")),
                )
            )
        }
        return McManifest(
            latestRelease = latest.optString("release"),
            latestSnapshot = latest.optString("snapshot"),
            versions = versions,
        )
    }

    private fun parseInstant(value: String): Long = try {
        OffsetDateTime.parse(value).toInstant().toEpochMilli()
    } catch (e: Exception) {
        0L
    }

    /** Ngày phát hành theo giờ địa phương, dạng dd/MM/yyyy. */
    fun formatDate(millis: Long): String {
        if (millis <= 0L) return ""
        return DateTimeFormatter.ofPattern("dd/MM/yyyy")
            .format(java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
    }
}

object ModrinthRepo {

    private const val BASE = "https://api.modrinth.com/v2"

    /** Bốn mod hiệu năng được nêu trong thiết kế; thông tin lấy thật từ Modrinth. */
    val featuredSlugs = listOf("sodium", "lithium", "iris", "ferrite-core")

    fun featured(onResult: (List<ModProject>?, Throwable?) -> Unit) {
        val ids = featuredSlugs.joinToString("\",\"", prefix = "[\"", postfix = "\"]")
        Http.load(
            key = "modrinth_featured",
            url = "$BASE/projects?ids=${encode(ids)}",
            parse = ::parseProjects,
            onResult = onResult,
        )
    }

    fun browse(
        projectType: String,
        query: String,
        onResult: (List<ModProject>?, Throwable?) -> Unit,
    ) {
        val facets = encode("[[\"project_type:$projectType\"]]")
        val queryPart = if (query.isBlank()) "" else "&query=${encode(query)}"
        Http.load(
            key = "modrinth_${projectType}_${query.trim().lowercase()}",
            url = "$BASE/search?limit=18&index=downloads&facets=$facets$queryPart",
            parse = ::parseSearch,
            onResult = onResult,
        )
    }

    private fun parseProjects(body: String): List<ModProject> {
        val array = org.json.JSONArray(body)
        val out = ArrayList<ModProject>(array.length())
        for (index in 0 until array.length()) {
            out.add(projectOf(array.getJSONObject(index)))
        }
        return out
    }

    private fun parseSearch(body: String): List<ModProject> {
        val hits = JSONObject(body).optJSONArray("hits") ?: return emptyList()
        val out = ArrayList<ModProject>(hits.length())
        for (index in 0 until hits.length()) {
            out.add(projectOf(hits.getJSONObject(index)))
        }
        return out
    }

    private fun projectOf(json: JSONObject): ModProject {
        val type = json.optString("project_type").ifBlank { "mod" }
        val slug = json.optString("slug")
        return ModProject(
            slug = slug,
            title = json.optString("title"),
            description = json.optString("description"),
            downloads = if (json.has("downloads")) json.optLong("downloads") else null,
            iconUrl = json.optString("icon_url").ifBlank { null },
            pageUrl = "https://modrinth.com/$type/$slug",
        )
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}

object NewsRepo {

    private const val NEWS_URL = "https://launchercontent.mojang.com/news.json"

    fun load(onResult: (List<NewsItem>?, Throwable?) -> Unit) =
        Http.load("mojang_news", NEWS_URL, parse = ::parse, onResult = onResult)

    private fun parse(body: String): List<NewsItem> {
        val entries = JSONObject(body).optJSONArray("entries") ?: return emptyList()
        val out = ArrayList<NewsItem>(4)
        for (index in 0 until minOf(entries.length(), 4)) {
            val item = entries.getJSONObject(index)
            val imagePath = item.optJSONObject("newsPageImage")?.optString("url").orEmpty()
                .ifBlank { item.optJSONObject("playPageImage")?.optString("url").orEmpty() }
            out.add(
                NewsItem(
                    title = item.optString("title"),
                    date = parseDate(item.optString("date")),
                    imageUrl = if (imagePath.isBlank()) null else "https://launchercontent.mojang.com$imagePath",
                    link = item.optString("readMoreLink").ifBlank { null },
                )
            )
        }
        return out
    }

    private fun parseDate(value: String): Long = try {
        LocalDate.parse(value)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    } catch (e: Exception) {
        0L
    }
}

/** Định dạng số liệu thật từ API cho giao diện. */
object Fmt {

    fun compactCount(value: Long): String = when {
        value >= 1_000_000_000L -> trim(value / 100_000_000.0 / 10.0) + "B"
        value >= 1_000_000L -> trim(value / 1_000_000.0) + "M"
        value >= 1_000L -> trim(value / 1_000.0) + "K"
        else -> value.toString()
    }

    private fun trim(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }

    fun date(millis: Long): String {
        if (millis <= 0L) return ""
        return DateTimeFormatter.ofPattern("dd/MM/yyyy")
            .format(java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
    }
}
