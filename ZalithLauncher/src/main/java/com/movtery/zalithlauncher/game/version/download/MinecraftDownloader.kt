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

package com.movtery.zalithlauncher.game.version.download

import android.content.Context
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.game.path.getGameHome
import com.movtery.zalithlauncher.game.versioninfo.models.GameManifest
import com.movtery.zalithlauncher.game.versioninfo.models.VersionManifest
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.utils.file.formatFileSize
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.string.getMessageOrToString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest

private const val TAG = "MinecraftDownloader"

/** 单个安装流程的最大并发下载连接数 */
const val DEFAULT_DOWNLOAD_THREADS = 64

/** 完整性校验标记文件：存放在版本目录，首行为清单来源指纹，其后为期望文件详细清单 */
private const val VERIFY_STAMP_FILE = ".zl-verified"

/** 详细标记文件的首行标识 */
private const val VERIFY_STAMP_HEADER = "ZLVER1"

/**
 * Minecraft 安装器：装配版本 JSON、client jar、assets 与 libraries 的下载任务，
 * 并交由批量下载引擎执行
 * 分块并发、自动换源、失败整轮重试
 */
class MinecraftDownloader(
    private val context: Context,
    private val version: String,
    private val customName: String = version,
    private val gameHome: String = getGameHome(),
    private val downloader: BaseMinecraftDownloader = BaseMinecraftDownloader(gameHome),
    private val mode: DownloadMode = DownloadMode.DOWNLOAD,
    private val onCompletion: suspend (Task) -> Unit = {},
    private val onError: (message: String) -> Unit = {},
    private val onThrowable: ((throwable: Throwable) -> Unit)? = null,
    private val maxDownloadThreads: Int = DEFAULT_DOWNLOAD_THREADS
) {
    private var allDownloadTasks = mutableListOf<DownloadTask>()

    private fun <R> getTaskMessage(
        download: R,
        verify: R
    ): R =
        when (mode) {
            DownloadMode.DOWNLOAD -> download
            DownloadMode.VERIFY_AND_REPAIR -> verify
        }

    /**
     * 自定义 client 目录 ->client<-/versions/..
     */
    fun getDownloadTask(
        clientName: String = this.customName,
        clientVersionsDir: File = downloader.versionsTarget
    ): Task {
        return Task.runTask(
            id = DOWNLOADER_TAG,
            dispatcher = Dispatchers.Default,
            task = { task ->
                task.updateProgress(-1f)
                task.updateMessage(
                    getTaskMessage(androidText(R.string.minecraft_download_stat_download_task), null)
                )
                // 快速路径（仅校验模式）：必须在排程解析之前判定。
                // 上次完整校验通过且清单来源未变、列出文件未缺失时，直接跳过解析索引、
                // 逐个排程与逐文件 SHA-1——这里只流式哈希清单源文件并 stat 列出的文件。
                val stampStart = System.currentTimeMillis()
                val stampFastPath = mode == DownloadMode.VERIFY_AND_REPAIR && isFastVerifyValid(clientName)
                Logger.info(TAG, "$clientName: fast verify check hit=$stampFastPath, took=${System.currentTimeMillis() - stampStart}ms")

                if (!stampFastPath) {
                    if (mode == DownloadMode.DOWNLOAD) {
                        progressNewDownloadTasks(clientName, clientVersionsDir)
                    } else {
                        val jsonFile = downloader.getVersionJsonPath(customName).takeIf { it.canRead() } ?: throw IOException("Version $customName JSON file is unreadable.")
                        val jsonText = jsonFile.readText()
                        val gameManifest = jsonText.parseTo(GameManifest::class.java)
                        progressDownloadTasks(gameManifest, clientName)
                    }

                    if (allDownloadTasks.isNotEmpty()) {
                        task.runBatchDownloads(
                            tasks = allDownloadTasks,
                            maxConnections = maxDownloadThreads,
                            retryRounds = 1,
                            onSnapshot = { snapshot ->
                                task.updateSpeed(snapshot.speedBytesPerSec)
                                task.updateMessage(androidText(
                                    getTaskMessage(R.string.minecraft_download_downloading_game_files, R.string.minecraft_download_verifying_and_repairing_files),
                                    snapshot.downloadedFiles, snapshot.totalFiles,
                                    formatFileSize(snapshot.downloadedBytes), formatFileSize(snapshot.totalBytes)
                                ))
                            }
                        )
                        // 完整校验通过后记录详细清单，下次启动直接走快速路径
                        if (mode == DownloadMode.VERIFY_AND_REPAIR) {
                            writeDetailedStamp(clientName)
                        }
                    }
                }
                //清除任务信息
                task.updateProgress(1f)
                task.updateMessage(null)

                onCompletion(task)
            },
            onError = { e ->
                Logger.error(TAG, "Failed to download Minecraft!", e)
                if (onThrowable != null) {
                    onThrowable(e)
                } else {
                    val message = when(e) {
                        is CancellationException -> return@runTask
                        is FileNotFoundException -> context.getString(R.string.minecraft_download_failed_notfound)
                        else -> e.getMessageOrToString()
                    }
                    onError(message)
                }
            }
        )
    }

    /**
     * 仅将 Jar、Json 文件安装到自定义版本目录中
     */
    private suspend fun progressNewDownloadTasks(
        clientName: String,
        clientVersionsDir: File
    ) {
        val gameManifest = downloader.findVersion(this.version)?.let {
            downloader.createVersionJson(it, clientName, clientVersionsDir)
        } ?: throw IllegalArgumentException("Version not found: $version")

        commonScheduleDownloads(gameManifest, null, clientName, clientVersionsDir)
    }

    private suspend fun progressDownloadTasks(
        gameManifest: GameManifest,
        clientName: String,
        clientVersionsDir: File = downloader.versionsTarget
    ) {
        val inheritsFrom = downloader.takeIf {
            gameManifest.inheritsFrom != null
        }?.findVersion(gameManifest.inheritsFrom)

        //优先尝试解析原版
        inheritsFrom?.let {
            downloader.createVersionJson(it)
        }?.let { gameManifest1 ->
            progressDownloadTasks(gameManifest1, gameManifest.inheritsFrom)
        }

        commonScheduleDownloads(
            gameManifest = gameManifest,
            inheritsFrom = inheritsFrom,
            clientName = clientName,
            clientVersionsDir = clientVersionsDir
        )
    }

    private suspend fun commonScheduleDownloads(
        gameManifest: GameManifest,
        inheritsFrom: VersionManifest.Version? = null,
        clientName: String,
        clientVersionsDir: File
    ) {
        val assetsIndex = downloader.createAssetIndex(downloader.assetIndexTarget, gameManifest)

        downloader.loadClientJarDownload(
            gameManifest = gameManifest,
            clientName = clientName,
            mcFolder = clientVersionsDir,
            scheduleDownload = { urls, hash, targetFile, size ->
                scheduleDownload(urls, hash, targetFile, size)
            },
            scheduleCopy = { targetFile ->
                inheritsFrom?.let { inheritsFrom ->
                    val inheritsJar = downloader.getVersionJarPath(inheritsFrom.id)

                    allDownloadTasks.find {
                        it.targetFile.absolutePath == inheritsJar.absolutePath
                    }?.let { task ->
                        task.fileDownloadedTask = {
                            if (!targetFile.exists() && inheritsJar.exists()) {
                                inheritsJar.copyTo(targetFile, overwrite = true)
                                Logger.info(TAG, "Copied ${inheritsJar.absolutePath} to ${targetFile.absolutePath}")
                            }
                        }
                    }
                }
            }
        )
        downloader.loadAssetsDownload(assetsIndex) { urls, hash, targetFile, size ->
            scheduleDownload(urls, hash, targetFile, size)
        }
        downloader.loadLibraryDownloads(gameManifest) { urls, hash, targetFile, size, isDownloadable ->
            scheduleDownload(urls, hash, targetFile, size, isDownloadable)
        }
    }

    /**
     * 提交计划下载
     */
    private fun scheduleDownload(urls: List<String>, sha1: String?, targetFile: File, size: Long, isDownloadable: Boolean = true) {
        allDownloadTasks.add(
            DownloadTask(
                urls = urls,
                verifyIntegrity = true,
                targetFile = targetFile,
                sha1 = sha1,
                size = size,
                isDownloadable = isDownloadable
            )
        )
    }

    /** 版本目录中的完整性标记文件 */
    private fun verifyStampFile(clientName: String): File =
        File(File(downloader.versionsTarget, clientName), VERIFY_STAMP_FILE)

    /**
     * 快速路径判定（在排程解析之前调用）：详细标记首行是清单来源指纹，
     * 其后每行是期望文件的绝对路径、大小与 SHA-1。
     * 指纹一致、清单自身的哈希无损、且每个列出文件仍存在并保持原大小
     * （客户端 jar 另外单独确认存在——继承版本中它不在排程清单内）时返回 true。
     * 这里只流式哈希清单源文件并 stat 文件，不解析索引、不逐个读内容算哈希。
     */
    private fun isFastVerifyValid(clientName: String): Boolean {
        fun miss(reason: String): Boolean {
            Logger.debug(TAG, "$clientName: fast verify miss ($reason)")
            return false
        }

        val stampFile = verifyStampFile(clientName)
        if (!stampFile.isFile) return miss("no stamp file")
        val identity = computeExpectedIdentity() ?: return miss("identity unavailable")
        val lines = runCatching { stampFile.readLines() }.getOrNull() ?: return miss("stamp unreadable")
        if (lines.size < 2) return miss("stamp truncated")
        val header = lines[0].split("|")
        if (header.size != 3 || header[0] != VERIFY_STAMP_HEADER || header[1] != identity) {
            return miss("identity mismatch")
        }
        val body = lines.subList(1, lines.size)
        if (sha1OfLines(body) != header[2]) return miss("stamp body corrupted")
        if (!downloader.getVersionJarPath(clientName).isFile) return miss("client jar missing")
        val allPresent = body.all { line ->
            parseStampLine(line)?.let { (path, size) ->
                val file = File(path)
                // size<=0 视为清单未声明大小（Java long 缺省值为 0），只验存在；
                // 写入标记时已用实际文件大小回填，正常情况下这里都是真实大小。
                file.isFile && (size <= 0L || file.length() == size)
            } ?: false
        }
        if (!allPresent) return miss("some files missing or size changed")
        return true
    }

    /**
     * 期望文件清单来源的指纹：版本 JSON 链全文 + 各引用到的 assets 索引文件全文。
     * 任一文件缺失或不可读时返回 null，快速路径放弃、回落到完整校验流程。
     */
    private fun computeExpectedIdentity(): String? {
        val digest = MessageDigest.getInstance("SHA-1")
        val buffer = ByteArray(64 * 1024)
        val seenManifests = HashSet<String>()
        val seenIndexes = HashSet<String>()
        var currentId: String? = customName
        var depth = 0
        while (currentId != null && depth < 8) {
            if (!seenManifests.add(currentId)) break
            val jsonFile = downloader.getVersionJsonPath(currentId)
            if (!jsonFile.isFile) return null
            val text = runCatching { jsonFile.readText() }.getOrNull() ?: return null
            digest.update(text.toByteArray(Charsets.UTF_8))
            val manifest = runCatching { text.parseTo(GameManifest::class.java) }.getOrNull() ?: return null
            val assetsId = manifest.assets
            if (!assetsId.isNullOrBlank() && seenIndexes.add(assetsId)) {
                val indexFile = File(downloader.assetIndexTarget, "$assetsId.json")
                if (!indexFile.isFile) return null
                runCatching {
                    indexFile.inputStream().use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            digest.update(buffer, 0, read)
                        }
                    }
                }.getOrNull() ?: return null
            }
            currentId = manifest.inheritsFrom
            depth++
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** 完整校验通过后原子落盘详细标记：临时文件写完再重命名 */
    private fun writeDetailedStamp(clientName: String) {
        if (allDownloadTasks.isEmpty()) return
        val identity = computeExpectedIdentity() ?: return
        val body = allDownloadTasks
            .sortedBy { it.targetFile.absolutePath }
            .map { downloadTask ->
                // 清单里未声明大小的条目（size=0）补上实际文件大小，快速路径才能比对
                val effectiveSize = if (downloadTask.size > 0L) downloadTask.size else downloadTask.targetFile.length()
                "${downloadTask.targetFile.absolutePath}|$effectiveSize|${downloadTask.sha1.orEmpty()}"
            }
        val stampFile = verifyStampFile(clientName)
        runCatching {
            val content = buildString {
                append(VERIFY_STAMP_HEADER).append('|').append(identity).append('|').append(sha1OfLines(body)).append('\n')
                body.forEach { append(it).append('\n') }
            }
            val tmpFile = File(stampFile.parentFile, "$VERIFY_STAMP_FILE.tmp")
            tmpFile.writeText(content)
            if (!tmpFile.renameTo(stampFile)) {
                stampFile.writeText(content)
                tmpFile.delete()
            }
        }.onFailure { e ->
            Logger.warning(TAG, "Failed to write integrity stamp: $clientName", e)
        }
    }

    private fun sha1OfLines(lines: List<String>): String {
        val digest = MessageDigest.getInstance("SHA-1")
        lines.forEach { line ->
            digest.update(line.toByteArray(Charsets.UTF_8))
            digest.update('\n'.code.toByte())
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** 从末尾两个分隔符反向解析一行标记，路径本身含竖线也不会错 */
    private fun parseStampLine(line: String): Pair<String, Long>? {
        val shaIndex = line.lastIndexOf('|')
        if (shaIndex < 0) return null
        val sizeIndex = line.lastIndexOf('|', shaIndex - 1)
        if (sizeIndex < 0) return null
        val size = line.substring(sizeIndex + 1, shaIndex).toLongOrNull() ?: return null
        return line.substring(0, sizeIndex) to size
    }
}
