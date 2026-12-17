/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ui.screens.content.download.addon.elements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R

/** Return a safe zero-based API offset, or null for invalid/overflowing input. */
internal fun resourcePageOffset(number: Int, limit: Int): Int? {
    if (number < 1 || limit < 1) return null
    val offset = (number.toLong() - 1) * limit.toLong()
    return if (offset > Int.MAX_VALUE) null else offset.toInt()
}

/** Up to three nearby pages; ellipses lead to an explicit jump dialog. */
internal fun visibleResourcePages(current: Int, total: Int): List<Int> {
    if (total <= 0) return listOf(current.coerceAtLeast(1))
    val page = current.coerceIn(1, total)
    return ((page - 1).coerceAtLeast(1)..(page.toLong() + 1).coerceAtMost(total.toLong()).toInt()).toList()
}

@Composable
internal fun ResourcePagination(page: AddonPage, compact: Boolean, onNavigate: (Int) -> Unit) {
    var jump by remember { mutableStateOf(false) }
    val current = page.pageNumber.coerceAtLeast(1)
    val total = page.totalPage
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        IconButton(onClick = { onNavigate(current - 1) }, enabled = current > 1, modifier = Modifier.size(36.dp)) {
            Icon(painterResource(R.drawable.ic_arrow_left_rounded), stringResource(R.string.download_addon_result_previous_page))
        }
        if (!compact && total > 0 && current > 2) {
            PageButton(1, false) { onNavigate(1) }
            if (current > 3) PageEllipsis { jump = true }
        }
        val pages = if (compact) listOf(current) else visibleResourcePages(current, total)
        pages.forEach { number ->
            PageButton(number, number == current) { if (number == current) jump = true else onNavigate(number) }
        }
        if (!compact && total > 0 && current < total - 1) {
            if (current < total - 2) PageEllipsis { jump = true }
            PageButton(total, false) { onNavigate(total) }
        }
        if (compact && total > 0) PageEllipsis { jump = true }
        IconButton(onClick = { onNavigate(current + 1) }, enabled = current < Int.MAX_VALUE && !page.isLastPage && (total <= 0 || current < total), modifier = Modifier.size(36.dp)) {
            Icon(painterResource(R.drawable.ic_arrow_right_rounded), stringResource(R.string.download_addon_result_next_page))
        }
    }
    if (jump && total > 0) {
        var input by remember(current) { mutableStateOf(current.toString()) }
        val number = input.toIntOrNull()
        AlertDialog(onDismissRequest = { jump = false }, title = { Text(stringResource(R.string.resource_pagination_jump)) },
            text = {
                OutlinedTextField(value = input, onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) input = it },
                    label = { Text(stringResource(R.string.resource_pagination_range, total)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            },
            confirmButton = { TextButton(enabled = number != null && number in 1..total, onClick = {
                if (number != null && number != current) onNavigate(number)
                jump = false
            }) { Text(stringResource(R.string.resource_pagination_go)) } },
            dismissButton = { TextButton(onClick = { jump = false }) { Text(stringResource(R.string.generic_cancel)) } })
    }
}

@Composable
private fun PageButton(number: Int, active: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.sizeIn(minWidth = 34.dp, minHeight = 34.dp)
        .semantics { role = Role.Button; selected = active },
        shape = RoundedCornerShape(8.dp), color = if (active) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        border = if (active) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(number.toString(), style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun PageEllipsis(onClick: () -> Unit) {
    val description = stringResource(R.string.resource_pagination_jump)
    TextButton(onClick = onClick, modifier = Modifier.size(34.dp).semantics { contentDescription = description },
        contentPadding = PaddingValues(0.dp)) { Text("…") }
}
