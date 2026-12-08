package com.xoyo.launcher.ui

import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.xoyo.launcher.MainActivity
import com.xoyo.launcher.R
import com.xoyo.launcher.data.DeviceStats
import com.xoyo.launcher.data.Fmt
import com.xoyo.launcher.data.ImageLoader
import com.xoyo.launcher.data.LauncherBridge
import com.xoyo.launcher.data.McManifest
import com.xoyo.launcher.data.MinecraftRepo
import com.xoyo.launcher.data.ModProject
import com.xoyo.launcher.data.ModrinthRepo
import com.xoyo.launcher.data.NewsItem
import com.xoyo.launcher.data.NewsRepo

/**
 * Trang chủ: banner, thao tác nhanh, phiên bản mới nhất, mod nổi bật và các card bên phải.
 * Mọi con số đều lấy từ nguồn thật (Mojang, Modrinth, cảm biến hiệu năng của thiết bị).
 */
class HomeScreen(host: MainActivity) : Screen(host) {

    private val wide: Boolean = context.resources.getBoolean(R.bool.wide_layout)
    private val metrics = DeviceStats(host)

    private var ringFps: MetricRingView? = null
    private var ringRam: MetricRingView? = null
    private var ringCpu: MetricRingView? = null
    private var sparkline: SparklineView? = null
    private var perfCaption: TextView? = null

    private var latestId: TextView? = null
    private var latestDesc: TextView? = null
    private var latestChip: TextView? = null
    private var manifest: McManifest? = null

    private var modsContainer: LinearLayout? = null
    private var newsContainer: LinearLayout? = null
    private var performanceCardView: LinearLayout? = null
    private var newsCardView: LinearLayout? = null
    private var accountCardView: LinearLayout? = null
    private var railBuilt = false

    private val slides = ArrayList<View>()
    private val dots = ArrayList<View>()
    private var slideIndex = 0

    private var metricStarted = false

    override fun create(): View {
        val scroll = ScrollView(context).apply {
            isFillViewport = true
            clipToPadding = false
            scrollBarStyle = View.SCROLLBARS_OUTSIDE_OVERLAY
        }
        val column = UiKit.column(context)
        val horizontal = dp(if (wide) 24f else 14f)
        column.setPadding(horizontal, dp(6f), horizontal, dp(20f))

        add(column, banner())
        if (!wide) add(column, performanceCard(), 16f)
        add(column, quickActionsSection(), 18f)
        if (wide) {
            val row = UiKit.row(context).apply { gravity = Gravity.TOP }
            row.addView(latestVersionSection(), UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val mods = modsSection()
            row.addView(
                mods,
                UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.32f).also { it.marginStart = dp(18f) },
            )
            add(column, row, 18f)
        } else {
            add(column, latestVersionSection(), 18f)
            add(column, modsSection(), 18f)
        }

        scroll.addView(column, UiKit.matchMatch())
        metrics.onSample = { sample -> updateMetrics(sample) }
        loadManifest()
        loadMods()
        loadNews()
        return scroll
    }

    override fun onShow() {
        if (!metricStarted) {
            metricStarted = true
            metrics.start()
        }
    }

    override fun onHide() {
        metrics.stop()
        metricStarted = false
    }

    override fun onDestroy() {
        metrics.stop()
        metrics.onSample = null
        metricStarted = false
    }

    override fun onSearchSubmit(query: String) {
        if (query.isNotBlank()) host.searchVersions(query)
    }

    /** Gắn cột phải (bố cục rộng) — dựng một lần để không mất dữ liệu đo khi chuyển trang. */
    fun attachRail(rail: LinearLayout) {
        if (railBuilt) return
        railBuilt = true
        val account = accountChip()
        rail.addView(account, UiKit.matchWrap())
        val performance = performanceCard()
        rail.addView(performance, UiKit.matchWrap().also { it.topMargin = dp(14f) })
        val news = newsCard()
        rail.addView(news, UiKit.matchWrap().also { it.topMargin = dp(14f) })
    }

    // ---------------------------------------------------------------- banner

