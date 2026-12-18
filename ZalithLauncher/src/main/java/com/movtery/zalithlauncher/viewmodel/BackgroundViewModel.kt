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

package com.movtery.zalithlauncher.viewmodel

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movtery.zalithlauncher.context.copyLocalFile
import com.movtery.zalithlauncher.game.version.installed.Version

import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.setting.enums.BackgroundBlur
import com.movtery.zalithlauncher.utils.image.isGifFile
import com.movtery.zalithlauncher.utils.image.isImageFile
import com.movtery.zalithlauncher.utils.video.isVideoFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.commons.io.FileUtils
import java.io.File

/**
 * 启动器背景管理
 */
class BackgroundViewModel: ViewModel() {
    /** Nền chung của launcher, do người dùng đặt trong Cài đặt */
    private val globalBackgroundFile: File = PathManager.FILE_LAUNCHER_BACKGROUND

    /** File nền của launcher. Nền riêng của phiên bản không dùng ở đây nữa, nó hiện trên thẻ phiên bản */
    val backgroundFile: File = globalBackgroundFile

    /**
     * 背景文件是否有效（存在，且是有效的视频或图片）
     */
    var isValid by mutableStateOf(false)
        private set

    /**
     * 背景文件是一个视频
     */
    var isVideo by mutableStateOf(false)
        private set

    /**
     * 背景文件是一个图片
     */
    var isImage by mutableStateOf(false)
        private set

    var isStaticImage by mutableStateOf(false)
        private set

    var refreshTrigger by mutableStateOf(false)
        private set

    /**
     * Tăng mỗi khi nền riêng của một phiên bản được đặt hoặc bỏ,
     * để thẻ của phiên bản đó vẽ lại ảnh nền mới.
     */
    var versionBackgroundRevision by mutableStateOf(0)
        private set

    /**
     * 背景容器在屏幕坐标系中的区域，由背景捕获节点在布局时记录；
     * 玻璃模糊层依据它与自身位置对齐采样模糊位图
     */
    var backgroundBounds by mutableStateOf(Rect.Zero)
        private set

    private val glassBlur = BackgroundGlassBlur(globalBackgroundFile)

    /**
     * Android 12+ 上由背景捕获节点维护的共享预模糊 GPU 层
     */
    val glassLayer: GraphicsLayer? get() = glassBlur.glassLayer

    /**
     * Android 12- 上由背景捕获节点维护的清晰捕获层
     */
    val captureLayer: GraphicsLayer? get() = glassBlur.captureLayer

    /**
     * 预模糊的背景位图 (Android 12-)
     */
    val blurredBackground: ImageBitmap? get() = glassBlur.blurredBackground

    fun updateBackgroundBounds(coordinates: LayoutCoordinates) {
        val position = coordinates.positionOnScreen()
        if (!position.isSpecified) return
        backgroundBounds = Rect(position, coordinates.size.toSize())
    }

    fun attachGlassLayer(layer: GraphicsLayer?) {
        glassBlur.attachGlassLayer(layer)
    }

    fun attachCaptureLayer(layer: GraphicsLayer?) {
        glassBlur.attachCaptureLayer(layer)
    }

    /**
     * 捕获当前捕获层的一帧并模糊为前景毛玻璃位图 (Android 12-)
     */
    suspend fun captureGlassFrame() {
        glassBlur.captureFrame()
    }

    private suspend fun updateState() {
        val (isImage0, isVideo0, isStatic0) = withContext(Dispatchers.IO) {
            val isImage = backgroundFile.isImageFile()
            //如果文件是图片，则不检查是否为视频
            val isVideo = if (!isImage) backgroundFile.isVideoFile() else false
            Triple(isImage, isVideo, isImage && !backgroundFile.isGifFile())
        }
        //更新状态
        withContext(Dispatchers.Main) {
            isStaticImage = isStatic0
            isImage = isImage0
            isVideo = isVideo0
            isValid = backgroundFile.exists() && (isImage0 || isVideo0)
            refreshTrigger = !refreshTrigger
        }
    }

    init {
        viewModelScope.launch(Dispatchers.Main) {
            updateState()
        }
        viewModelScope.launch {
            snapshotFlow {
                BlurConfig(
                    blur = LauncherSettings.backgroundBlur.flow.value,
                    blurType = LauncherSettings.backgroundBlurType.flow.value,
                    opacity = LauncherSettings.launcherBackgroundOpacity.flow.value,
                    valid = isValid,
                    isImage = isImage,
                    generation = refreshTrigger
                )
            }.collectLatest { config ->
                // Ảnh tĩnh ở chế độ Background dùng bản đã mờ sẵn trên mọi phiên bản Android.
                // Tính một lần trên luồng IO thay vì blur toàn màn hình mỗi khung hình (rất nặng khi bán kính lớn).
                when {
                    !config.valid || config.blur <= 0 || config.opacity >= 100 ||
                        !config.isImage || config.blurType != BackgroundBlur.Background ->
                        glassBlur.clearBlurredBackground()
                    else -> glassBlur.refreshStaticDisplayBitmap(config.blur)
                }
            }
        }
    }

