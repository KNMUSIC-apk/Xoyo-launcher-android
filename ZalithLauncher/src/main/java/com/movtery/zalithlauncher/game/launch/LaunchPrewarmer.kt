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

package com.movtery.zalithlauncher.game.launch

import android.content.Context
import com.movtery.zalithlauncher.components.Components
import com.movtery.zalithlauncher.components.InstallableItem
import com.movtery.zalithlauncher.components.UnpackComponentsTask
import com.movtery.zalithlauncher.components.jre.Jre
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.VersionAccountStore
import com.movtery.zalithlauncher.game.account.auth_server.AuthServerHelper
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.game.account.microsoft.validateAccessToken
import com.movtery.zalithlauncher.game.account.refreshMicrosoft
import com.movtery.zalithlauncher.game.multirt.RuntimesManager
import com.movtery.zalithlauncher.game.path.getLibrariesHome
import com.movtery.zalithlauncher.game.version.download.DownloadMode
import com.movtery.zalithlauncher.game.version.download.MinecraftDownloader
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import com.movtery.zalithlauncher.game.version.installed.VersionInfoParser
import com.movtery.zalithlauncher.game.version.mod.AllModReader
import com.movtery.zalithlauncher.game.version.mod.LocalMod
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.device.Architecture
import com.movtery.zalithlauncher.utils.network.isNetworkAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

private const val TAG = "LaunchPrewarmer"

/** 上限：预热预取最多读入的字节数，避免把整个游戏目录都读一遍 */
private const val MAX_PREFETCH_BYTES = 512L * 1024 * 1024

/**
 * 预热：用户在大厅选中版本时，先在后台扫描模组并校验游戏文件完整性
 * （GameLaunchFlow 中最耗时的部分），点开始时可直接跳过这些重复工作。
 *
 * 安装或删除模组依然安全：扫描结果仅在 mods 目录指纹（文件名、大小、修改时间）
 * 未变化时才会被复用；文件完整性的变化由 MinecraftDownloader 的校验标记负责发现。
 */
