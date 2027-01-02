/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can recall or redistribute it under the
 * terms of the GNU General Public License as published by the Free Software
 * Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along
 * with this program. If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.content.download.addon.elements

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformDisplayLabel
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformVersion
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.components.Button
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.rememberDialogMaxHeight
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.itemColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.ui.theme.onItemColor
import com.movtery.zalithlauncher.utils.getTimeAgo
import org.jackhuang.hmcl.util.versioning.GameVersionNumber

/**
 * XOYO: hộp thoại chọn file tải theo mẫu thẻ tối — chọn phiên bản Minecraft
 * (mặc định đúng bản đang chọn ở sảnh), loader và phiên bản mod (file),
 * bên dưới hiện thông tin file đã chọn rồi bấm Tải xuống.
 *
 * @param title tiêu đề hộp thoại, ví dụ "Tải xuống Sodium"
 * @param versions toàn bộ phiên bản của dự án (đã init file), mới nhất trước
 * @param initialVersion phiên bản chọn sẵn khi mở (từ dòng phiên bản được bấm), null khi mở từ nút Tải xuống
 */
@Composable
fun DownloadFileChooserDialog(
    title: String,
    iconUrl: String?,
    versions: List<PlatformVersion>,
    initialVersion: PlatformVersion? = null,
    onDismiss: () -> Unit,
    onConfirm: (PlatformVersion) -> Unit
) {
    val currentVersion = VersionsManager.currentVersion.value
    val currentMcVersion = currentVersion?.getVersionInfo()?.minecraftVersion
    val currentLoaderNames = remember(currentVersion) {
        currentVersion?.getVersionInfo()?.loaderInfos.orEmpty()
            .map { it.loader.displayName }.toSet()
    }

    val allMcVersions = remember(versions) {
        versions.flatMap { it.platformGameVersion().toList() }.distinct()
            .sortedWith { a, b -> GameVersionNumber.compare(b, a) }
    }
    val allLoaders = remember(versions) {
        versions.flatMap { it.platformLoaders() }
            .distinctBy { it.getDisplayName() }
    }
    val showLoader = allLoaders.isNotEmpty()

    var selectedMcVersion by remember(versions, initialVersion) {
        mutableStateOf(
            initialVersion?.platformGameVersion()?.firstOrNull { it == currentMcVersion }
                ?: initialVersion?.platformGameVersion()?.firstOrNull()
                ?: currentMcVersion?.takeIf { it in allMcVersions }
                ?: allMcVersions.firstOrNull()
        )
    }
    var selectedLoader by remember(versions, initialVersion) {
        mutableStateOf<PlatformDisplayLabel?>(
            initialVersion?.platformLoaders()?.firstOrNull()
                ?: allLoaders.firstOrNull { it.getDisplayName() in currentLoaderNames }
                ?: allLoaders.firstOrNull()
        )
    }
    var selectedVersion by remember(versions, initialVersion) {
        mutableStateOf<PlatformVersion?>(null)
    }

    val filtered = remember(versions, selectedMcVersion, selectedLoader) {
        versions.filter { version ->
            (selectedMcVersion == null || version.platformGameVersion().contains(selectedMcVersion)) &&
                (selectedLoader == null || version.platformLoaders().any {
                    it.getDisplayName() == selectedLoader?.getDisplayName()
                })
        }
    }

    // Giữ lựa chọn file nếu vẫn còn khớp bộ lọc, không thì chọn file ưu tiên:
    // file ban đầu được bấm, rồi file khớp phiên bản Minecraft đang dùng, rồi file mới nhất còn lại
    LaunchedEffect(filtered, initialVersion) {
        val current = selectedVersion
        if (current == null || current !in filtered) {
            selectedVersion = initialVersion?.takeIf { it in filtered }
                ?: filtered.firstOrNull { it.platformGameVersion().contains(currentMcVersion) }
                ?: filtered.firstOrNull()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth(fraction = 0.94f)
                .heightIn(max = rememberDialogMaxHeight()),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .padding(all = 6.dp)
                    .heightIn(max = (maxHeight - 12.dp).coerceAtMost(rememberDialogMaxHeight()))
                    .wrapContentHeight(),
                shape = MaterialTheme.shapes.extraLarge,
                color = cardColor(false),
                contentColor = onCardColor(),
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AddonIcon(
                            modifier = Modifier.clip(shape = RoundedCornerShape(10.dp)),
                            size = 40.dp,
                            iconUrl = iconUrl
                        )
                        Text(
                            modifier = Modifier.weight(1f),
                            text = title,
                            style = MaterialTheme.typography.titleLarge
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = stringResource(R.string.generic_cancel)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ChooserDropdown(
                            modifier = Modifier.weight(1f),
                            label = stringResource(R.string.download_chooser_mc_version),
                            options = allMcVersions,
                            selectedIndex = allMcVersions.indexOf(selectedMcVersion),
                            onSelect = { index ->
                                selectedMcVersion = allMcVersions.getOrNull(index)
                            }
                        )
                        if (showLoader) {
                            ChooserDropdown(
                                modifier = Modifier.weight(1f),
                                label = stringResource(R.string.download_chooser_loader),
                                options = allLoaders.map { it.getDisplayName() },
                                selectedIndex = allLoaders.indexOfFirst {
                                    it.getDisplayName() == selectedLoader?.getDisplayName()
                                },
                                onSelect = { index ->
                                    selectedLoader = allLoaders.getOrNull(index)
                                }
                            )
                        }
                    }

                    ChooserDropdown(
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.download_chooser_mod_version),
                        options = filtered.map { it.platformDisplayName() },
                        selectedIndex = filtered.indexOf(selectedVersion),
                        enabled = filtered.isNotEmpty(),
                        onSelect = { index ->
                            selectedVersion = filtered.getOrNull(index)
                        }
                    )

                    if (filtered.isEmpty()) {
                        Text(
                            text = stringResource(R.string.download_chooser_no_matching_file),
                            style = MaterialTheme.typography.bodyMedium,
                            color = onCardColor().copy(alpha = 0.7f)
                        )
                    } else {
                        selectedVersion?.let { version ->
                            ChooserFileInfo(
                                version = version,
                                onDownload = { onConfirm(version) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChooserFileInfo(
    version: PlatformVersion,
    onDownload: () -> Unit
) {
    val context = LocalContext.current
    val releaseType = remember(version) { version.platformReleaseType() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = itemColor(),
        contentColor = onItemColor()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MarqueeText(
                    text = version.platformFileName(),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = releaseType.color.copy(alpha = 0.18f),
                        contentColor = releaseType.color
                    ) {
                        Text(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            text = stringResource(releaseType.textRes),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Text(
                        text = "${
                            getTimeAgo(
                                context = context,
                                pastInstant = version.platformDatePublished()
                            )
                        } • ${Formatter.formatShortFileSize(context, version.platformFileSize())}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
            Button(onClick = onDownload) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    painter = painterResource(R.drawable.ic_download_2_outlined),
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.generic_download))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooserDropdown(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        modifier = modifier,
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it }
    ) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            value = options.getOrNull(selectedIndex).orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(text = label) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            shape = MaterialTheme.shapes.large,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = cardColor(true),
                unfocusedContainerColor = cardColor(true),
                disabledContainerColor = cardColor(true),
                disabledTextColor = onCardColor().copy(alpha = 0.6f),
                focusedTextColor = onCardColor(),
                unfocusedTextColor = onCardColor(),
                focusedLabelColor = onCardColor().copy(alpha = 0.8f),
                unfocusedLabelColor = onCardColor().copy(alpha = 0.8f)
            ),
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(text = option) },
                    onClick = {
                        onSelect(index)
                        expanded = false
                    }
                )
            }
        }
    }
}
