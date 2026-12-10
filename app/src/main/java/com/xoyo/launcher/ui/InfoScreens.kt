package com.xoyo.launcher.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.materialswitch.MaterialSwitch
import com.xoyo.launcher.BuildConfig
import com.xoyo.launcher.MainActivity
import com.xoyo.launcher.R

/** Khung trang cuộn dùng chung cho các màn hình thông tin. */
private object Page {
    fun build(context: Context, wide: Boolean, title: String, subtitle: String, content: LinearLayout): View {
        val horizontal = UiKit.dp(context, if (wide) 24f else 14f)
        val scroll = ScrollView(context).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val column = UiKit.column(context)
        column.setPadding(horizontal, UiKit.dp(context, 8f), horizontal, UiKit.dp(context, 24f))
        column.addView(Parts.header(context, title, subtitle))
        column.addView(content, UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 14f) })
        scroll.addView(column, UiKit.matchMatch())
        return scroll
    }
}

/** Máy chủ: chưa có dữ liệu máy chủ trong bản dựng này nên hiển thị trạng thái trống trung thực. */
class ServersScreen(host: MainActivity) : Screen(host) {

    override fun create(): View {
        val wide = context.resources.getBoolean(R.bool.wide_layout)
        val content = UiKit.column(context)
        content.addView(
            Parts.emptyState(
                context,
                R.drawable.ic_server,
                getString(R.string.servers_empty_title),
                getString(R.string.servers_empty_body),
            ),
        )
        return Page.build(
            context,
            wide,
            getString(R.string.servers_title),
            getString(R.string.servers_subtitle),
            content,
        )
    }

    private fun getString(res: Int): String = context.getString(res)
}

/** Tài khoản: trạng thái thật của phiên đăng nhập và cấu hình client ID. */
class AccountScreen(host: MainActivity) : Screen(host) {

    override fun create(): View {
        val wide = context.resources.getBoolean(R.bool.wide_layout)
        val content = UiKit.column(context)
        content.addView(statusCard())
        content.addView(
            infoCard(getString(R.string.account_method_title), getString(R.string.account_method_body)),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 12f) },
        )
        content.addView(clientIdCard(), UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 12f) })
        return Page.build(
            context,
            wide,
            getString(R.string.account_title),
            getString(R.string.account_subtitle),
            content,
        )
    }

    private fun statusCard(): View {
        val card = Parts.card(context)
        val row = UiKit.row(context)
        val avatarFrame = FrameLayout(context).apply { background = UiKit.drawable(context, R.drawable.bg_avatar) }
        val avatar = ImageView(context).apply { setImageResource(R.drawable.ic_account) }
        avatar.imageTintList = ContextCompat.getColorStateList(context, R.color.xoyo_text)
        avatarFrame.addView(avatar, FrameLayout.LayoutParams(UiKit.dp(context, 22f), UiKit.dp(context, 22f), Gravity.CENTER))
        row.addView(avatarFrame, UiKit.lp(UiKit.dp(context, 44f), UiKit.dp(context, 44f)))

        val texts = UiKit.column(context)
        texts.addView(
            UiKit.text(
                context,
                getString(R.string.account_signed_out),
                14f,
                R.color.xoyo_text,
                medium = true,
                maxLines = 1,
            ),
        )
        val status = UiKit.row(context)
        val dot = View(context).apply { background = UiKit.drawable(context, R.drawable.bg_dot) }
        status.addView(dot, UiKit.lp(UiKit.dp(context, 7f), UiKit.dp(context, 7f)))
        status.addView(
            UiKit.text(context, getString(R.string.account_offline), 10.5f, R.color.xoyo_text_muted, maxLines = 1),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = UiKit.dp(context, 6f)
            },
        )
        texts.addView(status, UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 4f) })
        row.addView(texts, UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also {
            it.marginStart = UiKit.dp(context, 12f)
        })
        card.addView(row)
        card.addView(
            UiKit.text(
                context,
                getString(R.string.account_status_body),
                11f,
                R.color.xoyo_text_muted,
                maxLines = 3,
            ),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 12f) },
        )
        return card
    }

    private fun infoCard(title: String, body: String): View {
        val card = Parts.card(context)
        card.addView(UiKit.text(context, title, 13f, R.color.xoyo_text, medium = true, maxLines = 1))
        card.addView(
            UiKit.text(context, body, 11f, R.color.xoyo_text_muted, maxLines = 6),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 6f) },
        )
        return card
    }

    private fun clientIdCard(): View {
        val configured = BuildConfig.XOYO_MS_CLIENT_ID.isNotBlank()
        val card = Parts.card(context)
        card.addView(UiKit.text(context, getString(R.string.account_client_id_title), 13f, R.color.xoyo_text, medium = true, maxLines = 1))
        val badge = UiKit.text(
            context,
            getString(if (configured) R.string.account_client_id_present else R.string.account_client_id_missing),
            10.5f,
            if (configured) R.color.xoyo_green else R.color.xoyo_amber,
            medium = true,
            maxLines = 2,
        )
        badge.background = UiKit.drawable(
            context,
            if (configured) R.drawable.bg_chip_green else R.drawable.bg_chip_purple,
        )
        badge.setPadding(UiKit.dp(context, 10f), UiKit.dp(context, 5f), UiKit.dp(context, 10f), UiKit.dp(context, 5f))
        card.addView(badge, UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 8f) })
        return card
    }

    private fun getString(res: Int): String = context.getString(res)
}

