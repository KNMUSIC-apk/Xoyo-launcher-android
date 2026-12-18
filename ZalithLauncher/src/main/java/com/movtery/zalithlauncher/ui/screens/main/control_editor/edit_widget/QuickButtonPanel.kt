/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ui.screens.main.control_editor.edit_widget

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.movtery.layer_controller.data.ButtonSize
import com.movtery.layer_controller.observable.ObservableNormalData
import com.movtery.zalithlauncher.R

/** Compact, non-modal editor for normal buttons; advanced controls remain in the full editor. */
@Composable
internal fun QuickButtonPanel(data: ObservableNormalData, onAdvanced: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.widthIn(max = 280.dp).fillMaxWidth(.43f).fillMaxHeight(.92f),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp, shadowElevation = 4.dp) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.control_editor_quick_name), style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(value = data.text.default, onValueChange = { data.text.default = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true)

            val size = data.buttonSize
            Text(stringResource(R.string.control_editor_quick_size), style = MaterialTheme.typography.labelLarge)
            when (size.type) {
                ButtonSize.Type.WrapContent -> Text(stringResource(R.string.control_editor_quick_wrap), style = MaterialTheme.typography.bodySmall)
                else -> {
                    val percentage = size.type == ButtonSize.Type.Percentage
                    Text(stringResource(if (percentage) R.string.control_editor_quick_percent else R.string.control_editor_quick_dp),
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        DimensionInput(
                            value = if (percentage) size.widthPercentage / 100f else size.widthDp,
                            min = if (percentage) 1f else 5f, max = if (percentage) 100f else 10000f,
                            modifier = Modifier.weight(1f), label = stringResource(R.string.control_editor_quick_width),
                            onValid = { value -> val current = data.buttonSize
                                if (current.type == ButtonSize.Type.Percentage) data.buttonSize = current.copy(widthPercentage = (value * 100).toInt().coerceIn(100, 10000))
                                else if (current.type == ButtonSize.Type.Dp) data.buttonSize = current.copy(widthDp = value)
                            })
                        Text("×")
                        DimensionInput(
                            value = if (percentage) size.heightPercentage / 100f else size.heightDp,
                            min = if (percentage) 1f else 5f, max = if (percentage) 100f else 10000f,
                            modifier = Modifier.weight(1f), label = stringResource(R.string.control_editor_quick_height),
                            onValid = { value -> val current = data.buttonSize
                                if (current.type == ButtonSize.Type.Percentage) data.buttonSize = current.copy(heightPercentage = (value * 100).toInt().coerceIn(100, 10000))
                                else if (current.type == ButtonSize.Type.Dp) data.buttonSize = current.copy(heightDp = value)
                            })
                    }
                }
            }
            Text(stringResource(R.string.control_editor_quick_mapping), style = MaterialTheme.typography.labelLarge)
            Text(if (data.clickEvents.isEmpty()) stringResource(R.string.generic_unspecified) else data.clickEvents.joinToString(" + ") { it.key },
                style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onAdvanced, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.control_editor_quick_full_editor))
            }
            QuickSwitch(stringResource(R.string.control_editor_edit_event_swipple), data.isSwipple) { data.isSwipple = it }
            QuickSwitch(stringResource(R.string.control_editor_edit_event_penetrable), data.isPenetrable) { data.isPenetrable = it }
            QuickSwitch(stringResource(R.string.control_editor_edit_event_toggleable), data.isToggleable) { data.isToggleable = it }
        }
    }
}

@Composable
private fun QuickSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DimensionInput(value: Float, min: Float, max: Float, modifier: Modifier, label: String, onValid: (Float) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(value.toString()) }
    LaunchedEffect(value, focused) { if (!focused) text = value.toString() }
    val parsed = text.toFloatOrNull()
    OutlinedTextField(value = text, onValueChange = { next ->
        if (next.length <= 12) {
            text = next
            next.toFloatOrNull()?.takeIf { it.isFinite() && it in min..max }?.let(onValid)
        }
    }, modifier = modifier.onFocusChanged { focused = it.isFocused }, singleLine = true,
        isError = focused && (parsed == null || !parsed.isFinite() || parsed !in min..max),
        label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}
