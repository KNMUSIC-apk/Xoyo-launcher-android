package com.xoyo.launcher.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.xoyo.launcher.R

/**
 * Bộ dựng view dùng chung cho toàn bộ giao diện XOYO.
 * Mọi kích thước tính bằng dp, màu lấy từ design token trong colors.xml.
 */
object UiKit {

    fun dp(context: Context, value: Float): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()

    fun color(context: Context, colorRes: Int): Int = ContextCompat.getColor(context, colorRes)

    fun drawable(context: Context, res: Int): Drawable = ContextCompat.getDrawable(context, res)!!

    fun text(
        context: Context,
        content: CharSequence,
        sizeSp: Float,
        colorRes: Int,
        medium: Boolean = false,
        bold: Boolean = false,
        maxLines: Int = Int.MAX_VALUE,
    ): TextView {
        val view = TextView(context)
        view.text = content
        view.setTextSize(sizeSp)
        view.setTextColor(color(context, colorRes))
        view.maxLines = maxLines
        view.ellipsize = TextUtils.TruncateAt.END
        view.includeFontPadding = false
        view.typeface = when {
            bold -> Typeface.create("sans-serif-medium", Typeface.BOLD)
            medium -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else -> Typeface.create("sans-serif", Typeface.NORMAL)
        }
        return view
    }

    fun column(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    fun row(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun lp(width: Int, height: Int, weight: Float = 0f): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(width, height).apply { this.weight = weight }

    fun matchWrap(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    fun matchMatch(weight: Float = 0f): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            if (weight > 0f) 0 else ViewGroup.LayoutParams.MATCH_PARENT,
            weight,
        )

    fun margins(view: View, start: Float = 0f, top: Float = 0f, end: Float = 0f, bottom: Float = 0f) {
        val params = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        val context = view.context
        params.setMarginStart(dp(context, start))
        params.setMarginEnd(dp(context, end))
        params.topMargin = dp(context, top)
        params.bottomMargin = dp(context, bottom)
        view.layoutParams = params
    }

    /** Icon trần dùng trong header, chip và nút. */
    fun icon(
        context: Context,
        iconRes: Int,
        sizeDp: Float,
        tintRes: Int = R.color.xoyo_text,
    ): ImageView {
        val image = ImageView(context)
        image.setImageResource(iconRes)
        image.imageTintList = ContextCompat.getColorStateList(context, tintRes)
        image.layoutParams = FrameLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp), Gravity.CENTER)
        return image
    }

    fun tile(
        context: Context,
        iconRes: Int,
        tileDp: Float,
        iconDp: Float,
        tintRes: Int = R.color.xoyo_text,
        tileRes: Int = R.drawable.bg_icon_tile,
    ): FrameLayout {
        val frame = FrameLayout(context)
        frame.background = drawable(context, tileRes)
        frame.layoutParams = LinearLayout.LayoutParams(dp(context, tileDp), dp(context, tileDp))
        val image = ImageView(context)
        image.setImageResource(iconRes)
        image.imageTintList = ContextCompat.getColorStateList(context, tintRes)
        frame.addView(image, FrameLayout.LayoutParams(dp(context, iconDp), dp(context, iconDp), Gravity.CENTER))
        return frame
    }

    fun spacer(context: Context, weight: Float = 1f): View {
        val view = View(context)
        view.layoutParams = LinearLayout.LayoutParams(0, 0, weight)
        return view
    }

    fun blockSpacer(context: Context, heightDp: Float): View {
        val view = View(context)
        view.layoutParams = LinearLayout.LayoutParams(1, dp(context, heightDp))
        return view
    }

    fun skeleton(context: Context, widthDp: Float, heightDp: Float, roundRes: Int = R.drawable.bg_skeleton): View {
        val view = View(context)
        view.background = drawable(context, roundRes)
        view.layoutParams = LinearLayout.LayoutParams(dp(context, widthDp), dp(context, heightDp))
        return view
    }

    fun divider(context: Context): View {
        val view = View(context)
        view.background = drawable(context, R.drawable.bg_divider)
        view.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 1f))
        return view
    }

    /** Phản hồi nhấn nhẹ cho card/button. Tắt khi người dùng bật "Giảm chuyển động". */
    fun pressScale(view: View, enabled: Boolean) {
        if (!enabled) {
            view.setOnTouchListener(null)
            return
        }
        view.setOnTouchListener { target, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> target.animate().scaleX(0.98f).scaleY(0.98f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    target.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }
            false
        }
    }

    fun setLetterSpacing(view: TextView, spacing: Float) {
        view.letterSpacing = spacing
    }
}
