/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.content.download.addon.elements

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import com.movtery.zalithlauncher.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.movtery.layer_controller.utils.animateShapeAsState
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.download.addon.platform.Platform
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformDisplayLabel
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformFilterCode
import com.movtery.zalithlauncher.game.download.addon.platform.PlatformSortField
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.ui.components.LittleTextLabel
import com.movtery.zalithlauncher.ui.components.OwnOutlinedTextField
import com.movtery.zalithlauncher.ui.screens.content.elements.backgroundGlass
import com.movtery.zalithlauncher.ui.theme.MotionPrefs
import com.movtery.zalithlauncher.ui.theme.XoyoMotion
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.ui.theme.pressScale
import com.movtery.zalithlauncher.utils.animation.getAnimateTween
import org.jackhuang.hmcl.addon.AddonProjectInfo

/** Chiều rộng mỗi ô lọc trên thanh lọc ngang. Các mục tải về dùng chung chiều rộng này. */
val SearchFilterItemWidth: Dp = 240.dp

/** Ô tên và ô tìm kiếm rộng hơn các ô khác một chút. */
private val SearchFilterWideWidth: Dp = 300.dp

/** Khoảng cách giữa các ô lọc trên thanh lọc ngang. */
private val SearchFilterGap: Dp = 10.dp

/**
 * Chiều cao chung của hàng trên cùng: tab nguồn, ô tìm kiếm và chuyển trang
 * đều cao đúng mức này để ba khối thẳng hàng, không khối nào nổi cao/thấp hơn.
 * Chiều cao 56.dp cũng là chiều cao tối thiểu mặc định của OutlinedTextField.
 */
internal val SearchTopBarHeight: Dp = 56.dp

/**
 * 搜索资源过滤器UI
 *
 * XOYO: bố cục theo ảnh tham chiếu của người dùng.
 * Hàng trên là hai tab nguồn tài nguyên (Modrinth / CurseForge) cùng ô tìm kiếm.
 * Hàng dưới là các viên lọc gọn, tự cuộn ngang khi màn hình hẹp.
 * @param enablePlatform 是否允许更改目标平台
 * @param searchPlatform 目标平台
 * @param searchName 搜索名称
 * @param searchedMcMods 搜索得到的 MCMOD 项目
 * @param searchedVersions 搜索得到的Minecraft版本号
 * @param gameVersion 游戏版本
 * @param sortField 排序方式
 * @param allCategories 可用资源类别列表
 * @param categories 已选择的资源类别
 * @param enableModLoader 是否启用模组加载器过滤
 * @param modloaders 可用模组加载器列表
 * @param modloader 模组加载器
 * @param onModLoaderChange 模组加载器变更时
 * @param extraFilter 额外的过滤器UI, ví dụ nút nhập modpack
 */