    private fun banner(): View {
        val frame = FrameLayout(context).apply {
            background = drawable(R.drawable.bg_banner_card)
            clipToOutline = true
            layoutParams = UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(if (wide) 232f else 178f))
        }
        val hero = heroSlide()
        val mods = modsSlide()
        frame.addView(hero, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        frame.addView(mods, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        mods.visibility = View.GONE
        slides.clear()
        slides.add(hero)
        slides.add(mods)

        val dotRow = buildDots(slides.size)
        frame.addView(
            dotRow,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END,
            ),
        )
        return frame
    }

    private fun heroSlide(): View {
        val frame = FrameLayout(context)
        val image = ImageView(context).apply {
            setImageResource(R.drawable.banner_hero)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        frame.addView(image, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        frame.addView(
            View(context).apply { background = drawable(R.drawable.bg_banner_overlay) },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )

        val body = UiKit.column(context)
        body.setPadding(dp(if (wide) 26f else 18f), dp(16f), dp(if (wide) 26f else 18f), dp(18f))

        val title = UiKit.text(
            context,
            getString(R.string.banner_title),
            if (wide) 32f else 24f,
            R.color.xoyo_text,
            bold = true,
            maxLines = 1,
        ).apply {
            letterSpacing = 0.005f
            setShadowLayer(18f, 0f, 6f, 0x668B5CF6)
        }
        body.addView(title)

        val subtitle = UiKit.text(
            context,
            getString(R.string.banner_subtitle),
            if (wide) 14f else 12.5f,
            R.color.xoyo_text_dim,
            maxLines = 1,
        )
        body.addView(subtitle, UiKit.matchWrap().also { it.topMargin = dp(4f) })

        val tags = UiKit.row(context)
        tags.addView(UiKit.icon(context, R.drawable.ic_bolt, 12f, R.color.xoyo_amber))
        val tagText = UiKit.text(
            context,
            getString(R.string.banner_tag_fast) + "   •   " + getString(R.string.banner_tag_smooth) +
                "   •   " + getString(R.string.banner_tag_full),
            11f,
            R.color.xoyo_text_muted,
            medium = true,
            maxLines = 1,
        )
        tags.addView(tagText, UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
            it.marginStart = dp(6f)
        })
        body.addView(tags, UiKit.matchWrap().also { it.topMargin = dp(8f) })

        val buttons = UiKit.row(context)
        buttons.addView(primaryButton(R.drawable.ic_play, getString(R.string.banner_cta)) { host.goTo(Dest.LIBRARY) })
        val secondary = secondaryButton(getString(R.string.banner_more)) { host.goTo(Dest.MODS) }
        buttons.addView(secondary, UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40f)).also {
            it.marginStart = dp(10f)
        })
        body.addView(buttons, UiKit.matchWrap().also { it.topMargin = dp(14f) })

