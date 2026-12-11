/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.home.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.playhistory.PlayHistory
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.screens.content.elements.PlayerFace
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.ui.screens.content.home.relativeTime
import com.movtery.zalithlauncher.ui.screens.main.NavDestination
import com.movtery.zalithlauncher.ui.theme.pressScale

/** Chiều rộng cột phải của trang chủ trên màn hình rộng */
private val RailWidth = 300.dp

private val BrandOrange = Color(0xFFF09A45)
private val PlayGreen = Color(0xFF46B45A)
private val PlayGreenContent = Color(0xFF0E2A12)
private val StopRed = Color(0xFFE0453F)

/**
 * Trang chủ kiểu dashboard: lời chào, banner lớn có ô chọn tài khoản, danh sách hồ sơ
 * vừa chơi với hai tab Java/Bedrock, và cột phải là tài khoản, máy chủ.
 * Mọi dữ liệu lấy thật từ VersionsManager, PlayHistory và AccountsManager.
 */
@Composable
fun XoyoDashboardHome(
    wide: Boolean,
    onNavigate: (NavDestination) -> Unit,
    onLaunchGame: (Version) -> Unit,
    modifier: Modifier = Modifier,
) {
    val versions by VersionsManager.versions.collectAsStateWithLifecycle()
    val records by PlayHistory.records.collectAsStateWithLifecycle()
    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()

    // Tab đang chọn: true là Java, false là Bedrock
    var javaSelected by rememberSaveable { mutableStateOf(true) }
    // Hồ sơ đã bấm Dừng, không còn hiện trạng thái "đang chạy" nữa
    var stoppedVersion by rememberSaveable { mutableStateOf<String?>(null) }

    val profiles = remember(versions, records) {
        versions
            .sortedWith(
                compareByDescending<Version> { records[it.getVersionName()]?.lastPlayedAt ?: 0L }
                    .thenBy { it.getVersionName().lowercase() }
            )
            .take(4)
    }
    val runningVersion = profiles.firstOrNull()
        ?.takeIf { it.getVersionName() != stoppedVersion }
    val shown = if (javaSelected) profiles else emptyList()

    val launchLatest: () -> Unit = {
        val version = profiles.firstOrNull()
        if (version != null) onLaunchGame(version) else onNavigate(NavDestination.VERSIONS)
    }
    val openAccounts: () -> Unit = { onNavigate(NavDestination.ACCOUNTS) }

    val leftScroll = rememberScrollState()
    val railScroll = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScrollWithBar(state = leftScroll),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DawnHeader(account = account)

            DawnHero(account = account, compact = !wide, onOpenAccounts = openAccounts)

            ProfilesHeader(
                javaSelected = javaSelected,
                onSelectJava = { javaSelected = true },
                onSelectBedrock = { javaSelected = false }
            )

            if (shown.isEmpty()) {
                EmptyProfiles(
                    text = stringResource(
                        if (javaSelected) R.string.dawn_empty_profiles else R.string.dawn_empty_bedrock
                    ),
                    actionText = stringResource(R.string.dawn_action_manage_profiles),
                    onAction = { onNavigate(NavDestination.VERSIONS) }
                )
            } else {
                shown.forEach { version ->
                    val record = records[version.getVersionName()]
                    val lastPlayed = record?.lastPlayedAt?.takeIf { it > 0L }
                    DawnProfileCard(
                        version = version,
                        compact = !wide,
                        running = version.getVersionName() == runningVersion?.getVersionName(),
                        subtitle = if (lastPlayed != null) {
                            stringResource(R.string.dash_last_played, relativeTime(lastPlayed))
                        } else {
                            stringResource(R.string.dawn_never_played)
                        },
                        onPlay = { onLaunchGame(version) },
                        onLaunchAnother = { onLaunchGame(version) },
                        onStop = { stoppedVersion = version.getVersionName() },
                        onOpenProfiles = { onNavigate(NavDestination.PROFILES) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DawnWideAction(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.dawn_action_manage_profiles),
                    iconRes = R.drawable.ic_box,
                    brush = Brush.horizontalGradient(listOf(Color(0xFFF3A44E), Color(0xFFE0701B))),
                    contentColor = Color.White,
                    onClick = { onNavigate(NavDestination.PROFILES) }
                )
                DawnWideAction(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.dawn_action_add_mods),
                    iconRes = R.drawable.ic_add,
                    brush = Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = { onNavigate(NavDestination.MODS) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (wide) {
            Column(
                modifier = Modifier
                    .width(RailWidth)
                    .fillMaxHeight()
                    .verticalScrollWithBar(state = railScroll),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BrandBanner(onClick = launchLatest)
                AccountCard(account = account, onOpenAccounts = openAccounts)
                ServersCard(onOpenServers = { onNavigate(NavDestination.SERVERS) })
            }
        }
    }
}

/* ------------------------------------------------------------------ */
/* Lời chào                                                            */
/* ------------------------------------------------------------------ */

@Composable
private fun DawnHeader(account: Account?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.dawn_brand),
            color = BrandOrange,
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 3.sp
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = stringResource(R.string.dawn_welcome_back),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(8.dp))
        if (account != null) {
            PlayerFace(
                account = account,
                avatarSize = 26.dp,
                refreshKey = null
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = account?.username ?: stringResource(R.string.dash_not_signed_in),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/* ------------------------------------------------------------------ */
/* Banner lớn                                                          */
/* ------------------------------------------------------------------ */

@Composable
private fun DawnHero(account: Account?, compact: Boolean, onOpenAccounts: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 224.dp else 316.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 200.dp else 292.dp)
                .clip(RoundedCornerShape(18.dp))
        ) {
            Image(
                modifier = Modifier.fillMaxSize(),
                painter = painterResource(R.drawable.dawn_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF8C8C8C))
                    .padding(horizontal = 14.dp, vertical = 3.dp)
            ) {
                Text(
                    text = account?.username ?: stringResource(R.string.dash_not_signed_in),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF242424),
                    maxLines = 1
                )
            }

            DawnIconAction(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                iconRes = R.drawable.ic_edit_outlined,
                contentDescription = stringResource(R.string.dawn_action_manage_profiles),
                onClick = onOpenAccounts
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(if (compact) 0.92f else 1f)
                .widthIn(max = 320.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(24.dp)
                )
                .dawnClickable(onClick = onOpenAccounts)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (account != null) {
                PlayerFace(
                    account = account,
                    avatarSize = 26.dp,
                    refreshKey = null
                )
            } else {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(R.drawable.ic_person_outlined),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                modifier = Modifier.weight(1f),
                text = account?.username ?: stringResource(R.string.dash_not_signed_in),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* Danh sách hồ sơ                                                     */
/* ------------------------------------------------------------------ */

@Composable
private fun ProfilesHeader(
    javaSelected: Boolean,
    onSelectJava: () -> Unit,
    onSelectBedrock: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            modifier = Modifier.size(14.dp),
            painter = painterResource(R.drawable.ic_info_outlined),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(R.string.dawn_profiles_title),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        DawnTab(
            text = stringResource(R.string.dawn_tab_java),
            selected = javaSelected,
            onClick = onSelectJava
        )
        Spacer(modifier = Modifier.width(4.dp))
        DawnTab(
            text = stringResource(R.string.dawn_tab_bedrock),
            selected = !javaSelected,
            onClick = onSelectBedrock
        )
    }
}

@Composable
private fun DawnTab(text: String, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent
            )
            .pressScale(source)
            .clickable(
                interactionSource = source,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1
        )
    }
}

@Composable
private fun DawnProfileCard(
    version: Version,
    compact: Boolean,
    running: Boolean,
    subtitle: String,
    onPlay: () -> Unit,
    onLaunchAnother: () -> Unit,
    onStop: () -> Unit,
    onOpenProfiles: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (running) Modifier.border(1.dp, PlayGreen, shape) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        VersionIconImage(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp)),
            version = version
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = version.getVersionName(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (running) {
            if (compact) {
                // Màn hình hẹp: nút "Launch another" chỉ hiện biểu tượng cho đủ chỗ
                DawnIconAction(
                    iconRes = R.drawable.ic_play_arrow_filled,
                    contentDescription = stringResource(R.string.dawn_action_launch_another),
                    onClick = onLaunchAnother
                )
            } else {
                DawnButton(
                    text = stringResource(R.string.dawn_action_launch_another),
                    iconRes = R.drawable.ic_play_arrow_filled,
                    container = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onLaunchAnother
                )
            }
            DawnButton(
                text = stringResource(R.string.dawn_action_stop),
                iconRes = null,
                container = StopRed,
                contentColor = Color.White,
                onClick = onStop
            )
        } else {
            DawnButton(
                text = stringResource(R.string.dawn_action_play),
                iconRes = R.drawable.ic_play_arrow_filled,
                container = PlayGreen,
                contentColor = PlayGreenContent,
                onClick = onPlay
            )
        }

        DawnIconAction(
            iconRes = R.drawable.ic_settings_filled,
            contentDescription = stringResource(R.string.dawn_profiles_title),
            onClick = onOpenProfiles
        )
    }
}

