/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.activities

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.components.Components
import com.movtery.zalithlauncher.components.InstallableItem
import com.movtery.zalithlauncher.components.RuntimePack
import com.movtery.zalithlauncher.components.UnpackComponentsTask
import com.movtery.zalithlauncher.components.jre.Jre
import com.movtery.zalithlauncher.components.jre.UnpackJnaTask
import com.movtery.zalithlauncher.components.jre.UnpackJreTask
import com.movtery.zalithlauncher.context.readAssetFile
import com.movtery.zalithlauncher.legal.AvailableAgreement
import com.movtery.zalithlauncher.game.plugin.PluginLoader
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.path.GLOBAL_JSON
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.setting.launcherMMKV
import com.movtery.zalithlauncher.ui.base.BaseAppCompatActivity
import com.movtery.zalithlauncher.ui.screens.navigateOnce
import com.movtery.zalithlauncher.ui.screens.splash.SplashLoadingState
import com.movtery.zalithlauncher.ui.screens.splash.SplashOperation
import com.movtery.zalithlauncher.ui.screens.splash.SplashScreen
import com.movtery.zalithlauncher.ui.theme.ZalithLauncherTheme
import com.movtery.zalithlauncher.ui.theme.backgroundColor
import com.movtery.zalithlauncher.ui.theme.onBackgroundColor
import com.movtery.zalithlauncher.ui.theme.showThemed
import com.movtery.zalithlauncher.utils.device.Architecture
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.viewmodel.SplashBackStackViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "SplashActivity"

const val EXTRA_IMPORT_ACTION = "EXTRA_IMPORT_ACTION"
const val EXTRA_IMPORT_URI    = "EXTRA_IMPORT_URI"
const val EXTRA_IMPORT_TYPE   = "EXTRA_IMPORT_TYPE"

const val IMPORT_TYPE_MODPACK = "modpack"
const val IMPORT_TYPE_CONTROLS = "controls"
const val IMPORT_TYPE_UNKNOWN = "unknown"

private const val AGREEMENT_DATA_PATH = "legal/data.json"
private const val ACCEPTED_AGREEMENT_VERSION_KEY = "acceptedAgreementVersion"

@SuppressLint("CustomSplashScreen")
@AndroidEntryPoint
class SplashActivity : BaseAppCompatActivity() {
    private val unpackItems: MutableList<InstallableItem> = ArrayList()
    private val finishedTaskCount = AtomicInteger(0)
    private var unpackJob: Job? = null

    /** Đánh dấu danh sách unpackItems đã dựng xong ở luồng nền (xem startInitialization). */
    @Volatile
    private var unpackItemsReady = false

    /** Chuỗi thoát vòng tròn về MainActivity: đã bắt đầu / đã bàn giao để chống gọi trùng. */
    private var exitStarted = false
    private var exitHandedOff = false
    private val exitFallback = Runnable { doExitHandoff(false) }

    private var pendingImportIntent: Intent? = null

    private val backStackViewModel: SplashBackStackViewModel by viewModels()
    private val _availableAgreement = MutableStateFlow<AvailableAgreement?>(null)
    private val availableAgreement = _availableAgreement.asStateFlow()

    /** Tiến độ khởi tạo thật của ứng dụng, hiển thị trên màn hình chờ. */
    private val _loadingState = MutableStateFlow(SplashLoadingState())
    private val loadingState = _loadingState.asStateFlow()
    private var initJob: Job? = null

    private fun switchScreen(screen: SplashOperation) {
        backStackViewModel.splashScreen.backStack.navigateOnce(screen)
    }

    private suspend fun loadAvailableAgreement(): AvailableAgreement? = runCatching {
        withContext(Dispatchers.IO) {
            GLOBAL_JSON.decodeFromString(
                AvailableAgreement.serializer(),
                this@SplashActivity.readAssetFile(AGREEMENT_DATA_PATH)
            )
        }
    }.onFailure {
        Logger.warning(TAG, "Failed to load agreement data", it)
    }.getOrNull()

    private fun requiresAgreementConsent(): Boolean {
        val version = availableAgreement.value?.version ?: return false
        return launcherMMKV().getString(ACCEPTED_AGREEMENT_VERSION_KEY, null) != version
    }

    private fun acceptCurrentAgreement() {
        availableAgreement.value?.version?.let {
            launcherMMKV().putString(ACCEPTED_AGREEMENT_VERSION_KEY, it).apply()
        }
    }

