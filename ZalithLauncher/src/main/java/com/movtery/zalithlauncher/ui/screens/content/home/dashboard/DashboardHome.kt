/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.home.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace
import com.movtery.zalithlauncher.ui.screens.main.NavDestination

/** Chiều rộng cột phải (tài khoản, hiệu năng, tin tức) */
private val RightColumnWidth = 320.dp

/**
 * Trang tổng quan kiểu dashboard: banner lớn, thao tác nhanh, phiên bản mới nhất,
 * mod nổi bật; cột phải có tài khoản, hiệu năng thiết bị và tin tức.
 * Mọi số liệu đều lấy thật từ thiết bị và API công khai.
 */
@Composable
fun XoyoDashboardHome(
    wide: Boolean,
    onNavigate: (NavDestination) -> Unit,
    onLaunchGame: (Version) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 1 cột (điện thoại): banner thu gọn để nút Play nằm trong vùng ngón cái.
    val compactHero = !wide
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val installedVersions by VersionsManager.versions.collectAsStateWithLifecycle()
    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val latestVersion by produceState<DashVersion?>(initialValue = null) {
        value = DashboardRepo.latestVersion()
    }
    val mods by produceState<List<DashMod>>(initialValue = emptyList()) {
        value = DashboardRepo.featuredMods()
    }
    val news by produceState<List<DashNews>>(initialValue = emptyList()) {
        value = DashboardRepo.news()
    }
    val metrics = rememberDeviceMetrics()

    val playCurrent: () -> Unit = {
        val version = currentVersion?.takeIf { it.isValid() }
        if (version != null) onLaunchGame(version) else onNavigate(NavDestination.VERSIONS)
    }

    val scrollState = rememberScrollState()
    // Sảnh nằm trong BoxWithConstraints của LauncherScreen nhưng ở đây không có
    // constraints, nên dùng cờ `wide` để suy ra: 1 cột = màn hình hẹp/thấp.
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScrollWithBar(state = scrollState)
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HeroBanner(
            playCurrent = playCurrent,
            onExplore = { onNavigate(NavDestination.MODS) },
            // Màn hình ngang điện thoại chỉ cao ~360-430dp; banner 198dp + các
            // khối khác sẽ đẩy nút Play ra ngoài vùng ngón cái. Thu gọn khi thấp.
            compact = compactHero
        )

        if (wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    QuickActions(columns = 6, onNavigate = onNavigate, playCurrent = playCurrent)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        LatestVersionSection(
                            modifier = Modifier.weight(1f),
                            latest = latestVersion,
                            installed = installedVersions,
                            onLaunchGame = onLaunchGame,
                            onNavigate = onNavigate
                        )
                        FeaturedModsSection(
                            modifier = Modifier.weight(1.55f),
                            mods = mods,
                            compact = false,
                            onOpenLink = { onNavigate(NavDestination.DOWNLOAD_MODS) }
                        )
                    }
                }
                Column(
                    modifier = Modifier.width(RightColumnWidth),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AccountSection(account = account, onNavigate = onNavigate)
                    SystemInfoSection(metrics = metrics)
                    NewsSection(news = news)
                }
            }
        } else {
            QuickActions(columns = 3, onNavigate = onNavigate, playCurrent = playCurrent)
            LatestVersionSection(
                latest = latestVersion,
                installed = installedVersions,
                onLaunchGame = onLaunchGame,
                onNavigate = onNavigate
            )
            FeaturedModsSection(
                mods = mods,
                compact = true,
                onOpenLink = { onNavigate(NavDestination.DOWNLOAD_MODS) }
            )
            AccountSection(account = account, onNavigate = onNavigate)
            SystemInfoSection(metrics = metrics)
            NewsSection(news = news)
        }
    }
}

/* ------------------------------------------------------------------ */
/* Banner                                                              */
/* ------------------------------------------------------------------ */

@Composable
private fun HeroBanner(
    playCurrent: () -> Unit,
    onExplore: () -> Unit,
    compact: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 132.dp else 198.dp)
            .clip(RoundedCornerShape(22.dp))
    ) {
        Image(
            modifier = Modifier.fillMaxSize(),
            painter = painterResource(R.drawable.banner_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xF20B0B14),
                            Color(0xB30B0B14),
                            Color(0x330B0B14)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "XOYO Launcher",
                style = if (compact) MaterialTheme.typography.titleLarge
                        else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                text = stringResource(R.string.dash_hero_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFD6D2E8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // Câu khẩu hiệu chỉ hiện khi đủ chỗ; màn hình thấp thì bỏ để nhường
            // chỗ cho hai nút.
            if (!compact) {
                Text(
                    text = stringResource(R.string.dash_hero_points),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB9B3D6)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = playCurrent,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = ButtonDefaults.ContentPadding
                ) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_play_arrow_filled),
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.dash_start_now),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onExplore,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.dash_explore_more),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_arrow_right_rounded),
                        contentDescription = null
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Thao tác nhanh                                                      */
/* ------------------------------------------------------------------ */