object LaunchPrewarmer {
    private data class CachedMods(
        val key: String,
        val fingerprint: String,
        val mods: List<LocalMod>
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    private var job: Job? = null
    private var jobKey: String? = null
    private var warmedKey: String? = null
    private var cachedMods: CachedMods? = null

    /**
     * Khóa phiên tài khoản dùng chung với GameLaunchFlow: pre-warm và luồng bấm Chơi
     * không bao giờ refresh token cùng lúc (tránh hai lượt ghi đè token của nhau);
     * bên nào vào sau sẽ kiểm tra lại và bỏ qua nếu bên kia đã xử lý xong.
     */
    val sessionMutex = Mutex()

    /**
     * LWJGL 组件准备的互斥锁，与 Launcher.verifyLwjglNatives 共用：
     * 预热与启动不会同时解包同一组件（安装走 staging+原子替换，并发解包会互相打架）。
     */
    val lwjglMutex = Mutex()

    private fun isEnabled(): Boolean = RendererSettings.preWarmOnSelect.getValue()

    private fun versionKey(version: Version): String = version.getVersionPath().absolutePath

    /**
     * 为刚在大厅选中的版本启动预热。
     * 设置已关闭、同一版本正在预热时直接忽略。
     */
    fun warm(context: Context, version: Version) {
        if (!isEnabled()) return
        val key = versionKey(version)
        val appContext = context.applicationContext
        synchronized(lock) {
            // Đang chạy hoặc vừa chạy xong cho đúng phiên bản này thì không làm lại;
            // mods/file thay đổi vẫn được phát hiện nhờ vân tay và dấu kiểm chứng khi dùng.
            if (jobKey == key && (job?.isActive == true || warmedKey == key)) return
            val previous = job
            previous?.cancel()
            if (jobKey != key) warmedKey = null
            jobKey = key
            job = scope.launch {
                // Chờ lượt cũ (đã hủy) dừng hẳn rồi mới chạy lượt mới,
                // tránh hai lượt kiểm tra ghi đè cùng file dùng chung (assets).
                previous?.join()
                try {
                    warmInternal(appContext, version, key)
                    synchronized(lock) {
                        if (jobKey == key) warmedKey = key
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.warning(TAG, "Pre-warm failed: ${version.getVersionName()}", e)
                }
            }
        }
    }

    private suspend fun warmInternal(context: Context, version: Version, key: String) {
        val startAt = System.currentTimeMillis()
        val modsDir = VersionFolders.MOD.getDir(version.getGameDir())
        // 先算指纹再扫描：扫描期间 mods 变化会让指纹对不上，启动时自动重扫，
        // 绝不会用旧结果套到新模组上。
        val fingerprint = modsFingerprint(modsDir)
        val mods = AllModReader(modsDir).readAllLocals()
        synchronized(lock) {
            cachedMods = CachedMods(key, fingerprint, mods)
        }
        Logger.info(TAG, "Pre-warm mods scan done (${mods.size} mods): ${version.getVersionName()}")

        // 顺带在后台把账号会话验证好，点开始时就不必再等这次网络往返。
        warmAccountSession(context, version)

        // LWJGL 组件若尚未解包（首次启动/更新后），在这里提前解开，
        // 免得点开始后才在启动路径上同步等待整个组件解包。
        warmLwjglComponent(context, version)

        if (version.skipGameIntegrityCheck()) {
            Logger.info(TAG, "Pre-warm integrity check skipped by version setting: ${version.getVersionName()}")
            prefetchLaunchFiles(version)
            return
        }

        val downloadTask = MinecraftDownloader(
            context = context,
            version = version.getVersionInfo()?.minecraftVersion ?: version.getVersionName(),
            customName = version.getVersionName(),
            gameHome = version.getGameHome(),
            mode = DownloadMode.VERIFY_AND_REPAIR,
            // 后台预热用低得多的并发，避免抢占大厅操作与开机时的 CPU/IO
            maxDownloadThreads = 8,
            onError = { message -> Logger.warning(TAG, "Pre-warm verify error: $message") }
        ).getDownloadTask()

        withContext(downloadTask.dispatcher) {
            coroutineScope {
                downloadTask.task(this@coroutineScope, downloadTask)
            }
        }
        prefetchLaunchFiles(version)
        Logger.info(TAG, "Pre-warm done in ${System.currentTimeMillis() - startAt}ms: ${version.getVersionName()}")
    }

    /**
     * XOYO: 预热的最后一步——把 JVM 启动时会读的大文件提前读进系统页缓存：
     * 版本 jar、依赖库 jar、LWJGL natives，以及每个已装 JRE 的 modules/rt.jar
     * 与 libjvm.so。点开始后 JVM 从 RAM 读类文件而不是从闪存冷读，缩短
     * 「按开始 -> 看到 Mojang 标志」这段的冷启动下限。纯读取丢弃，不写任何
     * 文件；失败只记日志，绝不影响预热其余步骤。
     */
    private suspend fun prefetchLaunchFiles(version: Version) {
        try {
            val files = LinkedHashSet<File>()
            val manifest = runCatching {
                VersionInfoParser(version).setInheriting(skipIfNotExists = true).build()
            }.getOrNull()
            if (manifest != null) {
                version.getClientJar().takeIf { it.isFile }?.let(files::add)
                manifest.inheritsFrom?.let { parent ->
                    version.getInheritedClientJar(parent)?.takeIf { it.isFile }?.let(files::add)
                }
                val librariesHome = getLibrariesHome(version.getGameHome())
                manifest.libraries?.forEach { library ->
                    library.downloads?.artifact?.path?.let { path ->
                        files.add(File(librariesHome, path))
                    }
                }
                // LWJGL native 库：JVM 启动时逐个 dlopen
                val versionDir = lwjglVersionDir(detectLwjglVersion(manifest))
                val arch = Architecture.archAsStringAndroid(Architecture.getDeviceArchitecture())
                val nativesDir = File(PathManager.DIR_COMPONENTS, "lwjgl/$versionDir/natives/$arch")
                nativesDir.listFiles()?.forEach { file ->
                    if (file.isFile) files.add(file)
                }
            }
            // 每个已安装 JRE 的大文件：模块镜像 / rt.jar 与 libjvm.so
            Jre.entries.forEach { jre ->
                val home = runCatching { RuntimesManager.getRuntimeHome(jre.jreName) }.getOrNull()
                    ?: return@forEach
                listOf("lib/modules", "jre/lib/rt.jar", "lib/rt.jar").forEach { rel ->
                    File(home, rel).takeIf { it.isFile }?.let(files::add)
                }
                home.walkTopDown().maxDepth(4)
                    .firstOrNull { it.isFile && it.name == "libjvm.so" }
                    ?.let(files::add)
            }

            var totalBytes = 0L
            for (file in files) {
                if (totalBytes > MAX_PREFETCH_BYTES) break
                totalBytes += prefetchFile(file)
            }
            Logger.info(
                TAG,
                "Pre-warm file prefetch done: ${files.size} files, ${totalBytes / (1024 * 1024)}MB: ${version.getVersionName()}"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Pre-warm file prefetch failed: ${version.getVersionName()}", e)
        }
    }

    private suspend fun prefetchFile(file: File): Long {
        if (!file.isFile) return 0L
        var total = 0L
        val buffer = ByteArray(256 * 1024)
        file.inputStream().buffered(256 * 1024).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total % (8 * 1024 * 1024) < read) {
                    currentCoroutineContext().ensureActive()
                }
            }
        }
        return total
    }

