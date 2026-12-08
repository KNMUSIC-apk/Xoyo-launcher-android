/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.game.home

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.movtery.zalithlauncher.game.download.addon.platform.modrinth.MODRINTH_API
import com.movtery.zalithlauncher.utils.network.fetchStringFromUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Một tin từ trang tin tức chính thức của Minecraft (launcher feed của Mojang). */
data class HomeNewsItem(
    val title: String,
    /** Ngày dạng yyyy-MM-dd, rỗng nếu feed không có */
    val date: String,
    val imageUrl: String?,
    val linkUrl: String,
)

/** Một mod nổi bật lấy từ Modrinth. [downloads] là số lượt tải thật do Modrinth trả về. */
data class HomeFeaturedMod(
    val slug: String,
    val title: String,
    val description: String,
    val downloads: Long,
    val iconUrl: String?,
    val pageUrl: String,
)

/**
 * Nguồn dữ liệu cho trang chủ sảnh: tin tức và mod nổi bật.
 * Chỉ lấy dữ liệu thật từ mạng. Lỗi mạng thì ném ra ngoài, không dùng số liệu giả.
 * Kết quả giữ trong bộ nhớ [CACHE_TTL_MS] để không gọi lại mỗi lần mở sảnh.
 */
object HomeFeeds {
    private const val NEWS_URL = "https://launchercontent.mojang.com/news.json"
    private const val NEWS_IMAGE_BASE = "https://launchercontent.mojang.com"
    private const val NEWS_LINK_BASE = "https://www.minecraft.net"
    private const val NEWS_FALLBACK_LINK = "https://www.minecraft.net/en-us/news"
    private const val MODRINTH_PAGE = "https://modrinth.com"
    private const val NEWS_LIMIT = 4
    private const val CACHE_TTL_MS = 10 * 60 * 1000L

    /** Mod nổi bật, giữ đúng thứ tự này khi hiển thị */
    val FEATURED_MOD_SLUGS: List<String> = listOf("sodium", "lithium", "iris", "ferrite-core")

    @Volatile
    private var newsCache: Pair<Long, List<HomeNewsItem>>? = null

    @Volatile
    private var modsCache: Pair<Long, List<HomeFeaturedMod>>? = null

    suspend fun loadNews(): List<HomeNewsItem> {
        newsCache?.takeIf { isFresh(it.first) }?.let { return it.second }
        val fresh = parseNews(fetchStringFromUrl(NEWS_URL))
        newsCache = System.currentTimeMillis() to fresh
        return fresh
    }

    suspend fun loadFeaturedMods(): List<HomeFeaturedMod> {
        modsCache?.takeIf { isFresh(it.first) }?.let { return it.second }
        val ids = FEATURED_MOD_SLUGS.joinToString(separator = "\",\"", prefix = "[\"", postfix = "\"]")
        val url = "$MODRINTH_API/projects".toHttpUrl().newBuilder()
            .addQueryParameter("ids", ids)
            .build()
            .toString()
        val bySlug = parseProjects(fetchStringFromUrl(url)).associateBy { it.slug }
        val ordered = FEATURED_MOD_SLUGS.mapNotNull { bySlug[it] }
        modsCache = System.currentTimeMillis() to ordered
        return ordered
    }

    private fun isFresh(savedAt: Long): Boolean =
        System.currentTimeMillis() - savedAt < CACHE_TTL_MS

    internal fun parseNews(raw: String): List<HomeNewsItem> {
        val entries: JsonArray = JsonParser.parseString(raw).asJsonObject
            .get("entries")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return entries.asSequence()
            .mapNotNull { element -> element.takeIf { it.isJsonObject }?.asJsonObject }
            .mapNotNull { entry ->
                val title = entry.str("title") ?: return@mapNotNull null
                val image = entry.obj("newsPageImage")?.str("url")
                    ?: entry.obj("playPageImage")?.str("url")
                HomeNewsItem(
                    title = title,
                    date = entry.str("date")?.take(10).orEmpty(),
                    imageUrl = image?.let { absoluteUrl(NEWS_IMAGE_BASE, it) },
                    linkUrl = entry.str("readMoreLink")
                        ?.let { absoluteUrl(NEWS_LINK_BASE, it) }
                        ?: NEWS_FALLBACK_LINK
                )
            }
            .take(NEWS_LIMIT)
            .toList()
    }

    internal fun parseProjects(raw: String): List<HomeFeaturedMod> {
        val projects = JsonParser.parseString(raw).asJsonArray
        return projects.mapNotNull { element ->
            val project = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val slug = project.str("slug") ?: return@mapNotNull null
            HomeFeaturedMod(
                slug = slug,
                title = project.str("title") ?: slug,
                description = project.str("description").orEmpty(),
                downloads = project.get("downloads")
                    ?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                iconUrl = project.str("icon_url"),
                pageUrl = "$MODRINTH_PAGE/mod/$slug"
            )
        }
    }

    private fun absoluteUrl(base: String, path: String): String = when {
        path.startsWith("http://") || path.startsWith("https://") -> path
        path.startsWith("/") -> base + path
        else -> "$base/$path"
    }

    private fun JsonObject.str(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

    private fun JsonObject.obj(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject
}
