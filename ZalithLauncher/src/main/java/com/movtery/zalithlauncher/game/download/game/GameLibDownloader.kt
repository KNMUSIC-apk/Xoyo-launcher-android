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

package com.movtery.zalithlauncher.game.download.game

import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.game.version.download.BaseMinecraftDownloader
import com.movtery.zalithlauncher.game.version.download.DEFAULT_DOWNLOAD_THREADS
import com.movtery.zalithlauncher.game.version.download.DownloadTask
import com.movtery.zalithlauncher.game.version.download.parseTo
import com.movtery.zalithlauncher.game.version.download.runBatchDownloads
import com.movtery.zalithlauncher.game.versioninfo.models.GameManifest
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.utils.file.formatFileSize
import com.movtery.zalithlauncher.utils.logging.Logger
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentLinkedQueue

private const val TAG = "GameLibDownloader"

/** 支持库完整性详细标记：按清单内容哈希分文件存放于 libraries 目录 */
private const val LIB_STAMP_PREFIX = ".zl-lib-"
private const val LIB_STAMP_HEADER = "ZLLIB1"

/**
 * 游戏支持库下载器
 * 装配版本 JSON 中的支持库任务并交给批量下载引擎执行
 */
class GameLibDownloader(
    private val downloader: BaseMinecraftDownloader,
    private val gameJson: String,
    private val maxDownloadThreads: Int = DEFAULT_DOWNLOAD_THREADS
) {
    private val allDownloadTasks = ConcurrentLinkedQueue<DownloadTask>()

    //判断是否已经开始下载
    private var isDownloadStarted: Boolean = false

    /**
     * 计划下载所有支持库
     */
    suspend fun schedule(
        task: Task,
        targetDir: File = downloader.librariesTarget,
        updateProgress: Boolean = true
    ) {
        val gameManifest = gameJson.parseTo(GameManifest::class.java)

        if (updateProgress) {
            task.updateProgress(-1f)
            task.updateMessage(androidText(R.string.minecraft_download_stat_download_task))
        }

        //仅加载处理支持库
        downloader.loadLibraryDownloads(gameManifest, targetDir) { urls, hash, targetFile, size, isDownloadable ->
            scheduleDownload(urls, hash, targetFile, size, isDownloadable)
        }
    }

    /**
     * 交给下载引擎执行全部支持库任务
     */
    suspend fun download(task: Task) {
        isDownloadStarted = true
        val tasks = allDownloadTasks.toList()
        if (tasks.isNotEmpty()) {
            // 快速路径：清单与上次完整校验一致且文件齐全时跳过逐个 SHA-1，
            // 避免补丁清单（如 lwjgl3ify）在每次启动时把全部支持库再哈希一遍。
            val stampStart = System.currentTimeMillis()
            val stampHit = isLibraryStampValid(tasks)
            Logger.info(TAG, "Libraries fast verify hit=$stampHit, took=${System.currentTimeMillis() - stampStart}ms, files=${tasks.size}")
            if (!stampHit) {
                task.runBatchDownloads(
                    tasks = tasks,
                    maxConnections = maxDownloadThreads,
                    retryRounds = 1,
                    onSnapshot = { snapshot ->
                        task.updateSpeed(snapshot.speedBytesPerSec)
                        task.updateMessage(androidText(
                            R.string.minecraft_download_downloading_game_files,
                            snapshot.downloadedFiles, snapshot.totalFiles,
                            formatFileSize(snapshot.downloadedBytes), formatFileSize(snapshot.totalBytes)
                        ))
                    }
                )
                writeLibraryStamp(tasks)
            }
        }

        //清除任务信息
        task.updateProgress(1f)
        task.updateMessage(null)
    }

    /**
     * 提交计划下载
     */
    fun scheduleDownload(urls: List<String>, sha1: String?, targetFile: File, size: Long, isDownloadable: Boolean = true) {
        if (isDownloadStarted) throw IllegalStateException("The download has already started; adding more download tasks is no longer meaningful.")

        if (allDownloadTasks.any { it.targetFile.absolutePath == targetFile.absolutePath }) return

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

    /**
     * 删除某一项下载任务
     * 在下载前可以使用
     */
    fun removeDownload(predicate: (DownloadTask) -> Boolean) {
        if (isDownloadStarted) throw IllegalStateException("The download has already started; removing download tasks is no longer meaningful.")
        allDownloadTasks.removeIf(predicate)
    }

    /** 清单行：目标路径、大小与 SHA-1（按路径排序保证确定性） */
    private fun stampBody(tasks: List<DownloadTask>): List<String> =
        tasks.sortedBy { it.targetFile.absolutePath }
            .map { downloadTask ->
                // 清单里未声明大小的条目（size=0）补上实际文件大小，快速路径才能比对
                val effectiveSize = if (downloadTask.size > 0L) downloadTask.size else downloadTask.targetFile.length()
                "${downloadTask.targetFile.absolutePath}|$effectiveSize|${downloadTask.sha1.orEmpty()}"
            }

    private fun libraryStampFile(bodyHash: String): File =
        File(downloader.librariesTarget, "$LIB_STAMP_PREFIX${bodyHash.take(16)}")

    /**
     * 清单与上次完整校验记录一致，且每个文件仍存在并保持原大小时返回 true，
     * 无需逐个读内容算 SHA-1。只 stat 不读内容：文件缺失或大小变化会回落完整校验。
     */
    private fun isLibraryStampValid(tasks: List<DownloadTask>): Boolean {
        fun miss(reason: String): Boolean {
            Logger.debug(TAG, "Libraries fast verify miss ($reason)")
            return false
        }

        val body = stampBody(tasks)
        if (body.isEmpty()) return false
        val bodyHash = sha1OfLines(body)
        val stampFile = libraryStampFile(bodyHash)
        if (!stampFile.isFile) return miss("no stamp file")
        val lines = runCatching { stampFile.readLines() }.getOrNull() ?: return miss("stamp unreadable")
        if (lines.size < 2) return miss("stamp truncated")
        val header = lines[0].split("|")
        if (header.size != 2 || header[0] != LIB_STAMP_HEADER || header[1] != bodyHash) {
            return miss("stamp identity mismatch")
        }
        if (lines.subList(1, lines.size) != body) return miss("stamp body mismatch")
        if (!tasks.all { downloadTask ->
                val target = downloadTask.targetFile
                // size<=0 视为清单未声明大小，只验存在（写入标记时已回填实际大小）
                target.isFile && (downloadTask.size <= 0L || target.length() == downloadTask.size)
            }
        ) {
            return miss("some files missing or size changed")
        }
        return true
    }

    /** 完整校验通过后原子落盘详细标记：临时文件写完再重命名 */
    private fun writeLibraryStamp(tasks: List<DownloadTask>) {
        val body = stampBody(tasks)
        if (body.isEmpty()) return
        val bodyHash = sha1OfLines(body)
        val stampFile = libraryStampFile(bodyHash)
        runCatching {
            val content = buildString {
                append(LIB_STAMP_HEADER).append('|').append(bodyHash).append('\n')
                body.forEach { append(it).append('\n') }
            }
            val tmpFile = File(stampFile.parentFile, "${stampFile.name}.tmp")
            tmpFile.writeText(content)
            if (!tmpFile.renameTo(stampFile)) {
                stampFile.writeText(content)
                tmpFile.delete()
            }
        }.onFailure { e ->
            Logger.warning(TAG, "Failed to write libraries stamp", e)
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
}
