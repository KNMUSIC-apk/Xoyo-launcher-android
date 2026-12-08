package com.xoyo.launcher.ui

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.xoyo.launcher.MainActivity
import com.xoyo.launcher.R
import com.xoyo.launcher.data.LauncherBridge
import com.xoyo.launcher.data.McManifest
import com.xoyo.launcher.data.McVersion
import com.xoyo.launcher.data.MinecraftRepo

/** Thư viện: danh sách phiên bản chính thức lấy từ version manifest của Mojang. */
class LibraryScreen(host: MainActivity) : Screen(host) {

    private val wide = context.resources.getBoolean(R.bool.wide_layout)
    private val statusRow = UiKit.row(context)
    private val list = UiKit.column(context)
    private var manifest: McManifest? = null
    private var query: String = ""
    private var loading = false

    override fun create(): View {
        val horizontal = dp(if (wide) 24f else 14f)
        val scroll = ScrollView(context).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val column = UiKit.column(context)
        column.setPadding(horizontal, dp(8f), horizontal, dp(24f))
        column.addView(Parts.header(context, getString(R.string.library_title), getString(R.string.library_subtitle)))
        column.addView(statusRow, UiKit.matchWrap().also { it.topMargin = dp(12f) })
        column.addView(list, UiKit.matchWrap().also { it.topMargin = dp(12f) })
        scroll.addView(column, UiKit.matchMatch())
        load()
        return scroll
    }

    override fun onSearch(query: String) {
        this.query = query
        render()
    }

    private fun load() {
        if (loading) return
        loading = true
        showSkeletons()
        MinecraftRepo.load { result, _ ->
            if (host.isFinishing || host.isDestroyed) return@load
            loading = false
            if (result != null) {
                manifest = result
                renderStatus(result)
                render()
            } else {
                showError()
            }
        }
    }

    private fun renderStatus(data: McManifest) {
        statusRow.removeAllViews()
        statusRow.addView(chip(getString(R.string.library_latest_release, data.latestRelease)))
        statusRow.addView(
            chip(getString(R.string.library_latest_snapshot, data.latestSnapshot)),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(8f)
            },
        )
    }

    private fun chip(label: String): View {
        val view = UiKit.text(context, label, 10.5f, R.color.xoyo_text_dim, medium = true, maxLines = 1)
        view.background = drawable(R.drawable.bg_chip)
        view.setPadding(dp(10f), dp(5f), dp(10f), dp(5f))
        return view
    }

    private fun showSkeletons() {
        list.removeAllViews()
        repeat(6) { index ->
            list.addView(
                Parts.skeletonCard(context, 56f),
                UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(56f)).also {
                    if (index > 0) it.topMargin = dp(8f)
                },
            )
        }
    }

    private fun showError() {
        list.removeAllViews()
        val card = Parts.card(context)
        card.addView(UiKit.text(context, getString(R.string.latest_error), 12f, R.color.xoyo_text_dim, maxLines = 2))
        val retry = UiKit.text(context, getString(R.string.retry), 11.5f, R.color.xoyo_purple_light, medium = true, maxLines = 1)
        retry.setPadding(0, dp(10f), 0, 0)
        retry.isClickable = true
        retry.setOnClickListener { load() }
        card.addView(retry)
        list.addView(card)
    }

    private fun render() {
        val data = manifest ?: return
        list.removeAllViews()
        val filtered = data.versions.filter {
            query.isBlank() || it.id.contains(query.trim(), ignoreCase = true)
        }
        if (filtered.isEmpty()) {
            list.addView(Parts.emptyState(context, R.drawable.ic_search, getString(R.string.library_title), getString(R.string.library_empty)))
            return
        }
        val limit = if (wide) 60 else 40
        filtered.take(limit).forEachIndexed { index, version ->
            list.addView(
                versionRow(version),
                UiKit.matchWrap().also { if (index > 0) it.topMargin = dp(8f) },
            )
        }
        list.addView(
            UiKit.text(
                context,
                getString(R.string.library_limit, minOf(filtered.size, limit)),
                10f,
                R.color.xoyo_text_muted,
                maxLines = 1,
            ),
            UiKit.matchWrap().also { it.topMargin = dp(12f); it.gravity = Gravity.CENTER_HORIZONTAL },
        )
    }

    private fun versionRow(version: McVersion): View {
        val row = UiKit.row(context).apply {
            background = drawable(R.drawable.bg_card_soft)
            setPadding(dp(14f), dp(10f), dp(10f), dp(10f))
        }
        val info = UiKit.column(context)
        info.addView(UiKit.text(context, version.id, 13.5f, R.color.xoyo_text, medium = true, maxLines = 1))
        val meta = typeLabel(version.type) + " · " + MinecraftRepo.formatDate(version.releaseTime)
        info.addView(
            UiKit.text(context, meta, 10f, R.color.xoyo_text_muted, maxLines = 1),
            UiKit.matchWrap().also { it.topMargin = dp(2f) },
        )
        row.addView(info, UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val play = UiKit.row(context).apply {
            background = drawable(R.drawable.bg_btn_ghost)
            setPadding(dp(12f), 0, dp(12f), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { LauncherBridge.play(context, version.id) }
        }
        play.addView(UiKit.icon(context, R.drawable.ic_play, 11f, R.color.xoyo_purple_light))
        play.addView(
            UiKit.text(context, getString(R.string.play_action), 11f, R.color.xoyo_text_dim, medium = true, maxLines = 1),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(5f)
            },
        )
        row.addView(play, UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32f)))
        return row
    }

    private fun typeLabel(type: String): String = when (type) {
        "release" -> getString(R.string.type_release)
        "snapshot" -> getString(R.string.type_snapshot)
        "old_beta" -> getString(R.string.type_old_beta)
        else -> getString(R.string.type_old_alpha)
    }

    private fun dp(value: Float): Int = UiKit.dp(context, value)

    private fun drawable(res: Int) = UiKit.drawable(context, res)

    private fun getString(res: Int): String = context.getString(res)

    private fun getString(res: Int, vararg args: Any): String = context.getString(res, *args)
}
