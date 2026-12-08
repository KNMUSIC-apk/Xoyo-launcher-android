package com.xoyo.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import com.xoyo.launcher.ui.Dest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Kiểm tra khói cho giao diện: dựng Activity thật trên cả bố cục hẹp và rộng,
 * đo, sắp xếp và vẽ toàn bộ cây view rồi mở từng màn hình.
 * Không idle main looper vì màn hình Trang chủ có bộ đo FPS theo từng khung hình.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DashboardSmokeTest {

    private fun launch(): MainActivity =
        Robolectric.buildActivity(MainActivity::class.java).create().get()

    private fun layoutAndDraw(activity: MainActivity, width: Int, height: Int) {
        val root = activity.findViewById<View>(R.id.root)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        assertTrue("Cây view phải có kích thước sau khi đo", root.width == width && root.height == height)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun compactLayoutBuildsHomeAndDrawer() {
        val activity = launch()
        val content = activity.findViewById<FrameLayout>(R.id.content_host)
        assertTrue("Trang chủ phải dựng nội dung", content.childCount > 0)
        assertTrue("Bố cục hẹp không bật wide_layout", !activity.wideLayout)

        val drawer = activity.findViewById<View>(R.id.drawer_host)
        assertNotNull("Bố cục hẹp phải có ngăn kéo sidebar", drawer)
        assertEquals(View.GONE, drawer.visibility)

        layoutAndDraw(activity, 360, 800)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun wideLayoutBuildsSidebarAndRail() {
        val activity = launch()
        assertTrue("Bố cục rộng phải bật wide_layout", activity.wideLayout)

        val rail = activity.findViewById<View>(R.id.rail_host)
        assertNotNull("Bố cục rộng phải có cột phải", rail)
        assertTrue(
            "Cột phải phải có tài khoản, hiệu năng và tin tức",
            (rail as android.view.ViewGroup).childCount >= 3,
        )

        layoutAndDraw(activity, 1280, 800)
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun everyDestinationRenders() {
        val activity = launch()
        val content = activity.findViewById<FrameLayout>(R.id.content_host)
        Dest.values().forEach { dest ->
            activity.goTo(dest)
            assertTrue("Màn hình $dest phải có nội dung", content.childCount > 0)
            layoutAndDraw(activity, 1280, 800)
        }
        activity.goTo(Dest.HOME)
        assertTrue(content.childCount > 0)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun sidebarAndDimPreferencesAreStable() {
        val activity = launch()
        activity.applySidebarCollapsed(true)
        activity.applyBackgroundDim(95)
        activity.goTo(Dest.SETTINGS)
        layoutAndDraw(activity, 360, 800)
    }
}
