package com.xoyo.launcher

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.xoyo.launcher.data.Prefs
import com.xoyo.launcher.ui.AccountScreen
import com.xoyo.launcher.ui.BrowseScreen
import com.xoyo.launcher.ui.Dest
import com.xoyo.launcher.ui.HomeScreen
import com.xoyo.launcher.ui.LibraryScreen
import com.xoyo.launcher.ui.Screen
import com.xoyo.launcher.ui.ServersScreen
import com.xoyo.launcher.ui.SettingsScreen
import com.xoyo.launcher.ui.SidebarView
import com.xoyo.launcher.ui.UiKit

/**
 * Vỏ ứng dụng: sidebar, thanh tìm kiếm, vùng nội dung và cột phải.
 * Bố cục rộng/nhỏ do resource qualifier quyết định (layout-w600dp), không cố định theo ảnh thiết kế.
 */
class MainActivity : AppCompatActivity() {

    lateinit var prefs: Prefs
        private set

    var wideLayout: Boolean = false
        private set

    private lateinit var sidebar: SidebarView
    private lateinit var contentHost: FrameLayout
    private lateinit var searchInput: EditText
    private var railHost: LinearLayout? = null
    private var railScroll: ScrollView? = null
    private var drawerHost: View? = null
    private var drawerScrim: View? = null
    private var bgScrim: View? = null

    private var currentDest: Dest? = null
    private val screens = HashMap<Dest, Screen>()
    private val searchHandler = Handler(Looper.getMainLooper())
    private var pendingSearch: Runnable? = null
    private var suppressSearch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        prefs = Prefs(this)
        wideLayout = resources.getBoolean(R.bool.wide_layout)

        sidebar = findViewById(R.id.sidebar)
        contentHost = findViewById(R.id.content_host)
        searchInput = findViewById(R.id.search_input)
        railHost = findViewById<View>(R.id.rail_host) as? LinearLayout
        railScroll = findViewById<View>(R.id.rail_scroll) as? ScrollView
        drawerHost = findViewById<View>(R.id.drawer_host)
        drawerScrim = findViewById<View>(R.id.drawer_scrim)
        bgScrim = findViewById<View>(R.id.bg_scrim)

        bgScrim?.alpha = prefs.backgroundDim / 100f
        applyInsets()
        setupSidebar()
        setupTopBar()
        setupSearch()
        updateFooter()
        setupBackHandling()