@Composable
fun SearchFilter(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    enablePlatform: Boolean = true,
    searchPlatform: Platform,
    onPlatformChange: (Platform) -> Unit = {},
    searchName: String,
    onSearchNameChange: (String) -> Unit = {},
    onSearch: () -> Unit,
    searchedMcMods: List<AddonProjectInfo>,
    searchedVersions: List<String>,
    gameVersion: String,
    onGameVersionChange: (String) -> Unit = {},
    sortField: PlatformSortField,
    onSortFieldChange: (PlatformSortField) -> Unit = {},
    allCategories: List<PlatformFilterCode>,
    categories: List<PlatformFilterCode>,
    onCategoryChanged: (List<PlatformFilterCode>) -> Unit = {},
    enableModLoader: Boolean = true,
    modloaders: List<PlatformDisplayLabel> = emptyList(),
    modloader: PlatformDisplayLabel? = null,
    onModLoaderChange: (PlatformDisplayLabel?) -> Unit = {},
    extraFilter: (@Composable () -> Unit)? = null,
    pagination: (@Composable (Boolean) -> Unit)? = null
) {
    val categoryLabels = categories.map { stringResource(it.getDisplayName()) }
    val autoLabel = stringResource(R.string.download_addon_filter_auto)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(SearchFilterGap)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isNarrow = this.maxWidth < 650.dp
            val compact = this.maxWidth < 1000.dp
            // Hàng trên cùng: tab nguồn, ô tìm kiếm và chuyển trang nằm trên một hàng duy nhất.
            // Ô tìm kiếm chiếm phần rộng còn lại, chuyển trang không xuống hàng dưới.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (enablePlatform) {
                    PlatformSourceTabs(
                        searchPlatform = searchPlatform,
                        onPlatformChange = onPlatformChange,
                        compact = isNarrow
                    )
                }
                SearchNameField(
                    modifier = Modifier.weight(1f), value = searchName,
                    onValueChange = onSearchNameChange, onSearch = onSearch, suggestions = searchedMcMods
                )
                pagination?.invoke(compact)
            }
        }

        //Các viên lọc, tự cuộn ngang khi không đủ chỗ
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            //Phiên bản game sẽ nhận tài nguyên (đổi ở danh sách phiên bản)
            InstanceLabel()

            FilterPill(
                title = stringResource(R.string.download_addon_filter_category),
                value = categoryLabels.joinToString(", ")
                    .ifBlank { stringResource(R.string.download_addon_filter_all) },
                highlight = categories.isNotEmpty()
            ) { dismiss ->
                DropdownMenuItem(
                    text = { FilterMenuItemText(stringResource(R.string.download_addon_filter_all), categories.isEmpty()) },
                    onClick = {
                        onCategoryChanged(emptyList())
                        dismiss()
                    }
                )
                allCategories.forEach { category ->
                    val selected = categories.contains(category)
                    DropdownMenuItem(
                        text = { FilterMenuItemText(stringResource(category.getDisplayName()), selected) },
                        leadingIcon = {
                            Checkbox(checked = selected, onCheckedChange = null)
                        },
                        onClick = {
                            onCategoryChanged(
                                if (selected) categories - category else categories + category
                            )
                        }
                    )
                }
            }

            FilterPill(
                title = stringResource(R.string.download_addon_filter_game_version),
                value = gameVersion.ifBlank { autoLabel },
                highlight = gameVersion.isNotBlank()
            ) { dismiss ->
                DropdownMenuItem(
                    text = { FilterMenuItemText(autoLabel, gameVersion.isBlank()) },
                    trailingIcon = { if (gameVersion.isBlank()) SelectedFilterCheck() },
                    onClick = {
                        onGameVersionChange("")
                        onSearch()
                        dismiss()
                    }
                )
                searchedVersions.forEach { version ->
                    DropdownMenuItem(
                        text = { FilterMenuItemText(version, version == gameVersion) },
                        trailingIcon = { if (version == gameVersion) SelectedFilterCheck() },
                        onClick = {
                            onGameVersionChange(version)
                            onSearch()
                            dismiss()
                        }
                    )
                }
            }

            if (enableModLoader) {
                FilterPill(
                    title = stringResource(R.string.download_addon_filter_modloader),
                    value = modloader?.getDisplayName() ?: autoLabel,
                    highlight = modloader != null
                ) { dismiss ->
                    DropdownMenuItem(
                        text = { FilterMenuItemText(autoLabel, modloader == null) },
                        trailingIcon = { if (modloader == null) SelectedFilterCheck() },
                        onClick = {
                            onModLoaderChange(null)
                            dismiss()
                        }
                    )
                    modloaders.forEach { item ->
                        DropdownMenuItem(
                            text = { FilterMenuItemText(item.getDisplayName(), item == modloader) },
                            trailingIcon = { if (item == modloader) SelectedFilterCheck() },
                            onClick = {
                                onModLoaderChange(item)
                                dismiss()
                            }
                        )
                    }
                }
            }

            FilterPill(
                title = stringResource(R.string.sort_by),
                value = stringResource(sortField.getDisplayName())
            ) { dismiss ->
                PlatformSortField.entries.forEach { field ->
                    DropdownMenuItem(
                        text = { FilterMenuItemText(stringResource(field.getDisplayName()), field == sortField) },
                        trailingIcon = { if (field == sortField) SelectedFilterCheck() },
                        onClick = {
                            if (field != sortField) onSortFieldChange(field)
                            dismiss()
                        }
                    )
                }
            }

            extraFilter?.invoke()
        }
    }
}

/**
 * Hai tab nguồn tài nguyên: Modrinth và CurseForge
 */
