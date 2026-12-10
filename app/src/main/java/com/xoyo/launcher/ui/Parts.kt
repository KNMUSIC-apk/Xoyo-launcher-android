package com.xoyo.launcher.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.xoyo.launcher.R
import com.xoyo.launcher.data.Fmt
import com.xoyo.launcher.data.ImageLoader
import com.xoyo.launcher.data.ModProject

/** Các khối giao diện dùng lại cho nhiều màn hình. */
object Parts {

    fun header(context: Context, title: String, subtitle: String): View {
        val column = UiKit.column(context)
        column.addView(UiKit.text(context, title, 22f, R.color.xoyo_text, bold = true, maxLines = 1))
        column.addView(
            UiKit.text(context, subtitle, 11.5f, R.color.xoyo_text_muted, maxLines = 2),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 4f) },
        )
        return column
    }

    fun card(context: Context): LinearLayout = UiKit.column(context).apply {
        background = UiKit.drawable(context, R.drawable.bg_card)
        setPadding(UiKit.dp(context, 16f), UiKit.dp(context, 14f), UiKit.dp(context, 16f), UiKit.dp(context, 14f))
    }

    fun emptyState(context: Context, iconRes: Int, title: String, body: String): View {
        val card = UiKit.column(context).apply {
            background = UiKit.drawable(context, R.drawable.bg_card_soft)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(UiKit.dp(context, 20f), UiKit.dp(context, 26f), UiKit.dp(context, 20f), UiKit.dp(context, 26f))
        }
        card.addView(UiKit.tile(context, iconRes, 46f, 22f, R.color.xoyo_purple_light))
        val titleView = UiKit.text(context, title, 14f, R.color.xoyo_text, medium = true, maxLines = 1)
        titleView.gravity = Gravity.CENTER_HORIZONTAL
        card.addView(titleView, UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 12f) })
        val bodyView = UiKit.text(context, body, 11f, R.color.xoyo_text_muted, maxLines = 4)
        bodyView.gravity = Gravity.CENTER_HORIZONTAL
        card.addView(bodyView, UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 6f) })
        return card
    }

    /** Card dự án Modrinth: icon, tên, mô tả và số lượt tải thật (nếu API trả về). */
    fun projectCard(context: Context, project: ModProject, onOpen: () -> Unit): View {
        val card = UiKit.column(context).apply {
            background = UiKit.drawable(context, R.drawable.bg_card_soft)
            setPadding(UiKit.dp(context, 12f), UiKit.dp(context, 12f), UiKit.dp(context, 12f), UiKit.dp(context, 12f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onOpen() }
        }
        val top = UiKit.row(context)
        val icon = ImageView(context)
        icon.scaleType = ImageView.ScaleType.FIT_CENTER
        top.addView(icon, UiKit.lp(UiKit.dp(context, 34f), UiKit.dp(context, 34f)))
        ImageLoader.load(project.iconUrl, icon, R.drawable.ic_mods)
        top.addView(
            UiKit.text(context, project.title, 13f, R.color.xoyo_text, medium = true, maxLines = 2),
            UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also {
                it.marginStart = UiKit.dp(context, 10f)
            },
        )
        card.addView(top)
        card.addView(
            UiKit.text(context, project.description, 10.5f, R.color.xoyo_text_muted, maxLines = 2),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 8f) },
        )
        project.downloads?.let { downloads ->
            val row = UiKit.row(context)
            row.addView(UiKit.icon(context, R.drawable.ic_download, 11f, R.color.xoyo_text_muted))
            row.addView(
                UiKit.text(
                    context,
                    context.getString(R.string.downloads_format, Fmt.compactCount(downloads)),
                    10f,
                    R.color.xoyo_text_muted,
                    maxLines = 1,
                ),
                UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                    it.marginStart = UiKit.dp(context, 4f)
                },
            )
            card.addView(row, UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 8f) })
        }
        return card
    }

    fun skeletonCard(context: Context, heightDp: Float): View =
        UiKit.skeleton(context, 0f, heightDp, R.drawable.bg_card_soft)

    fun linkLabel(context: Context, text: String): TextView =
        UiKit.text(context, text, 11f, R.color.xoyo_purple_light, medium = true, maxLines = 1)
}