        val restored = savedInstanceState?.getString(KEY_DEST)
            ?.let { name -> runCatching { Dest.valueOf(name) }.getOrNull() }
        goTo(restored ?: Dest.HOME)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        currentDest?.let { outState.putString(KEY_DEST, it.name) }
    }

    override fun onDestroy() {
        searchHandler.removeCallbacksAndMessages(null)
        screens.values.forEach { it.onDestroy() }
        screens.clear()
        super.onDestroy()
    }

    // ------------------------------------------------------------- navigation

    fun goTo(dest: Dest) {
        if (dest == currentDest && contentHost.childCount > 0) {
            screens[dest]?.onShow()
            closeDrawer()
            return
        }
        currentDest?.let { screens[it]?.onHide() }
        val screen = screens.getOrPut(dest) { createScreen(dest) }
        val view = screen.view()
        (view.parent as? ViewGroup)?.removeView(view)
        contentHost.removeAllViews()
        contentHost.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        currentDest = dest
        sidebar.setSelected(dest)
        applyRail(dest, screen)
        screen.onShow()
        animateIn(view)
        setSearchText("")
        closeDrawer()
    }

    fun searchVersions(query: String) {
        goTo(Dest.LIBRARY)
        setSearchText(query)
        screens[Dest.LIBRARY]?.onSearch(query)
    }

    private fun createScreen(dest: Dest): Screen = when (dest) {
        Dest.HOME -> HomeScreen(this)
        Dest.LIBRARY -> LibraryScreen(this)
        Dest.MODS -> BrowseScreen(this, "mod", R.string.mods_screen_title, R.string.mods_screen_subtitle)
        Dest.PACKS -> BrowseScreen(this, "resourcepack", R.string.packs_title, R.string.packs_subtitle)
        Dest.SHADERS -> BrowseScreen(this, "shader", R.string.shaders_title, R.string.shaders_subtitle)
        Dest.SERVERS -> ServersScreen(this)
        Dest.ACCOUNT -> AccountScreen(this)
        Dest.SETTINGS -> SettingsScreen(this)
    }

    private fun applyRail(dest: Dest, screen: Screen) {
        val rail = railHost ?: return
        val show = wideLayout && dest == Dest.HOME
        railScroll?.visibility = if (show) View.VISIBLE else View.GONE
        if (show) (screen as? HomeScreen)?.attachRail(rail)
    }

    private fun animateIn(view: View) {
        if (prefs.reducedMotion) {
            view.alpha = 1f
            view.translationY = 0f
            return
        }
        view.alpha = 0f
        view.translationY = UiKit.dp(this, 8f).toFloat()
        view.animate().alpha(1f).translationY(0f).setDuration(180).start()
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    drawerHost?.visibility == View.VISIBLE -> closeDrawer()
                    currentDest != Dest.HOME -> goTo(Dest.HOME)
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    // ------------------------------------------------------------------ shell

    private fun setupSidebar() {
        sidebar.setWideMode(wideLayout)
        sidebar.onNavigate = { dest -> goTo(dest) }
        sidebar.onMore = { showMoreDialog() }
        sidebar.onCollapseToggled = { collapsed ->
            prefs.sidebarCollapsed = collapsed
            prefs.sidebarChosenByUser = true
        }
        // Màn hình ngang hẹp (ví dụ điện thoại xoay ngang) tự thu gọn lần đầu cho đủ chỗ.
        val autoCollapse = wideLayout &&
            resources.configuration.screenWidthDp < 1024 &&
            !prefs.sidebarChosenByUser
        if (wideLayout) sidebar.setCollapsed(prefs.sidebarCollapsed || autoCollapse, animate = false)
        sidebar.setSelected(currentDest ?: Dest.HOME)
    }

    private fun setupTopBar() {
        findViewById<View>(R.id.bell_button).setOnClickListener { showNotifications() }
        findViewById<View>(R.id.menu_button)?.setOnClickListener { openDrawer() }
        drawerScrim?.setOnClickListener { closeDrawer() }

        // Gợi ý phím tắt chỉ hiện khi thiết bị có bàn phím cứng.
        val hasHardwareKeyboard =
            resources.configuration.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO ||
                resources.configuration.keyboard != Configuration.KEYBOARD_NOKEYS
        val hintVisibility = if (hasHardwareKeyboard) View.VISIBLE else View.GONE
        findViewById<View>(R.id.search_hint_ctrl)?.visibility = hintVisibility
        findViewById<View>(R.id.search_hint_key)?.visibility = hintVisibility
    }

    private fun setupSearch() {
        searchInput.setOnEditorActionListener { _, actionId, event ->
            val enter = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                submitSearch()
                true
            } else {
                false
            }
        }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(s: Editable?) {
                if (suppressSearch) return
                pendingSearch?.let(searchHandler::removeCallbacks)
                val query = s?.toString().orEmpty()
                val runnable = Runnable { screens[currentDest ?: Dest.HOME]?.onSearch(query) }
                pendingSearch = runnable
                searchHandler.postDelayed(runnable, 320)
            }
        })
    }

    private fun submitSearch() {
        val query = searchInput.text?.toString()?.trim().orEmpty()
        pendingSearch?.let(searchHandler::removeCallbacks)
        screens[currentDest ?: Dest.HOME]?.onSearchSubmit(query)
        hideKeyboard()
    }

    private fun setSearchText(text: String) {
        if (searchInput.text?.toString() == text) return
        suppressSearch = true
        searchInput.setText(text)
        searchInput.setSelection(searchInput.text?.length ?: 0)
        suppressSearch = false
    }

    private fun hideKeyboard() {
        val manager = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        manager?.hideSoftInputFromWindow(searchInput.windowToken, 0)
        searchInput.clearFocus()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.keyCode == KeyEvent.KEYCODE_K &&
            (event.isCtrlPressed || event.isMetaPressed)
        ) {
            searchInput.requestFocus()
            searchInput.setSelection(searchInput.text?.length ?: 0)
            val manager = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            manager?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun updateFooter() {
        findViewById<TextView>(R.id.footer_version).text =
            getString(R.string.footer_version, BuildConfig.VERSION_NAME)
    }

    private fun applyInsets() {
        val root = findViewById<View>(R.id.root) ?: return
        val topBar = findViewById<View>(R.id.top_bar)
        val footer = findViewById<View>(R.id.footer)
        val rail = railScroll
        val topBase = topBar.paddingTop
        val footerBase = footer.paddingBottom
        val sidebarBaseTop = sidebar.paddingTop
        val sidebarBaseBottom = sidebar.paddingBottom
        val railBaseTop = rail?.paddingTop ?: 0
        val railBaseBottom = rail?.paddingBottom ?: 0

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            topBar.setPadding(topBar.paddingLeft, topBase + bars.top, topBar.paddingRight, topBar.paddingBottom)
            footer.setPadding(footer.paddingLeft, footer.paddingTop, footer.paddingRight, footerBase + bars.bottom)
            sidebar.setPadding(
                sidebar.paddingLeft,
                sidebarBaseTop + bars.top,
                sidebar.paddingRight,
                sidebarBaseBottom + bars.bottom,
            )
            rail?.setPadding(rail.paddingLeft, railBaseTop + bars.top, rail.paddingRight, railBaseBottom + bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    private fun openDrawer() {
        val host = drawerHost ?: return
        if (host.visibility == View.VISIBLE) return
        host.visibility = View.VISIBLE
        if (prefs.reducedMotion) {
            sidebar.translationX = 0f
            drawerScrim?.alpha = 1f
            return
        }
        sidebar.translationX = -UiKit.dp(this, 300f).toFloat()
        drawerScrim?.alpha = 0f
        drawerScrim?.animate()?.alpha(1f)?.setDuration(180)?.start()
        sidebar.animate().translationX(0f).setDuration(220).start()
    }

    private fun closeDrawer() {
        val host = drawerHost ?: return
        if (host.visibility != View.VISIBLE) return
        if (prefs.reducedMotion) {
            host.visibility = View.GONE
            return
        }
        sidebar.animate()
            .translationX(-UiKit.dp(this, 300f).toFloat())
            .setDuration(170)
            .withEndAction {
                host.visibility = View.GONE
                sidebar.translationX = 0f
            }
            .start()
        drawerScrim?.animate()?.alpha(0f)?.setDuration(150)?.start()
    }

    // ------------------------------------------------------------ preferences

    fun applySidebarCollapsed(collapsed: Boolean) {
        prefs.sidebarChosenByUser = true
        sidebar.setCollapsed(collapsed, animate = true)
    }

    fun applyBackgroundDim(value: Int) {
        bgScrim?.alpha = value.coerceIn(45, 95) / 100f
    }

    // ---------------------------------------------------------------- dialogs

    private fun showNotifications() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.notifications_title)
            .setMessage(R.string.notifications_empty)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun showMoreDialog() {
        val items = arrayOf(
            getString(R.string.more_sources),
            getString(R.string.more_website),
            getString(R.string.more_modrinth),
            getString(R.string.more_about),
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.more_title)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showSourcesDialog()
                    1 -> openLink("https://www.minecraft.net/")
                    2 -> openLink("https://modrinth.com/")
                    3 -> showAboutDialog()
                }
            }
            .show()
    }

    private fun showSourcesDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.more_sources)
            .setMessage(getString(R.string.settings_sources_value))
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun showAboutDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.app_name)
            .setMessage(getString(R.string.about_body, BuildConfig.VERSION_NAME))
            .setPositiveButton(R.string.close, null)
            .show()
    }

    fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.open_link_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        const val KEY_DEST = "xoyo_destination"
    }
}