@Composable
private fun PlatformSourceTabs(
    searchPlatform: Platform,
    onPlatformChange: (Platform) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier.height(SearchTopBarHeight),
        shape = CircleShape,
        color = cardColor(true),
        contentColor = onCardColor()
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Platform.entries.forEach { platform ->
                val selected = platform == searchPlatform
                Surface(
                    modifier = Modifier.fillMaxHeight(),
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    } else {
                        Color.Transparent
                    },
                    contentColor = onCardColor(),
                    onClick = {
                        if (!selected) onPlatformChange(platform)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight().padding(horizontal = if (compact) 10.dp else 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            modifier = Modifier.size(16.dp),
                            painter = painterResource(platform.getDrawable()),
                            contentDescription = platform.displayName
                        )
                        if (!compact) Text(
                            modifier = Modifier.alpha(if (selected) 1f else 0.7f),
                            text = platform.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Ô tìm kiếm bo tròn, có biểu tượng kính lúp và gợi ý tên dự án
 */
@Composable
private fun SearchNameField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    suggestions: List<AddonProjectInfo>,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val showSuggestions = isFocused && suggestions.isNotEmpty()

    ExposedDropdownMenuBox(
        expanded = showSuggestions,
        onExpandedChange = {
            focusManager.clearFocus(false)
        }
    ) {
        OwnOutlinedTextField(
            modifier = modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                .height(SearchTopBarHeight),
            value = value,
            onValueChange = onValueChange,
            shape = CircleShape,
            placeholder = {
                Text(
                    text = stringResource(R.string.download_addon_filter_search_name),
                    style = MaterialTheme.typography.labelLarge,
                    color = onCardColor().copy(alpha = 0.55f)
                )
            },
            leadingIcon = {
                Icon(
                    modifier = Modifier.size(20.dp).alpha(0.7f),
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null
                )
            },
            trailingIcon = {
                if (value.isNotEmpty()) {
                    IconButton(
                        onClick = { onValueChange("") }
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp).alpha(0.7f),
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.generic_clear)
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = cardColor(true),
                unfocusedContainerColor = cardColor(true)
            ),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Search
            ),
            keyboardActions = KeyboardActions(
                onSearch = {
                    onSearch()
                }
            ),
            interactionSource = interactionSource
        )

        ExposedDropdownMenu(
            expanded = showSuggestions,
            onDismissRequest = {
                focusManager.clearFocus(false)
            },
            modifier = Modifier.heightIn(max = 280.dp)
        ) {
            suggestions.forEach { item ->
                DropdownMenuItem(
                    text = {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = item.mainName(),
                                style = MaterialTheme.typography.labelMedium
                            )
                            //英文名/次要名称
                            if (item.subName().isNotBlank()) {
                                Text(
                                    modifier = Modifier.alpha(0.7f),
                                    text = item.subName(),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    },
                    onClick = {
                        onValueChange(item.subName().ifEmpty { item.abbrName() })
                        onSearch()
                        focusManager.clearFocus(false)
                    }
                )
            }
        }
    }
}

/**
 * Viên ghi phiên bản game sẽ nhận tài nguyên
 */
@Composable
private fun InstanceLabel(modifier: Modifier = Modifier) {
    val currentVersion by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val instanceName = remember(currentVersion) {
        currentVersion?.getVersionInfo()?.let { info ->
            listOfNotNull(
                info.minecraftVersion.takeIf { it.isNotBlank() },
                info.loaderInfos.firstOrNull()?.loader?.displayName
            ).joinToString(" ")
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = cardColor(true),
        contentColor = onCardColor(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                modifier = Modifier.alpha(0.65f),
                text = stringResource(R.string.download_addon_filter_instance),
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                text = instanceName ?: stringResource(R.string.download_addon_filter_none),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Viên lọc có menu xổ xuống
 * @param highlight đang có giá trị lọc khác mặc định
 * @param menuContent nội dung menu, gọi `dismiss` để đóng menu
 */
@Composable
private fun FilterPill(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    menuContent: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) -180f else 0f,
        animationSpec = XoyoMotion.bouncy(),
        label = "filterPillChevron"
    )

    Box(modifier = modifier) {
        // Theo mẫu Select: khung bo góc với viền rõ (border-input), nhấn bằng lò xo đàn hồi.
        Surface(
            modifier = Modifier.pressScale(interactionSource, enabled = MotionPrefs.spec.loops),
            interactionSource = interactionSource,
            shape = RoundedCornerShape(12.dp),
            color = if (highlight) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            } else {
                cardColor(true)
            },
            contentColor = onCardColor(),
            border = BorderStroke(
                1.dp,
                if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            ),
            onClick = { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    modifier = Modifier.alpha(0.65f),
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
                Text(
                    modifier = Modifier.widthIn(max = 150.dp),
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    modifier = Modifier.size(18.dp).alpha(0.7f).rotate(chevronRotation),
                    painter = painterResource(R.drawable.ic_arrow_drop_down_rounded),
                    contentDescription = null
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 160.dp, max = 280.dp).heightIn(max = 280.dp),
            shape = RoundedCornerShape(12.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp
        ) {
            menuContent { expanded = false }
        }
    }
}



@Composable
private fun SelectedFilterCheck() {
    val scale = remember { Animatable(0.3f) }
    LaunchedEffect(Unit) {
        scale.animateTo(targetValue = 1f, animationSpec = XoyoMotion.bouncy())
    }
    Icon(
        painter = painterResource(R.drawable.ic_check),
        contentDescription = null,
        modifier = Modifier.size(18.dp).graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            alpha = scale.value.coerceIn(0f, 1f)
        }
    )
}

/** Chữ của mục chọn trong menu lọc: mục đang chọn có nền mờ như `focus:bg-foreground/10` của SelectItem. */
@Composable
private fun FilterMenuItemText(text: String, selected: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                else Color.Transparent
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = text, maxLines = 1)
    }
}

enum class FilterSelectionMode {
    /**
     * 一次性只能选择一个项
     */
    Single,

    /**
     * 支持选择更多项
     */
    Multiple
}

@Composable
private fun <E> SuggestionsText(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    onSearch: () -> Unit,
    suggestions: List<E>,
    suggestionLabel: @Composable FlowRowScope.(E) -> Unit,
    onSuggestionClick: (E) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused = interactionSource.collectIsFocusedAsState().value
    val showSuggestions = isFocused && suggestions.isNotEmpty()
    ExposedDropdownMenuBox(
        expanded = showSuggestions,
        onExpandedChange = {
            focusManager.clearFocus(false)
        }
    ) {
        val fieldShape by animateShapeAsState(
            if (showSuggestions) RoundedCornerShape(
                topStart = 16.0.dp, topEnd = 16.0.dp,
                bottomStart = 0.dp, bottomEnd = 0.dp
            )
            else RoundedCornerShape(16.0.dp)
        )
        OwnOutlinedTextField(
            // Chiều rộng do người gọi quyết định (mặc định fillMaxWidth), để không ghi đè Modifier.width của thanh lọc
            modifier = modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            value = value,
            onValueChange = onValueChange,
            shape = fieldShape,
            label = {
                Text(text = label)
            },
            trailingIcon = {
                IconButton(
                    onClick = onSearch
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = stringResource(R.string.generic_search)
                    )
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Search
            ),
            keyboardActions = KeyboardActions(
                onSearch = {
                    onSearch()
                }
            ),
            interactionSource = interactionSource
        )

        ExposedDropdownMenu(
            expanded = showSuggestions,
            onDismissRequest = {
                focusManager.clearFocus(false)
            },
            modifier = Modifier.heightIn(max = 280.dp),
            shape = RoundedCornerShape(
                topStart = 0.dp, topEnd = 0.dp,
                bottomStart = 16.0.dp, bottomEnd = 16.0.dp,
            )
        ) {
            suggestions.forEach { item ->
                DropdownMenuItem(
                    text = {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            suggestionLabel(item)
                        }
                    },
                    onClick = {
                        onSuggestionClick(item)
                        focusManager.clearFocus(false)
                    }
                )
            }
        }
    }
}

/**
 * 基础过滤器UI，已经配置好合适的颜色和形状
 */
@Composable
fun BaseFilterLayout(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    influencedByBackground: Boolean = true,
    color: Color = cardColor(influencedByBackground),
    contentColor: Color = onCardColor(),
    blur: Int = LauncherSettings.backgroundBlur.state,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    @Composable
    fun Content() {
        Column(
            modifier = Modifier.backgroundGlass(blur, color, influencedByBackground)
        ) { content() }
    }

    if (onClick != null) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            contentColor = contentColor,
            onClick = onClick,
        ) { Content() }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            contentColor = contentColor,
        ) { Content() }
    }
}

