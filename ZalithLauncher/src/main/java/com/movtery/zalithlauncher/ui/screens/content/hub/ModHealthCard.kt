/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.hub

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import com.movtery.zalithlauncher.game.modhealth.InstanceLoader
import com.movtery.zalithlauncher.game.modhealth.InstanceProfile
import com.movtery.zalithlauncher.game.modhealth.ModHealthFinding
import com.movtery.zalithlauncher.game.modhealth.ModHealthIssueType
import com.movtery.zalithlauncher.game.modhealth.ModHealthReport
import com.movtery.zalithlauncher.game.modhealth.ModHealthScanner
import com.movtery.zalithlauncher.game.modhealth.ModHealthSeverity
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.Button
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Thẻ "Sức khỏe mod" trong màn hình Nội dung → Mod.
 *
 * Quét hoàn toàn cục bộ nên dùng được khi mất mạng. Người dùng chủ động bấm kiểm tra
 * để không đọc hàng trăm file jar mỗi lần mở màn hình.
 */
@Composable
fun ModHealthCard(version: Version) {
    var report by remember(version) { mutableStateOf<ModHealthReport?>(null) }
    var scanning by remember(version) { mutableStateOf(false) }
    var failed by remember(version) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val modsDir = remember(version) {
        File(version.getGameDir(), VersionFolders.MOD.folderName)
    }
    val profile = remember(version) { instanceProfileOf(version) }

    BackgroundCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.mod_health_title),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = stringResource(R.string.mod_health_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                enabled = !scanning,
                onClick = {
                    scanning = true
                    failed = false
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { ModHealthScanner.scan(modsDir, profile) }.getOrNull()
                        }
                        report = result
                        failed = result == null
                        scanning = false
                    }
                }
            ) {
                Text(
                    text = stringResource(
                        when {
                            scanning -> R.string.mod_health_scanning
                            report == null -> R.string.mod_health_scan
                            else -> R.string.mod_health_rescan
                        }
                    )
                )
            }

            val current = report
            when {
                failed -> Text(
                    text = stringResource(R.string.mod_health_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                current != null -> {
                    Text(
                        text = stringResource(
                            R.string.mod_health_summary,
                            current.scannedCount,
                            current.issueCount
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (current.findings.isEmpty()) {
                        Text(
                            text = stringResource(R.string.mod_health_ok),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    current.findings.forEach { finding -> ModHealthFindingRow(finding) }
                }
            }
        }
    }
}

/**
 * Mod loader và phiên bản Minecraft của phiên bản đang chọn.
 * Không xác định được loader thì để [InstanceLoader.OTHER] để bộ phân tích không báo sai.
 */
private fun instanceProfileOf(version: Version): InstanceProfile {
    val info = version.getVersionInfo()
    val loader = info?.primaryLoader?.loader ?: info?.loaderInfos?.firstOrNull()?.loader
    return InstanceProfile(
        loader = when (loader) {
            ModLoader.FABRIC, ModLoader.LEGACY_FABRIC, ModLoader.BABRIC -> InstanceLoader.FABRIC
            ModLoader.QUILT -> InstanceLoader.QUILT
            ModLoader.FORGE -> InstanceLoader.FORGE
            ModLoader.NEOFORGE -> InstanceLoader.NEOFORGE
            else -> InstanceLoader.OTHER
        },
        minecraftVersion = info?.minecraftVersion ?: version.getVersionName()
    )
}

@Composable
private fun ModHealthFindingRow(finding: ModHealthFinding) {
    val tint = when (finding.severity) {
        ModHealthSeverity.CRITICAL -> MaterialTheme.colorScheme.error
        ModHealthSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
        ModHealthSeverity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(
                if (finding.severity == ModHealthSeverity.INFO) {
                    R.drawable.ic_info_outlined
                } else {
                    R.drawable.ic_warning_filled
                }
            ),
            contentDescription = null,
            tint = tint
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(finding.type.titleRes()),
                style = MaterialTheme.typography.bodySmall
            )
            finding.fileName?.let { fileName ->
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            finding.detail?.let { detail ->
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun ModHealthIssueType.titleRes(): Int = when (this) {
    ModHealthIssueType.DUPLICATE_ID -> R.string.mod_health_issue_duplicate
    ModHealthIssueType.MISSING_DEPENDENCY -> R.string.mod_health_issue_missing_dependency
    ModHealthIssueType.DEPENDENCY_VERSION -> R.string.mod_health_issue_dependency_version
    ModHealthIssueType.DISABLED_DEPENDENCY -> R.string.mod_health_issue_disabled_dependency
    ModHealthIssueType.LOADER_MISMATCH -> R.string.mod_health_issue_loader
    ModHealthIssueType.MC_VERSION_MISMATCH -> R.string.mod_health_issue_mc_version
    ModHealthIssueType.UNREADABLE_MOD -> R.string.mod_health_issue_unreadable
    ModHealthIssueType.NO_METADATA -> R.string.mod_health_issue_no_metadata
    ModHealthIssueType.NO_MODS -> R.string.mod_health_issue_no_mods
}