@Composable
private fun EmptyProfiles(text: String, actionText: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DawnButton(
            text = actionText,
            iconRes = null,
            container = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onAction
        )
    }
}

/* ------------------------------------------------------------------ */
/* Cột phải                                                           */
/* ------------------------------------------------------------------ */

@Composable
private fun BrandBanner(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFF7B25C), Color(0xFFDE6C17))))
            .dawnClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.dawn_brand),
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp
            )
            Text(
                text = stringResource(R.string.dawn_brand_sub),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFFF1E2)
            )
        }
    }
}

@Composable
private fun AccountCard(account: Account?, onOpenAccounts: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .dawnClickable(onClick = onOpenAccounts)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (account != null) {
            PlayerFace(
                account = account,
                avatarSize = 36.dp,
                refreshKey = null
            )
        } else {
            Icon(
                modifier = Modifier.size(22.dp),
                painter = painterResource(R.drawable.ic_person_outlined),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account?.username ?: stringResource(R.string.dash_not_signed_in),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    if (account == null) R.string.dash_offline else R.string.dash_online
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(R.drawable.ic_keyboard_arrow_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ServersCard(onOpenServers: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(R.drawable.ic_dns_outlined),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.dawn_servers_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = stringResource(R.string.dawn_servers_sub),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        DawnButton(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.dawn_servers_open),
            iconRes = R.drawable.ic_dns_outlined,
            container = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            onClick = onOpenServers
        )
    }
}

/* ------------------------------------------------------------------ */
/* Nút bấm dùng chung: rung nhẹ khi nhấn, có gợn sóng của Material     */
/* ------------------------------------------------------------------ */

@Composable
private fun Modifier.dawnClickable(
    role: Role = Role.Button,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return this
        .pressScale(source)
        .clickable(
            interactionSource = source,
            indication = LocalIndication.current,
            role = role,
            onClick = onClick
        )
}

@Composable
private fun DawnButton(
    text: String,
    iconRes: Int?,
    container: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(container)
            .dawnClickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (iconRes != null) {
            Icon(
                modifier = Modifier.size(13.dp),
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = contentColor
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun DawnWideAction(
    text: String,
    iconRes: Int,
    brush: Brush,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(brush)
            .dawnClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = contentColor
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DawnIconAction(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .dawnClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
