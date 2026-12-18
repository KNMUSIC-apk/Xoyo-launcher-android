/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ui.screens.content.download.addon.elements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.components.OwnOutlinedTextField
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor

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

/**
 * Điều hướng trang, luôn nằm trên cùng hàng với tab nguồn và ô tìm kiếm.
 * Toàn bộ nút được bọc trong một viên pill cao [SearchTopBarHeight] cùng màu
 * thẻ với hai khối còn lại, nên hàng trên cùng nhìn như một thanh công cụ thống nhất.
 * Ở chế độ gọn chỉ hiện trang hiện tại và tổng số trang ("1 / 50"); chạm vào
 * số trang hiện tại hoặc dấu "…" sẽ mở hộp thoại nhập số trang.
 */
@Composable
internal fun ResourcePagination(page: AddonPage, compact: Boolean, onNavigate: (Int) -> Unit) {
    var jump by remember { mutableStateOf(false) }
    val current = page.pageNumber.coerceAtLeast(1)
    val total = page.totalPage
    Surface(
        shape = CircleShape,
        color = cardColor(true),
        contentColor = onCardColor(),
        modifier = Modifier.height(SearchTopBarHeight)
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            PageArrow(
                icon = R.drawable.ic_arrow_left_rounded,
                description = stringResource(R.string.download_addon_result_previous_page),
                enabled = current > 1
            ) { onNavigate(current - 1) }
            if (!compact && total > 0 && current > 2) {
                PageButton(1, false) { onNavigate(1) }
                if (current > 3) PageEllipsis { jump = true }
            }
            val pages = if (compact) listOf(current) else visibleResourcePages(current, total)
            pages.forEach { number ->
                PageButton(number, number == current) { if (number == current) jump = true else onNavigate(number) }
            }
            if (compact && total > 1) {
                Text(
                    text = "/$total",
                    style = MaterialTheme.typography.labelMedium,
                    color = onCardColor().copy(alpha = 0.6f),
                    maxLines = 1,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
            if (!compact && total > 0 && current < total - 1) {
                if (current < total - 2) PageEllipsis { jump = true }
                PageButton(total, false) { onNavigate(total) }
            }
            PageArrow(
                icon = R.drawable.ic_arrow_right_rounded,
                description = stringResource(R.string.download_addon_result_next_page),
                enabled = current < Int.MAX_VALUE && !page.isLastPage && (total <= 0 || current < total)
            ) { onNavigate(current + 1) }
        }
    }
    if (jump && total > 0) {
        JumpToPageDialog(
            current = current,
            total = total,
            onDismiss = { jump = false },
            onConfirm = { number ->
                jump = false
                onNavigate(number)
            }
        )
    }
}

@Composable
private fun PageArrow(icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(40.dp)) {
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(icon),
            contentDescription = description
        )
    }
}

@Composable
private fun PageButton(number: Int, active: Boolean, onClick: () -> Unit) {
    val jumpDescription = stringResource(R.string.resource_pagination_jump)
    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(40.dp)
            .widthIn(min = 40.dp)
            .semantics {
                role = Role.Button
                selected = active
                if (active) contentDescription = jumpDescription
            },
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent,
        contentColor = onCardColor()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxHeight().padding(horizontal = 10.dp)
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = if (active) onCardColor() else onCardColor().copy(alpha = 0.7f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PageEllipsis(onClick: () -> Unit) {
    val description = stringResource(R.string.resource_pagination_jump)
    Surface(
        onClick = onClick,
        modifier = Modifier
            .height(40.dp)
            .widthIn(min = 36.dp)
            .semantics {
                role = Role.Button
                contentDescription = description
            },
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = onCardColor()
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxHeight()) {
            Text(
                text = "…",
                style = MaterialTheme.typography.labelLarge,
                color = onCardColor().copy(alpha = 0.7f),
                maxLines = 1
            )
        }
    }
}

/**
 * Hộp thoại nhập số trang: ô nhập bo góc lớn, chữ số căn giữa và đậm,
 * viền chuyển sang màu lỗi khi số nhập ngoài khoảng 1..total.
 * Bàn phím tự hiện, phím Go trên bàn phím cũng xác nhận được.
 */
@Composable
private fun JumpToPageDialog(
    current: Int,
    total: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var input by remember(current, total) { mutableStateOf(current.toString()) }
    val number = input.toIntOrNull()
    val valid = number != null && number in 1..total
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    fun confirm() {
        val target = number
        if (target == null || target !in 1..total) return // Giữ hộp thoại mở, ô nhập đã hiện trạng thái lỗi
        if (target != current) onConfirm(target) else onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(stringResource(R.string.resource_pagination_jump)) },
        text = {
            OwnOutlinedTextField(
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                value = input,
                onValueChange = { if (it.length <= 9 && it.all(Char::isDigit)) input = it },
                label = { Text(stringResource(R.string.resource_pagination_range, total)) },
                isError = !valid,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { confirm() })
            )
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { confirm() }) {
                Text(stringResource(R.string.resource_pagination_go))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.generic_cancel)) }
        }
    )
}