    /**
     * 在后台把该版本需要的 LWJGL 组件准备好（与启动时 Launcher.verifyLwjglNatives
     * 完全相同的判定）：已就绪且校验通过时只是快速 stat 检查；缺失或损坏时就在这里
     * 解包。失败只记日志，由启动路径负责最终判定与报错，不中断预热其余步骤。
     */
    private suspend fun warmLwjglComponent(context: Context, version: Version) {
        try {
            val manifest = VersionInfoParser(version)
                .setInheriting(skipIfNotExists = true)
                .build()
            val versionDir = lwjglVersionDir(detectLwjglVersion(manifest))
            val component = Components.entries.firstOrNull {
                it.component == "lwjgl/$versionDir"
            } ?: return
            val task = UnpackComponentsTask(context, component)
            lwjglMutex.withLock {
                if (task.checkState() == InstallableItem.State.FINISHED) {
                    Logger.info(TAG, "Pre-warm LWJGL component already ready: $versionDir")
                    return@withLock
                }
                Logger.info(TAG, "Pre-warm unpacking LWJGL component in background, may take a while: $versionDir")
                task.run()
                if (task.checkState() == InstallableItem.State.FINISHED) {
                    Logger.info(TAG, "Pre-warm LWJGL component unpack done: $versionDir")
                } else {
                    Logger.warning(TAG, "Pre-warm LWJGL component still not ready, will retry at launch: $versionDir")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Pre-warm LWJGL component check failed, will retry at launch: ${version.getVersionName()}", e)
        }
    }

    /**
     * 在后台把账号会话处理好：校验通过直接标记；临近过期/被拒时就在这里静默刷新
     * （微软账号 refresh token、外置账号密码重登录，与 GameLaunchFlow 完全相同的路径），
     * 点开始时账号步骤整段跳过，不必再等这次网络往返。
     * 刷新失败时什么都不做，由启动流程走原有错误处理（重试或提示重登录）。
     */
    private suspend fun warmAccountSession(context: Context, version: Version) {
        if (!isNetworkAvailable(context)) return
        val account = VersionAccountStore.resolve(version) ?: return
        if (!AccountsManager.isLaunchCheckNeeded(account)) return
        try {
            sessionMutex.withLock {
                // 拿到锁后再确认一次：等待期间启动流程可能已经校验/刷新完毕
                if (!AccountsManager.isLaunchCheckNeeded(account)) return@withLock
                val validated = if (account.isMicrosoftAccount()) {
                    val expired = System.currentTimeMillis() > account.expiresAt - 5 * 60 * 1000
                    if (!expired && validateAccessToken(account)) {
                        true
                    } else {
                        // Task chỉ dùng để nhận callback tiến độ, không submit vào TaskSystem
                        account.refreshMicrosoft(Task.runTask(task = { }), currentCoroutineContext())
                        true
                    }
                } else {
                    val helper = AuthServerHelper(
                        baseUrl = account.otherBaseUrl!!,
                        serverName = account.accountType!!,
                        email = account.otherAccount!!,
                        password = account.otherPassword.orEmpty()
                    )
                    helper.validateOrRefresh(context, account) || run {
                        if (account.otherPassword.isNullOrEmpty()) {
                            false
                        } else {
                            helper.passwordLogin(context, account)
                            true
                        }
                    }
                }
                if (validated) {
                    AccountsManager.markSessionValidated(account)
                    AccountsManager.suspendSaveAccount(account)
                    Logger.info(TAG, "Pre-warm account session validated: ${account.username}")
                } else {
                    Logger.info(TAG, "Pre-warm account session needs refresh at launch: ${account.username}")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Pre-warm account check failed, will retry at launch: ${account.username}", e)
        }
    }

    /**
     * 预热扫描好的模组结果，仅当 mods 目录指纹未变化时返回；
     * 返回 null 时 GameLaunchFlow 按原流程重新扫描。
     */
    fun cachedMods(version: Version): List<LocalMod>? {
        val key = versionKey(version)
        val cached = synchronized(lock) {
            cachedMods?.takeIf { it.key == key }
        } ?: return null
        val modsDir = VersionFolders.MOD.getDir(version.getGameDir())
        return cached.takeIf { modsFingerprint(modsDir) == it.fingerprint }?.mods
    }

    /**
     * 等待正在为该版本预热的任务完成，避免点开始时两轮文件校验同时跑。
     * 没有该版本的预热时立即返回。
     */
    suspend fun awaitIntegrity(version: Version) {
        val key = versionKey(version)
        val running = synchronized(lock) {
            job?.takeIf { jobKey == key }
        } ?: return
        running.join()
    }

    /** 取消正在运行的预热（如用户在设置里关闭该功能） */
    fun cancel() {
        synchronized(lock) {
            job?.cancel()
            job = null
            jobKey = null
        }
    }

    /** mods 目录指纹：每个文件的相对路径、大小与修改时间 */
    fun modsFingerprint(modsDir: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        if (modsDir.isDirectory) {
            modsDir.walkTopDown()
                .filter { it.isFile }
                .sortedBy { it.relativeTo(modsDir).invariantSeparatorsPath }
                .forEach { file ->
                    val line = "${file.relativeTo(modsDir).invariantSeparatorsPath}|${file.length()}|${file.lastModified()}\n"
                    digest.update(line.toByteArray(Charsets.UTF_8))
                }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