private data class QuickAction(
    val titleRes: Int,
    val subtitleRes: Int,
    val iconRes: Int,
    val destination: NavDestination?,
)

private val quickActions = listOf(
    QuickAction(R.string.dash_action_play, R.string.dash_action_play_sub, R.drawable.ic_play_arrow_filled, null),
    QuickAction(R.string.dash_action_versions, R.string.dash_action_versions_sub, R.drawable.ic_box, NavDestination.VERSIONS),
    QuickAction(R.string.dash_action_mods, R.string.dash_action_mods_sub, R.drawable.ic_extension_outlined, NavDestination.MODS),
    QuickAction(R.string.dash_action_resources, R.string.dash_action_resources_sub, R.drawable.ic_photo_library_outlined, NavDestination.RESOURCE_PACKS),
    QuickAction(R.string.dash_action_servers, R.string.dash_action_servers_sub, R.drawable.ic_dns_outlined, NavDestination.SERVERS),
    QuickAction(R.string.dash_action_account, R.string.dash_action_account_sub, R.drawable.ic_person_outlined, NavDestination.ACCOUNTS),
)

@Composable
private fun QuickActions(
    columns: Int,
    onNavigate: (NavDestination) -> Unit,
    playCurrent: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.dash_quick_actions),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        quickActions.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { action ->
                    QuickActionCard(
                        modifier = Modifier.weight(1f),
                        action = action,
                        highlighted = action.destination == null,
                        onClick = {
                            val destination = action.destination
                            if (destination == null) playCurrent() else onNavigate(destination)
                        }
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    action: QuickAction,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val background = if (highlighted) {
        Brush.linearGradient(
            listOf(Color(0xFF8B5CF6), Color(0xFF6D3BEB))
        )
    } else {
        Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    }
    Column(
        modifier = modifier
            .height(112.dp)
            .clip(shape)
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = if (highlighted) 0.24f else 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                modifier = Modifier.size(17.dp),
                painter = painterResource(action.iconRes),
                contentDescription = null,
                tint = if (highlighted) Color.White else MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = stringResource(action.titleRes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) Color.White else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(action.subtitleRes),
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) Color(0xFFEDE7FF) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/* ------------------------------------------------------------------ */
/* Phiên bản mới nhất                                                  */
/* ------------------------------------------------------------------ */

@Composable
private fun LatestVersionSection(
    latest: DashVersion?,
    installed: List<Version>,
    onLaunchGame: (Version) -> Unit,
    onNavigate: (NavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.dash_latest_version),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            latest?.let { version ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        text = version.id,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        BackgroundCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp)
        ) {
            Box(modifier = Modifier.height(178.dp)) {
                Image(
                    modifier = Modifier.fillMaxSize(),
                    painter = painterResource(R.drawable.version_thumb),
                    contentDescription = null,
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xF20B0B14), Color(0x590B0B14))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = latest?.id ?: stringResource(R.string.dash_loading),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (latest == null) {
                            stringResource(R.string.dash_load_failed)
                        } else {
                            stringResource(
                                R.string.dash_latest_version_sub,
                                DashboardRepo.formatDate(latest.releaseTimeMs)
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCFC8E8),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip(text = stringResource(R.string.dash_stable), accent = Color(0xFF4ADE80))
                    }
                    Button(
                        onClick = {
                            // Chỉ khởi chạy khi bản mới nhất đã cài; chưa có thì mở trang quản lý phiên bản để cài
                            val installedVersion = latest?.id?.let { id ->
                                installed.firstOrNull { it.getVersionName() == id }
                            }
                            if (installedVersion != null) {
                                onLaunchGame(installedVersion)
                            } else {
                                onNavigate(NavDestination.VERSIONS)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = ButtonDefaults.ContentPadding
                    ) {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            painter = painterResource(R.drawable.ic_play_arrow_filled),
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.dash_play_now),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}

/* ------------------------------------------------------------------ */
/* Mod nổi bật                                                         */
/* ------------------------------------------------------------------ */

@Composable
private fun FeaturedModsSection(
    mods: List<DashMod>,
    compact: Boolean,
    onOpenLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.dash_featured_mods),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenLink)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.dash_see_all),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    modifier = Modifier.size(14.dp),
                    painter = painterResource(R.drawable.ic_arrow_right_rounded),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (mods.isEmpty()) {
            BackgroundCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(
                    modifier = Modifier.padding(16.dp),
                    text = stringResource(R.string.dash_load_failed),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                mods.forEach { mod -> ModCard(mod = mod, compact = true) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                mods.forEach { mod ->
                    ModCard(mod = mod, compact = false, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ModCard(
    mod: DashMod,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    BackgroundCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp)
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModIcon(mod = mod, size = 36)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mod.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mod.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DownloadsLabel(mod = mod)
            }
        } else {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModIcon(mod = mod, size = 34)
                Text(
                    text = mod.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mod.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.height(52.dp)
                )
                DownloadsLabel(mod = mod)
            }
        }
    }
}

@Composable
private fun ModIcon(mod: DashMod, size: Int) {
    val icon = mod.iconUrl
    if (icon != null) {
        AsyncImage(
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(10.dp)),
            model = icon,
            contentDescription = mod.title,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                modifier = Modifier.size((size * 0.55f).dp),
                painter = painterResource(R.drawable.ic_extension_outlined),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DownloadsLabel(mod: DashMod) {
    val downloads = mod.downloads
    if (downloads != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                modifier = Modifier.size(12.dp),
                painter = painterResource(R.drawable.ic_download_2_filled),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(
                    R.string.dash_downloads_count,
                    DashboardRepo.compactCount(downloads)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* Cột phải: tài khoản, hiệu năng, tin tức                             */
/* ------------------------------------------------------------------ */

@Composable
private fun AccountSection(
    account: Account?,
    onNavigate: (NavDestination) -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { onNavigate(NavDestination.ACCOUNTS) }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (account != null) {
            PlayerFace(
                account = account,
                avatarSize = 38.dp,
                refreshKey = null
            )
        } else {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(R.drawable.ic_person_outlined),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account?.username ?: stringResource(R.string.dash_not_signed_in),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (account == null) {
                    stringResource(R.string.dash_offline)
                } else {
                    stringResource(R.string.dash_online)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(R.drawable.ic_keyboard_arrow_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SystemInfoSection(metrics: DeviceMetricsSampler.Sample) {
    BackgroundCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.dash_system_info),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MetricRing(
                    label = "FPS",
                    value = metrics.fps?.let { (it / 120f).coerceIn(0f, 1f) },
                    display = metrics.fps?.toString(),
                    color = Color(0xFF4ADE80)
                )
                MetricRing(
                    label = "RAM",
                    value = metrics.ramPercent?.let { it / 100f },
                    display = metrics.ramPercent?.let { "$it%" },
                    color = Color(0xFF60A5FA)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                MetricRing(
                    label = "CPU",
                    value = metrics.cpuPercent?.let { it / 100f },
                    display = metrics.cpuPercent?.let { "$it%" },
                    color = Color(0xFFFBBF24)
                )
            }
            val ramUsed = metrics.ramUsedMb
            val ramTotal = metrics.ramTotalMb
            Text(
                text = if (ramUsed != null && ramTotal != null) {
                    stringResource(R.string.dash_system_live, ramUsed, ramTotal)
                } else {
                    stringResource(R.string.dash_system_live_short)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetricRing(
    label: String,
    value: Float?,
    display: String?,
    color: Color,
) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier = Modifier.size(78.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (value != null) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * value.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = display ?: "--",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NewsSection(news: List<DashNews>) {
    val uriHandler = LocalUriHandler.current
    BackgroundCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.dash_news),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { uriHandler.openUri(NEWS_ALL_URL) }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    text = stringResource(R.string.dash_see_all),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (news.isEmpty()) {
                Text(
                    text = stringResource(R.string.dash_load_failed),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                news.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = item.link != null) {
                                item.link?.let { link -> uriHandler.openUri(link) }
                            },
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val image = item.imageUrl
                        if (image != null) {
                            AsyncImage(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                model = image,
                                contentDescription = null,
                                contentScale = ContentScale.Crop
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = DashboardRepo.formatDate(item.dateMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Trang tin tức Minecraft mở từ nút "Xem tất cả". */
private const val NEWS_ALL_URL = "https://www.minecraft.net/en-us/news"
