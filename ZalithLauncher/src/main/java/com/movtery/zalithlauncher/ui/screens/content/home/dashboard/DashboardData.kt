/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.home.dashboard

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.movtery.zalithlauncher.utils.network.fetchStringFromUrls
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** Bản phát hành chính thức mới nhất của Mojang. */
data class DashVersion(
    val id: String,
    val releaseTimeMs: Long,
)

/**
 * Dự án Modrinth. [downloads] là số thật do API trả về, null nếu API không trả về.
 */
data class DashMod(
    val slug: String,
    val title: String,
    val description: String,
    val downloads: Long?,
    val iconUrl: String?,
    val pageUrl: String,
)

/** Một mục trong bảng tin chính thức của launcher Minecraft. */
data class DashNews(
    val title: String,
    val dateMs: Long,
    val imageUrl: String?,
    val link: String?,
)

/**
 * Dữ liệu thật cho trang tổng quan, lấy từ API công khai.
 * Kết quả được giữ trong bộ nhớ 10 phút để không gọi lại mạng khi chuyển trang.
 */
object DashboardRepo {

    private const val MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    private const val MODRINTH_API = "https://api.modrinth.com/v2"
    private const val NEWS_URL = "https://launchercontent.mojang.com/news.json"
    private const val CACHE_MS = 10 * 60 * 1000L

    /** Bốn mod hiệu năng quen thuộc; thông tin lấy thật từ Modrinth. */
    private val featuredSlugs = listOf("sodium", "lithium", "iris", "ferrite-core")

    private val gson = Gson()

    private var versionCache: DashVersion? = null
    private var versionStamp = 0L
    private var modsCache: List<DashMod> = emptyList()
    private var modsStamp = 0L
    private var newsCache: List<DashNews> = emptyList()
    private var newsStamp = 0L

    /** Phiên bản chính thức mới nhất, null khi không có mạng. */
    suspend fun latestVersion(): DashVersion? {
        val cached = versionCache
        if (cached != null && isFresh(versionStamp)) return cached
        val result = runCatching {
            val body = fetchStringFromUrls(listOf(MANIFEST_URL))
            parseLatestVersion(body)
        }.getOrNull() ?: return cached
        versionCache = result
        versionStamp = System.currentTimeMillis()
        return result
    }

    /** Danh sách mod nổi bật, đúng thứ tự trong [featuredSlugs]. */
    suspend fun featuredMods(): List<DashMod> {
        if (modsCache.isNotEmpty() && isFresh(modsStamp)) return modsCache
        val ids = featuredSlugs.joinToString("\",\"", prefix = "[\"", postfix = "\"]")
        val result = runCatching {
            val body = fetchStringFromUrls(
                listOf("$MODRINTH_API/projects?ids=${encode(ids)}")
            )
            parseMods(body)
        }.getOrNull() ?: return modsCache
        modsCache = result
        modsStamp = System.currentTimeMillis()
        return result
    }

    /** Tin tức mới nhất từ launchercontent.mojang.com, tối đa 3 mục. */
    suspend fun news(): List<DashNews> {
        if (newsCache.isNotEmpty() && isFresh(newsStamp)) return newsCache
        val result = runCatching {
            val body = fetchStringFromUrls(listOf(NEWS_URL))
            parseNews(body)
        }.getOrNull() ?: return newsCache
        newsCache = result
        newsStamp = System.currentTimeMillis()
        return result
    }

    private fun isFresh(stamp: Long): Boolean =
        stamp > 0L && System.currentTimeMillis() - stamp < CACHE_MS

    private fun parseLatestVersion(body: String): DashVersion? {
        val root = gson.fromJson(body, JsonObject::class.java) ?: return null
        val latestId = root.getAsJsonObject("latest")?.get("release")?.asString ?: return null
        val versions = root.getAsJsonArray("versions") ?: return null
        var releaseTime = 0L
        for (index in 0 until versions.size()) {
            val item = versions[index].asJsonObject
            val id = item.get("id")?.asString ?: continue
            if (id != latestId) continue
            releaseTime = runCatching {
                OffsetDateTime.parse(item.get("releaseTime").asString).toInstant().toEpochMilli()
            }.getOrDefault(0L)
            break
        }
        return DashVersion(id = latestId, releaseTimeMs = releaseTime)
    }

    private fun parseMods(body: String): List<DashMod> {
        val array = gson.fromJson(body, com.google.gson.JsonArray::class.java) ?: return emptyList()
        val parsed = ArrayList<DashMod>(array.size())
        for (index in 0 until array.size()) {
            val item = array[index].asJsonObject
            val slug = item.get("slug")?.asString ?: continue
            val type = item.get("project_type")?.asString?.ifBlank { "mod" } ?: "mod"
            parsed.add(
                DashMod(
                    slug = slug,
                    title = item.get("title")?.asString.orEmpty(),
                    description = item.get("description")?.asString.orEmpty(),
                    downloads = item.get("downloads")?.takeIf { !it.isJsonNull }?.asLong,
                    iconUrl = item.get("icon_url")?.asString?.ifBlank { null },
                    pageUrl = "https://modrinth.com/$type/$slug",
                )
            )
        }
        // API không giữ thứ tự đầu vào: sắp lại theo danh sách nổi bật
        return parsed.sortedBy { mod -> featuredSlugs.indexOf(mod.slug).let { if (it < 0) Int.MAX_VALUE else it } }
    }

    private fun parseNews(body: String): List<DashNews> {
        val root = gson.fromJson(body, JsonObject::class.java) ?: return emptyList()
        val entries = root.getAsJsonArray("entries") ?: return emptyList()
        val out = ArrayList<DashNews>(3)
        for (index in 0 until minOf(entries.size(), 3)) {
            val item = entries[index].asJsonObject
            val imagePath = item.getAsJsonObject("newsPageImage")?.get("url")?.asString.orEmpty()
                .ifBlank { item.getAsJsonObject("playPageImage")?.get("url")?.asString.orEmpty() }
            val date = item.get("date")?.asString.orEmpty()
            out.add(
                DashNews(
                    title = item.get("title")?.asString.orEmpty(),
                    dateMs = parseDay(date),
                    imageUrl = imagePath.takeIf { it.isNotBlank() }
                        ?.let { "https://launchercontent.mojang.com$it" },
                    link = item.get("readMoreLink")?.asString?.ifBlank { null },
                )
            )
        }
        return out
    }

    private fun parseDay(value: String): Long = runCatching {
        LocalDate.parse(value).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }.getOrDefault(0L)

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(millis))
    }

    /** Số lượt tải rút gọn: 261.5M, 149.5M, 1.2K. */
    fun compactCount(value: Long): String = when {
        value >= 1_000_000_000L -> trim(value / 1_000_000_000.0) + "B"
        value >= 1_000_000L -> trim(value / 1_000_000.0) + "M"
        value >= 1_000L -> trim(value / 1_000.0) + "K"
        else -> value.toString()
    }

    private fun trim(value: Double): String {
        val rounded = Math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }
}