/**
 * 列表过滤器UI
 */
@Composable
fun <E> FilterListLayout(
    title: String,
    items: List<E>,
    selectionMode: FilterSelectionMode,
    selectedItems: List<E>,
    onSelectionChange: (List<E>) -> Unit,
    getItemLabel: @Composable (E) -> String,
    modifier: Modifier = Modifier,
    selectedLabel: @Composable FlowRowScope.(E) -> Unit = { item ->
        LittleTextLabel(
            text = getItemLabel(item),
            shape = MaterialTheme.shapes.small
        )
    },
    itemLayout: @Composable (E) -> Unit = { item ->
        Text(
            text = getItemLabel(item),
            style = MaterialTheme.typography.labelMedium
        )
    },
    cancelable: Boolean = true,
    maxListHeight: Dp = 200.dp
) {
    var expanded by remember { mutableStateOf(false) }

    val selected = selectedItems.isNotEmpty()
    val isSingle = selectionMode == FilterSelectionMode.Single

    BaseFilterLayout(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            FilterHeader(
                title = title,
                expanded = expanded,
                selected = selected,
                selectedLabels = {
                    if (selectedItems.isEmpty()) {
                        LittleTextLabel(
                            text = stringResource(R.string.download_addon_filter_none),
                            shape = MaterialTheme.shapes.small
                        )
                    } else {
                        selectedItems.forEach { item ->
                            selectedLabel(item)
                        }
                    }
                },
                cancelable = cancelable,
                onExpandToggle = { expanded = !expanded },
                onClear = { onSelectionChange(emptyList()) }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = getAnimateTween()),
                exit = shrinkVertically(animationSpec = getAnimateTween()) + fadeOut()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxListHeight)
                        .padding(vertical = 4.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    items(items) { item ->
                        val isSelected = selectedItems.contains(item)
                        FilterListItem(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(all = 4.dp),
                            selected = isSelected,
                            selectionMode = selectionMode,
                            onCheckedChange = { checked ->
                                val newSelection = when {
                                    isSingle && checked -> listOf(item)
                                    !isSingle && checked -> selectedItems + item
                                    !isSingle && !checked -> selectedItems - item
                                    else -> emptyList()
                                }
                                onSelectionChange(newSelection)
                            },
                            itemLayout = {
                                itemLayout(item)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlatformListLayout(
    searchPlatform: Platform,
    onPlatformChange: (Platform) -> Unit,
    modifier: Modifier = Modifier
) {
    FilterListLayout(
        modifier = modifier,
        items = Platform.entries,
        selectionMode = FilterSelectionMode.Single,
        selectedItems = listOfNotNull(searchPlatform),
        onSelectionChange = { new ->
            new.first().takeIf { it != searchPlatform }?.let { value ->
                onPlatformChange(value)
            }
        },
        getItemLabel = { item ->
            item.displayName
        },
        selectedLabel = { item ->
            PlatformIdentifier(
                platform = item,
                shape = MaterialTheme.shapes.small
            )
        },
        itemLayout = { platform ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    modifier = Modifier.size(14.dp),
                    painter = painterResource(platform.getDrawable()),
                    contentDescription = platform.displayName
                )
                Text(
                    text = platform.displayName,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        },
        title = stringResource(R.string.download_addon_filter_search_platform),
        cancelable = false
    )
}

@Composable
private fun FilterHeader(
    title: String,
    expanded: Boolean,
    selected: Boolean,
    selectedLabels: @Composable FlowRowScope.() -> Unit,
    cancelable: Boolean,
    onExpandToggle: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .clickable(onClick = onExpandToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            FlowRow(
                modifier = Modifier.animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                content = selectedLabels
            )
        }

        Row(
            modifier = Modifier.padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val rotation by animateFloatAsState(
                targetValue = if (expanded) -180f else 0f,
                animationSpec = getAnimateTween()
            )
            Icon(
                modifier = Modifier
                    .size(28.dp)
                    .rotate(rotation),
                painter = painterResource(R.drawable.ic_arrow_drop_down_rounded),
                contentDescription = null
            )
            AnimatedVisibility(
                visible = selected && cancelable
            ) {
                IconButton(
                    onClick = {
                        if (selected && cancelable) onClear()
                    }
                ) {
                    Icon(
                        modifier = Modifier.size(20.dp),
                        painter = painterResource(R.drawable.ic_deselect),
                        contentDescription = stringResource(R.string.generic_clear)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterListItem(
    modifier: Modifier = Modifier,
    selected: Boolean,
    selectionMode: FilterSelectionMode,
    itemLayout: @Composable () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    val onClick = {
        val newValue = selectionMode != FilterSelectionMode.Multiple || !selected
        onCheckedChange(newValue)
    }

    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (selectionMode) {
            FilterSelectionMode.Single -> RadioButton(selected = selected, onClick = onClick)
            FilterSelectionMode.Multiple -> Checkbox(checked = selected, onCheckedChange = onCheckedChange)
        }
        itemLayout()
    }
}