/** Cài đặt: các tùy chọn giao diện có hiệu lực thật và được lưu lại. */
class SettingsScreen(host: MainActivity) : Screen(host) {

    private val wide = context.resources.getBoolean(R.bool.wide_layout)

    override fun create(): View {
        val content = UiKit.column(context)
        content.addView(appearanceCard())
        content.addView(infoCard(), UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 12f) })
        return Page.build(
            context,
            wide,
            getString(R.string.settings_title),
            getString(R.string.settings_subtitle),
            content,
        )
    }

    private fun appearanceCard(): View {
        val card = Parts.card(context)
        card.addView(UiKit.text(context, getString(R.string.settings_appearance), 13f, R.color.xoyo_text, medium = true, maxLines = 1))

        card.addView(
            switchRow(
                getString(R.string.settings_sidebar_collapsed),
                getString(R.string.settings_sidebar_collapsed_desc),
                host.prefs.sidebarCollapsed,
            ) { checked ->
                host.prefs.sidebarCollapsed = checked
                host.applySidebarCollapsed(checked)
            },
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 10f) },
        )

        card.addView(
            switchRow(
                getString(R.string.settings_reduced_motion),
                getString(R.string.settings_reduced_motion_desc),
                host.prefs.reducedMotion,
            ) { checked -> host.prefs.reducedMotion = checked },
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 14f) },
        )

        card.addView(
            seekRow(),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 14f) },
        )
        return card
    }

    private fun switchRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val row = UiKit.row(context)
        val texts = UiKit.column(context)
        texts.addView(UiKit.text(context, title, 12.5f, R.color.xoyo_text, medium = true, maxLines = 2))
        texts.addView(
            UiKit.text(context, description, 10.5f, R.color.xoyo_text_muted, maxLines = 2),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 3f) },
        )
        row.addView(texts, UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val switch = MaterialSwitch(context).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }
        row.addView(switch, UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
            it.marginStart = UiKit.dp(context, 10f)
        })
        return row
    }

    private fun seekRow(): View {
        val column = UiKit.column(context)
        val header = UiKit.row(context)
        header.addView(
            UiKit.text(context, getString(R.string.settings_background_dim), 12.5f, R.color.xoyo_text, medium = true, maxLines = 1),
            UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        val valueLabel = UiKit.text(
            context,
            "${host.prefs.backgroundDim}%",
            11.5f,
            R.color.xoyo_purple_light,
            medium = true,
            maxLines = 1,
        )
        header.addView(valueLabel)
        column.addView(header)
        column.addView(
            UiKit.text(context, getString(R.string.settings_background_dim_desc), 10.5f, R.color.xoyo_text_muted, maxLines = 2),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 3f) },
        )

        val seek = SeekBar(context).apply {
            max = 50
            progress = host.prefs.backgroundDim - 45
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    val dim = value + 45
                    valueLabel.text = "$dim%"
                    host.applyBackgroundDim(dim)
                }

                override fun onStartTrackingTouch(bar: SeekBar?) = Unit

                override fun onStopTrackingTouch(bar: SeekBar?) {
                    host.prefs.backgroundDim = (bar?.progress ?: 0) + 45
                }
            })
        }
        column.addView(seek, UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 6f) })
        return column
    }

    private fun infoCard(): View {
        val card = Parts.card(context)
        card.addView(UiKit.text(context, getString(R.string.settings_info), 13f, R.color.xoyo_text, medium = true, maxLines = 1))
        listOf(
            infoRow(getString(R.string.settings_version), BuildConfig.VERSION_NAME),
            infoRow(
                getString(R.string.settings_layout),
                getString(if (wide) R.string.settings_layout_wide else R.string.settings_layout_compact),
            ),
            infoRow(getString(R.string.settings_sources), getString(R.string.settings_sources_value)),
        ).forEach { row ->
            card.addView(row)
            UiKit.margins(row, top = 10f)
        }
        return card
    }

    private fun infoRow(label: String, value: String): View {
        val column = UiKit.column(context)
        column.addView(UiKit.text(context, label, 11f, R.color.xoyo_text_muted, maxLines = 1))
        column.addView(
            UiKit.text(context, value, 11.5f, R.color.xoyo_text, maxLines = 3),
            UiKit.matchWrap().also { it.topMargin = UiKit.dp(context, 2f) },
        )
        return column.also { UiKit.margins(it, top = 10f) }
    }

    private fun getString(res: Int): String = context.getString(res)
}
