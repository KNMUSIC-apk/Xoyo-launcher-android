/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */
package com.movtery.zalithlauncher.rust

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R

/**
 * Trang Rust Edition: điều kiện thiết bị, trạng thái cài, và nút Cài đặt / Khởi chạy.
 * Đóng hộp thoại không ảnh hưởng đến Starling đang chạy.
 */
@Composable
fun RustEditionDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val installed = rememberRustInstalled()
    val checks = remember(installed) { RustEdition.checks(context) }
    val canInstall = RustEdition.canInstall(checks)
    var startFailed by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rust_edition_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.rust_edition_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = if (installed) {
                        stringResource(R.string.rust_edition_status_installed, RustEdition.VERSION)
                    } else {
                        stringResource(R.string.rust_edition_status_not_installed)
                    },
                    style = MaterialTheme.typography.titleSmall
                )
                checks.forEach { check ->
                    val mark = when {
                        check.ok -> "✓"
                        check.advisory -> "!"
                        else -> "✕"
                    }
                    Text(
                        text = "$mark  ${stringResource(check.label)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (check.ok) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
                if (!installed) {
                    Text(
                        text = stringResource(R.string.rust_edition_install_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (startFailed) {
                    Text(
                        text = stringResource(R.string.rust_edition_start_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    text = stringResource(R.string.rust_edition_credit),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = installed || canInstall,
                onClick = {
                    if (installed) startFailed = !RustEdition.launch(context) else installing = true
                }
            ) {
                Text(
                    stringResource(
                        if (installed) R.string.rust_edition_launch else R.string.rust_edition_install
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.generic_cancel))
            }
        }
    )

    if (installing) {
        RustInstallDialog(onClose = { ok ->
            installing = false
            if (ok) RustEdition.installTick.intValue++
        })
    }
}