        frame.addView(
            body,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            ),
        )
        return frame
    }

    private fun modsSlide(): View {
        val frame = FrameLayout(context).apply {
            background = drawable(R.drawable.bg_banner_alt)
            clipToOutline = true
        }
        val watermark = ImageView(context).apply {
            setImageResource(R.drawable.ic_logo_x)
            alpha = 0.12f
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        frame.addView(
            watermark,
            FrameLayout.LayoutParams(dp(210f), dp(210f), Gravity.END or Gravity.CENTER_VERTICAL).also {
                it.marginEnd = dp(10f)
            },
        )

        val body = UiKit.column(context)
        body.setPadding(dp(if (wide) 26f else 18f), dp(16f), dp(if (wide) 26f else 18f), dp(18f))
        body.addView(
            UiKit.text(
                context,
                getString(R.string.banner2_title),
                if (wide) 25f else 19f,
                R.color.xoyo_text,
                bold = true,
                maxLines = 1,
            ),
        )
        body.addView(
            UiKit.text(
                context,
                getString(R.string.banner2_subtitle),
                if (wide) 13f else 11.5f,
                R.color.xoyo_text_dim,
                maxLines = 2,
            ),
            UiKit.matchWrap().also { it.topMargin = dp(6f) },
        )
        val buttons = UiKit.row(context)
        buttons.addView(primaryButton(R.drawable.ic_mods, getString(R.string.banner2_cta)) { host.goTo(Dest.MODS) })
        buttons.addView(
            secondaryButton(getString(R.string.banner2_more)) { host.openLink("https://modrinth.com/") },
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40f)).also { it.marginStart = dp(10f) },
        )
        body.addView(buttons, UiKit.matchWrap().also { it.topMargin = dp(14f) })

        frame.addView(
            body,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM,
            ),
        )
        return frame
    }

    private fun buildDots(count: Int): View {
        dots.clear()
        val row = UiKit.row(context)
        row.setPadding(dp(12f), dp(14f), dp(12f), dp(14f))
        repeat(count) { index ->
            val holder = FrameLayout(context)
            val dot = View(context)
            holder.addView(dot, FrameLayout.LayoutParams(dp(7f), dp(7f), Gravity.CENTER))
            holder.isClickable = true
            holder.setOnClickListener { showSlide(index) }
            dots.add(dot)
            row.addView(holder, UiKit.lp(dp(22f), dp(22f)))
        }
        styleDots()
        return row
    }

    private fun styleDots() {
        dots.forEachIndexed { index, dot ->
            dot.background = drawable(if (index == slideIndex) R.drawable.bg_dot_purple else R.drawable.bg_dot)
            dot.alpha = if (index == slideIndex) 1f else 0.45f
        }
    }

    private fun showSlide(index: Int) {
        if (index !in slides.indices || index == slideIndex) return
        slideIndex = index
        slides.forEachIndexed { i, view ->
            if (i == index) {
                view.visibility = View.VISIBLE
                if (host.prefs.reducedMotion) {
                    view.alpha = 1f
                } else {
                    view.alpha = 0f
                    view.animate().alpha(1f).setDuration(200).start()
                }
            } else {
                view.visibility = View.GONE
            }
        }
        styleDots()
    }

    // --------------------------------------------------------- quick actions

    private class QuickAction(
        val iconRes: Int,
        val titleRes: Int,
        val descRes: Int,
        val primary: Boolean,
        val onClick: () -> Unit,
    )

    private fun quickActions(): List<QuickAction> = listOf(
        QuickAction(R.drawable.ic_play, R.string.quick_play, R.string.quick_play_desc, true) {
            LauncherBridge.play(context, manifest?.latestRelease)
        },
        QuickAction(R.drawable.ic_pack, R.string.quick_versions, R.string.quick_versions_desc, false) {
            host.goTo(Dest.LIBRARY)
        },
        QuickAction(R.drawable.ic_mods, R.string.quick_mods, R.string.quick_mods_desc, false) {
            host.goTo(Dest.MODS)
        },
        QuickAction(R.drawable.ic_shaders, R.string.quick_resources, R.string.quick_resources_desc, false) {
            host.goTo(Dest.PACKS)
        },
        QuickAction(R.drawable.ic_server, R.string.quick_server, R.string.quick_server_desc, false) {
            host.goTo(Dest.SERVERS)
        },
        QuickAction(R.drawable.ic_account, R.string.quick_account, R.string.quick_account_desc, false) {
            host.goTo(Dest.ACCOUNT)
        },
    )

    private fun quickActionsSection(): View {
        val column = UiKit.column(context)
        column.addView(sectionHeader(R.drawable.ic_bolt, getString(R.string.quick_title), null))
        val actions = quickActions()
        if (wide) {
            val row = UiKit.row(context)
            actions.forEachIndexed { index, action ->
                val params = UiKit.lp(0, dp(112f), 1f)
                if (index > 0) params.marginStart = dp(10f)
                row.addView(quickActionCard(action), params)
            }
            column.addView(row, UiKit.matchWrap().also { it.topMargin = dp(10f) })
        } else {
            val grid = UiKit.column(context)
            actions.chunked(3).forEachIndexed { rowIndex, chunk ->
                val row = UiKit.row(context)
                chunk.forEachIndexed { index, action ->
                    val params = UiKit.lp(0, dp(112f), 1f)
                    if (index > 0) params.marginStart = dp(10f)
                    row.addView(quickActionCard(action), params)
                }
                grid.addView(row, UiKit.matchWrap().also { if (rowIndex > 0) it.topMargin = dp(10f) })
            }
            column.addView(grid, UiKit.matchWrap().also { it.topMargin = dp(10f) })
        }
        return column
    }

    private fun quickActionCard(action: QuickAction): View {
        val card = UiKit.column(context).apply {
            background = drawable(if (action.primary) R.drawable.bg_quick_primary else R.drawable.bg_card_soft)
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setPadding(dp(8f), dp(12f), dp(8f), dp(10f))
            isClickable = true
            isFocusable = true
            setOnClickListener { action.onClick() }
        }
        UiKit.pressScale(card, !host.prefs.reducedMotion)
        val tileTint = if (action.primary) R.color.xoyo_text else R.color.xoyo_purple_light
        val tileBg = if (action.primary) R.drawable.bg_icon_tile_selected else R.drawable.bg_icon_tile
        card.addView(UiKit.tile(context, action.iconRes, 32f, 17f, tileTint, tileBg))
        val title = UiKit.text(context, getString(action.titleRes), 12f, R.color.xoyo_text, medium = true, maxLines = 2)
        title.gravity = Gravity.CENTER_HORIZONTAL
        card.addView(title, UiKit.matchWrap().also { it.topMargin = dp(7f) })
        val description = UiKit.text(
            context,
            getString(action.descRes),
            9.5f,
            if (action.primary) R.color.xoyo_text_dim else R.color.xoyo_text_muted,
            maxLines = 1,
        )
        description.gravity = Gravity.CENTER_HORIZONTAL
        card.addView(description, UiKit.matchWrap().also { it.topMargin = dp(2f) })
        return card
    }

    // -------------------------------------------------------- latest version

    private fun latestVersionSection(): View {
        val column = UiKit.column(context)
        latestChip = UiKit.text(context, "…", 10.5f, R.color.xoyo_purple_light, medium = true, maxLines = 1).apply {
            background = drawable(R.drawable.bg_chip_purple)
            setPadding(dp(9f), dp(3f), dp(9f), dp(3f))
        }
        column.addView(sectionHeader(R.drawable.ic_pack, getString(R.string.latest_title), latestChip))
        column.addView(
            latestVersionCard(),
            UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(if (wide) 196f else 184f)).also {
                it.topMargin = dp(10f)
            },
        )
        return column
    }

    private fun latestVersionCard(): View {
        val frame = FrameLayout(context).apply {
            background = drawable(R.drawable.bg_banner_card)
            clipToOutline = true
        }
        val image = ImageView(context).apply {
            setImageResource(R.drawable.version_thumb)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        frame.addView(image, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        frame.addView(
            View(context).apply { background = drawable(R.drawable.bg_banner_overlay) },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )

        val body = UiKit.column(context)
        body.setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
        latestId = UiKit.text(context, "—", if (wide) 25f else 22f, R.color.xoyo_text, bold = true, maxLines = 1)
        body.addView(latestId)
        latestDesc = UiKit.text(
            context,
            getString(R.string.latest_loading),
            11f,
            R.color.xoyo_text_dim,
            maxLines = 2,
        )
        body.addView(latestDesc, UiKit.matchWrap().also { it.topMargin = dp(2f) })

        val chips = UiKit.row(context)
        chips.addView(badge(R.drawable.ic_check, getString(R.string.latest_stable), R.drawable.bg_chip_green, R.color.xoyo_green))
        chips.addView(
            badge(R.drawable.ic_bolt, getString(R.string.latest_recommended), R.drawable.bg_chip_purple, R.color.xoyo_purple_light),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(8f)
            },
        )
        body.addView(chips, UiKit.matchWrap().also { it.topMargin = dp(10f) })

        body.addView(UiKit.spacer(context))

        val actionRow = UiKit.row(context)
        actionRow.addView(UiKit.spacer(context))
        actionRow.addView(
            primaryButton(R.drawable.ic_arrow_right, getString(R.string.latest_play)) {
                LauncherBridge.play(context, manifest?.latestRelease)
            },
        )
        body.addView(actionRow, UiKit.matchWrap().also { it.topMargin = dp(10f) })

        frame.addView(body, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return frame
    }

    private fun loadManifest() {
        MinecraftRepo.load { result, _ ->
            safe {
                if (result != null) bindManifest(result) else bindManifestError()
            }
        }
    }

    private fun bindManifest(data: McManifest) {
        manifest = data
        latestId?.text = data.latestRelease
        latestChip?.text = data.latestRelease
        val version = data.version(data.latestRelease)
        latestDesc?.text = if (version != null) {
            getString(R.string.latest_desc) + " · " + MinecraftRepo.formatDate(version.releaseTime)
        } else {
            getString(R.string.latest_desc)
        }
    }

    private fun bindManifestError() {
        latestId?.text = "—"
        latestChip?.text = "—"
        latestDesc?.text = getString(R.string.latest_error)
    }

    // ------------------------------------------------------------------ mods

    private fun modsSection(): View {
        val column = UiKit.column(context)
        column.addView(
            sectionHeader(
                R.drawable.ic_mods,
                getString(R.string.mods_title),
                textLink(getString(R.string.see_all)) { host.goTo(Dest.MODS) },
            ),
        )
        val container = UiKit.column(context)
        modsContainer = container
        column.addView(container, UiKit.matchWrap().also { it.topMargin = dp(10f) })
        showModSkeletons()
        return column
    }

    private fun showModSkeletons() {
        val container = modsContainer ?: return
        container.removeAllViews()
        if (wide) {
            val row = UiKit.row(context)
            repeat(4) { index ->
                val params = UiKit.lp(0, dp(148f), 1f)
                if (index > 0) params.marginStart = dp(10f)
                row.addView(UiKit.skeleton(context, 0f, 148f, R.drawable.bg_card_soft), params)
            }
            container.addView(row)
        } else {
            repeat(2) { rowIndex ->
                val row = UiKit.row(context)
                repeat(2) { index ->
                    val params = UiKit.lp(0, dp(140f), 1f)
                    if (index > 0) params.marginStart = dp(10f)
                    row.addView(UiKit.skeleton(context, 0f, 140f, R.drawable.bg_card_soft), params)
                }
                container.addView(row, UiKit.matchWrap().also { if (rowIndex > 0) it.topMargin = dp(10f) })
            }
        }
    }

    private fun loadMods() {
        ModrinthRepo.featured { result, _ ->
            safe {
                if (result == null) {
                    showModsError()
                } else {
                    renderMods(result)
                }
            }
        }
    }

    private fun showModsError() {
        val container = modsContainer ?: return
        container.removeAllViews()
        val card = UiKit.column(context).apply {
            background = drawable(R.drawable.bg_card_soft)
            setPadding(dp(14f), dp(14f), dp(14f), dp(14f))
        }
        card.addView(UiKit.text(context, getString(R.string.mods_error), 11.5f, R.color.xoyo_text_muted, maxLines = 2))
        card.addView(
            textLink(getString(R.string.retry)) { showModSkeletons(); loadMods() },
            UiKit.matchWrap().also { it.topMargin = dp(8f) },
        )
        container.addView(card)
    }

    private fun renderMods(projects: List<ModProject>) {
        val container = modsContainer ?: return
        val ordered = ModrinthRepo.featuredSlugs.mapNotNull { slug -> projects.firstOrNull { it.slug == slug } }
        if (ordered.isEmpty()) {
            showModsError()
            return
        }
        container.removeAllViews()
        if (wide) {
            val row = UiKit.row(context).apply { gravity = Gravity.TOP }
            ordered.forEachIndexed { index, project ->
                val params = UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                if (index > 0) params.marginStart = dp(10f)
                row.addView(modCard(project), params)
            }
            container.addView(row)
        } else {
            ordered.chunked(2).forEachIndexed { rowIndex, chunk ->
                val row = UiKit.row(context).apply { gravity = Gravity.TOP }
                chunk.forEachIndexed { index, project ->
                    val params = UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    if (index > 0) params.marginStart = dp(10f)
                    row.addView(modCard(project), params)
                }
                container.addView(row, UiKit.matchWrap().also { if (rowIndex > 0) it.topMargin = dp(10f) })
            }
        }
    }

    private fun modCard(project: ModProject): View {
        val card = UiKit.column(context).apply {
            background = drawable(R.drawable.bg_card_soft)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(10f), dp(14f), dp(10f), dp(12f))
            isClickable = true
            isFocusable = true
            setOnClickListener { host.openLink(project.pageUrl) }
        }
        UiKit.pressScale(card, !host.prefs.reducedMotion)

        val icon = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        card.addView(icon, UiKit.lp(dp(40f), dp(40f)))
        ImageLoader.load(project.iconUrl, icon, R.drawable.ic_mods)
        if (project.iconUrl == null) {
            icon.imageTintList = ContextCompat.getColorStateList(context, R.color.xoyo_purple_light)
        }

        val title = UiKit.text(context, project.title, 12f, R.color.xoyo_text, medium = true, maxLines = 1)
        title.gravity = Gravity.CENTER_HORIZONTAL
        card.addView(title, UiKit.matchWrap().also { it.topMargin = dp(8f) })
        val description = UiKit.text(context, project.description, 9.5f, R.color.xoyo_text_muted, maxLines = 2)
        description.gravity = Gravity.CENTER_HORIZONTAL
        card.addView(description, UiKit.matchWrap().also { it.topMargin = dp(3f) })
        project.downloads?.let { downloads ->
            val downloadsRow = UiKit.row(context).apply { gravity = Gravity.CENTER_HORIZONTAL }
            downloadsRow.addView(UiKit.icon(context, R.drawable.ic_download, 11f, R.color.xoyo_text_muted))
            downloadsRow.addView(
                UiKit.text(
                    context,
                    getString(R.string.downloads_format, Fmt.compactCount(downloads)),
                    9.5f,
                    R.color.xoyo_text_muted,
                    maxLines = 1,
                ),
                UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                    it.marginStart = dp(4f)
                },
            )
            card.addView(downloadsRow, UiKit.matchWrap().also { it.topMargin = dp(8f) })
        }
        return card
    }

    // ------------------------------------------------------- right rail cards

    private fun accountChip(): View {
        if (accountCardView != null) return accountCardView!!
        val card = UiKit.row(context).apply {
            background = drawable(R.drawable.bg_card)
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
            isClickable = true
            isFocusable = true
            setOnClickListener { host.goTo(Dest.ACCOUNT) }
        }
        val avatarFrame = FrameLayout(context).apply { background = drawable(R.drawable.bg_avatar) }
        val avatar = ImageView(context)
        avatar.setImageResource(R.drawable.ic_account)
        avatar.imageTintList = ContextCompat.getColorStateList(context, R.color.xoyo_text)
        avatarFrame.addView(avatar, FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER))
        card.addView(avatarFrame, UiKit.lp(dp(40f), dp(40f)))

        val texts = UiKit.column(context)
        texts.addView(
            UiKit.text(context, getString(R.string.account_signed_out), 12.5f, R.color.xoyo_text, medium = true, maxLines = 1),
        )
        val status = UiKit.row(context)
        val dot = View(context).apply { background = drawable(R.drawable.bg_dot) }
        status.addView(dot, UiKit.lp(dp(6f), dp(6f)))
        status.addView(
            UiKit.text(context, getString(R.string.account_offline), 10f, R.color.xoyo_text_muted, maxLines = 1),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(6f)
            },
        )
        texts.addView(status, UiKit.matchWrap().also { it.topMargin = dp(3f) })
        card.addView(texts, UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also { it.marginStart = dp(10f) })
        card.addView(UiKit.icon(context, R.drawable.ic_chevron_right, 16f, R.color.xoyo_text_muted))
        accountCardView = card
        return card
    }

    private fun performanceCard(): View {
        performanceCardView?.let { return it }
        val card = UiKit.column(context).apply {
            background = drawable(R.drawable.bg_card)
            setPadding(dp(14f), dp(12f), dp(14f), dp(10f))
        }
        card.addView(sectionHeader(R.drawable.ic_chart, getString(R.string.perf_title), null))

        val green = UiKit.color(context, R.color.xoyo_green)
        val blue = UiKit.color(context, R.color.xoyo_blue)
        val amber = UiKit.color(context, R.color.xoyo_amber)
        // GPU không được vẽ vì Android không có API tải GPU công khai, nên chỉ có ba vòng.
        val ringSize = if (wide) 86f else 76f
        ringFps = MetricRingView(context).apply { setMetric(getString(R.string.perf_fps), null, "—", green) }
        ringRam = MetricRingView(context).apply { setMetric(getString(R.string.perf_ram), null, "—", blue) }
        ringCpu = MetricRingView(context).apply { setMetric(getString(R.string.perf_cpu), null, "—", amber) }

        if (wide) {
            val row1 = UiKit.row(context)
            row1.addView(ringCell(ringFps!!, ringSize), UiKit.lp(0, dp(ringSize), 1f))
            row1.addView(ringCell(ringRam!!, ringSize), UiKit.lp(0, dp(ringSize), 1f))
            card.addView(row1, UiKit.matchWrap().also { it.topMargin = dp(8f) })

            val row2 = UiKit.row(context)
            row2.addView(ringCell(ringCpu!!, ringSize), UiKit.lp(0, dp(ringSize), 1f))
            row2.addView(UiKit.spacer(context), UiKit.lp(0, dp(ringSize), 1f))
            card.addView(row2, UiKit.matchWrap().also { it.topMargin = dp(6f) })
        } else {
            val row = UiKit.row(context)
            row.addView(ringCell(ringFps!!, ringSize), UiKit.lp(0, dp(ringSize), 1f))
            row.addView(ringCell(ringRam!!, ringSize), UiKit.lp(0, dp(ringSize), 1f))
            row.addView(ringCell(ringCpu!!, ringSize), UiKit.lp(0, dp(ringSize), 1f))
            card.addView(row, UiKit.matchWrap().also { it.topMargin = dp(10f) })
        }

        sparkline = SparklineView(context)
        card.addView(sparkline, UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(50f)).also {
            it.topMargin = dp(6f)
        })

        perfCaption = UiKit.text(context, getString(R.string.perf_measuring), 9.5f, R.color.xoyo_text_muted, maxLines = 1)
        card.addView(perfCaption, UiKit.matchWrap().also { it.topMargin = dp(4f) })

        performanceCardView = card
        return card
    }

    private fun ringCell(ring: MetricRingView, sizeDp: Float): View {
        val cell = FrameLayout(context)
        cell.addView(ring, FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), Gravity.CENTER))
        return cell
    }

    private fun updateMetrics(sample: DeviceStats.Sample) {
        sample.fps?.let { fps ->
            ringFps?.setMetric(
                getString(R.string.perf_fps),
                (fps.coerceIn(0, 120) * 100) / 120,
                fps.toString(),
                UiKit.color(context, R.color.xoyo_green),
            )
        }
        sample.ramPercent?.let { ram ->
            ringRam?.setMetric(
                getString(R.string.perf_ram),
                ram,
                "$ram%",
                UiKit.color(context, R.color.xoyo_blue),
            )
        }
        sample.cpuPercent?.let { cpu ->
            ringCpu?.setMetric(
                getString(R.string.perf_cpu),
                cpu,
                "$cpu%",
                UiKit.color(context, R.color.xoyo_amber),
            )
            sparkline?.push(cpu)
            perfCaption?.text = getString(R.string.perf_caption_cpu)
        }
    }

    private fun newsCard(): View {
        newsCardView?.let { return it }
        val card = UiKit.column(context).apply {
            background = drawable(R.drawable.bg_card)
            setPadding(dp(14f), dp(12f), dp(12f), dp(8f))
        }
        card.addView(
            sectionHeader(
                R.drawable.ic_globe,
                getString(R.string.news_title),
                textLink(getString(R.string.see_all)) { host.openLink("https://www.minecraft.net/en-us/articles") },
            ),
        )
        val container = UiKit.column(context)
        newsContainer = container
        card.addView(container, UiKit.matchWrap().also { it.topMargin = dp(2f) })
        newsCardView = card
        // Khung xương trong lúc chờ dữ liệu tin tức thật.
        repeat(3) { index ->
            container.addView(
                UiKit.skeleton(context, 0f, 58f, R.drawable.bg_card_soft),
                UiKit.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(58f)).also {
                    if (index > 0) it.topMargin = dp(8f)
                },
            )
        }
        return card
    }

    private fun loadNews() {
        NewsRepo.load { result, _ ->
            safe {
                val container = newsContainer ?: return@safe
                container.removeAllViews()
                if (result.isNullOrEmpty()) {
                    container.addView(
                        UiKit.text(context, getString(R.string.news_error), 11f, R.color.xoyo_text_muted, maxLines = 2),
                        UiKit.matchWrap().also { it.topMargin = dp(8f) },
                    )
                    return@safe
                }
                val limit = if (wide) 3 else 4
                result.take(limit).forEach { item -> container.addView(newsRow(item)) }
            }
        }
    }

    private fun newsRow(item: NewsItem): View {
        val row = UiKit.row(context).apply {
            gravity = Gravity.TOP
            setPadding(0, dp(8f), 0, dp(8f))
            if (item.link != null) {
                isClickable = true
                isFocusable = true
                setOnClickListener { host.openLink(item.link) }
            }
        }
        val thumb = ImageView(context).apply {
            background = drawable(R.drawable.bg_thumb_round)
            clipToOutline = true
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        row.addView(thumb, UiKit.lp(dp(50f), dp(50f)))
        ImageLoader.load(item.imageUrl, thumb, R.drawable.ic_globe)

        val texts = UiKit.column(context)
        texts.addView(UiKit.text(context, item.title, 11.5f, R.color.xoyo_text, maxLines = 2))
        texts.addView(
            UiKit.text(context, Fmt.date(item.date), 9.5f, R.color.xoyo_text_muted, maxLines = 1),
            UiKit.matchWrap().also { it.topMargin = dp(3f) },
        )
        row.addView(texts, UiKit.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also { it.marginStart = dp(10f) })
        return row
    }

    // --------------------------------------------------------------- widgets

    private fun sectionHeader(iconRes: Int, title: String, trailing: View?): View {
        val row = UiKit.row(context)
        row.addView(UiKit.icon(context, iconRes, 14f, R.color.xoyo_purple_light))
        row.addView(
            UiKit.text(context, title, 14f, R.color.xoyo_text, medium = true, maxLines = 1),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(7f)
            },
        )
        row.addView(UiKit.spacer(context))
        if (trailing != null) row.addView(trailing)
        return row
    }

    private fun textLink(label: String, onClick: () -> Unit): View {
        val row = UiKit.row(context).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        row.addView(UiKit.text(context, label, 10.5f, R.color.xoyo_text_muted, maxLines = 1))
        row.addView(
            UiKit.icon(context, R.drawable.ic_arrow_right, 12f, R.color.xoyo_text_muted),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(4f)
            },
        )
        return row
    }

    private fun badge(iconRes: Int, label: String, bgRes: Int, tintRes: Int): View {
        val row = UiKit.row(context).apply {
            background = drawable(bgRes)
            setPadding(dp(8f), dp(4f), dp(9f), dp(4f))
        }
        row.addView(UiKit.icon(context, iconRes, 10f, tintRes))
        row.addView(
            UiKit.text(context, label, 9.5f, tintRes, medium = true, maxLines = 1),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(4f)
            },
        )
        return row
    }

    private fun primaryButton(iconRes: Int, label: String, onClick: () -> Unit): View {
        val button = UiKit.row(context).apply {
            background = drawable(R.drawable.bg_btn_primary)
            setPadding(dp(16f), 0, dp(16f), 0)
            layoutParams = UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        UiKit.pressScale(button, !host.prefs.reducedMotion)
        button.addView(UiKit.icon(context, iconRes, 12f, R.color.xoyo_text))
        button.addView(
            UiKit.text(context, label, 12f, R.color.xoyo_text, medium = true, maxLines = 1),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(7f)
            },
        )
        return button
    }

    private fun secondaryButton(label: String, onClick: () -> Unit): View {
        val button = UiKit.row(context).apply {
            background = drawable(R.drawable.bg_btn_ghost)
            setPadding(dp(16f), 0, dp(12f), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        UiKit.pressScale(button, !host.prefs.reducedMotion)
        button.addView(UiKit.text(context, label, 12f, R.color.xoyo_text_dim, medium = true, maxLines = 1))
        button.addView(
            UiKit.icon(context, R.drawable.ic_arrow_right, 13f, R.color.xoyo_text_dim),
            UiKit.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).also {
                it.marginStart = dp(7f)
            },
        )
        return button
    }

    // --------------------------------------------------------------- helpers

    private fun add(parent: LinearLayout, child: View, topDp: Float = 0f) {
        // Giữ layoutParams riêng của từng khối (banner và card phiên bản có chiều cao cố định).
        parent.addView(child, child.layoutParams ?: UiKit.matchWrap())
        if (topDp > 0f) UiKit.margins(child, top = topDp)
    }

    private fun dp(value: Float): Int = UiKit.dp(context, value)

    private fun drawable(res: Int) = UiKit.drawable(context, res)

    private fun getString(res: Int): String = context.getString(res)

    private fun getString(res: Int, vararg args: Any): String = context.getString(res, *args)

    private fun safe(block: () -> Unit) {
        if (host.isFinishing || host.isDestroyed) return
        block()
    }
}
