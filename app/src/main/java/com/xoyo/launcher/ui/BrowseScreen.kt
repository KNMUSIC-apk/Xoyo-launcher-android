package com.xoyo.launcher.ui

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import com.xoyo.launcher.MainActivity
import com.xoyo.launcher.R
import com.xoyo.launcher.data.ModrinthRepo

/** Danh sách dự án thật từ Modrinth (mod, gói tài nguyên, shader). */
class BrowseScreen(
    host: MainActivity,
    private val projectType: String,
    private val titleRes: Int,
    private val subtitleRes: Int,
) : Screen(host) {

    private val wide = context.resources.getBoolean(R.bool.wide_layout)
    private val grid = UiKit.column(context)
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
        column.addView(Parts.header(context, getString(titleRes), getString(subtitleRes)))
        column.addView(grid, UiKit.matchWrap().also { it.topMargin = dp(14f) })
        scroll.addView(column, UiKit.matchMatch())
        load()
        return scroll
    }

    override fun onSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed == this.query) return
        this.query = trimmed
        load()
    }

    private fun load() {
        if (loading) return
        loading = true
        showSkeletons()
        ModrinthRepo.browse(projectType, query) { result, _ ->
            if (host.isFinishing || host.isDestroyed) return@browse
            loading = false
            if (result == null) showError() else render(result)
        }
    }

    private fun columns(): Int = if (wide) 3 else 2

    private fun showSkeletons() {
        grid.removeAllViews()
        repeat(3) { rowIndex ->
            val row = UiKit.row(context).apply { gravity = Gravity.TOP }
            repeat(columns()) { index ->
                val params = UiKit.lp(0, dp(112f), 1f)
                if (index > 0) params.marginStart = dp(10f)
                row.addView(Parts.skeletonCard(context, 112f), params)
            }
            grid.addView(row, UiKit.matchWrap().also { if (rowIndex > 0) it.topMargin = dp(10f) })
        }
    }

    private fun showError() {
        grid.removeAllViews()
        val card = Parts.card(context)
        card.addView(UiKit.text(context, getString(R.string.mods_error), 12f, R.color.xoyo_text_dim, maxLines = 2))
        val retry = UiKit.text(context, getString(R.string.retry), 11.5f, R.color.xoyo_purple_light, medium = true, maxLines = 1)
        retry.setPadding(0, dp(10f), 0, 0)
        retry.isClickable = true
        retry.setOnClickListener { load() }
        card.addView(retry)
        grid.addView(card)
    }

    private fun render(projects: List<com.xoyo.launcher.data.ModProject>) {
        grid.removeAllViews()
        if (projects.isEmpty()) {
            grid.addView(
                Parts.emptyState(
                    context,
                    R.drawable.ic_search,
                    getString(titleRes),
                    getString(R.string.browse_empty, query),
                ),
            )
            return
        }
        val perRow = columns()
        projects.chunked(perRow).forEachIndexed { rowIndex, chunk ->
            val row = UiKit.row(context).apply { gravity = Gravity.TOP }
            chunk.forEachIndexed { index, project ->
                val params = UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                if (index > 0) params.marginStart = dp(10f)
                row.addView(Parts.projectCard(context, project) { host.openLink(project.pageUrl) }, params)
            }
            if (chunk.size < perRow) {
                repeat(perRow - chunk.size) {
                    row.addView(View(context), UiKit.lp(0, 1, 1f))
                }
            }
            grid.addView(row, UiKit.matchWrap().also { if (rowIndex > 0) it.topMargin = dp(10f) })
        }
    }

    private fun dp(value: Float): Int = UiKit.dp(context, value)

    private fun getString(res: Int): String = context.getString(res)

    private fun getString(res: Int, vararg args: Any): String = context.getString(res, *args)
}
