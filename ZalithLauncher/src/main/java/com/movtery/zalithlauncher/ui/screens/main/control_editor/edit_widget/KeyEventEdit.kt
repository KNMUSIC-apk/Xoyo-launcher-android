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

package com.movtery.zalithlauncher.ui.screens.main.control_editor.edit_widget

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.movtery.inputmap.keycodes.ControlEventKeyName
import com.movtery.inputmap.keycodes.ControlEventKeycode
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.layer_controller.observable.ObservableClickEventsProvider
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.components.IconButton
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.control.Keyboard
import com.movtery.zalithlauncher.ui.screens.main.control_editor.InfoLayoutItem
import com.movtery.zalithlauncher.ui.screens.main.control_editor.InfoLayoutTextItem
import com.movtery.zalithlauncher.ui.theme.itemColor
import com.movtery.zalithlauncher.ui.theme.onItemColor
import kotlin.math.roundToInt

/** 鼠标按钮事件键 */
private val MOUSE_BUTTON_KEYS = setOf(
    ControlEventKeycode.GLFW_MOUSE_BUTTON_LEFT,
    ControlEventKeycode.GLFW_MOUSE_BUTTON_MIDDLE,
    ControlEventKeycode.GLFW_MOUSE_BUTTON_RIGHT
)

/**
 * 按键与鼠标按钮构成一条执行链：
 * 在列表中的先后顺序就是实际执行顺序（从上到下）。
 */
private fun ClickEvent.isSequenceEvent(): Boolean =
    type == ClickEvent.Type.Key ||
        (type == ClickEvent.Type.LauncherEvent && key in MOUSE_BUTTON_KEYS)

/**
 * 按键事件编辑：以有序链的形式展示键与鼠标按钮，
 * 长按某一项并上下拖动即可改变它的执行顺序。
 */
