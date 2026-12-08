/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.home.HomeFeaturedMod
import com.movtery.zalithlauncher.game.home.HomeFeeds
import com.movtery.zalithlauncher.game.home.HomeNewsItem
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import java.util.Locale

/** Trạng thái tải một danh sách. Không có dữ liệu mẫu: lỗi thì báo lỗi. */
private sealed interface FeedState<out T> {
    object Loading : FeedState<Nothing>
    object Failed : FeedState<Nothing>
    data class Ready<out T>(val items: List<T>) : FeedState<T>
}

@Composable
private fun <T> rememberFeed(load: suspend () -> List<T>): State<FeedState<T>> =
    produceState<FeedState<T>>(initialValue = FeedState.Loading) {
        value = try {
            FeedState.Ready(withContext(Dispatchers.IO) { load() })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            FeedState.Failed
        }
    }

/** Thẻ tin tức Minecraft ở sảnh. Bấm một tin để mở trang đọc trong trình duyệt. */
@Composable
fun HomeNewsCard(modifier: Modifier = Modifier) {
    val state by rememberFeed { HomeFeeds.loadNews() }
    val uriHandler = LocalUriHandler.current

    BackgroundCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.home_news_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when (val current = state) {
                FeedState.Loading -> FeedMessage(stringResource(R.string.home_feed_loading))
                FeedState.Failed -> FeedMessage(stringResource(R.string.home_feed_error))
                is FeedState.Ready<HomeNewsItem> -> {
                    if (current.items.isEmpty()) {
                        FeedMessage(stringResource(R.string.home_feed_empty))
                    } else {
                        current.items.forEach { item ->
                            NewsRow(item = item, onClick = { uriHandler.openUri(item.linkUrl) })
                        }
                    }
                }
            }
        }
    }
}

/** Thẻ mod nổi bật lấy từ Modrinth. Số lượt tải là số thật của Modrinth. */
@Composable
fun HomeFeaturedModsCard(modifier: Modifier = Modifier) {
    val state by rememberFeed { HomeFeeds.loadFeaturedMods() }
    val uriHandler = LocalUriHandler.current

    BackgroundCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.home_mods_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when (val current = state) {
                FeedState.Loading -> FeedMessage(stringResource(R.string.home_feed_loading))
                FeedState.Failed -> FeedMessage(stringResource(R.string.home_feed_error))
                is FeedState.Ready<HomeFeaturedMod> -> {
                    if (current.items.isEmpty()) {
                        FeedMessage(stringResource(R.string.home_feed_empty))
                    } else {
                        current.items.forEach { mod ->
                            ModRow(mod = mod, onClick = { uriHandler.openUri(mod.pageUrl) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun NewsRow(item: HomeNewsItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item.imageUrl?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 64.dp, height = 40.dp)
                    .clip(MaterialTheme.shapes.small)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.date.isNotEmpty()) {
                Text(
                    text = item.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ModRow(mod: HomeFeaturedMod, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center
        ) {
            if (mod.iconUrl != null) {
                AsyncImage(
                    model = mod.iconUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp)
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_extension_outlined),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = mod.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (mod.description.isNotEmpty()) {
                Text(
                    text = mod.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(R.string.home_mods_downloads, formatCompactCount(mod.downloads)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** Rút gọn số lượt tải: 1.2K, 3.4M, 1B. Số nhỏ hơn 1000 giữ nguyên. */
internal fun formatCompactCount(value: Long): String {
    fun scaled(divisor: Double, suffix: String): String {
        val number = String.format(Locale.US, "%.1f", value / divisor).removeSuffix(".0")
        return number + suffix
    }
    return when {
        value >= 1_000_000_000L -> scaled(1_000_000_000.0, "B")
        value >= 1_000_000L -> scaled(1_000_000.0, "M")
        value >= 1_000L -> scaled(1_000.0, "K")
        else -> value.toString()
    }
}
