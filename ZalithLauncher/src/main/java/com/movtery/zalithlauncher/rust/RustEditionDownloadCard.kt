/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */
package com.movtery.zalithlauncher.rust

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor

/**
 * Thẻ Minecraft Rust Edition ở đầu trang tải phiên bản game. Chưa cài: bấm Tải về mở
 * [RustEditionDialog] (kiểm tra thiết bị và cài trong app). Đã cài: bấm Mở để chơi.
 */
@Composable
fun RustEditionDownloadCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val installed = rememberRustInstalled()
    var showDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cardColor(),
        contentColor = onCardColor()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.rust_edition_card_title, RustEdition.VERSION),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(
                        if (installed) R.string.rust_edition_card_installed
                        else R.string.rust_edition_card_not_installed
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(
                onClick = {
                    // Đã cài và mở được thì vào game; còn lại mở dialog để xem điều kiện hoặc cài
                    if (!installed || !RustEdition.launch(context)) showDialog = true
                }
            ) {
                Text(
                    text = stringResource(
                        if (installed) R.string.rust_edition_card_open
                        else R.string.rust_edition_card_install
                    )
                )
            }
        }
    }

    if (showDialog) {
        RustEditionDialog(onDismiss = { showDialog = false })
    }
}
