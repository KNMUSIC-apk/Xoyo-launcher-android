package com.xoyo.launcher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.xoyo.launcher.R

/**
 * Sidebar gọn nhẹ: icon riêng cho từng mục, mục đang chọn có nền gradient tím,
 * có thể thu gọn còn icon khi ở bố cục rộng.
 */
class SidebarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    var onNavigate: ((Dest) -> Unit)? = null
    var onMore: (() -> Unit)? = null
    var onCollapseToggled: ((Boolean) -> Unit)? = null

    private class NavRow(
        val container: LinearLayout,
        val iconFrame: FrameLayout,
        val iconView: ImageView,
        val label: TextView,
    )

    private val rows = LinkedHashMap<Dest, NavRow>()
    private val labels = ArrayList<TextView>()
    private var headerText: LinearLayout? = null
    private var collapseButton: ImageView? = null
    private var collapseLabel: TextView? = null
    private var selected: Dest? = null
    private var collapsed = false
    private var wideMode = false

    init {
        orientation = VERTICAL
        background = ContextCompat.getDrawable(context, R.drawable.bg_sidebar)
        setPadding(dp(14f), dp(18f), dp(14f), dp(14f))
        build()
    }

    private fun dp(value: Float): Int = UiKit.dp(context, value)

    private fun tint(colorRes: Int): ColorStateList =
        ColorStateList.valueOf(ContextCompat.getColor(context, colorRes))

    private fun build() {
        // Danh sách mục nằm trong ScrollView để sidebar không tràn trên màn hình ngang thấp.
        val scroll = ScrollView(context).apply {
            isFillViewport = false
            clipToPadding = false
            scrollBarStyle = View.SCROLLBARS_OUTSIDE_OVERLAY
            layoutParams = UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val content = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        scroll.addView(content)
        addView(scroll)

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val logo = ImageView(context).apply {
            setImageResource(R.drawable.ic_logo_x)
            layoutParams = UiKit.lp(dp(42f), dp(42f))
        }
        header.addView(logo)

        val title = TextView(context).apply {
            text = context.getString(R.string.brand_name)
            setTextSize(17f)
            setTextColor(UiKit.color(context, R.color.xoyo_text))
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
            letterSpacing = 0.16f
            includeFontPadding = false
        }
        val subtitle = TextView(context).apply {
            text = context.getString(R.string.brand_sub)
            setTextSize(10f)
            setTextColor(UiKit.color(context, R.color.xoyo_text_muted))
            letterSpacing = 0.12f
            includeFontPadding = false
        }
        val textColumn = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also {
                it.marginStart = dp(10f)
            }
        }
        textColumn.addView(title)
        textColumn.addView(subtitle)
        header.addView(textColumn)
        headerText = textColumn
        content.addView(header)
        UiKit.margins(header, bottom = 22f)

        Dest.values().forEach { dest ->
            val row = createRow(context.getString(dest.labelRes), dest.iconRes) {
                onNavigate?.invoke(dest)
            }
            rows[dest] = row
            content.addView(row.container)
        }

        val moreRow = createRow(context.getString(R.string.nav_more), R.drawable.ic_more) {
            onMore?.invoke()
        }
        UiKit.margins(moreRow.container, top = 8f)
        content.addView(moreRow.container)

        val collapseRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            background = ContextCompat.getDrawable(context, R.drawable.bg_nav_item)
            layoutParams = UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(42f))
            setPadding(dp(6f), 0, dp(8f), 0)
            setOnClickListener { toggleCollapsed() }
        }
        collapseButton = ImageView(context).apply {
            setImageResource(R.drawable.ic_chevrons_left)
            imageTintList = tint(R.color.xoyo_text_dim)
            layoutParams = UiKit.lp(dp(20f), dp(20f))
        }
        collapseLabel = TextView(context).apply {
            text = context.getString(R.string.nav_collapse)
            setTextSize(12.5f)
            setTextColor(UiKit.color(context, R.color.xoyo_text_muted))
            includeFontPadding = false
            layoutParams = UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also {
                it.marginStart = dp(14f)
            }
        }
        collapseRow.addView(collapseButton)
        collapseRow.addView(collapseLabel)
        addView(collapseRow)
        labels.add(collapseLabel!!)
    }

    private fun createRow(labelText: String, iconRes: Int, onClick: () -> Unit): NavRow {
        val container = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            background = ContextCompat.getDrawable(context, R.drawable.bg_nav_item)
            layoutParams = UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(46f)).also {
                it.bottomMargin = dp(4f)
            }
            setPadding(dp(6f), 0, dp(8f), 0)
            setOnClickListener { onClick() }
        }
        val iconFrame = FrameLayout(context).apply {
            layoutParams = UiKit.lp(dp(34f), dp(34f))
            background = ContextCompat.getDrawable(context, R.drawable.bg_icon_tile)
        }
        val iconView = ImageView(context).apply {
            setImageResource(iconRes)
            imageTintList = tint(R.color.xoyo_text_dim)
        }
        iconFrame.addView(iconView, FrameLayout.LayoutParams(dp(18f), dp(18f), Gravity.CENTER))
        val label = TextView(context).apply {
            text = labelText
            setTextSize(13.5f)
            setTextColor(UiKit.color(context, R.color.xoyo_text_dim))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            maxLines = 1
        }
        container.addView(iconFrame)
        container.addView(
            label,
            UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also { it.marginStart = dp(12f) },
        )
        labels.add(label)
        return NavRow(container, iconFrame, iconView, label)
    }

    fun setSelected(dest: Dest) {
        selected = dest
        rows.forEach { (rowDest, row) -> styleRow(row, rowDest == dest) }
    }

    private fun styleRow(row: NavRow, isSelected: Boolean) {
        row.container.background = ContextCompat.getDrawable(
            context,
            if (isSelected) R.drawable.bg_nav_selected else R.drawable.bg_nav_item,
        )
        row.iconFrame.background = ContextCompat.getDrawable(
            context,
            if (isSelected) R.drawable.bg_icon_tile_selected else R.drawable.bg_icon_tile,
        )
        row.iconView.imageTintList = tint(if (isSelected) R.color.xoyo_text else R.color.xoyo_text_dim)
        row.label.setTextColor(
            UiKit.color(context, if (isSelected) R.color.xoyo_text else R.color.xoyo_text_dim),
        )
        row.label.typeface = Typeface.create(
            "sans-serif-medium",
            if (isSelected) Typeface.BOLD else Typeface.NORMAL,
        )
    }

    fun setWideMode(wide: Boolean) {
        wideMode = wide
        if (!wide) {
            // Ở chế độ ngăn kéo, sidebar luôn hiện đầy đủ nhãn.
            collapsed = false
        }
    }

    fun isCollapsed(): Boolean = collapsed

    fun setCollapsed(value: Boolean, animate: Boolean = true) {
        if (!wideMode) return
        if (collapsed == value) return
        collapsed = value
        collapseButton?.animate()?.rotation(if (value) 180f else 0f)?.setDuration(if (animate) 180 else 0)?.start()
        headerText?.visibility = if (value) View.GONE else View.VISIBLE

        labels.forEach { label ->
            if (value) {
                label.animate().alpha(0f).setDuration(if (animate) 90 else 0)
                    .withEndAction { if (collapsed) label.visibility = View.GONE }
                    .start()
            } else {
                label.visibility = View.VISIBLE
                label.alpha = 0f
                label.animate().alpha(1f).setDuration(if (animate) 160 else 0).start()
            }
        }

        rows.values.forEach { row ->
            row.container.gravity = if (value) Gravity.CENTER_HORIZONTAL else Gravity.CENTER_VERTICAL
            row.container.setPadding(if (value) 0 else dp(6f), 0, if (value) 0 else dp(8f), 0)
        }

        animateWidth(if (value) dp(84f) else dp(244f), animate)
    }

    private fun animateWidth(target: Int, animate: Boolean) {
        val params = layoutParams
        if (!animate) {
            params.width = target
            layoutParams = params
            requestLayout()
            return
        }
        val from = params.width
        val animator = android.animation.ValueAnimator.ofInt(from, target)
        animator.duration = 220
        animator.interpolator = DecelerateInterpolator()
        animator.addUpdateListener { value ->
            params.width = value.animatedValue as Int
            layoutParams = params
            requestLayout()
        }
        animator.start()
    }

    private fun toggleCollapsed() {
        val next = !collapsed
        setCollapsed(next, animate = true)
        onCollapseToggled?.invoke(next)
    }
}
