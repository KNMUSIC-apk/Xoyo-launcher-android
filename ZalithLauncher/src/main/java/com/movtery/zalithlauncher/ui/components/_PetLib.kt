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

package com.movtery.zalithlauncher.ui.components

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.LauncherSettings
import com.movtery.zalithlauncher.setting.enums.PreviewWing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import com.movtery.petlib.ArmModel
import com.movtery.petlib.PetAnimation
import com.movtery.petlib.PetController
import com.movtery.petlib.PetGazeRouter
import com.movtery.petlib.PetPreview
import com.movtery.petlib.PetTapReaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 设置皮肤，若皮肤数据传 null，则在 assets 中加载默认皮肤
 * @param skin PNG 皮肤数据
 * @param arm 手臂模型类别，为 null 则自动检测类型
 * @param onError 失败时在渲染线程的回调
 */
fun PetController.setSkinDefaultable(
    context: Context,
    skin: ByteArray?,
    arm: ArmModel?,
    onError: ((String) -> Unit)? = null
) {
    val nonNullSkin = skin ?: context.loadDefaultSkin(arm)
    setSkin(nonNullSkin, arm, onError)
}

private fun Context.loadDefaultSkin(arm: ArmModel?): ByteArray = if (arm == ArmModel.Slim) {
    assets.open("skin/alex.png")
} else {
    assets.open("skin/steve.png")
}.use { it.readBytes() }

/** XOYO: đọc texture 64×64 của cánh 3D (res/raw), chưa chọn cánh thì trả về null */
private fun Context.loadWingBytes(wing: PreviewWing): ByteArray? =
    wing.textureRes()?.let { resources.openRawResource(it).readBytes() }

/**
 * 玩家模型预览的中介组件：内部组装控制器生命周期、皮肤与披风加载、
 * 全局鼠标视线跟随与手势交互，调用端只需提供渲染数据。
 *
 * @param skin 皮肤数据，null 时使用按臂型区分的默认皮肤
 * @param cape 披风数据，null 时无披风
 * @param wing XOYO: 翅膀样式，NONE 时无翅膀（三维翅膀挂在角色背后）
 * @param arm 手臂模型类别，null 按皮肤自动检测
 * @param yaw 整体偏航角（弧度），参数变化时模型转向该角度
 * @param animation 循环动画，null 不播放
 * @param animationSpeed 动画播放速度倍率
 * @param tapReaction 点按模型命中时的反馈形式
 * @param dragYaw 是否响应拖拽旋转偏航
 * @param gazeEnabled 是否跟随 Activity 全局鼠标位置（窗口坐标）；
 * 独立窗口中的预览与事件泵不同坐标系，应传 false
 */
@Composable
fun PetModelView(
    modifier: Modifier = Modifier,
    skin: ByteArray? = null,
    cape: ByteArray? = null,
    wing: PreviewWing = PreviewWing.NONE,
    arm: ArmModel? = null,
    yaw: Float = 0f,
    animation: PetAnimation? = PetAnimation.Idle,
    animationSpeed: Float = 1f,
    tapReaction: PetTapReaction = PetTapReaction.Squash,
    dragYaw: Boolean = true,
    gazeEnabled: Boolean = true,
) {
    val context = LocalContext.current
    val petController = remember {
        PetController.create(skin ?: context.loadDefaultSkin(arm), arm)
    }
    if (petController == null) {
        Box(modifier)
        return
    }
    DisposableEffect(petController) {
        onDispose { petController.close() }
    }

    LaunchedEffect(petController, skin, arm) {
        petController.setSkinDefaultable(context, skin, arm)
    }
    LaunchedEffect(petController, cape) {
        petController.setCape(cape)
    }
    LaunchedEffect(petController, wing) {
        petController.setWing(
            withContext(Dispatchers.IO) { context.loadWingBytes(wing) }
        )
    }
    LaunchedEffect(petController, animation, animationSpeed) {
        if (animation != null) {
            petController.playAnimation(animation, animationSpeed)
        }
    }
    LaunchedEffect(petController, yaw) {
        petController.setModelYaw(yaw)
    }

    var previewBounds by remember { mutableStateOf<Rect?>(null) }
    DisposableEffect(petController, gazeEnabled) {
        if (!gazeEnabled) {
            onDispose { }
        } else {
            val gazeTarget = object : PetGazeRouter.Target {
                override fun onCursor(x: Float, y: Float) {
                    val bounds = previewBounds ?: return
                    petController.setGaze(Pair(x - bounds.left, y - bounds.top))
                }

                override fun onGazeExpired() {
                    petController.setGaze(null)
                }
            }
            PetGazeRouter.register(gazeTarget)
            onDispose { PetGazeRouter.unregister(gazeTarget) }
        }
    }

    PetPreview(
        controller = petController,
        modifier = modifier.onGloballyPositioned { previewBounds = it.boundsInWindow() },
        tapReaction = tapReaction,
        dragYaw = dragYaw
    )
}

/** Ánh xạ kiểu cánh sang texture 64×64 của mô hình 3D (mọi kiểu dùng chung một lưới cánh). */
@RawRes
private fun PreviewWing.textureRes(): Int? = when (this) {
    PreviewWing.NONE -> null
    PreviewWing.VIOLET -> R.raw.wing_texture_violet
    PreviewWing.GOLD -> R.raw.wing_texture_gold
    PreviewWing.VERDANT -> R.raw.wing_texture_verdant
}

/** Ảnh xem trước (kết xuất từ mô hình 3D) hiển thị trong bộ chọn cánh. */
@DrawableRes
private fun PreviewWing.drawableRes(): Int? = when (this) {
    PreviewWing.NONE -> null
    PreviewWing.VIOLET -> R.drawable.wing_preview_violet
    PreviewWing.GOLD -> R.drawable.wing_preview_gold
    PreviewWing.VERDANT -> R.drawable.wing_preview_verdant
}

@StringRes
private fun PreviewWing.titleRes(): Int = when (this) {
    PreviewWing.NONE -> R.string.preview_wing_none
    PreviewWing.VIOLET -> R.string.preview_wing_violet
    PreviewWing.GOLD -> R.string.preview_wing_gold
    PreviewWing.VERDANT -> R.string.preview_wing_verdant
}


/** Bộ chọn mẫu cánh cho khung xem trước (màn Tài khoản). */
@Composable
fun PreviewWingSelector(modifier: Modifier = Modifier) {
    val current = LauncherSettings.previewWing.state
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.preview_wing_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PreviewWing.entries.forEach { wing ->
                val selected = wing == current
                val shape = MaterialTheme.shapes.medium
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        )
                        .border(
                            width = if (selected) 2.dp else 0.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = shape,
                        )
                        .clickable { LauncherSettings.previewWing.save(wing) }
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val res = wing.drawableRes()
                    if (res != null) {
                        Image(
                            painter = painterResource(res),
                            contentDescription = stringResource(wing.titleRes()),
                            modifier = Modifier
                                .size(52.dp)
                                .clip(shape),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(52.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                colorFilter = ColorFilter.tint(
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                            )
                        }
                    }
                    Text(
                        text = stringResource(wing.titleRes()),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