@Composable
fun KeyEventEdit(
    provider: ObservableClickEventsProvider,
    modifier: Modifier = Modifier,
    containerColor: Color = itemColor(false),
    contentColor: Color = onItemColor(),
) {
    var showKeyboard by remember { mutableStateOf(false) }
    val scrollState = rememberLazyListState()

    // 执行链：保持 clickEvents 中的相对顺序
    val sequence = provider.clickEvents.filter { it.isSequenceEvent() }

    var draggedEvent by remember { mutableStateOf<ClickEvent?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val spacingPx = remember(density) { with(density) { 12.dp.toPx() } }

    LazyColumn(
        modifier = Modifier
            .nonInteractiveScrollbar(
                state = scrollState.scrollIndicatorState!!,
                orientation = Orientation.Vertical,
            )
            .then(modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        state = scrollState,
        userScrollEnabled = draggedEvent == null,
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // 添加按键
                InfoLayoutTextItem(
                    modifier = Modifier.fillMaxWidth(),
                    title = stringResource(R.string.control_editor_edit_event_key_new),
                    onClick = {
                        showKeyboard = true
                    },
                    color = containerColor,
                    contentColor = contentColor,
                    showArrow = false
                )

                // 添加鼠标左右键
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InfoLayoutItem(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            provider.onAddEvent(
                                ClickEvent(
                                    type = ClickEvent.Type.LauncherEvent,
                                    key = ControlEventKeycode.GLFW_MOUSE_BUTTON_LEFT
                                )
                            )
                        },
                        color = containerColor,
                        contentColor = contentColor
                    ) {
                        Text(
                            text = stringResource(R.string.control_editor_edit_event_launcher_mouse_left),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    InfoLayoutItem(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            provider.onAddEvent(
                                ClickEvent(
                                    type = ClickEvent.Type.LauncherEvent,
                                    key = ControlEventKeycode.GLFW_MOUSE_BUTTON_RIGHT
                                )
                            )
                        },
                        color = containerColor,
                        contentColor = contentColor
                    ) {
                        Text(
                            text = stringResource(R.string.control_editor_edit_event_launcher_mouse_right),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.control_editor_edit_event_sequence_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.7f)
                )
            }
        }

        if (sequence.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.control_editor_edit_event_sequence_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.7f)
                )
            }
        }

        itemsIndexed(
            items = sequence,
            key = { _, event -> "${event.type.name}:${event.key}" }
        ) { index, event ->
            val isDragged = draggedEvent == event
            EditSequenceItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { itemHeightPx = it.size.height.toFloat() }
                    .zIndex(if (isDragged) 1f else 0f)
                    .offset {
                        IntOffset(0, if (isDragged) dragOffsetY.roundToInt() else 0)
                    }
                    .pointerInput(event) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggedEvent = event
                                dragOffsetY = 0f
                            },
                            onDragEnd = {
                                draggedEvent = null
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                draggedEvent = null
                                dragOffsetY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetY += dragAmount.y
                                val pitch = itemHeightPx + spacingPx
                                if (pitch > 0f) {
                                    // 每次实时读取最新的链，避免拖动中顺序变化后用旧列表交换
                                    while (dragOffsetY > pitch) {
                                        val live = provider.clickEvents.filter { it.isSequenceEvent() }
                                        val currentIndex = live.indexOf(event)
                                        if (currentIndex < 0 || currentIndex >= live.lastIndex) break
                                        provider.onSwapEvents(
                                            live[currentIndex],
                                            live[currentIndex + 1]
                                        )
                                        dragOffsetY -= pitch
                                    }
                                    while (dragOffsetY < -pitch) {
                                        val live = provider.clickEvents.filter { it.isSequenceEvent() }
                                        val currentIndex = live.indexOf(event)
                                        if (currentIndex <= 0) break
                                        provider.onSwapEvents(
                                            live[currentIndex],
                                            live[currentIndex - 1]
                                        )
                                        dragOffsetY += pitch
                                    }
                                }
                            }
                        )
                    },
                index = index,
                event = event,
                selected = isDragged,
                onDelete = {
                    provider.onRemoveEvent(event)
                },
                color = containerColor,
                contentColor = contentColor,
            )
        }
    }

    if (showKeyboard) {
        Keyboard(
            onDismissRequest = {
                showKeyboard = false
            },
            isTapMode = true,
            onTap = { selectedKey ->
                val event = ClickEvent(type = ClickEvent.Type.Key, key = selectedKey)
                provider.onAddEvent(event)
                showKeyboard = false
            }
        )
    }
}

@Composable
private fun EditSequenceItem(
    modifier: Modifier = Modifier,
    index: Int,
    event: ClickEvent,
    selected: Boolean = false,
    onDelete: () -> Unit,
    color: Color = itemColor(false),
    contentColor: Color = onItemColor(),
) {
    val keyName = remember(event.key) { ControlEventKeyName.getNameByKey(event.key) }
    val label = when {
        event.type == ClickEvent.Type.Key ->
            stringResource(R.string.control_editor_edit_event_key_value, keyName ?: event.key)
        event.key == ControlEventKeycode.GLFW_MOUSE_BUTTON_LEFT ->
            stringResource(R.string.control_editor_edit_event_launcher_mouse_left)
        event.key == ControlEventKeycode.GLFW_MOUSE_BUTTON_MIDDLE ->
            stringResource(R.string.control_editor_edit_event_launcher_mouse_middle)
        event.key == ControlEventKeycode.GLFW_MOUSE_BUTTON_RIGHT ->
            stringResource(R.string.control_editor_edit_event_launcher_mouse_right)
        else -> event.key
    }

    InfoLayoutItem(
        modifier = modifier,
        onClick = {},
        selected = selected,
        color = color,
        contentColor = contentColor
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_drag_handle),
            contentDescription = null
        )
        Text(
            text = (index + 1).toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MarqueeText(
                text = label,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        IconButton(
            onClick = onDelete
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_delete_outlined),
                contentDescription = stringResource(R.string.generic_delete)
            )
        }
    }
}
