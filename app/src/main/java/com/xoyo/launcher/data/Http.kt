package com.xoyo.launcher.data

import android.os.Handler
import android.os.Looper
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Tải JSON qua HTTPS trên luồng nền, có cache trong bộ nhớ để chuyển trang không tải lại.
 * Không dùng thư viện mạng ngoài: HttpURLConnection đủ cho ba nguồn dữ liệu công khai của launcher.
 */
object Http {

    private const val DEFAULT_TTL_MS = 10 * 60 * 1000L
    private const val TIMEOUT_MS = 15_000

    private val executor = Executors.newFixedThreadPool(3) { runnable ->
        Thread(runnable, "xoyo-http").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())
    private val cache = HashMap<String, Cached>()

    private class Cached(val storedAt: Long, val value: Any)

    fun <T : Any> load(
        key: String,
        url: String,
        ttlMs: Long = DEFAULT_TTL_MS,
        parse: (String) -> T,
        onResult: (T?, Throwable?) -> Unit,
    ) {
        val cachedValue = synchronized(cache) { cache[key] }
        if (cachedValue != null && System.currentTimeMillis() - cachedValue.storedAt < ttlMs) {
            @Suppress("UNCHECKED_CAST")
            val value = cachedValue.value as T
            main.post { onResult(value, null) }
            return
        }
        executor.execute {
            try {
                val parsed = parse(fetch(url))
                synchronized(cache) { cache[key] = Cached(System.currentTimeMillis(), parsed) }
                main.post { onResult(parsed, null) }
            } catch (t: Throwable) {
                main.post { onResult(null, t) }
            }
        }
    }

    fun invalidate(key: String) {
        synchronized(cache) { cache.remove(key) }
    }

    /** Đọc nội dung URL. Chỉ dùng HTTPS và luôn đóng kết nối. */
    fun fetch(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/json")
            // Modrinth yêu cầu API client tự giới thiệu.
            connection.setRequestProperty(
                "User-Agent",
                "XOYO-Launcher/${com.xoyo.launcher.BuildConfig.VERSION_NAME} (Android)",
            )
            connection.setRequestProperty("Accept-Encoding", "gzip")
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("HTTP $status")
            val gzipped = connection.contentEncoding?.contains("gzip", ignoreCase = true) == true
            val stream = if (gzipped) java.util.zip.GZIPInputStream(connection.inputStream) else connection.inputStream
            return stream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun fetchBytes(url: String): ByteArray {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "XOYO-Launcher/Android")
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("HTTP $status")
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }
}
