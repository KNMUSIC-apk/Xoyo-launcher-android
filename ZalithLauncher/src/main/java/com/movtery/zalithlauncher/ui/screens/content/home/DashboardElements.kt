/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.home

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.rust.RustEdition
import com.movtery.zalithlauncher.rust.RustEditionDialog
import com.movtery.zalithlauncher.rust.rememberRustInstalled
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.Button
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.ui.screens.main.NavDestination

/**
 * Trang chủ: chỉ còn thẻ chọn phiên bản và nút khởi chạy.
 * XOYO: đã bỏ khối tổng quan thống kê, hoạt động gần đây và khám phá theo yêu cầu.
 */
@Composable
fun DashboardOverview(
    modifier: Modifier = Modifier,
    onLaunchGame: (Version) -> Unit,
    onNavigate: (NavDestination) -> Unit,
) {
    val versions by VersionsManager.versions.collectAsStateWithLifecycle()
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val rustInstalled = rememberRustInstalled()
    val homeEdition = LauncherSettings.launcherHomeEdition.state
    // Chỉ chuyển sang Rust khi đã cài; nếu cài đã bị xóa thì quay về Java
    val isRust = rustInstalled && homeEdition == RustEdition.EDITION_RUST
    var showRust by remember { mutableStateOf(false) }

    VersionLaunchCard(
        modifier = modifier,
        versions = versions,
        current = currentVersion,
        onSelect = { version -> VersionsManager.saveVersion(version) },
        onLaunch = onLaunchGame,
        onManageVersions = { onNavigate(NavDestination.VERSIONS) },
        rustInstalled = rustInstalled,
        isRust = isRust,
        onSelectEdition = { rust ->
            LauncherSettings.launcherHomeEdition.save(
                if (rust) RustEdition.EDITION_RUST else RustEdition.EDITION_JAVA
            )
        },
        onOpenRust = { showRust = true },
        onLaunchRust = {
            // Chưa cài hoặc không mở được thì mở trang Rust Edition để xem lý do
            if (!RustEdition.launch(context)) showRust = true
        }
    )

    if (showRust) {
        RustEditionDialog(onDismiss = { showRust = false })
    }
}

/**
 * Thẻ chọn phiên bản Minecraft và khởi chạy, thay cho khối thao tác nhanh cũ.
 * Java Edition luôn có. Rust Edition chỉ hiện chip khi đã cài; khi chưa cài, thẻ giữ nguyên như cũ
 * và mục cài đặt nằm trong menu phiên bản.
 */
@Composable
private fun VersionLaunchCard(
    modifier: Modifier = Modifier,
    versions: List<Version>,
    current: Version?,
    onSelect: (Version) -> Unit,
    onLaunch: (Version) -> Unit,
    onManageVersions: () -> Unit,
    rustInstalled: Boolean,
    isRust: Boolean,
    onSelectEdition: (rust: Boolean) -> Unit,
    onOpenRust: () -> Unit,
    onLaunchRust: () -> Unit,
) {
    var showList by remember { mutableStateOf(false) }

    BackgroundCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.home_version_card_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Chọn edition: Java Edition ở bên trái, Rust Edition ngay bên phải (khi đã cài)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditionChip(selected = !isRust, onClick = { onSelectEdition(false) }) { tint ->
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_coffee_filled),
                        contentDescription = null,
                        tint = tint
                    )
                    Text(
                        text = stringResource(R.string.home_edition_java),
                        style = MaterialTheme.typography.labelLarge,
                        color = tint,
                        maxLines = 1
                    )
                }
                if (rustInstalled) {
                    EditionChip(selected = isRust, onClick = { onSelectEdition(true) }) { tint ->
                        Text(
                            text = stringResource(R.string.rust_edition_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }

            if (isRust) {
                RustVersionRow(onClick = onOpenRust)
            } else Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable {
                            if (versions.isEmpty()) onManageVersions() else showList = true
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VersionIconImage(
                        modifier = Modifier.size(36.dp),
                        version = current
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = current?.getVersionName()
                                ?: stringResource(R.string.versions_manage_no_versions),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = current?.takeIf { it.isValid() }?.getVersionSummary()
                                ?: stringResource(R.string.home_version_change),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        modifier = Modifier.size(20.dp),
                        painter = painterResource(R.drawable.ic_arrow_drop_down_rounded),
                        contentDescription = stringResource(R.string.home_version_change)
                    )
                }

                DropdownMenu(
                    expanded = showList && versions.isNotEmpty(),
                    onDismissRequest = { showList = false },
                    modifier = Modifier.width(280.dp),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    versions.forEach { version ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VersionIconImage(
                                        modifier = Modifier.size(28.dp),
                                        version = version
                                    )
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = version.getVersionName(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            onClick = {
                                onSelect(version)
                                showList = false
                            }
                        )
                    }
                    if (!rustInstalled) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.rust_edition_menu_install),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            onClick = {
                                showList = false
                                onOpenRust()
                            }
                        )
                    }
                }
            }

            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                enabled = if (isRust) rustInstalled else current != null,
                shape = MaterialTheme.shapes.extraLarge,
                onClick = { if (isRust) onLaunchRust() else current?.let(onLaunch) }
            ) {
                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(R.drawable.ic_play_arrow_filled),
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.home_launch),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Chip chọn edition. Chip được chọn có nền primary (kiểu gốc của Java Edition),
 * chip còn lại có nền nhạt.
 */
@Composable
private fun EditionChip(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable RowScope.(tint: Color) -> Unit
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val tint = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content(tint)
    }
}

/** Dòng phiên bản khi đang chọn Rust Edition, cùng kiểu với dòng Java. Bấm để mở trang Rust Edition. */
@Composable
private fun RustVersionRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.rust_edition_version_title, RustEdition.VERSION),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.rust_edition_version_summary),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Thời gian chơi dạng "2 h 15 min" hoặc "40 min" */
@Composable
fun formatPlayDuration(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = (totalMinutes / 60L).toInt()
    val minutes = (totalMinutes % 60L).toInt()
    return if (hours > 0) {
        stringResource(R.string.duration_hours_minutes, hours, minutes)
    } else {
        stringResource(R.string.duration_minutes, minutes)
    }
}

/** Thời điểm tương đối, ví dụ "2 hours ago", theo ngôn ngữ của hệ thống */
fun relativeTime(epochMs: Long): String = DateUtils.getRelativeTimeSpanString(
    epochMs,
    System.currentTimeMillis(),
    DateUtils.MINUTE_IN_MILLIS,
    DateUtils.FORMAT_ABBREV_RELATIVE
).toString()
