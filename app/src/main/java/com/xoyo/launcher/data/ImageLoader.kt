package com.xoyo.launcher.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.util.concurrent.Executors

/**
 * Tải ảnh (icon mod, thumbnail tin tức) có cache LRU và giải mã theo kích thước.
 * Không dùng thư viện ảnh ngoài để giữ APK nhỏ; mọi I/O nằm trên luồng nền.
 */
object ImageLoader {

    private const val MAX_CACHE_KB = 20 * 1024
    private const val TARGET_PX = 256

    private val executor = Executors.newFixedThreadPool(2) { runnable ->
        Thread(runnable, "xoyo-image").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun load(url: String?, target: ImageView, placeholderRes: Int? = null) {
        if (url.isNullOrBlank()) {
            placeholderRes?.let(target::setImageResource) ?: target.setImageDrawable(null)
            return
        }
        target.tag = url
        val cached = cache.get(url)
        if (cached != null) {
            target.setImageBitmap(cached)
            return
        }
        placeholderRes?.let(target::setImageResource) ?: target.setImageDrawable(null)
        executor.execute {
            val bitmap = runCatching { decode(url) }.getOrNull()
            if (bitmap != null) cache.put(url, bitmap)
            main.post {
                if (bitmap != null && target.tag == url) {
                    target.alpha = 0f
                    target.setImageBitmap(bitmap)
                    target.animate().alpha(1f).setDuration(140).start()
                }
            }
        }
    }

    private fun decode(url: String): Bitmap? {
        val bytes = Http.fetchBytes(url)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        while (longest / sample > TARGET_PX) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}
