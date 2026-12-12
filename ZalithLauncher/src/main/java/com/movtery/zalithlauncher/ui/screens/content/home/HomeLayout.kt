/* XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md) */

package com.movtery.zalithlauncher.ui.screens.content.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Kích thước phần sảnh sau khi trừ thanh trên, điều hướng, lề và nhãn cuối trang. */
internal class HomeLayout(
    width: Dp,
    height: Dp,
    titleLineHeight: Dp,
    twoLineHeight: Dp,
) {
    // Tên và mô tả mỗi mục chỉ chiếm hai dòng, kể cả khi có nhiều mod loader.
    val accountHeight = maxOf(48.dp, twoLineHeight + 12.dp)
    val rowHeight = maxOf(56.dp, twoLineHeight + 12.dp)
    private val headingHeight = titleLineHeight + TitleGap
    private val minVersionsHeight = headingHeight + rowHeight * 2
    private val minProfileHeight = 96.dp + accountHeight + AccountFramePadding * 2 - AccountOverlap
    private val minStackHeight = minProfileHeight + DividerHeight + minVersionsHeight

    // Trên điện thoại nằm ngang có ít chiều cao, đặt danh sách cạnh khung skin.
    val sideBySide = width >= 480.dp && height < minStackHeight
    val minHeight = if (sideBySide) maxOf(minProfileHeight, minVersionsHeight) else minStackHeight

    // Giới hạn theo số hàng trọn vẹn. Banner nhận phần còn lại, không phải ngược lại.
    private val listBudget = if (sideBySide) height - headingHeight else height * 0.35f
    val maxListHeight = rowHeight * (listBudget / rowHeight).toInt().coerceAtLeast(2)

    companion object {
        val AccountOverlap = 24.dp
        val AccountFramePadding = 8.dp
        val DividerHeight = 24.dp
        val TitleGap = 4.dp
    }
}
