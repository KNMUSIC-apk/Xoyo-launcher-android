package com.movtery.zalithlauncher.ui.screens.content.home

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    @Test
    fun landscapePhoneLeavesTwoRowsBelowTheAccountAndDivider() {
        val height = 353.dp
        val layout = HomeLayout(843.dp, height, 24.dp, 36.dp)
        assertFalse(layout.sideBySide)
        assertTrue(layout.minHeight <= height)
        assertEquals(layout.rowHeight * 2, layout.maxListHeight)

        val profile = height - HomeLayout.DividerHeight - 24.dp - HomeLayout.TitleGap - layout.maxListHeight
        val banner = profile - layout.accountHeight - HomeLayout.AccountFramePadding * 2 + HomeLayout.AccountOverlap
        assertTrue(banner >= 96.dp)
        assertTrue(layout.accountHeight >= 48.dp)
        // Phần nền được kéo xuống sau bệ, nhưng thẻ không chạm đường ngăn cách.
        assertTrue(HomeLayout.AccountOverlap > HomeLayout.AccountFramePadding)
        assertTrue(layout.accountHeight + HomeLayout.AccountFramePadding * 2 > HomeLayout.AccountOverlap)
    }

    @Test
    fun shortPhoneUsesColumnsRatherThanClippingTheList() {
        // 640 x 320 dp, sau thanh trên, điều hướng dưới, lề và nhãn cuối trang.
        val height = 156.dp
        val layout = HomeLayout(608.dp, height, 24.dp, 36.dp)
        assertTrue(layout.sideBySide)
        assertTrue(layout.minHeight <= height)
        assertTrue(layout.maxListHeight >= layout.rowHeight * 2)
        assertTrue(24.dp + HomeLayout.TitleGap + layout.maxListHeight <= height)
    }

    @Test
    fun largerFontsGrowBothRowsAndTheAccount() {
        val layout = HomeLayout(680.dp, 276.dp, 36.dp, 54.dp)
        assertTrue(layout.sideBySide)
        assertTrue(layout.accountHeight > 54.dp)
        assertTrue(layout.rowHeight > 54.dp)
        assertTrue(layout.maxListHeight >= layout.rowHeight * 2)
        assertTrue(layout.maxListHeight + 36.dp + HomeLayout.TitleGap <= 276.dp)
    }

    @Test
    fun narrowSplitWindowCanScrollTheWholePanel() {
        val layout = HomeLayout(360.dp, 180.dp, 24.dp, 36.dp)
        assertFalse(layout.sideBySide)
        assertTrue(layout.minHeight > 180.dp)
        assertTrue(layout.maxListHeight >= layout.rowHeight * 2)
    }

    @Test
    fun tabletUsesExtraSpaceForWholeRows() {
        val layout = HomeLayout(1100.dp, 700.dp, 24.dp, 36.dp)
        assertFalse(layout.sideBySide)
        assertTrue(layout.maxListHeight > layout.rowHeight * 2)
        val rows = (layout.maxListHeight / layout.rowHeight).toInt()
        assertEquals(layout.rowHeight * rows, layout.maxListHeight)
    }
}