    /**
     * Đặt ảnh nền riêng cho một phiên bản. Ảnh này hiện trên thẻ của phiên bản đó,
     * không thay nền chung của launcher.
     */
    suspend fun importVersionBackground(context: Context, result: Uri, version: Version) {
        withContext(Dispatchers.IO) {
            val target = version.getBackgroundFile()
            target.parentFile?.mkdirs()
            FileUtils.deleteQuietly(target)
            context.copyLocalFile(result, target)
            if (!target.isImageFile() && !target.isVideoFile()) {
                FileUtils.deleteQuietly(target)
                error("The selected file is not an image or a video!")
            }
        }
        withContext(Dispatchers.Main) { versionBackgroundRevision++ }
    }

    /** Bỏ ảnh nền riêng của một phiên bản, thẻ phiên bản quay về ảnh nền theo thế hệ */
    suspend fun clearVersionBackground(version: Version) {
        withContext(Dispatchers.IO) {
            FileUtils.deleteQuietly(version.getBackgroundFile())
        }
        withContext(Dispatchers.Main) { versionBackgroundRevision++ }
    }

    /** XOYO: ảnh nền riêng của khung skin ở sảnh, đặt bằng nút bút trên khung */
    val skinBackgroundFile: File = PathManager.FILE_SKIN_BACKGROUND

    /** Tăng mỗi khi ảnh nền khung skin được đặt hoặc bỏ */
    var skinBackgroundRevision by mutableStateOf(0)
        private set

    /** Nhập ảnh, GIF hoặc video vào file tạm; giữ nền cũ nếu media mới không hợp lệ. */
    suspend fun importSkinBackground(context: Context, result: Uri) {
        withContext(Dispatchers.IO) {
            val target = skinBackgroundFile
            target.parentFile?.mkdirs()
            val temporary = File.createTempFile("skin-background-", ".tmp", target.parentFile)
            try {
                context.copyLocalFile(result, temporary)
                require(temporary.isImageFile() || temporary.isVideoFile()) {
                    "The selected file is not an image or a video!"
                }
                java.nio.file.Files.move(
                    temporary.toPath(), target.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                )
            } finally {
                FileUtils.deleteQuietly(temporary)
            }
        }
        withContext(Dispatchers.Main) { skinBackgroundRevision++ }
    }

    /** Bỏ ảnh nền riêng của khung skin, quay về ảnh mặc định */
    suspend fun clearSkinBackground() {
        withContext(Dispatchers.IO) {
            FileUtils.deleteQuietly(skinBackgroundFile)
        }
        withContext(Dispatchers.Main) { skinBackgroundRevision++ }
    }

    suspend fun delete() {
        withContext(Dispatchers.IO) {
            FileUtils.deleteQuietly(globalBackgroundFile)
            updateState()
        }
    }

    suspend fun import(context: Context, result: Uri) {
        withContext(Dispatchers.IO) {
            FileUtils.deleteQuietly(globalBackgroundFile)
            context.copyLocalFile(result, globalBackgroundFile)
            if (!globalBackgroundFile.isImageFile() && !globalBackgroundFile.isVideoFile()) {
                //不是媒体类文件
                FileUtils.deleteQuietly(globalBackgroundFile)
                error("The selected file is not an image or a video!")
            }
            updateState()
        }
    }
}

/**
 * 生成模糊位图的触发条件快照，任一变化都会重新生成
 */
private data class BlurConfig(
    val blur: Int,
    val blurType: BackgroundBlur,
    val opacity: Int,
    val valid: Boolean,
    val isImage: Boolean,
    val generation: Boolean
)

/**
 * 本地随时可以使用的背景图片管理 ViewModel
 * 由 MainActivity 的主题提供
 */
val LocalBackgroundViewModel = compositionLocalOf<BackgroundViewModel?> {
    error("No BackgroundViewModel provided")
}

@Composable
fun <E> influencedByBackground(
    value: E,
    influenced: E,
    enabled: Boolean = true
): E {
    return if (enabled) {
        if (LocalBackgroundViewModel.current?.isValid == true) {
            influenced
        } else {
            value
        }
    } else {
        value
    }
}

@Composable
fun backgroundVisible(): Boolean {
    return LocalBackgroundViewModel.current?.isValid == true && LauncherSettings.launcherBackgroundOpacity.state < 100
}