    private fun showAgreementUpdateDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.agreement_update_title)
            .setMessage(R.string.agreement_update_message)
            .setPositiveButton(R.string.generic_confirm) { dialog, _ -> dialog.dismiss() }
            .showThemed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            ZalithLauncherTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = backgroundColor(),
                    contentColor = onBackgroundColor()
                ) {
                    SplashScreen(
                        startAllTask = { startAllTask() },
                        onWelcomeFinished = {
                            acceptCurrentAgreement()
                            switchScreen(SplashOperation.Loading)
                            checkTasksToMain()
                        },
                        onExitClick = { finishAffinity() },
                        availableAgreement = availableAgreement,
                        unpackItems = unpackItems,
                        screenViewModel = backStackViewModel,
                        loadingState = loadingState,
                        onRetryLoading = { startInitialization() },
                        onExitHandoff = { animateReveal -> doExitHandoff(animateReveal) }
                    )
                }
            }
        }

        startInitialization()
    }

    /**
     * Chạy toàn bộ bước khởi tạo trên luồng nền, cập nhật tiến độ thật.
     * Lỗi được hiển thị ngay trên màn hình chờ kèm nút thử lại, không chặn UI.
     */
    private fun startInitialization() {
        if (initJob?.isActive == true) return
        initJob = lifecycleScope.launch(Dispatchers.Main) {
            _loadingState.value = SplashLoadingState(
                progress = 0f,
                message = getString(R.string.splash_loading_preparing)
            )
            switchScreen(SplashOperation.Loading)

            try {
                // 检查安装包架构与设备不匹配
                if (!Architecture.isBuildArchCompatible(BuildKeys.BUILD_ARCH, Architecture.getDeviceArchitecture())) {
                    switchScreen(SplashOperation.ArchMismatch)
                    return@launch
                }

                // Đếm lại từ đầu để lần thử lại không cộng dồn sai.
                finishedTaskCount.set(0)
                _loadingState.update {
                    it.copy(progress = 0.08f, message = getString(R.string.splash_loading_preparing))
                }

                // XOYO: dựng danh sách mục giải nén ở luồng nền thay vì trên luồng chính
                // trước setContent, để frame intro đầu tiên hiện ngay khi vào app
                // (trước đây initUnpackItems() chặn luồng chính khiến splash hệ thống
                // đứng hình một khoảng trước khi intro xuất hiện).
                withContext(Dispatchers.IO) {
                    if (unpackItems.isEmpty()) initUnpackItems()
                }

                val agreement = withContext(Dispatchers.IO) {
                    coroutineScope {
                        // XOYO: nạp renderer và plugin song song với kiểm tra tài nguyên,
                        // để MainActivity không phải quét plugin trên luồng chính;
                        // thỏa thuận cũng đọc song song thay vì chờ sau rào này
                        val pluginJob = async { loadPluginsOffMain() }
                        val agreementJob = async { loadAvailableAgreement() }
                        val checkJob = async {
                            checkAllTask { checked, total, itemName ->
                                _loadingState.update {
                                    it.copy(
                                        progress = 0.08f + 0.62f * checked / total.coerceAtLeast(1),
                                        message = getString(R.string.splash_loading_checking, itemName)
                                    )
                                }
                            }
                        }
                        awaitAll(pluginJob, checkJob)
                        agreementJob.await()
                    }
                }

                _loadingState.update {
                    it.copy(progress = 0.78f, message = getString(R.string.splash_loading_agreement))
                }
                _availableAgreement.update { agreement }

                _loadingState.update {
                    it.copy(progress = 0.9f, message = getString(R.string.splash_loading_finishing))
                }

                // 检查协议同意情况
                val acceptedAgreementVersion = launcherMMKV().getString(ACCEPTED_AGREEMENT_VERSION_KEY, null)
                if (requiresAgreementConsent()) {
                    switchScreen(SplashOperation.Welcome)
                    // 曾同意过旧版的协议，发布对话框提醒
                    if (acceptedAgreementVersion != null) {
                        showAgreementUpdateDialog()
                    }
                } else {
                    checkTasksToMain()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (th: Throwable) {
                Logger.error(TAG, "Failed to initialize the launcher", th)
                _loadingState.value = SplashLoadingState(
                    progress = null,
                    error = th.message?.takeIf { it.isNotBlank() } ?: th.javaClass.simpleName
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        //若依赖未完成，暂存外部导入，待依赖完成后处理
        if (!areAllTasksFinished()) {
            if (isImportIntent(intent) && !isLauncherIntent(intent)) {
                pendingImportIntent = intent
                Logger.info(TAG, "Import intent received but dependencies are not ready, deferring.")
            }
            return
        }

        if (isImportIntent(intent) && !isLauncherIntent(intent)) {
            handleImportIntent(intent)
            finish()
        }
    }

    private fun initUnpackItems() {
        val built = ArrayList<InstallableItem>()
        Components.entries.forEach { component ->
            val task = UnpackComponentsTask(this@SplashActivity, component)
            built.add(
                InstallableItem(
                    component.displayName,
                    getString(component.summary),
                    task
                )
            )
        }
        Jre.entries.forEach { jre ->
            // XOYO lite: khởi động chỉ cài sẵn Java 25 cùng các component
            // thiết yếu (đã gồm các mục ở trên + JNA); Java 8/17/21 sẽ cài
            // kèm khi tải phiên bản tương ứng (xem GameInstaller). Bản full
            // giữ nguyên như cũ: giải nén mọi JRE từ APK.
            if (RuntimePack.isLiteBuild() && jre != Jre.JRE_25) return@forEach
            val task = UnpackJreTask(this@SplashActivity, jre)
            if (!task.isCheckFailed()) {
                built.add(
                    InstallableItem(
                        jre.jreName,
                        getString(jre.summary),
                        task
                    )
                )
            }
        }
        built.add(
            InstallableItem(
                "JNA",
                getString(R.string.unpack_screen_jna),
                UnpackJnaTask(this@SplashActivity)
            )
        )
        built.sort()
        unpackItems.addAll(built)
        unpackItemsReady = true
    }

    /**
     * XOYO: nạp renderer và plugin ở luồng nền. Renderers và driver chỉ đọc cấu hình tĩnh
     * và thư mục native của app, không cần file đã giải nén, nên có thể chạy trong lúc chờ.
     * Khi MainActivity gọi lại, PluginLoader đã khởi tạo nên bỏ qua.
     */
    private fun loadPluginsOffMain() {
        runCatching {
            Renderers.init()
            PluginLoader.loadAllPlugins(applicationContext, false)
        }.onFailure { Logger.error(TAG, "Failed to load plugins on splash", it) }
    }

    private suspend fun checkAllTask(
        onItemChecked: (checked: Int, total: Int, itemName: String) -> Unit = { _, _, _ -> }
    ) {
        //检查应用 assets 目录
        listAssetsPath("runtimes").forEach { filePath ->
            Logger.info(TAG, "The launcher contains the runtime environment: $filePath")
        }

        val total = unpackItems.size
        val checked = AtomicInteger(0)
        // XOYO: kiểm tra từng mục song song. Tiến độ đếm theo số mục đã xong.
        coroutineScope {
            unpackItems.map { item ->
                async {
                    val state = item.task.checkState()
                    item.updateState(state)
                    if (state == InstallableItem.State.FINISHED) {
                        finishedTaskCount.incrementAndGet()
                    }
                    onItemChecked(checked.incrementAndGet(), total, item.name)
                }
            }.awaitAll()
        }
    }

    private fun listAssetsPath(root: String): List<String> {
        return buildList {
            val rootFiles = runCatching {
                assets.list(root)?.takeIf { it.isNotEmpty() }
            }.getOrNull()
            if (rootFiles != null) {
                rootFiles.forEach { child ->
                    val childPath = "$root/$child"
                    val childFiles = runCatching {
                        assets.list(childPath)?.takeIf { it.isNotEmpty() }
                    }.getOrNull()

                    if (childFiles != null) {
                        addAll(listAssetsPath(childPath))
                    } else {
                        add(childPath)
                    }
                }
            } else {
                add(root)
            }
        }
    }

    private fun startAllTask() {
        if (unpackJob?.isActive == true) return
        switchScreen(SplashOperation.Unpacking)

        unpackJob = lifecycleScope.launch {
            val jobs = unpackItems
                .filter {
                    val state = it.state.value
                    state == InstallableItem.State.NOT_STARTED ||
                    state == InstallableItem.State.PENDING ||
                    state == InstallableItem.State.FAILED
                }
                .map { item ->
                    launch(Dispatchers.IO) {
                        item.updateState(InstallableItem.State.RUNNING)
                        item.task.updateMessage(null)
                        try {
                            item.task.run()
                            finishedTaskCount.incrementAndGet()
                            item.updateState(InstallableItem.State.FINISHED)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Logger.error(TAG, "Failed to install component: ${item.name}", e)
                            item.task.updateMessage(e.message ?: e.javaClass.simpleName)
                            item.updateState(InstallableItem.State.FAILED)
                        }
                    }
                }
            jobs.joinAll()
            if (areAllTasksFinished()) {
                ensureDefaultJavaRuntime()
                finishSplash()
            }
        }
    }

    private fun finishSplash() {
        val import = pendingImportIntent
            ?.takeIf { isImportIntent(it) && !isLauncherIntent(it) }
            ?: intent.takeIf { isImportIntent(it) && !isLauncherIntent(it) }

        if (import != null && handleImportIntent(import)) {
            finish()
        } else {
            beginExitToMain()
        }
    }

    private fun checkTasksToMain() {
        fun run(): Boolean {
            if (!areAllTasksFinished()) return false

            Logger.info(TAG, "All content that needs to be extracted is already the latest version!")

            if (isImportIntent(intent) && !isLauncherIntent(intent)) {
                val success = handleImportIntent(intent)
                if (success) {
                    finish()
                    return true
                }
            }

            ensureDefaultJavaRuntime()
            beginExitToMain()
            return true
        }

        val screen = if (run()) {
            SplashOperation.Loading
        } else {
            SplashOperation.Unpacking
        }
        switchScreen(screen)
    }

    /**
     * Bắt đầu chuỗi thoát vòng tròn lan tỏa: SplashLoadingScreen phát vòng tròn từ logo
     * rồi gọi bàn giao ở mốc SplashRevealSpec.HandoffMs; tới lúc đó MainActivity tiếp
     * tục lan vòng tròn và để lộ sảnh bên trong nó. Chốt an toàn 2,5 giây chống kẹt.
     */
    private fun beginExitToMain() {
        if (exitStarted) return
        exitStarted = true
        _loadingState.update {
            it.copy(
                progress = 1f,
                message = getString(R.string.splash_loading_finishing),
                finished = true
            )
        }
        window.decorView.postDelayed(exitFallback, 2500)
    }

    private fun doExitHandoff(animateReveal: Boolean) {
        if (exitHandedOff) return
        exitHandedOff = true
        window.decorView.removeCallbacks(exitFallback)
        val forward = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (animateReveal) {
                putExtra(MainActivity.EXTRA_SPLASH_REVEAL_START_MS, SystemClock.uptimeMillis())
            }
        }
        startActivity(forward)
        // Không crossfade: vòng tròn ở hai phía khớp nhau theo thời gian tuyệt đối
        // nên cắt thẳng vẫn liền mạch, đồng thời tránh hiện tượng intro mờ chồng lên sảnh.
        overridePendingTransition(0, 0)
        finish()
    }



    private fun handleImportIntent(source: Intent): Boolean {
        if (!isImportIntent(source)) return false

        val uri: Uri? = when (source.action) {
            Intent.ACTION_SEND -> {
                source.clipData?.getItemAt(0)?.uri
                    ?: source.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            Intent.ACTION_VIEW -> source.data
            else -> null
        }

        if (uri == null) {
            Logger.warning(TAG, "No valid import Uri found")
            return false
        } else {
            try {
                //可持久化访问授权
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                Logger.warning(TAG, "No persistable permission granted for $uri")
            }
        }

        val forward = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP

            putExtra(EXTRA_IMPORT_ACTION, source.action)
            putExtra(EXTRA_IMPORT_URI, uri)
            putExtra(EXTRA_IMPORT_TYPE, resolveImportType(source))
        }

        startActivity(forward)
        return true
    }

    /**
     * 根据 AndroidManifest 内为 activity-alias 配置的 meta-data 来判断导入类型
     */
    private fun resolveImportType(intent: Intent): String {
        val comp = intent.component ?: return IMPORT_TYPE_UNKNOWN
        val info = packageManager.getActivityInfo(comp, PackageManager.GET_META_DATA)
        return info.metaData?.getString("import_type") ?: IMPORT_TYPE_UNKNOWN
    }

    private fun isLauncherIntent(intent: Intent?): Boolean {
        return intent != null && intent.action == Intent.ACTION_MAIN &&
                intent.categories?.contains(Intent.CATEGORY_LAUNCHER) == true
    }

    private fun isImportIntent(intent: Intent?): Boolean {
        val comp = intent?.component ?: return false
        val info = packageManager.getActivityInfo(comp, PackageManager.GET_META_DATA)
        return info.metaData?.getString("import_type") != null
    }

    /** Đặt runtime Java mặc định nếu chưa có (cả khi gói runtime được hoãn tới lần tải phiên bản đầu ở bản lite). */
    private fun ensureDefaultJavaRuntime() {
        GameSettings.javaRuntime.apply {
            //检查并设置默认的Java环境
            if (getValue().isEmpty()) save(Jre.JRE_8.jreName)
        }
    }

    private fun areAllTasksFinished(): Boolean {
        return unpackItemsReady && finishedTaskCount.get() >= unpackItems.size
    }
}