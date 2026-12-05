/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.ui.screens.content.versions.elements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.mod.health.ModHealthCode
import com.movtery.zalithlauncher.game.version.mod.health.ModHealthIssue
import com.movtery.zalithlauncher.game.version.mod.health.ModHealthReport
import com.movtery.zalithlauncher.game.version.mod.health.ModHealthSeverity
import com.movtery.zalithlauncher.ui.components.Button
import com.movtery.zalithlauncher.ui.components.FilledTonalButton
import com.movtery.zalithlauncher.ui.components.rememberDialogMaxHeight
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor

/**
 * Kết quả kiểm tra sức khỏe mod. Chỉ đọc metadata nên không cần chạy game.
 *
 * @param report null khi chưa quét xong lần đầu
 * @param scanning đang đọc các file .jar trên luồng IO
 */
@Composable
fun ModHealthDialog(
    report: ModHealthReport?,
    scanning: Boolean,
    onDismiss: () -> Unit,
    onRescan: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .padding(all = 6.dp)
                .heightIn(max = rememberDialogMaxHeight())
                .wrapContentHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = cardColor(false),
                contentColor = onCardColor(),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .wrapContentHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.mods_health_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.size(12.dp))

                    when {
                        scanning -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                                Text(
                                    text = stringResource(R.string.mods_health_scanning),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        report == null -> {
                            Text(
                                text = stringResource(R.string.mods_health_failed),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        else -> {
                            Text(
                                text = stringResource(
                                    R.string.mods_health_summary,
                                    report.scanned,
                                    report.enabled
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                items(report.issues) { issue ->
                                    ModHealthIssueRow(issue = issue)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.size(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        FilledTonalButton(
                            modifier = Modifier.weight(0.5f),
                            onClick = onDismiss
                        ) {
                            Text(text = stringResource(R.string.generic_close))
                        }
                        Button(
                            modifier = Modifier.weight(0.5f),
                            onClick = onRescan,
                            enabled = !scanning
                        ) {
                            Text(text = stringResource(R.string.mods_health_rescan))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModHealthIssueRow(issue: ModHealthIssue) {
    val color = when (issue.severity) {
        ModHealthSeverity.ERROR -> MaterialTheme.colorScheme.error
        ModHealthSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
        ModHealthSeverity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(
                if (issue.severity == ModHealthSeverity.INFO) {
                    R.drawable.ic_info_outlined
                } else {
                    R.drawable.ic_warning_filled
                }
            ),
            contentDescription = null,
            tint = color
        )
        Box(modifier = Modifier.weight(1f)) {
            Text(
                text = issueText(issue),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun issueText(issue: ModHealthIssue): String {
    val files = issue.detail.joinToString(", ")
    return when (issue.code) {
        ModHealthCode.UNREADABLE_JAR ->
            stringResource(R.string.mods_health_unreadable, issue.subject)
        ModHealthCode.DUPLICATE_MOD_ID ->
            stringResource(R.string.mods_health_duplicate_id, issue.subject, files)
        ModHealthCode.DUPLICATE_FILE_NAME ->
            stringResource(R.string.mods_health_duplicate_file, issue.subject)
        ModHealthCode.MISSING_DEPENDENCY ->
            stringResource(R.string.mods_health_missing_dependency, issue.subject, files)
        ModHealthCode.DISABLED_DEPENDENCY ->
            stringResource(R.string.mods_health_disabled_dependency, issue.subject, files)
        ModHealthCode.LOADER_MISMATCH ->
            stringResource(R.string.mods_health_loader_mismatch, issue.subject)
        ModHealthCode.NO_ISSUES ->
            stringResource(R.string.mods_health_ok)
    }
}
