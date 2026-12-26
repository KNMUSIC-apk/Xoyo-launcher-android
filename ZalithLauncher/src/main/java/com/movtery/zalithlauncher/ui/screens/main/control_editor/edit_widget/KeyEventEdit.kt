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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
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
    var editingEvent by remember { mutableStateOf<ClickEvent?>(null) }
    var editingOccurrence by remember { mutableIntStateOf(0) }
    val scrollState = rememberLazyListState()

    // 执行链：保持 clickEvents 中的相对顺序
    val sequence = provider.clickEvents.filter { it.isSequenceEvent() }

    // 每行一个稳定且唯一的键（含参数与第几次出现），相同事件重复时互不冲突
    val itemKeys = remember(sequence) {
        val seen = mutableMapOf<String, Int>()
        sequence.map { e ->
            val base = "${e.type.name}:${e.key}:${e.repeatCount}:${e.delayMs}"
            val occ = seen.getOrDefault(base, 0)
            seen[base] = occ + 1
            "$base#$occ"
        }
    }

    var draggedSeqIndex by remember { mutableIntStateOf(-1) }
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
        userScrollEnabled = draggedSeqIndex < 0,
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
            key = { index, _ -> itemKeys[index] }
        ) { index, event ->
            val isDragged = draggedSeqIndex == index
            // 该行之前相同事件的个数，删除时只删这一次出现
            val occurrence = sequence.subList(0, index)
                .count { it.type == event.type && it.key == event.key }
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
                                draggedSeqIndex = index
                                dragOffsetY = 0f
                            },
                            onDragEnd = {
                                draggedSeqIndex = -1
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                draggedSeqIndex = -1
                                dragOffsetY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetY += dragAmount.y
                                val pitch = itemHeightPx + spacingPx
                                if (pitch > 0f) {
                                    // 每次实时读取最新的链，避免拖动中顺序变化后用旧列表交换
                                    // 按序号在完整列表中交换，重复事件也能正确拖动
                                    while (dragOffsetY > pitch) {
                                        val fullIndices = provider.clickEvents.withIndex()
                                            .filter { it.value.isSequenceEvent() }
                                            .map { it.index }
                                        val current = draggedSeqIndex
                                        if (current < 0 || current >= fullIndices.lastIndex) break
                                        provider.onSwapEventsAt(
                                            fullIndices[current],
                                            fullIndices[current + 1]
                                        )
                                        draggedSeqIndex = current + 1
                                        dragOffsetY -= pitch
                                    }
                                    while (dragOffsetY < -pitch) {
                                        val fullIndices = provider.clickEvents.withIndex()
                                            .filter { it.value.isSequenceEvent() }
                                            .map { it.index }
                                        val current = draggedSeqIndex
                                        if (current <= 0) break
                                        provider.onSwapEventsAt(
                                            fullIndices[current],
                                            fullIndices[current - 1]
                                        )
                                        draggedSeqIndex = current - 1
                                        dragOffsetY += pitch
                                    }
                                }
                            }
                        )
                    },
                index = index,
                event = event,
                selected = isDragged,
                onClick = {
                    editingEvent = event
                    editingOccurrence = occurrence
                },
                onDelete = {
                    provider.onRemoveEventOccurrence(event, occurrence)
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
                val event = if (selectedKey in MOUSE_BUTTON_KEYS) {
                    ClickEvent(type = ClickEvent.Type.LauncherEvent, key = selectedKey)
                } else {
                    ClickEvent(type = ClickEvent.Type.Key, key = selectedKey)
                }
                // 允许添加相同事件作为新的行（不去重）
                provider.onAppendEvent(event)
                showKeyboard = false
            }
        )
    }

    editingEvent?.let { target ->
        // 用出现序号区分相同事件的每一行，避免两行弹窗状态串扰
        var repeatText by remember(target, editingOccurrence) {
            mutableStateOf(target.repeatCount.toString())
        }
        var delayText by remember(target, editingOccurrence) {
            mutableStateOf(target.delayMs.toString())
        }
        AlertDialog(
            onDismissRequest = { editingEvent = null },
            title = {
                Text(text = sequenceEventLabel(target))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = repeatText,
                        onValueChange = { value ->
                            repeatText = value.filter { it.isDigit() }.take(3)
                        },
                        label = {
                            Text(text = stringResource(R.string.control_editor_edit_event_step_repeat))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = delayText,
                        onValueChange = { value ->
                            delayText = value.filter { it.isDigit() }.take(6)
                        },
                        label = {
                            Text(text = stringResource(R.string.control_editor_edit_event_step_delay))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = stringResource(R.string.control_editor_edit_event_step_repeat_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val repeat = repeatText.toIntOrNull()?.coerceIn(1, 999) ?: 1
                        val delay = delayText.toIntOrNull()?.coerceIn(0, 60000) ?: 0
                        provider.onReplaceEventOccurrence(
                            target,
                            editingOccurrence,
                            target.copy(repeatCount = repeat, delayMs = delay)
                        )
                        editingEvent = null
                    }
                ) {
                    Text(text = stringResource(R.string.generic_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingEvent = null }
                ) {
                    Text(text = stringResource(R.string.generic_cancel))
                }
            }
        )
    }
}

@Composable
private fun sequenceEventLabel(event: ClickEvent): String {
    val keyName = remember(event.key) { ControlEventKeyName.getNameByKey(event.key) }
    return when {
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
}

@Composable
private fun EditSequenceItem(
    modifier: Modifier = Modifier,
    index: Int,
    event: ClickEvent,
    selected: Boolean = false,
    onClick: () -> Unit = {},
    onDelete: () -> Unit,
    color: Color = itemColor(false),
    contentColor: Color = onItemColor(),
) {
    val label = sequenceEventLabel(event)

    InfoLayoutItem(
        modifier = modifier,
        onClick = onClick,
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
        if (event.repeatCount > 1) {
            Text(
                text = "×${event.repeatCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (event.delayMs > 0) {
            Text(
                text = "${event.delayMs}ms",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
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
